# Working on AMTV PL

These instructions apply throughout the repository. Run commands from the repository root.

## Project attribution

AMTV PL adapts [AMTV 1.0.9 by megarohas](https://github.com/megarohas/apple-music-android-tv/tree/764ee1527677607aeeadb8ace1ca5454c00aa199). Preserve the upstream links, copyright, both MIT licence files, the full original notice in `amtv/NOTICE` and third-party credits in both READMEs. Credit Codex for the PL adaptation. When updating the base, compare the original credits and notices with this repository and carry forward any new acknowledgements.

## Code map

- `amtv/AndroidManifest.xml` defines the package `pl.dom.amtv`, version, TV launcher and permissions. Keep Java changes compatible with Java 8 source syntax and Android API 29.
- In `amtv/src/pl/dom/amtv/`, `MainActivity.java` hosts the WebView, routes remote input and exposes the `AmtvNative` bridge. When changing the bridge, update its JavaScript callers and test doubles together.
- `MainActivity` injects scripts from `amtv/res/raw/` in order — `page.js`, `brand.js`, `tv_i18n.js`, `tv_core.js`, `tv_screens.js`, `tv_player.js`. Keep the test loaders in sync. Sign-in popups use `signin.js` separately.
- `Slides.java` handles inactivity and slideshow transitions. `SlidePlayback.java` tracks SkyFolio and coordinates `LyricOverlay.java` and `MovieSoundService.java`. Preserve the distinction between a slideshow started by AMTV and leaving the app normally.
- Keep Polish and English labels aligned in `tv_i18n.js`, sign-in hints and Android string resources. Preserve the Russian translation keys. Update Polish `README.md` and English `README.en.md` together for changes to behavior, permissions, setup or releases.

## Local checks

Use Node.js 24 for the jsdom tests. They simulate remote navigation, lyrics and sign-in using synthetic data.

```sh
npm ci --ignore-scripts --prefix test
node test/remote.cjs
node test/lyrics.cjs
node test/popup.cjs
```

The Android build uses Bash, JDK 17 (`JAVA_HOME`), Android SDK Platform 36 and Build Tools 36.0.0 (`ANDROID_HOME`). It also needs `curl`, `unzip`, `zip` and `shasum`. Preserve the AndroidX WebKit checksum check and the licenses bundled in the APK.

Set `KEYSTORE` and `KEY_PASSWORD_FILE` to absolute paths outside the checkout. Use a private test PKCS12 keystore with alias `amtvpl` for local builds. Never print passwords, commit signing material or replace an existing signing key. An in-place update must match the installed app's signing certificate.

```sh
bash amtv/build-pl.sh
bash test/session.sh
```

The build checks signing and alignment before copying the APK to `amtv/build/AMTV-PL.apk`. Run the Java tests after a successful build because `session.sh` uses the newest `amtv/build/tmp.*/` directory. It checks session handling, slideshow timing and lyric matching. Set `JSON_JAR` to a local `org.json` JAR to include response parsing.

Add a regression test for behavior changes. Report which checks ran and any skipped checks. Local tests cannot confirm live Apple playback or device behavior.

## Privacy and device safety

- Keep Apple sign-in inside WebView. Preserve `MusicSession.java` cookie restrictions, HTTPS host checks, `FLAG_SECURE` and disabled debugging and backups. Never read sign-in field values or include credentials, cookies, tokens, personal logs or device identifiers in diagnostics or fixtures.
- Keep `LyricsLookup.java` independent of Apple cookies. Respect the LRCLIB switch and limit lookup data to title, artist, optional album and duration.
- Restrict usage checks and overlays to AMTV-initiated slideshows. Keep accessibility events scoped to SkyFolio speaker controls. Do not enable window reading, key filtering or gestures.
- Use a real TV or ADB only with explicit authorization for that device and action. Before an authorized update, return the TV to Google TV Home and verify the launcher is visible. Replacing a running app can restore an HDMI input and wake connected equipment through HDMI-CEC.
- Avoid input changes. Do not uninstall, clear data or change TV settings to make a test pass. Stop on a signing mismatch and report it.
