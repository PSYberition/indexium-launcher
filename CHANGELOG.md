# Changelog

## 1.0.0

- First stable release. No changes from 0.9.8 beyond the version.

## 0.9.8

- **Updates** moved into Settings > **System**, between Replay tutorial and Info and Credits.
- The update prompt with the **Download** button now appears at the bottom of the screen, just
  above the search bar and the favorites dock, instead of at the top. It stays above the keyboard,
  and its buttons move to the left in left-handed mode.
- The **Support / Donate** link to GitHub Sponsors is now on the Credits page.

## 0.9.7

- New: **tag editor**. Settings > Search > **Tags** lists your tags (and from an app's **Edit tags**
  there is a **Manage tags** button). Make a new tag, rename it with the pencil, or delete it with
  the bin (it asks first and doesn't touch the apps). Search still finds an app by any of its tags.
- Tap a tag to edit it: the app drawer opens in edit mode with a bar above the search field showing
  the tag, how many apps are in it and **Done**. Tap an app to add it to the tag and tap it again to
  take it out. Apps in the tag shrink slightly and get an outline in your Material You colour with a
  small check, like selecting photos in Google Photos (no animation when Remove animations is on).
  Back, Done or the check button leave edit mode. A new tag goes straight into editing.
- The first time you open the tag editor, a three-card tutorial explains it (with Skip).
- Tags you made before keep working; a tag now stays even when no app has it.
## 0.9.6

- In the app drawer, holding the round back button beside the search bar now opens Settings, just
  like holding the round button on the History page. The button looks the same.
- The basics tutorial's Favorites card now has a **Choose favorites** button. It opens a list of your
  apps; tap one to add it to your favorites, tap it again to remove it, then Done to go back to the
  tutorial. When an icon pack is installed, the card also offers **Choose icon pack**.
- Tablets and unfolded foldables (smallest width 600dp or more) now start with **Large icons** on.
  If you have already chosen an icon size or changed another icon option, your choice stays.
- Fixed: a shortcut from the Contacts app (for example a person's card added from Contacts) now
  folds into that person's contact card when the full name matches, instead of showing up as a
  separate card. It doesn't appear as a Call or Message option, and unlinking it sticks.

## 0.9.5

- New: the Call and Message buttons on a contact card work like Android's. If the person has
  more than one way to be called or messaged (for example Messages and WhatsApp), a sheet lets you
  pick an app with **Just once** or **Always**. Always becomes the default for every contact. With
  only one way, the button just works as before.
- New: calling and messaging shortcuts that apps publish for a person (a WhatsApp or Signal chat, a
  "Call Jane" shortcut) are now folded into that person's contact card automatically when the name
  clearly matches, so they no longer clutter History and search. Unlink one and it stays unlinked.
  Needs Contacts and App shortcuts turned on.
- New: **Launcher defaults** in Settings, just below System, shows the default app for Call and
  Message. Change it or clear it so Indexium asks again. Factory reset clears it too.
- **Max history** is now a number you type (1 to 100), with a **Default** button that goes back to
  what fits your screen. Settings shows how many that is.
- The basics tutorial has a new "Search more" card that suggests turning on Contacts and App
  shortcuts, with buttons to do it right there.
- Fixed: App info from the app drawer's menu (and from the search apps bar) no longer sends you back
  to the home screen. You return to the drawer where you were.

## 0.9.4

- New: a short basics tutorial on first launch. Five quick cards explain searching, the app
  drawer, long-pressing an app for its menu, favorites and where Settings is. Every card has a
  Skip button, and Back closes it too. You can see it again with **Replay tutorial** in
  Settings > System. If you already use Indexium, updating won't show it.
- Fixed: uninstalling an app from the app drawer's menu no longer sends you back to the home
  screen. You stay in the drawer where you were, whether you confirm or cancel the uninstall.

## 0.9.3

- Icon packs load much faster. Indexium now only looks up icons for the apps you have installed, and
  remembers the pack between launches, so switching packs and starting the launcher no longer wait on
  thousands of icons. Your current icons stay on screen until the new set is ready, and the icon pack
  list opens right away.
- The History page now shows as many entries as fit on your screen and no longer scrolls. **Max history**
  in Settings lets you pick a higher number (10 to 100); History scrolls only when that number is more
  than fits. It adapts to your font size, one or two columns, and the favorites bar.
- Smoother motion: an app whose menu is open shrinks slightly with an accent border from your Material You
  colors, tapping an app gives a quick press and bounce as it opens, search results glide to their new
  places, and the app drawer's cards animate in when it opens. Everything respects the system animation
  settings and stays still when animations are removed.

## 0.9.2

- Settings info buttons now sit on the side opposite the row's switch or icon, so mirrored
  two-column cards mirror their info buttons too.
- New **System** section at the top of Settings, where Info and Credits used to be. It holds
  **Default launcher**, **Reload app** (a full restart of Indexium, replacing "Reload apps"),
  **Factory reset** (asks first, then erases all settings, history, favorites, tags, renames, links
  and search apps and restarts as a fresh install) and **Info and Credits**.

## 0.9.1

- The update check no longer downloads or installs updates. The update card's **Download** button opens
  the new APK in your browser, and you install it from there. The permission to install apps is gone.
- Settings rows show only their title, which can wrap to two lines. A small info button opens the
  full description, so large font sizes no longer cut descriptions off. Rows that show a current
  value (such as the version or the chosen icon pack) keep that line.
- Single column now starts on when the screen width divided by the font size is under 400, so large
  system fonts get one column too.
- New **For you** surface style with Material You colors from your wallpaper, following system dark
  mode. It is available on Android 12+ and the default there until you pick a style; an existing
  choice is kept.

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
