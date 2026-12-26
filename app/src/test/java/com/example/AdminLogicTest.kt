package com.example

import com.example.core.AdminConstants
import com.example.core.CsvAndBackupHelper
import com.example.core.DiffEngine
import com.example.core.PreFlightValidator
import com.example.model.AppLockConfig
import com.example.model.DomainPresetsConfig
import com.example.model.InAppNoticeItem
import com.example.model.MetricsSnapshot
import com.example.model.RemoteFlagsConfig
import com.example.model.SupportLinksConfig
import com.example.model.VersionControlConfig
import com.example.security.AppLockCrypto
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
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
}
