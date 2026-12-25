package com.example.ui.screens

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.AccountCircle
import androidx.compose.material.icons.rounded.AdminPanelSettings
import androidx.compose.material.icons.rounded.Block
import androidx.compose.material3.Button
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import com.example.auth.AdminAuthState
import com.example.ui.components.OpsCard
import com.example.ui.components.WarningBanner
import com.example.ui.theme.OpsTheme

/**
 * Ultra-minimal, zero-exposure Sign-In screen:
 * Only app emblem, title, and Google Sign-In button — zero hardcoded email,
 * zero project ID, zero SHA fingerprint clutter.
 */
@Composable
fun AuthGateScreen(
  authState: AdminAuthState,
  isSigningIn: Boolean,
  onSignInClick: () -> Unit,
) {
  Box(
    modifier = Modifier
      .fillMaxSize()
      .background(MaterialTheme.colorScheme.background),
    contentAlignment = Alignment.Center,
  ) {
    Column(
      modifier = Modifier
        .widthIn(max = 400.dp)
        .fillMaxWidth()
        .padding(horizontal = 24.dp),
      horizontalAlignment = Alignment.CenterHorizontally,
    ) {
      OpsCard {
        Column(
          modifier = Modifier
            .fillMaxWidth()
            .padding(vertical = 12.dp),
          horizontalAlignment = Alignment.CenterHorizontally,
          verticalArrangement = Arrangement.spacedBy(16.dp),
        ) {
          Surface(
            shape = RoundedCornerShape(18.dp),
            color = MaterialTheme.colorScheme.primaryContainer,
          ) {
            Icon(
              Icons.Rounded.AdminPanelSettings,
              contentDescription = "OT Admin",
              tint = MaterialTheme.colorScheme.onPrimaryContainer,
              modifier = Modifier
                .padding(16.dp)
                .size(36.dp),
            )
          }

          Text(
            text = "OT Admin",
            style = MaterialTheme.typography.headlineMedium,
            fontWeight = FontWeight.Bold,
            color = MaterialTheme.colorScheme.onSurface,
          )

          when (authState) {
            AdminAuthState.Checking -> {
              CircularProgressIndicator(modifier = Modifier.size(24.dp), strokeWidth = 2.5.dp)
            }

            AdminAuthState.SetupRequired -> {
              WarningBanner(
                message = "Firebase configuration file is missing. Please add google-services.json and rebuild.",
                isCritical = false,
              )
            }

            AdminAuthState.Unauthorized -> {
              WarningBanner(
                message = "This account is not authorized to access this console.",
                isCritical = true,
              )
              Button(
                onClick = onSignInClick,
                enabled = !isSigningIn,
                modifier = Modifier
                  .fillMaxWidth()
                  .height(50.dp)
                  .testTag("sign_in_google_button"),
              ) {
                Icon(Icons.Rounded.Block, contentDescription = null, modifier = Modifier.size(18.dp))
                Spacer(Modifier.width(8.dp))
                Text("Try Another Account")
              }
            }

            is AdminAuthState.Error -> {
              WarningBanner(message = authState.message, isCritical = true)
              Button(
                onClick = onSignInClick,
                enabled = !isSigningIn,
                modifier = Modifier
                  .fillMaxWidth()
                  .height(50.dp)
                  .testTag("sign_in_google_button"),
              ) {
                Text("Sign in with Google")
              }
            }

            else -> {
              Button(
                onClick = onSignInClick,
                enabled = !isSigningIn,
                modifier = Modifier
                  .fillMaxWidth()
                  .height(50.dp)
                  .testTag("sign_in_google_button"),
              ) {
                if (isSigningIn) {
                  CircularProgressIndicator(
                    modifier = Modifier.size(18.dp),
                    strokeWidth = 2.dp,
                    color = MaterialTheme.colorScheme.onPrimary,
                  )
                  Spacer(Modifier.width(10.dp))
                  Text("Signing in...")
                } else {
                  Icon(Icons.Rounded.AccountCircle, contentDescription = null, modifier = Modifier.size(20.dp))
                  Spacer(Modifier.width(8.dp))
                  Text("Sign in with Google", style = MaterialTheme.typography.titleSmall)
                }
              }
            }
          }

          if (authState == AdminAuthState.Unauthorized) {
            Text(
              "Access is enforced securely by server rules.",
              style = MaterialTheme.typography.labelSmall,
              color = OpsTheme.colors.inkMuted,
              textAlign = TextAlign.Center,
            )
          }
        }
      }
    }
  }
}
