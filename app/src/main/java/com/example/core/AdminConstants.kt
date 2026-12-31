package com.example.core

enum class SupportedLanguage(
  val tag: String,
  val displayName: String,
  val nativeLabel: String,
  val isRtl: Boolean = false,
) {
  EN("en", "English", "EN"),
  BN("bn", "Bangla", "বাংলা"),
  HI("hi", "Hindi", "हिन्दी"),
  TA("ta", "Tamil", "தமிழ்"),
  AR("ar", "Arabic", "العربية", isRtl = true),
}

object AdminConstants {
  const val ADMIN_PACKAGE_NAME = "com.overtime.bd.admin"
  const val TARGET_APP_NAME = "Overtime Tracker BD"
  const val CURRENT_VERSION_CODE = 48
  const val CURRENT_VERSION_NAME = "1.1.16"
  const val MAX_IN_APP_NOTICES = 10
  const val DEFAULT_NOTICE_MAX_VERSION = 999999
  const val FCM_CHANNEL_ID = "fcm_announcements_channel"

  // Main App immutable contract defaults & clamps (v1.1.16 / versionCode 48)
  const val DEFAULT_INTERSTITIAL_COOLDOWN_SEC = 180
  const val MIN_INTERSTITIAL_COOLDOWN_SEC = 120
  const val MAX_INTERSTITIAL_COOLDOWN_SEC = 3600
  const val DEFAULT_MAX_INTERSTITIALS_PER_DAY = 4
  const val MAX_INTERSTITIALS_PER_DAY_CAP = 10
  const val DEFAULT_MAX_INTERSTITIALS_PER_SESSION = 2
  const val MAX_INTERSTITIALS_PER_SESSION_CAP = 5
  const val DEFAULT_COLD_START_WARMUP_SEC = 0
  const val MAX_COLD_START_WARMUP_SEC = 600
  const val DEFAULT_REWARDED_SHIELD_MIN = 30
  const val MAX_REWARDED_SHIELD_MIN = 180
  const val DEFAULT_NEW_USER_GRACE_DAYS = 3
  const val MAX_NEW_USER_GRACE_DAYS = 30
  const val MAX_EMAIL_LENGTH = 254

  // Spark Free Tier daily limits
  const val SPARK_DAILY_READ_LIMIT = 50_000L
  const val SPARK_DAILY_WRITE_LIMIT = 20_000L
  const val SPARK_DAILY_DELETE_LIMIT = 20_000L
  const val PAGINATION_PAGE_SIZE = 25

  // Local cache TTL presets in minutes
  val CACHE_TTL_OPTIONS_MIN = listOf(15, 30, 60)
  const val DEFAULT_CACHE_TTL_MIN = 30

  // App Lock policy
  const val AUTO_LOCK_BACKGROUND_MS = 60_000L // 1 minute in background
  const val PIN_MAX_ATTEMPTS = 5
  const val PIN_BASE_LOCKOUT_MS = 30_000L
  const val PIN_MAX_LOCKOUT_MS = 300_000L

  // FCM validation limits
  const val FCM_TITLE_RECOMMENDED_MAX = 65
  const val FCM_BODY_RECOMMENDED_MAX = 240

  // Firestore paths (exact parity with firestore.rules)
  const val PATH_USERS = "users"
  const val PATH_APP_CONFIG = "app_config"
  const val DOC_VERSION_CONTROL = "version_control"
  const val DOC_REMOTE_FLAGS = "remote_flags"
  const val DOC_IN_APP_NOTICES = "in_app_notices"
  const val DOC_SUPPORT_LINKS = "support_links"
  const val DOC_DOMAIN_PRESETS = "domain_presets"
  const val DOC_SYNC_MANIFEST = "sync_manifest"
  const val PATH_VERSION_CONTROL = "$PATH_APP_CONFIG/$DOC_VERSION_CONTROL"
  const val PATH_REMOTE_FLAGS = "$PATH_APP_CONFIG/$DOC_REMOTE_FLAGS"
  const val PATH_IN_APP_NOTICES = "$PATH_APP_CONFIG/$DOC_IN_APP_NOTICES"
  const val PATH_SUPPORT_LINKS = "$PATH_APP_CONFIG/$DOC_SUPPORT_LINKS"
  const val PATH_DOMAIN_PRESETS = "$PATH_APP_CONFIG/$DOC_DOMAIN_PRESETS"
  const val PATH_SYNC_MANIFEST = "$PATH_APP_CONFIG/$DOC_SYNC_MANIFEST"
  const val PATH_ANNOUNCEMENTS = "admin_announcements"
  const val PATH_METRICS_SNAPSHOTS = "admin_metrics_snapshots"
  const val PATH_CONFIG_HISTORY = "admin_config_history"
  const val PATH_AUDIT_LOGS = "admin_audit_logs"
  const val PATH_ADMIN_SECURITY = "admin_security"
  const val PATH_ADMIN_MEMBERS = "admin_members"
  const val PATH_ADMIN_ACCESS_REQUESTS = "admin_access_requests"
  const val MAX_TEAM_MEMBERS_LIMIT = 25
  const val MAX_EXTRA_PERMISSIONS = 8
  const val MAX_DISPLAY_NAME_LENGTH = 80
  const val MAX_REQUEST_NOTE_LENGTH = 200

  val FCM_TOPICS = listOf(
    "all_users",
    "lang_en",
    "lang_bn",
    "lang_hi",
    "lang_ta",
    "lang_ar",
  )

  val DEEP_LINK_TARGETS = listOf(
    "home",
    "overtime_log",
    "monthly_report",
    "backup_settings",
    "play_store",
  )

  const val DEFAULT_PLAY_STORE_URL = "https://play.google.com/store/apps/details?id=com.overtime.bd"
}
