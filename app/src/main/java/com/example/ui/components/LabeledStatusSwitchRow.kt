package com.example.ui.components

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Switch
import androidx.compose.material3.SwitchDefaults
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.stateDescription
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.R
import com.example.ui.theme.JetBrainsMonoFontFamily
import com.example.ui.theme.OpsTheme

/**
 * Shared explicit Enabled / Disabled pill badge used beside every toggle and
 * boolean status indicator in OT Admin so state is unmistakable at a glance.
 * High-risk alert toggles (e.g., Kill-Switch, Full Maintenance, Force Update)
 * render in critical red when Enabled.
 */
@Composable
fun ToggleStatePill(
  isEnabled: Boolean,
  isDangerWhenEnabled: Boolean = false,
  modifier: Modifier = Modifier,
) {
  val label = lStr(if (isEnabled) R.string.status_enabled else R.string.status_disabled)
  val containerColor = when {
    isEnabled && isDangerWhenEnabled -> OpsTheme.colors.criticalContainer
    isEnabled -> OpsTheme.colors.healthyContainer
    else -> OpsTheme.colors.well
  }
  val contentColor = when {
    isEnabled && isDangerWhenEnabled -> OpsTheme.colors.critical
    isEnabled -> OpsTheme.colors.healthy
    else -> OpsTheme.colors.inkMuted
  }
  StatusPill(
    text = label,
    containerColor = containerColor,
    contentColor = contentColor,
    modifier = modifier,
  )
}

/**
 * Unified toggle row used across Controls, Releases, Settings, and App Lock:
 * - Shows clear title + explicit [Enabled] / [Disabled] pill badge.
 * - Shows optional monospace technical key.
 * - Shows dynamic 1-line effect subtitle describing what the current state DOES.
 * - Shows optional Super Admin lock badge when restricted.
 * - Exposes TalkBack `stateDescription` matching the exact Enabled / Disabled badge.
 */
@Composable
fun LabeledStatusSwitchRow(
  label: String,
  checked: Boolean,
  onCheckedChange: (Boolean) -> Unit,
  modifier: Modifier = Modifier,
  keyName: String? = null,
  effectWhenEnabled: String? = null,
  effectWhenDisabled: String? = null,
  staticSubtitle: String? = null,
  icon: ImageVector? = null,
  enabled: Boolean = true,
  isDangerWhenEnabled: Boolean = false,
  showSuperAdminLock: Boolean = false,
  testTag: String? = null,
) {
  val stateText = lStr(if (checked) R.string.status_enabled else R.string.status_disabled)
  val activeEffect = staticSubtitle ?: if (checked) effectWhenEnabled else effectWhenDisabled
  val effectColor = when {
    checked && isDangerWhenEnabled -> OpsTheme.colors.critical
    checked -> OpsTheme.colors.healthy
    else -> OpsTheme.colors.inkMuted
  }

  Row(
    modifier = modifier
      .fillMaxWidth()
      .padding(vertical = 2.dp),
    horizontalArrangement = Arrangement.spacedBy(10.dp),
    verticalAlignment = Alignment.CenterVertically,
  ) {
    if (icon != null) {
      Icon(
        imageVector = icon,
        contentDescription = null,
        tint = if (checked && isDangerWhenEnabled) OpsTheme.colors.critical else MaterialTheme.colorScheme.primary,
        modifier = Modifier.size(20.dp),
      )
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
          style = MaterialTheme.typography.bodyMedium,
          fontWeight = FontWeight.SemiBold,
          color = MaterialTheme.colorScheme.onSurface,
          maxLines = 2,
          overflow = TextOverflow.Ellipsis,
          modifier = Modifier.weight(1f, fill = false),
        )
        ToggleStatePill(
          isEnabled = checked,
          isDangerWhenEnabled = isDangerWhenEnabled,
        )
      }

      if (!activeEffect.isNullOrBlank()) {
        Text(
          text = activeEffect,
          style = MaterialTheme.typography.bodySmall,
          fontWeight = if (checked && isDangerWhenEnabled) FontWeight.Medium else FontWeight.Normal,
          color = effectColor,
        )
      }

      if (!keyName.isNullOrBlank()) {
        Text(
          text = keyName,
          fontFamily = JetBrainsMonoFontFamily,
          style = MaterialTheme.typography.labelSmall,
          color = OpsTheme.colors.inkMuted,
          maxLines = 1,
          overflow = TextOverflow.Ellipsis,
        )
      }

      if (showSuperAdminLock) {
        SuperAdminLockBadge()
      }
    }

    val switchColors = if (isDangerWhenEnabled) {
      SwitchDefaults.colors(
        checkedTrackColor = OpsTheme.colors.critical,
        checkedThumbColor = MaterialTheme.colorScheme.onPrimary,
      )
    } else {
      SwitchDefaults.colors()
    }

    Switch(
      checked = checked,
      enabled = enabled,
      onCheckedChange = onCheckedChange,
      colors = switchColors,
      modifier = Modifier
        .semantics { stateDescription = stateText }
        .let { if (testTag != null) it.testTag(testTag) else it },
    )
  }
}
