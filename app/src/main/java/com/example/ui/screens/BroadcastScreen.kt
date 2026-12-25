package com.example.ui.screens

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.horizontalScroll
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
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Campaign
import androidx.compose.material.icons.rounded.Code
import androidx.compose.material.icons.rounded.ContentCopy
import androidx.compose.material.icons.rounded.Delete
import androidx.compose.material.icons.rounded.Edit
import androidx.compose.material.icons.rounded.History
import androidx.compose.material.icons.rounded.NotificationsActive
import androidx.compose.material.icons.rounded.Save
import androidx.compose.material3.Button
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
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
import androidx.compose.ui.draw.clip
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.dp
import coil.compose.AsyncImage
import com.example.core.AdminConstants
import com.example.core.CsvAndBackupHelper
import com.example.core.SupportedLanguage
import com.example.model.AnnouncementDraft
import com.example.ui.components.ConfirmActionDialog
import com.example.ui.components.EmptyStatePanel
import com.example.ui.components.JsonModalDialog
import com.example.ui.components.LanguageSelectorRow
import com.example.ui.components.OpsCard
import com.example.ui.components.StatusPill
import com.example.ui.components.copyToClipboard
import com.example.ui.components.sharePlainText
import com.example.ui.theme.JetBrainsMonoFontFamily
import com.example.ui.theme.OpsTheme
import com.example.ui.viewmodel.AdminUiState

private data class FcmTemplate(
  val label: String,
  val topic: String,
  val deepLink: String,
  val titles: Map<String, String>,
  val bodies: Map<String, String>,
)

private val BuiltInTemplates = listOf(
  FcmTemplate(
    label = "New Update",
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
    label = "Backup Tip",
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
    label = "Eid / Holiday",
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
  val tabs = listOf("Composer", "Saved History")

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
    Text("FCM Broadcast Studio", style = MaterialTheme.typography.headlineMedium)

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
      BroadcastComposerPane(state.announcementEditor, state.isSaving, onUpdateEditor, onResetEditor, onSaveDraft, onNotify)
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
  var selectedLang by remember { mutableStateOf(SupportedLanguage.EN) }
  var showJsonModal by remember { mutableStateOf(false) }
  var showConfirmClear by remember { mutableStateOf(false) }

  val tag = selectedLang.tag
  val titleText = draft.titles[tag].orEmpty()
  val bodyText = draft.bodies[tag].orEmpty()

  OpsCard {
    Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
      Column {
        Text("Channel ID (Free Console Dispatch)", style = MaterialTheme.typography.titleSmall)
        Text(
          AdminConstants.FCM_CHANNEL_ID,
          fontFamily = JetBrainsMonoFontFamily,
          style = MaterialTheme.typography.labelMedium,
          color = MaterialTheme.colorScheme.primary,
        )
      }
      OutlinedButton(onClick = {
        copyToClipboard(context, "FCM Channel ID", AdminConstants.FCM_CHANNEL_ID)
        onNotify("Copied channel ID.")
      }) {
        Icon(Icons.Rounded.ContentCopy, contentDescription = null, modifier = Modifier.size(16.dp))
        Spacer(Modifier.width(4.dp))
        Text("Copy ID")
      }
    }
    Text(
      "Zero Cloud Functions needed: draft here, copy fields, and send free via Firebase Console → Messaging (Campaigns).",
      style = MaterialTheme.typography.bodySmall,
      color = OpsTheme.colors.inkMuted,
    )
  }

  // Reusable Quick Templates
  Row(
    modifier = Modifier
      .fillMaxWidth()
      .horizontalScroll(rememberScrollState()),
    horizontalArrangement = Arrangement.spacedBy(8.dp),
  ) {
    BuiltInTemplates.forEach { tpl ->
      FilterChip(
        selected = false,
        onClick = {
          onUpdateEditor {
            it.copy(topic = tpl.topic, deepLinkTarget = tpl.deepLink, titles = tpl.titles, bodies = tpl.bodies)
          }
          onNotify("Applied '${tpl.label}' 5-language template.")
        },
        label = { Text("Template: ${tpl.label}") },
      )
    }
  }

  // Metadata Controls
  OpsCard {
    Text("Targeting & Status", style = MaterialTheme.typography.titleMedium)
    Text("Audience Topic", style = MaterialTheme.typography.labelMedium, color = OpsTheme.colors.inkMuted)
    Row(
      modifier = Modifier
        .fillMaxWidth()
        .horizontalScroll(rememberScrollState()),
      horizontalArrangement = Arrangement.spacedBy(6.dp),
    ) {
      AdminConstants.FCM_TOPICS.forEach { topic ->
        val isSelected = draft.topic == topic
        FilterChip(
          selected = isSelected,
          onClick = { onUpdateEditor { it.copy(topic = topic) } },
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
    Text("Deep-Link Target", style = MaterialTheme.typography.labelMedium, color = OpsTheme.colors.inkMuted)
    Row(
      modifier = Modifier
        .fillMaxWidth()
        .horizontalScroll(rememberScrollState()),
      horizontalArrangement = Arrangement.spacedBy(6.dp),
    ) {
      AdminConstants.DEEP_LINK_TARGETS.forEach { target ->
        val isSelected = draft.deepLinkTarget == target
        FilterChip(
          selected = isSelected,
          onClick = { onUpdateEditor { it.copy(deepLinkTarget = target) } },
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
      value = draft.imageUrl,
      onValueChange = { v -> onUpdateEditor { it.copy(imageUrl = v) } },
      label = { Text("Optional Notification Image URL (https://)") },
      singleLine = true,
      modifier = Modifier.fillMaxWidth(),
    )
    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
      listOf("draft", "ready").forEach { st ->
        val isSelected = draft.status == st
        FilterChip(
          selected = isSelected,
          onClick = { onUpdateEditor { it.copy(status = st) } },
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

  // 5-Language Editor with Character Validators
  OpsCard {
    Text("5-Language Message Composer", style = MaterialTheme.typography.titleMedium)
    LanguageSelectorRow(selected = selectedLang, onSelect = { selectedLang = it })

    val dir = if (selectedLang.isRtl) LayoutDirection.Rtl else LayoutDirection.Ltr
    CompositionLocalProvider(LocalLayoutDirection provides dir) {
      OutlinedTextField(
        value = titleText,
        onValueChange = { v -> onUpdateEditor { it.copy(titles = it.titles + (tag to v)) } },
        label = { Text("Title ($tag)") },
        supportingText = {
          Text(
            "${titleText.length} / ${AdminConstants.FCM_TITLE_RECOMMENDED_MAX} recommended",
            color = if (titleText.length > AdminConstants.FCM_TITLE_RECOMMENDED_MAX) OpsTheme.colors.warning else OpsTheme.colors.inkMuted,
          )
        },
        singleLine = true,
        modifier = Modifier.fillMaxWidth().testTag("fcm_title_input"),
      )
      OutlinedTextField(
        value = bodyText,
        onValueChange = { v -> onUpdateEditor { it.copy(bodies = it.bodies + (tag to v)) } },
        label = { Text("Body ($tag)") },
        supportingText = {
          Text(
            "${bodyText.length} / ${AdminConstants.FCM_BODY_RECOMMENDED_MAX} recommended",
            color = if (bodyText.length > AdminConstants.FCM_BODY_RECOMMENDED_MAX) OpsTheme.colors.warning else OpsTheme.colors.inkMuted,
          )
        },
        minLines = 3,
        modifier = Modifier.fillMaxWidth().testTag("fcm_body_input"),
      )
    }
  }

  // Live Android Notification Preview (RTL for Arabic)
  OpsCard {
    Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
      Text("Android Notification Preview (${selectedLang.nativeLabel})", style = MaterialTheme.typography.titleMedium)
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
            Text("${AdminConstants.TARGET_APP_NAME} · now", style = MaterialTheme.typography.labelMedium, color = OpsTheme.colors.inkMuted)
          }
          Text(titleText.ifBlank { "Notification Title" }, style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.Bold)
          Text(bodyText.ifBlank { "Your announcement message will appear here." }, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
          if (draft.imageUrl.startsWith("https://")) {
            AsyncImage(
              model = draft.imageUrl.trim(),
              contentDescription = "Notification preview banner",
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
        onNotify("Copied $tag title.")
      }) {
        Icon(Icons.Rounded.ContentCopy, contentDescription = null, modifier = Modifier.size(15.dp))
        Spacer(Modifier.width(4.dp))
        Text("Copy Title")
      }
      OutlinedButton(onClick = {
        copyToClipboard(context, "FCM Body ($tag)", bodyText)
        onNotify("Copied $tag body.")
      }) {
        Icon(Icons.Rounded.ContentCopy, contentDescription = null, modifier = Modifier.size(15.dp))
        Spacer(Modifier.width(4.dp))
        Text("Copy Body")
      }
      OutlinedButton(onClick = {
        copyToClipboard(context, "FCM Channel", AdminConstants.FCM_CHANNEL_ID)
        onNotify("Copied Channel ID.")
      }) {
        Icon(Icons.Rounded.ContentCopy, contentDescription = null, modifier = Modifier.size(15.dp))
        Spacer(Modifier.width(4.dp))
        Text("Channel ID")
      }
      OutlinedButton(onClick = { showJsonModal = true }) {
        Icon(Icons.Rounded.Code, contentDescription = null, modifier = Modifier.size(15.dp))
        Spacer(Modifier.width(4.dp))
        Text("Copy JSON")
      }
    }
  }

  Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
    OutlinedButton(onClick = { showConfirmClear = true }, modifier = Modifier.weight(1f).height(48.dp)) {
      Text("Clear Draft")
    }
    Button(
      onClick = onSaveDraft,
      enabled = !isSaving,
      modifier = Modifier.weight(1.4f).height(48.dp).testTag("save_fcm_draft_button"),
    ) {
      Icon(Icons.Rounded.Save, contentDescription = null, modifier = Modifier.size(18.dp))
      Spacer(Modifier.width(6.dp))
      Text(if (isSaving) "Saving..." else "Save Draft")
    }
  }

  if (showJsonModal) {
    val jsonStr = remember(draft, selectedLang) { draft.toConsolePayloadJson(selectedLang) }
    JsonModalDialog(
      title = "FCM Campaign JSON (${selectedLang.tag.uppercase()})",
      jsonContent = jsonStr,
      onCopy = {
        copyToClipboard(context, "FCM Payload JSON", jsonStr)
        onNotify("Copied FCM JSON payload.")
      },
      onShare = { sharePlainText(context, "fcm_announcement_${selectedLang.tag}.json", jsonStr) },
      onDismiss = { showJsonModal = false },
    )
  }

  if (showConfirmClear) {
    ConfirmActionDialog(
      title = "Clear announcement draft?",
      message = "All 5-language title, body, and image fields in the composer will be reset.",
      confirmLabel = "Clear Draft",
      isDestructive = true,
      onConfirm = onResetEditor,
      onDismiss = { showConfirmClear = false },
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
    Text("admin_announcements (limit 25)", fontFamily = JetBrainsMonoFontFamily, style = MaterialTheme.typography.labelSmall, color = OpsTheme.colors.inkMuted)
    OutlinedButton(onClick = { onLoadHistory(true) }) { Text("Refresh") }
  }
  if (state.announcements.isEmpty()) {
    EmptyStatePanel(
      icon = Icons.Rounded.Campaign,
      title = "No Saved Drafts",
      subtitle = "Saved 5-language FCM announcements appear here for reuse and copy-paste.",
      actionLabel = "Load History",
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
          Text(CsvAndBackupHelper.formatTimestampShort(ann.updatedAtEpochMs), style = MaterialTheme.typography.labelSmall, color = OpsTheme.colors.inkMuted)
        }
        Text(ann.titles["en"].orEmpty().ifBlank { ann.titles.values.firstOrNull { it.isNotBlank() }.orEmpty() }, style = MaterialTheme.typography.titleSmall)
        Text(ann.bodies["en"].orEmpty().ifBlank { ann.bodies.values.firstOrNull { it.isNotBlank() }.orEmpty() }, style = MaterialTheme.typography.bodySmall, color = OpsTheme.colors.inkMuted)
        Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.End) {
          IconButton(onClick = { onEditDraft(ann) }) {
            Icon(Icons.Rounded.Edit, contentDescription = "Edit announcement draft")
          }
          IconButton(onClick = { pendingDeleteDraft = ann }) {
            Icon(Icons.Rounded.Delete, contentDescription = "Delete announcement draft", tint = OpsTheme.colors.critical)
          }
        }
      }
    }
    if (state.announcementsHasMore) {
      OutlinedButton(onClick = { onLoadHistory(false) }, modifier = Modifier.fillMaxWidth().height(48.dp)) {
        Icon(Icons.Rounded.History, contentDescription = null, modifier = Modifier.size(16.dp))
        Spacer(Modifier.width(6.dp))
        Text("Load More (limit 25)")
      }
    }
  }

  pendingDeleteDraft?.let { target ->
    ConfirmActionDialog(
      title = "Delete saved draft?",
      message = "This permanently deletes this announcement draft from Firestore.",
      confirmLabel = "Delete",
      isDestructive = true,
      onConfirm = { onDeleteDraft(target.id) },
      onDismiss = { pendingDeleteDraft = null },
    )
  }
}
