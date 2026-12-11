# Changelog

## 0.9.0

**Self-updating**
- New GitHub build flavor that checks this repository's latest release, shows a small prompt with the
  version and release notes, downloads the APK and installs it through Android's package installer.
- Checks at most once every 24 hours in the background; **Check for updates** and **Auto-check for
  updates** (on by default) are in Settings, and the check row shows the installed version.
- If Android hasn't yet allowed Indexium to install apps, the update sends you to that settings screen.
- New Play flavor without any updater code, install permission or update UI.
- Release builds are signed with a stable key so updates install in place.

**Since 0.7.7 (0.8.x)**
- Single column mode applies to history, search results, the drawer and Settings. It defaults on for
  screens under 400dp wide and off for larger ones, until you choose.
- In two-column mode a lone card stretches to full width, everywhere.
- Right-aligned by default, with a **Left-handed** toggle that mirrors the layout.
- Force portrait option (on by default).
- Wallpaper section in Settings: system picker, or pick a photo and set Home, Lock or both.
- More space between the search bar and the bar above it; the search apps bar follows favorites order.
- Removed the Pix credit row; the icon pack picker now ends with a small Pix suggestion.

## Earlier

- 0.7.x: new adaptive launcher icon with a themed (monochrome) layer; split grid-and-cog drawer
  button; search apps menu, bar and picker; contact card colors from photos; direct calling.
- 0.6.x: rename, tags, adaptive card corners, favorites dock, surface styles, colored cards,
  exclude-favorites option.
- 0.5.x: history, optional contacts and shortcuts search, links.
