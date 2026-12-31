package com.example.ui.components

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Block
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.Info
import androidx.compose.material.icons.rounded.OpenInNew
import androidx.compose.material.icons.rounded.Refresh
import androidx.compose.material.icons.rounded.WarningAmber
import androidx.compose.material.icons.rounded.WifiOff
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import com.example.R
import com.example.core.SupportedLanguage
import com.example.model.NoticeDisplayMode
import com.example.ui.theme.OpsTheme

/**
 * Interactive 3-mode live preview matching the exact rendering specification for the Main App:
 * BANNER, professional MODAL DIALOG, and FULL-SCREEN BLOCKING gate (online-only).
 */
@Composable
fun NoticePreviewDialog(
  mode: NoticeDisplayMode,
  severity: String,
  language: SupportedLanguage,
  title: String,
  body: String,
  ctaLabel: String,
  dismissible: Boolean,
  onDismiss: () -> Unit,
) {
  val modeShort = lStr(
    when (mode) {
      NoticeDisplayMode.BANNER -> R.string.notices_mode_banner_short
      NoticeDisplayMode.DIALOG -> R.string.notices_mode_dialog_short
      NoticeDisplayMode.FULLSCREEN_BLOCKING -> R.string.notices_mode_fullscreen_short
    },
  )
  val accent = when (severity) {
    "critical" -> OpsTheme.colors.critical
    "warning" -> OpsTheme.colors.warning
    else -> OpsTheme.colors.info
  }
  val accentBg = when (severity) {
    "critical" -> OpsTheme.colors.criticalContainer
    "warning" -> OpsTheme.colors.warningContainer
    else -> OpsTheme.colors.infoContainer
  }
  val icon = when {
    mode == NoticeDisplayMode.FULLSCREEN_BLOCKING -> Icons.Rounded.Block
    severity == "critical" || severity == "warning" -> Icons.Rounded.WarningAmber
    else -> Icons.Rounded.Info
  }
  val resolvedTitle = title.ifBlank { lStr(R.string.notices_preview_sample_title) }
  val resolvedBody = body.ifBlank { lStr(R.string.notices_preview_sample_body) }
  val dir = if (language.isRtl) LayoutDirection.Rtl else LayoutDirection.Ltr
  val canDismissFromPreview = mode != NoticeDisplayMode.FULLSCREEN_BLOCKING && dismissible
  var showRecheckHint by remember(mode) { mutableStateOf(false) }

  Dialog(
    onDismissRequest = { if (canDismissFromPreview) onDismiss() },
    properties = DialogProperties(
      usePlatformDefaultWidth = false,
      dismissOnClickOutside = canDismissFromPreview,
      dismissOnBackPress = canDismissFromPreview,
    ),
  ) {
    val backdropInteraction = remember { MutableInteractionSource() }
    val cardInteraction = remember { MutableInteractionSource() }
    Box(
      modifier = Modifier
        .fillMaxSize()
        .background(MaterialTheme.colorScheme.background.copy(alpha = 0.92f))
        .clickable(
          interactionSource = backdropInteraction,
          indication = null,
          enabled = canDismissFromPreview,
          onClick = onDismiss,
        )
        .padding(20.dp)
        .testTag("notice_preview_dialog"),
      contentAlignment = Alignment.Center,
    ) {
      Column(
        modifier = Modifier
          .widthIn(max = 460.dp)
          .fillMaxWidth()
          .clickable(
            interactionSource = cardInteraction,
            indication = null,
            onClick = {},
          )
          .verticalScroll(rememberScrollState()),
        verticalArrangement = Arrangement.spacedBy(14.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
      ) {
        Text(
          text = lStr(R.string.notices_preview_title, language.tag.uppercase(), modeShort),
          style = MaterialTheme.typography.labelLarge,
          fontWeight = FontWeight.Bold,
          color = OpsTheme.colors.inkMuted,
        )

        Text(
          text = lStr(
            if (canDismissFromPreview) R.string.notices_preview_dismiss_hint
            else R.string.notices_preview_locked_hint,
          ),
          style = MaterialTheme.typography.labelSmall,
          color = if (canDismissFromPreview) OpsTheme.colors.healthy else OpsTheme.colors.inkMuted,
          textAlign = TextAlign.Center,
        )

        CompositionLocalProvider(LocalLayoutDirection provides dir) {
          when (mode) {
            NoticeDisplayMode.BANNER -> {
              Surface(
                shape = MaterialTheme.shapes.medium,
                color = accentBg,
                border = BorderStroke(1.dp, accent.copy(alpha = 0.4f)),
                modifier = Modifier.fillMaxWidth(),
              ) {
                Row(
                  modifier = Modifier.padding(12.dp),
                  horizontalArrangement = Arrangement.spacedBy(10.dp),
                  verticalAlignment = Alignment.Top,
                ) {
                  Icon(icon, contentDescription = null, tint = accent, modifier = Modifier.size(20.dp))
                  Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                    Text(resolvedTitle, style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.Bold, color = accent)
                    Text(resolvedBody, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurface)
                    if (ctaLabel.isNotBlank()) {
                      TextButton(onClick = {}, modifier = Modifier.heightIn(min = 48.dp)) {
                        Text(ctaLabel, color = accent, fontWeight = FontWeight.Bold)
                      }
                    }
                  }
                  if (dismissible) {
                    IconButton(
                      onClick = onDismiss,
                      modifier = Modifier.testTag("notice_preview_banner_close_button"),
                    ) {
                      Icon(
                        Icons.Rounded.Close,
                        contentDescription = lStr(R.string.notices_preview_close),
                        tint = accent,
                        modifier = Modifier.size(18.dp),
                      )
                    }
                  }
                }
              }
            }

            NoticeDisplayMode.DIALOG -> {
              Surface(
                shape = MaterialTheme.shapes.extraLarge,
                color = MaterialTheme.colorScheme.surface,
                border = BorderStroke(1.dp, accent.copy(alpha = 0.35f)),
                tonalElevation = 6.dp,
                modifier = Modifier.fillMaxWidth(),
              ) {
                Column(
                  modifier = Modifier.padding(22.dp),
                  verticalArrangement = Arrangement.spacedBy(14.dp),
                  horizontalAlignment = Alignment.CenterHorizontally,
                ) {
                  Surface(
                    shape = CircleShape,
                    color = accentBg,
                    border = BorderStroke(1.dp, accent.copy(alpha = 0.28f)),
                    modifier = Modifier.size(62.dp),
                  ) {
                    Box(contentAlignment = Alignment.Center) {
                      Icon(icon, contentDescription = null, tint = accent, modifier = Modifier.size(30.dp))
                    }
                  }
                  Text(
                    resolvedTitle,
                    style = MaterialTheme.typography.titleLarge,
                    fontWeight = FontWeight.Bold,
                    textAlign = TextAlign.Center,
                  )
                  Text(
                    resolvedBody,
                    style = MaterialTheme.typography.bodyMedium,
                    color = OpsTheme.colors.inkMuted,
                    textAlign = TextAlign.Center,
                  )
                  Column(verticalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.fillMaxWidth()) {
                    if (ctaLabel.isNotBlank()) {
                      Button(
                        onClick = {},
                        colors = ButtonDefaults.buttonColors(containerColor = accent),
                        modifier = Modifier.fillMaxWidth().height(48.dp),
                      ) {
                        Text(ctaLabel, fontWeight = FontWeight.Bold)
                        Spacer(Modifier.width(6.dp))
                        Icon(Icons.Rounded.OpenInNew, contentDescription = null, modifier = Modifier.size(16.dp))
                      }
                    }
                    if (dismissible) {
                      OutlinedButton(
                        onClick = onDismiss,
                        modifier = Modifier
                          .fillMaxWidth()
                          .height(48.dp)
                          .testTag("notice_preview_got_it_button"),
                      ) { Text(lStr(R.string.notices_preview_got_it), fontWeight = FontWeight.SemiBold) }
                    }
                  }
                }
              }
            }

            NoticeDisplayMode.FULLSCREEN_BLOCKING -> {
              Surface(
                shape = MaterialTheme.shapes.large,
                color = MaterialTheme.colorScheme.surface,
                border = BorderStroke(2.dp, accent.copy(alpha = 0.6f)),
                modifier = Modifier.fillMaxWidth(),
              ) {
                Column(
                  modifier = Modifier.padding(24.dp),
                  verticalArrangement = Arrangement.spacedBy(16.dp),
                  horizontalAlignment = Alignment.CenterHorizontally,
                ) {
                  Surface(
                    shape = CircleShape,
                    color = accentBg,
                    border = BorderStroke(1.dp, accent.copy(alpha = 0.4f)),
                    modifier = Modifier.size(72.dp),
                  ) {
                    Box(contentAlignment = Alignment.Center) {
                      Icon(icon, contentDescription = null, tint = accent, modifier = Modifier.size(36.dp))
                    }
                  }
                  Text(
                    resolvedTitle,
                    style = MaterialTheme.typography.headlineSmall,
                    fontWeight = FontWeight.Bold,
                    color = accent,
                    textAlign = TextAlign.Center,
                  )
                  Text(
                    resolvedBody,
                    style = MaterialTheme.typography.bodyMedium,
                    textAlign = TextAlign.Center,
                  )
                  if (ctaLabel.isNotBlank()) {
                    Button(
                      onClick = {},
                      colors = ButtonDefaults.buttonColors(containerColor = accent),
                      modifier = Modifier.fillMaxWidth().height(48.dp),
                    ) {
                      Text(ctaLabel, fontWeight = FontWeight.Bold)
                      Spacer(Modifier.width(6.dp))
                      Icon(Icons.Rounded.OpenInNew, contentDescription = null, modifier = Modifier.size(16.dp))
                    }
                  }
                  OutlinedButton(
                    onClick = { showRecheckHint = true },
                    modifier = Modifier
                      .fillMaxWidth()
                      .height(48.dp)
                      .testTag("notice_preview_recheck_button"),
                  ) {
                    Icon(Icons.Rounded.Refresh, contentDescription = null, modifier = Modifier.size(18.dp))
                    Spacer(Modifier.width(6.dp))
                    Text(lStr(R.string.notices_preview_check_again), fontWeight = FontWeight.SemiBold)
                  }
                  if (showRecheckHint) {
                    StatusPill(
                      text = lStr(R.string.notices_preview_recheck_simulated),
                      containerColor = OpsTheme.colors.infoContainer,
                      contentColor = OpsTheme.colors.info,
                    )
                  }
                  Text(
                    lStr(R.string.notices_preview_blocking_recheck_note),
                    style = MaterialTheme.typography.labelSmall,
                    color = OpsTheme.colors.inkMuted,
                    textAlign = TextAlign.Center,
                  )
                  Surface(
                    shape = MaterialTheme.shapes.small,
                    color = OpsTheme.colors.well,
                    modifier = Modifier.fillMaxWidth(),
                  ) {
                    Row(
                      modifier = Modifier.padding(10.dp),
                      horizontalArrangement = Arrangement.spacedBy(8.dp),
                      verticalAlignment = Alignment.CenterVertically,
                    ) {
                      Icon(Icons.Rounded.WifiOff, contentDescription = null, tint = OpsTheme.colors.inkMuted, modifier = Modifier.size(16.dp))
                      Text(
                        lStr(R.string.notices_preview_offline_hint),
                        style = MaterialTheme.typography.labelSmall,
                        color = OpsTheme.colors.inkMuted,
                      )
                    }
                  }
                  Text(
                    lStr(R.string.notices_preview_blocking_hint),
                    style = MaterialTheme.typography.labelSmall,
                    color = accent,
                    textAlign = TextAlign.Center,
                  )
                }
              }
            }
          }
        }

        Text(
          lStr(R.string.notices_preview_main_app_boundary_note),
          style = MaterialTheme.typography.labelSmall,
          color = OpsTheme.colors.inkMuted,
          textAlign = TextAlign.Center,
        )

        OutlinedButton(
          onClick = onDismiss,
          modifier = Modifier
            .fillMaxWidth()
            .height(48.dp)
            .testTag("close_notice_preview_button"),
        ) {
          Text(lStr(R.string.notices_preview_close), fontWeight = FontWeight.Bold)
        }
      }
    }
  }
}
