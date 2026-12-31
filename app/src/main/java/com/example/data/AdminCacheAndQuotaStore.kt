package com.example.data

import android.content.Context
import com.example.core.AdminConstants
import com.example.core.AppLanguageMode
import com.example.core.AppLocaleHelper
import com.example.core.CsvAndBackupHelper
import com.example.core.WorldTimeHelper
import com.example.model.AdminMemberProfile
import com.example.model.AppLockConfig
import com.example.model.CachedEntry
import com.example.model.DomainPresetsConfig
import com.example.model.InAppNoticeItem
import com.example.model.MetricsSnapshot
import com.example.model.RemoteFlagsConfig
import com.example.model.SparkQuotaState
import com.example.model.SupportLinksConfig
import com.example.model.VersionControlConfig
import com.example.ui.theme.ThemeMode
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import org.json.JSONArray
import org.json.JSONObject

class AdminCacheAndQuotaStore(context: Context) {
  private val appContext = context.applicationContext
  private val prefs = appContext.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)

  private val _quota = MutableStateFlow(loadQuota())
  val quota: StateFlow<SparkQuotaState> = _quota.asStateFlow()

  private val _cacheTtlMinutes = MutableStateFlow(
    prefs.getInt(KEY_TTL_MIN, AdminConstants.DEFAULT_CACHE_TTL_MIN)
      .takeIf { it in AdminConstants.CACHE_TTL_OPTIONS_MIN } ?: AdminConstants.DEFAULT_CACHE_TTL_MIN,
  )
  val cacheTtlMinutes: StateFlow<Int> = _cacheTtlMinutes.asStateFlow()

  private val _themeMode = MutableStateFlow(
    ThemeMode.entries.firstOrNull { it.name == prefs.getString(KEY_THEME_MODE, null) } ?: ThemeMode.SYSTEM,
  )
  val themeMode: StateFlow<ThemeMode> = _themeMode.asStateFlow()

  private val _languageMode = MutableStateFlow(AppLocaleHelper.readSavedMode(appContext))
  val languageMode: StateFlow<AppLanguageMode> = _languageMode.asStateFlow()

  private val _safeModeEnabled = MutableStateFlow(prefs.getBoolean(KEY_SAFE_MODE, false))
  val safeModeEnabled: StateFlow<Boolean> = _safeModeEnabled.asStateFlow()

  private val _deviceLockEnabled = MutableStateFlow(prefs.getBoolean(KEY_DEVICE_LOCK, false))
  val deviceLockEnabled: StateFlow<Boolean> = _deviceLockEnabled.asStateFlow()

  private val _preferredTimezoneId = MutableStateFlow(
    WorldTimeHelper.normalizeTimezoneId(prefs.getString(KEY_PREFERRED_TIMEZONE, WorldTimeHelper.DEFAULT_TIMEZONE_ID)),
  )
  val preferredTimezoneId: StateFlow<String> = _preferredTimezoneId.asStateFlow()

  private val _defaultDurationMinutes = MutableStateFlow(
    WorldTimeHelper.clampDurationMinutes(prefs.getInt(KEY_DEFAULT_DURATION_MIN, WorldTimeHelper.DEFAULT_WINDOW_MINUTES)),
  )
  val defaultDurationMinutes: StateFlow<Int> = _defaultDurationMinutes.asStateFlow()

  fun setCacheTtlMinutes(minutes: Int) {
    val valid = if (minutes in AdminConstants.CACHE_TTL_OPTIONS_MIN) minutes else AdminConstants.DEFAULT_CACHE_TTL_MIN
    prefs.edit().putInt(KEY_TTL_MIN, valid).apply()
    _cacheTtlMinutes.value = valid
  }

  fun setThemeMode(mode: ThemeMode) {
    prefs.edit().putString(KEY_THEME_MODE, mode.name).apply()
    _themeMode.value = mode
  }

  fun setLanguageMode(mode: AppLanguageMode) {
    prefs.edit().putString(AppLocaleHelper.KEY_APP_LANGUAGE, mode.name).apply()
    _languageMode.value = mode
    AppLocaleHelper.syncPlatformLocaleIfSupported(appContext, mode)
  }

  fun setSafeModeEnabled(enabled: Boolean) {
    prefs.edit().putBoolean(KEY_SAFE_MODE, enabled).apply()
    _safeModeEnabled.value = enabled
  }

  fun setDeviceLockEnabled(enabled: Boolean) {
    prefs.edit().putBoolean(KEY_DEVICE_LOCK, enabled).apply()
    _deviceLockEnabled.value = enabled
  }

  fun setPreferredTimezoneId(tzId: String) {
    val clean = WorldTimeHelper.normalizeTimezoneId(tzId)
    prefs.edit().putString(KEY_PREFERRED_TIMEZONE, clean).apply()
    _preferredTimezoneId.value = clean
  }

  fun setDefaultDurationMinutes(minutes: Int) {
    val clean = WorldTimeHelper.clampDurationMinutes(minutes)
    prefs.edit().putInt(KEY_DEFAULT_DURATION_MIN, clean).apply()
    _defaultDurationMinutes.value = clean
  }

  fun isCacheFresh(fetchedAtEpochMs: Long, nowMs: Long = System.currentTimeMillis()): Boolean {
    if (fetchedAtEpochMs <= 0L) return false
    val ttlMs = _cacheTtlMinutes.value * 60_000L
    return (nowMs - fetchedAtEpochMs) < ttlMs
  }

  private fun loadQuota(): SparkQuotaState {
    val today = CsvAndBackupHelper.utcDateToday()
    val storedDate = prefs.getString(KEY_QUOTA_DATE, "")
    return if (storedDate == today) {
      SparkQuotaState(
        utcDate = today,
        reads = prefs.getLong(KEY_QUOTA_READS, 0L),
        writes = prefs.getLong(KEY_QUOTA_WRITES, 0L),
        deletes = prefs.getLong(KEY_QUOTA_DELETES, 0L),
      )
    } else {
      SparkQuotaState(utcDate = today, reads = 0L, writes = 0L, deletes = 0L)
    }
  }

  fun recordReads(count: Long = 1L) = mutateQuota(readsDelta = count)
  fun recordWrites(count: Long = 1L) = mutateQuota(writesDelta = count)
  fun recordDeletes(count: Long = 1L) = mutateQuota(deletesDelta = count)

  private fun mutateQuota(readsDelta: Long = 0L, writesDelta: Long = 0L, deletesDelta: Long = 0L) {
    val current = loadQuota()
    val updated = current.copy(
      reads = (current.reads + readsDelta).coerceAtLeast(0L),
      writes = (current.writes + writesDelta).coerceAtLeast(0L),
      deletes = (current.deletes + deletesDelta).coerceAtLeast(0L),
    )
    prefs.edit()
      .putString(KEY_QUOTA_DATE, updated.utcDate)
      .putLong(KEY_QUOTA_READS, updated.reads)
      .putLong(KEY_QUOTA_WRITES, updated.writes)
      .putLong(KEY_QUOTA_DELETES, updated.deletes)
      .apply()
    _quota.value = updated
  }

  fun saveUsersCount(count: Long) {
    val now = System.currentTimeMillis()
    prefs.edit()
      .putLong(KEY_USERS_COUNT, count)
      .putLong(KEY_USERS_COUNT_TS, now)
      .apply()
  }

  fun readUsersCount(): CachedEntry<Long>? {
    val ts = prefs.getLong(KEY_USERS_COUNT_TS, 0L)
    if (ts <= 0L) return null
    return CachedEntry(prefs.getLong(KEY_USERS_COUNT, 0L), ts)
  }

  fun saveVersionControl(config: VersionControlConfig) =
    putJson(KEY_VERSION_CONTROL, config.toJson().toString())

  fun readVersionControl(): CachedEntry<VersionControlConfig>? =
    getJson(KEY_VERSION_CONTROL) { VersionControlConfig.fromJson(JSONObject(it)) }

  fun saveRemoteFlags(config: RemoteFlagsConfig) =
    putJson(KEY_REMOTE_FLAGS, config.toJson().toString())

  fun readRemoteFlags(): CachedEntry<RemoteFlagsConfig>? =
    getJson(KEY_REMOTE_FLAGS) { RemoteFlagsConfig.fromJson(JSONObject(it)) }

  fun saveInAppNotices(items: List<InAppNoticeItem>) =
    putJson(KEY_IN_APP_NOTICES, InAppNoticeItem.listToJsonString(items))

  fun readInAppNotices(): CachedEntry<List<InAppNoticeItem>>? =
    getJson(KEY_IN_APP_NOTICES) { InAppNoticeItem.listFromJsonString(it) }

  fun saveSupportLinks(config: SupportLinksConfig) =
    putJson(KEY_SUPPORT_LINKS, config.toJson().toString())

  fun readSupportLinks(): CachedEntry<SupportLinksConfig>? =
    getJson(KEY_SUPPORT_LINKS) { SupportLinksConfig.fromJson(JSONObject(it)) }

  fun saveDomainPresets(config: DomainPresetsConfig) =
    putJson(KEY_DOMAIN_PRESETS, config.toJson().toString())

  fun readDomainPresets(): CachedEntry<DomainPresetsConfig>? =
    getJson(KEY_DOMAIN_PRESETS) { DomainPresetsConfig.fromJson(JSONObject(it)) }

  fun saveSnapshots(items: List<MetricsSnapshot>) {
    val arr = JSONArray().apply { items.forEach { put(it.toJson()) } }
    putJson(KEY_SNAPSHOTS, arr.toString())
  }

  fun readSnapshots(): CachedEntry<List<MetricsSnapshot>>? =
    getJson(KEY_SNAPSHOTS) { raw ->
      val arr = JSONArray(raw)
      buildList {
        for (i in 0 until arr.length()) add(MetricsSnapshot.fromJson(arr.getJSONObject(i)))
      }
    }

  fun saveAppLockConfig(config: AppLockConfig) {
    putJson(KEY_APP_LOCK, config.toJson().toString())
  }

  fun readAppLockConfig(): AppLockConfig? =
    getJson(KEY_APP_LOCK) { AppLockConfig.fromJson(JSONObject(it)) }?.value

  fun clearAppLockConfig() {
    prefs.edit().remove(KEY_APP_LOCK).remove("${KEY_APP_LOCK}_ts").apply()
  }

  fun setLastBackgroundAtMs(ms: Long) {
    prefs.edit().putLong(KEY_LAST_BG_MS, ms).apply()
  }

  fun getLastBackgroundAtMs(): Long = prefs.getLong(KEY_LAST_BG_MS, 0L)

  fun saveCurrentMemberProfile(profile: AdminMemberProfile) {
    putJson(KEY_MEMBER_PROFILE, profile.toJson().toString())
  }

  fun readCurrentMemberProfile(): CachedEntry<AdminMemberProfile>? =
    getJson(KEY_MEMBER_PROFILE) { AdminMemberProfile.fromJson(JSONObject(it)) }

  fun clearCurrentMemberProfile() {
    prefs.edit().remove(KEY_MEMBER_PROFILE).remove("${KEY_MEMBER_PROFILE}_ts").apply()
  }

  fun clearAllCache() {
    prefs.edit()
      .remove(KEY_USERS_COUNT).remove(KEY_USERS_COUNT_TS)
      .remove(KEY_VERSION_CONTROL).remove("${KEY_VERSION_CONTROL}_ts")
      .remove(KEY_REMOTE_FLAGS).remove("${KEY_REMOTE_FLAGS}_ts")
      .remove(KEY_IN_APP_NOTICES).remove("${KEY_IN_APP_NOTICES}_ts")
      .remove(KEY_SUPPORT_LINKS).remove("${KEY_SUPPORT_LINKS}_ts")
      .remove(KEY_DOMAIN_PRESETS).remove("${KEY_DOMAIN_PRESETS}_ts")
      .remove(KEY_SNAPSHOTS).remove("${KEY_SNAPSHOTS}_ts")
      .apply()
  }

  fun cacheStatsSummary(): String {
    val keys = listOf(
      "Users" to prefs.getLong(KEY_USERS_COUNT_TS, 0L),
      "Version" to prefs.getLong("${KEY_VERSION_CONTROL}_ts", 0L),
      "Flags" to prefs.getLong("${KEY_REMOTE_FLAGS}_ts", 0L),
      "Snapshots" to prefs.getLong("${KEY_SNAPSHOTS}_ts", 0L),
    )
    return keys.joinToString(" · ") { (name, ts) ->
      "$name: ${CsvAndBackupHelper.formatRelativeAge(ts)}"
    }
  }

  private fun putJson(key: String, json: String) {
    prefs.edit()
      .putString(key, json)
      .putLong("${key}_ts", System.currentTimeMillis())
      .apply()
  }

  private fun <T> getJson(key: String, parser: (String) -> T): CachedEntry<T>? {
    val raw = prefs.getString(key, null) ?: return null
    val ts = prefs.getLong("${key}_ts", 0L)
    if (ts <= 0L) return null
    return runCatching { CachedEntry(parser(raw), ts) }.getOrNull()
  }

  companion object {
    private const val PREFS_NAME = "ot_admin_read_saver_prefs"
    private const val KEY_TTL_MIN = "cache_ttl_minutes"
    private const val KEY_THEME_MODE = "theme_mode"
    private const val KEY_SAFE_MODE = "safe_mode_enabled"
    private const val KEY_DEVICE_LOCK = "device_lock_enabled"
    private const val KEY_PREFERRED_TIMEZONE = "preferred_timezone_id"
    private const val KEY_DEFAULT_DURATION_MIN = "default_window_duration_min"
    private const val KEY_QUOTA_DATE = "spark_quota_utc_date"
    private const val KEY_QUOTA_READS = "spark_quota_reads"
    private const val KEY_QUOTA_WRITES = "spark_quota_writes"
    private const val KEY_QUOTA_DELETES = "spark_quota_deletes"
    private const val KEY_USERS_COUNT = "cache_users_count"
    private const val KEY_USERS_COUNT_TS = "cache_users_count_ts"
    private const val KEY_VERSION_CONTROL = "cache_version_control"
    private const val KEY_REMOTE_FLAGS = "cache_remote_flags"
    private const val KEY_IN_APP_NOTICES = "cache_in_app_notices"
    private const val KEY_SUPPORT_LINKS = "cache_support_links"
    private const val KEY_DOMAIN_PRESETS = "cache_domain_presets"
    private const val KEY_SNAPSHOTS = "cache_metrics_snapshots"
    private const val KEY_APP_LOCK = "cache_app_lock_config"
    private const val KEY_LAST_BG_MS = "app_lock_last_bg_ms"
    private const val KEY_MEMBER_PROFILE = "cache_member_profile"
  }
}
