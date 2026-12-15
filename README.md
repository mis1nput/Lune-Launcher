# Lune

A minimal, list-style Android home launcher. Free, no subscription, no ads, no tracking,
no internet permission. About 70 KB.

<p align="center">
  <img src="docs/screenshots/home.png" width="200" alt="Home screen with a widget and pinned apps">
  <img src="docs/screenshots/drawer.png" width="200" alt="App drawer with A–Z scrubber">
  <img src="docs/screenshots/themed.png" width="200" alt="Mint theme with themed icons">
  <img src="docs/screenshots/settings.png" width="200" alt="Lune settings">
</p>

## Features

- **Home screen:** big clock and date, up to 10 pinned apps as a clean text list, widgets
- **App drawer:** swipe up; the keyboard opens straight into search, an A–Z strip on the
  right jumps through the list, and Enter launches the top result. Your last few apps
  sit at the top
- **Smart search:** finds apps by initials ("gm" → Google Maps), with typos ("gmial"),
  or by skipped letters ("sptfy"), ignores accents, and ranks apps you open often higher.
  When nothing matches, search the web or the Play Store instead
- **Widgets:** add any widget, drag to resize, reorder, remove. A divider line shows how
  much room is left, so widgets never push your apps off screen
- **Themes:** 7 color themes (Lune, Ember, Mint, Rose, Ocean, Mono, Paper)
- **Icons:** system, circle, squircle, rounded square, themed (Android 13-style monochrome),
  no icons, or any ADW/Nova-format icon pack
- **Clock:** size, font, color, position, 12/24-hour, seconds, date style; tapping the
  clock or the date can open any app
- **App names:** choose the font and size
- **Gestures:** swipe up for apps, swipe down for notifications, long-press for menus,
  swipe left or right to open an app you choose, double-tap empty space to lock (Android 9+)
- **Rename apps:** long-press → Rename. Search still finds the original name
- **Backup and restore:** save all Lune settings to a file and load them on another phone
  (widgets stay behind, since Android ties them to one install)
- Hide apps from the list (search still finds them)

Requires Android 6.0+ (tested on Android 17).

## Install

Download the APK from Releases, then either open it on your phone or:

```
adb install lune.apk
```

Press Home and choose Lune, or set it under Settings → Apps → Default apps → Home app.
Long-press empty space on the home screen for **Lune settings**.

## Build

No Gradle needed. On Debian/Ubuntu:

```
sudo apt install aapt apksigner dalvik-exchange android-sdk-platform-23 zipalign openjdk-17-jdk
LUNE_KS_PASS=choose-a-password ./build.sh
```

The APK lands in `bin/lune.apk`. The first build creates `lune.keystore` for signing;
keep it private and backed up, since updates must be signed with the same key.

## Layout

```
src/dev/lune/launcher/
  MainActivity.java      home screen, drawer, widgets, settings
  IconProvider.java      icon styles and icon pack loading
  LuneDialog.java        themed menu dialogs
  LuneTheme.java         color themes
  AlphabetScrubber.java  the A–Z strip
  Widgets.java           widget host with long-press support
  AppEntry.java          one app in the list
  Search.java            search ranking (initials, typos, usage)
  LockService.java       accessibility service for double-tap to lock
tools/testpack/          a tiny icon pack used to test icon-pack support
```

## Permissions

- `EXPAND_STATUS_BAR` for swipe-down-for-notifications
- `REQUEST_DELETE_PACKAGES` for "Uninstall" in the app menu (Android still asks you to confirm)
- An optional accessibility service, used only for double-tap to lock. It is off until you
  turn it on, receives no screen content, and can do nothing except lock the screen

## Credits

Built with [Claude](https://claude.ai) by Anthropic, which wrote and tested the code
alongside the project's author.

## License

MIT
