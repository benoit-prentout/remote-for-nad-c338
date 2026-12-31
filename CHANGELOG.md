# Changelog

## 0.3.0

**The remote now also runs on computers.** Same front panel, same volume limit, free and without ads.

| Your device | File to download |
|---|---|
| Android 8 or newer | `Remote-for-NAD-C-338-0.3.0.apk` |
| Windows 10 or 11 (64-bit) | `Remote-for-NAD-C-338-0.3.0-windows.msi` |
| Mac with Apple silicon, macOS 13 or newer | `Remote-for-NAD-C-338-0.3.0-mac-arm64.dmg` |
| Debian, Ubuntu, Mint (64-bit) | `Remote-for-NAD-C-338-0.3.0-linux.deb` |
| Other Linux (64-bit) | `Remote-for-NAD-C-338-0.3.0-linux.tar.gz`: unpack it, then start `bin/Remote for NAD C 338` |

The Windows app was tested with a real C 338. **The Mac and Linux apps start, but have not been tried with an amp yet:** [tell us how it goes](https://github.com/benoit-prentout/remote-for-nad-c338/issues).

**On a computer**

- Turn the knob with the mouse, use the wheel over it, or the up and down arrow keys. M mutes, Escape leaves the menu.
- The wheel and a held key raise the volume slowly, so that it never leaps. Turning it down is immediate.
- The apps are not signed with a paid certificate, so the system warns you the first time:
  - Windows: **More info**, then **Run anyway**. On some Windows 11 computers, Smart App Control blocks unsigned apps altogether.
  - Mac: open the app once, then go to System Settings > Privacy & Security and choose **Open Anyway**. Also allow access to the local network, or the amp cannot be found.

**On Android**

- **New name: Remote for NAD C 338**, formerly Remote for NAD amps, because the C 338 is the only amp it supports. It installs over 0.2.1 and keeps your settings.
- With a keyboard or a mouse: the wheel works over the knob, and the selected button is outlined.

## 0.2.1

**The app has a new name: Remote for NAD amps**, formerly NAD Open Remote. It is unrelated to the OpenRemote IoT platform, and the old name suggested otherwise.

> **Coming from 0.1.x: this installs as a new app.** Uninstall the old NAD Open Remote afterwards, so that the two do not both control the amp. Your settings start afresh; the app normally finds your amp by itself. Later updates will install normally.

This is also the first version you can install with everything announced for 0.2.0, which was published without its APK: the front-panel design, two source layouts, three finishes, and more reliable volume, connection and search. See the 0.2.0 section of [CHANGELOG.md](https://github.com/benoit-prentout/remote-for-nad-c338/blob/main/CHANGELOG.md) for the full list.

Used with an amp other than the C 338? [Tell us how it behaves](https://github.com/benoit-prentout/remote-for-nad-c338/issues/new?template=amp-report.yml).

## 0.2.0

Published without an APK: install 0.2.1 instead.

The remote now looks and works like the front panel of the amp.

**New**

- New main screen: display with seven-segment volume, domed buttons, smooth volume knob, power light (blue when on, amber in standby).
- Two source layouts, in MENU > Sources: tap the names in the display (default), or one button per source.
- Three finishes, graphite, pure black and light, plus automatic. They replace the six themes.
- Full-screen menu. A light on the MENU button tells you when a new version is available.
- Landscape and tablet layouts, larger touch targets, and spoken names and states for screen readers.
- New icon.

**Fixed**

- Quick volume changes could reach the amp in the wrong order and leave it at an older volume.
- With the volume already above your limit, the app showed the limit instead of the real volume. It now shows the real volume, and never raises it further.
- Volume commands waiting during a connection loss are dropped instead of being sent later.
- After choosing another amp, the previous connection could come back by itself, or stay open on the amp for a while.
- The search for an amp kept running after leaving the app, and could scan the mobile network or a VPN. It now covers Wi-Fi and Ethernet only, while the app is on screen.
- The check for updates runs once a day at most, even when it fails.
- After a connection loss, volume buttons wait for the amp's current volume instead of starting from the old one.
- A lost connection is shown after 2.5 seconds; it could take 6.
- Stopping the background volume buttons from the notification also turns the switch off in the app.
- The background notification follows the language chosen in the app.

**Good to know**

- New permission: network state, used to find which connection is Wi-Fi or Ethernet. Android grants it without asking.
- Dracula and the wallpaper-based colors are gone.
