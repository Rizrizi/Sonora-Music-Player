# Sonora — offline music player

A native Android / Jetpack Compose music player starter with a premium, Apple-inspired dark visual direction.

## Implemented in the current source
- Offline device music scanning through Android MediaStore
- Track titles, artists, albums, durations and folder grouping
- Searchable local library
- Folder browser
- Persistent favorites
- Persistent playlists (create a playlist and add tracks)
- Persistent play counts and a most-played list
- Media3 ExoPlayer playback
- Seek slider with elapsed / total time
- 10-band EQ controls mapped to the nearest bands exposed by the device's Android Equalizer
- BassBoost and Virtualizer controls where supported by the device
- Dark graphite / warm coral Compose interface

## Audio limitations
Android audio effects vary by phone, Android version and audio route. The spatial control uses Android's Virtualizer effect when available. This app does not include licensed Dolby Atmos processing and cannot override a phone's system audio stack.

## Build
The GitHub Actions workflow builds a release APK on pushes to `main`, can be run manually from the Actions tab, and publishes APKs for version tags.

## Permanent APK signing
A single signing key must be reused for every update. Generate a keystore once on a trusted computer and back it up securely:
```bash
keytool -genkeypair -v -keystore sonora-release.jks -alias sonora -keyalg RSA -keysize 2048 -validity 10000
base64 -w 0 sonora-release.jks
```
In GitHub repository Settings → Secrets and variables → Actions, add:
- `ANDROID_KEYSTORE_BASE64` — base64 output of the keystore
- `ANDROID_KEYSTORE_PASSWORD`
- `ANDROID_KEY_ALIAS` — for the command above, `sonora`
- `ANDROID_KEY_PASSWORD`

Never commit the keystore or passwords. Losing the original key prevents in-place updates of the installed app.

## Next development milestones
- Background playback service and Android lock-screen / notification controls
- Full-screen now-playing view, queue and previous/next
- Album art and artist / album views
- More EQ presets, configurable preamp and effect capability detection
- Gapless playback and crossfade
- Automated build verification and signed APK delivery
