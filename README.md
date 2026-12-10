# Indexium Launcher

A minimal Android home-screen launcher, written from scratch in Kotlin with Jetpack Compose (Material 3).

The launcher has four pages, all over the wallpaper with the same bottom-up, two-column card grid
(item 1 bottom-right, outer icons, fixed-height cards with titles up to two lines) and a bottom
search pill with a round button:

| Page | What it is | Round button |
|---|---|---|
| **History** (home) | Recently launched apps, contacts and shortcuts, newest at the bottom right. The search does the full search (apps, plus contacts and shortcuts when enabled) and replaces the history while you type. | Tap: app drawer. Long-press: Settings |
| **App drawer** | Every app, A at the bottom right. Searches apps only. | Back to History (so does system Back) |
| **Settings** | Reload, default launcher, icon pack / size / shape, contacts and shortcuts search, about. Own search. | Back to History |
| **Credits & Info** | Version, package id, licenses. | Back to Settings |

Pressing Home (or coming back to the launcher) returns to History and clears the search.

## Layout

| Path | Purpose |
|---|---|
| `app/.../MainActivity.kt` | HOME activity (MAIN + HOME + DEFAULT + LAUNCHER); edge-to-edge; back does nothing |
| `app/.../data/AppEntry.kt` | One launchable app (label, component, user/profile) and the alphabetical sort |
| `app/.../data/AppRepository.kt` | Data layer: loads apps via `LauncherApps`, refreshes on package changes, icon cache |
| `app/.../ui/AppListViewModel.kt` | ViewModel: apps, search sources, links, launch history |
| `app/.../ui/LauncherPages.kt` | History page and app drawer |
| `app/.../data/History.kt` | Launch-history rules (record, dedupe, cap, link folding) and its store |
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

## 0.7.7: split grid + cog drawer button icon

- Replaced the round drawer/Settings button icon with PSY's split design: a 3x3 grid of rounded squares (upper-left) and an 8-tooth cog (lower-right), separated by a transparent 45-degree band.

## 0.7.6: two-tone icon fix

- Fixed the icon's two-tone look: the 42% alpha now sits on each path (`strokeAlpha`/`fillAlpha`) instead of an unsupported group alpha that Android ignored.

## 0.7.5: new launcher icon

- **Launcher icon**: the placeholder lines are replaced by the Indexium mark (two lambdas with
  yin-yang dots). It ships as an adaptive icon with a pastel blue background (#B2C4FF), a two-tone
  foreground (#1B1B1F with a 42% layer) and a monochrome layer that keeps the two-tone alpha for
  Android 13+ themed icons. `ic_launcher` and `ic_launcher_round` live in `mipmap-anydpi-v26`.

## 0.7.4: search apps menu, contact card colours, direct calling, support link

- **Search apps menu**: long-pressing an icon in the search apps bar (History and the app drawer)
  opens a right-aligned menu with Remove from search, Set as default search (hidden for the current
  default), Search apps settings… (opens the Search apps picker) and App info. Removing the default
  falls back to the Google app, then the first enabled app.
- **Contact card colours** (Colored cards): a contact with its own photo gets a light pastel from
  the photo (Palette: light vibrant, then vibrant, dominant, light muted, muted, mixed halfway with
  white) and a dark label. A contact without a photo uses the current surface style. A contact whose
  picture is a linked app's icon keeps that app's card colour.
- **Direct calling**: the contact card's call button places the call (ACTION_CALL) instead of only
  filling in the dialer. CALL_PHONE is asked for on first use; if it is denied, the dialer opens with
  the number filled in. The call is started in a new task, so hanging up returns to Indexium.
- **Support / Donate**: a row on Credits & Info opens https://github.com/sponsors/PSYberition, and
  `.github/FUNDING.yml` adds GitHub's Sponsor button (shown once the repo is public).

## 0.7.3: icon pack in the search apps bar, default music app, search bar corners

- **Icon pack in the search apps bar**: search app icons go through the same pipeline as the grid
  and the dock (icon pack, shape, Force shape, Large icons, Colored cards). The icon pack is looked
  up by the app's launcher component, the same one the drawer uses.
- **Default music app**: if the APP_MUSIC default resolves to the system resolver/chooser or to
  nothing, the first installed known music app that is a search app is used instead (Spotify,
  YouTube Music, Apple Music, Tidal, Deezer, Amazon Music, SoundCloud, Pandora, Poweramp). The
  default browser check ignores resolver/chooser results too. Upgrading from 0.7.2 runs a one-time
  migration that turns the default music app on and leaves the other choices alone.
- **Search bar corners**: the search pill and its round button use the cards' corner radii (20dp
  outer, 6dp inner between them) instead of fully rounded outer corners, in both normal and Compact
  modes. The dock and the search apps bar already used the card corners.

## 0.7.2: named search apps only, choose which search apps are shown

- **No unnamed search apps**: search targets whose label is blank or just their package or component
  name (for example "com.xxx.yyy") are dropped, and so are apps with no launcher activity.
- **Search apps** (Settings > Search): a dialog with a toggle per available search app. Only the
  enabled ones appear in the search apps bar and in the Default search picker.
- **Conservative defaults**: on first setup only the default browser, the default music app, the
  Google app, YouTube and the Play Store are on (when they are search apps). Everything else, and
  any search app installed later, starts off. If the default search app is turned off, the default
  falls back to the Google app, then the first enabled app. With none enabled, the bar is hidden and
  the magnifier only opens the top result.

## 0.7.1: split icon redrawn, app-only search with a search apps bar

- **History's round button**: redrawn after PSY's sketch, with no enclosing circle. A 2x2 grid of
  squares sits top-left (tap: app drawer), a diagonal divider runs from bottom-left to top-right,
  and a cog in the bottom-right (hold: Settings) is cut by the divider.
- **App searches only**: the built-in web providers and the long-press search menu are gone. Search
  targets are installed apps that handle a web or in-app search, plus Play Store, Google Maps,
  YouTube and Spotify when installed, one entry per app with its own icon and label.
- **Search apps bar**: while the pill has text, on History and in the drawer, it replaces the
  favorites dock in the same unblurred spot and layout, default app first. Tapping an app runs the
  query there and clears the search; more apps than fit scroll sideways.
- **Magnifier**: tap opens the top result, or searches in the default search app when nothing
  matches. Settings > Search > Default search lists only these apps (Google app by default; old
  web-provider choices are mapped to their app).

## 0.7.0: magnifier search button, split drawer/settings icon, right-aligned menus

- **Round button while typing**: once the search pill has text, the round button turns into a
  magnifier. Tap opens the top result, or runs a web search with the default provider when nothing
  matches (History and the drawer). In the settings search it opens the top matching setting.
  Long-press the magnifier for a right-aligned list of search options, the default first. Whitespace
  alone doesn't count as typing. The magnifier on the left of the search pill is gone.
- **Default search** (Settings > Search) picks the provider or app used for web searches: Google
  (default), DuckDuckGo, Bing, Brave, YouTube, Wikipedia, Google Maps, Play Store, and installed apps
  that handle a web search (shown with their own icons).
- **History's round button** shows a circle split diagonally: a small app grid (tap: drawer) and a
  small cog (hold: Settings).
- **Right-aligned**: context menu rows and titles, and Settings section headers.

## 0.6.3: tighter search bar gap, Exclude favorites

- **Search bar gap**: the gap between the search pill and its round button is now 6dp, the same as
  the spacing between grid cards (it was 12dp). The outer side margins stay 12dp.
- **Settings > History**: "Show favorites in history" is now **Exclude favorites**, and it is on by
  default. On hides favorites from the History page; off lists them. A value saved in 0.6.2 is
  carried over inverted, so History shows the same items as before. Both History rows have short
  descriptions: Reset history is "Clear recent items", Exclude favorites is "Hide dock items here".

## 0.6.2: favorites hidden from History, grouped search bar corners, surface styles

- **Favorites in History**: by default, items in the favorites dock are hidden from the History
  page. They are still recorded, so removing a favorite puts it back where it belongs in history,
  and search results always include favorites. **Settings > History > Show favorites in history**
  (off by default) lists them again.
- **Search bar corners**: the search pill and its round button are one block, like neighbouring
  grid cards. The outer corners stay fully rounded; the two corners facing each other are small
  (6dp). Same on every page and in both pill sizes.
- **Search icon**: the magnifier in the pill is now 24dp, the same as the glyph in the round button
  (it was 22dp). Padding and spacing are unchanged.
- **Surface style** (new Settings > Appearance section, dialog picker): **Amoled** (solid black),
  **Dark** (the previous translucent black at 35%, default), **Transparent** (no fill, faint
  outline), **Light** (translucent white) and **Flashbang** (solid white). It applies to the search
  pill and its button, the Settings cards, dialogs and long-press menus, and the contact card.
  Dialogs were a near-opaque dark (#16161A at 88%) before, so in Dark they are now more
  see-through. On Light and Flashbang, text and icons turn dark. App, contact and shortcut cards
  and the dock icons are not affected.

## 0.6.1: renamed-app search, History settings, larger search bar, Colored cards

- **Renamed apps**: search matches only the custom name, not the original. Add the original as a tag
  to find it by that.
- **Settings > History** (new section): **Reset history** asks for confirmation, then clears the
  History page. Favorites, tags and custom names are kept.
- **Search bar**: by default the pill and its round button are as tall as the grid cards (normal or
  large icons). **Settings > General > Compact search bar** (off by default) brings back the 52dp size.
- **Colored cards** (Settings > Icons, off by default): fills each card with the icon's background
  color, with a dark label (white on dark cards), and gives the dock its equal-card look. "Full card"
  is gone from Icon shape, so the shape still applies to the icon: e.g. Circle puts a circle icon on
  the colored card. With System default the icon is the glyph only, as Full card was. If "Full card"
  was saved as the shape, Colored cards is turned on and the shape becomes System default.

## 0.6.0: rename, tags, adaptive corners, favorites dock

- **Rename** (app long-press menu): a custom name, kept per app and profile. It is used everywhere
  (drawer, history, dock, link picker) and the alphabetical order. Search matches only the name shown (since 0.6.1);
  add the original name as a tag if you want to find it that way. "Reset to original" clears it.
- **Tags** (app long-press menu > Edit tags): your own tags, none by default. Search in History and the
  drawer matches tags as well as names, so tagging apps "work" makes typing "work" list them. Name
  matches are ranked above tag-only matches.
- **Indexium hides itself** from its own drawer, history, search, link picker and dock.
- **Adaptive corners**: touching cards form one block, so only the block's outer corners are large (20dp);
  corners next to another card are small (6dp). They are worked out from each card's row, column and
  neighbours, so they change live with search, history and the drawer. Settings sections use the same
  rule, one block per section.
- **Favorites dock** (History page, above the search pill, not blurred): "Add to favorites" / "Remove from
  favorites" on app, contact and shortcut menus. Up to 5 or 6 fit (fewer with Large icons). Default look:
  icon-only, with the outer icons lined up with the grid's outer-column icons and the rest spaced
  evenly. Full card look: equal filled cards across the grid width with the same adaptive corners.
  Long-press a dock item for Move left / Move right and the usual menu.

## History, search, contacts and links (0.5.0)

- **History** records every launch from the history search, the drawer and the contact card's
  actions (call, message, email, Open in Contacts, linked chips). It is saved locally
  (`history` in SharedPreferences), newest first, capped at 50 and deduplicated: relaunching moves an
  item to the front. Shortcuts and secondary contacts linked to a contact count as that contact (also
  for entries recorded before the link was made); apps always stay apps. Items that can't be found
  right now (uninstalled apps, contacts or shortcuts switched off) are skipped. Long-press an item for
  the usual menu plus **Remove from history**.
- The history search matches apps, plus two optional sources, both **off by default** under
  Settings > Search:
  - **Contacts** asks for `READ_CONTACTS` only when switched on. Tapping a contact opens a mini contact
    card (call and message per number, email, linked items, Open in Contacts).
  - **App shortcuts** reads dynamic, manifest, pinned and cached shortcuts through
    `LauncherApps.getShortcuts` (Discord DMs are cached shortcuts). Android only allows this for the
    default home app.
- **Links** merge things into one contact until unlinked. Linking an app is done from the contact side
  (long-press a contact, "Link app or contact"); a shortcut's long-press menu can also link it to a
  contact. Linked shortcuts and secondary contacts are hidden from results; linked apps stay in the app
  list. "Custom link…" takes a label plus a URL / deep link and/or an app to open it with. Links are
  stored in SharedPreferences (`links_json`).
- An app's long-press menu has **App info** and **Uninstall** (system uninstall prompt; hidden for
  system apps and for Indexium itself).
- Card titles take at most two lines, then an ellipsis. Every card has one fixed height (two title lines
  or the icon, whichever is taller, so Large icons make taller cards).

Unit tests (`./gradlew testDebugUnitTest`) cover the search filter, the link rules, the history rules
and the row grouping.
