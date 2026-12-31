# Privacy Policy — AndroSaver

*Last updated: December 31, 2026*

## Overview

AndroSaver is an Android TV screensaver app that displays local or configured cloud/NAS photos, static images, and audio-reactive visualizations. This policy explains what data the app handles and how.

## Data We Collect

AndroSaver does not collect, transmit, or store personal data on developer-controlled servers. Data remains on your device or travels directly between your device and the services you configure (Google, Microsoft, Dropbox, Immich, Nextcloud, Synology, or OpenWeatherMap). Standard APK builds also contact GitHub Releases for update checks; the Play Store build receives updates through Google Play.

### Google Drive
- You may optionally connect a Google account using OAuth 2.0.
- Your OAuth credentials (client ID, client secret, access and refresh tokens) are stored locally using Android's EncryptedSharedPreferences; sensitive operations fail closed if encryption is unavailable.
- These credentials are used solely to fetch photos from your Google Drive and are never sent to any server other than Google's.

### Dropbox
- You may optionally connect a Dropbox account using OAuth 2.0.
- Your app key, app secret and tokens are stored locally using Android's EncryptedSharedPreferences; sensitive operations fail closed if encryption is unavailable.
- They are used solely to fetch photos from your Dropbox and are never sent to any server other than Dropbox's.

### Immich, Nextcloud and Synology NAS
- You may optionally enter your server address, and an API key (Immich) or a username and password (Nextcloud, Synology).
- Passwords and API keys are stored locally using Android's EncryptedSharedPreferences.
- They are used solely to fetch photos from the server you configured and are never sent anywhere else.
- Test Connection signs in to that server and, for Nextcloud and Synology, lists the entered folder to count the photos in it; the list is not stored.

### Removing credentials
- Each source's setup screen can change or remove its credentials.
- Settings → Advanced → Reset stored credentials deletes every saved password, token, client ID and API key (including the weather key) together with the encryption key, and the offline copies of the photos.
- Signing a source out, or changing its account or folder, deletes the offline copies of that account or folder when you leave the setup screen.

### OneDrive
- You may optionally connect a Microsoft account using OAuth 2.0.
- Your OAuth credentials are stored locally using Android's EncryptedSharedPreferences; sensitive operations fail closed if encryption is unavailable.
- Folder and image names, IDs, and folder relationships across the drive are indexed in app-private storage so AndroSaver can track changes and select photos from the chosen folder. The index is deleted when the app is uninstalled.
- These credentials and the index are used solely for your OneDrive and are never sent to any server other than Microsoft's.

### Photos
- Photos are streamed from your configured sources and displayed on screen.
- Up to 200 images / 150 MiB may be cached locally for offline fallback (which also keeps each cached photo's stable OneDrive Graph endpoints, never tokens or short-lived links), and a selected static image is copied into app-private storage.
- If QR Open in OneDrive is enabled, long-pressing OK on a OneDrive photo creates a view-only sharing link for that photo in your own OneDrive so the QR code can open it in the OneDrive app. Anyone who has the link can open the photo, and it stays until you remove it in OneDrive (select the photo, then Manage access); nothing is sent to the developer.
- If QR Download is enabled, pressing Down on a OneDrive photo shows a QR code for a short-lived Microsoft-provided download link; anyone scanning it can download the photo until the link expires, and nothing is sent to the developer.
- Photo dates and GPS coordinates are read locally from EXIF metadata when Show Photo Details is enabled (for a photo from a cloud or network source the app requests the first 128 KiB of that photo from the same source for this; Immich photos are not queried); location lookup uses offline [GeoNames](https://www.geonames.org/) cities15000 (CC BY 4.0) and [Natural Earth](https://www.naturalearthdata.com/) 110m (public domain) data. The location datasets are not bundled in the app: tapping Photo Location Data downloads them from GitHub over HTTPS and verifies their checksums before use; the request contains no photo, location, or account information. Tapping the installed Photo Location Data row shows attribution and source links in the app. On Android 10 and later, reading GPS metadata from device photos needs the `ACCESS_MEDIA_LOCATION` permission, which is requested only while the Device Photos source is enabled.
- Device photos and the bundled example photos never leave the device.
- Configured sources may also be queried in the background (after boot and on a schedule) to refresh the offline copies; this uses the same credentials and uploads nothing.
- Photos are never uploaded to the developer or shared by AndroSaver.

### Visualizer audio
- `RECORD_AUDIO` is used by Android's `Visualizer` API while visualizer mode runs.
- FFT and waveform data are processed in memory on-device and are never recorded or transmitted.

### Weather and updates
- If enabled, the entered city and weather API key are sent to OpenWeatherMap for current conditions.
- Standard APK builds check GitHub Releases for a version manifest and download an APK only after the user accepts an update. The Play Store build receives updates through Google Play.

## Data We Do Not Collect

- We do not collect analytics or usage data.
- We do not send crash reports. Technical failure reports (error details, Android's record of why the app process ended, source connection status) stay on your device, contain no photos or credentials, and can be viewed, copied or cleared under Settings → Advanced → Saved diagnostics.
- We do not serve ads.
- We do not share any data with the developer, advertisers, or analytics providers. The app does make direct service requests to providers you configure.
- We do not use any third-party SDKs that collect data.

## Contact

If you have questions about this privacy policy, please open an issue at:
https://github.com/Whichcraft/androsaver/issues
