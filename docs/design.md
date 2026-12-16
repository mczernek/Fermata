# DashCinema design

The app is a **hub**: every streaming service has its own top-level tile, TV and the local
media are grouped. It looks the same on the phone and in the car (Android Auto), the car layout
only fits everything on one screen. Mockups: https://claude.ai/artifact/My6MWVMqn3we4iE6qV8RyG

Rules for changes:
- Do not add functionality as part of design work (no "continue watching", no recommendations).
- Keep one look for the phone and the car. Car-only differences: no section titles, tiles sized
  to fill the screen, no chevrons.
- Verify every visual change with screenshots: emulator (portrait and landscape) and the DHU.

## Colors

Two modes with the same tokens: dark in `fermata/src/main/res/values/dashcinema_colors.xml` (night
teal ground, cream text, the colors of the app icon) and light in
`fermata/src/main/res/values-notnight/dashcinema_colors.xml` (warm paper ground, night teal text).
Orange is the active state in both. The names come from the dark mode: `dc_cream` is the **text**
color, i.e. dark in the light mode.

| Token | Dark | Light | Use |
|---|---|---|---|
| `dc_ground` | `#0A1417` | `#F6F2E9` | Background |
| `dc_bar` | `#0F1D21` | `#EFE9DC` | Tool bar, nav bar |
| `dc_surface` | `#15252B` | `#E9E3D6` | Round buttons, pills, menus, tab row |
| `dc_surface_high` | `#1A2C33` | `#DED7C8` | Raised surfaces |
| `dc_card` | `#122127` | `#FFFFFF` | List and settings cards |
| `dc_line` | `#24383F` | `#CFC8B8` | Outlines, list item borders |
| `dc_cream` | `#F3EEE4` | `#0F1D21` | Text, focus outline |
| `dc_muted` | `#A9BCBF` | `#4F6266` | Section titles, hints, inactive controls |
| `dc_orange` | `#F2A65A` | `#C2660F` | Active state: selected tab, seek bar, progress, ripple |
| `dc_panel` | `#EB0A1417` | `#F2FFFFFF` | The floating nav panel |

The same in both modes:

- `dc_on_tile`: icons and text on the colored tiles.
- `dc_video_*`: what is shown over a full screen video is always dark: the Exit full screen pill and,
  over our own video, the control panel and the floating nav panel. Next to the list (split view) the
  two panels have the colors of the mode. Menus and dialogs always have them.
- `dc_logo_box`: the box of a channel logo, many logos are white.

`dc_tv_accent` is the TV color of thin lines and icons on the background, darker in the light mode.

A new color needs a value in both files, unless it's meant to be the same in both modes. Code must
get the colors from the context of its UI, never from the application: the phone and the car may
have different modes.

Each service has its own color: solid for its tile (the same in both modes), a dim variant for group rows.

| Service | Color | Dim (dark) | Dim (light) |
|---|---|---|---|
| YouTube | `#FF5A4F` | | |
| Disney+ | `#6F8FFF` | | |
| CANAL+ online | `#B08CFF` | | |
| TVP VOD | `#FF7FB0` | | |
| player.pl | `#FFC94D` | | |
| Prime Video | `#00A8E1` | | |
| Web browser | `#4CB6F5` | `#0F2A3A` | `#D3EAF9` |
| TV | `#2BC4A0` | `#10302B` | `#CFEFE7` |
| My media | `#F2A65A` | `#2C2213` | `#FBE5CB` |
| Other addons, Voice | `#C9E46A` | `#252B12` | `#EAF3C9` |

A new streaming addon needs a color here and a mapping in `ServiceArt.serviceColor()` (used by the
home tiles and the media card).

## Typography

- **Barlow Condensed Bold**: the wordmark only ("Dash" cream, "Cinema" orange).
- **Plus Jakarta Sans** (400/600/800): everything else. Tile titles and selected tabs are
  ExtraBold, section titles ExtraBold, uppercase, letter-spaced.
- Fonts are bundled in `res/font/`, licenses (OFL) in `fonts/`.

## Theme

`AppTheme.DashCinema` in `res/values/theme_dashcinema.xml`, `THEME_DASHCINEMA` in
`MainActivityPrefs`, the default for both the phone and the car. Other themes stay selectable in
Settings. The phone and the car have separate settings:

| Option | Mode |
|---|---|
| **DashCinema (auto)** (`THEME_DASHCINEMA`, default) | Follows the phone, in the car Android Auto (day/night) |
| **DashCinema (light)**, **DashCinema (dark)** | Always light or dark |
| Light, Day/Night | Light, follows the system |
| All the others | Dark |

`NightMode` decides it. The mode is the `uiMode` of the UI's context, so the `-notnight` resources
and the dark or light scheme of the web pages (`prefers-color-scheme`) follow it. An unknown mode is
dark.

When the mode changes, the UI is created again on the same screen
(`MainActivityDelegate.updateNightMode`). It's postponed until it doesn't interrupt anything
(`isNightModePostponed`, checked every 2 s): while a video is shown in full screen or our own one next
to the list, while the keyboard, a menu or a dialog is open, on the screens that can't be restored by
their id (`NightMode.isRestorable`: forms like Add playlist, the file picker, About), and while a car
app is covered by the "Open in another car app" hint. While the phone app is in the background, nothing
is checked: the switch is made when the app is opened again (`FermataActivity.isInBackground`), because
a stopped activity has already saved its state and would come back on Home. Until then the whole UI
keeps the old mode: its context has a fixed `uiMode`, so never mix it with the colors of the new one.

Android's own darkening (`android:forceDarkAllowed`) stays off: it would darken the light palette after
a few switches. Check at least two switches in a row, in both directions.

The web pages are moved to the new UI, not loaded again, on the phone and in the car, also when
another screen is shown (`MainActivityFragment.isKeptOnRecreate`): a filled web form stays, a playing
YouTube video goes on and a paused one stays paused.

In the full screen car apps the change is reported by `Session.onCarConfigurationChanged`, and
`CarDisplay` replaces the UI on the same display. A split screen app is created again by Android Auto.
That can't be postponed: an open form is lost there and the default screen is shown.

To check both modes without a car: `CarDisplayPreviewActivity` with `--ez dark true|false`, also
while it's running (`-f 0x20000000`), and `adb shell cmd uimode night yes|no` for the phone.
`--ez suspend true` covers the running car app with the hint.

## Home (`CarHomeFragment`)

A `RecyclerView` grid, used on the phone and in the car:

1. Wordmark header with round **Settings** and **Menu** buttons on the right.
2. **Streaming** — one tile per addon from `me.aap.fermata.addon.web.*`: solid service color,
   dark icon top-left, dark ExtraBold title bottom-left, 22–24dp corners.
3. **TV and your media** — group rows (TV, My media, Web browser): dim background, colored rounded icon box,
   cream title, subtitle, chevron (phone only). TV = `TvAddon`, My media = Folders, Web browser = `WebBrowserAddon` (not a streaming
   service, so it's not a tile).
4. **More** — small rows for other fragment addons and Voice (only if there are any).

Columns: 2 on the phone (group rows full width), 4 when the width is ≥ 600dp (all the group rows
share one row).
In the car and on wide, short screens (landscape) the tiles are sized to fill the screen and the
section titles are hidden. There the services are balanced between the rows, so every row is full
(5 services: 3 + 2, never 4 + 1); very wide screens (width ≥ 2.4 × height) take up to 5 in a row.
Focus (D-pad/rotary) shows a cream outline.

**Playing badge**: in the car, the tile of a service that is playing shows a dark (`dc_ground`)
pill top-right with an orange play icon and "Playing" in cream (`R.id.home_tile_badge`). The state
is the shared car session of the service (`CarSessions`), checked every 2 s while Home is shown.

In the car only the tiles chosen in Settings -> **Android Auto home screen** (on the phone, a top
level item right after Interface) are shown: a checkbox per addon tile, My media and Voice
(`MainActivityPrefs.carHomeItemPref()`, all on by default). The car home reloads as soon as they
change. The phone home always shows everything.

About and Exit are in the Menu; Settings is both in the header and in the Menu.

## Navigation

- No bottom navigation bar on the phone (`MainActivityDelegate.isNavBarHidden()`): Home, TV and
  My media are on Home, Settings and Menu are in the Home header and the floating nav panel.
  In the car the bar (**Home, TV, My media, Menu**, `NavBarMediator`) is shown only if the car
  home is disabled. The nav bar position/size settings are only in the Android Auto settings.
- The app starts on Home. Home button and Back from a top-level screen go to Home; Back on Home
  exits (press twice).
- **My media** = Folders / Favorites / Playlists with a tab row on top (`MediaTabsView`); the
  selected tab is an orange pill, the "My media" nav item stays selected for all three.
- Floating nav panel (Home/Back/Menu, `NavPanel`): translucent `dc_panel` pill with a `dc_line` outline.
  In a top corner it is placed below the screen header (`R.id.dc_header`: Home, TV, Settings),
  so it never covers the title, back or the header buttons. In the full screen car apps the
  top end position is to the left of Android Auto's round Menu button, the headers also leave
  that corner free (`FermataActivity.getTopEndInsetDp`).

## Android Auto's navigation panel (safe area)

In the full screen car apps the surface covers the whole screen, also under Android Auto's own
navigation panel (since Android Auto 18), that may be on any edge, and under the side panel of the
split screen. `CarInsets` gets the covered edges from the visible area reported by Android Auto,
`CarDisplayHost` applies them to the whole UI:

- **Everything but a full screen video** (tiles, lists, pages, the floating nav panel, the control
  panel, menus) is inside the safe area, nothing is under the panel. The area under the panel has the
  background color of the theme.
- **Full screen video** (our own player and the sites) is never under the panel, but it's centered on
  the whole screen, not on the safe area: the opposite edge gets the same inset, on black. A panel on
  the side doesn't make a 16:9 video smaller on a wide screen. Next to a split screen pane (more than
  a quarter of the screen) the video is centered in the remaining part.
- Android Auto's round Menu button is not a part of the panel: it fades out, so the content stays
  below it and doesn't move when it appears (only the top end corner of the headers is left free).

Never assume a side of the panel. To check a screen without a car, emulate the panel with the
`left`, `top`, `right` and `bottom` extras of `CarDisplayPreviewActivity` (debug build).

## Car sessions

One session per service in the car (`CarSessions`, `WebSession`): all the car apps (DashCinema,
the split screen app of a service and its full screen app) share the page of a service. It is
created by the first car app that opens the service, and moved (with its full screen state) to the
car app where the service is opened next. The others show a hint for that service until
it is opened there again: a `dc_ground` screen "Open in another car app" (cream, ExtraBold) with
"Tap to continue here" (`dc_muted`), tap moves the session back. Opening a split screen app covers
the whole full screen app with the same hint (`CarDisplay.suspend()`; Android Auto moves it to the
small pane, and closing it doesn't work: Android Auto opens it again), and pauses its service, if
it's another one. Tap, or opening the full screen app from the app list, continues there. The
media card opens the car app shown last. Sessions
are destroyed 15 s after the last car app is gone. The phone UI keeps its own pages.

With **Handoff to the previous media app** and **Handoff when leaving Fermata in the car** (Settings
-> Playback, both off by default), leaving Fermata's car screens with nothing to resume hands
playback back to the media app that played before Fermata. Switching
between Fermata's own car apps doesn't count as leaving (`MediaSessionCallback.onCarScreenLeft`),
and a web page playing through the session counts as Fermata playing.

The video of the media we play ourselves (My media, TV) is shown in the car app where it has
been started (`MediaSessionCallback.preferVideoView`, `VideoTargets`): each car app has its own
video view, and the one of the app where a channel or video was tapped gets the video, also after
its surface is recreated. The other car apps stay on their list instead of an empty video screen.
Tapping the playing item in another car app moves the video there. The car always comes before
the phone.

## Media card (`ServiceArt`)

Android Auto's media card (the big tile and the small widget under the app) and the notification
show the artwork of the media session. It tells which service is playing, in the colors of its
home tile: a square in the service color with its dark (`dc_on_tile`) icon in the middle (YouTube,
Disney+, ..., the web browser). TV shows the channel logo on a `dc_logo_box` rounded box on
the TV color (the TV icon if there is no logo). My media keeps the cover of the file, the My media
art (orange, folder) without one.

The web pages (streaming services other than YouTube, the web browser) don't play through a media
engine: when a page starts playing (`MediaHook`), the session shows it
(`MediaSessionCallback.externalStarted`: the page title, the service name, play/pause/stop that
control the page) until our own playback starts or the page is closed. The session keeps
offering the play-from-media-id/search/URI actions meanwhile, so a TV channel or file can still be
started from Android Auto's browse UI or by voice.

## Screen header (`DcViews`)

TV and Settings have no tool bar; they use `DcViews.header()`: an optional round back button,
a Barlow Condensed title (34sp, 28sp with the back button) and actions on the right (round 48dp
icon buttons or pill buttons on `dc_surface`). Chips: 48dp pills, the selected one filled with the
section color. Anything tappable is at least 48dp and shows the cream focus outline.

## TV (`TvFragment`)

- Header: **TV** + **Add playlist** pill (teal plus). Below it a chip row of the playlists; the
  selected (remembered) or the first playlist is opened directly, the list of playlists is never
  shown. Long press on a chip: Edit / Delete (centered dialog). Back from a playlist goes Home.
- Inside a group: the header shows the group name with a back button, no chips.
- Channels are cards (`MediaItemView.setCardStyle`): `dc_card` background, 18dp corners, a 56dp
  icon box (the logo on `dc_logo_box`, or the default icon on a color picked by the name),
  ExtraBold title, `dc_tv_text` subtitle (hidden when empty), `dc_tv_accent` EPG progress. The playing
  channel has the `dc_tv_dim` background.
- Car: the chips are next to the title, the channels are a grid of tiles (`setForcedGrid`), only
  the name and the progress. The visible height is divided into whole rows
  (`MediaItemListView.getTileHeight`), so no row is cut under the header.
- No empty list: without playlists a hint is shown under the header.

## Settings (`SettingsFragment`)

Header with the title of the current section (back button inside a section). Rows are cards
(`AppTheme.DashCinema.PreferenceStyle`, `dc_pref_item_bg`): `dc_card`, 18dp corners, 16dp side
margins, ExtraBold 17sp titles, `dc_muted` subtitles, orange controls.

## Menus and dialogs

There are no small popups. All overlay menus (Menu, context menu, tool and control menus) and the
dialogs built on them are centered, up to 560dp wide, with 24dp corners, 60dp rows and a dimmed
backdrop (`dc_scrim`, tap outside closes). Dialog buttons are at least 56dp tall.

## Player

Full screen video of a web site (all the streaming addons and the Web browser) has no overlay of
ours: no control panel, no title, no navigation panel. The site's player has its own controls
(quality, captions, ...) and gets all the touches; Back or its own button leaves the full screen.
The player's button is easy to miss, so the only overlay is an **Exit full screen** pill
(`ExitFullScreenButton`) in the top start corner of the content area (12dp margin; the top end is
Android Auto's Menu button in the car, the bottom is the player's seek bar): the dark NavPanel
look in both modes (`dc_video_panel`, `dc_video_line`), cream (`dc_video_text`) back arrow and ExtraBold 16sp label, 48dp tall.
It appears when the full screen starts and on every touch or key (the touch that shows it still goes
to the player), and fades out after 4 s. Tap does the same as Back: back to the page.
The DashCinema control panel and the navigation panel are only for the media we play ourselves
(My media, TV).
The control panel (bottom media controls) is never shown on the page of a streaming service or the
Web browser, not even while its media plays through our media session (YouTube): the site has its
own player (`MainActivityFragment.isControlPanelHidden()`, true for `WebBrowserFragment`).

In the full screen car apps Android Auto reports only how far a finger has moved, not where it
is, so a drag can't grab the site's seek bar. A horizontal drag over the full screen YouTube
video seeks it instead, like its seek bar: across the whole screen is the whole video, and the
video follows the finger while it moves (`CarDisplay`, `DragSeek`). Other drags are passed on to
the page, starting at the center of the screen.

Only one stream plays at a time (`ExclusivePlayback`), on the phone and in the car: when a page
of a service (or the Web browser) starts playing sound, the pages of all the other services and
the media session (My media, TV, YouTube) are paused; when the media session starts, all the
pages are paused, except the one it plays (YouTube). The pages report it with a script added to
every frame (`MediaHook`); muted previews do not count. Nothing is resumed automatically.

YouTube always uses the player's own controls and full screen (the player's full screen button,
so YouTube lays the video out), so upstream's "Use YouTube's controls in full screen" option is not
offered. A video enters full screen by itself only on a watch page (`/watch`, not search results or
Shorts) and only while YouTube is on screen (Settings: **Open videos in full screen**). The last
unfinished video is resumed when YouTube opens again, e.g. after the car was switched off
(**Resume last video**, on by default); a car screen opens it paused, and only if it was left within the set time.
YouTube's **Pause when leaving the screen** (off by default in the Android Auto build) pauses it when the
YouTube screen is left.

Video keeps its aspect ratio. VLC doesn't report the video layout for streams: the surface gets
the ratio of the video track, 16:9 until the track is known.

Theme-driven: orange seek bar progress, cream thumb, orange loading/stream progress.

## Android Auto app icons

Each full screen car app (`*CarService`, the FS mirror) uses the icon of its projection
counterpart with a full screen badge (`car_app_fs_badge`): two diagonal arrows, dark on a white
disc with a dark ring, bottom-right inside the visible circle. The icons are `*_fs` adaptive icons
in `fermata/src/auto/res/drawable`.

## Not restyled yet

List rows of My media (only the theme colors/fonts apply), the control panel layout.
