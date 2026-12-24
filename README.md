# Sonora — offline music player

A native Android / Jetpack Compose offline music player with a dark graphite and warm-coral visual direction, designed for modern Android phones.

## Current implementation
- Scans local audio using Android MediaStore; no streaming account required
- Displays track title, artist, album, duration, folder and local album artwork
- Searchable song library, folder browser, favorites and persistent playlists
- Locally stored play counts and most-played ranking
- Media3 ExoPlayer managed by a dedicated MediaSessionService
- Background playback foundation with Android media-session integration and system transport controls
- Media-session metadata for lock-screen / notification presentation
- Full-screen Now Playing view with seek control and an in-app queue
- 10-band EQ mapped to the nearest bands exposed by the device
- Bass enhancement and Android Virtualizer controls where supported
- EQ presets: Flat, Bass, Vocal, Acoustic and Treble
- Responsive Compose interface with a mini-player and bottom navigation

## Important audio notes
Audio effects depend on Android device support and the active audio route. The spatial slider uses Android's Virtualizer effect when available. Sonora does not contain licensed Dolby Atmos processing and cannot replace or override a phone's system audio engine.

## Build and APK delivery
GitHub Actions builds both debug and release variants on pushes to `main`. The release APK is uploaded as the `sonora-release-apk` workflow artifact. Version tags beginning with `v` publish a GitHub Release. The workflow cancels older runs for the same ref so the latest commit gets build priority.

Open the repository's **Actions** tab to inspect build status and download artifacts. An APK is not considered verified until the workflow completes successfully.

## Permanent signing (one-time setup)
Use the same private signing key for every future update. On Android, this can be generated in Termux (or on a trusted computer) with OpenJDK:

```bash
pkg update
pkg install openjdk-17 coreutils
keytool -genkeypair -v -keystore sonora-release.jks -alias sonora -keyalg RSA -keysize 2048 -validity 10000
base64 -w 0 sonora-release.jks
```

In GitHub repository **Settings → Secrets and variables → Actions**, create these repository secrets:
- `ANDROID_KEYSTORE_BASE64` — complete base64 output
- `ANDROID_KEYSTORE_PASSWORD` — keystore password
- `ANDROID_KEY_ALIAS` — `sonora` for the command above
- `ANDROID_KEY_PASSWORD` — key password

Keep `sonora-release.jks` and its passwords backed up privately. Never commit them or send them in chat. If the original signing key is lost, Android will not accept future APKs as in-place updates over an installation signed with that key.

## Remaining quality work
The project still needs device testing for background playback, audio-effect compatibility, Android 13+ notification behavior, album-art availability, and install/update flows. Gapless playback, crossfade, artist/album detail pages, accessibility review, and a signed release should be treated as later milestones rather than assumed complete.


## Google Play publication preparation

- The release workflow builds a Play Store Android App Bundle (AAB) alongside the APK.
- Configure the four repository Actions secrets listed above before expecting signed release artifacts. Use Play App Signing in Play Console; keep the upload keystore and its passwords in a secure backup.
- A privacy-policy draft is in docs/privacy-policy.md. Complete its support email, verify it against final app behavior, and publish it at a stable public HTTPS URL (for example, by enabling GitHub Pages for the docs folder) before Play submission.
- New personal Play Console accounts generally need a closed test with at least 12 opted-in testers for 14 continuous days before applying for production access. Check the current Play Console requirements for your account.
