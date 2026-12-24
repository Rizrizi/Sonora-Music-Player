# Sonora — offline music player

A native Android / Jetpack Compose starter for an Apple-inspired offline music player.

## Included in this first build
- Device music library via MediaStore
- Track list, search, duration display and mini-player
- Media3 playback engine
- 10-band EQ interface, bass enhancement and virtualizer effect hooks
- Dark graphite / warm coral visual direction
- GitHub Actions APK build and release workflow

## Audio notes
Android audio effects are device-dependent. This app does not claim to implement licensed Dolby Atmos.

## Build
Requires JDK 17, Android SDK 35, and Gradle 8.9:
```bash
gradle :app:assembleDebug
```

## Persistent signing
Keep the same signing key for every update. Generate once on a trusted computer:
```bash
keytool -genkeypair -v -keystore sonora-release.jks -alias sonora -keyalg RSA -keysize 2048 -validity 10000
base64 -w 0 sonora-release.jks
```
Add the base64 output and credentials as GitHub Actions secrets: `ANDROID_KEYSTORE_BASE64`, `ANDROID_KEYSTORE_PASSWORD`, `ANDROID_KEY_ALIAS`, `ANDROID_KEY_PASSWORD`. Back up the keystore securely. Never commit it.

Push a version tag such as `v1.0.1` to publish a release. Increase `versionCode` for each release.

## Planned next pass
Full EQ mapping and presets; folder browser; persistent playlists, favourites and play counts; lock-screen controls; seek/time and queue; artwork, album and artist pages; gapless and crossfade.
