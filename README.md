# GlassLauncher

A feature-packed, extremely customisable Android launcher — **Apple-style glass out of the box**,
with one-tap presets for other phone looks. Free, open source (MIT), no ads, no tracking, no accounts.

![GlassLauncher](assets/screenshot.png)

## Presets — they behave like the real phones
- **Apple Glass** (default) — like an iPhone: **every app on your home pages**, glass dock,
  squircle icons. Swipe left past the last page for the **App Library** (auto categories,
  Suggestions, A–Z list). Swipe down anywhere for **Search**. No swipe-up drawer.
  Long-press empty space → Edit for jiggle mode (tap − to remove from Home).
- **Samsung One UI** — favourites-only Home, **swipe up** for the Apps screen with
  **Finder search** at the top and horizontal app pages. Swipe down for notifications.
- **Redmi HyperOS** — favourites Home, swipe up for the drawer with search + categories.
- **Google Pixel** — At a Glance, favourites + suggested apps, **working Google search bar
  above the dock** (real multicolour G, type + submit to Google, mic = Google voice
  search, camera = Google Lens), swipe up for alphabetical all-apps with search at the top.
- **OnePlus OxygenOS** — favourites Home, swipe up categorised drawer, **swipe right
  for Shelf** (battery, frequent/recent apps, shortcuts).
- **Oppo ColorOS** — drawer mode by default (swipe up for all apps), or switch on
  "all apps on home" for ColorOS standard mode.

Applying a preset asks: **keep my layout** (look + behaviour only) or **rebuild like
this phone** (Home reset to that phone's default). Presets are original layout/behaviour
approximations — no copied proprietary icons, wallpapers or assets. Every detail stays
tweakable after applying one, and you can save your own presets.

## Features
- Home pages (swipe), glass dock, page dots, drag to reorder (long-press then drag)
- Folders with rename, mini previews, add/remove apps
- Real Android widgets (host, bind, configure, resize, remove) — long-press empty space → Add widget
- App Library / Apps screen / drawer per preset (above), search apps, contacts, web, settings
- Search apps, contacts (optional permission), web, and launcher settings
- App shortcuts on long-press, plus App info / Uninstall / Hide / Rename / Custom icon
- Icon packs (Nova/ADW `appfilter.xml` format), icon shapes (squircle/rounded/circle/square/teardrop)
- Icons rendered at the right size with the correct adaptive-icon safe zone — nothing cropped or zoomed
- Grid columns/rows, dock count, icon & label size, font scale, labels on/off
- Themes (system/light/dark), accent colours, dock glass opacity & radius
- Wallpaper picker, dim, blur overlay; animation speed; clock styles; search-bar styles
- Gestures follow the preset (swipe up drawer, swipe down Search or notifications), optional double-tap to lock
- Long-press menus are compact popups near the icon, never full-screen sheets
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
