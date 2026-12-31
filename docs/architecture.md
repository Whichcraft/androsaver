# AndroSaver Architecture Reference

## Package: `com.androsaver`

| File | Role |
|------|------|
| `ScreensaverService.kt` | DreamService entry point; system integration |
| `ScreensaverEngine.kt` | Orchestrates slideshow + visualizer; manages transitions, overlays, remote control, cancellable weather/cache work, and per-slot Glide targets with session/sequence guards |
| `SettingsActivity.kt` | Settings UI host; contains `SettingsFragment` (including the Advanced rows: source status, diagnostics, problem report code, saved images, credential reset) and `SourcesFragment` |
| `PreviewActivity.kt` | In-app preview without activating system screensaver |
| `Prefs.kt` | **All SharedPreferences key constants** — always use these |
| `ImageCache.kt` | Disk cache (≤200 images / 150 MiB); offline fallback, tried before the bundled example photos; serialized, atomic manifest updates; copies whose account, server or folder is no longer configured are removed (`clearStaleScopes`) |
| `SavedImageCleanup.kt` | Starts that removal when a source setup screen is left and after a credential reset |
| `IssueReport.kt` | Address of the pre-filled GitHub issue form shown as a QR code under Settings, Advanced; no network use |
| `UpdateChecker.kt` | Polls GitHub Releases; supports Stable/Dev channels |
| `UpdateInstaller.kt` | HTTPS-only APK download via temporary file, then FileProvider install |
| `HttpClients.kt` | Shared OkHttp clients; normal TLS by default and opt-in trust-all only for an explicitly marked self-hosted provider |
| `WeatherFetcher.kt` | OpenWeatherMap current conditions fetcher |
| `BootReceiver.kt` | Receives BOOT_COMPLETED and delegates constrained prefetch work to WorkManager |
| `PrefetchScheduler.kt` | Schedules periodic background prefetching of images using WorkManager |
| `ImagePrefetchWorker.kt` | Background worker that queries remote image sources concurrently to warm cache |
| `SecurePreferences.kt` | SharedPreferences wrapper that uses EncryptedSharedPreferences for credentials and fails closed if encrypted storage is unavailable; `resetCredentials` deletes the store and its master key and opens an empty one |
| `SecurePreferenceDataStore.kt` | PreferenceDataStore interface bridge for Settings screen integration |
| `RemoteInputPolicy.kt` | Which remote keys Android keeps, and what a key does in the visualizer |
| `ScreensaverSession.kt`, `CleanupActions.kt` | Asynchronous work owned by one engine start/stop; cleanup that attempts every release |
| `SessionJournal.kt` | Marker file per running session: detects a process that ended while the screensaver was showing and keeps its last recorded state |
| `ProcessExitDiagnostics.kt` | Android's own exit record (API 30+): reason in plain words, Android's note, process state and memory |
| `ScreensaverPostmortem.kt`, `DiagnosticControls.kt` | Saved failure reports with URLs redacted; remote keys of the dev diagnostics screen |
| `SourceRefreshCoordinator.kt`, `SourceSnapshots.kt`, `SourceHealthStore.kt`, `ProgressiveSources.kt` | Source refresh orchestration, last useful snapshot per source, persisted typed health, progressive delivery |
| `SlideshowPlayback.kt` | Slideshow order, timers and manual skips without Android dependencies |
| `CachePlan.kt`, `CacheFileLeases.kt`, `ImageCachePolicy.kt`, `ImageModels.kt`, `StaticImageFiles.kt` | Cache capacity planning, file leases, cache policy, image-model routing and immutable static-image files |
| `UpdateDownloadFiles.kt`, `UpdateDownloadPolicy.kt`, `UpdatePackagePolicy.kt`, `UpdateRetentionPolicy.kt` | Update staging, download and package checks, retention of staged APKs |
| `DreamInteractionPolicy.kt`, `ScheduleWindow.kt` | Which modes receive remote input; active-hours and time-until-end calculations |
| `ImageBehavior.kt`, `ImageBackground.kt`, `StaticImageStore.kt` | Crop/fit/center/stretch per orientation; manual or sampled-gradient background; private copy of the selected static image |
| `AndroSaverGlideModule.kt`, `OneDrivePhotoAuthenticator.kt` | Glide on the shared OkHttp transport; refresh of an expired OneDrive token on a photo request |
| `PhotoShare.kt` | QR codes; OneDrive sharing and download links with a current token; EXIF date and GPS from the first 128 KiB of a photo (Immich previews are skipped) |
| `OfflineGeocoder.kt`, `PhotoLocationData.kt` | Nearest city within 20 km or country for a coordinate, fully offline; download, checksum check and installation of the two data files from `app/geodata/v1` in the repository |
| `HttpCallExtensions.kt`, `SameOriginRedirectInterceptor.kt` | Coroutine-friendly OkHttp calls with bounded bodies; credential-bearing self-hosted requests stay on their origin |
| `SourceRefreshSignals.kt`, `PrefetchRetryPolicy.kt`, `SourceSetupValidation.kt` | Refresh requests from Settings and connectivity changes; which failures the background prefetch retries; host and field validation in the self-hosted setup screens |
| `CredentialMigration.kt` | Moves plaintext credentials from older versions into encrypted storage |

Every file is listed with its contract in `docs/module-reference.md`.

### Upstream visualizer source

`psysuals/` is a Git subtree imported from the upstream psysuals repository.
The vendored source is main `56ee5b3` (v3.29.0), and the Kotlin port
follows it. Both registries contain 42 effects; Morphogenesis,
Mandelbox and Mycelium are removed and SpiralWeave replaces Spiral.
`EffectDynamics` provides elapsed time, separate motion/light smoothing and
saved profiles; `HyperbolicMesh` builds connected sphere geometry;
`FullscreenEffectMode` hosts the GLES field shaders (Phason, Ferrofluid, ChromaWeave and the weave fields). Effect switches
clear scene, bloom and presentation buffers before rendering the next effect.
Standing mobile limits and desktop-only differences are documented in
`docs/psysuals-port-notes.md`. To update it, add/fetch the upstream remote with
`git remote add psysuals-upstream https://github.com/Whichcraft/psysuals.git`
when it is not already configured, then run
`git subtree pull --prefix=psysuals psysuals-upstream main --squash`, compare
the upstream diff with every affected Kotlin mode, backport applicable changes,
and rely on GitHub CI for Android verification.

## Package: `com.androsaver.auth`

OAuth managers (all use coroutines):

| File | Auth pattern |
|------|-------------|
| `GoogleAuthManager.kt` | Device-auth flow; no Google Play Services needed |
| `OneDriveAuthManager.kt` | Microsoft Azure device-auth flow |
| `DropboxAuthManager.kt` | Authorization code flow + token auto-refresh |
| `DeviceAuthorization.kt`, `DeviceAuthViewModel.kt`, `DeviceAuthResponses.kt` | One in-memory device-code session that survives Activity recreation; responses validated before a code is shown; the provider's reason for a refused code is passed to the screen |
| `OAuthAccounts.kt`, `AccountTransactions.kt` | Account tickets kept in memory; account replacement serialized with in-flight responses |

Setup activities: `GoogleDriveSetupActivity`, `GoogleAuthActivity`, `OneDriveSetupActivity`, `OneDriveAuthActivity`, `DropboxSetupActivity`, `DropboxAuthActivity`, `ImmichSetupActivity`, `NextcloudSetupActivity`, `SynologySetupActivity`

## Package: `com.androsaver.source`

| File | Source | Auth |
|------|--------|------|
| `ImageSource.kt` | Interface: `suspend fun getImageUrls()`; `ImageItem` also carries a stable non-secret provider identity | — |
| `GoogleDriveSource.kt` | Google Drive REST API v3 | OAuth token (auto-refresh) |
| `OneDriveSource.kt` | Microsoft Graph delta index API | OAuth token (auto-refresh) |
| `DropboxSource.kt` | Dropbox API v2 | OAuth token (auto-refresh) |
| `ImmichSource.kt` | Immich REST API | API key header |
| `NextcloudSource.kt` | WebDAV PROPFIND | Basic auth (app password) |
| `SynologySource.kt` | Synology DSM FileStation REST | Sign-in path and version from `SYNO.API.Info` (`entry.cgi` version 6 on current DSM); in-memory session SID |
| `LocalStorageSource.kt` | Android MediaStore | `READ_MEDIA_IMAGES` permission |
| `DefaultImagesSource.kt` | Bundled assets (`assets/default_images/`) — used until a source is set up, and as a last resort when the sources list no photos | None |

Supporting files in the same package:

| File | Role |
|------|------|
| `ImageSourceRegistry.kt` | Builds the enabled sources in a fixed order; adds the example photos for the slideshow while no source is configured |
| `DisplayableImages.kt` | Which listed files Android can decode, by MIME type or file name |
| `OneDriveIndex.kt` | SQLite index of OneDrive folders and photos, filled by delta pages |
| `GoogleDrivePages.kt`, `ImmichPages.kt`, `ImmichApi.kt`, `LocalPhotoQuery.kt` | Bounded paging for Google Drive and Immich, the Immich search request, the MediaStore query |
| `TransportPolicy.kt` | No fallback from a failed secure connection to a weaker one |
| `SourceFailure.kt`, `SourceIdentity.kt`, `SourceScope.kt` | Typed failures; account identity stored beside credentials; the scope a cached photo belongs to |

See `docs/image-sources.md` for detailed auth patterns.

## Package: `com.androsaver.visualizer`

| File | Role |
|------|------|
| `VisualizerView.kt` | GLSurfaceView wrapper; manages `AudioEngine` + `VisualizerRenderer` lifecycle |
| `AudioEngine.kt` | Android `Visualizer` API → FFT (512 bins) → weighted beat, mid, and treble signals; applies genre weighting; warm-starts smoothing and suppresses phantom first-frame beats |
| `AudioData.kt` | Snapshot: beat (0–2 after intensity), mid/treble deviation signals, gain (beat multiplier of the current intensity level), waveform[], fft[] |
| `GLDraw.kt` | GL ES 2.0 utilities: shader compilation, matrix math, line/quad/circle/glyph drawing; bloom post-processing pipeline (scene FBO → luminance threshold → half-res 2-pass Gaussian blur → additive composite); pre-allocated `FloatBuffer` fields for zero GC pressure |
| `VisualizerRenderer.kt` | `GLSurfaceView.Renderer`; applies UI mode requests atomically on the GL thread, resets the selected mode, and exposes EMA-smoothed `frameTimeMs` |
| `BaseMode.kt` | Abstract base: `draw(draw, audio, tick)` plus reset and EGL-context recreation hooks |

### 42 active visualizer modes (`com.androsaver.visualizer.modes`)

Registry order, as in `VisualizerRenderer.modes` and both `viz_effect_*` arrays.

| Class | Display name | Visual concept |
|-------|-------------|----------------|
| `YantraMode.kt` | Yantra | 7 concentric polygons (triangle→nonagon) with web + spokes |
| `CubeMode.kt` | Cube | Nested wireframe cubes + 2 orbiting satellite cubes |
| `TriFluxMode.kt` | TriFlux | Triangle mosaic wall — tiles pop to foreground on beat |
| `LissajousMode.kt` | Lissajous | 3D trefoil knot, neon glow |
| `TunnelMode.kt` | Tunnel | Forward-only ride through a curving tube; rings, lines and shards fixed along the path |
| `CorridorMode.kt` | Corridor | First-person ride down a solid neon corridor with ribs, light bars and beat pulses |
| `NovaMode.kt` | Nova | 7-fold mirror kaleidoscope waveform |
| `NovaWeaveMode.kt` | NovaWeave | Sevenfold kaleidoscope of woven, music-shaped rings |
| `SpiralWeaveMode.kt` | SpiralWeave | Woven vortex of logarithmic spiral arms |
| `BubblesMode.kt` | Bubbles | Rising translucent bubbles |
| `PlasmaMode.kt` | Plasma | Full-screen sine-wave interference |
| `BranchesMode.kt` | Branches | Recursive fractal lightning tree |
| `BranchesWeaveMode.kt` | BranchesWeave | Woven fractal tree: seven trunks forking six times into arches |
| `ButterfliesMode.kt` | Butterflies | Neon butterfly pairs entering, orbiting, departing |
| `FlowFieldMode.kt` | FlowField | 8 000–40 000 particles riding a sine/cosine noise field with bass gravity + treble scatter |
| `FireworksMode.kt` | Fireworks | Firework rockets exploding into glowing embers |
| `AuroraMode.kt` | Aurora | Northern Lights curtains — 5 sinusoidal ribbons, additive blend |
| `LatticeMode.kt` | Lattice | Profile-based 22×14 Laptop / 14×9 TV crystal grid |
| `MagnetarMode.kt` | Magnetar | Source/sink magnetar pair with 4 000 flowing particles |
| `SlimeMoldMode.kt` | SlimeMold | Physarum-style agent simulation with adaptive-grid trail diffusion |
| `MobiusMode.kt` | Mobius | Solid shaded Mobius ribbon, upright in the screen plane |
| `ChromaticMode.kt` | Chromatic | Raindrop ripples with clean spectral rims |
| `PersistenceMode.kt` | Persistence | Five rigid solids with smooth axis reversals and colour drift |
| `SynapseMode.kt` | Synapse | Living 28–150-node graph whose size follows the music, with safe rewiring and traveling signals |
| `HeartbeatMode.kt` | Heartbeat | Expanding morphing neon rings |
| `HyperbolicMode.kt` | Hyperbolic | Connected sphere facets with hinged caps and shaded walls |
| `LiquidLightMode.kt` | LiquidLight | Fluorescent semi-Lagrangian-like dye waves |
| `CymaticaMode.kt` | Cymatica | Chladni-like nodal plate with drifting particles |
| `PhasonMode.kt` | Phason | Quasiperiodic wave interference field |
| `TesseractMode.kt` | Tesseract | Music-reactive 4-D hypercube rotating across multiple axes |
| `FerrofluidMode.kt` | Ferrofluid | Metallic liquid envelope and sharp magnetic peaks |
| `ChromaWeaveMode.kt` | ChromaWeave | Eightfold iridescent ribbons and breathing petals |
| `HorizonMode.kt` | Horizon | Spectrum-shaped mountain ridges scrolling toward a sun |
| `CausticsMode.kt` | Caustics | Caustic light net on the floor of a pool |
| `LanternsMode.kt` | Lanterns | Paper lanterns rising over a dark lake |
| `MandalaLoomMode.kt` | MandalaLoom | Woven sixfold rings travelling out of a log-polar tunnel |
| `PrismTideMode.kt` | PrismTide | Caustic sea light split into red, green and blue seams |
| `HexLoomMode.kt` | HexLoom | Endless honeycomb of woven rosettes |
| `MoireWeaveMode.kt` | MoireWeave | Two ring systems interlacing into moire fringes |
| `LotusBloomMode.kt` | LotusBloom | Mandala of glass petals that opens with the bass |
| `BarsMode.kt` | Spectrum | Log-spaced spectrum + waveform overlay |
| `WaterfallMode.kt` | Waterfall | Scrolling time-frequency spectrogram |

### Shared visualizer support

| File | Role |
|------|------|
| `BaseMode.kt` | Effect contract: `draw`, reset, EGL-context hook, `beatGainScale` and the shared `prepare()` response |
| `FullscreenEffectMode.kt` | Fragment-shader field effects: pixel budget, offscreen field upscaled to the screen, optional frame-time governor |
| `FieldScaleGovernor.kt` | Lowers the field resolution of heavy shaders until frames reach about 30 FPS |
| `BeatRing.kt` | Ring or pulse launched on a beat rise; used by the weave fields |
| `SpectrumLevels.kt` | FFT band levels for effects that map the spectrum onto fixed slots |
| `EffectDynamics.kt`, `FieldResize.kt` | Elapsed-time smoothing, Laptop/TV profiles and range-preserving resize of field state |
| `Intensity.kt` | Ten intensity levels per effect: gain ranges, beat multiplier and mid/treble band scale |
| `SilenceGate.kt` | Render-side silence hysteresis for effects that slow down in silence |
| `AudioBandLevel.kt`, `AudioCaptureMonitor.kt` | Band deviation above a running average; capture status without recording audio |
| `HyperbolicMesh.kt` | Shared pentagon/hexagon sphere mesh for Hyperbolic |
| `VertexBatchStorage.kt` | Native staging buffers for the triangle and line batches |
| `VisualizerRenderTuning.kt` | Shared viewport scale, field-grid sizes and minimum trail fade |
| `VisualizerSelection.kt` | Enabled-effect reconciliation and the map of replaced effects (`REPLACED`) |
| `PerformanceOverlay.kt` | Dev builds: throttle and text of the performance box |

See `docs/visualizer-modes.md` for audio reactivity details.

## Key Resources

| File | Contents |
|------|----------|
| `res/xml/screensaver_preferences.xml` | All settings preference screen definitions |
| `res/values/arrays.xml` | Dropdown option arrays (durations, effects, intensities…) |
| `res/values/strings.xml` | All UI strings (~150+) |
| `res/layout/dream_layout.xml` | Main screensaver layout (2 ImageViews + VisualizerView) |
| `res/xml/dream_info.xml` | DreamService metadata (icon, label, settings activity) |
| `res/xml/file_paths.xml` | FileProvider paths for APK install |
| `res/drawable/ic_launcher_foreground.xml`, `ic_launcher_background.xml` | Adaptive launcher icon: the "spiral bloom" mark (three arms of eight dots around a pale core) on a dark blue radial ground; combined in `res/mipmap-anydpi-v26/` |
| `res/drawable-xhdpi/ic_banner.png` | Android TV banner, 320×180 pixels: the mark and the "AndroSaver" wordmark. A bitmap, because a vector banner stayed empty in the launcher of an Nvidia Shield; written by `store/generate_assets.py` |
| `assets/default_images/` | Five bundled example photos (2560×1440 JPEG), shown until an image source is set up, and as a last resort when the sources list no photos and the offline cache is empty |
| `store/generate_assets.py` | Draws the store icon, TV banner and feature graphic with the same mark (Pillow; Ubuntu font for the wordmark) |

## Data Flow

```
DreamService.onAttachedToWindow()
  └─ ScreensaverEngine.start()
       ├─ [Slideshow/Static Image] load configured sources through ImageSourceRegistry → ImageCache/Private Store → Glide
       │    ├─ one Glide CustomTarget tracked per slot; old slot target cleared before reuse
       │    ├─ late image callbacks ignored via transition-sequence guard
       │    ├─ slideshow start/refresh/fallback work fenced by slideshow-session token
       │    ├─ nothing to show: offline cache, then the bundled example photos with a notice
       │    └─ next slide scheduled only after the current image is displayed; transition speed is added on top of image dwell time
       └─ [Visualizer] VisualizerView.start()
            ├─ AudioEngine: Visualizer API → FFT → AudioData (60 fps)
            └─ VisualizerRenderer.onDrawFrame() → BaseMode.draw()  [42 active modes]

DreamService.onDreamingStarted() → resume visualizer; session marked as showing
DreamService.onDreamingStopped() → pause visualizer; session marked as stopped,
                                   so a later process end is a normal end
DreamService.onDetachedFromWindow() → ScreensaverEngine.stop(); session ended cleanly

Remote control (D-pad events in ScreensaverEngine):
  Visualizer: ←/→ or Channel −/+ = prev/next mode | ↑/↓ = intensity level
              | media keys pass through to the player | other = finish()
  Slideshow:  → = next image | ← = previous image | other = finish()
```

## Permissions

| Permission | Purpose |
|-----------|---------|
| `INTERNET` | All cloud sources + weather + update checker |
| `ACCESS_NETWORK_STATE` | Network availability checks |
| `RECORD_AUDIO` | Music visualizer (Visualizer API captures global mix) |
| `MODIFY_AUDIO_SETTINGS` | Required alongside `RECORD_AUDIO` for Visualizer API |
| `READ_MEDIA_IMAGES` | Device storage image source (API 33+) |
| `READ_EXTERNAL_STORAGE` | Device storage image source (API < 33, `maxSdkVersion=32`) |
| `ACCESS_MEDIA_LOCATION` | GPS position in the EXIF data of device photos (API 29+); requested only when **Show Photo Details** is switched on |
| `REQUEST_INSTALL_PACKAGES` | Self-update in standard dev/prod variants; removed from the Play Store variant |
| `RECEIVE_BOOT_COMPLETED` | `BootReceiver` restores the WorkManager prefetch schedule after boot |

## Build Variants

| Variant | DEBUG_LOGGING | Use |
|---------|-------------|-----|
| `devStandardRelease` | true | Dev APK with GitHub updater |
| `prodStandardRelease` | false | Stable APK with GitHub updater |
| `prodPlaystoreRelease` | false | Play Store AAB; updater entry point hidden and install permission removed |

## Continuous integration

`.github/workflows/build.yml` runs on pushes to `dev` and `master` and on pull
requests against `master`. A run on `dev` takes about six minutes.

| Job | Runs | What it does |
|-----|------|--------------|
| `verify` | always | Checks the publish script, then runs the JVM tests. A push to `master` tests every variant (`./gradlew test`); everything else tests `devStandardDebug` and `prodStandardRelease`, which cover both channels and both build types. |
| `device-tests` | always, API 29 and 35 | Installs and boots an emulator in the background while Gradle compiles the app and its tests, then runs `connectedDevStandardDebugAndroidTest`. The emulator gets a 256 MB app heap; the default 16 MB made the visualizer test fail intermittently. |
| `assemble` | pushes to `dev`/`master` | Builds the signed standard APK in parallel with the tests and hands it over as a workflow artifact kept for one day. Publishes nothing. |
| `build` | pushes to `dev`/`master`, after `verify`, `device-tests` and `assemble` | Fetches that APK, writes the version manifest and publishes the `dev-channel` or `stable` release. |
| `bundle-playstore` | pushes to `master`, after the tests | Builds and publishes the Play Store bundle. |

Runs of one branch wait for each other; `dev` and `master` have separate
queues, so a `dev` push never cancels a waiting `master` release. `dev` and `master` save the Gradle cache; other refs only read it. Every
checkout selects the event SHA and verifies `HEAD`. Publishing a new build
needs a higher `versionCode`.

## Lifecycle and failure boundaries

The Dream Service owns one `ScreensaverEngine` session at a time. Starting a
new session invalidates pending slideshow, image-browser, weather, and cache
work from the previous session. Each image slot has its own Glide target;
stale callbacks are rejected by a transition sequence guard before they can
replace the current image. This prevents a slow cloud response from
overwriting a newer slide.

The visualizer owns Android `Visualizer` capture and the EGL-backed renderer
separately. Audio capture failure is non-fatal: rendering continues with zero
audio values. A mode render failure is reported once and falls back to a dark
frame. Surface recreation resets mode state on the GL thread; effects that
cache viewport-sized data rebuild it when width or height changes.

## Session diagnostics (dev builds)

`SessionJournal` writes a marker while a session runs. Dev builds refresh it
once a minute and on every effect switch with the current state: mode, effect,
intensity level, running time, app version and Java heap. Warnings that can
precede a kill are appended to the same marker (the newest twelve): Android's
memory warnings, render errors and effects that stay below 15 FPS. If the next start
finds a marker that was neither ended nor marked as stopped, the previous
process ended while the screensaver was showing. Dev builds then read
`ProcessExitDiagnostics` first and show a report with Android's exit reason
and the last recorded state, plus a one-line banner. An exit caused by the
user or by an app update is not reported. Release builds show neither the
report nor the banner; they still keep Android's exit record for **Saved
diagnostics** in Settings.

## Security and transport boundaries

Credentials and refresh tokens are routed through `SecurePreferences`, which
uses Android encrypted preferences and does not silently downgrade to
plaintext. Remote image URLs, bearer headers, temporary download links, and
Synology session IDs are runtime data; they are not persisted in the image
cache manifest. Normal HTTPS certificate and hostname validation is used by
default. HTTP or trust-all TLS is available only as an explicit option for
self-hosted providers and is scoped to the configured endpoint.

The standard updater downloads only over HTTPS and installs through the app's
non-exported `FileProvider`. The Play Store flavor removes the updater entry
point and `REQUEST_INSTALL_PACKAGES`; Play-distributed builds are updated by
Google Play.

## Documentation map

- [Complete module reference](module-reference.md): every Android source/resource/test module and the vendored upstream tree.
- [Settings reference](settings-reference.md): preference keys, defaults, and persistence rules.
- [Image sources](image-sources.md): provider APIs, limits, cache behavior, and extension steps.
- [Visualizer modes](visualizer-modes.md): active registry order and effect contracts.
- [Visualizer reactivity](visualizer-music-reactivity.md): signal-by-signal behavior.
- [psysuals port notes](psysuals-port-notes.md): upstream parity and intentional Android differences.
- [Play Store checklist](play-store-checklist.md): release-console declarations.
