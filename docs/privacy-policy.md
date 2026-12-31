# Privacy Policy — AndroSaver

_Last updated: 2026-12-31_

## 1. Overview

AndroSaver is an Android screensaver app that displays photo slideshows and music visualizations on Android TV and Fire TV devices. This policy explains what data the app uses, where it is stored, and what is shared with whom.

**Short version:** AndroSaver stores your credentials locally on your device and uses them only to connect to the services you configure. The developer never receives, stores, or processes any of your data.

---

## 2. Data Collected and Processed

### 2.1 Cloud Storage Credentials (Google Drive, OneDrive, Dropbox)

AndroSaver stores the client ID or app key you enter, any client or app secret, and the OAuth 2.0 access and refresh tokens locally using Android's `EncryptedSharedPreferences` (AES-256 encryption). If encrypted storage cannot be initialized or a credential read/write fails, the app refuses the sensitive operation rather than falling back to plaintext. These tokens are:

- Used solely to fetch image files from your own account via the respective provider's API.
- Never transmitted to the app developer or any unrelated third party; they are sent only to the configured provider when needed for that provider's API.
- Changeable or removable from the relevant source settings. **Settings → Advanced → Reset stored credentials** deletes all of them at once, together with the encryption key.

### 2.2 Self-Hosted Server Credentials (Immich, Nextcloud, Synology NAS)

Host address, port, username, password or API key are stored locally; passwords and API keys are protected with `EncryptedSharedPreferences`. For a Synology account with 2-step verification, the code you enter is sent to your NAS once and not stored; the device token the NAS returns is stored in the same protected way. They are used solely to authenticate with the server you have configured and are never sent anywhere else. **Test Connection** signs in to that server and, for Nextcloud and Synology, lists the entered folder to count the photos in it; the list is not stored.

### 2.3 Photos and Images

Photos are fetched from your configured sources, displayed on screen, and cached locally on the device (up to 200 images / 150 MiB) as an offline fallback. The Static Image browser may copy one selected image into app-private storage so it remains available after a remote URL expires. Bundled default images and device-local MediaStore photos never leave the device. Public cloud and update traffic use HTTPS. Self-hosted sources default to HTTPS with certificate validation; Synology also supports HTTP-only NAS installations and self-signed/expired certificates on the configured endpoint. The app developer never receives copies of your photos. Photos are never uploaded, analysed, or shared.

For OneDrive, the app also stores a local index of folder and image names, IDs, and folder relationships across the drive, including outside the selected folder, so it can track changes and select photos from that folder. The offline photo cache also keeps each cached photo's OneDrive Graph endpoints (not tokens or short-lived sharing/download URLs); access tokens are never stored there. These stores stay in app-private storage and are deleted when the app is uninstalled.

When **QR Open in OneDrive** is enabled and you long-press OK on a OneDrive photo, the app uses the `Files.ReadWrite` permission to create a view-only sharing link for that photo in your own OneDrive and encodes the link in a QR code. The link is stored by Microsoft under your OneDrive settings and is shown only on the device. Anyone who has the link can open the photo, and it stays until you remove it in OneDrive (select the photo, then Manage access); no link or photo is sent to the app developer.

When **QR Download** is enabled and you press Down on a OneDrive photo, the app obtains a short-lived preauthenticated download URL for that photo from Microsoft and encodes it in a QR code. Anyone who scans the code can download the photo until Microsoft expires the URL; no URL or photo is sent to the app developer.

Photo dates and GPS coordinates are read locally from EXIF metadata when **Show Photo Details** is enabled. For a photo from a cloud or network source the app requests the first 128 KiB of that photo from the same source for this; nothing is sent anywhere else. For Immich photos nothing extra is requested: the date and place are the ones your Immich server returns with its photo list, because it delivers previews without this metadata. Location names are resolved fully offline using [GeoNames](https://www.geonames.org/) cities15000 ([CC BY 4.0](https://creativecommons.org/licenses/by/4.0/)) and [Natural Earth](https://www.naturalearthdata.com/) 110m country boundaries; no location lookup leaves the device. The datasets are not bundled in the app: when you tap **Photo Location Data** in Settings, the app downloads the static data files from GitHub over HTTPS and verifies their checksums before use. This request contains no photo, location, or account information. Tapping the installed **Photo Location Data** row shows the attribution and source links in the app. The datasets are maintained under `app/geodata`. On Android 10 and later, reading GPS metadata from device photos requires the `ACCESS_MEDIA_LOCATION` permission, which is requested when **Show Photo Details** is enabled while the Device Photos source is on, or from the Allow Device Photo Locations setting.

### 2.4 Microphone / Audio (RECORD_AUDIO Permission)

The music visualizer uses Android's `Visualizer` API to capture a real-time FFT spectrum of the audio currently playing on the device. This data is:

- Processed entirely on-device to drive the visual animations.
- Never recorded, stored, or transmitted.
- Only active while the screensaver is running in Visualizer mode.

The `RECORD_AUDIO` permission is required by Android to access the system `Visualizer` API. No voice data or audio content is captured.

### 2.5 Weather (Optional)

If you enable the weather widget, the city name you enter and your OpenWeatherMap API key are sent to the OpenWeatherMap API (`api.openweathermap.org`) to retrieve current conditions. The response (temperature and description) is cached on-device for 30 minutes. No location data (GPS) is used. OpenWeatherMap's privacy policy applies: https://openweathermap.org/privacy-policy

### 2.6 Software Update Check

Each time the Settings screen opens, standard builds download a small version manifest from the selected GitHub Release channel. Standard builds may also download an APK when you explicitly accept an update. The Play Store variant receives updates through Google Play and does not use the GitHub updater. No credentials, photos, or device-identifying application data are deliberately included in those requests.

---

## 3. Data Sharing

AndroSaver does **not** share any user data with the developer or any advertising network. The only outbound network calls made by the app are:

| Destination | Purpose | User-controlled |
|-------------|---------|-----------------|
| Google Drive API | Fetch images from your Drive | Requires explicit setup + toggle |
| Microsoft Graph API (OneDrive) | Fetch images from your OneDrive | Requires explicit setup + toggle |
| Dropbox API | Fetch images from your Dropbox | Requires explicit setup + toggle |
| Your Immich server | Fetch images | Requires explicit setup + toggle |
| Your Nextcloud server | Fetch images | Requires explicit setup + toggle |
| Your Synology NAS | Fetch images | Requires explicit setup + toggle |
| OpenWeatherMap API | Current weather for entered city | Requires explicit setup + toggle |
| GitHub Releases | Check for app updates in standard builds | Standard builds, on Settings open |
| GitHub (raw files of the app repository) | Download the photo location data | Only when you tap Photo Location Data |

When background prefetch is enabled by the app lifecycle, the configured image
providers may also be queried after boot or on the WorkManager schedule to
warm the offline cache. This uses the same configured credentials and source
boundaries as the foreground slideshow; it does not upload images.

---

## 4. Local Storage

All configuration data (credentials, settings, image cache, any copied
static image, and the OneDrive folder/image index) is stored locally on the device in app-private storage. It is
not backed up to Google's cloud backup by default. It is deleted when the app
is uninstalled. You can disable a source or clear its credentials from the
Settings screens. **Settings → Advanced → Reset stored credentials** deletes every saved
password, token, client ID and API key (including the weather key) and the
encryption key, and the offline copies of the photos. Signing a source out,
or changing its account or folder, deletes the offline copies of that
account or folder when you leave the setup screen. **Settings → Advanced → Saved
images by source** deletes the offline copies of a source by hand. Android's app-storage controls clear everything,
including the copied static image.

**Set up from another device.** While the screen **Settings → Image Sources → Set up from another device** is open (at most ten minutes), the app serves a setup page to browsers inside your home network. What you enter there travels unencrypted from your browser to the device within that network and is stored on the device like values entered with the remote. The page requires the PIN shown on the screen, never displays saved passwords or keys, and is not reachable from the internet through the app. Nothing is sent to the developer.

---

## 5. Advertising

AndroSaver contains **no advertising** of any kind. No advertising SDK is included.

---

## 6. Analytics and Crash Reporting

AndroSaver collects **no analytics** and sends **no crash reports**. No analytics SDK is included.

The app keeps technical failure reports on the device so that problems can be diagnosed: error details, Android's record of why the app process ended, and source connection status. Web addresses are removed from these reports. They contain no photos and no credentials, are never transmitted by the app, and can be viewed, copied or cleared under **Settings → Advanced → Saved diagnostics**.

**Settings → Advanced → Report a problem on GitHub** shows a QR code. If you scan it, your phone opens a GitHub issue form that is pre-filled with the app version, the device model, the Android version and the latest saved reports (newest first, shortened, none older than seven days). The app itself sends nothing. A report exists only if you submit the form with your own GitHub account; it is then public in the app repository, and GitHub's privacy statement applies.

---

## 7. Children's Privacy

AndroSaver is not directed at children under 13. It does not knowingly collect any information from children.

---

## 8. Changes to This Policy

If this policy changes materially, the updated version will be published in the app repository and the "Last updated" date above will be revised.

---

## 9. Contact

Questions about this privacy policy can be directed to the developer via the GitHub repository:
https://github.com/Whichcraft/androsaver
