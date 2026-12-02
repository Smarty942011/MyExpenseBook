package com.example.data.firebase

import android.content.Context
import com.example.R
import com.example.data.model.BookScope
import com.example.data.model.KhataDirection
import com.example.data.model.KhataEntry
import com.example.data.model.KhataStatus
import com.example.data.model.SecurityAuditEvent
import com.example.data.model.SecuritySeverity
import com.example.data.model.SplitExpense
import com.example.data.model.SplitGroup
import com.example.domain.FinancialEngine
import com.google.firebase.Firebase
import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.auth.auth
import com.google.firebase.firestore.DocumentSnapshot
import com.google.firebase.firestore.FieldValue
import com.google.firebase.firestore.FirebaseFirestore
import com.google.firebase.firestore.FirebaseFirestoreException
import com.google.firebase.firestore.snapshots
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.emitAll
import kotlinx.coroutines.flow.flow
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.tasks.await
import java.util.UUID

/**
 * Modular Firestore repository for Pro Hub & Zero-Trust Security collections:
 *  - /users/{uid}/khata/{entryId}
 *  - /users/{uid}/splitGroups/{groupId}
 *  - /users/{uid}/splitExpenses/{expenseId}
 *  - /users/{uid}/securityEvents/{eventId} (append-only)
 *  - /users/{uid}/rewards/wallet (streak check-in, AI tool daily counters, feature credit unlocks)
 */
class ProHubRepository(
    private val db: FirebaseFirestore,
    private val auth: FirebaseAuth = Firebase.auth
) {
    constructor(context: Context) : this(
        FirebaseFirestore.getInstance(
            context.applicationContext.getString(R.string.firestore_database_id)
        )
    )

    private fun requireUserId(expectedUid: String): String {
        val uid = auth.currentUser?.uid
        check(!uid.isNullOrBlank()) { "User must be signed in with Google before accessing Firestore." }
        check(uid == expectedUid) { "Signed-in user mismatch; refusing cross-user operation." }
        return uid
    }

    private fun userDoc(uid: String) = db.collection("users").document(uid)
    private fun khataCol(uid: String) = userDoc(uid).collection("khata")
    private fun splitGroupsCol(uid: String) = userDoc(uid).collection("splitGroups")
    private fun splitExpensesCol(uid: String) = userDoc(uid).collection("splitExpenses")
    private fun securityEventsCol(uid: String) = userDoc(uid).collection("securityEvents")
    private fun walletDoc(uid: String) = userDoc(uid).collection("rewards").document("wallet")

    private fun newDocId(prefix: String): String =
        "${prefix}_${System.currentTimeMillis()}_${UUID.randomUUID().toString().replace("-", "").take(8)}"

    private fun <T> Flow<T>.logErrors(uid: String, op: OperationType, path: String): Flow<T> =
        catch { error ->
            val firestoreError = generateSequence(error) { it.cause }
                .filterIsInstance<FirebaseFirestoreException>()
                .firstOrNull()
            if (firestoreError == null && error is CancellationException) throw error
            val toLog = firestoreError ?: (error as? Exception)
            if (toLog != null && auth.currentUser?.uid == uid) {
                handleFirestoreError(toLog, op, path)
            }
            throw error
        }

    // --- 1. Business & Personal Udhaar Khata ---

    fun observeKhata(userId: String): Flow<List<KhataEntry>> = flow {
        val uid = requireUserId(userId)
        val path = "users/$uid/khata"
        emitAll(
            khataCol(uid).snapshots()
                .map { snap ->
                    snap.toObjects(KhataEntry::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
                        .sortedByDescending { it.updatedAt?.seconds ?: it.createdAt?.seconds ?: 0L }
                }
                .logErrors(uid, OperationType.LIST, path)
        )
    }

    suspend fun addKhataEntry(
        userId: String,
        partyName: String,
        phoneLabel: String,
        direction: KhataDirection,
        bookScope: BookScope,
        amountMinor: Long,
        dueDate: String,
        notes: String
    ): Result<Unit> {
        val path = "users/$userId/khata"
        return try {
            val uid = requireUserId(userId)
            val cleanParty = partyName.trim()
            val cleanPhone = phoneLabel.trim().take(24)
            val cleanDue = dueDate.trim()
            val cleanNotes = notes.trim().take(300)
            require(cleanParty.length in 1..80) { "Party name must be 1–80 characters." }
            require(amountMinor in 1L..100_000_000_000L) { "Amount must be positive." }
            require(cleanDue.isEmpty() || FinancialEngine.isValidIsoDate(cleanDue)) { "Due date must be YYYY-MM-DD." }

            khataCol(uid).document(newDocId("kh")).set(
                mapOf(
                    "userId" to uid,
                    "partyName" to cleanParty,
                    "phoneLabel" to cleanPhone,
                    "direction" to direction.name,
                    "bookScope" to bookScope.name,
                    "amountMinor" to amountMinor,
                    "settledMinor" to 0L,
                    "status" to KhataStatus.OPEN.name,
                    "dueDate" to cleanDue,
                    "notes" to cleanNotes,
                    "createdAt" to FieldValue.serverTimestamp(),
                    "updatedAt" to FieldValue.serverTimestamp()
                )
            ).await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.CREATE, path)
            Result.failure(e)
        }
    }

    suspend fun recordKhataSettlement(
        userId: String,
        entryId: String,
        settlementMinor: Long
    ): Result<KhataStatus> {
        val path = "users/$userId/khata/$entryId"
        return try {
            val uid = requireUserId(userId)
            require(entryId.isNotBlank()) { "Entry ID is required." }
            require(settlementMinor > 0L) { "Settlement amount must be positive." }
            val ref = khataCol(uid).document(entryId)
            val finalStatus = db.runTransaction { tx ->
                val snap = tx.get(ref)
                require(snap.exists()) { "Khata entry not found." }
                val amount = snap.getLong("amountMinor") ?: 0L
                val alreadySettled = snap.getLong("settledMinor") ?: 0L
                val remaining = (amount - alreadySettled).coerceAtLeast(0L)
                require(settlementMinor <= remaining) {
                    "Settlement exceeds remaining balance."
                }
                val nextSettled = alreadySettled + settlementMinor
                val nextStatus = when {
                    nextSettled >= amount -> KhataStatus.SETTLED
                    nextSettled > 0L -> KhataStatus.PARTIAL
                    else -> KhataStatus.OPEN
                }
                tx.update(
                    ref,
                    mapOf(
                        "settledMinor" to nextSettled,
                        "status" to nextStatus.name,
                        "updatedAt" to FieldValue.serverTimestamp()
                    )
                )
                nextStatus
            }.await()
            Result.success(finalStatus)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, path)
            Result.failure(e)
        }
    }

    suspend fun deleteKhataEntry(userId: String, entryId: String): Result<Unit> {
        val path = "users/$userId/khata/$entryId"
        return try {
            val uid = requireUserId(userId)
            khataCol(uid).document(entryId).delete().await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.DELETE, path)
            Result.failure(e)
        }
    }

    // --- 2. AI Expense Splitter & Group Khata ---

    fun observeSplitGroups(userId: String): Flow<List<SplitGroup>> = flow {
        val uid = requireUserId(userId)
        val path = "users/$uid/splitGroups"
        emitAll(
            splitGroupsCol(uid).snapshots()
                .map { snap ->
                    snap.toObjects(SplitGroup::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
                        .sortedByDescending { it.updatedAt?.seconds ?: it.createdAt?.seconds ?: 0L }
                }
                .logErrors(uid, OperationType.LIST, path)
        )
    }

    fun observeSplitExpenses(userId: String): Flow<List<SplitExpense>> = flow {
        val uid = requireUserId(userId)
        val path = "users/$uid/splitExpenses"
        emitAll(
            splitExpensesCol(uid).snapshots()
                .map { snap ->
                    snap.toObjects(SplitExpense::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
                        .sortedByDescending { it.occurredOn }
                }
                .logErrors(uid, OperationType.LIST, path)
        )
    }

    suspend fun createSplitGroup(
        userId: String,
        name: String,
        category: String,
        members: List<String>
    ): Result<String> {
        val path = "users/$userId/splitGroups"
        return try {
            val uid = requireUserId(userId)
            val cleanName = name.trim()
            val cleanCat = category.trim().ifBlank { "Trip" }.take(40)
            val cleanMembers = members.map { it.trim().take(32) }.filter { it.isNotBlank() }.distinct().take(12)
            require(cleanName.length in 1..60) { "Group name must be 1–60 characters." }
            require(cleanMembers.size in 2..12) { "Add between 2 and 12 group members." }

            val docId = newDocId("grp")
            splitGroupsCol(uid).document(docId).set(
                mapOf(
                    "userId" to uid,
                    "name" to cleanName,
                    "category" to cleanCat,
                    "members" to cleanMembers,
                    "settled" to false,
                    "createdAt" to FieldValue.serverTimestamp(),
                    "updatedAt" to FieldValue.serverTimestamp()
                )
            ).await()
            Result.success(docId)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.CREATE, path)
            Result.failure(e)
        }
    }

    suspend fun addSplitExpense(
        userId: String,
        groupId: String,
        title: String,
        amountMinor: Long,
        paidBy: String,
        participants: List<String>,
        occurredOn: String,
        notes: String
    ): Result<Unit> {
        val path = "users/$userId/splitExpenses"
        return try {
            val uid = requireUserId(userId)
            val cleanTitle = title.trim()
            val cleanPayer = paidBy.trim()
            val cleanParticipants = participants.map { it.trim() }.filter { it.isNotBlank() }.distinct().take(12)
            require(groupId.isNotBlank()) { "Select a group first." }
            require(cleanTitle.length in 1..100) { "Expense title must be 1–100 characters." }
            require(amountMinor in 1L..100_000_000_000L) { "Amount must be positive." }
            require(cleanPayer.length in 1..40) { "Select who paid." }
            require(cleanParticipants.isNotEmpty()) { "Select at least one participant." }
            require(FinancialEngine.isValidIsoDate(occurredOn)) { "Date must be YYYY-MM-DD." }

            splitExpensesCol(uid).document(newDocId("sxp")).set(
                mapOf(
                    "userId" to uid,
                    "groupId" to groupId,
                    "title" to cleanTitle,
                    "amountMinor" to amountMinor,
                    "paidBy" to cleanPayer,
                    "participants" to cleanParticipants,
                    "occurredOn" to occurredOn,
                    "notes" to notes.trim().take(300),
                    "createdAt" to FieldValue.serverTimestamp(),
                    "updatedAt" to FieldValue.serverTimestamp()
                )
            ).await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.CREATE, path)
            Result.failure(e)
        }
    }

    suspend fun setSplitGroupSettled(userId: String, groupId: String, settled: Boolean): Result<Unit> {
        val path = "users/$userId/splitGroups/$groupId"
        return try {
            val uid = requireUserId(userId)
            splitGroupsCol(uid).document(groupId).update(
                mapOf(
                    "settled" to settled,
                    "updatedAt" to FieldValue.serverTimestamp()
                )
            ).await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, path)
            Result.failure(e)
        }
    }

    suspend fun deleteSplitExpense(userId: String, expenseId: String): Result<Unit> {
        val path = "users/$userId/splitExpenses/$expenseId"
        return try {
            val uid = requireUserId(userId)
            splitExpensesCol(uid).document(expenseId).delete().await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.DELETE, path)
            Result.failure(e)
        }
    }

    suspend fun deleteSplitGroup(userId: String, groupId: String): Result<Unit> {
        val path = "users/$userId/splitGroups/$groupId"
        return try {
            val uid = requireUserId(userId)
            val expSnap = splitExpensesCol(uid).whereEqualTo("groupId", groupId).get().await()
            val batch = db.batch()
            expSnap.documents.forEach { batch.delete(it.reference) }
            batch.delete(splitGroupsCol(uid).document(groupId))
            batch.commit().await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.DELETE, path)
            Result.failure(e)
        }
    }

    // --- 3. Append-Only Zero-Trust Security Audit Log ---

    fun observeSecurityEvents(userId: String): Flow<List<SecurityAuditEvent>> = flow {
        val uid = requireUserId(userId)
        val path = "users/$uid/securityEvents"
        emitAll(
            securityEventsCol(uid).snapshots()
                .map { snap ->
                    snap.toObjects(SecurityAuditEvent::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
                        .sortedByDescending { it.createdAt?.seconds ?: 0L }
                        .take(30)
                }
                .logErrors(uid, OperationType.LIST, path)
        )
    }

    suspend fun logSecurityEvent(
        userId: String,
        eventType: String,
        severity: SecuritySeverity,
        summary: String,
        deviceModel: String
    ): Result<Unit> {
        val path = "users/$userId/securityEvents"
        return try {
            val uid = requireUserId(userId)
            securityEventsCol(uid).document(newDocId("sec")).set(
                mapOf(
                    "userId" to uid,
                    "eventType" to eventType.take(40),
                    "severity" to severity.name,
                    "summary" to summary.trim().ifBlank { "Security event recorded" }.take(140),
                    "deviceModel" to deviceModel.trim().ifBlank { "Android Device" }.take(60),
                    "createdAt" to FieldValue.serverTimestamp()
                )
            ).await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.CREATE, path)
            Result.failure(e)
        }
    }

    // --- 4. Daily Check-In Streak, AI Power Tool Quota & Credit Unlocks ---

    /**
     * Claims today's daily check-in streak (1x per calendar day).
     * Awards +1 bonus credit automatically on every 7-day milestone (day 7, 14, 21...).
     */
    suspend fun claimDailyCheckIn(userId: String, todayIso: String, yesterdayIso: String): Result<Pair<Long, Boolean>> {
        val path = "users/$userId/rewards/wallet"
        return try {
            val uid = requireUserId(userId)
            require(FinancialEngine.isValidIsoDate(todayIso)) { "Invalid date." }
            val ref = walletDoc(uid)
            val result = db.runTransaction { tx ->
                val snap = tx.get(ref)
                if (!snap.exists()) {
                    tx.set(
                        ref,
                        mapOf(
                            "userId" to uid,
                            "creditsBalance" to 0L,
                            "adsWatchedToday" to 0L,
                            "lastWatchDate" to "",
                            "totalAdsWatched" to 0L,
                            "proPassUntilMillis" to 0L,
                            "streakDays" to 1L,
                            "lastCheckInDate" to todayIso,
                            "aiToolsUsedToday" to 0L,
                            "lastAiToolDate" to "",
                            "createdAt" to FieldValue.serverTimestamp(),
                            "updatedAt" to FieldValue.serverTimestamp()
                        )
                    )
                    1L to false
                } else {
                    val lastCheckIn = snap.getString("lastCheckInDate") ?: ""
                    require(lastCheckIn < todayIso) { "Already checked in today! Come back tomorrow." }
                    val curStreak = snap.getLong("streakDays") ?: 0L
                    val curCredits = snap.getLong("creditsBalance") ?: 0L
                    val nextStreak = if (lastCheckIn == yesterdayIso) curStreak + 1L else 1L
                    val milestoneEarned = nextStreak % 7L == 0L && curCredits < 500L
                    val nextCredits = if (milestoneEarned) curCredits + 1L else curCredits
                    tx.update(
                        ref,
                        mapOf(
                            "streakDays" to nextStreak,
                            "lastCheckInDate" to todayIso,
                            "creditsBalance" to nextCredits,
                            "updatedAt" to FieldValue.serverTimestamp()
                        )
                    )
                    nextStreak to milestoneEarned
                }
            }.await()
            Result.success(result)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.WRITE, path)
            Result.failure(e)
        }
    }

    /**
     * Enforces AI Power Studio daily allowance:
     * - Active Pro Pass: unlimited free runs
     * - Free Tier: 3 free runs/day
     * - Beyond 3/day: automatically uses 1 Reward Credit if available, otherwise fails cleanly with actionable prompt.
     */
    suspend fun consumeAiToolSlot(
        userId: String,
        todayIso: String,
        freeRunsPerDay: Int = 3
    ): Result<Boolean> { // true if paid via credit, false if free/Pro
        val path = "users/$userId/rewards/wallet"
        return try {
            val uid = requireUserId(userId)
            val ref = walletDoc(uid)
            val now = System.currentTimeMillis()
            val usedCredit = db.runTransaction { tx ->
                val snap = tx.get(ref)
                if (!snap.exists()) {
                    tx.set(
                        ref,
                        mapOf(
                            "userId" to uid,
                            "creditsBalance" to 0L,
                            "adsWatchedToday" to 0L,
                            "lastWatchDate" to "",
                            "totalAdsWatched" to 0L,
                            "proPassUntilMillis" to 0L,
                            "streakDays" to 0L,
                            "lastCheckInDate" to "",
                            "aiToolsUsedToday" to 1L,
                            "lastAiToolDate" to todayIso,
                            "createdAt" to FieldValue.serverTimestamp(),
                            "updatedAt" to FieldValue.serverTimestamp()
                        )
                    )
                    false
                } else {
                    val proUntil = snap.getLong("proPassUntilMillis") ?: 0L
                    val isPro = proUntil > now
                    val curDate = snap.getString("lastAiToolDate") ?: ""
                    val curCount = if (curDate == todayIso) (snap.getLong("aiToolsUsedToday") ?: 0L) else 0L
                    val nextCount = curCount + 1L
                    require(nextCount <= 50L) { "Daily AI tool safety cap (50) reached for today." }

                    if (isPro || curCount < freeRunsPerDay.toLong()) {
                        tx.update(
                            ref,
                            mapOf(
                                "aiToolsUsedToday" to nextCount,
                                "lastAiToolDate" to todayIso,
                                "updatedAt" to FieldValue.serverTimestamp()
                            )
                        )
                        false
                    } else {
                        val curCredits = snap.getLong("creditsBalance") ?: 0L
                        require(curCredits >= 1L) {
                            "3/3 free AI Studio runs used today. Watch 1 Rewarded Ad or activate Pro Pass to unlock more!"
                        }
                        tx.update(
                            ref,
                            mapOf(
                                "creditsBalance" to (curCredits - 1L),
                                "aiToolsUsedToday" to nextCount,
                                "lastAiToolDate" to todayIso,
                                "updatedAt" to FieldValue.serverTimestamp()
                            )
                        )
                        true
                    }
                }
            }.await()
            Result.success(usedCredit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.WRITE, path)
            Result.failure(e)
        }
    }

    /**
     * Unlocks a premium feature (CA PDF Export or Extra Split Group) either free via active Pro Pass
     * or by spending `costCredits` from the Rewards Wallet.
     */
    suspend fun spendCreditsOrVerifyPro(
        userId: String,
        costCredits: Long,
        featureName: String
    ): Result<Boolean> { // true if unlocked via Pro Pass (0 credits spent)
        val path = "users/$userId/rewards/wallet"
        return try {
            val uid = requireUserId(userId)
            require(costCredits > 0L) { "Cost must be positive." }
            val ref = walletDoc(uid)
            val now = System.currentTimeMillis()
            val unlockedByPro = db.runTransaction { tx ->
                val snap = tx.get(ref)
                val proUntil = if (snap.exists()) (snap.getLong("proPassUntilMillis") ?: 0L) else 0L
                if (proUntil > now) {
                    return@runTransaction true
                }
                val credits = if (snap.exists()) (snap.getLong("creditsBalance") ?: 0L) else 0L
                require(credits >= costCredits) {
                    "$featureName requires Pro Pass or $costCredits Reward Credits (you have $credits). Earn credits in Rewards Hub!"
                }
                tx.update(
                    ref,
                    mapOf(
                        "creditsBalance" to (credits - costCredits),
                        "updatedAt" to FieldValue.serverTimestamp()
                    )
                )
                false
            }.await()
            Result.success(unlockedByPro)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.WRITE, path)
            Result.failure(e)
        }
    }
}
