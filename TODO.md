# TODO

Open items only. Completed work is recorded in `CHANGELOG.md` and the git
history; the long list of finished items was removed on 2026-12-31.

## Checks on a physical TV

Android builds and tests run in GitHub CI; these need the real device.

### Photos and sources

- [ ] Device Photos with a TIFF on the stick no longer reports a load
  failure; an empty source folder shows the example photos and the notice
  "No images found, showing example photos"; photos return on the next
  refresh.
- [ ] New icon and banner in the launcher; the five example photos on a new
  install.
- [ ] Real providers: account switching, source management, authorization
  recreation, self-hosted redirects, real certificate failures, connectivity
  restoration, cache clean-up.
- [ ] OneDrive with a real account: large drive filling in over several
  refreshes, subfolder path with and without Include subfolders, photos
  still loading after the access token has expired.
- [ ] Show Photo Details: date and place on photos from each source,
  nothing on photos without EXIF data, download of the location data, the
  Allow Device Photo Locations request for Device Photos.
- [ ] OneDrive QR codes with a real account: long-press OK and Down, also
  while the slideshow runs from the offline cache.
- [ ] Playback recovery: real load failures followed by a healthy source,
  cancelled stalled downloads, edited photos refreshing, fast-source startup
  while another source is offline, replacing a displayed static image.

### Visualizer

- [ ] Effects from 3.28/3.29: BranchesWeave, SpiralWeave, NovaWeave, HexLoom,
  MoireWeave (frame rate), LotusBloom; reworked Cube, TriFlux, Magnetar,
  Synapse and Tesseract. Frame rate with the field governor and GLSL ES 1.0
  driver acceptance.
- [ ] Older reworks never confirmed on the TV: SlimeMold fine veins and
  colour, Hyperbolic, ChromaWeave; high-gain audio, visual profiles and mode
  switching.
- [ ] Media keys control Spotify/Tidal while the visualizer stays open.
- [ ] Audio capture on the device; renderer memory on a low-memory TV.
- [ ] Optional: all-mode FPS survey (`fpsSurvey`, skipped by default in CI).

### Settings, schedule, updater, diagnostics

- [ ] Preview stop/restart across all modes; dev session report after a
  stop plus a new startup error; long reports scroll and dismiss in dream
  and preview.
- [ ] Schedule: time or timezone change while running; disabled scheduling
  stays active past its former end time.
- [ ] Updater: install on API 21–27, repeated clicks, cancel and retry,
  storage-full message, external installer completion.
- [ ] Forced settings startup failure and Activity recreation.

## To test with real accounts

- [ ] **Google Drive sign-in (Tom, own Google Drive).** Follow the README
  steps: Google Cloud project, Drive API enabled, Google Auth Platform with
  yourself as test user, a "TVs and Limited Input devices" client. Then in
  AndroSaver: Google Drive Setup, Authorize with Google, enable the toggle.
  Note what happens at each point:
  1. Does **Authorize with Google** show a code, or an error right away
     (e.g. `invalid_scope`)?
  2. If a code appears: does Google's page accept it and ask for Drive
     access?
  3. Do photos from the Drive folder appear in the slideshow?
  4. Does it still work after 7 days (Testing status), without signing in
     again?
  In a dev build, a failure is listed under Settings, Source status and
  Saved diagnostics. See the Google entry under Known gaps for why this may
  fail.

## Known gaps

- [ ] **Google Drive sign-in may not work at all.** The app requests the
  `drive.readonly` scope through Google's device flow. Google's documentation
  ("OAuth 2.0 for TV and Limited-Input Device Applications", Allowed scopes)
  lists only `drive.file` and `drive.appdata` for that flow, and `drive.file`
  cannot read photos the user already has. Not tested against Google; needs a
  real sign-in attempt, and if it fails a different sign-in flow. The sign-in
  screen now shows Google's own reason (for example `invalid_scope`).
- [ ] **Google Drive: shared drives are not listed.** The file query does not
  set `supportsAllDrives` / `includeItemsFromAllDrives`, which Google's
  search guide requires for shared-drive content. Subfolders are not read
  either.
- [ ] **Immich: the search request uses fields deprecated since Immich
  3.2.0** (`page`, `type`, `visibility`, `albumIds`, `withDeleted`, and the
  response's `nextPage`). The replacement is the `filter` object with
  `cursor` / `nextCursor`. Works today; a later major release may remove
  them. Moving over needs a fallback for servers older than 3.2.0.
- [ ] **Synology: default folder `/photos` probably does not exist.** Paths
  start with a shared folder name, and DSM's shared folder is named `photo`.
  Not checked on a NAS. An account with 2-step verification cannot sign in
  (no code field); the error now says so.
- [ ] **Synology sign-in uses the old endpoint** (`auth.cgi`, API version 3,
  as in the File Station guide). The current DSM login guide uses
  `entry.cgi` version 6 and says to ask `SYNO.API.Info` for the path.
- [ ] **Dropbox: one temporary-link request per photo** (up to 2,000 per
  refresh, 10 at a time). On a 429 the app stops but does not read
  `Retry-After`. Subfolders are not read.
- [ ] **Nextcloud: a folder with very many files cannot be listed.** The
  folder listing is read whole and refused above 4 MiB, which is roughly
  8,000 files; the source then reports a failure instead of showing the
  first 2,000 photos. Needs a streaming parser.
- [ ] **Credential store that stays unreadable.** If Android's keystore
  loses the key for good, every setup screen reports "credential storage
  failed" and only clearing the app's data helps. Offer a reset from
  Settings that deletes the stored credentials (decision needed: it signs
  out every source).
- [ ] Device Photos: when the storage permission was denied permanently, the
  switch just stays off without an explanation.
- [ ] **Immich: no photo details.** Show Photo Details skips Immich photos,
  because the previews carry no EXIF data. Immich returns capture date and
  place with the listing; use that instead.
- [ ] **Photo location data for stable builds** is fetched from `master`
  (`app/geodata/v1`), so the download works there only after the stable
  release that contains the feature. Files under `v1` must never change.
- [ ] Nextcloud and Synology Test Connection check the sign-in (Nextcloud
  also that the folder exists), not whether the folder holds photos.

- [ ] No launcher icon fallback below Android 8 (`mipmap-anydpi-v26` only).
- [ ] `store/privacy-policy.md` and `docs/privacy-policy.md` differ; one
  should be the source.

## Waiting on others

- [ ] Marvin: test results for the OneDrive QR codes (PR #8, PR #10) and
  the photo details (PR #9) on his account; all three are merged.
- [ ] Issue #1: decision on registering a built-in OneDrive client ID.
- [ ] Before a stable release: update the Play Store data-safety answers for
  `ACCESS_MEDIA_LOCATION` (`docs/play-store-checklist.md`) and replace the
  dead dev download code in the README on `master` (comes with the merge).
- [ ] Decision on a stable release from `dev` (stable is far behind the dev
  channel).
