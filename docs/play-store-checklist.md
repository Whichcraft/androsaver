# Google Play Store — Console Checklist

All sections required to publish AndroSaver on Google Play, with the correct answers and copy-paste text.

---

## 1. Datenschutzerklärung (Privacy Policy)

**What to enter:** URL of the privacy policy.

Host the rendered version of `docs/privacy-policy.md` at a stable public URL, for example via GitHub Pages or a raw GitHub link:

```
https://github.com/Whichcraft/androsaver/blob/master/docs/privacy-policy.md
```

or, if GitHub Pages is set up:

```
https://whichcraft.github.io/androsaver/privacy-policy
```

The privacy policy covers: local-only credential storage, RECORD_AUDIO (on-device FFT only), photo caching, OpenWeatherMap weather calls, optional photo-location dataset downloads from GitHub, standard-build GitHub update checks, no ads, and no analytics. `ACCESS_MEDIA_LOCATION` is requested only while the optional Show Photo Details switch and the Device Photos source are both on. The Play Store build receives updates through Google Play.

---

## 2. App-Zugriff (App Access)

> Explain how Google reviewers can access all features of your app.

**Select:** "All functionality is available without special access"

**Notes for review instructions (paste into the field):**

```
AndroSaver is an Android TV screensaver. To test it:

1. Install the APK on an Android TV or Fire TV device (or emulator with API 21+).
2. Open the "AndroSaver Settings" app that appears in the launcher.
3. Select "Start Now" on the main screen to start the screensaver immediately — no idle wait required.
   Without any image source the slideshow shows the five example photos that come with the app.
4. To activate as the system screensaver: Settings → Device Preferences → Screen Saver → select AndroSaver.

Photo Slideshow (optional — not required for review):
- Enable any image source toggle (Google Drive, OneDrive, Dropbox, Immich, Nextcloud, Synology, or Device Photos).
- Each source requires credentials from the respective service (reviewer's own account).

Music Visualizer:
- Set Screensaver Mode to "Visualizer" in Settings.
- Play audio on the device; the visualizer reacts to system audio.
- No account or login required for the visualizer.

No special test account is needed for core functionality.
```

---

## 3. Anzeigen (Ads)

**Does your app contain ads?** → **No**

AndroSaver contains no advertising of any kind. No ad SDK is included in the build.

---

## 4. Einstufung des Inhalts (Content Rating — IARC Questionnaire)

Answer the IARC questionnaire as follows:

| Question category | Answer |
|-------------------|--------|
| Violence | None |
| Sexual content | None |
| Profanity or crude humour | None |
| Controlled substances | None |
| Gambling or simulated gambling | None |
| User-generated content (UGC) | None — users configure private cloud accounts; no public sharing |
| Location sharing | No |
| User data sharing | No |

**Expected rating: Everyone (E) / USK 0 / PEGI 3**

The content rating is the same in all territories: this is a screensaver displaying user-selected photos and audio-reactive visualizations with no objectionable content.

---

## 5. Zielgruppe (Target Audience)

| Field | Value |
|-------|-------|
| Target age group | **18 and over** (primary) — the app is designed for Android TV home entertainment setups |
| Also appropriate for | 13–17 (no content concerns, but primary use case is adult home users) |
| Is this app primarily directed at children? | **No** |
| Does the app comply with Google Play's Families Policy? | No (not applicable — not targeted at children) |

> **Note:** Do not select any age group under 13. The app processes no children's data and is not designed for children.

---

## 6. Datensicherheit (Data Safety)

Complete the Data Safety form with the following answers.

### Does your app collect or share any of the required user data types?

**Yes** — but only on behalf of the user to connect to their own configured services. See details below.

### Data types — Collection

| Data type | Collected? | Notes |
|-----------|-----------|-------|
| Precise location | **No** | The app never reads the location of the device. Weather city is a text string entered by the user. GPS coordinates stored inside a photo (EXIF) are read on the device to name a place and are not transmitted |
| Approximate location | **No** | Same as above; the place name is looked up in a dataset on the device |
| Name | **No** | |
| Email address | **No** | |
| User IDs | **No** | |
| Phone number | **No** | |
| Race and ethnicity | **No** | |
| Political or religious beliefs | **No** | |
| Sexual orientation | **No** | |
| Other personal info | **No** | |
| Financial info | **No** | |
| Health and fitness | **No** | |
| Messages | **No** | |
| Photos / videos | **No** — displayed and locally cached only; never uploaded. EXIF date/GPS are read on-device only when Show Photo Details is enabled; `ACCESS_MEDIA_LOCATION` is requested only while that switch and Device Photos are both on | |
| Audio files | **No** — FFT processed on-device only; never recorded | |
| Files / docs | **No** | |
| Calendar events | **No** | |
| Contacts | **No** | |
| App interactions | **No** | |
| In-app search history | **No** | |
| Web browsing history | **No** | |
| Crash logs | **No** | |
| Diagnostics | **No** | |
| Device IDs | **No** | |

### Why the location answers stay "No" with `ACCESS_MEDIA_LOCATION`

Play counts data as collected when it leaves the device. `ACCESS_MEDIA_LOCATION`
does not give the app the location of the device or the user. It only stops
Android from blanking the GPS fields inside photos that are already on the
device. AndroSaver reads those fields to show a place name next to the photo,
resolves the name with a dataset stored on the device, and transmits neither
the coordinates nor the name. The answers above therefore do not change.

### Permission declarations in the Play Console

Paste these where the Console asks for the purpose of a permission.

| Permission | Purpose text |
|---|---|
| `ACCESS_MEDIA_LOCATION` | Optional. When the user turns on "Show Photo Details" for the Device Photos source, the screensaver shows where a photo was taken. The app reads the GPS fields of the photo's EXIF data on the device and looks the place up in an offline dataset. Nothing is transmitted. Requested at runtime only when both settings are on. |
| `READ_MEDIA_IMAGES` (`READ_EXTERNAL_STORAGE` up to Android 12) | Core function of the optional Device Photos source: the screensaver shows a slideshow of the photos stored on the device, without user interaction, so the system photo picker cannot be used. Photos are displayed only and never uploaded. Requested at runtime when the user enables Device Photos. Google Play asks for a declaration for broad photo access (Photo and Video Permissions policy); select the use as core functionality (gallery/slideshow). |
| `RECORD_AUDIO` | Music visualizer: Android's `Visualizer` API needs it to read the spectrum of the audio the device is playing. Processed in memory on the device, never recorded or transmitted. |
| `REQUEST_INSTALL_PACKAGES` | Nothing to declare: `app/src/playstore/AndroidManifest.xml` removes it from the Play Store build, which is updated by Google Play. |

### Data types — Sharing

No user data is shared with the developer or any third party. The app makes API calls to services the user has explicitly configured (Google Drive, OneDrive, Dropbox, Immich, Nextcloud, Synology, OpenWeatherMap) using only the credentials and settings the user has entered. Those are standard user-to-service calls, not developer data collection.

### Is all data encrypted in transit?

**Public cloud traffic uses HTTPS.** Self-hosted image sources default to HTTPS with certificate validation. Immich, Nextcloud and Synology can use plain HTTP or a self-signed/expired certificate only after the user turns on that source's **Allow HTTP or invalid certificate** switch; the app never falls back to a weaker connection by itself. Credentials use AES-256 `EncryptedSharedPreferences`; sensitive operations fail closed if encrypted storage is unavailable. The optional photo-location datasets are downloaded from GitHub over HTTPS and checksum-verified. The Play Store variant does not include `REQUEST_INSTALL_PACKAGES` and receives updates through Google Play.

### Can users request data deletion?

**Yes** — uninstalling the app deletes all locally stored data (credentials, cache, settings). Users can also clear individual credentials in Settings.

### Summary statement (paste into the "Privacy practices" free-text field if available):

```
AndroSaver stores your cloud credentials locally on your device using AES-256 encryption.
It does not collect, transmit, or share any personal data with the developer.
Audio is processed on-device only and is never recorded.
Photos are fetched from your own accounts and cached locally.
No ads. No analytics. No tracking.
```

---

## 7. Behörden-Apps (Government Apps)

**Is this a government app?** → **No**

AndroSaver is an independent screensaver app developed by a private individual. It has no government affiliation.

---

## 8. Finanzfunktionen (Financial Features)

**Does your app offer any of the following?**

| Feature | Answer |
|---------|--------|
| In-app purchases | No |
| Subscriptions | No |
| Paid app | No (free) |
| Cryptocurrency features | No |
| Financial product promotion | No |
| Lending or credit features | No |

**Select:** "This app does not offer financial features."

No financial disclosures are required.

---

## Quick Reference

| Play Console section | Status | Action needed |
|---------------------|--------|---------------|
| Privacy Policy | ✅ Ready | Publish `docs/privacy-policy.md` at a public URL and paste it |
| App Access | ✅ Ready | "All functionality available"; paste test instructions above |
| Ads | ✅ Ready | Select "No ads" |
| Content Rating | ✅ Ready | Complete IARC questionnaire → Everyone / PEGI 3 |
| Target Audience | ✅ Ready | 18+, not for children |
| Data Safety | ✅ Ready | No data collected or shared; HTTPS + encryption; deletion via uninstall |
| Government Apps | ✅ Ready | Select "No" |
| Financial Features | ✅ Ready | Select "No financial features" |
