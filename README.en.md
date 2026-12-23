# AMTV PL

[Polski](README.md) · **English** · [Build](#build) · [Privacy](#privacy) · [Credits](#credits)

> **Original project — [megarohas/apple-music-android-tv](https://github.com/megarohas/apple-music-android-tv)**
>
> Codex created this Polish adaptation of [AMTV 1.0.9](https://github.com/megarohas/apple-music-android-tv/tree/764ee1527677607aeeadb8ace1ca5454c00aa199). Thank you to the author and contributors of AMTV.

Listen to Apple Music on Android TV or Google TV with your remote. Follow the lyrics next to the album cover or over a SkyFolio slideshow.

AMTV PL is an independent project. Apple has no affiliation with this project and does not endorse it.

| Version | Requirements |
| --- | --- |
| `1.0.9-pl.9` · `pl.dom.amtv` | Android 10 or later (API 29+), a WebView with Widevine support, internet access and an active Apple Music subscription |
| Optional slideshow | SkyFolio configured with an album and selected as the active system screensaver. Tested on a Sony BRAVIA running Google TV. |

AMTV PL runs [Apple’s web player](https://music.apple.com/) in the system WebView and adds an interface for the TV remote. The TV plays music directly, so you can put your phone away. This version does not support offline playback, Lossless or Dolby Atmos. Changes to Apple’s website can affect the app.

**This repository contains source code and tests.** To get an APK, [build and sign the app](#build) with your own key. LRCLIB lookup is on by default. You can [turn it off](#privacy) before playing your first track.

## Getting started

1. Open **AMTV PL** on the TV. Select **Sign In** and enter your credentials only in the Apple sign-in window. Use **↑ ↓** to choose a field and **OK** to open the keyboard. Confirm sign-in on a trusted device if prompted.
2. If the TV asks you to type on a phone, choose an on-screen keyboard such as Gboard in the TV settings. This changes the keyboard for all apps.
3. Pick **Library** or **Search** and play a track. The app opens **Now Playing**.

Change the language in **Settings → Language**. The library view fetches up to 100 entries per main category. The playlist view loads up to five pages of 100 tracks each. If something is missing, try **Settings → Website mode**. Press **Back** to return.

| On screen | Remote control |
| --- | --- |
| Lists and albums | **OK** selects an item. Hold **OK** for more options where available. |
| Hidden player controls | **OK** reveals the controls. **→** skips to the next track. **←** restarts the current track after eight seconds of playback or goes to the previous track earlier in the song. |
| Progress bar selected | **← →** seek in ten-second steps. |
| Slideshow | The remote controls SkyFolio. Press **Back** to return to AMTV PL and change tracks. |

## Lyrics and slideshows

The **Lyrics** button on the right of the playback controls toggles lyrics next to the cover. Lyrics are on by default. AMTV PL uses word or line timings from Apple Music first. If those are missing, it can look up the recording on LRCLIB.

- **Synced lyrics** follow the playback position, including after a pause or seek. LRCLIB supplies line timings. Different editions of a recording can vary slightly.
- **Unsynced lyrics** appear next to the cover. Once the controls fade, use **↑ ↓** to scroll. These lyrics stay off the slideshow.
- **No match** shows a message and upcoming tracks from the queue when available.

### SkyFolio

1. Set up your slideshow in SkyFolio, then select SkyFolio as the TV’s active screensaver. AMTV PL needs no access to your files or OneDrive account. Some TVs do not let an app start the screensaver.
2. While music is playing, select **Slideshow** below the progress bar or leave the remote idle for 60 seconds. With the controls hidden, **↓ ↓ OK** starts the show immediately. Opening SkyFolio by itself does not start music.
3. To keep the cover on screen, turn off **After 1 min** next to the slideshow button or disable **Settings → Automatic slideshow**. You can still start a show manually.
4. Use **Settings → Lyrics during slideshows** to control captions independently of the lyrics next to the cover. The current line and a preview of the next appear near the bottom of the photo. When word timings are available, an underline follows the vocals. Captions disappear during pauses and instrumental breaks.

### Video sound during a slideshow

Music can continue through muted videos. With the optional **AMTV PL · SkyFolio movie sound** service enabled, AMTV PL detects clicks on SkyFolio’s speaker icon. Turning on video sound pauses the music. Muting the video or returning to photos resumes only the track AMTV PL paused.

This feature depends on the control labels SkyFolio exposes. The app recognises selected English and Polish labels. Changing the TV volume does not trigger a pause. If two soundtracks overlap, check the service and turn off any separate background music configured in SkyFolio.

## Privacy

| Feature | Data and settings |
| --- | --- |
| Apple Music | WebView stores the Apple session and local app data, including up to 12 recent searches. Other users of a shared TV can open your library. Choose **Settings → Sign out of Apple ID** to disconnect your account. |
| [LRCLIB](https://lrclib.net/docs) | If Apple has no timed lyrics, the app may send the track title, artist, album when known, and duration. This can include metadata from personal recordings. The service sees your connection’s IP address and the app version. The request excludes Apple credentials. Disable **Settings → Find missing lyrics on LRCLIB** to opt out. |
| Captions over photos | Grant AMTV PL permission to display over other apps and access usage data in Android’s special app access settings. Android grants broad usage access. AMTV PL checks foreground changes locally during its own slideshows to hide captions when you leave. It does not store app usage history. |
| Video sound | Requires usage access and the optional service in Android accessibility settings. During videos the service listens for focus and click events on SkyFolio controls. It cannot retrieve window content, filter keys or perform gestures. It does not record audio. |

If lyrics appear only next to the album cover, check both Android permissions and start the show from AMTV PL. You can revoke the permissions separately. Music playback alone requires none of these special permissions.

If the player cannot see the session after sign-in, the app may share selected sign-in cookies with the player within the Apple Music domain on the same TV. WebView debugging and Android app backups are disabled. The Android log can include playback times, sign-in state and error codes.

**Refresh data** clears the library and recommendation cache. To remove all local data, clear the app’s storage in Android settings. Leave account details, raw logs, device identifiers and personal photos out of bug reports.

## Build

Run the commands from the repository root. You need JDK 17 (`JAVA_HOME`), the Android SDK (`ANDROID_HOME`) with Platform 36 and Build Tools 36.0.0, Bash, `curl`, `unzip`, `zip` and `shasum`. The key generation example also uses OpenSSL. The build downloads AndroidX WebKit 1.10.0 and verifies its SHA-256 checksum.

**1. Set the paths to your signing files.** The script expects a PKCS12 keystore with alias `amtvpl` and a password file. Keep both outside the repository. Set the paths in each new terminal session.

```sh
export KEYSTORE="$HOME/.amtv-pl/amtv-pl.p12"
export KEY_PASSWORD_FILE="$HOME/.amtv-pl/signing.pass"
```

**2. If you have no key yet**, create one outside the project directory once. The following commands stop if the directory already exists. Keep the key and password for future updates.

```sh
(
  set -eu
  umask 077
  mkdir "$HOME/.amtv-pl"
  openssl rand -hex 32 > "$KEY_PASSWORD_FILE"
  "$JAVA_HOME/bin/keytool" -genkeypair -alias amtvpl -keyalg RSA -keysize 3072 \
    -validity 10000 -dname "CN=AMTV PL" -storetype PKCS12 \
    -keystore "$KEYSTORE" -storepass:file "$KEY_PASSWORD_FILE"
)
```

**3. Build the APK.** The [build script](amtv/build-pl.sh) signs the app and checks the signature and alignment.

```sh
bash amtv/build-pl.sh
```

### Installation and updates

The output is `amtv/build/AMTV-PL.apk`. Use the same key for each update. Android rejects an update signed with a different key. Uninstalling the app removes its local data.

Go to the Google TV Home screen before updating. Replacing a running app may restore the last HDMI input and wake a connected device through HDMI-CEC.

If you use ADB and have only one authorised TV connected, install the APK from the repository root.

```sh
adb devices
adb install -r amtv/build/AMTV-PL.apk
```

### Tests

Run the tests after building the APK. The Java test runner uses files generated during the build. The JavaScript tests were run with Node.js 24 and npm.

```sh
npm ci --ignore-scripts --prefix test
node test/remote.cjs
node test/lyrics.cjs
node test/popup.cjs
bash test/session.sh
```

The local tests simulate MusicKit, sign-in and remote input. They also cover captions, interruptions for video sound, lyric matching and transitions between the player and slideshow. No Apple account is needed for these tests. Live playback and screensaver integration require testing on the target device.

## Credits

We carry forward the [original AMTV acknowledgements](https://github.com/megarohas/apple-music-android-tv/blob/764ee1527677607aeeadb8ace1ca5454c00aa199/README.md#credits).

- **[megarohas](https://github.com/megarohas)** — creator of [AMTV](https://github.com/megarohas/apple-music-android-tv), including the TV interface, remote navigation and synchronised Apple Music lyrics. © 2026 megarohas.
- **[JObersi10/apple-music-tv](https://github.com/JObersi10/apple-music-tv)** — the original AMTV author credits this project's research into Apple's web API and ideas for TV navigation. AMTV did not copy code from that project.
- **[NeoNathoon](https://github.com/NeoNathoon)** — French translation of AMTV.
- **[Google Material Icons](https://github.com/google/material-design-icons)** — the basis for AMTV’s icons, under Apache License 2.0.
- **[Apple MusicKit on the Web](https://developer.apple.com/musickit/)** — the player and API used by AMTV.

**Codex created the PL adaptation.** It adds Polish localisation, sign-in and library fixes, SkyFolio integration and optional lyric lookup through [LRCLIB](https://lrclib.net/). It also uses [AndroidX WebKit](https://developer.android.com/jetpack/androidx/releases/webkit).

## Code and licences

[AGENTS.md](AGENTS.md) maps the project and explains how to work on it. Start with [tv_player.js](amtv/res/raw/tv_player.js) for playback and [SlidePlayback.java](amtv/src/pl/dom/amtv/SlidePlayback.java) for the SkyFolio integration.

This repository preserves the [original MIT licence](LICENSE), [attribution and change notices](amtv/NOTICE) and [Apache License 2.0](amtv/Apache-2.0.txt) for the listed components. It contains no music recordings, lyrics database or user photos. The software licences grant no rights to third-party services or media. Apple Music use is subject to [Apple’s terms](https://www.apple.com/legal/internet-services/itunes/).
