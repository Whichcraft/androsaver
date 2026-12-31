# Settings Reference

All documented user-facing and internal persisted preference keys, their
`Prefs.kt` constants, UI type, and defaults. Use `Prefs.<CONSTANT>` everywhere
— never raw strings.

---

## Screensaver Mode

| Prefs Constant | Key | Type | Default | Values |
|---|---|---|---|---|
| `SCREENSAVER_MODE` | `screensaver_mode` | ListPreference | `slideshow` | `slideshow`, `static`, `visualizer`, `blank` |

---

## Slideshow Settings

| Prefs Constant | Key | Type | Default |
|---|---|---|---|
| `SLIDE_DURATION` | `transition_duration` | ListPreference | `10000` (ms) |
| `TRANSITION_EFFECT` | `transition_effect` | ListPreference | `crossfade` |
| `TRANSITION_SPEED` | `transition_speed` | ListPreference | `2000` (ms) |
| `KEN_BURNS_ENABLED` | `ken_burns_enabled` | SwitchPreference | `true` |
| `SLIDESHOW_IMAGE_SCALE` | `slideshow_image_scale` | ListPreference | `fit` (landscape) |
| `SLIDESHOW_IMAGE_SCALE_PORTRAIT` | `slideshow_image_scale_portrait` | ListPreference | `fit` (portrait) |
| `SLIDESHOW_BACKGROUND_MODE` | `slideshow_background_mode` | ListPreference | `auto` |
| `SLIDESHOW_BACKGROUND_COLOR` | `slideshow_background_color` | Color picker fallback | `#000000` |

Image rendering behavior is configurable independently for landscape and portrait
images in both Static Image and Slideshow modes. Slideshow also has its own
unused-space/background color setting.

Image behavior values are `crop` (Fill/Crop), `fit` (Fit/Letterbox), `center`
(Original Size/Center), and `stretch` (advanced; may distort). Static and
slideshow defaults are fit for every
orientation. Unused-space backgrounds default to `auto`, which derives a
subdued three-stop gradient from the decoded image. Manual mode exposes an RGB
color picker and uses the selected color behind fitted or centered images.

Static Image stores a private app-local copy after selection. Remote source URLs,
session IDs, and temporary bearer links are not used as the restart fallback.

### Static Image Settings

| Prefs Constant | Key | Type | Default |
|---|---|---|---|
| `STATIC_IMAGE_URI` | `static_image_uri` | Internal legacy/document key | no remote URL retained |
| `STATIC_IMAGE_LOCAL_PATH` | `static_image_local_path` | Internal path | — |
| `STATIC_IMAGE_DISPLAY_NAME` | `static_image_display_name` | Internal label | — |
| `STATIC_IMAGE_SCALE` | `static_image_scale` | ListPreference | `fit` (landscape/square) |
| `STATIC_IMAGE_SCALE_PORTRAIT` | `static_image_scale_portrait` | ListPreference | `fit` |
| `STATIC_BACKGROUND_MODE` | `static_background_mode` | ListPreference | `auto` |
| `STATIC_BACKGROUND_COLOR` | `static_background_color` | Color picker fallback | `#000000` |

Transition effects: `crossfade`, `fade_black`, `slide_left`, `slide_right`, `zoom_in`, `zoom_out`, `random`. Dwell time is measured separately from the transition animation, so a 10-second image duration plus a 2-second transition occupies about 12 seconds of wall-clock time per slide.

---

## Visualizer Settings

| Prefs Constant | Key | Type | Default | Notes |
|---|---|---|---|---|
| `VISUALIZER_MODE` | `visualizer_mode` | ListPreference | `auto` | `off` (no cycling), `auto` (cycle in order), `random` (cycle randomly) |
| `VISUALIZER_PROFILE` | `visualizer_profile` | ListPreference | `auto` | `auto` (TV response from 2560 px surface width, otherwise Laptop), `laptop`, `tv`; sets motion scale and light accents, not render resolution |
| `VISUALIZER_INTENSITY_LEVEL` | `visualizer_intensity_level` | ListPreference | `5` | intensity level 1–10; each effect maps it to its own gain (5 = tuned default) |
| `VISUALIZER_INTENSITY` | `visualizer_intensity` | (legacy, no UI) | — | former five-step beat multiplier; converted once to the nearest level by `Prefs.intensityLevel` and removed |
| `VIZ_CYCLE_INTERVAL` | `viz_cycle_interval` | ListPreference | `120000` (ms) | `0` = off; applies to both `auto` and `random` modes |
| `VIZ_ENABLED_MODES` | `viz_enabled_modes` | MultiSelectListPreference | _(all)_ | Set of mode names included in the cycle; at least one must remain selected |
| `VIZ_KNOWN_MODES` | `viz_known_modes` | Internal registry bookkeeping | — | Tracks mode names seen by the installed build; not shown in the UI |
| `AUDIO_GENRE` | `audio_genre` | ListPreference | `any` | `auto` (detect from FFT spectrum every 30 s), `any`, `electronic`, `rock`, `classical` |
| — | `visualizer_audio_access` | Preference (action) | — | **Enable audio response**: requests the Android audio permission; stores nothing. Effects also run without audio |

The remote has no preference: Left/Right (and Channel −/+ where the TV passes
them on) switch effects, Up/Down change the intensity level, and media keys
go to the music player. See `RemoteInputPolicy`.

---

## Display Overlays

| Prefs Constant | Key | Type | Default |
|---|---|---|---|
| `SHOW_CLOCK` | `show_clock` | SwitchPreference | `false` |
| `SHOW_PHOTO_DETAILS` | `show_photo_details` | SwitchPreference | `false` | Shows the photo's EXIF date and approximate offline location, nothing for a photo without EXIF data; for Immich the date and place its server reports; requests `ACCESS_MEDIA_LOCATION` when enabled on Android 10+ |
| `WEATHER_ENABLED` | `weather_enabled` | SwitchPreference | `false` | Summary shows ⚠ when city or API key is missing |
| `WEATHER_CITY` | `weather_city` | EditTextPreference | — | Return key confirms (no newline) |
| `WEATHER_API_KEY` | `weather_api_key` | EditTextPreference | — | Free key from openweathermap.org/api; Return key confirms |
| `SHOW_PERFORMANCE_OVERLAY` | `show_performance_overlay` | SwitchPreference | `false` | Dev builds only (hidden otherwise): box over the visualizer with effect, resolution, intensity level and gain, frame time, FPS, vertices, bloom and vertex staging |

When `SHOW_PHOTO_DETAILS` is enabled, the displayed photo's EXIF date and approximate offline location are shown in the corner; `SHOW_CLOCK` is unchanged. On Android 10 and later, enabling `SHOW_PHOTO_DETAILS` requests `ACCESS_MEDIA_LOCATION` if the Device Photos source is enabled (cloud photos need no permission); the **Allow Device Photo Locations** preference appears while `SHOW_PHOTO_DETAILS` and Device Photos are enabled so GPS metadata can be read from device photos. Location lookup uses GeoNames cities15000 (CC BY 4.0) and Natural Earth 110m country boundaries. Those datasets are not bundled in the APK: the **Photo Location Data** preference (shown while `SHOW_PHOTO_DETAILS` is enabled, or whenever the data is installed) downloads them from GitHub over HTTPS and verifies their checksums before use. Without the download only the date appears. A photo without readable EXIF data shows nothing; the app reads the first 128 KiB of a remote photo for this and does not query Immich photos, whose previews carry no EXIF data. After download, tapping the **Photo Location Data** row shows the attribution and source links for GeoNames (CC BY 4.0) and Natural Earth (public domain). Provenance, generator and checksums are documented in `app/geodata/README.md`.

---

## Schedule (Active Hours)

| Prefs Constant | Key | Type | Default |
|---|---|---|---|
| `SCHEDULE_ENABLED` | `schedule_enabled` | SwitchPreference | `false` |
| `SCHEDULE_START_HR` | `schedule_start_hr` | ListPreference | `8` |
| `SCHEDULE_END_HR` | `schedule_end_hr` | ListPreference | `22` |

---

## Image Sources (all SwitchPreference, default off)

The same configured sources are available from Slideshow and Static Image mode.
The Static Image browser copies a selected item into private app storage; it
does not retain remote fetch URLs, authentication headers, session IDs, or
temporary bearer links. The browser is cancellable, bounded to 60 seconds per
source, and virtualized for large result sets.

| Prefs Constant | Key |
|---|---|
| `ENABLE_GOOGLE_DRIVE` | `source_google_drive` |
| `ENABLE_ONEDRIVE` | `source_onedrive` |
| `ENABLE_DROPBOX` | `source_dropbox` |
| `ENABLE_IMMICH` | `source_immich` |
| `ENABLE_NEXTCLOUD` | `source_nextcloud` |
| `ENABLE_SYNOLOGY` | `source_synology` |
| `ENABLE_LOCAL_STORAGE` | `source_local_storage` |

---

## Credentials & Source Config

Sensitive user keys, tokens, and passwords listed below are routed to `EncryptedSharedPreferences` via `SecurePreferences`. If encrypted storage is unavailable, sensitive writes fail closed rather than falling back to plaintext. Non-sensitive settings remain in default SharedPreferences. Migration writes the encrypted copy before plaintext cleanup.

Self-hosted providers default to HTTPS with normal certificate and hostname
validation. Plain HTTP, or HTTPS with a self-signed, expired or mismatched
certificate, is used only when that provider's **Allow HTTP or invalid
certificate** switch (`*_allow_insecure`) is on. There is no automatic
fallback: a failed secure connection is never retried as a weaker one
(`TransportPolicy`).

### Google Drive
| Prefs Constant | Key |
|---|---|
| `GOOGLE_CLIENT_ID` | `google_client_id` |
| `GOOGLE_CLIENT_SECRET` | `google_client_secret` |
| `GOOGLE_ACCESS_TOKEN` | `google_access_token` |
| `GOOGLE_REFRESH_TOKEN` | `google_refresh_token` |
| `GOOGLE_FOLDER_ID` | `google_folder_id` (empty: root of My Drive) |
| `GOOGLE_RECURSIVE` | `google_recursive` (Include subfolders, default `false`) |

### OneDrive
| Prefs Constant | Key |
|---|---|
| `ONEDRIVE_CLIENT_ID` | `onedrive_client_id` |
| `ONEDRIVE_FOLDER` | `onedrive_folder` (empty: drive root) |
| `ONEDRIVE_RECURSIVE` | `onedrive_recursive` (default: `true`) |
| `ONEDRIVE_AUTH_GENERATION` | `onedrive_auth_generation` (internal) |
| `ONEDRIVE_APP_LINK_ENABLED` | `onedrive_app_link_enabled` (default: `false`) |
| `ONEDRIVE_DOWNLOAD_QR_ENABLED` | `onedrive_download_qr_enabled` (default: `false`) |
| `ONEDRIVE_AUTH_SCOPE` | `onedrive_auth_scope` (internal; re-authorization is required when the requested scope changes) |
| `ONEDRIVE_ACCESS_TOKEN` | `onedrive_access_token` |
| `ONEDRIVE_REFRESH_TOKEN` | `onedrive_refresh_token` |

### Dropbox
| Prefs Constant | Key |
|---|---|
| `DROPBOX_APP_KEY` | `dropbox_app_key` |
| `DROPBOX_APP_SECRET` | `dropbox_app_secret` |
| `DROPBOX_ACCESS_TOKEN` | `dropbox_access_token` |
| `DROPBOX_REFRESH_TOKEN` | `dropbox_refresh_token` |
| `DROPBOX_FOLDER` | `dropbox_folder` (empty: root) |
| `DROPBOX_RECURSIVE` | `dropbox_recursive` (Include subfolders, default `false`) |

### Immich
| Prefs Constant | Key |
|---|---|
| `IMMICH_HOST` | `immich_host` |
| `IMMICH_PORT` | `immich_port` (default: `2283`) |
| `IMMICH_USE_HTTPS` | `immich_use_https` (default: `true`) |
| `IMMICH_ALLOW_INSECURE` | `immich_allow_insecure` (default: `false`) |
| `IMMICH_API_KEY` | `immich_api_key` |
| `IMMICH_ALBUM_ID` | `immich_album_id` |

### Nextcloud
| Prefs Constant | Key |
|---|---|
| `NEXTCLOUD_HOST` | `nextcloud_host` |
| `NEXTCLOUD_PORT` | `nextcloud_port` (default: `443`) |
| `NEXTCLOUD_USE_HTTPS` | `nextcloud_use_https` (default: `true`) |
| `NEXTCLOUD_ALLOW_INSECURE` | `nextcloud_allow_insecure` (default: `false`) |
| `NEXTCLOUD_USERNAME` | `nextcloud_username` |
| `NEXTCLOUD_PASSWORD` | `nextcloud_password` |
| `NEXTCLOUD_FOLDER` | `nextcloud_folder` (default: `/Photos`) |
| `NEXTCLOUD_RECURSIVE` | `nextcloud_recursive` (Include subfolders, default `false`) |

### Synology
| Prefs Constant | Key |
|---|---|
| `SYNOLOGY_HOST` | `synology_host` |
| `SYNOLOGY_PORT` | `synology_port` (default: `5000`) |
| `SYNOLOGY_USE_HTTPS` | `synology_use_https` (default: `true`) |
| `SYNOLOGY_ALLOW_INSECURE` | `synology_allow_insecure` (default: `false`) |
| `SYNOLOGY_USERNAME` | `synology_username` |
| `SYNOLOGY_PASSWORD` | `synology_password` |
| `SYNOLOGY_FOLDER` | `synology_folder` (no default; required) |
| `SYNOLOGY_RECURSIVE` | `synology_recursive` (Include subfolders, default `false`) |
| `SYNOLOGY_DEVICE_ID` | `synology_device_id` (encrypted; DSM's token for this device after a 2-step sign-in) |

---

## Entries that only open a screen (nothing persisted)

| Key | Title | What it does |
|---|---|---|
| `autostart_hint` | Activate AndroSaver | Explains where Android TV and Fire TV select the screensaver |
| `preview_screensaver` | Start Now | Launches the screensaver immediately in `PreviewActivity` |
| `image_sources` | Image Sources | Opens the sources sub-page; its summary lists the enabled sources, or "Example photos (no source set up)" |
| `static_image_source_browser` | Browse Image Sources | Static Image: choose one image from a configured source |
| `google_drive_setup`, `onedrive_setup`, `dropbox_setup`, `immich_setup`, `nextcloud_setup`, `synology_setup` | *Provider* Setup | Open the provider's setup screen |

The keys `cat_static`, `cat_slideshow`, `cat_visualizer`, `cat_schedule`,
`cat_display`, `cat_advanced` and `cat_about` are category headers; the mode-specific ones are
shown only for the selected screensaver mode.

The bundled example photos have no setting. They are shown while no enabled
source is configured, and as a last resort when the sources list no photos and
the offline cache is empty.

## Advanced and About rows (actions, nothing persisted)

The first five rows are in **Advanced**, `about_app` is alone in **About**.

| Key | Title | What it opens |
|---|---|---|
| `source_status` | Source status | Every source with its last successful refresh, failure details and Retry now |
| `saved_diagnostics` | Saved diagnostics | Saved failure and exit reports; view, copy or clear without touching accounts or settings |
| `remote_setup` (Image Sources) | Set up from another device | Opens `RemoteSetupActivity`: address, QR code and PIN of a setup page for a browser in the home network |
| `report_problem` | Report a problem on GitHub | QR code for a pre-filled issue form (`IssueReport.url`, at most 1200 characters: version, device, Android version, and `IssueReport.digest` of the saved reports: newest first, each shortened, none older than seven days). The app makes no request |
| `saved_images` | Saved images by source | Offline copies per source, including disabled sources; copies of signed-out or replaced accounts are removed by `SavedImageCleanup` |
| `reset_credentials` | Reset stored credentials | `SecurePreferences.resetCredentials`: deletes the encrypted store, its master key and legacy plaintext credential values, then opens an empty store; invalidates the three OAuth accounts and removes the offline copies (`SavedImageCleanup`) |
| `about_app` | AndroSaver | Installed version and channel; installs a newer build when one is available |

## App / Update

The update channel is selected automatically by build flavor (`dev` builds → dev channel, `prod` builds → stable channel). It is **not a user-facing preference** — there is no `update_channel` preference or UI for it.
Standard dev/prod APKs use the GitHub release updater. The Play Store variant
does not expose the updater and removes `REQUEST_INSTALL_PACKAGES`; Play users
receive updates through Google Play.

## Preference and migration rules

`Prefs.kt` is the single source of truth for keys. Sensitive provider values
are encrypted; ordinary display and mode choices remain regular preferences.
When encrypted storage is introduced or repaired, migration writes the
encrypted copy before removing the old plaintext value. A missing or invalid
credential is treated as “not configured” and does not enable a provider.

The multi-select **Active Effects** preference is reconciled against the
current registry when new effects are added. A saved name of a replaced or
removed effect is mapped through `VisualizerSelection.REPLACED` (Mycelium to
Yantra, Spiral to SpiralWeave). Other unknown historical names are
ignored, and the app keeps at least one selectable active effect. `auto`
visualizer mode starts with and follows the enabled subset in registry order;
`random` starts with and chooses from that same subset. The cycle interval
applies to either cycling mode. `off` leaves the current effect in place after
startup and disables automatic cycling; the remote can still change effects.

## Schedule semantics

Active hours use the device's local clock and hour boundaries. A range with a
start earlier than the end is a same-day interval; a range that crosses
midnight is treated as an overnight interval. If start and end are equal, the
window is considered always active. Outside the interval the Dream Service
exits or remains inactive, depending on the host's platform callback.
Changing the setting affects the next schedule check; it does not alter
Android's own screensaver timeout.
