package com.example.ui.screens

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.ArrowDownward
import androidx.compose.material.icons.rounded.ArrowUpward
import androidx.compose.material.icons.rounded.Build
import androidx.compose.material.icons.rounded.Campaign
import androidx.compose.material.icons.rounded.Code
import androidx.compose.material.icons.rounded.Delete
import androidx.compose.material.icons.rounded.Edit
import androidx.compose.material.icons.rounded.History
import androidx.compose.material.icons.rounded.Info
import androidx.compose.material.icons.rounded.Link
import androidx.compose.material.icons.rounded.NewLabel
import androidx.compose.material.icons.rounded.Restore
import androidx.compose.material.icons.rounded.Save
import androidx.compose.material.icons.rounded.SystemUpdate
import androidx.compose.material.icons.rounded.Upload
import androidx.compose.material.icons.rounded.Visibility
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.SegmentedButton
import androidx.compose.material3.SegmentedButtonDefaults
import androidx.compose.material3.SingleChoiceSegmentedButtonRow
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.dp
import com.example.R
import com.example.core.AdminConstants
import com.example.core.AppLocaleHelper
import com.example.core.CsvAndBackupHelper
import com.example.core.DisplaySanitizer
import com.example.core.PreFlightValidator
import com.example.core.SupportedLanguage
import com.example.core.WorldTimeHelper
import com.example.model.ConfigHistoryEntry
import com.example.model.InAppNoticeItem
import com.example.model.NoticeDisplayMode
import com.example.model.RoleCapabilities
import com.example.model.VersionControlConfig
import com.example.ui.components.ConfirmActionDialog
import com.example.ui.components.EmptyStatePanel
import com.example.ui.components.InlineEditDiscardSwitchDialog
import com.example.ui.components.InlineEditableRow
import com.example.ui.components.JsonModalDialog
import com.example.ui.components.LabeledStatusSwitchRow
import com.example.ui.components.LanguageSelectorRow
import com.example.ui.components.LiveBadge
import com.example.ui.components.LocalPreferredTimezoneId
import com.example.ui.components.NoticePreviewDialog
import com.example.ui.components.OpsCard
import com.example.ui.components.ReadOnlyBadge
import com.example.ui.components.ReservedBadge
import com.example.ui.components.SettingsSectionHeader
import com.example.ui.components.StatusPill
import com.example.ui.components.SuperAdminLockBadge
import com.example.ui.components.SwitchConfirmDialog
import com.example.ui.components.SwitchConfirmRequest
import com.example.ui.components.SwitchRiskLevel
import com.example.ui.components.UtcTimeWindowPickerCard
import com.example.ui.components.WarningBanner
import com.example.ui.components.copyToClipboard
import com.example.ui.components.lStr
import com.example.ui.components.rememberInlineEditCoordinator
import com.example.ui.components.sharePlainText
import com.example.ui.theme.JetBrainsMonoFontFamily
import com.example.ui.theme.OpsTheme
import com.example.ui.viewmodel.AdminUiState

private enum class ReleaseSubTab(@androidx.annotation.StringRes val labelRes: Int) {
  GATE(R.string.releases_tab_gate),
  HISTORY(R.string.releases_tab_rollback),
  NOTICES(R.string.releases_tab_notices),
}

@Composable
fun ReleasesScreen(
  state: AdminUiState,
  onUpdateDraft: ((VersionControlConfig) -> VersionControlConfig) -> Unit,
  onResetDraft: () -> Unit,
  onRequestSave: () -> Unit,
  onImportJson: (String) -> Unit,
  onLoadHistory: (Boolean) -> Unit,
  onRestoreHistory: (ConfigHistoryEntry) -> Unit,
  onLoadNotices: () -> Unit,
  onSaveNotices: (List<InAppNoticeItem>) -> Unit,
  onRepairLegacyNotices: () -> Unit,
  onNotify: (String) -> Unit,
) {
  val caps = state.roleCapabilities
  val visibleTabs = remember(caps.canViewVersionGate, caps.canViewConfigHistory, caps.canViewNotices) {
    buildList {
      if (caps.canViewVersionGate) add(ReleaseSubTab.GATE)
      if (caps.canViewConfigHistory) add(ReleaseSubTab.HISTORY)
      if (caps.canViewNotices) add(ReleaseSubTab.NOTICES)
    }
  }
  var activeTab by remember(visibleTabs) { mutableStateOf(visibleTabs.firstOrNull() ?: ReleaseSubTab.NOTICES) }

  LaunchedEffect(activeTab) {
    if (activeTab == ReleaseSubTab.HISTORY && state.configHistory.isEmpty()) onLoadHistory(true)
    if (activeTab == ReleaseSubTab.NOTICES && state.inAppNotices.isEmpty()) onLoadNotices()
  }

  Column(
    modifier = Modifier
      .fillMaxWidth()
      .verticalScroll(rememberScrollState())
      .padding(16.dp),
    verticalArrangement = Arrangement.spacedBy(14.dp),
  ) {
    Text(
      if (visibleTabs.size == 1 && visibleTabs.first() == ReleaseSubTab.NOTICES) {
        lStr(R.string.releases_tab_notices)
      } else {
        lStr(R.string.releases_title)
      },
      style = MaterialTheme.typography.headlineMedium,
    )

    if (visibleTabs.size > 1) {
      SingleChoiceSegmentedButtonRow(modifier = Modifier.fillMaxWidth()) {
        visibleTabs.forEachIndexed { idx, tab ->
          val selected = activeTab == tab
          SegmentedButton(
            selected = selected,
            onClick = { activeTab = tab },
            shape = SegmentedButtonDefaults.itemShape(idx, visibleTabs.size),
            colors = SegmentedButtonDefaults.colors(
              activeContainerColor = MaterialTheme.colorScheme.primary,
              activeContentColor = MaterialTheme.colorScheme.onPrimary,
            ),
          ) { Text(lStr(tab.labelRes), fontWeight = if (selected) FontWeight.Bold else FontWeight.Medium) }
        }
      }
    }

    when (activeTab) {
      ReleaseSubTab.GATE -> VersionGateEditor(state, caps, onUpdateDraft, onResetDraft, onRequestSave, onImportJson, onNotify)
      ReleaseSubTab.HISTORY -> ConfigHistoryPane(state, caps, onLoadHistory) { entry ->
        onRestoreHistory(entry)
        if (ReleaseSubTab.GATE in visibleTabs) activeTab = ReleaseSubTab.GATE
      }
      ReleaseSubTab.NOTICES -> InAppNoticesPane(
        notices = state.inAppNotices,
        legacyNoticesWarning = state.legacyNoticesWarning,
        caps = caps,
        syncNoticesRev = state.syncManifest.inAppNoticesRev,
        isSaving = state.isSaving,
        onSaveNotices = onSaveNotices,
        onRepairLegacyNotices = onRepairLegacyNotices,
        onNotify = onNotify,
      )
    }
    Spacer(Modifier.height(12.dp))
  }
}

@Composable
private fun VersionGateEditor(
  state: AdminUiState,
  caps: RoleCapabilities,
  onUpdateDraft: ((VersionControlConfig) -> VersionControlConfig) -> Unit,
  onResetDraft: () -> Unit,
  onRequestSave: () -> Unit,
  onImportJson: (String) -> Unit,
  onNotify: (String) -> Unit,
) {
  val context = LocalContext.current
  val baseline = state.versionBaseline
  val draft = state.versionDraft
  val editCoordinator = rememberInlineEditCoordinator(resetKey = baseline)
  var selectedLang by remember { mutableStateOf(SupportedLanguage.EN) }
  var showExport by remember { mutableStateOf(false) }
  var showImport by remember { mutableStateOf(false) }
  var importText by remember { mutableStateOf("") }
  var showConfirmRevert by remember { mutableStateOf(false) }
  var showConfirmImport by remember { mutableStateOf(false) }
  var pendingForceSwitch by remember { mutableStateOf<SwitchConfirmRequest?>(null) }

  val anyModified = baseline != draft
  val filledLangCount = SupportedLanguage.entries.count { lang ->
    !draft.titles[lang.tag].isNullOrBlank() || !draft.descriptions[lang.tag].isNullOrBlank()
  }

  LiveBadge()

  val copiedVcJsonMsg = lStr(R.string.msg_copied, "Version Control JSON")
  val forceOnImpact = lStr(R.string.switch_impact_force_update_on)
  val defaultDraftImpact = lStr(R.string.switch_impact_default_draft)

  Surface(
    shape = MaterialTheme.shapes.small,
    color = OpsTheme.colors.infoContainer,
    modifier = Modifier.fillMaxWidth(),
  ) {
    Row(modifier = Modifier.padding(10.dp), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
      Icon(Icons.Rounded.Info, contentDescription = null, tint = OpsTheme.colors.info, modifier = Modifier.size(18.dp))
      Text(
        lStr(R.string.releases_sync_note, AdminConstants.CURRENT_VERSION_NAME, AdminConstants.CURRENT_VERSION_CODE),
        style = MaterialTheme.typography.bodySmall,
        color = OpsTheme.colors.info,
      )
    }
  }

  AnimatedVisibility(visible = draft.forceUpdate || draft.minVersionCode > AdminConstants.CURRENT_VERSION_CODE) {
    val forceCaution = lStr(R.string.releases_force_caution)
    val minWarning = lStr(R.string.releases_min_warning, draft.minVersionCode, AdminConstants.CURRENT_VERSION_CODE)
    WarningBanner(
      isCritical = true,
      message = buildString {
        if (draft.forceUpdate) append(forceCaution)
        if (draft.minVersionCode > AdminConstants.CURRENT_VERSION_CODE) {
          append(minWarning)
        }
      },
    )
  }

  // 1. Version Codes & Force Switch Card (Always Visible, Per-Field Read-Only / Edit)
  OpsCard {
    SettingsSectionHeader(
      title = lStr(R.string.releases_section_version_numbers),
      subtitle = lStr(
        R.string.summary_vc_gate,
        draft.minVersionCode,
        draft.latestVersionCode,
        lStr(if (draft.forceUpdate) R.string.badge_force else R.string.badge_optional),
      ),
      icon = Icons.Rounded.SystemUpdate,
      statusBadge = {
        StatusPill(
          text = lStr(if (draft.forceUpdate) R.string.badge_force else R.string.status_saved),
          containerColor = if (draft.forceUpdate) OpsTheme.colors.criticalContainer else OpsTheme.colors.healthyContainer,
          contentColor = if (draft.forceUpdate) OpsTheme.colors.critical else OpsTheme.colors.healthy,
        )
      },
    )
    HorizontalDivider(color = OpsTheme.colors.border)

    InlineEditableRow(
      fieldKey = "vc_min_version",
      label = "Minimum Version Code",
      technicalKey = "min_version_code",
      rawValue = draft.minVersionCode.toString(),
      displayValue = lStr(R.string.label_version_value, draft.minVersionCode),
      coordinator = editCoordinator,
      isModified = baseline.minVersionCode != draft.minVersionCode,
      canEdit = caps.canEditVersionGate,
      isMonospace = true,
      numericOnly = true,
      onValidate = { raw ->
        val n = raw.toIntOrNull()
        when {
          n == null || n !in 1..10_000 -> "Must be between 1 and 10000."
          else -> null
        }
      },
      onSaveDraft = { raw ->
        raw.toIntOrNull()?.let { v -> onUpdateDraft { it.copy(minVersionCode = v) } }
      },
      testTagPrefix = "min_version",
    )

    InlineEditableRow(
      fieldKey = "vc_latest_version",
      label = "Latest Version Code",
      technicalKey = "latest_version_code",
      rawValue = draft.latestVersionCode.toString(),
      displayValue = lStr(R.string.label_version_value, draft.latestVersionCode),
      coordinator = editCoordinator,
      isModified = baseline.latestVersionCode != draft.latestVersionCode,
      canEdit = caps.canEditVersionGate,
      isMonospace = true,
      numericOnly = true,
      onValidate = { raw ->
        val n = raw.toIntOrNull()
        when {
          n == null || n < 1 -> "Must be >= 1."
          n < draft.minVersionCode -> "Must be >= min_version_code (${draft.minVersionCode})."
          else -> null
        }
      },
      onSaveDraft = { raw ->
        raw.toIntOrNull()?.let { v -> onUpdateDraft { it.copy(latestVersionCode = v) } }
      },
      testTagPrefix = "latest_version",
    )

    ReservedBadge(lStr(R.string.releases_reserved_badge))

    InlineEditableRow(
      fieldKey = "vc_recommended_version",
      label = "Recommended Version (Reserved)",
      technicalKey = "recommended_version_code",
      rawValue = draft.recommendedVersionCode.toString(),
      displayValue = lStr(R.string.label_version_value, draft.recommendedVersionCode),
      coordinator = editCoordinator,
      isModified = baseline.recommendedVersionCode != draft.recommendedVersionCode,
      canEdit = caps.canEditVersionGate,
      isMonospace = true,
      numericOnly = true,
      onValidate = { raw ->
        val n = raw.toIntOrNull()
        if (n == null || n < 0) "Must be >= 0." else null
      },
      onSaveDraft = { raw ->
        raw.toIntOrNull()?.let { v -> onUpdateDraft { it.copy(recommendedVersionCode = v) } }
      },
      testTagPrefix = "recommended_version",
    )

    InlineEditableRow(
      fieldKey = "vc_review_sessions",
      label = "Review Prompt Min Sessions (Reserved)",
      technicalKey = "review_prompt_min_sessions",
      rawValue = draft.reviewPromptMinSessions.toString(),
      displayValue = lStr(R.string.label_sessions_value, draft.reviewPromptMinSessions),
      coordinator = editCoordinator,
      isModified = baseline.reviewPromptMinSessions != draft.reviewPromptMinSessions,
      canEdit = caps.canEditVersionGate,
      isMonospace = true,
      numericOnly = true,
      onValidate = { raw ->
        val n = raw.toIntOrNull()
        if (n == null || n !in 1..500) "Must be 1–500." else null
      },
      onSaveDraft = { raw ->
        raw.toIntOrNull()?.let { v -> onUpdateDraft { it.copy(reviewPromptMinSessions = v) } }
      },
      testTagPrefix = "review_sessions",
    )

    LabeledStatusSwitchRow(
      label = "force_update",
      checked = draft.forceUpdate,
      onCheckedChange = { checked ->
        pendingForceSwitch = SwitchConfirmRequest(
          keyName = "force_update",
          title = "force_update",
          newValue = checked,
          impactMessage = if (checked) forceOnImpact else defaultDraftImpact,
          riskLevel = if (checked) SwitchRiskLevel.HIGH_RISK else SwitchRiskLevel.STANDARD,
          onConfirm = { onUpdateDraft { it.copy(forceUpdate = checked) } },
        )
      },
      effectWhenEnabled = lStr(R.string.effect_force_update_on),
      effectWhenDisabled = lStr(R.string.effect_force_update_off),
      enabled = caps.canToggleForceUpdate,
      isDangerWhenEnabled = true,
      showSuperAdminLock = !caps.canToggleForceUpdate,
      testTag = "force_update_switch",
    )

    if (!caps.canEditVersionGate) ReadOnlyBadge()
  }

  // 2. Store & Update URLs Card (Always Visible, Per-Field Read-Only / Edit)
  OpsCard {
    SettingsSectionHeader(
      title = lStr(R.string.releases_section_store_urls),
      icon = Icons.Rounded.Link,
    )
    HorizontalDivider(color = OpsTheme.colors.border)

    InlineEditableRow(
      fieldKey = "vc_update_url",
      label = "Update URL",
      technicalKey = "update_url (https:// or market://)",
      rawValue = draft.updateUrl,
      coordinator = editCoordinator,
      isModified = baseline.updateUrl != draft.updateUrl,
      canEdit = caps.canEditVersionGate,
      isMonospace = true,
      maxLinesReadOnly = 2,
      placeholder = "https://play.google.com/store/apps/details?id=...",
      onValidate = { raw -> PreFlightValidator.validateStoreOrHttpsUrl(raw, allowEmpty = true) },
      onSaveDraft = { v -> onUpdateDraft { it.copy(updateUrl = v.trim()) } },
      testTagPrefix = "update_url",
    )

    InlineEditableRow(
      fieldKey = "vc_play_store_url",
      label = "Play Store URL",
      technicalKey = "play_store_url (https:// or market://)",
      rawValue = draft.playStoreUrl,
      coordinator = editCoordinator,
      isModified = baseline.playStoreUrl != draft.playStoreUrl,
      canEdit = caps.canEditVersionGate,
      isMonospace = true,
      maxLinesReadOnly = 2,
      placeholder = "market://details?id=...",
      onValidate = { raw -> PreFlightValidator.validateStoreOrHttpsUrl(raw, allowEmpty = true) },
      onSaveDraft = { v -> onUpdateDraft { it.copy(playStoreUrl = v.trim()) } },
      showDividerBelow = false,
      testTagPrefix = "play_store_url",
    )
  }

  // 3. 5-Language Localized Copy Card (Always Visible, Per-Field Read-Only / Edit)
  OpsCard {
    SettingsSectionHeader(
      title = lStr(R.string.releases_copy_editor_title),
      subtitle = lStr(R.string.summary_langs_filled, filledLangCount),
      icon = Icons.Rounded.Edit,
      statusBadge = {
        StatusPill(
          text = lStr(if (filledLangCount > 0) R.string.status_set else R.string.status_empty),
          containerColor = if (filledLangCount > 0) OpsTheme.colors.healthyContainer else OpsTheme.colors.well,
          contentColor = if (filledLangCount > 0) OpsTheme.colors.healthy else OpsTheme.colors.inkMuted,
        )
      },
    )
    HorizontalDivider(color = OpsTheme.colors.border)

    LanguageSelectorRow(
      selected = selectedLang,
      onSelect = { selectedLang = it },
    )

    val tag = selectedLang.tag
    InlineEditableRow(
      fieldKey = "vc_title_$tag",
      label = lStr(R.string.label_update_title_lang, selectedLang.nativeLabel),
      technicalKey = "update_title_$tag",
      rawValue = draft.titles[tag].orEmpty(),
      coordinator = editCoordinator,
      isModified = baseline.titles[tag].orEmpty() != draft.titles[tag].orEmpty(),
      canEdit = caps.canEditVersionGate,
      isRtl = selectedLang.isRtl,
      onSaveDraft = { v -> onUpdateDraft { it.copy(titles = it.titles + (tag to v.trim())) } },
      testTagPrefix = "vc_title_$tag",
    )

    InlineEditableRow(
      fieldKey = "vc_desc_$tag",
      label = lStr(R.string.label_update_desc_lang, selectedLang.nativeLabel),
      technicalKey = "update_desc_$tag",
      rawValue = draft.descriptions[tag].orEmpty(),
      coordinator = editCoordinator,
      isModified = baseline.descriptions[tag].orEmpty() != draft.descriptions[tag].orEmpty(),
      canEdit = caps.canEditVersionGate,
      isRtl = selectedLang.isRtl,
      minLines = 2,
      onSaveDraft = { v -> onUpdateDraft { it.copy(descriptions = it.descriptions + (tag to v.trim())) } },
      testTagPrefix = "vc_desc_$tag",
    )

    InlineEditableRow(
      fieldKey = "vc_update_btn_$tag",
      label = lStr(R.string.label_update_btn_lang, selectedLang.nativeLabel),
      technicalKey = "update_btn_text_$tag",
      rawValue = draft.updateButtonTexts[tag].orEmpty(),
      coordinator = editCoordinator,
      isModified = baseline.updateButtonTexts[tag].orEmpty() != draft.updateButtonTexts[tag].orEmpty(),
      canEdit = caps.canEditVersionGate,
      isRtl = selectedLang.isRtl,
      onSaveDraft = { v -> onUpdateDraft { it.copy(updateButtonTexts = it.updateButtonTexts + (tag to v.trim())) } },
      testTagPrefix = "vc_update_btn_$tag",
    )

    InlineEditableRow(
      fieldKey = "vc_dismiss_btn_$tag",
      label = lStr(R.string.label_dismiss_btn_lang, selectedLang.nativeLabel),
      technicalKey = "dismiss_btn_text_$tag",
      rawValue = draft.dismissButtonTexts[tag].orEmpty(),
      coordinator = editCoordinator,
      isModified = baseline.dismissButtonTexts[tag].orEmpty() != draft.dismissButtonTexts[tag].orEmpty(),
      canEdit = caps.canEditVersionGate,
      isRtl = selectedLang.isRtl,
      showDividerBelow = false,
      onSaveDraft = { v -> onUpdateDraft { it.copy(dismissButtonTexts = it.dismissButtonTexts + (tag to v.trim())) } },
      testTagPrefix = "vc_dismiss_btn_$tag",
    )
  }

  // Live Android Dialog Preview (Force / Optional + true RTL for Arabic)
  OpsCard(borderColor = if (draft.forceUpdate) OpsTheme.colors.critical.copy(alpha = 0.5f) else OpsTheme.colors.healthy.copy(alpha = 0.45f)) {
    Row(
      modifier = Modifier.fillMaxWidth(),
      horizontalArrangement = Arrangement.SpaceBetween,
      verticalAlignment = Alignment.CenterVertically,
    ) {
      Text(lStr(R.string.releases_preview_title, selectedLang.nativeLabel), style = MaterialTheme.typography.titleMedium)
      StatusPill(
        text = lStr(if (draft.forceUpdate) R.string.badge_force else R.string.badge_optional),
        containerColor = if (draft.forceUpdate) OpsTheme.colors.criticalContainer else OpsTheme.colors.healthyContainer,
        contentColor = if (draft.forceUpdate) OpsTheme.colors.critical else OpsTheme.colors.healthy,
      )
    }

    val dir = if (selectedLang.isRtl) LayoutDirection.Rtl else LayoutDirection.Ltr
    CompositionLocalProvider(LocalLayoutDirection provides dir) {
      Surface(
        shape = MaterialTheme.shapes.extraLarge,
        color = OpsTheme.colors.well,
        border = BorderStroke(1.dp, OpsTheme.colors.borderStrong),
        modifier = Modifier.fillMaxWidth(),
      ) {
        Column(modifier = Modifier.padding(18.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
          Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            Icon(Icons.Rounded.SystemUpdate, contentDescription = null, tint = MaterialTheme.colorScheme.primary)
            Text(
              text = draft.titles[selectedLang.tag].orEmpty().ifBlank { lStr(R.string.releases_preview_default_title) },
              style = MaterialTheme.typography.titleLarge,
            )
          }
          Text(
            text = draft.descriptions[selectedLang.tag].orEmpty().ifBlank { lStr(R.string.releases_preview_default_desc) },
            style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
          )
          Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.End) {
            if (!draft.forceUpdate) {
              TextButton(onClick = {}) {
                Text(draft.dismissButtonTexts[selectedLang.tag].orEmpty().ifBlank { lStr(R.string.releases_preview_default_later) })
              }
            }
            Spacer(Modifier.width(8.dp))
            Button(
              onClick = {},
              colors = if (draft.forceUpdate) ButtonDefaults.buttonColors(containerColor = OpsTheme.colors.critical) else ButtonDefaults.buttonColors(),
            ) {
              Text(draft.updateButtonTexts[selectedLang.tag].orEmpty().ifBlank { lStr(R.string.releases_preview_default_update) })
            }
          }
        }
      }
    }
  }

  // Action Strip: Export / Import JSON / Revert / Save with Diff Confirm
  Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
    OutlinedButton(onClick = { showExport = true }, modifier = Modifier.weight(1f).height(48.dp)) {
      Icon(Icons.Rounded.Code, contentDescription = null, modifier = Modifier.size(16.dp))
      Spacer(Modifier.width(6.dp))
      Text(lStr(R.string.releases_export_json))
    }
    if (caps.canEditVersionGate) {
      OutlinedButton(onClick = { showImport = true }, modifier = Modifier.weight(1f).height(48.dp)) {
        Icon(Icons.Rounded.Upload, contentDescription = null, modifier = Modifier.size(16.dp))
        Spacer(Modifier.width(6.dp))
        Text(lStr(R.string.releases_import_json))
      }
    }
  }
  if (caps.canEditVersionGate && anyModified) {
    Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
      OutlinedButton(onClick = { showConfirmRevert = true }, modifier = Modifier.weight(1f).height(48.dp)) {
        Text(lStr(R.string.action_revert_draft))
      }
      Button(
        onClick = onRequestSave,
        modifier = Modifier.weight(1.4f).height(48.dp).testTag("save_version_control_button"),
      ) {
        Icon(Icons.Rounded.Save, contentDescription = null, modifier = Modifier.size(18.dp))
        Spacer(Modifier.width(6.dp))
        Text(lStr(R.string.action_review_diff_publish))
      }
    }
  }

  InlineEditDiscardSwitchDialog(editCoordinator)

  if (showExport) {
    val jsonStr = remember(draft) { draft.toJson().toString(2) }
    JsonModalDialog(
      title = lStr(R.string.releases_export_modal_title),
      jsonContent = jsonStr,
      onCopy = {
        copyToClipboard(context, "Version Control JSON", jsonStr)
        onNotify(copiedVcJsonMsg)
      },
      onShare = { sharePlainText(context, "version_control.json", jsonStr) },
      onDismiss = { showExport = false },
    )
  }

  pendingForceSwitch?.let { req ->
    SwitchConfirmDialog(
      request = req,
      onDismiss = { pendingForceSwitch = null },
    )
  }

  if (showImport) {
    AlertDialog(
      onDismissRequest = { showImport = false },
      title = { Text(lStr(R.string.releases_import_modal_title)) },
      text = {
        OutlinedTextField(
          value = importText,
          onValueChange = { importText = it },
          label = { Text(lStr(R.string.releases_import_label)) },
          minLines = 5,
          maxLines = 10,
          modifier = Modifier.fillMaxWidth(),
        )
      },
      confirmButton = {
        Button(
          onClick = { showConfirmImport = true },
          enabled = importText.isNotBlank(),
        ) { Text(lStr(R.string.releases_load_draft)) }
      },
      dismissButton = { TextButton(onClick = { showImport = false }) { Text(lStr(R.string.action_cancel)) } },
    )
  }

  if (showConfirmRevert) {
    ConfirmActionDialog(
      title = lStr(R.string.releases_revert_title),
      message = lStr(R.string.releases_revert_msg),
      confirmLabel = lStr(R.string.action_revert_draft),
      isDestructive = true,
      onConfirm = onResetDraft,
      onDismiss = { showConfirmRevert = false },
    )
  }

  if (showConfirmImport) {
    ConfirmActionDialog(
      title = lStr(R.string.releases_import_confirm_title),
      message = lStr(R.string.releases_import_confirm_msg),
      confirmLabel = lStr(R.string.releases_replace_draft),
      onConfirm = {
        onImportJson(importText)
        importText = ""
        showImport = false
      },
      onDismiss = { showConfirmImport = false },
    )
  }
}

@Composable
private fun ConfigHistoryPane(
  state: AdminUiState,
  caps: RoleCapabilities,
  onLoadHistory: (Boolean) -> Unit,
  onRestore: (ConfigHistoryEntry) -> Unit,
) {
  var pendingRestore by remember { mutableStateOf<ConfigHistoryEntry?>(null) }

  Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
    Text(lStr(R.string.releases_history_title), style = MaterialTheme.typography.titleMedium)
    OutlinedButton(onClick = { onLoadHistory(true) }, modifier = Modifier.height(48.dp)) { Text(lStr(R.string.action_refresh)) }
  }
  if (state.configHistory.isEmpty()) {
    EmptyStatePanel(
      icon = Icons.Rounded.History,
      title = lStr(R.string.releases_history_empty_title),
      subtitle = lStr(R.string.releases_history_empty_sub),
      actionLabel = lStr(R.string.action_load_history),
      onAction = { onLoadHistory(true) },
    )
  } else {
    state.configHistory.forEach { entry ->
      OpsCard {
        Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
          Text(lStr(DisplaySanitizer.friendlySectionRes(entry.targetPath)), style = MaterialTheme.typography.labelSmall, fontWeight = FontWeight.SemiBold, color = MaterialTheme.colorScheme.primary)
          Text(CsvAndBackupHelper.formatTimestampShort(entry.createdAtEpochMs, LocalPreferredTimezoneId.current), style = MaterialTheme.typography.labelSmall, color = OpsTheme.colors.inkMuted)
        }
        Text(entry.summary, style = MaterialTheme.typography.bodyMedium, fontWeight = FontWeight.Medium)
        Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
          Text(lStr(R.string.role_admin_label), style = MaterialTheme.typography.labelSmall, color = OpsTheme.colors.inkMuted)
          if (caps.canRestoreHistoryDraft) {
            OutlinedButton(onClick = { pendingRestore = entry }, modifier = Modifier.height(48.dp)) {
              Icon(Icons.Rounded.Restore, contentDescription = null, modifier = Modifier.size(16.dp))
              Spacer(Modifier.width(6.dp))
              Text(lStr(R.string.releases_restore_draft))
            }
          }
        }
      }
    }
    if (state.configHistoryHasMore) {
      OutlinedButton(onClick = { onLoadHistory(false) }, modifier = Modifier.fillMaxWidth().height(48.dp)) {
        Text(lStr(R.string.action_load_more))
      }
    }
  }

  pendingRestore?.let { entry ->
    ConfirmActionDialog(
      title = lStr(R.string.releases_restore_confirm_title),
      message = lStr(R.string.releases_restore_confirm_msg, lStr(DisplaySanitizer.friendlySectionRes(entry.targetPath)), CsvAndBackupHelper.formatTimestampShort(entry.createdAtEpochMs, LocalPreferredTimezoneId.current)),
      confirmLabel = lStr(R.string.releases_restore_draft),
      onConfirm = { onRestore(entry) },
      onDismiss = { pendingRestore = null },
    )
  }
}

@Composable
private fun InAppNoticesPane(
  notices: List<InAppNoticeItem>,
  legacyNoticesWarning: String?,
  caps: RoleCapabilities,
  syncNoticesRev: Long,
  isSaving: Boolean,
  onSaveNotices: (List<InAppNoticeItem>) -> Unit,
  onRepairLegacyNotices: () -> Unit,
  onNotify: (String) -> Unit,
) {
  var localItems by remember(notices) { mutableStateOf(notices) }
  var previewLang by remember { mutableStateOf(SupportedLanguage.EN) }
  var showEditorSheet by remember { mutableStateOf(false) }
  var editingTarget by remember { mutableStateOf<InAppNoticeItem?>(null) }
  var pendingDeleteNotice by remember { mutableStateOf<InAppNoticeItem?>(null) }
  var pendingNoticeSwitch by remember { mutableStateOf<SwitchConfirmRequest?>(null) }
  var cardPreviewItem by remember { mutableStateOf<InAppNoticeItem?>(null) }

  val noticesModified = localItems != notices
  val maxReachedMsg = lStr(R.string.notices_max_reached, AdminConstants.MAX_IN_APP_NOTICES)
  val windowNowText = lStr(R.string.notices_window_now)
  val windowOpenText = lStr(R.string.notices_window_open)
  val enabledSwitchLabel = lStr(R.string.switch_label_notice_enabled)
  val enabledImpact = lStr(R.string.switch_impact_notice_enabled)
  val contextRes = LocalContext.current.resources

  Row(
    modifier = Modifier.fillMaxWidth(),
    horizontalArrangement = Arrangement.SpaceBetween,
    verticalAlignment = Alignment.CenterVertically,
  ) {
    Column(verticalArrangement = Arrangement.spacedBy(4.dp), modifier = Modifier.weight(1f)) {
      LiveBadge(lStr(R.string.notices_live_badge))
      StatusPill(
        text = lStr(R.string.notices_sync_rev_badge, syncNoticesRev),
        containerColor = OpsTheme.colors.infoContainer,
        contentColor = OpsTheme.colors.info,
      )
    }
    if (caps.canPublishNotices) {
      Button(
        onClick = {
          if (localItems.size >= AdminConstants.MAX_IN_APP_NOTICES) {
            onNotify(maxReachedMsg)
          } else {
            editingTarget = null
            showEditorSheet = true
          }
        },
        modifier = Modifier.height(48.dp).testTag("new_notice_button"),
      ) {
        Icon(Icons.Rounded.Add, contentDescription = null, modifier = Modifier.size(18.dp))
        Spacer(Modifier.width(4.dp))
        Text(lStr(R.string.btn_new_notice), fontWeight = FontWeight.Bold, maxLines = 1)
      }
    }
  }

  if (!legacyNoticesWarning.isNullOrBlank()) {
    WarningBanner(isCritical = true, message = legacyNoticesWarning)
    if (caps.canPublishNotices) {
      Button(
        onClick = onRepairLegacyNotices,
        enabled = !isSaving,
        colors = ButtonDefaults.buttonColors(containerColor = OpsTheme.colors.critical),
        modifier = Modifier.fillMaxWidth().height(48.dp).testTag("repair_legacy_notices_button"),
      ) {
        Icon(Icons.Rounded.Build, contentDescription = null, modifier = Modifier.size(18.dp))
        Spacer(Modifier.width(6.dp))
        Text(lStr(R.string.notices_legacy_repair_btn), fontWeight = FontWeight.Bold)
      }
    }
  }

  LanguageSelectorRow(selected = previewLang, onSelect = { previewLang = it })

  if (localItems.isEmpty()) {
    EmptyStatePanel(
      icon = Icons.Rounded.Campaign,
      title = lStr(R.string.notices_empty_title),
      subtitle = lStr(R.string.notices_empty_sub),
      actionLabel = if (caps.canPublishNotices) lStr(R.string.btn_new_notice) else null,
      onAction = if (caps.canPublishNotices) {
        {
          editingTarget = null
          showEditorSheet = true
        }
      } else null,
    )
  }

  localItems.forEachIndexed { idx, item ->
    val dir = if (previewLang.isRtl) LayoutDirection.Rtl else LayoutDirection.Ltr
    CompositionLocalProvider(LocalLayoutDirection provides dir) {
      OpsCard {
        Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
          Row(horizontalArrangement = Arrangement.spacedBy(6.dp), verticalAlignment = Alignment.CenterVertically) {
            StatusPill(
              text = item.severity.uppercase(),
              containerColor = when (item.severity) {
                "critical" -> OpsTheme.colors.criticalContainer
                "warning" -> OpsTheme.colors.warningContainer
                else -> OpsTheme.colors.infoContainer
              },
              contentColor = when (item.severity) {
                "critical" -> OpsTheme.colors.critical
                "warning" -> OpsTheme.colors.warning
                else -> OpsTheme.colors.info
              },
            )
            val itemMode = item.resolvedDisplayMode
            StatusPill(
              text = lStr(
                when (itemMode) {
                  NoticeDisplayMode.BANNER -> R.string.notices_mode_banner_short
                  NoticeDisplayMode.DIALOG -> R.string.notices_mode_dialog_short
                  NoticeDisplayMode.FULLSCREEN_BLOCKING -> R.string.notices_mode_fullscreen_short
                },
              ),
              containerColor = if (itemMode == NoticeDisplayMode.FULLSCREEN_BLOCKING) OpsTheme.colors.criticalContainer else MaterialTheme.colorScheme.primaryContainer,
              contentColor = if (itemMode == NoticeDisplayMode.FULLSCREEN_BLOCKING) OpsTheme.colors.critical else MaterialTheme.colorScheme.onPrimaryContainer,
            )
          }
          Row(verticalAlignment = Alignment.CenterVertically) {
            if (caps.canPublishNotices && localItems.size > 1) {
              IconButton(
                enabled = idx > 0,
                onClick = {
                  val mutable = localItems.toMutableList()
                  val moved = mutable.removeAt(idx)
                  mutable.add(idx - 1, moved)
                  localItems = mutable
                },
                modifier = Modifier.testTag("move_notice_up_$idx"),
              ) {
                Icon(Icons.Rounded.ArrowUpward, contentDescription = lStr(R.string.notices_cd_move_up))
              }
              IconButton(
                enabled = idx < localItems.lastIndex,
                onClick = {
                  val mutable = localItems.toMutableList()
                  val moved = mutable.removeAt(idx)
                  mutable.add(idx + 1, moved)
                  localItems = mutable
                },
                modifier = Modifier.testTag("move_notice_down_$idx"),
              ) {
                Icon(Icons.Rounded.ArrowDownward, contentDescription = lStr(R.string.notices_cd_move_down))
              }
            }
            if (caps.canDeleteNotices) {
              IconButton(onClick = { pendingDeleteNotice = item }) {
                Icon(Icons.Rounded.Delete, contentDescription = lStr(R.string.notices_cd_delete), tint = OpsTheme.colors.critical)
              }
            }
          }
        }
        LabeledStatusSwitchRow(
          label = enabledSwitchLabel,
          checked = item.enabled,
          enabled = caps.canUseFullscreenBlockingNotice || item.resolvedDisplayMode != NoticeDisplayMode.FULLSCREEN_BLOCKING,
          effectWhenEnabled = lStr(R.string.effect_notice_enabled_on),
          effectWhenDisabled = lStr(R.string.effect_notice_enabled_off),
          onCheckedChange = { on ->
            pendingNoticeSwitch = SwitchConfirmRequest(
              keyName = "${item.id}.enabled",
              title = enabledSwitchLabel,
              newValue = on,
              impactMessage = enabledImpact,
              riskLevel = SwitchRiskLevel.STANDARD,
              onConfirm = {
                localItems = localItems.map { if (it.id == item.id) it.copy(enabled = on) else it }
              },
            )
          },
          testTag = "notice_enabled_switch_$idx",
        )
        HorizontalDivider(color = OpsTheme.colors.border.copy(alpha = 0.6f))
        Row(
          modifier = Modifier.fillMaxWidth(),
          horizontalArrangement = Arrangement.SpaceBetween,
          verticalAlignment = Alignment.CenterVertically,
        ) {
          Text(item.id, fontFamily = JetBrainsMonoFontFamily, style = MaterialTheme.typography.labelSmall, color = OpsTheme.colors.inkMuted, modifier = Modifier.weight(1f))
          StatusPill(
            text = "v${item.targetMinVersion}–${item.targetMaxVersion}",
            containerColor = OpsTheme.colors.well,
            contentColor = OpsTheme.colors.inkMuted,
          )
        }
        if (item.targetMaxVersion < AdminConstants.CURRENT_VERSION_CODE) {
          StatusPill(
            text = lStr(R.string.notices_badge_hidden_latest, AdminConstants.CURRENT_VERSION_NAME, AdminConstants.CURRENT_VERSION_CODE),
            containerColor = OpsTheme.colors.warningContainer,
            contentColor = OpsTheme.colors.warning,
          )
        }
        Text(
          item.titles[previewLang.tag].orEmpty().ifBlank { item.titles.values.firstOrNull { it.isNotBlank() }.orEmpty() },
          style = MaterialTheme.typography.titleSmall,
        )
        Text(
          item.bodies[previewLang.tag].orEmpty().ifBlank { item.bodies.values.firstOrNull { it.isNotBlank() }.orEmpty() },
          style = MaterialTheme.typography.bodySmall,
          color = OpsTheme.colors.inkMuted,
        )
        if (item.startUtc.isNotBlank() || item.endUtc.isNotBlank()) {
          val tzId = LocalPreferredTimezoneId.current
          val preview = remember(item.startUtc, item.endUtc, tzId, windowNowText, windowOpenText) {
            WorldTimeHelper.buildWindowPreview(item.startUtc, item.endUtc, tzId, windowNowText, windowOpenText)
          }
          if (preview != null) {
            Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
              Text(
                preview.primaryLine,
                style = MaterialTheme.typography.labelSmall,
                fontWeight = FontWeight.SemiBold,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
              )
              Text(
                preview.utcHint,
                fontFamily = JetBrainsMonoFontFamily,
                style = MaterialTheme.typography.labelSmall,
                color = OpsTheme.colors.inkMuted,
              )
            }
          } else {
            Text(
              lStr(R.string.notices_window_prefix, item.startUtc.ifBlank { windowNowText }, item.endUtc.ifBlank { windowOpenText }),
              fontFamily = JetBrainsMonoFontFamily,
              style = MaterialTheme.typography.labelSmall,
              color = OpsTheme.colors.inkMuted,
            )
          }
        }
        Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
          OutlinedButton(
            enabled = caps.canPublishNotices && (caps.canUseFullscreenBlockingNotice || item.resolvedDisplayMode != NoticeDisplayMode.FULLSCREEN_BLOCKING),
            onClick = {
              editingTarget = item
              showEditorSheet = true
            },
            modifier = Modifier.weight(1f).height(48.dp).testTag("edit_notice_$idx"),
          ) {
            Icon(Icons.Rounded.Edit, contentDescription = null, modifier = Modifier.size(15.dp))
            Spacer(Modifier.width(4.dp))
            Text(lStr(R.string.action_edit), maxLines = 1)
          }
          OutlinedButton(
            enabled = caps.canPublishNotices,
            onClick = {
              val freshId = InAppNoticeItem.newNoticeId()
              localItems = localItems.map { if (it.id == item.id) it.copy(id = freshId) else it }
              onNotify(AppLocaleHelper.formatLocalized(contextRes, R.string.notices_new_id_assigned, freshId))
            },
            modifier = Modifier.weight(1.2f).height(48.dp),
          ) {
            Icon(Icons.Rounded.NewLabel, contentDescription = null, modifier = Modifier.size(15.dp))
            Spacer(Modifier.width(4.dp))
            Text(lStr(R.string.notices_new_id_full), maxLines = 1)
          }
        }
        OutlinedButton(
          onClick = { cardPreviewItem = item },
          modifier = Modifier.fillMaxWidth().height(48.dp),
        ) {
          Icon(Icons.Rounded.Visibility, contentDescription = null, modifier = Modifier.size(16.dp))
          Spacer(Modifier.width(6.dp))
          Text(lStr(R.string.notices_preview_button), fontWeight = FontWeight.SemiBold, maxLines = 1)
        }
      }
    }
  }

  if (caps.canPublishNotices && noticesModified) {
    HorizontalDivider(color = OpsTheme.colors.border)
    Button(
      onClick = { onSaveNotices(localItems) },
      enabled = !isSaving,
      modifier = Modifier.fillMaxWidth().height(48.dp).testTag("publish_in_app_notices_button"),
    ) {
      Icon(Icons.Rounded.Save, contentDescription = null, modifier = Modifier.size(18.dp))
      Spacer(Modifier.width(6.dp))
      Text(lStr(if (isSaving) R.string.action_publishing else R.string.action_review_diff_publish_notices))
    }
  }

  if (showEditorSheet) {
    NoticeEditorModalSheet(
      existing = editingTarget,
      initialLang = previewLang,
      caps = caps,
      currentCount = localItems.size,
      onSave = { updated ->
        val existsInList = localItems.any { it.id == updated.id }
        val replacingOriginal = editingTarget?.let { orig -> localItems.any { it.id == orig.id } } == true
        localItems = when {
          replacingOriginal -> localItems.map { if (it.id == editingTarget?.id) updated else it }
          existsInList -> localItems.map { if (it.id == updated.id) updated else it }
          else -> listOf(updated) + localItems
        }
        showEditorSheet = false
        editingTarget = null
      },
      onNotify = onNotify,
      onDismiss = {
        showEditorSheet = false
        editingTarget = null
      },
    )
  }

  pendingDeleteNotice?.let { target ->
    ConfirmActionDialog(
      title = lStr(R.string.notices_delete_title),
      message = lStr(R.string.notices_delete_msg),
      confirmLabel = lStr(R.string.action_delete),
      isDestructive = true,
      onConfirm = {
        localItems = localItems.filterNot { it.id == target.id }
      },
      onDismiss = { pendingDeleteNotice = null },
    )
  }

  pendingNoticeSwitch?.let { req ->
    SwitchConfirmDialog(
      request = req,
      onDismiss = { pendingNoticeSwitch = null },
    )
  }

  cardPreviewItem?.let { item ->
    NoticePreviewDialog(
      mode = item.resolvedDisplayMode,
      severity = item.severity,
      language = previewLang,
      title = item.titles[previewLang.tag].orEmpty().ifBlank { item.titles.values.firstOrNull { it.isNotBlank() }.orEmpty() },
      body = item.bodies[previewLang.tag].orEmpty().ifBlank { item.bodies.values.firstOrNull { it.isNotBlank() }.orEmpty() },
      ctaLabel = item.ctaLabel,
      dismissible = item.effectiveDismissible,
      onDismiss = { cardPreviewItem = null },
    )
  }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun NoticeEditorModalSheet(
  existing: InAppNoticeItem?,
  initialLang: SupportedLanguage,
  caps: RoleCapabilities,
  currentCount: Int,
  onSave: (InAppNoticeItem) -> Unit,
  onNotify: (String) -> Unit,
  onDismiss: () -> Unit,
) {
  val contextRes = LocalContext.current.resources
  val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
  var lang by remember { mutableStateOf(initialLang) }
  var workingId by remember { mutableStateOf(existing?.id ?: "") }
  var titlesMap by remember { mutableStateOf(existing?.titles.orEmpty()) }
  var bodiesMap by remember { mutableStateOf(existing?.bodies.orEmpty()) }
  var severity by remember { mutableStateOf(existing?.severity ?: "info") }
  var displayMode by remember { mutableStateOf(existing?.resolvedDisplayMode ?: NoticeDisplayMode.BANNER) }
  var dismissible by remember { mutableStateOf(existing?.effectiveDismissible ?: true) }
  var minVersion by remember { mutableStateOf((existing?.targetMinVersion ?: AdminConstants.CURRENT_VERSION_CODE).toString()) }
  var maxVersion by remember { mutableStateOf((existing?.targetMaxVersion ?: AdminConstants.DEFAULT_NOTICE_MAX_VERSION).toString()) }
  var startUtc by remember { mutableStateOf(existing?.startUtc.orEmpty()) }
  var endUtc by remember { mutableStateOf(existing?.endUtc.orEmpty()) }
  var ctaLabel by remember { mutableStateOf(existing?.ctaLabel.orEmpty()) }
  var ctaUrl by remember { mutableStateOf(existing?.ctaUrl.orEmpty()) }
  var showPreview by remember { mutableStateOf(false) }
  var pendingFullscreenConfirm by remember { mutableStateOf(false) }
  var pendingDismissibleSwitch by remember { mutableStateOf<SwitchConfirmRequest?>(null) }
  var showDiscardConfirm by remember { mutableStateOf(false) }

  val hasUnsaved = remember(existing, workingId, titlesMap, bodiesMap, severity, displayMode, dismissible, minVersion, maxVersion, startUtc, endUtc, ctaLabel, ctaUrl) {
    if (existing == null) {
      titlesMap.values.any { it.isNotBlank() } || bodiesMap.values.any { it.isNotBlank() } || ctaLabel.isNotBlank() || ctaUrl.isNotBlank() || startUtc.isNotBlank() || endUtc.isNotBlank()
    } else {
      workingId != existing.id ||
        titlesMap != existing.titles ||
        bodiesMap != existing.bodies ||
        severity != existing.severity ||
        displayMode != existing.resolvedDisplayMode ||
        dismissible != existing.effectiveDismissible ||
        minVersion != existing.targetMinVersion.toString() ||
        maxVersion != existing.targetMaxVersion.toString() ||
        startUtc != existing.startUtc ||
        endUtc != existing.endUtc ||
        ctaLabel != existing.ctaLabel ||
        ctaUrl != existing.ctaUrl
    }
  }

  val newIdEditorMsg = lStr(R.string.notices_new_id_editor_assigned)
  val dismissibleSwitchLabel = lStr(R.string.switch_label_notice_dismissible)
  val dismissibleImpact = lStr(R.string.switch_impact_notice_dismissible)
  val curTitle = titlesMap[lang.tag].orEmpty()
  val curBody = bodiesMap[lang.tag].orEmpty()
  val ctaUrlError = ctaUrl.isNotBlank() && PreFlightValidator.validateHttpsUrl(ctaUrl, allowEmpty = true) != null
  val parsedMaxVer = maxVersion.toIntOrNull()

  fun requestClose() {
    if (hasUnsaved) showDiscardConfirm = true else onDismiss()
  }

  ModalBottomSheet(
    onDismissRequest = ::requestClose,
    sheetState = sheetState,
    containerColor = MaterialTheme.colorScheme.surface,
    tonalElevation = 0.dp,
    shape = MaterialTheme.shapes.extraLarge,
  ) {
    Column(
      modifier = Modifier
        .fillMaxWidth()
        .verticalScroll(rememberScrollState())
        .imePadding()
        .navigationBarsPadding()
        .padding(horizontal = 20.dp)
        .padding(bottom = 24.dp),
      verticalArrangement = Arrangement.spacedBy(12.dp),
    ) {
      Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically,
      ) {
        Text(
          text = if (existing == null) lStr(R.string.card_notice_composer_add) else lStr(R.string.card_notice_composer_edit),
          style = MaterialTheme.typography.headlineSmall,
          fontWeight = FontWeight.Bold,
        )
        TextButton(onClick = ::requestClose, modifier = Modifier.height(48.dp)) {
          Text(lStr(R.string.action_cancel))
        }
      }

      Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
        listOf("info", "warning", "critical").forEach { sev ->
          val selected = severity == sev
          if (selected) {
            Button(
              onClick = { severity = sev },
              colors = ButtonDefaults.buttonColors(
                containerColor = when (sev) {
                  "critical" -> OpsTheme.colors.critical
                  "warning" -> OpsTheme.colors.warning
                  else -> MaterialTheme.colorScheme.primary
                },
              ),
              modifier = Modifier.weight(1f).height(48.dp),
            ) {
              Text(sev.replaceFirstChar { it.uppercase() }, fontWeight = FontWeight.Bold, maxLines = 1)
            }
          } else {
            OutlinedButton(
              onClick = { severity = sev },
              modifier = Modifier.weight(1f).height(48.dp),
            ) {
              Text(sev.replaceFirstChar { it.uppercase() }, maxLines = 1)
            }
          }
        }
      }

      Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically,
      ) {
        Text(lStr(R.string.notices_display_mode_label), style = MaterialTheme.typography.labelLarge, fontWeight = FontWeight.SemiBold)
        if (!caps.canUseFullscreenBlockingNotice) SuperAdminLockBadge()
      }

      val displayModes = remember(caps.canUseFullscreenBlockingNotice) {
        if (caps.canUseFullscreenBlockingNotice) NoticeDisplayMode.entries
        else NoticeDisplayMode.entries.filter { it != NoticeDisplayMode.FULLSCREEN_BLOCKING }
      }
      SingleChoiceSegmentedButtonRow(modifier = Modifier.fillMaxWidth()) {
        displayModes.forEachIndexed { idx, mode ->
          val selected = displayMode == mode
          val labelRes = when (mode) {
            NoticeDisplayMode.BANNER -> R.string.notices_mode_banner
            NoticeDisplayMode.DIALOG -> R.string.notices_mode_dialog
            NoticeDisplayMode.FULLSCREEN_BLOCKING -> R.string.notices_mode_fullscreen
          }
          val activeColor = if (mode == NoticeDisplayMode.FULLSCREEN_BLOCKING) OpsTheme.colors.critical else MaterialTheme.colorScheme.primary
          SegmentedButton(
            selected = selected,
            onClick = {
              if (mode == NoticeDisplayMode.FULLSCREEN_BLOCKING && displayMode != NoticeDisplayMode.FULLSCREEN_BLOCKING) {
                pendingFullscreenConfirm = true
              } else {
                displayMode = mode
                if (mode != NoticeDisplayMode.FULLSCREEN_BLOCKING && !dismissible) dismissible = true
              }
            },
            shape = SegmentedButtonDefaults.itemShape(idx, displayModes.size),
            colors = SegmentedButtonDefaults.colors(
              activeContainerColor = activeColor,
              activeContentColor = MaterialTheme.colorScheme.onPrimary,
            ),
            modifier = Modifier.height(48.dp).testTag("notice_mode_${mode.tag}"),
          ) {
            Text(lStr(labelRes), fontWeight = if (selected) FontWeight.Bold else FontWeight.Medium, maxLines = 1)
          }
        }
      }

      if (displayMode == NoticeDisplayMode.FULLSCREEN_BLOCKING) {
        WarningBanner(message = lStr(R.string.notices_fullscreen_note), isCritical = true)
      }

      LanguageSelectorRow(selected = lang, onSelect = { lang = it })

      val dir = if (lang.isRtl) LayoutDirection.Rtl else LayoutDirection.Ltr
      CompositionLocalProvider(LocalLayoutDirection provides dir) {
        OutlinedTextField(
          value = curTitle,
          onValueChange = { titlesMap = titlesMap + (lang.tag to it) },
          label = { Text(lStr(R.string.notices_title_label, lang.tag)) },
          singleLine = true,
          modifier = Modifier.fillMaxWidth(),
        )
        OutlinedTextField(
          value = curBody,
          onValueChange = { bodiesMap = bodiesMap + (lang.tag to it) },
          label = { Text(lStr(R.string.notices_body_label, lang.tag)) },
          minLines = 2,
          modifier = Modifier.fillMaxWidth(),
        )
      }

      Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
        OutlinedTextField(
          value = minVersion,
          onValueChange = { minVersion = it.filter(Char::isDigit) },
          label = { Text("target_min_version") },
          keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
          singleLine = true,
          modifier = Modifier.weight(1f),
        )
        OutlinedTextField(
          value = maxVersion,
          onValueChange = { maxVersion = it.filter(Char::isDigit) },
          label = { Text("target_max_version") },
          keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
          singleLine = true,
          modifier = Modifier.weight(1f),
        )
      }
      if (parsedMaxVer != null && parsedMaxVer < AdminConstants.CURRENT_VERSION_CODE) {
        WarningBanner(
          isCritical = false,
          message = lStr(R.string.notices_max_version_warning, parsedMaxVer, AdminConstants.CURRENT_VERSION_NAME, AdminConstants.CURRENT_VERSION_CODE),
        )
      }

      UtcTimeWindowPickerCard(
        startUtc = startUtc,
        endUtc = endUtc,
        enabled = true,
        onChangeWindow = { s, e ->
          startUtc = s
          endUtc = e
        },
        title = lStr(R.string.time_window_title),
        testTagPrefix = "notice_window",
      )

      if (endUtc.isBlank()) {
        WarningBanner(
          message = lStr(R.string.notices_no_end_warning),
          isCritical = false,
        )
      }

      Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
        OutlinedTextField(
          value = ctaLabel,
          onValueChange = { ctaLabel = it },
          label = { Text("cta_label (optional)") },
          singleLine = true,
          modifier = Modifier.weight(1f),
        )
        OutlinedTextField(
          value = ctaUrl,
          onValueChange = { ctaUrl = it },
          label = { Text("cta_url (https://)") },
          isError = ctaUrlError,
          singleLine = true,
          modifier = Modifier.weight(1.3f),
        )
      }
      if (ctaUrlError) {
        Text(
          lStr(R.string.notices_cta_host_warning),
          style = MaterialTheme.typography.labelSmall,
          color = OpsTheme.colors.critical,
        )
      }

      val isFullscreen = displayMode == NoticeDisplayMode.FULLSCREEN_BLOCKING
      LabeledStatusSwitchRow(
        label = lStr(R.string.notices_dismissible_title),
        checked = if (isFullscreen) false else dismissible,
        enabled = !isFullscreen,
        staticSubtitle = if (isFullscreen) lStr(R.string.notices_fullscreen_locked_disabled) else null,
        effectWhenEnabled = lStr(R.string.effect_notice_dismissible_on),
        effectWhenDisabled = lStr(R.string.effect_notice_dismissible_off),
        onCheckedChange = { next ->
          pendingDismissibleSwitch = SwitchConfirmRequest(
            keyName = "notice.dismissible",
            title = dismissibleSwitchLabel,
            newValue = next,
            impactMessage = dismissibleImpact,
            riskLevel = SwitchRiskLevel.STANDARD,
            onConfirm = { dismissible = next },
          )
        },
        testTag = "notice_dismissible_switch",
      )

      if (displayMode == NoticeDisplayMode.DIALOG && !dismissible) {
        WarningBanner(
          message = lStr(R.string.notices_dialog_non_dismissible_warning),
          isCritical = false,
        )
      }

      OutlinedButton(
        onClick = { showPreview = true },
        modifier = Modifier.fillMaxWidth().height(48.dp).testTag("preview_notice_composer_button"),
      ) {
        Icon(Icons.Rounded.Visibility, contentDescription = null, modifier = Modifier.size(18.dp))
        Spacer(Modifier.width(6.dp))
        Text(lStr(R.string.notices_preview_button), fontWeight = FontWeight.SemiBold)
      }

      Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
        if (existing != null) {
          OutlinedButton(
            onClick = {
              workingId = InAppNoticeItem.newNoticeId()
              onNotify(newIdEditorMsg)
            },
            modifier = Modifier.weight(1f).height(48.dp).testTag("create_new_notice_id_button"),
          ) {
            Icon(Icons.Rounded.NewLabel, contentDescription = null, modifier = Modifier.size(16.dp))
            Spacer(Modifier.width(4.dp))
            Text(lStr(R.string.notices_new_id_short))
          }
        }
        Button(
          onClick = {
            val cleanedTitles = titlesMap.mapValues { it.value.trim() }
            val cleanedBodies = bodiesMap.mapValues { it.value.trim() }
            val hasAnyContent = cleanedTitles.values.any { it.isNotBlank() } || cleanedBodies.values.any { it.isNotBlank() }
            if (!hasAnyContent) {
              onNotify(AppLocaleHelper.formatLocalized(contextRes, R.string.notices_empty_content_error))
            } else if (ctaUrlError) {
              onNotify(AppLocaleHelper.formatLocalized(contextRes, R.string.notices_cta_host_warning))
            } else {
              val minV = minVersion.toIntOrNull() ?: 1
              val maxV = maxVersion.toIntOrNull() ?: AdminConstants.DEFAULT_NOTICE_MAX_VERSION
              val effectiveDismissible = if (displayMode == NoticeDisplayMode.FULLSCREEN_BLOCKING) false else dismissible
              onSave(
                InAppNoticeItem(
                  id = workingId.ifBlank { InAppNoticeItem.newNoticeId() },
                  severity = severity,
                  displayMode = displayMode.tag,
                  enabled = existing?.enabled ?: true,
                  dismissible = effectiveDismissible,
                  targetMinVersion = minV,
                  targetMaxVersion = maxV,
                  startUtc = startUtc.trim(),
                  endUtc = endUtc.trim(),
                  titles = cleanedTitles,
                  bodies = cleanedBodies,
                  ctaLabel = ctaLabel.trim(),
                  ctaUrl = ctaUrl.trim(),
                ),
              )
            }
          },
          modifier = Modifier.weight(1.2f).height(48.dp).testTag("save_notice_sheet_button"),
        ) {
          Icon(if (existing == null) Icons.Rounded.Add else Icons.Rounded.Save, contentDescription = null, modifier = Modifier.size(18.dp))
          Spacer(Modifier.width(6.dp))
          Text(
            if (existing == null) lStr(R.string.notices_add_btn, currentCount, AdminConstants.MAX_IN_APP_NOTICES)
            else lStr(R.string.notices_save_list_btn),
          )
        }
      }
    }
  }

  pendingDismissibleSwitch?.let { req ->
    SwitchConfirmDialog(
      request = req,
      onDismiss = { pendingDismissibleSwitch = null },
    )
  }

  if (pendingFullscreenConfirm) {
    SwitchConfirmDialog(
      request = SwitchConfirmRequest(
        keyName = "display_mode = fullscreen_blocking",
        title = lStr(R.string.notices_mode_fullscreen),
        newValue = true,
        impactMessage = lStr(R.string.notices_fullscreen_confirm_msg),
        riskLevel = SwitchRiskLevel.HIGH_RISK,
        confirmLabel = lStr(R.string.notices_mode_fullscreen),
        onConfirm = {
          displayMode = NoticeDisplayMode.FULLSCREEN_BLOCKING
          dismissible = false
        },
      ),
      onDismiss = { pendingFullscreenConfirm = false },
    )
  }

  if (showPreview) {
    NoticePreviewDialog(
      mode = displayMode,
      severity = severity,
      language = lang,
      title = curTitle,
      body = curBody,
      ctaLabel = ctaLabel,
      dismissible = if (displayMode == NoticeDisplayMode.FULLSCREEN_BLOCKING) false else dismissible,
      onDismiss = { showPreview = false },
    )
  }

  if (showDiscardConfirm) {
    ConfirmActionDialog(
      title = lStr(R.string.dialog_discard_unsaved_title),
      message = lStr(R.string.dialog_discard_sheet_msg),
      confirmLabel = lStr(R.string.action_discard),
      isDestructive = true,
      onConfirm = {
        showDiscardConfirm = false
        onDismiss()
      },
      onDismiss = { showDiscardConfirm = false },
    )
  }
}
