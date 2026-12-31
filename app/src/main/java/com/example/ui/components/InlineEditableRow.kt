package com.example.ui.components

import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.SizeTransform
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.Check
import androidx.compose.material.icons.rounded.Edit
import androidx.compose.material.icons.rounded.Lock
import androidx.compose.material3.Button
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.Stable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.dp
import com.example.R
import com.example.ui.theme.JetBrainsMonoFontFamily
import com.example.ui.theme.OpsTheme

data class PendingInlineEditSwitch(
  val key: String,
  val initialValue: String,
)

/**
 * Coordinates single-active-editor behavior across a screen/pane so only one
 * Google-Settings-style inline field editor is open at a time, with a discard
 * prompt when switching away from unsaved input.
 */
@Stable
class InlineEditCoordinator {
  var activeKey by mutableStateOf<String?>(null)
    private set

  var tempValue by mutableStateOf("")
    private set

  var initialValue by mutableStateOf("")
    private set

  var pendingSwitch by mutableStateOf<PendingInlineEditSwitch?>(null)
    private set

  val hasUnsavedChanges: Boolean
    get() = activeKey != null && tempValue != initialValue

  fun isEditing(key: String): Boolean = activeKey == key

  fun requestEdit(key: String, currentValue: String) {
    if (activeKey == key) return
    if (hasUnsavedChanges) {
      pendingSwitch = PendingInlineEditSwitch(key = key, initialValue = currentValue)
    } else {
      activeKey = key
      initialValue = currentValue
      tempValue = currentValue
    }
  }

  fun updateTempValue(next: String) {
    tempValue = next
  }

  fun cancel() {
    activeKey = null
    initialValue = ""
    tempValue = ""
  }

  fun commitClose() {
    activeKey = null
    initialValue = ""
    tempValue = ""
  }

  fun confirmSwitch() {
    val target = pendingSwitch ?: return
    pendingSwitch = null
    activeKey = target.key
    initialValue = target.initialValue
    tempValue = target.initialValue
  }

  fun dismissSwitch() {
    pendingSwitch = null
  }
}

@Composable
fun rememberInlineEditCoordinator(resetKey: Any? = null): InlineEditCoordinator {
  val coordinator = remember { InlineEditCoordinator() }
  LaunchedEffect(resetKey) {
    coordinator.cancel()
    coordinator.dismissSwitch()
  }
  return coordinator
}

@Composable
fun InlineEditDiscardSwitchDialog(coordinator: InlineEditCoordinator) {
  if (coordinator.pendingSwitch != null) {
    ConfirmActionDialog(
      title = lStr(R.string.dialog_discard_unsaved_title),
      message = lStr(R.string.dialog_discard_unsaved_msg),
      confirmLabel = lStr(R.string.action_discard),
      isDestructive = true,
      onConfirm = { coordinator.confirmSwitch() },
      onDismiss = { coordinator.dismissSwitch() },
    )
  }
}

/**
 * Google Account / Google Settings style row:
 * - Default & after Save: clean Read-Only text (or "Not set" when empty) + Edit/Add button (48.dp).
 * - Editing: expands smoothly into an inline input with validation + Cancel / Save (to draft).
 */
@Composable
fun InlineEditableRow(
  fieldKey: String,
  label: String,
  rawValue: String,
  coordinator: InlineEditCoordinator,
  modifier: Modifier = Modifier,
  displayValue: String = rawValue,
  supportingText: String? = null,
  technicalKey: String? = null,
  icon: ImageVector? = null,
  isModified: Boolean = false,
  canEdit: Boolean = true,
  isDeprecated: Boolean = false,
  showSuperAdminLock: Boolean = false,
  isMonospace: Boolean = false,
  isRtl: Boolean = false,
  numericOnly: Boolean = false,
  minLines: Int = 1,
  maxLinesReadOnly: Int = 3,
  placeholder: String? = null,
  onValidate: ((String) -> String?)? = null,
  onSaveDraft: (String) -> Unit,
  showDividerBelow: Boolean = true,
  testTagPrefix: String = fieldKey,
) {
  val editing = canEdit && !isDeprecated && coordinator.isEditing(fieldKey)
  val isEmpty = rawValue.isBlank()
  val dir = if (isRtl) LayoutDirection.Rtl else LayoutDirection.Ltr

  val containerHighlight = when {
    editing -> MaterialTheme.colorScheme.primaryContainer.copy(alpha = if (OpsTheme.colors.isDark) 0.24f else 0.22f)
    else -> MaterialTheme.colorScheme.surface.copy(alpha = 0f)
  }
  val borderStroke = if (editing) {
    BorderStroke(1.dp, MaterialTheme.colorScheme.primary.copy(alpha = 0.55f))
  } else {
    null
  }

  Column(modifier = modifier.fillMaxWidth()) {
    Surface(
      shape = RoundedCornerShape(12.dp),
      color = containerHighlight,
      border = borderStroke,
      modifier = Modifier.fillMaxWidth(),
    ) {
      AnimatedContent(
        targetState = editing,
        transitionSpec = {
          (fadeIn(tween(150)) togetherWith fadeOut(tween(100))) using SizeTransform(
            sizeAnimationSpec = { _, _ -> spring(stiffness = Spring.StiffnessMediumLow) },
          )
        },
        label = "inline_edit_$fieldKey",
      ) { isEditMode ->
        if (!isEditMode) {
          // READ-ONLY VIEW
          Row(
            modifier = Modifier
              .fillMaxWidth()
              .padding(horizontal = if (editing) 12.dp else 2.dp, vertical = 10.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(10.dp),
          ) {
            if (icon != null) {
              Surface(
                shape = RoundedCornerShape(10.dp),
                color = if (isEmpty) OpsTheme.colors.well else MaterialTheme.colorScheme.primaryContainer.copy(alpha = if (OpsTheme.colors.isDark) 0.45f else 0.6f),
              ) {
                Icon(
                  imageVector = icon,
                  contentDescription = null,
                  tint = if (isEmpty) OpsTheme.colors.inkMuted else MaterialTheme.colorScheme.primary,
                  modifier = Modifier.padding(8.dp).size(18.dp),
                )
              }
            }

            Column(
              modifier = Modifier.weight(1f),
              verticalArrangement = Arrangement.spacedBy(3.dp),
            ) {
              Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(6.dp),
                modifier = Modifier.fillMaxWidth(),
              ) {
                Text(
                  text = label,
                  style = MaterialTheme.typography.labelLarge,
                  color = OpsTheme.colors.inkMuted,
                  maxLines = 1,
                  overflow = TextOverflow.Ellipsis,
                  modifier = Modifier.weight(1f, fill = false),
                )
                if (isModified) {
                  StatusPill(
                    text = lStr(R.string.status_draft),
                    containerColor = OpsTheme.colors.warningContainer,
                    contentColor = OpsTheme.colors.warning,
                  )
                }
                if (isDeprecated) {
                  StatusPill(
                    text = lStr(R.string.badge_deprecated),
                    containerColor = OpsTheme.colors.well,
                    contentColor = OpsTheme.colors.inkMuted,
                  )
                }
              }

              CompositionLocalProvider(LocalLayoutDirection provides dir) {
                Text(
                  text = if (isEmpty) lStr(R.string.status_not_set) else displayValue,
                  style = MaterialTheme.typography.bodyMedium,
                  fontFamily = if (isMonospace && !isEmpty) JetBrainsMonoFontFamily else null,
                  fontWeight = if (isEmpty) FontWeight.Normal else FontWeight.SemiBold,
                  fontStyle = if (isEmpty) FontStyle.Italic else FontStyle.Normal,
                  color = if (isEmpty) OpsTheme.colors.inkMuted else MaterialTheme.colorScheme.onSurface,
                  maxLines = maxLinesReadOnly,
                  overflow = TextOverflow.Ellipsis,
                )
              }

              if (!technicalKey.isNullOrBlank()) {
                Text(
                  text = technicalKey,
                  fontFamily = JetBrainsMonoFontFamily,
                  style = MaterialTheme.typography.labelSmall,
                  color = OpsTheme.colors.inkMuted,
                  maxLines = 1,
                  overflow = TextOverflow.Ellipsis,
                )
              }

              if (!supportingText.isNullOrBlank()) {
                Text(
                  text = supportingText,
                  style = MaterialTheme.typography.labelSmall,
                  color = OpsTheme.colors.inkMuted,
                )
              }

              if (showSuperAdminLock) {
                SuperAdminLockBadge()
              }
            }

            when {
              isDeprecated -> Unit
              canEdit -> {
                OutlinedButton(
                  onClick = { coordinator.requestEdit(fieldKey, rawValue) },
                  contentPadding = PaddingValues(horizontal = 12.dp, vertical = 0.dp),
                  modifier = Modifier
                    .height(48.dp)
                    .testTag(if (isEmpty) "add_$testTagPrefix" else "edit_$testTagPrefix"),
                ) {
                  Icon(
                    imageVector = if (isEmpty) Icons.Rounded.Add else Icons.Rounded.Edit,
                    contentDescription = lStr(
                      if (isEmpty) R.string.cd_add_field else R.string.cd_edit_field,
                      label,
                    ),
                    modifier = Modifier.size(16.dp),
                  )
                  Spacer(Modifier.width(4.dp))
                  Text(
                    text = lStr(if (isEmpty) R.string.action_add else R.string.action_edit),
                    fontWeight = FontWeight.SemiBold,
                    maxLines = 1,
                  )
                }
              }
              else -> {
                Icon(
                  imageVector = Icons.Rounded.Lock,
                  contentDescription = lStr(R.string.role_read_only_badge),
                  tint = OpsTheme.colors.inkMuted,
                  modifier = Modifier.padding(12.dp).size(18.dp),
                )
              }
            }
          }
        } else {
          // INLINE EDIT VIEW
          val focusRequester = remember { FocusRequester() }
          LaunchedEffect(Unit) {
            runCatching { focusRequester.requestFocus() }
          }
          val temp = coordinator.tempValue
          val validationError = remember(temp, onValidate) {
            onValidate?.invoke(temp)
          }

          Column(
            modifier = Modifier
              .fillMaxWidth()
              .padding(12.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp),
          ) {
            Row(
              modifier = Modifier.fillMaxWidth(),
              horizontalArrangement = Arrangement.SpaceBetween,
              verticalAlignment = Alignment.CenterVertically,
            ) {
              Text(
                text = label,
                style = MaterialTheme.typography.labelLarge,
                fontWeight = FontWeight.Bold,
                color = MaterialTheme.colorScheme.primary,
                modifier = Modifier.weight(1f),
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
              )
              if (!technicalKey.isNullOrBlank()) {
                Text(
                  text = technicalKey,
                  fontFamily = JetBrainsMonoFontFamily,
                  style = MaterialTheme.typography.labelSmall,
                  color = OpsTheme.colors.inkMuted,
                )
              }
            }

            CompositionLocalProvider(LocalLayoutDirection provides dir) {
              OutlinedTextField(
                value = temp,
                onValueChange = { next ->
                  val cleaned = if (numericOnly) next.filter(Char::isDigit) else next
                  coordinator.updateTempValue(cleaned)
                },
                placeholder = placeholder?.let { p -> { Text(p) } },
                isError = validationError != null,
                supportingText = when {
                  validationError != null -> ({
                    Text(validationError, color = OpsTheme.colors.critical)
                  })
                  !supportingText.isNullOrBlank() -> ({
                    Text(supportingText, color = OpsTheme.colors.inkMuted)
                  })
                  else -> null
                },
                singleLine = minLines == 1,
                minLines = minLines,
                keyboardOptions = KeyboardOptions(
                  keyboardType = if (numericOnly) KeyboardType.Number else KeyboardType.Text,
                  imeAction = if (minLines == 1) ImeAction.Done else ImeAction.Default,
                ),
                keyboardActions = KeyboardActions(
                  onDone = {
                    if (validationError == null) {
                      onSaveDraft(temp)
                      coordinator.commitClose()
                    }
                  },
                ),
                modifier = Modifier
                  .fillMaxWidth()
                  .focusRequester(focusRequester)
                  .testTag("input_$testTagPrefix"),
              )
            }

            Row(
              modifier = Modifier.fillMaxWidth(),
              horizontalArrangement = Arrangement.spacedBy(8.dp, Alignment.End),
              verticalAlignment = Alignment.CenterVertically,
            ) {
              OutlinedButton(
                onClick = { coordinator.cancel() },
                modifier = Modifier
                  .height(48.dp)
                  .testTag("cancel_$testTagPrefix"),
              ) {
                Text(lStr(R.string.action_cancel), maxLines = 1)
              }
              Button(
                onClick = {
                  onSaveDraft(temp)
                  coordinator.commitClose()
                },
                enabled = validationError == null,
                modifier = Modifier
                  .height(48.dp)
                  .testTag("save_$testTagPrefix"),
              ) {
                Icon(Icons.Rounded.Check, contentDescription = null, modifier = Modifier.size(16.dp))
                Spacer(Modifier.width(4.dp))
                Text(lStr(R.string.action_save_to_draft), fontWeight = FontWeight.Bold, maxLines = 1)
              }
            }
          }
        }
      }
    }

    if (showDividerBelow) {
      HorizontalDivider(color = OpsTheme.colors.border.copy(alpha = 0.65f))
    }
  }
}

/**
 * Google Settings style read-only row with a custom inline editor slot
 * (used for structured values such as the UTC schedule window picker).
 */
@Composable
fun InlineCustomEditableRow(
  fieldKey: String,
  label: String,
  summaryPrimary: String,
  coordinator: InlineEditCoordinator,
  modifier: Modifier = Modifier,
  summarySecondary: String? = null,
  isEmpty: Boolean = false,
  isModified: Boolean = false,
  canEdit: Boolean = true,
  icon: ImageVector? = null,
  showDividerBelow: Boolean = true,
  testTagPrefix: String = fieldKey,
  onStartEdit: () -> Unit = {},
  onCancelEdit: () -> Unit = {},
  onSaveEdit: () -> Unit = {},
  editContent: @Composable () -> Unit,
) {
  val editing = canEdit && coordinator.isEditing(fieldKey)

  Column(modifier = modifier.fillMaxWidth()) {
    Surface(
      shape = RoundedCornerShape(12.dp),
      color = if (editing) MaterialTheme.colorScheme.primaryContainer.copy(alpha = if (OpsTheme.colors.isDark) 0.22f else 0.18f) else MaterialTheme.colorScheme.surface.copy(alpha = 0f),
      border = if (editing) BorderStroke(1.dp, MaterialTheme.colorScheme.primary.copy(alpha = 0.55f)) else null,
      modifier = Modifier.fillMaxWidth(),
    ) {
      AnimatedContent(
        targetState = editing,
        transitionSpec = {
          (fadeIn(tween(150)) togetherWith fadeOut(tween(100))) using SizeTransform(
            sizeAnimationSpec = { _, _ -> spring(stiffness = Spring.StiffnessMediumLow) },
          )
        },
        label = "inline_custom_$fieldKey",
      ) { isEditMode ->
        if (!isEditMode) {
          Row(
            modifier = Modifier
              .fillMaxWidth()
              .padding(horizontal = 2.dp, vertical = 10.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(10.dp),
          ) {
            if (icon != null) {
              Surface(
                shape = RoundedCornerShape(10.dp),
                color = if (isEmpty) OpsTheme.colors.well else MaterialTheme.colorScheme.primaryContainer.copy(alpha = if (OpsTheme.colors.isDark) 0.45f else 0.6f),
              ) {
                Icon(
                  imageVector = icon,
                  contentDescription = null,
                  tint = if (isEmpty) OpsTheme.colors.inkMuted else MaterialTheme.colorScheme.primary,
                  modifier = Modifier.padding(8.dp).size(18.dp),
                )
              }
            }
            Column(
              modifier = Modifier.weight(1f),
              verticalArrangement = Arrangement.spacedBy(3.dp),
            ) {
              Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(6.dp),
              ) {
                Text(
                  text = label,
                  style = MaterialTheme.typography.labelLarge,
                  color = OpsTheme.colors.inkMuted,
                )
                if (isModified) {
                  StatusPill(
                    text = lStr(R.string.status_draft),
                    containerColor = OpsTheme.colors.warningContainer,
                    contentColor = OpsTheme.colors.warning,
                  )
                }
              }
              Text(
                text = summaryPrimary,
                style = MaterialTheme.typography.bodyMedium,
                fontWeight = if (isEmpty) FontWeight.Normal else FontWeight.SemiBold,
                fontStyle = if (isEmpty) FontStyle.Italic else FontStyle.Normal,
                color = if (isEmpty) OpsTheme.colors.inkMuted else MaterialTheme.colorScheme.onSurface,
              )
              if (!summarySecondary.isNullOrBlank()) {
                Text(
                  text = summarySecondary,
                  fontFamily = JetBrainsMonoFontFamily,
                  style = MaterialTheme.typography.labelSmall,
                  color = OpsTheme.colors.inkMuted,
                )
              }
            }
            if (canEdit) {
              OutlinedButton(
                onClick = {
                  onStartEdit()
                  coordinator.requestEdit(fieldKey, "open")
                },
                contentPadding = PaddingValues(horizontal = 12.dp, vertical = 0.dp),
                modifier = Modifier
                  .height(48.dp)
                  .testTag(if (isEmpty) "add_$testTagPrefix" else "edit_$testTagPrefix"),
              ) {
                Icon(
                  imageVector = if (isEmpty) Icons.Rounded.Add else Icons.Rounded.Edit,
                  contentDescription = lStr(
                    if (isEmpty) R.string.cd_add_field else R.string.cd_edit_field,
                    label,
                  ),
                  modifier = Modifier.size(16.dp),
                )
                Spacer(Modifier.width(4.dp))
                Text(
                  text = lStr(if (isEmpty) R.string.action_add else R.string.action_edit),
                  fontWeight = FontWeight.SemiBold,
                  maxLines = 1,
                )
              }
            }
          }
        } else {
          Column(
            modifier = Modifier
              .fillMaxWidth()
              .padding(12.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp),
          ) {
            Text(
              text = label,
              style = MaterialTheme.typography.labelLarge,
              fontWeight = FontWeight.Bold,
              color = MaterialTheme.colorScheme.primary,
            )
            editContent()
            Row(
              modifier = Modifier.fillMaxWidth(),
              horizontalArrangement = Arrangement.spacedBy(8.dp, Alignment.End),
            ) {
              OutlinedButton(
                onClick = {
                  onCancelEdit()
                  coordinator.cancel()
                },
                modifier = Modifier.height(48.dp).testTag("cancel_$testTagPrefix"),
              ) {
                Text(lStr(R.string.action_cancel), maxLines = 1)
              }
              Button(
                onClick = {
                  onSaveEdit()
                  coordinator.commitClose()
                },
                modifier = Modifier.height(48.dp).testTag("save_$testTagPrefix"),
              ) {
                Icon(Icons.Rounded.Check, contentDescription = null, modifier = Modifier.size(16.dp))
                Spacer(Modifier.width(4.dp))
                Text(lStr(R.string.action_save_to_draft), fontWeight = FontWeight.Bold, maxLines = 1)
              }
            }
          }
        }
      }
    }
    if (showDividerBelow) {
      HorizontalDivider(color = OpsTheme.colors.border.copy(alpha = 0.65f))
    }
  }
}

/**
 * Clean open-section card header for always-visible Google Settings style groups.
 */
@Composable
fun SettingsSectionHeader(
  title: String,
  icon: ImageVector,
  modifier: Modifier = Modifier,
  subtitle: String? = null,
  statusBadge: (@Composable () -> Unit)? = null,
) {
  Row(
    modifier = modifier.fillMaxWidth(),
    verticalAlignment = Alignment.CenterVertically,
    horizontalArrangement = Arrangement.spacedBy(10.dp),
  ) {
    Surface(
      shape = RoundedCornerShape(11.dp),
      color = MaterialTheme.colorScheme.primaryContainer.copy(alpha = if (OpsTheme.colors.isDark) 0.45f else 0.7f),
    ) {
      Icon(
        imageVector = icon,
        contentDescription = null,
        tint = MaterialTheme.colorScheme.primary,
        modifier = Modifier.padding(8.dp).size(18.dp),
      )
    }
    Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
      Text(
        text = title,
        style = MaterialTheme.typography.titleMedium,
        fontWeight = FontWeight.Bold,
        color = MaterialTheme.colorScheme.onSurface,
        maxLines = 1,
        overflow = TextOverflow.Ellipsis,
      )
      if (!subtitle.isNullOrBlank()) {
        Text(
          text = subtitle,
          style = MaterialTheme.typography.bodySmall,
          color = OpsTheme.colors.inkMuted,
          maxLines = 2,
          overflow = TextOverflow.Ellipsis,
        )
      }
    }
    statusBadge?.invoke()
  }
}
