package com.example.core

import com.example.model.DomainPresetsConfig
import com.example.model.FieldDiff
import com.example.model.InAppNoticeItem
import com.example.model.MetricsSnapshot
import com.example.model.RemoteFlagsConfig
import com.example.model.SupportLinksConfig
import com.example.model.VersionControlConfig
import org.json.JSONArray
import org.json.JSONObject
import java.net.URI
import java.security.MessageDigest
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import java.util.TimeZone

object DiffEngine {
  fun computeDiff(oldMap: Map<String, String>, newMap: Map<String, String>): List<FieldDiff> {
    val keys = (oldMap.keys + newMap.keys).toSortedSet()
    return keys.mapNotNull { key ->
      val oldVal = oldMap[key].orEmpty()
      val newVal = newMap[key].orEmpty()
      if (oldVal != newVal) FieldDiff(field = key, oldValue = oldVal, newValue = newVal) else null
    }
  }

  fun formatDiffSummary(diffs: List<FieldDiff>, maxLen: Int = 3800): String {
    if (diffs.isEmpty()) return "No field changes"
    val joined = diffs.joinToString("\n") { "${it.field}: \"${it.oldValue}\" -> \"${it.newValue}\"" }
    return if (joined.length > maxLen) joined.take(maxLen - 3) + "..." else joined
  }

  fun formatChangedFields(diffs: List<FieldDiff>, maxLen: Int = 950): String {
    val joined = diffs.joinToString(", ") { it.field }
    return if (joined.length > maxLen) joined.take(maxLen - 3) + "..." else joined
  }
}

object PreFlightValidator {
  private val dateRegex = Regex("^\\d{4}-\\d{2}-\\d{2}$")
  private val isoUtcRegex = Regex("^\\d{4}-\\d{2}-\\d{2}T\\d{2}:\\d{2}:\\d{2}Z$")
  private val emailRegex = Regex("^[A-Za-z0-9._%+-]+@[A-Za-z0-9.-]+\\.[A-Za-z]{2,}$")
  private val validSeverities = setOf("info", "warning", "critical")

  fun validateHttpsUrl(url: String, allowEmpty: Boolean = true): String? {
    val trimmed = url.trim()
    if (trimmed.isEmpty()) return if (allowEmpty) null else "URL is required."
    if (!trimmed.startsWith("https://")) return "URL must start with https://"
    if (trimmed.length > 500) return "URL must be 500 characters or fewer."
    val parsed = runCatching { URI(trimmed) }.getOrNull()
    val host = parsed?.host
    if (parsed == null || parsed.scheme?.lowercase(Locale.US) != "https" || host.isNullOrBlank()) {
      return "URL must include a valid host (e.g. https://example.com)."
    }
    return null
  }

  fun validateStoreOrHttpsUrl(url: String, allowEmpty: Boolean = true): String? {
    val trimmed = url.trim()
    if (trimmed.isEmpty()) return if (allowEmpty) null else "URL is required."
    if (trimmed.length > 500) return "URL must be 500 characters or fewer."
    return when {
      trimmed.startsWith("https://") -> validateHttpsUrl(trimmed, allowEmpty = false)
      trimmed.startsWith("market://") -> {
        val parsed = runCatching { URI(trimmed) }.getOrNull()
        val hasTarget = parsed != null && (!parsed.host.isNullOrBlank() || !parsed.rawSchemeSpecificPart.isNullOrBlank())
        if (!hasTarget) "market:// URL must include a valid target." else null
      }
      else -> "URL must start with https:// or market://"
    }
  }

  fun validateEmail(email: String, allowEmpty: Boolean = true): String? {
    val trimmed = email.trim()
    if (trimmed.isEmpty()) return if (allowEmpty) null else "Email is required."
    if (trimmed.length > AdminConstants.MAX_EMAIL_LENGTH) {
      return "Support email must be ${AdminConstants.MAX_EMAIL_LENGTH} characters or fewer."
    }
    if (!emailRegex.matches(trimmed)) return "Support email format is invalid."
    return null
  }

  private fun parseStrictIsoUtc(raw: String): Date? {
    val trimmed = raw.trim()
    if (!isoUtcRegex.matches(trimmed)) return null
    val sdf = SimpleDateFormat("yyyy-MM-dd'T'HH:mm:ss'Z'", Locale.US).apply {
      timeZone = TimeZone.getTimeZone("UTC")
      isLenient = false
    }
    return runCatching { sdf.parse(trimmed) }.getOrNull()
  }

  fun validateUtcWindow(label: String, startUtc: String, endUtc: String): List<String> = buildList {
    val startTrim = startUtc.trim()
    val endTrim = endUtc.trim()
    val startDate = if (startTrim.isNotEmpty()) {
      parseStrictIsoUtc(startTrim).also {
        if (it == null) add("$label start_utc must match yyyy-MM-dd'T'HH:mm:ss'Z'.")
      }
    } else null
    val endDate = if (endTrim.isNotEmpty()) {
      parseStrictIsoUtc(endTrim).also {
        if (it == null) add("$label end_utc must match yyyy-MM-dd'T'HH:mm:ss'Z'.")
      }
    } else null
    if (startDate != null && endDate != null && startDate.after(endDate)) {
      add("$label start_utc must be before or equal to end_utc.")
    }
  }

  fun validateVersionControl(cfg: VersionControlConfig): List<String> = buildList {
    if (cfg.minVersionCode < 1 || cfg.minVersionCode > 10_000) {
      add("min_version_code must be between 1 and 10000.")
    }
    if (cfg.latestVersionCode < cfg.minVersionCode) {
      add("latest_version_code must be >= min_version_code.")
    }
    validateStoreOrHttpsUrl(cfg.updateUrl, allowEmpty = true)?.let { add("update_url: $it") }
    validateStoreOrHttpsUrl(cfg.playStoreUrl, allowEmpty = true)?.let { add("play_store_url: $it") }
    if (cfg.forceUpdate && cfg.titles["en"].isNullOrBlank()) {
      add("Provide an English update title before enabling force_update.")
    }
    if (cfg.reviewPromptMinSessions < 1 || cfg.reviewPromptMinSessions > 500) {
      add("review_prompt_min_sessions must be 1–500.")
    }
    if (cfg.reviewPromptCooldownDays < 1 || cfg.reviewPromptCooldownDays > 365) {
      add("review_prompt_cooldown_days must be 1–365.")
    }
  }

  fun validateRemoteFlags(cfg: RemoteFlagsConfig): List<String> = buildList {
    if (cfg.interstitialCooldownSec !in AdminConstants.MIN_INTERSTITIAL_COOLDOWN_SEC..AdminConstants.MAX_INTERSTITIAL_COOLDOWN_SEC) {
      add("interstitial_cooldown_sec must be between ${AdminConstants.MIN_INTERSTITIAL_COOLDOWN_SEC} and ${AdminConstants.MAX_INTERSTITIAL_COOLDOWN_SEC} seconds.")
    }
    if (cfg.maxInterstitialsPerDay !in 0..AdminConstants.MAX_INTERSTITIALS_PER_DAY_CAP) {
      add("max_interstitials_per_day must be 0–${AdminConstants.MAX_INTERSTITIALS_PER_DAY_CAP}.")
    }
    if (cfg.maxInterstitialsPerSession !in 0..AdminConstants.MAX_INTERSTITIALS_PER_SESSION_CAP) {
      add("max_interstitials_per_session must be 0–${AdminConstants.MAX_INTERSTITIALS_PER_SESSION_CAP}.")
    }
    if (cfg.coldStartWarmupSec !in 0..AdminConstants.MAX_COLD_START_WARMUP_SEC) {
      add("cold_start_warmup_sec must be 0–${AdminConstants.MAX_COLD_START_WARMUP_SEC} seconds.")
    }
    if (cfg.rewardedShieldMinutes !in 0..AdminConstants.MAX_REWARDED_SHIELD_MIN) {
      add("rewarded_shield_minutes must be 0–${AdminConstants.MAX_REWARDED_SHIELD_MIN} minutes.")
    }
    if (cfg.appOpenCooldownHours !in 1..72) {
      add("app_open_cooldown_hours must be 1–72 hours.")
    }
    if (cfg.newUserAdGraceDays !in 0..AdminConstants.MAX_NEW_USER_GRACE_DAYS) {
      add("new_user_ad_grace_days must be 0–${AdminConstants.MAX_NEW_USER_GRACE_DAYS} days.")
    }
    if (cfg.maintenanceBannerEnabled && cfg.maintenanceBannerTexts["en"].isNullOrBlank()) {
      add("Add English maintenance banner text when enabling the banner.")
    }
    addAll(validateUtcWindow("Maintenance", cfg.maintenanceStartUtc, cfg.maintenanceEndUtc))
  }

  fun validateInAppNotices(items: List<InAppNoticeItem>): List<String> = buildList {
    if (items.size > AdminConstants.MAX_IN_APP_NOTICES) {
      add("Maximum ${AdminConstants.MAX_IN_APP_NOTICES} in-app notices allowed (found ${items.size}).")
    }
    val seenIds = mutableSetOf<String>()
    items.forEachIndexed { idx, item ->
      val label = "Notice #${idx + 1}"
      val idTrim = item.id.trim()
      if (idTrim.isEmpty()) {
        add("$label: id cannot be empty.")
      } else if (!seenIds.add(idTrim)) {
        add("$label: duplicate notice id '$idTrim'.")
      }
      if (item.severity !in validSeverities) {
        add("$label: severity must be info, warning, or critical.")
      }
      if (item.displayMode !in setOf("banner", "dialog", "fullscreen_blocking")) {
        add("$label: display_mode must be banner, dialog, or fullscreen_blocking.")
      }
      if (item.displayMode == "fullscreen_blocking" && item.dismissible) {
        add("$label: fullscreen_blocking notice must have dismissible = false.")
      }
      if (item.targetMinVersion < 1) {
        add("$label: target_min_version must be >= 1.")
      }
      if (item.targetMaxVersion < item.targetMinVersion) {
        add("$label: target_max_version (${item.targetMaxVersion}) must be >= target_min_version (${item.targetMinVersion}).")
      }
      val hasAnyText = item.titles.values.any { it.isNotBlank() } || item.bodies.values.any { it.isNotBlank() }
      if (!hasAnyText) {
        add("$label: provide at least one non-blank title or body (Main App hides empty notices).")
      }
      validateHttpsUrl(item.ctaUrl, allowEmpty = true)?.let { add("$label cta_url: $it") }
      addAll(validateUtcWindow(label, item.startUtc, item.endUtc))
    }
    runCatching { JSONArray(InAppNoticeItem.listToJsonString(items)) }
      .onFailure { add("notices_json must be a valid JSON array.") }
  }

  fun validateSupportLinks(cfg: SupportLinksConfig): List<String> = buildList {
    mapOf(
      "WhatsApp" to cfg.whatsappUrl,
      "Telegram" to cfg.telegramUrl,
      "Facebook" to cfg.facebookUrl,
      "YouTube" to cfg.youtubeUrl,
      "Privacy Policy" to cfg.privacyPolicyUrl,
      "Terms" to cfg.termsUrl,
      "FAQ" to cfg.faqUrl,
    ).forEach { (label, value) ->
      validateHttpsUrl(value, allowEmpty = true)?.let { add("$label: $it") }
    }
    validateEmail(cfg.supportEmail, allowEmpty = true)?.let { add(it) }
  }

  fun validateDomainPresets(cfg: DomainPresetsConfig): List<String> = buildList {
    if (cfg.defaultBackupReminderDays !in 1..90) {
      add("Backup reminder days must be 1–90.")
    }
    runCatching { JSONObject(cfg.holidayNotesJson.ifBlank { "{}" }) }
      .onFailure { add("holiday_notes_json must be valid JSON object.") }
  }

  fun validateSnapshot(snap: MetricsSnapshot): List<String> = buildList {
    if (!dateRegex.matches(snap.date.trim())) add("Date must match yyyy-MM-dd.")
    if (snap.totalInstalls < 0) add("Total installs cannot be negative.")
    if (snap.dau < 0) add("DAU cannot be negative.")
    if (snap.mau < 0) add("MAU cannot be negative.")
    if (snap.uninstalls < 0) add("Uninstalls cannot be negative.")
    if (snap.crashFreePercent < 0.0 || snap.crashFreePercent > 100.0) {
      add("Crash-free % must be between 0 and 100.")
    }
  }
}

object CsvAndBackupHelper {
  fun snapshotsToCsv(snapshots: List<MetricsSnapshot>): String = buildString {
    appendLine("date,total_installs,dau,mau,uninstalls,crash_free_percent,cloud_users_count,release_marker,notes")
    snapshots.sortedBy { it.date }.forEach { s ->
      val safeMarker = s.releaseMarker.replace("\"", "\"\"")
      val safeNotes = s.notes.replace("\"", "\"\"")
      appendLine("${s.date},${s.totalInstalls},${s.dau},${s.mau},${s.uninstalls},${"%.2f".format(Locale.US, s.crashFreePercent)},${s.cloudUsersCount},\"$safeMarker\",\"$safeNotes\"")
    }
  }

  fun snapshotsToJson(snapshots: List<MetricsSnapshot>): String =
    JSONArray().apply { snapshots.sortedByDescending { it.date }.forEach { put(it.toJson()) } }.toString(2)

  fun parseSnapshotsCsv(raw: String): Result<List<MetricsSnapshot>> = runCatching {
    val lines = raw.lineSequence().map { it.trim() }.filter { it.isNotEmpty() }.toList()
    require(lines.isNotEmpty()) { "CSV text is empty." }
    val dataLines = if (lines.first().lowercase(Locale.US).startsWith("date,")) lines.drop(1) else lines
    dataLines.map { line ->
      val cols = splitCsvLine(line)
      require(cols.size >= 6) { "Expected at least 6 columns: date,installs,dau,mau,uninstalls,crash_free_percent" }
      MetricsSnapshot(
        date = cols[0].trim(),
        totalInstalls = cols[1].trim().toIntOrNull() ?: 0,
        dau = cols[2].trim().toIntOrNull() ?: 0,
        mau = cols[3].trim().toIntOrNull() ?: 0,
        uninstalls = cols[4].trim().toIntOrNull() ?: 0,
        crashFreePercent = cols[5].trim().toDoubleOrNull() ?: 0.0,
        cloudUsersCount = cols.getOrNull(6)?.trim()?.toIntOrNull() ?: 0,
        releaseMarker = cols.getOrNull(7)?.trim().orEmpty(),
        notes = cols.getOrNull(8)?.trim().orEmpty(),
      )
    }
  }

  private fun splitCsvLine(line: String): List<String> {
    val out = mutableListOf<String>()
    val cur = StringBuilder()
    var inQuotes = false
    var i = 0
    while (i < line.length) {
      val ch = line[i]
      when {
        ch == '"' && inQuotes && i + 1 < line.length && line[i + 1] == '"' -> {
          cur.append('"')
          i++
        }
        ch == '"' -> inQuotes = !inQuotes
        ch == ',' && !inQuotes -> {
          out.add(cur.toString())
          cur.clear()
        }
        else -> cur.append(ch)
      }
      i++
    }
    out.add(cur.toString())
    return out
  }

  fun buildUnifiedBackupPack(
    versionControl: VersionControlConfig,
    remoteFlags: RemoteFlagsConfig,
    supportLinks: SupportLinksConfig,
    domainPresets: DomainPresetsConfig,
    projectId: String = "",
  ): String {
    val payload = JSONObject().apply {
      if (projectId.isNotBlank()) put("project_id", projectId)
      put("exported_at_utc", utcNowIso())
      put("version_control", versionControl.toJson())
      put("remote_flags", remoteFlags.toJson())
      put("support_links", supportLinks.toJson())
      put("domain_presets", domainPresets.toJson())
    }
    val checksum = sha256Hex(payload.toString())
    return JSONObject().apply {
      put("schema", "ot_admin_backup_v1")
      put("sha256", checksum)
      put("payload", payload)
    }.toString(2)
  }

  fun verifyBackupPack(raw: String): Result<JSONObject> = runCatching {
    val root = JSONObject(raw)
    val payload = root.getJSONObject("payload")
    val expected = root.optString("sha256")
    if (expected.isNotBlank()) {
      val actual = sha256Hex(payload.toString())
      require(actual == expected) { "Checksum mismatch — backup JSON was altered." }
    }
    payload
  }

  fun sha256Hex(input: String): String {
    val digest = MessageDigest.getInstance("SHA-256").digest(input.toByteArray(Charsets.UTF_8))
    return digest.joinToString("") { "%02x".format(it) }
  }

  fun utcDateToday(): String = SimpleDateFormat("yyyy-MM-dd", Locale.US).apply {
    timeZone = TimeZone.getTimeZone("UTC")
  }.format(Date())

  fun utcNowIso(): String = SimpleDateFormat("yyyy-MM-dd'T'HH:mm:ss'Z'", Locale.US).apply {
    timeZone = TimeZone.getTimeZone("UTC")
  }.format(Date())

  fun formatRelativeAge(fetchedAtEpochMs: Long, nowMs: Long = System.currentTimeMillis()): String {
    if (fetchedAtEpochMs <= 0L) return "Not fetched yet"
    val diffSec = ((nowMs - fetchedAtEpochMs) / 1000L).coerceAtLeast(0L)
    return when {
      diffSec < 60 -> "Just now"
      diffSec < 3600 -> "${diffSec / 60}m ago"
      diffSec < 86_400 -> "${diffSec / 3600}h ago"
      else -> "${diffSec / 86_400}d ago"
    }
  }

  fun formatTimestampShort(epochMs: Long, tzId: String = WorldTimeHelper.DEFAULT_TIMEZONE_ID): String {
    return WorldTimeHelper.formatShortTimestamp12h(epochMs, tzId)
  }
}
