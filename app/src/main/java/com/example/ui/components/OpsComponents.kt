package com.example.ui.components

import android.content.ClipData
import android.content.ClipboardManager
import android.content.Context
import android.content.Intent
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.ContentCopy
import androidx.compose.material.icons.rounded.ErrorOutline
import androidx.compose.material.icons.rounded.Info
import androidx.compose.material.icons.rounded.Lock
import androidx.compose.material.icons.rounded.Share
import androidx.compose.material.icons.rounded.WarningAmber
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.annotation.StringRes
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.R
import com.example.core.AdminConstants
import com.example.core.AppLocaleHelper
import com.example.core.DisplaySanitizer
import com.example.core.SupportedLanguage
import com.example.ui.theme.JetBrainsMonoFontFamily
import com.example.ui.theme.OpsTheme
import com.example.ui.viewmodel.PendingPublishDiff

/**
 * Resolves a string resource against the live localized [LocalContext] while formatting
 * placeholders strictly with [java.util.Locale.US] so numerals always render as 0–9.
 */
@Composable
fun lStr(@StringRes id: Int, vararg args: Any): String {
  val res = LocalContext.current.resources
  LocalConfiguration.current
  return AppLocaleHelper.formatLocalized(res, id, *args)
}

fun copyToClipboard(context: Context, label: String, text: String) {
  val cm = context.getSystemService(Context.CLIPBOARD_SERVICE) as ClipboardManager
  cm.setPrimaryClip(ClipData.newPlainText(label, text))
}

fun sharePlainText(context: Context, title: String, content: String) {
  val send = Intent(Intent.ACTION_SEND).apply {
    type = "text/plain"
    putExtra(Intent.EXTRA_SUBJECT, title)
    putExtra(Intent.EXTRA_TEXT, content)
  }
  context.startActivity(Intent.createChooser(send, title))
}

@Composable
fun OpsCard(
  modifier: Modifier = Modifier,
  borderColor: Color? = null,
  content: @Composable ColumnScope.() -> Unit,
) {
  val isDark = OpsTheme.colors.isDark
  val cardModifier = if (isDark) {
    modifier.fillMaxWidth()
  } else {
    modifier
      .fillMaxWidth()
      .shadow(
        elevation = 4.dp,
        shape = MaterialTheme.shapes.large,
        ambientColor = Color.Black.copy(alpha = 0.04f),
        spotColor = MaterialTheme.colorScheme.primary.copy(alpha = 0.05f),
      )
  }
  Surface(
    modifier = cardModifier,
    shape = MaterialTheme.shapes.large,
    color = MaterialTheme.colorScheme.surface,
    tonalElevation = if (isDark) 1.dp else 0.dp,
    border = BorderStroke(1.dp, borderColor ?: OpsTheme.colors.border),
  ) {
    Column(
      modifier = Modifier.padding(18.dp),
      verticalArrangement = Arrangement.spacedBy(12.dp),
      content = content,
    )
  }
}

@Composable
fun HeroGradientCard(
  modifier: Modifier = Modifier,
  content: @Composable ColumnScope.() -> Unit,
) {
  val isDark = OpsTheme.colors.isDark
  val cardShape = MaterialTheme.shapes.extraLarge
  val outerModifier = if (isDark) {
    modifier.fillMaxWidth()
  } else {
    modifier
      .fillMaxWidth()
      .shadow(
        elevation = 8.dp,
        shape = cardShape,
        ambientColor = MaterialTheme.colorScheme.primary.copy(alpha = 0.08f),
        spotColor = MaterialTheme.colorScheme.primary.copy(alpha = 0.10f),
      )
  }
  Surface(
    modifier = outerModifier,
    shape = cardShape,
    color = Color.Transparent,
    border = BorderStroke(1.dp, OpsTheme.colors.heroBorder),
  ) {
    Box(
      modifier = Modifier
        .fillMaxWidth()
        .background(
          brush = Brush.linearGradient(
            colors = listOf(OpsTheme.colors.heroStart, OpsTheme.colors.heroEnd),
          ),
        ),
    ) {
      Column(
        modifier = Modifier.padding(20.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp),
        content = content,
      )
    }
  }
}

@Composable
fun StatusPill(
  text: String,
  containerColor: Color,
  contentColor: Color,
  icon: ImageVector? = null,
  modifier: Modifier = Modifier,
) {
  Surface(
    modifier = modifier,
    shape = RoundedCornerShape(999.dp),
    color = containerColor,
    border = BorderStroke(1.dp, contentColor.copy(alpha = if (OpsTheme.colors.isDark) 0.28f else 0.18f)),
  ) {
    Row(
      modifier = Modifier.padding(horizontal = 10.dp, vertical = 5.dp),
      verticalAlignment = Alignment.CenterVertically,
      horizontalArrangement = Arrangement.spacedBy(5.dp),
    ) {
      if (icon != null) {
        Icon(icon, contentDescription = null, tint = contentColor, modifier = Modifier.size(14.dp))
      }
      Text(
        text = text,
        style = MaterialTheme.typography.labelMedium,
        fontWeight = FontWeight.SemiBold,
        color = contentColor,
        maxLines = 1,
        overflow = TextOverflow.Ellipsis,
      )
    }
  }
}

@Composable
fun ReservedBadge(
  label: String? = null,
  modifier: Modifier = Modifier,
) {
  StatusPill(
    text = label ?: lStr(R.string.badge_future_hook),
    containerColor = OpsTheme.colors.hookContainer,
    contentColor = OpsTheme.colors.hook,
    icon = Icons.Rounded.Info,
    modifier = modifier,
  )
}

@Composable
fun FutureHookBadge(modifier: Modifier = Modifier) {
  ReservedBadge(modifier = modifier)
}

@Composable
fun LiveBadge(
  label: String? = null,
  modifier: Modifier = Modifier,
) {
  StatusPill(
    text = label ?: lStr(R.string.badge_live_default, AdminConstants.CURRENT_VERSION_NAME, AdminConstants.CURRENT_VERSION_CODE),
    containerColor = OpsTheme.colors.healthyContainer,
    contentColor = OpsTheme.colors.healthy,
    icon = Icons.Rounded.CheckCircle,
    modifier = modifier,
  )
}

@Composable
fun WarningBanner(
  message: String,
  isCritical: Boolean = false,
  modifier: Modifier = Modifier,
) {
  val bg = if (isCritical) OpsTheme.colors.criticalContainer else OpsTheme.colors.warningContainer
  val fg = if (isCritical) OpsTheme.colors.critical else OpsTheme.colors.warning
  Surface(
    modifier = modifier.fillMaxWidth(),
    shape = MaterialTheme.shapes.medium,
    color = bg,
    border = BorderStroke(1.dp, fg.copy(alpha = 0.3f)),
  ) {
    Row(
      modifier = Modifier.padding(12.dp),
      verticalAlignment = Alignment.Top,
      horizontalArrangement = Arrangement.spacedBy(10.dp),
    ) {
      Icon(
        imageVector = if (isCritical) Icons.Rounded.ErrorOutline else Icons.Rounded.WarningAmber,
        contentDescription = null,
        tint = fg,
        modifier = Modifier.size(20.dp),
      )
      Text(
        text = message,
        style = MaterialTheme.typography.bodySmall,
        fontWeight = FontWeight.Medium,
        color = fg,
      )
    }
  }
}

@Composable
fun LanguageSelectorRow(
  selected: SupportedLanguage,
  onSelect: (SupportedLanguage) -> Unit,
  modifier: Modifier = Modifier,
) {
  Row(
    modifier = modifier
      .fillMaxWidth()
      .horizontalScroll(rememberScrollState()),
    horizontalArrangement = Arrangement.spacedBy(8.dp),
  ) {
    SupportedLanguage.entries.forEach { lang ->
      val isSelected = lang == selected
      FilterChip(
        selected = isSelected,
        onClick = { onSelect(lang) },
        leadingIcon = if (isSelected) {
          {
            Icon(
              Icons.Rounded.CheckCircle,
              contentDescription = null,
              modifier = Modifier.size(16.dp),
              tint = MaterialTheme.colorScheme.onPrimary,
            )
          }
        } else null,
        label = {
          Text(
            text = if (lang.isRtl) "${lang.nativeLabel} · RTL" else "${lang.tag.uppercase()} · ${lang.nativeLabel}",
            style = MaterialTheme.typography.labelLarge,
            fontWeight = if (isSelected) FontWeight.Bold else FontWeight.Medium,
          )
        },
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
        modifier = Modifier.testTag("lang_chip_${lang.tag}"),
      )
    }
  }
}

@Composable
fun ConfirmActionDialog(
  title: String,
  message: String,
  confirmLabel: String? = null,
  dismissLabel: String? = null,
  isDestructive: Boolean = false,
  onConfirm: () -> Unit,
  onDismiss: () -> Unit,
) {
  val accent = if (isDestructive) OpsTheme.colors.critical else MaterialTheme.colorScheme.primary
  val accentBg = if (isDestructive) OpsTheme.colors.criticalContainer else MaterialTheme.colorScheme.primaryContainer
  AlertDialog(
    onDismissRequest = onDismiss,
    shape = MaterialTheme.shapes.extraLarge,
    containerColor = MaterialTheme.colorScheme.surface,
    tonalElevation = 0.dp,
    icon = {
      Surface(shape = CircleShape, color = accentBg, border = BorderStroke(1.dp, accent.copy(alpha = 0.25f))) {
        Icon(
          imageVector = if (isDestructive) Icons.Rounded.WarningAmber else Icons.Rounded.Info,
          contentDescription = null,
          tint = accent,
          modifier = Modifier.padding(10.dp).size(24.dp),
        )
      }
    },
    title = { Text(title, style = MaterialTheme.typography.titleLarge, fontWeight = FontWeight.Bold) },
    text = { Text(message, style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant) },
    confirmButton = {
      Button(
        onClick = {
          onDismiss()
          onConfirm()
        },
        colors = if (isDestructive) {
          ButtonDefaults.buttonColors(containerColor = OpsTheme.colors.critical)
        } else {
          ButtonDefaults.buttonColors()
        },
        modifier = Modifier.testTag("confirm_action_button"),
      ) { Text(confirmLabel ?: lStr(R.string.action_confirm), fontWeight = FontWeight.SemiBold) }
    },
    dismissButton = {
      TextButton(onClick = onDismiss, modifier = Modifier.testTag("cancel_action_button")) {
        Text(dismissLabel ?: lStr(R.string.action_cancel))
      }
    },
  )
}

@Composable
fun DiffConfirmDialog(
  pending: PendingPublishDiff,
  isSaving: Boolean,
  onDismiss: () -> Unit,
  onConfirm: () -> Unit,
) {
  val requiredWord = pending.requireTypedKeyword?.trim().orEmpty()
  var typedConfirmation by remember(pending.title, pending.targetPath, requiredWord) { mutableStateOf("") }
  val keywordSatisfied = requiredWord.isEmpty() || typedConfirmation.trim() == requiredWord

  val iconTint = if (pending.isHighRisk) OpsTheme.colors.critical else MaterialTheme.colorScheme.primary
  val iconBg = if (pending.isHighRisk) OpsTheme.colors.criticalContainer else MaterialTheme.colorScheme.primaryContainer
  AlertDialog(
    onDismissRequest = { if (!isSaving) onDismiss() },
    shape = MaterialTheme.shapes.extraLarge,
    containerColor = MaterialTheme.colorScheme.surface,
    tonalElevation = 0.dp,
    icon = {
      Surface(shape = CircleShape, color = iconBg, border = BorderStroke(1.dp, iconTint.copy(alpha = 0.25f))) {
        Icon(
          imageVector = if (pending.isHighRisk) Icons.Rounded.WarningAmber else Icons.Rounded.Lock,
          contentDescription = null,
          tint = iconTint,
          modifier = Modifier.padding(10.dp).size(24.dp),
        )
      }
    },
    title = { Text(pending.title, style = MaterialTheme.typography.titleLarge, fontWeight = FontWeight.Bold) },
    text = {
      Column(
        modifier = Modifier
          .fillMaxWidth()
          .heightIn(max = 400.dp)
          .verticalScroll(rememberScrollState()),
        verticalArrangement = Arrangement.spacedBy(10.dp),
      ) {
        Text(
          text = lStr(R.string.diff_target_prefix, lStr(DisplaySanitizer.friendlySectionRes(pending.targetPath))),
          style = MaterialTheme.typography.labelMedium,
          color = OpsTheme.colors.inkMuted,
        )
        if (!pending.riskWarning.isNullOrBlank()) {
          WarningBanner(message = pending.riskWarning, isCritical = true)
        }
        Text(
          text = lStr(R.string.diff_summary_count, pending.diffs.size),
          style = MaterialTheme.typography.bodySmall,
          color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
        Surface(
          shape = MaterialTheme.shapes.small,
          color = OpsTheme.colors.well,
          border = BorderStroke(1.dp, OpsTheme.colors.border),
        ) {
          val emptyText = lStr(R.string.diff_empty_value)
          Column(modifier = Modifier.padding(10.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
            pending.diffs.forEachIndexed { idx, d ->
              Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
                Text(
                  text = d.field,
                  fontFamily = JetBrainsMonoFontFamily,
                  style = MaterialTheme.typography.labelMedium,
                  fontWeight = FontWeight.SemiBold,
                  color = MaterialTheme.colorScheme.onSurface,
                )
                Text(
                  text = "− ${d.oldValue.ifBlank { emptyText }}",
                  fontFamily = JetBrainsMonoFontFamily,
                  style = MaterialTheme.typography.labelSmall,
                  color = OpsTheme.colors.critical,
                )
                Text(
                  text = "+ ${d.newValue.ifBlank { emptyText }}",
                  fontFamily = JetBrainsMonoFontFamily,
                  style = MaterialTheme.typography.labelSmall,
                  color = OpsTheme.colors.healthy,
                )
              }
              if (idx < pending.diffs.lastIndex) HorizontalDivider(color = OpsTheme.colors.border)
            }
          }
        }
        if (requiredWord.isNotEmpty()) {
          OutlinedTextField(
            value = typedConfirmation,
            onValueChange = { typedConfirmation = it },
            label = { Text(lStr(R.string.diff_type_to_confirm, requiredWord)) },
            singleLine = true,
            modifier = Modifier
              .fillMaxWidth()
              .testTag("diff_typed_confirm_input"),
          )
        }
      }
    },
    confirmButton = {
      Button(
        onClick = onConfirm,
        enabled = !isSaving && keywordSatisfied,
        colors = if (pending.isHighRisk) {
          ButtonDefaults.buttonColors(containerColor = OpsTheme.colors.critical)
        } else {
          ButtonDefaults.buttonColors()
        },
        modifier = Modifier.testTag("diff_confirm_publish_button"),
      ) {
        if (isSaving) {
          CircularProgressIndicator(modifier = Modifier.size(16.dp), strokeWidth = 2.dp, color = MaterialTheme.colorScheme.onPrimary)
          Spacer(Modifier.width(8.dp))
        }
        Text(lStr(R.string.action_confirm_publish))
      }
    },
    dismissButton = {
      TextButton(onClick = onDismiss, enabled = !isSaving) {
        Text(lStr(R.string.action_cancel))
      }
    },
  )
}

@Composable
fun JsonModalDialog(
  title: String,
  jsonContent: String,
  onCopy: () -> Unit,
  onShare: () -> Unit,
  onDismiss: () -> Unit,
) {
  AlertDialog(
    onDismissRequest = onDismiss,
    shape = MaterialTheme.shapes.extraLarge,
    containerColor = MaterialTheme.colorScheme.surface,
    tonalElevation = 0.dp,
    title = { Text(title, style = MaterialTheme.typography.titleLarge, fontWeight = FontWeight.Bold) },
    text = {
      Surface(
        modifier = Modifier
          .fillMaxWidth()
          .heightIn(max = 360.dp),
        shape = MaterialTheme.shapes.small,
        color = OpsTheme.colors.well,
        border = BorderStroke(1.dp, OpsTheme.colors.border),
      ) {
        Text(
          text = jsonContent,
          fontFamily = JetBrainsMonoFontFamily,
          style = MaterialTheme.typography.labelSmall,
          modifier = Modifier
            .padding(12.dp)
            .verticalScroll(rememberScrollState()),
        )
      }
    },
    confirmButton = {
      Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
        OutlinedButton(onClick = onShare) {
          Icon(Icons.Rounded.Share, contentDescription = null, modifier = Modifier.size(16.dp))
          Spacer(Modifier.width(6.dp))
          Text(lStr(R.string.action_share))
        }
        Button(onClick = onCopy) {
          Icon(Icons.Rounded.ContentCopy, contentDescription = null, modifier = Modifier.size(16.dp))
          Spacer(Modifier.width(6.dp))
          Text(lStr(R.string.action_copy))
        }
      }
    },
    dismissButton = {
      TextButton(onClick = onDismiss) { Text(lStr(R.string.action_close)) }
    },
  )
}

@Composable
fun EmptyStatePanel(
  icon: ImageVector,
  title: String,
  subtitle: String,
  actionLabel: String? = null,
  onAction: (() -> Unit)? = null,
) {
  Column(
    modifier = Modifier
      .fillMaxWidth()
      .padding(vertical = 28.dp, horizontal = 16.dp),
    horizontalAlignment = Alignment.CenterHorizontally,
    verticalArrangement = Arrangement.spacedBy(8.dp),
  ) {
    Surface(
      shape = CircleShape,
      color = OpsTheme.colors.well,
      border = BorderStroke(1.dp, OpsTheme.colors.border),
      modifier = Modifier.size(56.dp),
    ) {
      Box(contentAlignment = Alignment.Center) {
        Icon(icon, contentDescription = null, tint = MaterialTheme.colorScheme.primary.copy(alpha = 0.85f), modifier = Modifier.size(26.dp))
      }
    }
    Text(title, style = MaterialTheme.typography.titleMedium, color = MaterialTheme.colorScheme.onSurface)
    Text(subtitle, style = MaterialTheme.typography.bodySmall, color = OpsTheme.colors.inkMuted)
    if (actionLabel != null && onAction != null) {
      Spacer(Modifier.height(4.dp))
      OutlinedButton(onClick = onAction) { Text(actionLabel) }
    }
  }
}
