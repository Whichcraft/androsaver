# AndroSaver

An Android TV screensaver app for the Huawei TV Stick, Amazon Fire TV Stick, and any Android TV device. Choose between a **photo slideshow** (Google Drive, OneDrive, Dropbox, Immich, Nextcloud, Synology NAS, or device storage), a **static image**, a fullscreen **music visualizer**, or a **blank black screen**. Put on some music, let the screen go idle, and AndroSaver turns your TV into an audio-reactive light show that pulses and morphs in real time.

The vendored `psysuals/` reference source is upstream `main` **56ee5b3**
(psysuals 3.29.0). The native Kotlin/GLES port follows it: its 42-effect registry, elapsed-time motion, visual profiles, ten intensity
levels per effect and effect refinements. Scene, bloom and presentation
buffers are cleared on effect changes.

## What's new on the dev channel (since 2.12)

These changes are in the dev builds and not yet in a stable release.

- **Ten intensity levels per effect** replace Off/Low/Medium/High/Max. Level 5
  is each effect's tuned default; Up/Down on the remote move one level.
- **New effects:** Horizon, Caustics, Lanterns, MandalaLoom, PrismTide,
  NovaWeave, SpiralWeave, HexLoom, MoireWeave, LotusBloom and BranchesWeave.
  SpiralWeave replaces Spiral and Mycelium is removed; saved selections move
  to SpiralWeave and Yantra.
- **Reworked effects:** Cube (calm tumble, satellite trails), Tesseract
  (trailing echoes), Magnetar (both bodies pulse with the beat), Synapse
  (grows and shrinks with the music), TriFlux (large triangles turn with the
  music), Tunnel, Ferrofluid, Chromatic and others.
- **Remote:** Left/Right switch effects, as do Channel −/+ where the TV
  passes them on. Play/pause and the other media keys control the music
  player without closing the screensaver.
- **Immich 3.x:** photos and albums are listed through the metadata search,
  and Test Connection checks the configured album.
- **OneDrive subfolders:** OneDrive keeps a local index of the drive and
  updates it step by step, so photos in subfolders are found and large
  drives fill in over several refreshes. OneDrive Setup has an **Include
  subfolders** switch, a photo count and **Find more photos**.
- **Example photos:** five bundled underwater photos are shown until an image
  source is set up, including while a source is switched on but not yet
  configured, and whenever the set-up sources have no photos to show.
- **New app icon:** the "spiral bloom" mark replaces the TV with a night
  landscape in the launcher, the Android TV banner and the store graphics.
- **Only displayable photos:** no source lists TIFF, SVG, Photoshop or camera
  raw files any more; they cannot be decoded and failed every time they came
  up.
- **Dev builds only:** a performance box (effect, resolution, intensity,
  frame time, FPS) and a report that explains why the previous screensaver
  session stopped.

Earlier releases are described in [CHANGELOG.md](CHANGELOG.md).

## Features

### Static Image

Static Image displays one selected photo instead of rotating through a
slideshow. Select a local image with **Background Image**, or use **Browse
Image Sources** to choose one from a configured cloud, NAS, or device source.
The selected remote image is copied into app-private storage, so the static
screen continues to work if the provider is later offline or the temporary
download URL expires. Landscape and portrait behavior can be configured
independently as Fill/Crop, Fit/Letterbox, Original Size/Center, or Stretch.
Fitted and centered images use an automatically derived subdued gradient by
default; **Manual color** exposes a fallback RGB color picker.

Static Image uses the same enabled image providers and credentials as the
slideshow, but selecting an image is explicit. It does not automatically
choose a random provider image.

### Photo Slideshow
- **Google Drive source** — streams photos from a Drive folder using OAuth 2.0 device flow (no Google Play Services required)
- **OneDrive source** — streams photos from Microsoft OneDrive using OAuth 2.0 device flow; works with personal and work/school accounts
- **Dropbox source** — streams photos from a Dropbox folder via OAuth 2.0 authorization code flow; access token auto-refreshed using App Key + App Secret
- **Immich source** — streams photos from a self-hosted [Immich](https://immich.app) server via its REST API; API key auth; optional album filter
- **Nextcloud source** — streams photos from any folder via WebDAV; works with app passwords and self-signed certificates
- **Synology NAS source** — streams photos from any FileStation folder via the Synology DSM REST API; session re-authenticated automatically every 25 minutes
- **Device storage source** — uses photos from the TV's local storage via MediaStore
- All sources can be active simultaneously; images are merged and shuffled
- **Offline cache** — up to 200 images / 150 MiB stored locally; used automatically as a fallback when sources are unreachable
- **Example photos** — five bundled photos are shown until a source is set up, and as a last resort when the sources list no photos and the cache is empty
- Six transition effects: **Crossfade**, **Fade to Black**, **Slide Left**, **Slide Right**, **Zoom In**, **Zoom Out**, plus a **Random** mode
- Configurable time per image (5 s – 30 min) and transition speed (1 – 5 seconds)
- Transition timing is deterministic: the configured image time is always honored, and when **Random** is selected only the effect choice changes
- **Ken Burns effect** — slow pan and zoom animation; each photo always comes to rest centered
- **EXIF orientation** — portrait photos from phones are displayed upright regardless of source
- **Photo date and location** — the photo's EXIF date and approximate offline location appear in the corner when Show Photo Details is enabled; photos without EXIF data show nothing; for Immich the date and place come from the server; the location datasets are a separate download from Settings
- **Open in OneDrive** — long-press OK on a OneDrive photo, when enabled, shows a QR code that opens the current photo in the OneDrive app
- **QR Download** — press Down on a OneDrive photo, when enabled, shows a QR code that downloads the current photo directly without signing in; the link expires after a short time set by Microsoft
- **Remote control** while the slideshow is running:
  - **→** — skip to next image immediately
  - **←** — go back to previous image
  - **OK** (long-press) — show a QR code that opens the current OneDrive photo in the OneDrive app, when QR Open in OneDrive is enabled
  - **↓** — show a QR code that downloads the current OneDrive photo directly without signing in, when QR Download is enabled
  - Any other key — dismiss the screensaver

### Music Visualizer
Designed for listening sessions: start playing music in any app, let the screen idle, and AndroSaver takes over with a fullscreen light show that reacts to every beat.

- Forty-two audio-reactive OpenGL ES 2.0 effects: **Yantra**, **Cube**, **TriFlux**, **Lissajous**, **Tunnel**, **Corridor**, **Nova**, **NovaWeave**, **SpiralWeave**, **Bubbles**, **Plasma**, **Branches**, **BranchesWeave**, **Butterflies**, **FlowField**, **Fireworks**, **Aurora**, **Lattice**, **Magnetar**, **SlimeMold**, **Mobius**, **Chromatic**, **Persistence**, **Synapse**, **Heartbeat**, **Hyperbolic**, **LiquidLight**, **Cymatica**, **Phason**, **Tesseract**, **Ferrofluid**, **ChromaWeave**, **Horizon**, **Caustics**, **Lanterns**, **MandalaLoom**, **PrismTide**, **HexLoom**, **MoireWeave**, **LotusBloom**, **Spectrum**, **Waterfall**
- Reacts to system audio — works with any music or streaming app on the TV
- **Remote control** — use the TV remote while the visualizer is running:
  - **←** / **→** — previous / next visual effect (Channel − / Channel + do the same where the TV passes them on)
  - **↑** / **↓** — increase / decrease intensity (ten levels per effect; 5 is each effect's tuned default)
  - Play/pause, next, previous and the other media keys control the music player and leave the screensaver open
  - Any other key — dismiss the screensaver
- **Music Genre hint** — tunes beat detection to the music style (Auto-detect / Any / Electronic / Rock / Classical); Auto-detect also switches visualizer family when Visual Effect Cycle is set to On. See [genre hint details](#music-genre-hint) below
- Auto-cycle mode rotates through effects on a configurable interval
- Configurable effect and intensity via Settings

### General
- **Clock overlay** — date and time shown in the corner (available in Static Image, Slideshow, and Visualizer modes)
- **Weather widget** — current temperature and conditions from OpenWeatherMap (available in all non-blank modes)
- **Schedule** — restrict the screensaver to a configurable active time window (e.g. 08:00–22:00)
- **Preview mode** — **Start Now** tests the screensaver from the Settings app without activating the system screensaver
- **In-app updater** — checks the build-selected GitHub Release channel on each Settings open; prompts to install if a newer build is available. Standard dev builds use Dev releases and prod builds use Stable releases; the Play Store build uses Google Play updates.
- Registered as a system Dream Service — appears in Android TV's screensaver settings

## Installation

The easiest way to install on an Amazon Fire TV or Android TV device is via the [Downloader app](https://www.aftvnews.com/downloader/):

| Release | Downloader code | Short URL | Notes |
|---------|----------------|-----------|-------|
| Stable  | `7582483` | [aftv.news/7582483](https://aftv.news/7582483) | No debug logging |
| Dev     | `8561102` | [aftv.news/8561102](https://aftv.news/8561102) | Debug logging enabled |

1. Install **Downloader** from the Amazon Appstore or Google Play.
2. Open Downloader and enter the code (or short URL) for the version you want.
3. Follow the on-screen prompts to install the APK.

## Requirements

- Android 5.0+ (API 21)
- Any Android device — optimised for Android TV (tested on Huawei TV Stick and Amazon Fire TV Stick), also works on tablets and phones
- Android Studio with Android SDK 35 and JDK 21 (to build from source)
- `RECORD_AUDIO` permission required for the Music Visualizer (prompted automatically when you select Visualizer mode in Settings)
- `READ_MEDIA_IMAGES` / `READ_EXTERNAL_STORAGE` permission required for the Device Photos source (prompted when you enable the toggle)

## Building from Source

1. Clone the repo and open it in Android Studio.
2. The Gradle wrapper is part of the repository; the first sync downloads Gradle 8.11 through it.
3. Select the build variant in **Build > Select Build Variant**. Variants combine a channel (`dev` or `prod`), a distribution (`standard` or `playstore`) and a build type:
   - `devStandardRelease` — debug logging and dev diagnostics enabled (the Dev APK)
   - `prodStandardRelease` — no debug logging (the Stable APK)
   - `prodPlaystoreRelease` — Play Store bundle without the in-app updater's install permission
4. Build and install via `Run > Run 'app'` or `adb install`.

The published APKs are built, tested and signed by GitHub Actions; see [Continuous integration](docs/architecture.md).

## Setup

### Set up from another device

Long keys and passwords do not have to be typed with the remote. **Settings → Image Sources → Set up from another device** shows an address, a QR code and a six-digit PIN. Open the address on a laptop or phone in the same home network, enter the PIN, fill in the form of one source (Google Drive, OneDrive, Dropbox, Immich, Nextcloud or Synology) and save it.

- Signing in (Google, OneDrive, Dropbox), **Test Connection**, a Synology 2-step code and switching the source on still happen on the device, in the source's own Setup entry, where the values are then filled in.
- Saved keys and passwords are never shown on the page; an empty field keeps what is saved.
- The page exists only while that screen is open, for at most ten minutes, and closes after five wrong PINs. It is plain HTTP inside your network: use it in your own network, not on a shared or public one.

### Google Drive

Google's device-auth flow works without Google Play Services, making it ideal for Huawei devices.

> **Not confirmed to work at present.** AndroSaver asks for read access to all of Drive (`drive.readonly`). Google's documentation for the TV sign-in lists only `drive.file` and `drive.appdata` as allowed, and neither can read photos you already have. If Google refuses, the authorization screen shows Google's reason, for example `invalid_scope`. See `TODO.md`.

1. Go to [Google Cloud Console](https://console.cloud.google.com/) and create a project.
2. Enable the **Google Drive API** (API Library → Google Drive API → **Enable**).
3. Open **Google Auth Platform**. Under **Branding** enter an app name and support email; under **Audience** choose **External** and add your own Google account under **Test users**.
4. Under **Clients** choose **Create client** with application type **"TVs and Limited Input devices"**. Note the client ID and the client secret; the secret is shown in full only once.
5. Open the **AndroSaver Settings** app on your TV.
6. Tap **Google Drive Setup** and enter:
   - **OAuth Client ID** — from your Google Cloud project
   - **OAuth Client Secret** — from your Google Cloud project
   - **Include subfolders** — off by default; turn on to also use the photos in the folders below the selected one (up to 200 folders)
   - **Folder ID** *(optional)* — leave blank to use the root of My Drive. A folder on a shared drive can be used too. A changed Folder ID is saved when you leave the screen; no new authorization is needed.
7. Tap **Authorize with Google** — the screen displays a short code and a URL.
8. On any other device, visit the URL and enter the code.
9. Return to Settings and enable the **Google Drive** toggle.

> **Testing status:** while the project's publishing status is "Testing", Google issues refresh tokens that expire after 7 days, so the authorization has to be repeated weekly. Publishing the app under **Audience** removes that limit.

> **Getting a Folder ID:** Open Google Drive in a browser, navigate to the folder, and copy the ID from the URL (`/drive/folders/<FOLDER_ID>`).

### OneDrive

Microsoft's device auth flow works without a browser redirect, making it ideal for Android TV.

Personal Microsoft accounts (outlook.com, hotmail.com, live.com) and work or school accounts are both supported. AndroSaver does not ship its own Microsoft app ID, so you register one yourself once. The registration is free, but a personal Microsoft account needs a directory first; see the note below the steps if the registration is refused.

1. Go to the [Microsoft Entra admin center](https://entra.microsoft.com) and sign in (the Azure portal at portal.azure.com offers the same pages under **Microsoft Entra ID**).
2. Open **Entra ID → App registrations → New registration**.
3. Give it any name; under **Supported account types** select **Any Entra ID Tenant + Personal Microsoft accounts** (older screens call it *Accounts in any organizational directory and personal Microsoft accounts*).
4. Select **Register**. No redirect URI or platform is needed for the device code sign-in.
5. Under **Manage → Authentication**, in the advanced settings, set **Allow public client flows** to **Yes** and save.
6. Copy the **Application (client) ID** from the overview page.
7. Open **AndroSaver Settings** on your TV.
8. Tap **OneDrive Setup** and enter:
   - **Client ID** — the Application (client) ID from step 6
   - **Folder Path** *(optional)* — leave blank for root, or enter e.g. `/Photos`
   - **Include subfolders** — enabled by default; turn off to use only images directly in the selected folder
   - Changing the folder path saves it without reauthorization and rebuilds the OneDrive index on the next refresh.
9. Tap **Authorize with Microsoft** — the screen shows a URL and a short code.
10. On any other device, visit the URL and enter the code.
11. Return to Settings and enable the **OneDrive** toggle.

#### Personal Microsoft account: "create applications outside of a directory"

With a personal Microsoft account that has never used Azure, step 2 is refused with *"The ability to create applications outside of a directory has been deprecated. You may get a new directory by joining the M365 Developer Program or signing up for Azure."* Microsoft no longer lets such an account register an application on its own:

1. Sign up for Azure at [azure.microsoft.com/free](https://azure.microsoft.com/free) with the same Microsoft account. The sign-up is free, but as far as we can tell Microsoft asks for a phone number and a credit card to verify you. It creates a directory (tenant) for your account.
2. Sign in to the [Microsoft Entra admin center](https://entra.microsoft.com) again and continue with step 2 above. The registration now works, and the application ID it gives you signs in your personal OneDrive.

The Microsoft 365 Developer Program named in the message does not help: individuals can join, but are told they do not qualify for the sandbox that would provide a directory. The registration itself and the use of the application ID cost nothing, and the Azure account is not used for anything else. AndroSaver does not ship an application ID of its own, so this one-time step is needed.

OneDrive builds a local image index gradually and selects randomly from all indexed photos in the configured folder. Initial indexing can take multiple refreshes, especially for large drives. OneDrive Setup shows the indexed photo count for the selected folder. Use **Find more photos** to process up to four more index pages immediately; repeat if needed. After an update finds no new photos in the selected folder, the count is shown as `n/n`. This does not guarantee indexing is complete: later pages may contain more photos.

Optional: in **OneDrive Setup**, enable **QR Open in OneDrive** to long-press OK and get a QR code that opens the current photo in the OneDrive app. This creates a view-only sharing link per photo. Anyone who has that link can open the photo, and the link stays until you remove it in OneDrive (select the photo, then **Manage access**). Authorization requests `Files.ReadWrite` only while this option is on; when it is off, only `Files.Read` is requested. Turning this option on or off clears the existing OneDrive authorization and requires re-authorization once with the new permission.

Optional: enable **QR Download** in **OneDrive Setup** to press Down on a OneDrive photo and get a QR code for a fresh preauthenticated download link from Microsoft. The link expires after a short time set by Microsoft; it needs no additional permission or re-authorization.

Both QR options also work for photos loaded from the offline cache, which keeps each photo's stable OneDrive link endpoints. The link itself is still created online, so the code fails to load while OneDrive is unreachable.

### Dropbox

1. Go to [dropbox.com/developers](https://www.dropbox.com/developers) → **App Console → Create app**.
2. Set access to **Full Dropbox** (or **App folder** if you prefer) and name the app. The access type cannot be changed later.
3. On the **Permissions** tab tick **files.metadata.read** and **files.content.read**, then **Save changes**. Do this before authorizing: a token keeps the permissions it was issued with.
4. From the **Settings** tab, copy the **App key** and the **App secret** (select **Reveal app secret**).
5. Open **AndroSaver Settings** on your TV.
6. Tap **Image Sources → Dropbox Setup** and enter:
   - **App Key** and **App Secret** from step 4
   - **Folder Path** *(optional)* — leave blank for root, or enter e.g. `/Photos`
   - **Include subfolders** — off by default; turn on to also use the images in all folders below the selected one
7. Tap **Authorize with Dropbox** — the screen displays a URL.
8. On any other device, visit the URL and sign in to Dropbox.
9. Dropbox shows a short code — paste it back into the TV and tap **Submit Code**.
10. Return to Settings and enable the **Dropbox** toggle.

> Access tokens are refreshed automatically using the App Key + App Secret; no re-authorization is needed unless you revoke the app or change its permissions. An app in Development status is limited to its owner and a small number of additional users.

### Immich

1. In Immich web UI, go to **Account Settings → API Keys** and create a new key. If you limit the key's permissions, it needs **asset.read** (to list photos) and **asset.view** (to load them).
2. Open **AndroSaver Settings** on your TV.
3. Tap **Immich Setup** and fill in:

   | Field | Description |
   |-------|-------------|
   | **Host / IP** | e.g. `192.168.1.50` or `photos.example.com` |
   | **Port** | `2283` (default) or `443` (HTTPS) |
   | **Use HTTPS** | Enable if your Immich instance uses HTTPS |
   | **Allow HTTP or invalid certificate** | Enable only for a deliberately insecure HTTP or self-signed/expired HTTPS endpoint |
   | **API Key** | The key generated in Immich Account Settings |
   | **Album ID** | Optional — paste an album UUID to show only that album; leave blank for all photos |

4. Tap **Test Connection** to verify, then **Save** and enable the **Immich** toggle in Settings.

> To get an album's UUID: open the album in Immich and copy the UUID from the URL (`/albums/<uuid>`).

### Nextcloud

1. Open **AndroSaver Settings** on your TV.
2. Tap **Nextcloud Setup** and fill in:

   | Field | Description |
   |-------|-------------|
   | **Host / IP** | e.g. `cloud.example.com` or `192.168.1.50` |
   | **Port** | `443` (HTTPS) or `80` (HTTP) |
   | **Use HTTPS** | Enable for HTTPS |
   | **Allow HTTP or invalid certificate** | Enable only for a deliberately insecure HTTP or self-signed/expired HTTPS endpoint |
   | **Username** | Your Nextcloud username |
   | **Password / App Password** | Your Nextcloud password, or an app password from Nextcloud's Security settings |
   | **Image Folder Path** | e.g. `/Photos` or `/family/Pictures` |
   | **Include subfolders** | Off by default; turn on to also use the photos in the folders below it (up to 200 folders) |

3. Tap **Test Connection** to verify — a success message names the connection type (for example "HTTPS (certificate verified)"). The test signs in, lists the folder and reports how many photos it found (with **Include subfolders**, those below it too); an empty or missing folder is named.
4. Tap **Save**, then enable the **Nextcloud** toggle in Settings.

> **App passwords** are recommended: in Nextcloud, go to Settings → Security → Devices & Sessions → Create new app password.

### Synology NAS

1. Open **AndroSaver Settings** on your TV.
2. Tap **Synology NAS Setup** and fill in:

   | Field | Description |
   |-------|-------------|
   | **Host / IP** | e.g. `192.168.1.100` or `nas.local` |
   | **Port** | `5000` (HTTP) or `5001` (HTTPS) |
   | **Use HTTPS** | Enable if your DSM uses HTTPS |
   | **Allow HTTP or invalid certificate** | Enable only for a deliberately insecure HTTP or self-signed/expired HTTPS endpoint |
   | **Username** | A DSM account with FileStation access |
   | **Password** | DSM account password |
   | **2-step verification code** | Only for an account with 2-step verification: enter a current code once, then tap **Test Connection** or **Save**. DSM then remembers this device (as "AndroSaver") and no further code is needed. The code is not stored. Needs DSM 7 or a DSM 6 that offers sign-in version 6. |
   | **Image Folder Path** | Starts with a shared folder name, e.g. `/photo/Holidays` or `/homes/alice/Pictures`. Required: there is no default, because shared folder names differ from NAS to NAS. A missing leading `/` is added. |
   | **Include subfolders** | Off by default; turn on to also use the photos in the folders below it (up to 200 folders) |

3. Tap **Test Connection** to verify — a success message names the connection type (for example "HTTPS (certificate verified)"). The test signs in, lists the folder and reports how many photos it found (with **Include subfolders**, those below it too); an empty or missing folder is named. A refused sign-in names the reason, for example a wrong password, 2-step verification or an address DSM has blocked.
4. Tap **Save**, then enable the **Synology NAS** toggle in Settings.

### Supported Image Formats

| Source | Formats |
|--------|---------|
| Google Drive | JPEG, PNG, GIF, WebP, BMP, HEIC/HEIF, AVIF (by MIME type) |
| OneDrive | JPEG, PNG, GIF, WebP, BMP, HEIC/HEIF, AVIF (by MIME type) |
| Dropbox | `jpg`, `jpeg`, `png`, `gif`, `webp`, `bmp`, `heic`, `heif`, `avif` (by file extension) |
| Immich | Any `IMAGE` type asset (as classified by Immich); the app loads Immich's rendered preview, so the original format does not matter |
| Nextcloud | A matching `image/` MIME type, otherwise `jpg`, `jpeg`, `png`, `gif`, `webp`, `bmp`, `heic`, `heif`, `avif` by file extension; TIFF, SVG and raw files are skipped |
| Synology NAS | `jpg`, `jpeg`, `png`, `gif`, `webp`, `bmp`, `heic`, `heif`, `avif` (by file extension) |
| Device Photos | JPEG, PNG, GIF, WebP, BMP, HEIC/HEIF, AVIF; TIFF and camera raw files are skipped |

HEIC/HEIF photos are shown on Android 9 and later, AVIF on Android 12 and later; on older devices they are left out, because the system cannot decode them.

No source lists a format Android cannot decode: TIFF, SVG, Photoshop and camera raw files are left out everywhere.

### Local Storage

Enable the **Device Photos** toggle in Settings and allow the permission to read photos. If it was denied before and Android no longer asks, the app says so and opens its Android settings page, where the permission can be allowed. No additional setup is required — AndroSaver reads images from the device's external storage via MediaStore (up to 500 photos, sorted by most recent).

### Default Images

AndroSaver shows the photos bundled in `app/src/main/assets/default_images/` while no image source is set up (a new install, or sources that are switched on but not configured). Once a source is set up, its photos replace the bundled ones. The bundled photos come back as a last resort when the set-up sources list no photos and nothing is in the offline cache, and they give way again as soon as a source delivers photos. While they stand in, a notice at the bottom left reads "No images found, showing example photos".

The app ships with five underwater photos by the author: whale shark, manta, green turtle, squid and frogfish. Each is 2560×1440 (16:9), JPEG, 160–590 KB, with metadata removed and the author's watermark in the lower right corner; together they add about 1.7 MB to the APK. They are © Tom Stocker and, like the rest of this repository, all rights reserved.

To change the set, put JPEG, PNG, WebP, GIF or BMP files into that folder and commit; they are included in the next build. Use exactly 16:9 so a photo fills the screen without bars, and 2560×1440 so the slow zoom stays sharp.

### Weather

1. Get a free API key from [openweathermap.org](https://openweathermap.org/api).
2. Open **AndroSaver Settings** and enter the **City** and the **OpenWeatherMap API Key**.
3. Enable the **Weather** toggle.

### Preview

Select **Start Now** in the Settings app to test the screensaver immediately without waiting for the system idle timeout.

### Activating the Screensaver

- **Android TV:** Settings → Device Preferences → Screen saver → Select **AndroSaver**
- **Tablet / Phone:** Settings → Display → Screen saver → Select **AndroSaver** *(exact path varies by Android version and OEM)*
- The screensaver activates automatically when the device is idle (TV) or charging and idle (tablet/phone).

### Using on a Tablet or Phone

AndroSaver works on any Android device — not just Android TV. All features (photo slideshow, music visualizer, clock, weather) work as-is.

A few differences compared to TV:

- **Remote navigation** (← → or Channel +/− to switch effects, ← → to skip photos, ↑ ↓ to adjust intensity) requires a connected keyboard or D-pad. Without one, the screensaver still runs; you just can't switch effects mid-session.
- **Touch dismisses the screensaver** in slideshow mode — this is standard Android behaviour.
- The screensaver activates while the device is **charging and idle**, rather than just idle.

## Settings Reference

All options are configured in the **AndroSaver Settings** app. The top-level **Screensaver Mode** picker switches between Slideshow, Static Image, Visualizer, and Blank (Black) — only the relevant settings are shown.

### Static Image

| Setting | Options | Default | Description |
|---------|---------|---------|-------------|
| **Background Image** | Local image picker | — | Select the image to display |
| **Browse Image Sources** | Configured providers | — | Download and retain one selected provider image privately |
| **Landscape Image Behavior** | Fill/Crop, Fit/Letterbox, Original Size/Center, Stretch | Fit | Rendering for landscape and square images |
| **Portrait Image Behavior** | Fill/Crop, Fit/Letterbox, Original Size/Center, Stretch | Fit | Rendering for portrait images |
| **Unused Space Background** | Auto image gradient, Manual color | Auto image gradient | Background behind fitted or centered images |
| **Manual Unused Space Color** | colour picker | black | Shown only with Manual color |

Static Image has no transition timer or Ken Burns animation. The selected
image remains in place until it is replaced or the screensaver mode changes.

### Photo Slideshow

#### Image Sources

Tap **Image Sources** on the main Settings screen to open the sources sub-page. A summary of currently-active sources is shown on the entry (e.g. "Google Drive, Dropbox"). Press Back to return to main Settings.

| Setting | Description |
|---------|-------------|
| **Google Drive** toggle | Enable/disable fetching images from Google Drive |
| **Google Drive Setup** | Configure OAuth credentials and folder |
| **OneDrive** toggle | Enable/disable fetching images from Microsoft OneDrive |
| **OneDrive Setup** | Authorize with Microsoft account and set folder path |
| **Dropbox** toggle | Enable/disable fetching images from Dropbox |
| **Dropbox Setup** | Configure App Key/Secret and authorize |
| **Immich** toggle | Enable/disable fetching images from a self-hosted Immich server |
| **Immich Setup** | Configure host, API key, and optional album ID |
| **Nextcloud** toggle | Enable/disable fetching images from a Nextcloud instance |
| **Nextcloud Setup** | Configure host, credentials, and folder path |
| **Synology NAS** toggle | Enable/disable fetching images from a Synology NAS |
| **Synology NAS Setup** | Configure host, credentials, and folder path |
| **Device Photos** toggle | Enable/disable fetching images from local device storage |

All sources can be enabled at the same time — images from all sources are merged and shuffled. When no source is reachable, the last-fetched images are loaded from the local cache. If the cache is empty as well, the bundled example photos are shown with the notice "No images found, showing example photos" at the bottom left until a source delivers photos again.

#### Slideshow

| Setting | Options | Default | Description |
|---------|---------|---------|-------------|
| **Time per Image** | 5 s, 10 s, 15 s, 30 s, 1 min, 2 min, 5 min, 10 min, 15 min, 20 min, 30 min | 10 s | How long each image is displayed |
| **Transition Speed** | 1 s, 2 s, 3 s, 4 s, 5 s | 2 s | Duration of the animation between images |
| **Transition Effect** | Crossfade, Fade to Black, Slide Left, Slide Right, Zoom In, Zoom Out, Random | Crossfade | Animation style used between images |
| **Ken Burns Effect** | On / Off | On | Slow pan and zoom applied to each photo |
| **Landscape Image Behavior** | Fill/Crop, Fit/Letterbox, Original Size/Center, Stretch | Fit | Rendering for landscape and square photos |
| **Portrait Image Behavior** | Fill/Crop, Fit/Letterbox, Original Size/Center, Stretch | Fit | Rendering for portrait photos |
| **Unused Space Background** | Auto image gradient, Manual color | Auto image gradient | Background behind fitted or centered photos |
| **Manual Unused Space Color** | colour picker | black | Shown only with Manual color |

| Effect | Description |
|--------|-------------|
| **Crossfade** | Old image fades out while new image fades in simultaneously |
| **Fade to Black** | Old image fades to black, then new image fades in |
| **Slide Left** | New image slides in from the right, old slides out to the left |
| **Slide Right** | New image slides in from the left, old slides out to the right |
| **Zoom In** | New image scales up from slightly smaller while fading in |
| **Zoom Out** | Old image scales up and fades out as new image fades in |
| **Random** | A different effect is picked at random for each transition |

Transition notes:
The configured "Time per Image" is the dwell time for each displayed photo. Transition duration is controlled separately by "Transition Speed" and is added on top. In "Random" mode, only the effect selection is randomized; slide timing is not.

### Music Visualizer

| Setting | Options | Default | Description |
|---------|---------|---------|-------------|
| **Enable audio response** | action | — | Grants the Android audio permission the visualizer needs to hear the music; effects also run without it |
| **Visual Effect Cycle** | Off, On, Random | On | Off leaves the current effect until changed with the remote; On cycles through the enabled effects in registry order; Random chooses randomly |
| **Visual profile** | Auto / Laptop / TV | Auto | Motion/light response independently of render resolution |
| **Active Effects** | Any combination of the 42 effects | All | Selects which effects are included when cycling is On or Random; at least one must remain selected |
| **Effect Intensity** | Levels 1 to 10 | 5 | How strongly the visuals react to the music. Each effect has its own range: 5 is its tuned default, 1 the calmest setting that still follows the music, 10 the strongest it handles well |
| **Auto-Cycle Interval** | Off, 1 min, 2 min, 5 min, 10 min, 15 min | 2 min | How often the screensaver switches to the next effect |
| **Music Genre** | Auto-detect, Any, Electronic, Rock, Classical | Any | Tunes beat-detection frequency weighting; Auto-detect analyzes the spectrum every 30 seconds and can switch visualizer family when Visual Effect Cycle is On |

#### Remote Control (while visualizer is running)

| Key | Action |
|-----|--------|
| **←** | Previous effect |
| **→** | Next effect |
| **Channel −** / **Channel +** | Previous / next effect, on setups where the TV passes these keys to the device |
| **↑** | Increase intensity (one of ten levels) |
| **↓** | Decrease intensity (one of ten levels) |
| Play/pause, next, previous and other media keys | Passed to the music player; the screensaver stays open |
| Any other key | Dismiss the screensaver |

Media control is left to the remote's media keys: they go to the active music player (for example Spotify or Tidal) and are not used by the visualizer. Many TVs keep Channel +/− for themselves, so those keys only switch effects where they reach the device.

Intensity changes made with the remote are saved and reflected in Settings. The saved level applies to every effect; each effect turns it into its own strength. A value saved by the former Off/Low/Medium/High/Max setting is converted once to its nearest level (Low, the former default, becomes 5).

#### Music Genre Hint

The genre setting adjusts how the beat-detection algorithm weights the low-frequency bins used for beat detection, making visuals more or less reactive to different frequency ranges. **Auto-detect** analyzes the spectrum every 30 seconds, applies the detected genre hint, and—when Visual Effect Cycle is set to On—switches to a matching visualizer family.

Beat detection works on the lowest 20 FFT bins (roughly 0–860 Hz at 44100 Hz / 512-bin FFT). Each bin gets a weight multiplier; the weighted average of those 20 bins is compared against a short-term running average to detect transients. The genre presets affect those bins as follows:

| Genre | Bins boosted | Bins reduced | Net effect |
|-------|-------------|--------------|------------|
| **Any** | — (all ×1.0) | — | Flat — treats all bass frequencies equally |
| **Auto-detect** | Applies the detected Electronic, Rock, Classical, or Any preset | — | Re-evaluates from the FFT spectrum every 30 seconds after the detection window; may also select a matching visualizer family when cycling is On |
| **Electronic** | Bins 0–19 (~0–860 Hz) ×1.5 | — | Stronger response to low-frequency transients |
| **Rock** | — | — | Neutral weighting on the beat-detection bins; the genre label is still available for automatic classification and mode selection |
| **Classical** | — | Bins 0–19 (~0–860 Hz) ×0.6 | Reduced response to low-frequency transients |

If the visuals feel sluggish or fire on every bass rumble, try switching genre to match what is playing.

#### Remote Control (while slideshow is running)

| Key | Action |
|-----|--------|
| **→** | Skip to next image |
| **←** | Go back to previous image |
| **OK** (long-press) | Show a QR code that opens the current OneDrive photo in the OneDrive app, when QR Open in OneDrive is enabled |
| **↓** | Show a QR code that downloads the current OneDrive photo directly without signing in, when QR Download is enabled |
| Any other key | Dismiss the screensaver |

Manually skipping resets the auto-advance timer so the new image gets a full display duration. Long-press OK and Down are only intercepted for OneDrive photos when the matching QR option is enabled; otherwise a short OK press or Down still dismisses the screensaver.

### Display Overlays

These settings apply in **Static Image, Slideshow, and Visualizer modes**.

| Setting | Options | Default | Description |
|---------|---------|---------|-------------|
| **Show Clock** | On / Off | Off | Display the time and date in the corner |
| **Show Photo Details** | On / Off | Off | Slideshow only: display the EXIF date and approximate offline location of the photo in the corner; a photo without EXIF data shows nothing |
| **Allow Device Photo Locations** | Android 10+ | — | Shown while Show Photo Details and the Device Photos source are both enabled; allows reading GPS metadata from device photos |
| **Photo Location Data** | — | — | Shown while Show Photo Details is enabled or the data is installed; tap to download the offline city and country data (about 0.75 MB) from GitHub; after download, tap again for attribution and source links |
| **Show Weather** | On / Off | Off | Show current weather in the corner |
| **City** | text | — | City name passed to OpenWeatherMap |
| **OpenWeatherMap API Key** | text | — | Free API key from openweathermap.org |
| **Show Performance Overlay** | On / Off | Off | Dev builds only: a box over the visualizer with the effect, resolution, intensity level and gain, frame time and FPS |

When **Show Photo Details** is enabled, the photo's EXIF date and time appear in the bottom-right corner. A photo without readable EXIF data shows nothing. The app reads the first 128 KiB of a remote photo for this, which covers JPEG and usually HEIC; PNG and WebP files that keep their EXIF data elsewhere show nothing, and for Immich photos the date and place are the ones the Immich server reports, because the previews the app loads carry no EXIF data (the place then needs no Photo Location Data). If GPS coordinates are present, the nearest city within 20 km and country are shown; otherwise only the country is shown when known. Location lookup is offline and approximate. On Android 10 and later, enabling **Show Photo Details** while the Device Photos source is on asks for **Allow Device Photo Locations** to permit reading GPS metadata from device photos. The city and country datasets are not included in the APK: tap **Photo Location Data** in Settings to download them from GitHub over HTTPS (about 0.75 MB); the download contains no photo or location information, and both files are checked against their SHA-256 checksums before use. Without the downloaded data, only the date appears. City data is from [GeoNames](https://www.geonames.org/) cities15000 ([CC BY 4.0](https://creativecommons.org/licenses/by/4.0/)); country boundaries are from [Natural Earth](https://www.naturalearthdata.com/) 110m (public domain). Tapping an installed **Photo Location Data** row shows the attribution and source links in the app. The datasets are maintained under `app/geodata`, documented in `app/geodata/README.md`.

### General Settings

| Setting | Options | Default | Description |
|---------|---------|---------|-------------|
| **Enable Schedule** | On / Off | Off | Restrict the screensaver to an active time window |
| **Start Hour** / **End Hour** | 12 AM – 11 PM, by the hour | 8 AM / 10 PM | Hour range during which the screensaver is allowed to run; a range across midnight is allowed, and equal hours mean always active |

### Advanced

Maintenance of sources, saved data and credentials.

| Setting | Options | Default | Description |
|---------|---------|---------|-------------|
| **Source status** | — | — | Every source with its last successful refresh and failure details; Retry now |
| **Saved diagnostics** | — | — | View, copy or clear saved failure reports without clearing accounts or settings |
| **Report a problem on GitHub** | — | — | Shows a QR code. Scanned with a phone, it opens a GitHub issue form with the app version, device model, Android version and the latest saved reports filled in (newest first, shortened, none older than seven days). Nothing is sent by the TV; the report exists only once you submit the form (a GitHub account is needed, and issues are public) |
| **Saved images by source** | — | — | Manage offline copies, including disabled sources. Copies of a signed-out or replaced account, or of a former folder, are deleted when you leave that source's setup screen |
| **Reset stored credentials** | — | — | After a confirmation, deletes every saved password, token, client ID and API key (including the weather key) and the encryption key, and signs out every source. The offline copies of their photos are deleted as well. For a device where every setup screen reports "Secure credential storage is unavailable". Other settings are kept |

### About

| Setting | Options | Default | Description |
|---------|---------|---------|-------------|
| **AndroSaver** (version row) | — | — | Shows installed version and automatic channel; tapping installs a newer build when one is available (checked automatically each time Settings opens) |

#### Visual Effects

See [docs/visualizer-music-reactivity.md](docs/visualizer-music-reactivity.md) for the maintained, implementation-oriented breakdown of how each effect reacts to bass, mid, treble, and beat signals. The root-level file is retained only as a compatibility pointer.

| Effect | Description |
|--------|-------------|
| **Yantra** | Psychedelic sacred-geometry mandala with 7 concentric polygon rings, web connections, and neon spokes; rings spin at graduated speeds and kick outward on every beat |
| **Cube** | Fitted dual cubes with a calm tumble; beats swing the rotation and bump the size, and two satellites leave long trailing ribbons and echo cubes |
| **TriFlux** ✨ | Antialiased triangle mosaic with two rainbow sweeps; a beat edge activates a fitted foreground tile that turns with the music (faster with bass, mids and treble, kicked by beats) and returns through elapsed-time spring motion |
| **Lissajous** | Stable 3:2:5 knot with time-sampled trails and smooth bounded motion |
| **Tunnel** | Forward-only ride through a curving neon tube; bass and mids raise the speed, beats send a light pulse towards the viewer |
| **Corridor** ✨ | First-person ride down a solid neon corridor — perspective walls, neon ribs and gates, wall light bars that follow the spectrum; bass drives speed; every beat sends a pulse of light down the corridor |
| **Nova** | Waveform kaleidoscope with 7-fold mirror symmetry across 4 spinning layers |
| **NovaWeave** | A sevenfold kaleidoscope of four woven rings and two star outlines; each ring's waveform follows one band and beat rises throw the rings outward on springs |
| **SpiralWeave** | A woven vortex of logarithmic spiral arms streaming outward; bass speeds the travel, beat rises make the vortex jump and launch a ring, mids wind the arms tighter, treble sparkles |
| **Bubbles** | Translucent full-screen rising bubbles driven by bass energy; synchronised beat pulse |
| **Plasma** | Seven-wave full-screen plasma with slow phase, smoothed bounded domain warp and separate light accents |
| **Branches** ✨ | Psychedelic fractal lightning tree — nine neon arms split recursively to depth 7 with glowing halos and bright cores; mid frequencies twist branch angles live; beats fire extra arms |
| **BranchesWeave** | A woven fractal tree: seven trunks fork six times into a lattice of arches, every branch a twisted pair of threads; bass makes the tree breathe, beats send a pulse from the centre to the tips, mids open the forks, treble lights the fork nodes |
| **Butterflies** | Neon butterfly pairs in mutual-pursuit spirals with periodic wander breaks, synchronized wing phases, and beat-fired sparkles |
| **FlowField** | 8 000+ rainbow particles surfing a continuously evolving field; bass pulls toward center, treble scatters, and beats reshape the flow. Particles are drawn as GL points from a grid-sampled field so TV boxes keep a smooth frame rate |
| **Fireworks** | Firework rockets arc upward, explode into glowing embers, and auto-launch in the background; beats fire extra rockets |
| **Aurora** | Five layered Northern Lights curtains with additive glow; bass billows amplitude, treble drives shimmer speed, and beats trigger bloom flashes |
| **Lattice** | Profile-based crystal grid with smoothed scale and elapsed-time decay |
| **Magnetar** | Two magnetars on a dark sky: 4 000 particles stream from a warm source into a cool, ringed sink; both bodies swell and flare with the beat |
| **SlimeMold** | Physarum-style agent simulation with trail diffusion and a finer TV-size grid; beats teleport part of the colony back toward center |
| **Mobius** | Solid shaded Mobius ribbon standing upright in the screen plane, fitted to the viewport, with a light shiver on beats |
| **Chromatic** | Raindrop ripples whose rims split into a clean spectral band; treble widens the band |
| **Persistence** | Five rigid solids with smooth axis reversals, speed accents and colour drift |
| **Synapse** | Gradual branch births and oldest-node retirement with surviving signals; the network size follows the music (48 points in silence, up to 150 in busy passages) and new dots arrive with a flash, with firing rings, spark bursts and red/blue beat fringes |
| **Heartbeat** | Expanding morphing rings that swing between circular and polygonal forms and pulse in layered neon glows |
| **Hyperbolic** | Connected sphere facets that lift, hinge and sink with shaded walls |
| **LiquidLight** | Fluorescent dye-like interference waves |
| **Cymatica** | Smoothly weighted Chladni modes and gradient-following sand |
| **Phason** | Seven-wave full-resolution GLES interference with slow bounded pulse |
| **Tesseract** | Projected rotating 4-D hypercube wireframe with eight trailing echoes and a ribbon along every vertex path |
| **Ferrofluid** | Metallic liquid envelope with sharp magnetic peaks and surface lighting |
| **ChromaWeave** | Eightfold iridescent ribbons and breathing petals; bass opens the weave, treble lights fine cyan glints; on slow GPUs the field resolution drops (down to 512x288, upscaled) until frames reach about 30 FPS |
| **Horizon** | Spectrum-shaped mountain ridges scroll toward the camera through a valley, toward a sun under a starry sky |
| **Caustics** | Light on the floor of a pool; bass sharpens the net, mids drive the wind, treble adds glints, beats drop ripples |
| **Lanterns** | Paper lanterns rising over a dark lake with shimmering reflections; beats release new lanterns |
| **MandalaLoom** | A slow tunnel of woven sixfold rings travelling outward; beat rises launch a gold ring, mids speed and twist the bands, treble sparkles on the crossings; on slow GPUs the field resolution drops (down to 512x288, upscaled) until frames reach about 30 FPS |
| **PrismTide** | Caustic light on a slow sea whose seams split into red, green and blue lines; bass deepens the swell, mids open the colour split, treble adds glints |
| **HexLoom** | An endless honeycomb of woven rosettes; bass makes the cells swell, beats send a wave of light outward, treble brightens the cell seams |
| **MoireWeave** | Two orbiting ring systems interlacing into moire fringes; bass moves the poles apart, mids speed the rings, treble lights the thread crossings |
| **LotusBloom** | A mandala of four rings of glass petals around a jewel; bass opens the flower, beats send a bloom of light outward, treble sparkles on the outlines |
| **Spectrum** | Log-spaced spectrum analyser with peak markers and waveform overlay |
| **Waterfall** | Scrolling time-frequency spectrogram; beat flashes the leading edge |

## Architecture

```
ScreensaverService (DreamService)
  └── ScreensaverEngine
        ├── Photo Slideshow mode
        │   ├── GoogleDriveSource    ← Drive REST API v3 + OAuth token refresh
        │   ├── OneDriveSource       ← Microsoft Graph API + OAuth token refresh
        │   ├── DropboxSource        ← Dropbox API v2 + OAuth token refresh
        │   ├── ImmichSource         ← Immich REST API + API key auth
        │   ├── NextcloudSource      ← WebDAV PROPFIND + Basic Auth
        │   ├── SynologySource       ← Synology DSM FileStation API; re-login every 25 min
        │   ├── LocalStorageSource   ← MediaStore device photos
        │   ├── DefaultImagesSource  ← bundled example photos until a source is set up, and as last resort
        │   ├── ImageCache           ← offline fallback (200 images / 150 MiB)
        │   ├── Ken Burns animator   ← pan/zoom per photo; always ends centered
        │   ├── transition pipeline  ← per-slot Glide targets + transition/session guards
        ├── Music Visualizer mode
        │   ├── AudioEngine          ← Android Visualizer API, FFT + beat detection
        │   └── VisualizerView (GLSurfaceView)
        │       └── VisualizerRenderer (OpenGL ES 2.0)
        │           └── 42 × BaseMode  ← Yantra, Cube, TriFlux, Lissajous, Tunnel,
        │                                 Corridor, Nova, NovaWeave, SpiralWeave,
        │                                 Bubbles, Plasma, Branches, BranchesWeave,
        │                                 Butterflies, FlowField, Fireworks,
        │                                 Aurora, Lattice, Magnetar,
        │                                 SlimeMold, Mobius, Chromatic, Persistence,
        │                                 Synapse, Heartbeat, Hyperbolic,
        │                                 LiquidLight, Cymatica, Phason, Tesseract,
        │                                 Ferrofluid, ChromaWeave, Horizon, Caustics,
        │                                 Lanterns, MandalaLoom, PrismTide,
        │                                 HexLoom, MoireWeave, LotusBloom,
        │                                 Spectrum, Waterfall
        ├── Clock overlay            ← date/time updated every minute
        ├── Photo details            ← EXIF date and offline place (PhotoShare, OfflineGeocoder)
        ├── OneDrive QR codes        ← sharing link / download link (PhotoShare)
        ├── WeatherFetcher           ← OpenWeatherMap, cached 30 min
        └── Schedule check          ← restricts active hours

SettingsActivity
  ├── SettingsFragment             ← main screen
  │   └── SourcesFragment          ← Image Sources sub-screen (back-stack navigation)
  ├── GoogleDriveSetupActivity → GoogleAuthActivity (device flow)
  ├── OneDriveSetupActivity → OneDriveAuthActivity (device flow)
  ├── DropboxSetupActivity → DropboxAuthActivity (auth code flow)
  ├── ImmichSetupActivity
  ├── NextcloudSetupActivity
  ├── SynologySetupActivity
  └── PreviewActivity              ← in-app screensaver preview

UpdateChecker                      ← checks version.json on GitHub Releases (Stable/Dev)
UpdateInstaller                    ← downloads APK via OkHttp, installs via FileProvider
```

Images are loaded with [Glide](https://github.com/bumptech/glide) (OkHttp3 backend), scaled to display resolution, and rendered across two alternating `ImageView`s with configurable transition effects. The slideshow pipeline tracks one Glide target per image slot, explicitly clears stale loads before reuse, ignores late callbacks from older transition sequences, and guards slideshow start/refresh work with a session token so old async results cannot corrupt a newer run. Glide applies embedded EXIF orientation during decoding for local, cached, and remote images. The visualizer is a Kotlin/OpenGL port of [psysuals](https://github.com/Whichcraft/psysuals).

## Privacy

Credentials (OAuth tokens, API keys, passwords) are stored on-device through Android EncryptedSharedPreferences; the app fails closed rather than writing sensitive values in plaintext if encrypted storage is unavailable. No data is sent to any third party except:
- The cloud service you configure (Google, Microsoft, Dropbox, your Immich/Nextcloud/Synology server)
- OpenWeatherMap (if the weather widget is enabled)
- GitHub Releases (to check for updates — only a version manifest is fetched; no identifying information is sent)

## License

All Rights Reserved — see [LICENSE](LICENSE).
