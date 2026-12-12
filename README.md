# Indexium Launcher

Indexium is a minimal Android home-screen launcher built around search. Everything is laid out
bottom-up, so the things you use most sit under your thumb: the newest history entry is at the
bottom, the app drawer starts at A at the bottom, and a search bar with a round button is always at
the bottom of the screen. It is written from scratch in Kotlin with Jetpack Compose (Material 3).

Package: `com.psyberition.indexium` · Android 8.0 (API 26) or newer.

## Pages

| Page | What it is | Round button |
|---|---|---|
| **History** (home) | Recently launched apps, contacts and shortcuts, newest at the bottom. Typing searches everything (apps, plus contacts and shortcuts when enabled). | Tap: app drawer. Hold: Settings |
| **App drawer** | Every installed app, A to Z. Typing searches apps. | Back to History |
| **Settings** | Everything below, with its own search. | Back to History |
| **Credits & Info** | Version, package and open-source credits. | Back to Settings |

Pressing Home returns to History and clears the search.

## Features

**Search**
- One search bar on every page; matches app names, your own tags and (optionally) contacts and app
  shortcuts. Name matches rank above tag-only matches.
  Make and manage tags in Settings > Search > Tags, and tap apps in the drawer to add them to a tag.
- A **search apps bar** replaces the favorites dock while you type: tap a browser, YouTube, the Play
  Store, Maps, Spotify and so on to run your query there. You choose which apps appear and which one
  is the default search. The magnifier opens the top result, or searches in the default app when
  nothing matches.

**Favorites dock**
- Pin apps, contacts and shortcuts above the search bar. Choose an icon-only look or equal-width cards,
  reorder with Move left / Move right, and optionally hide favorites from History.

**History**
- Records launches from search, the drawer and contact actions: newest first, de-duplicated, capped
  at 50 entries, stored only on the device. Reset it or remove single entries any time.

**Contacts and shortcuts** (both off by default)
- Contacts ask for the contacts permission only when you switch them on. A tap opens a small contact
  card with call (direct call or dialer), message, email and Open in Contacts. Cards take a pastel
  color from the contact's photo.
- App shortcuts (for example chats inside an app) work when Indexium is your default launcher, which
  is an Android restriction.
- **Links** merge an app, shortcut or custom URL into a contact until you unlink it.

**Apps**
- Long-press menu: rename (kept per app and profile), edit tags, add to favorites, App info and
  Uninstall.
- Indexium hides itself from its own lists.

**Look and layout**
- **Icon packs** (ADW, Nova, Apex and Go style packs), icon shapes (circle, square, squircle, rounded,
  teardrop, random), a force-shape option, large icons and colored cards.
- **Surface styles**: For you (Material You colors from your wallpaper, following system dark mode;
  Android 12+ only, and the default there), Amoled, Dark (the default on older Android), Transparent, Light and Flashbang, applied to the search bar, Settings
  cards, dialogs and menus. Optional compact search bar.
- **Single column** mode: one card per row everywhere, including Settings. It starts on when the
  screen's smallest width divided by the font size is under 400 (so small screens, or larger text on
  a wider screen, start with one column) and off otherwise, until you choose. In two-column mode a card with no
  neighbor stretches to full width.
- **Left-handed** mode mirrors the layout; right-handed is the default.
- **Force portrait** (on by default).
- **Wallpaper** section in Settings: open the system wallpaper picker, or choose a photo from your
  gallery and set it on Home, Lock or both.
- **System** section in Settings: set the default launcher, **Reload app** (fully restart Indexium,
  handy for debugging), **Factory reset** (erase all customization, history, favorites, tags and
  settings, after a confirmation) and Info and Credits.
- Each settings row with a description has a small info button, on the side opposite its switch or icon.

**Updates (GitHub build)**
- The GitHub build checks this repository's releases and links to the download. See below.

## Install

1. Download `indexium-X.Y.Z.apk` from the [latest release](https://github.com/PSYberition/indexium-launcher/releases/latest).
2. Open it on your phone and allow installs from your browser or file manager if Android asks.
3. Press Home and choose **Indexium Launcher**, or set it under Settings > Apps > Default apps > Home app.

To go back to your old launcher, change the Home app there again, then uninstall Indexium.

### Updating

The GitHub build checks for a new release at most once a day while you use the launcher (turn this off
under Settings > **Auto-check for updates**), and you can check by hand with **Check for updates** in
Settings, which also shows the installed version. When a newer release exists, a small card appears
with the version and release notes. **Download** opens the new APK in your browser; download it and
install it from there, the same way as the first install. **Later** hides that version until a newer
one appears. Indexium never downloads or installs updates itself and doesn't ask for permission to
install apps.

Updates only install over the same signing key. An APK you build yourself is signed with your own
key, so it cannot update over a release build (uninstall first, and the other way round).

A future Play Store build is built without the update check: it has no update code and no update
screens, and Play delivers its updates.

## Build from source

Needs JDK 17 or newer and the Android SDK (compile SDK 37).

```
 app/build/outputs/apk/github/debug/
./gradlew assemblePlayDebug        # APK without the update check
./gradlew testGithubDebugUnitTest  # unit tests
```

There are two product flavors in a `distribution` dimension. `github` includes the update check
(`app/src/github`); `play` has a no-op stub behind the `AppUpdater` interface (`app/src/play`), so
shared code never touches updater classes. Both use the same application id.

Release builds of the `github` flavor are signed with a keystore whose path comes from
`sideload.keystore` in `local.properties` or the `INDEXIUM_SIDELOAD_KEYSTORE` environment variable;
without one they fall back to debug signing.

## Credits

Made by PSYberition. Indexium uses these open-source libraries:

- AndroidX Jetpack Compose (UI, Foundation, Material 3), Apache License 2.0
- AndroidX Core KTX, Activity, Lifecycle, Apache License 2.0
- Kotlin and kotlinx.coroutines, Apache License 2.0
- Material Symbols icons (search, menu, back), Apache License 2.0

## License

Indexium Launcher is licensed under the [GNU General Public License v3.0](LICENSE) (GPL-3.0-only).
