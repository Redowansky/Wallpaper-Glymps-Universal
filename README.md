# 🌄 Glymps

> A fresh wallpaper every time your screen turns on — on lock screen **and** home screen.

Glymps is a tiny Android app that brings back **Lock Glymps** from EvolutionX — the Evolver lockscreen feature that downloaded a new wallpaper and set it automatically every time the screen turned on.

The original lived inside EvolutionX's Settings + SystemUI, so it couldn't be ported to other ROMs. Glymps rebuilds it as a standalone app, so it runs on **any** Android phone, any ROM.

![Version](https://img.shields.io/badge/version-1.4.1-blue)
![Android](https://img.shields.io/badge/Android-8.0%2B-green)
![License](https://img.shields.io/badge/license-MIT-lightgrey)
![Source](https://img.shields.io/badge/wallpapers-Picsum-orange)

---

## ✨ What it does

- 📸 **Every screen-on / screen-off / unlock**, it downloads a fresh random photo from [Picsum Photos](https://picsum.photos/) and sets it as your wallpaper
- 🔒🏠 **Lock screen + home screen** — both, at once
- 📐 **Auto-sized for your phone** — it reads your screen resolution and asks Picsum for exactly that size (Moto Edge 50 Fusion: `1080×2400`, Redmi Note 7: `1080×2340`, …), so nothing is cropped or stretched
- 📶 **Wi-Fi only** (optional, on by default) — like the original
- ⏱️ **At most once every 30 seconds** — rapid lock/unlock won't spam downloads
- 🔋 **Wake lock during download** — the phone won't fall asleep mid-download when the screen is off
- 👢 **Starts on boot** — no need to open the app after a restart
- 🛡️ **Root optional** — on rooted phones (KernelSU) it can whitelist itself from Doze / background kills with one tap. No root needed otherwise.

## 📲 Install

1. Download **Glymps.apk** from the [latest release](../../releases/latest)
2. Install it (allow "Install unknown apps" if Android asks)
3. Open Glymps, leave **Enabled** on
4. Tap **Change wallpaper now** to test — both wallpapers should change within a few seconds
5. Tap **Allow background running (battery)** and allow it, so Android doesn't kill the service that listens for screen on/off
6. *Rooted phones only:* tap **Use root to whitelist (KernelSU)** and allow root — this exempts Glymps from Doze

Then just lock and unlock your phone. New photo every time. ✨

> **On mobile data?** Turn **Wi-Fi only** off — otherwise Glymps will skip every change while you're not on Wi-Fi. On unlimited data, a photo per wake is ~100–200 KB, nothing to worry about.

## ⚙️ Settings

| Setting | Default | What it does |
|---|---|---|
| Enabled | ✅ On | Master switch |
| Wi-Fi only | ✅ On | Only download on Wi-Fi, like the original Lock Glymps |
| Change wallpaper now | — | Download + apply one photo right now |
| Allow background running | — | Opens the battery-optimisation exemption screen |
| Use root to whitelist | — | `dumpsys deviceidle whitelist` + `RUN_IN_BACKGROUND allow` via `su` (KernelSU) |
| Status line | — | Shows the last change / skip / failure, with time and size — e.g. `changed at 03:27:10 — lock + home, 1080/2400, 180 KB` |

## 🧬 Where it came from

The feature this clones is **Lock Glymps** in EvolutionX 12.4 (Android 17, lavender build by maaaul28):

- Settings: `org.evolution.settings.fragments.themes.LockGlympsSettings` (`res/xml/lock_glymps_settings.xml`)
- Service: `com.android.systemui.lockglymps.LockGlympsService`
- Source options: *Random Wallpapers (Picsum) / Custom URL List / Local Folder (`/sdcard/Glymps`)*
- Change on: *Screen turns on / Screen turns off (recommended) / Timer based*
- Target: *Lock / Home / Both* · Wi-Fi only default on · Timer default 30 min · Cache 3 / 5 / 10 wallpapers

The wallpaper source was found by tearing the EvolutionX 12.4 lavender ROM apart and reading the URL out of SystemUI:

```
https://picsum.photos/<width>/<height>
```

Picsum returns a different random photo on every request, no API key needed. That's the whole "download fresh wallpapers" mechanism — the ROM itself only bundled 11 local wallpapers; the fresh ones came from Picsum.

## 🔨 Build it yourself

No Gradle — the manual no-Gradle flow (aapt2 → javac → d8 → zipalign → apksigner), same as the other apps in this family:

```bash
./build.sh
# → Glymps.apk (versionCode 4, versionName 1.3)
```

Needs JDK 17 + Android SDK (`platforms/android-34`, `build-tools/34.0.0`) — see `build.sh` for paths.

## 📜 Changelog

### v1.4 — 2026-11-27
- Timer option: **∞ Every 30 seconds — always** (changes even if you never lock the phone), or **1 / 5 / 30 / 60 / 120 minutes** as the minimum gap between changes. The timer runs in the background service, screen on/off still triggers a change too.

### v1.3 — 2026-11-27
- Auto-detect screen size: Picsum is now asked for your phone's exact resolution (Moto `1080×2400`, Redmi `1080×2340`), fixing the cropped/stretched 16:9 photo from v1.0–1.2
- Status line now shows the size used, e.g. `1080/2400`

### v1.2 — 2026-11-27
- Root mode: one-tap Doze whitelist via KernelSU (`dumpsys deviceidle whitelist` + `RUN_IN_BACKGROUND allow`)

### v1.1 — 2026-11-27
- Also change on **screen-off** (the original's recommended mode) + unlock, not just screen-on — the next wake already has a new photo
- Wake lock during download
- Battery-optimisation button
- Status line now records every screen event, even skips

### v1.0 — 2026-11-27
- First release: screen-on → Picsum `1080×1920` → lock + home, Wi-Fi only, 30 s throttle, boot receiver

## 📄 License

MIT — do what you want with it, just keep the notice.

---

Made with 🌶️ by [Redowan](https://github.com/Redowansky) & Pepper
