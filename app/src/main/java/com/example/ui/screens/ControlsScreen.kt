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
import androidx.compose.material.icons.rounded.Link
import androidx.compose.material.icons.rounded.Save
import androidx.compose.material.icons.rounded.Tune
import androidx.compose.material.icons.rounded.WarningAmber
import androidx.compose.material3.Button
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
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
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.dp
import com.example.R
import com.example.core.AdminConstants
import com.example.core.SupportedLanguage
import com.example.model.DomainPresetsConfig
import com.example.model.RemoteFlagsConfig
import com.example.model.SupportLinksConfig
import com.example.ui.components.LanguageSelectorRow
import com.example.ui.components.LiveBadge
import com.example.ui.components.OpsCard
import com.example.ui.components.ReservedBadge
import com.example.ui.components.SwitchConfirmDialog
import com.example.ui.components.SwitchConfirmRequest
import com.example.ui.components.SwitchRiskLevel
import com.example.ui.components.WarningBanner
import com.example.ui.components.lStr
import com.example.ui.theme.JetBrainsMonoFontFamily
import com.example.ui.theme.OpsTheme
import com.example.ui.viewmodel.AdminUiState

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
      RemoteFlagsAndAdsPane(state.remoteFlagsDraft, onUpdateFlags, onRequestSaveFlags)
    } else {
      LinksAndPresetsPane(state.supportLinksDraft, state.domainPresetsDraft, onUpdateLinks, onRequestSaveLinks, onUpdatePresets, onRequestSavePresets)
    }
    Spacer(Modifier.height(12.dp))
  }
}

@Composable
private fun RemoteFlagsAndAdsPane(
  draft: RemoteFlagsConfig,
  onUpdate: ((RemoteFlagsConfig) -> RemoteFlagsConfig) -> Unit,
  onSave: () -> Unit,
) {
  var bannerLang by remember { mutableStateOf(SupportedLanguage.EN) }
  var pendingSwitch by remember { mutableStateOf<SwitchConfirmRequest?>(null) }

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

  // Feature Flags
  OpsCard {
    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
      Icon(Icons.Rounded.Tune, contentDescription = null, tint = MaterialTheme.colorScheme.primary, modifier = Modifier.size(20.dp))
      Text(lStr(R.string.controls_feature_title), style = MaterialTheme.typography.titleMedium)
    }
    LiveBadge(lStr(R.string.controls_live_on_version, AdminConstants.CURRENT_VERSION_NAME))
    Text("app_config/remote_flags", fontFamily = JetBrainsMonoFontFamily, style = MaterialTheme.typography.labelSmall, color = OpsTheme.colors.inkMuted)
    val cloudLabel = lStr(R.string.controls_flag_cloud_sync)
    val pdfLabel = lStr(R.string.controls_flag_pdf_export)
    val pieceLabel = lStr(R.string.controls_flag_piece_rate)
    FlagSwitchRow("feature_cloud_sync_enabled", cloudLabel, draft.featureCloudSyncEnabled) { on ->
      askSwitchConfirm("feature_cloud_sync_enabled", cloudLabel, on) {
        onUpdate { it.copy(featureCloudSyncEnabled = on) }
      }
    }
    FlagSwitchRow("feature_pdf_export_enabled", pdfLabel, draft.featurePdfExportEnabled) { on ->
      askSwitchConfirm("feature_pdf_export_enabled", pdfLabel, on) {
        onUpdate { it.copy(featurePdfExportEnabled = on) }
      }
    }
    FlagSwitchRow("feature_piece_rate_enabled", pieceLabel, draft.featurePieceRateEnabled) { on ->
      askSwitchConfirm("feature_piece_rate_enabled", pieceLabel, on) {
        onUpdate { it.copy(featurePieceRateEnabled = on) }
      }
    }
  }

  // Monetization, Granular Ad Caps & Crisis Kill-Switch
  OpsCard {
    Text(lStr(R.string.controls_ads_title), style = MaterialTheme.typography.titleMedium)
    LiveBadge(lStr(R.string.controls_ads_live_badge))
    val adsMasterLabel = lStr(R.string.controls_flag_ads_master)
    val killLabel = lStr(R.string.controls_flag_kill_switch)
    val bannerLabel = lStr(R.string.controls_flag_banner)
    val interLabel = lStr(R.string.controls_flag_interstitial)
    val nativeLabel = lStr(R.string.controls_flag_native)
    val appOpenLabel = lStr(R.string.controls_flag_app_open)
    val rewardedLabel = lStr(R.string.controls_flag_rewarded)
    FlagSwitchRow("ads_enabled", adsMasterLabel, draft.adsEnabled) { on ->
      askSwitchConfirm(
        keyName = "ads_enabled",
        label = adsMasterLabel,
        newValue = on,
        impact = if (!on) adsOffImpact else defaultDraftImpact,
        riskLevel = if (!on) SwitchRiskLevel.HIGH_RISK else SwitchRiskLevel.STANDARD,
      ) { onUpdate { it.copy(adsEnabled = on) } }
    }
    FlagSwitchRow("ad_crisis_kill_switch", killLabel, draft.adCrisisKillSwitch) { on ->
      askSwitchConfirm(
        keyName = "ad_crisis_kill_switch",
        label = killLabel,
        newValue = on,
        impact = if (on) killOnImpact else defaultDraftImpact,
        riskLevel = if (on) SwitchRiskLevel.HIGH_RISK else SwitchRiskLevel.STANDARD,
        confirmLabel = if (on) killOnBtn else null,
      ) { onUpdate { it.copy(adCrisisKillSwitch = on) } }
    }
    FlagSwitchRow("banner_ads_enabled", bannerLabel, draft.bannerAdsEnabled) { on ->
      askSwitchConfirm("banner_ads_enabled", bannerLabel, on) {
        onUpdate { it.copy(bannerAdsEnabled = on) }
      }
    }
    FlagSwitchRow("interstitial_enabled", interLabel, draft.interstitialEnabled) { on ->
      askSwitchConfirm("interstitial_enabled", interLabel, on) {
        onUpdate { it.copy(interstitialEnabled = on) }
      }
    }
    ReservedBadge(lStr(R.string.controls_ads_reserved_badge))
    FlagSwitchRow("native_ads_enabled", nativeLabel, draft.nativeAdsEnabled) { on ->
      askSwitchConfirm("native_ads_enabled", nativeLabel, on) {
        onUpdate { it.copy(nativeAdsEnabled = on) }
      }
    }
    FlagSwitchRow("app_open_ads_enabled", appOpenLabel, draft.appOpenAdsEnabled) { on ->
      askSwitchConfirm("app_open_ads_enabled", appOpenLabel, on) {
        onUpdate { it.copy(appOpenAdsEnabled = on) }
      }
    }
    FlagSwitchRow("rewarded_ads_enabled", rewardedLabel, draft.rewardedAdsEnabled) { on ->
      askSwitchConfirm("rewarded_ads_enabled", rewardedLabel, on) {
        onUpdate { it.copy(rewardedAdsEnabled = on) }
      }
    }

    Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
      OutlinedTextField(
        value = draft.interstitialCooldownSec.toString(),
        onValueChange = { v -> onUpdate { it.copy(interstitialCooldownSec = v.filter(Char::isDigit).toIntOrNull() ?: 30) } },
        label = { Text("cooldown_sec (min 30)") },
        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
        singleLine = true,
        modifier = Modifier.weight(1f).testTag("interstitial_cooldown_input"),
      )
      OutlinedTextField(
        value = draft.maxInterstitialsPerDay.toString(),
        onValueChange = { v -> onUpdate { it.copy(maxInterstitialsPerDay = v.filter(Char::isDigit).toIntOrNull() ?: 0) } },
        label = { Text("max/day") },
        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
        singleLine = true,
        modifier = Modifier.weight(1f),
      )
    }
    Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
      OutlinedTextField(
        value = draft.appOpenCooldownHours.toString(),
        onValueChange = { v -> onUpdate { it.copy(appOpenCooldownHours = v.filter(Char::isDigit).toIntOrNull() ?: 4) } },
        label = { Text("app_open hrs (Res)") },
        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
        singleLine = true,
        modifier = Modifier.weight(1f),
      )
      OutlinedTextField(
        value = draft.newUserAdGraceDays.toString(),
        onValueChange = { v -> onUpdate { it.copy(newUserAdGraceDays = v.filter(Char::isDigit).toIntOrNull() ?: 0) } },
        label = { Text("grace days (0-30)") },
        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
        singleLine = true,
        modifier = Modifier.weight(1f),
      )
    }
  }

  // Maintenance Mode & 5-Language RTL Banner
  OpsCard {
    Text(lStr(R.string.controls_maintenance_title), style = MaterialTheme.typography.titleMedium)
    LiveBadge(lStr(R.string.controls_live_on_version, AdminConstants.CURRENT_VERSION_NAME))
    val maintLabel = lStr(R.string.controls_flag_maintenance)
    val maintBannerLabel = lStr(R.string.controls_flag_maint_banner)
    FlagSwitchRow("maintenance_mode_enabled", maintLabel, draft.maintenanceModeEnabled) { on ->
      askSwitchConfirm(
        keyName = "maintenance_mode_enabled",
        label = maintLabel,
        newValue = on,
        impact = if (on) maintOnImpact else defaultDraftImpact,
        riskLevel = if (on) SwitchRiskLevel.HIGH_RISK else SwitchRiskLevel.STANDARD,
        confirmLabel = if (on) maintOnBtn else null,
      ) { onUpdate { it.copy(maintenanceModeEnabled = on) } }
    }
    FlagSwitchRow("maintenance_banner_enabled", maintBannerLabel, draft.maintenanceBannerEnabled) { on ->
      askSwitchConfirm("maintenance_banner_enabled", maintBannerLabel, on) {
        onUpdate { it.copy(maintenanceBannerEnabled = on) }
      }
    }
    Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
      OutlinedTextField(
        value = draft.maintenanceStartUtc,
        onValueChange = { v -> onUpdate { it.copy(maintenanceStartUtc = v) } },
        label = { Text("Start UTC (optional)") },
        placeholder = { Text("2026-12-25T18:00:00Z") },
        singleLine = true,
        modifier = Modifier.weight(1f),
      )
      OutlinedTextField(
        value = draft.maintenanceEndUtc,
        onValueChange = { v -> onUpdate { it.copy(maintenanceEndUtc = v) } },
        label = { Text("End UTC (optional)") },
        placeholder = { Text("2026-12-25T20:00:00Z") },
        singleLine = true,
        modifier = Modifier.weight(1f),
      )
    }

    LanguageSelectorRow(selected = bannerLang, onSelect = { bannerLang = it })
    val dir = if (bannerLang.isRtl) LayoutDirection.Rtl else LayoutDirection.Ltr
    CompositionLocalProvider(LocalLayoutDirection provides dir) {
      OutlinedTextField(
        value = draft.maintenanceBannerTexts[bannerLang.tag].orEmpty(),
        onValueChange = { v -> onUpdate { it.copy(maintenanceBannerTexts = it.maintenanceBannerTexts + (bannerLang.tag to v)) } },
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
  }

  Button(
    onClick = onSave,
    modifier = Modifier.fillMaxWidth().height(48.dp).testTag("save_remote_flags_button"),
  ) {
    Icon(Icons.Rounded.Save, contentDescription = null, modifier = Modifier.size(18.dp))
    Spacer(Modifier.width(6.dp))
    Text(lStr(R.string.action_review_diff_save_flags))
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
  links: SupportLinksConfig,
  presets: DomainPresetsConfig,
  onUpdateLinks: ((SupportLinksConfig) -> SupportLinksConfig) -> Unit,
  onSaveLinks: () -> Unit,
  onUpdatePresets: ((DomainPresetsConfig) -> DomainPresetsConfig) -> Unit,
  onSavePresets: () -> Unit,
) {
  OpsCard {
    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
      Icon(Icons.Rounded.Link, contentDescription = null, tint = MaterialTheme.colorScheme.primary, modifier = Modifier.size(20.dp))
      Text(lStr(R.string.controls_links_title), style = MaterialTheme.typography.titleMedium)
    }
    LiveBadge(lStr(R.string.controls_links_live_badge))
    Text("app_config/support_links (https:// & email validated)", fontFamily = JetBrainsMonoFontFamily, style = MaterialTheme.typography.labelSmall, color = OpsTheme.colors.inkMuted)
    OutlinedTextField(value = links.whatsappUrl, onValueChange = { v -> onUpdateLinks { it.copy(whatsappUrl = v) } }, label = { Text(lStr(R.string.controls_link_whatsapp)) }, singleLine = true, modifier = Modifier.fillMaxWidth())
    OutlinedTextField(value = links.telegramUrl, onValueChange = { v -> onUpdateLinks { it.copy(telegramUrl = v) } }, label = { Text(lStr(R.string.controls_link_telegram)) }, singleLine = true, modifier = Modifier.fillMaxWidth())
    OutlinedTextField(value = links.facebookUrl, onValueChange = { v -> onUpdateLinks { it.copy(facebookUrl = v) } }, label = { Text(lStr(R.string.controls_link_facebook)) }, singleLine = true, modifier = Modifier.fillMaxWidth())
    OutlinedTextField(value = links.youtubeUrl, onValueChange = { v -> onUpdateLinks { it.copy(youtubeUrl = v) } }, label = { Text(lStr(R.string.controls_link_youtube)) }, singleLine = true, modifier = Modifier.fillMaxWidth())
    OutlinedTextField(value = links.privacyPolicyUrl, onValueChange = { v -> onUpdateLinks { it.copy(privacyPolicyUrl = v) } }, label = { Text(lStr(R.string.controls_link_privacy)) }, singleLine = true, modifier = Modifier.fillMaxWidth())
    OutlinedTextField(value = links.termsUrl, onValueChange = { v -> onUpdateLinks { it.copy(termsUrl = v) } }, label = { Text(lStr(R.string.controls_link_terms)) }, singleLine = true, modifier = Modifier.fillMaxWidth())
    OutlinedTextField(value = links.faqUrl, onValueChange = { v -> onUpdateLinks { it.copy(faqUrl = v) } }, label = { Text(lStr(R.string.controls_link_faq)) }, singleLine = true, modifier = Modifier.fillMaxWidth())
    OutlinedTextField(value = links.supportEmail, onValueChange = { v -> onUpdateLinks { it.copy(supportEmail = v) } }, label = { Text(lStr(R.string.controls_link_email)) }, singleLine = true, modifier = Modifier.fillMaxWidth())
    Button(onClick = onSaveLinks, modifier = Modifier.fillMaxWidth().height(48.dp)) {
      Text(lStr(R.string.action_review_diff_save_links))
    }
  }

  OpsCard {
    Text(lStr(R.string.controls_presets_title), style = MaterialTheme.typography.titleMedium)
    ReservedBadge()
    Text("app_config/domain_presets", fontFamily = JetBrainsMonoFontFamily, style = MaterialTheme.typography.labelSmall, color = OpsTheme.colors.inkMuted)
    OutlinedTextField(
      value = presets.overtimeMultipliersCsv,
      onValueChange = { v -> onUpdatePresets { it.copy(overtimeMultipliersCsv = v) } },
      label = { Text(lStr(R.string.controls_preset_multipliers)) },
      singleLine = true,
      modifier = Modifier.fillMaxWidth(),
    )
    OutlinedTextField(
      value = presets.currencyDefaultsCsv,
      onValueChange = { v -> onUpdatePresets { it.copy(currencyDefaultsCsv = v) } },
      label = { Text(lStr(R.string.controls_preset_currencies)) },
      singleLine = true,
      modifier = Modifier.fillMaxWidth(),
    )
    OutlinedTextField(
      value = presets.defaultBackupReminderDays.toString(),
      onValueChange = { v -> onUpdatePresets { it.copy(defaultBackupReminderDays = v.filter(Char::isDigit).toIntOrNull() ?: 7) } },
      label = { Text(lStr(R.string.controls_preset_reminder)) },
      keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
      singleLine = true,
      modifier = Modifier.fillMaxWidth(),
    )
    OutlinedTextField(
      value = presets.holidayNotesJson,
      onValueChange = { v -> onUpdatePresets { it.copy(holidayNotesJson = v) } },
      label = { Text(lStr(R.string.controls_preset_holidays)) },
      minLines = 3,
      modifier = Modifier.fillMaxWidth(),
    )
    Button(onClick = onSavePresets, modifier = Modifier.fillMaxWidth().height(48.dp)) {
      Text(lStr(R.string.action_review_diff_save_presets))
    }
  }
}

@Composable
private fun FlagSwitchRow(
  keyName: String,
  label: String,
  checked: Boolean,
  onCheckedChange: (Boolean) -> Unit,
) {
  Row(
    modifier = Modifier.fillMaxWidth(),
    horizontalArrangement = Arrangement.SpaceBetween,
    verticalAlignment = Alignment.CenterVertically,
  ) {
    Column(modifier = Modifier.weight(1f)) {
      Text(label, style = MaterialTheme.typography.bodyMedium, fontWeight = FontWeight.Medium)
      Text(keyName, fontFamily = JetBrainsMonoFontFamily, style = MaterialTheme.typography.labelSmall, color = OpsTheme.colors.inkMuted)
    }
    Switch(checked = checked, onCheckedChange = onCheckedChange)
  }
}
