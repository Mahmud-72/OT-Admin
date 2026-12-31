package com.example.core

import java.text.SimpleDateFormat
import java.util.Calendar
import java.util.Date
import java.util.Locale
import java.util.TimeZone
import kotlin.math.abs

data class TimezoneEntry(
  val id: String,
  val cityLabel: String,
  val regionLabel: String,
  val offsetLabel: String,
  val offsetMinutes: Int,
  val isFavorite: Boolean,
  val searchBlob: String,
)

data class LocalDateTimeParts(
  val year: Int,
  val monthZeroBased: Int,
  val dayOfMonth: Int,
  val hour24: Int,
  val minute: Int,
)

data class WindowPreviewData(
  val primaryLine: String,
  val utcHint: String,
  val durationLabel: String?,
  val isInvalidOrder: Boolean,
  val hasParseError: Boolean,
)

enum class DurationUnit(val multiplierMinutes: Long, val shortSuffix: String) {
  MINUTES(1L, "m"),
  HOURS(60L, "h"),
  DAYS(1_440L, "d"),
}

sealed interface DurationValidationResult {
  data class Valid(
    val totalMinutes: Int,
    val isLongWindow: Boolean,
    val isShortWindow: Boolean = totalMinutes < WorldTimeHelper.SHORT_WINDOW_WARNING_MINUTES,
  ) : DurationValidationResult
  data object EmptyOrZero : DurationValidationResult
  data object ExceedsMax : DurationValidationResult
}

/**
 * Pure JVM (API 24+ safe) timezone conversion & 12-hour formatting helper.
 * Backend storage ALWAYS stays strict ISO-8601 UTC (`yyyy-MM-dd'T'HH:mm:ss'Z'`);
 * UI converts dynamically using `TimeZone.getOffset(epochMs)` so DST is exact.
 */
object WorldTimeHelper {
  const val DEFAULT_TIMEZONE_ID = "Asia/Dhaka"
  const val DEFAULT_WINDOW_MINUTES = 10
  const val MIN_DURATION_MINUTES = 1
  const val SHORT_WINDOW_WARNING_MINUTES = 10
  const val MAX_DURATION_MINUTES = 525_600 // 365 days
  const val LONG_WINDOW_WARNING_MINUTES = 1_440 // 24 hours
  const val SECOND_MS = 1_000L
  const val MINUTE_MS = 60_000L
  val QUICK_DURATION_MINUTES: List<Int> = listOf(1, 5, 10, 30, 60, 1_440)
  val SETTINGS_DURATION_PRESETS_MIN: List<Int> = listOf(1, 5, 10, 15, 30, 60)

  private val isoUtcRegex = Regex("^\\d{4}-\\d{2}-\\d{2}T\\d{2}:\\d{2}:\\d{2}Z$")
  private val isoDateRegex = Regex("^\\d{4}-\\d{2}-\\d{2}$")

  private val favoriteIds: List<String> = listOf(
    "Asia/Dhaka",
    "Asia/Riyadh",
    "Asia/Dubai",
    "Asia/Kuala_Lumpur",
    "Asia/Qatar",
    "Asia/Kolkata",
    "Asia/Singapore",
    "Europe/London",
    "America/New_York",
    "UTC",
  )

  private val countryAliases: Map<String, String> = mapOf(
    "Asia/Dhaka" to "bangladesh bd bdt dhaka chattogram sylhet",
    "Asia/Riyadh" to "saudi arabia ksa riyadh jeddah makkah madinah ast",
    "Asia/Dubai" to "uae dubai abu dhabi sharjah emirates gst",
    "Asia/Kuala_Lumpur" to "malaysia myt kuala lumpur kl",
    "Asia/Qatar" to "qatar doha",
    "Asia/Kuwait" to "kuwait",
    "Asia/Bahrain" to "bahrain manama",
    "Asia/Muscat" to "oman muscat",
    "Asia/Kolkata" to "india ist kolkata mumbai delhi bangalore",
    "Asia/Karachi" to "pakistan pkt karachi lahore islamabad",
    "Asia/Singapore" to "singapore sgt",
    "Asia/Bangkok" to "thailand bangkok",
    "Asia/Jakarta" to "indonesia jakarta",
    "Asia/Tokyo" to "japan jst tokyo",
    "Asia/Seoul" to "korea kst seoul",
    "Asia/Shanghai" to "china cst beijing shanghai",
    "Europe/London" to "uk united kingdom britain london gmt bst",
    "Europe/Paris" to "france paris cet cest",
    "Europe/Berlin" to "germany berlin cet cest",
    "Europe/Rome" to "italy rome",
    "Europe/Istanbul" to "turkey turkiye istanbul",
    "America/New_York" to "usa us eastern est edt new york nyc",
    "America/Chicago" to "usa us central cst cdt chicago",
    "America/Los_Angeles" to "usa us pacific pst pdt los angeles",
    "America/Toronto" to "canada toronto",
    "Australia/Sydney" to "australia sydney aedt aest",
    "UTC" to "utc gmt universal coordinated zulu",
  )

  private val availableIdSet: Set<String> by lazy {
    TimeZone.getAvailableIDs().toSet() + "UTC"
  }

  fun normalizeTimezoneId(tzId: String?): String {
    val clean = tzId?.trim().orEmpty()
    if (clean.isNotEmpty() && clean in availableIdSet) return clean
    return DEFAULT_TIMEZONE_ID
  }

  fun safeTimeZone(tzId: String?): TimeZone =
    TimeZone.getTimeZone(normalizeTimezoneId(tzId))

  fun formatOffsetLabel(tzId: String, epochMs: Long = System.currentTimeMillis()): String {
    val offsetMs = safeTimeZone(tzId).getOffset(epochMs)
    val totalMinutes = offsetMs / 60_000
    val sign = if (totalMinutes >= 0) "+" else "-"
    val absMin = abs(totalMinutes)
    val hh = absMin / 60
    val mm = absMin % 60
    return String.format(Locale.US, "UTC%s%02d:%02d", sign, hh, mm)
  }

  fun shortZoneCode(tzId: String, epochMs: Long = System.currentTimeMillis()): String {
    val norm = normalizeTimezoneId(tzId)
    if (norm == "Asia/Dhaka") return "BDT"
    if (norm == "UTC" || norm == "Etc/UTC") return "UTC"
    val tz = TimeZone.getTimeZone(norm)
    val isDst = tz.inDaylightTime(Date(epochMs))
    val shortName = tz.getDisplayName(isDst, TimeZone.SHORT, Locale.US)
    return if (shortName.startsWith("GMT") || shortName.length > 6) {
      formatOffsetLabel(norm, epochMs)
    } else {
      shortName
    }
  }

  fun friendlyCityName(tzId: String): String {
    val norm = normalizeTimezoneId(tzId)
    if (norm == "Asia/Dhaka") return "Dhaka (Bangladesh)"
    if (norm == "Asia/Riyadh") return "Riyadh (Saudi Arabia)"
    if (norm == "Asia/Dubai") return "Dubai (UAE)"
    if (norm == "Asia/Kuala_Lumpur") return "Kuala Lumpur (Malaysia)"
    if (norm == "Asia/Qatar") return "Doha (Qatar)"
    if (norm == "Asia/Kolkata") return "Kolkata (India)"
    if (norm == "Asia/Singapore") return "Singapore"
    if (norm == "Europe/London") return "London (UK)"
    if (norm == "America/New_York") return "New York (US East)"
    if (norm == "UTC") return "UTC (Universal)"
    val tail = norm.substringAfterLast('/').replace('_', ' ')
    return tail
  }

  fun formatChipLabel(tzId: String, epochMs: Long = System.currentTimeMillis()): String {
    val norm = normalizeTimezoneId(tzId)
    val shortCity = when (norm) {
      "Asia/Dhaka" -> "BD • Dhaka"
      "UTC" -> "UTC"
      else -> norm.substringAfterLast('/').replace('_', ' ')
    }
    return "$shortCity (${formatOffsetLabel(norm, epochMs)})"
  }

  fun buildTimezoneEntries(nowMs: Long = System.currentTimeMillis()): List<TimezoneEntry> {
    val favSet = favoriteIds.toSet()
    val rawIds = TimeZone.getAvailableIDs()
      .asSequence()
      .filter { id ->
        id == "UTC" || (id.contains('/') && !id.startsWith("Etc/") && !id.startsWith("SystemV/"))
      }
      .distinct()
      .toList()

    val orderedIds = (favoriteIds.filter { it in availableIdSet } + rawIds.filterNot { it in favSet })
      .distinct()

    val entries = orderedIds.map { id ->
      val tz = TimeZone.getTimeZone(id)
      val offsetMin = tz.getOffset(nowMs) / 60_000
      val offsetLabel = formatOffsetLabel(id, nowMs)
      val city = friendlyCityName(id)
      val region = if (id.contains('/')) id.substringBefore('/').replace('_', ' ') else "Global"
      val alias = countryAliases[id].orEmpty()
      val longName = tz.getDisplayName(tz.inDaylightTime(Date(nowMs)), TimeZone.LONG, Locale.US)
      val blob = "$id $city $region $offsetLabel $alias $longName".lowercase(Locale.US)
      TimezoneEntry(
        id = id,
        cityLabel = city,
        regionLabel = region,
        offsetLabel = offsetLabel,
        offsetMinutes = offsetMin,
        isFavorite = id in favSet,
        searchBlob = blob,
      )
    }

    val favs = favoriteIds.mapNotNull { favId -> entries.firstOrNull { it.id == favId } }
    val others = entries.filterNot { it.isFavorite }.sortedWith(
      compareBy<TimezoneEntry>({ it.offsetMinutes }, { it.cityLabel }),
    )
    return favs + others
  }

  fun filterTimezones(entries: List<TimezoneEntry>, query: String): List<TimezoneEntry> {
    val q = query.trim().lowercase(Locale.US)
    if (q.isEmpty()) return entries
    val tokens = q.split(Regex("\\s+")).filter { it.isNotEmpty() }
    return entries.filter { entry -> tokens.all { token -> entry.searchBlob.contains(token) } }
  }

  fun floorToSecond(epochMs: Long): Long = (epochMs / SECOND_MS) * SECOND_MS

  fun floorToMinute(epochMs: Long): Long = (epochMs / MINUTE_MS) * MINUTE_MS

  fun clampDurationMinutes(minutes: Int): Int =
    minutes.coerceIn(MIN_DURATION_MINUTES, MAX_DURATION_MINUTES)

  fun validateCustomDuration(rawDigits: String, unit: DurationUnit): DurationValidationResult {
    val cleaned = rawDigits.trim()
    if (cleaned.isEmpty() || !cleaned.all { it.isDigit() }) {
      return DurationValidationResult.EmptyOrZero
    }
    val parsed = cleaned.toLongOrNull() ?: return DurationValidationResult.ExceedsMax
    if (parsed <= 0L) return DurationValidationResult.EmptyOrZero
    val maxForUnit = MAX_DURATION_MINUTES.toLong() / unit.multiplierMinutes
    if (parsed > maxForUnit) return DurationValidationResult.ExceedsMax
    val totalMin = (parsed * unit.multiplierMinutes).toInt()
    if (totalMin < MIN_DURATION_MINUTES) return DurationValidationResult.EmptyOrZero
    return DurationValidationResult.Valid(
      totalMinutes = totalMin,
      isLongWindow = totalMin > LONG_WINDOW_WARNING_MINUTES,
      isShortWindow = totalMin < SHORT_WINDOW_WARNING_MINUTES,
    )
  }

  fun formatCompactDuration(minutes: Int): String {
    val m = minutes.coerceAtLeast(0)
    return when {
      m >= 1_440 && m % 1_440 == 0 -> "${m / 1_440}d"
      m >= 60 && m % 60 == 0 -> "${m / 60}h"
      m < 60 -> "${m}m"
      else -> formatDurationLabel(0L, m * MINUTE_MS)
    }
  }

  fun hasNonZeroSeconds(epochMs: Long): Boolean = ((epochMs / SECOND_MS) % 60L) != 0L

  fun applyDurationFromStart(
    currentStartUtc: String,
    durationMinutes: Int,
    nowMs: Long = System.currentTimeMillis(),
  ): Pair<String, String> {
    val clamped = clampDurationMinutes(durationMinutes)
    val startMs = parseIsoUtcMs(currentStartUtc) ?: floorToSecond(nowMs)
    val endMs = startMs + clamped * MINUTE_MS
    return toIsoUtc(startMs) to toIsoUtc(endMs)
  }

  fun parseIsoUtcMs(raw: String): Long? {
    val trimmed = raw.trim()
    if (!isoUtcRegex.matches(trimmed)) return null
    val sdf = SimpleDateFormat("yyyy-MM-dd'T'HH:mm:ss'Z'", Locale.US).apply {
      timeZone = TimeZone.getTimeZone("UTC")
      isLenient = false
    }
    return runCatching { sdf.parse(trimmed)?.time }.getOrNull()
  }

  fun toIsoUtc(epochMs: Long): String =
    SimpleDateFormat("yyyy-MM-dd'T'HH:mm:ss'Z'", Locale.US).apply {
      timeZone = TimeZone.getTimeZone("UTC")
    }.format(Date(epochMs))

  fun defaultStartAndEndUtc(
    nowMs: Long = System.currentTimeMillis(),
    durationMinutes: Int = DEFAULT_WINDOW_MINUTES,
  ): Pair<String, String> {
    val startMs = floorToSecond(nowMs)
    val endMs = startMs + clampDurationMinutes(durationMinutes) * MINUTE_MS
    return toIsoUtc(startMs) to toIsoUtc(endMs)
  }

  fun extractLocalParts(epochMs: Long, tzId: String): LocalDateTimeParts {
    val cal = Calendar.getInstance(safeTimeZone(tzId)).apply { timeInMillis = epochMs }
    return LocalDateTimeParts(
      year = cal.get(Calendar.YEAR),
      monthZeroBased = cal.get(Calendar.MONTH),
      dayOfMonth = cal.get(Calendar.DAY_OF_MONTH),
      hour24 = cal.get(Calendar.HOUR_OF_DAY),
      minute = cal.get(Calendar.MINUTE),
    )
  }

  fun combineLocalPartsToEpochMs(
    year: Int,
    monthZeroBased: Int,
    dayOfMonth: Int,
    hour24: Int,
    minute: Int,
    tzId: String,
  ): Long {
    val cal = Calendar.getInstance(safeTimeZone(tzId)).apply {
      clear()
      set(Calendar.YEAR, year)
      set(Calendar.MONTH, monthZeroBased)
      set(Calendar.DAY_OF_MONTH, dayOfMonth)
      set(Calendar.HOUR_OF_DAY, hour24)
      set(Calendar.MINUTE, minute)
      set(Calendar.SECOND, 0)
      set(Calendar.MILLISECOND, 0)
    }
    return cal.timeInMillis
  }

  /**
   * Material 3 DatePicker always operates on UTC midnight timestamps for a calendar day.
   * These two helpers preserve the exact YYYY-MM-DD day without shifting across timezones.
   */
  fun toPickerUtcDayMillis(year: Int, monthZeroBased: Int, dayOfMonth: Int): Long {
    val cal = Calendar.getInstance(TimeZone.getTimeZone("UTC")).apply {
      clear()
      set(Calendar.YEAR, year)
      set(Calendar.MONTH, monthZeroBased)
      set(Calendar.DAY_OF_MONTH, dayOfMonth)
      set(Calendar.HOUR_OF_DAY, 0)
      set(Calendar.MINUTE, 0)
      set(Calendar.SECOND, 0)
      set(Calendar.MILLISECOND, 0)
    }
    return cal.timeInMillis
  }

  fun fromPickerUtcDayMillis(pickerUtcMs: Long): Triple<Int, Int, Int> {
    val cal = Calendar.getInstance(TimeZone.getTimeZone("UTC")).apply { timeInMillis = pickerUtcMs }
    return Triple(
      cal.get(Calendar.YEAR),
      cal.get(Calendar.MONTH),
      cal.get(Calendar.DAY_OF_MONTH),
    )
  }

  fun formatDateTime12h(epochMs: Long, tzId: String, includeSeconds: Boolean = false): String {
    val pattern = if (includeSeconds) "d MMM yyyy, hh:mm:ss a" else "d MMM yyyy, hh:mm a"
    return SimpleDateFormat(pattern, Locale.US).apply {
      timeZone = safeTimeZone(tzId)
    }.format(Date(epochMs))
  }

  fun formatTimeOnly12h(epochMs: Long, tzId: String, includeSeconds: Boolean = false): String {
    val pattern = if (includeSeconds) "hh:mm:ss a" else "hh:mm a"
    return SimpleDateFormat(pattern, Locale.US).apply {
      timeZone = safeTimeZone(tzId)
    }.format(Date(epochMs))
  }

  fun formatShortTimestamp12h(epochMs: Long, tzId: String = DEFAULT_TIMEZONE_ID): String {
    if (epochMs <= 0L) return "—"
    return SimpleDateFormat("MMM d, hh:mm a", Locale.US).apply {
      timeZone = safeTimeZone(tzId)
    }.format(Date(epochMs))
  }

  fun formatDateInTz(epochMs: Long = System.currentTimeMillis(), tzId: String = DEFAULT_TIMEZONE_ID): String =
    SimpleDateFormat("yyyy-MM-dd", Locale.US).apply {
      timeZone = safeTimeZone(tzId)
    }.format(Date(epochMs))

  fun parseIsoDateToPickerUtcMs(dateStr: String, fallbackTzId: String = DEFAULT_TIMEZONE_ID): Long {
    val trimmed = dateStr.trim()
    if (isoDateRegex.matches(trimmed)) {
      val parts = trimmed.split("-")
      val y = parts.getOrNull(0)?.toIntOrNull()
      val m = parts.getOrNull(1)?.toIntOrNull()
      val d = parts.getOrNull(2)?.toIntOrNull()
      if (y != null && m != null && d != null && m in 1..12 && d in 1..31) {
        return toPickerUtcDayMillis(y, m - 1, d)
      }
    }
    val today = extractLocalParts(System.currentTimeMillis(), fallbackTzId)
    return toPickerUtcDayMillis(today.year, today.monthZeroBased, today.dayOfMonth)
  }

  fun pickerUtcMsToIsoDate(pickerUtcMs: Long): String {
    val (y, m, d) = fromPickerUtcDayMillis(pickerUtcMs)
    return String.format(Locale.US, "%04d-%02d-%02d", y, m + 1, d)
  }

  fun formatDurationLabel(startMs: Long, endMs: Long): String {
    val diffMin = ((endMs - startMs) / MINUTE_MS).coerceAtLeast(0L)
    if (diffMin < 60L) return "${diffMin}m"
    val days = diffMin / (60L * 24L)
    val remAfterDays = diffMin % (60L * 24L)
    val hours = remAfterDays / 60L
    val mins = remAfterDays % 60L
    return buildString {
      if (days > 0) append("${days}d ")
      if (hours > 0) append("${hours}h ")
      if (mins > 0) append("${mins}m")
    }.trim()
  }

  fun buildWindowPreview(
    startUtc: String,
    endUtc: String,
    tzId: String,
    nowLabel: String = "Now",
    openLabel: String = "Open",
  ): WindowPreviewData? {
    val sTrim = startUtc.trim()
    val eTrim = endUtc.trim()
    if (sTrim.isEmpty() && eTrim.isEmpty()) return null

    val startMs = if (sTrim.isNotEmpty()) parseIsoUtcMs(sTrim) else null
    val endMs = if (eTrim.isNotEmpty()) parseIsoUtcMs(eTrim) else null
    val hasParseError = (sTrim.isNotEmpty() && startMs == null) || (eTrim.isNotEmpty() && endMs == null)

    val refMs = startMs ?: endMs ?: System.currentTimeMillis()
    val zoneCode = shortZoneCode(tzId, refMs)
    val offsetLabel = formatOffsetLabel(tzId, refMs)

    val showSeconds = (startMs != null && hasNonZeroSeconds(startMs)) ||
      (endMs != null && hasNonZeroSeconds(endMs))

    val primaryStart = when {
      startMs != null -> formatDateTime12h(startMs, tzId, includeSeconds = showSeconds)
      sTrim.isNotEmpty() -> sTrim
      else -> nowLabel
    }
    val primaryEnd = when {
      endMs != null -> {
        val sameLocalDay = startMs != null &&
          formatDateInTz(startMs, tzId) == formatDateInTz(endMs, tzId)
        if (sameLocalDay) {
          formatTimeOnly12h(endMs, tzId, includeSeconds = showSeconds)
        } else {
          formatDateTime12h(endMs, tzId, includeSeconds = showSeconds)
        }
      }
      eTrim.isNotEmpty() -> eTrim
      else -> openLabel
    }

    val invalidOrder = startMs != null && endMs != null && endMs < startMs
    val duration = if (startMs != null && endMs != null && endMs >= startMs) {
      val exactSec = ((endMs - startMs) / SECOND_MS).coerceAtLeast(0L)
      if (exactSec in 1L..59L) "${exactSec}s" else formatDurationLabel(startMs, endMs)
    } else null

    val utcStart = sTrim.ifEmpty { nowLabel }
    val utcEnd = eTrim.ifEmpty { openLabel }

    return WindowPreviewData(
      primaryLine = "$primaryStart – $primaryEnd ($zoneCode • $offsetLabel)",
      utcHint = "UTC: $utcStart → $utcEnd",
      durationLabel = duration,
      isInvalidOrder = invalidOrder,
      hasParseError = hasParseError,
    )
  }
}
