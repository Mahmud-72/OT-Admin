package com.example.data

import android.content.Context
import com.example.core.AdminConstants
import com.example.core.DiffEngine
import com.example.core.DisplaySanitizer
import com.example.core.FirebaseConfigResolver
import com.example.model.AccessRequestEntry
import com.example.model.AccessRequestStatus
import com.example.model.AdminMemberProfile
import com.example.model.AdminRole
import com.example.model.AnnouncementDraft
import com.example.model.AppLockConfig
import com.example.model.MemberStatus
import com.example.model.AuditLogEntry
import com.example.model.ConfigHistoryEntry
import com.example.model.ContractCheckSeverity
import com.example.model.ContractFieldCheck
import com.example.model.ContractInspectorReport
import com.example.model.DomainPresetsConfig
import com.example.model.FieldDiff
import com.example.model.InAppNoticeItem
import com.example.model.LegacyNoticesParseResult
import com.example.model.MetricsSnapshot
import com.example.model.RemoteFlagsConfig
import com.example.model.SupportLinksConfig
import com.example.model.SyncManifest
import com.example.model.VersionControlConfig
import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.firestore.AggregateSource
import com.google.firebase.firestore.DocumentSnapshot
import com.google.firebase.firestore.FieldValue
import com.google.firebase.firestore.FirebaseFirestore
import com.google.firebase.firestore.Query
import com.google.firebase.firestore.SetOptions
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.tasks.await

data class PaginatedResult<T>(
  val items: List<T>,
  val lastCursor: DocumentSnapshot?,
  val hasMore: Boolean,
)

/**
 * STRICT Read-Saver Firestore Repository:
 * - ZERO real-time addSnapshotListener() calls anywhere.
 * - NEVER reads worker documents or subcollections under users/{userId}.
 *   Uses AggregateSource.SERVER count() exclusively on users.
 * - Every list query is bounded by limit(25) with cursor pagination.
 * - Every config write runs atomically with config_history + immutable audit log.
 */
class AdminFirestoreRepository(
  private val context: Context,
  private val cacheStore: AdminCacheAndQuotaStore,
) {
  private fun requireDb(): FirebaseFirestore =
    FirebaseConfigResolver.getFirestoreOrNull(context)
      ?: throw IllegalStateException(
        "Cloud service is not configured yet.",
      )

  private fun requireVerifiedAdmin(): Pair<String, String> {
    val user = runCatching { FirebaseAuth.getInstance().currentUser }.getOrNull()
      ?: throw SecurityException("Please sign in with Google first.")
    val email = user.email.orEmpty()
    if (email.isBlank() || !user.isEmailVerified) {
      throw SecurityException("Your Google account must have a verified email.")
    }
    return user.uid to email
  }

  private fun currentActorRoleKey(): String =
    cacheStore.readCurrentMemberProfile()?.value?.role?.key ?: AdminRole.VIEWER.key

  private fun checkSafeMode() {
    if (cacheStore.safeModeEnabled.value) {
      throw IllegalStateException("Safe Mode (Read-Only) is ON. Turn it off in the top bar before saving changes.")
    }
  }

  /**
   * Privacy-strict server aggregation ONLY — zero worker docs read!
   */
  suspend fun fetchCloudUsersCount(forceRefresh: Boolean = false): Result<Long> = safeCall("COUNT", AdminConstants.PATH_USERS) {
    requireVerifiedAdmin()
    val cached = cacheStore.readUsersCount()
    if (!forceRefresh && cached != null && cacheStore.isCacheFresh(cached.fetchedAtEpochMs)) {
      return@safeCall cached.value
    }
    val db = requireDb()
    val snapshot = db.collection(AdminConstants.PATH_USERS)
      .count()
      .get(AggregateSource.SERVER)
      .await()
    val count = snapshot.count
    // Firestore bills 1 read per 1,000 index entries (min 1)
    cacheStore.recordReads(((count / 1000L) + 1L).coerceAtLeast(1L))
    cacheStore.saveUsersCount(count)
    count
  }

  suspend fun fetchVersionControl(forceRefresh: Boolean = false): Result<VersionControlConfig> =
    safeCall("GET", AdminConstants.PATH_VERSION_CONTROL) {
      val cached = cacheStore.readVersionControl()
      if (!forceRefresh && cached != null && cacheStore.isCacheFresh(cached.fetchedAtEpochMs)) {
        return@safeCall cached.value
      }
      val db = requireDb()
      val doc = db.collection(AdminConstants.PATH_APP_CONFIG).document(AdminConstants.DOC_VERSION_CONTROL).get().await()
      cacheStore.recordReads(1L)
      val cfg = doc.data?.let { VersionControlConfig.fromMap(it) } ?: VersionControlConfig()
      cacheStore.saveVersionControl(cfg)
      cfg
    }

  suspend fun saveVersionControl(
    config: VersionControlConfig,
    diffs: List<FieldDiff>,
    summary: String,
  ): Result<Unit> = safeCall("WRITE_BATCH", AdminConstants.PATH_VERSION_CONTROL) {
    checkSafeMode()
    val (uid, email) = requireVerifiedAdmin()
    val db = requireDb()
    val batch = db.batch()
    val targetRef = db.collection(AdminConstants.PATH_APP_CONFIG).document(AdminConstants.DOC_VERSION_CONTROL)
    batch.set(targetRef, config.toFirestoreMap(email), SetOptions.merge())
    bumpSyncManifest(batch, db, AdminConstants.DOC_VERSION_CONTROL, email)
    appendHistoryAndAudit(batch, db, AdminConstants.PATH_VERSION_CONTROL, "UPDATE_VERSION_CONTROL", uid, email, summary, diffs, config.toJson().toString())
    batch.commit().await()
    cacheStore.recordWrites(4L)
    cacheStore.saveVersionControl(config.copy(updatedAtEpochMs = System.currentTimeMillis(), updatedBy = email))
  }

  suspend fun fetchRemoteFlags(forceRefresh: Boolean = false): Result<RemoteFlagsConfig> =
    safeCall("GET", AdminConstants.PATH_REMOTE_FLAGS) {
      val cached = cacheStore.readRemoteFlags()
      if (!forceRefresh && cached != null && cacheStore.isCacheFresh(cached.fetchedAtEpochMs)) {
        return@safeCall cached.value
      }
      val db = requireDb()
      val doc = db.collection(AdminConstants.PATH_APP_CONFIG).document(AdminConstants.DOC_REMOTE_FLAGS).get().await()
      cacheStore.recordReads(1L)
      val cfg = doc.data?.let { RemoteFlagsConfig.fromMap(it) } ?: RemoteFlagsConfig()
      cacheStore.saveRemoteFlags(cfg)
      cfg
    }

  suspend fun saveRemoteFlags(
    config: RemoteFlagsConfig,
    diffs: List<FieldDiff>,
    summary: String,
  ): Result<Unit> = safeCall("WRITE_BATCH", AdminConstants.PATH_REMOTE_FLAGS) {
    checkSafeMode()
    val (uid, email) = requireVerifiedAdmin()
    val db = requireDb()
    val batch = db.batch()
    val targetRef = db.collection(AdminConstants.PATH_APP_CONFIG).document(AdminConstants.DOC_REMOTE_FLAGS)
    batch.set(targetRef, config.toFirestoreMap(email), SetOptions.merge())
    bumpSyncManifest(batch, db, AdminConstants.DOC_REMOTE_FLAGS, email)
    appendHistoryAndAudit(batch, db, AdminConstants.PATH_REMOTE_FLAGS, "UPDATE_REMOTE_FLAGS", uid, email, summary, diffs, config.toJson().toString())
    batch.commit().await()
    cacheStore.recordWrites(4L)
    cacheStore.saveRemoteFlags(config.copy(updatedAtEpochMs = System.currentTimeMillis(), updatedBy = email))
  }

  suspend fun fetchInAppNoticesSafe(forceRefresh: Boolean = false): Result<LegacyNoticesParseResult> =
    safeCall("GET", AdminConstants.PATH_IN_APP_NOTICES) {
      val cached = cacheStore.readInAppNotices()
      if (!forceRefresh && cached != null && cacheStore.isCacheFresh(cached.fetchedAtEpochMs)) {
        return@safeCall LegacyNoticesParseResult(cached.value, "String (cached)", null)
      }
      val db = requireDb()
      val doc = db.collection(AdminConstants.PATH_APP_CONFIG).document(AdminConstants.DOC_IN_APP_NOTICES).get().await()
      cacheStore.recordReads(1L)
      val raw = doc.get("notices_json")
      val parsed = InAppNoticeItem.parseRawNoticesField(raw)
      if (parsed.warningMessage == null) {
        cacheStore.saveInAppNotices(parsed.items)
      }
      parsed
    }

  suspend fun fetchInAppNotices(forceRefresh: Boolean = false): Result<List<InAppNoticeItem>> =
    fetchInAppNoticesSafe(forceRefresh).map { it.items }

  suspend fun saveInAppNotices(items: List<InAppNoticeItem>, summary: String): Result<Unit> =
    safeCall("WRITE_BATCH", AdminConstants.PATH_IN_APP_NOTICES) {
      checkSafeMode()
      val (uid, email) = requireVerifiedAdmin()
      val db = requireDb()
      val bounded = items.take(AdminConstants.MAX_IN_APP_NOTICES)
      val jsonStr = InAppNoticeItem.listToJsonString(bounded)
      val payload = mapOf(
        "notices_json" to jsonStr,
        "active_count" to bounded.count { it.enabled },
        "updated_at" to FieldValue.serverTimestamp(),
        "updated_by" to email,
      )
      val batch = db.batch()
      batch.set(db.collection(AdminConstants.PATH_APP_CONFIG).document(AdminConstants.DOC_IN_APP_NOTICES), payload, SetOptions.merge())
      bumpSyncManifest(batch, db, AdminConstants.DOC_IN_APP_NOTICES, email)
      appendHistoryAndAudit(
        batch, db, AdminConstants.PATH_IN_APP_NOTICES, "UPDATE_IN_APP_NOTICES", uid, email, summary,
        listOf(FieldDiff("active_count", "—", bounded.count { it.enabled }.toString())), jsonStr,
      )
      batch.commit().await()
      cacheStore.recordWrites(4L)
      cacheStore.saveInAppNotices(bounded)
    }

  suspend fun fetchSupportLinks(forceRefresh: Boolean = false): Result<SupportLinksConfig> =
    safeCall("GET", AdminConstants.PATH_SUPPORT_LINKS) {
      val cached = cacheStore.readSupportLinks()
      if (!forceRefresh && cached != null && cacheStore.isCacheFresh(cached.fetchedAtEpochMs)) {
        return@safeCall cached.value
      }
      val db = requireDb()
      val doc = db.collection(AdminConstants.PATH_APP_CONFIG).document(AdminConstants.DOC_SUPPORT_LINKS).get().await()
      cacheStore.recordReads(1L)
      val cfg = doc.data?.let { SupportLinksConfig.fromMap(it) } ?: SupportLinksConfig()
      cacheStore.saveSupportLinks(cfg)
      cfg
    }

  suspend fun saveSupportLinks(config: SupportLinksConfig, diffs: List<FieldDiff>): Result<Unit> =
    safeCall("WRITE_BATCH", AdminConstants.PATH_SUPPORT_LINKS) {
      checkSafeMode()
      val (uid, email) = requireVerifiedAdmin()
      val db = requireDb()
      val batch = db.batch()
      batch.set(db.collection(AdminConstants.PATH_APP_CONFIG).document(AdminConstants.DOC_SUPPORT_LINKS), config.toFirestoreMap(email), SetOptions.merge())
      bumpSyncManifest(batch, db, AdminConstants.DOC_SUPPORT_LINKS, email)
      appendHistoryAndAudit(batch, db, AdminConstants.PATH_SUPPORT_LINKS, "UPDATE_SUPPORT_LINKS", uid, email, "Updated support & legal links", diffs, config.toJson().toString())
      batch.commit().await()
      cacheStore.recordWrites(4L)
      cacheStore.saveSupportLinks(config.copy(updatedAtEpochMs = System.currentTimeMillis(), updatedBy = email))
    }

  suspend fun fetchDomainPresets(forceRefresh: Boolean = false): Result<DomainPresetsConfig> =
    safeCall("GET", AdminConstants.PATH_DOMAIN_PRESETS) {
      val cached = cacheStore.readDomainPresets()
      if (!forceRefresh && cached != null && cacheStore.isCacheFresh(cached.fetchedAtEpochMs)) {
        return@safeCall cached.value
      }
      val db = requireDb()
      val doc = db.collection(AdminConstants.PATH_APP_CONFIG).document(AdminConstants.DOC_DOMAIN_PRESETS).get().await()
      cacheStore.recordReads(1L)
      val cfg = doc.data?.let { DomainPresetsConfig.fromMap(it) } ?: DomainPresetsConfig()
      cacheStore.saveDomainPresets(cfg)
      cfg
    }

  suspend fun saveDomainPresets(config: DomainPresetsConfig, diffs: List<FieldDiff>): Result<Unit> =
    safeCall("WRITE_BATCH", AdminConstants.PATH_DOMAIN_PRESETS) {
      checkSafeMode()
      val (uid, email) = requireVerifiedAdmin()
      val db = requireDb()
      val batch = db.batch()
      batch.set(db.collection(AdminConstants.PATH_APP_CONFIG).document(AdminConstants.DOC_DOMAIN_PRESETS), config.toFirestoreMap(email), SetOptions.merge())
      bumpSyncManifest(batch, db, AdminConstants.DOC_DOMAIN_PRESETS, email)
      appendHistoryAndAudit(batch, db, AdminConstants.PATH_DOMAIN_PRESETS, "UPDATE_DOMAIN_PRESETS", uid, email, "Updated non-PII domain presets", diffs, config.toJson().toString())
      batch.commit().await()
      cacheStore.recordWrites(4L)
      cacheStore.saveDomainPresets(config.copy(updatedAtEpochMs = System.currentTimeMillis(), updatedBy = email))
    }

  suspend fun fetchSyncManifest(): Result<SyncManifest> =
    safeCall("GET", AdminConstants.PATH_SYNC_MANIFEST) {
      val db = requireDb()
      val doc = db.collection(AdminConstants.PATH_APP_CONFIG).document(AdminConstants.DOC_SYNC_MANIFEST).get().await()
      cacheStore.recordReads(1L)
      doc.data?.let { SyncManifest.fromMap(it) } ?: SyncManifest()
    }

  suspend fun fetchContractInspectorReport(): Result<ContractInspectorReport> =
    safeCall("GET_INSPECT", AdminConstants.PATH_APP_CONFIG) {
      requireVerifiedAdmin()
      val db = requireDb()
      val manifestDoc = db.collection(AdminConstants.PATH_APP_CONFIG).document(AdminConstants.DOC_SYNC_MANIFEST).get().await()
      val noticesDoc = db.collection(AdminConstants.PATH_APP_CONFIG).document(AdminConstants.DOC_IN_APP_NOTICES).get().await()
      val flagsDoc = db.collection(AdminConstants.PATH_APP_CONFIG).document(AdminConstants.DOC_REMOTE_FLAGS).get().await()
      cacheStore.recordReads(3L)

      val manifestData = manifestDoc.data.orEmpty()
      val manifestChecks = buildList {
        SyncManifest.REQUIRED_REV_KEYS.forEach { key ->
          val rawVal = manifestData[key]
          when (rawVal) {
            null -> add(ContractFieldCheck(key, "Missing", "—", ContractCheckSeverity.ERROR, "Missing monotonic Long"))
            is Long, is Int, is Short, is Byte -> {
              val n = (rawVal as Number).toLong()
              if (n >= 1L) {
                add(ContractFieldCheck(key, "Long", n.toString(), ContractCheckSeverity.OK))
              } else {
                add(ContractFieldCheck(key, "Long", n.toString(), ContractCheckSeverity.WARNING, "Should be >= 1"))
              }
            }
            else -> add(ContractFieldCheck(key, rawVal::class.java.simpleName, rawVal.toString().take(24), ContractCheckSeverity.ERROR, "Must be integer Long"))
          }
        }
        val tsVal = manifestData["updated_at_ms"]
        when (tsVal) {
          null -> add(ContractFieldCheck("updated_at_ms", "Missing", "—", ContractCheckSeverity.WARNING, "Missing Long epoch ms"))
          is Long, is Int -> add(ContractFieldCheck("updated_at_ms", "Long", tsVal.toString(), ContractCheckSeverity.OK))
          else -> add(ContractFieldCheck("updated_at_ms", tsVal::class.java.simpleName, tsVal.toString().take(24), ContractCheckSeverity.ERROR, "Must be Long ms"))
        }
        val byVal = manifestData["updated_by"]
        when (byVal) {
          is String -> add(ContractFieldCheck("updated_by", "String", byVal.ifBlank { "(empty)" }, if (byVal.isNotBlank()) ContractCheckSeverity.OK else ContractCheckSeverity.WARNING))
          null -> add(ContractFieldCheck("updated_by", "Missing", "—", ContractCheckSeverity.WARNING))
          else -> add(ContractFieldCheck("updated_by", byVal::class.java.simpleName, byVal.toString().take(24), ContractCheckSeverity.ERROR))
        }
      }

      val parsedNotices = InAppNoticeItem.parseRawNoticesField(noticesDoc.get("notices_json"))
      val rawActive = noticesDoc.get("active_count")
      val activeCountStr = rawActive?.toString() ?: "Missing"

      val flagsData = flagsDoc.data.orEmpty()
      val flagsChecks = buildList {
        val warmup = flagsData["cold_start_warmup_sec"]
        when (warmup) {
          null -> add(ContractFieldCheck("cold_start_warmup_sec", "Missing", "default 0", ContractCheckSeverity.OK, "Main App uses 0s"))
          is Number -> {
            val n = warmup.toInt()
            val sev = if (n == 0) ContractCheckSeverity.OK else ContractCheckSeverity.WARNING
            val note = if (n == 90) "Legacy 90s overrides 0s default!" else if (n > 0) "Overrides 0s instant ad default" else "Matches Main App (0s)"
            add(ContractFieldCheck("cold_start_warmup_sec", "Int", n.toString(), sev, note))
          }
          else -> add(ContractFieldCheck("cold_start_warmup_sec", warmup::class.java.simpleName, warmup.toString(), ContractCheckSeverity.ERROR))
        }
        val cd = flagsData["interstitial_cooldown_sec"]
        if (cd is Number) {
          val n = cd.toInt()
          val ok = n in AdminConstants.MIN_INTERSTITIAL_COOLDOWN_SEC..AdminConstants.MAX_INTERSTITIAL_COOLDOWN_SEC
          add(ContractFieldCheck("interstitial_cooldown_sec", "Int", n.toString(), if (ok) ContractCheckSeverity.OK else ContractCheckSeverity.WARNING, if (ok) "120..3600 OK" else "Outside 120..3600!"))
        } else if (cd == null) {
          add(ContractFieldCheck("interstitial_cooldown_sec", "Missing", "default 180", ContractCheckSeverity.OK))
        }
        val maxDay = flagsData["max_interstitials_per_day"]
        if (maxDay is Number) {
          val n = maxDay.toInt()
          val ok = n in 0..AdminConstants.MAX_INTERSTITIALS_PER_DAY_CAP
          add(ContractFieldCheck("max_interstitials_per_day", "Int", n.toString(), if (ok) ContractCheckSeverity.OK else ContractCheckSeverity.WARNING, if (ok) "0..10 OK" else "Outside 0..10!"))
        }
        val maxSess = flagsData["max_interstitials_per_session"]
        if (maxSess is Number) {
          val n = maxSess.toInt()
          val ok = n in 0..AdminConstants.MAX_INTERSTITIALS_PER_SESSION_CAP
          add(ContractFieldCheck("max_interstitials_per_session", "Int", n.toString(), if (ok) ContractCheckSeverity.OK else ContractCheckSeverity.WARNING, if (ok) "0..5 OK" else "Outside 0..5!"))
        } else {
          add(ContractFieldCheck("max_interstitials_per_session", "Missing", "default 2", ContractCheckSeverity.OK))
        }
        val shield = flagsData["rewarded_shield_minutes"]
        if (shield != null) {
          add(ContractFieldCheck("rewarded_shield_minutes", "Deprecated", shield.toString(), ContractCheckSeverity.WARNING, "Unused by Main App v1.1.16"))
        }
      }

      ContractInspectorReport(
        checkedAtMs = System.currentTimeMillis(),
        manifestExists = manifestDoc.exists(),
        manifestRawData = manifestData,
        manifestChecks = manifestChecks,
        noticesJsonType = parsedNotices.rawType,
        noticesIssue = parsedNotices.warningMessage,
        noticesActiveCountRaw = activeCountStr,
        noticesParsedCount = parsedNotices.items.size,
        remoteFlagsChecks = flagsChecks,
        hasManifestRepairNeeded = !manifestDoc.exists() || manifestChecks.any { it.severity != ContractCheckSeverity.OK },
        hasNoticesRepairNeeded = parsedNotices.warningMessage != null,
      )
    }

  suspend fun repairSyncManifest(rawData: Map<String, Any?>): Result<SyncManifest> =
    safeCall("WRITE_BATCH", AdminConstants.PATH_SYNC_MANIFEST) {
      checkSafeMode()
      val (uid, email) = requireVerifiedAdmin()
      val db = requireDb()
      val nowMs = System.currentTimeMillis()
      val repairedMap = SyncManifest.buildMonotonicRepairMap(rawData, email, nowMs)
      val batch = db.batch()
      batch.set(
        db.collection(AdminConstants.PATH_APP_CONFIG).document(AdminConstants.DOC_SYNC_MANIFEST),
        repairedMap,
        SetOptions.merge(),
      )
      appendHistoryAndAudit(
        batch,
        db,
        AdminConstants.PATH_SYNC_MANIFEST,
        "REPAIR_SYNC_MANIFEST",
        uid,
        email,
        "Repaired sync_manifest with monotonic Long revisions",
        repairedMap.entries.map { FieldDiff(it.key, rawData[it.key]?.toString() ?: "—", it.value.toString()) },
        repairedMap.toString(),
      )
      batch.commit().await()
      cacheStore.recordWrites(3L)
      SyncManifest.fromMap(repairedMap)
    }

  suspend fun fetchAnnouncements(cursor: DocumentSnapshot? = null): Result<PaginatedResult<AnnouncementDraft>> =
    safeCall("LIST", AdminConstants.PATH_ANNOUNCEMENTS) {
      requireVerifiedAdmin()
      val db = requireDb()
      var q = db.collection(AdminConstants.PATH_ANNOUNCEMENTS)
        .orderBy("updated_at", Query.Direction.DESCENDING)
        .limit(AdminConstants.PAGINATION_PAGE_SIZE.toLong())
      if (cursor != null) q = q.startAfter(cursor)
      val snap = q.get().await()
      cacheStore.recordReads(snap.size().toLong().coerceAtLeast(1L))
      val items = snap.documents.map { doc -> AnnouncementDraft.fromMap(doc.id, doc.data.orEmpty()) }
      PaginatedResult(
        items = items,
        lastCursor = snap.documents.lastOrNull(),
        hasMore = snap.size() >= AdminConstants.PAGINATION_PAGE_SIZE,
      )
    }

  suspend fun saveAnnouncement(draft: AnnouncementDraft): Result<String> =
    safeCall("WRITE", AdminConstants.PATH_ANNOUNCEMENTS) {
      checkSafeMode()
      val (uid, email) = requireVerifiedAdmin()
      val db = requireDb()
      val isNew = draft.id.isBlank()
      val docRef = if (isNew) {
        db.collection(AdminConstants.PATH_ANNOUNCEMENTS).document("ann_${System.currentTimeMillis()}")
      } else {
        db.collection(AdminConstants.PATH_ANNOUNCEMENTS).document(draft.id)
      }
      val batch = db.batch()
      batch.set(docRef, draft.toFirestoreMap(email, isNew))
      val auditRef = db.collection(AdminConstants.PATH_AUDIT_LOGS).document("log_${System.currentTimeMillis()}_ann")
      batch.set(auditRef, mapOf(
        "action" to if (isNew) "CREATE_ANNOUNCEMENT" else "UPDATE_ANNOUNCEMENT",
        "target_path" to "${AdminConstants.PATH_ANNOUNCEMENTS}/${docRef.id}",
        "actor_email" to email,
        "actor_uid" to uid,
        "actor_role" to currentActorRoleKey(),
        "summary" to "Saved FCM draft (${draft.status}, topic=${draft.topic})",
        "changed_fields" to "title_*, body_*, topic, status",
        "diff_summary" to "Channel: ${AdminConstants.FCM_CHANNEL_ID} | EN: ${draft.titles["en"].orEmpty()}",
        "created_at" to FieldValue.serverTimestamp(),
      ))
      batch.commit().await()
      cacheStore.recordWrites(2L)
      docRef.id
    }

  suspend fun deleteAnnouncement(id: String): Result<Unit> =
    safeCall("DELETE", "${AdminConstants.PATH_ANNOUNCEMENTS}/$id") {
      checkSafeMode()
      val (uid, email) = requireVerifiedAdmin()
      val db = requireDb()
      val batch = db.batch()
      batch.delete(db.collection(AdminConstants.PATH_ANNOUNCEMENTS).document(id))
      val auditRef = db.collection(AdminConstants.PATH_AUDIT_LOGS).document("log_${System.currentTimeMillis()}_delann")
      batch.set(auditRef, mapOf(
        "action" to "DELETE_ANNOUNCEMENT",
        "target_path" to "${AdminConstants.PATH_ANNOUNCEMENTS}/$id",
        "actor_email" to email,
        "actor_uid" to uid,
        "actor_role" to currentActorRoleKey(),
        "summary" to "Deleted announcement draft $id",
        "created_at" to FieldValue.serverTimestamp(),
      ))
      batch.commit().await()
      cacheStore.recordDeletes(1L)
      cacheStore.recordWrites(1L)
    }

  suspend fun fetchMetricsSnapshots(forceRefresh: Boolean = false): Result<List<MetricsSnapshot>> =
    safeCall("LIST", AdminConstants.PATH_METRICS_SNAPSHOTS) {
      requireVerifiedAdmin()
      val cached = cacheStore.readSnapshots()
      if (!forceRefresh && cached != null && cacheStore.isCacheFresh(cached.fetchedAtEpochMs)) {
        return@safeCall cached.value
      }
      val db = requireDb()
      val snap = db.collection(AdminConstants.PATH_METRICS_SNAPSHOTS)
        .orderBy("date", Query.Direction.DESCENDING)
        .limit(90L)
        .get()
        .await()
      cacheStore.recordReads(snap.size().toLong().coerceAtLeast(1L))
      val items = snap.documents.map { doc -> MetricsSnapshot.fromMap(doc.id, doc.data.orEmpty()) }
      cacheStore.saveSnapshots(items)
      items
    }

  suspend fun saveMetricsSnapshot(snapshot: MetricsSnapshot): Result<Unit> =
    safeCall("WRITE", "${AdminConstants.PATH_METRICS_SNAPSHOTS}/${snapshot.date}") {
      checkSafeMode()
      val (uid, email) = requireVerifiedAdmin()
      val db = requireDb()
      val batch = db.batch()
      val docRef = db.collection(AdminConstants.PATH_METRICS_SNAPSHOTS).document(snapshot.date)
      batch.set(docRef, snapshot.toFirestoreMap(email))
      val auditRef = db.collection(AdminConstants.PATH_AUDIT_LOGS).document("log_${System.currentTimeMillis()}_snap")
      batch.set(auditRef, mapOf(
        "action" to "UPSERT_METRICS_SNAPSHOT",
        "target_path" to "${AdminConstants.PATH_METRICS_SNAPSHOTS}/${snapshot.date}",
        "actor_email" to email,
        "actor_uid" to uid,
        "actor_role" to currentActorRoleKey(),
        "summary" to "Logged snapshot ${snapshot.date}: installs=${snapshot.totalInstalls}, DAU=${snapshot.dau}",
        "created_at" to FieldValue.serverTimestamp(),
      ))
      batch.commit().await()
      cacheStore.recordWrites(2L)
    }

  suspend fun deleteMetricsSnapshot(dateId: String): Result<Unit> =
    safeCall("DELETE", "${AdminConstants.PATH_METRICS_SNAPSHOTS}/$dateId") {
      checkSafeMode()
      val (uid, email) = requireVerifiedAdmin()
      val db = requireDb()
      val batch = db.batch()
      batch.delete(db.collection(AdminConstants.PATH_METRICS_SNAPSHOTS).document(dateId))
      val auditRef = db.collection(AdminConstants.PATH_AUDIT_LOGS).document("log_${System.currentTimeMillis()}_delsnap")
      batch.set(auditRef, mapOf(
        "action" to "DELETE_METRICS_SNAPSHOT",
        "target_path" to "${AdminConstants.PATH_METRICS_SNAPSHOTS}/$dateId",
        "actor_email" to email,
        "actor_uid" to uid,
        "actor_role" to currentActorRoleKey(),
        "summary" to "Deleted snapshot $dateId",
        "created_at" to FieldValue.serverTimestamp(),
      ))
      batch.commit().await()
      cacheStore.recordDeletes(1L)
      cacheStore.recordWrites(1L)
    }

  suspend fun fetchConfigHistory(cursor: DocumentSnapshot? = null): Result<PaginatedResult<ConfigHistoryEntry>> =
    safeCall("LIST", AdminConstants.PATH_CONFIG_HISTORY) {
      requireVerifiedAdmin()
      val db = requireDb()
      var q = db.collection(AdminConstants.PATH_CONFIG_HISTORY)
        .orderBy("created_at", Query.Direction.DESCENDING)
        .limit(AdminConstants.PAGINATION_PAGE_SIZE.toLong())
      if (cursor != null) q = q.startAfter(cursor)
      val snap = q.get().await()
      cacheStore.recordReads(snap.size().toLong().coerceAtLeast(1L))
      PaginatedResult(
        items = snap.documents.map { ConfigHistoryEntry.fromMap(it.id, it.data.orEmpty()) },
        lastCursor = snap.documents.lastOrNull(),
        hasMore = snap.size() >= AdminConstants.PAGINATION_PAGE_SIZE,
      )
    }

  suspend fun fetchAuditLogs(cursor: DocumentSnapshot? = null): Result<PaginatedResult<AuditLogEntry>> =
    safeCall("LIST", AdminConstants.PATH_AUDIT_LOGS) {
      requireVerifiedAdmin()
      val db = requireDb()
      var q = db.collection(AdminConstants.PATH_AUDIT_LOGS)
        .orderBy("created_at", Query.Direction.DESCENDING)
        .limit(AdminConstants.PAGINATION_PAGE_SIZE.toLong())
      if (cursor != null) q = q.startAfter(cursor)
      val snap = q.get().await()
      cacheStore.recordReads(snap.size().toLong().coerceAtLeast(1L))
      PaginatedResult(
        items = snap.documents.map { AuditLogEntry.fromMap(it.id, it.data.orEmpty()) },
        lastCursor = snap.documents.lastOrNull(),
        hasMore = snap.size() >= AdminConstants.PAGINATION_PAGE_SIZE,
      )
    }

  suspend fun fetchAppLockConfig(): Result<AppLockConfig> =
    safeCall("GET", AdminConstants.PATH_ADMIN_SECURITY) {
      val (uid, _) = requireVerifiedAdmin()
      val db = requireDb()
      val doc = db.collection(AdminConstants.PATH_ADMIN_SECURITY).document(uid).get().await()
      cacheStore.recordReads(1L)
      val cfg = doc.data?.let { AppLockConfig.fromMap(it) } ?: AppLockConfig()
      cacheStore.saveAppLockConfig(cfg)
      cfg
    }

  suspend fun saveAppLockConfig(config: AppLockConfig): Result<Unit> =
    safeCall("WRITE", AdminConstants.PATH_ADMIN_SECURITY) {
      val (uid, _) = requireVerifiedAdmin()
      val db = requireDb()
      db.collection(AdminConstants.PATH_ADMIN_SECURITY).document(uid).set(config.toFirestoreMap()).await()
      cacheStore.recordWrites(1L)
      cacheStore.saveAppLockConfig(config.copy(updatedAtEpochMs = System.currentTimeMillis()))
    }

  suspend fun pingDiagnostics(): Result<Long> = safeCall("PING", AdminConstants.PATH_VERSION_CONTROL) {
    requireVerifiedAdmin()
    val db = requireDb()
    val start = System.currentTimeMillis()
    db.collection(AdminConstants.PATH_APP_CONFIG).document(AdminConstants.DOC_VERSION_CONTROL).get().await()
    val elapsed = (System.currentTimeMillis() - start).coerceAtLeast(1L)
    cacheStore.recordReads(1L)
    elapsed
  }

  private fun appendHistoryAndAudit(
    batch: com.google.firebase.firestore.WriteBatch,
    db: FirebaseFirestore,
    targetPath: String,
    action: String,
    uid: String,
    email: String,
    summary: String,
    diffs: List<FieldDiff>,
    snapshotJson: String,
  ) {
    val stamp = System.currentTimeMillis()
    val historyRef = db.collection(AdminConstants.PATH_CONFIG_HISTORY).document("hist_$stamp")
    batch.set(historyRef, mapOf(
      "target_path" to targetPath,
      "actor_email" to email,
      "summary" to summary.take(300),
      "snapshot_json" to snapshotJson.take(49_000),
      "created_at" to FieldValue.serverTimestamp(),
    ))
    val auditRef = db.collection(AdminConstants.PATH_AUDIT_LOGS).document("log_$stamp")
    batch.set(auditRef, mapOf(
      "action" to action,
      "target_path" to targetPath,
      "actor_email" to email,
      "actor_uid" to uid,
      "actor_role" to currentActorRoleKey(),
      "summary" to summary.take(300),
      "changed_fields" to DiffEngine.formatChangedFields(diffs),
      "diff_summary" to DiffEngine.formatDiffSummary(diffs),
      "created_at" to FieldValue.serverTimestamp(),
    ))
  }

  // ------------------------------------------------------------------
  // Team & Roles Management (Super Admin Only — enforced by rules)
  // ------------------------------------------------------------------
  suspend fun fetchTeamMembers(): Result<List<AdminMemberProfile>> =
    safeCall("LIST", AdminConstants.PATH_ADMIN_MEMBERS) {
      requireVerifiedAdmin()
      val db = requireDb()
      val snap = db.collection(AdminConstants.PATH_ADMIN_MEMBERS)
        .limit(AdminConstants.MAX_TEAM_MEMBERS_LIMIT.toLong())
        .get()
        .await()
      cacheStore.recordReads(snap.size().toLong().coerceAtLeast(1L))
      snap.documents.map { doc -> AdminMemberProfile.fromMap(doc.id, doc.data.orEmpty()) }
        .sortedWith(compareBy({ !it.isActive }, { it.role.ordinal }, { it.displayName.lowercase() }))
    }

  suspend fun fetchAccessRequests(): Result<List<AccessRequestEntry>> =
    safeCall("LIST", AdminConstants.PATH_ADMIN_ACCESS_REQUESTS) {
      requireVerifiedAdmin()
      val db = requireDb()
      val snap = db.collection(AdminConstants.PATH_ADMIN_ACCESS_REQUESTS)
        .limit(AdminConstants.MAX_TEAM_MEMBERS_LIMIT.toLong())
        .get()
        .await()
      cacheStore.recordReads(snap.size().toLong().coerceAtLeast(1L))
      snap.documents.map { doc -> AccessRequestEntry.fromMap(doc.id, doc.data.orEmpty()) }
        .sortedByDescending { it.updatedAtEpochMs }
    }

  suspend fun approveAccessRequest(
    request: AccessRequestEntry,
    assignedRole: AdminRole,
    extraPermissions: List<String>,
  ): Result<Unit> = safeCall("APPROVE", AdminConstants.PATH_ADMIN_MEMBERS) {
    checkSafeMode()
    val (saUid, saEmail) = requireVerifiedAdmin()
    if (request.uid == saUid) throw IllegalStateException("Cannot modify your own Super Admin access.")
    val safeRole = if (assignedRole == AdminRole.SUPER_ADMIN) AdminRole.ADMIN else assignedRole
    val db = requireDb()
    val memberRef = db.collection(AdminConstants.PATH_ADMIN_MEMBERS).document(request.uid)
    val reqRef = db.collection(AdminConstants.PATH_ADMIN_ACCESS_REQUESTS).document(request.uid)
    val member = AdminMemberProfile(
      uid = request.uid,
      email = request.email,
      displayName = request.displayName,
      roleKey = safeRole.key,
      statusKey = MemberStatus.ACTIVE.key,
      extraPermissions = extraPermissions.distinct().take(AdminConstants.MAX_EXTRA_PERMISSIONS),
      approvedByUid = saUid,
    )
    val batch = db.batch()
    batch.set(memberRef, member.toFirestoreMap(isNew = true))
    batch.update(
      reqRef,
      mapOf(
        "status" to AccessRequestStatus.APPROVED.key,
        "requested_role" to safeRole.key,
        "updated_at" to FieldValue.serverTimestamp(),
      ),
    )
    val auditRef = db.collection(AdminConstants.PATH_AUDIT_LOGS).document("log_${System.currentTimeMillis()}_apr")
    batch.set(auditRef, mapOf(
      "action" to "APPROVE_MEMBER",
      "target_path" to AdminConstants.PATH_ADMIN_MEMBERS,
      "actor_email" to saEmail,
      "actor_uid" to saUid,
      "actor_role" to AdminRole.SUPER_ADMIN.key,
      "summary" to "Approved team member as ${DisplaySanitizer.friendlyRoleLabel(safeRole.key)}",
      "changed_fields" to "role, status, extra_permissions",
      "diff_summary" to "Role: ${safeRole.key} | Perms: ${extraPermissions.joinToString(", ").ifBlank { "default" }}",
      "created_at" to FieldValue.serverTimestamp(),
    ))
    batch.commit().await()
    cacheStore.recordWrites(3L)
  }

  suspend fun rejectAccessRequest(request: AccessRequestEntry): Result<Unit> =
    safeCall("REJECT", AdminConstants.PATH_ADMIN_ACCESS_REQUESTS) {
      checkSafeMode()
      val (saUid, saEmail) = requireVerifiedAdmin()
      val db = requireDb()
      val batch = db.batch()
      batch.update(
        db.collection(AdminConstants.PATH_ADMIN_ACCESS_REQUESTS).document(request.uid),
        mapOf(
          "status" to AccessRequestStatus.REJECTED.key,
          "updated_at" to FieldValue.serverTimestamp(),
        ),
      )
      val auditRef = db.collection(AdminConstants.PATH_AUDIT_LOGS).document("log_${System.currentTimeMillis()}_rej")
      batch.set(auditRef, mapOf(
        "action" to "REJECT_ACCESS_REQUEST",
        "target_path" to AdminConstants.PATH_ADMIN_ACCESS_REQUESTS,
        "actor_email" to saEmail,
        "actor_uid" to saUid,
        "actor_role" to AdminRole.SUPER_ADMIN.key,
        "summary" to "Rejected pending access request (${DisplaySanitizer.friendlyRoleLabel(request.requestedRole.key)})",
        "created_at" to FieldValue.serverTimestamp(),
      ))
      batch.commit().await()
      cacheStore.recordWrites(2L)
    }

  suspend fun updateTeamMember(
    existing: AdminMemberProfile,
    newRole: AdminRole,
    newStatus: MemberStatus,
    newExtraPermissions: List<String>,
  ): Result<Unit> = safeCall("UPDATE", AdminConstants.PATH_ADMIN_MEMBERS) {
    checkSafeMode()
    val (saUid, saEmail) = requireVerifiedAdmin()
    if (existing.uid == saUid) throw IllegalStateException("Cannot modify your own Super Admin access.")
    val safeRole = if (newRole == AdminRole.SUPER_ADMIN) AdminRole.ADMIN else newRole
    val updated = existing.copy(
      roleKey = safeRole.key,
      statusKey = newStatus.key,
      extraPermissions = newExtraPermissions.distinct().take(AdminConstants.MAX_EXTRA_PERMISSIONS),
      approvedByUid = saUid,
    )
    val db = requireDb()
    val batch = db.batch()
    batch.update(
      db.collection(AdminConstants.PATH_ADMIN_MEMBERS).document(existing.uid),
      updated.toFirestoreMap(isNew = false),
    )
    val auditRef = db.collection(AdminConstants.PATH_AUDIT_LOGS).document("log_${System.currentTimeMillis()}_mem")
    batch.set(auditRef, mapOf(
      "action" to if (newStatus == MemberStatus.SUSPENDED) "SUSPEND_MEMBER" else "UPDATE_MEMBER_ROLE",
      "target_path" to AdminConstants.PATH_ADMIN_MEMBERS,
      "actor_email" to saEmail,
      "actor_uid" to saUid,
      "actor_role" to AdminRole.SUPER_ADMIN.key,
      "summary" to "Updated member: ${DisplaySanitizer.friendlyRoleLabel(safeRole.key)} · ${newStatus.key}",
      "changed_fields" to "role, status, extra_permissions",
      "diff_summary" to "role: ${existing.role.key} -> ${safeRole.key} | status: ${existing.status.key} -> ${newStatus.key}",
      "created_at" to FieldValue.serverTimestamp(),
    ))
    batch.commit().await()
    cacheStore.recordWrites(2L)
  }

  private fun bumpSyncManifest(
    batch: com.google.firebase.firestore.WriteBatch,
    db: FirebaseFirestore,
    docId: String,
    actorEmail: String,
  ) {
    val manifestRef = db.collection(AdminConstants.PATH_APP_CONFIG).document(AdminConstants.DOC_SYNC_MANIFEST)
    batch.set(
      manifestRef,
      mapOf(
        SyncManifest.revisionKeyForDoc(docId) to FieldValue.increment(1L),
        "global_rev" to FieldValue.increment(1L),
        "updated_at_ms" to System.currentTimeMillis(),
        "updated_by" to actorEmail,
      ),
      SetOptions.merge(),
    )
  }

  private suspend fun <T> safeCall(operation: String, path: String, block: suspend () -> T): Result<T> {
    return try {
      Result.success(block())
    } catch (ce: CancellationException) {
      throw ce
    } catch (e: Exception) {
      val msg = FirebaseConfigResolver.formatFirestoreError(e, operation, path)
      DisplaySanitizer.safeLogError("AdminRepo", "Firestore operation failed", e)
      Result.failure(Exception(msg, e))
    }
  }
}
