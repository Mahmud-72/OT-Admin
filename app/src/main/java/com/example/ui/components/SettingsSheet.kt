package com.example.ui.components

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
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.Logout
import androidx.compose.material.icons.rounded.DeleteSweep
import androidx.compose.material.icons.rounded.Fingerprint
import androidx.compose.material.icons.rounded.Lock
import androidx.compose.material.icons.rounded.Palette
import androidx.compose.material.icons.rounded.Security
import androidx.compose.material.icons.rounded.Storage
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.SegmentedButton
import androidx.compose.material3.SegmentedButtonDefaults
import androidx.compose.material3.SingleChoiceSegmentedButtonRow
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.example.core.AdminConstants
import com.example.model.AppLockConfig
import com.example.model.SparkQuotaState
import com.example.security.BiometricUnlockHelper
import com.example.ui.theme.JetBrainsMonoFontFamily
import com.example.ui.theme.OpsTheme
import com.example.ui.theme.ThemeMode

private enum class SettingsConfirmAction {
  SIGN_OUT,
  CLEAR_CACHE,
  UNLOCK_WRITE_MODE,
  DISABLE_APP_LOCK,
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun SettingsAndQuotaSheet(
  themeMode: ThemeMode,
  cacheTtlMinutes: Int,
  safeModeEnabled: Boolean,
  deviceLockEnabled: Boolean,
  appLockConfig: AppLockConfig,
  quota: SparkQuotaState,
  onSelectTheme: (ThemeMode) -> Unit,
  onSelectTtl: (Int) -> Unit,
  onToggleSafeMode: (Boolean) -> Unit,
  onToggleDeviceLock: (Boolean) -> Unit,
  onOpenPinSetup: () -> Unit,
  onToggleBiometric: (Boolean) -> Unit,
  onDisableAppLock: () -> Unit,
  onLockNow: () -> Unit,
  onClearCache: () -> Unit,
  onSignOut: () -> Unit,
  onDismiss: () -> Unit,
) {
  var pendingConfirm by remember { mutableStateOf<SettingsConfirmAction?>(null) }

  ModalBottomSheet(onDismissRequest = onDismiss) {
    Column(
      modifier = Modifier
        .fillMaxWidth()
        .verticalScroll(rememberScrollState())
        .padding(horizontal = 20.dp)
        .padding(bottom = 28.dp),
      verticalArrangement = Arrangement.spacedBy(14.dp),
    ) {
      Column {
        Text("Settings & Security", style = MaterialTheme.typography.headlineSmall, fontWeight = FontWeight.Bold)
        Text("Manage App Lock, appearance, cache, and session safety.", style = MaterialTheme.typography.bodySmall, color = OpsTheme.colors.inkMuted)
      }

      // 1. Security & App Lock Group
      OpsCard {
        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
          Icon(Icons.Rounded.Security, contentDescription = null, tint = MaterialTheme.colorScheme.primary, modifier = Modifier.size(18.dp))
          Text("Security & App Lock", style = MaterialTheme.typography.titleMedium)
        }

        Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
          Column(modifier = Modifier.weight(1f)) {
            Text("PIN App Lock", style = MaterialTheme.typography.titleSmall)
            Text(
              if (appLockConfig.lockEnabled) "Active (${appLockConfig.pinLength}-digit · Auto-locks after 1m)" else "Protect console with a 4 or 6 digit PIN",
              style = MaterialTheme.typography.bodySmall,
              color = OpsTheme.colors.inkMuted,
            )
          }
          StatusPill(
            text = if (appLockConfig.lockEnabled) "ON" else "OFF",
            containerColor = if (appLockConfig.lockEnabled) OpsTheme.colors.healthyContainer else OpsTheme.colors.well,
            contentColor = if (appLockConfig.lockEnabled) OpsTheme.colors.healthy else OpsTheme.colors.inkMuted,
          )
        }

        Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
          OutlinedButton(onClick = onOpenPinSetup, modifier = Modifier.weight(1f).height(48.dp)) {
            Icon(Icons.Rounded.Lock, contentDescription = null, modifier = Modifier.size(16.dp))
            Spacer(Modifier.width(6.dp))
            Text(if (appLockConfig.lockEnabled) "Change PIN" else "Set PIN")
          }
          if (appLockConfig.lockEnabled) {
            OutlinedButton(
              onClick = { pendingConfirm = SettingsConfirmAction.DISABLE_APP_LOCK },
              colors = ButtonDefaults.outlinedButtonColors(contentColor = OpsTheme.colors.critical),
              modifier = Modifier.weight(1f).height(48.dp),
            ) {
              Text("Disable Lock")
            }
          }
        }

        if (appLockConfig.lockEnabled) {
          OutlinedButton(
            onClick = {
              onDismiss()
              onLockNow()
            },
            modifier = Modifier.fillMaxWidth().height(48.dp),
          ) {
            Icon(Icons.Rounded.Lock, contentDescription = null, modifier = Modifier.size(16.dp))
            Spacer(Modifier.width(6.dp))
            Text("Lock Console Now")
          }
        }

        if (BiometricUnlockHelper.canUseBiometricPrompt() && appLockConfig.lockEnabled) {
          Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
            Row(modifier = Modifier.weight(1f), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
              Icon(Icons.Rounded.Fingerprint, contentDescription = null, tint = MaterialTheme.colorScheme.primary, modifier = Modifier.size(20.dp))
              Column {
                Text("Fingerprint / Biometric", style = MaterialTheme.typography.titleSmall)
                Text("Unlock instantly with device biometrics.", style = MaterialTheme.typography.bodySmall, color = OpsTheme.colors.inkMuted)
              }
            }
            Switch(checked = appLockConfig.biometricEnabled, onCheckedChange = onToggleBiometric)
          }
        }

        Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
          Column(modifier = Modifier.weight(1f)) {
            Text("Safe Mode (Read-Only)", style = MaterialTheme.typography.titleSmall)
            Text("Blocks all writes until you confirm unlocking.", style = MaterialTheme.typography.bodySmall, color = OpsTheme.colors.inkMuted)
          }
          Switch(
            checked = safeModeEnabled,
            onCheckedChange = { wantSafe ->
              if (!wantSafe && safeModeEnabled) {
                pendingConfirm = SettingsConfirmAction.UNLOCK_WRITE_MODE
              } else {
                onToggleSafeMode(wantSafe)
              }
            },
          )
        }

        Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
          Column(modifier = Modifier.weight(1f)) {
            Text("Device Lock on High-Risk Saves", style = MaterialTheme.typography.titleSmall)
            Text("Confirm PIN/Fingerprint before force_update or kill-switch.", style = MaterialTheme.typography.bodySmall, color = OpsTheme.colors.inkMuted)
          }
          Switch(checked = deviceLockEnabled, onCheckedChange = onToggleDeviceLock)
        }
      }

      // 2. Appearance Group
      OpsCard {
        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
          Icon(Icons.Rounded.Palette, contentDescription = null, tint = MaterialTheme.colorScheme.primary, modifier = Modifier.size(18.dp))
          Text("Appearance", style = MaterialTheme.typography.titleMedium)
        }
        val modes = ThemeMode.entries
        SingleChoiceSegmentedButtonRow(modifier = Modifier.fillMaxWidth()) {
          modes.forEachIndexed { idx, mode ->
            val selected = themeMode == mode
            SegmentedButton(
              selected = selected,
              onClick = { onSelectTheme(mode) },
              shape = SegmentedButtonDefaults.itemShape(idx, modes.size),
              colors = SegmentedButtonDefaults.colors(
                activeContainerColor = MaterialTheme.colorScheme.primary,
                activeContentColor = MaterialTheme.colorScheme.onPrimary,
              ),
            ) { Text(mode.name.lowercase().replaceFirstChar { it.uppercase() }, fontWeight = if (selected) FontWeight.Bold else FontWeight.Medium) }
          }
        }
      }

      // 3. Read-Saver & Spark Quota Group
      OpsCard {
        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
          Icon(Icons.Rounded.Storage, contentDescription = null, tint = MaterialTheme.colorScheme.primary, modifier = Modifier.size(18.dp))
          Text("Read-Saver & Cache", style = MaterialTheme.typography.titleMedium)
        }
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
          AdminConstants.CACHE_TTL_OPTIONS_MIN.forEach { min ->
            val isSelected = cacheTtlMinutes == min
            FilterChip(
              selected = isSelected,
              onClick = { onSelectTtl(min) },
              colors = FilterChipDefaults.filterChipColors(
                selectedContainerColor = MaterialTheme.colorScheme.primary,
                selectedLabelColor = MaterialTheme.colorScheme.onPrimary,
              ),
              label = { Text("$min min${if (min == 30) " · default" else ""}") },
            )
          }
        }
        Text(
          "Today (${quota.utcDate} UTC): ${quota.reads} R · ${quota.writes} W · ${quota.deletes} D",
          fontFamily = JetBrainsMonoFontFamily,
          style = MaterialTheme.typography.labelSmall,
          color = OpsTheme.colors.inkMuted,
        )
        OutlinedButton(
          onClick = { pendingConfirm = SettingsConfirmAction.CLEAR_CACHE },
          modifier = Modifier.fillMaxWidth().height(48.dp),
        ) {
          Icon(Icons.Rounded.DeleteSweep, contentDescription = null)
          Spacer(Modifier.width(6.dp))
          Text("Clear Local Cache")
        }
      }

      // 4. Session Group (Protected Sign Out)
      OutlinedButton(
        onClick = { pendingConfirm = SettingsConfirmAction.SIGN_OUT },
        colors = ButtonDefaults.outlinedButtonColors(contentColor = OpsTheme.colors.critical),
        modifier = Modifier.fillMaxWidth().height(50.dp),
      ) {
        Icon(Icons.AutoMirrored.Rounded.Logout, contentDescription = null)
        Spacer(Modifier.width(8.dp))
        Text("Sign Out", fontWeight = FontWeight.Bold)
      }
    }
  }

  when (pendingConfirm) {
    SettingsConfirmAction.SIGN_OUT -> ConfirmActionDialog(
      title = "Sign out of OT Admin?",
      message = "Are you sure you want to sign out? Any unsaved drafts will be cleared from memory.",
      confirmLabel = "Sign Out",
      isDestructive = true,
      onConfirm = {
        onDismiss()
        onSignOut()
      },
      onDismiss = { pendingConfirm = null },
    )

    SettingsConfirmAction.CLEAR_CACHE -> ConfirmActionDialog(
      title = "Clear local Read-Saver cache?",
      message = "The next refresh will re-fetch fresh data from Firestore and use a few Spark daily reads.",
      confirmLabel = "Clear Cache",
      isDestructive = false,
      onConfirm = onClearCache,
      onDismiss = { pendingConfirm = null },
    )

    SettingsConfirmAction.UNLOCK_WRITE_MODE -> ConfirmActionDialog(
      title = "Unlock Write Mode?",
      message = "Turning off Safe Mode allows editing and publishing live configurations. Continue?",
      confirmLabel = "Unlock Write Mode",
      isDestructive = true,
      onConfirm = { onToggleSafeMode(false) },
      onDismiss = { pendingConfirm = null },
    )

    SettingsConfirmAction.DISABLE_APP_LOCK -> ConfirmActionDialog(
      title = "Disable App Lock?",
      message = "Your saved PIN and fingerprint lock will be removed from Firestore. Anyone holding this unlocked phone could open OT Admin.",
      confirmLabel = "Disable Lock",
      isDestructive = true,
      onConfirm = onDisableAppLock,
      onDismiss = { pendingConfirm = null },
    )

    null -> Unit
  }
}
