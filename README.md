<p align="center"><img src="docs/icon.png" width="96" alt="Block Battle icon"></p>

# Block Battle

A blocky first-person game: walk around a pixel-art block world, blast waves of cartoon robots
(they burst into little cubes) and stack blocks to build cover. Every 5th wave brings a boss robot.
Made to be friendly for young players: easy mode, slow robot shots you can dodge, aim help and hearts that refill.

![Block Battle screenshot](docs/screenshot.png)

## Maps

Pick a map on the menu with the arrow buttons (controller: LB / RB, keyboard: M). You start at your base at one end;
the robots come from their base at the other end and find their way through doors, alleys and tunnels.

| Map | What it is |
|---|---|
| Meadow | rolling hills and trees, a new shape every game |
| Sand Town | desert town with tunnels, a long middle street, arches, rooftops and painted A and B zones |
| Container Docks | sunset port with stacked shipping containers, a crane, a warehouse robot base and a metal catwalk |
| Snow Fort | stone fort on snowy hills with four gates, walls and stairs to climb, corner towers and falling snow |
| Old Village | cobbled streets, tiled roofs, a church bell tower, market stalls and a fountain in the square |

## Install on an Android phone

1. On the phone, open **[the latest release](../../releases/latest)** and tap **BlockBattle.apk** to download it.
2. Open the downloaded file. If the phone asks, allow your browser to *install unknown apps*.
3. Tap **Install**, then open **Block Battle** from the home screen.

Direct download link: `https://github.com/roslimukhriz207-ai/block-battle/releases/latest/download/BlockBattle.apk`

To update, download and install the newest release the same way; it replaces the old one.

## Play in a browser instead

Open **https://roslimukhriz207-ai.github.io/block-battle/**. In Chrome on Android, use the menu > **Install app**
(or **Add to Home screen**) to get an icon that also works offline.

## Controls

| | Phone | Controller | TV remote | Keyboard + mouse |
|---|---|---|---|---|
| Walk | left thumb (drag) | left stick | ▲ ▼ | W A S D |
| Look / turn | right thumb (drag) | right stick | ◀ ▶ | mouse |
| Blast | FIRE (hold, slide to aim) | RT / R1 | OK | left click |
| Build a block | BUILD | LT / L1 | red or 1 | right click / E |
| Jump | JUMP | A | green or 2 | Space |
| Pause | II or phone Back | Start | Back or 0 | Esc |

A Bluetooth game controller paired with the phone also works inside the app.

## How this repo works

- `web/` is the whole game: one `index.html` plus three.js, a pixel font and icons. It runs offline.
- `android/` wraps `web/` into an Android app with [Capacitor](https://capacitorjs.com/).
- Every push to `main` makes GitHub build a new APK (`.github/workflows/android.yml`) and put it on the
  Releases page, and update the web version on GitHub Pages (`.github/workflows/pages.yml`).
- The app's signing key lives in the repo's Actions secrets (`BB_KEYSTORE_BASE64`, `BB_KEYSTORE_PASSWORD`),
  so every build is signed the same way and updates install over the old version. Keep those secrets.

## Credits

- [three.js](https://threejs.org/) r128, MIT licence.
- [Press Start 2P](https://fonts.google.com/specimen/Press+Start+2P) font by CodeMan38, SIL Open Font Licence 1.1.
- All textures, robots, sounds and the icon are drawn in code for this game.
