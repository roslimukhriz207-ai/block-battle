package io.github.roslimukhriz207ai.blockbattle;

import android.content.Context;
import android.net.wifi.WifiManager;
import android.os.Build;
import com.getcapacitor.JSArray;
import com.getcapacitor.JSObject;
import com.getcapacitor.PermissionState;
import com.getcapacitor.Plugin;
import com.getcapacitor.PluginCall;
import com.getcapacitor.PluginMethod;
import com.getcapacitor.annotation.CapacitorPlugin;
import com.getcapacitor.annotation.Permission;
import com.getcapacitor.annotation.PermissionCallback;

/**
 * The game's bridge to {@link LanCore}: lets the game (web/index.html) host a game or join one on the same Wi-Fi.
 * In the game it is window.Capacitor.Plugins.LanNet.
 */
@CapacitorPlugin(
    name = "LanNet",
    permissions = { @Permission(strings = { "android.permission.ACCESS_LOCAL_NETWORK" }, alias = "localNetwork") }
)
public class LanNetPlugin extends Plugin implements LanCore.Listener {
    private LanCore core;
    private WifiManager.MulticastLock lock;

    @Override
    public void load() { core = new LanCore(this); }

    /** Android 17 and newer ask the player once before an app may talk to other phones on the Wi-Fi. */
    @PluginMethod
    public void permission(PluginCall call) {
        if (Build.VERSION.SDK_INT < 37 || getPermissionState("localNetwork") == PermissionState.GRANTED) { granted(call, true); return; }
        requestPermissionForAlias("localNetwork", call, "permissionDone");
    }

    @PermissionCallback
    private void permissionDone(PluginCall call) { granted(call, getPermissionState("localNetwork") == PermissionState.GRANTED); }

    private void granted(PluginCall call, boolean ok) { JSObject r = new JSObject(); r.put("granted", ok); call.resolve(r); }

    @PluginMethod
    public void host(PluginCall call) {
        try {
            core.startHost(LanCore.TCP_PORT);
            JSObject r = new JSObject(); r.put("ips", ips()); call.resolve(r);
        } catch (Exception e) { call.reject("could not host: " + e.getMessage()); }
    }

    @PluginMethod
    public void beacon(PluginCall call) { core.setBeacon(call.getString("info")); call.resolve(); }

    @PluginMethod
    public void join(PluginCall call) {
        String ip = call.getString("ip");
        if (ip == null) { call.reject("no address"); return; }
        core.join(ip, LanCore.TCP_PORT, err -> { if (err == null) call.resolve(); else call.reject(err); });
    }

    @PluginMethod(returnType = PluginMethod.RETURN_NONE)
    public void send(PluginCall call) { core.send(call.getInt("to", -1), call.getString("data")); }

    @PluginMethod
    public void kick(PluginCall call) { core.kick(call.getInt("id", -99)); call.resolve(); }

    @PluginMethod
    public void discover(PluginCall call) {
        if (call.getBoolean("on", true)) { holdLock(true); core.startDiscovery(); }
        else { core.stopDiscovery(); holdLock(false); }
        call.resolve();
    }

    @PluginMethod
    public void ips(PluginCall call) { JSObject r = new JSObject(); r.put("ips", ips()); call.resolve(r); }

    @PluginMethod
    public void stop(PluginCall call) { core.stopAll(); holdLock(false); call.resolve(); }

    @Override
    protected void handleOnDestroy() { core.stopAll(); holdLock(false); }

    private JSArray ips() { JSArray a = new JSArray(); for (String ip : LanCore.localIps()) a.put(ip); return a; }

    // phones ignore Wi-Fi "shouts" to save battery unless an app asks for them
    private void holdLock(boolean on) {
        try {
            if (on) {
                if (lock == null) {
                    WifiManager wm = (WifiManager) getContext().getApplicationContext().getSystemService(Context.WIFI_SERVICE);
                    if (wm == null) return;
                    lock = wm.createMulticastLock("blockbattle");
                    lock.setReferenceCounted(false);
                }
                if (!lock.isHeld()) lock.acquire();
            } else if (lock != null && lock.isHeld()) lock.release();
        } catch (Exception ignored) { }
    }

    // ---------- from LanCore (network threads) to the game ----------

    @Override
    public void onPeer(int id, boolean joined) { JSObject d = new JSObject(); d.put("id", id); d.put("ev", joined ? "join" : "leave"); notifyListeners("peer", d); }

    @Override
    public void onMessage(int from, String line) { JSObject d = new JSObject(); d.put("from", from); d.put("data", line); notifyListeners("msg", d); }

    @Override
    public void onClosed() { notifyListeners("closed", new JSObject()); }

    @Override
    public void onFound(String ip, String info) { JSObject d = new JSObject(); d.put("ip", ip); d.put("info", info); notifyListeners("found", d); }
}
