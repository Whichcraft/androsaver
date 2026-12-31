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
- [ ] The five example photos on a new install. (The new icon is
  confirmed on the TV.)
- [ ] The launcher banner again: it is a bitmap now
  (`drawable-xhdpi/ic_banner.png`), because the vector banner stayed empty
  on an Nvidia Shield.
- [ ] Immich on a real server: listing with and without an album, date and
  place under Show Photo Details; if one is at hand, a server older than
  3.2.0 (the album must still limit the result).
- [ ] Dropbox with a real account: photos load without temporary links and
  still load after several hours of running; Include subfolders.
- [ ] Launcher icon on a device with Android 7.1 or older.
- [ ] Set up from another device: page opens from a laptop and a phone,
  wrong PIN is refused, a saved source appears filled in under its Setup
  entry, the page is gone after leaving the screen.
- [ ] Include subfolders on Nextcloud and Synology (and on Google Drive,
  with a shared-drive folder, once sign-in works): photos from nested
  folders appear; Test Connection counts them.
- [ ] Synology account with 2-step verification: code in setup, Test
  Connection, Save; photos still load after a restart and on the next day
  without a new code; "AndroSaver" appears among the trusted devices in DSM.
- [ ] Real providers: account switching, source management, authorization
  recreation, self-hosted redirects, real certificate failures, connectivity
  restoration, cache clean-up.
- [ ] OneDrive with a real account: large drive filling in over several
  refreshes, subfolder path with and without Include subfolders, photos
  still loading after the access token has expired.
- [ ] Reset stored credentials (Settings, Advanced): all sources signed out,
  setup works again afterwards; Test Connection on Nextcloud and Synology
  reports the photo count, an empty folder and a missing folder.
- [ ] Device Photos: deny the permission twice, then the switch explains
  where to allow it and opens the app settings.
- [ ] Synology sign-in on a real NAS (path and version now come from DSM).
- [ ] Report a problem on GitHub (Settings, Advanced): the QR code scans
  from the TV screen with and without a saved report, and the form opens
  pre-filled.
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
- [ ] High-gain audio, visual profiles and mode switching. (SlimeMold,
  Hyperbolic and ChromaWeave are confirmed on the TV.)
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
  In a dev build, a failure is listed under Settings, Advanced, Source
  status and Saved diagnostics. See the Google entry under Known gaps for why this may
  fail.

## Known gaps

- [ ] **Google Drive sign-in may not work at all.** The app requests the
  `drive.readonly` scope through Google's device flow. Google's documentation
  ("OAuth 2.0 for TV and Limited-Input Device Applications", Allowed scopes)
  lists only `drive.file` and `drive.appdata` for that flow, and `drive.file`
  cannot read photos the user already has. Not tested against Google; needs a
  real sign-in attempt, and if it fails a different sign-in flow. The sign-in
  screen now shows Google's own reason (for example `invalid_scope`).
- [ ] **Photo location data for stable builds** is fetched from `master`
  (`app/geodata/v1`), so the download works there only after the stable
  release that contains the feature. Files under `v1` must never change.

## Waiting on others

- [ ] Marvin: test results for the OneDrive QR codes (PR #8, PR #10) and
  the photo details (PR #9) on his account; all three are merged.
- [ ] Before a stable release: enter the prepared data-safety answers and
  permission purpose texts in the Play Console
  (`docs/play-store-checklist.md`, section 6). The dead dev download code
  `9149021` exists only in the README and `docs/architecture.md` on
  `master`; `dev` has the working code `8561102`, so the merge fixes it.
- [ ] Decision on a stable release from `dev` (stable is far behind the dev
  channel).
