package com.example.ui.screens

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.Backspace
import androidx.compose.material.icons.rounded.Fingerprint
import androidx.compose.material.icons.rounded.Lock
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.SegmentedButton
import androidx.compose.material3.SegmentedButtonDefaults
import androidx.compose.material3.SingleChoiceSegmentedButtonRow
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import com.example.R
import com.example.model.AppLockConfig
import com.example.security.BiometricUnlockHelper
import com.example.ui.components.WarningBanner
import com.example.ui.components.lStr
import com.example.ui.theme.OpsTheme
import kotlinx.coroutines.delay

@Composable
fun AppLockScreen(
  lockConfig: AppLockConfig,
  errorMessage: String?,
  isVerifyingForgotPin: Boolean,
  onSubmitPin: (String) -> Unit,
  onBiometricUnlocked: () -> Unit,
  onForgotPinConfirmed: () -> Unit,
  onClearError: () -> Unit,
) {
  val context = LocalContext.current
  val pinLength = if (lockConfig.pinLength == 4) 4 else 6
  var enteredPin by remember { mutableStateOf("") }
  var remainingLockSec by remember { mutableIntStateOf(0) }
  var biometricStatus by remember { mutableStateOf<String?>(null) }
  var showForgotDialog by remember { mutableStateOf(false) }

  // Countdown timer during brute-force lockout
  LaunchedEffect(lockConfig.lockedUntilMs) {
    while (true) {
      val rem = ((lockConfig.lockedUntilMs - System.currentTimeMillis()) / 1000L).toInt().coerceAtLeast(0)
      remainingLockSec = rem
      if (rem <= 0) break
      delay(1000L)
    }
  }

  // Trigger biometric prompt automatically on entry when enabled and not locked out
  LaunchedEffect(lockConfig.biometricEnabled, lockConfig.lockedUntilMs) {
    if (lockConfig.biometricEnabled && remainingLockSec == 0 && BiometricUnlockHelper.canUseBiometricPrompt()) {
      BiometricUnlockHelper.showPrompt(
        context = context,
        onSuccess = onBiometricUnlocked,
        onFallbackToPin = {},
        onError = { biometricStatus = it },
      )
    }
  }

  // Clear entered dots whenever an error comes back
  LaunchedEffect(errorMessage) {
    if (!errorMessage.isNullOrBlank()) {
      enteredPin = ""
    }
  }

  val bgCanvas = MaterialTheme.colorScheme.background
  val glowColor = OpsTheme.colors.ambientGlow

  Box(
    modifier = Modifier
      .fillMaxSize()
      .background(bgCanvas)
      .background(Brush.radialGradient(colors = listOf(glowColor, bgCanvas.copy(alpha = 0f)))),
    contentAlignment = Alignment.Center,
  ) {
    Column(
      modifier = Modifier
        .widthIn(max = 380.dp)
        .fillMaxWidth()
        .padding(24.dp),
      horizontalAlignment = Alignment.CenterHorizontally,
      verticalArrangement = Arrangement.spacedBy(18.dp),
    ) {
      Surface(
        shape = RoundedCornerShape(20.dp),
        color = MaterialTheme.colorScheme.primaryContainer,
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.primary.copy(alpha = 0.25f)),
      ) {
        Icon(
          Icons.Rounded.Lock,
          contentDescription = lStr(R.string.lock_cd_locked),
          tint = MaterialTheme.colorScheme.onPrimaryContainer,
          modifier = Modifier.padding(16.dp).size(30.dp),
        )
      }

      Column(horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(4.dp)) {
        Text(lStr(R.string.lock_title), style = MaterialTheme.typography.headlineSmall, fontWeight = FontWeight.Bold)
        Text(
          if (remainingLockSec > 0) lStr(R.string.lock_cooldown, remainingLockSec)
          else lStr(R.string.lock_enter_pin, pinLength),
          style = MaterialTheme.typography.bodySmall,
          color = if (remainingLockSec > 0) OpsTheme.colors.critical else OpsTheme.colors.inkMuted,
          textAlign = TextAlign.Center,
        )
      }

      // PIN Indicator Dots
      Row(horizontalArrangement = Arrangement.spacedBy(14.dp), verticalAlignment = Alignment.CenterVertically) {
        repeat(pinLength) { idx ->
          val filled = idx < enteredPin.length
          Box(
            modifier = Modifier
              .size(if (filled) 16.dp else 14.dp)
              .clip(CircleShape)
              .background(
                if (filled) MaterialTheme.colorScheme.primary else OpsTheme.colors.well,
              )
              .border(
                width = 1.dp,
                color = if (filled) MaterialTheme.colorScheme.primary else OpsTheme.colors.borderStrong,
                shape = CircleShape,
              ),
          )
        }
      }

      AnimatedVisibility(visible = !errorMessage.isNullOrBlank() || !biometricStatus.isNullOrBlank()) {
        WarningBanner(
          message = errorMessage ?: biometricStatus.orEmpty(),
          isCritical = !errorMessage.isNullOrBlank(),
        )
      }

      // Numeric Keypad
      val enabled = remainingLockSec == 0 && !isVerifyingForgotPin
      Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
        val rows = listOf(listOf("1", "2", "3"), listOf("4", "5", "6"), listOf("7", "8", "9"))
        rows.forEach { row ->
          Row(horizontalArrangement = Arrangement.spacedBy(20.dp)) {
            row.forEach { digit ->
              PinKeyButton(
                label = digit,
                enabled = enabled,
                onClick = {
                  onClearError()
                  biometricStatus = null
                  if (enteredPin.length < pinLength) {
                    val next = enteredPin + digit
                    enteredPin = next
                    if (next.length == pinLength) {
                      onSubmitPin(next)
                    }
                  }
                },
              )
            }
          }
        }
        // Bottom row: Biometric | 0 | Backspace
        Row(horizontalArrangement = Arrangement.spacedBy(20.dp), verticalAlignment = Alignment.CenterVertically) {
          if (lockConfig.biometricEnabled && BiometricUnlockHelper.canUseBiometricPrompt()) {
            Surface(
              shape = CircleShape,
              color = MaterialTheme.colorScheme.primaryContainer,
              modifier = Modifier
                .size(68.dp)
                .clip(CircleShape)
                .clickable(enabled = enabled) {
                  biometricStatus = null
                  BiometricUnlockHelper.showPrompt(
                    context = context,
                    onSuccess = onBiometricUnlocked,
                    onFallbackToPin = {},
                    onError = { biometricStatus = it },
                  )
                },
            ) {
              Box(contentAlignment = Alignment.Center) {
                Icon(Icons.Rounded.Fingerprint, contentDescription = lStr(R.string.lock_cd_fingerprint), tint = MaterialTheme.colorScheme.onPrimaryContainer, modifier = Modifier.size(28.dp))
              }
            }
          } else {
            Spacer(Modifier.size(68.dp))
          }

          PinKeyButton(
            label = "0",
            enabled = enabled,
            onClick = {
              onClearError()
              if (enteredPin.length < pinLength) {
                val next = enteredPin + "0"
                enteredPin = next
                if (next.length == pinLength) onSubmitPin(next)
              }
            },
          )

          Surface(
            shape = CircleShape,
            color = OpsTheme.colors.well,
            modifier = Modifier
              .size(68.dp)
              .clip(CircleShape)
              .clickable(enabled = enteredPin.isNotEmpty() && enabled) {
                enteredPin = enteredPin.dropLast(1)
              },
          ) {
            Box(contentAlignment = Alignment.Center) {
              Icon(Icons.AutoMirrored.Rounded.Backspace, contentDescription = lStr(R.string.lock_cd_backspace), tint = MaterialTheme.colorScheme.onSurface, modifier = Modifier.size(24.dp))
            }
          }
        }
      }

      TextButton(
        onClick = { showForgotDialog = true },
        enabled = !isVerifyingForgotPin,
        modifier = Modifier.testTag("forgot_pin_button"),
      ) {
        Text(lStr(if (isVerifyingForgotPin) R.string.lock_verifying else R.string.lock_forgot_pin))
      }
    }
  }

  if (showForgotDialog) {
    AlertDialog(
      onDismissRequest = { showForgotDialog = false },
      icon = { Icon(Icons.Rounded.Lock, contentDescription = null, tint = MaterialTheme.colorScheme.primary) },
      title = { Text(lStr(R.string.lock_reset_title)) },
      text = {
        Text(
          lStr(R.string.lock_reset_message),
          style = MaterialTheme.typography.bodyMedium,
        )
      },
      confirmButton = {
        Button(onClick = {
          showForgotDialog = false
          onForgotPinConfirmed()
        }) { Text(lStr(R.string.lock_verify_google)) }
      },
      dismissButton = {
        TextButton(onClick = { showForgotDialog = false }) { Text(lStr(R.string.action_cancel)) }
      },
    )
  }
}

@Composable
private fun PinKeyButton(
  label: String,
  enabled: Boolean,
  onClick: () -> Unit,
) {
  Surface(
    shape = CircleShape,
    color = MaterialTheme.colorScheme.surface,
    border = BorderStroke(1.dp, OpsTheme.colors.border),
    modifier = Modifier
      .size(68.dp)
      .clip(CircleShape)
      .clickable(enabled = enabled, onClick = onClick)
      .testTag("pin_key_$label"),
  ) {
    Box(contentAlignment = Alignment.Center) {
      Text(
        text = label,
        style = MaterialTheme.typography.headlineSmall,
        fontWeight = FontWeight.SemiBold,
        color = if (enabled) MaterialTheme.colorScheme.onSurface else OpsTheme.colors.inkMuted,
      )
    }
  }
}

@Composable
fun PinSetupDialog(
  initialPinLength: Int = 6,
  initialBiometric: Boolean = true,
  onSavePin: (pin: String, pinLength: Int, biometricEnabled: Boolean) -> Unit,
  onDismiss: () -> Unit,
) {
  var length by remember { mutableIntStateOf(if (initialPinLength == 4) 4 else 6) }
  var pin1 by remember { mutableStateOf("") }
  var pin2 by remember { mutableStateOf("") }
  var biometric by remember { mutableStateOf(initialBiometric && BiometricUnlockHelper.canUseBiometricPrompt()) }
  var err by remember { mutableStateOf<String?>(null) }
  var pendingBioSwitch by remember { mutableStateOf<com.example.ui.components.SwitchConfirmRequest?>(null) }

  val errLengthMsg = lStr(R.string.pin_setup_err_length, length)
  val errMismatchMsg = lStr(R.string.pin_setup_err_mismatch)
  val bioLabel = lStr(R.string.switch_label_biometric)
  val bioImpact = lStr(R.string.switch_impact_setup_biometric)

  AlertDialog(
    onDismissRequest = onDismiss,
    title = { Text(lStr(R.string.pin_setup_title)) },
    text = {
      Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
        SingleChoiceSegmentedButtonRow(modifier = Modifier.fillMaxWidth()) {
          listOf(4, 6).forEachIndexed { idx, opt ->
            SegmentedButton(
              selected = length == opt,
              onClick = {
                length = opt
                pin1 = ""
                pin2 = ""
                err = null
              },
              shape = SegmentedButtonDefaults.itemShape(idx, 2),
              modifier = Modifier.height(48.dp),
            ) { Text(lStr(R.string.pin_setup_digits_option, opt)) }
          }
        }
        androidx.compose.material3.OutlinedTextField(
          value = pin1,
          onValueChange = {
            pin1 = it.filter(Char::isDigit).take(length)
            err = null
          },
          label = { Text(lStr(R.string.pin_setup_enter_label, length)) },
          singleLine = true,
          visualTransformation = androidx.compose.ui.text.input.PasswordVisualTransformation(),
          keyboardOptions = androidx.compose.foundation.text.KeyboardOptions(keyboardType = androidx.compose.ui.text.input.KeyboardType.NumberPassword),
          modifier = Modifier.fillMaxWidth().testTag("setup_pin_input"),
        )
        androidx.compose.material3.OutlinedTextField(
          value = pin2,
          onValueChange = {
            pin2 = it.filter(Char::isDigit).take(length)
            err = null
          },
          label = { Text(lStr(R.string.pin_setup_confirm_label, length)) },
          singleLine = true,
          visualTransformation = androidx.compose.ui.text.input.PasswordVisualTransformation(),
          keyboardOptions = androidx.compose.foundation.text.KeyboardOptions(keyboardType = androidx.compose.ui.text.input.KeyboardType.NumberPassword),
          modifier = Modifier.fillMaxWidth().testTag("setup_pin_confirm_input"),
        )
        if (BiometricUnlockHelper.canUseBiometricPrompt()) {
          Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically,
          ) {
            Column(modifier = Modifier.weight(1f)) {
              Text(lStr(R.string.pin_setup_biometric_title), style = MaterialTheme.typography.titleSmall)
              Text(lStr(R.string.pin_setup_biometric_subtitle), style = MaterialTheme.typography.bodySmall, color = OpsTheme.colors.inkMuted)
            }
            Switch(
              checked = biometric,
              onCheckedChange = { next ->
                pendingBioSwitch = com.example.ui.components.SwitchConfirmRequest(
                  keyName = "biometric_enabled",
                  title = bioLabel,
                  newValue = next,
                  impactMessage = bioImpact,
                  riskLevel = com.example.ui.components.SwitchRiskLevel.STANDARD,
                  onConfirm = { biometric = next },
                )
              },
            )
          }
        }
        if (err != null) {
          Text(err.orEmpty(), style = MaterialTheme.typography.bodySmall, color = OpsTheme.colors.critical)
        }
        Text(
          lStr(R.string.pin_setup_hash_note),
          style = MaterialTheme.typography.labelSmall,
          color = OpsTheme.colors.inkMuted,
        )
      }
    },
    confirmButton = {
      Button(
        onClick = {
          when {
            pin1.length != length -> err = errLengthMsg
            pin1 != pin2 -> err = errMismatchMsg
            else -> onSavePin(pin1, length, biometric)
          }
        },
        modifier = Modifier.testTag("save_pin_button"),
      ) { Text(lStr(R.string.pin_setup_save)) }
    },
    dismissButton = {
      TextButton(onClick = onDismiss) { Text(lStr(R.string.action_cancel)) }
    },
  )

  pendingBioSwitch?.let { req ->
    com.example.ui.components.SwitchConfirmDialog(
      request = req,
      onDismiss = { pendingBioSwitch = null },
    )
  }
}
