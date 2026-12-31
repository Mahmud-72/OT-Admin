package com.example.ui.components

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.ToggleOff
import androidx.compose.material.icons.rounded.ToggleOn
import androidx.compose.material.icons.rounded.WarningAmber
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Checkbox
import androidx.compose.material3.CheckboxDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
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
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.example.R
import com.example.ui.theme.JetBrainsMonoFontFamily
import com.example.ui.theme.OpsTheme

enum class SwitchRiskLevel {
  STANDARD,
  HIGH_RISK,
}

data class SwitchConfirmRequest(
  val keyName: String,
  val title: String,
  val newValue: Boolean,
  val impactMessage: String,
  val riskLevel: SwitchRiskLevel = SwitchRiskLevel.STANDARD,
  val confirmLabel: String? = null,
  val onConfirm: () -> Unit,
)

/**
 * Unified confirmation dialog for every On/Off switch in OT Admin.
 * High-risk transitions display a critical warning and require explicit acknowledgement
 * before enabling the Confirm button.
 */
@Composable
fun SwitchConfirmDialog(
  request: SwitchConfirmRequest,
  onDismiss: () -> Unit,
) {
  val isHighRisk = request.riskLevel == SwitchRiskLevel.HIGH_RISK
  var acknowledged by remember(request) { mutableStateOf(!isHighRisk) }
  var submitted by remember(request) { mutableStateOf(false) }

  val oldLabel = lStr(if (!request.newValue) R.string.status_enabled else R.string.status_disabled)
  val newLabel = lStr(if (request.newValue) R.string.status_enabled else R.string.status_disabled)
  val titleRes = when {
    isHighRisk && request.newValue -> R.string.switch_confirm_high_risk_title_on
    isHighRisk && !request.newValue -> R.string.switch_confirm_high_risk_title_off
    request.newValue -> R.string.switch_confirm_title_on
    else -> R.string.switch_confirm_title_off
  }
  val defaultConfirmRes = if (request.newValue) R.string.switch_confirm_btn_on else R.string.switch_confirm_btn_off
  val accent = if (isHighRisk) OpsTheme.colors.critical else MaterialTheme.colorScheme.primary
  val container = if (isHighRisk) OpsTheme.colors.criticalContainer else MaterialTheme.colorScheme.primaryContainer

  AlertDialog(
    onDismissRequest = onDismiss,
    shape = MaterialTheme.shapes.extraLarge,
    containerColor = MaterialTheme.colorScheme.surface,
    tonalElevation = 0.dp,
    modifier = Modifier.testTag("switch_confirm_dialog"),
    icon = {
      Surface(shape = CircleShape, color = container, border = BorderStroke(1.dp, accent.copy(alpha = 0.28f))) {
        Icon(
          imageVector = when {
            isHighRisk -> Icons.Rounded.WarningAmber
            request.newValue -> Icons.Rounded.ToggleOn
            else -> Icons.Rounded.ToggleOff
          },
          contentDescription = null,
          tint = accent,
          modifier = Modifier.padding(10.dp).size(26.dp),
        )
      }
    },
    title = {
      Text(
        text = lStr(titleRes, request.title),
        style = MaterialTheme.typography.titleLarge,
        fontWeight = FontWeight.Bold,
      )
    },
    text = {
      Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
        if (request.keyName.isNotBlank()) {
          Text(
            text = request.keyName,
            fontFamily = JetBrainsMonoFontFamily,
            style = MaterialTheme.typography.labelSmall,
            color = OpsTheme.colors.inkMuted,
          )
        }

        Surface(
          shape = MaterialTheme.shapes.small,
          color = container,
          border = BorderStroke(1.dp, accent.copy(alpha = 0.35f)),
          modifier = Modifier.fillMaxWidth(),
        ) {
          Text(
            text = lStr(R.string.switch_confirm_transition, oldLabel, newLabel),
            style = MaterialTheme.typography.labelLarge,
            fontWeight = FontWeight.Bold,
            color = accent,
            modifier = Modifier.padding(horizontal = 12.dp, vertical = 8.dp),
          )
        }

        Text(
          text = request.impactMessage,
          style = MaterialTheme.typography.bodyMedium,
        )

        if (isHighRisk) {
          Surface(
            shape = MaterialTheme.shapes.small,
            color = OpsTheme.colors.criticalContainer.copy(alpha = 0.6f),
            border = BorderStroke(1.dp, OpsTheme.colors.critical.copy(alpha = 0.35f)),
            modifier = Modifier
              .fillMaxWidth()
              .heightIn(min = 48.dp)
              .clickable { acknowledged = !acknowledged }
              .testTag("switch_confirm_ack_checkbox"),
          ) {
            Row(
              modifier = Modifier.padding(horizontal = 6.dp, vertical = 4.dp),
              verticalAlignment = Alignment.CenterVertically,
            ) {
              Checkbox(
                checked = acknowledged,
                onCheckedChange = { acknowledged = it },
                colors = CheckboxDefaults.colors(checkedColor = OpsTheme.colors.critical),
              )
              Text(
                text = lStr(R.string.switch_confirm_ack_checkbox),
                style = MaterialTheme.typography.bodySmall,
                fontWeight = FontWeight.SemiBold,
                color = OpsTheme.colors.critical,
              )
            }
          }
        }
      }
    },
    confirmButton = {
      Button(
        onClick = {
          if (!submitted && acknowledged) {
            submitted = true
            val action = request.onConfirm
            onDismiss()
            action()
          }
        },
        enabled = acknowledged && !submitted,
        colors = if (isHighRisk) {
          ButtonDefaults.buttonColors(containerColor = OpsTheme.colors.critical)
        } else {
          ButtonDefaults.buttonColors()
        },
        modifier = Modifier
          .heightIn(min = 48.dp)
          .testTag("switch_confirm_button"),
      ) {
        Text(
          text = request.confirmLabel ?: lStr(defaultConfirmRes),
          fontWeight = FontWeight.SemiBold,
        )
      }
    },
    dismissButton = {
      TextButton(
        onClick = onDismiss,
        modifier = Modifier
          .heightIn(min = 48.dp)
          .testTag("switch_cancel_button"),
      ) {
        Text(lStr(R.string.action_cancel))
      }
    },
  )
}
