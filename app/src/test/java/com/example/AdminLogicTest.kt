package com.example

import com.example.core.AdminConstants
import com.example.core.AppLanguageMode
import com.example.core.AppLocaleHelper
import com.example.core.CsvAndBackupHelper
import com.example.core.DiffEngine
import com.example.core.HttpProbeOutcome
import com.example.core.InternetFailureReason
import com.example.core.InternetProbeLogic
import com.example.core.PreFlightValidator
import com.example.model.AppLockConfig
import com.example.model.DomainPresetsConfig
import com.example.model.InAppNoticeItem
import com.example.model.MetricsSnapshot
import com.example.model.RemoteFlagsConfig
import com.example.model.SupportLinksConfig
import com.example.model.VersionControlConfig
import com.example.security.AppLockCrypto
import java.io.File
import java.util.Locale
import javax.xml.parsers.DocumentBuilderFactory
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotEquals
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
    val badFlags = RemoteFlagsConfig(interstitialCooldownSec = 10)
    assertTrue(PreFlightValidator.validateRemoteFlags(badFlags).any { it.contains("30") })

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
  fun versionControl_targetsV1_1_14AndAcceptsMarketUrls() {
    assertEquals(46, AdminConstants.CURRENT_VERSION_CODE)
    assertEquals("1.1.14", AdminConstants.CURRENT_VERSION_NAME)

    val validMarket = VersionControlConfig(
      minVersionCode = 46,
      latestVersionCode = 46,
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
    val defaultNotice = InAppNoticeItem(id = "n1")
    assertEquals(999999, defaultNotice.targetMaxVersion)
    assertTrue(PreFlightValidator.validateInAppNotices(listOf(defaultNotice)).isEmpty())

    val duplicate = listOf(InAppNoticeItem(id = "dup"), InAppNoticeItem(id = "dup"))
    assertTrue(PreFlightValidator.validateInAppNotices(duplicate).any { it.contains("duplicate", ignoreCase = true) })

    val eleven = (1..11).map { InAppNoticeItem(id = "n_$it") }
    assertTrue(PreFlightValidator.validateInAppNotices(eleven).any { it.contains("Maximum 10") })

    val badRange = listOf(InAppNoticeItem(id = "bad_range", targetMinVersion = 50, targetMaxVersion = 46))
    assertTrue(PreFlightValidator.validateInAppNotices(badRange).any { it.contains("target_max_version") })

    val badCta = listOf(InAppNoticeItem(id = "bad_cta", ctaUrl = "market://details?id=com.overtime.bd"))
    assertTrue(PreFlightValidator.validateInAppNotices(badCta).any { it.contains("https://") })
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
}
