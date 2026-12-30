# Image Sources Reference

All sources implement `ImageSource` (`com.androsaver.source`):
```kotlin
interface ImageSource {
    suspend fun getImageUrls(): List<ImageItem>
}
```

`ImageItem` carries: `url: String`, `name: String`, `headers: Map<String, String>`, a stable non-secret `stableId` used for cache/slideshow identity, and optional `insecureEndpoint` transport metadata. The latter is only emitted for an explicitly opted-in self-hosted provider and is matched against the exact scheme, host, and port before the trust-all client can be used. Temporary fetch URLs and headers remain in memory only.
Glide reads and applies embedded EXIF orientation while decoding.

Enabled providers are constructed by `ImageSourceRegistry`, shared by the
slideshow, Static Image browser, and prefetch worker. The slideshow may use
bundled defaults while no provider is set up; the browser instead shows an
actionable empty state. Provider enumeration uses the shared cancellable
OkHttp bridge and a 60-second caller timeout.

Sources are queried concurrently by `ScreensaverEngine`; results are merged and shuffled. All active sources run simultaneously.

---

## GoogleDriveSource

- **File:** `com.androsaver.source.GoogleDriveSource`
- **API:** Google Drive REST API v3 (`files.list` with `mimeType = image/*`); `GoogleDrivePages` then keeps only formats `DisplayableImages` accepts, so TIFF, SVG and raw files are left out
- **Auth:** OAuth 2.0 device-auth flow (no Google Play Services); tokens stored encrypted via `GoogleAuthManager`
- **Setup:** Client ID + Client Secret + Folder ID → `GoogleDriveSetupActivity` → `GoogleAuthActivity`
- **Token refresh:** Refresh token is exchanged before each source listing; concurrent refreshes are serialized.
- **Prefs keys:** `Prefs.GOOGLE_ACCESS_TOKEN`, `Prefs.GOOGLE_REFRESH_TOKEN`, `Prefs.GOOGLE_FOLDER_ID`
- **Pagination Limit:** Maximum 2,000 files returned, 40 pages, or 20,000 entries scanned (whichever comes first); response bodies are bounded.

## OneDriveSource

- **File:** `com.androsaver.source.OneDriveSource`
- **API:** Microsoft Graph API (`/me/drive/root/delta` and item content endpoints)
- **Auth:** Azure device-auth flow; `OneDriveAuthManager` handles refresh
- **Setup:** Client ID + Folder path + Include subfolders → `OneDriveSetupActivity` → `OneDriveAuthActivity`
- **Folder selection:** Include subfolders is enabled by default; turn it off to use only images directly in the selected folder. The change applies on the next image refresh.
- **Folder path:** Changes are saved without reauthorization. The OneDrive index is discarded and rebuilt on the next refresh.
- **Index and refresh:** A local SQLite index tracks folders and image metadata across the drive using paged delta updates. All indexed photos under the configured folder are eligible for random selection. Up to four pages are processed per refresh, with progress saved after each page; initial indexing may take multiple refreshes. Refreshes use the existing slideshow (every 25 minutes while active) and background-prefetch (approximately every 12 hours) schedules.
- **Formats:** only files with an `image/` MIME type that `DisplayableImages` accepts are indexed; TIFF, SVG and raw files are left out. Upgrading the index to schema version 3 removes such files indexed earlier, by file extension.
- **Manual refresh:** OneDrive Setup displays the indexed photo count for the selected folder and offers **Find more photos** to process up to four pages immediately.
- **Count display:** `n/n` means the latest successful update added no photos to the selected folder, not necessarily that all pages have been indexed.
- **Prefs keys:** `Prefs.ONEDRIVE_ACCESS_TOKEN`, `Prefs.ONEDRIVE_REFRESH_TOKEN`, `Prefs.ONEDRIVE_FOLDER`, `Prefs.ONEDRIVE_RECURSIVE`, `Prefs.ONEDRIVE_AUTH_GENERATION`

## DropboxSource

- **File:** `com.androsaver.source.DropboxSource`
- **API:** Dropbox API v2 (`/files/list_folder` + download URLs)
- **Auth:** OAuth code flow; App Key + App Secret required; auto-refresh via `DropboxAuthManager`
- **Setup:** App Key + App Secret + Folder path → `DropboxSetupActivity` → `DropboxAuthActivity`
- **Prefs keys:** `Prefs.DROPBOX_ACCESS_TOKEN`, `Prefs.DROPBOX_REFRESH_TOKEN`, `Prefs.DROPBOX_APP_KEY`, `Prefs.DROPBOX_APP_SECRET`, `Prefs.DROPBOX_FOLDER`
- **Concurrency Throttle:** Temporary link fetches throttled via Semaphore to maximum 10 concurrent requests to prevent connection pool exhaustion.
- **Pagination Limit:** Maximum 2,000 files returned, 100 pages, or 20,000 entries scanned; repeated cursors stop enumeration.

## ImmichSource

- **File:** `com.androsaver.source.ImmichSource`
- **API:** Immich REST API: metadata search (`POST /api/search/metadata`, type `IMAGE`, optional album filter), read page by page or by cursor (`ImmichApi`, `ImmichPages`). **Test Connection** sends the same request, including the configured album, so it fails when the listing would fail
- **Auth:** API key in `x-api-key` header (no OAuth)
- **Setup:** Host + Port + HTTPS toggle + optional **Allow HTTP or invalid certificate** toggle + API key + optional Album ID → `ImmichSetupActivity`
- **Prefs keys:** `Prefs.IMMICH_HOST`, `Prefs.IMMICH_PORT`, `Prefs.IMMICH_USE_HTTPS`, `Prefs.IMMICH_ALLOW_INSECURE`, `Prefs.IMMICH_API_KEY`, `Prefs.IMMICH_ALBUM_ID`
- **Pagination Limit:** Maximum 2,000 files returned, 40 pages, or 20,000 entries scanned; response bodies are bounded.

## NextcloudSource

- **File:** `com.androsaver.source.NextcloudSource`
- **API:** WebDAV PROPFIND on configured folder path
- **Auth:** Basic auth with app password. HTTPS and certificate/hostname validation are enabled by default; HTTP or self-signed certificates require the provider's explicit unsafe option.
- **Setup:** Host + Port + HTTPS toggle + optional **Allow HTTP or invalid certificate** toggle + Username + App Password + Folder path → `NextcloudSetupActivity`
- **Prefs keys:** `Prefs.NEXTCLOUD_HOST`, `Prefs.NEXTCLOUD_PORT`, `Prefs.NEXTCLOUD_USE_HTTPS`, `Prefs.NEXTCLOUD_ALLOW_INSECURE`, `Prefs.NEXTCLOUD_USERNAME`, `Prefs.NEXTCLOUD_PASSWORD`, `Prefs.NEXTCLOUD_FOLDER`
- **Safety:** WebDAV response URLs must resolve to the configured origin before credentials are attached; folder and username components are encoded as path segments. The response body is bounded to prevent oversized XML exhaustion.

## SynologySource

- **File:** `com.androsaver.source.SynologySource`
- **API:** Synology DSM FileStation REST API
- **Auth:** Username/password POST → session SID; the SID is used only in memory for the active listing/download URLs
- **Setup:** Host + Port + HTTPS toggle + optional **Allow HTTP or invalid certificate** toggle + Username + Password + Folder → `SynologySetupActivity`; HTTP and invalid/self-signed HTTPS certificates are supported only when explicitly enabled
- **Prefs keys:** `Prefs.SYNOLOGY_HOST`, `Prefs.SYNOLOGY_PORT`, `Prefs.SYNOLOGY_USE_HTTPS`, `Prefs.SYNOLOGY_ALLOW_INSECURE`, `Prefs.SYNOLOGY_USERNAME`, `Prefs.SYNOLOGY_PASSWORD`, `Prefs.SYNOLOGY_FOLDER`
- **Pagination Limit:** Maximum 2,000 files returned, 100 pages, or 20,000 entries scanned; response bodies are bounded.

## DefaultImagesSource

- **File:** `com.androsaver.source.DefaultImagesSource`
- **Directory:** `app/src/main/assets/default_images/` (bundled in APK)
- **Auth:** None
- **Activation:** `ImageSourceRegistry.showsBundled`: added to the slideshow's source list while no enabled source reports `isConfigured()`. `ScreensaverEngine` also falls back to it (`showBundledExamples`) when the configured sources list no photos and the offline cache is empty, and drops it again as soon as a source delivers photos; meanwhile the bottom-left notice box (`sourceHealth`) starts with `source_health_examples`. Never part of the Static Image browser or the prefetch worker.
- **Supported formats:** JPEG, PNG, WebP, GIF, BMP
- **Bundled set:** five underwater photos by the author (`01-whale-shark.jpg`, `02-manta.jpg`, `03-green-turtle.jpg`, `04-squid.jpg`, `05-frogfish.jpg`), each 2560×1440 JPEG with metadata removed and a watermark in the lower right corner; about 1.7 MB in total. © Tom Stocker, all rights reserved.
- **To change the set:** put files into `app/src/main/assets/default_images/` and commit; they are included in the next build. Use exactly 16:9 at 2560×1440: nearly all Android TV devices draw at 1920×1080, and the Ken Burns zoom enlarges a photo by up to 4%.

### Order of precedence in the slideshow

1. Photos listed by the configured sources.
2. The offline cache (`ImageCache`), when the sources fail or list nothing.
3. The bundled example photos, when the cache is empty as well.

## LocalStorageSource

- **File:** `com.androsaver.source.LocalStorageSource`
- **API:** Android `MediaStore.Images` (up to 500 most recent photos)
- **Formats:** only what `DisplayableImages` accepts (JPEG, PNG, GIF, WebP, BMP, HEIC/HEIF, AVIF), by MIME type, or by file name when MediaStore reports none. TIFF and camera raw files are listed by MediaStore but cannot be decoded, so they are left out.
- **Auth:** `READ_MEDIA_IMAGES` (API 33+) or `READ_EXTERNAL_STORAGE` (API < 33); permission prompted on enable
- **No setup activity** — enabled via toggle in Sources screen
- **Prefs keys:** `Prefs.ENABLE_LOCAL_STORAGE`

---

## ImageCache

- **File:** `com.androsaver.ImageCache`
- Stores downloaded images on-disk: ≤ 200 images / ≤ 150 MiB
- Used automatically as fallback when all sources fail (network unavailable)
- Preserves original image bytes, including embedded EXIF metadata
- Serializes manifest updates and writes the manifest through a temporary file to avoid partial-cache corruption.
- The manifest stores only the stable item key, local filename, source name,
  timestamp, and byte size; it never stores remote fetch URLs or auth query
  parameters. Downloads are bounded, image-validated, cancellation-aware, and
  published atomically.

---

## Adding a New Source

1. Create `com.androsaver.source.MySource.kt` implementing `ImageSource`
2. Add credential/config constants to `Prefs.kt`
3. Create a setup activity (e.g. `MySourceSetupActivity.kt`) for credential entry
4. Register the source in `ImageSourceRegistry` (the shared factory for slideshow, browser, and prefetch)
5. Add an enable toggle to `res/xml/sources_preferences.xml` (key = `Prefs.ENABLE_MY_SOURCE`)
6. Add a setup entry Preference that launches `MySourceSetupActivity`
7. Add all UI strings to `res/values/strings.xml`
8. Add source name to `res/values/arrays.xml` if needed
9. Declare `MySourceSetupActivity` in `AndroidManifest.xml`
10. Update `docs/image-sources.md` with auth pattern and Prefs keys
