package com.example.ui.components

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
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.Logout
import androidx.compose.material.icons.rounded.Build
import androidx.compose.material.icons.rounded.DeleteSweep
import androidx.compose.material.icons.rounded.Fingerprint
import androidx.compose.material.icons.rounded.HealthAndSafety
import androidx.compose.material.icons.rounded.Language
import androidx.compose.material.icons.rounded.Lock
import androidx.compose.material.icons.rounded.Palette
import androidx.compose.material.icons.rounded.Public
import androidx.compose.material.icons.rounded.Security
import androidx.compose.material.icons.rounded.Storage
import androidx.compose.material.icons.rounded.Timer
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.SegmentedButton
import androidx.compose.material3.SegmentedButtonDefaults
import androidx.compose.material3.SingleChoiceSegmentedButtonRow
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import com.example.R
import com.example.core.AdminConstants
import com.example.core.AppLanguageMode
import com.example.core.DurationUnit
import com.example.core.DurationValidationResult
import com.example.core.WorldTimeHelper
import com.example.model.AppLockConfig
import com.example.model.ContractCheckSeverity
import com.example.model.ContractInspectorReport
import com.example.model.SparkQuotaState
import com.example.security.BiometricUnlockHelper
import com.example.ui.theme.JetBrainsMonoFontFamily
import com.example.ui.theme.OpsTheme
import com.example.ui.theme.ThemeMode

private enum class SettingsConfirmAction {
  SIGN_OUT,
  CLEAR_CACHE,
  DISABLE_APP_LOCK,
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun SettingsAndQuotaSheet(
  themeMode: ThemeMode,
  languageMode: AppLanguageMode,
  preferredTimezoneId: String,
  defaultDurationMinutes: Int,
  cacheTtlMinutes: Int,
  safeModeEnabled: Boolean,
  deviceLockEnabled: Boolean,
  appLockConfig: AppLockConfig,
  quota: SparkQuotaState,
  onSelectTheme: (ThemeMode) -> Unit,
  onSelectLanguage: (AppLanguageMode) -> Unit,
  onSelectTimezone: (String) -> Unit,
  onSelectDefaultDuration: (Int) -> Unit,
  onSelectTtl: (Int) -> Unit,
  onToggleSafeMode: (Boolean) -> Unit,
  onToggleDeviceLock: (Boolean) -> Unit,
  onOpenPinSetup: () -> Unit,
  onToggleBiometric: (Boolean) -> Unit,
  onDisableAppLock: () -> Unit,
  onLockNow: () -> Unit,
  onClearCache: () -> Unit,
  onSignOut: () -> Unit,
  onDismiss: () -> Unit,
  canInspectContract: Boolean = false,
  canRepairManifest: Boolean = false,
  canRepairNotices: Boolean = false,
  isInspectingContract: Boolean = false,
  isSavingRepair: Boolean = false,
  inspectorReport: ContractInspectorReport? = null,
  onRunContractInspector: () -> Unit = {},
  onRepairSyncManifest: () -> Unit = {},
  onRepairLegacyNotices: () -> Unit = {},
) {
  var pendingConfirm by remember { mutableStateOf<SettingsConfirmAction?>(null) }
  var pendingSwitch by remember { mutableStateOf<SwitchConfirmRequest?>(null) }
  var showTimezonePicker by remember { mutableStateOf(false) }
  var inspectorExpanded by remember { mutableStateOf(false) }
  var customDurText by remember { mutableStateOf("") }
  var customDurUnit by remember { mutableStateOf(DurationUnit.MINUTES) }
  val bioLabel = lStr(R.string.switch_label_biometric)
  val bioOnImpact = lStr(R.string.switch_impact_biometric_on)
  val bioOffImpact = lStr(R.string.switch_impact_biometric_off)
  val safeLabel = lStr(R.string.switch_label_safe_mode)
  val safeOnImpact = lStr(R.string.switch_impact_safe_mode_on)
  val safeOffImpact = lStr(R.string.confirm_unlock_write_msg)
  val safeOffBtn = lStr(R.string.confirm_unlock_write_btn)
  val devLockLabel = lStr(R.string.switch_label_device_lock)
  val devLockOnImpact = lStr(R.string.switch_impact_default_local)
  val devLockOffImpact = lStr(R.string.switch_impact_device_lock_off)

  ModalBottomSheet(
    onDismissRequest = onDismiss,
    containerColor = MaterialTheme.colorScheme.surface,
    tonalElevation = 0.dp,
    shape = MaterialTheme.shapes.extraLarge,
  ) {
    Column(
      modifier = Modifier
        .fillMaxWidth()
        .verticalScroll(rememberScrollState())
        .padding(horizontal = 20.dp)
        .padding(bottom = 28.dp),
      verticalArrangement = Arrangement.spacedBy(14.dp),
    ) {
      Column {
        Text(lStr(R.string.settings_title), style = MaterialTheme.typography.headlineSmall, fontWeight = FontWeight.Bold)
        Text(lStr(R.string.settings_subtitle), style = MaterialTheme.typography.bodySmall, color = OpsTheme.colors.inkMuted)
      }

      // 1. Security & App Lock Group
      OpsCard {
        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
          Icon(Icons.Rounded.Security, contentDescription = null, tint = MaterialTheme.colorScheme.primary, modifier = Modifier.size(18.dp))
          Text(lStr(R.string.settings_security_title), style = MaterialTheme.typography.titleMedium)
        }

        Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
          Column(modifier = Modifier.weight(1f)) {
            Text(lStr(R.string.settings_pin_lock_title), style = MaterialTheme.typography.titleSmall)
            Text(
              if (appLockConfig.lockEnabled) lStr(R.string.settings_pin_lock_active, appLockConfig.pinLength) else lStr(R.string.settings_pin_lock_inactive),
              style = MaterialTheme.typography.bodySmall,
              color = OpsTheme.colors.inkMuted,
            )
          }
          StatusPill(
            text = lStr(if (appLockConfig.lockEnabled) R.string.badge_on else R.string.badge_off),
            containerColor = if (appLockConfig.lockEnabled) OpsTheme.colors.healthyContainer else OpsTheme.colors.well,
            contentColor = if (appLockConfig.lockEnabled) OpsTheme.colors.healthy else OpsTheme.colors.inkMuted,
          )
        }

        Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
          OutlinedButton(onClick = onOpenPinSetup, modifier = Modifier.weight(1f).height(48.dp)) {
            Icon(Icons.Rounded.Lock, contentDescription = null, modifier = Modifier.size(16.dp))
            Spacer(Modifier.width(6.dp))
            Text(lStr(if (appLockConfig.lockEnabled) R.string.settings_change_pin else R.string.settings_set_pin))
          }
          if (appLockConfig.lockEnabled) {
            OutlinedButton(
              onClick = { pendingConfirm = SettingsConfirmAction.DISABLE_APP_LOCK },
              colors = ButtonDefaults.outlinedButtonColors(contentColor = OpsTheme.colors.critical),
              modifier = Modifier.weight(1f).height(48.dp),
            ) {
              Text(lStr(R.string.settings_disable_lock))
            }
          }
        }

        if (appLockConfig.lockEnabled) {
          OutlinedButton(
            onClick = {
              onDismiss()
              onLockNow()
            },
            modifier = Modifier.fillMaxWidth().height(48.dp),
          ) {
            Icon(Icons.Rounded.Lock, contentDescription = null, modifier = Modifier.size(16.dp))
            Spacer(Modifier.width(6.dp))
            Text(lStr(R.string.settings_lock_now))
          }
        }

        if (BiometricUnlockHelper.canUseBiometricPrompt() && appLockConfig.lockEnabled) {
          Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
            Row(modifier = Modifier.weight(1f), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
              Icon(Icons.Rounded.Fingerprint, contentDescription = null, tint = MaterialTheme.colorScheme.primary, modifier = Modifier.size(20.dp))
              Column {
                Text(lStr(R.string.settings_biometric_title), style = MaterialTheme.typography.titleSmall)
                Text(lStr(R.string.settings_biometric_subtitle), style = MaterialTheme.typography.bodySmall, color = OpsTheme.colors.inkMuted)
              }
            }
            Switch(
              checked = appLockConfig.biometricEnabled,
              onCheckedChange = { next ->
                pendingSwitch = SwitchConfirmRequest(
                  keyName = "biometric_enabled",
                  title = bioLabel,
                  newValue = next,
                  impactMessage = if (next) bioOnImpact else bioOffImpact,
                  riskLevel = SwitchRiskLevel.STANDARD,
                  onConfirm = { onToggleBiometric(next) },
                )
              },
            )
          }
        }

        Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
          Column(modifier = Modifier.weight(1f)) {
            Text(lStr(R.string.settings_safe_mode_title), style = MaterialTheme.typography.titleSmall)
            Text(lStr(R.string.settings_safe_mode_subtitle), style = MaterialTheme.typography.bodySmall, color = OpsTheme.colors.inkMuted)
          }
          Switch(
            checked = safeModeEnabled,
            onCheckedChange = { wantSafe ->
              pendingSwitch = SwitchConfirmRequest(
                keyName = "safe_mode_read_only",
                title = safeLabel,
                newValue = wantSafe,
                impactMessage = if (wantSafe) safeOnImpact else safeOffImpact,
                riskLevel = if (wantSafe) SwitchRiskLevel.STANDARD else SwitchRiskLevel.HIGH_RISK,
                confirmLabel = if (wantSafe) null else safeOffBtn,
                onConfirm = { onToggleSafeMode(wantSafe) },
              )
            },
          )
        }

        Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
          Column(modifier = Modifier.weight(1f)) {
            Text(lStr(R.string.settings_device_lock_title), style = MaterialTheme.typography.titleSmall)
            Text(lStr(R.string.settings_device_lock_subtitle), style = MaterialTheme.typography.bodySmall, color = OpsTheme.colors.inkMuted)
          }
          Switch(
            checked = deviceLockEnabled,
            onCheckedChange = { next ->
              pendingSwitch = SwitchConfirmRequest(
                keyName = "device_lock_required",
                title = devLockLabel,
                newValue = next,
                impactMessage = if (next) devLockOnImpact else devLockOffImpact,
                riskLevel = if (next) SwitchRiskLevel.STANDARD else SwitchRiskLevel.HIGH_RISK,
                onConfirm = { onToggleDeviceLock(next) },
              )
            },
          )
        }
      }

      // 2. Appearance Group
      OpsCard {
        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
          Icon(Icons.Rounded.Palette, contentDescription = null, tint = MaterialTheme.colorScheme.primary, modifier = Modifier.size(18.dp))
          Text(lStr(R.string.settings_appearance_title), style = MaterialTheme.typography.titleMedium)
        }
        val modes = ThemeMode.entries
        SingleChoiceSegmentedButtonRow(modifier = Modifier.fillMaxWidth()) {
          modes.forEachIndexed { idx, mode ->
            val selected = themeMode == mode
            val labelRes = when (mode) {
              ThemeMode.SYSTEM -> R.string.settings_theme_system
              ThemeMode.LIGHT -> R.string.settings_theme_light
              ThemeMode.DARK -> R.string.settings_theme_dark
            }
            SegmentedButton(
              selected = selected,
              onClick = { onSelectTheme(mode) },
              shape = SegmentedButtonDefaults.itemShape(idx, modes.size),
              colors = SegmentedButtonDefaults.colors(
                activeContainerColor = MaterialTheme.colorScheme.primary,
                activeContentColor = MaterialTheme.colorScheme.onPrimary,
              ),
              modifier = Modifier.height(48.dp),
            ) { Text(lStr(labelRes), fontWeight = if (selected) FontWeight.Bold else FontWeight.Medium) }
          }
        }
      }

      // 3. Language Group (Live switch without Activity recreation)
      OpsCard {
        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
          Icon(Icons.Rounded.Language, contentDescription = null, tint = MaterialTheme.colorScheme.primary, modifier = Modifier.size(18.dp))
          Text(lStr(R.string.settings_language_title), style = MaterialTheme.typography.titleMedium)
        }
        val languages = AppLanguageMode.entries
        SingleChoiceSegmentedButtonRow(modifier = Modifier.fillMaxWidth()) {
          languages.forEachIndexed { idx, mode ->
            val selected = languageMode == mode
            val labelRes = when (mode) {
              AppLanguageMode.SYSTEM -> R.string.settings_language_system
              AppLanguageMode.EN -> R.string.settings_language_en
              AppLanguageMode.BN -> R.string.settings_language_bn
            }
            SegmentedButton(
              selected = selected,
              onClick = { onSelectLanguage(mode) },
              shape = SegmentedButtonDefaults.itemShape(idx, languages.size),
              colors = SegmentedButtonDefaults.colors(
                activeContainerColor = MaterialTheme.colorScheme.primary,
                activeContentColor = MaterialTheme.colorScheme.onPrimary,
              ),
              modifier = Modifier
                .height(48.dp)
                .testTag("lang_mode_${mode.name.lowercase()}"),
            ) {
              Text(
                lStr(labelRes),
                fontWeight = if (selected) FontWeight.Bold else FontWeight.Medium,
                maxLines = 1,
              )
            }
          }
        }
        Text(
          lStr(R.string.settings_language_note),
          style = MaterialTheme.typography.bodySmall,
          color = OpsTheme.colors.inkMuted,
        )
      }

      // 3b. Default Timezone Group (BD default, all world timezones)
      OpsCard {
        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
          Icon(Icons.Rounded.Public, contentDescription = null, tint = MaterialTheme.colorScheme.primary, modifier = Modifier.size(18.dp))
          Text(lStr(R.string.settings_timezone_title), style = MaterialTheme.typography.titleMedium)
        }
        Row(
          modifier = Modifier.fillMaxWidth(),
          horizontalArrangement = Arrangement.SpaceBetween,
          verticalAlignment = Alignment.CenterVertically,
        ) {
          Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
            Text(
              WorldTimeHelper.friendlyCityName(preferredTimezoneId),
              style = MaterialTheme.typography.titleSmall,
              fontWeight = FontWeight.SemiBold,
            )
            Text(
              "${WorldTimeHelper.normalizeTimezoneId(preferredTimezoneId)} · ${WorldTimeHelper.formatOffsetLabel(preferredTimezoneId)}",
              fontFamily = JetBrainsMonoFontFamily,
              style = MaterialTheme.typography.labelSmall,
              color = OpsTheme.colors.inkMuted,
            )
          }
          OutlinedButton(
            onClick = { showTimezonePicker = true },
            modifier = Modifier.height(48.dp).testTag("settings_tz_change_btn"),
          ) {
            Text(lStr(R.string.settings_timezone_change))
          }
        }
        Text(
          lStr(R.string.settings_timezone_note),
          style = MaterialTheme.typography.bodySmall,
          color = OpsTheme.colors.inkMuted,
        )
      }

      // 3c. Default Schedule Duration Group (Default 10m, customizable 1m..365d)
      OpsCard {
        val customDurValidation = remember(customDurText, customDurUnit) {
          if (customDurText.isBlank()) null
          else WorldTimeHelper.validateCustomDuration(customDurText, customDurUnit)
        }
        Row(
          modifier = Modifier.fillMaxWidth(),
          horizontalArrangement = Arrangement.SpaceBetween,
          verticalAlignment = Alignment.CenterVertically,
        ) {
          Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            Icon(Icons.Rounded.Timer, contentDescription = null, tint = MaterialTheme.colorScheme.primary, modifier = Modifier.size(18.dp))
            Text(lStr(R.string.settings_duration_title), style = MaterialTheme.typography.titleMedium)
          }
          StatusPill(
            text = WorldTimeHelper.formatCompactDuration(defaultDurationMinutes),
            containerColor = MaterialTheme.colorScheme.primaryContainer,
            contentColor = MaterialTheme.colorScheme.onPrimaryContainer,
          )
        }
        Text(
          lStr(R.string.settings_duration_current, WorldTimeHelper.formatCompactDuration(defaultDurationMinutes)),
          style = MaterialTheme.typography.bodySmall,
          color = OpsTheme.colors.inkMuted,
        )
        Row(
          modifier = Modifier
            .fillMaxWidth()
            .horizontalScroll(rememberScrollState()),
          horizontalArrangement = Arrangement.spacedBy(8.dp),
        ) {
          WorldTimeHelper.SETTINGS_DURATION_PRESETS_MIN.forEach { presetMin ->
            val selected = defaultDurationMinutes == presetMin
            FilterChip(
              selected = selected,
              onClick = { onSelectDefaultDuration(presetMin) },
              colors = FilterChipDefaults.filterChipColors(
                selectedContainerColor = MaterialTheme.colorScheme.primary,
                selectedLabelColor = MaterialTheme.colorScheme.onPrimary,
              ),
              label = { Text(WorldTimeHelper.formatCompactDuration(presetMin)) },
              modifier = Modifier.heightIn(min = 48.dp).testTag("settings_dur_${presetMin}m"),
            )
          }
        }
        Row(
          modifier = Modifier.fillMaxWidth(),
          horizontalArrangement = Arrangement.spacedBy(8.dp),
          verticalAlignment = Alignment.CenterVertically,
        ) {
          OutlinedTextField(
            value = customDurText,
            onValueChange = { raw -> customDurText = raw.filter(Char::isDigit).take(6) },
            singleLine = true,
            label = { Text(lStr(R.string.duration_custom_label)) },
            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
            isError = customDurValidation is DurationValidationResult.EmptyOrZero || customDurValidation is DurationValidationResult.ExceedsMax,
            modifier = Modifier.weight(0.95f).testTag("settings_dur_custom_input"),
          )
          val units = DurationUnit.entries
          SingleChoiceSegmentedButtonRow(modifier = Modifier.weight(1.55f)) {
            units.forEachIndexed { idx, unit ->
              val labelRes = when (unit) {
                DurationUnit.MINUTES -> R.string.duration_unit_min
                DurationUnit.HOURS -> R.string.duration_unit_hr
                DurationUnit.DAYS -> R.string.duration_unit_day
              }
              val selected = customDurUnit == unit
              SegmentedButton(
                selected = selected,
                onClick = { customDurUnit = unit },
                shape = SegmentedButtonDefaults.itemShape(idx, units.size),
                colors = SegmentedButtonDefaults.colors(
                  activeContainerColor = MaterialTheme.colorScheme.primary,
                  activeContentColor = MaterialTheme.colorScheme.onPrimary,
                ),
                modifier = Modifier.height(48.dp),
              ) {
                Text(lStr(labelRes), style = MaterialTheme.typography.labelSmall, maxLines = 1)
              }
            }
          }
        }
        Button(
          onClick = {
            val valid = customDurValidation as? DurationValidationResult.Valid ?: return@Button
            onSelectDefaultDuration(valid.totalMinutes)
            customDurText = ""
          },
          enabled = customDurValidation is DurationValidationResult.Valid,
          modifier = Modifier.fillMaxWidth().height(48.dp).testTag("settings_dur_custom_save"),
        ) {
          Text(lStr(R.string.duration_apply))
        }
        when (customDurValidation) {
          DurationValidationResult.EmptyOrZero -> Text(lStr(R.string.duration_error_zero), style = MaterialTheme.typography.labelSmall, color = OpsTheme.colors.critical)
          DurationValidationResult.ExceedsMax -> Text(lStr(R.string.duration_error_max), style = MaterialTheme.typography.labelSmall, color = OpsTheme.colors.critical)
          is DurationValidationResult.Valid -> if (customDurValidation.isLongWindow) {
            Text(lStr(R.string.duration_long_warning), style = MaterialTheme.typography.labelSmall, color = OpsTheme.colors.warning)
          }
          null -> Unit
        }
        Text(
          lStr(R.string.settings_duration_note),
          style = MaterialTheme.typography.bodySmall,
          color = OpsTheme.colors.inkMuted,
        )
      }

      // 4. Read-Saver & Spark Quota Group
      OpsCard {
        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
          Icon(Icons.Rounded.Storage, contentDescription = null, tint = MaterialTheme.colorScheme.primary, modifier = Modifier.size(18.dp))
          Text(lStr(R.string.settings_cache_title), style = MaterialTheme.typography.titleMedium)
        }
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
          AdminConstants.CACHE_TTL_OPTIONS_MIN.forEach { min ->
            val isSelected = cacheTtlMinutes == min
            FilterChip(
              selected = isSelected,
              onClick = { onSelectTtl(min) },
              colors = FilterChipDefaults.filterChipColors(
                selectedContainerColor = MaterialTheme.colorScheme.primary,
                selectedLabelColor = MaterialTheme.colorScheme.onPrimary,
              ),
              label = {
                Text(
                  if (min == 30) lStr(R.string.settings_cache_ttl_default, min)
                  else lStr(R.string.settings_cache_ttl_min, min),
                )
              },
            )
          }
        }
        Text(
          lStr(R.string.settings_quota_today, quota.utcDate, quota.reads, quota.writes, quota.deletes),
          fontFamily = JetBrainsMonoFontFamily,
          style = MaterialTheme.typography.labelSmall,
          color = OpsTheme.colors.inkMuted,
        )
        OutlinedButton(
          onClick = { pendingConfirm = SettingsConfirmAction.CLEAR_CACHE },
          modifier = Modifier.fillMaxWidth().height(48.dp),
        ) {
          Icon(Icons.Rounded.DeleteSweep, contentDescription = null)
          Spacer(Modifier.width(6.dp))
          Text(lStr(R.string.settings_clear_cache_button))
        }
      }

      // 4b. Contract & Manifest Inspector (Admin / Super Admin on-demand diagnostic, 3 reads)
      if (canInspectContract) {
        val hasIssue = inspectorReport != null && (inspectorReport.hasManifestRepairNeeded || inspectorReport.hasNoticesRepairNeeded || inspectorReport.remoteFlagsChecks.any { it.severity != ContractCheckSeverity.OK })
        CollapsibleOpsCard(
          title = lStr(R.string.inspector_title),
          subtitle = lStr(R.string.inspector_subtitle),
          icon = Icons.Rounded.HealthAndSafety,
          statusText = when {
            inspectorReport == null -> lStr(R.string.status_not_set)
            hasIssue -> "CHECK"
            else -> lStr(R.string.inspector_all_ok)
          },
          statusContainerColor = when {
            inspectorReport == null -> OpsTheme.colors.well
            hasIssue -> OpsTheme.colors.warningContainer
            else -> OpsTheme.colors.healthyContainer
          },
          statusContentColor = when {
            inspectorReport == null -> OpsTheme.colors.inkMuted
            hasIssue -> OpsTheme.colors.warning
            else -> OpsTheme.colors.healthy
          },
          expanded = inspectorExpanded,
          onToggleExpand = { inspectorExpanded = !inspectorExpanded },
          toggleTag = "toggle_contract_inspector_card",
        ) {
          Button(
            onClick = onRunContractInspector,
            enabled = !isInspectingContract && !isSavingRepair,
            modifier = Modifier.fillMaxWidth().height(48.dp).testTag("run_contract_inspector_btn"),
          ) {
            Text(lStr(if (isInspectingContract) R.string.inspector_checking else R.string.inspector_run_check))
          }
          inspectorReport?.let { report ->
            Text(lStr(R.string.inspector_section_manifest), style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.Bold)
            Text(
              lStr(if (report.hasManifestRepairNeeded) R.string.inspector_manifest_needs_repair else R.string.inspector_manifest_healthy),
              style = MaterialTheme.typography.bodySmall,
              color = if (report.hasManifestRepairNeeded) OpsTheme.colors.warning else OpsTheme.colors.healthy,
            )
            report.manifestChecks.forEach { check ->
              Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically,
              ) {
                Column(modifier = Modifier.weight(1f)) {
                  Text(check.key, fontFamily = JetBrainsMonoFontFamily, style = MaterialTheme.typography.labelSmall)
                  Text(
                    "${check.actualType}: ${check.actualValue}" + if (check.note.isNotBlank()) " · ${check.note}" else "",
                    style = MaterialTheme.typography.labelSmall,
                    color = OpsTheme.colors.inkMuted,
                  )
                }
                StatusPill(
                  text = check.severity.name,
                  containerColor = when (check.severity) {
                    ContractCheckSeverity.OK -> OpsTheme.colors.healthyContainer
                    ContractCheckSeverity.WARNING -> OpsTheme.colors.warningContainer
                    ContractCheckSeverity.ERROR -> OpsTheme.colors.criticalContainer
                  },
                  contentColor = when (check.severity) {
                    ContractCheckSeverity.OK -> OpsTheme.colors.healthy
                    ContractCheckSeverity.WARNING -> OpsTheme.colors.warning
                    ContractCheckSeverity.ERROR -> OpsTheme.colors.critical
                  },
                )
              }
            }
            if (report.hasManifestRepairNeeded && canRepairManifest) {
              Button(
                onClick = onRepairSyncManifest,
                enabled = !isSavingRepair,
                colors = ButtonDefaults.buttonColors(containerColor = OpsTheme.colors.warning),
                modifier = Modifier.fillMaxWidth().height(48.dp).testTag("repair_sync_manifest_btn"),
              ) {
                Icon(Icons.Rounded.Build, contentDescription = null, modifier = Modifier.size(16.dp))
                Spacer(Modifier.width(6.dp))
                Text(lStr(R.string.inspector_repair_manifest))
              }
            }

            Text(lStr(R.string.inspector_section_notices), style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.Bold)
            Text(
              lStr(R.string.inspector_notices_row, report.noticesJsonType, report.noticesActiveCountRaw, report.noticesParsedCount),
              fontFamily = JetBrainsMonoFontFamily,
              style = MaterialTheme.typography.labelSmall,
              color = if (report.hasNoticesRepairNeeded) OpsTheme.colors.critical else OpsTheme.colors.inkMuted,
            )
            if (!report.noticesIssue.isNullOrBlank()) {
              WarningBanner(isCritical = true, message = report.noticesIssue)
              if (canRepairNotices) {
                Button(
                  onClick = onRepairLegacyNotices,
                  enabled = !isSavingRepair,
                  colors = ButtonDefaults.buttonColors(containerColor = OpsTheme.colors.critical),
                  modifier = Modifier.fillMaxWidth().height(48.dp).testTag("inspector_repair_notices_btn"),
                ) {
                  Icon(Icons.Rounded.Build, contentDescription = null, modifier = Modifier.size(16.dp))
                  Spacer(Modifier.width(6.dp))
                  Text(lStr(R.string.inspector_repair_notices))
                }
              }
            }

            Text(lStr(R.string.inspector_section_flags), style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.Bold)
            report.remoteFlagsChecks.forEach { check ->
              Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically,
              ) {
                Column(modifier = Modifier.weight(1f)) {
                  Text(check.key, fontFamily = JetBrainsMonoFontFamily, style = MaterialTheme.typography.labelSmall)
                  Text(
                    "${check.actualType}: ${check.actualValue}" + if (check.note.isNotBlank()) " · ${check.note}" else "",
                    style = MaterialTheme.typography.labelSmall,
                    color = OpsTheme.colors.inkMuted,
                  )
                }
                StatusPill(
                  text = check.severity.name,
                  containerColor = when (check.severity) {
                    ContractCheckSeverity.OK -> OpsTheme.colors.healthyContainer
                    ContractCheckSeverity.WARNING -> OpsTheme.colors.warningContainer
                    ContractCheckSeverity.ERROR -> OpsTheme.colors.criticalContainer
                  },
                  contentColor = when (check.severity) {
                    ContractCheckSeverity.OK -> OpsTheme.colors.healthy
                    ContractCheckSeverity.WARNING -> OpsTheme.colors.warning
                    ContractCheckSeverity.ERROR -> OpsTheme.colors.critical
                  },
                )
              }
            }
          }
          OutlinedButton(
            onClick = { inspectorExpanded = false },
            modifier = Modifier.fillMaxWidth().height(48.dp),
          ) {
            Text(lStr(R.string.action_fold_close))
          }
        }
      }

      // 5. Session Group (Protected Sign Out)
      OutlinedButton(
        onClick = { pendingConfirm = SettingsConfirmAction.SIGN_OUT },
        colors = ButtonDefaults.outlinedButtonColors(contentColor = OpsTheme.colors.critical),
        modifier = Modifier.fillMaxWidth().height(50.dp),
      ) {
        Icon(Icons.AutoMirrored.Rounded.Logout, contentDescription = null)
        Spacer(Modifier.width(8.dp))
        Text(lStr(R.string.action_sign_out), fontWeight = FontWeight.Bold)
      }
    }
  }

  when (pendingConfirm) {
    SettingsConfirmAction.SIGN_OUT -> ConfirmActionDialog(
      title = lStr(R.string.confirm_sign_out_title),
      message = lStr(R.string.confirm_sign_out_msg),
      confirmLabel = lStr(R.string.action_sign_out),
      isDestructive = true,
      onConfirm = {
        onDismiss()
        onSignOut()
      },
      onDismiss = { pendingConfirm = null },
    )

    SettingsConfirmAction.CLEAR_CACHE -> ConfirmActionDialog(
      title = lStr(R.string.confirm_clear_cache_title),
      message = lStr(R.string.confirm_clear_cache_msg),
      confirmLabel = lStr(R.string.action_clear_cache),
      isDestructive = false,
      onConfirm = onClearCache,
      onDismiss = { pendingConfirm = null },
    )

    SettingsConfirmAction.DISABLE_APP_LOCK -> ConfirmActionDialog(
      title = lStr(R.string.confirm_disable_lock_title),
      message = lStr(R.string.confirm_disable_lock_msg),
      confirmLabel = lStr(R.string.settings_disable_lock),
      isDestructive = true,
      onConfirm = onDisableAppLock,
      onDismiss = { pendingConfirm = null },
    )

    null -> Unit
  }

  pendingSwitch?.let { req ->
    SwitchConfirmDialog(
      request = req,
      onDismiss = { pendingSwitch = null },
    )
  }

  if (showTimezonePicker) {
    WorldTimezonePickerSheet(
      selectedTimezoneId = preferredTimezoneId,
      onSelectTimezone = onSelectTimezone,
      onDismiss = { showTimezonePicker = false },
    )
  }
}
