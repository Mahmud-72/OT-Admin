package com.example.ui.components

import android.content.Context
import android.content.Intent
import android.os.Build
import android.provider.Settings
import androidx.activity.compose.BackHandler
import androidx.annotation.StringRes
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Refresh
import androidx.compose.material.icons.rounded.Settings
import androidx.compose.material.icons.rounded.WifiOff
import androidx.compose.material.icons.rounded.WifiProtectedSetup
import androidx.compose.material3.Button
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import com.example.R
import com.example.core.InternetFailureReason
import com.example.core.InternetGateState
import com.example.core.InternetStatus
import com.example.core.NetworkTransportType
import com.example.ui.theme.JetBrainsMonoFontFamily
import com.example.ui.theme.OpsTheme

@StringRes
fun internetReasonTitleRes(reason: InternetFailureReason): Int = when (reason) {
  InternetFailureReason.NO_NETWORK -> R.string.net_reason_no_network_title
  InternetFailureReason.NO_INTERNET_VALIDATION -> R.string.net_reason_no_validation_title
  InternetFailureReason.CAPTIVE_PORTAL -> R.string.net_reason_captive_title
  InternetFailureReason.PROBE_TIMEOUT_OR_DNS -> R.string.net_reason_timeout_title
  InternetFailureReason.NONE -> R.string.net_checking_title
}

@StringRes
fun internetReasonToastRes(reason: InternetFailureReason): Int = when (reason) {
  InternetFailureReason.NO_NETWORK -> R.string.net_reason_no_network_toast
  InternetFailureReason.NO_INTERNET_VALIDATION -> R.string.net_reason_no_validation_toast
  InternetFailureReason.CAPTIVE_PORTAL -> R.string.net_reason_captive_toast
  InternetFailureReason.PROBE_TIMEOUT_OR_DNS -> R.string.net_reason_timeout_toast
  InternetFailureReason.NONE -> R.string.net_checking_title
}

@StringRes
private fun transportLabelRes(transport: NetworkTransportType): Int = when (transport) {
  NetworkTransportType.WIFI -> R.string.net_transport_wifi
  NetworkTransportType.CELLULAR -> R.string.net_transport_cellular
  NetworkTransportType.ETHERNET -> R.string.net_transport_ethernet
  NetworkTransportType.VPN_OR_OTHER -> R.string.net_transport_vpn
  NetworkTransportType.NONE -> R.string.net_transport_none
}

fun openInternetSettingsPanel(context: Context) {
  val candidates = buildList {
    if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
      add(Intent(Settings.Panel.ACTION_INTERNET_CONNECTIVITY))
    }
    add(Intent(Settings.ACTION_WIRELESS_SETTINGS))
    add(Intent(Settings.ACTION_SETTINGS))
  }
  for (intent in candidates) {
    val launched = runCatching {
      context.startActivity(intent.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK))
    }.isSuccess
    if (launched) return
  }
}

/**
 * Full-screen opaque blocking overlay shown whenever active internet is not verified.
 * Consumes all touches and blocks Back navigation while preserving underlying draft state.
 */
@Composable
fun NoInternetGateOverlay(
  state: InternetGateState,
  onRetry: () -> Unit,
  onOpenSettings: () -> Unit,
) {
  BackHandler(enabled = true) {
    // Intentionally block entering the console while offline.
  }

  val blockerInteraction = remember { MutableInteractionSource() }

  val bgCanvas = MaterialTheme.colorScheme.background
  val glowColor = OpsTheme.colors.ambientGlow

  Box(
    modifier = Modifier
      .fillMaxSize()
      .background(bgCanvas)
      .background(
        Brush.radialGradient(
          colors = listOf(glowColor, bgCanvas.copy(alpha = 0f)),
        ),
      )
      .clickable(
        interactionSource = blockerInteraction,
        indication = null,
        onClick = {},
      )
      .windowInsetsPadding(WindowInsets.safeDrawing)
      .padding(horizontal = 20.dp, vertical = 24.dp)
      .testTag("no_internet_overlay"),
    contentAlignment = Alignment.Center,
  ) {
    AnimatedContent(
      targetState = state.status,
      transitionSpec = { fadeIn() togetherWith fadeOut() },
      label = "internet_gate_state",
    ) { status ->
      when (status) {
        InternetStatus.CHECKING -> {
          Column(
            modifier = Modifier
              .widthIn(max = 420.dp)
              .fillMaxWidth(),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(14.dp),
          ) {
            Surface(
              shape = CircleShape,
              color = MaterialTheme.colorScheme.primaryContainer,
              modifier = Modifier.size(68.dp),
            ) {
              Box(contentAlignment = Alignment.Center) {
                CircularProgressIndicator(
                  color = MaterialTheme.colorScheme.primary,
                  strokeWidth = 3.dp,
                  modifier = Modifier.size(32.dp),
                )
              }
            }
            Text(
              text = lStr(R.string.net_checking_title),
              style = MaterialTheme.typography.titleLarge,
              fontWeight = FontWeight.Bold,
              textAlign = TextAlign.Center,
            )
            Text(
              text = lStr(R.string.net_checking_sub),
              style = MaterialTheme.typography.bodyMedium,
              color = OpsTheme.colors.inkMuted,
              textAlign = TextAlign.Center,
            )
          }
        }

        InternetStatus.BLOCKED, InternetStatus.CONNECTED -> {
          val isCaptive = state.reason == InternetFailureReason.CAPTIVE_PORTAL
          val accent = if (isCaptive) OpsTheme.colors.warning else OpsTheme.colors.critical
          val accentContainer = if (isCaptive) OpsTheme.colors.warningContainer else OpsTheme.colors.criticalContainer

          Column(
            modifier = Modifier
              .widthIn(max = 480.dp)
              .fillMaxWidth()
              .verticalScroll(rememberScrollState()),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(16.dp),
          ) {
            Surface(
              shape = CircleShape,
              color = accentContainer,
              border = BorderStroke(1.dp, accent.copy(alpha = 0.35f)),
              modifier = Modifier.size(76.dp),
            ) {
              Box(contentAlignment = Alignment.Center) {
                Icon(
                  imageVector = if (isCaptive) Icons.Rounded.WifiProtectedSetup else Icons.Rounded.WifiOff,
                  contentDescription = lStr(R.string.net_blocked_title),
                  tint = accent,
                  modifier = Modifier.size(36.dp),
                )
              }
            }

            Column(
              horizontalAlignment = Alignment.CenterHorizontally,
              verticalArrangement = Arrangement.spacedBy(6.dp),
            ) {
              Text(
                text = lStr(R.string.net_blocked_title),
                style = MaterialTheme.typography.headlineSmall,
                fontWeight = FontWeight.Bold,
                textAlign = TextAlign.Center,
              )
              Text(
                text = lStr(R.string.net_blocked_sub),
                style = MaterialTheme.typography.bodyMedium,
                color = OpsTheme.colors.inkMuted,
                textAlign = TextAlign.Center,
              )
            }

            Surface(
              shape = MaterialTheme.shapes.medium,
              color = MaterialTheme.colorScheme.surface,
              border = BorderStroke(1.dp, accent.copy(alpha = 0.35f)),
              modifier = Modifier.fillMaxWidth(),
            ) {
              Column(
                modifier = Modifier.padding(16.dp),
                verticalArrangement = Arrangement.spacedBy(10.dp),
              ) {
                Text(
                  text = lStr(internetReasonTitleRes(state.reason)),
                  style = MaterialTheme.typography.titleMedium,
                  fontWeight = FontWeight.Bold,
                  color = accent,
                )
                HorizontalDivider(color = OpsTheme.colors.border)
                Text(
                  text = lStr(R.string.net_diag_transport, lStr(transportLabelRes(state.transport))),
                  fontFamily = JetBrainsMonoFontFamily,
                  style = MaterialTheme.typography.labelSmall,
                  color = OpsTheme.colors.inkMuted,
                )
                Text(
                  text = lStr(
                    R.string.net_diag_os_valid,
                    lStr(if (state.osValidated) R.string.net_diag_yes else R.string.net_diag_no),
                  ),
                  fontFamily = JetBrainsMonoFontFamily,
                  style = MaterialTheme.typography.labelSmall,
                  color = OpsTheme.colors.inkMuted,
                )
                Text(
                  text = lStr(R.string.net_diag_http_probe, lStr(R.string.net_diag_failed)),
                  fontFamily = JetBrainsMonoFontFamily,
                  style = MaterialTheme.typography.labelSmall,
                  color = accent,
                )
              }
            }

            Button(
              onClick = onRetry,
              enabled = !state.isRetrying,
              modifier = Modifier
                .fillMaxWidth()
                .height(50.dp)
                .testTag("retry_internet_button"),
            ) {
              if (state.isRetrying) {
                CircularProgressIndicator(
                  color = MaterialTheme.colorScheme.onPrimary,
                  strokeWidth = 2.dp,
                  modifier = Modifier.size(18.dp),
                )
                Spacer(Modifier.width(8.dp))
                Text(lStr(R.string.net_retrying_button), fontWeight = FontWeight.Bold)
              } else {
                Icon(Icons.Rounded.Refresh, contentDescription = null, modifier = Modifier.size(18.dp))
                Spacer(Modifier.width(8.dp))
                Text(lStr(R.string.net_retry_button), fontWeight = FontWeight.Bold)
              }
            }

            OutlinedButton(
              onClick = onOpenSettings,
              modifier = Modifier
                .fillMaxWidth()
                .height(48.dp)
                .testTag("open_internet_settings_button"),
            ) {
              Icon(Icons.Rounded.Settings, contentDescription = null, modifier = Modifier.size(18.dp))
              Spacer(Modifier.width(8.dp))
              Text(lStr(R.string.net_open_settings_button), fontWeight = FontWeight.SemiBold)
            }

            Text(
              text = lStr(R.string.net_drafts_safe_note),
              style = MaterialTheme.typography.bodySmall,
              color = OpsTheme.colors.inkMuted,
              textAlign = TextAlign.Center,
            )
          }
        }
      }
    }
  }
}
