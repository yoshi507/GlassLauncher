# Changelog

## v1.0.0 — 2026-12-23
Icons fixed: right size, nothing cut off. Adaptive icons were being zoomed ~36% and
cropped (Android already expands adaptive layers by 25% internally; v0.2.0 expanded
the bounds again). Layers are now drawn with exactly the correct safe-zone inset and
clipped to the chosen shape, legacy icons are inset so square artwork is not sliced,
and non-square icons are fitted instead of stretched/cropped. Preset icon sizes now
fit their grids (Apple/Samsung 56dp, Redmi/OnePlus/Oppo 54dp, Pixel 52dp in its
5-column grid), dock icons are smaller than home icons, icon size is capped so
neighbours never touch, and labels get the full cell width (2 lines in the drawer /
App Library / folders). Existing installs shrink to the corrected size automatically
on update. Installs over v0.2.0 (same signing key).

## v0.2.0 — 2026-12-23
Presets now behave like the actual phones, not just look like them. Apple Glass: every app on
home pages, App Library (auto categories + A–Z) past the last page, swipe down for Search,
jiggle edit mode, no swipe-up drawer. Samsung One UI: favourites-only home, swipe up to the
Apps screen with Finder search and horizontal pages. Redmi HyperOS / OnePlus OxygenOS:
favourites home + categorised swipe-up drawer (OnePlus also gets Shelf on swipe right).
Google Pixel: At a Glance, bottom search bar, suggested apps, alphabetical all-apps.
Oppo ColorOS: drawer mode, or standard all-apps-on-home. Applying a preset offers
"keep my layout" or "rebuild like this phone". The long-press app menu is now a compact
popup anchored near the icon (max 60% of screen height, scrolls) instead of a near
full-screen sheet; folder/widget/home menus and pickers are capped the same way.

## v0.1.0 — 2026-12-22
First release. Apple Glass look out of the box; Samsung One UI, Redmi HyperOS, Google Pixel,
OnePlus OxygenOS and Oppo ColorOS presets; home pages, dock, folders, real widgets, app drawer
with search/categories/frequent/recent, icon packs, hidden apps, rename/custom icons, badges,
gestures, backup/restore, and deep customisation of grid, icons, dock, theme, accent, wallpaper
dim/blur overlay, animations and fonts.
