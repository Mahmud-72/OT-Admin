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
import com.example.core.AdminConstants
import com.example.core.SupportedLanguage
import com.example.model.DomainPresetsConfig
import com.example.model.RemoteFlagsConfig
import com.example.model.SupportLinksConfig
import com.example.ui.components.ConfirmActionDialog
import com.example.ui.components.LanguageSelectorRow
import com.example.ui.components.LiveBadge
import com.example.ui.components.OpsCard
import com.example.ui.components.ReservedBadge
import com.example.ui.components.WarningBanner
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
  val tabs = listOf("Flags & Ads", "Links & Presets")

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
    Text("Remote Controls", style = MaterialTheme.typography.headlineMedium)
    LiveBadge("LIVE · v${AdminConstants.CURRENT_VERSION_NAME} (${AdminConstants.CURRENT_VERSION_CODE}) · syncs ~4h")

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
  var pendingHighRiskToggle by remember { mutableStateOf<String?>(null) }

  if (draft.adCrisisKillSwitch || draft.maintenanceModeEnabled) {
    WarningBanner(
      isCritical = true,
      message = buildString {
        if (draft.adCrisisKillSwitch) append("Emergency Ad Crisis Kill-Switch is ON. ")
        if (draft.maintenanceModeEnabled) append("Full Maintenance Mode is ON.")
      },
    )
  }

  // Feature Flags
  OpsCard {
    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
      Icon(Icons.Rounded.Tune, contentDescription = null, tint = MaterialTheme.colorScheme.primary, modifier = Modifier.size(20.dp))
      Text("Feature Rollout Toggles", style = MaterialTheme.typography.titleMedium)
    }
    LiveBadge("LIVE on v${AdminConstants.CURRENT_VERSION_NAME}")
    Text("app_config/remote_flags", fontFamily = JetBrainsMonoFontFamily, style = MaterialTheme.typography.labelSmall, color = OpsTheme.colors.inkMuted)
    FlagSwitchRow("feature_cloud_sync_enabled", "Cloud backup & sync", draft.featureCloudSyncEnabled) { on ->
      onUpdate { it.copy(featureCloudSyncEnabled = on) }
    }
    FlagSwitchRow("feature_pdf_export_enabled", "PDF salary/OT export", draft.featurePdfExportEnabled) { on ->
      onUpdate { it.copy(featurePdfExportEnabled = on) }
    }
    FlagSwitchRow("feature_piece_rate_enabled", "Piece-rate calculator", draft.featurePieceRateEnabled) { on ->
      onUpdate { it.copy(featurePieceRateEnabled = on) }
    }
  }

  // Monetization, Granular Ad Caps & Crisis Kill-Switch
  OpsCard {
    Text("Ads, Frequency Caps & Kill-Switch", style = MaterialTheme.typography.titleMedium)
    LiveBadge("LIVE · ads, banner, interstitial, kill-switch, grace")
    FlagSwitchRow("ads_enabled", "Master ads switch", draft.adsEnabled) { on ->
      onUpdate { it.copy(adsEnabled = on) }
    }
    FlagSwitchRow("ad_crisis_kill_switch", "Emergency Ad Kill-Switch (instant mute)", draft.adCrisisKillSwitch) { on ->
      if (on && !draft.adCrisisKillSwitch) {
        pendingHighRiskToggle = "kill_switch"
      } else {
        onUpdate { it.copy(adCrisisKillSwitch = on) }
      }
    }
    FlagSwitchRow("banner_ads_enabled", "Banner ads", draft.bannerAdsEnabled) { on ->
      onUpdate { it.copy(bannerAdsEnabled = on) }
    }
    FlagSwitchRow("interstitial_enabled", "Interstitial ads", draft.interstitialEnabled) { on ->
      onUpdate { it.copy(interstitialEnabled = on) }
    }
    ReservedBadge("Reserved · native / app_open / rewarded")
    FlagSwitchRow("native_ads_enabled", "Native ads (Reserved)", draft.nativeAdsEnabled) { on ->
      onUpdate { it.copy(nativeAdsEnabled = on) }
    }
    FlagSwitchRow("app_open_ads_enabled", "App Open ads (Reserved)", draft.appOpenAdsEnabled) { on ->
      onUpdate { it.copy(appOpenAdsEnabled = on) }
    }
    FlagSwitchRow("rewarded_ads_enabled", "Rewarded ads (Reserved)", draft.rewardedAdsEnabled) { on ->
      onUpdate { it.copy(rewardedAdsEnabled = on) }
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
    Text("Maintenance Window & 5-Language Banner", style = MaterialTheme.typography.titleMedium)
    LiveBadge("LIVE on v${AdminConstants.CURRENT_VERSION_NAME}")
    FlagSwitchRow("maintenance_mode_enabled", "Full Maintenance Lockout", draft.maintenanceModeEnabled) { on ->
      if (on && !draft.maintenanceModeEnabled) {
        pendingHighRiskToggle = "maintenance"
      } else {
        onUpdate { it.copy(maintenanceModeEnabled = on) }
      }
    }
    FlagSwitchRow("maintenance_banner_enabled", "Soft Maintenance Banner", draft.maintenanceBannerEnabled) { on ->
      onUpdate { it.copy(maintenanceBannerEnabled = on) }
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
            draft.maintenanceBannerTexts[bannerLang.tag].orEmpty().ifBlank { "Maintenance banner preview" },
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
    Text("Review Diff & Save Remote Flags")
  }

  when (pendingHighRiskToggle) {
    "kill_switch" -> ConfirmActionDialog(
      title = "Enable Emergency Ad Kill-Switch?",
      message = "When published, this immediately mutes Banner & Interstitial ads on LIVE v${AdminConstants.CURRENT_VERSION_NAME} (after ~4h cache sync). Turn it ON in your draft?",
      confirmLabel = "Enable Kill-Switch",
      isDestructive = true,
      onConfirm = { onUpdate { it.copy(adCrisisKillSwitch = true) } },
      onDismiss = { pendingHighRiskToggle = null },
    )

    "maintenance" -> ConfirmActionDialog(
      title = "Enable Full Maintenance Mode?",
      message = "When published, this locks LIVE v${AdminConstants.CURRENT_VERSION_NAME} users out during maintenance. Turn it ON in your draft?",
      confirmLabel = "Enable Maintenance",
      isDestructive = true,
      onConfirm = { onUpdate { it.copy(maintenanceModeEnabled = true) } },
      onDismiss = { pendingHighRiskToggle = null },
    )

    null -> Unit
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
      Text("Support, Community & Legal Links", style = MaterialTheme.typography.titleMedium)
    }
    LiveBadge("LIVE · support_links (syncs ~4h)")
    Text("app_config/support_links (https:// & email validated)", fontFamily = JetBrainsMonoFontFamily, style = MaterialTheme.typography.labelSmall, color = OpsTheme.colors.inkMuted)
    OutlinedTextField(value = links.whatsappUrl, onValueChange = { v -> onUpdateLinks { it.copy(whatsappUrl = v) } }, label = { Text("WhatsApp Support URL") }, singleLine = true, modifier = Modifier.fillMaxWidth())
    OutlinedTextField(value = links.telegramUrl, onValueChange = { v -> onUpdateLinks { it.copy(telegramUrl = v) } }, label = { Text("Telegram URL") }, singleLine = true, modifier = Modifier.fillMaxWidth())
    OutlinedTextField(value = links.facebookUrl, onValueChange = { v -> onUpdateLinks { it.copy(facebookUrl = v) } }, label = { Text("Facebook Page URL") }, singleLine = true, modifier = Modifier.fillMaxWidth())
    OutlinedTextField(value = links.youtubeUrl, onValueChange = { v -> onUpdateLinks { it.copy(youtubeUrl = v) } }, label = { Text("YouTube Tutorial URL") }, singleLine = true, modifier = Modifier.fillMaxWidth())
    OutlinedTextField(value = links.privacyPolicyUrl, onValueChange = { v -> onUpdateLinks { it.copy(privacyPolicyUrl = v) } }, label = { Text("Privacy Policy URL") }, singleLine = true, modifier = Modifier.fillMaxWidth())
    OutlinedTextField(value = links.termsUrl, onValueChange = { v -> onUpdateLinks { it.copy(termsUrl = v) } }, label = { Text("Terms URL") }, singleLine = true, modifier = Modifier.fillMaxWidth())
    OutlinedTextField(value = links.faqUrl, onValueChange = { v -> onUpdateLinks { it.copy(faqUrl = v) } }, label = { Text("FAQ / Known Issues URL") }, singleLine = true, modifier = Modifier.fillMaxWidth())
    OutlinedTextField(value = links.supportEmail, onValueChange = { v -> onUpdateLinks { it.copy(supportEmail = v) } }, label = { Text("Official Support Email") }, singleLine = true, modifier = Modifier.fillMaxWidth())
    Button(onClick = onSaveLinks, modifier = Modifier.fillMaxWidth().height(48.dp)) {
      Text("Review Diff & Save Links")
    }
  }

  OpsCard {
    Text("Non-PII Domain Presets", style = MaterialTheme.typography.titleMedium)
    ReservedBadge("Reserved · Future Main App Hook")
    Text("app_config/domain_presets", fontFamily = JetBrainsMonoFontFamily, style = MaterialTheme.typography.labelSmall, color = OpsTheme.colors.inkMuted)
    OutlinedTextField(
      value = presets.overtimeMultipliersCsv,
      onValueChange = { v -> onUpdatePresets { it.copy(overtimeMultipliersCsv = v) } },
      label = { Text("Overtime Multiplier Presets (CSV)") },
      singleLine = true,
      modifier = Modifier.fillMaxWidth(),
    )
    OutlinedTextField(
      value = presets.currencyDefaultsCsv,
      onValueChange = { v -> onUpdatePresets { it.copy(currencyDefaultsCsv = v) } },
      label = { Text("Default Currencies (CSV)") },
      singleLine = true,
      modifier = Modifier.fillMaxWidth(),
    )
    OutlinedTextField(
      value = presets.defaultBackupReminderDays.toString(),
      onValueChange = { v -> onUpdatePresets { it.copy(defaultBackupReminderDays = v.filter(Char::isDigit).toIntOrNull() ?: 7) } },
      label = { Text("Backup Reminder Interval (1–90 days)") },
      keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
      singleLine = true,
      modifier = Modifier.fillMaxWidth(),
    )
    OutlinedTextField(
      value = presets.holidayNotesJson,
      onValueChange = { v -> onUpdatePresets { it.copy(holidayNotesJson = v) } },
      label = { Text("Country Holiday Metadata (JSON)") },
      minLines = 3,
      modifier = Modifier.fillMaxWidth(),
    )
    Button(onClick = onSavePresets, modifier = Modifier.fillMaxWidth().height(48.dp)) {
      Text("Review Diff & Save Presets")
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
