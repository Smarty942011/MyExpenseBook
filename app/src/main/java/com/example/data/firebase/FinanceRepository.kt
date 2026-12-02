package com.example.data.firebase

import android.content.Context
import com.example.R
import com.example.data.model.AccountType
import com.example.data.model.AiUsageDaily
import com.example.data.model.CurrencyCode
import com.example.data.model.DarkModePreference
import com.example.data.model.FinancialAccount
import com.example.data.model.FinancialTransaction
import com.example.data.model.MonthlyBudget
import com.example.data.model.QuickTemplate
import com.example.data.model.RecurringRule
import com.example.data.model.RewardPerk
import com.example.data.model.RewardWallet
import com.example.data.model.SavingsGoal
import com.example.data.model.TxType
import com.example.data.model.UserProfile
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
import kotlinx.coroutines.NonCancellable
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.emitAll
import kotlinx.coroutines.flow.flow
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.tasks.await
import kotlinx.coroutines.withContext
import java.util.Locale
import java.util.UUID

class DailyAiLimitExceededException(
    val dailyLimit: Int = 15
) : IllegalStateException("Daily AI chat limit reached ($dailyLimit/$dailyLimit). Resets at midnight.")

class FinanceRepository(
    private val db: FirebaseFirestore,
    private val auth: FirebaseAuth = Firebase.auth
) {
    constructor(context: Context) : this(
        FirebaseFirestore.getInstance(
            context.applicationContext.getString(R.string.firestore_database_id)
        )
    )

    private fun requireUserId(expectedUid: String? = null): String {
        val uid = auth.currentUser?.uid
        check(!uid.isNullOrBlank()) { "User must be signed in with Google before accessing Firestore." }
        if (expectedUid != null) {
            check(uid == expectedUid) { "Signed-in user mismatch; refusing cross-user operation." }
        }
        return uid
    }

    private fun userDoc(uid: String) = db.collection("users").document(uid)
    private fun accountsCol(uid: String) = userDoc(uid).collection("accounts")
    private fun transactionsCol(uid: String) = userDoc(uid).collection("transactions")
    private fun budgetsCol(uid: String) = userDoc(uid).collection("budgets")
    private fun recurringCol(uid: String) = userDoc(uid).collection("recurring")
    private fun aiUsageCol(uid: String) = userDoc(uid).collection("aiUsage")
    private fun goalsCol(uid: String) = userDoc(uid).collection("goals")
    private fun templatesCol(uid: String) = userDoc(uid).collection("templates")
    private fun rewardsCol(uid: String) = userDoc(uid).collection("rewards")

    private fun sanitizeDocId(raw: String, prefix: String): String {
        val cleaned = raw.replace(Regex("[^a-zA-Z0-9_\\-]"), "_").take(100)
        return if (cleaned.isNotBlank()) cleaned else "${prefix}_${UUID.randomUUID().toString().replace("-", "").take(16)}"
    }

    private fun <T> Flow<T>.logFirestoreErrors(uid: String, op: OperationType, path: String): Flow<T> =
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

    fun observeProfile(userId: String): Flow<UserProfile?> = flow {
        val uid = requireUserId(userId)
        val path = "users/$uid"
        emitAll(
            userDoc(uid).snapshots()
                .map { snap ->
                    if (snap.exists()) {
                        snap.toObject(UserProfile::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
                    } else null
                }
                .logFirestoreErrors(uid, OperationType.GET, path)
        )
    }

    fun observeAccounts(userId: String): Flow<List<FinancialAccount>> = flow {
        val uid = requireUserId(userId)
        val path = "users/$uid/accounts"
        emitAll(
            accountsCol(uid).snapshots()
                .map { snap ->
                    snap.toObjects(FinancialAccount::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
                        .sortedBy { it.createdAt?.seconds ?: Long.MAX_VALUE }
                }
                .logFirestoreErrors(uid, OperationType.LIST, path)
        )
    }

    fun observeTransactions(userId: String): Flow<List<FinancialTransaction>> = flow {
        val uid = requireUserId(userId)
        val path = "users/$uid/transactions"
        emitAll(
            transactionsCol(uid).snapshots()
                .map { snap ->
                    snap.toObjects(FinancialTransaction::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
                }
                .logFirestoreErrors(uid, OperationType.LIST, path)
        )
    }

    fun observeBudgets(userId: String): Flow<List<MonthlyBudget>> = flow {
        val uid = requireUserId(userId)
        val path = "users/$uid/budgets"
        emitAll(
            budgetsCol(uid).snapshots()
                .map { snap ->
                    snap.toObjects(MonthlyBudget::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
                }
                .logFirestoreErrors(uid, OperationType.LIST, path)
        )
    }

    fun observeRecurring(userId: String): Flow<List<RecurringRule>> = flow {
        val uid = requireUserId(userId)
        val path = "users/$uid/recurring"
        emitAll(
            recurringCol(uid).snapshots()
                .map { snap ->
                    snap.toObjects(RecurringRule::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
                        .sortedBy { it.dayOfMonth }
                }
                .logFirestoreErrors(uid, OperationType.LIST, path)
        )
    }

    fun observeAiUsageToday(userId: String, dateKey: String): Flow<AiUsageDaily?> = flow {
        val uid = requireUserId(userId)
        val path = "users/$uid/aiUsage/$dateKey"
        emitAll(
            aiUsageCol(uid).document(dateKey).snapshots()
                .map { snap ->
                    if (snap.exists()) {
                        snap.toObject(AiUsageDaily::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
                    } else null
                }
                .logFirestoreErrors(uid, OperationType.GET, path)
        )
    }

    /**
     * Atomically reserves 1 AI chat message slot for today in Firestore (enforced by rules <= 15 + bonusLimit).
     */
    suspend fun consumeAiMessageQuota(
        userId: String,
        dateKey: String,
        dailyLimit: Int = 15
    ): Result<Int> {
        val path = "users/$userId/aiUsage/$dateKey"
        return try {
            val uid = requireUserId(userId)
            require(FinancialEngine.isValidIsoDate(dateKey)) { "Invalid quota date key." }
            val docRef = aiUsageCol(uid).document(dateKey)
            val newCount = db.runTransaction { tx ->
                val snap = tx.get(docRef)
                if (!snap.exists()) {
                    tx.set(
                        docRef,
                        mapOf(
                            "userId" to uid,
                            "dateKey" to dateKey,
                            "messageCount" to 1L,
                            "bonusLimit" to 0L,
                            "createdAt" to FieldValue.serverTimestamp(),
                            "updatedAt" to FieldValue.serverTimestamp()
                        )
                    )
                    1
                } else {
                    val current = (snap.getLong("messageCount") ?: 0L).toInt()
                    val bonus = (snap.getLong("bonusLimit") ?: 0L).toInt().coerceIn(0, 45)
                    val effectiveLimit = dailyLimit + bonus
                    if (current >= effectiveLimit) {
                        throw DailyAiLimitExceededException(effectiveLimit)
                    }
                    val next = current + 1
                    tx.update(
                        docRef,
                        mapOf(
                            "messageCount" to next.toLong(),
                            "updatedAt" to FieldValue.serverTimestamp()
                        )
                    )
                    next
                }
            }.await()
            Result.success(newCount)
        } catch (e: CancellationException) {
            throw e
        } catch (e: DailyAiLimitExceededException) {
            Result.failure(e)
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.WRITE, path)
            Result.failure(e)
        }
    }

    fun observeRewardWallet(userId: String): Flow<RewardWallet?> = flow {
        val uid = requireUserId(userId)
        val path = "users/$uid/rewards/wallet"
        emitAll(
            rewardsCol(uid).document("wallet").snapshots()
                .map { snap ->
                    if (snap.exists()) {
                        snap.toObject(RewardWallet::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
                    } else null
                }
                .logFirestoreErrors(uid, OperationType.GET, path)
        )
    }

    /**
     * Atomically records 1 completed opt-in rewarded ad (+1 credit, capped at 20 ads/day).
     */
    suspend fun recordWatchedRewardAd(
        userId: String,
        dateKey: String,
        maxAdsPerDay: Int = 20
    ): Result<RewardWallet> {
        val path = "users/$userId/rewards/wallet"
        return try {
            val uid = requireUserId(userId)
            require(FinancialEngine.isValidIsoDate(dateKey)) { "Invalid date key." }
            val walletRef = rewardsCol(uid).document("wallet")
            val updated = db.runTransaction { tx ->
                val snap = tx.get(walletRef)
                if (!snap.exists()) {
                    tx.set(
                        walletRef,
                        mapOf(
                            "userId" to uid,
                            "creditsBalance" to 1L,
                            "adsWatchedToday" to 1L,
                            "lastWatchDate" to dateKey,
                            "totalAdsWatched" to 1L,
                            "proPassUntilMillis" to 0L,
                            "createdAt" to FieldValue.serverTimestamp(),
                            "updatedAt" to FieldValue.serverTimestamp()
                        )
                    )
                    RewardWallet(
                        id = "wallet",
                        userId = uid,
                        creditsBalance = 1L,
                        adsWatchedToday = 1L,
                        lastWatchDate = dateKey,
                        totalAdsWatched = 1L,
                        proPassUntilMillis = 0L
                    )
                } else {
                    val curCredits = snap.getLong("creditsBalance") ?: 0L
                    val curToday = snap.getLong("adsWatchedToday") ?: 0L
                    val curDate = snap.getString("lastWatchDate") ?: ""
                    val curTotal = snap.getLong("totalAdsWatched") ?: 0L
                    val curPro = snap.getLong("proPassUntilMillis") ?: 0L

                    val nextToday = if (curDate == dateKey) curToday + 1L else 1L
                    require(nextToday <= maxAdsPerDay.toLong()) {
                        "Daily rewarded ad limit reached ($maxAdsPerDay/$maxAdsPerDay). Try again tomorrow."
                    }
                    require(curCredits + 1L <= 500L) {
                        "Credit balance cap reached (500). Redeem credits before earning more."
                    }
                    val nextCredits = curCredits + 1L
                    val nextTotal = curTotal + 1L
                    tx.update(
                        walletRef,
                        mapOf(
                            "creditsBalance" to nextCredits,
                            "adsWatchedToday" to nextToday,
                            "lastWatchDate" to dateKey,
                            "totalAdsWatched" to nextTotal,
                            "updatedAt" to FieldValue.serverTimestamp()
                        )
                    )
                    RewardWallet(
                        id = "wallet",
                        userId = uid,
                        creditsBalance = nextCredits,
                        adsWatchedToday = nextToday,
                        lastWatchDate = dateKey,
                        totalAdsWatched = nextTotal,
                        proPassUntilMillis = curPro
                    )
                }
            }.await()
            Result.success(updated)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.WRITE, path)
            Result.failure(e)
        }
    }

    /**
     * Atomically redeems reward credits for bonus AI messages and/or Pro Pass duration.
     */
    suspend fun redeemRewardPerk(
        userId: String,
        dateKey: String,
        perk: RewardPerk
    ): Result<Unit> {
        val path = "users/$userId/rewards/wallet"
        return try {
            val uid = requireUserId(userId)
            require(FinancialEngine.isValidIsoDate(dateKey)) { "Invalid date key." }
            val walletRef = rewardsCol(uid).document("wallet")
            val usageRef = aiUsageCol(uid).document(dateKey)
            val nowMillis = System.currentTimeMillis()

            db.runTransaction { tx ->
                val walletSnap = tx.get(walletRef)
                require(walletSnap.exists()) { "Watch an ad first to earn credits." }
                val curCredits = walletSnap.getLong("creditsBalance") ?: 0L
                require(curCredits >= perk.costCredits) {
                    "You need ${perk.costCredits} credits for ${perk.title} (current balance: $curCredits)."
                }

                val usageSnap = tx.get(usageRef)
                val existingBonus = if (usageSnap.exists()) (usageSnap.getLong("bonusLimit") ?: 0L) else 0L
                val nextBonus = existingBonus + perk.bonusAiMessages
                require(nextBonus <= 45L) {
                    "Today's bonus AI message cap (+45) has been reached. Save your credits for tomorrow!"
                }

                val curProUntil = walletSnap.getLong("proPassUntilMillis") ?: 0L
                val nextProUntil = if (perk.proPassHours > 0L) {
                    val base = maxOf(curProUntil, nowMillis)
                    base + perk.proPassHours * 3_600_000L
                } else {
                    curProUntil
                }

                tx.update(
                    walletRef,
                    mapOf(
                        "creditsBalance" to (curCredits - perk.costCredits),
                        "proPassUntilMillis" to nextProUntil,
                        "updatedAt" to FieldValue.serverTimestamp()
                    )
                )

                if (perk.bonusAiMessages > 0L) {
                    if (!usageSnap.exists()) {
                        tx.set(
                            usageRef,
                            mapOf(
                                "userId" to uid,
                                "dateKey" to dateKey,
                                "messageCount" to 0L,
                                "bonusLimit" to perk.bonusAiMessages,
                                "createdAt" to FieldValue.serverTimestamp(),
                                "updatedAt" to FieldValue.serverTimestamp()
                            )
                        )
                    } else {
                        tx.update(
                            usageRef,
                            mapOf(
                                "bonusLimit" to nextBonus,
                                "updatedAt" to FieldValue.serverTimestamp()
                            )
                        )
                    }
                }
            }.await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.WRITE, path)
            Result.failure(e)
        }
    }

    fun observeGoals(userId: String): Flow<List<SavingsGoal>> = flow {
        val uid = requireUserId(userId)
        val path = "users/$uid/goals"
        emitAll(
            goalsCol(uid).snapshots()
                .map { snap ->
                    snap.toObjects(SavingsGoal::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
                        .sortedBy { it.createdAt?.seconds ?: Long.MAX_VALUE }
                }
                .logFirestoreErrors(uid, OperationType.LIST, path)
        )
    }

    suspend fun addGoal(
        userId: String,
        name: String,
        category: String,
        targetMinor: Long,
        initialSavedMinor: Long,
        targetDate: String
    ): Result<Unit> {
        val path = "users/$userId/goals"
        return try {
            val uid = requireUserId(userId)
            val cleanName = name.trim()
            val cleanCat = category.trim().ifBlank { "General" }
            val cleanDate = targetDate.trim()
            require(cleanName.length in 1..50) { "Goal name must be 1–50 characters." }
            require(cleanCat.length in 1..40) { "Category must be 1–40 characters." }
            require(targetMinor in 1L..100_000_000_000L) { "Target amount must be positive." }
            require(initialSavedMinor in 0L..100_000_000_000L) { "Initial saved amount cannot be negative." }
            require(cleanDate.isEmpty() || FinancialEngine.isValidIsoDate(cleanDate)) { "Target date must be YYYY-MM-DD." }

            val docId = sanitizeDocId("goal_${System.currentTimeMillis()}_${UUID.randomUUID().toString().take(6)}", "goal")
            goalsCol(uid).document(docId).set(
                mapOf(
                    "userId" to uid,
                    "name" to cleanName,
                    "category" to cleanCat,
                    "targetMinor" to targetMinor,
                    "savedMinor" to initialSavedMinor,
                    "targetDate" to cleanDate,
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

    suspend fun contributeToGoal(
        userId: String,
        goalId: String,
        deltaMinor: Long
    ): Result<Unit> {
        val path = "users/$userId/goals/$goalId"
        return try {
            val uid = requireUserId(userId)
            require(goalId.isNotBlank()) { "Goal ID cannot be blank." }
            require(deltaMinor != 0L) { "Contribution must be non-zero." }
            val docRef = goalsCol(uid).document(goalId)
            db.runTransaction { tx ->
                val snap = tx.get(docRef)
                require(snap.exists()) { "Savings goal not found." }
                val currentSaved = snap.getLong("savedMinor") ?: 0L
                val updated = (currentSaved + deltaMinor).coerceIn(0L, 100_000_000_000L)
                tx.update(
                    docRef,
                    mapOf(
                        "savedMinor" to updated,
                        "updatedAt" to FieldValue.serverTimestamp()
                    )
                )
            }.await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, path)
            Result.failure(e)
        }
    }

    suspend fun deleteGoal(userId: String, goalId: String): Result<Unit> {
        val path = "users/$userId/goals/$goalId"
        return try {
            val uid = requireUserId(userId)
            require(goalId.isNotBlank()) { "Goal ID cannot be blank." }
            goalsCol(uid).document(goalId).delete().await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.DELETE, path)
            Result.failure(e)
        }
    }

    fun observeTemplates(userId: String): Flow<List<QuickTemplate>> = flow {
        val uid = requireUserId(userId)
        val path = "users/$uid/templates"
        emitAll(
            templatesCol(uid).snapshots()
                .map { snap ->
                    snap.toObjects(QuickTemplate::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
                        .sortedBy { it.createdAt?.seconds ?: Long.MAX_VALUE }
                }
                .logFirestoreErrors(uid, OperationType.LIST, path)
        )
    }

    suspend fun addTemplate(
        userId: String,
        label: String,
        txType: TxType,
        amountMinor: Long,
        category: String,
        title: String,
        accountId: String
    ): Result<Unit> {
        val path = "users/$userId/templates"
        return try {
            val uid = requireUserId(userId)
            val cleanLabel = label.trim()
            val cleanTitle = title.trim().ifBlank { cleanLabel }
            val cleanCat = category.trim()
            require(txType == TxType.EXPENSE || txType == TxType.INCOME) { "Templates support Expense or Income." }
            require(cleanLabel.length in 1..40) { "Template label must be 1–40 characters." }
            require(cleanTitle.length in 1..100) { "Title must be 1–100 characters." }
            require(cleanCat.length in 1..40) { "Category must be 1–40 characters." }
            require(amountMinor in 1L..100_000_000_000L) { "Amount must be positive." }
            require(accountId.isNotBlank()) { "Please select an account." }

            val docId = sanitizeDocId("tpl_${System.currentTimeMillis()}_${UUID.randomUUID().toString().take(6)}", "tpl")
            templatesCol(uid).document(docId).set(
                mapOf(
                    "userId" to uid,
                    "label" to cleanLabel,
                    "txType" to txType.name,
                    "amountMinor" to amountMinor,
                    "category" to cleanCat,
                    "title" to cleanTitle,
                    "accountId" to accountId.trim(),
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

    suspend fun deleteTemplate(userId: String, templateId: String): Result<Unit> {
        val path = "users/$userId/templates/$templateId"
        return try {
            val uid = requireUserId(userId)
            require(templateId.isNotBlank()) { "Template ID cannot be blank." }
            templatesCol(uid).document(templateId).delete().await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.DELETE, path)
            Result.failure(e)
        }
    }

    /**
     * Initializes profile and 3 empty starter accounts (₹0.00 balance) on first login.
     * Never populates fake transactions automatically.
     */
    suspend fun ensureInitialSetup(userId: String, fallbackDisplayName: String): Result<Unit> {
        val path = "users/$userId"
        return try {
            val uid = requireUserId(userId)
            val profileSnap = userDoc(uid).get().await()
            val accountsSnap = accountsCol(uid).limit(1).get().await()
            if (profileSnap.exists() && !accountsSnap.isEmpty) {
                return Result.success(Unit)
            }

            val safeName = fallbackDisplayName.trim().ifBlank { "MyExpenseBook User" }.take(80)
            val batch = db.batch()
            if (!profileSnap.exists()) {
                batch.set(
                    userDoc(uid),
                    mapOf(
                        "userId" to uid,
                        "displayName" to safeName,
                        "currencyCode" to CurrencyCode.INR.name,
                        "darkModePreference" to DarkModePreference.SYSTEM.name,
                        "budgetAlertsEnabled" to true,
                        "createdAt" to FieldValue.serverTimestamp(),
                        "updatedAt" to FieldValue.serverTimestamp()
                    )
                )
            }
            if (accountsSnap.isEmpty) {
                val starters = listOf(
                    Triple("acc_primary_bank", "Primary Bank", AccountType.BANK),
                    Triple("acc_upi_wallet", "UPI Wallet", AccountType.UPI),
                    Triple("acc_cash_wallet", "Cash in Hand", AccountType.CASH)
                )
                for ((docId, name, type) in starters) {
                    batch.set(
                        accountsCol(uid).document(docId),
                        mapOf(
                            "userId" to uid,
                            "name" to name,
                            "accountType" to type.name,
                            "openingBalanceMinor" to 0L,
                            "archived" to false,
                            "createdAt" to FieldValue.serverTimestamp(),
                            "updatedAt" to FieldValue.serverTimestamp()
                        )
                    )
                }
            }
            batch.commit().await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.WRITE, path)
            Result.failure(e)
        }
    }

    suspend fun updateProfile(
        userId: String,
        displayName: String,
        currency: CurrencyCode,
        darkMode: DarkModePreference,
        budgetAlertsEnabled: Boolean
    ): Result<Unit> {
        val path = "users/$userId"
        return try {
            val uid = requireUserId(userId)
            val trimmed = displayName.trim()
            require(trimmed.length in 1..80) { "Display name must be 1–80 characters." }
            userDoc(uid).update(
                mapOf(
                    "displayName" to trimmed,
                    "currencyCode" to currency.name,
                    "darkModePreference" to darkMode.name,
                    "budgetAlertsEnabled" to budgetAlertsEnabled,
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

    suspend fun addAccount(
        userId: String,
        name: String,
        type: AccountType,
        openingBalanceMinor: Long
    ): Result<Unit> {
        val path = "users/$userId/accounts"
        return try {
            val uid = requireUserId(userId)
            val trimmed = name.trim()
            require(trimmed.length in 1..50) { "Account name must be 1–50 characters." }
            require(openingBalanceMinor in -100_000_000_000L..100_000_000_000L) { "Opening balance out of bounds." }
            val docId = sanitizeDocId("acc_${System.currentTimeMillis()}_${UUID.randomUUID().toString().take(6)}", "acc")
            accountsCol(uid).document(docId).set(
                mapOf(
                    "userId" to uid,
                    "name" to trimmed,
                    "accountType" to type.name,
                    "openingBalanceMinor" to openingBalanceMinor,
                    "archived" to false,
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

    suspend fun addTransaction(
        userId: String,
        idempotencyDocId: String,
        txType: TxType,
        amountMinor: Long,
        category: String,
        title: String,
        notes: String,
        occurredOn: String,
        accountId: String,
        toAccountId: String
    ): Result<Unit> {
        val docId = sanitizeDocId(idempotencyDocId, "tx")
        val path = "users/$userId/transactions/$docId"
        return try {
            val uid = requireUserId(userId)
            validateTransactionFields(txType, amountMinor, category, title, notes, occurredOn, accountId, toAccountId)
            val resolvedCategory = if (txType == TxType.TRANSFER) "Transfer" else category.trim()
            val resolvedToAccount = if (txType == TxType.TRANSFER) toAccountId.trim() else ""
            val monthKey = occurredOn.substring(0, 7)

            transactionsCol(uid).document(docId).set(
                mapOf(
                    "userId" to uid,
                    "txType" to txType.name,
                    "amountMinor" to amountMinor,
                    "category" to resolvedCategory,
                    "title" to title.trim(),
                    "notes" to notes.trim(),
                    "occurredOn" to occurredOn,
                    "monthKey" to monthKey,
                    "accountId" to accountId.trim(),
                    "toAccountId" to resolvedToAccount,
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

    suspend fun updateTransaction(
        userId: String,
        transactionId: String,
        txType: TxType,
        amountMinor: Long,
        category: String,
        title: String,
        notes: String,
        occurredOn: String,
        accountId: String,
        toAccountId: String
    ): Result<Unit> {
        val path = "users/$userId/transactions/$transactionId"
        return try {
            val uid = requireUserId(userId)
            require(transactionId.isNotBlank()) { "Transaction ID cannot be blank." }
            validateTransactionFields(txType, amountMinor, category, title, notes, occurredOn, accountId, toAccountId)
            val resolvedCategory = if (txType == TxType.TRANSFER) "Transfer" else category.trim()
            val resolvedToAccount = if (txType == TxType.TRANSFER) toAccountId.trim() else ""
            val monthKey = occurredOn.substring(0, 7)

            transactionsCol(uid).document(transactionId).update(
                mapOf(
                    "txType" to txType.name,
                    "amountMinor" to amountMinor,
                    "category" to resolvedCategory,
                    "title" to title.trim(),
                    "notes" to notes.trim(),
                    "occurredOn" to occurredOn,
                    "monthKey" to monthKey,
                    "accountId" to accountId.trim(),
                    "toAccountId" to resolvedToAccount,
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

    suspend fun deleteTransaction(userId: String, transactionId: String): Result<Unit> {
        val path = "users/$userId/transactions/$transactionId"
        return try {
            val uid = requireUserId(userId)
            require(transactionId.isNotBlank()) { "Transaction ID cannot be blank." }
            transactionsCol(uid).document(transactionId).delete().await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.DELETE, path)
            Result.failure(e)
        }
    }

    suspend fun upsertBudget(
        userId: String,
        category: String,
        monthKey: String,
        limitMinor: Long
    ): Result<Unit> {
        val trimmedCat = category.trim()
        val docId = sanitizeDocId("${monthKey}_${trimmedCat}", "bud")
        val path = "users/$userId/budgets/$docId"
        return try {
            val uid = requireUserId(userId)
            require(trimmedCat.length in 1..40) { "Category must be 1–40 characters." }
            require(FinancialEngine.isValidMonthKey(monthKey)) { "Month must be YYYY-MM." }
            require(limitMinor in 1L..100_000_000_000L) { "Budget limit must be greater than zero." }

            val docRef = budgetsCol(uid).document(docId)
            val existing = docRef.get().await()
            if (existing.exists()) {
                docRef.update(
                    mapOf(
                        "limitMinor" to limitMinor,
                        "updatedAt" to FieldValue.serverTimestamp()
                    )
                ).await()
            } else {
                docRef.set(
                    mapOf(
                        "userId" to uid,
                        "category" to trimmedCat,
                        "monthKey" to monthKey,
                        "limitMinor" to limitMinor,
                        "createdAt" to FieldValue.serverTimestamp(),
                        "updatedAt" to FieldValue.serverTimestamp()
                    )
                ).await()
            }
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.WRITE, path)
            Result.failure(e)
        }
    }

    suspend fun deleteBudget(userId: String, budgetId: String): Result<Unit> {
        val path = "users/$userId/budgets/$budgetId"
        return try {
            val uid = requireUserId(userId)
            require(budgetId.isNotBlank()) { "Budget ID cannot be blank." }
            budgetsCol(uid).document(budgetId).delete().await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.DELETE, path)
            Result.failure(e)
        }
    }

    suspend fun addRecurringRule(
        userId: String,
        txType: TxType,
        amountMinor: Long,
        category: String,
        title: String,
        accountId: String,
        dayOfMonth: Int
    ): Result<Unit> {
        val path = "users/$userId/recurring"
        return try {
            val uid = requireUserId(userId)
            require(txType == TxType.EXPENSE || txType == TxType.INCOME) { "Recurring must be Expense or Income." }
            require(amountMinor in 1L..100_000_000_000L) { "Amount must be positive." }
            require(category.trim().length in 1..40) { "Category must be 1–40 characters." }
            require(title.trim().length in 1..100) { "Title must be 1–100 characters." }
            require(accountId.isNotBlank()) { "Account is required." }
            require(dayOfMonth in 1..28) { "Day of month must be 1–28." }

            val docId = sanitizeDocId("rec_${System.currentTimeMillis()}_${UUID.randomUUID().toString().take(6)}", "rec")
            recurringCol(uid).document(docId).set(
                mapOf(
                    "userId" to uid,
                    "txType" to txType.name,
                    "amountMinor" to amountMinor,
                    "category" to category.trim(),
                    "title" to title.trim(),
                    "accountId" to accountId.trim(),
                    "dayOfMonth" to dayOfMonth.toLong(),
                    "lastAppliedMonth" to "",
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

    suspend fun applyRecurringForMonth(
        userId: String,
        monthKey: String,
        rules: List<RecurringRule>
    ): Result<Int> {
        val path = "users/$userId/recurring"
        return try {
            val uid = requireUserId(userId)
            require(FinancialEngine.isValidMonthKey(monthKey)) { "Invalid month key." }
            val dueRules = rules.filter { it.lastAppliedMonth != monthKey && it.id.isNotBlank() }
            if (dueRules.isEmpty()) return Result.success(0)

            val batch = db.batch()
            for (rule in dueRules) {
                val day = rule.dayOfMonth.coerceIn(1L, 28L)
                val occurredOn = String.format(Locale.US, "%s-%02d", monthKey, day)
                val txDocId = sanitizeDocId("rec_${rule.id}_${monthKey}", "tx")
                batch.set(
                    transactionsCol(uid).document(txDocId),
                    mapOf(
                        "userId" to uid,
                        "txType" to rule.txType,
                        "amountMinor" to rule.amountMinor,
                        "category" to rule.category,
                        "title" to rule.title,
                        "notes" to "Posted from recurring schedule",
                        "occurredOn" to occurredOn,
                        "monthKey" to monthKey,
                        "accountId" to rule.accountId,
                        "toAccountId" to "",
                        "createdAt" to FieldValue.serverTimestamp(),
                        "updatedAt" to FieldValue.serverTimestamp()
                    )
                )
                batch.update(
                    recurringCol(uid).document(rule.id),
                    mapOf(
                        "lastAppliedMonth" to monthKey,
                        "updatedAt" to FieldValue.serverTimestamp()
                    )
                )
            }
            batch.commit().await()
            Result.success(dueRules.size)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.WRITE, path)
            Result.failure(e)
        }
    }

    suspend fun deleteRecurringRule(userId: String, recurringId: String): Result<Unit> {
        val path = "users/$userId/recurring/$recurringId"
        return try {
            val uid = requireUserId(userId)
            require(recurringId.isNotBlank()) { "Recurring rule ID cannot be blank." }
            recurringCol(uid).document(recurringId).delete().await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.DELETE, path)
            Result.failure(e)
        }
    }

    /**
     * Explicitly user-triggered sample data loader so users can immediately explore charts & budgets.
     * Uses atomic WriteBatch satisfying existsAfter() account references.
     */
    suspend fun loadSampleLedger(userId: String): Result<Unit> {
        val path = "users/$userId/transactions"
        return try {
            val uid = requireUserId(userId)
            val m0 = FinancialEngine.currentMonthKey()
            val m1 = FinancialEngine.shiftMonth(m0, -1)
            val m2 = FinancialEngine.shiftMonth(m0, -2)

            val existingMarker = transactionsCol(uid).document("sample_m0_sal").get().await()
            if (existingMarker.exists()) {
                return Result.success(Unit)
            }

            val bankId = "acc_primary_bank"
            val upiId = "acc_upi_wallet"
            val cashId = "acc_cash_wallet"

            val batch = db.batch()
            val existingBank = accountsCol(uid).document(bankId).get().await()
            if (existingBank.exists()) {
                batch.update(
                    accountsCol(uid).document(bankId),
                    mapOf("openingBalanceMinor" to 4500000L, "updatedAt" to FieldValue.serverTimestamp())
                )
            } else {
                batch.set(
                    accountsCol(uid).document(bankId),
                    mapOf(
                        "userId" to uid, "name" to "Primary Bank", "accountType" to AccountType.BANK.name,
                        "openingBalanceMinor" to 4500000L, "archived" to false,
                        "createdAt" to FieldValue.serverTimestamp(), "updatedAt" to FieldValue.serverTimestamp()
                    )
                )
            }
            val existingUpi = accountsCol(uid).document(upiId).get().await()
            if (existingUpi.exists()) {
                batch.update(
                    accountsCol(uid).document(upiId),
                    mapOf("openingBalanceMinor" to 520000L, "updatedAt" to FieldValue.serverTimestamp())
                )
            } else {
                batch.set(
                    accountsCol(uid).document(upiId),
                    mapOf(
                        "userId" to uid, "name" to "UPI Wallet", "accountType" to AccountType.UPI.name,
                        "openingBalanceMinor" to 520000L, "archived" to false,
                        "createdAt" to FieldValue.serverTimestamp(), "updatedAt" to FieldValue.serverTimestamp()
                    )
                )
            }
            val existingCash = accountsCol(uid).document(cashId).get().await()
            if (existingCash.exists()) {
                batch.update(
                    accountsCol(uid).document(cashId),
                    mapOf("openingBalanceMinor" to 180000L, "updatedAt" to FieldValue.serverTimestamp())
                )
            } else {
                batch.set(
                    accountsCol(uid).document(cashId),
                    mapOf(
                        "userId" to uid, "name" to "Cash in Hand", "accountType" to AccountType.CASH.name,
                        "openingBalanceMinor" to 180000L, "archived" to false,
                        "createdAt" to FieldValue.serverTimestamp(), "updatedAt" to FieldValue.serverTimestamp()
                    )
                )
            }

            data class SeedTx(
                val id: String, val type: TxType, val minor: Long, val cat: String,
                val title: String, val notes: String, val date: String, val acc: String, val toAcc: String = ""
            )

            val txs = listOf(
                SeedTx("sample_m0_sal", TxType.INCOME, 9500000L, "Salary", "Monthly Salary", "Direct deposit", "$m0-01", bankId),
                SeedTx("sample_m0_rent", TxType.EXPENSE, 2200000L, "Housing", "Apartment Rent", "Monthly lease", "$m0-02", bankId),
                SeedTx("sample_m0_trf", TxType.TRANSFER, 1000000L, "Transfer", "Bank to UPI Top-Up", "Zero double-count transfer", "$m0-03", bankId, upiId),
                SeedTx("sample_m0_groc", TxType.EXPENSE, 485000L, "Groceries", "Fresh Produce & Market", "Weekly essentials", "$m0-04", upiId),
                SeedTx("sample_m0_util", TxType.EXPENSE, 265000L, "Utilities", "Power & Fiber Broadband", "Monthly utility bills", "$m0-05", bankId),
                SeedTx("sample_m0_din", TxType.EXPENSE, 189000L, "Dining", "Team Lunch & Coffee", "Bistro & cafe", "$m0-06", upiId),
                SeedTx("sample_m0_trn", TxType.EXPENSE, 145000L, "Transport", "Metro & Cab Rides", "Commute", "$m0-08", upiId),
                SeedTx("sample_m0_shop", TxType.EXPENSE, 349900L, "Shopping", "Running Shoes", "Online order", "$m0-09", bankId),
                SeedTx("sample_m0_ref", TxType.REFUND, 69900L, "Shopping", "Order Partial Refund", "Returned accessory", "$m0-10", bankId),
                SeedTx("sample_m0_free", TxType.INCOME, 1250000L, "Freelance", "Design Sprint Consulting", "Invoice #104", "$m0-11", bankId),
                SeedTx("sample_m0_hlth", TxType.EXPENSE, 120000L, "Health", "Fitness & Pharmacy", "Monthly pass", "$m0-12", cashId),
                SeedTx("sample_m1_sal", TxType.INCOME, 9500000L, "Salary", "Monthly Salary", "", "$m1-01", bankId),
                SeedTx("sample_m1_rent", TxType.EXPENSE, 2200000L, "Housing", "Apartment Rent", "", "$m1-02", bankId),
                SeedTx("sample_m1_groc", TxType.EXPENSE, 610000L, "Groceries", "Monthly Groceries", "", "$m1-07", upiId),
                SeedTx("sample_m1_din", TxType.EXPENSE, 390000L, "Dining", "Weekend Dinners", "", "$m1-14", upiId),
                SeedTx("sample_m1_util", TxType.EXPENSE, 280000L, "Utilities", "Power & Internet", "", "$m1-18", bankId),
                SeedTx("sample_m2_sal", TxType.INCOME, 9200000L, "Salary", "Monthly Salary", "", "$m2-01", bankId),
                SeedTx("sample_m2_rent", TxType.EXPENSE, 2200000L, "Housing", "Apartment Rent", "", "$m2-02", bankId),
                SeedTx("sample_m2_groc", TxType.EXPENSE, 540000L, "Groceries", "Supermarket", "", "$m2-10", upiId),
                SeedTx("sample_m2_shop", TxType.EXPENSE, 410000L, "Shopping", "Desk Accessories", "", "$m2-16", bankId)
            )
            for (t in txs) {
                batch.set(
                    transactionsCol(uid).document(t.id),
                    mapOf(
                        "userId" to uid,
                        "txType" to t.type.name,
                        "amountMinor" to t.minor,
                        "category" to t.cat,
                        "title" to t.title,
                        "notes" to t.notes,
                        "occurredOn" to t.date,
                        "monthKey" to t.date.substring(0, 7),
                        "accountId" to t.acc,
                        "toAccountId" to t.toAcc,
                        "createdAt" to FieldValue.serverTimestamp(),
                        "updatedAt" to FieldValue.serverTimestamp()
                    )
                )
            }

            val seedBudgets = listOf(
                "Housing" to 2200000L,
                "Groceries" to 700000L,
                "Dining" to 250000L,
                "Utilities" to 300000L,
                "Shopping" to 250000L,
                "Transport" to 200000L
            )
            val existingBudgetIds = budgetsCol(uid)
                .whereEqualTo("monthKey", m0)
                .get()
                .await()
                .documents
                .map { it.id }
                .toSet()

            for ((cat, limit) in seedBudgets) {
                val bid = sanitizeDocId("${m0}_${cat}", "bud")
                if (bid in existingBudgetIds) {
                    batch.update(
                        budgetsCol(uid).document(bid),
                        mapOf(
                            "limitMinor" to limit,
                            "updatedAt" to FieldValue.serverTimestamp()
                        )
                    )
                } else {
                    batch.set(
                        budgetsCol(uid).document(bid),
                        mapOf(
                            "userId" to uid,
                            "category" to cat,
                            "monthKey" to m0,
                            "limitMinor" to limit,
                            "createdAt" to FieldValue.serverTimestamp(),
                            "updatedAt" to FieldValue.serverTimestamp()
                        )
                    )
                }
            }

            batch.set(
                recurringCol(uid).document("sample_rec_rent"),
                mapOf(
                    "userId" to uid, "txType" to TxType.EXPENSE.name, "amountMinor" to 2200000L,
                    "category" to "Housing", "title" to "Apartment Rent", "accountId" to bankId,
                    "dayOfMonth" to 2L, "lastAppliedMonth" to m0,
                    "createdAt" to FieldValue.serverTimestamp(), "updatedAt" to FieldValue.serverTimestamp()
                )
            )
            batch.set(
                recurringCol(uid).document("sample_rec_fiber"),
                mapOf(
                    "userId" to uid, "txType" to TxType.EXPENSE.name, "amountMinor" to 99900L,
                    "category" to "Utilities", "title" to "Fiber Broadband", "accountId" to bankId,
                    "dayOfMonth" to 5L, "lastAppliedMonth" to m1,
                    "createdAt" to FieldValue.serverTimestamp(), "updatedAt" to FieldValue.serverTimestamp()
                )
            )

            // Seed 2 motivating sample savings goals & 2 quick templates
            batch.set(
                goalsCol(uid).document("sample_goal_emergency"),
                mapOf(
                    "userId" to uid, "name" to "Emergency Fund", "category" to "Emergency Fund",
                    "targetMinor" to 15000000L, "savedMinor" to 9750000L, "targetDate" to "${m0.take(4).toInt() + 1}-06-30",
                    "createdAt" to FieldValue.serverTimestamp(), "updatedAt" to FieldValue.serverTimestamp()
                )
            )
            batch.set(
                goalsCol(uid).document("sample_goal_trip"),
                mapOf(
                    "userId" to uid, "name" to "Autumn Vacation", "category" to "Travel",
                    "targetMinor" to 6000000L, "savedMinor" to 2400000L, "targetDate" to "${m0.take(4).toInt() + 1}-10-15",
                    "createdAt" to FieldValue.serverTimestamp(), "updatedAt" to FieldValue.serverTimestamp()
                )
            )
            batch.set(
                templatesCol(uid).document("sample_tpl_coffee"),
                mapOf(
                    "userId" to uid, "label" to "Morning Coffee", "txType" to TxType.EXPENSE.name,
                    "amountMinor" to 18000L, "category" to "Dining", "title" to "Cafe Coffee", "accountId" to upiId,
                    "createdAt" to FieldValue.serverTimestamp(), "updatedAt" to FieldValue.serverTimestamp()
                )
            )
            batch.set(
                templatesCol(uid).document("sample_tpl_commute"),
                mapOf(
                    "userId" to uid, "label" to "Metro Pass", "txType" to TxType.EXPENSE.name,
                    "amountMinor" to 15000L, "category" to "Transport", "title" to "Metro & Cab", "accountId" to upiId,
                    "createdAt" to FieldValue.serverTimestamp(), "updatedAt" to FieldValue.serverTimestamp()
                )
            )

            batch.commit().await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.WRITE, path)
            Result.failure(e)
        }
    }

    /**
     * Permanently deletes all user financial subcollections and profile document inside NonCancellable.
     * Note: aiUsage daily quota records are intentionally non-deletable per server rules to prevent cap resets.
     */
    suspend fun deleteAllUserData(userId: String): Result<Unit> {
        val path = "users/$userId"
        return withContext(NonCancellable) {
            try {
                val uid = requireUserId(userId)
                val refs = mutableListOf<com.google.firebase.firestore.DocumentReference>()
                listOf(
                    transactionsCol(uid),
                    budgetsCol(uid),
                    recurringCol(uid),
                    goalsCol(uid),
                    templatesCol(uid),
                    rewardsCol(uid),
                    userDoc(uid).collection("khata"),
                    userDoc(uid).collection("splitExpenses"),
                    userDoc(uid).collection("splitGroups"),
                    accountsCol(uid)
                ).forEach { col ->
                    val snap = col.get().await()
                    snap.documents.forEach { refs.add(it.reference) }
                }
                refs.add(userDoc(uid))

                refs.chunked(400).forEach { chunk ->
                    val batch = db.batch()
                    chunk.forEach { batch.delete(it) }
                    batch.commit().await()
                }
                Result.success(Unit)
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                handleFirestoreError(e, OperationType.DELETE, path)
                Result.failure(e)
            }
        }
    }

    private fun validateTransactionFields(
        txType: TxType,
        amountMinor: Long,
        category: String,
        title: String,
        notes: String,
        occurredOn: String,
        accountId: String,
        toAccountId: String
    ) {
        require(amountMinor in 1L..100_000_000_000L) { "Amount must be greater than zero." }
        require(title.trim().length in 1..100) { "Title must be 1–100 characters." }
        require(notes.trim().length <= 300) { "Notes cannot exceed 300 characters." }
        require(FinancialEngine.isValidIsoDate(occurredOn)) { "Date must be in YYYY-MM-DD format." }
        require(accountId.isNotBlank()) { "Please select an account." }
        if (txType == TxType.TRANSFER) {
            require(toAccountId.isNotBlank()) { "Please select a destination account." }
            require(toAccountId != accountId) { "Source and destination accounts must differ." }
        } else {
            require(category.trim().length in 1..40) { "Category must be 1–40 characters." }
        }
    }
}
