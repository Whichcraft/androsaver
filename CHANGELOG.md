# Changelog

## [Unreleased]

### Fixed

- 2026-12-31: **Report a problem on GitHub** put the start of the saved
  reports into the form, and those began with the oldest kinds. A source
  failure of two months ago and an old interrupted session filled the
  address, and the failure of that day was cut off after its first lines
  (issue #11). The form now gets the newest report first, each report
  without blank lines, layout details, repeated lines and all but six stack frames, and no
  report older than seven days. **Saved diagnostics** lists the newest
  report first as well, and a saved source failure is removed when that
  source works again.
- 2026-12-31: The Android TV banner is a 320×180 bitmap
  (`drawable-xhdpi/ic_banner.png`) and no longer a vector drawable. On an
  Nvidia Shield the app had no picture in the launcher (reported on pull
  request #10); the vector banner is the likely cause, not confirmed.
- 2026-12-31: Immich: Show Photo Details now shows date and place for
  Immich photos. Both come from the server's photo list (`exifInfo`), as
  the previews carry no EXIF data; the offline cache keeps them. A photo
  without an EXIF date shows no date.
- 2026-12-31: Dropbox: a throttled listing request (HTTP 429) waits for
  `Retry-After` when it is at most 20 seconds and is repeated, instead of
  failing the refresh at once.
- 2026-12-31: Launcher icon on Android 7.1 and older: there were only
  adaptive icons, which those versions cannot use. PNG icons in five
  densities, square and round, are added.
- 2026-12-31: Device Photos stayed off without a word when the permission
  to read photos was denied. A denial is now explained, and once Android
  no longer asks, a dialog says where to allow it and opens the app's
  Android settings.
- 2026-12-31: Show Photo Details still queried Immich photos: the check
  looked at the start of the photo's ID, but the source registry puts the
  source scope in front of it. The provider is now read from the scope, also
  for photos from the offline cache.
- 2026-12-31: The date and place of a photo stayed on screen after the photo
  itself was taken off (source refresh removed it, slideshow stopped).
- 2026-12-31: A source refresh could change the photo underneath an open
  OneDrive QR code. The photo now stays until the code is closed.
- 2026-12-31: Synology has no default image folder any more. The former
  default `/photos` exists on few NAS devices (DSM names its shared folder
  `photo`). The setup screen asks for the folder before saving, and a
  source without one reports it instead of listing a missing folder. A
  saved folder, including a saved `/photos`, is kept.
- 2026-12-31: Visualizer on devices that cannot create the bloom buffers:
  the picture is copied to the screen without blending, so an effect that
  ends its frame with additive blending no longer brightens it frame by
  frame. A basic shader that cannot be built is reported as a render error
  instead of a black screen.
- 2026-12-31: The Show Photo Details summary now says that it applies to
  the slideshow; the switch is listed for every mode.
- 2026-12-31: Show Photo Details asked for the device photo location
  permission even when only cloud sources are used. It is requested, and
  its row shown, only while the Device Photos source is on.
- 2026-12-31: Build failure of 2.30.0: the summary of Show Photo Details
  contained an apostrophe that Android's resource compiler rejects. The
  text is reworded without one. The first 2.30.0 commit did not build; the
  published 2.30.0 (415) already has the apostrophe escaped.
- 2026-12-31: Photos shown from the offline cache could not use QR Open or
  QR Download because the cache dropped their OneDrive Graph endpoints.
  The cache manifest now keeps the stable endpoints (not tokens or
  short-lived URLs); cached QR requests use a freshly refreshed token and
  the endpoint is validated before credentials are attached.
- 2026-12-31: Long-press OK handling checked the session mode after the
  QR keys; the original order is restored so behavior is unchanged when
  the QR options are off.
- 2026-12-31: When every listed photo failed to load and nothing was cached,
  the screen stayed empty. The example photos are now shown, and after the
  next source refresh the listed photos get a new chance (the same applies
  after a fallback to the offline cache, which previously could end in an
  empty screen after the refresh).
- 2026-12-31: HEIC/HEIF photos are listed only on Android 9 and later, AVIF
  only on Android 12 and later; older devices cannot decode them and failed
  on each one. Dropbox, Nextcloud and Synology now use the same format rule
  as the other sources.
- 2026-12-31: Google and OneDrive sign-in no longer aborts when the network
  drops for a moment while waiting for the code to be entered.
- 2026-12-31: Dropbox sign-in shows Dropbox's reason for a refused code (for
  example an expired code) instead of "HTTP 400".
- 2026-12-31: A Google Drive Folder ID containing a quote character no longer
  breaks the listing request.
- 2026-12-31: In-app update: when Android reports no signing information for
  the downloaded APK file (reported for some Android 9 and later systems),
  the signer check falls back to the older signature query on both the
  download and the installed app instead of refusing the update.
- 2026-12-31: The weather widget no longer shows "-0°C" for temperatures
  just below zero.
- 2026-12-31: Google Drive and Dropbox setup: a changed folder was saved
  only by pressing Authorize and was otherwise lost without notice. It is
  now saved when the screen is left, as OneDrive setup already did.
- 2026-12-31: Weather settings: after entering the city or the API key, the
  summary still showed the warning for the old value until the screen was
  reopened.
- 2026-12-31: Google and OneDrive sign-in also keeps waiting when the
  provider answers a poll with an unreadable page (for example a gateway
  error), not only when the connection drops.
- 2026-12-31: CI: `dev` and `master` runs no longer share one queue. In a
  shared queue GitHub keeps only the newest waiting run, so a `dev` push
  could cancel a stable release that was still waiting.
- 2026-12-31: The weather answer and the Dropbox token refresh answer are
  read with a size limit, like every other provider answer.
- 2026-12-31: Synology: a refused sign-in now names the reason (wrong
  password, disabled account, 2-step verification, blocked address, expired
  password) instead of only "login failed"; Test Connection shows it.
- 2026-12-31: Synology: a folder typed without its leading slash, such as
  `photo/2024`, failed to list. The slash is now added.
- 2026-12-31: After a long photo list had failed completely, the offline
  cache or the example photos were given up after their first failing
  image instead of trying every one.
- 2026-12-31: Settings no longer closes when "Source status" is opened
  while the credential store cannot be read; a message is shown instead.
- 2026-12-31: A cache state file cut short by a power loss made every
  cloud source fail for good, until the app's cache was cleared. The next
  listing now rebuilds the file, the file is synced when written, and a
  listing no longer fails because its cache record cannot be written.
  The cache manifest is synced as well, so a power loss no longer discards
  the saved photos.
- 2026-12-31: OneDrive QR links (PR #8): the two link requests use a
  freshly refreshed access token instead of the one stored with the
  photo, which could have expired; "Creating link…" is shown while the
  code loads; the setting, README and privacy policies say that anyone
  with the sharing link can open the photo and where to remove it; the
  device-code error text names `Files.Read` again.
- 2026-12-31: If the credential store could not be opened once, for
  example right after boot, every cloud source failed until the app's
  process ended. The store is now opened again on a later access.
- 2026-12-31: OneDrive on Android 8.1 and older (HEIC) or Android 11 and
  older (AVIF): such photos already in the index from an earlier version
  were still listed and failed to load. They are now left out.
- 2026-12-31: If the offline cache cannot be read, the example photos are
  shown; before, the screen stayed empty.
- 2026-12-31: Nextcloud and Synology setup remove spaces around the user
  name, which a TV keyboard easily adds and which made the sign-in fail.

- 2026-12-31: Nextcloud: a folder listing that contained an entry pointing
  to another server made the refresh hang forever. Such entries are now
  skipped and the rest of the folder is listed.
- 2026-12-31: Nextcloud Test Connection reported "Connected, but no images
  found" after every successful test, although it does not look at the
  photos. It now reports the connection type, like the Synology test.
- 2026-12-31: Google Drive and OneDrive sign-in: when the provider refuses
  to issue a device code, the screen now shows the provider's reason (for
  example `invalid_scope` or `invalid_client`) instead of only the general
  hint about the Client ID.

### Documentation

- 2026-12-31: Architecture and module reference describe the credential
  reset, the removal of stale offline copies, the problem report code, the
  Synology sign-in and the Advanced rows; port notes name `20575e0`
  (2.31.0, 417) as the latest verified dev commit.
- 2026-12-31: Play Store checklist: why the location answers stay "No"
  with `ACCESS_MEDIA_LOCATION`, and purpose texts for the permission
  declarations (media location, photo access, audio). The store listing
  table has a location row.
- 2026-12-31: Both privacy policies: credential reset, the folder listing
  of Test Connection, Immich without photo details; the short store text
  now also covers Dropbox, Immich, Nextcloud, background refresh and the
  media location permission.
- 2026-12-31: README, OneDrive: what to do when a personal Microsoft
  account is refused the app registration ("create applications outside of
  a directory"): sign up for Azure once to get a directory, then register.
  Closes issue #1.
- 2026-12-31: Documentation pass for the photo details and the OneDrive QR
  codes. `docs/architecture.md`: `PhotoShare.kt`, `OfflineGeocoder.kt`,
  `PhotoLocationData.kt` and the `ACCESS_MEDIA_LOCATION` permission.
  `docs/module-reference.md`: `app/geodata/` and the new tests.
  `docs/settings-reference.md`, `docs/image-sources.md` and `README.md`:
  nothing is shown without EXIF data, 128 KiB read, Immich not queried.
  Both privacy policies: the read of the first 128 KiB from the photo's own
  source. `docs/psysuals-port-notes.md`: latest verified build. `TODO.md`:
  merged pull requests removed from the waiting list, TV checks and open
  items for the new features added.
- 2026-12-31: Checked every provider connector against the provider's own
  API documentation. README: Immich API-key permissions (`asset.read`,
  `asset.view`), and what Test Connection checks for Nextcloud and Synology.
  `TODO.md`: the gaps found (Google Drive scope and shared drives, Immich
  fields deprecated since 3.2.0, Synology default folder, sign-in endpoint
  and 2-step verification, Dropbox request volume).
- 2026-12-31: Two further documentation passes after the connector check.
  README: a notice that Google Drive sign-in is not confirmed to work, and
  the folder limits of Google Drive, Nextcloud and Synology (no subfolders,
  no shared drives, Synology paths start with a shared folder, no 2-step
  verification). `docs/image-sources.md`: the exact endpoints, scopes,
  request fields and limits of every provider as checked against its
  documentation, and what each Test Connection confirms.
  `docs/module-reference.md` and `docs/architecture.md`: the refused
  device-code reason and the connection tests. Corrected in
  `docs/settings-reference.md` and `docs/play-store-checklist.md`: HTTP or
  an invalid certificate is possible for Immich, Nextcloud and Synology
  alike, only by explicit switch, never as an automatic fallback.

### Added

- 2026-12-31: **Set up from another device** (Settings, Image Sources):
  the device shows an address, a QR code and a six-digit PIN, and serves a
  setup page to a browser in the home network, where the keys, passwords,
  hosts and folders of Google Drive, OneDrive, Dropbox, Immich, Nextcloud
  and Synology can be typed or pasted. Sign-in, Test Connection and
  switching a source on stay on the device. The page runs only while the
  screen is open (at most ten minutes), accepts callers from the local
  network under its own address only, closes after five wrong PINs, never
  shows saved secrets and is plain HTTP. Not tried on a device.
- 2026-12-31: Synology accounts with 2-step verification can sign in.
  Setup has a field for the code; it is sent once, DSM remembers the device
  as "AndroSaver" and returns a device token that replaces the code from
  then on (`SYNO.API.Auth` version 6). The code is not stored, the token is
  stored encrypted. The sign-in errors for a missing, refused or enforced
  code each say what to do. Not tested against a NAS.
- 2026-12-31: **Include subfolders** for Google Drive, Nextcloud and
  Synology, off by default: the folders below the configured one are read
  level by level, at most 200 folders and 2,000 photos. Test Connection on
  Nextcloud and Synology counts with the switch as set. The walk ends after
  40 seconds with the photos found so far, because a refresh that runs for a
  minute is discarded as a whole. A subfolder that is gone (HTTP 404) or that
  File Station refuses (errors 407, 408) is left out; any other failure fails
  the refresh, so the last complete list stays. On Synology the recycle bin
  (`#recycle`) and the thumbnail folders (`@eaDir`) are not entered.
- 2026-12-31: Google Drive: a folder on a shared drive can be used; the
  listing and the downloads set the shared-drive parameters.
- 2026-12-31: Dropbox setup has an **Include subfolders** switch, off by
  default.
- 2026-12-31: Settings, Advanced: **Report a problem on GitHub** shows a QR
  code for a pre-filled issue form (app version, device model, Android
  version, start of the saved report; address limited to 1200 characters so
  the code stays scannable). The app sends nothing; the user submits the
  form on their phone.
- 2026-12-31: Settings, Advanced: **Reset stored credentials**. After a
  confirmation it deletes every saved password, token, client ID and API
  key, the encrypted store and its master key, and opens an empty store.
  For a device whose keystore lost the key, where until now only clearing
  the app data helped. The offline copies of the photos are deleted as
  well; other settings are kept.
- 2026-12-31: Offline copies that no source can show any more are deleted
  when a source setup screen is left: after a sign-out, a new sign-in, a
  changed server, account or folder. Until now they stayed on disk until
  newer photos pushed them out. Copies of a source that is only switched
  off are kept (`SavedImageCleanup`, `ImageCache.clearStaleScopes`).
- 2026-12-31: Test Connection for Nextcloud and Synology lists the folder
  and reports the number of photos found, an empty folder or the listing
  error, instead of checking the sign-in alone.

- 2026-12-31: Photo date and approximate offline location details behind a
  new **Show Photo Details** switch (off by default), so Show Clock is
  unchanged. The EXIF date and GPS metadata are read from local files/content
  URIs directly or from a bounded remote header range without copying the
  full image. On Android 10+ the location permission is requested only when
  the switch is enabled. The city and country datasets are a separate
  optional download from Settings (**Photo Location Data**, about 0.75 MB),
  checksum-verified before use and not bundled in the APK. Tapping the
  installed row shows the GeoNames (CC BY 4.0) and Natural Earth attribution
  and source links.
- 2026-12-31: Photo details (pull request #9 by Marvin, with changes on
  top): a photo without readable EXIF data shows nothing instead of
  "unavailable" texts, also when the lookup fails or the location data is
  not installed; the read from a remote photo is 128 KiB instead of
  512 KiB; Immich photos are not queried, because the previews the app
  loads carry no EXIF data.
- 2026-12-31: The photo-location datasets now use GeoNames cities15000 and
  Natural Earth 110m borders (about 0.75 MB instead of 7.5 MB, and a much
  smaller in-memory footprint) and ship with `app/geodata/generate.py`, which
  regenerates them deterministically from pinned, checksum-verified source
  snapshots.
- 2026-12-30: OneDrive photos in subfolders (pull request #6 by Marvin,
  issue #4). The app keeps a local index of the drive and updates it in
  steps through Microsoft Graph delta queries, so large drives fill in over
  several refreshes. OneDrive Setup gains an Include subfolders switch (on by
  default), the number of indexed photos and a Find more photos button.
  Changing the folder no longer needs a new authorization, and photo
  requests refresh an expired sign-in token once.
- 2026-12-30: BranchesWeave, a new effect right after Branches: a woven
  fractal tree of seven trunks that fork six times into a lattice of arches.
  Bass makes it breathe, beats send a pulse from the centre to the tips, mids
  open the forks and treble lights the fork nodes. It is psysuals 3.29's
  Branches Weave, written for both projects.
- 2026-12-30: Dev builds record what the screensaver is doing (effect,
  intensity, running time, app version, Java heap) once a minute and on
  every effect switch, so a report about an interrupted session says where
  it stopped.

- 2026-12-30: The dev-build performance box shows the intensity level and the
  gain the current effect derives from it.

- 2026-12-30: Channel +/− switch to the next/previous visualizer effect, like
  Left/Right, on setups where the TV passes these keys to the device.
  Slideshow keys are unchanged.

- 2026-12-30: Ten intensity levels per effect from psysuals 3.28. Effect
  Intensity in Settings lists levels 1 to 10 instead of Off, Low, Medium, High
  and Max, and Up/Down on the remote move one level. Each effect has its own
  range: level 5 is its tuned default and behaves as the former default
  (Low), level 1 is the calmest setting that still follows the music, level 10
  the strongest it handles well. The level also scales the mid and treble
  response gently. A saved Off/Low/Medium/High/Max value is converted once to
  its nearest level (1, 5, 9, 10, 10).
- 2026-12-30: Added five effects from psysuals 3.28, placed before Spectrum
  and Waterfall: SpiralWeave (a woven vortex of spiral arms), NovaWeave (a
  sevenfold kaleidoscope of woven rings and stars), HexLoom (an endless
  honeycomb of woven rosettes), MoireWeave (two ring systems interlacing into
  moire fringes) and LotusBloom (a mandala of glass petals that opens with the
  bass). The registry now has 42 effects; new effects are enabled in saved
  selections automatically.

- 2026-12-07: Dev builds have a "Show Performance Overlay" switch under
  Display Overlays. It is off by default and brings back the visualizer
  performance box (effect, resolution, frame time, FPS and vertex count);
  release builds do not show the switch.
- 2026-12-07: Added two effects from psysuals 3.24: MandalaLoom, a slow
  tunnel of woven sixfold rings travelling towards the viewer, with a gold
  ring launched on every beat rise; and PrismTide, caustic light on a slow sea
  whose seams split into red, green and blue lines. They follow Lanterns;
  Spectrum and Waterfall stay last, and existing effect selections gain the
  new effects automatically.
- 2026-11-14: Added three effects from psysuals: Horizon, a landscape built
  from the music with spectrum-shaped ridges scrolling toward a sun; Caustics,
  the light net on the floor of a pool, with ripples on beats; and Lanterns,
  paper lanterns rising over a dark lake with shimmering reflections. They
  follow ChromaWeave; Spectrum and Waterfall stay last, and existing effect
  selections gain the new effects automatically.

- 2026-12-30: Five bundled example photos for the slideshow, shown while no
  image source is set up: whale shark, manta, green turtle, squid and
  frogfish. They are the author's own underwater photos at 2560×1440 with
  his watermark and add about 1.7 MB to the app.

### Changed

- 2026-12-31: Immich search uses the form introduced with Immich 3.2: a
  `filter` object and paging by cursor, in place of the fields deprecated
  there. A server before 3.2 is recognised (HTTP 400, or an answer
  without `nextCursor`) and asked in the former form. Not tested against
  a server.
- 2026-12-31: Dropbox photos are downloaded from the content endpoint with
  the account's token. The former request for a temporary link per photo
  (up to 2,000 per refresh) is gone, and with it `TemporaryLinks`. The
  file revision comes from the listing.
- 2026-12-31: Synology sign-in asks DSM (`SYNO.API.Info`) for the path and
  versions of `SYNO.API.Auth` and uses `entry.cgi` version 6 on current DSM,
  as the DSM Login Web API guide describes. An older DSM gets its highest
  version; without an answer the former `auth.cgi` version 3 is used. Not
  tested on a NAS.
- 2026-12-31: One privacy policy: `store/privacy-policy.md` is removed and
  the store listing points to `docs/privacy-policy.md`.
- 2026-12-31: Settings has an **Advanced** category with Source status,
  Saved diagnostics, Saved images by source and Reset stored credentials.
  About keeps the version and update row. No setting changed its key.
- 2026-12-31: Unit tests for code that had none: the Dropbox listing page
  and folder rule (`DropboxSourceTest`), the OpenWeatherMap answer
  (`WeatherFetcherTest`) and which photos are asked for EXIF data
  (`PhotoShareTest`). The parsers moved into companion objects for this;
  their behaviour is unchanged.
- 2026-12-31: Provider set-up steps in the README checked against the
  providers' current documentation. Google: Google Auth Platform (Branding,
  Audience, Clients), the client type's current name and the 7-day refresh
  token limit in Testing status. Microsoft: Entra admin center, the current
  account-type label, no platform or redirect URI for the device code flow.
  Dropbox: the Permissions tab with the two scopes the app needs. `TODO.md`
  records that Google's device flow may not allow the Drive scope the app
  requests.
- 2026-12-31: Two more documentation passes against the code. Corrected:
  the README named settings differently from the app ("Preview" for Start
  Now, "Weather City" for City, "Schedule" and "Active from / until" for
  Enable Schedule and Start Hour / End Hour, mode names in the settings
  intro) and described Dropbox formats as "any format supported by Glide"
  instead of the extension list. `docs/image-sources.md` showed an
  `ImageSource` interface with one member; it now shows the real one and
  explains `isConfigured`, `enumerate` and the further `ImageItem` fields.
  Added: formats and limits per provider, default ports and folders of the
  self-hosted providers, the Manual Unused Space Color setting, and fuller
  check-lists for adding a source or an effect.
- 2026-12-31: `LICENSE` no longer calls the source "confidential"; the
  repository is public. All rights remain reserved.
- 2026-12-31: Two further documentation passes against the code. Corrected:
  the Google Drive listing limit (20 pages, not 40) in two docs; the Play
  Store review instructions ("Start Now" and "Visualizer" as the app names
  them, example photos without a source) and the "open-source" wording,
  which contradicted the licence. Added: the modules the architecture
  overview omitted, the settings entries that only open a screen, the place
  of the example photos in the data flow, and a heading that marks the
  dated design notes in `docs/module-reference.md` as written at the time.
- 2026-12-31: Documentation pass after the clean-up: ChromaWeave has its own
  section in `docs/visualizer-modes.md` and a row in the reactivity table;
  the README names the real build variants; `docs/module-reference.md`
  lists the icon and theme resources, bundled photos, build files, CI
  workflow, publish script, store assets and the OneDrive tests it lacked.
- 2026-12-31: Removed `GraphPages.kt` and its test; the OneDrive delta index
  replaced the children listing it served. `TODO.md` now holds only open
  items, grouped by area; finished items live in this changelog and the git
  history. The README no longer repeats the release notes of 2.2 to 2.12
  and lists the slideshow remote keys with the other slideshow features.
- 2026-12-31: Clean-up of unused parts. Removed the `androidx.leanback`
  and `leanback-preference` dependencies, which no code or theme used (the
  TV launcher entry does not need them), the unregistered `CliffordMode`
  with its documentation, three unused audio status texts and two unused
  template colours.
- 2026-12-30: The bundled example photos are shown until a source is set up.
  That now includes sources that are switched on but not configured, which
  used to leave the slideshow empty. They also return as a last resort when
  the set-up sources list no photos and the offline cache is empty, instead
  of "No images found", and give way as soon as a source delivers photos;
  meanwhile the notice box at the bottom left reads "No images found,
  showing example photos".
  The Image Sources summary reads "Example photos (no source set up)"
  instead of "No sources active".
- 2026-12-30: Documentation pass for the example-photo fallback: order of
  precedence (sources, offline cache, example photos) in the README,
  `docs/image-sources.md` and `docs/module-reference.md`, corrected
  descriptions of `ImageSourceRegistry` and the bundled assets, latest
  verified build in the port notes, and a TODO section with the open TV
  checks and the state of the contributor pull requests.
- 2026-12-30: Increased dev publication identity to 2.26.0 (411).
- 2026-12-31: Increased dev publication identity to 2.30.1 (416).
- 2026-12-31: Increased dev publication identity to 2.30.0 (415).
- 2026-12-31: Increased dev publication identity to 2.29.0 (414).
- 2026-12-31: Increased dev publication identity to 2.28.0 (413).
- 2026-12-31: Increased dev publication identity to 2.27.0 (412).
- 2026-12-30: Increased dev publication identity to 2.25.0 (410).
- 2026-12-30: Documentation pass: a Continuous integration section in
  `docs/architecture.md`, the format rule for all sources, the latest
  verified dev build and the CI note in `AGENTS.md`.
- 2026-12-30: Increased dev publication identity to 2.24.2 (409).
- 2026-12-30: The CI emulator jobs install and boot the emulator in the
  background while Gradle compiles the app and its tests, instead of one
  after the other.
- 2026-12-30: Increased dev publication identity to 2.24.1 (408).
- 2026-12-30: Faster CI. The signed APK is built while the tests run and is
  published only after they pass. Branches other than `master` run the JVM
  tests for two variants (dev debug, prod release) instead of all eight; a
  push to `master` still tests every variant. `dev` now saves the Gradle
  cache, the emulator gets a 256 MB app heap instead of 16 MB, and the
  publish-script check runs once per run.
- 2026-12-30: Increased dev publication identity to 2.24.0 (407).
- 2026-12-30: New app icon, "spiral bloom": three arms of coloured dots
  growing out of a pale core, after the SpiralWeave effect, on a dark blue
  ground. It replaces the TV with a night landscape in the launcher icon, the
  Android TV banner and the store icon, banner and feature graphic. The TV
  banner now spells the full name; the old one stopped at "AndroSav".
- 2026-12-30: Documentation brought up to date with the new icon, the bundled
  example photos, the OneDrive index and the latest verified dev build.
- 2026-12-30: Increased dev publication identity to 2.23.0 (406).
- 2026-12-30: The OneDrive index is closed with its own helper instead of
  the standard `use`, which needs Android 10 for this class and would fail on
  older devices.
- 2026-12-30: Increased dev publication identity to 2.22.0 (405).
- 2026-12-30: Updated the vendored psysuals reference to upstream main
  `56ee5b3` (v3.29.0), imported into
  `psysuals/` as a squashed subtree from `ce702a3`.
- 2026-12-30: Dev builds keep a warning log for the session report: Android's
  memory warnings, visualizer render errors and effects that stay below
  15 FPS for five seconds are written to the session's marker file (newest
  twelve) and listed when the next start reports an interrupted session.
- 2026-12-30: SpiralWeave replaces Spiral, which is removed; a saved Spiral
  selection moves to SpiralWeave. NovaWeave now follows Nova and SpiralWeave
  takes Spiral's place in the effect order. The registry stays at 42 effects.
- 2026-12-30: Cube is calmer: slower steady tumble, softer beat kicks, lower
  spin and size caps.
- 2026-12-30: The large TriFlux triangles turn with the music: slow when it
  is quiet, faster with bass, mids and treble, with a kick on every beat.
- 2026-12-30: The "previous session ended" report is useful and dev-only. It
  names Android's exit reason in plain words (every reason, with Android's
  own note and the process state), shows the last recorded state of the
  session, and is no longer raised when the user or an app update stopped the
  app, or when the process ended after the screensaver had already stopped
  showing. Release builds show neither the report nor the banner.
- 2026-12-30: Removed the Left/Right Buttons setting that dev builds 2.20.0
  and 2.21.0 offered. Left/Right always switch effects again, and media
  control is left to the remote's media keys, because many TVs keep
  Channel +/− for themselves.
- 2026-12-30: Brought README, the architecture, module, mode and port-note
  references and the store listing text in line with the 42-effect registry,
  the ten intensity levels and the new remote keys; clarified that OneDrive
  setup works with personal Microsoft accounts and needs a free app
  registration.
- 2026-12-30: Checked every document against the code. README gains a
  summary of the dev-channel changes since 2.12 and the missing settings
  (image behaviour for slideshows, audio response, performance overlay,
  source status, saved diagnostics, saved images). The architecture and
  module references now list every source file and test, the current 42
  effects and the session diagnostics; the settings reference gains the
  visual profile, the performance overlay and the About rows. Corrected the
  Immich API description, the MoireWeave budget, the Cube description and
  the stated direction of Up/Down. Both privacy policies now say that
  failure reports stay on the device.
- 2026-12-30: Play/pause, next, previous and the other media keys no longer
  close the visualizer; they are passed to the music player.
- 2026-12-30: Increased dev publication identity to 2.21.0 (404).
- 2026-12-30: Increased dev publication identity to 2.20.0 (403).
- 2026-12-30: Increased dev publication identity to 2.19.0 (402).
- 2026-12-30: Cube has the look of its first version back (psysuals 3.28): a
  lively steady tumble, beat rises that swing the rotation, a size cap of
  1.35, and satellites that orbit faster and leave long trailing ribbons and
  echo cubes drawn from their last 44 positions.
- 2026-12-30: Both Magnetar bodies pulsate with the beat: they swell by up to
  about half their size and flare, the sink a moment after the source, and
  the particle stream beside the source flares with them.
- 2026-12-30: Synapse's size follows the music in both directions: from 48
  dots in silence (previously 70) to 150 in busy passages. Missing dots sprout
  at up to six per second, each with a flash and a small ring at its parent;
  surplus dots fade and retire about twice per second.
- 2026-12-30: Tesseract leaves more trailing lines: eight echoes reaching back
  24 frames (previously three over six) and a ribbon along the path of every
  vertex.
- 2026-12-30: Imported psysuals upstream `main` `ce702a3` (v3.28.0) into
  `psysuals/` as a squashed subtree from `ebfe77c`.
- 2026-12-07: Imported psysuals upstream `main` `ebfe77c` (v3.27.0) into
  `psysuals/` as a squashed subtree from `3ec6bc9`.
- 2026-12-07: Chromatic drops land as far as possible from the live ripples
  (best of 16 candidates) instead of about 0.8 of a ripple's maximum radius
  beside one, as in psysuals 3.27, so the rings no longer crowd together.
  Android keeps its cap of nine drops.
- 2026-12-07: Synapse grows with the music, as in upstream psysuals: busy
  passages sprout visible new branches from recently fired nodes (up to 150
  points, previously 90) and quiet passages prune the network back to 70.
  Firing nodes send out rings, arriving signals burst into sparks, signals
  shift colour along their path, and strong beats add red/blue RGB-split
  fringes. Nearest-neighbour rewiring no longer sorts a list per node.
- 2026-12-07: ChromaWeave, MandalaLoom and FlowField run much faster on
  Android TV boxes, where they managed only 6-8 FPS. TV boxes usually report a
  1080p surface even on 4K panels, so the 1280x720 cap never applied.
  ChromaWeave and MandalaLoom now lower their field resolution when frames run
  slower than about 30 FPS (down to 512x288 at most, smoothly upscaled, so the
  image gets slightly softer) and raise it again when there is headroom.
  FlowField samples its flow field on a coarse grid, takes directions and
  colours from lookup tables, reseeds without a random draw per particle, and
  draws each particle as one GL point instead of six vertices.
- 2026-12-07: Imported psysuals upstream `main` `3ec6bc9` (v3.26.0) into
  `psysuals/` as a squashed subtree from `1f9cfd8`.
- 2026-12-07: Ported the psysuals 3.26 effect changes. Magnetar is rebuilt:
  the full-screen field wash is gone, and two magnetars orbit on a dark sky
  while particles stream from a warm source into a cool, ringed sink. Spiral
  no longer looks like it runs at a low frame rate: its travel is smoothed,
  follows the frame time and stays under one point spacing, and each arm has
  twice as many points. Cube spins calmly again and only bumps on beat rises.
  Ferrofluid's spikes swell and settle instead of trembling. Tunnel's gate
  stars stay visible until the camera passes through their gate. Nova reacts
  one intensity step lower than the beat gain setting. Bubbles no longer
  piles up into one layer under loud music (at most 260 bubbles). Aurora's
  ribbons slowly breathe in thickness instead of jittering with the mids.
  Chromatic's ripples grow slower, last longer and overlap. LiquidLight is
  dimmer. ChromaWeave and MandalaLoom shade at most 1280x720 on screens
  above 1080p, a ninth of the pixels at 4K.
- 2026-12-07: Imported psysuals upstream `main` `1f9cfd8` (v3.25.0) into
  `psysuals/` as a squashed subtree from `d8ddfee`.
- 2026-12-07: Tunnel is rebuilt as in psysuals 3.25, because it sometimes
  seemed to run backwards. Rings, twisting side lines, colour bands and shards
  are now fixed along the tube's path and the camera only travels forward at
  a smoothed speed that bass and mids raise; the tube no longer swells with
  the music. Beats add a short surge and a light pulse that rushes towards the
  viewer, and frames are fully repainted instead of leaving trails.
- 2026-12-07: ChromaWeave, MandalaLoom and PrismTide draw their field at no
  more than 1920x1080 pixels and scale it up smoothly on larger screens, so a 4K TV
  shades a quarter of the pixels per frame.
- 2026-12-07: Imported psysuals upstream `main` `d8ddfee` (v3.24.0) into
  `psysuals/` as a squashed subtree from `40711a5`.
- 2026-12-07: Ported the psysuals 3.24 effect changes. Yantra slows to about
  30 % speed in silence and returns to full speed within about a second when
  music plays. Ferrofluid's spikes move independently and keep moving in quiet
  passages, and every beat kicks them in proportion to its strength.
  Tesseract fills more of the screen, shades its edges by depth in the fourth
  dimension and leaves three faint echoes instead of a smear. LiquidLight is
  less glaring, Horizon travels 15 % faster, and FlowField keeps its 1080p
  particle count and cost on 1440p and 4K screens, with larger particles.
- 2026-12-07: Increased dev publication identity to 2.17.0 (400) for the
  psysuals 3.26 port.
- 2026-12-07: Increased dev publication identity to 2.16.1 (399) for the next
  dev-channel publication.
- 2026-12-07: Increased dev publication identity to 2.16.0 (398) for the next
  dev-channel publication.
- 2026-12-07: The visualizer no longer shows the dev-build performance box.
  The audio status box now appears only when no signal is received, reading
  "Audio: not receiving signal", or when the audio permission is missing,
  keeping the existing permission notice; it stays hidden in every other
  audio state.
- 2026-11-14: Increased dev publication identity to 2.15.0 (397) for the next
  dev-channel publication.
- 2026-11-14: Imported psysuals upstream `main` `40711a5` (v3.23.0 plus the
  Caustics and Lanterns modes) into `psysuals/` as a squashed subtree.
- 2026-11-13: Ported the psysuals 3.22 reworks of three effects. Corridor is
  rebuilt as a ride down a solid neon corridor with perspective walls, ribs,
  spectrum-driven wall bars and a pulse of light on every beat; its rounded
  frames and spark history are gone. Mobius is a solid, shaded ribbon that
  stands upright in the plane of the screen instead of a wireframe whose
  lines crossed into noise. Chromatic draws each ripple as one clean spectral
  band and keeps its drops apart; the nine-ring cap stays.
- 2026-11-13: Increased dev publication identity to 2.14.1 (396) for the next
  dev-channel publication.
- 2026-11-13: Increased dev publication identity to 2.14.0 (395) for the next
  dev-channel publication.
- 2026-11-13: Ported the psysuals 3.21 Mycelium rewrite: three fruiting bodies
  grow a violet hyphal web over an opaque indigo ground, cyan light packets
  travel the filaments and hand over at the junctions, amber spores drift and
  germinate, and the colony keeps a heartbeat of its own in silence. The model
  holds no GL state and is covered by JVM checks for bounded pools, packet
  routing, germination, silence and resize.
- 2026-11-13: Increased dev publication identity to 2.13.0 (393) for the next
  dev-channel publication.
- 2026-11-13: Reworked LiquidLight as a bounded dye simulation: a coarse
  velocity grid advects dye and heat, beats inject vortices and the field is
  shaded from a texture. It no longer reads like Plasma or Phason.
- 2026-11-13: Rewrote Cymatica on a GLES2 shader that evaluates the Chladni
  plate per pixel, so the nodal lines are smooth instead of blocky cells.
- 2026-11-13: Made Tunnel follow the music again: the ride speed, the tube
  width and the ring brightness answer bass and mids, with a beat kick that
  surges and settles. The camera path stays independent of the audio.
- 2026-11-13: Gave Persistence a music-driven size pulse and faster colour
  cycling, and Ferrofluid springy peaks with a rainbow skin.
- 2026-11-13: Spread Chromatic's drops across the frame and softened its
  treble warp so the prismatic outlines interfere less.
- 2026-11-13: Seeded SlimeMold across the whole screen and sped up its
  colour cycle; made Phason evolve faster with the music while keeping its
  wave directions audio-independent, and added a bounded geometry trail to
  Tesseract.
- 2026-11-13: Restored the cube's slow line afterglow: it fades the retained
  scene at the psysuals 18/255 rate instead of clearing it every frame, and
  opts out of the shared 48/255 trail floor explicitly.
- 2026-11-13: Shortened the spiral's trails and enlarged its ring bubbles, so
  the arms stay crisp and the periodic cross-rings read as distinct bubbles.
- 2026-11-13: Reworked Magnetar onto one level: the scene fades toward black
  and the dipole contours are added into the same buffer as the particles, so
  no translucent background plate remains; the contour bands drift slowly and
  answer bass only slightly.
- 2026-11-13: Closed the release-publication checklist item: dev 2.12.11 (392)
  was built and published in run 43314405018 with APK and manifest version,
  checksum and size agreeing.
- 2026-11-12: Replaced stale port-status notes with the current subtree/native
  boundary, explicit Mycelium registry-slot preservation, and TV-stick measurement
  guidance distinguishing the dev overlay from the short offscreen FPS survey.
  Prepared dev publication 2.12.11 (392).

- 2026-11-12: Consolidated development in the primary checkout on dev, shortened
  project instructions, and enabled explicit legacy-changelog verification.
- 2026-11-12: Increased dev publication identity to 2.12.10 (391).

- 2026-11-12: Updated psysuals v3.21.0 reference-source subtree from
  `2080070db572a615185f069afbb16c54478702d6` to
  `d7e9af05013fcc05e8add9f9924a5f45668c067f`; Android Kotlin code is unchanged.
- 2026-11-12: Made project AI instructions trackable and clarified proportionate
  planning, persistent dev worktrees, subtree provenance, safe cleanup,
  scoped changelog maintenance, release authorization, and verification limits.

### Removed

- 2026-12-30: Removed the Off intensity setting (no beat reaction), as
  psysuals 3.28 does; a saved Off becomes level 1.
- 2026-12-07: Removed the Mycelium effect, as psysuals 3.24 does. A saved
  effect selection that included Mycelium now includes Yantra instead.
- 2026-11-12: Removed fully merged local pre-2.11 checkpoint and remote
  ChromaWeave performance branches after checking ancestry and open pull requests.

### Fixed

- 2026-12-31: The QR Download code was drawn in a 120dp box in the
  corner. The long preauthenticated download URL packed its modules so
  tightly that a phone camera could not read it. The download QR now sits
  centred and fills most of the screen at one pixel per module; the
  long-press Open in OneDrive QR stays small in the corner.
- 2026-12-31: QR Download on a OneDrive photo always failed with "Could
  not share this photo" because the item metadata request selected
  `@microsoft.graph.downloadUrl` with `$select`, which Microsoft Graph
  v1.0 answers without the download URL. The app now requests the item
  metadata without `$select` and reads the preauthenticated URL from the
  response.
- 2026-12-31: OneDrive Setup showed "Could not update photos. Check your
  connection and authorization." while the account was authorized, because
  an index database written by another build shared schema version 3 with a
  `viewed` column and no `version` column. The app now rebuilds a foreign
  index layout on open and refills it from Microsoft Graph on the next
  refresh.
- 2026-12-30: Device Photos, Google Drive, OneDrive and Nextcloud listed
  every file with an image type, including TIFF, SVG, Photoshop and camera
  raw files, which the slideshow cannot decode. A TIFF failed on every pass
  and, in dev builds, raised the error report. All sources now list only
  formats the app can show (JPEG, PNG, GIF, WebP, BMP, HEIC/HEIF, AVIF).
  The OneDrive index (now version 3) drops such files it had already
  indexed. Found with the dev error report on a TV.
- 2026-12-30: MoireWeave reached 11.6 FPS on a TV. It now uses the 720p
  large-screen budget and the frame-time governor like the other weave
  fields.
- 2026-12-30: Immich Test Connection looks into the configured album and says
  whether images were found. It used to test only the library and always
  reported "Connected, but no images found", even for a working source.
- 2026-12-07: The emulator lifecycle test waits for rendered visualizer
  frames instead of the removed dev performance box, which had failed the
  2.16.0 (398) device jobs.
- 2026-12-07: Cube's satellite cubes no longer leave trails behind them, and
  the cubes bump with the music again: each beat kicks the rotation and
  springs the size outward, up to a fixed cap.
- 2026-11-14: Mid and treble no longer jump when music returns after a pause.
  Their running averages hold through pauses judged against the band's noise
  floor, are seeded from the first second instead of a fixed value, catch up
  quickly after silence and follow quieter passages; the level is capped.
- 2026-11-14: Magnetar and FlowField particles no longer collapse onto a few
  pixels over time, ChromaWeave no longer flickers after minutes of music,
  Butterflies keep their size over resize round trips, Bubbles caps its swell
  on loud beats, and Spectrum, Waterfall, Spiral, Bubbles, Aurora and Corridor
  tolerate short, empty or non-finite spectra and very narrow surfaces.
- 2026-11-13: Fixed the Mycelium packet handover. At a junction with three or
  more filaments the sibling filament was picked by an index that could turn
  negative, which aborted the colony update with an IndexOutOfBoundsException.
- 2026-11-13: Moved the visualizer's vertex staging out of the managed heap.
  The 256K-vertex batch was mirrored in a 6 MiB float array beside the upload
  buffer, which no longer fitted the 16 MiB heap of an API 29 device once the
  reworked effects were resident. Vertices are now written straight into the
  direct upload buffer, which also drops the per-frame copy.
- 2026-11-13: Repaired the frame-wide brightness scan in the device suite,
  whose misplaced brace kept the Android test sources from compiling.

All notable changes to AndroSaver are documented here.

## 2026-10-26 — psysuals v3.20 Android backport

- Backported latest effect behaviour and the 32-mode registry; removed Morphogenesis and Mandelbox from Kotlin and settings.
- Added elapsed-time dynamics, separate geometry/light smoothing and saved Auto/Laptop/TV visual profiles.
- Ported connected Hyperbolic sphere facets, metallic Ferrofluid peaks, seven-wave Phason, gradual Synapse growth and weighted Cymatica nodes.
- Retuned Cube/Tunnel/Plasma/Persistence/Lissajous/Mobius/Chromatic/Lattice/TriFlux; preserve live simulation state on viewport changes.
- Clear scene, both bloom buffers and the presentation framebuffer on effect changes and resize; present black switch frames before the next effect.
- Added JVM timing/geometry/resize/activation regressions and EGL device coverage for all 32 modes and framebuffer clearing.
- Updated current README, store listing and all visualizer documentation; historical release entries remain historical.
- Verified native backport `18661a1` as dev `2.12.5` (code `384`): all eight JVM variants, 16 integration tests on each API 29/35 emulator, signed APK publication and downloaded-asset integrity passed in [run 40414215709](https://github.com/Whichcraft/androsaver/actions/runs/40414215709).

## 2026-10-26 — psysuals v3.20.0 subtree update

- Updated the squashed `psysuals/` subtree from `4dc8095` to upstream main
  `0579390b296530fe05fbccf1eebaa37e7aa22952`; the imported tree matches exactly.
- Imported upstream GL composition/feedback, elapsed-time/profile, resize and
  effect refinements, plus upstream's removal of Morphogenesis and Mandelbox.
- Kept Android Kotlin effects, tuning and its 34-mode registry intact. This is
  a Python reference-source sync, with the boundary documented in the port notes.
- Passed 127 Python unit tests and the headless smoke test for all 32 upstream
  effects; local checks did not exercise a real ModernGL context.

## 2026-10-11 — v2.11.2: psysuals effect rendering update

- Updated the squashed `psysuals/` subtree through upstream main commit
  `4dc8095`.
- Added optional fullscreen ModernGL rendering for Phason, Ferrofluid, and
  Mandelbox, with their CPU fallbacks retained in the source subtree.
- Reworked Mycelium motion, branching, and spectral color while bounding its
  active drawing work; refined Spiral and SlimeMold detail.
- These are Python source changes. The Android Kotlin renderer was not edited.

## 2026-10-11 — v2.11.0: Android TV visualizer quality

- Reset the generated app version to the 2.11 minor line; patch versions
  increment for non-merge commits on the release line after this bump.
- Improved Android TV rendering detail for the eight psysuals field effects
  while retaining the adaptive grid ceiling that protects GLES batch limits.
- Fixed Cube's accumulated line trails and Spectrum's retained peak bars;
  reduced Aurora brightness for Android TV displays.
- Made Mycelium colonies wander and strengthened Tesseract's audio response
  across three rotation planes.
- Preserved the user-requested nine-ring Chromatic cap.
- Improved remote key dispatch and retained detailed debug diagnostics for
  visual effect failures.
- Updated the squashed `psysuals/` subtree through upstream main commit
  `adfd17e`, including the Mycelium/Tesseract source changes already reflected
  in the Android ports and the upstream Bubbles alpha guard.

## 2026-09-28 — psysuals v3.19 subtree sync and Android parity

- Updated the `psysuals/` subtree to upstream v3.19.0 (`99f47da`).
- Backported the revised four-band genre classifier and FFT-derived Aurora,
  Bubbles, Cube, and Lattice response tuning.
- Ported Tunnel's path-relative camera tracking while retaining the existing
  GLES ring-buffer and adaptive-field adaptations documented in the port notes.

## 2026-09-23 — v2.10.0: Android TV quality and documentation cleanup

- Reset the generated app version to the 2.10 minor line; patch versions
  continue from the Git commit count after this bump.
- Consolidated the Android port notes, module reference, settings reference,
  and visualizer documentation around the current psysuals v3.18 integration.

## 2026-09-23 — psysuals v3.18 subtree sync and Android TV quality backport

- **Repository integration**: Updated the `psysuals/` Git subtree to upstream
  v3.18.0 (`a543912`); desktop-only Python runtime changes remain in the
  subtree and are not copied into the Android renderer.
- **Visualizer parity**: Backported the upstream Chromatic five-ring cap,
  Spiral FFT/beat response, and Persistence fourth-coordinate rotation.
- **Android TV rendering**: Increased the shared field simulation to 64×36 and
  added an adaptive interpolated render grid capped below the GLES batch budget
  to prevent pixelated field effects on high-resolution TVs.
- **Image fallback**: Fixed cached local-image loading by passing filesystem
  cache paths to Glide as `File` models instead of `file:` URL strings.

## 2026-08-21 — Synology transport and visualizer diagnostics

- **Synology**: Accept HTTP-only NAS endpoints and automatically retry self-signed, expired, or otherwise invalid HTTPS certificates on the configured self-hosted endpoint; HTTPS-to-HTTP fallback handles NAS installations without TLS.
- **Visualizer**: Render exceptions are captured once per mode, logged, shown through the persistent on-screen error overlay with cause/stack details, and replaced by a visible red fallback frame instead of silently killing rendering.

## 2026-08-24 — psysuals v3.17 subtree sync and visualizer backport

- **Repository integration**: Updated the `psysuals/` Git subtree to upstream v3.17.0 (`68530bd`).
- **Lissajous**: Restored the stable FFT-driven shape and bounded projection so the knot remains legible on large TV surfaces; shortened its history trail.
- **Tesseract**: Added restrained Cube-like scale breathing and vertical beat bounce, with TV-scaled node sizing.
- **Lattice and trails**: Removed the over-expanding hyperbolic outer-node warp and enforced a minimum black trail decay so faded pixels do not remain grey.

---

## 2026-08-21 — v2.9.3: psysuals v3.15 subtree sync and Android backport

- **Repository integration**: Updated the `psysuals/` Git subtree from upstream `e539626` to `84c332e` (v3.15.0).
- **Visualizer registry**: Added Morphogenesis, Hyperbolic, LiquidLight, Cymatica, Phason, Tesseract, Ferrofluid, and Mandelbox in upstream order; retired Clifford from the active registry after its upstream removal.
- **Android adaptations**: Added bounded GLES 2.0 field/geometry implementations for the eight new effects, expanded Butterflies capacity, and applied the v3.15 bounded hyperbolic warp to Lattice.
- **Port boundary**: Upstream pygame surface feedback, numpy post-processing, quality tiers, and motion-field plumbing remain documented Android-specific differences in `docs/psysuals-port-notes.md`.

---

## 2026-08-21 — v2.9.3: psysuals subtree migration and v3.14 backport

- **Repository integration**: Replaced the `psysuals` Git submodule with a squashed Git subtree imported from upstream commit `e539626` (v3.14.0). The source is now present under `psysuals/` without requiring recursive submodule checkout.
- **Visualizer backports**: Applied the upstream v3.14 small-viewport safeguards to Butterflies, the beat-edge trigger and population caps to Fireworks, the render-diameter cap to Bubbles, and genre-change baseline reset handling to the Android audio engine.
- **Documentation**: Updated the psysuals port notes and architecture references with the subtree maintenance workflow and current upstream version.

---

## 2026-08-17 — v2.9.3: configurable static background images

- **Static image mode**: Added a screensaver mode that lets users choose a persistent image from device storage through the settings menu.
- **Image behavior**: Added configurable Fill/Crop, Fit/Letterbox, Original Size/Center, and explicitly labelled Stretch rendering modes for portrait and landscape images and displays.
- **Background color**: Added a configurable hex color for unused space when an image is fitted or centered, with safe fallback to black for invalid values.
- **Settings**: Copy the selected image into private app storage for reliable offline use, retain the document URI as a fallback, and show useful status when no image is selected or the image cannot be loaded.
- **Developer workflow**: Documented that Android builds and verification are performed by the GitHub builder rather than locally.

---

## 2026-07-29 — v2.8.5: slideshow lifecycle and runtime robustness

- **Slideshow / Glide callbacks**: Deferred target cleanup out of Glide target callbacks, preventing `IllegalStateException` when a refreshed image is removed while a load completes.
- **Slideshow / lifecycle**: Cancelled stale handler work and weather/cache requests on stop; cache fallback and refresh results remain session-scoped.
- **Image handling**: Removed the redundant custom EXIF transform because Glide already applies embedded EXIF orientation during decode; cache metadata no longer performs per-file EXIF scans.
- **Networking and credentials**: Public image downloads retain normal TLS validation, self-hosted trust-all behavior is limited to configured hosts, refresh-token requests are serialized, and temporary credentials are not written to cache-failure logs.
- **Visualizer / runtime**: Mode changes are applied on the GL thread, Plasma validates shader/program creation and preserves resources between mode switches, and small/empty audio or surface inputs are handled defensively.
- **Updates and boot**: APK updates use HTTPS and a temporary download file; boot work is delegated to WorkManager.

---

## 2026-07-24 — v2.8.3: Android image-cache runtime compatibility

- **Image cache / Android runtime**: Replaced `MutableList.removeLast()` in cache eviction with `removeAt(lastIndex)`. Builds made with JDK 21 otherwise bind to `java.util.List.removeLast()`, which is absent on older Android runtimes and caused a `NoSuchMethodError` during background Synology cache writes.
- **Regression checks**: Added a Java source/behavior audit that verifies Android-compatible eviction and retention of newest cache entries. Kotlin syntax validation passes; Android APK build remains delegated to GitHub Actions.

---

## 2026-07-24 — v2.8.2: persistent slideshow diagnostics and psysuals v3.13

- **Slideshow / All transition effects**: Replaced the independent two-view callback chains with one sequence-guarded `ValueAnimator` pipeline for Crossfade, Fade to Black, Slide Left, Slide Right, Zoom In, and Zoom Out. Both image layers now advance from the same bounded animation fraction and settle through one completion path.
- **Slideshow / Crash containment**: Added `Throwable` guards around transition creation, every animation frame and completion, Ken Burns interaction, manual navigation, image-target cleanup, Glide callbacks, source initialization/loading/refresh, cache access, and fallback recovery. Production builds recover to a visible image without exposing diagnostics.
- **Dev diagnostics**: Added a dedicated full-screen, final-layer error overlay to the dev flavor. It remains visible for the slideshow session, is repeatedly raised above image/clock/weather layers, retains additional failures, and has an independent status-text fallback.
- **Dev diagnostics / Image failures**: Error reports now include the configured and resolved transition, image-source provider, attempted and displayed image names, redacted image URL, orientation, HTTP header names, session/sequence/index/view state, thread, cause and suppressed-cause chains, Glide root causes, and a bounded stack trace.
- **Image pipeline**: Added per-provider 60-second timeout diagnostics, source attribution across refreshes and fallback cache entries, guarded background cache writes, and whole-pipeline catches while preserving coroutine cancellation.
- **Visualizer / psysuals v3.13**: Updated the `psysuals` submodule to upstream `v3.13.0` (`8bb5ce3`), then backported every Android-applicable runtime and rendering change. Desktop-only pygame/ModernGL, monitor/process, librosa, settings-file, benchmark, and Python test-runner changes do not have Android counterparts.
- **Visualizer / Effects**: Backported viewport-scaled motion for Cube, Tunnel, and Corridor; viewport-preserving FlowField allocation; adaptive reusable SlimeMold diffusion; tiny-display-safe Mycelium ranges; six-pass high-contrast Clifford rendering; viewport-filling Persistence geometry; and Synapse's living 28–90-node topology with safe rewiring.
- **Visualizer / Runtime hardening**: Isolated random state in changed simulation modes, made audio capture shutdown idempotent and release-safe, reset stale GL handles and bloom state after EGL context recreation, clamped zero-sized surfaces, and made renderer mode selection and surface recreation defensive.
- **Regression checks**: Plain Kotlin/JVM source compilation and a 240-frame audio-spike stress run passed for all changed visualizer modes at 100×80, 320×240, 1280×720, and 1920×1080. A Java source audit exercised all six transition equations and verified the persistent dev-overlay/error-detail contract. The Android APK build remains delegated to GitHub Actions.

---

## 2026-07-24 — v2.8.1: slideshow transition production hardening

- **Slideshow / Glide ownership**: Kept one completed Glide target owned by each image slot until reuse or shutdown, ensuring resources are explicitly released and preventing stale callbacks from clearing or overwriting newer images.
- **Slideshow / Refresh safety**: Re-resolved pending images against refreshed source lists before changing the active slot, preventing list reshuffles or removals from stalling the slideshow or corrupting navigation state.
- **Slideshow / Transition lifecycle**: Centralized image-target and Ken Burns animator cleanup across reset, stop, slot reuse, cancellation, and failure paths.
- **Slideshow / Manual navigation**: Settled an in-progress transition to a valid visible frame before processing left/right skips, eliminating black gaps and partially reused outgoing layers.
- **Slideshow / Effect recovery**: Hardened all crossfade, fade-to-black, slide-left/right, and zoom-in/out callbacks; fade-to-black now immediately restores the incoming image if its midpoint stage fails.
- **Slideshow / Scheduling**: Normalized unknown effects to crossfade, captured one duration per transition, bounded invalid timing preferences, and repaired invalid image indices before list access.
- **Slideshow / Overlays**: Restored clock, weather, and status-overlay z-order after image layers are brought forward.
- **Dev diagnostics**: Dev builds now keep transition failures visible onscreen with the effect, exception, and a bounded stack trace while retaining the full trace in logcat; production builds continue with silent fallback recovery.
- **Lifecycle / Coroutines**: Preserved coroutine cancellation during initial source loading and periodic refresh so slideshow shutdown does not retain canceled work.

---

## 2026-07-22 — v2.8.0: slideshow display and transition safeguards

- **Slideshow / Image fitting**: Changed photo layers from `centerCrop` to `fitCenter` so photos are shown fully instead of being aggressively cropped at the edges.
- **Slideshow / Portrait photos**: Suppressed Ken Burns and zoom-style transitions for portrait images, preserving their orientation and complete framing.
- **Slideshow / Transition effects**: Added sequence guards for all crossfade, fade-to-black, slide, and zoom animation callbacks so stale or canceled animations cannot clear or modify a reused image slot.
- **Slideshow / Transition fallback**: A failed transition is retried as a crossfade; if that also fails, the new image is shown immediately so the screensaver remains running.
- **Slideshow / Fade to Black**: Prevented canceled first-stage fades from incorrectly starting the second stage.
- **Screensaver modes**: Added a Blank (Black) mode to the main settings picker.
- **Blank mode / Remote controls**: Kept volume, directional, and media controls available to Android TV while the blank screensaver is active.

---

## 2026-06-29 — v2.7.0: slideshow transition pipeline hardening

- **ScreensaverEngine / Slideshow transitions**: Reworked slideshow image-slot ownership and transition lifecycle to prevent black screens, wrong-view callbacks, and effect instability after several images.
- **ScreensaverEngine / Glide lifecycle**: Each slideshow `ImageView` slot now owns a tracked Glide `CustomTarget`; targets are explicitly cleared before a slot is reused, preventing stale async completions from mutating the wrong view.
- **ScreensaverEngine / Transition sequencing**: Added transition-sequence guards so late `onResourceReady()` / `onLoadFailed()` callbacks from older requests are ignored instead of corrupting the current transition.
- **ScreensaverEngine / Slideshow session safety**: Added a slideshow-session token around initial source loading, cache fallback startup, and periodic image refresh so async work from an old slideshow run cannot repopulate state after stop/restart or mode changes.
- **ScreensaverEngine / Scheduling**: Replaced the old free-running slideshow timer with scheduling that starts only after an image has actually been displayed; configured image dwell time is now honored consistently, with transition duration added on top.
- **ScreensaverEngine / Random transition semantics**: Clarified and fixed "Random" transition handling so only the effect choice is randomized; timing still comes from the configured image duration and transition speed.
- **ScreensaverEngine / Navigation**: Left/right slideshow skip now navigates relative to the currently displayed image rather than a potentially stale pending index.
- **ScreensaverEngine / Transition cleanup**: Transition start/end handling now cancels stale animators, resets per-view transform state, preserves the outgoing slide's visible state until the effect completes, and performs idempotent cleanup on both animation end and cancellation.
- **ScreensaverEngine / Fade to Black**: Hardened the two-stage fade-to-black path so cancellation cannot leave the slideshow stuck on a black frame.
- **ScreensaverEngine / Slide effects**: Slide-left/slide-right now use the actual rendered root width instead of raw display metrics, avoiding partial offscreen travel and edge black bars on devices where the root view width differs from the physical display width.
- **ScreensaverEngine / Ken Burns interaction**: Ken Burns now starts only after the incoming transition finishes and is suppressed for canceled incoming animations, eliminating property conflicts with slide/zoom transitions.

---

## 2026-06-29 — v2.6.5: backport psysuals v3.11.0 runtime fixes

- **Visualizer**: Updated `psysuals` submodule pointer to `bfa0553` (`v3.11.0` plus merged upstream fixes).
- **Visualizer**: Cleared the GL frame buffer across mode switches so newly selected effects start from a clean black frame instead of briefly inheriting the previous mode's contents.
- **AudioEngine**: Warm-started FFT smoothing and band averages, skipped the first computed beat frame, and reset detection state on stop to eliminate startup phantom beats and unstable first-frame energy spikes.
- **SlimeMold**: Rebuilt the simulation grid when either render dimension changes, fixing stale state after viewport/aspect-ratio changes.
- **Visualizer**: Backported additional upstream Android-relevant fixes still missing after the submodule bump: `TriFlux` and `Bubbles` now react correctly to viewport changes, `Bars` clamps narrow-width rendering edge cases, `AudioEngine` applies genre hints across the full FFT, and `Lattice` has been advanced toward the current upstream tuning/scaling behavior.
- **Visualizer**: Continued the sync pass with more upstream hardening: `Aurora` now rebuilds on full viewport changes and guards harmonic normalization, `Magnetar` rebuilds particles on resize and reuses the upstream dipole `r3` term, and `Butterflies` uses per-pair wing-sync range scaling.
- **Visualizer**: Continued the effect parity pass again: `Mycelium` now uses the larger upstream growth budgets and clears stale resize state, while `Clifford` now uses a heavier multi-pass accumulation/framing path closer to the later upstream implementation.
- **Visualizer**: Continued parity cleanup in additional `v3.9+` modes; `Mobius` now matches the upstream treble-driven rotation contribution and drops stale dead state from the older Android port.
- **Visualizer**: Continued resize-safety sync for older ports; `FlowField` now reseeds particles on viewport changes and `Synapse` rebuilds its node graph when the render size changes, matching later upstream behavior more closely.
- **Visualizer**: Continued late `v3.11.0` effect cleanup; `Chromatic` now removes rings based on the updated radius after per-frame growth, matching the upstream stale-radius fix.
- **Visualizer**: Continued small state-handling parity fixes; `Heartbeat` now culls rings after applying per-frame growth, and the Android `SlimeMold` port is aligned with the later upstream resize-safe lineage.
- **Documentation/Code Annotations**: Updated stale mode annotations so `Branches` and `FlowField` no longer advertise outdated upstream lineage or particle counts.
- **Documentation/Code Annotations**: Updated the remaining stale lineage notes for `Persistence`, `Fireworks`, and the `Clifford`/`Persistence` port notes so the repository documents the current Android port state accurately.

---

## 2026-06-22 — v2.6.4: harden secure storage against Keystore initialization crashes

- **Security**: Hardened `SecurePreferences` by catching `Throwable` (rather than just `Exception`) during Android Keystore creation. This guarantees that devices with broken or missing Keystore implementations (such as various Android TV units) safely fall back to default plaintext storage instead of crashing the configuration UI on startup.

---

## 2026-06-22 — v2.6.3: fix crash on launch in config UI

- **Visualizer**: Refactored `PersistenceMode` to move `Model` definition to file-private class and replaced `minOf` standard library function with a standard loop to eliminate JVM classloader and VM verification errors that crashed the app at startup.

---

## 2026-06-22 — v2.6.2: backport 3D Persistence and Fireworks visualizer updates

- **Visualizer**: Updated `psysuals` submodule pointer to the latest commit `b204f67`.
- **Visualizer**: Backported the 3D Persistence effect in `PersistenceMode.kt`, replacing 2D polygons with 3D Platonic solids wireframes (Tetrahedron, Octahedron, Cube, Icosahedron, Dodecahedron) normalized to the unit sphere and rendered with perspective projection and depth-fading.
- **Visualizer**: Renamed Vortex visualizer to Fireworks (`FireworksMode.kt`) and removed its unused swirl feedback parameters to align with upstream changes in the `psysuals` submodule.
- **Documentation**: Updated `docs/architecture.md`, `docs/visualizer-modes.md`, and `docs/psysuals-port-notes.md` to reflect the name changes and new 3D Persistence mechanics.
- **CI/CD**: Swapped the order of dev release deletion and tag pushing in `build.yml` to prevent tag-locking build failures.

---

## 2026-06-22 — v2.6.0: import latest psysuals visualizer updates & butterflies mode refactor

- **Visualizer**: Imported `psysuals` submodule updates (bumped to `v3.10.0`).
- **Visualizer**: Backported the reverted stable version of the Butterflies effect, restoring classic chase/orbit motion behavior and removing size variations and swarm forces for smoother, glitch-free flight patterns.
- **Visualizer**: Verified and aligned other modes (Yantra, Mycelium, Persistence, TriFlux, and Plasma) with their latest corresponding Python versions.
- **AI Instructions**: Documented local Java build constraints in `AGENTS.md`.

---

## 2026-06-22 — v2.5.27: security improvements, concurrency fixes & performance tuning


- **Security**: Migrated sensitive keys and configuration values (tokens, client secrets, passwords, weather API keys) to `EncryptedSharedPreferences` using a transparent, thread-safe `SecurePreferences` wrapper and automatic migration.
- **Security**: Set `android:allowBackup="false"` in the manifest to prevent unauthorized credential recovery from device backups.
- **ImageCache**: Synchronized the download and manifest modification sequence in `saveImages()` using a global `Mutex` to prevent concurrent read-modify-write corruption.
- **ScreensaverService**: Re-initialize the engine's `CoroutineScope` inside `onAttachedToWindow` and cancel/nullify it in `onDetachedFromWindow` to prevent silent thread-cancellation crashes upon screensaver restarts.
- **DropboxSource**: Throttled concurrent temporary link fetch requests using a `Semaphore` (maximum 10 concurrent requests) to avoid connection pool/socket exhaustion.
- **REST/WebDAV Sources**: Implemented pagination caps (maximum 2,000 items) in `ImmichSource`, `GoogleDriveSource`, and `OneDriveSource` to protect against `OutOfMemoryError` on low-end TV devices.
- **ImagePrefetchWorker**: Parallelized background source pre-fetching using coroutine `async` and `awaitAll` to prevent sequential blocking network bottlenecks.
- **Settings UX**: Added configuration status summaries for Nextcloud and Synology NAS sources on settings screen resume.
- **Visualizer**: Optimized `CubeMode` rendering loops to be completely allocation-free (eliminating `FloatArray` and `Pair` allocations per frame) to reduce GC pressure.
- **TODO.md**: Marked all remaining bugs and code review items as resolved.

---

## 2026-06-21 — v2.5.26: visualizer GC optimizations & shader leak fixes

- **GLDraw**: optimized `polygon()` centroid calculation to be completely allocation-free, eliminating Kotlin list and iterator overhead.
- **GLDraw**: introduced a non-allocating companion helper `GLDraw.hsl(h,s,l,a,out)` and optimized the default `hsl()` color helper to bypass `Triple` object allocation, drastically reducing heap churn.
- **GLDraw**: resolved OpenGL ES shader handle leaks by detaching and deleting compile shaders (`vert` and `frag`) after program linking, and added compilation/link status logging verification on failure.
- **TODO.md**: marked shader leaks as RESOLVED and GC pressure as PARTIALLY RESOLVED.

---

## 2026-06-21 — v2.5.24: weather cache, audio permission & particle rendering optimizations

- **WeatherFetcher**: resolved stale cache collision bug by validating that the requested weather city matches the cached city name case-insensitively before serving cached responses.
- **SettingsActivity**: resolved audio recording permission missing prompt bug by verifying RECORD_AUDIO permission and requesting it on Settings screen resume if screensaver mode is active and set to Visualizer.
- **ScreensaverEngine**: resolved volume keys screensaver dismissal bug by explicitly ignoring volume control buttons (up/down/mute) inside `handleKeyEvent()` and passing them to the system.
- **GLDraw & Attractor Modes**: implemented a high-performance, trigonometry-free `particle()` quad rendering batch method, replacing expensive 4-segment circles. Capped FlowFieldMode's `N_MAX` to `40000` to prevent GL vertex buffer overflows and high CPU rendering latency on 4K TVs.
- **TODO.md**: resolved all 4 code review bugs.

---

## 2026-06-21 — v2.5.22: WorkManager prefetching & lifecycle bug fixes

- **PrefetchScheduler & ImagePrefetchWorker**: implemented background prefetching using Android WorkManager. Periodically triggers every 12 hours over Wi-Fi network connections, querying all configured remote image sources and storing them in `ImageCache` to keep the offline cache warm.
- **ScreensaverService**: implemented `onDreamingStarted` and `onDreamingStopped` handling to resume and pause the visualizer engine respectively, resolving power/resource leaks when TV is turned off or sleeping.
- **ScreensaverEngine**: parallelized remote image source checking inside `loadImages` and `scheduleImageRefresh` using Coroutines `async` and `awaitAll` to fix sequential loading startup bottleneck.
- **AudioEngine**: resolved cached data leaks on screensaver stop/restart by clearing buffers and resetting state inside `stop()`.
- **screensaver_preferences**: aligned default transition speed preference and fallback values to `2000` (2 seconds) to match allowed entries in `arrays.xml`.
- **TODO-IMPROVEMENTS.md**: removed file as features have been fully implemented.

---

## 2026-06-21 — v2.5.20: codebase bug fixes & security improvements

- **AndroSaverGlideModule**: resolved global SSL/TLS certificate validation bypass security vulnerability by introducing a dynamic OkHttp Call.Factory that enforces standard SSL validation for cloud endpoints and only trusts self-signed certs for configured self-hosted domains.
- **DropboxSource**: resolved thread blocking issue by executing `getImageUrls()` inside `withContext(Dispatchers.IO)`.
- **ImageCache**: resolved SSL handshake failures for self-signed NAS hosts by using the shared `HttpClients.trustAll` client.
- **SettingsActivity**: resolved indefinite update UI freeze on failure by catching exceptions, displaying Toast feedback, and resetting state.
- **TODO.md**: resolved the 4 newly identified code review findings.

---

## 2026-06-21 — v2.5.17: codebase bug fixes & deep code review optimizations

- **ExifRotationTransformation**: resolved Glide custom transformation bitmap double-recycling crashes.
- **ScreensaverService**: fixed global Glide pausing issue by removing global onStop calls and clearing targeted image view loads instead.
- **UpdateInstaller**: added response success verification during update download.
- **SettingsActivity**: moved update installation coroutine to a lifecycle-independent scope with application context to avoid cancellation.
- **ImageSource**: stopped exception swallowing in Nextcloud, Synology, and Immich sources to allow proper connection test failures.
- **AudioEngine**: fixed concurrency race conditions by synchronizing audio data operations.
- **AudioEngine**: resolved desynchronization of waveform and FFT packets by nullifying buffers on consumption.
- **ImageCache**: implemented streaming downloads to prevent OutOfMemoryError crashes.
- **ImageCache**: synchronized manifest read/write operations to prevent file corruption.
- **UpdateInstaller**: replaced deprecated ACTION_INSTALL_PACKAGE intent with modern ACTION_VIEW.
- **WeatherFetcher**: fixed context memory leak by referencing applicationContext instead of activity context.

---

## 2026-06-20 — v2.5.13: visualizer effects optimization & updates

- **Mycelium**: ported upstream updates adding core satellite rings, spores with orbit/pull forces, and bioluminescent glow segments.
- **Persistence**: ported upstream updates converting the moiré effect to a 3D perspective-projected multi-polygon renderer.
- **TriFlux**: tuned rotation velocity limits and audio-reactive multipliers to prevent excessive nervousness.
- **Submodule psysuals**: updated pointer to commit c145b81 (latest upstream updates).

---

## 2026-06-19 — v2.5.3: compilation fixes & upstream updates

- **Mycelium**: fixed compile type-mismatch error on GitHub actions.
- **Butterflies**: resolved private visibility errors on pair parameters.
- **Yantra**: staggered initial ring rotations to prevent thick overlapping line alignment at screensaver start.
- **Upstream psysuals**: ported Yantra stagger rotation updates to python implementation.

---

## 2026-06-19 — v2.5.2: psysuals v3.9.0 backport

- **Submodule psysuals**: updated to latest commit (v3.9.0, commit 77d9699).
- **Removed Modes**: Droste, OilSlick, and Coral modes have been removed from the active registry to match upstream.
- **Mycelium**: updated to support multiple colonies (cores) with a swirling growth pattern.
- **Clifford**: added strange attractor presets, dynamic framing, recovery, and 3 steps per frame.
- **Mobius**: removed longitude wire lines for a cleaner ribbon presentation.
- **Chromatic**: replaced concentric circles with wavy raindrop ripples and RGB outlines.
- **Synapse**: precalculated outgoing edges and capped signal propagation fan-outs to stabilize active signal count.
- **FlowField**: removed edge recycling, particles wrap naturally.
- **Vortex**: trail decay updated to fadeBlack(20/255) to match the _FADE_ALPHA trail fade.
- **Magnetar**: trail decay updated to fadeBlack(24/255) to match the _FADE_ALPHA trail fade.

---

## 2026-06-15 — v2.5.1: compiler warning fixes

## 2026-06-15 — fix: suppress Kotlin compiler warnings

- **UpdateInstaller**: `@Suppress("DEPRECATION")` on `ACTION_INSTALL_PACKAGE` intent (no API replacement available for Android 5+ target range).
- **BranchesMode**, **CorridorMode**, **LissajousMode**: removed unused local variables (`lw`, `lw`, `glowLwMul`).
- **ButterfliesMode**: marked unused `beat` parameter with `@Suppress("UNUSED_PARAMETER")`.
- **CoralMode**: replaced unused `depth` destructuring slot with `_`.
- **SynapseMode**: replaced `edges.withIndex()` with plain `for (e in edges)` (index was unused).

---

## 2026-06-15 — v2.5.0: psysuals v3.8.0 backport — 12 new visualizer effects

### Added (psysuals v3.8.0 backport)
- **Mycelium** — spreading fungal hyphal network; tips branch and decay as they grow.
- **Magnetar** — 4 000 particles riding an analytical rotating magnetic dipole field.
- **SlimeMold** — Physarum-style 2 500-agent trail simulation with diffusion.
- **Droste** — spiralling geometric shapes with long-persistence Escher-zoom illusion.
- **Clifford** — strange attractor (8 000 walkers, morphing a/b/c/d parameters).
- **Mobius** — 3-D wireframe Möbius strip with perspective projection.
- **Chromatic** — expanding rings with R/G/B channel split (chromatic aberration).
- **Persistence** — rotating nested polygons with long moiré trail.
- **OilSlick** — full-screen sine-wave interference mapped to prismatic hue.
- **Synapse** — 55-node neural-network graph with cascading signal pulses.
- **Coral** — bioluminescent fractal coral growing from the bottom edge.
- **Heartbeat** — expanding polygon rings with beat-driven morphing.

### Fixed
- **Visualizer navigation**: new effects added in a later version are now automatically included in left/right cycling even if `VIZ_ENABLED_MODES` was saved before the new effects existed. The stored set is migrated on first screensaver start after an update.
- **MobiusMode**: removed invalid named arguments from `floatArrayOf()` call (Kotlin does not support named args on vararg functions).
- **YantraMode**: stagger initial ring rotation offsets so rings don't all start at 0° — fixes thick overlapping lines at screensaver start.

### Notes (Android adaptation deltas vs. upstream psysuals)
- Clifford: N=8 000 (upstream 40 000) — performance.
- Magnetar: N=4 000 (upstream 6 000) — performance.
- SlimeMold: N=2 500 (upstream 10 000), RES_DIV=8 grid — performance.
- OilSlick: rendered as 120×68 rect grid (upstream RES_DIV=4 surfarray).
- Droste: rotozoom FBO feedback not ported; replaced with fadeBlack(4f/255f).

---

## 2026-06-15 — v2.4.0: psysuals v3.7.0 backport + Synology slideshow crash fix

### Fixed
- **Slideshow / Synology**: HTTPS + self-signed TLS rejection (Glide now uses `trustAll` OkHttp client via `AndroSaverGlideModule`).
- **Slideshow / Synology**: Runaway retry chain when all images fail (`retryRunnable` tracked and cancelled, preventing exponential `handler.postDelayed` pile-up → OOM).

### Changed (psysuals v3.7.0 backport)
- **Branches** — Jitter coefficients halved (`mid 0.80→0.45`, `mid 0.40→0.22`, `high 0.35→0.18`); spread coefficients halved (`mid 0.55→0.28`, `high 0.20→0.10`); ratio coeff halved (`high 0.12→0.06`); extra arm high-freq coeff reduced (`1.8→0.8`). Calmer, less frantic motion.
- **Butterflies** — Dual-scale pair system: big (70% of original) and small (35% of original) pairs; initial orbit radius halved (`240→120`); bidirectional wing sync; per-pair sync range. BUG-023 fix: orbit/chase targets were swapped (non-functional).
- **FlowField** — Edge recycling replaces random 0.3% recycling: particles within 8% screen margin relocated to central 60% cloud, preventing edge accumulation. N_MAX raised `50000→100000`.
- **Lattice** — Dynamic grid density: 14×9 (default), 18×12 (≥1600px wide), 22×14 (≥2560px wide). Center-out frequency mapping: center columns → bass, edge columns → treble.
- **Lissajous** — Calmer motion: halved mid/treble shape distortion coefficients; rotation damping tightened (`0.97→0.94`).
- **Tunnel** — Fewer triangles (cap `50→30`), lower base speed (`0.03→0.022`), lower mid spawn rate (`3.0→1.5`).
- **Aurora** — Removed dead code: `savedTopPts`/`savedHues` fields and `System.arraycopy` call (edge lines were already not drawn since v3.5.x port).

---

## 2026-06-15 — fix: normalize mid/treble signals to deviation-above-baseline

- **AudioEngine**: `audio.mid` and `audio.treble` now output deviation above their rolling
  average (0 at steady-state music, positive only on louder-than-average moments), matching
  the normalization already used by `audio.beat`. Previously they output the raw EMA ratio
  (~1.0 constantly during music), which caused all effects to run 3–5× too fast.
- Updated `docs/visualizer-modes.md` and `docs/psysuals-port-notes.md` signal semantics.

---

## 2026-06-15 — dev/master sync

- Merge master → dev to pull in `docs/visualizer-music-reactivity.md` created on master

---

## 2026-06-15 — v2.3.0 (psysuals v3.4.0–v3.5.2 full port to Android)

### Added
- **AudioData** — Two new normalized audio signal fields: `mid` (bins 20–99, normalized by EMA) and `treble` (bins 100–255, normalized by EMA), computed in `AudioEngine`.

### Changed (all 18 visualizer effects ported to psysuals v3.4.0 multi-band audio)
Each effect now reacts distinctively to bass (`beat`), mids (`audio.mid`), and treble (`audio.treble`) instead of raw FFT slices. Key per-effect highlights:

- **Aurora** — Ribbon width/brightness driven by mid; speed/ripple by treble. Edge lines removed (v3.5.x).
- **Bars (Spectrum)** — Hue drift adds mid term; waveform amplitude expands dynamically with treble.
- **Branches** — Spread/ratio, jitter, arm count, and time warp all driven by distinct mid/treble signals.
- **Bubbles** — Spawn count, velocity, radius pulse driven by mid and treble independently.
- **Butterflies** — Wing flap speed, flight speed, orbit ang speed, and sparkle count/radius all driven by mid/treble. `update()` signature extended to accept mid/high.
- **Corridor** — Path wobble amplitude (mid), spark brightness/radius (treble), frame glow, spawn count.
- **Cube** — Rotation inertia, vertex jitter, orb radius, satellite rotation driven by mid/treble.
- **FlowField** — Particle count raised to baseline 25000 (max 100000); treble adds radial burst; mid controls speed and 0.3% particle recycling.
- **Lattice** — Leftmost column restored; scaled energies driven by mid; shock brightness by treble.
- **Lissajous** — Knot frequency ratios, phase drift, rotation inertia, glow multiplier, and ring trigger driven by mid/treble.
- **Nova** — Layer rotation driven by mid; triangle jitter and ring expansion by treble.
- **Plasma** — Time speed distributed across bass/mid/treble (was single beat term).
- **Spiral** — Path wobble, arm twist, helix radius, dot sizes, and flare trigger driven by mid/treble.
- **TriFlux** — Sweep speed driven by mid; active tile scale target, rotation reinforce, and filled brightness driven by mid/treble.
- **Tunnel** — Path wobble amplitude (treble), dt, spawn, triangle rvel, ring brightness, star size/brightness all driven by mid/treble.
- **Vortex** — Hue drift adds treble; explode ember count/speed scale with treble; ember brightness adds treble. Beat threshold raised to 0.7.
- **Waterfall** — Hue drift adds mid; row boost adds mid-weighted glow for recent rows.
- **Yantra** — Physics spring/damping constants updated; ring rotation driven by mid; vertex radius jitter by treble; spoke wobble, spoke radial jitter, central pulse, inner circle all driven by mid/treble.

### Changed
- **psysuals submodule** — Updated from v3.3.0 (`b482e9a`) to v3.5.2 (`d55d0dc`). Key upstream changes:
  - **v3.4.0** — Creative multi-band audio reactivity: all 18 effects upgraded to use normalized audio engine bands.
  - **v3.5.0/3.5.1** — Bug fixes: vortex ember life off-by-one (BUG-016), FlowField particle optimizations, Aurora edge lines removed.
  - **v3.5.2** — Bug fixes: auto-gain spike on silence (BUG-017), crossfade off-by-one (BUG-018), settings atomic writes (BUG-019), audio callback exception handling (BUG-020), GL blend mode corrections (BUG-021), benchmark tick reset (BUG-022).

---

## 2026-06-03 (psysuals v3.2.0 release + post-release sync)

### Added
- **Aurora** — Five horizontally undulating Northern Lights curtains made of multi-harmonic sinusoidal ribbons. Simplified rendering (removed edge-tapering) to match latest psysuals reference.
- **Lattice** — A 14x9 crystal grid of glowing nodes. Implemented dynamic frequency peak normalization with noise gate for balanced column activity, and added base faint lines/nodes for persistent structure. Ported latest psysuals layout (leftmost column off-screen).

### Changed
- **Butterflies** — Significantly reduced join and spawn delays for snappier pair entry and interaction.
- **FlowField** — Increased particle count baseline to 12000 (max 50000) for richer density on high-resolution screens.
- **Cube** — Backported AndroSaver's calibrated idle rotation constants (`0.00025`, `0.00035`, `0.00018`) to the psysuals reference to prevent erratic spinning on large displays.
- **psysuals submodule** — Updated to latest commit (`71661d2`) including all v3.2.0+ improvements.
- **Instructions** — Synchronised `GEMINI.md`, `CODEX.md`, and `ANTIGRAVITY.md` instruction files matching `CLAUDE.md`.

---

## 2026-06-03 (psysuals v3.2.0 release)

### Added
- **Aurora** — Five horizontally undulating Northern Lights curtains made of multi-harmonic sinusoidal ribbons. Port of psysuals v3.2.0.
- **Lattice** — A 14x9 crystal grid of glowing nodes (reacting to frequency bins) with expanding concentric shockwaves and grid-pulsing on beat. Port of psysuals v3.2.0.

### Changed
- **Corridor** — Z_NEAR updated to `0.06f` (from `0.28f`) to match psysuals.
- **Tunnel** — Z_NEAR updated to `0.06f` (from `0.18f`), spawning/depth math updated, active triangles capped at 50 to improve performance.
- **Bubbles** — Added global bass flash for bubble size inflation and mega-bubble spawns on strong bass hits.
- **Butterflies** — Rewrote mutual chase and wander-break logic, adjusted scale constants to `5.04f`/`4.79f`, and commented out antennas drawing for better FPS.
- **Cube** — Updated scale physics (removed bass multiplier term).
- **FlowField** — Changed LAYERS to 2, updated speed and boost decay, and dynamically scaled particle counts based on screen area.
- **Lissajous** — Implemented clamped beat response for stability, reduced beat coefficients, and treble-energy-driven glow brightness.
- **Vortex** — Reduced auto-launch interval, updated beat thresholds, thinned rocket trails, and smaller/shorter-lived embers.
- **Instructions** — Created synchronised `GEMINI.md`, `CODEX.md`, and `ANTIGRAVITY.md` instruction files matching `CLAUDE.md`, configured git exclusion list in `.gitattributes`.

---

## v2.2.0 — 2026-04-12

### Added
- **AuroraMode** — 5 sinusoidal ribbon curtains (Northern Lights); bass amplitude, treble shimmer, mid height, beat bloom; additive-blend glow + core + edge lineStrip
- **LatticeMode** — 14×9 FFT-mapped crystal grid; double-stroke beams; shockwave ring + node flare on beat; bass scale breath

### Changed
- **ButterfliesMode** — periodic wander breaks (breakCd/breakTimer): paired butterflies roam freely for 200–500 frames then resume orbit; orbit radius expands +80 px on each break (cap 200 px)
- **Bloom post-processing** — `GLDraw` composites a 2-pass half-resolution Gaussian blur additively onto every frame; `bloomEnabled`, `bloomStrength`, `bloomThreshold` controls
- **Genre auto-switching** — when mode is `auto` and genre is `auto`, detects genre every 30 s and switches visualizer family (electronic→FlowField/Vortex/Plasma/Tunnel, rock→Branches/TriFlux/Nova, classical→Yantra/Lissajous/Spiral)
- **psysuals submodule** updated e2ef78d → c0f3c33 (v2.12.0)
- Mode count: 16 → 18 (Aurora and Lattice inserted after Vortex)

---

## 2026-04-12 (Aurora, Lattice, Butterflies wander breaks — psysuals v2.12.0 port)

### Added
- **AuroraMode** — Northern Lights curtains: 5 sinusoidal ribbons with 3 harmonics each, undulate across the screen. Bass billows amplitude, treble drives shimmer speed, mid sets ribbon height, beat triggers bloom flash + hue shift. Additive-blend glow polygon + core polygon + bright edge lineStrip per ribbon. Port of psysuals `aurora.py`.
- **LatticeMode** — Crystal grid of 14×9 glowing nodes mapped to FFT frequency bins (bass on left columns, treble on right). Double-stroke beams connect adjacent nodes; beam brightness tracks local spectral energy. Beat fires a shockwave ring that flares nodes near the wavefront white. Bass drives subtle whole-grid scale breath. Port of psysuals `lattice.py`.

### Changed
- **ButterfliesMode** — paired butterflies now take periodic wander breaks: after a random interval (800–1600 frames) both butterflies roam freely for 200–500 frames (no mutual chase). On each break the orbit radius expands by +80 px (capped at 200 px), so pairs gradually spread apart before resuming pursuit. Port of psysuals butterflies wander-break logic (v2.10.0+).
- **psysuals submodule** — updated from v2.8.0 (e2ef78d) to v2.12.0 (c0f3c33).

---

## 2026-04-12 (bloom, frame timing, genre mode switching)

### Added
- **Bloom post-processing** — `GLDraw` now renders each frame to an off-screen FBO, applies a 2-pass separable 9-tap Gaussian blur at half resolution (ping-pong between two half-res FBOs), then composites the blurred result additively onto the screen. Public controls: `bloomEnabled`, `bloomStrength` (0.5 default), `bloomThreshold` (0.35 default). Falls back gracefully if FBO creation fails.
- **Frame time tracking** — `VisualizerRenderer.frameTimeMs` exposes an EMA-smoothed (α=0.1) per-frame render time in milliseconds, updated each `onDrawFrame()`.
- **Genre-driven mode switching** — when visualizer mode is `auto` and audio genre detection is `auto`, the genre detect runnable (fires every 30 s) now calls `vv.setMode()` when the detected genre changes. Genre→mode map: `electronic`→FlowField/Vortex/Plasma/Tunnel, `rock`→Branches/TriFlux/Nova, `classical`→Yantra/Lissajous/Spiral. Respects the user's enabled-modes filter; resets the cycle timer on switch.

### Fixed
- **GC pressure in GLDraw** — replaced per-frame `ByteBuffer.allocateDirect()` in `flushBatch()` (120 short-lived allocations/sec at 60 fps) with pre-allocated `FloatBuffer` fields reused each frame. Also ensures blend-mode switches call `flushBatches()` (not `endFrame()`) so bloom runs exactly once per frame.

---

## 2026-04-12 (audio-reactive improvements)

### Changed
- **FlowField** — added two new audio-driven forces: bass energy pulls all particles gently toward screen centre (gravity), treble energy pushes particles in random directions (scatter). Results in pulsing convergence on kicks and chaotic dispersion on hi-hats.
- **Lissajous** — treble energy now brightens the glow passes (`high * 0.14` added to `l1Bright`), so hi-hat bursts make the knot shimmer whiter. In psysuals the t-step also scales with detected BPM (faster knot at higher tempo).
- **Bubbles** — added `bassFlash` variable that spikes on strong bass hits and inflates all rendered bubble radii for ~10 frames (×0.45 multiplier on flash value). Added mega-bubble spawn logic: on `beat > 0.7`, 1–3 extra-large bubbles (2.2–4× base radius) erupt with higher rise velocity.

---

## 2026-04-12 (psysuals v2.7.0 port)

### Changed
- **TunnelMode** — triangles now spawn only in the far third of the tube (z 0.80–0.98, was 0.65–0.95) and spawn rate is halved (`bass*2 + beat*3`, was `bass*4 + beat*6`, beat threshold raised 0.3→0.5). Live cap reduced from 120 to 50, so the mid-range stays clear between beats.
- **ButterfliesMode** — both butterflies in a pair now chase each other in a mutual pursuit spiral (solo steers toward love, love steers toward solo, each targeting a rotating offset point). Orbit radius tightens from 240 px to 40 px over the pair's lifetime. Both butterflies are 70 % of their former size (solo 5.04, love 4.79). Wing-sync range scales with the new size.
- **VortexMode** — auto-launch interval halved at default gain (40 frames, was 85). Interval now scales linearly with `audio.gain` so higher intensity settings yield fewer background rockets while beat-triggered rockets remain unchanged.
- **AudioData** — added `gain: Float = 1f` field (populated by `VisualizerRenderer` from `beatGain`) so modes can access the current effect-gain multiplier directly.

---

## 2026-04-05 (preview lifecycle fix)

### Fixed
- **Preview drops out after ~3 s** — `finish()` in `onStop()` was too aggressive; the Android TV system briefly triggers `onStop()` on the preview activity (e.g. when the DreamService activates), immediately killing it. Replaced with `onPause()`/`onResume()` that pause and resume only the visualizer audio + GL thread, so the preview stays alive but the visualizer goes silent when the activity is in the background.

---

## 2026-04-05 (remove visualizer overlay)

### Removed
- **Visualizer Overlay** — removed the "Visualizer Overlay" feature from slideshow mode entirely; it was the source of the visualizer-still-running-in-background bug and added complexity without benefit

---

## 2026-04-05 (preview lifecycle)

### Fixed
- **Visualizer running in background** — `PreviewActivity` ("Start Now") now calls `finish()` in `onStop()`, so the visualizer (audio engine + GL thread) is always torn down the moment the preview is no longer visible; previously it kept running when the user pressed Home and returned to Settings

---

## 2026-04-05 (mode switching)

### Fixed
- **Slideshow mode**: `visualizerContainer` is now explicitly hidden and emptied when stopping the visualizer and when starting slideshow mode; previously if there was any lifecycle edge case where both ran in the same session, the visualizer could remain visible on top of photos
- **Bundled images**: `file://` asset URLs (used by the built-in default photos) were incorrectly wrapped in `GlideUrl` (HTTP-only), causing them to fail to load; they are now correctly parsed as `Uri`

---

## 2026-04-05

### Fixed
- **Update checker** — CI was generating `2.0.x` instead of `2.1.x`; `version.json` now uses `VERSION_PATCH_BASE=162` matching `build.gradle`
- **Version row** — tapping the version row now triggers a live update check (shows "Checking…") when no update is already pending, instead of doing nothing
- **CI version formula** — CI now reads `versionPatchBase` and version prefix directly from `build.gradle` so future version bumps in `build.gradle` automatically propagate to `version.json` without a separate CI edit

---

## 2026-04-05 (psysuals v2.4.0)

### Fixed
- **Butterflies** — boundary repulsion rewritten: margin capped at `min(50×scale, W/5, H/5)`; proportional position push + heading steer toward `atan2(ry,rx)` so butterflies escape walls smoothly instead of snapping to cardinal headings

---

## 2026-04-05 — v2.1.0 (psysuals v2.3.0)

### Added
- **FlowField** — 4 000 particles surfing a 3-layer sine/cosine noise field; rainbow trails on slow-fade background; beat phase-jumps all flow lines. Port of psysuals v2.3.0.
- **Vortex** — firework rockets launch from bottom, arc under gravity, explode into 80-120 glowing embers. Beat fires extra rockets. Port of psysuals v2.3.0. (Feedback zoom-rotate wormhole omitted — requires FBO not available in GLDraw; replaced with 40-frame slow fade.)

### Changed
- **Butterflies** — 80% larger (scale 4→7.2 solo, 3.8→6.84 partner); stronger edge-avoidance steering (turn rate 0.10/0.14 → 0.22/0.35 when in boundary zone, immediately resets wander target). Port of psysuals v2.2.0.

### Removed
- **Spaceflight** — removed from psysuals v2.2.0; removed from Android accordingly

---

## 2026-04-05

### Fixed
- **Corridor spark trailing** — sparks now trail ~25 frames (matching psysuals `_SPARK_FADE=10`) via a 25-frame screen-position ring buffer replayed with additive blend, instead of fading with the same 0.11f rate as the corridor frames

---

## 2026-04-03

### Added
- **Spaceflight** — psychedelic hyperspace trip: 340 rainbow warp streaks burst outward from the ship's focal point; beat fires expanding neon rings; planets grow from tiny dots to enormous spheres; ship banks through jinks, climbs and barrel rolls with twin engine blooms. Port of psysuals v2.1.0.
- **Butterflies** — up to 3 pairs of neon butterflies: solo enters first, partner joins and orbits lovingly; wing-flap syncs when close; sparkles on strong beats; pairs drift off-screen and new ones enter continuously. Port of psysuals v2.1.0.

### Changed
- **Yantra** — port psysuals v2.0.3: web lines brighter (base 0.18→0.30), ring energy coefficient 0.25→0.32, spoke base lightness 0.18→0.30 and beat term 0.975→0.50; Branches/Cube/Tunnel already in sync

### Added
- **Lissajous head dots** — restored 3 filled dots at the tip of each arm; pulse with beat; ring halo on strong kicks
- **Auto-detect music genre** — new "Auto-detect" option in Music Genre setting; analyzes the FFT spectrum every 30 seconds (after ~20 s of audio) and automatically applies the best genre hint (Electronic / Rock / Classical / Any)

### Fixed
- **Update checker version** — CI was generating `1.4.x` instead of `2.0.x`; now matches `build.gradle` formula (base 144)

### Changed
- **Visual Effect Cycle** — renamed from "Visual Effect"; list now shows Off / On / Random instead of individual effect names (effect selection moved to Active Effects)

---

## 2026-04-02

### Changed
- **Target SDK** — bumped `compileSdk` and `targetSdk` from 34 → 35 (Android 15); `minSdk` remains 21
- **Release cycle** — documented release steps in `CLAUDE.md`

---

## 2026-04-01 (cont 18)

### Fixed
- **Weather widget** — moved from top-left to top-right corner; text right-aligned
- **Weather settings warning** — Show Weather summary now shows ⚠ when enabled but city or API key is missing; updates live as you type; shows "Showing weather for {city}" when fully configured
- **Weather API key input** — Return key now confirms like the city field (was inserting newlines)

---

## 2026-04-01 (cont 17)

### Added
- **Default images** — `app/src/main/assets/default_images/` directory; images placed there are bundled in the APK and shown automatically in slideshow mode when no source is configured; ignored as soon as any source is enabled
- **Weather city Return key** — pressing Return/Done on the city text field now confirms the input instead of inserting a newline

### Fixed / Documentation
- **Music Genre Hint** — README now documents the exact FFT bin ranges and weight multipliers for each genre setting

---

## v2.0.1 — 2026-04-01

### Added
- **Random visual effect mode** — new option in the Visual Effect picker; picks a random enabled effect at startup and on each auto-cycle interval
- **Active Effects multi-select** — uncheck effects to exclude them from Auto/Random cycling and remote ← → navigation; defaults to all active
- **Autostart hint** — info line at top of Settings with exact path to activate AndroSaver on Android TV and Fire TV

---

## 2026-04-01 (cont 16)

### Added
- **Random visual effect mode** — new option in the Visual Effect picker; picks a random enabled effect at startup and on each auto-cycle interval (vs Auto which cycles in order)
- **Active Effects multi-select** — new setting under Visual Effect; uncheck effects to exclude them from Auto and Random cycling (and from ← → remote navigation); unchecked effects can still be selected directly by name; defaults to all active
- **Autostart hint** — non-interactive info line at top of Settings explains the path to activate AndroSaver as the system screensaver (Android TV and Fire TV paths)

---

## v2.0.0 — 2026-04-01

### Three new visualizer effects

This is the big one. Three spectacular new effects join the lineup — the most ambitious visual update since the app launched.

**TriFlux** — A wall of triangles covers the entire screen, every edge pulsing with a rolling rainbow. On beats, tiles hurl themselves to the foreground, bounce off screen edges, and snap back into the mosaic. Nothing sits still.

**Branches** — A psychedelic fractal lightning tree erupts from screen centre. Nine neon arms split recursively to depth 7 — each segment drawn as a glowing halo and a white-hot core. Mid frequencies twist every branch angle live; beats fire extra arms and flood the screen with colour.

**Corridor** — A first-person ride through an infinite neon rainbow corridor. Twenty-eight luminous frames rush toward you, hues sweeping the full spectrum. Bass drives speed; beats launch glowing spark particles that streak outward from centre.

### Visualizer tune-up
- **YantraMode** — 7th ring added; per-ring graduated rotation speed; tighter ring spacing; higher base brightness
- **CubeMode** — always 2 satellite cubes fixed 180° apart with independent rotation and additive-blend trails; scale capped at 1.25× (bumps on beat, never grows huge); rotation velocity clamped to prevent runaway at heavy bass; satellite trail halved for snappier fade
- **TunnelMode** — triangle spawn rate raised 4× (bass×4 + beat×6); interior star polygon halved for cleaner geometry; tube radius restored to original
- **BranchesMode** — trunk stub halved for denser ball-like centre shape
- **CorridorMode** — sparks always render above frames via additive blend pass; spawn rate raised for Android (bass×5)

### Auto-cycle default
- Auto-cycle interval now defaults to **2 minutes** (pre-selected in settings)

---

## 2026-04-01 (cont 15)

### Changed — psysuals v2.0.3 + v2.0.4
- **BranchesMode** — trunk stub halved `0.03→0.015` for denser ball-like shape at centre
- **CubeMode** — scale capped at 1.25× (spring physics restored from v2.0.3; `max(0.5,scale)` → `coerceIn(0.5,1.25)`) so cube bumps on beat without growing large
- **TunnelMode** — triangle spawn rate increased `bass×1.5+beat×3.0 → bass×4.0+beat×6.0`; interior star polygon halved `sR×0.52 → ×0.24`
- **YantraMode** — 7th ring added (`N_RINGS 6→7`, signs/bands extended); per-ring base rotation speed `0.0004 → 0.010+i×0.003` (2.5× faster, gradient across rings); tighter ring spacing `base_r 0.13+i×0.83 → 0.28+i×0.62`; poff scale `0.70→0.38`
- **psysuals submodule** — updated to v2.0.4

### Changed
- **Auto-cycle interval** — "2 minutes" now labelled "(default)" in the settings list; "Off" entry now shows "(switch with arrow buttons)"

---

## 2026-04-01 (cont 14)

### Changed — psysuals v2.0.2
- **CubeMode** — rotation velocity clamped after damping (`rvx/rvy` → ±0.08, `rvz` → ±0.05 rad/frame) to prevent runaway spinning on heavy beats; satellite trail ring buffer halved 30→15 frames (matches psysuals `_SAT_FADE` 8→16)
- **psysuals submodule** — updated to v2.0.2

---

## 2026-04-01 (cont 13)

### Fixed
- **CubeMode** — base idle rotation constants reverted to v1.4.x values (`0.00025/0.00035/0.00018`); psysuals v2.0.0 values were ~6× higher, causing the inner cube to spin erratically at default intensity on full-screen TV. Audio-reactive multipliers and 0.94 damping kept from v2.0.0. Delta documented in `docs/psysuals-port-notes.md`.

---

## 2026-04-01 (cont 12)

### Changed — psysuals v2.0.1
- **BranchesMode** — psychedelic edition: MAX_DEPTH 6→7; BASE_ARMS 6→9; triple-fork extended to trunk+first-split (was trunk only); neon glow: each segment drawn twice (wide dim halo + bright core); jitter adds third sine term; hue sweep 0.45→0.80 across depth; trunk 0.03× stub (was 0.15×) with cap at 0.27×min(W,H); `spread` π/2.6 (was π/2.8); trail fade 16→10; `hue += 0.012`, faster time; arm hue spread 0.35→0.75; extra arms on beat ×2.2 (was ×1.5)
- **TriFluxMode** — grid extended one tile past all screen edges so no clipped triangles appear at borders (x0=−tw, y0=−th; N_COLS+2 cols, N_ROWS+3 rows)
- **YantraMode** — higher base brightness, smaller intensity steps: ring bright 0.42+e×0.35+beat×0.585 → 0.52+e×0.25+beat×0.50 (rings visible even at silence)
- **psysuals submodule** — updated to v2.0.1

---

## 2026-04-01 (cont 11)

### Fixed
- **TunnelMode** — restore psysuals v2.0.0 (original) parameters: TUBE_R 2.0→2.8; dt formula bass×0.09+beat×0.18; spawn rate bass×1.5+beat×3.0 when beat>0.3 (was 0.6/1.5, rarely spawned at low intensity); triangle size pre-computed at spawn; cap raised to 120. Added interior rotating star polygon at each ring centre (n_star=3+(i%4), complementary hue). Removed v1.4.3-specific spark trail ring buffer.
- **docs/psysuals-port-notes.md** — new standing reference: Android adaptation rules (surfaces→fadeBlack/ring-buffers, blend modes), per-effect deltas, import checklist. Referenced from CLAUDE.md so it is always consulted when porting future psysuals updates.

---

## 2026-04-01 (cont 10)

### Added
- **TriFluxMode** — new effect (psysuals v2.0.0): triangle mosaic wall. All triangles are rainbow-edge wireframes; N_FILLED=5 tiles filled at any time. Bass beats pop interior tiles to the foreground at 4.5–8.5× scale (up to 3 active at once), bouncing off screen edges and spring-returning to grid. Two independent rainbow sweep bands traverse the grid.
- **BranchesMode** — new effect (psysuals v2.0.0): recursive fractal lightning tree. 6 neon arms radiate from screen centre, each branching to depth 6. Mid frequencies jitter branch angles; bass drives trunk length; beat fires extra arms and a brightness burst.

### Changed
- **CubeMode** — port of psysuals v2.0.0: always 2 satellites fixed 180° apart (no variable beat-count); independent satellite rotation (`satRx`, `satRy`); `satScale` capped at 0.55; updated rotation damping (×0.94) and svel physics; spinDir flip removed
- **CorridorMode** — port of psysuals v2.0.0: sparks now drawn after (on top of) corridor frames with additive blend, replacing the unified sorted draw list
- **Mode list** — Plasma moved from slot 3 to slot 10; TriFlux inserted at slot 3; Branches added at slot 11; order now matches psysuals v2.0.0 `MODES` list
- **psysuals submodule** — updated to v2.0.0

---

## 2026-04-01 (cont 9)

### Changed
- **Version bumped to 1.4** — `versionPatchBase` reset to 133 in `build.gradle` and `build.yml`; patch counter restarts from 0

---

## 2026-04-01 (cont 8)

### Changed
- **Mode order** — Lissajous and Tunnel swapped to match psysuals v1.4.3 (Lissajous=4, Tunnel=5)
- **TunnelMode** — port of psysuals v1.4.3: variable dt (bass×0.14 + beat×0.22); bass expands tube radius (+0.6×bass); ring brightness and line weight scale with bass; continuous spark spawning (bass×0.6 + beat×1.5); spark size strongly bass-reactive (1+bass×3+beat×1.5); sparks drawn with additive blending above tunnel rings via 40-frame trail ring buffer; spark cap 60
- **CubeMode satellites** — port of psysuals v1.4.3: satellite trail ring buffer (30 frames) drawn with additive blend; satellites start dim and brighten with energy (lightness 0.38+svel×0.20 → 0.18+svel×0.28)
- **psysuals submodule** — updated to v1.5.0

---

## 2026-04-01 (cont 7)

### Fixed
- **CubeMode satellites** — port of psysuals v1.4.2: replaced per-vertex perspective projection (`projectOffset`) with centre-based uniform 2D scale (`projectSat`); satellites no longer appear skewed/distorted; orbit centre clamped so satellites never leave the screen

---

## 2026-04-01 (cont 6)

### Fixed
- **CorridorMode** — port of psysuals v1.4.1 fixes: sparks now bounded to ±85% of corridor half-extents (no longer escape tunnel walls); per-spark `pt` dropped, path uses `time` so sparks align with frames at same depth; frames and sparks merged into a single back-to-front draw list so near frames can no longer overwrite nearer sparks

---

## 2026-04-01 (cont 5)

### Fixed
- **CorridorMode sparks** — bass coefficient raised 1.2→5 and beat threshold removed; sparks now spawn visibly from bass alone at all intensity levels (old formula gave 0 sparks at typical bass values below 0.84)

---

## 2026-04-01 (cont 4)

### Added
- **CorridorMode** — new visualizer effect ported from psysuals v1.4.0; concentric neon rounded-rectangle frames fly toward the camera with full rainbow sweep across depth; beat flares nearest frames; bass + beat spawn glowing spark particles; gentle curving path. 11th mode, inserted between Lissajous and Nova.

---

## 2026-04-01 (cont 3)

### Changed
- **CubeMode satellite count** — scales with beat intensity: 2 at baseline, up to 6 at max beat (`2 + int(beat.coerceAtMost(2f) * 2)`); satellite scale raised from 0.16→0.28 to match psysuals; orbit spacing uses nSats instead of fixed N_MAX=2. Port of psysuals commit a3acb0c.

### Fixed
- **BubblesMode bass band** — was `fft.meanSlice(0, 8)`, now `fft.meanSlice(0, 6)`; bins 6–7 overlap with the mid band (`fft[6:30]`). Port of psysuals bug fix (commit 8dbf0db).

---

## 2026-04-01 (cont 2)

### Fixed
- **.gitattributes** — added `export-ignore` for `psysuals/` and `.claude/`; both were missing and would have been included in GitHub release source archives

---

## 2026-04-01 (cont)

### Fixed
- **build.yml** — delete ALL existing `dev` releases (not just one) before publishing; two releases existed for the tag causing the conflict

---

## 2026-04-01

### Changed
- **build.yml** — version bump to 1.3, patch base updated to 124
- **docs/architecture.md** — merged `ImageItem` row into `ImageSource.kt` row; expanded permissions table with `INTERNET`, `ACCESS_NETWORK_STATE`, `MODIFY_AUDIO_SETTINGS`, `REQUEST_INSTALL_PACKAGES`, `RECEIVE_BOOT_COMPLETED`

---

## 2026-03-30 — version 1.3.0

### Changed
- Version bumped to 1.3 (patch counter reset to 0)

---

## 2026-03-30 (cont)

### Changed
- **security-crypto** — upgraded from `1.1.0-alpha06` → `1.1.0` (stable)
- **BootReceiver** — now refreshes OAuth tokens for Google Drive, OneDrive, and Dropbox on device boot (was Google Drive only)

### Fixed
- **docs/architecture.md** — `BootReceiver` was incorrectly described as unused; it pre-refreshes the Google Drive OAuth token on boot
- **docs/settings-reference.md** — `UPDATE_CHANNEL` clarified as internal/auto-set, not a user-facing preference

---

## 2026-03-30

### Added
- `CLAUDE.md` — project conventions, build commands, key patterns for Claude Code sessions; includes `.gitattributes` export-ignore rule
- `docs/architecture.md` — full class map, data flow, build variants, permissions reference
- `docs/image-sources.md` — all 7 image source classes with auth patterns and Prefs key names
- `docs/visualizer-modes.md` — all 10 effect classes with audio reactivity summaries and guide for adding new modes
- `docs/settings-reference.md` — all Prefs keys mapped to UI preference types and defaults
- `docs/image-sources.md` — added "Adding a New Source" checklist
- `CLAUDE.md` — document psysuals submodule purpose and backport workflow

---

## 2026-03-26 — version 1.2.0

### Changed
- Version bumped to 1.2 (patch counter reset to 0)

---

## 2026-03-26 (session 15 cont18)

### Fixed
- **TunnelMode triangles** — projected at world origin so they drifted outside tunnel walls; now use `path(tri.pt)` to stay centered inside tunnel; also lowered BASS_THRESH 0.35→0.20 so bursts trigger more reliably

### Changed
- **SpiralMode** — reverted all session tuning back to pre-session state (RADIUS=1f, SPIN=1.6f, N_SYM=3, original speed/rMod/flash)

---

## 2026-03-26 (session 15 cont17)

### Changed
- **YantraMode** — rings near-static without audio (base rvel 10× reduced); rotation driven by energy/beat; fadeBlack dynamic (long trails on loud music, short trails on quiet)

---

## 2026-03-26 (session 15 cont16)

### Fixed
- **ScreensaverEngine** — switching effects now resets intensity to the saved preference default (not carried over from previous effect)

### Changed
- **LissajousMode** — removed all circles (bass bump rings, high-freq glow, head dots); dot trails only
- **SpiralMode** — removed 3-fold rotational symmetry (N_SYM 3→1); single spiral only

---

## 2026-03-26 (session 15 cont15)

### Fixed
- **TunnelMode triangles** — were projected off-screen due to path offset magnification; now travel straight down world origin (center axis)

### Changed
- **SpiralMode** — center black hole shrunk (RADIUS 1.0→0.05)
- **YantraMode** — added fadeBlack(0.12f) for color motion trails on rotating rings

---

## 2026-03-26 (session 15 cont14)

### Changed
- **TunnelMode** — pure geometry tunnel; bass-punch triangle bursts scale with intensity (2–15 triangles, wilder spin/size at elevated bass)
- **LissajousMode** — removed center dot bubbles

---

## 2026-03-26 (session 15 cont13)

### Changed
- **CubeMode** — spin direction flips on each bass punch (rising edge at 0.4); fixed 2 satellites (opposite each other, bouncy)

---

## 2026-03-26 (session 15 cont12)

### Changed
- **LissajousMode** — 50% less music interaction across all multipliers
- **LissajousMode** — faster reactivity restored (beat speed/scale/rotation ×3–4); center bubbles always present (3-fold, scale with bass/beat); high-freq glow halo at center; bass bump rings via spring system

---

## 2026-03-26 (session 15 cont11)

### Changed
- **CubeMode satellite cubes** — smaller (0.28→0.16 scale), bouncy radial oscillation per slot, no deformation
- **CubeMode trails** — longer (8→14 frames) and brighter (alpha 0.55→0.75) for all cubes

---

## 2026-03-26 (session 15 cont10)

### Changed
- **TunnelMode rework** — bass-punch triangles on the center line; constant speed always; beat circles removed
- **LissajousMode** — less nervous (frequency/phase band influence cut 4×); trail fades faster (0.08→0.18)
- **SpiralMode** — tighter spiral (SPIN 1.6→3.0); extremes reduced (beat speed, scale, radius mod, flash all pulled back)

---

## 2026-03-26 (session 15 cont9)

### Fixed
- **Update checker version mismatch** — CI was hardcoding `1.0.x` in `version.json`; now mirrors `build.gradle` formula (`1.1.$(versionCode - 101)`)

---

## 2026-03-26 (session 15 cont8)

### Changed
- **YantraMode intensity +30%** — all beat multipliers ×1.3
- **CubeMode intensity +30%** — all beat multipliers ×1.3
- **CubeMode satellite cubes no longer deform** — removed vertex clamping from projectOffset; orbit radius clamping already keeps them on-screen
- **TunnelMode constant speed** — dt is now a fixed constant (no beat/bass fluctuation); always a smooth ride
- **TunnelMode triangles removed** — triangle data class, spawn logic, bass spring, and draw loop fully removed
- **LissajousMode size +30%** — projection scale raised from 0.40 to 0.52 of screen dimension

---

## 2026-03-26 (session 15 cont7)

### Changed
- **CubeMode satellite smoothness** — fixed angular slot divisor to N_MAX=6 so existing satellites never jump when beat changes active count
- **TunnelMode inner circles** — removed constant per-ring rotating polygons; replaced with beat-spawned circles that travel through the tunnel independently
- **LissajousMode intensity** — all beat multipliers divided by 3 (scale, hue, rotation, knot speed, head dot size)

---

## 2026-03-26 (session 15 cont6)

### Changed
- **Patch version resets on minor bump** — introduced `versionPatchBase` so 1.1.x patch count starts from 0 at the 1.1 bump; future minor bumps just update the base constant
- **Auto-cycle timer resets on manual effect change** — left/right navigation now restarts the full cycle interval

---

## 2026-03-26 (session 15 cont5)

### Removed
- **Check for Updates button** — removed separate preference row; update check still runs automatically on resume and result shown in the AndroSaver about row

---

## 2026-03-26 (session 15 cont4)

### Changed
- **Version bumped to 1.1** — versionName is now `1.1.${gitVersionCode}`
- **Visualizer intensity default lowered to Low (0.5)** — effects start at lowest level instead of Medium
- **Auto-cycle interval default changed to 2 minutes** — was Off; added 10-minute and 15-minute options

---

## 2026-03-26 (session 15 cont3)

### Added
- **CubeMode echo trail** — last 8 frames of main and inner cube positions are replayed each frame with decreasing alpha, giving a motion-trail/echo effect; implemented via ring buffer (renderer clears the screen every frame, so framebuffer persistence cannot be relied on)
- **CubeMode satellite bounds clamping** — orbit radius is clamped per-frame so satellite cubes never leave the screen, accounting for screen size and current cube scale

### Changed
- **Removed separate Update Channel row** — channel is now shown inline in the version string (e.g. "Version 1.0.42 · dev channel"); the read-only channel preference row is gone

### Fixed
- **Version always 1.0.1 / update check never finding updates** — CI checkout was a shallow clone (`fetch-depth` defaulting to 1), so `git rev-list --count HEAD` always returned 1; added `fetch-depth: 0` to the build job checkout

### Changed
- **Version shows update channel** — About entry now displays e.g. "Version 1.0.42 · dev channel" instead of just the version number

---

## 2026-03-26 (session 14)

### Added
- **Satellite cubes in CubeMode** — port of psysuals v1.3 orbiting satellite cubes; 2–6 small cubes (28% of main cube scale) orbit at radius 2.6 using the same rotation matrix as the main cube; count scales with beat intensity (`2 + int(beat * 2)`), orbital speed increases on stronger beats
- **Check for Updates button** — new "Check for Updates" entry in the About settings section; shows "Checking…" while in progress, then "Up to date" or "Update available: vX — press to install"

### Changed
- **Update channel locked to build flavor** — dev builds always check the dev channel, stable builds always check the stable channel; channel selector is now read-only with an "automatic" label; manual channel switching removed

---

## 2026-03-26 (session 13)

### Fixed
- **Resource leaks** — HTTP responses in `GoogleAuthManager` (two call sites) and `UpdateChecker` were not closed after use; wrapped with `.use {}`; `UpdateInstaller` response body was consumed without closing the response itself
- **Dead code** — removed unused `logout()` method in `SynologySource` (intentionally not called; SID expires naturally)

### Changed
- **Shared HTTP clients** — replaced 9 separate `OkHttpClient` instances across sources and auth managers with two singletons in `HttpClients`: `standard` (cloud APIs) and `trustAll` (self-hosted LAN servers with self-signed certs); reduces thread/connection pool overhead
- **Per-source fetch timeout** — `ScreensaverEngine` now wraps each source's `getImageUrls()` call with `withTimeoutOrNull(60s)` in both the initial load and the periodic refresh loop; a hung source can no longer block the entire slideshow

---

## 2026-03-26 (session 12)

### Changed
- **psysuals submodule** — updated from v1.2.0 → v1.3.0; picks up backported AndroSaver tuning improvements, orbiting satellite cubes in CubeMode (count 2–6 scales with beat intensity), Lissajous `raw` variable bug fix, and 5 additional fixes from code audit

---

## 2026-03-26 (session 11)

### Fixed
- **CI build** — missing `import com.androsaver.auth.DropboxAuthManager` in `SettingsActivity` caused `Unresolved reference: auth` compile error; spurious `auth.` prefix removed from call site

---

## 2026-03-26 (session 10)

### Added
- **In-app updater** — app silently checks GitHub Releases for a newer `version.json` on each Settings open; if a newer build is available the About row shows "Update available: vX — press to install"; pressing it downloads the APK and hands it to the system installer (`REQUEST_INSTALL_PACKAGES`)
- **Update channel selector** — `ListPreference` in the About section lets users switch between Stable and Dev update channels; defaults to the build's own flavor; re-checks for updates immediately on change
- **About preference** — new About category at the bottom of Settings always shows the current installed version
- **Image Sources sub-screen** — all source toggles and setup entries moved to a dedicated sub-page (press Back to return); the main Settings screen shows a single "Image Sources" entry with a live summary of active source names (e.g. "Google Drive, Dropbox")
- **EXIF orientation** — images are now displayed in their correct orientation; `LocalStorageSource` reads `MediaStore.Images.Media.ORIENTATION` at list time (free — already in the cursor); `ImageCache` reads `ExifInterface` from each cached file; `ExifRotationTransformation` (full 8-case EXIF including flips and transposes) is applied via Glide for local and cached images; remote HTTP images rely on Glide's built-in `Downsampler` EXIF handling
- **Synology session auto-refresh** — image URLs (which embed the DSM session ID) are automatically re-fetched every 25 minutes, re-logging in to Synology before the ~30-minute DSM session expiry; the slideshow continues uninterrupted and all other sources also refresh at the same time

### Changed
- `versionCode` is now derived from `git rev-list --count HEAD` at build time (auto-incrementing); `versionName` is `1.0.<versionCode>`
- CI now generates and publishes `version.json` alongside every APK release (dev and stable)
- **Ken Burns** — reduced oversize from 5–14 % to 4–8 %; all four presets now end at translation (0, 0) so the image is always centered at rest; two presets zoom in (pan from offset to center), two zoom out (pan from offset to center at reduced scale)
- **Proprietary licence** — replaced placeholder MIT licence with All Rights Reserved; unauthorised copying, modification, distribution, or sale is prohibited

### Fixed
- CHANGELOG session 9 entry had literal `\n` sequences instead of real newlines (same `sed` corruption bug as AndroidManifest)

---

## 2026-03-25 (session 9)

### Added
- **Dropbox source** — fetch photos from Dropbox via API v2; OAuth 2.0 authorization code flow (user visits auth URL on another device, pastes code back); access token refreshed automatically using App Key + App Secret; images fetched as temporary links (4-hour pre-signed URLs) retrieved in parallel; configurable folder path

---

## 2026-03-25 (session 8)

### Added
- **Immich source** — fetch photos from a self-hosted [Immich](https://immich.app) server via its REST API; authenticates with an API key (generate in Account Settings → API Keys); optional Album ID to restrict to one album, or leave blank to show all photos; supports self-signed certificates; default port 2283

---

## 2026-03-25 (session 7)

### Added
- **OneDrive source** — fetch photos from Microsoft OneDrive (personal or work) via Microsoft Graph API; uses OAuth 2.0 device code flow (same TV-friendly pattern as Google Drive); downloads use pre-authenticated URLs so no auth header is needed for image loading

---

## 2026-03-25 (session 6)

### Added
- **Nextcloud source** — fetch photos from any Nextcloud instance via WebDAV (PROPFIND + Basic Auth); supports app passwords and self-signed certificates; setup UI mirrors the Synology setup

---

## 2026-03-25 (session 5)

### Changed
- **Dev vs Stable builds**: added `dev` and `prod` product flavors. `BuildConfig.DEBUG_LOGGING` is `true` in dev, `false` in prod — all `Log.*` calls are gated behind this flag so no debug output ships in Stable or Play Store builds
- CI updated: dev branch builds `assembleDevRelease`; master builds `assembleProdRelease` / `bundleProdRelease`

---

## 2026-03-25 (session 4)

### Fixed
- CI: release steps now force-push the `dev`, `stable`, and `playstore-stable` tags to the current commit before publishing, so GitHub's auto-generated source archives (`/archive/refs/tags/*.zip`) always match the released build
- CI: `bundle-playstore` job now merges `master` into the `playstore` branch before building the AAB, keeping the branch and its source archive in sync with master

---

## 2026-03-25 (session 3)

### Changed
- **Effect cycling** now always starts each effect from its default state — `reset()` is dispatched to the GL thread via a `@Volatile` flag so no mode ever draws an uninitialised first frame
- `YantraMode`: beat reactivity increased by ~1.5× (ring pulse, brightness, spoke reach, outer radius)
- `CubeMode`: beat reactivity doubled; base spin ~65% faster; scale pulse on beat substantially increased; trail persistence increased (fadeBlack 0.13→0.07)
- `TunnelMode`: default speed and reactivity reduced (−2 intensity steps) so tunnel is calm at Normal intensity and scales up with the slider; path swing reduced and tube radius increased so viewer stays inside the tube most of the time; triangles burst larger on bass hits (spring physics); triangle spawn count is now continuously driven by both bass and beat (more sound → more triangles); triangle cap increased (80→120)
- `BubblesMode`: initial bubble pool halved (400→200); spawn rate and beat-spring pulsation reduced for a calmer default start

### Fixed
- **Slideshow — black screen with Synology source**: `SynologySource.getImageUrls()` was calling `logout()` immediately after listing files, invalidating the session ID that was embedded in every image URL before Glide could load any images. The logout is now omitted; the DSM session expires naturally after ~30 minutes
- **Slideshow — black edge on right side**: Ken Burns `startScale` raised from 1.0 to 1.05 so the image always overflows the view bounds on all sides, eliminating the gap that appeared when a translation shifted the image at 1:1 scale
- `SettingsActivity`: replaced deprecated `requestPermissions` / `onRequestPermissionsResult` API with `ActivityResultLauncher` for both storage and audio permissions

---

## 2026-03-25 (session 2)

### Added
- Slideshow remote control: ← / → now navigate to previous / next image; skipping resets the auto-advance timer
- Display Overlays settings section — clock and weather are now configurable in both Slideshow and Visualizer mode (previously clock was slideshow-only in the UI)
- Music Genre hint documented: explains how each genre adjusts bass-frequency weighting for beat detection (Electronic boosts sub-bass, Rock boosts mid-bass, Classical reduces bass / boosts harmonics)

### Changed
- `AudioEngine`: doubled capture rate (removed `/2` on `getMaxCaptureRate`), reduced FFT smoothing (0.75→0.50), halved energy-history window (30→15 frames) — faster overall music reaction
- `BarsMode` (Spectrum): added `display[]` smoothed height buffer; lerp speed scales from 0.25 at silence to 1.0 at full beat — calmer bars at low intensity, snappy at high
- `BubblesMode`: capped `beatSel` for spawn count and bubble size so high intensity doesn't flood the screen; wider hue spread at high intensity; extra neon rings appear only when beat > 1.0 (i.e. intensity > Normal)
- `CubeMode`: reduced base rotation and band multipliers further; scale pulse now driven by both beat and direct bass for a sharper size pop
- `LissajousMode`: substantially reduced trace speed, phase-selector drift, frequency-selector reactivity, scale burst, rotation inertia, and hue jump — much calmer at default intensity
- `NovaMode`: replaced oversized centre circle with two counter-rotating layers of 3 triangles; redistributed beat energy to rings, spokes, and ring brightness
- `PlasmaMode`: reduced idle time increment ~60% and hue cycle rate for slower default movement
- `TunnelMode`: tunnel radius is now dynamic (small at silence, expands with beat/intensity); triangle spawn threshold raised and count/size reduced — scales cleanly with intensity
- `WaterfallMode`: removed `e < 0.02` skip; minimum lightness floor (`coerceIn 0.04`) ensures no black tiles
- `YantraMode`: beat impulse on ring pulsation increased; ring displacement amplitude increased; ring brightness now includes a beat term; spokes reach further on beat; centre dot substantially reduced
- Auto-cycle interval default changed to Off (was 90 s)
- Show Clock default changed to Off
- Auto-cycle options simplified to Off / 1 min / 2 min / 5 min (removed 30 s option)

### Fixed
- CI: upgraded `gradle/actions/setup-gradle` from v3 to v4 for Node.js 24 compatibility

---

## 2026-03-25

### Added
- Preview mode — test the screensaver without activating the system screensaver
- Clock overlay — date and time shown in the corner during slideshow
- Ken Burns effect — slow pan/zoom animation on photos
- Visualizer overlay — music visualizer rendered on top of the photo slideshow
- Image cache — offline fallback; up to 200 images / 300 MB stored locally
- Weather widget — current temperature and conditions from OpenWeatherMap
- Schedule — restrict screensaver to a configurable time window
- Music visualizer mode — 10 OpenGL ES 2.0 audio-reactive effects (Yantra, Cube, Plasma, Tunnel, Lissajous, Nova, Spiral, Bubbles, Spectrum, Waterfall)
- TV remote control while visualizer is running (← / → cycle effects; ↑ / ↓ adjust intensity)
- Auto-cycle visualizer mode — rotate through effects on a configurable interval
- Local storage source — use photos from device storage alongside Drive/NAS

### Changed
- Visualizer performance improvements ported from psysuals v1.1/v1.2 algorithm (FFT smoothing, beat energy normalisation)

### Fixed
- `WeatherFetcher`: check HTTP success status before reading response body; close responses; add 10 s / 15 s timeouts
- `AudioEngine`: release `Visualizer` resource if setup throws after construction (resource leak)
- `ScreensaverEngine`: prevent infinite retry loop on image load failure — track consecutive failures, give up after exhausting the list, add 300 ms delay between retries
- `GoogleDriveSource`: null-safe access on `id`/`name` JSON fields; close responses; add timeouts; follow `nextPageToken` so folders with >1000 images are fully fetched
- `SynologySource`: close HTTP responses; add timeouts; log out DSM session after image listing to prevent session accumulation on the NAS
- `SynologySetupActivity`: validate port is a number between 1–65535 before saving or testing
- `LocalStorageSource`: log silenced `MediaStore` exceptions instead of swallowing them
- `SettingsActivity`: request `RECORD_AUDIO` permission when switching to Visualizer mode; show explanatory message if denied

---

## 2026-03-24

### Added
- GitHub Actions CI/CD — dev APK builds on push to `dev`; Play Store AAB published on merge to `master`
- Play Store listing, privacy policy, and generated screenshots

---

## 2026-03-23

### Added
- Initial release: Android TV screensaver with Google Drive and Synology NAS photo sources
- Six transition effects: Crossfade, Fade to Black, Slide Left, Slide Right, Zoom In, Zoom Out (+ Random)
- Configurable slide duration (5 s – 30 min) and transition speed (1 – 5 s)
- Adaptive launcher icon and TV banner
- Google OAuth 2.0 device flow (no Google Play Services required)
- Synology DSM FileStation API integration with self-signed certificate support
