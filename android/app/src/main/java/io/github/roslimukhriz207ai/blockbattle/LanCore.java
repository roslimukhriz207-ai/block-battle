package io.github.roslimukhriz207ai.blockbattle;

import java.io.BufferedReader;
import java.io.BufferedWriter;
import java.io.IOException;
import java.io.InputStreamReader;
import java.io.OutputStreamWriter;
import java.net.DatagramPacket;
import java.net.DatagramSocket;
import java.net.Inet4Address;
import java.net.InetAddress;
import java.net.InetSocketAddress;
import java.net.InterfaceAddress;
import java.net.NetworkInterface;
import java.net.ServerSocket;
import java.net.Socket;
import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.Collections;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.LinkedBlockingQueue;

/**
 * Same-Wi-Fi networking for Perang Robot Kotak (first called Block Battle), in plain Java so it can be tested off the phone.
 * One phone hosts: it listens for friends on a TCP port and shouts "a game is here" on a UDP port once a second.
 * The other phones listen for that shout, then connect. Messages are lines of text (JSON from the game).
 */
public class LanCore {
    public interface Listener {
        /** Host: a friend's phone connected (joined = true) or went away (false). */
        void onPeer(int id, boolean joined);
        /** A message arrived. On the host, from = the friend's id; on a joined phone, from = 0 (the host). */
        void onMessage(int from, String line);
        /** Joined phone: the connection to the host closed. */
        void onClosed();
        /** A game was heard on the Wi-Fi. */
        void onFound(String ip, String info);
    }

    public interface Done { void done(String error); }

    public static final int TCP_PORT = 47800;
    public static final int UDP_PORT = 47801;
    // Kept from the game's old name on purpose, so older and newer versions still find each other on the Wi-Fi.
    private static final String BEACON = "BLOCKBATTLE1 ";
    private static final String STOP = "\u0000stop";

    private final Listener listener;
    private volatile ServerSocket server;
    private final Map<Integer, Conn> peers = new ConcurrentHashMap<>();
    private int nextId = 1;
    private volatile Conn hostConn;
    private volatile String beaconInfo;
    private volatile Thread beaconThread;
    private volatile DatagramSocket discSock;
    /** Extra addresses to send the "game here" shout to (used by tests). */
    public final List<InetAddress> extraBeaconTargets = Collections.synchronizedList(new ArrayList<>());
    public int udpPort = UDP_PORT;

    public LanCore(Listener listener) { this.listener = listener; }

    /** One connection, with its own reader and writer threads so the game never waits on the network. */
    private class Conn {
        final Socket socket; final int id;
        final LinkedBlockingQueue<String> queue = new LinkedBlockingQueue<>();
        volatile boolean open = true;

        Conn(Socket socket, int id) { this.socket = socket; this.id = id; }

        void start() {
            Thread w = new Thread(() -> {
                try (BufferedWriter out = new BufferedWriter(new OutputStreamWriter(socket.getOutputStream(), StandardCharsets.UTF_8))) {
                    while (open) {
                        String line = queue.take();
                        if (STOP.equals(line)) break;
                        out.write(line); out.write('\n');
                        if (queue.isEmpty()) out.flush();
                    }
                } catch (Exception ignored) {
                } finally { close(); }
            }, "bb-write-" + id);
            w.setDaemon(true); w.start();
            Thread r = new Thread(() -> {
                try (BufferedReader in = new BufferedReader(new InputStreamReader(socket.getInputStream(), StandardCharsets.UTF_8))) {
                    String line;
                    while (open && (line = in.readLine()) != null) {
                        if (!line.isEmpty()) listener.onMessage(this == hostConn ? 0 : id, line);
                    }
                } catch (Exception ignored) {
                } finally { close(); }
            }, "bb-read-" + id);
            r.setDaemon(true); r.start();
        }

        void send(String line) { if (open) queue.offer(line); }

        void close() {
            synchronized (this) { if (!open) return; open = false; }
            queue.offer(STOP);
            try { socket.close(); } catch (IOException ignored) { }
            if (this == hostConn) { hostConn = null; listener.onClosed(); }
            else if (peers.remove(id) != null) listener.onPeer(id, false);
        }
    }

    // ---------- hosting ----------

    public synchronized void startHost(int port) throws IOException {
        if (server != null && !server.isClosed()) return;
        ServerSocket ss = new ServerSocket();
        ss.setReuseAddress(true);
        ss.bind(new InetSocketAddress(port));
        server = ss;
        Thread t = new Thread(() -> {
            while (!ss.isClosed()) {
                try {
                    Socket s = ss.accept();
                    s.setTcpNoDelay(true);
                    s.setKeepAlive(true);
                    int id;
                    synchronized (LanCore.this) { id = nextId++; }
                    Conn c = new Conn(s, id);
                    peers.put(id, c);
                    listener.onPeer(id, true);
                    c.start();
                } catch (IOException e) {
                    if (ss.isClosed()) break;
                }
            }
        }, "bb-accept");
        t.setDaemon(true); t.start();
    }

    /** Start (or update) the once-a-second "a game is here" shout. Null stops it. */
    public synchronized void setBeacon(String info) {
        beaconInfo = info;
        if (info == null || beaconThread != null) return;
        Thread t = new Thread(() -> {
            try (DatagramSocket ds = new DatagramSocket()) {
                ds.setBroadcast(true);
                while (beaconInfo != null && server != null && !server.isClosed()) {
                    byte[] data = (BEACON + beaconInfo).getBytes(StandardCharsets.UTF_8);
                    for (InetAddress a : beaconTargets()) {
                        try { ds.send(new DatagramPacket(data, data.length, a, udpPort)); } catch (IOException ignored) { }
                    }
                    Thread.sleep(1000);
                }
            } catch (Exception ignored) {
            } finally { synchronized (LanCore.this) { beaconThread = null; } }
        }, "bb-beacon");
        t.setDaemon(true);
        beaconThread = t;
        t.start();
    }

    private List<InetAddress> beaconTargets() {
        Set<InetAddress> out = new LinkedHashSet<>();
        try {
            for (NetworkInterface ni : Collections.list(NetworkInterface.getNetworkInterfaces())) {
                if (!ni.isUp() || ni.isLoopback()) continue;
                for (InterfaceAddress ia : ni.getInterfaceAddresses()) if (ia.getBroadcast() != null) out.add(ia.getBroadcast());
            }
        } catch (Exception ignored) { }
        try { out.add(InetAddress.getByName("255.255.255.255")); } catch (Exception ignored) { }
        synchronized (extraBeaconTargets) { out.addAll(extraBeaconTargets); }
        return new ArrayList<>(out);
    }

    public int peerCount() { return peers.size(); }

    // ---------- finding games ----------

    public synchronized void startDiscovery() {
        if (discSock != null) return;
        try {
            DatagramSocket ds = new DatagramSocket(null);
            ds.setReuseAddress(true);
            ds.setBroadcast(true);
            ds.bind(new InetSocketAddress(udpPort));
            discSock = ds;
            Thread t = new Thread(() -> {
                byte[] buf = new byte[2048];
                while (!ds.isClosed()) {
                    try {
                        DatagramPacket p = new DatagramPacket(buf, buf.length);
                        ds.receive(p);
                        String msg = new String(p.getData(), 0, p.getLength(), StandardCharsets.UTF_8);
                        if (msg.startsWith(BEACON)) listener.onFound(p.getAddress().getHostAddress(), msg.substring(BEACON.length()));
                    } catch (IOException e) {
                        if (ds.isClosed()) break;
                    }
                }
            }, "bb-discover");
            t.setDaemon(true); t.start();
        } catch (IOException ignored) { }
    }

    public synchronized void stopDiscovery() {
        if (discSock != null) { discSock.close(); discSock = null; }
    }

    // ---------- joining ----------

    public void join(String ip, int port, Done done) {
        Thread t = new Thread(() -> {
            try {
                Conn old = hostConn;
                if (old != null) old.close();
                Socket s = new Socket();
                s.connect(new InetSocketAddress(ip, port), 5000);
                s.setTcpNoDelay(true);
                s.setKeepAlive(true);
                Conn c = new Conn(s, 0);
                hostConn = c;
                c.start();
                done.done(null);
            } catch (Exception e) {
                done.done(e.getMessage() == null ? "could not connect" : e.getMessage());
            }
        }, "bb-join");
        t.setDaemon(true); t.start();
    }

    // ---------- sending ----------

    /** to = -1: every friend (host); 0: the host (joined phone); other: one friend. */
    public void send(int to, String line) {
        if (line == null || line.indexOf('\n') >= 0) return;
        if (to == 0) { Conn h = hostConn; if (h != null) h.send(line); return; }
        if (to == -1) { for (Conn c : peers.values()) c.send(line); return; }
        Conn c = peers.get(to);
        if (c != null) c.send(line);
    }

    public void kick(int id) { Conn c = peers.get(id); if (c != null) c.close(); }

    /** Close everything: stop hosting, leave the game, stop listening. */
    public synchronized void stopAll() {
        beaconInfo = null;
        stopDiscovery();
        ServerSocket ss = server; server = null;
        if (ss != null) try { ss.close(); } catch (IOException ignored) { }
        for (Conn c : new ArrayList<>(peers.values())) c.close();
        peers.clear();
        Conn h = hostConn;
        if (h != null) { hostConn = null; h.open = false; h.queue.offer(STOP); try { h.socket.close(); } catch (IOException ignored) { } }
    }

    /** This phone's Wi-Fi addresses, to show on the host's screen. */
    public static List<String> localIps() {
        List<String> out = new ArrayList<>();
        try {
            for (NetworkInterface ni : Collections.list(NetworkInterface.getNetworkInterfaces())) {
                if (!ni.isUp() || ni.isLoopback()) continue;
                for (InetAddress a : Collections.list(ni.getInetAddresses())) {
                    if (a instanceof Inet4Address && a.isSiteLocalAddress()) out.add(a.getHostAddress());
                }
            }
        } catch (Exception ignored) { }
        return out;
    }
}
