# Privacy Policy — AndroSaver

*Last updated: December 2026*

## Overview

AndroSaver is an Android TV screensaver app that displays photos from Google Drive or a Synology NAS. This policy explains what data the app handles and how.

## Data We Collect

AndroSaver does not collect, transmit, or store any data on external servers. All data remains on your device or travels directly between your device and the services you configure (Google or your own NAS).

### Google Drive
- You may optionally connect a Google account using OAuth 2.0.
- Your OAuth credentials (client ID, client secret, and access token) are stored locally on your device using Android's SharedPreferences.
- These credentials are used solely to fetch photos from your Google Drive and are never sent to any server other than Google's.

### Synology NAS
- You may optionally enter your NAS address, username, and password.
- These credentials are stored locally on your device using Android's SharedPreferences.
- They are used solely to fetch photos from your NAS and are never sent anywhere else.

### OneDrive
- OAuth credentials are stored locally and used to access your OneDrive.
- Folder and image names, IDs, and folder relationships across the drive are indexed in app-private storage to track changes and select photos. The index is deleted when the app is uninstalled.

### Photos
- Photos are streamed from your configured sources and displayed on screen.
- Photos are not stored, copied, uploaded, or shared.

## Data We Do Not Collect

- We do not collect analytics or usage data.
- We do not serve ads.
- We do not share any data with third parties.
- We do not use any third-party SDKs that collect data.

## Contact

If you have questions about this privacy policy, please open an issue at:
https://github.com/Whichcraft/androsaver/issues
