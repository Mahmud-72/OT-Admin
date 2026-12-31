package com.example

import com.example.core.AdminConstants
import com.example.core.AppLanguageMode
import com.example.core.AppLocaleHelper
import com.example.core.CsvAndBackupHelper
import com.example.core.DiffEngine
import com.example.core.DisplaySanitizer
import com.example.core.FirebaseConfigResolver
import com.example.core.HttpProbeOutcome
import com.example.core.InternetFailureReason
import com.example.core.InternetProbeLogic
import com.example.core.PreFlightValidator
import com.google.firebase.firestore.FirebaseFirestoreException
import com.example.model.AccessRequestEntry
import com.example.model.AdminMemberProfile
import com.example.model.AdminRole
import com.example.model.AppLockConfig
import com.example.model.DomainPresetsConfig
import com.example.model.ExtraPermission
import com.example.model.InAppNoticeItem
import com.example.model.MemberStatus
import com.example.model.MetricsSnapshot
import com.example.model.NoticeDisplayMode
import com.example.model.RemoteFlagsConfig
import com.example.model.RoleCapabilitiesResolver
import com.example.model.SupportLinksConfig
import com.example.model.SyncManifest
import com.example.model.VersionControlConfig
import com.example.security.AppLockCrypto
import java.io.File
import org.json.JSONObject
import java.util.Locale
import javax.xml.parsers.DocumentBuilderFactory
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.RuntimeEnvironment
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36])
class AdminLogicTest {
  @Test
  fun diffEngine_detectsExactFieldChanges() {
    val oldCfg = VersionControlConfig(minVersionCode = 44, latestVersionCode = 44, forceUpdate = false)
    val newCfg = oldCfg.copy(minVersionCode = 45, forceUpdate = true)
    val diffs = DiffEngine.computeDiff(oldCfg.toFlatComparableMap(), newCfg.toFlatComparableMap())
    assertEquals(2, diffs.size)
    assertTrue(diffs.any { it.field == "force_update" && it.oldValue == "false" && it.newValue == "true" })
    assertTrue(diffs.any { it.field == "min_version_code" && it.oldValue == "44" && it.newValue == "45" })
  }

  @Test
  fun validator_rejectsUnsafeCooldownAndBadUrls() {
    val badFlags = RemoteFlagsConfig(interstitialCooldownSec = 60, maxInterstitialsPerDay = 15, maxInterstitialsPerSession = 7, coldStartWarmupSec = 700)
    val flagErrors = PreFlightValidator.validateRemoteFlags(badFlags)
    assertTrue(flagErrors.any { it.contains("120") })
    assertTrue(flagErrors.any { it.contains("0–10") })
    assertTrue(flagErrors.any { it.contains("0–5") })
    assertTrue(flagErrors.any { it.contains("0–600") })

    val badVc = VersionControlConfig(minVersionCode = 50, latestVersionCode = 44, updateUrl = "http://insecure.example")
    val vcErrors = PreFlightValidator.validateVersionControl(badVc)
    assertTrue(vcErrors.size >= 2)
  }

  @Test
  fun backupPack_verifiesSha256Checksum() {
    val json = CsvAndBackupHelper.buildUnifiedBackupPack(
      VersionControlConfig(),
      RemoteFlagsConfig(),
      SupportLinksConfig(),
      DomainPresetsConfig(),
    )
    assertTrue(CsvAndBackupHelper.verifyBackupPack(json).isSuccess)
    val tampered = json.replace("\"force_update\": false", "\"force_update\": true")
    assertFalse(CsvAndBackupHelper.verifyBackupPack(tampered).isSuccess)
  }

  @Test
  fun csv_roundtripParsesSnapshots() {
    val list = listOf(
      MetricsSnapshot(date = "2026-12-20", totalInstalls = 1200, dau = 310, mau = 950, uninstalls = 12, crashFreePercent = 99.65, releaseMarker = "v1.1.12", notes = "Stable"),
    )
    val csv = CsvAndBackupHelper.snapshotsToCsv(list)
    val parsed = CsvAndBackupHelper.parseSnapshotsCsv(csv).getOrThrow()
    assertEquals(1, parsed.size)
    assertEquals("2026-12-20", parsed.first().date)
    assertEquals("v1.1.12", parsed.first().releaseMarker)
    assertEquals(1188, parsed.first().netGrowth)
  }

  @Test
  fun appLockCrypto_hashesAndVerifiesWithSaltAndUidBinding() {
    val salt1 = AppLockCrypto.generateSaltHex()
    val salt2 = AppLockCrypto.generateSaltHex()
    assertEquals(32, salt1.length)
    assertNotEquals(salt1, salt2)

    val uid = "admin_uid_123"
    val hash = AppLockCrypto.hashPin("482910", salt1, uid)
    val cfg = AppLockConfig(lockEnabled = true, pinLength = 6, pinHash = hash, pinSalt = salt1)

    assertTrue(AppLockCrypto.verifyPin("482910", cfg, uid))
    assertFalse(AppLockCrypto.verifyPin("482911", cfg, uid))
    assertFalse(AppLockCrypto.verifyPin("482910", cfg, "other_uid"))
  }

  @Test
  fun appLockCrypto_lockoutEscalatesAndCaps() {
    val now = 1_000_000L
    assertEquals(0L, AppLockCrypto.computeLockoutUntilMs(4, now))
    assertEquals(now + 30_000L, AppLockCrypto.computeLockoutUntilMs(5, now))
    assertEquals(now + 60_000L, AppLockCrypto.computeLockoutUntilMs(6, now))
    assertEquals(now + 120_000L, AppLockCrypto.computeLockoutUntilMs(7, now))
    assertEquals(now + 240_000L, AppLockCrypto.computeLockoutUntilMs(8, now))
    assertEquals(now + 300_000L, AppLockCrypto.computeLockoutUntilMs(9, now))
    assertEquals(now + 300_000L, AppLockCrypto.computeLockoutUntilMs(20, now))
  }

  @Test
  fun versionControl_targetsV1_1_16AndAcceptsMarketUrls() {
    assertEquals(48, AdminConstants.CURRENT_VERSION_CODE)
    assertEquals("1.1.16", AdminConstants.CURRENT_VERSION_NAME)

    val validMarket = VersionControlConfig(
      minVersionCode = 48,
      latestVersionCode = 48,
      updateUrl = "market://details?id=com.overtime.bd",
      playStoreUrl = "https://play.google.com/store/apps/details?id=com.overtime.bd",
    )
    assertTrue(PreFlightValidator.validateVersionControl(validMarket).isEmpty())

    val invalidScheme = validMarket.copy(updateUrl = "http://example.com")
    assertTrue(PreFlightValidator.validateVersionControl(invalidScheme).any { it.contains("market://") })
  }

  @Test
  fun supportLinks_validatesStrictEmailRegex() {
    val ok = SupportLinksConfig(supportEmail = "support@overtime.bd")
    assertTrue(PreFlightValidator.validateSupportLinks(ok).isEmpty())

    val bad = SupportLinksConfig(supportEmail = "not-an-email@")
    assertTrue(PreFlightValidator.validateSupportLinks(bad).any { it.contains("email", ignoreCase = true) })
  }

  @Test
  fun utcWindow_enforcesStrictIsoAndOrder() {
    assertTrue(PreFlightValidator.validateUtcWindow("Maintenance", "2026-12-26T10:00:00Z", "2026-12-26T12:00:00Z").isEmpty())
    assertTrue(PreFlightValidator.validateUtcWindow("Maintenance", "2026-12-26T10:00Z", "").isNotEmpty())
    assertTrue(PreFlightValidator.validateUtcWindow("Maintenance", "2026-12-26T14:00:00Z", "2026-12-26T12:00:00Z").any { it.contains("before") })

    val badFlags = RemoteFlagsConfig(
      maintenanceStartUtc = "2026-12-26T14:00:00Z",
      maintenanceEndUtc = "2026-12-26T12:00:00Z",
    )
    assertTrue(PreFlightValidator.validateRemoteFlags(badFlags).any { it.contains("Maintenance") })
  }

  @Test
  fun inAppNotices_defaultsTo999999AndEnforcesLimitsAndUniqueness() {
    val defaultNotice = InAppNoticeItem(id = "n1", titles = mapOf("en" to "Hello"))
    assertEquals(999999, defaultNotice.targetMaxVersion)
    assertTrue(PreFlightValidator.validateInAppNotices(listOf(defaultNotice)).isEmpty())

    val bodyOnly = InAppNoticeItem(id = "n_body", bodies = mapOf("bn" to "বিবরণ"))
    assertTrue(PreFlightValidator.validateInAppNotices(listOf(bodyOnly)).isEmpty())

    val emptyContent = InAppNoticeItem(id = "n_empty")
    assertTrue(PreFlightValidator.validateInAppNotices(listOf(emptyContent)).any { it.contains("title or body", ignoreCase = true) })

    val duplicate = listOf(InAppNoticeItem(id = "dup", titles = mapOf("en" to "A")), InAppNoticeItem(id = "dup", titles = mapOf("en" to "B")))
    assertTrue(PreFlightValidator.validateInAppNotices(duplicate).any { it.contains("duplicate", ignoreCase = true) })

    val eleven = (1..11).map { InAppNoticeItem(id = "n_$it", titles = mapOf("en" to "T$it")) }
    assertTrue(PreFlightValidator.validateInAppNotices(eleven).any { it.contains("Maximum 10") })

    val badRange = listOf(InAppNoticeItem(id = "bad_range", targetMinVersion = 50, targetMaxVersion = 48, titles = mapOf("en" to "R")))
    assertTrue(PreFlightValidator.validateInAppNotices(badRange).any { it.contains("target_max_version") })

    val badCta = listOf(InAppNoticeItem(id = "bad_cta", ctaUrl = "market://details?id=com.overtime.bd", titles = mapOf("en" to "C")))
    assertTrue(PreFlightValidator.validateInAppNotices(badCta).any { it.contains("https://") })

    val noHostCta = listOf(InAppNoticeItem(id = "bad_host", ctaUrl = "https://", titles = mapOf("en" to "C")))
    assertTrue(PreFlightValidator.validateInAppNotices(noHostCta).any { it.contains("valid host", ignoreCase = true) })
  }

  @Test
  fun stringResources_haveExactKeyAndPlaceholderParity() {
    val candidates = listOf(
      File("src/main/res/values/strings.xml") to File("src/main/res/values-bn/strings.xml"),
      File("app/src/main/res/values/strings.xml") to File("app/src/main/res/values-bn/strings.xml"),
    )
    val (enFile, bnFile) = candidates.firstOrNull { (e, b) -> e.exists() && b.exists() }
      ?: error("Could not locate values/strings.xml and values-bn/strings.xml")

    fun parseStrings(file: File): Map<String, String> {
      val doc = DocumentBuilderFactory.newInstance().newDocumentBuilder().parse(file)
      val nodes = doc.getElementsByTagName("string")
      val result = linkedMapOf<String, String>()
      for (i in 0 until nodes.length) {
        val node = nodes.item(i)
        val name = node.attributes.getNamedItem("name").nodeValue
        val value = node.textContent
        assertFalse("Duplicate string key '$name' in ${file.path}", result.containsKey(name))
        result[name] = value
      }
      return result
    }

    val en = parseStrings(enFile)
    val bn = parseStrings(bnFile)

    assertEquals("Missing keys in values-bn", emptySet<String>(), en.keys - bn.keys)
    assertEquals("Extra keys in values-bn", emptySet<String>(), bn.keys - en.keys)
    assertEquals("OT Admin", en["app_name"])
    assertEquals("OT Admin", bn["app_name"])

    val placeholderRegex = Regex("%\\d+\\$[sd]|%[sd]")
    val mismatches = mutableListOf<String>()
    for ((key, enVal) in en) {
      val bnVal = bn.getValue(key)
      val enPh = placeholderRegex.findAll(enVal).map { it.value }.sorted().toList()
      val bnPh = placeholderRegex.findAll(bnVal).map { it.value }.sorted().toList()
      if (enPh != bnPh) {
        mismatches.add("$key: en=$enPh bn=$bnPh")
      }
    }
    assertEquals("Placeholder mismatches: $mismatches", emptyList<String>(), mismatches)
  }

  @Test
  fun appLocaleHelper_resolvesModesCorrectly() {
    val bnSys = Locale.forLanguageTag("bn")
    val enSys = Locale.US
    val frSys = Locale.FRENCH

    assertEquals("bn", AppLocaleHelper.resolveTargetLocale(AppLanguageMode.SYSTEM, bnSys).language)
    assertTrue(AppLocaleHelper.isBanglaResolved(AppLanguageMode.SYSTEM, bnSys))

    assertEquals("en", AppLocaleHelper.resolveTargetLocale(AppLanguageMode.SYSTEM, enSys).language)
    assertFalse(AppLocaleHelper.isBanglaResolved(AppLanguageMode.SYSTEM, enSys))

    assertEquals("en", AppLocaleHelper.resolveTargetLocale(AppLanguageMode.SYSTEM, frSys).language)
    assertFalse(AppLocaleHelper.isBanglaResolved(AppLanguageMode.SYSTEM, frSys))

    assertEquals("en", AppLocaleHelper.resolveTargetLocale(AppLanguageMode.EN, bnSys).language)
    assertFalse(AppLocaleHelper.isBanglaResolved(AppLanguageMode.EN, bnSys))

    assertEquals("bn", AppLocaleHelper.resolveTargetLocale(AppLanguageMode.BN, enSys).language)
    assertTrue(AppLocaleHelper.isBanglaResolved(AppLanguageMode.BN, enSys))
  }

  @Test
  fun appLocaleHelper_formatsAsciiDigitsAndPreservesBaseWrapper() {
    val base = RuntimeEnvironment.getApplication()
    val wrapped = AppLocaleHelper.wrapContextPreservingBase(base, AppLanguageMode.BN)
    assertTrue(wrapped is android.content.ContextWrapper)
    assertEquals(base, (wrapped as android.content.ContextWrapper).baseContext)

    val formatted = AppLocaleHelper.formatLocalized(
      wrapped.resources,
      R.string.msg_pin_wrong,
      4,
    )
    assertTrue("Expected ASCII digit '4' in '$formatted'", formatted.contains("4"))
    assertFalse("Did not expect Bengali digit '৪' in '$formatted'", formatted.contains("৪"))
  }

  @Test
  fun internetProbeLogic_classifiesHttpCodesCorrectly() {
    assertEquals(HttpProbeOutcome.CONNECTED_204, InternetProbeLogic.classifyHttpStatus(204))
    assertEquals(HttpProbeOutcome.CAPTIVE_PORTAL, InternetProbeLogic.classifyHttpStatus(200))
    assertEquals(HttpProbeOutcome.CAPTIVE_PORTAL, InternetProbeLogic.classifyHttpStatus(302))
    assertEquals(HttpProbeOutcome.CAPTIVE_PORTAL, InternetProbeLogic.classifyHttpStatus(307))
    assertEquals(HttpProbeOutcome.FAILED, InternetProbeLogic.classifyHttpStatus(404))
    assertEquals(HttpProbeOutcome.FAILED, InternetProbeLogic.classifyHttpStatus(500))
  }

  @Test
  fun internetProbeLogic_fallbackPreventsSingleEndpointBlock() {
    val calls = mutableListOf<String>()
    val resultFallbackOk = InternetProbeLogic.resolveWithFallback(
      urls = listOf("u1", "u2", "u3"),
      osValidated = true,
    ) { url ->
      calls.add(url)
      if (url == "u2") HttpProbeOutcome.CONNECTED_204 else HttpProbeOutcome.FAILED
    }
    assertEquals(InternetFailureReason.NONE, resultFallbackOk)
    assertEquals(listOf("u1", "u2"), calls)

    val resultCaptive = InternetProbeLogic.resolveWithFallback(
      urls = listOf("u1", "u2"),
      osValidated = true,
    ) { url ->
      if (url == "u1") HttpProbeOutcome.CAPTIVE_PORTAL else HttpProbeOutcome.FAILED
    }
    assertEquals(InternetFailureReason.CAPTIVE_PORTAL, resultCaptive)

    val resultNoValidation = InternetProbeLogic.resolveWithFallback(
      urls = listOf("u1", "u2"),
      osValidated = false,
    ) { HttpProbeOutcome.FAILED }
    assertEquals(InternetFailureReason.NO_INTERNET_VALIDATION, resultNoValidation)

    val resultTimeout = InternetProbeLogic.resolveWithFallback(
      urls = listOf("u1", "u2"),
      osValidated = true,
    ) { HttpProbeOutcome.FAILED }
    assertEquals(InternetFailureReason.PROBE_TIMEOUT_OR_DNS, resultTimeout)
  }

  @Test
  fun noticeDisplayMode_backwardCompatAndRoundtrip() {
    val banner = InAppNoticeItem(id = "m_banner", displayMode = NoticeDisplayMode.BANNER.tag, dismissible = true)
    val bannerParsed = InAppNoticeItem.fromJson(banner.toJson())
    assertEquals(NoticeDisplayMode.BANNER, bannerParsed.resolvedDisplayMode)
    assertTrue(bannerParsed.dismissible)

    val dialog = InAppNoticeItem(id = "m_dialog", displayMode = NoticeDisplayMode.DIALOG.tag, dismissible = true)
    val dialogParsed = InAppNoticeItem.fromJson(dialog.toJson())
    assertEquals(NoticeDisplayMode.DIALOG, dialogParsed.resolvedDisplayMode)
    assertTrue(dialogParsed.dismissible)

    val blocking = InAppNoticeItem(
      id = "m_block",
      displayMode = NoticeDisplayMode.FULLSCREEN_BLOCKING.tag,
      dismissible = true,
    )
    assertFalse(blocking.effectiveDismissible)
    val blockingJson = blocking.toJson()
    assertEquals("fullscreen_blocking", blockingJson.getString("display_mode"))
    assertFalse(blockingJson.getBoolean("dismissible"))
    val blockingParsed = InAppNoticeItem.fromJson(blockingJson)
    assertEquals(NoticeDisplayMode.FULLSCREEN_BLOCKING, blockingParsed.resolvedDisplayMode)
    assertFalse(blockingParsed.dismissible)

    // Backward compatibility: legacy JSON missing display_mode
    val legacyDismissible = JSONObject().put("id", "legacy_1").put("dismissible", true)
    assertEquals(NoticeDisplayMode.BANNER, InAppNoticeItem.fromJson(legacyDismissible).resolvedDisplayMode)

    val legacyMandatory = JSONObject().put("id", "legacy_2").put("dismissible", false)
    assertEquals(NoticeDisplayMode.DIALOG, InAppNoticeItem.fromJson(legacyMandatory).resolvedDisplayMode)

    // Legacy JSON with fullscreen_blocking but dismissible=true still forces false
    val rawBlocking = JSONObject()
      .put("id", "raw_block")
      .put("display_mode", "fullscreen_blocking")
      .put("dismissible", true)
    val parsedRawBlocking = InAppNoticeItem.fromJson(rawBlocking)
    assertEquals(NoticeDisplayMode.FULLSCREEN_BLOCKING, parsedRawBlocking.resolvedDisplayMode)
    assertFalse(parsedRawBlocking.dismissible)
  }

  @Test
  fun inAppNotices_rejectsBlockingWithDismissibleTrue() {
    val badBlocking = listOf(
      InAppNoticeItem(
        id = "bad_block",
        severity = "critical",
        displayMode = NoticeDisplayMode.FULLSCREEN_BLOCKING.tag,
        dismissible = true,
        titles = mapOf("en" to "Blocked"),
      ),
    )
    assertTrue(PreFlightValidator.validateInAppNotices(badBlocking).any { it.contains("dismissible", ignoreCase = true) })

    val goodBlocking = listOf(
      InAppNoticeItem(
        id = "good_block",
        severity = "critical",
        displayMode = NoticeDisplayMode.FULLSCREEN_BLOCKING.tag,
        dismissible = false,
        titles = mapOf("en" to "Blocked"),
      ),
    )
    assertTrue(PreFlightValidator.validateInAppNotices(goodBlocking).isEmpty())

    val badMode = listOf(
      InAppNoticeItem(id = "bad_mode", displayMode = "toast_popup", dismissible = true, titles = mapOf("en" to "Test")),
    )
    assertTrue(PreFlightValidator.validateInAppNotices(badMode).any { it.contains("display_mode", ignoreCase = true) })
  }

  @Test
  fun syncManifest_mapsRevisionKeysAndParsesNumbers() {
    assertEquals("version_control_rev", SyncManifest.revisionKeyForDoc(AdminConstants.DOC_VERSION_CONTROL))
    assertEquals("remote_flags_rev", SyncManifest.revisionKeyForDoc(AdminConstants.DOC_REMOTE_FLAGS))
    assertEquals("in_app_notices_rev", SyncManifest.revisionKeyForDoc(AdminConstants.DOC_IN_APP_NOTICES))
    assertEquals("support_links_rev", SyncManifest.revisionKeyForDoc(AdminConstants.DOC_SUPPORT_LINKS))
    assertEquals("domain_presets_rev", SyncManifest.revisionKeyForDoc(AdminConstants.DOC_DOMAIN_PRESETS))

    val parsed = SyncManifest.fromMap(
      mapOf(
        "version_control_rev" to 3L,
        "remote_flags_rev" to 7,
        "in_app_notices_rev" to 12L,
        "support_links_rev" to null,
        "domain_presets_rev" to 2,
        "global_rev" to 24L,
        "updated_at_ms" to 1766840000000L,
        "updated_by" to "admin@example.com",
      ),
    )
    assertEquals(3L, parsed.versionControlRev)
    assertEquals(7L, parsed.remoteFlagsRev)
    assertEquals(12L, parsed.inAppNoticesRev)
    assertEquals(0L, parsed.supportLinksRev)
    assertEquals(2L, parsed.domainPresetsRev)
    assertEquals(24L, parsed.globalRev)
    assertEquals(1766840000000L, parsed.updatedAtMs)
    assertEquals("admin@example.com", parsed.updatedBy)

    val empty = SyncManifest.fromMap(emptyMap())
    assertEquals(0L, empty.globalRev)
    assertEquals("", empty.updatedBy)
  }

  @Test
  fun displaySanitizer_mapsPathsWithoutLeakingRawPathsOrEmail() {
    val paths = listOf(
      AdminConstants.PATH_VERSION_CONTROL,
      AdminConstants.PATH_REMOTE_FLAGS,
      AdminConstants.PATH_IN_APP_NOTICES,
      AdminConstants.PATH_SUPPORT_LINKS,
      AdminConstants.PATH_DOMAIN_PRESETS,
      AdminConstants.PATH_SYNC_MANIFEST,
      AdminConstants.PATH_ANNOUNCEMENTS,
      AdminConstants.PATH_METRICS_SNAPSHOTS,
      AdminConstants.PATH_CONFIG_HISTORY,
      AdminConstants.PATH_AUDIT_LOGS,
      AdminConstants.PATH_ADMIN_SECURITY,
      AdminConstants.PATH_USERS,
    )
    paths.forEach { raw ->
      val friendly = DisplaySanitizer.friendlySectionName(raw)
      assertFalse("Raw slash leaked for $raw: $friendly", friendly.contains("/"))
      assertFalse("Internal prefix leaked for $raw: $friendly", friendly.contains("app_config"))
      assertFalse("Internal prefix leaked for $raw: $friendly", friendly.contains("admin_"))
    }
    assertEquals("Admin", DisplaySanitizer.ADMIN_ROLE_LABEL)
  }

  @Test
  fun formatFirestoreError_returnsFriendlyMessageWithoutRawPath() {
    val secretPath = "app_config/secret_internal_doc"
    val codes = listOf(
      FirebaseFirestoreException.Code.PERMISSION_DENIED,
      FirebaseFirestoreException.Code.UNAVAILABLE,
      FirebaseFirestoreException.Code.DEADLINE_EXCEEDED,
      FirebaseFirestoreException.Code.UNAUTHENTICATED,
      FirebaseFirestoreException.Code.FAILED_PRECONDITION,
      FirebaseFirestoreException.Code.INTERNAL,
    )
    codes.forEach { code ->
      val err = FirebaseFirestoreException("internal details $secretPath", code)
      val msg = FirebaseConfigResolver.formatFirestoreError(err, "read", secretPath)
      assertFalse("Raw path leaked for $code: $msg", msg.contains(secretPath))
      assertFalse("Internal details leaked for $code: $msg", msg.contains("internal details"))
    }
    val genericMsg = FirebaseConfigResolver.formatFirestoreError(
      RuntimeException("secret/path boom"),
      "save",
      secretPath,
    )
    assertFalse("Generic path leaked: $genericMsg", genericMsg.contains(secretPath))
    assertFalse("Generic message leaked: $genericMsg", genericMsg.contains("boom"))
  }

  @Test
  fun backupPack_omitsProjectIdWhenNotProvidedAndStillVerifies() {
    val json = CsvAndBackupHelper.buildUnifiedBackupPack(
      VersionControlConfig(),
      RemoteFlagsConfig(),
      SupportLinksConfig(),
      DomainPresetsConfig(),
    )
    assertFalse("Backup pack should omit project_id when empty", json.contains("\"project_id\""))
    assertTrue(CsvAndBackupHelper.verifyBackupPack(json).isSuccess)
  }

  @Test
  fun roleCapabilities_enforcesFourTierMatrixAndHighRiskLocks() {
    val superAdminCaps = RoleCapabilitiesResolver.resolve(
      AdminMemberProfile(uid = "sa", roleKey = AdminRole.SUPER_ADMIN.key, statusKey = MemberStatus.ACTIVE.key),
    )
    assertTrue(superAdminCaps.isSuperAdmin)
    assertTrue(superAdminCaps.canToggleForceUpdate)
    assertTrue(superAdminCaps.canToggleAdKillSwitch)
    assertTrue(superAdminCaps.canToggleMaintenanceMode)
    assertTrue(superAdminCaps.canUseFullscreenBlockingNotice)
    assertTrue(superAdminCaps.canDeleteNotices)
    assertTrue(superAdminCaps.canDeleteBroadcastDrafts)
    assertTrue(superAdminCaps.canDeleteMetrics)
    assertTrue(superAdminCaps.canManageBackupPack)
    assertTrue(superAdminCaps.canManageTeam)

    val adminCaps = RoleCapabilitiesResolver.resolve(
      AdminMemberProfile(
        uid = "adm",
        roleKey = AdminRole.ADMIN.key,
        statusKey = MemberStatus.ACTIVE.key,
        extraPermissions = listOf(ExtraPermission.EDIT_ADS_SAFE.key, ExtraPermission.VIEW_AUDIT.key),
      ),
    )
    assertTrue(adminCaps.canEditVersionGate)
    assertTrue(adminCaps.canEditAdsSafe)
    assertTrue(adminCaps.canViewAuditLogs)
    assertFalse(adminCaps.canEditDomainPresets)
    assertFalse(adminCaps.canToggleForceUpdate)
    assertFalse(adminCaps.canToggleAdKillSwitch)
    assertFalse(adminCaps.canToggleMaintenanceMode)
    assertFalse(adminCaps.canUseFullscreenBlockingNotice)
    assertFalse(adminCaps.canDeleteNotices)
    assertFalse(adminCaps.canDeleteBroadcastDrafts)
    assertFalse(adminCaps.canDeleteMetrics)
    assertFalse(adminCaps.canManageBackupPack)
    assertFalse(adminCaps.canManageTeam)

    val modCaps = RoleCapabilitiesResolver.resolve(
      AdminMemberProfile(
        uid = "mod",
        roleKey = AdminRole.MODERATOR.key,
        statusKey = MemberStatus.ACTIVE.key,
        extraPermissions = listOf(ExtraPermission.EDIT_LINKS.key),
      ),
    )
    assertTrue(modCaps.canViewNotices)
    assertTrue(modCaps.canViewBroadcastTab)
    assertTrue(modCaps.canViewControlsTab)
    assertTrue(modCaps.canEditSupportLinks)
    assertFalse(modCaps.canViewVersionGate)
    assertFalse(modCaps.canViewConfigHistory)
    assertFalse(modCaps.canUseFullscreenBlockingNotice)
    assertFalse(modCaps.canEditMetrics)
    assertFalse(modCaps.canViewAuditLogs)
    assertFalse(modCaps.canManageTeam)

    val viewerCaps = RoleCapabilitiesResolver.resolve(
      AdminMemberProfile(
        uid = "vw",
        roleKey = AdminRole.VIEWER.key,
        statusKey = MemberStatus.ACTIVE.key,
        extraPermissions = listOf(ExtraPermission.EXPORT_DATA.key),
      ),
    )
    assertTrue(viewerCaps.canViewOverview)
    assertTrue(viewerCaps.canViewInsightsTab)
    assertTrue(viewerCaps.canExportMetricsData)
    assertFalse(viewerCaps.canViewReleasesTab)
    assertFalse(viewerCaps.canViewBroadcastTab)
    assertFalse(viewerCaps.canViewControlsTab)
    assertFalse(viewerCaps.canEditMetrics)
    assertFalse(viewerCaps.canManageTeam)

    val suspendedCaps = RoleCapabilitiesResolver.resolve(
      AdminMemberProfile(uid = "sus", roleKey = AdminRole.SUPER_ADMIN.key, statusKey = MemberStatus.SUSPENDED.key),
    )
    assertFalse(suspendedCaps.isActive)
    assertFalse(suspendedCaps.canViewOverview)
    assertFalse(suspendedCaps.canManageTeam)
  }

  @Test
  fun accessRequest_neverAllowsSuperAdminSelfRequest() {
    val sneaky = AccessRequestEntry(uid = "u1", requestedRoleKey = AdminRole.SUPER_ADMIN.key)
    assertEquals(AdminRole.VIEWER, sneaky.requestedRole)
    assertEquals(AdminRole.VIEWER.key, sneaky.toCreateMap()["requested_role"])

    val mod = AccessRequestEntry(uid = "u2", requestedRoleKey = AdminRole.MODERATOR.key)
    assertEquals(AdminRole.MODERATOR, mod.requestedRole)
    assertTrue(AdminRole.SUPER_ADMIN !in AdminRole.requestableRoles)
  }

  @Test
  fun roleGuardHelpers_detectHighRiskChangesAndBlockingNotices() {
    val baseVc = VersionControlConfig(minVersionCode = 46, forceUpdate = false)
    assertFalse(RoleCapabilitiesResolver.hasHighRiskVersionControlChange(baseVc, baseVc.copy(latestVersionCode = 47)))
    assertTrue(RoleCapabilitiesResolver.hasHighRiskVersionControlChange(baseVc, baseVc.copy(forceUpdate = true)))

    val baseFlags = RemoteFlagsConfig(adCrisisKillSwitch = false, maintenanceModeEnabled = false)
    assertFalse(RoleCapabilitiesResolver.hasHighRiskRemoteFlagsChange(baseFlags, baseFlags.copy(featurePdfExportEnabled = false)))
    assertTrue(RoleCapabilitiesResolver.hasHighRiskRemoteFlagsChange(baseFlags, baseFlags.copy(adCrisisKillSwitch = true)))
    assertTrue(RoleCapabilitiesResolver.hasHighRiskRemoteFlagsChange(baseFlags, baseFlags.copy(maintenanceModeEnabled = true)))

    val banner = InAppNoticeItem(id = "n1", displayMode = NoticeDisplayMode.BANNER.tag)
    val dialog = InAppNoticeItem(id = "n2", displayMode = NoticeDisplayMode.DIALOG.tag)
    val blocking = InAppNoticeItem(id = "n3", displayMode = NoticeDisplayMode.FULLSCREEN_BLOCKING.tag, dismissible = false)
    assertFalse(RoleCapabilitiesResolver.touchesFullscreenBlockingNotice(listOf(banner), listOf(banner, dialog)))
    assertTrue(RoleCapabilitiesResolver.touchesFullscreenBlockingNotice(listOf(banner), listOf(banner, blocking)))
    assertTrue(RoleCapabilitiesResolver.touchesFullscreenBlockingNotice(listOf(blocking), listOf(blocking.copy(enabled = false))))
  }

  @Test
  fun adminMemberProfile_roundTripsJsonAndCapsExtraPermissions() {
    val overLimit = listOf(
      "edit_flags", "edit_ads_safe", "edit_maintenance_text", "edit_links",
      "edit_presets", "view_audit", "export_data", "restore_draft", "edit_flags", "bogus_perm",
    )
    val profile = AdminMemberProfile(
      uid = "uid_test_1",
      email = "member@example.com",
      displayName = "Test Member",
      roleKey = AdminRole.ADMIN.key,
      statusKey = MemberStatus.ACTIVE.key,
      extraPermissions = overLimit,
    )
    val parsed = AdminMemberProfile.fromJson(profile.toJson())
    assertEquals("uid_test_1", parsed.uid)
    assertEquals(AdminRole.ADMIN, parsed.role)
    assertEquals(MemberStatus.ACTIVE, parsed.status)
    assertEquals(AdminConstants.MAX_EXTRA_PERMISSIONS, parsed.extraPermissions.size)
    assertFalse("bogus_perm" in parsed.extraPermissions)
  }

  @Test
  fun worldTimeHelper_bdUtcRoundTrip_and12hFormatting() {
    val utcIso = "2026-12-28T16:30:00Z"
    val epochMs = com.example.core.WorldTimeHelper.parseIsoUtcMs(utcIso)
    assertNotNull(epochMs)
    assertEquals("UTC+06:00", com.example.core.WorldTimeHelper.formatOffsetLabel("Asia/Dhaka", epochMs!!))
    assertEquals("28 Dec 2026, 10:30 PM", com.example.core.WorldTimeHelper.formatDateTime12h(epochMs, "Asia/Dhaka"))

    val rebuiltMs = com.example.core.WorldTimeHelper.combineLocalPartsToEpochMs(
      year = 2026,
      monthZeroBased = 11, // December
      dayOfMonth = 28,
      hour24 = 22,
      minute = 30,
      tzId = "Asia/Dhaka",
    )
    assertEquals(utcIso, com.example.core.WorldTimeHelper.toIsoUtc(rebuiltMs))
  }

  @Test
  fun worldTimeHelper_dstAwareOffset_forNewYorkWinterAndSummer() {
    val winterMs = com.example.core.WorldTimeHelper.parseIsoUtcMs("2026-01-15T12:00:00Z")!!
    val summerMs = com.example.core.WorldTimeHelper.parseIsoUtcMs("2026-07-15T12:00:00Z")!!
    assertEquals("UTC-05:00", com.example.core.WorldTimeHelper.formatOffsetLabel("America/New_York", winterMs))
    assertEquals("UTC-04:00", com.example.core.WorldTimeHelper.formatOffsetLabel("America/New_York", summerMs))
  }

  @Test
  fun worldTimeHelper_defaultNowAndPlus10m_preservesExactSecondsAndAdds10Min() {
    val sampleMs = com.example.core.WorldTimeHelper.parseIsoUtcMs("2026-12-28T16:30:47Z")!!
    val (startIso, endIso) = com.example.core.WorldTimeHelper.defaultStartAndEndUtc(sampleMs)
    assertEquals("2026-12-28T16:30:47Z", startIso)
    assertEquals("2026-12-28T16:40:47Z", endIso)
  }

  @Test
  fun worldTimeHelper_datePickerRoundTrip_preservesExactCalendarDay() {
    val pickerMs = com.example.core.WorldTimeHelper.parseIsoDateToPickerUtcMs("2026-12-28", "Asia/Dhaka")
    assertEquals("2026-12-28", com.example.core.WorldTimeHelper.pickerUtcMsToIsoDate(pickerMs))
    val nyPickerMs = com.example.core.WorldTimeHelper.parseIsoDateToPickerUtcMs("2026-01-01", "America/New_York")
    assertEquals("2026-01-01", com.example.core.WorldTimeHelper.pickerUtcMsToIsoDate(nyPickerMs))
  }

  @Test
  fun worldTimeHelper_allZonesSearchAndWindowPreview() {
    val zones = com.example.core.WorldTimeHelper.buildTimezoneEntries()
    assertTrue("Expected full world timezone list, got ${zones.size}", zones.size >= 200)
    assertEquals("Asia/Dhaka", zones.first().id)

    val bdMatches = com.example.core.WorldTimeHelper.filterTimezones(zones, "bangladesh")
    assertTrue(bdMatches.any { it.id == "Asia/Dhaka" })
    val dubaiMatches = com.example.core.WorldTimeHelper.filterTimezones(zones, "dubai")
    assertTrue(dubaiMatches.any { it.id == "Asia/Dubai" })
    val plus6Matches = com.example.core.WorldTimeHelper.filterTimezones(zones, "+06:00")
    assertTrue(plus6Matches.any { it.id == "Asia/Dhaka" })

    val valid = com.example.core.WorldTimeHelper.buildWindowPreview(
      "2026-12-28T16:30:00Z",
      "2026-12-28T16:40:00Z",
      "Asia/Dhaka",
    )
    assertNotNull(valid)
    assertFalse(valid!!.isInvalidOrder)
    assertEquals("10m", valid.durationLabel)
    assertTrue(valid.primaryLine.contains("10:30 PM"))
    assertTrue(valid.primaryLine.contains("10:40 PM"))
    assertTrue(valid.utcHint.contains("2026-12-28T16:30:00Z"))

    val invalid = com.example.core.WorldTimeHelper.buildWindowPreview(
      "2026-12-28T17:00:00Z",
      "2026-12-28T16:30:00Z",
      "Asia/Dhaka",
    )
    assertNotNull(invalid)
    assertTrue(invalid!!.isInvalidOrder)
  }

  @Test
  fun worldTimeHelper_customDurationValidation_enforcesBoundsAndLongWarning() {
    assertEquals(
      com.example.core.DurationValidationResult.EmptyOrZero,
      com.example.core.WorldTimeHelper.validateCustomDuration("", com.example.core.DurationUnit.MINUTES),
    )
    assertEquals(
      com.example.core.DurationValidationResult.EmptyOrZero,
      com.example.core.WorldTimeHelper.validateCustomDuration("0", com.example.core.DurationUnit.MINUTES),
    )
    assertEquals(
      com.example.core.DurationValidationResult.ExceedsMax,
      com.example.core.WorldTimeHelper.validateCustomDuration("366", com.example.core.DurationUnit.DAYS),
    )
    assertEquals(
      com.example.core.DurationValidationResult.Valid(1, isLongWindow = false, isShortWindow = true),
      com.example.core.WorldTimeHelper.validateCustomDuration("1", com.example.core.DurationUnit.MINUTES),
    )
    assertEquals(
      com.example.core.DurationValidationResult.Valid(9, isLongWindow = false, isShortWindow = true),
      com.example.core.WorldTimeHelper.validateCustomDuration("9", com.example.core.DurationUnit.MINUTES),
    )
    assertEquals(
      com.example.core.DurationValidationResult.Valid(10, isLongWindow = false, isShortWindow = false),
      com.example.core.WorldTimeHelper.validateCustomDuration("10", com.example.core.DurationUnit.MINUTES),
    )
    assertEquals(
      com.example.core.DurationValidationResult.Valid(1_440, isLongWindow = false, isShortWindow = false),
      com.example.core.WorldTimeHelper.validateCustomDuration("24", com.example.core.DurationUnit.HOURS),
    )
    assertEquals(
      com.example.core.DurationValidationResult.Valid(2_880, isLongWindow = true, isShortWindow = false),
      com.example.core.WorldTimeHelper.validateCustomDuration("2", com.example.core.DurationUnit.DAYS),
    )
  }

  @Test
  fun worldTimeHelper_applyDurationFromStart_exactOneMinutePrecision() {
    val nowMs = com.example.core.WorldTimeHelper.parseIsoUtcMs("2026-12-28T16:35:47Z")!!
    val (sEmpty, eEmpty) = com.example.core.WorldTimeHelper.applyDurationFromStart("", 1, nowMs = nowMs)
    assertEquals("2026-12-28T16:35:47Z", sEmpty)
    assertEquals("2026-12-28T16:36:47Z", eEmpty)

    val preview = com.example.core.WorldTimeHelper.buildWindowPreview(sEmpty, eEmpty, "Asia/Dhaka")
    assertNotNull(preview)
    assertEquals("1m", preview!!.durationLabel)
    assertTrue(preview.primaryLine.contains("10:35:47 PM"))
    assertTrue(preview.primaryLine.contains("10:36:47 PM"))

    val existingStart = "2026-12-28T18:00:15Z"
    val (sKept, eRecalc) = com.example.core.WorldTimeHelper.applyDurationFromStart(existingStart, 60, nowMs = nowMs)
    assertEquals(existingStart, sKept)
    assertEquals("2026-12-28T19:00:15Z", eRecalc)
  }

  @Test
  fun remoteFlags_matchesMainAppV1_1_16DefaultsClampsAndBlankBannerWrite() {
    val defaults = RemoteFlagsConfig()
    assertEquals(180, defaults.interstitialCooldownSec)
    assertEquals(4, defaults.maxInterstitialsPerDay)
    assertEquals(2, defaults.maxInterstitialsPerSession)
    assertEquals(0, defaults.coldStartWarmupSec)
    assertEquals(30, defaults.rewardedShieldMinutes)
    assertEquals(3, defaults.newUserAdGraceDays)
    assertTrue(PreFlightValidator.validateRemoteFlags(defaults).isEmpty())

    val outOfBounds = defaults.copy(
      interstitialCooldownSec = 60,
      maxInterstitialsPerDay = 99,
      maxInterstitialsPerSession = 9,
      coldStartWarmupSec = 999,
      rewardedShieldMinutes = 250,
      newUserAdGraceDays = 40,
      maintenanceBannerTexts = mapOf("en" to "  ", "bn" to "Maintenance"),
    )
    val fsMap = outOfBounds.toFirestoreMap("admin@example.com")
    assertEquals(120, fsMap["interstitial_cooldown_sec"])
    assertEquals(10, fsMap["max_interstitials_per_day"])
    assertEquals(5, fsMap["max_interstitials_per_session"])
    assertEquals(600, fsMap["cold_start_warmup_sec"])
    assertEquals(180, fsMap["rewarded_shield_minutes"])
    assertEquals(30, fsMap["new_user_ad_grace_days"])
    // Explicitly writes "" so cleared languages overwrite stale Firestore strings
    assertTrue(fsMap.containsKey("maintenance_banner_text_en"))
    assertEquals("", fsMap["maintenance_banner_text_en"])
    assertEquals("Maintenance", fsMap["maintenance_banner_text_bn"])

    val roundtrip = RemoteFlagsConfig.fromJson(defaults.copy(maxInterstitialsPerSession = 3, coldStartWarmupSec = 15).toJson())
    assertEquals(3, roundtrip.maxInterstitialsPerSession)
    assertEquals(15, roundtrip.coldStartWarmupSec)
  }

  @Test
  fun inAppNotices_parseRawNoticesField_recoversLegacyArrayAndFlagsCorruptJson() {
    val validStr = InAppNoticeItem.listToJsonString(
      listOf(InAppNoticeItem(id = "str_1", titles = mapOf("en" to "Hi"))),
    )
    val okRes = InAppNoticeItem.parseRawNoticesField(validStr)
    assertEquals("String", okRes.rawType)
    assertEquals(1, okRes.items.size)
    assertEquals(null, okRes.warningMessage)

    val legacyArray = listOf(
      mapOf(
        "id" to "arr_1",
        "severity" to "warning",
        "display_mode" to "banner",
        "titles" to mapOf("en" to "Legacy Notice"),
      ),
    )
    val arrRes = InAppNoticeItem.parseRawNoticesField(legacyArray)
    assertTrue(arrRes.rawType.startsWith("Array/List"))
    assertEquals(1, arrRes.items.size)
    assertEquals("arr_1", arrRes.items.first().id)
    assertNotNull(arrRes.warningMessage)

    val corruptRes = InAppNoticeItem.parseRawNoticesField("{not-json-array")
    assertTrue(corruptRes.items.isEmpty())
    assertNotNull(corruptRes.warningMessage)
  }

  @Test
  fun syncManifest_monotonicRepairPreservesExistingLongsAndRepairsBadTypes() {
    val raw = mapOf<String, Any?>(
      "version_control_rev" to 10L,
      "remote_flags_rev" to "bad_string",
      "in_app_notices_rev" to 0L,
      "support_links_rev" to null,
      "domain_presets_rev" to 4,
      "global_rev" to 5L,
    )
    val repaired = SyncManifest.buildMonotonicRepairMap(raw, "super@example.com", nowMs = 123456L)
    assertEquals(10L, repaired["version_control_rev"])
    assertEquals(4L, repaired["domain_presets_rev"])
    assertEquals(11L, repaired["remote_flags_rev"])
    assertEquals(11L, repaired["in_app_notices_rev"])
    assertEquals(11L, repaired["support_links_rev"])
    assertTrue((repaired["global_rev"] as Long) >= 12L)
    assertEquals(123456L, repaired["updated_at_ms"])
    assertEquals("super@example.com", repaired["updated_by"])

    val bumped = SyncManifest.incrementForDoc(SyncManifest.fromMap(repaired), AdminConstants.DOC_REMOTE_FLAGS, nowMs = 200L, actor = "a@b.com")
    assertEquals(12L, bumped.remoteFlagsRev)
    assertEquals((repaired["global_rev"] as Long) + 1L, bumped.globalRev)
  }

  @Test
  fun validator_rejectsHostlessHttpsAndOversizedEmail() {
    assertNotNull(PreFlightValidator.validateHttpsUrl("https://"))
    assertNotNull(PreFlightValidator.validateHttpsUrl("https:///path"))
    assertEquals(null, PreFlightValidator.validateHttpsUrl("https://overtime.bd/privacy"))

    val tooLongEmail = "a".repeat(250) + "@example.com"
    assertNotNull(PreFlightValidator.validateEmail(tooLongEmail))
  }
}
