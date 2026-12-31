package com.androsaver

import android.content.Context
import android.content.SharedPreferences

object Prefs {
    fun get(context: Context): SharedPreferences {
        return SecurePreferences.wrap(context)
    }

    /**
     * Saved intensity level (1..10). A value saved by the former five-step
     * setting is converted to its nearest level once and then removed.
     */
    fun intensityLevel(prefs: SharedPreferences): Int {
        val stored = prefs.getString(VISUALIZER_INTENSITY_LEVEL, null)
        if (stored != null) return com.androsaver.visualizer.Intensity.parseLevel(stored)
        val legacy = prefs.getString(VISUALIZER_INTENSITY, null)?.toFloatOrNull()
            ?: return com.androsaver.visualizer.Intensity.DEFAULT_LEVEL
        val level = com.androsaver.visualizer.Intensity.levelFromLegacyMultiplier(legacy)
        prefs.edit().putString(VISUALIZER_INTENSITY_LEVEL, level.toString())
            .remove(VISUALIZER_INTENSITY).apply()
        return level
    }


    // Google Drive
    const val ENABLE_GOOGLE_DRIVE = "source_google_drive"
    const val GOOGLE_CLIENT_ID = "google_client_id"
    const val GOOGLE_CLIENT_SECRET = "google_client_secret"
    const val GOOGLE_ACCESS_TOKEN = "google_access_token"
    const val GOOGLE_REFRESH_TOKEN = "google_refresh_token"
    const val GOOGLE_FOLDER_ID = "google_folder_id"

    // OneDrive
    const val ENABLE_ONEDRIVE        = "source_onedrive"
    const val ONEDRIVE_CLIENT_ID     = "onedrive_client_id"
    const val ONEDRIVE_FOLDER        = "onedrive_folder"
    const val ONEDRIVE_RECURSIVE     = "onedrive_recursive"
    const val ONEDRIVE_ACCESS_TOKEN  = "onedrive_access_token"
    const val ONEDRIVE_REFRESH_TOKEN = "onedrive_refresh_token"
    const val ONEDRIVE_AUTH_GENERATION = "onedrive_auth_generation"
    const val ONEDRIVE_APP_LINK_ENABLED  = "onedrive_app_link_enabled"
    const val ONEDRIVE_DOWNLOAD_QR_ENABLED = "onedrive_download_qr_enabled"
    const val ONEDRIVE_AUTH_SCOPE = "onedrive_auth_scope"

    // Dropbox
    const val ENABLE_DROPBOX        = "source_dropbox"
    const val DROPBOX_APP_KEY       = "dropbox_app_key"
    const val DROPBOX_APP_SECRET    = "dropbox_app_secret"
    const val DROPBOX_ACCESS_TOKEN  = "dropbox_access_token"
    const val DROPBOX_REFRESH_TOKEN = "dropbox_refresh_token"
    const val DROPBOX_FOLDER        = "dropbox_folder"
    const val DROPBOX_RECURSIVE     = "dropbox_recursive"

    // Immich
    const val ENABLE_IMMICH    = "source_immich"
    const val IMMICH_HOST      = "immich_host"
    const val IMMICH_PORT      = "immich_port"
    const val IMMICH_API_KEY   = "immich_api_key"
    const val IMMICH_ALBUM_ID  = "immich_album_id"
    const val IMMICH_USE_HTTPS = "immich_use_https"
    const val IMMICH_ALLOW_INSECURE = "immich_allow_insecure"

    // Nextcloud
    const val ENABLE_NEXTCLOUD    = "source_nextcloud"
    const val NEXTCLOUD_HOST      = "nextcloud_host"
    const val NEXTCLOUD_PORT      = "nextcloud_port"
    const val NEXTCLOUD_USERNAME  = "nextcloud_username"
    const val NEXTCLOUD_PASSWORD  = "nextcloud_password"
    const val NEXTCLOUD_FOLDER    = "nextcloud_folder"
    const val NEXTCLOUD_USE_HTTPS = "nextcloud_use_https"
    const val NEXTCLOUD_ALLOW_INSECURE = "nextcloud_allow_insecure"

    // Synology NAS
    const val ENABLE_SYNOLOGY = "source_synology"
    const val SYNOLOGY_HOST = "synology_host"
    const val SYNOLOGY_PORT = "synology_port"
    const val SYNOLOGY_USERNAME = "synology_username"
    const val SYNOLOGY_PASSWORD = "synology_password"
    const val SYNOLOGY_FOLDER = "synology_folder"
    const val SYNOLOGY_DEVICE_ID = "synology_device_id"
    const val SYNOLOGY_RECURSIVE = "synology_recursive"
    const val NEXTCLOUD_RECURSIVE = "nextcloud_recursive"
    const val GOOGLE_RECURSIVE = "google_recursive"
    const val SYNOLOGY_USE_HTTPS = "synology_use_https"
    const val SYNOLOGY_ALLOW_INSECURE = "synology_allow_insecure"

    // Slideshow
    const val SLIDE_DURATION = "transition_duration"
    const val TRANSITION_EFFECT = "transition_effect"
    const val TRANSITION_SPEED = "transition_speed"

    // Screensaver mode
    const val SCREENSAVER_MODE = "screensaver_mode"
    const val MODE_SLIDESHOW   = "slideshow"
    const val MODE_VISUALIZER  = "visualizer"
    const val MODE_BLANK       = "blank"
    const val MODE_STATIC      = "static"

    // Static background image
    const val STATIC_IMAGE_URI   = "static_image_uri"
    const val STATIC_IMAGE_LOCAL_PATH = "static_image_local_path"
    const val STATIC_IMAGE_DISPLAY_NAME = "static_image_display_name"
    const val STATIC_IMAGE_SCALE = "static_image_scale"
    const val STATIC_IMAGE_SCALE_PORTRAIT = "static_image_scale_portrait"
    const val STATIC_BACKGROUND_MODE = "static_background_mode"
    const val STATIC_BACKGROUND_COLOR = "static_background_color"

    // Slideshow image rendering
    const val SLIDESHOW_IMAGE_SCALE = "slideshow_image_scale"
    const val SLIDESHOW_IMAGE_SCALE_PORTRAIT = "slideshow_image_scale_portrait"
    const val SLIDESHOW_BACKGROUND_MODE = "slideshow_background_mode"
    const val SLIDESHOW_BACKGROUND_COLOR = "slideshow_background_color"

    // Visualizer
    const val VISUALIZER_MODE      = "visualizer_mode"
    const val VISUALIZER_PROFILE = "visualizer_profile"
    /** Former five-step beat multiplier (0.0..2.0); read once by [intensityLevel]. */
    const val VISUALIZER_INTENSITY = "visualizer_intensity"
    /** Intensity level 1..10 (psysuals 3.28); 5 is each effect's tuned default. */
    const val VISUALIZER_INTENSITY_LEVEL = "visualizer_intensity_level"
    const val VIZ_CYCLE_INTERVAL   = "viz_cycle_interval"
    const val VIZ_ENABLED_MODES    = "viz_enabled_modes"
    const val VIZ_KNOWN_MODES      = "viz_known_modes"
    const val AUDIO_GENRE          = "audio_genre"

    // Slideshow extras
    const val SHOW_CLOCK           = "show_clock"
    const val SHOW_PHOTO_DETAILS   = "show_photo_details"
    /** Dev builds only: show the visualizer performance box (off by default). */
    const val SHOW_PERFORMANCE_OVERLAY = "show_performance_overlay"
    const val KEN_BURNS_ENABLED    = "ken_burns_enabled"
    const val ENABLE_LOCAL_STORAGE = "source_local_storage"

    // Schedule
    const val SCHEDULE_ENABLED  = "schedule_enabled"
    const val SCHEDULE_START_HR = "schedule_start_hr"
    const val SCHEDULE_END_HR   = "schedule_end_hr"

    // Weather
    const val WEATHER_ENABLED = "weather_enabled"
    const val WEATHER_CITY    = "weather_city"
    const val WEATHER_API_KEY = "weather_api_key"

    // Updates
    const val UPDATE_CHANNEL_STABLE = "stable"
    const val UPDATE_CHANNEL_DEV    = "dev"
    // Keep the release tag distinct from the dev branch name. GitHub refs must
    // not contain both a branch and a tag named "dev".
    const val UPDATE_RELEASE_TAG_DEV = "dev-channel"
}
