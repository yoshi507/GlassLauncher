# GlassLauncher

A feature-packed, extremely customisable Android launcher — **Apple-style glass out of the box**,
with one-tap presets for other phone looks. Free, open source (MIT), no ads, no tracking, no accounts.

![GlassLauncher](assets/screenshot.png)

## Presets
- **Apple Glass** (default) — glass dock, squircle icons, clean pages, big clock
- **Samsung One UI** — roomy grid, rounded-square icons, top search
- **Redmi HyperOS** — colourful squircle, compact grid, minimal dock
- **Google Pixel** — circle icons, At a Glance, bottom pill search
- **OnePlus OxygenOS** — clean, fast animations, top search
- **Oppo ColorOS** — soft rounded icons, airy spacing, glass dock

Presets are original layout/style approximations — no copied proprietary icons, wallpapers or assets.
Every detail stays tweakable after applying one, and you can save your own presets.

## Features
- Home pages (swipe), glass dock, page dots, drag to reorder (long-press then drag)
- Folders with rename, mini previews, add/remove apps
- Real Android widgets (host, bind, configure, resize, remove) — long-press empty space → Add widget
- App drawer: alphabetical, search, categories, Frequent, Recent
- Search apps, contacts (optional permission), web, and launcher settings
- App shortcuts on long-press, plus App info / Uninstall / Hide / Rename / Custom icon
- Icon packs (Nova/ADW `appfilter.xml` format), icon shapes (squircle/rounded/circle/square/teardrop)
- Grid columns/rows, dock count, icon & label size, font scale, labels on/off
- Themes (system/light/dark), accent colours, dock glass opacity & radius
- Wallpaper picker, dim, blur overlay; animation speed; clock styles; search-bar styles
- Gestures: swipe up for drawer, swipe down for notifications, optional double-tap to lock
- Notification badges (optional notification access — counts only)
- Hidden apps, lock layout, backup/restore as JSON (settings + layout + folders + presets)
- Layouts persist across restarts and app installs/uninstalls are handled automatically

## Install
Download the APK from [Releases](https://github.com/yoshi507/GlassLauncher/releases), install it,
open GlassLauncher and tap **Set as default launcher**. Android 8.0+ (API 26+).

## Privacy
Everything stays on your phone. Optional permissions are explained in-app: notification access
only counts badges, accessibility only locks the screen on double-tap (it does not read screen
content), contacts only powers search results you type.

## Build
JDK 17 + Android SDK 35: `./gradlew testDebugUnitTest assembleDebug`.
Release builds are signed with a stable key (secrets in CI; the build fails rather than
falling back to a throwaway key).

## Licence
MIT
