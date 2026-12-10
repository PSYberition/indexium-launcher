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
