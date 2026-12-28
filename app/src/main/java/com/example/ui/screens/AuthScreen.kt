package com.example.ui.screens

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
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
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.AccountCircle
import androidx.compose.material.icons.rounded.AdminPanelSettings
import androidx.compose.material.icons.rounded.Block
import androidx.compose.material.icons.rounded.HourglassTop
import androidx.compose.material.icons.rounded.Refresh
import androidx.compose.material.icons.rounded.Send
import androidx.compose.material3.Button
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.RadioButton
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
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import com.example.R
import com.example.auth.AdminAuthState
import com.example.core.AdminConstants
import com.example.model.AdminRole
import com.example.ui.components.OpsCard
import com.example.ui.components.RolePill
import com.example.ui.components.WarningBanner
import com.example.ui.components.lStr
import com.example.ui.components.roleDescriptionRes
import com.example.ui.components.roleLabelRes
import com.example.ui.theme.OpsTheme

/**
 * Zero-exposure Sign-In & Role Request gate:
 * - No hardcoded emails or project IDs.
 * - Unapproved users may select a requested role (Admin / Moderator / Data Viewer)
 *   to send a request — NEVER granting access until Super Admin approves server-side.
 */
@Composable
fun AuthGateScreen(
  authState: AdminAuthState,
  isSigningIn: Boolean,
  isSubmittingRequest: Boolean = false,
  errorMessage: String? = null,
  onSignInClick: () -> Unit,
  onSubmitAccessRequest: (displayName: String, role: AdminRole, note: String) -> Unit = { _, _, _ -> },
  onRefreshStatus: () -> Unit = {},
  onSignOut: () -> Unit = {},
) {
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
        .widthIn(max = 440.dp)
        .fillMaxWidth()
        .verticalScroll(rememberScrollState())
        .padding(horizontal = 24.dp, vertical = 20.dp),
      horizontalAlignment = Alignment.CenterHorizontally,
    ) {
      OpsCard {
        Column(
          modifier = Modifier
            .fillMaxWidth()
            .padding(vertical = 8.dp),
          horizontalAlignment = Alignment.CenterHorizontally,
          verticalArrangement = Arrangement.spacedBy(14.dp),
        ) {
          val emblemIcon = when (authState) {
            is AdminAuthState.PendingApproval -> Icons.Rounded.HourglassTop
            is AdminAuthState.AccessRejected, AdminAuthState.Suspended, AdminAuthState.Unauthorized -> Icons.Rounded.Block
            else -> Icons.Rounded.AdminPanelSettings
          }
          val emblemBg = when (authState) {
            is AdminAuthState.PendingApproval -> OpsTheme.colors.warningContainer
            is AdminAuthState.AccessRejected, AdminAuthState.Suspended, AdminAuthState.Unauthorized -> OpsTheme.colors.criticalContainer
            else -> MaterialTheme.colorScheme.primaryContainer
          }
          val emblemTint = when (authState) {
            is AdminAuthState.PendingApproval -> OpsTheme.colors.warning
            is AdminAuthState.AccessRejected, AdminAuthState.Suspended, AdminAuthState.Unauthorized -> OpsTheme.colors.critical
            else -> MaterialTheme.colorScheme.onPrimaryContainer
          }

          Surface(
            shape = RoundedCornerShape(20.dp),
            color = emblemBg,
            border = BorderStroke(1.dp, emblemTint.copy(alpha = 0.25f)),
          ) {
            Icon(
              emblemIcon,
              contentDescription = "OT Admin",
              tint = emblemTint,
              modifier = Modifier
                .padding(16.dp)
                .size(34.dp),
            )
          }

          Text(
            text = "OT Admin",
            style = MaterialTheme.typography.headlineMedium,
            fontWeight = FontWeight.Bold,
            color = MaterialTheme.colorScheme.onSurface,
          )

          if (!errorMessage.isNullOrBlank()) {
            WarningBanner(message = errorMessage, isCritical = true)
          }

          when (authState) {
            AdminAuthState.Checking -> {
              CircularProgressIndicator(modifier = Modifier.size(24.dp), strokeWidth = 2.5.dp)
            }

            AdminAuthState.SetupRequired -> {
              WarningBanner(
                message = lStr(R.string.auth_setup_missing),
                isCritical = false,
              )
            }

            is AdminAuthState.RequestAccessNeeded -> {
              var displayName by remember(authState.user.uid) {
                mutableStateOf(authState.user.displayName.orEmpty().take(AdminConstants.MAX_DISPLAY_NAME_LENGTH))
              }
              var selectedRole by remember { mutableStateOf(AdminRole.MODERATOR) }
              var note by remember { mutableStateOf("") }

              Text(
                text = lStr(R.string.auth_request_title),
                style = MaterialTheme.typography.titleMedium,
                fontWeight = FontWeight.Bold,
                textAlign = TextAlign.Center,
              )
              Text(
                text = lStr(R.string.auth_request_subtitle),
                style = MaterialTheme.typography.bodySmall,
                color = OpsTheme.colors.inkMuted,
                textAlign = TextAlign.Center,
              )

              OutlinedTextField(
                value = displayName,
                onValueChange = { displayName = it.take(AdminConstants.MAX_DISPLAY_NAME_LENGTH) },
                label = { Text(lStr(R.string.auth_request_name_label)) },
                singleLine = true,
                modifier = Modifier.fillMaxWidth().testTag("request_name_input"),
              )

              Column(
                modifier = Modifier.fillMaxWidth(),
                verticalArrangement = Arrangement.spacedBy(8.dp),
              ) {
                Text(
                  lStr(R.string.auth_request_role_label),
                  style = MaterialTheme.typography.labelMedium,
                  fontWeight = FontWeight.SemiBold,
                )
                AdminRole.requestableRoles.forEach { role ->
                  val isSelected = selectedRole == role
                  Surface(
                    shape = MaterialTheme.shapes.small,
                    color = if (isSelected) MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.5f) else OpsTheme.colors.well,
                    border = BorderStroke(
                      1.dp,
                      if (isSelected) MaterialTheme.colorScheme.primary else OpsTheme.colors.border,
                    ),
                    modifier = Modifier
                      .fillMaxWidth()
                      .clickable { selectedRole = role }
                      .testTag("request_role_${role.key}"),
                  ) {
                    Row(
                      modifier = Modifier.padding(horizontal = 10.dp, vertical = 10.dp),
                      verticalAlignment = Alignment.CenterVertically,
                      horizontalArrangement = Arrangement.spacedBy(8.dp),
                    ) {
                      RadioButton(selected = isSelected, onClick = { selectedRole = role })
                      Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                        Text(
                          lStr(roleLabelRes(role)),
                          style = MaterialTheme.typography.bodyMedium,
                          fontWeight = FontWeight.SemiBold,
                        )
                        Text(
                          lStr(roleDescriptionRes(role)),
                          style = MaterialTheme.typography.labelSmall,
                          color = OpsTheme.colors.inkMuted,
                        )
                      }
                    }
                  }
                }
              }

              OutlinedTextField(
                value = note,
                onValueChange = { note = it.take(AdminConstants.MAX_REQUEST_NOTE_LENGTH) },
                label = { Text(lStr(R.string.auth_request_note_label)) },
                minLines = 2,
                maxLines = 3,
                modifier = Modifier.fillMaxWidth().testTag("request_note_input"),
              )

              Button(
                onClick = { onSubmitAccessRequest(displayName, selectedRole, note) },
                enabled = !isSubmittingRequest,
                modifier = Modifier
                  .fillMaxWidth()
                  .height(50.dp)
                  .testTag("submit_access_request_button"),
              ) {
                if (isSubmittingRequest) {
                  CircularProgressIndicator(
                    modifier = Modifier.size(18.dp),
                    strokeWidth = 2.dp,
                    color = MaterialTheme.colorScheme.onPrimary,
                  )
                } else {
                  Icon(Icons.Rounded.Send, contentDescription = null, modifier = Modifier.size(18.dp))
                }
                Spacer(Modifier.width(8.dp))
                Text(lStr(R.string.auth_request_submit))
              }

              TextButton(
                onClick = onSignOut,
                modifier = Modifier.fillMaxWidth().height(48.dp),
              ) {
                Text(lStr(R.string.auth_sign_out))
              }
            }

            is AdminAuthState.PendingApproval -> {
              RolePill(role = authState.request.requestedRole)
              Text(
                text = lStr(R.string.auth_pending_title),
                style = MaterialTheme.typography.titleMedium,
                fontWeight = FontWeight.Bold,
                textAlign = TextAlign.Center,
              )
              Text(
                text = lStr(R.string.auth_pending_message, lStr(roleLabelRes(authState.request.requestedRole))),
                style = MaterialTheme.typography.bodySmall,
                color = OpsTheme.colors.inkMuted,
                textAlign = TextAlign.Center,
              )
              Button(
                onClick = onRefreshStatus,
                enabled = !isSigningIn,
                modifier = Modifier
                  .fillMaxWidth()
                  .height(48.dp)
                  .testTag("check_approval_status_button"),
              ) {
                if (isSigningIn) {
                  CircularProgressIndicator(
                    modifier = Modifier.size(18.dp),
                    strokeWidth = 2.dp,
                    color = MaterialTheme.colorScheme.onPrimary,
                  )
                } else {
                  Icon(Icons.Rounded.Refresh, contentDescription = null, modifier = Modifier.size(18.dp))
                }
                Spacer(Modifier.width(8.dp))
                Text(lStr(R.string.auth_check_status))
              }
              OutlinedButton(
                onClick = onSignOut,
                modifier = Modifier.fillMaxWidth().height(48.dp),
              ) {
                Text(lStr(R.string.auth_sign_out))
              }
            }

            is AdminAuthState.AccessRejected -> {
              WarningBanner(message = lStr(R.string.auth_rejected_message), isCritical = true)
              Text(
                text = lStr(R.string.auth_rejected_title),
                style = MaterialTheme.typography.titleMedium,
                fontWeight = FontWeight.Bold,
                textAlign = TextAlign.Center,
              )
              OutlinedButton(
                onClick = onSignOut,
                modifier = Modifier.fillMaxWidth().height(48.dp),
              ) {
                Text(lStr(R.string.auth_sign_out))
              }
            }

            AdminAuthState.Suspended -> {
              WarningBanner(message = lStr(R.string.auth_suspended_message), isCritical = true)
              Text(
                text = lStr(R.string.auth_suspended_title),
                style = MaterialTheme.typography.titleMedium,
                fontWeight = FontWeight.Bold,
                textAlign = TextAlign.Center,
              )
              Button(
                onClick = onSignInClick,
                enabled = !isSigningIn,
                modifier = Modifier
                  .fillMaxWidth()
                  .height(50.dp)
                  .testTag("sign_in_google_button"),
              ) {
                Text(lStr(R.string.action_try_another_account))
              }
            }

            AdminAuthState.Unauthorized -> {
              WarningBanner(
                message = lStr(R.string.auth_unauthorized),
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
                Text(lStr(R.string.action_try_another_account))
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
                Text(lStr(R.string.action_sign_in_google))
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
                  Text(lStr(R.string.action_signing_in))
                } else {
                  Icon(Icons.Rounded.AccountCircle, contentDescription = null, modifier = Modifier.size(20.dp))
                  Spacer(Modifier.width(8.dp))
                  Text(lStr(R.string.action_sign_in_google), style = MaterialTheme.typography.titleSmall)
                }
              }
            }
          }

          if (authState == AdminAuthState.Unauthorized) {
            Text(
              lStr(R.string.auth_server_rules_note),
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
