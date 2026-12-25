package com.example

import android.app.Activity
import android.app.KeyguardManager
import android.content.Context
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Analytics
import androidx.compose.material.icons.outlined.Campaign
import androidx.compose.material.icons.outlined.Dashboard
import androidx.compose.material.icons.outlined.SystemUpdate
import androidx.compose.material.icons.outlined.Tune
import androidx.compose.material.icons.rounded.Analytics
import androidx.compose.material.icons.rounded.Campaign
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.Dashboard
import androidx.compose.material.icons.rounded.Lock
import androidx.compose.material.icons.rounded.LockOpen
import androidx.compose.material.icons.rounded.Refresh
import androidx.compose.material.icons.rounded.Settings
import androidx.compose.material.icons.rounded.SystemUpdate
import androidx.compose.material.icons.rounded.Tune
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.NavigationBar
import androidx.compose.material3.NavigationBarItem
import androidx.compose.material3.NavigationBarItemDefaults
import androidx.compose.material3.NavigationRail
import androidx.compose.material3.NavigationRailItem
import androidx.compose.material3.NavigationRailItemDefaults
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.compose.LocalLifecycleOwner
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import com.example.auth.AdminAuthState
import com.example.ui.components.ConfirmActionDialog
import com.example.ui.components.DiffConfirmDialog
import com.example.ui.components.SettingsAndQuotaSheet
import com.example.ui.components.WarningBanner
import com.example.ui.screens.AppLockScreen
import com.example.ui.screens.AuthGateScreen
import com.example.ui.screens.BroadcastScreen
import com.example.ui.screens.ControlsScreen
import com.example.ui.screens.InsightsScreen
import com.example.ui.screens.OverviewScreen
import com.example.ui.screens.PinSetupDialog
import com.example.ui.screens.ReleasesScreen
import com.example.ui.theme.OpsTheme
import com.example.ui.theme.OtAdminTheme
import com.example.ui.viewmodel.AdminViewModel

private enum class AdminDestination(
  val label: String,
  val selectedIcon: ImageVector,
  val unselectedIcon: ImageVector,
  val tag: String,
) {
  OVERVIEW("Overview", Icons.Rounded.Dashboard, Icons.Outlined.Dashboard, "nav_overview"),
  RELEASES("Releases", Icons.Rounded.SystemUpdate, Icons.Outlined.SystemUpdate, "nav_releases"),
  BROADCAST("Broadcast", Icons.Rounded.Campaign, Icons.Outlined.Campaign, "nav_broadcast"),
  CONTROLS("Controls", Icons.Rounded.Tune, Icons.Outlined.Tune, "nav_controls"),
  INSIGHTS("Insights", Icons.Rounded.Analytics, Icons.Outlined.Analytics, "nav_insights"),
}

class MainActivity : ComponentActivity() {
  override fun onCreate(savedInstanceState: Bundle?) {
    super.onCreate(savedInstanceState)
    enableEdgeToEdge()
    setContent {
      val vm: AdminViewModel = viewModel()
      val themeMode by vm.themeMode.collectAsStateWithLifecycle()
      OtAdminTheme(themeMode = themeMode) {
        OtAdminApp(vm)
      }
    }
  }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun OtAdminApp(vm: AdminViewModel) {
  val context = LocalContext.current
  val lifecycleOwner = LocalLifecycleOwner.current
  val uiState by vm.uiState.collectAsStateWithLifecycle()
  val quota by vm.quota.collectAsStateWithLifecycle()
  val cacheTtlMin by vm.cacheTtlMinutes.collectAsStateWithLifecycle()
  val themeMode by vm.themeMode.collectAsStateWithLifecycle()
  val safeMode by vm.safeModeEnabled.collectAsStateWithLifecycle()
  val deviceLock by vm.deviceLockEnabled.collectAsStateWithLifecycle()

  val snackbarHostState = remember { SnackbarHostState() }
  var currentTab by remember { mutableStateOf(AdminDestination.OVERVIEW) }
  var insightsSubTab by remember { mutableIntStateOf(0) }
  var showSettings by remember { mutableStateOf(false) }
  var showConfirmUnlockWriteMode by remember { mutableStateOf(false) }

  // Auto-lock lifecycle observer: records background time on ON_STOP, locks on ON_RESUME after 1 min
  DisposableEffect(lifecycleOwner) {
    val observer = LifecycleEventObserver { _, event ->
      when (event) {
        Lifecycle.Event.ON_STOP -> vm.onAppBackgrounded()
        Lifecycle.Event.ON_RESUME -> vm.onAppResumed()
        else -> Unit
      }
    }
    lifecycleOwner.lifecycle.addObserver(observer)
    onDispose { lifecycleOwner.lifecycle.removeObserver(observer) }
  }

  // Optional Device Credential Lock launcher for high-risk saves
  val deviceLockLauncher = rememberLauncherForActivityResult(
    contract = ActivityResultContracts.StartActivityForResult(),
  ) { result ->
    if (result.resultCode == Activity.RESULT_OK) {
      vm.confirmPendingDiff()
    } else {
      vm.showSnackbar("Publish cancelled — device unlock required.")
    }
  }

  LaunchedEffect(uiState.snackbarMessage) {
    uiState.snackbarMessage?.let { msg ->
      snackbarHostState.showSnackbar(msg)
      vm.clearSnackbar()
    }
  }

  val requestSafeModeToggle: () -> Unit = {
    if (safeMode) {
      showConfirmUnlockWriteMode = true
    } else {
      vm.toggleSafeMode(true)
    }
  }

  // 1. Minimal Google Sign-In Gate (zero hardcoded identity or project details)
  val auth = uiState.authState
  if (auth !is AdminAuthState.Authorized) {
    Scaffold(
      snackbarHost = { SnackbarHost(snackbarHostState) },
      contentWindowInsets = WindowInsets.safeDrawing,
    ) { innerPadding ->
      Box(modifier = Modifier.fillMaxSize().padding(innerPadding)) {
        AuthGateScreen(
          authState = auth,
          isSigningIn = uiState.isSigningIn,
          onSignInClick = { vm.signInWithGoogle(context) },
        )
      }
    }
    return
  }

  // 2. App Lock Gate (blocks all admin UI on cold launch or resume after 1 min)
  if (uiState.isAppLocked) {
    Scaffold(
      snackbarHost = { SnackbarHost(snackbarHostState) },
      contentWindowInsets = WindowInsets.safeDrawing,
    ) { innerPadding ->
      Box(modifier = Modifier.fillMaxSize().padding(innerPadding)) {
        AppLockScreen(
          lockConfig = uiState.appLockConfig,
          errorMessage = uiState.appLockError,
          isVerifyingForgotPin = uiState.isVerifyingForgotPin,
          onSubmitPin = vm::unlockWithPin,
          onBiometricUnlocked = vm::unlockWithBiometric,
          onForgotPinConfirmed = { vm.verifyForgotPinWithGoogle(context) },
          onClearError = vm::clearAppLockError,
        )
      }
    }
    if (uiState.showPinSetupModal) {
      PinSetupDialog(
        initialPinLength = uiState.appLockConfig.pinLength,
        initialBiometric = uiState.appLockConfig.biometricEnabled,
        onSavePin = vm::saveNewAppLockPin,
        onDismiss = vm::dismissPinSetup,
      )
    }
    return
  }

  // 3. Main Admin Console
  BoxWithConstraints(modifier = Modifier.fillMaxSize()) {
    val useNavRail = maxWidth >= 700.dp

    Scaffold(
      contentWindowInsets = WindowInsets.safeDrawing,
      snackbarHost = { SnackbarHost(snackbarHostState) },
      topBar = {
        Column {
          TopAppBar(
            title = {
              Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
                Row(
                  verticalAlignment = Alignment.CenterVertically,
                  horizontalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                  Text(
                    "OT Admin",
                    style = MaterialTheme.typography.titleLarge,
                    fontWeight = FontWeight.Bold,
                  )
                  Surface(
                    shape = RoundedCornerShape(999.dp),
                    color = MaterialTheme.colorScheme.primaryContainer,
                  ) {
                    Text(
                      text = currentTab.label,
                      style = MaterialTheme.typography.labelSmall,
                      fontWeight = FontWeight.Bold,
                      color = MaterialTheme.colorScheme.onPrimaryContainer,
                      modifier = Modifier.padding(horizontal = 8.dp, vertical = 2.dp),
                    )
                  }
                }
                Text(
                  if (safeMode) "Safe Mode · Read-Only" else "Write Mode Unlocked · TTL ${cacheTtlMin}m",
                  style = MaterialTheme.typography.labelSmall,
                  color = if (safeMode) OpsTheme.colors.warning else OpsTheme.colors.healthy,
                )
              }
            },
            actions = {
              IconButton(
                onClick = requestSafeModeToggle,
                modifier = Modifier.testTag("toggle_safe_mode_button"),
              ) {
                Icon(
                  imageVector = if (safeMode) Icons.Rounded.Lock else Icons.Rounded.LockOpen,
                  contentDescription = if (safeMode) "Unlock Write Mode" else "Enable Safe Mode",
                  tint = if (safeMode) OpsTheme.colors.warning else OpsTheme.colors.healthy,
                )
              }
              IconButton(
                onClick = { vm.refreshDashboard(forceRefresh = true) },
                modifier = Modifier.testTag("topbar_refresh_button"),
              ) {
                Icon(Icons.Rounded.Refresh, contentDescription = "Refresh dashboard")
              }
              IconButton(
                onClick = { showSettings = true },
                modifier = Modifier.testTag("open_settings_button"),
              ) {
                Icon(Icons.Rounded.Settings, contentDescription = "Settings and Security")
              }
            },
            colors = TopAppBarDefaults.topAppBarColors(
              containerColor = MaterialTheme.colorScheme.background,
            ),
          )
          HorizontalDivider(color = OpsTheme.colors.border)
        }
      },
      bottomBar = {
        if (!useNavRail) {
          Column {
            HorizontalDivider(color = OpsTheme.colors.border)
            NavigationBar(
              containerColor = MaterialTheme.colorScheme.surface,
              tonalElevation = 0.dp,
            ) {
              AdminDestination.entries.forEach { dest ->
                val selected = currentTab == dest
                NavigationBarItem(
                  selected = selected,
                  onClick = { currentTab = dest },
                  icon = {
                    Column(horizontalAlignment = Alignment.CenterHorizontally) {
                      Box(
                        modifier = Modifier
                          .width(24.dp)
                          .height(3.dp)
                          .clip(RoundedCornerShape(999.dp))
                          .background(
                            if (selected) MaterialTheme.colorScheme.primary
                            else MaterialTheme.colorScheme.surface.copy(alpha = 0f),
                          ),
                      )
                      Spacer(Modifier.height(4.dp))
                      Icon(
                        imageVector = if (selected) dest.selectedIcon else dest.unselectedIcon,
                        contentDescription = dest.label,
                      )
                    }
                  },
                  label = {
                    Text(
                      text = dest.label,
                      maxLines = 1,
                      fontWeight = if (selected) FontWeight.Bold else FontWeight.Medium,
                    )
                  },
                  colors = NavigationBarItemDefaults.colors(
                    selectedIconColor = MaterialTheme.colorScheme.primary,
                    selectedTextColor = MaterialTheme.colorScheme.primary,
                    indicatorColor = MaterialTheme.colorScheme.primaryContainer,
                    unselectedIconColor = MaterialTheme.colorScheme.onSurfaceVariant,
                    unselectedTextColor = MaterialTheme.colorScheme.onSurfaceVariant,
                  ),
                  modifier = Modifier.testTag(dest.tag),
                )
              }
            }
          }
        }
      },
    ) { innerPadding ->
      Row(
        modifier = Modifier
          .fillMaxSize()
          .padding(innerPadding),
      ) {
        if (useNavRail) {
          NavigationRail(
            modifier = Modifier.fillMaxHeight(),
            containerColor = MaterialTheme.colorScheme.surface,
          ) {
            Spacer(Modifier.height(8.dp))
            AdminDestination.entries.forEach { dest ->
              val selected = currentTab == dest
              NavigationRailItem(
                selected = selected,
                onClick = { currentTab = dest },
                icon = {
                  Row(verticalAlignment = Alignment.CenterVertically) {
                    if (selected) {
                      Box(
                        modifier = Modifier
                          .width(3.dp)
                          .height(20.dp)
                          .clip(RoundedCornerShape(999.dp))
                          .background(MaterialTheme.colorScheme.primary),
                      )
                      Spacer(Modifier.width(4.dp))
                    }
                    Icon(
                      imageVector = if (selected) dest.selectedIcon else dest.unselectedIcon,
                      contentDescription = dest.label,
                    )
                  }
                },
                label = {
                  Text(
                    text = dest.label,
                    fontWeight = if (selected) FontWeight.Bold else FontWeight.Medium,
                  )
                },
                colors = NavigationRailItemDefaults.colors(
                  selectedIconColor = MaterialTheme.colorScheme.primary,
                  selectedTextColor = MaterialTheme.colorScheme.primary,
                  indicatorColor = MaterialTheme.colorScheme.primaryContainer,
                  unselectedIconColor = MaterialTheme.colorScheme.onSurfaceVariant,
                  unselectedTextColor = MaterialTheme.colorScheme.onSurfaceVariant,
                ),
                modifier = Modifier.testTag(dest.tag),
              )
            }
          }
          Box(
            modifier = Modifier
              .width(1.dp)
              .fillMaxHeight()
              .background(OpsTheme.colors.border),
          )
        }

        Box(
          modifier = Modifier
            .weight(1f)
            .fillMaxHeight(),
          contentAlignment = Alignment.TopCenter,
        ) {
          Column(
            modifier = Modifier
              .widthIn(max = 840.dp)
              .fillMaxWidth(),
          ) {
            AnimatedVisibility(visible = !uiState.errorBanner.isNullOrBlank()) {
              Box(modifier = Modifier.padding(horizontal = 16.dp, vertical = 6.dp)) {
                WarningBanner(message = uiState.errorBanner.orEmpty(), isCritical = true)
                IconButton(
                  onClick = { vm.clearError() },
                  modifier = Modifier.align(Alignment.TopEnd),
                ) {
                  Icon(Icons.Rounded.Close, contentDescription = "Dismiss error", modifier = Modifier.size(18.dp))
                }
              }
            }

            when (currentTab) {
              AdminDestination.OVERVIEW -> OverviewScreen(
                state = uiState,
                quota = quota,
                cacheTtlMin = cacheTtlMin,
                safeModeEnabled = safeMode,
                onRefresh = { vm.refreshDashboard(forceRefresh = true) },
                onToggleSafeMode = requestSafeModeToggle,
                onJumpBroadcast = { currentTab = AdminDestination.BROADCAST },
                onJumpSnapshots = {
                  insightsSubTab = 0
                  currentTab = AdminDestination.INSIGHTS
                },
                onOpenBackupPack = {
                  insightsSubTab = 2
                  currentTab = AdminDestination.INSIGHTS
                },
                onRunHealthPing = { vm.runDiagnosticsPing() },
              )

              AdminDestination.RELEASES -> ReleasesScreen(
                state = uiState,
                onUpdateDraft = vm::updateVersionDraft,
                onResetDraft = vm::resetVersionDraft,
                onRequestSave = vm::requestSaveVersionControl,
                onImportJson = vm::importVersionControlJson,
                onLoadHistory = vm::fetchConfigHistory,
                onRestoreHistory = vm::restoreHistoryIntoDraft,
                onLoadNotices = { vm.loadExtendedConfigs(forceRefresh = false) },
                onSaveNotices = vm::saveInAppNoticesList,
                onNotify = vm::showSnackbar,
              )

              AdminDestination.BROADCAST -> BroadcastScreen(
                state = uiState,
                onUpdateEditor = vm::updateAnnouncementEditor,
                onLoadDraft = vm::loadAnnouncementIntoEditor,
                onResetEditor = vm::resetAnnouncementEditor,
                onSaveDraft = vm::saveAnnouncementDraft,
                onLoadHistory = vm::fetchAnnouncements,
                onDeleteDraft = vm::deleteAnnouncementDraft,
                onNotify = vm::showSnackbar,
              )

              AdminDestination.CONTROLS -> ControlsScreen(
                state = uiState,
                onUpdateFlags = vm::updateRemoteFlagsDraft,
                onRequestSaveFlags = vm::requestSaveRemoteFlags,
                onUpdateLinks = vm::updateSupportLinksDraft,
                onRequestSaveLinks = vm::requestSaveSupportLinks,
                onUpdatePresets = vm::updateDomainPresetsDraft,
                onRequestSavePresets = vm::requestSaveDomainPresets,
                onLoadExtended = { vm.loadExtendedConfigs(forceRefresh = false) },
              )

              AdminDestination.INSIGHTS -> InsightsScreen(
                state = uiState,
                initialSubTab = insightsSubTab,
                onUpsertSnapshot = vm::upsertMetricsSnapshot,
                onDeleteSnapshot = vm::deleteMetricsSnapshot,
                onImportCsv = vm::importSnapshotsFromCsv,
                onLoadAuditLogs = vm::fetchAuditLogs,
                onRunPing = vm::runDiagnosticsPing,
                onExportBackupPack = vm::buildBackupPackJson,
                onImportBackupPack = vm::importUnifiedBackupPack,
                onClearCache = vm::clearLocalCache,
                onNotify = vm::showSnackbar,
              )
            }
          }
        }
      }
    }
  }

  if (showConfirmUnlockWriteMode) {
    ConfirmActionDialog(
      title = "Unlock Write Mode?",
      message = "Turning off Safe Mode allows editing and publishing live configurations to production. Continue?",
      confirmLabel = "Unlock Write Mode",
      isDestructive = true,
      onConfirm = { vm.toggleSafeMode(false) },
      onDismiss = { showConfirmUnlockWriteMode = false },
    )
  }

  uiState.pendingDiff?.let { pending ->
    DiffConfirmDialog(
      pending = pending,
      isSaving = uiState.isSaving,
      onDismiss = vm::dismissPendingDiff,
      onConfirm = {
        if (pending.isHighRisk && deviceLock) {
          val km = context.getSystemService(Context.KEYGUARD_SERVICE) as? KeyguardManager
          @Suppress("DEPRECATION")
          val intent = km?.createConfirmDeviceCredentialIntent(
            "Confirm High-Risk Admin Action",
            "Authenticate to publish changes to ${pending.targetPath}",
          )
          if (intent != null) {
            deviceLockLauncher.launch(intent)
          } else {
            vm.confirmPendingDiff()
          }
        } else {
          vm.confirmPendingDiff()
        }
      },
    )
  }

  if (showSettings) {
    SettingsAndQuotaSheet(
      themeMode = themeMode,
      cacheTtlMinutes = cacheTtlMin,
      safeModeEnabled = safeMode,
      deviceLockEnabled = deviceLock,
      appLockConfig = uiState.appLockConfig,
      quota = quota,
      onSelectTheme = vm::setThemeMode,
      onSelectTtl = vm::setCacheTtlMinutes,
      onToggleSafeMode = vm::toggleSafeMode,
      onToggleDeviceLock = vm::setDeviceLockEnabled,
      onOpenPinSetup = {
        showSettings = false
        vm.openPinSetup()
      },
      onToggleBiometric = vm::toggleBiometricLock,
      onDisableAppLock = vm::disableAppLock,
      onLockNow = vm::lockAppNow,
      onClearCache = vm::clearLocalCache,
      onSignOut = vm::signOut,
      onDismiss = { showSettings = false },
    )
  }

  if (uiState.showPinSetupModal) {
    PinSetupDialog(
      initialPinLength = uiState.appLockConfig.pinLength,
      initialBiometric = uiState.appLockConfig.biometricEnabled,
      onSavePin = vm::saveNewAppLockPin,
      onDismiss = vm::dismissPinSetup,
    )
  }
}
