# Indexium Launcher

A minimal Android home-screen launcher, written from scratch in Kotlin with Jetpack Compose (Material 3).

**v0** is just an app list: a scrolling, alphabetical list of every launchable app (across all
profiles), with icon and label. Tap a row to open the app. There is no settings menu. The list is
meant to become the app drawer inside a larger home layout later.

## Layout

| Path | Purpose |
|---|---|
| `app/.../MainActivity.kt` | HOME activity (MAIN + HOME + DEFAULT + LAUNCHER); edge-to-edge; back does nothing |
| `app/.../data/AppEntry.kt` | One launchable app (label, component, user/profile) and the alphabetical sort |
| `app/.../data/AppRepository.kt` | Data layer: loads apps via `LauncherApps`, refreshes on package changes, icon cache |
| `app/.../ui/AppListViewModel.kt` | ViewModel exposing the app list |
| `app/.../ui/AppList.kt` | `AppList` composable (LazyColumn of icon + label rows) |
| `app/.../ui/Theme.kt` | Dark theme, deep navy background, white labels |

## Build

Needs JDK 17+ and the Android SDK (compile SDK 37).

```
./gradlew assembleDebug
```

The debug APK is written to `app/build/outputs/apk/debug/app-debug.apk`.

## Install and test

1. Sideload the debug APK (`adb install app-debug.apk`, or open it on the phone).
2. Press Home and choose **Indexium Launcher**, or set it under Settings > Apps > Default apps > Home app.
3. To go back to your old launcher, change the Home app there again, then uninstall Indexium.

## Search, contacts and links (0.4.0)

- Typing in the bottom pill filters apps (prefix matches first). Two optional sources, both **off by
  default** under Settings > Search:
  - **Contacts** asks for `READ_CONTACTS` only when switched on. Tapping a contact opens a mini contact
    card (call and message per number, email, linked items, Open in Contacts).
  - **App shortcuts** reads dynamic, manifest, pinned and cached shortcuts through
    `LauncherApps.getShortcuts` (Discord DMs are cached shortcuts). Android only allows this for the
    default home app.
- **Links** merge things into one contact until unlinked: long-press a contact for "Link app or
  contact", or long-press an app or shortcut for "Link to contact". Linked shortcuts and secondary
  contacts are hidden from results; linked apps stay in the app list. "Custom link…" takes a label plus a
  URL / deep link and/or an app to open it with. Links are stored in SharedPreferences (`links_json`).
- Titles take up to three lines; a row's two cards share the taller card's height.

Unit tests (`./gradlew testDebugUnitTest`) cover the search filter, the link rules and the row grouping.
