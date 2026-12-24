# Sonora Privacy Policy

**Last updated: 24 December 2026**

Sonora is an offline Android music player. This draft describes the current implementation and must be reviewed and completed by the publisher before public release.

## Information the app accesses

- **Local audio library:** Sonora requests Android audio-media permission to list and play music stored on the device. The app's library scanner reads media metadata and local content URIs.
- **App preferences:** Favorites, playlist names and song identifiers, and play counts are stored locally in Android app storage.
- **Playback controls:** Android MediaSession and media-playback foreground-service functionality support background playback and system media controls.

## Information collection and sharing

The current implementation does not include user accounts, advertising SDKs, analytics, or an app-operated server. It does not send the user's music library, playlists, favorites, or play history to the developer. Re-check this statement if future versions add any network-connected functionality or third-party SDKs.

## Data retention and deletion

Library preferences remain on the device until the user clears the app's data or uninstalls Sonora. Music files remain in their original device locations.

## Permissions

Sonora may request permission to read audio media. Android foreground-service and wake-lock capabilities support media playback. Permission behavior can vary by Android version.

## Children's privacy

Sonora is a general-purpose offline music player and is not designed to collect personal information from children.

## Security

The current library data is stored locally using Android application storage. No electronic storage method is completely secure.

## Changes to this policy

This policy must be updated if future versions add analytics, advertising, cloud sync, accounts, crash-reporting services, or other data collection or sharing.

## Contact

Publisher support contact: **[Add a monitored support email before publication]**.

---

This is a publication draft, not a legal certification. The publisher must verify that it accurately reflects the final app, complete the contact field, and host it at a stable public HTTPS URL before submitting Sonora to Google Play.
