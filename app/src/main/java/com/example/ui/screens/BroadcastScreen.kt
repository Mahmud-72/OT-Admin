package com.example.ui.screens

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.horizontalScroll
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
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.Campaign
import androidx.compose.material.icons.rounded.Code
import androidx.compose.material.icons.rounded.ContentCopy
import androidx.compose.material.icons.rounded.Delete
import androidx.compose.material.icons.rounded.Edit
import androidx.compose.material.icons.rounded.History
import androidx.compose.material.icons.rounded.NotificationsActive
import androidx.compose.material.icons.rounded.Save
import androidx.compose.material3.Button
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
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
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.dp
import coil.compose.AsyncImage
import com.example.R
import com.example.core.AdminConstants
import com.example.core.CsvAndBackupHelper
import com.example.core.PreFlightValidator
import com.example.core.SupportedLanguage
import com.example.model.AnnouncementDraft
import com.example.ui.components.ConfirmActionDialog
import com.example.ui.components.EmptyStatePanel
import com.example.ui.components.JsonModalDialog
import com.example.ui.components.LanguageSelectorRow
import com.example.ui.components.LocalPreferredTimezoneId
import com.example.ui.components.OpsCard
import com.example.ui.components.SettingsSectionHeader
import com.example.ui.components.StatusPill
import com.example.ui.components.WarningBanner
import com.example.ui.components.copyToClipboard
import com.example.ui.components.lStr
import com.example.ui.components.sharePlainText
import com.example.ui.theme.JetBrainsMonoFontFamily
import com.example.ui.theme.OpsTheme
import com.example.ui.viewmodel.AdminUiState

private enum class BroadcastSheetMode { TARGETING, MESSAGE, NEW_DRAFT }

private data class FcmTemplate(
  @androidx.annotation.StringRes val labelRes: Int,
  val topic: String,
  val deepLink: String,
  val titles: Map<String, String>,
  val bodies: Map<String, String>,
)

private val BuiltInTemplates = listOf(
  FcmTemplate(
    labelRes = R.string.broadcast_template_update,
    topic = "all_users",
    deepLink = "play_store",
    titles = mapOf(
      "en" to "New Update Available!",
      "bn" to "নতুন আপডেট এসেছে!",
      "hi" to "नया अपडेट उपलब्ध है!",
      "ta" to "புதிய புதுப்பிப்பு!",
      "ar" to "تحديث جديد متاح!",
    ),
    bodies = mapOf(
      "en" to "Update Overtime Tracker BD for smoother sync and performance upgrades.",
      "bn" to "আরও দ্রুত সিঙ্ক ও বাগ ফিক্স পেতে এখনই আপডেট করুন।",
      "hi" to "बेहतर सिंक और प्रदर्शन के लिए अभी ऐप अपडेट करें।",
      "ta" to "சிறந்த செயல்திறனுக்கு இப்போதே புதுப்பிக்கவும்.",
      "ar" to "حدّث التطبيق الآن للحصول على مزامنة أسرع وتحسينات الأداء.",
    ),
  ),
  FcmTemplate(
    labelRes = R.string.broadcast_template_backup,
    topic = "all_users",
    deepLink = "backup_settings",
    titles = mapOf(
      "en" to "Keep Your Overtime Safe",
      "bn" to "ওভারটাইম ডেটা ব্যাকআপ রাখুন",
      "hi" to "अपना डेटा सुरक्षित रखें",
      "ta" to "உங்கள் தரவை பாதுகாக்கவும்",
      "ar" to "حافظ على نسخ بياناتك الاحتياطية",
    ),
    bodies = mapOf(
      "en" to "Sign in online once a week to keep your records safely backed up.",
      "bn" to "সপ্তাহে অন্তত একবার অনলাইনে সিঙ্ক করে আপনার হিসাব সুরক্ষিত রাখুন।",
      "hi" to "अपने रिकॉर्ड सुरक्षित रखने के लिए सप्ताह में एक बार ऑनलाइन सिंक करें।",
      "ta" to "வாரத்திற்கு ஒருமுறை ஆன்லைனில் ஒத்திசைக்கவும்.",
      "ar" to "قم بالمزامنة عبر الإنترنت أسبوعياً لحماية سجلاتك.",
    ),
  ),
  FcmTemplate(
    labelRes = R.string.broadcast_template_holiday,
    topic = "all_users",
    deepLink = "home",
    titles = mapOf(
      "en" to "Warm Holiday Wishes!",
      "bn" to "শুভ ঈদ / উৎসবের শুভেচ্ছা!",
      "hi" to "हार्दिक शुभकामनाएँ!",
      "ta" to "இனிய வாழ்த்துக்கள்!",
      "ar" to "عيد مبارك وكل عام وأنتم بخير!",
    ),
    bodies = mapOf(
      "en" to "Wishing you and your family joy, rest, and prosperity.",
      "bn" to "আপনার ও আপনার পরিবারের জন্য রইল আন্তরিক শুভেচ্ছা ও ভালোবাসা।",
      "hi" to "आपको और आपके परिवार को खुशियाँ और शांति मिले।",
      "ta" to "உங்களுக்கும் உங்கள் குடும்பத்தினருக்கும் நல்வாழ்த்துக்கள்.",
      "ar" to "نتمنى لكم ولعائلاتكم السعادة والخير الدائم.",
    ),
  ),
)

@Composable
fun BroadcastScreen(
  state: AdminUiState,
  onUpdateEditor: ((AnnouncementDraft) -> AnnouncementDraft) -> Unit,
  onLoadDraft: (AnnouncementDraft) -> Unit,
  onResetEditor: () -> Unit,
  onSaveDraft: () -> Unit,
  onLoadHistory: (Boolean) -> Unit,
  onDeleteDraft: (String) -> Unit,
  onNotify: (String) -> Unit,
) {
  var subTab by remember { mutableIntStateOf(0) }
  val tabs = listOf(lStr(R.string.broadcast_tab_composer), lStr(R.string.broadcast_tab_history))

  LaunchedEffect(subTab) {
    if (subTab == 1 && state.announcements.isEmpty()) onLoadHistory(true)
  }

  Column(
    modifier = Modifier
      .fillMaxWidth()
      .verticalScroll(rememberScrollState())
      .padding(16.dp),
    verticalArrangement = Arrangement.spacedBy(14.dp),
  ) {
    Text(lStr(R.string.broadcast_title), style = MaterialTheme.typography.headlineMedium)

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
      BroadcastComposerPane(
        draft = state.announcementEditor,
        isSaving = state.isSaving,
        onUpdateEditor = onUpdateEditor,
        onResetEditor = onResetEditor,
        onSaveDraft = onSaveDraft,
        onNotify = onNotify,
      )
    } else {
      BroadcastHistoryPane(state, onLoadHistory, onDeleteDraft) { draft ->
        onLoadDraft(draft)
        subTab = 0
      }
    }
    Spacer(Modifier.height(12.dp))
  }
}

@Composable
private fun BroadcastComposerPane(
  draft: AnnouncementDraft,
  isSaving: Boolean,
  onUpdateEditor: ((AnnouncementDraft) -> AnnouncementDraft) -> Unit,
  onResetEditor: () -> Unit,
  onSaveDraft: () -> Unit,
  onNotify: (String) -> Unit,
) {
  val context = LocalContext.current
  var activeSheet by remember { mutableStateOf<BroadcastSheetMode?>(null) }
  var selectedLang by remember { mutableStateOf(SupportedLanguage.EN) }
  var showJsonModal by remember { mutableStateOf(false) }
  var showConfirmClear by remember { mutableStateOf(false) }

  val tag = selectedLang.tag
  val titleText = draft.titles[tag].orEmpty()
  val bodyText = draft.bodies[tag].orEmpty()
  val filledLangCount = SupportedLanguage.entries.count { lang ->
    !draft.titles[lang.tag].isNullOrBlank() || !draft.bodies[lang.tag].isNullOrBlank()
  }
  val hasDraftContent = filledLangCount > 0 || draft.imageUrl.isNotBlank()

  val copiedChannelMsg = lStr(R.string.msg_copied, "Channel ID")
  val copiedTitleMsg = lStr(R.string.msg_copied, "$tag title")
  val copiedBodyMsg = lStr(R.string.msg_copied, "$tag body")
  val copiedJsonMsg = lStr(R.string.msg_copied, "FCM JSON")

  OpsCard {
    Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
      Column(modifier = Modifier.weight(1f)) {
        Text(lStr(R.string.broadcast_channel_title), style = MaterialTheme.typography.titleSmall)
        Text(
          AdminConstants.FCM_CHANNEL_ID,
          fontFamily = JetBrainsMonoFontFamily,
          style = MaterialTheme.typography.labelMedium,
          color = MaterialTheme.colorScheme.primary,
        )
      }
      OutlinedButton(
        onClick = {
          copyToClipboard(context, "FCM Channel ID", AdminConstants.FCM_CHANNEL_ID)
          onNotify(copiedChannelMsg)
        },
        modifier = Modifier.height(48.dp),
      ) {
        Icon(Icons.Rounded.ContentCopy, contentDescription = null, modifier = Modifier.size(16.dp))
        Spacer(Modifier.width(4.dp))
        Text(lStr(R.string.broadcast_copy_id))
      }
    }
    Text(
      lStr(R.string.broadcast_zero_fn_note),
      style = MaterialTheme.typography.bodySmall,
      color = OpsTheme.colors.inkMuted,
    )
  }

  WarningBanner(
    isCritical = true,
    message = lStr(R.string.broadcast_fcm_gap_warning),
  )

  Row(
    modifier = Modifier.fillMaxWidth(),
    horizontalArrangement = Arrangement.SpaceBetween,
    verticalAlignment = Alignment.CenterVertically,
  ) {
    Text(
      text = lStr(R.string.broadcast_composer_title),
      style = MaterialTheme.typography.titleSmall,
      fontWeight = FontWeight.Bold,
      modifier = Modifier.weight(1f),
    )
    Button(
      onClick = { activeSheet = BroadcastSheetMode.NEW_DRAFT },
      modifier = Modifier.height(48.dp).testTag("new_broadcast_draft_button"),
    ) {
      Icon(Icons.Rounded.Add, contentDescription = null, modifier = Modifier.size(18.dp))
      Spacer(Modifier.width(4.dp))
      Text(lStr(R.string.btn_new_draft), fontWeight = FontWeight.Bold, maxLines = 1)
    }
  }

  // Reusable Quick Templates
  Row(
    modifier = Modifier
      .fillMaxWidth()
      .horizontalScroll(rememberScrollState()),
    horizontalArrangement = Arrangement.spacedBy(8.dp),
  ) {
    BuiltInTemplates.forEach { tpl ->
      val tplLabel = lStr(tpl.labelRes)
      val appliedMsg = lStr(R.string.broadcast_template_prefix, tplLabel)
      FilterChip(
        selected = false,
        onClick = {
          onUpdateEditor {
            it.copy(topic = tpl.topic, deepLinkTarget = tpl.deepLink, titles = tpl.titles, bodies = tpl.bodies)
          }
          onNotify(appliedMsg)
        },
        label = { Text(lStr(R.string.broadcast_template_prefix, tplLabel)) },
      )
    }
  }

  // Read-Only Targeting & Image Card (Always Visible)
  OpsCard {
    SettingsSectionHeader(
      title = lStr(R.string.card_broadcast_targeting_title),
      icon = Icons.Rounded.Campaign,
      statusBadge = {
        StatusPill(
          text = draft.status.uppercase(),
          containerColor = if (draft.status == "ready") OpsTheme.colors.healthyContainer else OpsTheme.colors.well,
          contentColor = if (draft.status == "ready") OpsTheme.colors.healthy else OpsTheme.colors.inkMuted,
        )
      },
    )
    HorizontalDivider(color = OpsTheme.colors.border)

    BroadcastReadOnlyRow(lStr(R.string.broadcast_topic_label), draft.topic, monospace = true)
    HorizontalDivider(color = OpsTheme.colors.border.copy(alpha = 0.65f))
    BroadcastReadOnlyRow(lStr(R.string.broadcast_deeplink_label), draft.deepLinkTarget, monospace = true)
    HorizontalDivider(color = OpsTheme.colors.border.copy(alpha = 0.65f))
    BroadcastReadOnlyRow(lStr(R.string.broadcast_image_label), draft.imageUrl, monospace = true)

    OutlinedButton(
      onClick = { activeSheet = BroadcastSheetMode.TARGETING },
      modifier = Modifier.fillMaxWidth().height(48.dp).testTag("edit_broadcast_targeting_button"),
    ) {
      Icon(Icons.Rounded.Edit, contentDescription = null, modifier = Modifier.size(16.dp))
      Spacer(Modifier.width(6.dp))
      Text(lStr(R.string.action_edit_targeting), fontWeight = FontWeight.SemiBold)
    }
  }

  // Read-Only 5-Language Message Draft Card (Always Visible)
  OpsCard {
    SettingsSectionHeader(
      title = lStr(R.string.broadcast_message_preview_title, selectedLang.nativeLabel),
      subtitle = lStr(R.string.summary_broadcast_composer, draft.topic, filledLangCount),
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

    LanguageSelectorRow(selected = selectedLang, onSelect = { selectedLang = it })

    val dir = if (selectedLang.isRtl) LayoutDirection.Rtl else LayoutDirection.Ltr
    CompositionLocalProvider(LocalLayoutDirection provides dir) {
      BroadcastReadOnlyRow(
        label = lStr(R.string.broadcast_msg_title_label, tag),
        value = titleText,
        helper = if (titleText.isNotEmpty()) lStr(R.string.broadcast_char_recommended, titleText.length, AdminConstants.FCM_TITLE_RECOMMENDED_MAX) else null,
      )
      HorizontalDivider(color = OpsTheme.colors.border.copy(alpha = 0.65f))
      BroadcastReadOnlyRow(
        label = lStr(R.string.broadcast_msg_body_label, tag),
        value = bodyText,
        helper = if (bodyText.isNotEmpty()) lStr(R.string.broadcast_char_recommended, bodyText.length, AdminConstants.FCM_BODY_RECOMMENDED_MAX) else null,
      )
    }

    OutlinedButton(
      onClick = { activeSheet = BroadcastSheetMode.MESSAGE },
      modifier = Modifier.fillMaxWidth().height(48.dp).testTag("edit_broadcast_message_button"),
    ) {
      Icon(Icons.Rounded.Edit, contentDescription = null, modifier = Modifier.size(16.dp))
      Spacer(Modifier.width(6.dp))
      Text(lStr(R.string.action_edit_message), fontWeight = FontWeight.SemiBold)
    }
  }

  // Live Android Notification Preview (RTL for Arabic)
  OpsCard {
    Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
      Text(lStr(R.string.broadcast_preview_title, selectedLang.nativeLabel), style = MaterialTheme.typography.titleMedium)
      if (selectedLang.isRtl) {
        StatusPill(text = "RTL", containerColor = OpsTheme.colors.infoContainer, contentColor = OpsTheme.colors.info)
      }
    }
    val dir = if (selectedLang.isRtl) LayoutDirection.Rtl else LayoutDirection.Ltr
    CompositionLocalProvider(LocalLayoutDirection provides dir) {
      Surface(
        shape = MaterialTheme.shapes.large,
        color = OpsTheme.colors.well,
        border = BorderStroke(1.dp, OpsTheme.colors.borderStrong),
        modifier = Modifier.fillMaxWidth(),
      ) {
        Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
          Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            Icon(Icons.Rounded.NotificationsActive, contentDescription = null, tint = MaterialTheme.colorScheme.primary, modifier = Modifier.size(16.dp))
            Text(lStr(R.string.broadcast_preview_now, AdminConstants.TARGET_APP_NAME), style = MaterialTheme.typography.labelMedium, color = OpsTheme.colors.inkMuted)
          }
          Text(titleText.ifBlank { lStr(R.string.broadcast_preview_placeholder_title) }, style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.Bold)
          Text(bodyText.ifBlank { lStr(R.string.broadcast_preview_placeholder_body) }, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
          if (draft.imageUrl.startsWith("https://")) {
            AsyncImage(
              model = draft.imageUrl.trim(),
              contentDescription = lStr(R.string.broadcast_preview_title, selectedLang.nativeLabel),
              contentScale = ContentScale.Crop,
              modifier = Modifier
                .fillMaxWidth()
                .height(120.dp)
                .clip(RoundedCornerShape(10.dp)),
            )
          }
        }
      }
    }

    // 1-Click Copy Strip
    Row(
      modifier = Modifier
        .fillMaxWidth()
        .horizontalScroll(rememberScrollState()),
      horizontalArrangement = Arrangement.spacedBy(8.dp),
    ) {
      OutlinedButton(onClick = {
        copyToClipboard(context, "FCM Title ($tag)", titleText)
        onNotify(copiedTitleMsg)
      }, modifier = Modifier.height(48.dp)) {
        Icon(Icons.Rounded.ContentCopy, contentDescription = null, modifier = Modifier.size(15.dp))
        Spacer(Modifier.width(4.dp))
        Text(lStr(R.string.broadcast_copy_title))
      }
      OutlinedButton(onClick = {
        copyToClipboard(context, "FCM Body ($tag)", bodyText)
        onNotify(copiedBodyMsg)
      }, modifier = Modifier.height(48.dp)) {
        Icon(Icons.Rounded.ContentCopy, contentDescription = null, modifier = Modifier.size(15.dp))
        Spacer(Modifier.width(4.dp))
        Text(lStr(R.string.broadcast_copy_body))
      }
      OutlinedButton(onClick = {
        copyToClipboard(context, "FCM Channel", AdminConstants.FCM_CHANNEL_ID)
        onNotify(copiedChannelMsg)
      }, modifier = Modifier.height(48.dp)) {
        Icon(Icons.Rounded.ContentCopy, contentDescription = null, modifier = Modifier.size(15.dp))
        Spacer(Modifier.width(4.dp))
        Text("Channel ID")
      }
      OutlinedButton(onClick = { showJsonModal = true }, modifier = Modifier.height(48.dp)) {
        Icon(Icons.Rounded.Code, contentDescription = null, modifier = Modifier.size(15.dp))
        Spacer(Modifier.width(4.dp))
        Text(lStr(R.string.broadcast_copy_json))
      }
    }
  }

  if (hasDraftContent) {
    Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
      OutlinedButton(onClick = { showConfirmClear = true }, modifier = Modifier.weight(1f).height(48.dp)) {
        Text(lStr(R.string.action_clear_draft))
      }
      Button(
        onClick = onSaveDraft,
        enabled = !isSaving,
        modifier = Modifier.weight(1.4f).height(48.dp).testTag("save_fcm_draft_button"),
      ) {
        Icon(Icons.Rounded.Save, contentDescription = null, modifier = Modifier.size(18.dp))
        Spacer(Modifier.width(6.dp))
        Text(lStr(if (isSaving) R.string.action_saving else R.string.action_save_draft))
      }
    }
  }

  activeSheet?.let { mode ->
    BroadcastEditorModalSheet(
      mode = mode,
      initialDraft = if (mode == BroadcastSheetMode.NEW_DRAFT) AnnouncementDraft() else draft,
      initialLang = selectedLang,
      onApply = { updated, lastLang ->
        onUpdateEditor { updated }
        selectedLang = lastLang
        activeSheet = null
      },
      onDismiss = { activeSheet = null },
    )
  }

  if (showJsonModal) {
    val jsonStr = remember(draft, selectedLang) { draft.toConsolePayloadJson(selectedLang) }
    JsonModalDialog(
      title = lStr(R.string.broadcast_json_modal_title, selectedLang.tag.uppercase()),
      jsonContent = jsonStr,
      onCopy = {
        copyToClipboard(context, "FCM Payload JSON", jsonStr)
        onNotify(copiedJsonMsg)
      },
      onShare = { sharePlainText(context, "fcm_announcement_${selectedLang.tag}.json", jsonStr) },
      onDismiss = { showJsonModal = false },
    )
  }

  if (showConfirmClear) {
    ConfirmActionDialog(
      title = lStr(R.string.broadcast_clear_title),
      message = lStr(R.string.broadcast_clear_msg),
      confirmLabel = lStr(R.string.action_clear_draft),
      isDestructive = true,
      onConfirm = onResetEditor,
      onDismiss = { showConfirmClear = false },
    )
  }
}

@Composable
private fun BroadcastReadOnlyRow(
  label: String,
  value: String,
  monospace: Boolean = false,
  helper: String? = null,
) {
  val isEmpty = value.isBlank()
  Column(modifier = Modifier.fillMaxWidth(), verticalArrangement = Arrangement.spacedBy(2.dp)) {
    Text(label, style = MaterialTheme.typography.labelLarge, color = OpsTheme.colors.inkMuted)
    Text(
      text = if (isEmpty) lStr(R.string.status_not_set) else value,
      style = MaterialTheme.typography.bodyMedium,
      fontFamily = if (monospace && !isEmpty) JetBrainsMonoFontFamily else null,
      fontWeight = if (isEmpty) FontWeight.Normal else FontWeight.SemiBold,
      fontStyle = if (isEmpty) FontStyle.Italic else FontStyle.Normal,
      color = if (isEmpty) OpsTheme.colors.inkMuted else MaterialTheme.colorScheme.onSurface,
    )
    if (!helper.isNullOrBlank()) {
      Text(helper, style = MaterialTheme.typography.labelSmall, color = OpsTheme.colors.inkMuted)
    }
  }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun BroadcastEditorModalSheet(
  mode: BroadcastSheetMode,
  initialDraft: AnnouncementDraft,
  initialLang: SupportedLanguage,
  onApply: (AnnouncementDraft, SupportedLanguage) -> Unit,
  onDismiss: () -> Unit,
) {
  val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
  var working by remember(initialDraft, mode) { mutableStateOf(initialDraft) }
  var lang by remember { mutableStateOf(initialLang) }
  var showDiscardConfirm by remember { mutableStateOf(false) }

  val isDirty = working != initialDraft
  val imageErr = working.imageUrl.isNotBlank() && PreFlightValidator.validateHttpsUrl(working.imageUrl, allowEmpty = true) != null
  val titleRes = when (mode) {
    BroadcastSheetMode.TARGETING -> R.string.broadcast_sheet_targeting_title
    BroadcastSheetMode.MESSAGE -> R.string.broadcast_sheet_composer_title
    BroadcastSheetMode.NEW_DRAFT -> R.string.broadcast_sheet_new_title
  }

  fun requestClose() {
    if (isDirty) showDiscardConfirm = true else onDismiss()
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
        Text(lStr(titleRes), style = MaterialTheme.typography.headlineSmall, fontWeight = FontWeight.Bold)
        TextButton(onClick = ::requestClose, modifier = Modifier.height(48.dp)) {
          Text(lStr(R.string.action_cancel))
        }
      }

      if (mode == BroadcastSheetMode.TARGETING || mode == BroadcastSheetMode.NEW_DRAFT) {
        Text(lStr(R.string.broadcast_topic_label), style = MaterialTheme.typography.labelMedium, color = OpsTheme.colors.inkMuted)
        Row(
          modifier = Modifier
            .fillMaxWidth()
            .horizontalScroll(rememberScrollState()),
          horizontalArrangement = Arrangement.spacedBy(6.dp),
        ) {
          AdminConstants.FCM_TOPICS.forEach { topic ->
            val isSelected = working.topic == topic
            FilterChip(
              selected = isSelected,
              onClick = { working = working.copy(topic = topic) },
              colors = FilterChipDefaults.filterChipColors(
                selectedContainerColor = MaterialTheme.colorScheme.primary,
                selectedLabelColor = MaterialTheme.colorScheme.onPrimary,
              ),
              border = FilterChipDefaults.filterChipBorder(
                enabled = true,
                selected = isSelected,
                borderColor = OpsTheme.colors.borderStrong,
                selectedBorderColor = MaterialTheme.colorScheme.primary,
              ),
              label = { Text(topic, fontWeight = if (isSelected) FontWeight.Bold else FontWeight.Medium) },
            )
          }
        }
        Text(lStr(R.string.broadcast_deeplink_label), style = MaterialTheme.typography.labelMedium, color = OpsTheme.colors.inkMuted)
        Row(
          modifier = Modifier
            .fillMaxWidth()
            .horizontalScroll(rememberScrollState()),
          horizontalArrangement = Arrangement.spacedBy(6.dp),
        ) {
          AdminConstants.DEEP_LINK_TARGETS.forEach { target ->
            val isSelected = working.deepLinkTarget == target
            FilterChip(
              selected = isSelected,
              onClick = { working = working.copy(deepLinkTarget = target) },
              colors = FilterChipDefaults.filterChipColors(
                selectedContainerColor = MaterialTheme.colorScheme.primary,
                selectedLabelColor = MaterialTheme.colorScheme.onPrimary,
              ),
              border = FilterChipDefaults.filterChipBorder(
                enabled = true,
                selected = isSelected,
                borderColor = OpsTheme.colors.borderStrong,
                selectedBorderColor = MaterialTheme.colorScheme.primary,
              ),
              label = { Text(target, fontWeight = if (isSelected) FontWeight.Bold else FontWeight.Medium) },
            )
          }
        }
        OutlinedTextField(
          value = working.imageUrl,
          onValueChange = { working = working.copy(imageUrl = it) },
          label = { Text(lStr(R.string.broadcast_image_label)) },
          isError = imageErr,
          supportingText = if (imageErr) {
            { Text(lStr(R.string.notices_cta_host_warning), color = OpsTheme.colors.critical) }
          } else null,
          singleLine = true,
          modifier = Modifier.fillMaxWidth(),
        )
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
          listOf("draft", "ready").forEach { st ->
            val isSelected = working.status == st
            FilterChip(
              selected = isSelected,
              onClick = { working = working.copy(status = st) },
              colors = FilterChipDefaults.filterChipColors(
                selectedContainerColor = MaterialTheme.colorScheme.primary,
                selectedLabelColor = MaterialTheme.colorScheme.onPrimary,
              ),
              border = FilterChipDefaults.filterChipBorder(
                enabled = true,
                selected = isSelected,
                borderColor = OpsTheme.colors.borderStrong,
                selectedBorderColor = MaterialTheme.colorScheme.primary,
              ),
              label = { Text(st.uppercase(), fontWeight = if (isSelected) FontWeight.Bold else FontWeight.Medium) },
            )
          }
        }
      }

      if (mode == BroadcastSheetMode.MESSAGE || mode == BroadcastSheetMode.NEW_DRAFT) {
        LanguageSelectorRow(selected = lang, onSelect = { lang = it })
        val tag = lang.tag
        val titleText = working.titles[tag].orEmpty()
        val bodyText = working.bodies[tag].orEmpty()
        val dir = if (lang.isRtl) LayoutDirection.Rtl else LayoutDirection.Ltr
        CompositionLocalProvider(LocalLayoutDirection provides dir) {
          OutlinedTextField(
            value = titleText,
            onValueChange = { v -> working = working.copy(titles = working.titles + (tag to v)) },
            label = { Text(lStr(R.string.broadcast_msg_title_label, tag)) },
            supportingText = {
              Text(
                lStr(R.string.broadcast_char_recommended, titleText.length, AdminConstants.FCM_TITLE_RECOMMENDED_MAX),
                color = if (titleText.length > AdminConstants.FCM_TITLE_RECOMMENDED_MAX) OpsTheme.colors.warning else OpsTheme.colors.inkMuted,
              )
            },
            singleLine = true,
            modifier = Modifier.fillMaxWidth().testTag("fcm_title_input"),
          )
          OutlinedTextField(
            value = bodyText,
            onValueChange = { v -> working = working.copy(bodies = working.bodies + (tag to v)) },
            label = { Text(lStr(R.string.broadcast_msg_body_label, tag)) },
            supportingText = {
              Text(
                lStr(R.string.broadcast_char_recommended, bodyText.length, AdminConstants.FCM_BODY_RECOMMENDED_MAX),
                color = if (bodyText.length > AdminConstants.FCM_BODY_RECOMMENDED_MAX) OpsTheme.colors.warning else OpsTheme.colors.inkMuted,
              )
            },
            minLines = 3,
            modifier = Modifier.fillMaxWidth().testTag("fcm_body_input"),
          )
        }
      }

      Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
        OutlinedButton(onClick = ::requestClose, modifier = Modifier.weight(1f).height(48.dp)) {
          Text(lStr(R.string.action_cancel))
        }
        Button(
          onClick = { onApply(working.copy(imageUrl = working.imageUrl.trim()), lang) },
          enabled = !imageErr,
          modifier = Modifier.weight(1.3f).height(48.dp).testTag("apply_broadcast_sheet_button"),
        ) {
          Icon(Icons.Rounded.Save, contentDescription = null, modifier = Modifier.size(18.dp))
          Spacer(Modifier.width(6.dp))
          Text(lStr(R.string.action_save_to_draft), fontWeight = FontWeight.Bold)
        }
      }
    }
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

@Composable
private fun BroadcastHistoryPane(
  state: AdminUiState,
  onLoadHistory: (Boolean) -> Unit,
  onDeleteDraft: (String) -> Unit,
  onEditDraft: (AnnouncementDraft) -> Unit,
) {
  var pendingDeleteDraft by remember { mutableStateOf<AnnouncementDraft?>(null) }

  Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
    Text(lStr(R.string.section_broadcast_drafts), style = MaterialTheme.typography.titleSmall, color = OpsTheme.colors.inkMuted)
    OutlinedButton(onClick = { onLoadHistory(true) }, modifier = Modifier.height(48.dp)) { Text(lStr(R.string.action_refresh)) }
  }
  if (state.announcements.isEmpty()) {
    EmptyStatePanel(
      icon = Icons.Rounded.Campaign,
      title = lStr(R.string.broadcast_history_empty_title),
      subtitle = lStr(R.string.broadcast_history_empty_sub),
      actionLabel = lStr(R.string.action_load_history),
      onAction = { onLoadHistory(true) },
    )
  } else {
    state.announcements.forEach { ann ->
      OpsCard {
        Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
          Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
            StatusPill(
              text = ann.status.uppercase(),
              containerColor = if (ann.status == "ready") OpsTheme.colors.healthyContainer else OpsTheme.colors.well,
              contentColor = if (ann.status == "ready") OpsTheme.colors.healthy else OpsTheme.colors.inkMuted,
            )
            StatusPill(text = ann.topic, containerColor = OpsTheme.colors.infoContainer, contentColor = OpsTheme.colors.info)
          }
          Text(CsvAndBackupHelper.formatTimestampShort(ann.updatedAtEpochMs, LocalPreferredTimezoneId.current), style = MaterialTheme.typography.labelSmall, color = OpsTheme.colors.inkMuted)
        }
        Text(ann.titles["en"].orEmpty().ifBlank { ann.titles.values.firstOrNull { it.isNotBlank() }.orEmpty() }, style = MaterialTheme.typography.titleSmall)
        Text(ann.bodies["en"].orEmpty().ifBlank { ann.bodies.values.firstOrNull { it.isNotBlank() }.orEmpty() }, style = MaterialTheme.typography.bodySmall, color = OpsTheme.colors.inkMuted)
        Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.End) {
          IconButton(onClick = { onEditDraft(ann) }) {
            Icon(Icons.Rounded.Edit, contentDescription = lStr(R.string.broadcast_cd_edit))
          }
          if (state.roleCapabilities.canDeleteBroadcastDrafts) {
            IconButton(onClick = { pendingDeleteDraft = ann }) {
              Icon(Icons.Rounded.Delete, contentDescription = lStr(R.string.broadcast_cd_delete), tint = OpsTheme.colors.critical)
            }
          }
        }
      }
    }
    if (state.announcementsHasMore) {
      OutlinedButton(onClick = { onLoadHistory(false) }, modifier = Modifier.fillMaxWidth().height(48.dp)) {
        Icon(Icons.Rounded.History, contentDescription = null, modifier = Modifier.size(16.dp))
        Spacer(Modifier.width(6.dp))
        Text(lStr(R.string.action_load_more))
      }
    }
  }

  pendingDeleteDraft?.let { target ->
    ConfirmActionDialog(
      title = lStr(R.string.broadcast_delete_title),
      message = lStr(R.string.broadcast_delete_msg),
      confirmLabel = lStr(R.string.action_delete),
      isDestructive = true,
      onConfirm = { onDeleteDraft(target.id) },
      onDismiss = { pendingDeleteDraft = null },
    )
  }
}
