## This fork (mczernek)

This fork is published as **DashCinema** (`me.aap.fermata.mczernek.auto`): streaming, live TV and the web on the car screen, while parked. Icon: a dashboard gauge whose hub is a play button (`fermata_bg`, `fermata_s`, `fermata_l` drawables). Google Play listing assets and texts: `scripts/play-publish.mjs --set-listing`.
Personal build of Fermata for Android Auto, published to Google Play (internal testing track) as
`me.aap.fermata.mczernek.auto`. Fork-only changes live on the `mczernek` branch, rebased on top of
upstream `master`. The `master` branch is kept identical to upstream.

### Setting up a new machine
1. Install Android Studio (or the SDK command line tools) and JDK 17. In the SDK manager install
   **NDK 29.0.14206865** and **CMake 4.1.2** (the versions are defined in `gradle/libs.versions.toml`
   and `modules/whisper/build.gradle`).
2. Clone the fork and point the remotes at the fork and at upstream:
   ```bash
   git clone -b mczernek https://github.com/mczernek/Fermata.git
   cd Fermata
   git remote rename origin fork
   git remote add origin https://github.com/AndreyPavlenko/Fermata.git
   git fetch origin
   git branch --set-upstream-to=fork/mczernek mczernek
   git branch master origin/master   # master tracks upstream master
   ```
3. Copy the Google Play **upload key** from a safe place (password manager, encrypted backup -
   never commit it) to e.g. `~/Private/keys/Fermata/fermata.jks`. Its certificate is
   `CN=Michal Czernek`, SHA1 `E4:42:DC:BF:B1:AF:56:77:27:59:59:7F:1D:6D:E6:21:AB:2F:90:6C`.
4. Create `local.properties` in the project root (it's git-ignored):
   ```properties
   sdk.dir=/path/to/Android/sdk
   storeFile=/absolute/path/to/fermata.jks
   storePassword=...
   keyAlias=fermata
   keyPassword=...
   ```
   Do this **before** the first Gradle run. If `storeFile` is missing or doesn't point to an
   existing file, `settings.gradle` generates a new `res/fermata.jks` (`CN=Fermata`) and rewrites
   `local.properties` to use it - Google Play rejects bundles signed with that key.

### Building a release for Google Play
1. Bump `appVersionCode` (and `appVersionName` if needed) in `gradle/libs.versions.toml` - Play
   requires a new, higher version code for every upload.
2. Build the bundle. On macOS the native whisper build needs `ninja` from the SDK CMake on `PATH`:
   ```bash
   export PATH="$ANDROID_SDK_ROOT/cmake/4.1.2/bin:$PATH"
   ./gradlew bundleAutoRelease
   ```
   The bundle is `fermata/build/outputs/bundle/autoRelease/fermata-<version>-auto-release.aab`.
3. Check it's signed with the upload key (the SHA1 must match the one above):
   ```bash
   keytool -printcert -jarfile fermata/build/outputs/bundle/autoRelease/*.aab
   ```
4. Upload it in Play Console -> Fermata -> Testing -> Internal testing -> Create new release.

If the upload key is ever lost, it can be replaced in Play Console (Setup -> App signing ->
Request upload key reset); the app signing key itself is managed by Google.

### Fork changes
* Own application id (`APP_ID` in `build.gradle`), no `automotive` feature requirement, and fixes
  for content providers of on-demand feature modules, that crash Play installs.
* Car home screen with large tiles instead of the bottom navigation bar (Settings -> Interface ->
  Android Auto -> Home screen with tiles).
* "Fermata Full Screen" Android Auto app, showing the Fermata UI on the whole car screen.
  These apps are listed only, because `<uses name="template" />` is re-enabled in
  `fermata/src/auto/res/xml/automotive_app_desc.xml` (upstream disabled it, as it may conflict
  with the media service since AA 17.3). Android Auto must have "Unknown sources" enabled in its
  developer settings to list them.
* "Youtube Full Screen", "Disney+ Full Screen", "CANAL+ online Full Screen", "TVP VOD Full Screen", "player.pl Full Screen", "Prime Video Full Screen", "TV Full Screen" and "Web browser Full Screen" Android Auto
  apps - the same full screen UI, opened on another initial screen (`YoutubeCarService`,
  `DisneyCarService`, `CanalPlusCarService`, `TvpVodCarService`, `PlayerPlCarService`, `PrimeVideoCarService`, `TvCarService`, `WebBrowserCarService`). They are navigation apps, so they
  get the whole screen. All of them share one UI, so switching between them keeps the state. Home
  always opens the home screen with tiles. Android Auto requires an action strip, so it only has
  Menu (and Pan, for scrolling). In the split screen, tap the app icon in the Android Auto rail to get back to the
  full screen. The `web` and `tv` modules are delivered at install time, so they are always
  available.
* "Youtube", "Disney+", "CANAL+ online", "TVP VOD", "player.pl", "Prime Video", "TV" and "Web browser" Android Auto apps - the regular, projection based versions
  (not navigation apps), shown in the split screen like Fermata itself
  (`YoutubeCarActivityService`, `DisneyCarActivityService`, `CanalPlusCarActivityService`, `TvpVodCarActivityService`, `PlayerPlCarActivityService`, `PrimeVideoCarActivityService`, `TvCarActivityService`, `WebBrowserCarActivityService`,
  `MainCarActivity.getInitialAddon()`).
* One session per service in the car (`CarSessions`, `WebSession`): all the car apps share the
  page of a service (YouTube, Disney+, ..., Web browser). Opening the service in another car app
  (e.g. "Youtube" -> "Youtube Full Screen", or the media card -> DashCinema -> YouTube) moves the
  same page there, with its full screen state, instead of starting a new one, so there is never a
  second page playing. A car app, whose page has been moved away, shows "Open in another car app,
  tap to continue here". Opening one of the split screen apps covers the full screen app (moved by
  Android Auto to the small pane next to it) with the same hint and pauses its service, if it's
  another one; the same service moves to the split screen app. Android Auto opens the first car
  app of the package it finds for the media card (e.g. the web browser), whatever the session
  activity says, with the `MEDIA_SHOW_PLAYBACK_VIEW` action (`CarService.isMediaCardIntent`); the
  car app, opened with it, shows the service played last (`CarSessions.getLast()`). The full
  screen virtual display is kept, until the car is disconnected: a web view renders with a wrong
  density, when moved to a newer display. The DashCinema home marks the playing
  service with a "Playing" badge. The sessions are destroyed 15 s after the car is disconnected.
* No floating button. Its actions are on the navigation panel (`NavPanel`) - Home, Back and Menu
  in one panel, the same on the phone, in the projection based and in the full screen car apps,
  including the video players. It is shown, when the screen is touched, and hidden after 5 seconds
  of inactivity. Drag it to move it, it sticks to the nearest corner of the content area (the
  position is remembered, separately for the phone and the car). The full screen car apps don't
  get the touch position of a drag, so the panel has a move button there: tap it, then tap the
  screen near the target corner. Long click on Menu starts the voice assistant, if "Voice control
  with the floating button" is enabled. TV: "Add M3U IPTV source" moved to the menu.
* Full screen video of the streaming sites (YouTube, Disney+, CANAL+ online, TVP VOD, player.pl,
  Prime Video, Web browser) has no DashCinema overlay: no control panel, no title, no navigation panel
  (`MainActivityDelegate.isSiteVideoMode()`, `VideoView.hasOwnControls()`). The touches go to the
  site's own player, so its controls work - e.g. the YouTube quality, speed and captions settings
  (before, the YouTube video view took the touches and showed the Fermata control panel instead).
  Back or the player's own button leaves the full screen. So that the way back is obvious, an
  "Exit full screen" pill (`ExitFullScreenButton`) is shown in the top start corner when the full
  screen starts and on every touch, and hidden after 4 seconds; tap does the same as Back.
* YouTube: the automatic full screen on playback clicks the player's own full screen button
  (falls back to the full screen of the player, not the video element, which broke the aspect
  ratio). It can be disabled: YouTube settings -> Open videos in full screen.
* Streaming addons, whose mobile sites have no player: the web view poses as desktop Chrome, like
  Chrome's "Desktop site" mode (`modules/web/.../desktop/DesktopChromeWebView`): desktop Linux
  User-Agent with the web view's Chrome version, Chrome client hints instead of "Android WebView"
  (not mobile, Linux), no `X-Requested-With` header and `navigator.platform` "Linux x86_64".
  Widevine (protected media) is granted by `FermataChromeClient`; if the web view rejects the
  options of the desktop player (robustness, no distinctive identifier, persistent licenses), the
  request is repeated without them. Pages a site blocks for desktop Chrome on a phone are loaded
  as mobile Chrome (`isMobileIdentityPage()`, switched by `DesktopChromeWebClient`).
  * Disney+ (`.../disney`): the player lays the video out at the top of a tall window, so it's
    stretched to the player area. Sign-in requires the one-time code, sent by email.
  * CANAL+ online (`.../canal`): the bot protection of the login pages (`pass.canalplus.com`,
    `pass.canal-plus.com`) rejects desktop Chrome on a phone, so they are loaded as mobile Chrome.
  * player.pl (`.../player`): as desktop Chrome on **Windows** (`isWindowsIdentity()`), the site
    rejects Linux ("Zmień przeglądarkę"). The site has no search URL, so search goes to Google
    (`site:player.pl`).
* TVP VOD (`.../tvp`) and Prime Video (`.../prime`) play on their mobile sites, so they are plain
  web views with the addon's (mobile Chrome) User-Agent, like the Web browser
  (`FermataWebView.isAddonUserAgent()`); the desktop version can be enabled in their menu. Prime
  Video asks whether to watch in the app: "Watch here" plays in DashCinema. Prime Video search
  uses the site's own search (`/search?phrase=`).
* Settings -> Android Auto home screen (phone only): the tiles shown on the home screen in the
  car.
* Default TV channels: free, official streams in `modules/tv/src/main/res/raw/tv_*.m3u`, each
  added once as a TV source ("Polska", "World News", "Sport & Music"). The local copies are
  refreshed on every version code change, so edit these files and release to update the lists.
* Settings -> Other -> Version shows the version name and code.
* Menu -> About: version, author, that DashCinema is based on Fermata (links to both repositories)
  and the license (GPLv3, third-party components). The donation menu item was removed.
* Google Play upload: `scripts/play-publish.mjs` (Node 18+, no dependencies) uploads a bundle
  through the Google Play Developer API with a service account key, that has access to the app in
  Play Console. `PLAY_SERVICE_ACCOUNT_JSON_PATH=<key.json> node scripts/play-publish.mjs --validate`
  checks the access, `... --aab <file.aab> [--track internal] [--name 162.0.2] [--notes "..."]`
  uploads and releases it on the track (`internal` by default), `--listing` prints the store
  listing and `--set-listing --lang en-US [--title] [--short] [--full-file] [--icon]
  [--feature-graphic]` updates it (needs the "Manage store presence" permission).
* The debug-only `CarDisplayPreviewActivity` accepts `--es addon <addon class>` to preview them.
* Screen mirroring (Auto build): the "DashCinema Mirror" (split screen) and "FS DashCinema Mirror"
  (full screen) car apps mirror the phone screen. The first use asks on the phone for display over
  other apps, modify system settings, the accessibility service (touch input) and screen capture.
  Android blocks permission screens from the background until display over other apps is allowed,
  so the first time a notification on the phone opens them. Screen capture asks for the entire
  screen (Android 14+ would preselect a single app), the accessibility service confirms it.
  Without Android Auto, the debug-only `MirrorPreviewReceiver` mirrors to an offscreen surface:
  `adb shell am broadcast -n <package>/me.aap.fermata.auto.MirrorPreviewReceiver --es cmd start`,
  then `tap`/`scroll` (`--ef x --ef y`), `snap` (saves `files/mirror.png`) and `stop`.

## !!!Be aware of scam!!! The sites like https :// fermata-auto . com  are 100% scam. This app is free and opensource!


## Fermata Media Player
[![Download the latest APK](https://img.shields.io/github/v/release/AndreyPavlenko/Fermata?label=Download%20APK&logo=github&style=for-the-badge)](https://github.com/AndreyPavlenko/Fermata/releases/latest)

## About
Fermata Media Player is a free, open source audio, video and TV player with a simple and intuitive interface. It is focused on playing media files organized in folders and playlists.

Supported features:

* Play media files organized in folders
* IPTV addon with support for XMLTV EPG and Catchup
* Remembers the last played track and position for each folder
* Support for favorites and playlists
* Support for CUE and M3U playlists
* Support for bookmarks
* Audio effects: Equalizer, Bass/Volume Boost and Virtualizer
* Configure audio effects for individual tracks and folders
* Configure playback speed for individual tracks and folders
* Customizable titles and subtitles
* Support for Android Auto
* Support for Android TV
* Show favorites and playlists on Android TV home screen
* Pluggable media engines: MediaPlayer, ExoPlayer and VLC
* Video player with support for subtitles and audio streams (VLC Engine only)

## Building the project
* Download and install the latest Android SDK or Android Studio from https://developer.android.com/studio/
* Set the environment variable ANDROID_SDK_ROOT pointing to the SDK directory
```bash
export ANDROID_SDK_ROOT=<path to android SDK>
```

### Clone the repository
```bash
git clone --recurse-submodules https://github.com/AndreyPavlenko/Fermata.git
cd Fermata
```

### Build AAB
```bash
./gradlew bundleAutoRelease -PAPP_ID_SFX=.type.your.pkg.sfx.here
find $PWD -name *.aab
```

### Build APK
```bash
./gradlew bundleAutoRelease -PAPP_ID_SFX=.type.your.pkg.sfx.here
find $PWD -name *.apk
```

### Building in docker
```bash
docker run -ti --name Fermata andreypavlenko/fermata
```
Enter the requested key alias and password, when prompted.
Build the required package using the above commands.
To copy the built package to the host machine, open a new terminal and run:
```bash
docker cp Fermata:/home/mobiledevops/Fermata/fermata/build/outputs/bundle/autoRelease/ .
```


## Donation
If you like the application, please consider making a donation:

[PayPal](https://www.paypal.com/donate/?hosted_button_id=NP5Q3YDSCJ98N)

[CloudTips](https://pay.cloudtips.ru/p/a03a73da)

[Yandex Money](https://money.yandex.ru/to/410014661137336)
