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
import androidx.compose.foundation.text.KeyboardOptions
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
import androidx.compose.material.icons.rounded.Tune
import androidx.compose.material.icons.rounded.WarningAmber
import androidx.compose.material3.Button
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.SegmentedButton
import androidx.compose.material3.SegmentedButtonDefaults
import androidx.compose.material3.SingleChoiceSegmentedButtonRow
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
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
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.dp
import com.example.R
import com.example.core.AdminConstants
import com.example.core.SupportedLanguage
import com.example.ui.components.UtcTimeWindowPickerCard
import com.example.model.DomainPresetsConfig
import com.example.model.RemoteFlagsConfig
import com.example.model.RoleCapabilities
import com.example.model.SupportLinksConfig
import com.example.ui.components.CollapsibleOpsCard
import com.example.ui.components.LanguageSelectorRow
import com.example.ui.components.LiveBadge
import com.example.ui.components.ReadOnlyBadge
import com.example.ui.components.ReservedBadge
import com.example.ui.components.SuperAdminLockBadge
import com.example.ui.components.SwitchConfirmDialog
import com.example.ui.components.SwitchConfirmRequest
import com.example.ui.components.SwitchRiskLevel
import com.example.ui.components.WarningBanner
import com.example.ui.components.lStr
import com.example.ui.theme.JetBrainsMonoFontFamily
import com.example.ui.theme.OpsTheme
import com.example.ui.viewmodel.AdminUiState

private enum class FlagCardKey { FLAGS, ADS, MAINTENANCE }
private enum class LinkCardKey { WHATSAPP, TELEGRAM, FACEBOOK, YOUTUBE, PRIVACY, TERMS, FAQ, EMAIL }
private enum class PresetCardKey { MULTIPLIERS, CURRENCIES, REMINDER, HOLIDAYS }

private data class SupportLinkSpec(
  val key: LinkCardKey,
  @androidx.annotation.StringRes val labelRes: Int,
  val icon: ImageVector,
  val savedValue: String,
  val draftValue: String,
  val onValueChange: (String) -> Unit,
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
  var expandedCard by remember { mutableStateOf<FlagCardKey?>(null) }
  var bannerLang by remember { mutableStateOf(SupportedLanguage.EN) }
  var pendingSwitch by remember { mutableStateOf<SwitchConfirmRequest?>(null) }

  // Auto-fold safely only when a publish/save confirms and updates the baseline.
  LaunchedEffect(baseline) {
    expandedCard = null
  }

  val featuresModified = baseline.featureCloudSyncEnabled != draft.featureCloudSyncEnabled ||
    baseline.featurePdfExportEnabled != draft.featurePdfExportEnabled ||
    baseline.featurePieceRateEnabled != draft.featurePieceRateEnabled
  val adsModified = baseline.adsEnabled != draft.adsEnabled ||
    baseline.adCrisisKillSwitch != draft.adCrisisKillSwitch ||
    baseline.bannerAdsEnabled != draft.bannerAdsEnabled ||
    baseline.interstitialEnabled != draft.interstitialEnabled ||
    baseline.nativeAdsEnabled != draft.nativeAdsEnabled ||
    baseline.appOpenAdsEnabled != draft.appOpenAdsEnabled ||
    baseline.rewardedAdsEnabled != draft.rewardedAdsEnabled ||
    baseline.interstitialCooldownSec != draft.interstitialCooldownSec ||
    baseline.maxInterstitialsPerDay != draft.maxInterstitialsPerDay ||
    baseline.maxInterstitialsPerSession != draft.maxInterstitialsPerSession ||
    baseline.coldStartWarmupSec != draft.coldStartWarmupSec ||
    baseline.rewardedShieldMinutes != draft.rewardedShieldMinutes ||
    baseline.appOpenCooldownHours != draft.appOpenCooldownHours ||
    baseline.newUserAdGraceDays != draft.newUserAdGraceDays
  val maintModified = baseline.maintenanceModeEnabled != draft.maintenanceModeEnabled ||
    baseline.maintenanceBannerEnabled != draft.maintenanceBannerEnabled ||
    baseline.maintenanceStartUtc != draft.maintenanceStartUtc ||
    baseline.maintenanceEndUtc != draft.maintenanceEndUtc ||
    baseline.maintenanceBannerTexts != draft.maintenanceBannerTexts
  val anyModified = featuresModified || adsModified || maintModified

  val defaultDraftImpact = lStr(R.string.switch_impact_default_draft)
  val adsOffImpact = lStr(R.string.switch_impact_ads_master_off)
  val killOnImpact = lStr(R.string.controls_confirm_kill_msg, AdminConstants.CURRENT_VERSION_NAME)
  val killOnBtn = lStr(R.string.controls_confirm_kill_btn)
  val maintOnImpact = lStr(R.string.controls_confirm_maint_msg, AdminConstants.CURRENT_VERSION_NAME)
  val maintOnBtn = lStr(R.string.controls_confirm_maint_btn)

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

  val onFeatureCount = listOf(
    draft.featureCloudSyncEnabled,
    draft.featurePdfExportEnabled,
    draft.featurePieceRateEnabled,
  ).count { it }

  // 1. Feature Flags Card
  CollapsibleOpsCard(
    title = lStr(R.string.controls_feature_title),
    subtitle = lStr(R.string.section_remote_flags),
    icon = Icons.Rounded.Tune,
    statusText = lStr(R.string.summary_flags_count, onFeatureCount, 3),
    statusContainerColor = if (onFeatureCount == 3) OpsTheme.colors.healthyContainer else OpsTheme.colors.warningContainer,
    statusContentColor = if (onFeatureCount == 3) OpsTheme.colors.healthy else OpsTheme.colors.warning,
    isModified = featuresModified,
    canExpand = caps.canEditFeatureFlags,
    expanded = expandedCard == FlagCardKey.FLAGS,
    onToggleExpand = { expandedCard = if (expandedCard == FlagCardKey.FLAGS) null else FlagCardKey.FLAGS },
    toggleTag = "toggle_feature_flags_card",
  ) {
    LiveBadge(lStr(R.string.controls_live_on_version, AdminConstants.CURRENT_VERSION_NAME))
    val cloudLabel = lStr(R.string.controls_flag_cloud_sync)
    val pdfLabel = lStr(R.string.controls_flag_pdf_export)
    val pieceLabel = lStr(R.string.controls_flag_piece_rate)
    FlagSwitchRow("feature_piece_rate_enabled", pieceLabel, draft.featurePieceRateEnabled, enabled = caps.canEditFeatureFlags) { on ->
      askSwitchConfirm("feature_piece_rate_enabled", pieceLabel, on) {
        onUpdate { it.copy(featurePieceRateEnabled = on) }
      }
    }
    Text(
      lStr(R.string.controls_flag_honesty_note),
      style = MaterialTheme.typography.bodySmall,
      color = OpsTheme.colors.inkMuted,
    )
    FlagSwitchRow("feature_cloud_sync_enabled", cloudLabel, draft.featureCloudSyncEnabled, enabled = caps.canEditFeatureFlags) { on ->
      askSwitchConfirm("feature_cloud_sync_enabled", cloudLabel, on) {
        onUpdate { it.copy(featureCloudSyncEnabled = on) }
      }
    }
    FlagSwitchRow("feature_pdf_export_enabled", pdfLabel, draft.featurePdfExportEnabled, enabled = caps.canEditFeatureFlags) { on ->
      askSwitchConfirm("feature_pdf_export_enabled", pdfLabel, on) {
        onUpdate { it.copy(featurePdfExportEnabled = on) }
      }
    }
    FoldCardActionRow(onFold = { expandedCard = null })
  }

  // 2. Monetization & Kill-Switch Card
  CollapsibleOpsCard(
    title = lStr(R.string.controls_ads_title),
    subtitle = lStr(
      R.string.summary_ads_status,
      if (draft.adsEnabled) "ON" else "OFF",
      if (draft.adCrisisKillSwitch) "ON" else "OFF",
    ),
    icon = Icons.Rounded.MonetizationOn,
    statusText = if (draft.adCrisisKillSwitch) "KILL ON" else if (draft.adsEnabled) lStr(R.string.status_saved) else "ADS OFF",
    statusContainerColor = if (draft.adCrisisKillSwitch) OpsTheme.colors.criticalContainer else if (draft.adsEnabled) OpsTheme.colors.healthyContainer else OpsTheme.colors.warningContainer,
    statusContentColor = if (draft.adCrisisKillSwitch) OpsTheme.colors.critical else if (draft.adsEnabled) OpsTheme.colors.healthy else OpsTheme.colors.warning,
    isModified = adsModified,
    canExpand = caps.canEditAdsSafe || caps.canToggleAdKillSwitch,
    expanded = expandedCard == FlagCardKey.ADS,
    onToggleExpand = { expandedCard = if (expandedCard == FlagCardKey.ADS) null else FlagCardKey.ADS },
    toggleTag = "toggle_ads_card",
  ) {
    LiveBadge(lStr(R.string.controls_ads_live_badge))
    val adsMasterLabel = lStr(R.string.controls_flag_ads_master)
    val killLabel = lStr(R.string.controls_flag_kill_switch)
    val bannerLabel = lStr(R.string.controls_flag_banner)
    val interLabel = lStr(R.string.controls_flag_interstitial)
    val nativeLabel = lStr(R.string.controls_flag_native)
    val appOpenLabel = lStr(R.string.controls_flag_app_open)
    val rewardedLabel = lStr(R.string.controls_flag_rewarded)
    FlagSwitchRow("ads_enabled", adsMasterLabel, draft.adsEnabled, enabled = caps.canEditAdsSafe) { on ->
      askSwitchConfirm(
        keyName = "ads_enabled",
        label = adsMasterLabel,
        newValue = on,
        impact = if (!on) adsOffImpact else defaultDraftImpact,
        riskLevel = if (!on) SwitchRiskLevel.HIGH_RISK else SwitchRiskLevel.STANDARD,
      ) { onUpdate { it.copy(adsEnabled = on) } }
    }
    FlagSwitchRow(
      "ad_crisis_kill_switch",
      killLabel,
      draft.adCrisisKillSwitch,
      enabled = caps.canToggleAdKillSwitch,
      showSuperAdminLock = !caps.canToggleAdKillSwitch,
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
    FlagSwitchRow("banner_ads_enabled", bannerLabel, draft.bannerAdsEnabled, enabled = caps.canEditAdsSafe) { on ->
      askSwitchConfirm("banner_ads_enabled", bannerLabel, on) {
        onUpdate { it.copy(bannerAdsEnabled = on) }
      }
    }
    FlagSwitchRow("interstitial_enabled", interLabel, draft.interstitialEnabled, enabled = caps.canEditAdsSafe) { on ->
      askSwitchConfirm("interstitial_enabled", interLabel, on) {
        onUpdate { it.copy(interstitialEnabled = on) }
      }
    }
    ReservedBadge(lStr(R.string.controls_ads_reserved_badge))
    Text(
      lStr(R.string.controls_ads_inactive_note),
      style = MaterialTheme.typography.bodySmall,
      color = OpsTheme.colors.inkMuted,
    )
    FlagSwitchRow("native_ads_enabled", nativeLabel, draft.nativeAdsEnabled, enabled = caps.canEditAdsSafe) { on ->
      askSwitchConfirm("native_ads_enabled", nativeLabel, on) {
        onUpdate { it.copy(nativeAdsEnabled = on) }
      }
    }
    FlagSwitchRow("app_open_ads_enabled", appOpenLabel, draft.appOpenAdsEnabled, enabled = caps.canEditAdsSafe) { on ->
      askSwitchConfirm("app_open_ads_enabled", appOpenLabel, on) {
        onUpdate { it.copy(appOpenAdsEnabled = on) }
      }
    }
    FlagSwitchRow("rewarded_ads_enabled", rewardedLabel, draft.rewardedAdsEnabled, enabled = caps.canEditAdsSafe) { on ->
      askSwitchConfirm("rewarded_ads_enabled", rewardedLabel, on) {
        onUpdate { it.copy(rewardedAdsEnabled = on) }
      }
    }
    Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
      OutlinedTextField(
        value = draft.interstitialCooldownSec.toString(),
        onValueChange = { v ->
          val parsed = v.filter(Char::isDigit).toIntOrNull()
          if (parsed != null) onUpdate { it.copy(interstitialCooldownSec = parsed) }
        },
        enabled = caps.canEditAdsSafe,
        isError = draft.interstitialCooldownSec !in AdminConstants.MIN_INTERSTITIAL_COOLDOWN_SEC..AdminConstants.MAX_INTERSTITIAL_COOLDOWN_SEC,
        label = { Text("cooldown_sec (120-3600)") },
        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
        singleLine = true,
        modifier = Modifier.weight(1f).testTag("interstitial_cooldown_input"),
      )
      OutlinedTextField(
        value = draft.maxInterstitialsPerDay.toString(),
        onValueChange = { v ->
          val parsed = v.filter(Char::isDigit).toIntOrNull() ?: 0
          onUpdate { it.copy(maxInterstitialsPerDay = parsed) }
        },
        enabled = caps.canEditAdsSafe,
        isError = draft.maxInterstitialsPerDay !in 0..AdminConstants.MAX_INTERSTITIALS_PER_DAY_CAP,
        label = { Text("max/day (0-10)") },
        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
        singleLine = true,
        modifier = Modifier.weight(1f).testTag("max_interstitials_day_input"),
      )
    }
    Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
      OutlinedTextField(
        value = draft.maxInterstitialsPerSession.toString(),
        onValueChange = { v ->
          val parsed = v.filter(Char::isDigit).toIntOrNull() ?: 0
          onUpdate { it.copy(maxInterstitialsPerSession = parsed) }
        },
        enabled = caps.canEditAdsSafe,
        isError = draft.maxInterstitialsPerSession !in 0..AdminConstants.MAX_INTERSTITIALS_PER_SESSION_CAP,
        label = { Text("max/session (0-5)") },
        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
        singleLine = true,
        modifier = Modifier.weight(1f).testTag("max_interstitials_session_input"),
      )
      OutlinedTextField(
        value = draft.coldStartWarmupSec.toString(),
        onValueChange = { v ->
          val parsed = v.filter(Char::isDigit).toIntOrNull() ?: 0
          onUpdate { it.copy(coldStartWarmupSec = parsed) }
        },
        enabled = caps.canEditAdsSafe,
        isError = draft.coldStartWarmupSec !in 0..AdminConstants.MAX_COLD_START_WARMUP_SEC,
        label = { Text("warmup_sec (0-600)") },
        supportingText = { Text(lStr(R.string.controls_warmup_hint)) },
        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
        singleLine = true,
        modifier = Modifier.weight(1f).testTag("cold_start_warmup_input"),
      )
    }
    Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
      OutlinedTextField(
        value = draft.appOpenCooldownHours.toString(),
        onValueChange = { v -> onUpdate { it.copy(appOpenCooldownHours = v.filter(Char::isDigit).toIntOrNull() ?: 4) } },
        enabled = caps.canEditAdsSafe,
        isError = draft.appOpenCooldownHours !in 1..72,
        label = { Text("app_open hrs (1-72)") },
        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
        singleLine = true,
        modifier = Modifier.weight(1f),
      )
      OutlinedTextField(
        value = draft.newUserAdGraceDays.toString(),
        onValueChange = { v -> onUpdate { it.copy(newUserAdGraceDays = v.filter(Char::isDigit).toIntOrNull() ?: 0) } },
        enabled = caps.canEditAdsSafe,
        isError = draft.newUserAdGraceDays !in 0..AdminConstants.MAX_NEW_USER_GRACE_DAYS,
        label = { Text("grace days (0-30)") },
        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
        singleLine = true,
        modifier = Modifier.weight(1f),
      )
    }
    OutlinedTextField(
      value = draft.rewardedShieldMinutes.toString(),
      onValueChange = {},
      enabled = false,
      readOnly = true,
      label = { Text("rewarded_shield_minutes (DEPRECATED)") },
      supportingText = { Text(lStr(R.string.controls_rewarded_shield_deprecated)) },
      singleLine = true,
      modifier = Modifier.fillMaxWidth(),
    )
    if (!caps.canEditAdsSafe) ReadOnlyBadge()
    FoldCardActionRow(onFold = { expandedCard = null })
  }

  // 3. Maintenance Mode & 5-Language Banner Card
  CollapsibleOpsCard(
    title = lStr(R.string.controls_maintenance_title),
    subtitle = lStr(
      R.string.summary_maint_status,
      if (draft.maintenanceModeEnabled) "ON" else "OFF",
      if (draft.maintenanceBannerEnabled) "ON" else "OFF",
    ),
    icon = Icons.Rounded.Build,
    statusText = if (draft.maintenanceModeEnabled) "ACTIVE" else lStr(R.string.status_saved),
    statusContainerColor = if (draft.maintenanceModeEnabled) OpsTheme.colors.criticalContainer else OpsTheme.colors.healthyContainer,
    statusContentColor = if (draft.maintenanceModeEnabled) OpsTheme.colors.critical else OpsTheme.colors.healthy,
    isModified = maintModified,
    canExpand = caps.canEditMaintenanceText || caps.canToggleMaintenanceMode,
    expanded = expandedCard == FlagCardKey.MAINTENANCE,
    onToggleExpand = { expandedCard = if (expandedCard == FlagCardKey.MAINTENANCE) null else FlagCardKey.MAINTENANCE },
    toggleTag = "toggle_maintenance_card",
  ) {
    LiveBadge(lStr(R.string.controls_live_on_version, AdminConstants.CURRENT_VERSION_NAME))
    val maintLabel = lStr(R.string.controls_flag_maintenance)
    val maintBannerLabel = lStr(R.string.controls_flag_maint_banner)
    FlagSwitchRow(
      "maintenance_mode_enabled",
      maintLabel,
      draft.maintenanceModeEnabled,
      enabled = caps.canToggleMaintenanceMode,
      showSuperAdminLock = !caps.canToggleMaintenanceMode,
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
    FlagSwitchRow("maintenance_banner_enabled", maintBannerLabel, draft.maintenanceBannerEnabled, enabled = caps.canEditMaintenanceText) { on ->
      askSwitchConfirm("maintenance_banner_enabled", maintBannerLabel, on) {
        onUpdate { it.copy(maintenanceBannerEnabled = on) }
      }
    }
    UtcTimeWindowPickerCard(
      startUtc = draft.maintenanceStartUtc,
      endUtc = draft.maintenanceEndUtc,
      enabled = caps.canEditMaintenanceText,
      onChangeWindow = { newStart, newEnd ->
        onUpdate { it.copy(maintenanceStartUtc = newStart, maintenanceEndUtc = newEnd) }
      },
      title = lStr(R.string.time_window_title),
      testTagPrefix = "maint_window",
    )

    LanguageSelectorRow(selected = bannerLang, onSelect = { bannerLang = it })
    val dir = if (bannerLang.isRtl) LayoutDirection.Rtl else LayoutDirection.Ltr
    CompositionLocalProvider(LocalLayoutDirection provides dir) {
      OutlinedTextField(
        value = draft.maintenanceBannerTexts[bannerLang.tag].orEmpty(),
        onValueChange = { v -> onUpdate { it.copy(maintenanceBannerTexts = it.maintenanceBannerTexts + (bannerLang.tag to v)) } },
        enabled = caps.canEditMaintenanceText,
        label = { Text("maintenance_banner_text_${bannerLang.tag}") },
        minLines = 2,
        modifier = Modifier.fillMaxWidth(),
      )
      Surface(
        shape = MaterialTheme.shapes.small,
        color = OpsTheme.colors.warningContainer,
        border = BorderStroke(1.dp, OpsTheme.colors.warning.copy(alpha = 0.4f)),
        modifier = Modifier.fillMaxWidth(),
      ) {
        Row(modifier = Modifier.padding(10.dp), horizontalArrangement = Arrangement.spacedBy(8.dp), verticalAlignment = Alignment.CenterVertically) {
          Icon(Icons.Rounded.WarningAmber, contentDescription = null, tint = OpsTheme.colors.warning, modifier = Modifier.size(18.dp))
          Text(
            draft.maintenanceBannerTexts[bannerLang.tag].orEmpty().ifBlank { lStr(R.string.controls_banner_preview_placeholder) },
            style = MaterialTheme.typography.bodySmall,
            color = OpsTheme.colors.warning,
            fontWeight = FontWeight.Medium,
          )
        }
      }
    }
    if (!caps.canEditMaintenanceText) ReadOnlyBadge()
    FoldCardActionRow(onFold = { expandedCard = null })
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
  var expandedLink by remember { mutableStateOf<LinkCardKey?>(null) }
  var expandedPreset by remember { mutableStateOf<PresetCardKey?>(null) }

  // Auto-fold safely only when save/publish succeeds and updates baseline.
  LaunchedEffect(linksBaseline) { expandedLink = null }
  LaunchedEffect(presetsBaseline) { expandedPreset = null }

  val linksModified = linksBaseline != linksDraft
  val presetsModified = presetsBaseline != presetsDraft

  Row(
    modifier = Modifier.fillMaxWidth(),
    horizontalArrangement = Arrangement.SpaceBetween,
    verticalAlignment = Alignment.CenterVertically,
  ) {
    Text(lStr(R.string.controls_links_title), style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.SemiBold)
    LiveBadge(lStr(R.string.controls_links_live_badge))
  }

  val linkSpecs = listOf(
    SupportLinkSpec(LinkCardKey.WHATSAPP, R.string.controls_link_whatsapp, Icons.Rounded.Campaign, linksBaseline.whatsappUrl, linksDraft.whatsappUrl) { v -> onUpdateLinks { it.copy(whatsappUrl = v) } },
    SupportLinkSpec(LinkCardKey.TELEGRAM, R.string.controls_link_telegram, Icons.Rounded.NotificationsActive, linksBaseline.telegramUrl, linksDraft.telegramUrl) { v -> onUpdateLinks { it.copy(telegramUrl = v) } },
    SupportLinkSpec(LinkCardKey.FACEBOOK, R.string.controls_link_facebook, Icons.Rounded.Link, linksBaseline.facebookUrl, linksDraft.facebookUrl) { v -> onUpdateLinks { it.copy(facebookUrl = v) } },
    SupportLinkSpec(LinkCardKey.YOUTUBE, R.string.controls_link_youtube, Icons.Rounded.Link, linksBaseline.youtubeUrl, linksDraft.youtubeUrl) { v -> onUpdateLinks { it.copy(youtubeUrl = v) } },
    SupportLinkSpec(LinkCardKey.PRIVACY, R.string.controls_link_privacy, Icons.Rounded.Policy, linksBaseline.privacyPolicyUrl, linksDraft.privacyPolicyUrl) { v -> onUpdateLinks { it.copy(privacyPolicyUrl = v) } },
    SupportLinkSpec(LinkCardKey.TERMS, R.string.controls_link_terms, Icons.Rounded.Policy, linksBaseline.termsUrl, linksDraft.termsUrl) { v -> onUpdateLinks { it.copy(termsUrl = v) } },
    SupportLinkSpec(LinkCardKey.FAQ, R.string.controls_link_faq, Icons.Rounded.HelpOutline, linksBaseline.faqUrl, linksDraft.faqUrl) { v -> onUpdateLinks { it.copy(faqUrl = v) } },
    SupportLinkSpec(LinkCardKey.EMAIL, R.string.controls_link_email, Icons.Rounded.Email, linksBaseline.supportEmail, linksDraft.supportEmail) { v -> onUpdateLinks { it.copy(supportEmail = v) } },
  )

  linkSpecs.forEach { spec ->
    val isMod = spec.savedValue != spec.draftValue
    val isSet = spec.draftValue.isNotBlank()
    val label = lStr(spec.labelRes)
    CollapsibleOpsCard(
      title = label,
      subtitle = spec.draftValue.ifBlank { lStr(R.string.status_not_set) },
      icon = spec.icon,
      statusText = lStr(if (isSet) R.string.status_set else R.string.status_empty),
      statusContainerColor = if (isSet) OpsTheme.colors.healthyContainer else OpsTheme.colors.well,
      statusContentColor = if (isSet) OpsTheme.colors.healthy else OpsTheme.colors.inkMuted,
      isModified = isMod,
      canExpand = caps.canEditSupportLinks,
      expanded = expandedLink == spec.key,
      onToggleExpand = {
        expandedPreset = null
        expandedLink = if (expandedLink == spec.key) null else spec.key
      },
      toggleTag = "toggle_link_${spec.key.name.lowercase()}",
    ) {
      OutlinedTextField(
        value = spec.draftValue,
        onValueChange = spec.onValueChange,
        label = { Text(label) },
        singleLine = true,
        modifier = Modifier.fillMaxWidth(),
      )
      FoldCardActionRow(
        onFold = { expandedLink = null },
        saveLabel = if (linksModified) lStr(R.string.action_review_diff_save_links) else null,
        onSave = if (linksModified) onSaveLinks else null,
      )
    }
  }

  if (caps.canEditSupportLinks && linksModified) {
    Button(onClick = onSaveLinks, modifier = Modifier.fillMaxWidth().height(48.dp)) {
      Icon(Icons.Rounded.Save, contentDescription = null, modifier = Modifier.size(18.dp))
      Spacer(Modifier.width(6.dp))
      Text(lStr(R.string.action_review_diff_save_links))
    }
  } else if (!caps.canEditSupportLinks) {
    ReadOnlyBadge()
  }

  Spacer(Modifier.height(4.dp))
  Row(
    modifier = Modifier.fillMaxWidth(),
    horizontalArrangement = Arrangement.SpaceBetween,
    verticalAlignment = Alignment.CenterVertically,
  ) {
    Text(lStr(R.string.controls_presets_title), style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.SemiBold)
    ReservedBadge()
  }

  CollapsibleOpsCard(
    title = lStr(R.string.card_preset_multipliers_title),
    subtitle = presetsDraft.overtimeMultipliersCsv.ifBlank { lStr(R.string.status_not_set) },
    icon = Icons.Rounded.Tune,
    statusText = lStr(R.string.status_saved),
    statusContainerColor = OpsTheme.colors.well,
    statusContentColor = MaterialTheme.colorScheme.onSurfaceVariant,
    isModified = presetsBaseline.overtimeMultipliersCsv != presetsDraft.overtimeMultipliersCsv,
    canExpand = caps.canEditDomainPresets,
    expanded = expandedPreset == PresetCardKey.MULTIPLIERS,
    onToggleExpand = {
      expandedLink = null
      expandedPreset = if (expandedPreset == PresetCardKey.MULTIPLIERS) null else PresetCardKey.MULTIPLIERS
    },
  ) {
    OutlinedTextField(
      value = presetsDraft.overtimeMultipliersCsv,
      onValueChange = { v -> onUpdatePresets { it.copy(overtimeMultipliersCsv = v) } },
      label = { Text(lStr(R.string.controls_preset_multipliers)) },
      singleLine = true,
      modifier = Modifier.fillMaxWidth(),
    )
    FoldCardActionRow(onFold = { expandedPreset = null })
  }

  CollapsibleOpsCard(
    title = lStr(R.string.card_preset_currencies_title),
    subtitle = presetsDraft.currencyDefaultsCsv.ifBlank { lStr(R.string.status_not_set) },
    icon = Icons.Rounded.MonetizationOn,
    statusText = lStr(R.string.status_saved),
    statusContainerColor = OpsTheme.colors.well,
    statusContentColor = MaterialTheme.colorScheme.onSurfaceVariant,
    isModified = presetsBaseline.currencyDefaultsCsv != presetsDraft.currencyDefaultsCsv,
    canExpand = caps.canEditDomainPresets,
    expanded = expandedPreset == PresetCardKey.CURRENCIES,
    onToggleExpand = {
      expandedLink = null
      expandedPreset = if (expandedPreset == PresetCardKey.CURRENCIES) null else PresetCardKey.CURRENCIES
    },
  ) {
    OutlinedTextField(
      value = presetsDraft.currencyDefaultsCsv,
      onValueChange = { v -> onUpdatePresets { it.copy(currencyDefaultsCsv = v) } },
      label = { Text(lStr(R.string.controls_preset_currencies)) },
      singleLine = true,
      modifier = Modifier.fillMaxWidth(),
    )
    FoldCardActionRow(onFold = { expandedPreset = null })
  }

  CollapsibleOpsCard(
    title = lStr(R.string.card_preset_reminder_title),
    subtitle = lStr(R.string.summary_preset_days, presetsDraft.defaultBackupReminderDays),
    icon = Icons.Rounded.Schedule,
    statusText = lStr(R.string.status_saved),
    statusContainerColor = OpsTheme.colors.well,
    statusContentColor = MaterialTheme.colorScheme.onSurfaceVariant,
    isModified = presetsBaseline.defaultBackupReminderDays != presetsDraft.defaultBackupReminderDays,
    canExpand = caps.canEditDomainPresets,
    expanded = expandedPreset == PresetCardKey.REMINDER,
    onToggleExpand = {
      expandedLink = null
      expandedPreset = if (expandedPreset == PresetCardKey.REMINDER) null else PresetCardKey.REMINDER
    },
  ) {
    OutlinedTextField(
      value = presetsDraft.defaultBackupReminderDays.toString(),
      onValueChange = { v -> onUpdatePresets { it.copy(defaultBackupReminderDays = v.filter(Char::isDigit).toIntOrNull() ?: 7) } },
      label = { Text(lStr(R.string.controls_preset_reminder)) },
      keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
      singleLine = true,
      modifier = Modifier.fillMaxWidth(),
    )
    FoldCardActionRow(onFold = { expandedPreset = null })
  }

  CollapsibleOpsCard(
    title = lStr(R.string.card_preset_holidays_title),
    subtitle = if (presetsDraft.holidayNotesJson.isBlank()) lStr(R.string.status_empty) else "${presetsDraft.holidayNotesJson.length} chars",
    icon = Icons.Rounded.Code,
    statusText = lStr(if (presetsDraft.holidayNotesJson.isNotBlank()) R.string.status_set else R.string.status_empty),
    statusContainerColor = if (presetsDraft.holidayNotesJson.isNotBlank()) OpsTheme.colors.healthyContainer else OpsTheme.colors.well,
    statusContentColor = if (presetsDraft.holidayNotesJson.isNotBlank()) OpsTheme.colors.healthy else OpsTheme.colors.inkMuted,
    isModified = presetsBaseline.holidayNotesJson != presetsDraft.holidayNotesJson,
    canExpand = caps.canEditDomainPresets,
    expanded = expandedPreset == PresetCardKey.HOLIDAYS,
    onToggleExpand = {
      expandedLink = null
      expandedPreset = if (expandedPreset == PresetCardKey.HOLIDAYS) null else PresetCardKey.HOLIDAYS
    },
  ) {
    OutlinedTextField(
      value = presetsDraft.holidayNotesJson,
      onValueChange = { v -> onUpdatePresets { it.copy(holidayNotesJson = v) } },
      label = { Text(lStr(R.string.controls_preset_holidays)) },
      minLines = 3,
      modifier = Modifier.fillMaxWidth(),
    )
    FoldCardActionRow(onFold = { expandedPreset = null })
  }

  if (caps.canEditDomainPresets && presetsModified) {
    Button(onClick = onSavePresets, modifier = Modifier.fillMaxWidth().height(48.dp)) {
      Icon(Icons.Rounded.Save, contentDescription = null, modifier = Modifier.size(18.dp))
      Spacer(Modifier.width(6.dp))
      Text(lStr(R.string.action_review_diff_save_presets))
    }
  } else if (!caps.canEditDomainPresets) {
    ReadOnlyBadge()
  }
}

@Composable
private fun FoldCardActionRow(
  onFold: () -> Unit,
  saveLabel: String? = null,
  onSave: (() -> Unit)? = null,
) {
  Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
    OutlinedButton(
      onClick = onFold,
      modifier = Modifier.weight(1f).height(48.dp),
    ) {
      Text(lStr(R.string.action_fold_close))
    }
    if (saveLabel != null && onSave != null) {
      Button(
        onClick = onSave,
        modifier = Modifier.weight(1.3f).height(48.dp),
      ) {
        Text(saveLabel, maxLines = 1)
      }
    }
  }
}

@Composable
private fun FlagSwitchRow(
  keyName: String,
  label: String,
  checked: Boolean,
  enabled: Boolean = true,
  showSuperAdminLock: Boolean = false,
  onCheckedChange: (Boolean) -> Unit,
) {
  Row(
    modifier = Modifier.fillMaxWidth(),
    horizontalArrangement = Arrangement.SpaceBetween,
    verticalAlignment = Alignment.CenterVertically,
  ) {
    Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
      Text(label, style = MaterialTheme.typography.bodyMedium, fontWeight = FontWeight.Medium)
      Text(keyName, fontFamily = JetBrainsMonoFontFamily, style = MaterialTheme.typography.labelSmall, color = OpsTheme.colors.inkMuted)
      if (showSuperAdminLock) {
        SuperAdminLockBadge()
      }
    }
    Switch(checked = checked, enabled = enabled, onCheckedChange = onCheckedChange)
  }
}
