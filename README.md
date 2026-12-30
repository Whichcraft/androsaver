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

## psysuals 3.20 Android backport (historical)

- Removed Morphogenesis and Mandelbox; 32 active effects now match upstream.
- Added elapsed-time motion, separate smooth geometry/light response, and saved visual profiles.
- Reworked Hyperbolic sphere facets, metallic Ferrofluid, seven-wave Phason, gradual Synapse growth and stable Cymatica nodes.
- Updated Cube, Tunnel, TriFlux, Persistence, Lissajous, Mobius, Chromatic, Plasma and Lattice; preserve simulation state on resize.
- Clear every retained framebuffer and present black switch frames before the new effect; no outgoing crossfade.

## What's New in v2.12.0

- Isolated photo identities across accounts and removed Glide's separate persistent photo cache.
- Kept complete source listings authoritative across restarts, so deleted photos stay out of offline playback.
- Used actual download sizes for cache replacement and preserved working photos when a download fails.
- Added provider revisions, bounded OAuth responses, certificate-specific errors and Android process-exit evidence.
- Added persistent source status with Retry now, connectivity recovery, report-read errors and cache-clearing progress.

## What's New in v2.11.0

**Android TV visual quality and psysuals effect updates:**

- Improved the eight recent psysuals effects on Android TV with higher detail and bounded render grids to reduce visible pixelation.
- Fixed Cube trail accumulation and removed stale Spectrum peak bars; softened Aurora color intensity for TV displays.
- Made Mycelium colonies wander and strengthened Tesseract's music response with rotations across multiple axes.
- Kept Chromatic at a maximum of nine rings.
- Improved remote key delivery and added debug diagnostics when a visual effect fails.
- Reset the generated app patch version to 2.11.0; later non-merge commits on the release line increment the patch number.

## What's New in v2.10.0

**Static-image controls and psysuals v3.19 integration:**

- **Mycelium** — Reworked from a single central burst into a multi-colony bioluminescent hyphae network with rotating satellite rings and swirling orbital spore particles.
- **Persistence** — Shifted nested rotating polygons into a true 3D perspective projection space with depth-based thickness, brightness shading (depth cueing), and non-coplanar axis rotation.
- **Butterflies** — Reverted to the stable chase/orbit motion behavior, removing size variations and swarm separation/cohesion forces to achieve smoother, glitch-free flight paths.
- **FlowField & Lattice** — Optimized rendering and particle limits to maintain a solid 60 FPS on low-end TV stick devices.
- **Fireworks** — Renamed and aligned with the upstream firework-rocket effect, replacing the old Vortex naming and behavior.
- **New v3.15 effects** — Added Morphogenesis, Hyperbolic, LiquidLight, Cymatica, Phason, Tesseract, Ferrofluid, and Mandelbox; Clifford is no longer in the active upstream registry.
- **Visualizer tuning** — Restored stable FFT-driven Lissajous projection, added Cube-like Tesseract scale/bounce motion, removed Lattice’s over-expanding outer-node warp, and strengthened the shared black trail fade for TV screens.
- **Runtime hardening** — recent backports also improved resize safety, GL/audio lifecycle handling, small-display safety, isolated random state, and per-mode viewport handling. Synapse now grows, sheds, and wanders live nodes; high-energy Cube/Tunnel/Corridor motion scales with display size.
- **Static image mode** — choose a local or configured-source image, with independent portrait and landscape behavior settings.
- **Adaptive unused-space background** — fitted and centered images can use an automatically derived subdued color gradient, with a manual RGB color picker fallback.
- **psysuals integration** — the upstream source is maintained as a Git subtree at `psysuals/`, currently upstream main `56ee5b3` (v3.29.0), while Android-applicable changes are ported to Kotlin. The Android port follows the upstream FFT-driven effect response, Tunnel camera tracking, Chromatic ring cap, Spiral FFT/beat response, and Persistence fourth-coordinate rotation; desktop-only Python adapters remain in the subtree.

## What's New in v2.2


**Two brand-new visualizer effects and a full visual overhaul:**

- **Aurora** — Northern Lights curtains sweep across the screen. Five sinusoidal ribbons with three overlapping harmonics each produce genuinely organic, ever-shifting curtain motion. Bass billows the ribbons; treble drives shimmer speed; beats fire a bloom flash. Drawn with additive blend so overlapping curtains glow brighter together.
- **Lattice** — A dynamic crystal grid (14×9 by default, 18×12 on wide displays, 22×14 on very wide displays) of glowing nodes wired together by double-stroke beam lines. Each column maps to a different FFT frequency bin, so the grid lights up from left (bass) to right (treble) as the music plays. On every strong beat a shockwave ring expands from the centre and flares every node it touches white-hot.
- **Bloom post-processing** — every frame is composited through a 2-pass Gaussian blur at half resolution and added back onto the visualizer, giving the effects a neon glow without per-mode changes.
- **Butterflies wander breaks** — paired butterflies now periodically break from their mutual orbit and wander freely before resuming the chase, making long sessions much more varied.
- **Genre-driven auto-switching** — when Genre is set to Auto-detect, the app switches visualizer style every 30 seconds to match the detected music genre (electronic, rock, classical).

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

### Photo Slideshow
- **Remote control** while slideshow is running:
  - **→** — skip to next image immediately
  - **←** — go back to previous image
  - Any other key — dismiss the screensaver

### General
- **Clock overlay** — date and time shown in the corner (available in Static Image, Slideshow, and Visualizer modes)
- **Weather widget** — current temperature and conditions from OpenWeatherMap (available in all non-blank modes)
- **Schedule** — restrict the screensaver to a configurable active time window (e.g. 08:00–22:00)
- **Preview mode** — test the screensaver from the Settings app without activating the system screensaver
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
2. Android Studio will download the Gradle wrapper automatically on first sync.
3. Select the build variant in **Build > Select Build Variant**:
   - `devRelease` — debug logging enabled (mirrors the Dev APK)
   - `prodRelease` — no debug logging (mirrors the Stable APK)
4. Build and install via `Run > Run 'app'` or `adb install`.

## Setup

### Google Drive

Google's device-auth flow works without Google Play Services, making it ideal for Huawei devices.

1. Go to [Google Cloud Console](https://console.cloud.google.com/) and create a project.
2. Enable the **Google Drive API**.
3. Create OAuth 2.0 credentials — choose application type **"TV and Limited Input Devices"**.
4. Open the **AndroSaver Settings** app on your TV.
5. Tap **Google Drive Setup** and enter:
   - **OAuth Client ID** — from your Google Cloud project
   - **OAuth Client Secret** — from your Google Cloud project
   - **Folder ID** *(optional)* — leave blank to use the root of My Drive
6. Tap **Authorize with Google** — the screen displays a short code and a URL.
7. On any other device, visit the URL and enter the code.
8. Return to Settings and enable the **Google Drive** toggle.

> **Getting a Folder ID:** Open Google Drive in a browser, navigate to the folder, and copy the ID from the URL (`/drive/folders/<FOLDER_ID>`).

### OneDrive

Microsoft's device auth flow works without a browser redirect, making it ideal for Android TV.

Personal Microsoft accounts (outlook.com, hotmail.com, live.com) and work or school accounts are both supported. AndroSaver does not ship its own Microsoft app ID, so you register one yourself once. The registration is free, but the Azure portal may ask you to create a free Azure account (directory) first if your Microsoft account has none.

1. Go to [portal.azure.com](https://portal.azure.com) and sign in.
2. Open **Microsoft Entra ID** (formerly Azure Active Directory) **→ App registrations → New registration**.
3. Give it any name; under **Supported account types** select *Accounts in any organizational directory and personal Microsoft accounts*.
4. Under **Authentication → Platform configurations**, add **Mobile and desktop applications**.
5. Still under Authentication, enable **Allow public client flows**.
6. Copy the **Application (client) ID**.
7. Open **AndroSaver Settings** on your TV.
8. Tap **OneDrive Setup** and enter:
   - **Client ID** — the Application (client) ID from step 6
   - **Folder Path** *(optional)* — leave blank for root, or enter e.g. `/Photos`
   - **Include subfolders** — enabled by default; turn off to use only images directly in the selected folder
   - Changing the folder path saves it without reauthorization and rebuilds the OneDrive index on the next refresh.
9. Tap **Authorize with Microsoft** — the screen shows a URL and a short code.
10. On any other device, visit the URL and enter the code.
11. Return to Settings and enable the **OneDrive** toggle.

OneDrive builds a local image index gradually and selects randomly from all indexed photos in the configured folder. Initial indexing can take multiple refreshes, especially for large drives. OneDrive Setup shows the indexed photo count for the selected folder. Use **Find more photos** to process up to four more index pages immediately; repeat if needed. After an update finds no new photos in the selected folder, the count is shown as `n/n`. This does not guarantee indexing is complete: later pages may contain more photos.

### Dropbox

1. Go to [dropbox.com/developers](https://www.dropbox.com/developers) → **App Console → Create app**.
2. Set access to **Full Dropbox** (or **App folder** if you prefer).
3. From the app's **Settings** tab, copy the **App Key** and **App Secret**.
4. Open **AndroSaver Settings** on your TV.
5. Tap **Image Sources → Dropbox Setup** and enter:
   - **App Key** and **App Secret** from step 3
   - **Folder Path** *(optional)* — leave blank for root, or enter e.g. `/Photos`
6. Tap **Authorize with Dropbox** — the screen displays a URL.
7. On any other device, visit the URL and sign in to Dropbox.
8. Dropbox shows a short code — paste it back into the TV and tap **Submit Code**.
9. Return to Settings and enable the **Dropbox** toggle.

> Access tokens are refreshed automatically using the App Key + App Secret; no re-authorization is needed unless you revoke the app.

### Immich

1. In Immich web UI, go to **Account Settings → API Keys** and create a new key.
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

3. Tap **Test Connection** to verify — a success message shows how many images were found.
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
   | **Image Folder Path** | e.g. `/photos` or `/homes/alice/Pictures` |

3. Tap **Test Connection** to verify — a success message shows how many images were found.
4. Tap **Save**, then enable the **Synology NAS** toggle in Settings.

### Supported Image Formats

| Source | Formats |
|--------|---------|
| Google Drive | JPEG, PNG, GIF, WebP, BMP, HEIC/HEIF, AVIF (by MIME type) |
| OneDrive | JPEG, PNG, GIF, WebP, BMP, HEIC/HEIF, AVIF (by MIME type) |
| Dropbox | Any format supported by Glide (JPEG, PNG, WebP, GIF, HEIC, BMP) |
| Immich | Any `IMAGE` type asset (as classified by Immich); the app loads Immich's rendered preview, so the original format does not matter |
| Nextcloud | `jpg`, `jpeg`, `png`, `gif`, `webp`, `bmp`, `heic`, `heif`, or a matching `image/` MIME type (also AVIF); TIFF, SVG and raw files are skipped |
| Synology NAS | `jpg`, `jpeg`, `png`, `gif`, `webp`, `bmp`, `heic`, `heif` |
| Device Photos | JPEG, PNG, GIF, WebP, BMP, HEIC/HEIF, AVIF; TIFF and camera raw files are skipped |

No source lists a format Android cannot decode: TIFF, SVG, Photoshop and camera raw files are left out everywhere.

### Local Storage

Enable the **Device Photos** toggle in Settings. No additional setup is required — AndroSaver reads images from the device's external storage via MediaStore (up to 500 photos, sorted by most recent).

### Default Images

AndroSaver shows the photos bundled in `app/src/main/assets/default_images/` while no image source is set up (a new install, or sources that are switched on but not configured). Once a source is set up, its photos replace the bundled ones. The bundled photos come back as a last resort when the set-up sources list no photos and nothing is in the offline cache, and they give way again as soon as a source delivers photos. While they stand in, a notice at the bottom left reads "No images found, showing example photos".

The app ships with five underwater photos by the author: whale shark, manta, green turtle, squid and frogfish. Each is 2560×1440 (16:9), JPEG, 160–590 KB, with metadata removed and the author's watermark in the lower right corner; together they add about 1.7 MB to the APK. They are © Tom Stocker and, like the rest of this repository, all rights reserved.

To change the set, put JPEG, PNG, WebP, GIF or BMP files into that folder and commit; they are included in the next build. Use exactly 16:9 so a photo fills the screen without bars, and 2560×1440 so the slow zoom stays sharp.

### Weather

1. Get a free API key from [openweathermap.org](https://openweathermap.org/api).
2. Open **AndroSaver Settings** and enter the **Weather City** and **API Key**.
3. Enable the **Weather** toggle.

### Preview

Tap **Preview** in the Settings app to test the screensaver immediately without waiting for the system idle timeout.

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

All options are configured in the **AndroSaver Settings** app. The top-level **Screensaver Mode** picker switches between Photo Slideshow, Static Image, Music Visualizer, and Blank (Black) — only the relevant settings are shown.

### Static Image

| Setting | Options | Default | Description |
|---------|---------|---------|-------------|
| **Background Image** | Local image picker | — | Select the image to display |
| **Browse Image Sources** | Configured providers | — | Download and retain one selected provider image privately |
| **Landscape Image Behavior** | Fill/Crop, Fit/Letterbox, Original Size/Center, Stretch | Fit | Rendering for landscape and square images |
| **Portrait Image Behavior** | Fill/Crop, Fit/Letterbox, Original Size/Center, Stretch | Fit | Rendering for portrait images |
| **Unused Space Background** | Auto image gradient, Manual color | Auto image gradient | Background behind fitted or centered images |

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
| **Visual Profile** | Auto / Laptop / TV | Auto | Motion/light response independently of render resolution |
| **Active Effects** | Any combination of the 42 effects | All | Selects which effects are included when cycling is On or Random; at least one must remain selected |
| **Effect Intensity** | Levels 1 to 10 | 5 | How strongly the visuals react to the music. Each effect has its own range: 5 is its tuned default, 1 the calmest setting that still follows the music, 10 the strongest it handles well |
| **Auto-cycle Interval** | Off, 1 min, 2 min, 5 min, 10 min, 15 min | 2 min | How often the screensaver switches to the next effect |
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
| Any other key | Dismiss the screensaver |

Manually skipping resets the auto-advance timer so the new image gets a full display duration.

### Display Overlays

These settings apply in **Static Image, Slideshow, and Visualizer modes**.

| Setting | Options | Default | Description |
|---------|---------|---------|-------------|
| **Show Clock** | On / Off | Off | Display time and date in the corner |
| **Show Weather** | On / Off | Off | Show current weather in the corner |
| **Weather City** | text | — | City name passed to OpenWeatherMap |
| **OpenWeatherMap API Key** | text | — | Free API key from openweathermap.org |
| **Show Performance Overlay** | On / Off | Off | Dev builds only: a box over the visualizer with the effect, resolution, intensity level and gain, frame time and FPS |

### General Settings

| Setting | Options | Default | Description |
|---------|---------|---------|-------------|
| **Schedule** | On / Off | Off | Restrict the screensaver to an active time window |
| **Active from / until** | 0–23 h | 8 / 22 | Hour range during which the screensaver is allowed to run |

### About

| Setting | Options | Default | Description |
|---------|---------|---------|-------------|
| **Source status** | — | — | Every source with its last successful refresh and failure details; Retry now |
| **Saved diagnostics** | — | — | View, copy or clear saved failure reports without clearing accounts or settings |
| **Saved images by source** | — | — | Manage offline copies, including disabled sources and older accounts |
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
