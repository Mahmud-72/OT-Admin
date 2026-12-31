package com.example.model

import androidx.annotation.Keep
import com.example.core.AdminConstants
import com.example.core.SupportedLanguage
import com.google.firebase.Timestamp
import com.google.firebase.firestore.DocumentId
import com.google.firebase.firestore.FieldValue
import com.google.firebase.firestore.IgnoreExtraProperties
import org.json.JSONArray
import org.json.JSONObject

@Keep
@IgnoreExtraProperties
data class VersionControlConfig(
  val minVersionCode: Int = AdminConstants.CURRENT_VERSION_CODE,
  val latestVersionCode: Int = AdminConstants.CURRENT_VERSION_CODE,
  val recommendedVersionCode: Int = AdminConstants.CURRENT_VERSION_CODE,
  val forceUpdate: Boolean = false,
  val updateUrl: String = AdminConstants.DEFAULT_PLAY_STORE_URL,
  val playStoreUrl: String = AdminConstants.DEFAULT_PLAY_STORE_URL,
  val reviewPromptMinSessions: Int = 5,
  val reviewPromptCooldownDays: Int = 30,
  val titles: Map<String, String> = defaultTitles(),
  val descriptions: Map<String, String> = defaultDescriptions(),
  val updateButtonTexts: Map<String, String> = defaultUpdateButtons(),
  val dismissButtonTexts: Map<String, String> = defaultDismissButtons(),
  val updatedAtEpochMs: Long = 0L,
  val updatedBy: String = "",
) {
  fun toFlatComparableMap(): Map<String, String> = buildMap {
    put("min_version_code", minVersionCode.toString())
    put("latest_version_code", latestVersionCode.toString())
    put("recommended_version_code", recommendedVersionCode.toString())
    put("force_update", forceUpdate.toString())
    put("update_url", updateUrl)
    put("play_store_url", playStoreUrl)
    put("review_prompt_min_sessions", reviewPromptMinSessions.toString())
    put("review_prompt_cooldown_days", reviewPromptCooldownDays.toString())
    SupportedLanguage.entries.forEach { lang ->
      put("update_title_${lang.tag}", titles[lang.tag].orEmpty())
      put("update_desc_${lang.tag}", descriptions[lang.tag].orEmpty())
      put("update_btn_text_${lang.tag}", updateButtonTexts[lang.tag].orEmpty())
      put("dismiss_btn_text_${lang.tag}", dismissButtonTexts[lang.tag].orEmpty())
    }
  }

  fun toFirestoreMap(actorEmail: String): Map<String, Any> = buildMap {
    put("min_version_code", minVersionCode)
    put("latest_version_code", latestVersionCode)
    put("recommended_version_code", recommendedVersionCode)
    put("force_update", forceUpdate)
    put("update_url", updateUrl.trim())
    put("play_store_url", playStoreUrl.trim())
    put("review_prompt_min_sessions", reviewPromptMinSessions)
    put("review_prompt_cooldown_days", reviewPromptCooldownDays)
    SupportedLanguage.entries.forEach { lang ->
      titles[lang.tag]?.trim()?.takeIf { it.isNotEmpty() }?.let { put("update_title_${lang.tag}", it) }
      descriptions[lang.tag]?.trim()?.takeIf { it.isNotEmpty() }?.let { put("update_desc_${lang.tag}", it) }
      updateButtonTexts[lang.tag]?.trim()?.takeIf { it.isNotEmpty() }?.let { put("update_btn_text_${lang.tag}", it) }
      dismissButtonTexts[lang.tag]?.trim()?.takeIf { it.isNotEmpty() }?.let { put("dismiss_btn_text_${lang.tag}", it) }
    }
    put("updated_at", FieldValue.serverTimestamp())
    put("updated_by", actorEmail)
  }

  fun toJson(): JSONObject = JSONObject().apply {
    put("min_version_code", minVersionCode)
    put("latest_version_code", latestVersionCode)
    put("recommended_version_code", recommendedVersionCode)
    put("force_update", forceUpdate)
    put("update_url", updateUrl)
    put("play_store_url", playStoreUrl)
    put("review_prompt_min_sessions", reviewPromptMinSessions)
    put("review_prompt_cooldown_days", reviewPromptCooldownDays)
    SupportedLanguage.entries.forEach { lang ->
      put("update_title_${lang.tag}", titles[lang.tag].orEmpty())
      put("update_desc_${lang.tag}", descriptions[lang.tag].orEmpty())
      put("update_btn_text_${lang.tag}", updateButtonTexts[lang.tag].orEmpty())
      put("dismiss_btn_text_${lang.tag}", dismissButtonTexts[lang.tag].orEmpty())
    }
    put("updated_at_epoch_ms", updatedAtEpochMs)
    put("updated_by", updatedBy)
  }

  companion object {
    fun defaultTitles() = mapOf(
      "en" to "Update Available",
      "bn" to "নতুন আপডেট পাওয়া গেছে",
      "hi" to "नया अपडेट उपलब्ध है",
      "ta" to "புதிய புதுப்பிப்பு உள்ளது",
      "ar" to "تحديث جديد متاح",
    )

    fun defaultDescriptions() = mapOf(
      "en" to "A newer version of Overtime Tracker BD is ready with improved stability and faster sync.",
      "bn" to "আরও ভালো পারফরম্যান্স ও বাগ ফিক্সসহ Overtime Tracker BD-এর নতুন ভার্সন এখন পাওয়া যাচ্ছে।",
      "hi" to "बेहतर स्थिरता और तेज़ सिंक के साथ नया संस्करण तैयार है।",
      "ta" to "மேம்பட்ட நிலைத்தன்மையுடன் புதிய பதிப்பு தயாராக உள்ளது.",
      "ar" to "إصدار أحدث جاهز الآن مع تحسينات في الاستقرار وسرعة المزامنة.",
    )

    fun defaultUpdateButtons() = mapOf(
      "en" to "Update Now",
      "bn" to "আপডেট করুন",
      "hi" to "अभी अपडेट करें",
      "ta" to "புதுப்பிக்கவும்",
      "ar" to "تحديث الآن",
    )

    fun defaultDismissButtons() = mapOf(
      "en" to "Later",
      "bn" to "পরে",
      "hi" to "बाद में",
      "ta" to "பின்னர்",
      "ar" to "لاحقاً",
    )

    fun fromMap(data: Map<String, Any?>): VersionControlConfig {
      val titles = SupportedLanguage.entries.associate { it.tag to (data["update_title_${it.tag}"] as? String).orEmpty() }
      val descs = SupportedLanguage.entries.associate { it.tag to (data["update_desc_${it.tag}"] as? String).orEmpty() }
      val updBtns = SupportedLanguage.entries.associate { it.tag to (data["update_btn_text_${it.tag}"] as? String).orEmpty() }
      val disBtns = SupportedLanguage.entries.associate { it.tag to (data["dismiss_btn_text_${it.tag}"] as? String).orEmpty() }
      return VersionControlConfig(
        minVersionCode = (data["min_version_code"] as? Number)?.toInt() ?: AdminConstants.CURRENT_VERSION_CODE,
        latestVersionCode = (data["latest_version_code"] as? Number)?.toInt() ?: AdminConstants.CURRENT_VERSION_CODE,
        recommendedVersionCode = (data["recommended_version_code"] as? Number)?.toInt() ?: AdminConstants.CURRENT_VERSION_CODE,
        forceUpdate = data["force_update"] as? Boolean ?: false,
        updateUrl = (data["update_url"] as? String) ?: AdminConstants.DEFAULT_PLAY_STORE_URL,
        playStoreUrl = (data["play_store_url"] as? String) ?: AdminConstants.DEFAULT_PLAY_STORE_URL,
        reviewPromptMinSessions = (data["review_prompt_min_sessions"] as? Number)?.toInt() ?: 5,
        reviewPromptCooldownDays = (data["review_prompt_cooldown_days"] as? Number)?.toInt() ?: 30,
        titles = titles.ifEmpty { defaultTitles() },
        descriptions = descs.ifEmpty { defaultDescriptions() },
        updateButtonTexts = updBtns.ifEmpty { defaultUpdateButtons() },
        dismissButtonTexts = disBtns.ifEmpty { defaultDismissButtons() },
        updatedAtEpochMs = (data["updated_at"] as? Timestamp)?.toDate()?.time
          ?: (data["updated_at_epoch_ms"] as? Number)?.toLong() ?: 0L,
        updatedBy = (data["updated_by"] as? String).orEmpty(),
      )
    }

    fun fromJson(json: JSONObject): VersionControlConfig = VersionControlConfig(
      minVersionCode = json.optInt("min_version_code", AdminConstants.CURRENT_VERSION_CODE),
      latestVersionCode = json.optInt("latest_version_code", AdminConstants.CURRENT_VERSION_CODE),
      recommendedVersionCode = json.optInt("recommended_version_code", AdminConstants.CURRENT_VERSION_CODE),
      forceUpdate = json.optBoolean("force_update", false),
      updateUrl = json.optString("update_url", AdminConstants.DEFAULT_PLAY_STORE_URL),
      playStoreUrl = json.optString("play_store_url", AdminConstants.DEFAULT_PLAY_STORE_URL),
      reviewPromptMinSessions = json.optInt("review_prompt_min_sessions", 5),
      reviewPromptCooldownDays = json.optInt("review_prompt_cooldown_days", 30),
      titles = SupportedLanguage.entries.associate { it.tag to json.optString("update_title_${it.tag}") },
      descriptions = SupportedLanguage.entries.associate { it.tag to json.optString("update_desc_${it.tag}") },
      updateButtonTexts = SupportedLanguage.entries.associate { it.tag to json.optString("update_btn_text_${it.tag}") },
      dismissButtonTexts = SupportedLanguage.entries.associate { it.tag to json.optString("dismiss_btn_text_${it.tag}") },
      updatedAtEpochMs = json.optLong("updated_at_epoch_ms", 0L),
      updatedBy = json.optString("updated_by"),
    )
  }
}

@Keep
@IgnoreExtraProperties
data class RemoteFlagsConfig(
  val adsEnabled: Boolean = true,
  val bannerAdsEnabled: Boolean = true,
  val interstitialEnabled: Boolean = true,
  val nativeAdsEnabled: Boolean = false,
  val appOpenAdsEnabled: Boolean = false,
  val rewardedAdsEnabled: Boolean = false,
  val adCrisisKillSwitch: Boolean = false,
  val interstitialCooldownSec: Int = AdminConstants.DEFAULT_INTERSTITIAL_COOLDOWN_SEC,
  val maxInterstitialsPerDay: Int = AdminConstants.DEFAULT_MAX_INTERSTITIALS_PER_DAY,
  val maxInterstitialsPerSession: Int = AdminConstants.DEFAULT_MAX_INTERSTITIALS_PER_SESSION,
  val coldStartWarmupSec: Int = AdminConstants.DEFAULT_COLD_START_WARMUP_SEC,
  val rewardedShieldMinutes: Int = AdminConstants.DEFAULT_REWARDED_SHIELD_MIN,
  val appOpenCooldownHours: Int = 4,
  val newUserAdGraceDays: Int = AdminConstants.DEFAULT_NEW_USER_GRACE_DAYS,
  val maintenanceModeEnabled: Boolean = false,
  val maintenanceBannerEnabled: Boolean = false,
  val maintenanceStartUtc: String = "",
  val maintenanceEndUtc: String = "",
  val maintenanceBannerTexts: Map<String, String> = defaultBannerTexts(),
  val featureCloudSyncEnabled: Boolean = true,
  val featurePdfExportEnabled: Boolean = true,
  val featurePieceRateEnabled: Boolean = true,
  val updatedAtEpochMs: Long = 0L,
  val updatedBy: String = "",
) {
  fun toFlatComparableMap(): Map<String, String> = buildMap {
    put("ads_enabled", adsEnabled.toString())
    put("banner_ads_enabled", bannerAdsEnabled.toString())
    put("interstitial_enabled", interstitialEnabled.toString())
    put("native_ads_enabled", nativeAdsEnabled.toString())
    put("app_open_ads_enabled", appOpenAdsEnabled.toString())
    put("rewarded_ads_enabled", rewardedAdsEnabled.toString())
    put("ad_crisis_kill_switch", adCrisisKillSwitch.toString())
    put("interstitial_cooldown_sec", interstitialCooldownSec.toString())
    put("max_interstitials_per_day", maxInterstitialsPerDay.toString())
    put("max_interstitials_per_session", maxInterstitialsPerSession.toString())
    put("cold_start_warmup_sec", coldStartWarmupSec.toString())
    put("rewarded_shield_minutes", rewardedShieldMinutes.toString())
    put("app_open_cooldown_hours", appOpenCooldownHours.toString())
    put("new_user_ad_grace_days", newUserAdGraceDays.toString())
    put("maintenance_mode_enabled", maintenanceModeEnabled.toString())
    put("maintenance_banner_enabled", maintenanceBannerEnabled.toString())
    put("maintenance_start_utc", maintenanceStartUtc)
    put("maintenance_end_utc", maintenanceEndUtc)
    SupportedLanguage.entries.forEach { lang ->
      put("maintenance_banner_text_${lang.tag}", maintenanceBannerTexts[lang.tag].orEmpty())
    }
    put("feature_cloud_sync_enabled", featureCloudSyncEnabled.toString())
    put("feature_pdf_export_enabled", featurePdfExportEnabled.toString())
    put("feature_piece_rate_enabled", featurePieceRateEnabled.toString())
  }

  fun toFirestoreMap(actorEmail: String): Map<String, Any> = buildMap {
    put("ads_enabled", adsEnabled)
    put("banner_ads_enabled", bannerAdsEnabled)
    put("interstitial_enabled", interstitialEnabled)
    put("native_ads_enabled", nativeAdsEnabled)
    put("app_open_ads_enabled", appOpenAdsEnabled)
    put("rewarded_ads_enabled", rewardedAdsEnabled)
    put("ad_crisis_kill_switch", adCrisisKillSwitch)
    put("interstitial_cooldown_sec", interstitialCooldownSec.coerceIn(AdminConstants.MIN_INTERSTITIAL_COOLDOWN_SEC, AdminConstants.MAX_INTERSTITIAL_COOLDOWN_SEC))
    put("max_interstitials_per_day", maxInterstitialsPerDay.coerceIn(0, AdminConstants.MAX_INTERSTITIALS_PER_DAY_CAP))
    put("max_interstitials_per_session", maxInterstitialsPerSession.coerceIn(0, AdminConstants.MAX_INTERSTITIALS_PER_SESSION_CAP))
    put("cold_start_warmup_sec", coldStartWarmupSec.coerceIn(0, AdminConstants.MAX_COLD_START_WARMUP_SEC))
    put("rewarded_shield_minutes", rewardedShieldMinutes.coerceIn(0, AdminConstants.MAX_REWARDED_SHIELD_MIN))
    put("app_open_cooldown_hours", appOpenCooldownHours.coerceIn(1, 72))
    put("new_user_ad_grace_days", newUserAdGraceDays.coerceIn(0, AdminConstants.MAX_NEW_USER_GRACE_DAYS))
    put("maintenance_mode_enabled", maintenanceModeEnabled)
    put("maintenance_banner_enabled", maintenanceBannerEnabled)
    put("maintenance_start_utc", maintenanceStartUtc.trim())
    put("maintenance_end_utc", maintenanceEndUtc.trim())
    SupportedLanguage.entries.forEach { lang ->
      // Write empty strings explicitly so clearing a language overwrites stale text under SetOptions.merge()
      put("maintenance_banner_text_${lang.tag}", maintenanceBannerTexts[lang.tag]?.trim().orEmpty())
    }
    put("feature_cloud_sync_enabled", featureCloudSyncEnabled)
    put("feature_pdf_export_enabled", featurePdfExportEnabled)
    put("feature_piece_rate_enabled", featurePieceRateEnabled)
    put("updated_at", FieldValue.serverTimestamp())
    put("updated_by", actorEmail)
  }

  fun toJson(): JSONObject = JSONObject().apply {
    put("ads_enabled", adsEnabled)
    put("banner_ads_enabled", bannerAdsEnabled)
    put("interstitial_enabled", interstitialEnabled)
    put("native_ads_enabled", nativeAdsEnabled)
    put("app_open_ads_enabled", appOpenAdsEnabled)
    put("rewarded_ads_enabled", rewardedAdsEnabled)
    put("ad_crisis_kill_switch", adCrisisKillSwitch)
    put("interstitial_cooldown_sec", interstitialCooldownSec)
    put("max_interstitials_per_day", maxInterstitialsPerDay)
    put("max_interstitials_per_session", maxInterstitialsPerSession)
    put("cold_start_warmup_sec", coldStartWarmupSec)
    put("rewarded_shield_minutes", rewardedShieldMinutes)
    put("app_open_cooldown_hours", appOpenCooldownHours)
    put("new_user_ad_grace_days", newUserAdGraceDays)
    put("maintenance_mode_enabled", maintenanceModeEnabled)
    put("maintenance_banner_enabled", maintenanceBannerEnabled)
    put("maintenance_start_utc", maintenanceStartUtc)
    put("maintenance_end_utc", maintenanceEndUtc)
    SupportedLanguage.entries.forEach { lang ->
      put("maintenance_banner_text_${lang.tag}", maintenanceBannerTexts[lang.tag].orEmpty())
    }
    put("feature_cloud_sync_enabled", featureCloudSyncEnabled)
    put("feature_pdf_export_enabled", featurePdfExportEnabled)
    put("feature_piece_rate_enabled", featurePieceRateEnabled)
    put("updated_at_epoch_ms", updatedAtEpochMs)
    put("updated_by", updatedBy)
  }

  companion object {
    fun defaultBannerTexts() = mapOf(
      "en" to "Scheduled cloud sync maintenance is underway. Local overtime entries remain safe.",
      "bn" to "ক্লাউড সিঙ্কের রক্ষণাবেক্ষণ চলছে। আপনার লোকাল ওভারটাইম ডেটা সম্পূর্ণ নিরাপদ আছে।",
      "hi" to "क्लाउड सिंक रखरखाव जारी है। आपका स्थानीय डेटा पूरी तरह सुरक्षित है।",
      "ta" to "கிளவுட் ஒத்திசைவு பராமரிப்பு நடைபெறுகிறது. உங்கள் உள்ளூர் தரவு பாதுகாப்பாக உள்ளது.",
      "ar" to "تتم حالياً صيانة المزامنة السحابية. جميع بياناتك المحلية آمنة تماماً.",
    )

    fun fromMap(data: Map<String, Any?>): RemoteFlagsConfig = RemoteFlagsConfig(
      adsEnabled = data["ads_enabled"] as? Boolean ?: true,
      bannerAdsEnabled = data["banner_ads_enabled"] as? Boolean ?: true,
      interstitialEnabled = data["interstitial_enabled"] as? Boolean ?: true,
      nativeAdsEnabled = data["native_ads_enabled"] as? Boolean ?: false,
      appOpenAdsEnabled = data["app_open_ads_enabled"] as? Boolean ?: false,
      rewardedAdsEnabled = data["rewarded_ads_enabled"] as? Boolean ?: false,
      adCrisisKillSwitch = data["ad_crisis_kill_switch"] as? Boolean ?: false,
      interstitialCooldownSec = (data["interstitial_cooldown_sec"] as? Number)?.toInt() ?: AdminConstants.DEFAULT_INTERSTITIAL_COOLDOWN_SEC,
      maxInterstitialsPerDay = (data["max_interstitials_per_day"] as? Number)?.toInt() ?: AdminConstants.DEFAULT_MAX_INTERSTITIALS_PER_DAY,
      maxInterstitialsPerSession = (data["max_interstitials_per_session"] as? Number)?.toInt() ?: AdminConstants.DEFAULT_MAX_INTERSTITIALS_PER_SESSION,
      coldStartWarmupSec = (data["cold_start_warmup_sec"] as? Number)?.toInt() ?: AdminConstants.DEFAULT_COLD_START_WARMUP_SEC,
      rewardedShieldMinutes = (data["rewarded_shield_minutes"] as? Number)?.toInt() ?: AdminConstants.DEFAULT_REWARDED_SHIELD_MIN,
      appOpenCooldownHours = (data["app_open_cooldown_hours"] as? Number)?.toInt() ?: 4,
      newUserAdGraceDays = (data["new_user_ad_grace_days"] as? Number)?.toInt() ?: AdminConstants.DEFAULT_NEW_USER_GRACE_DAYS,
      maintenanceModeEnabled = data["maintenance_mode_enabled"] as? Boolean ?: false,
      maintenanceBannerEnabled = data["maintenance_banner_enabled"] as? Boolean ?: false,
      maintenanceStartUtc = (data["maintenance_start_utc"] as? String).orEmpty(),
      maintenanceEndUtc = (data["maintenance_end_utc"] as? String).orEmpty(),
      maintenanceBannerTexts = SupportedLanguage.entries.associate {
        it.tag to (data["maintenance_banner_text_${it.tag}"] as? String).orEmpty()
      },
      featureCloudSyncEnabled = data["feature_cloud_sync_enabled"] as? Boolean ?: true,
      featurePdfExportEnabled = data["feature_pdf_export_enabled"] as? Boolean ?: true,
      featurePieceRateEnabled = data["feature_piece_rate_enabled"] as? Boolean ?: true,
      updatedAtEpochMs = (data["updated_at"] as? Timestamp)?.toDate()?.time
        ?: (data["updated_at_epoch_ms"] as? Number)?.toLong() ?: 0L,
      updatedBy = (data["updated_by"] as? String).orEmpty(),
    )

    fun fromJson(json: JSONObject): RemoteFlagsConfig = RemoteFlagsConfig(
      adsEnabled = json.optBoolean("ads_enabled", true),
      bannerAdsEnabled = json.optBoolean("banner_ads_enabled", true),
      interstitialEnabled = json.optBoolean("interstitial_enabled", true),
      nativeAdsEnabled = json.optBoolean("native_ads_enabled", false),
      appOpenAdsEnabled = json.optBoolean("app_open_ads_enabled", false),
      rewardedAdsEnabled = json.optBoolean("rewarded_ads_enabled", false),
      adCrisisKillSwitch = json.optBoolean("ad_crisis_kill_switch", false),
      interstitialCooldownSec = json.optInt("interstitial_cooldown_sec", AdminConstants.DEFAULT_INTERSTITIAL_COOLDOWN_SEC),
      maxInterstitialsPerDay = json.optInt("max_interstitials_per_day", AdminConstants.DEFAULT_MAX_INTERSTITIALS_PER_DAY),
      maxInterstitialsPerSession = json.optInt("max_interstitials_per_session", AdminConstants.DEFAULT_MAX_INTERSTITIALS_PER_SESSION),
      coldStartWarmupSec = json.optInt("cold_start_warmup_sec", AdminConstants.DEFAULT_COLD_START_WARMUP_SEC),
      rewardedShieldMinutes = json.optInt("rewarded_shield_minutes", AdminConstants.DEFAULT_REWARDED_SHIELD_MIN),
      appOpenCooldownHours = json.optInt("app_open_cooldown_hours", 4),
      newUserAdGraceDays = json.optInt("new_user_ad_grace_days", AdminConstants.DEFAULT_NEW_USER_GRACE_DAYS),
      maintenanceModeEnabled = json.optBoolean("maintenance_mode_enabled", false),
      maintenanceBannerEnabled = json.optBoolean("maintenance_banner_enabled", false),
      maintenanceStartUtc = json.optString("maintenance_start_utc"),
      maintenanceEndUtc = json.optString("maintenance_end_utc"),
      maintenanceBannerTexts = SupportedLanguage.entries.associate {
        it.tag to json.optString("maintenance_banner_text_${it.tag}")
      },
      featureCloudSyncEnabled = json.optBoolean("feature_cloud_sync_enabled", true),
      featurePdfExportEnabled = json.optBoolean("feature_pdf_export_enabled", true),
      featurePieceRateEnabled = json.optBoolean("feature_piece_rate_enabled", true),
      updatedAtEpochMs = json.optLong("updated_at_epoch_ms", 0L),
      updatedBy = json.optString("updated_by"),
    )
  }
}

enum class NoticeDisplayMode(val tag: String) {
  BANNER("banner"),
  DIALOG("dialog"),
  FULLSCREEN_BLOCKING("fullscreen_blocking");

  companion object {
    fun fromTag(tag: String?, fallbackDismissible: Boolean = true): NoticeDisplayMode =
      when (tag?.lowercase(java.util.Locale.US)?.trim()) {
        "banner" -> BANNER
        "dialog" -> DIALOG
        "fullscreen_blocking" -> FULLSCREEN_BLOCKING
        else -> if (!fallbackDismissible) DIALOG else BANNER
      }
  }
}

data class SyncManifest(
  val versionControlRev: Long = 0L,
  val remoteFlagsRev: Long = 0L,
  val inAppNoticesRev: Long = 0L,
  val supportLinksRev: Long = 0L,
  val domainPresetsRev: Long = 0L,
  val globalRev: Long = 0L,
  val updatedAtMs: Long = 0L,
  val updatedBy: String = "",
) {
  companion object {
    fun revisionKeyForDoc(docId: String): String = "${docId}_rev"

    fun fromMap(map: Map<String, Any?>): SyncManifest = SyncManifest(
      versionControlRev = (map["version_control_rev"] as? Number)?.toLong() ?: 0L,
      remoteFlagsRev = (map["remote_flags_rev"] as? Number)?.toLong() ?: 0L,
      inAppNoticesRev = (map["in_app_notices_rev"] as? Number)?.toLong() ?: 0L,
      supportLinksRev = (map["support_links_rev"] as? Number)?.toLong() ?: 0L,
      domainPresetsRev = (map["domain_presets_rev"] as? Number)?.toLong() ?: 0L,
      globalRev = (map["global_rev"] as? Number)?.toLong() ?: 0L,
      updatedAtMs = (map["updated_at_ms"] as? Number)?.toLong() ?: 0L,
      updatedBy = map["updated_by"] as? String ?: "",
    )

    fun incrementForDoc(current: SyncManifest, docId: String, nowMs: Long = System.currentTimeMillis(), actor: String = current.updatedBy): SyncManifest =
      when (docId) {
        AdminConstants.DOC_VERSION_CONTROL -> current.copy(versionControlRev = current.versionControlRev + 1L, globalRev = current.globalRev + 1L, updatedAtMs = nowMs, updatedBy = actor)
        AdminConstants.DOC_REMOTE_FLAGS -> current.copy(remoteFlagsRev = current.remoteFlagsRev + 1L, globalRev = current.globalRev + 1L, updatedAtMs = nowMs, updatedBy = actor)
        AdminConstants.DOC_IN_APP_NOTICES -> current.copy(inAppNoticesRev = current.inAppNoticesRev + 1L, globalRev = current.globalRev + 1L, updatedAtMs = nowMs, updatedBy = actor)
        AdminConstants.DOC_SUPPORT_LINKS -> current.copy(supportLinksRev = current.supportLinksRev + 1L, globalRev = current.globalRev + 1L, updatedAtMs = nowMs, updatedBy = actor)
        AdminConstants.DOC_DOMAIN_PRESETS -> current.copy(domainPresetsRev = current.domainPresetsRev + 1L, globalRev = current.globalRev + 1L, updatedAtMs = nowMs, updatedBy = actor)
        else -> current
      }

    val REQUIRED_REV_KEYS = listOf(
      "version_control_rev",
      "remote_flags_rev",
      "in_app_notices_rev",
      "support_links_rev",
      "domain_presets_rev",
      "global_rev",
    )

    fun buildMonotonicRepairMap(rawData: Map<String, Any?>, actorEmail: String, nowMs: Long = System.currentTimeMillis()): Map<String, Any> {
      fun safeInt(v: Any?): Long? = when (v) {
        is Long -> if (v >= 0L) v else null
        is Int -> if (v >= 0) v.toLong() else null
        is Short -> if (v >= 0) v.toLong() else null
        is Byte -> if (v >= 0) v.toLong() else null
        else -> null
      }
      val existingValidRevs = REQUIRED_REV_KEYS.mapNotNull { safeInt(rawData[it]) }
      val maxExisting = existingValidRevs.maxOrNull() ?: 0L
      val out = linkedMapOf<String, Any>()
      var maxAssignedDocRev = 0L
      for (key in REQUIRED_REV_KEYS.dropLast(1)) {
        val current = safeInt(rawData[key])
        val next = if (current != null && current >= 1L) current else (maxExisting + 1L)
        if (next > maxAssignedDocRev) maxAssignedDocRev = next
        out[key] = next
      }
      val currentGlobal = safeInt(rawData["global_rev"])
      out["global_rev"] = if (currentGlobal != null && currentGlobal >= maxAssignedDocRev && currentGlobal >= 1L) {
        currentGlobal
      } else {
        maxOf(currentGlobal ?: 0L, maxAssignedDocRev, maxExisting) + 1L
      }
      out["updated_at_ms"] = nowMs
      out["updated_by"] = actorEmail
      return out
    }
  }
}

enum class ContractCheckSeverity { OK, WARNING, ERROR }

data class ContractFieldCheck(
  val key: String,
  val actualType: String,
  val actualValue: String,
  val severity: ContractCheckSeverity,
  val note: String = "",
)

data class ContractInspectorReport(
  val checkedAtMs: Long,
  val manifestExists: Boolean,
  val manifestRawData: Map<String, Any?>,
  val manifestChecks: List<ContractFieldCheck>,
  val noticesJsonType: String,
  val noticesIssue: String?,
  val noticesActiveCountRaw: String,
  val noticesParsedCount: Int,
  val remoteFlagsChecks: List<ContractFieldCheck>,
  val hasManifestRepairNeeded: Boolean,
  val hasNoticesRepairNeeded: Boolean,
)

data class LegacyNoticesParseResult(
  val items: List<InAppNoticeItem>,
  val rawType: String,
  val warningMessage: String?,
)

data class InAppNoticeItem(
  val id: String = "notice_${System.currentTimeMillis()}",
  val severity: String = "info", // info, warning, critical
  val displayMode: String = NoticeDisplayMode.DIALOG.tag, // banner, dialog, fullscreen_blocking
  val enabled: Boolean = true,
  val dismissible: Boolean = true,
  val targetMinVersion: Int = 1,
  val targetMaxVersion: Int = AdminConstants.DEFAULT_NOTICE_MAX_VERSION,
  val startUtc: String = "",
  val endUtc: String = "",
  val titles: Map<String, String> = emptyMap(),
  val bodies: Map<String, String> = emptyMap(),
  val ctaLabel: String = "",
  val ctaUrl: String = "",
) {
  val resolvedDisplayMode: NoticeDisplayMode
    get() = NoticeDisplayMode.fromTag(displayMode, fallbackDismissible = dismissible)

  val effectiveDismissible: Boolean
    get() = if (resolvedDisplayMode == NoticeDisplayMode.FULLSCREEN_BLOCKING) false else dismissible

  fun toJson(): JSONObject = JSONObject().apply {
    put("id", id)
    put("severity", severity)
    put("display_mode", resolvedDisplayMode.tag)
    put("enabled", enabled)
    put("dismissible", effectiveDismissible)
    put("target_min_version", targetMinVersion)
    put("target_max_version", targetMaxVersion)
    put("start_utc", startUtc)
    put("end_utc", endUtc)
    put("titles", JSONObject(titles))
    put("bodies", JSONObject(bodies))
    put("cta_label", ctaLabel)
    put("cta_url", ctaUrl)
  }

  companion object {
    fun fromJson(obj: JSONObject): InAppNoticeItem {
      val titlesObj = obj.optJSONObject("titles") ?: JSONObject()
      val bodiesObj = obj.optJSONObject("bodies") ?: JSONObject()
      val rawDismissible = obj.optBoolean("dismissible", true)
      val rawMode = obj.optString("display_mode", "")
      val mode = NoticeDisplayMode.fromTag(rawMode.ifBlank { null }, fallbackDismissible = rawDismissible)
      return InAppNoticeItem(
        id = obj.optString("id", "notice_${System.currentTimeMillis()}"),
        severity = obj.optString("severity", "info"),
        displayMode = mode.tag,
        enabled = obj.optBoolean("enabled", true),
        dismissible = if (mode == NoticeDisplayMode.FULLSCREEN_BLOCKING) false else rawDismissible,
        targetMinVersion = obj.optInt("target_min_version", 1),
        targetMaxVersion = obj.optInt("target_max_version", AdminConstants.DEFAULT_NOTICE_MAX_VERSION),
        startUtc = obj.optString("start_utc"),
        endUtc = obj.optString("end_utc"),
        titles = SupportedLanguage.entries.associate { it.tag to titlesObj.optString(it.tag) },
        bodies = SupportedLanguage.entries.associate { it.tag to bodiesObj.optString(it.tag) },
        ctaLabel = obj.optString("cta_label"),
        ctaUrl = obj.optString("cta_url"),
      )
    }

    fun newNoticeId(): String = "notice_${System.currentTimeMillis()}"

    fun listToJsonString(items: List<InAppNoticeItem>): String =
      JSONArray().apply { items.take(AdminConstants.MAX_IN_APP_NOTICES).forEach { put(it.toJson()) } }.toString()

    fun listFromJsonString(raw: String): List<InAppNoticeItem> = runCatching {
      val arr = JSONArray(raw)
      buildList {
        for (i in 0 until arr.length()) add(fromJson(arr.getJSONObject(i)))
      }
    }.getOrDefault(emptyList())

    fun parseRawNoticesField(raw: Any?): LegacyNoticesParseResult {
      return when (raw) {
        null -> LegacyNoticesParseResult(emptyList(), "Missing/Null", null)
        is String -> {
          val trimmed = raw.trim()
          if (trimmed.isEmpty()) {
            LegacyNoticesParseResult(emptyList(), "String (empty)", null)
          } else {
            val parsed = runCatching {
              val arr = JSONArray(trimmed)
              buildList {
                for (i in 0 until arr.length()) add(fromJson(arr.getJSONObject(i)))
              }
            }
            if (parsed.isSuccess) {
              LegacyNoticesParseResult(parsed.getOrThrow(), "String", null)
            } else {
              LegacyNoticesParseResult(
                items = emptyList(),
                rawType = "String (corrupt JSON)",
                warningMessage = "notices_json contains invalid JSON. Main App treats it as empty. Repair & republish as valid JSON array string.",
              )
            }
          }
        }
        is List<*> -> {
          val recovered = raw.mapNotNull { entry ->
            when (entry) {
              is Map<*, *> -> runCatching { fromJson(JSONObject(entry)) }.getOrNull()
              is JSONObject -> runCatching { fromJson(entry) }.getOrNull()
              else -> null
            }
          }
          LegacyNoticesParseResult(
            items = recovered,
            rawType = "Array/List (${raw.size} items)",
            warningMessage = "Legacy broken format: notices_json is stored as a Firestore Array instead of a JSON String! Main App silently ignores it. Tap Repair to rewrite as String.",
          )
        }
        else -> LegacyNoticesParseResult(
          items = emptyList(),
          rawType = raw::class.java.simpleName.ifBlank { "Unknown" },
          warningMessage = "Unsupported Firestore type (${raw::class.java.simpleName}) for notices_json. Main App ignores it. Repair to rewrite as JSON String.",
        )
      }
    }
  }
}

@Keep
@IgnoreExtraProperties
data class SupportLinksConfig(
  val whatsappUrl: String = "",
  val telegramUrl: String = "",
  val facebookUrl: String = "",
  val youtubeUrl: String = "",
  val privacyPolicyUrl: String = "",
  val termsUrl: String = "",
  val faqUrl: String = "",
  val supportEmail: String = "",
  val updatedAtEpochMs: Long = 0L,
  val updatedBy: String = "",
) {
  fun toFlatComparableMap(): Map<String, String> = mapOf(
    "support_whatsapp_url" to whatsappUrl,
    "support_telegram_url" to telegramUrl,
    "facebook_page_url" to facebookUrl,
    "youtube_tutorial_url" to youtubeUrl,
    "privacy_policy_url" to privacyPolicyUrl,
    "terms_url" to termsUrl,
    "faq_url" to faqUrl,
    "support_email" to supportEmail,
  )

  fun toFirestoreMap(actorEmail: String): Map<String, Any> = buildMap {
    put("support_whatsapp_url", whatsappUrl.trim())
    put("support_telegram_url", telegramUrl.trim())
    put("facebook_page_url", facebookUrl.trim())
    put("youtube_tutorial_url", youtubeUrl.trim())
    put("privacy_policy_url", privacyPolicyUrl.trim())
    put("terms_url", termsUrl.trim())
    put("faq_url", faqUrl.trim())
    put("support_email", supportEmail.trim())
    put("updated_at", FieldValue.serverTimestamp())
    put("updated_by", actorEmail)
  }

  fun toJson(): JSONObject = JSONObject().apply {
    put("support_whatsapp_url", whatsappUrl)
    put("support_telegram_url", telegramUrl)
    put("facebook_page_url", facebookUrl)
    put("youtube_tutorial_url", youtubeUrl)
    put("privacy_policy_url", privacyPolicyUrl)
    put("terms_url", termsUrl)
    put("faq_url", faqUrl)
    put("support_email", supportEmail)
    put("updated_at_epoch_ms", updatedAtEpochMs)
    put("updated_by", updatedBy)
  }

  companion object {
    fun fromMap(data: Map<String, Any?>) = SupportLinksConfig(
      whatsappUrl = (data["support_whatsapp_url"] as? String).orEmpty(),
      telegramUrl = (data["support_telegram_url"] as? String).orEmpty(),
      facebookUrl = (data["facebook_page_url"] as? String).orEmpty(),
      youtubeUrl = (data["youtube_tutorial_url"] as? String).orEmpty(),
      privacyPolicyUrl = (data["privacy_policy_url"] as? String).orEmpty(),
      termsUrl = (data["terms_url"] as? String).orEmpty(),
      faqUrl = (data["faq_url"] as? String).orEmpty(),
      supportEmail = (data["support_email"] as? String).orEmpty(),
      updatedAtEpochMs = (data["updated_at"] as? Timestamp)?.toDate()?.time
        ?: (data["updated_at_epoch_ms"] as? Number)?.toLong() ?: 0L,
      updatedBy = (data["updated_by"] as? String).orEmpty(),
    )

    fun fromJson(json: JSONObject) = SupportLinksConfig(
      whatsappUrl = json.optString("support_whatsapp_url"),
      telegramUrl = json.optString("support_telegram_url"),
      facebookUrl = json.optString("facebook_page_url"),
      youtubeUrl = json.optString("youtube_tutorial_url"),
      privacyPolicyUrl = json.optString("privacy_policy_url"),
      termsUrl = json.optString("terms_url"),
      faqUrl = json.optString("faq_url"),
      supportEmail = json.optString("support_email"),
      updatedAtEpochMs = json.optLong("updated_at_epoch_ms", 0L),
      updatedBy = json.optString("updated_by"),
    )
  }
}

@Keep
@IgnoreExtraProperties
data class DomainPresetsConfig(
  val overtimeMultipliersCsv: String = "1.5, 2.0, 2.5",
  val defaultBackupReminderDays: Int = 7,
  val currencyDefaultsCsv: String = "BDT, INR, SAR, AED, MYR",
  val holidayNotesJson: String = "{\"BD\":\"Eid & National holidays\",\"SA\":\"Eid & Founding Day\"}",
  val updatedAtEpochMs: Long = 0L,
  val updatedBy: String = "",
) {
  fun toFlatComparableMap(): Map<String, String> = mapOf(
    "default_overtime_multipliers_csv" to overtimeMultipliersCsv,
    "default_backup_reminder_days" to defaultBackupReminderDays.toString(),
    "currency_defaults_csv" to currencyDefaultsCsv,
    "holiday_notes_json" to holidayNotesJson,
  )

  fun toFirestoreMap(actorEmail: String): Map<String, Any> = buildMap {
    put("default_overtime_multipliers_csv", overtimeMultipliersCsv.trim())
    put("default_backup_reminder_days", defaultBackupReminderDays.coerceIn(1, 90))
    put("currency_defaults_csv", currencyDefaultsCsv.trim())
    put("holiday_notes_json", holidayNotesJson.trim())
    put("updated_at", FieldValue.serverTimestamp())
    put("updated_by", actorEmail)
  }

  fun toJson(): JSONObject = JSONObject().apply {
    put("default_overtime_multipliers_csv", overtimeMultipliersCsv)
    put("default_backup_reminder_days", defaultBackupReminderDays)
    put("currency_defaults_csv", currencyDefaultsCsv)
    put("holiday_notes_json", holidayNotesJson)
    put("updated_at_epoch_ms", updatedAtEpochMs)
    put("updated_by", updatedBy)
  }

  companion object {
    fun fromMap(data: Map<String, Any?>) = DomainPresetsConfig(
      overtimeMultipliersCsv = (data["default_overtime_multipliers_csv"] as? String) ?: "1.5, 2.0, 2.5",
      defaultBackupReminderDays = (data["default_backup_reminder_days"] as? Number)?.toInt() ?: 7,
      currencyDefaultsCsv = (data["currency_defaults_csv"] as? String) ?: "BDT, INR, SAR, AED, MYR",
      holidayNotesJson = (data["holiday_notes_json"] as? String) ?: "{}",
      updatedAtEpochMs = (data["updated_at"] as? Timestamp)?.toDate()?.time
        ?: (data["updated_at_epoch_ms"] as? Number)?.toLong() ?: 0L,
      updatedBy = (data["updated_by"] as? String).orEmpty(),
    )

    fun fromJson(json: JSONObject) = DomainPresetsConfig(
      overtimeMultipliersCsv = json.optString("default_overtime_multipliers_csv", "1.5, 2.0, 2.5"),
      defaultBackupReminderDays = json.optInt("default_backup_reminder_days", 7),
      currencyDefaultsCsv = json.optString("currency_defaults_csv", "BDT, INR, SAR, AED, MYR"),
      holidayNotesJson = json.optString("holiday_notes_json", "{}"),
      updatedAtEpochMs = json.optLong("updated_at_epoch_ms", 0L),
      updatedBy = json.optString("updated_by"),
    )
  }
}

@Keep
@IgnoreExtraProperties
data class AnnouncementDraft(
  @DocumentId val id: String = "",
  val channelId: String = AdminConstants.FCM_CHANNEL_ID,
  val topic: String = "all_users",
  val deepLinkTarget: String = "home",
  val imageUrl: String = "",
  val status: String = "draft", // draft | ready
  val titles: Map<String, String> = SupportedLanguage.entries.associate { it.tag to "" },
  val bodies: Map<String, String> = SupportedLanguage.entries.associate { it.tag to "" },
  val createdAtEpochMs: Long = 0L,
  val updatedAtEpochMs: Long = 0L,
  val createdBy: String = "",
) {
  fun toFirestoreMap(actorEmail: String, isNew: Boolean): Map<String, Any> = buildMap {
    put("channel_id", AdminConstants.FCM_CHANNEL_ID)
    put("topic", topic)
    if (deepLinkTarget.isNotBlank()) put("deep_link_target", deepLinkTarget)
    if (imageUrl.isNotBlank()) put("image_url", imageUrl.trim())
    put("status", status)
    SupportedLanguage.entries.forEach { lang ->
      titles[lang.tag]?.trim()?.takeIf { it.isNotEmpty() }?.let { put("title_${lang.tag}", it) }
      bodies[lang.tag]?.trim()?.takeIf { it.isNotEmpty() }?.let { put("body_${lang.tag}", it) }
    }
    if (isNew) {
      put("created_at", FieldValue.serverTimestamp())
      put("created_by", actorEmail)
    }
    put("updated_at", FieldValue.serverTimestamp())
  }

  fun toConsolePayloadJson(lang: SupportedLanguage): String = JSONObject().apply {
    put("channel_id", AdminConstants.FCM_CHANNEL_ID)
    put("topic", topic)
    put("language", lang.tag)
    put("notification", JSONObject().apply {
      put("title", titles[lang.tag].orEmpty())
      put("body", bodies[lang.tag].orEmpty())
      if (imageUrl.isNotBlank()) put("image", imageUrl.trim())
    })
    put("data", JSONObject().apply {
      put("deep_link", deepLinkTarget)
      put("channel_id", AdminConstants.FCM_CHANNEL_ID)
      SupportedLanguage.entries.forEach { l ->
        put("title_${l.tag}", titles[l.tag].orEmpty())
        put("body_${l.tag}", bodies[l.tag].orEmpty())
      }
    })
  }.toString(2)

  companion object {
    fun fromMap(id: String, data: Map<String, Any?>): AnnouncementDraft = AnnouncementDraft(
      id = id,
      channelId = (data["channel_id"] as? String) ?: AdminConstants.FCM_CHANNEL_ID,
      topic = (data["topic"] as? String) ?: "all_users",
      deepLinkTarget = (data["deep_link_target"] as? String) ?: "home",
      imageUrl = (data["image_url"] as? String).orEmpty(),
      status = (data["status"] as? String) ?: "draft",
      titles = SupportedLanguage.entries.associate { it.tag to (data["title_${it.tag}"] as? String).orEmpty() },
      bodies = SupportedLanguage.entries.associate { it.tag to (data["body_${it.tag}"] as? String).orEmpty() },
      createdAtEpochMs = (data["created_at"] as? Timestamp)?.toDate()?.time ?: 0L,
      updatedAtEpochMs = (data["updated_at"] as? Timestamp)?.toDate()?.time ?: 0L,
      createdBy = (data["created_by"] as? String).orEmpty(),
    )
  }
}

@Keep
@IgnoreExtraProperties
data class MetricsSnapshot(
  @DocumentId val date: String = "",
  val totalInstalls: Int = 0,
  val dau: Int = 0,
  val mau: Int = 0,
  val uninstalls: Int = 0,
  val crashFreePercent: Double = 99.6,
  val cloudUsersCount: Int = 0,
  val releaseMarker: String = "",
  val notes: String = "",
  val updatedAtEpochMs: Long = 0L,
  val updatedBy: String = "",
) {
  val stickinessPercent: Double get() = if (mau > 0) (dau.toDouble() / mau.toDouble()) * 100.0 else 0.0
  val netGrowth: Int get() = totalInstalls - uninstalls

  fun toFirestoreMap(actorEmail: String): Map<String, Any> = buildMap {
    put("date", date)
    put("total_installs", totalInstalls.coerceAtLeast(0))
    put("dau", dau.coerceAtLeast(0))
    put("mau", mau.coerceAtLeast(0))
    put("uninstalls", uninstalls.coerceAtLeast(0))
    put("crash_free_percent", crashFreePercent.coerceIn(0.0, 100.0))
    put("cloud_users_count", cloudUsersCount.coerceAtLeast(0))
    if (releaseMarker.isNotBlank()) put("release_marker", releaseMarker.trim())
    if (notes.isNotBlank()) put("notes", notes.trim())
    put("updated_at", FieldValue.serverTimestamp())
    put("updated_by", actorEmail)
  }

  fun toJson(): JSONObject = JSONObject().apply {
    put("date", date)
    put("total_installs", totalInstalls)
    put("dau", dau)
    put("mau", mau)
    put("uninstalls", uninstalls)
    put("crash_free_percent", crashFreePercent)
    put("cloud_users_count", cloudUsersCount)
    put("release_marker", releaseMarker)
    put("notes", notes)
    put("updated_at_epoch_ms", updatedAtEpochMs)
    put("updated_by", updatedBy)
  }

  companion object {
    fun fromMap(id: String, data: Map<String, Any?>) = MetricsSnapshot(
      date = (data["date"] as? String) ?: id,
      totalInstalls = (data["total_installs"] as? Number)?.toInt() ?: 0,
      dau = (data["dau"] as? Number)?.toInt() ?: 0,
      mau = (data["mau"] as? Number)?.toInt() ?: 0,
      uninstalls = (data["uninstalls"] as? Number)?.toInt() ?: 0,
      crashFreePercent = (data["crash_free_percent"] as? Number)?.toDouble() ?: 0.0,
      cloudUsersCount = (data["cloud_users_count"] as? Number)?.toInt() ?: 0,
      releaseMarker = (data["release_marker"] as? String).orEmpty(),
      notes = (data["notes"] as? String).orEmpty(),
      updatedAtEpochMs = (data["updated_at"] as? Timestamp)?.toDate()?.time
        ?: (data["updated_at_epoch_ms"] as? Number)?.toLong() ?: 0L,
      updatedBy = (data["updated_by"] as? String).orEmpty(),
    )

    fun fromJson(obj: JSONObject) = MetricsSnapshot(
      date = obj.optString("date"),
      totalInstalls = obj.optInt("total_installs", 0),
      dau = obj.optInt("dau", 0),
      mau = obj.optInt("mau", 0),
      uninstalls = obj.optInt("uninstalls", 0),
      crashFreePercent = obj.optDouble("crash_free_percent", 0.0),
      cloudUsersCount = obj.optInt("cloud_users_count", 0),
      releaseMarker = obj.optString("release_marker"),
      notes = obj.optString("notes"),
      updatedAtEpochMs = obj.optLong("updated_at_epoch_ms", 0L),
      updatedBy = obj.optString("updated_by"),
    )
  }
}

@Keep
@IgnoreExtraProperties
data class ConfigHistoryEntry(
  @DocumentId val id: String = "",
  val targetPath: String = "",
  val actorEmail: String = "",
  val summary: String = "",
  val snapshotJson: String = "{}",
  val createdAtEpochMs: Long = 0L,
) {
  companion object {
    fun fromMap(id: String, data: Map<String, Any?>) = ConfigHistoryEntry(
      id = id,
      targetPath = (data["target_path"] as? String).orEmpty(),
      actorEmail = (data["actor_email"] as? String).orEmpty(),
      summary = (data["summary"] as? String).orEmpty(),
      snapshotJson = (data["snapshot_json"] as? String) ?: "{}",
      createdAtEpochMs = (data["created_at"] as? Timestamp)?.toDate()?.time ?: 0L,
    )
  }
}

@Keep
@IgnoreExtraProperties
data class AuditLogEntry(
  @DocumentId val id: String = "",
  val action: String = "",
  val targetPath: String = "",
  val actorEmail: String = "",
  val actorUid: String = "",
  val actorRole: String = "",
  val summary: String = "",
  val changedFields: String = "",
  val diffSummary: String = "",
  val createdAtEpochMs: Long = 0L,
) {
  companion object {
    fun fromMap(id: String, data: Map<String, Any?>) = AuditLogEntry(
      id = id,
      action = (data["action"] as? String).orEmpty(),
      targetPath = (data["target_path"] as? String).orEmpty(),
      actorEmail = (data["actor_email"] as? String).orEmpty(),
      actorUid = (data["actor_uid"] as? String).orEmpty(),
      actorRole = (data["actor_role"] as? String).orEmpty(),
      summary = (data["summary"] as? String).orEmpty(),
      changedFields = (data["changed_fields"] as? String).orEmpty(),
      diffSummary = (data["diff_summary"] as? String).orEmpty(),
      createdAtEpochMs = (data["created_at"] as? Timestamp)?.toDate()?.time ?: 0L,
    )
  }
}

data class FieldDiff(
  val field: String,
  val oldValue: String,
  val newValue: String,
)

data class SparkQuotaState(
  val utcDate: String = "",
  val reads: Long = 0L,
  val writes: Long = 0L,
  val deletes: Long = 0L,
) {
  val readRatio: Float get() = (reads.toFloat() / AdminConstants.SPARK_DAILY_READ_LIMIT).coerceIn(0f, 1f)
  val writeRatio: Float get() = (writes.toFloat() / AdminConstants.SPARK_DAILY_WRITE_LIMIT).coerceIn(0f, 1f)
  val deleteRatio: Float get() = (deletes.toFloat() / AdminConstants.SPARK_DAILY_DELETE_LIMIT).coerceIn(0f, 1f)
  val maxRatio: Float get() = maxOf(readRatio, writeRatio, deleteRatio)
}

data class CachedEntry<T>(
  val value: T,
  val fetchedAtEpochMs: Long,
)

@Keep
@IgnoreExtraProperties
data class AppLockConfig(
  val lockEnabled: Boolean = false,
  val pinLength: Int = 6, // 4 or 6
  val pinHash: String = "",
  val pinSalt: String = "",
  val biometricEnabled: Boolean = false,
  val failedAttempts: Int = 0,
  val lockedUntilMs: Long = 0L,
  val updatedAtEpochMs: Long = 0L,
) {
  fun toFirestoreMap(): Map<String, Any> = mapOf(
    "lock_enabled" to lockEnabled,
    "pin_length" to if (pinLength == 4) 4 else 6,
    "pin_hash" to pinHash,
    "pin_salt" to pinSalt,
    "biometric_enabled" to biometricEnabled,
    "failed_attempts" to failedAttempts.coerceAtLeast(0),
    "locked_until_ms" to lockedUntilMs.coerceAtLeast(0L),
    "updated_at" to FieldValue.serverTimestamp(),
  )

  fun toJson(): JSONObject = JSONObject().apply {
    put("lock_enabled", lockEnabled)
    put("pin_length", pinLength)
    put("pin_hash", pinHash)
    put("pin_salt", pinSalt)
    put("biometric_enabled", biometricEnabled)
    put("failed_attempts", failedAttempts)
    put("locked_until_ms", lockedUntilMs)
    put("updated_at_epoch_ms", updatedAtEpochMs)
  }

  companion object {
    fun fromMap(data: Map<String, Any?>) = AppLockConfig(
      lockEnabled = data["lock_enabled"] as? Boolean ?: false,
      pinLength = ((data["pin_length"] as? Number)?.toInt() ?: 6).let { if (it == 4) 4 else 6 },
      pinHash = (data["pin_hash"] as? String).orEmpty(),
      pinSalt = (data["pin_salt"] as? String).orEmpty(),
      biometricEnabled = data["biometric_enabled"] as? Boolean ?: false,
      failedAttempts = (data["failed_attempts"] as? Number)?.toInt() ?: 0,
      lockedUntilMs = (data["locked_until_ms"] as? Number)?.toLong() ?: 0L,
      updatedAtEpochMs = (data["updated_at"] as? Timestamp)?.toDate()?.time ?: 0L,
    )

    fun fromJson(json: JSONObject) = AppLockConfig(
      lockEnabled = json.optBoolean("lock_enabled", false),
      pinLength = json.optInt("pin_length", 6).let { if (it == 4) 4 else 6 },
      pinHash = json.optString("pin_hash"),
      pinSalt = json.optString("pin_salt"),
      biometricEnabled = json.optBoolean("biometric_enabled", false),
      failedAttempts = json.optInt("failed_attempts", 0),
      lockedUntilMs = json.optLong("locked_until_ms", 0L),
      updatedAtEpochMs = json.optLong("updated_at_epoch_ms", 0L),
    )
  }
}
