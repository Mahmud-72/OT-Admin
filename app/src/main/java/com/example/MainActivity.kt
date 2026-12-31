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
import androidx.compose.material.icons.rounded.Group
import androidx.compose.material.icons.rounded.Lock
import androidx.compose.material.icons.rounded.LockOpen
import androidx.compose.material.icons.rounded.Refresh
import androidx.compose.material.icons.rounded.Settings
import androidx.compose.material.icons.rounded.SystemUpdate
import androidx.compose.material.icons.rounded.Tune
import androidx.compose.material3.Badge
import androidx.compose.material3.BadgedBox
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
import androidx.compose.runtime.CompositionLocalProvider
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
import com.example.core.AppLocaleHelper
import com.example.core.DisplaySanitizer
import com.example.core.InternetStatus
import com.example.core.SingleToastManager
import com.example.ui.components.DiffConfirmDialog
import com.example.ui.components.LocalDefaultDurationMinutes
import com.example.ui.components.LocalPreferredTimezoneId
import com.example.ui.components.NoInternetGateOverlay
import com.example.ui.components.RolePill
import com.example.ui.components.SettingsAndQuotaSheet
import com.example.ui.components.SwitchConfirmDialog
import com.example.ui.components.SwitchConfirmRequest
import com.example.ui.components.SwitchRiskLevel
import com.example.ui.components.WarningBanner
import com.example.ui.components.internetReasonToastRes
import com.example.ui.components.lStr
import com.example.ui.components.openInternetSettingsPanel
import com.example.ui.screens.AppLockScreen
import com.example.ui.screens.AuthGateScreen
import com.example.ui.screens.BroadcastScreen
import com.example.ui.screens.ControlsScreen
import com.example.ui.screens.InsightsScreen
import com.example.ui.screens.OverviewScreen
import com.example.ui.screens.PinSetupDialog
import com.example.ui.screens.ReleasesScreen
import com.example.ui.screens.TeamRolesScreen
import com.example.ui.theme.OpsTheme
import com.example.ui.theme.OtAdminTheme
import com.example.ui.viewmodel.AdminViewModel

private enum class AdminDestination(
  @androidx.annotation.StringRes val labelRes: Int,
  val selectedIcon: ImageVector,
  val unselectedIcon: ImageVector,
  val tag: String,
) {
  OVERVIEW(R.string.nav_overview, Icons.Rounded.Dashboard, Icons.Outlined.Dashboard, "nav_overview"),
  RELEASES(R.string.nav_releases, Icons.Rounded.SystemUpdate, Icons.Outlined.SystemUpdate, "nav_releases"),
  BROADCAST(R.string.nav_broadcast, Icons.Rounded.Campaign, Icons.Outlined.Campaign, "nav_broadcast"),
  CONTROLS(R.string.nav_controls, Icons.Rounded.Tune, Icons.Outlined.Tune, "nav_controls"),
  INSIGHTS(R.string.nav_insights, Icons.Rounded.Analytics, Icons.Outlined.Analytics, "nav_insights"),
}

class MainActivity : ComponentActivity() {
  override fun attachBaseContext(newBase: Context) {
    super.attachBaseContext(AppLocaleHelper.wrapContext(newBase, AppLocaleHelper.readSavedMode(newBase)))
  }

  override fun onCreate(savedInstanceState: Bundle?) {
    super.onCreate(savedInstanceState)
    enableEdgeToEdge()
    setContent {
      val vm: AdminViewModel = viewModel()
      val themeMode by vm.themeMode.collectAsStateWithLifecycle()
      val languageMode by vm.languageMode.collectAsStateWithLifecycle()
      OtAdminTheme(themeMode = themeMode, languageMode = languageMode) {
        OtAdminApp(vm = vm, hostActivity = this@MainActivity)
      }
    }
  }
}

@Composable
private fun OtAdminApp(vm: AdminViewModel, hostActivity: Activity) {
  val context = LocalContext.current
  val lifecycleOwner = LocalLifecycleOwner.current
  val internetState by vm.internetState.collectAsStateWithLifecycle()
  val blockedToastMessage = lStr(internetReasonToastRes(internetState.reason))

  // Lifecycle observer: monitor active internet only in foreground + auto-lock after 1 min away.
  DisposableEffect(lifecycleOwner) {
    val observer = LifecycleEventObserver { _, event ->
      when (event) {
        Lifecycle.Event.ON_START -> vm.onAppForegroundStarted()
        Lifecycle.Event.ON_STOP -> {
          SingleToastManager.cancel()
          vm.onAppBackgrounded()
        }
        Lifecycle.Event.ON_RESUME -> vm.onAppResumed()
        else -> Unit
      }
    }
    lifecycleOwner.lifecycle.addObserver(observer)
    onDispose { lifecycleOwner.lifecycle.removeObserver(observer) }
  }

  // Show a single debounced Toast clearly explaining WHY the user cannot enter.
  LaunchedEffect(internetState.checkSeq, internetState.status, internetState.reason) {
    if (internetState.status == InternetStatus.BLOCKED && internetState.checkSeq > 0L) {
      SingleToastManager.show(
        context = hostActivity,
        message = blockedToastMessage,
        forceShow = internetState.isManualRetry,
      )
    } else if (internetState.status == InternetStatus.CONNECTED) {
      SingleToastManager.cancel()
    }
  }

  val isInternetBlocked = internetState.status != InternetStatus.CONNECTED

  Box(modifier = Modifier.fillMaxSize()) {
    // Layer 1: Always keep the console mounted so unsaved drafts survive temporary drops.
    OtAdminMainContent(
      vm = vm,
      hostActivity = hostActivity,
      isInternetBlocked = isInternetBlocked,
    )

    // Layer 2: Opaque blocking gate when active internet is not yet verified.
    if (isInternetBlocked) {
      NoInternetGateOverlay(
        state = internetState,
        onRetry = { vm.recheckInternet(isManualRetry = true) },
        onOpenSettings = { openInternetSettingsPanel(context) },
      )
    }
  }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun OtAdminMainContent(
  vm: AdminViewModel,
  hostActivity: Activity,
  isInternetBlocked: Boolean,
) {
  val uiState by vm.uiState.collectAsStateWithLifecycle()
  val quota by vm.quota.collectAsStateWithLifecycle()
  val cacheTtlMin by vm.cacheTtlMinutes.collectAsStateWithLifecycle()
  val themeMode by vm.themeMode.collectAsStateWithLifecycle()
  val languageMode by vm.languageMode.collectAsStateWithLifecycle()
  val preferredTimezoneId by vm.preferredTimezoneId.collectAsStateWithLifecycle()
  val defaultDurationMin by vm.defaultDurationMinutes.collectAsStateWithLifecycle()
  val safeMode by vm.safeModeEnabled.collectAsStateWithLifecycle()
  val deviceLock by vm.deviceLockEnabled.collectAsStateWithLifecycle()
  val lockCancelledMsg = lStr(R.string.msg_publish_cancelled_lock)
  val safeModeLabel = lStr(R.string.switch_label_safe_mode)
  val safeModeOnImpact = lStr(R.string.switch_impact_safe_mode_on)
  val safeModeOffImpact = lStr(R.string.confirm_unlock_write_msg)
  val safeModeOffBtn = lStr(R.string.confirm_unlock_write_btn)

  val snackbarHostState = remember { SnackbarHostState() }
  var currentTab by remember { mutableStateOf(AdminDestination.OVERVIEW) }
  var insightsSubTab by remember { mutableIntStateOf(0) }
  var showSettings by remember { mutableStateOf(false) }
  var showTeamRoles by remember { mutableStateOf(false) }
  var pendingSafeModeConfirm by remember { mutableStateOf<SwitchConfirmRequest?>(null) }

  val caps = uiState.roleCapabilities
  val canWriteAny = caps.canEditVersionGate || caps.canWriteAnyControls ||
    caps.canWriteAnyLinksOrPresets || caps.canPublishNotices ||
    caps.canEditBroadcastDrafts || caps.canEditMetrics
  val visibleDestinations = remember(caps) {
    buildList {
      add(AdminDestination.OVERVIEW)
      if (caps.canViewReleasesTab) add(AdminDestination.RELEASES)
      if (caps.canViewBroadcastTab) add(AdminDestination.BROADCAST)
      if (caps.canViewControlsTab) add(AdminDestination.CONTROLS)
      if (caps.canViewInsightsTab) add(AdminDestination.INSIGHTS)
    }
  }

  LaunchedEffect(visibleDestinations) {
    if (currentTab !in visibleDestinations) {
      currentTab = AdminDestination.OVERVIEW
    }
  }

  LaunchedEffect(caps.canManageTeam) {
    if (!caps.canManageTeam) showTeamRoles = false
  }

  // Close floating dialog/sheet windows if internet drops so users cannot bypass the gate.
  LaunchedEffect(isInternetBlocked) {
    if (isInternetBlocked) {
      showSettings = false
      pendingSafeModeConfirm = null
    }
  }

  // Optional Device Credential Lock launcher for high-risk saves
  val deviceLockLauncher = rememberLauncherForActivityResult(
    contract = ActivityResultContracts.StartActivityForResult(),
  ) { result ->
    if (result.resultCode == Activity.RESULT_OK) {
      vm.confirmPendingDiff()
    } else {
      vm.showSnackbar(lockCancelledMsg)
    }
  }

  LaunchedEffect(uiState.snackbarMessage) {
    uiState.snackbarMessage?.let { msg ->
      snackbarHostState.showSnackbar(msg)
      vm.clearSnackbar()
    }
  }

  val requestSafeModeToggle: () -> Unit = {
    val nextValue = !safeMode
    pendingSafeModeConfirm = SwitchConfirmRequest(
      keyName = "safe_mode_read_only",
      title = safeModeLabel,
      newValue = nextValue,
      impactMessage = if (nextValue) safeModeOnImpact else safeModeOffImpact,
      riskLevel = if (nextValue) SwitchRiskLevel.STANDARD else SwitchRiskLevel.HIGH_RISK,
      confirmLabel = if (nextValue) null else safeModeOffBtn,
      onConfirm = { vm.toggleSafeMode(nextValue) },
    )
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
          isSubmittingRequest = uiState.isSubmittingAccessRequest,
          errorMessage = uiState.errorBanner,
          onSignInClick = { vm.signInWithGoogle(hostActivity) },
          onSubmitAccessRequest = vm::submitAccessRequest,
          onRefreshStatus = vm::refreshAccessStatus,
          onSignOut = vm::signOut,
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
          onForgotPinConfirmed = { vm.verifyForgotPinWithGoogle(hostActivity) },
          onClearError = vm::clearAppLockError,
        )
      }
    }
    if (uiState.showPinSetupModal && !isInternetBlocked) {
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
  CompositionLocalProvider(
    LocalPreferredTimezoneId provides preferredTimezoneId,
    LocalDefaultDurationMinutes provides defaultDurationMin,
  ) {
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
                  RolePill(role = caps.role)
                }
                Text(
                  text = when {
                    !canWriteAny -> lStr(R.string.role_read_only_badge)
                    safeMode -> lStr(R.string.topbar_safe_mode)
                    else -> lStr(R.string.topbar_write_mode, cacheTtlMin)
                  },
                  style = MaterialTheme.typography.labelSmall,
                  color = when {
                    !canWriteAny -> OpsTheme.colors.inkMuted
                    safeMode -> OpsTheme.colors.warning
                    else -> OpsTheme.colors.healthy
                  },
                )
              }
            },
            actions = {
              if (caps.canManageTeam) {
                IconButton(
                  onClick = {
                    showTeamRoles = true
                    vm.loadTeamAndRequests()
                  },
                  modifier = Modifier.testTag("topbar_team_button"),
                ) {
                  BadgedBox(
                    badge = {
                      if (uiState.pendingRequestsCount > 0) {
                        Badge { Text(uiState.pendingRequestsCount.toString()) }
                      }
                    },
                  ) {
                    Icon(Icons.Rounded.Group, contentDescription = lStr(R.string.team_title))
                  }
                }
              }
              if (canWriteAny) {
                IconButton(
                  onClick = requestSafeModeToggle,
                  modifier = Modifier.testTag("toggle_safe_mode_button"),
                ) {
                  Icon(
                    imageVector = if (safeMode) Icons.Rounded.Lock else Icons.Rounded.LockOpen,
                    contentDescription = lStr(if (safeMode) R.string.cd_unlock_write_mode else R.string.cd_enable_safe_mode),
                    tint = if (safeMode) OpsTheme.colors.warning else OpsTheme.colors.healthy,
                  )
                }
              }
              IconButton(
                onClick = { vm.refreshDashboard(forceRefresh = true) },
                modifier = Modifier.testTag("topbar_refresh_button"),
              ) {
                Icon(Icons.Rounded.Refresh, contentDescription = lStr(R.string.cd_refresh_dashboard))
              }
              IconButton(
                onClick = { showSettings = true },
                modifier = Modifier.testTag("open_settings_button"),
              ) {
                Icon(Icons.Rounded.Settings, contentDescription = lStr(R.string.cd_open_settings))
              }
            },
            colors = TopAppBarDefaults.topAppBarColors(
              containerColor = MaterialTheme.colorScheme.surface,
            ),
          )
          HorizontalDivider(color = OpsTheme.colors.border)
        }
      },
      bottomBar = {
        if (!useNavRail && !showTeamRoles) {
          Column {
            HorizontalDivider(color = OpsTheme.colors.border)
            NavigationBar(
              containerColor = MaterialTheme.colorScheme.surface,
              tonalElevation = 0.dp,
            ) {
              visibleDestinations.forEach { dest ->
                val selected = currentTab == dest
                NavigationBarItem(
                  selected = selected,
                  onClick = {
                    showTeamRoles = false
                    currentTab = dest
                  },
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
                        contentDescription = lStr(dest.labelRes),
                      )
                    }
                  },
                  label = {
                    Text(
                      text = lStr(dest.labelRes),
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
            visibleDestinations.forEach { dest ->
              val selected = !showTeamRoles && currentTab == dest
              NavigationRailItem(
                selected = selected,
                onClick = {
                  showTeamRoles = false
                  currentTab = dest
                },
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
                      contentDescription = lStr(dest.labelRes),
                    )
                  }
                },
                label = {
                  Text(
                    text = lStr(dest.labelRes),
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
                  Icon(Icons.Rounded.Close, contentDescription = lStr(R.string.cd_dismiss_error), modifier = Modifier.size(18.dp))
                }
              }
            }

            if (showTeamRoles && caps.canManageTeam) {
              TeamRolesScreen(
                state = uiState,
                onBack = { showTeamRoles = false },
                onRefresh = vm::loadTeamAndRequests,
                onApproveRequest = vm::approveAccessRequest,
                onRejectRequest = vm::rejectAccessRequest,
                onUpdateMember = vm::updateTeamMember,
              )
            } else when (currentTab) {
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
                onOpenTeamRoles = {
                  showTeamRoles = true
                  vm.loadTeamAndRequests()
                },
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
                onRepairLegacyNotices = vm::repairLegacyInAppNotices,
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

  pendingSafeModeConfirm?.let { req ->
    if (!isInternetBlocked) {
      SwitchConfirmDialog(
        request = req,
        onDismiss = { pendingSafeModeConfirm = null },
      )
    }
  }

  if (!isInternetBlocked) {
    uiState.pendingDiff?.let { pending ->
      DiffConfirmDialog(
        pending = pending,
        isSaving = uiState.isSaving,
        onDismiss = vm::dismissPendingDiff,
        onConfirm = {
          if (pending.isHighRisk && deviceLock) {
            val km = hostActivity.getSystemService(Context.KEYGUARD_SERVICE) as? KeyguardManager
            @Suppress("DEPRECATION")
            val intent = km?.createConfirmDeviceCredentialIntent(
              hostActivity.getString(R.string.confirm_unlock_write_title),
              DisplaySanitizer.friendlySectionName(pending.targetPath),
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
  }

  if (showSettings && !isInternetBlocked) {
    SettingsAndQuotaSheet(
      themeMode = themeMode,
      languageMode = languageMode,
      preferredTimezoneId = preferredTimezoneId,
      defaultDurationMinutes = defaultDurationMin,
      cacheTtlMinutes = cacheTtlMin,
      safeModeEnabled = safeMode,
      deviceLockEnabled = deviceLock,
      appLockConfig = uiState.appLockConfig,
      quota = quota,
      onSelectTheme = vm::setThemeMode,
      onSelectLanguage = vm::setLanguageMode,
      onSelectTimezone = vm::setPreferredTimezoneId,
      onSelectDefaultDuration = vm::setDefaultDurationMinutes,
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
      canInspectContract = uiState.roleCapabilities.canViewConfigHistory || uiState.roleCapabilities.isSuperAdmin,
      canRepairManifest = uiState.roleCapabilities.isSuperAdmin,
      canRepairNotices = uiState.roleCapabilities.canPublishNotices,
      isInspectingContract = uiState.isInspectingContract,
      isSavingRepair = uiState.isSaving,
      inspectorReport = uiState.inspectorReport,
      onRunContractInspector = vm::runContractInspector,
      onRepairSyncManifest = vm::repairSyncManifest,
      onRepairLegacyNotices = vm::repairLegacyInAppNotices,
    )
  }

  if (uiState.showPinSetupModal && !isInternetBlocked) {
    PinSetupDialog(
      initialPinLength = uiState.appLockConfig.pinLength,
      initialBiometric = uiState.appLockConfig.biometricEnabled,
      onSavePin = vm::saveNewAppLockPin,
      onDismiss = vm::dismissPinSetup,
    )
  }
  }
}
