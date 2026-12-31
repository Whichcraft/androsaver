# Image Sources Reference

All sources implement `ImageSource` (`com.androsaver.source`):
```kotlin
interface ImageSource {
    val name: String
    val cacheScope: String? get() = null
    suspend fun getImageUrls(): List<ImageItem>
    fun isConfigured(): Boolean
    suspend fun enumerate(): ImageSourceResult   // default: wraps getImageUrls()
}
```

`name` is shown in source status and notices. `isConfigured()` says whether the
source has what it needs to list photos (credentials, host); the slideshow
shows the bundled example photos while no enabled source is configured.
`enumerate()` turns provider exceptions into an `ImageSourceResult`: `Success`,
`Empty`, or `Failure` with a typed kind (network, authentication, permission,
parse, timeout, the TLS kinds) and no secrets. `cacheScope` ties offline copies
to one account and configuration.

`ImageItem` carries: `url: String`, `name: String`, `headers: Map<String, String>`, a stable non-secret `stableId` used for cache/slideshow identity, an optional `contentVersion` (provider revision or modification time, so an edited photo is fetched again), the `sourceScope` it was listed under, an optional `credentialEndpoint` that confines provider credentials to the configured origin, and optional `insecureEndpoint` transport metadata. The latter is only emitted for an explicitly opted-in self-hosted provider and is matched against the exact scheme, host, and port before the trust-all client can be used. Temporary fetch URLs and headers remain in memory only.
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
- **Endpoints:** device code `https://oauth2.googleapis.com/device/code`, token `https://oauth2.googleapis.com/token`, listing `GET /drive/v3/files` with `q`, `fields` and `pageSize=1000`, download `GET /drive/v3/files/{id}?alt=media` with a bearer header.
- **Scope:** `https://www.googleapis.com/auth/drive.readonly`. Google's device-flow page lists only `drive.file` and `drive.appdata` as allowed for Drive, so the sign-in may be refused; not tested with a real client (see `TODO.md`).
- **Folders:** every listing sets `supportsAllDrives` and `includeItemsFromAllDrives`, so a folder on a shared drive can be used; downloads set `supportsAllDrives` too. With **Include subfolders** (`Prefs.GOOGLE_RECURSIVE`, default off) the query also returns the folders inside, and `FolderWalk` reads them level by level, at most 200 folders. The walk ends after 40 seconds with the photos found so far, since a refresh is cancelled after 60 seconds and would then deliver nothing; a subfolder answered with HTTP 404 is left out. Not tested against an account.
- **Prefs keys:** `Prefs.GOOGLE_ACCESS_TOKEN`, `Prefs.GOOGLE_REFRESH_TOKEN`, `Prefs.GOOGLE_FOLDER_ID`
- **Pagination Limit:** Maximum 2,000 files returned, 20 pages of up to 1,000 entries, or 20,000 entries scanned (whichever comes first); response bodies are bounded.

## OneDriveSource

- **File:** `com.androsaver.source.OneDriveSource`
- **API:** Microsoft Graph API (`/me/drive/root/delta`, item content, `createLink` and item metadata endpoints)
- **Auth:** Microsoft identity platform device code flow on the `/common` tenant; `OneDriveAuthManager` handles refresh and stores the replacement refresh token each time. The scope is `Files.Read offline_access` when QR Open in OneDrive is off and `Files.ReadWrite offline_access` when it is on; changing the option requires re-authorization.
- **Downloads:** `GET /drives/{drive-id}/items/{item-id}/content` with a bearer header. Graph answers with a redirect to a short-lived pre-authenticated URL; the image client follows it, and OkHttp drops the bearer header when the host changes. On a 401 `OneDrivePhotoAuthenticator` refreshes the token once.
- **Delta rules followed:** items are tracked by id (delta responses carry no `parentReference.path`), an item with the `deleted` facet is marked deleted, and a 410 restarts from the `Location` header.
- **Setup:** Client ID + Folder path + Include subfolders + optional **QR Open in OneDrive** and **QR Download** → `OneDriveSetupActivity` → `OneDriveAuthActivity`
- **Folder selection:** Include subfolders is enabled by default; turn it off to use only images directly in the selected folder. The change applies on the next image refresh.
- **Folder path:** Changes are saved without reauthorization. The OneDrive index is discarded and rebuilt on the next refresh.
- **Index and refresh:** A local SQLite index tracks folders and image metadata across the drive using paged delta updates. All indexed photos under the configured folder are eligible for random selection. Up to four pages are processed per refresh, with progress saved after each page; initial indexing may take multiple refreshes. Refreshes use the existing slideshow (every 25 minutes while active) and background-prefetch (approximately every 12 hours) schedules.
- **Formats:** only files with an `image/` MIME type that `DisplayableImages` accepts are indexed; TIFF, SVG and raw files are left out. Upgrading the index to schema version 3 removes such files indexed earlier, by file extension.
- **Manual refresh:** OneDrive Setup displays the indexed photo count for the selected folder and offers **Find more photos** to process up to four pages immediately.
- **Count display:** `n/n` means the latest successful update added no photos to the selected folder, not necessarily that all pages have been indexed.
- **Link QR:** When QR Open in OneDrive is enabled, long-press OK on a OneDrive photo creates a view-only sharing link through `PhotoShare.createShareLink` (anyone with the link can open the photo; it stays until removed in OneDrive) and displays a QR code for it. The request uses a freshly refreshed access token; the offline cache keeps each photo's stable Graph endpoints (not tokens or minted links), so the QR keys also work for cached photos; the overlay closes after two minutes or when the screensaver closes.
- **Download QR:** When QR Download is enabled, pressing Down on a OneDrive photo fetches a fresh preauthenticated `@microsoft.graph.downloadUrl` through `PhotoShare.resolveDownloadUrl` and displays a QR code that downloads the photo without signing in. Microsoft controls the URL expiry; the overlay closes after two minutes or when the screensaver closes.
- **Offline cache:** The cache manifest keeps each cached photo's stable Graph `createLink` and item metadata endpoints so both QR modes keep working for offline-cache slides; the sharing link and preauthenticated download URL are minted fresh on each use, cached items never store a bearer token, and `PhotoShare` validates that an endpoint is `https://graph.microsoft.com` before attaching credentials.
- **Prefs keys:** `Prefs.ONEDRIVE_ACCESS_TOKEN`, `Prefs.ONEDRIVE_REFRESH_TOKEN`, `Prefs.ONEDRIVE_FOLDER`, `Prefs.ONEDRIVE_RECURSIVE`, `Prefs.ONEDRIVE_AUTH_GENERATION`, `Prefs.ONEDRIVE_APP_LINK_ENABLED`, `Prefs.ONEDRIVE_DOWNLOAD_QR_ENABLED`, `Prefs.ONEDRIVE_AUTH_SCOPE`

## DropboxSource

- **File:** `com.androsaver.source.DropboxSource`
- **API:** Dropbox API v2: `files/list_folder` (`limit` 2000, root as the empty path, `recursive` from the **Include subfolders** switch) and `files/list_folder/continue`. Photos are downloaded with `GET https://content.dropboxapi.com/2/files/download?arg={"path":…}` and the account's bearer token in the `Authorization` header, so no request per photo is needed at listing time. Every refresh (25 minutes) obtains a new short-lived access token and puts it on the items. GET, the `arg` parameter and single range requests are documented in Dropbox's request and response formats; not tested against an account.
- **Scopes needed on the Dropbox app:** `files.metadata.read` and `files.content.read`.
- **Rate limits:** on a 429 from a listing request the app waits for `Retry-After` when it is at most 20 seconds and repeats the request, at most twice; otherwise the refresh fails and is retried later.
- **Auth:** OAuth code flow; App Key + App Secret required; auto-refresh via `DropboxAuthManager`
- **Setup:** App Key + App Secret + Folder path → `DropboxSetupActivity` → `DropboxAuthActivity`
- **Prefs keys:** `Prefs.DROPBOX_ACCESS_TOKEN`, `Prefs.DROPBOX_REFRESH_TOKEN`, `Prefs.DROPBOX_APP_KEY`, `Prefs.DROPBOX_APP_SECRET`, `Prefs.DROPBOX_FOLDER`, `Prefs.DROPBOX_RECURSIVE` (default off)
- **Formats:** by file extension, through `DisplayableImages`: `jpg`, `jpeg`, `png`, `gif`, `webp`, `bmp`, `heic`, `heif`, `avif` (HEIC/HEIF from API 28, AVIF from API 31).
- **Versions:** the file `rev` from the listing (or `server_modified`) is the content version, so an edited photo is fetched again.
- **Pagination Limit:** Maximum 2,000 files returned, 100 pages, or 20,000 entries scanned; repeated cursors stop enumeration.

## ImmichSource

- **File:** `com.androsaver.source.ImmichSource`
- **API:** Immich REST API: metadata search (`POST /api/search/metadata`) for images, with the album or the timeline as filter, read by cursor (`ImmichApi`, `ImmichPages`). **Test Connection** runs the same search for one image, including the configured album, so it fails when the listing would fail
- **Auth:** API key in `x-api-key` header (no OAuth). A key with limited permissions needs `asset.read` (search) and `asset.view` (image download).
- **Images:** `GET /api/assets/{id}/thumbnail?size=preview`.
- **Request fields:** the Immich 3.2 form: `size` 500 (server maximum 1,000), `withExif`, `cursor`, and a `filter` object with `type: {eq: IMAGE}` and either `visibility: {eq: timeline}` or `albumIds: {any: [id]}`. Trashed photos are dropped from the answer (`isTrashed`). A server before 3.2 is recognised by HTTP 400 or by an answer without `nextCursor`, and is then asked in the former form (`type`, `visibility` or `albumIds`, `withDeleted`, `page`). Not tested against a server; the fixtures follow the published API description.
- **Setup:** Host + Port + HTTPS toggle + optional **Allow HTTP or invalid certificate** toggle + API key + optional Album ID → `ImmichSetupActivity`
- **Prefs keys:** `Prefs.IMMICH_HOST`, `Prefs.IMMICH_PORT`, `Prefs.IMMICH_USE_HTTPS`, `Prefs.IMMICH_ALLOW_INSECURE`, `Prefs.IMMICH_API_KEY`, `Prefs.IMMICH_ALBUM_ID`
- **Photo details:** from the listing. The previews carry no EXIF data, so the picture is not read; `exifInfo.dateTimeOriginal` decides whether there is a capture date, `localDateTime` gives its wall-clock time, and `exifInfo.city` and `country` give the place (`ImageItem.takenAt`, `ImageItem.place`). The place needs no Photo Location Data download. The offline cache keeps both.
- **Pagination Limit:** Maximum 2,000 files returned, 40 pages, or 20,000 entries scanned; response bodies are bounded.

## NextcloudSource

- **File:** `com.androsaver.source.NextcloudSource`
- **API:** WebDAV `PROPFIND` with `Depth: 1` on `remote.php/dav/files/<username>/<folder>`, which returns the folder's direct children; with **Include subfolders** (`Prefs.NEXTCLOUD_RECURSIVE`, default off) the folders among them are read the same way through `FolderWalk`, at most 200 folders and 40 seconds (then the photos found so far are used; a subfolder answered with HTTP 404 is left out), and only folders below the configured one are followed; images are fetched with `GET` on the returned `href`. A server installed in a subdirectory (`https://host/nextcloud/…`) cannot be configured.
- **Test Connection:** `PROPFIND` with `Depth: 0` on the same folder (sign-in, folder exists), then the same `Depth: 1` listing a refresh uses. The message gives the number of displayable photos (up to 2000) or says that the folder holds none.
- **Auth:** Basic auth with app password. HTTPS and certificate/hostname validation are enabled by default; HTTP or self-signed certificates require the provider's explicit unsafe option.
- **Setup:** Host + Port + HTTPS toggle + optional **Allow HTTP or invalid certificate** toggle + Username + App Password + Folder path → `NextcloudSetupActivity`
- **Prefs keys:** `Prefs.NEXTCLOUD_HOST`, `Prefs.NEXTCLOUD_PORT`, `Prefs.NEXTCLOUD_USE_HTTPS`, `Prefs.NEXTCLOUD_ALLOW_INSECURE`, `Prefs.NEXTCLOUD_USERNAME`, `Prefs.NEXTCLOUD_PASSWORD`, `Prefs.NEXTCLOUD_FOLDER`
- **Formats:** an `image/` content type that `DisplayableImages` accepts, otherwise `DisplayableImages` by file extension (`jpg`, `jpeg`, `png`, `gif`, `webp`, `bmp`, `heic`, `heif`, `avif`; HEIC/HEIF from API 28, AVIF from API 31).
- **Limit:** at most 2,000 images from the configured folder.
- **Safety:** WebDAV response URLs must resolve to the configured origin before credentials are attached; an entry from another origin is skipped and the rest of the listing is kept; folder and username components are encoded as path segments. The response body is bounded to prevent oversized XML exhaustion.

## SynologySource

- **File:** `com.androsaver.source.SynologySource`
- **API:** Synology DSM FileStation Web API: sign-in path and version asked from `SYNO.API.Info` (`/webapi/query.cgi`), then `POST /webapi/entry.cgi` with `SYNO.API.Auth` version 6 on current DSM (`format=sid`); an older DSM gets its highest version, and without an answer the app uses `auth.cgi` version 3, listing `SYNO.FileStation.List` version 2 method `list` (`filetype=file`, `additional` time and size, 200 per page), download `SYNO.FileStation.Download` version 2 with `_sid`. Only the folder's direct files are listed.
- **Folder:** paths start with a shared folder name. There is no default: the setup screen does not save without a folder, and a source without one reports a failure.
- **2-step verification:** a code entered in setup is sent once as `otp_code` with `enable_device_token=yes` and `device_name=AndroSaver`; DSM answers with a device token (`did`), kept as `Prefs.SYNOLOGY_DEVICE_ID` (encrypted) and sent as `device_id` with every later sign-in (DSM Login Web API guide, `SYNO.API.Auth` version 6). The code is not stored; the token is dropped when the host, port or user name changes. An older sign-in version cannot remember a device, which setup reports. How long DSM keeps a token is not documented. Not tested against a NAS.
- **Subfolders:** with **Include subfolders** (`Prefs.SYNOLOGY_RECURSIVE`, default off) the listing asks for `filetype=all` and follows entries with `isdir` through `FolderWalk`, at most 200 folders. `#recycle` and `@eaDir` are not entered, and the walk ends after 40 seconds with the photos found so far. A subfolder that File Station answers with error 407 (not permitted) or 408 (no such folder) is left out; the same answer for the configured folder fails the listing.
- **Test Connection:** logs in and, when a folder is entered, lists it as a refresh does. The message gives the number of displayable photos (up to 2000), says that the folder holds none, or names the listing error (DSM error 408: no such folder).
- **Auth:** Username/password POST → session SID; the SID is used only in memory for the active listing/download URLs
- **Setup:** Host + Port + HTTPS toggle + optional **Allow HTTP or invalid certificate** toggle + Username + Password + Folder → `SynologySetupActivity`; HTTP and invalid/self-signed HTTPS certificates are supported only when explicitly enabled
- **Prefs keys:** `Prefs.SYNOLOGY_HOST`, `Prefs.SYNOLOGY_PORT`, `Prefs.SYNOLOGY_USE_HTTPS`, `Prefs.SYNOLOGY_ALLOW_INSECURE`, `Prefs.SYNOLOGY_USERNAME`, `Prefs.SYNOLOGY_PASSWORD`, `Prefs.SYNOLOGY_FOLDER`
- **Formats:** by file extension, through `DisplayableImages`: `jpg`, `jpeg`, `png`, `gif`, `webp`, `bmp`, `heic`, `heif`, `avif` (HEIC/HEIF from API 28, AVIF from API 31).
- **Pagination Limit:** Maximum 2,000 files returned, 100 pages of 200 entries, or 20,000 entries scanned; response bodies are bounded.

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
3. The bundled example photos, when the cache is empty as well. This includes the case where photos are listed but every one fails to load.

After a fallback, the next source refresh gives the listed photos a new chance; if they all fail again, the fallback runs again.

## LocalStorageSource

- **File:** `com.androsaver.source.LocalStorageSource`
- **API:** Android `MediaStore.Images` (up to 500 most recent photos)
- **Formats:** only what `DisplayableImages` accepts (JPEG, PNG, GIF, WebP, BMP; HEIC/HEIF from API 28; AVIF from API 31), by MIME type, or by file name when MediaStore reports none. TIFF and camera raw files are listed by MediaStore but cannot be decoded, so they are left out.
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

1. Create `com.androsaver.source.MySource.kt` implementing `ImageSource`:
   `name`, `isConfigured()` and `getImageUrls()`. List only files that
   `DisplayableImages.isDisplayable(mimeType, name)` accepts, give every item a
   `stableId` without secrets, and bound pages, scanned entries and response
   size as the existing sources do.
2. Add credential/config constants to `Prefs.kt`; secrets go through
   `SecurePreferences`.
3. Create a setup activity (e.g. `MySourceSetupActivity.kt`) for credential entry
4. Register the source in `ImageSourceRegistry.configured` with a provider key
   (the shared factory for slideshow, browser, and prefetch), and add that key
   to `SourceIdentity` (`providers`, `enabledKey` and the required credentials),
   which scopes the offline cache to the account.
5. Add an enable toggle to `res/xml/sources_preferences.xml` (key = `Prefs.ENABLE_MY_SOURCE`)
6. Add a setup entry Preference that launches `MySourceSetupActivity`
7. Add the source to the Image Sources summary (`updateSourcesSummary` in
   `SettingsActivity`)
8. Add all UI strings to `res/values/strings.xml`
9. Declare `MySourceSetupActivity` in `AndroidManifest.xml`
10. Add JVM tests for paging and failure handling
11. Update `docs/image-sources.md`, the README (setup, format table, settings
    table), `docs/settings-reference.md`, `docs/module-reference.md` and both
    privacy policies
