# nw-a100-optimize

[日本語](README.md) | English

Scripts and a custom home app that slim down a Sony Walkman NW-A100 series into a dedicated music player. No root is needed: everything is changed from a PC over ADB.

<img src="docs/home.gif" width="300" alt="Home screen with a spinning record">

## Before you start

- This is a personal project and is not affiliated with Sony Corporation.
- It has been tested on a single NW-A100 series unit (firmware 4.06.00, Android 9).
- It removes apps, so use it at your own risk. Removed apps can be brought back with `restore.ps1`, and a factory reset returns the unit to its original state.
- The internet connection is cut off completely. Wi-Fi is turned off and apps that depend on the network are removed, so streaming, buying music and the Play Store are no longer available. Copy your music from a PC over USB.
- Airplane mode is not needed. The Walkman has no cellular radio, so with Wi-Fi off there is no way onto a network. Bluetooth is left on, so wireless headphones keep working.

## What it does

| Item | Details |
|---|---|
| Removes 44 unneeded apps | Google Play services, Play Store, Chrome, YouTube, mora, Headphones Connect (only a download stub), the store demo, log collection, printing, live wallpapers, text-to-speech and more. See [`uninstall.txt`](uninstall.txt) for the full list. Apps are removed with `pm uninstall --user 0`, so they stay on the system partition and can be restored |
| Cuts off the internet | Turns Wi-Fi off without using airplane mode. It also stops Wi-Fi from turning itself back on near saved networks, and turns off the "always-on scanning" that looks for Wi-Fi and Bluetooth signals for location even while those radios are off |
| Turns NFC off | Stops an unused feature from running in the background |
| Compiles 15 apps ahead of time | Switches the stock music player, Sound settings, Settings, SystemUI and others from the factory "quicken" mode to "speed". See [`compile.txt`](compile.txt) |
| Custom home app | A home screen with just four icons: no search bar, no widgets |

## Results (measured on the author's unit)

| Item | Before | After |
|---|---|---|
| Stock music player launch time (cold start, average of 3) | about 2.7 s | about 2.0 s |
| CPU use of Play Store background work (at diagnosis) | 46% | 0% (removed) |
| CPU use, screen on, idle on the home screen (all 4 cores) | 1.3–1.4% | 1.0% |
| CPU use, screen on, playing on the home screen | 1.8% | 1.1% |
| CPU use, screen on, playing on the player screen | 1.5% | 1.4% |
| Free memory | about 2.8 GB | about 3.0 GB |

Playback with the screen off was already light, at about 0.5% CPU. Battery life was not measured: the unit's fuel gauge cannot read current, which makes short comparisons unreliable. The "before" figures were taken after running `restore.ps1`, so Google services were in a freshly reset state.

## Setup

### Requirements

- A Windows PC (PowerShell)
- [Android SDK Platform-Tools](https://developer.android.com/tools/releases/platform-tools), with `adb` on your PATH
- USB debugging turned on (tap "Build number" seven times in the device's About screen to reveal Developer options)

### Apply

1. Download `home.apk` from [Releases](../../releases) and put it in the `home` folder (or build it yourself, see below).
2. If you signed in with a Google account, turn off "Find My Device" first (Settings → Security & location → Advanced → Device admin apps). While it is active, Google Play services cannot be removed.
3. Connect the Walkman over USB and run:
   ```powershell
   powershell -ExecutionPolicy Bypass -File apply.ps1
   ```
4. When it finishes, reboot with `adb reboot`.

On the first run, the script saves the unit's current app state to `before_disabled_packages.txt` and `before_enabled_packages.txt`, which `restore.ps1` uses later.

### Restore

```powershell
powershell -ExecutionPolicy Bypass -File restore.ps1
```

This brings back the removed apps, undoes the ahead-of-time compilation, restores the Wi-Fi and NFC settings and removes the custom home app. The wallpaper is not restored; pick one again in Settings.

## Custom home app (`home/`)

- Only four icons: Sound adjustment, NC/Ambient sound settings, Music and Settings.
- The wallpaper is a record, drawn in code. Home, recents and the lock screen share it.
- The record label matches the body colour. The app reads `vendor.body_color` and uses the same colour the stock music player uses for that body.

  | Value | Body colour | Label colour |
  |---|---|---|
  | 4 | Orange | `#FF8157` |
  | 5 | Red | `#FF4046` |
  | 7 | Blue | `#ADCCCC` |
  | 9 | Green | `#CCC18F` |
  | 0, 12, others | Black and others | White |

- While music is playing, the record spins at 33⅓ rpm. It is drawn at 24 frames per second, like film, and slows to a stop over 0.5 s when you pause.
- While spinning it uses about 7.2% CPU across all four cores (13.5% at 60 fps). When still, it uses about 1%, and it draws nothing while the screen is off or another app is in front.
- The recents screen comes from the stock Launcher3, so Launcher3 is not removed.

### Build

The app is built with the Android SDK tools alone, without Gradle.

- JDK 11 (`javac` and `jar` on your PATH)
- Android SDK build-tools 29.0.3 and platform android-28, installed under `%LOCALAPPDATA%\Android\Sdk`
- The debug signing key `%USERPROFILE%\.android\debug.keystore` (Android Studio creates it the first time it runs)

```powershell
powershell -ExecutionPolicy Bypass -File home\build.ps1
```

## License

[MIT](LICENSE)
