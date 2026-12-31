package com.example.ui.viewmodel

import android.app.Application
import android.content.Context
import androidx.annotation.StringRes
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.example.R
import com.example.auth.AdminAuthManager
import com.example.auth.AdminAuthState
import com.example.core.ActiveInternetMonitor
import com.example.core.AdminConstants
import com.example.core.AppLanguageMode
import com.example.core.AppLocaleHelper
import com.example.core.CsvAndBackupHelper
import com.example.core.DiffEngine
import com.example.core.DisplaySanitizer
import com.example.core.FirebaseConfigResolver
import com.example.core.FirebaseEnvironmentStatus
import com.example.core.InternetGateState
import com.example.core.InternetStatus
import com.example.core.PreFlightValidator
import com.example.core.WorldTimeHelper
import com.example.data.AdminCacheAndQuotaStore
import com.example.data.AdminFirestoreRepository
import com.example.model.AccessRequestEntry
import com.example.model.AccessRequestStatus
import com.example.model.AdminMemberProfile
import com.example.model.AdminRole
import com.example.model.AnnouncementDraft
import com.example.model.AppLockConfig
import com.example.model.AuditLogEntry
import com.example.model.ConfigHistoryEntry
import com.example.model.ContractInspectorReport
import com.example.model.DomainPresetsConfig
import com.example.model.FieldDiff
import com.example.model.InAppNoticeItem
import com.example.model.MemberStatus
import com.example.model.MetricsSnapshot
import com.example.model.RemoteFlagsConfig
import com.example.model.RoleCapabilities
import com.example.model.RoleCapabilitiesResolver
import com.example.model.SparkQuotaState
import com.example.model.SupportLinksConfig
import com.example.model.SyncManifest
import com.example.model.VersionControlConfig
import com.example.security.AppLockCrypto
import com.example.ui.theme.ThemeMode
import com.google.firebase.firestore.DocumentSnapshot
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import org.json.JSONObject

data class PendingPublishDiff(
  val title: String,
  val targetPath: String,
  val isHighRisk: Boolean = false,
  val riskWarning: String? = null,
  val requireTypedKeyword: String? = null,
  val successHint: String? = null,
  val diffs: List<FieldDiff>,
  val onConfirm: suspend () -> Result<Unit>,
)

data class AdminUiState(
  val envStatus: FirebaseEnvironmentStatus,
  val authState: AdminAuthState = AdminAuthState.Checking,
  val isSigningIn: Boolean = false,
  val isRefreshing: Boolean = false,
  val appLockConfig: AppLockConfig = AppLockConfig(),
  val isAppLocked: Boolean = false,
  val appLockError: String? = null,
  val isVerifyingForgotPin: Boolean = false,
  val showPinSetupModal: Boolean = false,
  val cloudUsersCount: Long? = null,
  val usersCountFetchedAtMs: Long = 0L,
  val versionBaseline: VersionControlConfig = VersionControlConfig(),
  val versionDraft: VersionControlConfig = VersionControlConfig(),
  val versionFetchedAtMs: Long = 0L,
  val remoteFlagsBaseline: RemoteFlagsConfig = RemoteFlagsConfig(),
  val remoteFlagsDraft: RemoteFlagsConfig = RemoteFlagsConfig(),
  val remoteFlagsFetchedAtMs: Long = 0L,
  val inAppNotices: List<InAppNoticeItem> = emptyList(),
  val legacyNoticesWarning: String? = null,
  val inspectorReport: ContractInspectorReport? = null,
  val isInspectingContract: Boolean = false,
  val supportLinksBaseline: SupportLinksConfig = SupportLinksConfig(),
  val supportLinksDraft: SupportLinksConfig = SupportLinksConfig(),
  val domainPresetsBaseline: DomainPresetsConfig = DomainPresetsConfig(),
  val domainPresetsDraft: DomainPresetsConfig = DomainPresetsConfig(),
  val announcements: List<AnnouncementDraft> = emptyList(),
  val announcementsHasMore: Boolean = false,
  val announcementEditor: AnnouncementDraft = AnnouncementDraft(),
  val snapshots: List<MetricsSnapshot> = emptyList(),
  val snapshotsFetchedAtMs: Long = 0L,
  val configHistory: List<ConfigHistoryEntry> = emptyList(),
  val configHistoryHasMore: Boolean = false,
  val auditLogs: List<AuditLogEntry> = emptyList(),
  val auditLogsHasMore: Boolean = false,
  val diagnosticsLatencyMs: Long? = null,
  val diagnosticsMessage: String? = null,
  val cacheStatsSummary: String = "",
  val errorBanner: String? = null,
  val snackbarMessage: String? = null,
  val pendingDiff: PendingPublishDiff? = null,
  val isSaving: Boolean = false,
  val syncManifest: SyncManifest = SyncManifest(),
  val currentMemberProfile: AdminMemberProfile? = null,
  val roleCapabilities: RoleCapabilities = RoleCapabilities(),
  val teamMembers: List<AdminMemberProfile> = emptyList(),
  val accessRequests: List<AccessRequestEntry> = emptyList(),
  val isLoadingTeam: Boolean = false,
  val isSubmittingAccessRequest: Boolean = false,
) {
  val pendingRequestsCount: Int
    get() = accessRequests.count { it.status == AccessRequestStatus.PENDING }
}

class AdminViewModel(application: Application) : AndroidViewModel(application) {
  val cacheStore = AdminCacheAndQuotaStore(application)
  private val authManager = AdminAuthManager(application, cacheStore)
  private val repository = AdminFirestoreRepository(application, cacheStore)
  private val internetMonitor = ActiveInternetMonitor(application)

  val quota: StateFlow<SparkQuotaState> = cacheStore.quota
  val cacheTtlMinutes: StateFlow<Int> = cacheStore.cacheTtlMinutes
  val themeMode: StateFlow<ThemeMode> = cacheStore.themeMode
  val languageMode: StateFlow<AppLanguageMode> = cacheStore.languageMode
  val safeModeEnabled: StateFlow<Boolean> = cacheStore.safeModeEnabled
  val deviceLockEnabled: StateFlow<Boolean> = cacheStore.deviceLockEnabled
  val preferredTimezoneId: StateFlow<String> = cacheStore.preferredTimezoneId
  val defaultDurationMinutes: StateFlow<Int> = cacheStore.defaultDurationMinutes
  val internetState: StateFlow<InternetGateState> = internetMonitor.state

  private fun localizedStr(@StringRes id: Int, vararg args: Any): String {
    val ctx = AppLocaleHelper.wrapContext(getApplication(), cacheStore.languageMode.value)
    return AppLocaleHelper.formatLocalized(ctx.resources, id, *args)
  }

  private val _uiState = MutableStateFlow(
    AdminUiState(envStatus = FirebaseConfigResolver.inspect(application)),
  )
  val uiState: StateFlow<AdminUiState> = _uiState.asStateFlow()

  private var announcementsCursor: DocumentSnapshot? = null
  private var historyCursor: DocumentSnapshot? = null
  private var auditCursor: DocumentSnapshot? = null
  private var hasStartedInitialAuth = false

  init {
    hydrateFromCache()
    viewModelScope.launch {
      internetMonitor.state.collect { net ->
        if (net.status == InternetStatus.CONNECTED && !hasStartedInitialAuth) {
          hasStartedInitialAuth = true
          checkAuthOnLaunch()
        }
      }
    }
  }

  private fun hydrateFromCache() {
    val usersCached = cacheStore.readUsersCount()
    val vcCached = cacheStore.readVersionControl()
    val flagsCached = cacheStore.readRemoteFlags()
    val noticesCached = cacheStore.readInAppNotices()
    val linksCached = cacheStore.readSupportLinks()
    val presetsCached = cacheStore.readDomainPresets()
    val snapsCached = cacheStore.readSnapshots()
    val lockCached = cacheStore.readAppLockConfig() ?: AppLockConfig()
    _uiState.update { state ->
      state.copy(
        appLockConfig = lockCached,
        isAppLocked = lockCached.lockEnabled && lockCached.pinHash.isNotBlank(),
        cloudUsersCount = usersCached?.value,
        usersCountFetchedAtMs = usersCached?.fetchedAtEpochMs ?: 0L,
        versionBaseline = vcCached?.value ?: state.versionBaseline,
        versionDraft = vcCached?.value ?: state.versionDraft,
        versionFetchedAtMs = vcCached?.fetchedAtEpochMs ?: 0L,
        remoteFlagsBaseline = flagsCached?.value ?: state.remoteFlagsBaseline,
        remoteFlagsDraft = flagsCached?.value ?: state.remoteFlagsDraft,
        remoteFlagsFetchedAtMs = flagsCached?.fetchedAtEpochMs ?: 0L,
        inAppNotices = noticesCached?.value ?: state.inAppNotices,
        supportLinksBaseline = linksCached?.value ?: state.supportLinksBaseline,
        supportLinksDraft = linksCached?.value ?: state.supportLinksDraft,
        domainPresetsBaseline = presetsCached?.value ?: state.domainPresetsBaseline,
        domainPresetsDraft = presetsCached?.value ?: state.domainPresetsDraft,
        snapshots = snapsCached?.value ?: state.snapshots,
        snapshotsFetchedAtMs = snapsCached?.fetchedAtEpochMs ?: 0L,
        cacheStatsSummary = cacheStore.cacheStatsSummary(),
      )
    }
  }

  private fun checkAuthOnLaunch() {
    viewModelScope.launch {
      val state = authManager.attemptSilentSignIn()
      applyAuthState(state)
    }
  }

  private fun applyAuthState(state: AdminAuthState) {
    if (state is AdminAuthState.Authorized) {
      val caps = RoleCapabilitiesResolver.resolve(state.memberProfile)
      _uiState.update {
        it.copy(
          authState = state,
          isSigningIn = false,
          currentMemberProfile = state.memberProfile,
          roleCapabilities = caps,
        )
      }
      syncAppLockFromFirestore()
      refreshDashboard(forceRefresh = false)
      if (caps.canManageTeam) {
        loadTeamAndRequests()
      }
    } else {
      _uiState.update {
        it.copy(
          authState = state,
          isSigningIn = false,
          currentMemberProfile = null,
          roleCapabilities = RoleCapabilities(),
        )
      }
    }
  }

  private fun syncAppLockFromFirestore() {
    viewModelScope.launch {
      repository.fetchAppLockConfig().onSuccess { remoteCfg ->
        _uiState.update { s ->
          val shouldLock = remoteCfg.lockEnabled && remoteCfg.pinHash.isNotBlank() &&
            (s.isAppLocked || !s.appLockConfig.lockEnabled)
          s.copy(appLockConfig = remoteCfg, isAppLocked = shouldLock)
        }
      }
    }
  }

  fun onAppForegroundStarted() {
    internetMonitor.startForegroundMonitoring()
  }

  fun onAppBackgrounded() {
    internetMonitor.stopForegroundMonitoring()
    cacheStore.setLastBackgroundAtMs(System.currentTimeMillis())
  }

  fun onAppResumed() {
    val cfg = _uiState.value.appLockConfig
    if (cfg.lockEnabled && cfg.pinHash.isNotBlank()) {
      val bgAt = cacheStore.getLastBackgroundAtMs()
      if (bgAt > 0L && (System.currentTimeMillis() - bgAt) >= AdminConstants.AUTO_LOCK_BACKGROUND_MS) {
        _uiState.update { it.copy(isAppLocked = true, appLockError = null) }
      }
    }
    if (internetMonitor.state.value.status != InternetStatus.CONNECTED) {
      internetMonitor.checkNow(isManualRetry = false, isSilentRecheck = false)
    }
  }

  fun recheckInternet(isManualRetry: Boolean = false) {
    internetMonitor.checkNow(isManualRetry = isManualRetry, isSilentRecheck = false)
  }

  fun lockAppNow() {
    val cfg = _uiState.value.appLockConfig
    if (cfg.lockEnabled && cfg.pinHash.isNotBlank()) {
      _uiState.update { it.copy(isAppLocked = true, appLockError = null) }
    }
  }

  fun unlockWithPin(pin: String) {
    val auth = _uiState.value.authState
    if (auth !is AdminAuthState.Authorized) return
    val cfg = _uiState.value.appLockConfig
    val now = System.currentTimeMillis()
    if (cfg.lockedUntilMs > now) {
      val sec = ((cfg.lockedUntilMs - now) / 1000L).coerceAtLeast(1L)
      _uiState.update { it.copy(appLockError = localizedStr(R.string.msg_pin_locked, sec)) }
      return
    }
    if (AppLockCrypto.verifyPin(pin, cfg, auth.user.uid)) {
      val resetCfg = cfg.copy(failedAttempts = 0, lockedUntilMs = 0L)
      cacheStore.saveAppLockConfig(resetCfg)
      _uiState.update { it.copy(isAppLocked = false, appLockConfig = resetCfg, appLockError = null) }
      if (cfg.failedAttempts > 0) {
        viewModelScope.launch { repository.saveAppLockConfig(resetCfg) }
      }
    } else {
      val nextFailed = cfg.failedAttempts + 1
      val lockUntil = AppLockCrypto.computeLockoutUntilMs(nextFailed, now)
      val updatedCfg = cfg.copy(failedAttempts = nextFailed, lockedUntilMs = lockUntil)
      cacheStore.saveAppLockConfig(updatedCfg)
      val remaining = (AdminConstants.PIN_MAX_ATTEMPTS - nextFailed).coerceAtLeast(0)
      val msg = if (lockUntil > now) {
        localizedStr(R.string.msg_pin_too_many, (lockUntil - now) / 1000L)
      } else {
        localizedStr(R.string.msg_pin_wrong, remaining)
      }
      _uiState.update { it.copy(appLockConfig = updatedCfg, appLockError = msg) }
      if (lockUntil > now) {
        viewModelScope.launch { repository.saveAppLockConfig(updatedCfg) }
      }
    }
  }

  fun unlockWithBiometric() {
    val cfg = _uiState.value.appLockConfig.copy(failedAttempts = 0, lockedUntilMs = 0L)
    cacheStore.saveAppLockConfig(cfg)
    _uiState.update { it.copy(isAppLocked = false, appLockConfig = cfg, appLockError = null) }
  }

  fun openPinSetup() {
    _uiState.update { it.copy(showPinSetupModal = true) }
  }

  fun dismissPinSetup() {
    _uiState.update { it.copy(showPinSetupModal = false) }
  }

  fun saveNewAppLockPin(pin: String, pinLength: Int, biometricEnabled: Boolean) {
    val auth = _uiState.value.authState
    if (auth !is AdminAuthState.Authorized) return
    val salt = AppLockCrypto.generateSaltHex()
    val hash = AppLockCrypto.hashPin(pin, salt, auth.user.uid)
    val cfg = AppLockConfig(
      lockEnabled = true,
      pinLength = if (pinLength == 4) 4 else 6,
      pinHash = hash,
      pinSalt = salt,
      biometricEnabled = biometricEnabled,
      failedAttempts = 0,
      lockedUntilMs = 0L,
      updatedAtEpochMs = System.currentTimeMillis(),
    )
    viewModelScope.launch {
      _uiState.update { it.copy(isSaving = true, showPinSetupModal = false) }
      repository.saveAppLockConfig(cfg).onSuccess {
        _uiState.update {
          it.copy(
            isSaving = false,
            appLockConfig = cfg,
            isAppLocked = false,
            appLockError = null,
            snackbarMessage = localizedStr(R.string.msg_pin_saved, cfg.pinLength),
          )
        }
      }.onFailure { err ->
        _uiState.update { it.copy(isSaving = false, errorBanner = err.message) }
      }
    }
  }

  fun toggleBiometricLock(enabled: Boolean) {
    val cfg = _uiState.value.appLockConfig
    if (!cfg.lockEnabled) {
      openPinSetup()
      return
    }
    val updated = cfg.copy(biometricEnabled = enabled)
    viewModelScope.launch {
      repository.saveAppLockConfig(updated).onSuccess {
        _uiState.update {
          it.copy(
            appLockConfig = updated,
            snackbarMessage = localizedStr(if (enabled) R.string.msg_bio_on else R.string.msg_bio_off),
          )
        }
      }.onFailure { err -> _uiState.update { it.copy(errorBanner = err.message) } }
    }
  }

  fun disableAppLock() {
    val cleared = AppLockConfig(lockEnabled = false, biometricEnabled = false)
    viewModelScope.launch {
      repository.saveAppLockConfig(cleared).onSuccess {
        cacheStore.clearAppLockConfig()
        _uiState.update {
          it.copy(
            appLockConfig = cleared,
            isAppLocked = false,
            appLockError = null,
            snackbarMessage = localizedStr(R.string.msg_lock_disabled),
          )
        }
      }.onFailure { err -> _uiState.update { it.copy(errorBanner = err.message) } }
    }
  }

  fun verifyForgotPinWithGoogle(hostContext: Context) {
    val auth = _uiState.value.authState
    if (auth !is AdminAuthState.Authorized) return
    viewModelScope.launch {
      _uiState.update { it.copy(isVerifyingForgotPin = true, appLockError = null) }
      authManager.reverifyCurrentUser(hostContext, auth.user.uid).onSuccess {
        val cleared = AppLockConfig(lockEnabled = false, biometricEnabled = false)
        repository.saveAppLockConfig(cleared)
        cacheStore.clearAppLockConfig()
        _uiState.update {
          it.copy(
            isVerifyingForgotPin = false,
            isAppLocked = false,
            appLockConfig = cleared,
            showPinSetupModal = true,
            snackbarMessage = localizedStr(R.string.msg_pin_verified_reset),
          )
        }
      }.onFailure { err ->
        _uiState.update { it.copy(isVerifyingForgotPin = false, appLockError = err.message ?: "Verification failed.") }
      }
    }
  }

  fun signInWithGoogle(activityContext: Context) {
    viewModelScope.launch {
      _uiState.update { it.copy(isSigningIn = true, errorBanner = null) }
      val result = authManager.signInInteractive(activityContext)
      applyAuthState(result)
    }
  }

  fun submitAccessRequest(displayName: String, requestedRole: AdminRole, note: String) {
    val auth = _uiState.value.authState
    if (auth !is AdminAuthState.RequestAccessNeeded) return
    viewModelScope.launch {
      _uiState.update { it.copy(isSubmittingAccessRequest = true, errorBanner = null) }
      authManager.submitAccessRequest(auth.user, displayName, requestedRole, note)
        .onSuccess { entry ->
          _uiState.update {
            it.copy(
              isSubmittingAccessRequest = false,
              authState = AdminAuthState.PendingApproval(auth.user, entry),
              snackbarMessage = localizedStr(R.string.msg_access_request_sent),
            )
          }
        }
        .onFailure { err ->
          _uiState.update {
            it.copy(
              isSubmittingAccessRequest = false,
              errorBanner = err.message ?: "Could not submit request.",
            )
          }
        }
    }
  }

  fun refreshAccessStatus() {
    val user = when (val a = _uiState.value.authState) {
      is AdminAuthState.PendingApproval -> a.user
      is AdminAuthState.AccessRejected -> a.user
      is AdminAuthState.RequestAccessNeeded -> a.user
      else -> return
    }
    viewModelScope.launch {
      _uiState.update { it.copy(isSigningIn = true, errorBanner = null) }
      val fresh = authManager.verifyRoleViaFirestoreRules(user)
      applyAuthState(fresh)
    }
  }

  fun signOut() {
    viewModelScope.launch {
      authManager.signOut()
      _uiState.update {
        it.copy(
          authState = AdminAuthState.SignedOut,
          currentMemberProfile = null,
          roleCapabilities = RoleCapabilities(),
          teamMembers = emptyList(),
          accessRequests = emptyList(),
          isAppLocked = false,
          appLockError = null,
          errorBanner = null,
          snackbarMessage = localizedStr(R.string.msg_signed_out),
        )
      }
    }
  }

  fun setThemeMode(mode: ThemeMode) = cacheStore.setThemeMode(mode)

  fun setLanguageMode(mode: AppLanguageMode) {
    cacheStore.setLanguageMode(mode)
    showSnackbar(localizedStr(R.string.msg_language_updated))
  }

  fun setCacheTtlMinutes(min: Int) {
    cacheStore.setCacheTtlMinutes(min)
    showSnackbar(localizedStr(R.string.msg_cache_ttl_set, min))
  }

  fun toggleSafeMode(enabled: Boolean) {
    cacheStore.setSafeModeEnabled(enabled)
    showSnackbar(localizedStr(if (enabled) R.string.msg_safe_mode_on else R.string.msg_write_mode_unlocked))
  }

  fun setDeviceLockEnabled(enabled: Boolean) {
    cacheStore.setDeviceLockEnabled(enabled)
    showSnackbar(localizedStr(if (enabled) R.string.msg_device_lock_on else R.string.msg_device_lock_off))
  }

  fun setPreferredTimezoneId(tzId: String) {
    cacheStore.setPreferredTimezoneId(tzId)
    showSnackbar(localizedStr(R.string.msg_timezone_updated, tzId))
  }

  fun setDefaultDurationMinutes(minutes: Int) {
    cacheStore.setDefaultDurationMinutes(minutes)
    showSnackbar(localizedStr(R.string.msg_default_duration_updated, WorldTimeHelper.formatCompactDuration(minutes)))
  }

  fun clearLocalCache() {
    if (!_uiState.value.roleCapabilities.canClearCache) {
      showSnackbar(localizedStr(R.string.msg_action_restricted))
      return
    }
    cacheStore.clearAllCache()
    _uiState.update {
      it.copy(
        usersCountFetchedAtMs = 0L,
        versionFetchedAtMs = 0L,
        remoteFlagsFetchedAtMs = 0L,
        snapshotsFetchedAtMs = 0L,
        cacheStatsSummary = cacheStore.cacheStatsSummary(),
        snackbarMessage = localizedStr(R.string.msg_cache_cleared),
      )
    }
  }

  fun refreshDashboard(forceRefresh: Boolean = true) {
    if (_uiState.value.authState !is AdminAuthState.Authorized) return
    viewModelScope.launch {
      _uiState.update { it.copy(isRefreshing = true, errorBanner = null) }
      val errors = mutableListOf<String>()

      repository.fetchCloudUsersCount(forceRefresh).onSuccess { count ->
        _uiState.update { it.copy(cloudUsersCount = count, usersCountFetchedAtMs = cacheStore.readUsersCount()?.fetchedAtEpochMs ?: System.currentTimeMillis()) }
      }.onFailure { errors.add(it.message ?: "Users count failed") }

      if (_uiState.value.roleCapabilities.canViewVersionGate) {
        repository.fetchVersionControl(forceRefresh).onSuccess { cfg ->
          _uiState.update { it.copy(versionBaseline = cfg, versionDraft = cfg, versionFetchedAtMs = cacheStore.readVersionControl()?.fetchedAtEpochMs ?: System.currentTimeMillis()) }
        }.onFailure { errors.add(it.message ?: "Version config failed") }
      }

      if (_uiState.value.roleCapabilities.canViewControlsTab || _uiState.value.roleCapabilities.isSuperAdmin) {
        repository.fetchRemoteFlags(forceRefresh).onSuccess { cfg ->
          _uiState.update { it.copy(remoteFlagsBaseline = cfg, remoteFlagsDraft = cfg, remoteFlagsFetchedAtMs = cacheStore.readRemoteFlags()?.fetchedAtEpochMs ?: System.currentTimeMillis()) }
        }.onFailure { errors.add(it.message ?: "Remote flags failed") }
      }

      repository.fetchMetricsSnapshots(forceRefresh).onSuccess { list ->
        _uiState.update { it.copy(snapshots = list, snapshotsFetchedAtMs = cacheStore.readSnapshots()?.fetchedAtEpochMs ?: System.currentTimeMillis()) }
      }.onFailure { errors.add(it.message ?: "Metrics snapshots failed") }

      _uiState.update {
        it.copy(
          isRefreshing = false,
          cacheStatsSummary = cacheStore.cacheStatsSummary(),
          errorBanner = errors.firstOrNull(),
          snackbarMessage = if (forceRefresh && errors.isEmpty()) localizedStr(R.string.msg_synced_on_demand) else null,
        )
      }
    }
  }

  fun loadExtendedConfigs(forceRefresh: Boolean = false) {
    if (_uiState.value.authState !is AdminAuthState.Authorized) return
    viewModelScope.launch {
      repository.fetchInAppNoticesSafe(forceRefresh).onSuccess { res ->
        _uiState.update { it.copy(inAppNotices = res.items, legacyNoticesWarning = res.warningMessage) }
      }
      repository.fetchSupportLinks(forceRefresh).onSuccess { cfg ->
        _uiState.update { it.copy(supportLinksBaseline = cfg, supportLinksDraft = cfg) }
      }
      repository.fetchDomainPresets(forceRefresh).onSuccess { cfg ->
        _uiState.update { it.copy(domainPresetsBaseline = cfg, domainPresetsDraft = cfg) }
      }
      repository.fetchSyncManifest().onSuccess { manifest ->
        _uiState.update { it.copy(syncManifest = manifest) }
      }
      _uiState.update { it.copy(cacheStatsSummary = cacheStore.cacheStatsSummary()) }
    }
  }

  fun runContractInspector() {
    if (!_uiState.value.roleCapabilities.canViewConfigHistory && !_uiState.value.roleCapabilities.isSuperAdmin) return
    viewModelScope.launch {
      _uiState.update { it.copy(isInspectingContract = true, errorBanner = null) }
      repository.fetchContractInspectorReport()
        .onSuccess { report ->
          _uiState.update {
            it.copy(
              isInspectingContract = false,
              inspectorReport = report,
              legacyNoticesWarning = report.noticesIssue,
              cacheStatsSummary = cacheStore.cacheStatsSummary(),
            )
          }
        }
        .onFailure { err ->
          _uiState.update { it.copy(isInspectingContract = false, errorBanner = err.message) }
        }
    }
  }

  fun repairSyncManifest() {
    if (!_uiState.value.roleCapabilities.isSuperAdmin) {
      showSnackbar(localizedStr(R.string.msg_super_admin_only_action))
      return
    }
    val report = _uiState.value.inspectorReport ?: return
    viewModelScope.launch {
      _uiState.update { it.copy(isSaving = true, errorBanner = null) }
      repository.repairSyncManifest(report.manifestRawData)
        .onSuccess { repaired ->
          _uiState.update {
            it.copy(
              isSaving = false,
              syncManifest = repaired,
              snackbarMessage = localizedStr(R.string.inspector_manifest_repaired),
              cacheStatsSummary = cacheStore.cacheStatsSummary(),
            )
          }
          runContractInspector()
        }
        .onFailure { err ->
          _uiState.update { it.copy(isSaving = false, errorBanner = err.message) }
        }
    }
  }

  fun repairLegacyInAppNotices() {
    if (!_uiState.value.roleCapabilities.canPublishNotices) {
      showSnackbar(localizedStr(R.string.msg_action_restricted))
      return
    }
    val currentItems = _uiState.value.inAppNotices
    viewModelScope.launch {
      _uiState.update { it.copy(isSaving = true, errorBanner = null) }
      repository.saveInAppNotices(currentItems, "Repaired legacy notices_json into JSON String")
        .onSuccess {
          _uiState.update { s ->
            s.copy(
              isSaving = false,
              legacyNoticesWarning = null,
              syncManifest = SyncManifest.incrementForDoc(s.syncManifest, AdminConstants.DOC_IN_APP_NOTICES),
              snackbarMessage = localizedStr(R.string.inspector_notices_repaired),
              cacheStatsSummary = cacheStore.cacheStatsSummary(),
            )
          }
          if (_uiState.value.inspectorReport != null) runContractInspector()
        }
        .onFailure { err ->
          _uiState.update { it.copy(isSaving = false, errorBanner = err.message) }
        }
    }
  }

  // ---------- Version Control ----------
  fun updateVersionDraft(transform: (VersionControlConfig) -> VersionControlConfig) {
    _uiState.update { it.copy(versionDraft = transform(it.versionDraft)) }
  }

  fun resetVersionDraft() {
    _uiState.update { it.copy(versionDraft = it.versionBaseline, snackbarMessage = localizedStr(R.string.msg_reverted_draft)) }
  }

  fun requestSaveVersionControl() {
    val state = _uiState.value
    val caps = state.roleCapabilities
    if (!caps.canEditVersionGate) {
      showSnackbar(localizedStr(R.string.msg_action_restricted))
      return
    }
    if (!caps.canToggleForceUpdate && RoleCapabilitiesResolver.hasHighRiskVersionControlChange(state.versionBaseline, state.versionDraft)) {
      _uiState.update { it.copy(errorBanner = localizedStr(R.string.msg_super_admin_only_action)) }
      return
    }
    val errors = PreFlightValidator.validateVersionControl(state.versionDraft)
    if (errors.isNotEmpty()) {
      _uiState.update { it.copy(errorBanner = errors.joinToString("\n")) }
      return
    }
    val diffs = DiffEngine.computeDiff(state.versionBaseline.toFlatComparableMap(), state.versionDraft.toFlatComparableMap())
    if (diffs.isEmpty()) {
      showSnackbar(localizedStr(R.string.msg_no_changes_vc))
      return
    }
    val isHighRisk = state.versionDraft.forceUpdate || state.versionDraft.minVersionCode > AdminConstants.CURRENT_VERSION_CODE
    val warning = buildString {
      if (state.versionDraft.forceUpdate) append("force_update is ENABLED — users below min_version_code will be blocked. ")
      if (state.versionDraft.minVersionCode > AdminConstants.CURRENT_VERSION_CODE) {
        append("min_version_code (${state.versionDraft.minVersionCode}) is ABOVE current v${AdminConstants.CURRENT_VERSION_NAME} (${AdminConstants.CURRENT_VERSION_CODE})!")
      }
    }.trim().ifBlank { null }

    _uiState.update {
      it.copy(
        pendingDiff = PendingPublishDiff(
          title = localizedStr(R.string.releases_tab_gate),
          targetPath = AdminConstants.PATH_VERSION_CONTROL,
          isHighRisk = isHighRisk,
          riskWarning = warning,
          requireTypedKeyword = if (isHighRisk) "UPDATE" else null,
          successHint = localizedStr(R.string.msg_published_vc),
          diffs = diffs,
          onConfirm = {
            repository.saveVersionControl(
              state.versionDraft,
              diffs,
              "vCode min=${state.versionDraft.minVersionCode}, latest=${state.versionDraft.latestVersionCode}, force=${state.versionDraft.forceUpdate}",
            ).onSuccess {
              _uiState.update { s ->
                s.copy(
                  versionBaseline = s.versionDraft,
                  versionFetchedAtMs = System.currentTimeMillis(),
                  syncManifest = SyncManifest.incrementForDoc(s.syncManifest, AdminConstants.DOC_VERSION_CONTROL),
                )
              }
            }
          },
        ),
      )
    }
  }

  fun importVersionControlJson(raw: String) {
    runCatching { VersionControlConfig.fromJson(JSONObject(raw)) }
      .onSuccess { imported ->
        _uiState.update { it.copy(versionDraft = imported, snackbarMessage = "Imported JSON into draft. Review diff before publishing.") }
      }
      .onFailure { err ->
        _uiState.update { it.copy(errorBanner = "Invalid Version Control JSON: ${err.localizedMessage}") }
      }
  }

  // ---------- Remote Flags ----------
  fun updateRemoteFlagsDraft(transform: (RemoteFlagsConfig) -> RemoteFlagsConfig) {
    _uiState.update { it.copy(remoteFlagsDraft = transform(it.remoteFlagsDraft)) }
  }

  fun requestSaveRemoteFlags() {
    val state = _uiState.value
    val caps = state.roleCapabilities
    if (!caps.canWriteAnyControls) {
      showSnackbar(localizedStr(R.string.msg_action_restricted))
      return
    }
    if ((!caps.canToggleAdKillSwitch || !caps.canToggleMaintenanceMode) &&
      RoleCapabilitiesResolver.hasHighRiskRemoteFlagsChange(state.remoteFlagsBaseline, state.remoteFlagsDraft)
    ) {
      _uiState.update { it.copy(errorBanner = localizedStr(R.string.msg_super_admin_only_action)) }
      return
    }
    val errors = PreFlightValidator.validateRemoteFlags(state.remoteFlagsDraft)
    if (errors.isNotEmpty()) {
      _uiState.update { it.copy(errorBanner = errors.joinToString("\n")) }
      return
    }
    val diffs = DiffEngine.computeDiff(state.remoteFlagsBaseline.toFlatComparableMap(), state.remoteFlagsDraft.toFlatComparableMap())
    if (diffs.isEmpty()) {
      showSnackbar(localizedStr(R.string.msg_no_changes_flags))
      return
    }
    val disabledCoreFeatures = buildList {
      if (!state.remoteFlagsDraft.featureCloudSyncEnabled) add("Cloud Sync")
      if (!state.remoteFlagsDraft.featurePdfExportEnabled) add("PDF Export")
      if (!state.remoteFlagsDraft.featurePieceRateEnabled) add("Piece-Rate")
    }
    val highRisk = state.remoteFlagsDraft.maintenanceModeEnabled ||
      state.remoteFlagsDraft.adCrisisKillSwitch ||
      disabledCoreFeatures.isNotEmpty()
    val warning = buildList {
      if (state.remoteFlagsDraft.adCrisisKillSwitch) {
        add("Emergency Ad Kill-Switch is ON — LIVE on v${AdminConstants.CURRENT_VERSION_NAME} (mutes Banner & Interstitial ads).")
      }
      if (state.remoteFlagsDraft.maintenanceModeEnabled) {
        add("Full Maintenance Mode is ON — LIVE on v${AdminConstants.CURRENT_VERSION_NAME} (locks users out during maintenance).")
      }
      if (disabledCoreFeatures.isNotEmpty()) {
        add("Core feature(s) disabled: ${disabledCoreFeatures.joinToString(", ")} — affects LIVE v${AdminConstants.CURRENT_VERSION_NAME} users.")
      }
    }.joinToString(" ").ifBlank { null }
    _uiState.update {
      it.copy(
        pendingDiff = PendingPublishDiff(
          title = localizedStr(R.string.controls_tab_flags),
          targetPath = AdminConstants.PATH_REMOTE_FLAGS,
          isHighRisk = highRisk,
          riskWarning = warning,
          successHint = localizedStr(R.string.msg_published_doc, DisplaySanitizer.friendlySectionName(AdminConstants.PATH_REMOTE_FLAGS)),
          diffs = diffs,
          onConfirm = {
            repository.saveRemoteFlags(
              state.remoteFlagsDraft,
              diffs,
              "Updated ${diffs.size} remote flag field(s)",
            ).onSuccess {
              _uiState.update { s ->
                s.copy(
                  remoteFlagsBaseline = s.remoteFlagsDraft,
                  remoteFlagsFetchedAtMs = System.currentTimeMillis(),
                  syncManifest = SyncManifest.incrementForDoc(s.syncManifest, AdminConstants.DOC_REMOTE_FLAGS),
                )
              }
            }
          },
        ),
      )
    }
  }

  // ---------- Support Links & Presets ----------
  fun updateSupportLinksDraft(transform: (SupportLinksConfig) -> SupportLinksConfig) {
    _uiState.update { it.copy(supportLinksDraft = transform(it.supportLinksDraft)) }
  }

  fun requestSaveSupportLinks() {
    val state = _uiState.value
    if (!state.roleCapabilities.canEditSupportLinks) {
      showSnackbar(localizedStr(R.string.msg_action_restricted))
      return
    }
    val errors = PreFlightValidator.validateSupportLinks(state.supportLinksDraft)
    if (errors.isNotEmpty()) {
      _uiState.update { it.copy(errorBanner = errors.joinToString("\n")) }
      return
    }
    val diffs = DiffEngine.computeDiff(state.supportLinksBaseline.toFlatComparableMap(), state.supportLinksDraft.toFlatComparableMap())
    if (diffs.isEmpty()) {
      showSnackbar(localizedStr(R.string.msg_no_changes_links))
      return
    }
    _uiState.update {
      it.copy(
        pendingDiff = PendingPublishDiff(
          title = localizedStr(R.string.controls_links_title),
          targetPath = AdminConstants.PATH_SUPPORT_LINKS,
          successHint = localizedStr(R.string.msg_published_doc, DisplaySanitizer.friendlySectionName(AdminConstants.PATH_SUPPORT_LINKS)),
          diffs = diffs,
          onConfirm = {
            repository.saveSupportLinks(state.supportLinksDraft, diffs).onSuccess {
              _uiState.update { s ->
                s.copy(
                  supportLinksBaseline = s.supportLinksDraft,
                  syncManifest = SyncManifest.incrementForDoc(s.syncManifest, AdminConstants.DOC_SUPPORT_LINKS),
                )
              }
            }
          },
        ),
      )
    }
  }

  fun updateDomainPresetsDraft(transform: (DomainPresetsConfig) -> DomainPresetsConfig) {
    _uiState.update { it.copy(domainPresetsDraft = transform(it.domainPresetsDraft)) }
  }

  fun requestSaveDomainPresets() {
    val state = _uiState.value
    if (!state.roleCapabilities.canEditDomainPresets) {
      showSnackbar(localizedStr(R.string.msg_action_restricted))
      return
    }
    val errors = PreFlightValidator.validateDomainPresets(state.domainPresetsDraft)
    if (errors.isNotEmpty()) {
      _uiState.update { it.copy(errorBanner = errors.joinToString("\n")) }
      return
    }
    val diffs = DiffEngine.computeDiff(state.domainPresetsBaseline.toFlatComparableMap(), state.domainPresetsDraft.toFlatComparableMap())
    if (diffs.isEmpty()) {
      showSnackbar(localizedStr(R.string.msg_no_changes_presets))
      return
    }
    _uiState.update {
      it.copy(
        pendingDiff = PendingPublishDiff(
          title = localizedStr(R.string.controls_presets_title),
          targetPath = AdminConstants.PATH_DOMAIN_PRESETS,
          successHint = localizedStr(R.string.msg_published_doc, DisplaySanitizer.friendlySectionName(AdminConstants.PATH_DOMAIN_PRESETS)),
          diffs = diffs,
          onConfirm = {
            repository.saveDomainPresets(state.domainPresetsDraft, diffs).onSuccess {
              _uiState.update { s ->
                s.copy(
                  domainPresetsBaseline = s.domainPresetsDraft,
                  syncManifest = SyncManifest.incrementForDoc(s.syncManifest, AdminConstants.DOC_DOMAIN_PRESETS),
                )
              }
            }
          },
        ),
      )
    }
  }

  // ---------- In-App Notices ----------
  fun saveInAppNoticesList(items: List<InAppNoticeItem>) {
    val state = _uiState.value
    val caps = state.roleCapabilities
    if (!caps.canPublishNotices) {
      showSnackbar(localizedStr(R.string.msg_action_restricted))
      return
    }
    val previous = state.inAppNotices
    if (!caps.canDeleteNotices && items.size < previous.size) {
      _uiState.update { it.copy(errorBanner = localizedStr(R.string.msg_super_admin_only_action)) }
      return
    }
    if (!caps.canUseFullscreenBlockingNotice && RoleCapabilitiesResolver.touchesFullscreenBlockingNotice(previous, items)) {
      _uiState.update { it.copy(errorBanner = localizedStr(R.string.msg_super_admin_only_action)) }
      return
    }
    val errors = PreFlightValidator.validateInAppNotices(items)
    if (errors.isNotEmpty()) {
      _uiState.update { it.copy(errorBanner = errors.joinToString("\n")) }
      return
    }
    val prevMap = previous.associateBy { it.id }
    val nextMap = items.associateBy { it.id }
    val diffs = buildList {
      if (previous.size != items.size) {
        add(FieldDiff("notice_count", previous.size.toString(), items.size.toString()))
      }
      val prevActive = previous.count { it.enabled }
      val nextActive = items.count { it.enabled }
      if (prevActive != nextActive) {
        add(FieldDiff("active_count", prevActive.toString(), nextActive.toString()))
      }
      val allIds = (prevMap.keys + nextMap.keys).toSortedSet()
      allIds.forEach { id ->
        val oldItem = prevMap[id]
        val newItem = nextMap[id]
        when {
          oldItem == null && newItem != null -> add(
            FieldDiff(id, "(absent)", "ADD ${newItem.severity}/${newItem.displayMode} v${newItem.targetMinVersion}–${newItem.targetMaxVersion} enabled=${newItem.enabled}"),
          )
          oldItem != null && newItem == null -> add(
            FieldDiff(id, "present (${oldItem.severity}/${oldItem.displayMode})", "(removed)"),
          )
          oldItem != null && newItem != null && oldItem != newItem -> add(
            FieldDiff(
              id,
              "${oldItem.severity}/${oldItem.displayMode} enabled=${oldItem.enabled} dismissible=${oldItem.dismissible} v${oldItem.targetMinVersion}–${oldItem.targetMaxVersion}",
              "${newItem.severity}/${newItem.displayMode} enabled=${newItem.enabled} dismissible=${newItem.dismissible} v${newItem.targetMinVersion}–${newItem.targetMaxVersion}",
            ),
          )
        }
      }
    }
    if (diffs.isEmpty()) {
      showSnackbar(localizedStr(R.string.msg_no_changes_notices))
      return
    }
    val hasCriticalEnabled = items.any { it.enabled && it.severity == "critical" }
    val hasBlockingEnabled = items.any { it.enabled && it.displayMode == "fullscreen_blocking" }
    val isHighRisk = hasCriticalEnabled || hasBlockingEnabled
    val warningText = buildString {
      if (hasBlockingEnabled) {
        append("At least one FULL-SCREEN BLOCKING notice is enabled — online users will be blocked until disabled or expired (offline bypasses it). ")
      }
      if (hasCriticalEnabled) {
        append("At least one CRITICAL in-app notice is enabled for LIVE v${AdminConstants.CURRENT_VERSION_NAME}.")
      }
    }.trim().ifBlank { null }
    _uiState.update {
      it.copy(
        pendingDiff = PendingPublishDiff(
          title = localizedStr(R.string.releases_tab_notices),
          targetPath = AdminConstants.PATH_IN_APP_NOTICES,
          isHighRisk = isHighRisk,
          riskWarning = warningText,
          successHint = localizedStr(R.string.msg_published_doc, DisplaySanitizer.friendlySectionName(AdminConstants.PATH_IN_APP_NOTICES)),
          diffs = diffs,
          onConfirm = {
            repository.saveInAppNotices(items, "Updated ${items.size} notice(s), ${items.count { it.enabled }} active")
              .onSuccess {
                _uiState.update { s ->
                  s.copy(
                    inAppNotices = items,
                    legacyNoticesWarning = null,
                    syncManifest = SyncManifest.incrementForDoc(s.syncManifest, AdminConstants.DOC_IN_APP_NOTICES),
                  )
                }
              }
          },
        ),
      )
    }
  }

  // ---------- Confirm / Dismiss Diff ----------
  fun dismissPendingDiff() {
    _uiState.update { it.copy(pendingDiff = null) }
  }

  fun confirmPendingDiff() {
    val pending = _uiState.value.pendingDiff ?: return
    viewModelScope.launch {
      _uiState.update { it.copy(isSaving = true, errorBanner = null) }
      val result = pending.onConfirm()
      _uiState.update { state ->
        state.copy(
          isSaving = false,
          pendingDiff = null,
          cacheStatsSummary = cacheStore.cacheStatsSummary(),
          snackbarMessage = if (result.isSuccess) pending.successHint ?: localizedStr(R.string.msg_published_default) else null,
          errorBanner = result.exceptionOrNull()?.message,
        )
      }
    }
  }

  // ---------- FCM Announcements ----------
  fun updateAnnouncementEditor(transform: (AnnouncementDraft) -> AnnouncementDraft) {
    _uiState.update { it.copy(announcementEditor = transform(it.announcementEditor)) }
  }

  fun loadAnnouncementIntoEditor(draft: AnnouncementDraft) {
    _uiState.update { it.copy(announcementEditor = draft, snackbarMessage = "Loaded draft into composer.") }
  }

  fun resetAnnouncementEditor() {
    _uiState.update { it.copy(announcementEditor = AnnouncementDraft()) }
  }

  fun fetchAnnouncements(reset: Boolean = true) {
    if (_uiState.value.authState !is AdminAuthState.Authorized) return
    viewModelScope.launch {
      val cursor = if (reset) null else announcementsCursor
      repository.fetchAnnouncements(cursor).onSuccess { page ->
        announcementsCursor = page.lastCursor
        _uiState.update {
          it.copy(
            announcements = if (reset) page.items else it.announcements + page.items,
            announcementsHasMore = page.hasMore,
          )
        }
      }.onFailure { err ->
        _uiState.update { it.copy(errorBanner = err.message) }
      }
    }
  }

  fun saveAnnouncementDraft() {
    if (!_uiState.value.roleCapabilities.canEditBroadcastDrafts) {
      showSnackbar(localizedStr(R.string.msg_action_restricted))
      return
    }
    viewModelScope.launch {
      _uiState.update { it.copy(isSaving = true, errorBanner = null) }
      val draft = _uiState.value.announcementEditor
      repository.saveAnnouncement(draft).onSuccess { newId ->
        _uiState.update {
          it.copy(
            isSaving = false,
            announcementEditor = draft.copy(id = newId),
            snackbarMessage = "Broadcast draft saved.",
          )
        }
        fetchAnnouncements(reset = true)
      }.onFailure { err ->
        _uiState.update { it.copy(isSaving = false, errorBanner = err.message) }
      }
    }
  }

  fun deleteAnnouncementDraft(id: String) {
    if (!_uiState.value.roleCapabilities.canDeleteBroadcastDrafts) {
      showSnackbar(localizedStr(R.string.msg_super_admin_only_action))
      return
    }
    viewModelScope.launch {
      repository.deleteAnnouncement(id).onSuccess {
        _uiState.update { s ->
          s.copy(
            announcements = s.announcements.filterNot { it.id == id },
            snackbarMessage = "Deleted draft.",
          )
        }
      }.onFailure { err -> _uiState.update { it.copy(errorBanner = err.message) } }
    }
  }

  // ---------- Metrics Snapshots ----------
  fun upsertMetricsSnapshot(snapshot: MetricsSnapshot) {
    if (!_uiState.value.roleCapabilities.canEditMetrics) {
      showSnackbar(localizedStr(R.string.msg_action_restricted))
      return
    }
    val errors = PreFlightValidator.validateSnapshot(snapshot)
    if (errors.isNotEmpty()) {
      _uiState.update { it.copy(errorBanner = errors.joinToString("\n")) }
      return
    }
    viewModelScope.launch {
      _uiState.update { it.copy(isSaving = true, errorBanner = null) }
      repository.saveMetricsSnapshot(snapshot).onSuccess {
        val updated = (_uiState.value.snapshots.filterNot { it.date == snapshot.date } + snapshot)
          .sortedByDescending { it.date }
        cacheStore.saveSnapshots(updated)
        _uiState.update {
          it.copy(
            isSaving = false,
            snapshots = updated,
            snapshotsFetchedAtMs = System.currentTimeMillis(),
            snackbarMessage = "Snapshot ${snapshot.date} saved.",
          )
        }
      }.onFailure { err -> _uiState.update { it.copy(isSaving = false, errorBanner = err.message) } }
    }
  }

  fun deleteMetricsSnapshot(dateId: String) {
    if (!_uiState.value.roleCapabilities.canDeleteMetrics) {
      showSnackbar(localizedStr(R.string.msg_super_admin_only_action))
      return
    }
    viewModelScope.launch {
      repository.deleteMetricsSnapshot(dateId).onSuccess {
        val updated = _uiState.value.snapshots.filterNot { it.date == dateId }
        cacheStore.saveSnapshots(updated)
        _uiState.update { it.copy(snapshots = updated, snackbarMessage = "Deleted snapshot $dateId.") }
      }.onFailure { err -> _uiState.update { it.copy(errorBanner = err.message) } }
    }
  }

  fun importSnapshotsFromCsv(rawCsv: String) {
    if (!_uiState.value.roleCapabilities.canEditMetrics) {
      showSnackbar(localizedStr(R.string.msg_action_restricted))
      return
    }
    CsvAndBackupHelper.parseSnapshotsCsv(rawCsv).onSuccess { parsed ->
      viewModelScope.launch {
        _uiState.update { it.copy(isSaving = true, errorBanner = null) }
        var saved = 0
        for (snap in parsed.take(30)) {
          val ok = repository.saveMetricsSnapshot(snap)
          if (ok.isSuccess) saved++ else break
        }
        repository.fetchMetricsSnapshots(forceRefresh = true).onSuccess { fresh ->
          _uiState.update { it.copy(snapshots = fresh, snapshotsFetchedAtMs = System.currentTimeMillis()) }
        }
        _uiState.update { it.copy(isSaving = false, snackbarMessage = "Imported $saved snapshot(s) from CSV.") }
      }
    }.onFailure { err ->
      _uiState.update { it.copy(errorBanner = "CSV import error: ${err.localizedMessage}") }
    }
  }

  // ---------- Config History & Audit Logs ----------
  fun fetchConfigHistory(reset: Boolean = true) {
    if (_uiState.value.authState !is AdminAuthState.Authorized || !_uiState.value.roleCapabilities.canViewConfigHistory) return
    viewModelScope.launch {
      val cursor = if (reset) null else historyCursor
      repository.fetchConfigHistory(cursor).onSuccess { page ->
        historyCursor = page.lastCursor
        _uiState.update {
          it.copy(
            configHistory = if (reset) page.items else it.configHistory + page.items,
            configHistoryHasMore = page.hasMore,
          )
        }
      }.onFailure { err -> _uiState.update { it.copy(errorBanner = err.message) } }
    }
  }

  fun restoreHistoryIntoDraft(entry: ConfigHistoryEntry) {
    if (!_uiState.value.roleCapabilities.canRestoreHistoryDraft) {
      showSnackbar(localizedStr(R.string.msg_action_restricted))
      return
    }
    runCatching {
      val obj = JSONObject(entry.snapshotJson)
      when (entry.targetPath) {
        AdminConstants.PATH_VERSION_CONTROL -> {
          _uiState.update { it.copy(versionDraft = VersionControlConfig.fromJson(obj), snackbarMessage = "Restored revision into Version Control draft. Review Diff to publish.") }
        }
        AdminConstants.PATH_REMOTE_FLAGS -> {
          _uiState.update { it.copy(remoteFlagsDraft = RemoteFlagsConfig.fromJson(obj), snackbarMessage = "Restored revision into Remote Flags draft. Review Diff to publish.") }
        }
        AdminConstants.PATH_SUPPORT_LINKS -> {
          _uiState.update { it.copy(supportLinksDraft = SupportLinksConfig.fromJson(obj), snackbarMessage = "Restored Support Links draft.") }
        }
        AdminConstants.PATH_DOMAIN_PRESETS -> {
          _uiState.update { it.copy(domainPresetsDraft = DomainPresetsConfig.fromJson(obj), snackbarMessage = "Restored Domain Presets draft.") }
        }
        else -> showSnackbar("Preview only for ${DisplaySanitizer.friendlySectionName(entry.targetPath)}.")
      }
    }.onFailure {
      _uiState.update { it.copy(errorBanner = "Could not parse snapshot JSON.") }
    }
  }

  fun fetchAuditLogs(reset: Boolean = true) {
    if (_uiState.value.authState !is AdminAuthState.Authorized || !_uiState.value.roleCapabilities.canViewAuditLogs) return
    viewModelScope.launch {
      val cursor = if (reset) null else auditCursor
      repository.fetchAuditLogs(cursor).onSuccess { page ->
        auditCursor = page.lastCursor
        _uiState.update {
          it.copy(
            auditLogs = if (reset) page.items else it.auditLogs + page.items,
            auditLogsHasMore = page.hasMore,
          )
        }
      }.onFailure { err -> _uiState.update { it.copy(errorBanner = err.message) } }
    }
  }

  // ---------- Team & Roles (Super Admin Only) ----------
  fun loadTeamAndRequests() {
    if (!_uiState.value.roleCapabilities.canManageTeam) return
    viewModelScope.launch {
      _uiState.update { it.copy(isLoadingTeam = true) }
      val membersRes = repository.fetchTeamMembers()
      val reqsRes = repository.fetchAccessRequests()
      _uiState.update { s ->
        s.copy(
          isLoadingTeam = false,
          teamMembers = membersRes.getOrDefault(s.teamMembers),
          accessRequests = reqsRes.getOrDefault(s.accessRequests),
          errorBanner = membersRes.exceptionOrNull()?.message ?: reqsRes.exceptionOrNull()?.message,
        )
      }
    }
  }

  fun approveAccessRequest(
    request: AccessRequestEntry,
    assignedRole: AdminRole,
    extraPermissions: List<String>,
  ) {
    if (!_uiState.value.roleCapabilities.canManageTeam) return
    viewModelScope.launch {
      _uiState.update { it.copy(isSaving = true, errorBanner = null) }
      repository.approveAccessRequest(request, assignedRole, extraPermissions)
        .onSuccess {
          _uiState.update { it.copy(isSaving = false, snackbarMessage = localizedStr(R.string.msg_member_approved)) }
          loadTeamAndRequests()
        }
        .onFailure { err -> _uiState.update { it.copy(isSaving = false, errorBanner = err.message) } }
    }
  }

  fun rejectAccessRequest(request: AccessRequestEntry) {
    if (!_uiState.value.roleCapabilities.canManageTeam) return
    viewModelScope.launch {
      _uiState.update { it.copy(isSaving = true, errorBanner = null) }
      repository.rejectAccessRequest(request)
        .onSuccess {
          _uiState.update { it.copy(isSaving = false, snackbarMessage = localizedStr(R.string.msg_request_rejected)) }
          loadTeamAndRequests()
        }
        .onFailure { err -> _uiState.update { it.copy(isSaving = false, errorBanner = err.message) } }
    }
  }

  fun updateTeamMember(
    existing: AdminMemberProfile,
    newRole: AdminRole,
    newStatus: MemberStatus,
    newExtraPermissions: List<String>,
  ) {
    if (!_uiState.value.roleCapabilities.canManageTeam) return
    viewModelScope.launch {
      _uiState.update { it.copy(isSaving = true, errorBanner = null) }
      repository.updateTeamMember(existing, newRole, newStatus, newExtraPermissions)
        .onSuccess {
          _uiState.update { it.copy(isSaving = false, snackbarMessage = localizedStr(R.string.msg_member_updated)) }
          loadTeamAndRequests()
        }
        .onFailure { err -> _uiState.update { it.copy(isSaving = false, errorBanner = err.message) } }
    }
  }

  // ---------- Unified Backup Pack & Diagnostics ----------
  fun buildBackupPackJson(): String {
    val s = _uiState.value
    return CsvAndBackupHelper.buildUnifiedBackupPack(
      s.versionDraft,
      s.remoteFlagsDraft,
      s.supportLinksDraft,
      s.domainPresetsDraft,
    )
  }

  fun importUnifiedBackupPack(raw: String) {
    if (!_uiState.value.roleCapabilities.canManageBackupPack) {
      showSnackbar(localizedStr(R.string.msg_super_admin_only_action))
      return
    }
    CsvAndBackupHelper.verifyBackupPack(raw).onSuccess { payload ->
      runCatching {
        payload.optJSONObject("version_control")?.let { obj ->
          _uiState.update { it.copy(versionDraft = VersionControlConfig.fromJson(obj)) }
        }
        payload.optJSONObject("remote_flags")?.let { obj ->
          _uiState.update { it.copy(remoteFlagsDraft = RemoteFlagsConfig.fromJson(obj)) }
        }
        payload.optJSONObject("support_links")?.let { obj ->
          _uiState.update { it.copy(supportLinksDraft = SupportLinksConfig.fromJson(obj)) }
        }
        payload.optJSONObject("domain_presets")?.let { obj ->
          _uiState.update { it.copy(domainPresetsDraft = DomainPresetsConfig.fromJson(obj)) }
        }
      }.onSuccess {
        showSnackbar("Backup Pack verified (SHA-256 OK) and loaded into drafts.")
      }.onFailure { err ->
        _uiState.update { it.copy(errorBanner = "Backup parse error: ${err.localizedMessage}") }
      }
    }.onFailure { err ->
      _uiState.update { it.copy(errorBanner = err.localizedMessage ?: "Invalid backup pack.") }
    }
  }

  fun runDiagnosticsPing() {
    viewModelScope.launch {
      _uiState.update { it.copy(diagnosticsMessage = localizedStr(R.string.msg_ping_running), diagnosticsLatencyMs = null) }
      repository.pingDiagnostics().onSuccess { ms ->
        _uiState.update {
          it.copy(
            diagnosticsLatencyMs = ms,
            diagnosticsMessage = localizedStr(R.string.msg_ping_ok, ms),
          )
        }
      }.onFailure { err ->
        _uiState.update { it.copy(diagnosticsMessage = err.message ?: "Ping failed.") }
      }
    }
  }

  fun clearError() {
    _uiState.update { it.copy(errorBanner = null) }
  }

  fun clearAppLockError() {
    _uiState.update { it.copy(appLockError = null) }
  }

  fun clearSnackbar() {
    _uiState.update { it.copy(snackbarMessage = null) }
  }

  fun showSnackbar(message: String) {
    _uiState.update { it.copy(snackbarMessage = message) }
  }

  override fun onCleared() {
    internetMonitor.dispose()
    super.onCleared()
  }
}
