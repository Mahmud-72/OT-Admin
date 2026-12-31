package com.example.ui.screens

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Build
import androidx.compose.material.icons.rounded.Campaign
import androidx.compose.material.icons.rounded.Code
import androidx.compose.material.icons.rounded.Email
import androidx.compose.material.icons.rounded.HelpOutline
import androidx.compose.material.icons.rounded.Link
import androidx.compose.material.icons.rounded.MonetizationOn
import androidx.compose.material.icons.rounded.NotificationsActive
import androidx.compose.material.icons.rounded.Policy
import androidx.compose.material.icons.rounded.Save
import androidx.compose.material.icons.rounded.Schedule
import androidx.compose.material.icons.rounded.Speed
import androidx.compose.material.icons.rounded.Tune
import androidx.compose.material.icons.rounded.WarningAmber
import androidx.compose.material3.Button
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.SegmentedButton
import androidx.compose.material3.SegmentedButtonDefaults
import androidx.compose.material3.SingleChoiceSegmentedButtonRow
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.dp
import com.example.R
import com.example.core.AdminConstants
import com.example.core.PreFlightValidator
import com.example.core.SupportedLanguage
import com.example.core.WorldTimeHelper
import com.example.model.DomainPresetsConfig
import com.example.model.RemoteFlagsConfig
import com.example.model.RoleCapabilities
import com.example.model.SupportLinksConfig
import com.example.ui.components.InlineCustomEditableRow
import com.example.ui.components.InlineEditDiscardSwitchDialog
import com.example.ui.components.InlineEditableRow
import com.example.ui.components.LabeledStatusSwitchRow
import com.example.ui.components.LiveBadge
import com.example.ui.components.LocalPreferredTimezoneId
import com.example.ui.components.OpsCard
import com.example.ui.components.ReadOnlyBadge
import com.example.ui.components.ReservedBadge
import com.example.ui.components.SettingsSectionHeader
import com.example.ui.components.StatusPill
import com.example.ui.components.SwitchConfirmDialog
import com.example.ui.components.SwitchConfirmRequest
import com.example.ui.components.SwitchRiskLevel
import com.example.ui.components.UtcTimeWindowPickerCard
import com.example.ui.components.WarningBanner
import com.example.ui.components.lStr
import com.example.ui.components.rememberInlineEditCoordinator
import com.example.ui.theme.JetBrainsMonoFontFamily
import com.example.ui.theme.OpsTheme
import com.example.ui.viewmodel.AdminUiState
import org.json.JSONObject

private data class SupportLinkSpec(
  val key: String,
  @androidx.annotation.StringRes val labelRes: Int,
  val icon: ImageVector,
  val isEmail: Boolean = false,
  val savedValue: String,
  val draftValue: String,
  val onSave: (String) -> Unit,
)

@Composable
fun ControlsScreen(
  state: AdminUiState,
  onUpdateFlags: ((RemoteFlagsConfig) -> RemoteFlagsConfig) -> Unit,
  onRequestSaveFlags: () -> Unit,
  onUpdateLinks: ((SupportLinksConfig) -> SupportLinksConfig) -> Unit,
  onRequestSaveLinks: () -> Unit,
  onUpdatePresets: ((DomainPresetsConfig) -> DomainPresetsConfig) -> Unit,
  onRequestSavePresets: () -> Unit,
  onLoadExtended: () -> Unit,
) {
  var subTab by remember { mutableIntStateOf(0) }
  val tabs = listOf(lStr(R.string.controls_tab_flags), lStr(R.string.controls_tab_links))

  LaunchedEffect(subTab) {
    if (subTab == 1) onLoadExtended()
  }

  Column(
    modifier = Modifier
      .fillMaxWidth()
      .verticalScroll(rememberScrollState())
      .padding(16.dp),
    verticalArrangement = Arrangement.spacedBy(14.dp),
  ) {
    Text(lStr(R.string.controls_title), style = MaterialTheme.typography.headlineMedium)
    LiveBadge(lStr(R.string.controls_live_header, AdminConstants.CURRENT_VERSION_NAME, AdminConstants.CURRENT_VERSION_CODE))

    SingleChoiceSegmentedButtonRow(modifier = Modifier.fillMaxWidth()) {
      tabs.forEachIndexed { idx, label ->
        val selected = subTab == idx
        SegmentedButton(
          selected = selected,
          onClick = { subTab = idx },
          shape = SegmentedButtonDefaults.itemShape(idx, tabs.size),
          colors = SegmentedButtonDefaults.colors(
            activeContainerColor = MaterialTheme.colorScheme.primary,
            activeContentColor = MaterialTheme.colorScheme.onPrimary,
          ),
        ) { Text(label, fontWeight = if (selected) FontWeight.Bold else FontWeight.Medium) }
      }
    }

    if (subTab == 0) {
      RemoteFlagsAndAdsPane(
        baseline = state.remoteFlagsBaseline,
        draft = state.remoteFlagsDraft,
        caps = state.roleCapabilities,
        onUpdate = onUpdateFlags,
        onSave = onRequestSaveFlags,
      )
    } else {
      LinksAndPresetsPane(
        linksBaseline = state.supportLinksBaseline,
        linksDraft = state.supportLinksDraft,
        presetsBaseline = state.domainPresetsBaseline,
        presetsDraft = state.domainPresetsDraft,
        caps = state.roleCapabilities,
        onUpdateLinks = onUpdateLinks,
        onSaveLinks = onRequestSaveLinks,
        onUpdatePresets = onUpdatePresets,
        onSavePresets = onRequestSavePresets,
      )
    }
    Spacer(Modifier.height(12.dp))
  }
}

@Composable
private fun RemoteFlagsAndAdsPane(
  baseline: RemoteFlagsConfig,
  draft: RemoteFlagsConfig,
  caps: RoleCapabilities,
  onUpdate: ((RemoteFlagsConfig) -> RemoteFlagsConfig) -> Unit,
  onSave: () -> Unit,
) {
  val editCoordinator = rememberInlineEditCoordinator(resetKey = baseline)
  var pendingSwitch by remember { mutableStateOf<SwitchConfirmRequest?>(null) }

  // Local buffered schedule window state so Cancel restores original values cleanly.
  var tempStartUtc by remember { mutableStateOf(draft.maintenanceStartUtc) }
  var tempEndUtc by remember { mutableStateOf(draft.maintenanceEndUtc) }
  val isEditingWindow = editCoordinator.isEditing("maint_window")
  LaunchedEffect(isEditingWindow) {
    if (isEditingWindow) {
      tempStartUtc = draft.maintenanceStartUtc
      tempEndUtc = draft.maintenanceEndUtc
    }
  }

  val anyModified = baseline != draft
  val defaultDraftImpact = lStr(R.string.switch_impact_default_draft)
  val adsOffImpact = lStr(R.string.switch_impact_ads_master_off)
  val killOnImpact = lStr(R.string.controls_confirm_kill_msg, AdminConstants.CURRENT_VERSION_NAME)
  val killOnBtn = lStr(R.string.controls_confirm_kill_btn)
  val maintOnImpact = lStr(R.string.controls_confirm_maint_msg, AdminConstants.CURRENT_VERSION_NAME)
  val maintOnBtn = lStr(R.string.controls_confirm_maint_btn)
  val onFeatureCount = listOf(
    draft.featureCloudSyncEnabled,
    draft.featurePdfExportEnabled,
    draft.featurePieceRateEnabled,
  ).count { it }

  fun askSwitchConfirm(
    keyName: String,
    label: String,
    newValue: Boolean,
    impact: String = defaultDraftImpact,
    riskLevel: SwitchRiskLevel = SwitchRiskLevel.STANDARD,
    confirmLabel: String? = null,
    onApply: () -> Unit,
  ) {
    pendingSwitch = SwitchConfirmRequest(
      keyName = keyName,
      title = label,
      newValue = newValue,
      impactMessage = impact,
      riskLevel = riskLevel,
      confirmLabel = confirmLabel,
      onConfirm = onApply,
    )
  }

  if (draft.adCrisisKillSwitch || draft.maintenanceModeEnabled) {
    val killAlert = lStr(R.string.controls_alert_kill_switch)
    val maintAlert = lStr(R.string.controls_alert_maintenance)
    WarningBanner(
      isCritical = true,
      message = buildString {
        if (draft.adCrisisKillSwitch) append(killAlert)
        if (draft.maintenanceModeEnabled) append(maintAlert)
      },
    )
  }

  // 1. Feature Flags Card (Always Visible)
  OpsCard {
    SettingsSectionHeader(
      title = lStr(R.string.controls_feature_title),
      subtitle = lStr(R.string.section_remote_flags),
      icon = Icons.Rounded.Tune,
      statusBadge = {
        StatusPill(
          text = lStr(R.string.summary_flags_count, onFeatureCount, 3),
          containerColor = if (onFeatureCount == 3) OpsTheme.colors.healthyContainer else OpsTheme.colors.warningContainer,
          contentColor = if (onFeatureCount == 3) OpsTheme.colors.healthy else OpsTheme.colors.warning,
        )
      },
    )
    LiveBadge(lStr(R.string.controls_live_on_version, AdminConstants.CURRENT_VERSION_NAME))
    HorizontalDivider(color = OpsTheme.colors.border)

    val cloudLabel = lStr(R.string.controls_flag_cloud_sync)
    val pdfLabel = lStr(R.string.controls_flag_pdf_export)
    val pieceLabel = lStr(R.string.controls_flag_piece_rate)

    val featureOnEffect = lStr(R.string.effect_feature_on)
    val featureOffEffect = lStr(R.string.effect_feature_off)

    FlagSwitchRow(
      "feature_piece_rate_enabled",
      pieceLabel,
      draft.featurePieceRateEnabled,
      enabled = caps.canEditFeatureFlags,
      effectWhenEnabled = featureOnEffect,
      effectWhenDisabled = featureOffEffect,
    ) { on ->
      askSwitchConfirm("feature_piece_rate_enabled", pieceLabel, on) {
        onUpdate { it.copy(featurePieceRateEnabled = on) }
      }
    }
    Text(
      lStr(R.string.controls_flag_honesty_note),
      style = MaterialTheme.typography.bodySmall,
      color = OpsTheme.colors.inkMuted,
    )
    HorizontalDivider(color = OpsTheme.colors.border.copy(alpha = 0.65f))
    FlagSwitchRow(
      "feature_cloud_sync_enabled",
      cloudLabel,
      draft.featureCloudSyncEnabled,
      enabled = caps.canEditFeatureFlags,
      effectWhenEnabled = featureOnEffect,
      effectWhenDisabled = featureOffEffect,
    ) { on ->
      askSwitchConfirm("feature_cloud_sync_enabled", cloudLabel, on) {
        onUpdate { it.copy(featureCloudSyncEnabled = on) }
      }
    }
    HorizontalDivider(color = OpsTheme.colors.border.copy(alpha = 0.65f))
    FlagSwitchRow(
      "feature_pdf_export_enabled",
      pdfLabel,
      draft.featurePdfExportEnabled,
      enabled = caps.canEditFeatureFlags,
      effectWhenEnabled = featureOnEffect,
      effectWhenDisabled = featureOffEffect,
    ) { on ->
      askSwitchConfirm("feature_pdf_export_enabled", pdfLabel, on) {
        onUpdate { it.copy(featurePdfExportEnabled = on) }
      }
    }
    if (!caps.canEditFeatureFlags) ReadOnlyBadge()
  }

  // 2. Monetization, Caps & Kill-Switch Card (Always Visible, Per-Field Read-Only / Edit)
  OpsCard {
    SettingsSectionHeader(
      title = lStr(R.string.controls_ads_title),
      subtitle = lStr(
        R.string.summary_ads_status,
        if (draft.adsEnabled) "ON" else "OFF",
        if (draft.adCrisisKillSwitch) "ON" else "OFF",
      ),
      icon = Icons.Rounded.MonetizationOn,
      statusBadge = {
        StatusPill(
          text = if (draft.adCrisisKillSwitch) "KILL ON" else if (draft.adsEnabled) lStr(R.string.status_saved) else "ADS OFF",
          containerColor = if (draft.adCrisisKillSwitch) OpsTheme.colors.criticalContainer else if (draft.adsEnabled) OpsTheme.colors.healthyContainer else OpsTheme.colors.warningContainer,
          contentColor = if (draft.adCrisisKillSwitch) OpsTheme.colors.critical else if (draft.adsEnabled) OpsTheme.colors.healthy else OpsTheme.colors.warning,
        )
      },
    )
    LiveBadge(lStr(R.string.controls_ads_live_badge))
    HorizontalDivider(color = OpsTheme.colors.border)

    val adsMasterLabel = lStr(R.string.controls_flag_ads_master)
    val killLabel = lStr(R.string.controls_flag_kill_switch)
    val bannerLabel = lStr(R.string.controls_flag_banner)
    val interLabel = lStr(R.string.controls_flag_interstitial)
    val nativeLabel = lStr(R.string.controls_flag_native)
    val appOpenLabel = lStr(R.string.controls_flag_app_open)
    val rewardedLabel = lStr(R.string.controls_flag_rewarded)

    val adsMasterOn = lStr(R.string.effect_ads_master_on)
    val adsMasterOff = lStr(R.string.effect_ads_master_off)
    val adsUnitOn = lStr(R.string.effect_ads_unit_on)
    val adsUnitOff = lStr(R.string.effect_ads_unit_off)
    val killOnEffect = lStr(R.string.effect_kill_switch_on)
    val killOffEffect = lStr(R.string.effect_kill_switch_off)

    FlagSwitchRow(
      "ads_enabled",
      adsMasterLabel,
      draft.adsEnabled,
      enabled = caps.canEditAdsSafe,
      effectWhenEnabled = adsMasterOn,
      effectWhenDisabled = adsMasterOff,
    ) { on ->
      askSwitchConfirm(
        keyName = "ads_enabled",
        label = adsMasterLabel,
        newValue = on,
        impact = if (!on) adsOffImpact else defaultDraftImpact,
        riskLevel = if (!on) SwitchRiskLevel.HIGH_RISK else SwitchRiskLevel.STANDARD,
      ) { onUpdate { it.copy(adsEnabled = on) } }
    }
    HorizontalDivider(color = OpsTheme.colors.border.copy(alpha = 0.65f))
    FlagSwitchRow(
      "ad_crisis_kill_switch",
      killLabel,
      draft.adCrisisKillSwitch,
      enabled = caps.canToggleAdKillSwitch,
      showSuperAdminLock = !caps.canToggleAdKillSwitch,
      isDangerWhenEnabled = true,
      effectWhenEnabled = killOnEffect,
      effectWhenDisabled = killOffEffect,
    ) { on ->
      askSwitchConfirm(
        keyName = "ad_crisis_kill_switch",
        label = killLabel,
        newValue = on,
        impact = if (on) killOnImpact else defaultDraftImpact,
        riskLevel = if (on) SwitchRiskLevel.HIGH_RISK else SwitchRiskLevel.STANDARD,
        confirmLabel = if (on) killOnBtn else null,
      ) { onUpdate { it.copy(adCrisisKillSwitch = on) } }
    }
    HorizontalDivider(color = OpsTheme.colors.border.copy(alpha = 0.65f))
    FlagSwitchRow(
      "banner_ads_enabled",
      bannerLabel,
      draft.bannerAdsEnabled,
      enabled = caps.canEditAdsSafe,
      effectWhenEnabled = adsUnitOn,
      effectWhenDisabled = adsUnitOff,
    ) { on ->
      askSwitchConfirm("banner_ads_enabled", bannerLabel, on) {
        onUpdate { it.copy(bannerAdsEnabled = on) }
      }
    }
    HorizontalDivider(color = OpsTheme.colors.border.copy(alpha = 0.65f))
    FlagSwitchRow(
      "interstitial_enabled",
      interLabel,
      draft.interstitialEnabled,
      enabled = caps.canEditAdsSafe,
      effectWhenEnabled = adsUnitOn,
      effectWhenDisabled = adsUnitOff,
    ) { on ->
      askSwitchConfirm("interstitial_enabled", interLabel, on) {
        onUpdate { it.copy(interstitialEnabled = on) }
      }
    }

    HorizontalDivider(color = OpsTheme.colors.border)
    ReservedBadge(lStr(R.string.controls_ads_reserved_badge))
    Text(
      lStr(R.string.controls_ads_inactive_note),
      style = MaterialTheme.typography.bodySmall,
      color = OpsTheme.colors.inkMuted,
    )
    FlagSwitchRow(
      "native_ads_enabled",
      nativeLabel,
      draft.nativeAdsEnabled,
      enabled = caps.canEditAdsSafe,
      effectWhenEnabled = adsUnitOn,
      effectWhenDisabled = adsUnitOff,
    ) { on ->
      askSwitchConfirm("native_ads_enabled", nativeLabel, on) {
        onUpdate { it.copy(nativeAdsEnabled = on) }
      }
    }
    HorizontalDivider(color = OpsTheme.colors.border.copy(alpha = 0.65f))
    FlagSwitchRow(
      "app_open_ads_enabled",
      appOpenLabel,
      draft.appOpenAdsEnabled,
      enabled = caps.canEditAdsSafe,
      effectWhenEnabled = adsUnitOn,
      effectWhenDisabled = adsUnitOff,
    ) { on ->
      askSwitchConfirm("app_open_ads_enabled", appOpenLabel, on) {
        onUpdate { it.copy(appOpenAdsEnabled = on) }
      }
    }
    HorizontalDivider(color = OpsTheme.colors.border.copy(alpha = 0.65f))
    FlagSwitchRow(
      "rewarded_ads_enabled",
      rewardedLabel,
      draft.rewardedAdsEnabled,
      enabled = caps.canEditAdsSafe,
      effectWhenEnabled = adsUnitOn,
      effectWhenDisabled = adsUnitOff,
    ) { on ->
      askSwitchConfirm("rewarded_ads_enabled", rewardedLabel, on) {
        onUpdate { it.copy(rewardedAdsEnabled = on) }
      }
    }

    HorizontalDivider(color = OpsTheme.colors.border)
    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
      Icon(Icons.Rounded.Speed, contentDescription = null, tint = MaterialTheme.colorScheme.primary, modifier = Modifier.size(18.dp))
      Text(lStr(R.string.controls_section_ad_caps), style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.Bold)
    }

    InlineEditableRow(
      fieldKey = "interstitial_cooldown_sec",
      label = "Interstitial Cooldown (120–3600s)",
      technicalKey = "interstitial_cooldown_sec",
      rawValue = draft.interstitialCooldownSec.toString(),
      displayValue = lStr(R.string.label_sec_value, draft.interstitialCooldownSec),
      coordinator = editCoordinator,
      isModified = baseline.interstitialCooldownSec != draft.interstitialCooldownSec,
      canEdit = caps.canEditAdsSafe,
      isMonospace = true,
      numericOnly = true,
      onValidate = { raw ->
        val n = raw.toIntOrNull()
        if (n == null || n !in AdminConstants.MIN_INTERSTITIAL_COOLDOWN_SEC..AdminConstants.MAX_INTERSTITIAL_COOLDOWN_SEC) {
          "Must be ${AdminConstants.MIN_INTERSTITIAL_COOLDOWN_SEC}–${AdminConstants.MAX_INTERSTITIAL_COOLDOWN_SEC} seconds."
        } else null
      },
      onSaveDraft = { raw ->
        raw.toIntOrNull()?.let { n -> onUpdate { it.copy(interstitialCooldownSec = n) } }
      },
      testTagPrefix = "interstitial_cooldown",
    )

    InlineEditableRow(
      fieldKey = "max_interstitials_per_day",
      label = "Max Interstitials / Day (0–10)",
      technicalKey = "max_interstitials_per_day",
      rawValue = draft.maxInterstitialsPerDay.toString(),
      displayValue = draft.maxInterstitialsPerDay.toString(),
      coordinator = editCoordinator,
      isModified = baseline.maxInterstitialsPerDay != draft.maxInterstitialsPerDay,
      canEdit = caps.canEditAdsSafe,
      isMonospace = true,
      numericOnly = true,
      onValidate = { raw ->
        val n = raw.toIntOrNull()
        if (n == null || n !in 0..AdminConstants.MAX_INTERSTITIALS_PER_DAY_CAP) {
          "Must be 0–${AdminConstants.MAX_INTERSTITIALS_PER_DAY_CAP}."
        } else null
      },
      onSaveDraft = { raw ->
        raw.toIntOrNull()?.let { n -> onUpdate { it.copy(maxInterstitialsPerDay = n) } }
      },
      testTagPrefix = "max_interstitials_day",
    )

    InlineEditableRow(
      fieldKey = "max_interstitials_per_session",
      label = "Max Interstitials / Session (0–5)",
      technicalKey = "max_interstitials_per_session",
      rawValue = draft.maxInterstitialsPerSession.toString(),
      displayValue = draft.maxInterstitialsPerSession.toString(),
      coordinator = editCoordinator,
      isModified = baseline.maxInterstitialsPerSession != draft.maxInterstitialsPerSession,
      canEdit = caps.canEditAdsSafe,
      isMonospace = true,
      numericOnly = true,
      onValidate = { raw ->
        val n = raw.toIntOrNull()
        if (n == null || n !in 0..AdminConstants.MAX_INTERSTITIALS_PER_SESSION_CAP) {
          "Must be 0–${AdminConstants.MAX_INTERSTITIALS_PER_SESSION_CAP}."
        } else null
      },
      onSaveDraft = { raw ->
        raw.toIntOrNull()?.let { n -> onUpdate { it.copy(maxInterstitialsPerSession = n) } }
      },
      testTagPrefix = "max_interstitials_session",
    )

    InlineEditableRow(
      fieldKey = "cold_start_warmup_sec",
      label = "Cold-Start Warmup (0–600s)",
      technicalKey = "cold_start_warmup_sec",
      rawValue = draft.coldStartWarmupSec.toString(),
      displayValue = lStr(R.string.label_sec_value, draft.coldStartWarmupSec),
      supportingText = lStr(R.string.controls_warmup_hint),
      coordinator = editCoordinator,
      isModified = baseline.coldStartWarmupSec != draft.coldStartWarmupSec,
      canEdit = caps.canEditAdsSafe,
      isMonospace = true,
      numericOnly = true,
      onValidate = { raw ->
        val n = raw.toIntOrNull()
        if (n == null || n !in 0..AdminConstants.MAX_COLD_START_WARMUP_SEC) {
          "Must be 0–${AdminConstants.MAX_COLD_START_WARMUP_SEC} seconds."
        } else null
      },
      onSaveDraft = { raw ->
        raw.toIntOrNull()?.let { n -> onUpdate { it.copy(coldStartWarmupSec = n) } }
      },
      testTagPrefix = "cold_start_warmup",
    )

    InlineEditableRow(
      fieldKey = "app_open_cooldown_hours",
      label = "App Open Cooldown (1–72h)",
      technicalKey = "app_open_cooldown_hours",
      rawValue = draft.appOpenCooldownHours.toString(),
      displayValue = lStr(R.string.label_hrs_value, draft.appOpenCooldownHours),
      coordinator = editCoordinator,
      isModified = baseline.appOpenCooldownHours != draft.appOpenCooldownHours,
      canEdit = caps.canEditAdsSafe,
      isMonospace = true,
      numericOnly = true,
      onValidate = { raw ->
        val n = raw.toIntOrNull()
        if (n == null || n !in 1..72) "Must be 1–72 hours." else null
      },
      onSaveDraft = { raw ->
        raw.toIntOrNull()?.let { n -> onUpdate { it.copy(appOpenCooldownHours = n) } }
      },
      testTagPrefix = "app_open_cooldown",
    )

    InlineEditableRow(
      fieldKey = "new_user_ad_grace_days",
      label = "New User Grace Days (0–30)",
      technicalKey = "new_user_ad_grace_days",
      rawValue = draft.newUserAdGraceDays.toString(),
      displayValue = lStr(R.string.summary_preset_days, draft.newUserAdGraceDays),
      coordinator = editCoordinator,
      isModified = baseline.newUserAdGraceDays != draft.newUserAdGraceDays,
      canEdit = caps.canEditAdsSafe,
      isMonospace = true,
      numericOnly = true,
      onValidate = { raw ->
        val n = raw.toIntOrNull()
        if (n == null || n !in 0..AdminConstants.MAX_NEW_USER_GRACE_DAYS) {
          "Must be 0–${AdminConstants.MAX_NEW_USER_GRACE_DAYS} days."
        } else null
      },
      onSaveDraft = { raw ->
        raw.toIntOrNull()?.let { n -> onUpdate { it.copy(newUserAdGraceDays = n) } }
      },
      testTagPrefix = "new_user_grace_days",
    )

    InlineEditableRow(
      fieldKey = "rewarded_shield_minutes",
      label = "Rewarded Shield Minutes",
      technicalKey = "rewarded_shield_minutes",
      rawValue = draft.rewardedShieldMinutes.toString(),
      displayValue = lStr(R.string.label_min_value, draft.rewardedShieldMinutes),
      supportingText = lStr(R.string.controls_rewarded_shield_deprecated),
      coordinator = editCoordinator,
      canEdit = false,
      isDeprecated = true,
      isMonospace = true,
      showDividerBelow = false,
      onSaveDraft = {},
    )

    if (!caps.canEditAdsSafe) ReadOnlyBadge()
  }

  // 3. Maintenance Mode, Window & 5-Language Banners Card (Always Visible)
  OpsCard {
    SettingsSectionHeader(
      title = lStr(R.string.controls_maintenance_title),
      subtitle = lStr(
        R.string.summary_maint_status,
        if (draft.maintenanceModeEnabled) "ON" else "OFF",
        if (draft.maintenanceBannerEnabled) "ON" else "OFF",
      ),
      icon = Icons.Rounded.Build,
      statusBadge = {
        StatusPill(
          text = if (draft.maintenanceModeEnabled) "ACTIVE" else lStr(R.string.status_saved),
          containerColor = if (draft.maintenanceModeEnabled) OpsTheme.colors.criticalContainer else OpsTheme.colors.healthyContainer,
          contentColor = if (draft.maintenanceModeEnabled) OpsTheme.colors.critical else OpsTheme.colors.healthy,
        )
      },
    )
    LiveBadge(lStr(R.string.controls_live_on_version, AdminConstants.CURRENT_VERSION_NAME))
    HorizontalDivider(color = OpsTheme.colors.border)

    val maintLabel = lStr(R.string.controls_flag_maintenance)
    val maintBannerLabel = lStr(R.string.controls_flag_maint_banner)
    FlagSwitchRow(
      "maintenance_mode_enabled",
      maintLabel,
      draft.maintenanceModeEnabled,
      enabled = caps.canToggleMaintenanceMode,
      showSuperAdminLock = !caps.canToggleMaintenanceMode,
      isDangerWhenEnabled = true,
      effectWhenEnabled = lStr(R.string.effect_maint_mode_on),
      effectWhenDisabled = lStr(R.string.effect_maint_mode_off),
    ) { on ->
      askSwitchConfirm(
        keyName = "maintenance_mode_enabled",
        label = maintLabel,
        newValue = on,
        impact = if (on) maintOnImpact else defaultDraftImpact,
        riskLevel = if (on) SwitchRiskLevel.HIGH_RISK else SwitchRiskLevel.STANDARD,
        confirmLabel = if (on) maintOnBtn else null,
      ) { onUpdate { it.copy(maintenanceModeEnabled = on) } }
    }
    HorizontalDivider(color = OpsTheme.colors.border.copy(alpha = 0.65f))
    FlagSwitchRow(
      "maintenance_banner_enabled",
      maintBannerLabel,
      draft.maintenanceBannerEnabled,
      enabled = caps.canEditMaintenanceText,
      effectWhenEnabled = lStr(R.string.effect_maint_banner_on),
      effectWhenDisabled = lStr(R.string.effect_maint_banner_off),
    ) { on ->
      askSwitchConfirm("maintenance_banner_enabled", maintBannerLabel, on) {
        onUpdate { it.copy(maintenanceBannerEnabled = on) }
      }
    }
    HorizontalDivider(color = OpsTheme.colors.border.copy(alpha = 0.65f))

    // Read-Only Schedule Window Row with inline Edit/Save/Cancel
    val tzId = LocalPreferredTimezoneId.current
    val nowLabel = lStr(R.string.notices_window_now)
    val openLabel = lStr(R.string.notices_window_open)
    val windowEmpty = draft.maintenanceStartUtc.isBlank() && draft.maintenanceEndUtc.isBlank()
    val windowPreview = remember(draft.maintenanceStartUtc, draft.maintenanceEndUtc, tzId, nowLabel, openLabel) {
      if (windowEmpty) null
      else WorldTimeHelper.buildWindowPreview(draft.maintenanceStartUtc, draft.maintenanceEndUtc, tzId, nowLabel, openLabel)
    }
    InlineCustomEditableRow(
      fieldKey = "maint_window",
      label = lStr(R.string.time_window_title),
      icon = Icons.Rounded.Schedule,
      summaryPrimary = windowPreview?.primaryLine ?: if (windowEmpty) lStr(R.string.time_window_open_range) else "${draft.maintenanceStartUtc.ifBlank { nowLabel }} → ${draft.maintenanceEndUtc.ifBlank { openLabel }}",
      summarySecondary = windowPreview?.utcHint,
      isEmpty = windowEmpty,
      isModified = baseline.maintenanceStartUtc != draft.maintenanceStartUtc || baseline.maintenanceEndUtc != draft.maintenanceEndUtc,
      canEdit = caps.canEditMaintenanceText,
      coordinator = editCoordinator,
      onCancelEdit = {
        tempStartUtc = draft.maintenanceStartUtc
        tempEndUtc = draft.maintenanceEndUtc
      },
      onSaveEdit = {
        onUpdate { it.copy(maintenanceStartUtc = tempStartUtc, maintenanceEndUtc = tempEndUtc) }
      },
      testTagPrefix = "maint_window",
    ) {
      UtcTimeWindowPickerCard(
        startUtc = tempStartUtc,
        endUtc = tempEndUtc,
        enabled = caps.canEditMaintenanceText,
        onChangeWindow = { newStart, newEnd ->
          tempStartUtc = newStart
          tempEndUtc = newEnd
        },
        title = lStr(R.string.time_window_title),
        testTagPrefix = "maint_window",
      )
    }

    val maintWindowNoteColor = if (draft.maintenanceModeEnabled) OpsTheme.colors.critical else OpsTheme.colors.inkMuted
    val maintWindowNoteBg = if (draft.maintenanceModeEnabled) OpsTheme.colors.criticalContainer.copy(alpha = 0.55f) else OpsTheme.colors.well
    Surface(
      shape = MaterialTheme.shapes.small,
      color = maintWindowNoteBg,
      border = BorderStroke(1.dp, maintWindowNoteColor.copy(alpha = 0.25f)),
      modifier = Modifier.fillMaxWidth(),
    ) {
      Text(
        text = lStr(
          if (draft.maintenanceModeEnabled) R.string.maint_mode_window_enabled_note
          else R.string.maint_mode_window_disabled_note,
        ),
        style = MaterialTheme.typography.bodySmall,
        color = maintWindowNoteColor,
        modifier = Modifier.padding(horizontal = 10.dp, vertical = 8.dp),
      )
    }

    if (draft.maintenanceModeEnabled && draft.maintenanceEndUtc.isBlank()) {
      WarningBanner(
        message = lStr(R.string.maint_no_end_warning),
        isCritical = true,
      )
    }

    Text(
      lStr(R.string.controls_section_maint_banners),
      style = MaterialTheme.typography.titleSmall,
      fontWeight = FontWeight.Bold,
    )

    SupportedLanguage.entries.forEachIndexed { idx, lang ->
      val savedVal = baseline.maintenanceBannerTexts[lang.tag].orEmpty()
      val draftVal = draft.maintenanceBannerTexts[lang.tag].orEmpty()
      InlineEditableRow(
        fieldKey = "maint_banner_${lang.tag}",
        label = lStr(R.string.label_banner_lang_row, lang.nativeLabel),
        technicalKey = "maintenance_banner_text_${lang.tag}",
        rawValue = draftVal,
        coordinator = editCoordinator,
        isModified = savedVal != draftVal,
        canEdit = caps.canEditMaintenanceText,
        isRtl = lang.isRtl,
        minLines = 2,
        placeholder = lStr(R.string.controls_banner_preview_placeholder),
        onSaveDraft = { newVal ->
          onUpdate { it.copy(maintenanceBannerTexts = it.maintenanceBannerTexts + (lang.tag to newVal.trim())) }
        },
        showDividerBelow = idx < SupportedLanguage.entries.lastIndex,
        testTagPrefix = "maint_banner_${lang.tag}",
      )
    }

    val activePreviewText = draft.maintenanceBannerTexts[SupportedLanguage.EN.tag].orEmpty()
    if (draft.maintenanceBannerEnabled && activePreviewText.isNotBlank()) {
      Surface(
        shape = MaterialTheme.shapes.small,
        color = OpsTheme.colors.warningContainer,
        border = BorderStroke(1.dp, OpsTheme.colors.warning.copy(alpha = 0.4f)),
        modifier = Modifier.fillMaxWidth(),
      ) {
        Row(
          modifier = Modifier.padding(10.dp),
          horizontalArrangement = Arrangement.spacedBy(8.dp),
          verticalAlignment = Alignment.CenterVertically,
        ) {
          Icon(Icons.Rounded.WarningAmber, contentDescription = null, tint = OpsTheme.colors.warning, modifier = Modifier.size(18.dp))
          Text(
            activePreviewText,
            style = MaterialTheme.typography.bodySmall,
            color = OpsTheme.colors.warning,
            fontWeight = FontWeight.Medium,
          )
        }
      }
    }

    if (!caps.canEditMaintenanceText) ReadOnlyBadge()
  }

  if (caps.canWriteAnyControls && anyModified) {
    Button(
      onClick = onSave,
      modifier = Modifier.fillMaxWidth().height(48.dp).testTag("save_remote_flags_button"),
    ) {
      Icon(Icons.Rounded.Save, contentDescription = null, modifier = Modifier.size(18.dp))
      Spacer(Modifier.width(6.dp))
      Text(lStr(R.string.action_review_diff_save_flags))
    }
  }

  InlineEditDiscardSwitchDialog(editCoordinator)

  pendingSwitch?.let { req ->
    SwitchConfirmDialog(
      request = req,
      onDismiss = { pendingSwitch = null },
    )
  }
}

@Composable
private fun LinksAndPresetsPane(
  linksBaseline: SupportLinksConfig,
  linksDraft: SupportLinksConfig,
  presetsBaseline: DomainPresetsConfig,
  presetsDraft: DomainPresetsConfig,
  caps: RoleCapabilities,
  onUpdateLinks: ((SupportLinksConfig) -> SupportLinksConfig) -> Unit,
  onSaveLinks: () -> Unit,
  onUpdatePresets: ((DomainPresetsConfig) -> DomainPresetsConfig) -> Unit,
  onSavePresets: () -> Unit,
) {
  val editCoordinator = rememberInlineEditCoordinator(resetKey = linksBaseline to presetsBaseline)
  val linksModified = linksBaseline != linksDraft
  val presetsModified = presetsBaseline != presetsDraft

  val linkSpecs = listOf(
    SupportLinkSpec("whatsapp", R.string.controls_link_whatsapp, Icons.Rounded.Campaign, savedValue = linksBaseline.whatsappUrl, draftValue = linksDraft.whatsappUrl) { v -> onUpdateLinks { it.copy(whatsappUrl = v.trim()) } },
    SupportLinkSpec("telegram", R.string.controls_link_telegram, Icons.Rounded.NotificationsActive, savedValue = linksBaseline.telegramUrl, draftValue = linksDraft.telegramUrl) { v -> onUpdateLinks { it.copy(telegramUrl = v.trim()) } },
    SupportLinkSpec("facebook", R.string.controls_link_facebook, Icons.Rounded.Link, savedValue = linksBaseline.facebookUrl, draftValue = linksDraft.facebookUrl) { v -> onUpdateLinks { it.copy(facebookUrl = v.trim()) } },
    SupportLinkSpec("youtube", R.string.controls_link_youtube, Icons.Rounded.Link, savedValue = linksBaseline.youtubeUrl, draftValue = linksDraft.youtubeUrl) { v -> onUpdateLinks { it.copy(youtubeUrl = v.trim()) } },
    SupportLinkSpec("privacy", R.string.controls_link_privacy, Icons.Rounded.Policy, savedValue = linksBaseline.privacyPolicyUrl, draftValue = linksDraft.privacyPolicyUrl) { v -> onUpdateLinks { it.copy(privacyPolicyUrl = v.trim()) } },
    SupportLinkSpec("terms", R.string.controls_link_terms, Icons.Rounded.Policy, savedValue = linksBaseline.termsUrl, draftValue = linksDraft.termsUrl) { v -> onUpdateLinks { it.copy(termsUrl = v.trim()) } },
    SupportLinkSpec("faq", R.string.controls_link_faq, Icons.Rounded.HelpOutline, savedValue = linksBaseline.faqUrl, draftValue = linksDraft.faqUrl) { v -> onUpdateLinks { it.copy(faqUrl = v.trim()) } },
    SupportLinkSpec("email", R.string.controls_link_email, Icons.Rounded.Email, isEmail = true, savedValue = linksBaseline.supportEmail, draftValue = linksDraft.supportEmail) { v -> onUpdateLinks { it.copy(supportEmail = v.trim()) } },
  )

  // 1. Support, Community & Legal Links Card (Always Visible, Per-Field Read-Only / Edit)
  OpsCard {
    SettingsSectionHeader(
      title = lStr(R.string.controls_links_title),
      icon = Icons.Rounded.Link,
      statusBadge = { LiveBadge(lStr(R.string.controls_links_live_badge)) },
    )
    HorizontalDivider(color = OpsTheme.colors.border)

    linkSpecs.forEachIndexed { idx, spec ->
      InlineEditableRow(
        fieldKey = "link_${spec.key}",
        label = lStr(spec.labelRes),
        icon = spec.icon,
        rawValue = spec.draftValue,
        coordinator = editCoordinator,
        isModified = spec.savedValue != spec.draftValue,
        canEdit = caps.canEditSupportLinks,
        isMonospace = true,
        maxLinesReadOnly = 2,
        placeholder = if (spec.isEmail) "support@example.com" else "https://",
        onValidate = { raw ->
          if (spec.isEmail) PreFlightValidator.validateEmail(raw, allowEmpty = true)
          else PreFlightValidator.validateHttpsUrl(raw, allowEmpty = true)
        },
        onSaveDraft = spec.onSave,
        showDividerBelow = idx < linkSpecs.lastIndex,
        testTagPrefix = "link_${spec.key}",
      )
    }

    if (!caps.canEditSupportLinks) ReadOnlyBadge()
  }

  if (caps.canEditSupportLinks && linksModified) {
    Button(onClick = onSaveLinks, modifier = Modifier.fillMaxWidth().height(48.dp)) {
      Icon(Icons.Rounded.Save, contentDescription = null, modifier = Modifier.size(18.dp))
      Spacer(Modifier.width(6.dp))
      Text(lStr(R.string.action_review_diff_save_links))
    }
  }

  // 2. Non-PII Domain Presets Card (Always Visible, Per-Field Read-Only / Edit)
  OpsCard {
    SettingsSectionHeader(
      title = lStr(R.string.controls_presets_title),
      icon = Icons.Rounded.Tune,
      statusBadge = { ReservedBadge() },
    )
    HorizontalDivider(color = OpsTheme.colors.border)

    InlineEditableRow(
      fieldKey = "preset_multipliers",
      label = lStr(R.string.card_preset_multipliers_title),
      technicalKey = "overtime_multipliers_csv",
      icon = Icons.Rounded.Tune,
      rawValue = presetsDraft.overtimeMultipliersCsv,
      coordinator = editCoordinator,
      isModified = presetsBaseline.overtimeMultipliersCsv != presetsDraft.overtimeMultipliersCsv,
      canEdit = caps.canEditDomainPresets,
      isMonospace = true,
      onSaveDraft = { v -> onUpdatePresets { it.copy(overtimeMultipliersCsv = v.trim()) } },
      testTagPrefix = "preset_multipliers",
    )

    InlineEditableRow(
      fieldKey = "preset_currencies",
      label = lStr(R.string.card_preset_currencies_title),
      technicalKey = "currency_defaults_csv",
      icon = Icons.Rounded.MonetizationOn,
      rawValue = presetsDraft.currencyDefaultsCsv,
      coordinator = editCoordinator,
      isModified = presetsBaseline.currencyDefaultsCsv != presetsDraft.currencyDefaultsCsv,
      canEdit = caps.canEditDomainPresets,
      isMonospace = true,
      onSaveDraft = { v -> onUpdatePresets { it.copy(currencyDefaultsCsv = v.trim()) } },
      testTagPrefix = "preset_currencies",
    )

    InlineEditableRow(
      fieldKey = "preset_reminder",
      label = lStr(R.string.card_preset_reminder_title),
      technicalKey = "default_backup_reminder_days",
      icon = Icons.Rounded.Schedule,
      rawValue = presetsDraft.defaultBackupReminderDays.toString(),
      displayValue = lStr(R.string.summary_preset_days, presetsDraft.defaultBackupReminderDays),
      coordinator = editCoordinator,
      isModified = presetsBaseline.defaultBackupReminderDays != presetsDraft.defaultBackupReminderDays,
      canEdit = caps.canEditDomainPresets,
      isMonospace = true,
      numericOnly = true,
      onValidate = { raw ->
        val n = raw.toIntOrNull()
        if (n == null || n !in 1..90) "Must be 1–90 days." else null
      },
      onSaveDraft = { v ->
        v.toIntOrNull()?.let { days -> onUpdatePresets { it.copy(defaultBackupReminderDays = days) } }
      },
      testTagPrefix = "preset_reminder",
    )

    InlineEditableRow(
      fieldKey = "preset_holidays",
      label = lStr(R.string.card_preset_holidays_title),
      technicalKey = "holiday_notes_json",
      icon = Icons.Rounded.Code,
      rawValue = presetsDraft.holidayNotesJson,
      displayValue = if (presetsDraft.holidayNotesJson.isBlank()) "" else lStr(R.string.label_chars_count, presetsDraft.holidayNotesJson.length),
      coordinator = editCoordinator,
      isModified = presetsBaseline.holidayNotesJson != presetsDraft.holidayNotesJson,
      canEdit = caps.canEditDomainPresets,
      isMonospace = true,
      minLines = 3,
      showDividerBelow = false,
      onValidate = { raw ->
        val candidate = raw.ifBlank { "{}" }
        runCatching { JSONObject(candidate) }.exceptionOrNull()?.let { "Must be a valid JSON object." }
      },
      onSaveDraft = { v -> onUpdatePresets { it.copy(holidayNotesJson = v.trim()) } },
      testTagPrefix = "preset_holidays",
    )

    if (!caps.canEditDomainPresets) ReadOnlyBadge()
  }

  if (caps.canEditDomainPresets && presetsModified) {
    Button(onClick = onSavePresets, modifier = Modifier.fillMaxWidth().height(48.dp)) {
      Icon(Icons.Rounded.Save, contentDescription = null, modifier = Modifier.size(18.dp))
      Spacer(Modifier.width(6.dp))
      Text(lStr(R.string.action_review_diff_save_presets))
    }
  }

  InlineEditDiscardSwitchDialog(editCoordinator)
}

@Composable
private fun FlagSwitchRow(
  keyName: String,
  label: String,
  checked: Boolean,
  enabled: Boolean = true,
  showSuperAdminLock: Boolean = false,
  isDangerWhenEnabled: Boolean = false,
  effectWhenEnabled: String? = null,
  effectWhenDisabled: String? = null,
  onCheckedChange: (Boolean) -> Unit,
) {
  LabeledStatusSwitchRow(
    label = label,
    checked = checked,
    onCheckedChange = onCheckedChange,
    keyName = keyName,
    effectWhenEnabled = effectWhenEnabled,
    effectWhenDisabled = effectWhenDisabled,
    enabled = enabled,
    isDangerWhenEnabled = isDangerWhenEnabled,
    showSuperAdminLock = showSuperAdminLock,
    testTag = "switch_$keyName",
  )
}
