package com.example.ui.components

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.ArrowDropDown
import androidx.compose.material.icons.rounded.CalendarMonth
import androidx.compose.material.icons.rounded.Check
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.Info
import androidx.compose.material.icons.rounded.Public
import androidx.compose.material.icons.rounded.Schedule
import androidx.compose.material.icons.rounded.Search
import androidx.compose.material.icons.rounded.Timer
import androidx.compose.material.icons.rounded.Warning
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.DatePicker
import androidx.compose.material3.DatePickerDialog
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.SegmentedButton
import androidx.compose.material3.SegmentedButtonDefaults
import androidx.compose.material3.SingleChoiceSegmentedButtonRow
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TimePicker
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.material3.rememberDatePickerState
import androidx.compose.material3.rememberTimePickerState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.compositionLocalOf
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.R
import com.example.core.DurationUnit
import com.example.core.DurationValidationResult
import com.example.core.TimezoneEntry
import com.example.core.WorldTimeHelper
import com.example.ui.theme.JetBrainsMonoFontFamily
import com.example.ui.theme.OpsTheme

val LocalPreferredTimezoneId = compositionLocalOf { WorldTimeHelper.DEFAULT_TIMEZONE_ID }
val LocalDefaultDurationMinutes = compositionLocalOf { WorldTimeHelper.DEFAULT_WINDOW_MINUTES }

private enum class WindowTarget {
  START,
  END,
}

private enum class PickerStep {
  DATE,
  TIME,
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun WorldTimezonePickerSheet(
  selectedTimezoneId: String,
  onSelectTimezone: (String) -> Unit,
  onDismiss: () -> Unit,
  title: String = lStr(R.string.tz_picker_title),
  subtitle: String = lStr(R.string.tz_picker_subtitle),
) {
  var query by remember { mutableStateOf("") }
  val allEntries = remember { WorldTimeHelper.buildTimezoneEntries() }
  val filtered by remember(allEntries, query) {
    derivedStateOf { WorldTimeHelper.filterTimezones(allEntries, query) }
  }
  val favorites = remember(filtered) { filtered.filter { it.isFavorite } }
  val others = remember(filtered) { filtered.filterNot { it.isFavorite } }
  val normalizedSelected = WorldTimeHelper.normalizeTimezoneId(selectedTimezoneId)

  ModalBottomSheet(
    onDismissRequest = onDismiss,
    containerColor = MaterialTheme.colorScheme.surface,
    tonalElevation = 0.dp,
    shape = MaterialTheme.shapes.extraLarge,
  ) {
    Column(
      modifier = Modifier
        .fillMaxWidth()
        .padding(horizontal = 20.dp)
        .padding(bottom = 24.dp),
      verticalArrangement = Arrangement.spacedBy(12.dp),
    ) {
      Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
        Text(title, style = MaterialTheme.typography.titleLarge, fontWeight = FontWeight.Bold)
        Text(subtitle, style = MaterialTheme.typography.bodySmall, color = OpsTheme.colors.inkMuted)
      }

      OutlinedTextField(
        value = query,
        onValueChange = { query = it },
        singleLine = true,
        leadingIcon = { Icon(Icons.Rounded.Search, contentDescription = null) },
        trailingIcon = {
          if (query.isNotEmpty()) {
            IconButton(onClick = { query = "" }) {
              Icon(Icons.Rounded.Close, contentDescription = lStr(R.string.action_clear))
            }
          }
        },
        placeholder = { Text(lStr(R.string.tz_search_hint)) },
        modifier = Modifier
          .fillMaxWidth()
          .testTag("tz_search_input"),
      )

      LazyColumn(
        modifier = Modifier
          .fillMaxWidth()
          .heightIn(min = 240.dp, max = 420.dp),
        verticalArrangement = Arrangement.spacedBy(4.dp),
      ) {
        if (favorites.isNotEmpty()) {
          item(key = "hdr_fav") {
            Text(
              lStr(R.string.tz_section_popular),
              style = MaterialTheme.typography.labelMedium,
              color = MaterialTheme.colorScheme.primary,
              modifier = Modifier.padding(vertical = 6.dp),
            )
          }
          items(favorites, key = { "fav_${it.id}" }) { entry ->
            TimezoneOptionRow(
              entry = entry,
              selected = entry.id == normalizedSelected,
              onClick = {
                onSelectTimezone(entry.id)
                onDismiss()
              },
            )
          }
        }

        if (others.isNotEmpty()) {
          item(key = "hdr_all") {
            Text(
              lStr(R.string.tz_section_all, others.size),
              style = MaterialTheme.typography.labelMedium,
              color = OpsTheme.colors.inkMuted,
              modifier = Modifier.padding(top = 10.dp, bottom = 6.dp),
            )
          }
          items(others, key = { "all_${it.id}" }) { entry ->
            TimezoneOptionRow(
              entry = entry,
              selected = entry.id == normalizedSelected,
              onClick = {
                onSelectTimezone(entry.id)
                onDismiss()
              },
            )
          }
        }

        if (favorites.isEmpty() && others.isEmpty()) {
          item(key = "empty_tz") {
            Text(
              lStr(R.string.tz_search_empty),
              style = MaterialTheme.typography.bodyMedium,
              color = OpsTheme.colors.inkMuted,
              modifier = Modifier.padding(vertical = 24.dp),
            )
          }
        }
      }
    }
  }
}

@Composable
private fun TimezoneOptionRow(
  entry: TimezoneEntry,
  selected: Boolean,
  onClick: () -> Unit,
) {
  Surface(
    shape = MaterialTheme.shapes.small,
    color = if (selected) MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.65f) else MaterialTheme.colorScheme.surface,
    border = if (selected) BorderStroke(1.dp, MaterialTheme.colorScheme.primary) else null,
    modifier = Modifier
      .fillMaxWidth()
      .heightIn(min = 52.dp)
      .clickable(onClick = onClick),
  ) {
    Row(
      modifier = Modifier
        .fillMaxWidth()
        .padding(horizontal = 12.dp, vertical = 10.dp),
      verticalAlignment = Alignment.CenterVertically,
      horizontalArrangement = Arrangement.spacedBy(10.dp),
    ) {
      Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
        Text(
          entry.cityLabel,
          style = MaterialTheme.typography.bodyMedium,
          fontWeight = if (selected) FontWeight.Bold else FontWeight.Medium,
          maxLines = 1,
          overflow = TextOverflow.Ellipsis,
        )
        Text(
          entry.id,
          fontFamily = JetBrainsMonoFontFamily,
          style = MaterialTheme.typography.labelSmall,
          color = OpsTheme.colors.inkMuted,
          maxLines = 1,
          overflow = TextOverflow.Ellipsis,
        )
      }
      StatusPill(
        text = entry.offsetLabel,
        containerColor = if (selected) MaterialTheme.colorScheme.primary else OpsTheme.colors.well,
        contentColor = if (selected) MaterialTheme.colorScheme.onPrimary else MaterialTheme.colorScheme.onSurfaceVariant,
      )
      if (selected) {
        Icon(
          Icons.Rounded.Check,
          contentDescription = null,
          tint = MaterialTheme.colorScheme.primary,
          modifier = Modifier.size(18.dp),
        )
      }
    }
  }
}

@Composable
fun TimezoneSelectorChip(
  timezoneId: String,
  enabled: Boolean = true,
  onClick: () -> Unit,
  modifier: Modifier = Modifier,
  testTag: String = "tz_selector_chip",
) {
  Surface(
    shape = MaterialTheme.shapes.small,
    color = MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.55f),
    border = BorderStroke(1.dp, MaterialTheme.colorScheme.primary.copy(alpha = 0.35f)),
    modifier = modifier
      .minimumInteractiveComponentSize()
      .clickable(enabled = enabled, onClick = onClick)
      .testTag(testTag),
  ) {
    Row(
      modifier = Modifier.padding(horizontal = 10.dp, vertical = 8.dp),
      verticalAlignment = Alignment.CenterVertically,
      horizontalArrangement = Arrangement.spacedBy(6.dp),
    ) {
      Icon(
        Icons.Rounded.Public,
        contentDescription = null,
        tint = MaterialTheme.colorScheme.primary,
        modifier = Modifier.size(16.dp),
      )
      Text(
        WorldTimeHelper.formatChipLabel(timezoneId),
        style = MaterialTheme.typography.labelMedium,
        fontWeight = FontWeight.SemiBold,
        color = MaterialTheme.colorScheme.onPrimaryContainer,
        maxLines = 1,
        overflow = TextOverflow.Ellipsis,
      )
      Icon(
        Icons.Rounded.ArrowDropDown,
        contentDescription = lStr(R.string.tz_picker_title),
        tint = MaterialTheme.colorScheme.onPrimaryContainer,
        modifier = Modifier.size(18.dp),
      )
    }
  }
}

@Composable
private fun DurationUnitSegmentedRow(
  selected: DurationUnit,
  enabled: Boolean,
  onSelect: (DurationUnit) -> Unit,
  modifier: Modifier = Modifier,
) {
  val units = DurationUnit.entries
  SingleChoiceSegmentedButtonRow(modifier = modifier) {
    units.forEachIndexed { idx, unit ->
      val labelRes = when (unit) {
        DurationUnit.MINUTES -> R.string.duration_unit_min
        DurationUnit.HOURS -> R.string.duration_unit_hr
        DurationUnit.DAYS -> R.string.duration_unit_day
      }
      val isSelected = selected == unit
      SegmentedButton(
        selected = isSelected,
        onClick = { onSelect(unit) },
        enabled = enabled,
        shape = SegmentedButtonDefaults.itemShape(idx, units.size),
        colors = SegmentedButtonDefaults.colors(
          activeContainerColor = MaterialTheme.colorScheme.primary,
          activeContentColor = MaterialTheme.colorScheme.onPrimary,
        ),
        modifier = Modifier.height(48.dp),
      ) {
        Text(
          lStr(labelRes),
          style = MaterialTheme.typography.labelSmall,
          fontWeight = if (isSelected) FontWeight.Bold else FontWeight.Medium,
          maxLines = 1,
        )
      }
    }
  }
}

/**
 * Unified schedule window picker replacing manual UTC text inputs.
 * - Default display timezone follows `LocalPreferredTimezoneId` (default Asia/Dhaka).
 * - Default duration follows `LocalDefaultDurationMinutes` (default 10m, customizable in Settings).
 * - Includes Quick Duration chips (+1m, +5m, +10m, +30m, +1h, +1d) + inline Custom input (Min/Hr/Day).
 * - Exact-second precision so short windows like +1m last exactly 60 seconds from Start.
 * - Always emits exact ISO-8601 UTC (`yyyy-MM-dd'T'HH:mm:ss'Z'`) for backend compatibility.
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun UtcTimeWindowPickerCard(
  startUtc: String,
  endUtc: String,
  enabled: Boolean,
  onChangeWindow: (newStartUtc: String, newEndUtc: String) -> Unit,
  title: String = lStr(R.string.time_window_title),
  testTagPrefix: String = "window",
  modifier: Modifier = Modifier,
) {
  val defaultTzId = LocalPreferredTimezoneId.current
  val defaultDurationMin = LocalDefaultDurationMinutes.current
  val defaultCompact = WorldTimeHelper.formatCompactDuration(defaultDurationMin)

  var activeTzId by remember(defaultTzId) { mutableStateOf(defaultTzId) }
  var showTzSheet by remember { mutableStateOf(false) }
  var pickerTarget by remember { mutableStateOf<WindowTarget?>(null) }
  var pickerStep by remember { mutableStateOf(PickerStep.DATE) }
  var draftYear by remember { mutableIntStateOf(2026) }
  var draftMonth by remember { mutableIntStateOf(0) }
  var draftDay by remember { mutableIntStateOf(1) }
  var draftHour24 by remember { mutableIntStateOf(0) }
  var draftMinute by remember { mutableIntStateOf(0) }
  var draftSecond by remember { mutableIntStateOf(0) }
  var autoAdjustNote by remember { mutableStateOf<String?>(null) }

  var customAmount by remember { mutableStateOf("") }
  var customUnit by remember { mutableStateOf(DurationUnit.MINUTES) }

  val nowWord = lStr(R.string.notices_window_now)
  val openWord = lStr(R.string.notices_window_open)
  val endAdjustedMsg = lStr(R.string.duration_end_auto_adjusted_dyn, defaultCompact)

  val startMs = remember(startUtc) { WorldTimeHelper.parseIsoUtcMs(startUtc) }
  val endMs = remember(endUtc) { WorldTimeHelper.parseIsoUtcMs(endUtc) }
  val currentDurationMin = remember(startMs, endMs) {
    if (startMs != null && endMs != null && endMs >= startMs) {
      val diffMs = endMs - startMs
      if (diffMs % WorldTimeHelper.MINUTE_MS == 0L) (diffMs / WorldTimeHelper.MINUTE_MS).toInt() else -1
    } else -1
  }
  val showSeconds = remember(startMs, endMs) {
    (startMs != null && WorldTimeHelper.hasNonZeroSeconds(startMs)) ||
      (endMs != null && WorldTimeHelper.hasNonZeroSeconds(endMs))
  }
  val isShortWindow = remember(startMs, endMs) {
    startMs != null && endMs != null && endMs > startMs &&
      (endMs - startMs) < WorldTimeHelper.SHORT_WINDOW_WARNING_MINUTES * WorldTimeHelper.MINUTE_MS
  }
  val isLongWindow = remember(startMs, endMs) {
    startMs != null && endMs != null &&
      (endMs - startMs) > WorldTimeHelper.LONG_WINDOW_WARNING_MINUTES * WorldTimeHelper.MINUTE_MS
  }

  val preview = remember(startUtc, endUtc, activeTzId, nowWord, openWord) {
    WorldTimeHelper.buildWindowPreview(startUtc, endUtc, activeTzId, nowWord, openWord)
  }

  val customValidation = remember(customAmount, customUnit) {
    if (customAmount.isBlank()) null
    else WorldTimeHelper.validateCustomDuration(customAmount, customUnit)
  }

  fun launchPickerFor(target: WindowTarget) {
    autoAdjustNote = null
    val nowExactSec = WorldTimeHelper.floorToSecond(System.currentTimeMillis())
    val seedMs = when (target) {
      WindowTarget.START -> {
        if (startMs != null) {
          startMs
        } else {
          val (sIso, seededEndIso) = WorldTimeHelper.defaultStartAndEndUtc(nowExactSec, defaultDurationMin)
          val eIso = endUtc.ifBlank { seededEndIso }
          onChangeWindow(sIso, eIso)
          nowExactSec
        }
      }

      WindowTarget.END -> {
        if (endMs != null) {
          endMs
        } else {
          val baseStart = startMs ?: nowExactSec
          val seededEnd = baseStart + defaultDurationMin * WorldTimeHelper.MINUTE_MS
          val sIso = startUtc.ifBlank { WorldTimeHelper.toIsoUtc(baseStart) }
          val eIso = WorldTimeHelper.toIsoUtc(seededEnd)
          onChangeWindow(sIso, eIso)
          seededEnd
        }
      }
    }
    val parts = WorldTimeHelper.extractLocalParts(seedMs, activeTzId)
    draftYear = parts.year
    draftMonth = parts.monthZeroBased
    draftDay = parts.dayOfMonth
    draftHour24 = parts.hour24
    draftMinute = parts.minute
    draftSecond = ((seedMs / WorldTimeHelper.SECOND_MS) % 60L).toInt().coerceIn(0, 59)
    pickerStep = PickerStep.DATE
    pickerTarget = target
  }

  fun applyQuickOrCustomDuration(minutes: Int) {
    autoAdjustNote = null
    val (newStart, newEnd) = WorldTimeHelper.applyDurationFromStart(startUtc, minutes)
    onChangeWindow(newStart, newEnd)
  }

  Surface(
    shape = MaterialTheme.shapes.medium,
    color = OpsTheme.colors.well.copy(alpha = 0.55f),
    border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
    modifier = modifier.fillMaxWidth(),
  ) {
    Column(
      modifier = Modifier
        .fillMaxWidth()
        .padding(12.dp),
      verticalArrangement = Arrangement.spacedBy(10.dp),
    ) {
      Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically,
      ) {
        Text(
          title,
          style = MaterialTheme.typography.titleSmall,
          fontWeight = FontWeight.SemiBold,
          modifier = Modifier.weight(1f),
        )
        TimezoneSelectorChip(
          timezoneId = activeTzId,
          enabled = enabled,
          onClick = { showTzSheet = true },
          testTag = "${testTagPrefix}_tz_chip",
        )
      }

      // Start picker row
      TimeSlotButtonRow(
        label = lStr(R.string.time_window_start_label),
        formattedValue = startMs?.let { WorldTimeHelper.formatDateTime12h(it, activeTzId, includeSeconds = showSeconds) }
          ?: startUtc.takeIf { it.isNotBlank() },
        emptyHint = lStr(R.string.duration_tap_start_dyn),
        enabled = enabled,
        onPick = { launchPickerFor(WindowTarget.START) },
        onClear = if (startUtc.isNotBlank()) {
          {
            autoAdjustNote = null
            onChangeWindow("", endUtc)
          }
        } else null,
        testTag = "${testTagPrefix}_start_btn",
      )

      // End picker row
      TimeSlotButtonRow(
        label = lStr(R.string.time_window_end_label),
        formattedValue = endMs?.let { WorldTimeHelper.formatDateTime12h(it, activeTzId, includeSeconds = showSeconds) }
          ?: endUtc.takeIf { it.isNotBlank() },
        emptyHint = lStr(R.string.duration_tap_end_dyn, defaultCompact),
        enabled = enabled,
        onPick = { launchPickerFor(WindowTarget.END) },
        onClear = if (endUtc.isNotBlank()) {
          {
            autoAdjustNote = null
            onChangeWindow(startUtc, "")
          }
        } else null,
        testTag = "${testTagPrefix}_end_btn",
      )

      // Quick Duration Chips (+1m, +5m, +10m, +30m, +1h, +1d)
      Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
        Row(
          verticalAlignment = Alignment.Top,
          horizontalArrangement = Arrangement.spacedBy(6.dp),
        ) {
          Icon(
            Icons.Rounded.Info,
            contentDescription = null,
            tint = MaterialTheme.colorScheme.primary,
            modifier = Modifier.padding(top = 1.dp).size(15.dp),
          )
          Text(
            lStr(R.string.duration_helper_explanation),
            style = MaterialTheme.typography.labelSmall,
            color = OpsTheme.colors.inkMuted,
          )
        }
        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
          Icon(Icons.Rounded.Timer, contentDescription = null, tint = MaterialTheme.colorScheme.primary, modifier = Modifier.size(16.dp))
          Text(lStr(R.string.duration_quick_label), style = MaterialTheme.typography.labelMedium, color = OpsTheme.colors.inkMuted)
        }
        Row(
          modifier = Modifier
            .fillMaxWidth()
            .horizontalScroll(rememberScrollState()),
          horizontalArrangement = Arrangement.spacedBy(8.dp),
        ) {
          WorldTimeHelper.QUICK_DURATION_MINUTES.forEach { min ->
            val label = "+${WorldTimeHelper.formatCompactDuration(min)}"
            val isSelected = currentDurationMin == min
            FilterChip(
              selected = isSelected,
              enabled = enabled,
              onClick = { applyQuickOrCustomDuration(min) },
              colors = FilterChipDefaults.filterChipColors(
                selectedContainerColor = MaterialTheme.colorScheme.primary,
                selectedLabelColor = MaterialTheme.colorScheme.onPrimary,
              ),
              label = { Text(label, fontWeight = if (isSelected) FontWeight.Bold else FontWeight.Medium) },
              modifier = Modifier.heightIn(min = 48.dp).testTag("${testTagPrefix}_dur_${min}m"),
            )
          }
        }
      }

      // Inline Custom Duration Input (Minutes / Hours / Days)
      Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
        Row(
          modifier = Modifier.fillMaxWidth(),
          horizontalArrangement = Arrangement.spacedBy(8.dp),
          verticalAlignment = Alignment.CenterVertically,
        ) {
          OutlinedTextField(
            value = customAmount,
            onValueChange = { raw -> customAmount = raw.filter(Char::isDigit).take(6) },
            enabled = enabled,
            singleLine = true,
            label = { Text(lStr(R.string.duration_custom_label)) },
            placeholder = { Text("1") },
            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
            isError = customValidation is DurationValidationResult.EmptyOrZero || customValidation is DurationValidationResult.ExceedsMax,
            modifier = Modifier
              .weight(0.95f)
              .testTag("${testTagPrefix}_custom_dur_input"),
          )
          DurationUnitSegmentedRow(
            selected = customUnit,
            enabled = enabled,
            onSelect = { customUnit = it },
            modifier = Modifier.weight(1.55f),
          )
        }
        Button(
          onClick = {
            val valid = customValidation as? DurationValidationResult.Valid ?: return@Button
            applyQuickOrCustomDuration(valid.totalMinutes)
          },
          enabled = enabled && customValidation is DurationValidationResult.Valid,
          modifier = Modifier
            .fillMaxWidth()
            .height(48.dp)
            .testTag("${testTagPrefix}_custom_dur_apply"),
        ) {
          Icon(Icons.Rounded.Timer, contentDescription = null, modifier = Modifier.size(16.dp))
          Spacer(Modifier.width(6.dp))
          val applySuffix = (customValidation as? DurationValidationResult.Valid)
            ?.let { " (+${WorldTimeHelper.formatCompactDuration(it.totalMinutes)})" }
            .orEmpty()
          Text("${lStr(R.string.duration_apply)}$applySuffix")
        }

        when (customValidation) {
          DurationValidationResult.EmptyOrZero -> Text(
            lStr(R.string.duration_error_zero),
            style = MaterialTheme.typography.labelSmall,
            color = OpsTheme.colors.critical,
          )
          DurationValidationResult.ExceedsMax -> Text(
            lStr(R.string.duration_error_max),
            style = MaterialTheme.typography.labelSmall,
            color = OpsTheme.colors.critical,
          )
          is DurationValidationResult.Valid -> if (customValidation.isShortWindow) {
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(4.dp)) {
              Icon(Icons.Rounded.Warning, contentDescription = null, tint = OpsTheme.colors.warning, modifier = Modifier.size(14.dp))
              Text(
                lStr(R.string.duration_short_warning),
                style = MaterialTheme.typography.labelSmall,
                color = OpsTheme.colors.warning,
              )
            }
          } else if (customValidation.isLongWindow) {
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(4.dp)) {
              Icon(Icons.Rounded.Warning, contentDescription = null, tint = OpsTheme.colors.warning, modifier = Modifier.size(14.dp))
              Text(
                lStr(R.string.duration_long_warning),
                style = MaterialTheme.typography.labelSmall,
                color = OpsTheme.colors.warning,
              )
            }
          }
          null -> Unit
        }
      }

      if (autoAdjustNote != null) {
        Text(
          autoAdjustNote!!,
          style = MaterialTheme.typography.labelSmall,
          color = OpsTheme.colors.warning,
        )
      }

      if (preview != null) {
        HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
        val hasDurationWarning = isLongWindow || isShortWindow
        val borderColor = if (preview.isInvalidOrder || preview.hasParseError) {
          OpsTheme.colors.critical.copy(alpha = 0.55f)
        } else if (hasDurationWarning) {
          OpsTheme.colors.warning.copy(alpha = 0.55f)
        } else {
          MaterialTheme.colorScheme.outlineVariant
        }
        val bgColor = if (preview.isInvalidOrder || preview.hasParseError) {
          OpsTheme.colors.criticalContainer.copy(alpha = 0.55f)
        } else {
          MaterialTheme.colorScheme.surface
        }
        Surface(
          shape = MaterialTheme.shapes.small,
          color = bgColor,
          border = BorderStroke(1.dp, borderColor),
          modifier = Modifier.fillMaxWidth(),
        ) {
          Column(
            modifier = Modifier
              .fillMaxWidth()
              .padding(horizontal = 10.dp, vertical = 8.dp),
            verticalArrangement = Arrangement.spacedBy(4.dp),
          ) {
            Row(
              modifier = Modifier.fillMaxWidth(),
              horizontalArrangement = Arrangement.SpaceBetween,
              verticalAlignment = Alignment.CenterVertically,
            ) {
              Text(
                preview.primaryLine,
                style = MaterialTheme.typography.labelMedium,
                fontWeight = FontWeight.SemiBold,
                color = if (preview.isInvalidOrder || preview.hasParseError) OpsTheme.colors.critical else MaterialTheme.colorScheme.onSurface,
                modifier = Modifier.weight(1f),
              )
              if (preview.durationLabel != null) {
                Spacer(Modifier.width(6.dp))
                StatusPill(
                  text = preview.durationLabel,
                  containerColor = if (hasDurationWarning) OpsTheme.colors.warningContainer else MaterialTheme.colorScheme.primaryContainer,
                  contentColor = if (hasDurationWarning) OpsTheme.colors.warning else MaterialTheme.colorScheme.onPrimaryContainer,
                )
              }
            }
            Text(
              preview.utcHint,
              fontFamily = JetBrainsMonoFontFamily,
              style = MaterialTheme.typography.labelSmall,
              color = OpsTheme.colors.inkMuted,
            )
            if (isShortWindow && !preview.isInvalidOrder) {
              Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                Icon(Icons.Rounded.Warning, contentDescription = null, tint = OpsTheme.colors.warning, modifier = Modifier.size(14.dp))
                Text(
                  lStr(R.string.duration_short_warning),
                  style = MaterialTheme.typography.labelSmall,
                  color = OpsTheme.colors.warning,
                )
              }
            }
            if (isLongWindow && !preview.isInvalidOrder) {
              Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                Icon(Icons.Rounded.Warning, contentDescription = null, tint = OpsTheme.colors.warning, modifier = Modifier.size(14.dp))
                Text(
                  lStr(R.string.duration_long_warning),
                  style = MaterialTheme.typography.labelSmall,
                  color = OpsTheme.colors.warning,
                )
              }
            }
            if (preview.isInvalidOrder) {
              Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(4.dp),
              ) {
                Icon(Icons.Rounded.Warning, contentDescription = null, tint = OpsTheme.colors.critical, modifier = Modifier.size(14.dp))
                Text(
                  lStr(R.string.time_window_invalid_order),
                  style = MaterialTheme.typography.labelSmall,
                  color = OpsTheme.colors.critical,
                )
              }
            }
          }
        }
      }
    }
  }

  if (showTzSheet) {
    WorldTimezonePickerSheet(
      selectedTimezoneId = activeTzId,
      onSelectTimezone = { tz -> activeTzId = tz },
      onDismiss = { showTzSheet = false },
    )
  }

  pickerTarget?.let { target ->
    if (pickerStep == PickerStep.DATE) {
      val initialPickerUtc = remember(draftYear, draftMonth, draftDay) {
        WorldTimeHelper.toPickerUtcDayMillis(draftYear, draftMonth, draftDay)
      }
      val datePickerState = rememberDatePickerState(initialSelectedDateMillis = initialPickerUtc)
      DatePickerDialog(
        onDismissRequest = { pickerTarget = null },
        confirmButton = {
          TextButton(
            onClick = {
              val pickedMs = datePickerState.selectedDateMillis ?: initialPickerUtc
              val (y, m, d) = WorldTimeHelper.fromPickerUtcDayMillis(pickedMs)
              draftYear = y
              draftMonth = m
              draftDay = d
              pickerStep = PickerStep.TIME
            },
          ) {
            Text(lStr(R.string.time_picker_next_clock))
          }
        },
        dismissButton = {
          TextButton(onClick = { pickerTarget = null }) {
            Text(lStr(R.string.action_cancel))
          }
        },
      ) {
        DatePicker(
          state = datePickerState,
          title = {
            Text(
              lStr(
                if (target == WindowTarget.START) R.string.time_picker_pick_start_date
                else R.string.time_picker_pick_end_date,
              ),
              style = MaterialTheme.typography.titleMedium,
              modifier = Modifier.padding(start = 24.dp, end = 24.dp, top = 16.dp),
            )
          },
        )
      }
    } else {
      val timePickerState = rememberTimePickerState(
        initialHour = draftHour24,
        initialMinute = draftMinute,
        is24Hour = false,
      )
      AlertDialog(
        onDismissRequest = { pickerTarget = null },
        title = {
          Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
            Text(
              lStr(
                if (target == WindowTarget.START) R.string.time_picker_pick_start_time
                else R.string.time_picker_pick_end_time,
              ),
              style = MaterialTheme.typography.titleMedium,
              fontWeight = FontWeight.Bold,
            )
            Text(
              WorldTimeHelper.formatChipLabel(activeTzId),
              style = MaterialTheme.typography.labelSmall,
              color = OpsTheme.colors.inkMuted,
            )
          }
        },
        text = {
          TimePicker(state = timePickerState)
        },
        confirmButton = {
          TextButton(
            onClick = {
              val baseChosenMs = WorldTimeHelper.combineLocalPartsToEpochMs(
                year = draftYear,
                monthZeroBased = draftMonth,
                dayOfMonth = draftDay,
                hour24 = timePickerState.hour,
                minute = timePickerState.minute,
                tzId = activeTzId,
              )
              val chosenMs = baseChosenMs + draftSecond * WorldTimeHelper.SECOND_MS
              val chosenIso = WorldTimeHelper.toIsoUtc(chosenMs)
              if (target == WindowTarget.START) {
                val curEndMs = WorldTimeHelper.parseIsoUtcMs(endUtc)
                if (curEndMs != null && curEndMs < chosenMs) {
                  val bumpedEndIso = WorldTimeHelper.toIsoUtc(
                    chosenMs + defaultDurationMin * WorldTimeHelper.MINUTE_MS,
                  )
                  onChangeWindow(chosenIso, bumpedEndIso)
                  autoAdjustNote = endAdjustedMsg
                } else {
                  onChangeWindow(chosenIso, endUtc)
                  autoAdjustNote = null
                }
              } else {
                onChangeWindow(startUtc, chosenIso)
                autoAdjustNote = null
              }
              pickerTarget = null
            },
          ) {
            Text(lStr(R.string.action_confirm))
          }
        },
        dismissButton = {
          Row {
            TextButton(onClick = { pickerStep = PickerStep.DATE }) {
              Text(lStr(R.string.time_picker_back_date))
            }
            TextButton(onClick = { pickerTarget = null }) {
              Text(lStr(R.string.action_cancel))
            }
          }
        },
      )
    }
  }
}

@Composable
private fun TimeSlotButtonRow(
  label: String,
  formattedValue: String?,
  emptyHint: String,
  enabled: Boolean,
  onPick: () -> Unit,
  onClear: (() -> Unit)?,
  testTag: String,
) {
  Surface(
    shape = MaterialTheme.shapes.small,
    color = MaterialTheme.colorScheme.surface,
    border = BorderStroke(
      1.dp,
      if (formattedValue != null) MaterialTheme.colorScheme.primary.copy(alpha = 0.45f)
      else MaterialTheme.colorScheme.outlineVariant,
    ),
    modifier = Modifier
      .fillMaxWidth()
      .heightIn(min = 54.dp)
      .clickable(enabled = enabled, onClick = onPick)
      .testTag(testTag),
  ) {
    Row(
      modifier = Modifier
        .fillMaxWidth()
        .padding(start = 12.dp, end = 4.dp, top = 6.dp, bottom = 6.dp),
      verticalAlignment = Alignment.CenterVertically,
      horizontalArrangement = Arrangement.spacedBy(10.dp),
    ) {
      Icon(
        Icons.Rounded.Schedule,
        contentDescription = null,
        tint = if (formattedValue != null) MaterialTheme.colorScheme.primary else OpsTheme.colors.inkMuted,
        modifier = Modifier.size(20.dp),
      )
      Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(1.dp)) {
        Text(
          label,
          style = MaterialTheme.typography.labelSmall,
          color = OpsTheme.colors.inkMuted,
        )
        Text(
          formattedValue ?: emptyHint,
          style = MaterialTheme.typography.bodyMedium,
          fontWeight = if (formattedValue != null) FontWeight.SemiBold else FontWeight.Normal,
          color = if (formattedValue != null) MaterialTheme.colorScheme.onSurface else OpsTheme.colors.inkMuted,
          maxLines = 1,
          overflow = TextOverflow.Ellipsis,
        )
      }
      if (onClear != null && enabled) {
        IconButton(onClick = onClear) {
          Icon(
            Icons.Rounded.Close,
            contentDescription = lStr(R.string.action_clear),
            tint = OpsTheme.colors.inkMuted,
            modifier = Modifier.size(18.dp),
          )
        }
      } else {
        Spacer(Modifier.width(8.dp))
      }
    }
  }
}

/**
 * Clickable calendar date picker field for ISO `yyyy-MM-dd` dates (Insights Snapshot Date).
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun IsoDatePickerField(
  dateIso: String,
  onDateSelected: (String) -> Unit,
  label: String,
  enabled: Boolean = true,
  modifier: Modifier = Modifier,
  testTag: String = "iso_date_picker_field",
) {
  val tzId = LocalPreferredTimezoneId.current
  var showDialog by remember { mutableStateOf(false) }

  Surface(
    shape = MaterialTheme.shapes.small,
    color = MaterialTheme.colorScheme.surface,
    border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline),
    modifier = modifier
      .heightIn(min = 56.dp)
      .clickable(enabled = enabled, onClick = { showDialog = true })
      .testTag(testTag),
  ) {
    Row(
      modifier = Modifier
        .fillMaxWidth()
        .padding(horizontal = 12.dp, vertical = 8.dp),
      verticalAlignment = Alignment.CenterVertically,
      horizontalArrangement = Arrangement.spacedBy(8.dp),
    ) {
      Icon(
        Icons.Rounded.CalendarMonth,
        contentDescription = label,
        tint = MaterialTheme.colorScheme.primary,
        modifier = Modifier.size(20.dp),
      )
      Column(modifier = Modifier.weight(1f)) {
        Text(label, style = MaterialTheme.typography.labelSmall, color = OpsTheme.colors.inkMuted, maxLines = 1)
        Text(
          dateIso.ifBlank { WorldTimeHelper.formatDateInTz(tzId = tzId) },
          style = MaterialTheme.typography.bodyMedium,
          fontWeight = FontWeight.Medium,
          maxLines = 1,
          overflow = TextOverflow.Ellipsis,
        )
      }
    }
  }

  if (showDialog) {
    val initialMs = remember(dateIso, tzId) { WorldTimeHelper.parseIsoDateToPickerUtcMs(dateIso, tzId) }
    val state = rememberDatePickerState(initialSelectedDateMillis = initialMs)
    DatePickerDialog(
      onDismissRequest = { showDialog = false },
      confirmButton = {
        TextButton(
          onClick = {
            val chosen = state.selectedDateMillis ?: initialMs
            onDateSelected(WorldTimeHelper.pickerUtcMsToIsoDate(chosen))
            showDialog = false
          },
        ) {
          Text(lStr(R.string.action_confirm))
        }
      },
      dismissButton = {
        TextButton(onClick = { showDialog = false }) {
          Text(lStr(R.string.action_cancel))
        }
      },
    ) {
      DatePicker(state = state)
    }
  }
}
