package com.example.data.remote

import android.content.Context
import com.example.R
import com.example.data.local.AppDatabase
import com.example.data.local.FinanceAccountEntity
import com.example.data.local.FinanceTransactionEntity
import com.example.data.local.MonthlyBudgetEntity
import com.example.data.local.RecurringTransactionEntity
import com.example.domain.model.AccountType
import com.example.domain.model.BudgetAllocatorEngine
import com.example.domain.model.BudgetBucket
import com.example.domain.model.FinanceTxType
import com.example.domain.model.RecurrenceFrequency
import com.google.firebase.Firebase
import com.google.firebase.FirebaseApp
import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.auth.auth
import com.google.firebase.firestore.DocumentSnapshot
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

data class CloudSyncSummary(
  val pushedCount: Int,
  val pulledCount: Int,
  val syncedAtMillis: Long,
)

class FinanceCloudRepository(private val db: FirebaseFirestore) {
  companion object {
    fun createIfAvailable(context: Context): FinanceCloudRepository? {
      val appContext = context.applicationContext
      if (FirebaseApp.getApps(appContext).isEmpty()) return null
      return runCatching {
        val dbId = appContext.getString(R.string.firestore_database_id)
        val firestore = FirebaseFirestore.getInstance(dbId)
        Firebase.auth
        FinanceCloudRepository(firestore)
      }.getOrNull()
    }
  }

  private val auth: FirebaseAuth?
    get() = runCatching { Firebase.auth }.getOrNull()

  private fun requireUserId(): String {
    val uid = auth?.currentUser?.uid
    if (uid.isNullOrBlank()) {
      throw IllegalStateException("Sign in with Google before syncing to cloud.")
    }
    return uid
  }

  private fun userDoc(uid: String) = db.collection("users").document(uid)

  fun observeRemoteTransactionCount(uid: String): Flow<Int> = flow {
    if (uid.isBlank() || auth?.currentUser?.uid != uid) {
      emit(0)
      return@flow
    }
    val path = "users/$uid/financeTransactions"
    emitAll(
      userDoc(uid)
        .collection("financeTransactions")
        .snapshots()
        .map { snapshot ->
          snapshot.toObjects(
            FinanceTransactionDto::class.java,
            DocumentSnapshot.ServerTimestampBehavior.ESTIMATE,
          ).size
        }
        .catch { error ->
          val firestoreError =
            generateSequence(error) { it.cause }
              .filterIsInstance<FirebaseFirestoreException>()
              .firstOrNull()
          if (firestoreError == null && error is CancellationException) throw error
          val exceptionToLog = firestoreError ?: (error as? Exception)
          if (exceptionToLog != null && auth?.currentUser?.uid == uid) {
            handleFirestoreError(exceptionToLog, OperationType.LIST, path)
          }
          throw error
        }
    )
  }

  suspend fun syncBidirectional(localDb: AppDatabase): Result<CloudSyncSummary> {
    var currentPath = "users/${auth?.currentUser?.uid ?: "unauthenticated"}"
    var currentOp = OperationType.LIST
    return try {
      val uid = requireUserId()
      val accountDao = localDb.financeAccountDao()
      val budgetDao = localDb.monthlyBudgetDao()
      val txDao = localDb.financeTransactionDao()
      val recurringDao = localDb.recurringTransactionDao()

      var pushed = 0
      var pulled = 0

      // 1. Sync Accounts
      currentOp = OperationType.LIST
      currentPath = "users/$uid/financeAccounts"
      val remoteAccountsSnap = userDoc(uid).collection("financeAccounts").get().await()
      val remoteAccounts =
        remoteAccountsSnap.documents.mapNotNull { doc ->
          doc.toObject(
            FinanceAccountDto::class.java,
            DocumentSnapshot.ServerTimestampBehavior.ESTIMATE,
          )
        }.associateBy { it.id }

      val localAccounts = accountDao.getAllAccountsOnce().associateBy { it.syncId }
      for ((syncId, remote) in remoteAccounts) {
        val local = localAccounts[syncId]
        if (local == null) {
          accountDao.insertAccount(
            FinanceAccountEntity(
              syncId = syncId,
              name = remote.name,
              accountType = AccountType.fromName(remote.accountType).name,
              balanceCents = remote.balanceCents,
              archived = remote.archived,
              createdAt = remote.clientUpdatedAt.coerceAtLeast(1L),
              updatedAt = remote.clientUpdatedAt.coerceAtLeast(1L),
            )
          )
          pulled++
        } else if (remote.clientUpdatedAt > local.updatedAt) {
          accountDao.updateAccount(
            local.copy(
              name = remote.name,
              accountType = AccountType.fromName(remote.accountType).name,
              balanceCents = remote.balanceCents,
              archived = remote.archived,
              updatedAt = remote.clientUpdatedAt,
            )
          )
          pulled++
        }
      }

      val refreshedAccounts = accountDao.getAllAccountsOnce()
      for (local in refreshedAccounts) {
        val remote = remoteAccounts[local.syncId]
        val dto =
          FinanceAccountDto(
            id = local.syncId,
            name = local.name.take(60).ifBlank { "Account" },
            accountType = AccountType.fromName(local.accountType).name,
            balanceCents = local.balanceCents.coerceIn(-100_000_000_000L, 100_000_000_000L),
            archived = local.archived,
            clientUpdatedAt = local.updatedAt.coerceAtLeast(0L),
          )
        val docRef = userDoc(uid).collection("financeAccounts").document(local.syncId)
        currentPath = docRef.path
        if (remote == null) {
          currentOp = OperationType.CREATE
          docRef.set(dto.toCreateMap()).await()
          pushed++
        } else if (local.updatedAt > remote.clientUpdatedAt) {
          currentOp = OperationType.UPDATE
          docRef.update(dto.toUpdateMap()).await()
          pushed++
        }
      }

      // Build syncId -> localId map for foreign references
      val accountIdBySyncId = accountDao.getAllAccountsOnce().associate { it.syncId to it.id }

      // 2. Sync Monthly Budgets
      currentOp = OperationType.LIST
      currentPath = "users/$uid/financeBudgets"
      val remoteBudgetsSnap = userDoc(uid).collection("financeBudgets").get().await()
      val remoteBudgets =
        remoteBudgetsSnap.documents.mapNotNull { doc ->
          doc.toObject(
            FinanceBudgetDto::class.java,
            DocumentSnapshot.ServerTimestampBehavior.ESTIMATE,
          )
        }.associateBy { it.id }
      val localBudgets = budgetDao.getAllBudgetsOnce().associateBy { it.monthKey }

      for ((monthKey, remote) in remoteBudgets) {
        val local = localBudgets[monthKey]
        val normalized =
          BudgetAllocatorEngine.normalizePercentages(
            remote.needsPercent,
            remote.wantsPercent,
            remote.savingsPercent,
          )
        if (local == null || remote.clientUpdatedAt > local.updatedAt) {
          budgetDao.upsertBudget(
            MonthlyBudgetEntity(
              monthKey = monthKey,
              monthlyIncomeCents = remote.monthlyIncomeCents.coerceAtLeast(0L),
              needsPercent = normalized.first,
              wantsPercent = normalized.second,
              savingsPercent = normalized.third,
              updatedAt = remote.clientUpdatedAt.coerceAtLeast(1L),
            )
          )
          pulled++
        }
      }

      for (local in budgetDao.getAllBudgetsOnce()) {
        val remote = remoteBudgets[local.monthKey]
        val normalized =
          BudgetAllocatorEngine.normalizePercentages(
            local.needsPercent,
            local.wantsPercent,
            local.savingsPercent,
          )
        val dto =
          FinanceBudgetDto(
            id = local.monthKey,
            monthlyIncomeCents = local.monthlyIncomeCents.coerceIn(0L, 100_000_000_000L),
            needsPercent = normalized.first,
            wantsPercent = normalized.second,
            savingsPercent = normalized.third,
            clientUpdatedAt = local.updatedAt.coerceAtLeast(0L),
          )
        val docRef = userDoc(uid).collection("financeBudgets").document(local.monthKey)
        currentPath = docRef.path
        if (remote == null) {
          currentOp = OperationType.CREATE
          docRef.set(dto.toCreateMap()).await()
          pushed++
        } else if (local.updatedAt > remote.clientUpdatedAt) {
          currentOp = OperationType.UPDATE
          docRef.update(dto.toUpdateMap()).await()
          pushed++
        }
      }

      // 3. Sync Recurring Rules
      currentOp = OperationType.LIST
      currentPath = "users/$uid/financeRecurring"
      val remoteRecurringSnap = userDoc(uid).collection("financeRecurring").get().await()
      val remoteRecurring =
        remoteRecurringSnap.documents.mapNotNull { doc ->
          doc.toObject(
            FinanceRecurringDto::class.java,
            DocumentSnapshot.ServerTimestampBehavior.ESTIMATE,
          )
        }.associateBy { it.id }
      val localRecurring = recurringDao.getAllRecurringOnce().associateBy { it.syncId }

      for ((syncId, remote) in remoteRecurring) {
        val resolvedAccountId = accountIdBySyncId[remote.accountSyncId] ?: continue
        val resolvedToAccountId = remote.toAccountSyncId?.let { accountIdBySyncId[it] }
        val local = localRecurring[syncId]
        if (local == null) {
          recurringDao.insertRecurring(
            RecurringTransactionEntity(
              syncId = syncId,
              title = remote.title,
              amountCents = remote.amountCents.coerceAtLeast(1L),
              txType = FinanceTxType.fromName(remote.txType).name,
              category = remote.category,
              bucket = BudgetBucket.fromName(remote.bucket).name,
              accountId = resolvedAccountId,
              accountSyncId = remote.accountSyncId,
              toAccountId = resolvedToAccountId,
              toAccountSyncId = remote.toAccountSyncId,
              frequency = RecurrenceFrequency.fromName(remote.frequency).name,
              nextDueDateMillis = remote.nextDueDateMillis.coerceAtLeast(1L),
              lastGeneratedMillis = remote.lastGeneratedMillis,
              active = remote.active,
              notes = remote.notes,
              createdAt = remote.clientUpdatedAt.coerceAtLeast(1L),
              updatedAt = remote.clientUpdatedAt.coerceAtLeast(1L),
            )
          )
          pulled++
        } else if (remote.clientUpdatedAt > local.updatedAt) {
          recurringDao.updateRecurring(
            local.copy(
              title = remote.title,
              amountCents = remote.amountCents.coerceAtLeast(1L),
              txType = FinanceTxType.fromName(remote.txType).name,
              category = remote.category,
              bucket = BudgetBucket.fromName(remote.bucket).name,
              accountId = resolvedAccountId,
              accountSyncId = remote.accountSyncId,
              toAccountId = resolvedToAccountId,
              toAccountSyncId = remote.toAccountSyncId,
              frequency = RecurrenceFrequency.fromName(remote.frequency).name,
              nextDueDateMillis = remote.nextDueDateMillis.coerceAtLeast(1L),
              lastGeneratedMillis = remote.lastGeneratedMillis,
              active = remote.active,
              notes = remote.notes,
              updatedAt = remote.clientUpdatedAt,
            )
          )
          pulled++
        }
      }

      for (local in recurringDao.getAllRecurringOnce()) {
        val remote = remoteRecurring[local.syncId]
        val dto =
          FinanceRecurringDto(
            id = local.syncId,
            title = local.title.take(80).ifBlank { "Recurring" },
            amountCents = local.amountCents.coerceIn(1L, 100_000_000_000L),
            txType = FinanceTxType.fromName(local.txType).name,
            category = local.category.take(60).ifBlank { "Other" },
            bucket = BudgetBucket.fromName(local.bucket).name,
            accountSyncId = local.accountSyncId,
            toAccountSyncId = local.toAccountSyncId,
            frequency = RecurrenceFrequency.fromName(local.frequency).name,
            nextDueDateMillis = local.nextDueDateMillis.coerceAtLeast(1L),
            lastGeneratedMillis = local.lastGeneratedMillis,
            active = local.active,
            notes = local.notes.take(300),
            clientUpdatedAt = local.updatedAt.coerceAtLeast(0L),
          )
        val docRef = userDoc(uid).collection("financeRecurring").document(local.syncId)
        currentPath = docRef.path
        if (remote == null) {
          currentOp = OperationType.CREATE
          docRef.set(dto.toCreateMap()).await()
          pushed++
        } else if (local.updatedAt > remote.clientUpdatedAt) {
          currentOp = OperationType.UPDATE
          docRef.update(dto.toUpdateMap()).await()
          pushed++
        }
      }

      // 4. Sync Transactions
      currentOp = OperationType.LIST
      currentPath = "users/$uid/financeTransactions"
      val remoteTxSnap = userDoc(uid).collection("financeTransactions").get().await()
      val remoteTxs =
        remoteTxSnap.documents.mapNotNull { doc ->
          doc.toObject(
            FinanceTransactionDto::class.java,
            DocumentSnapshot.ServerTimestampBehavior.ESTIMATE,
          )
        }.associateBy { it.id }
      val localTxs = txDao.getAllTransactionsOnce().associateBy { it.syncId }

      for ((syncId, remote) in remoteTxs) {
        val resolvedAccountId = accountIdBySyncId[remote.accountSyncId] ?: continue
        val resolvedToAccountId = remote.toAccountSyncId?.let { accountIdBySyncId[it] }
        val local = localTxs[syncId]
        if (local == null) {
          txDao.insertTransaction(
            FinanceTransactionEntity(
              syncId = syncId,
              amountCents = remote.amountCents.coerceAtLeast(1L),
              dateMillis = remote.dateMillis.coerceAtLeast(1L),
              txType = FinanceTxType.fromName(remote.txType).name,
              category = remote.category,
              bucket = BudgetBucket.fromName(remote.bucket).name,
              accountId = resolvedAccountId,
              accountSyncId = remote.accountSyncId,
              toAccountId = resolvedToAccountId,
              toAccountSyncId = remote.toAccountSyncId,
              notes = remote.notes,
              receiptPath = null,
              recurringRuleSyncId = remote.recurringRuleSyncId,
              createdAt = remote.clientUpdatedAt.coerceAtLeast(1L),
              updatedAt = remote.clientUpdatedAt.coerceAtLeast(1L),
            )
          )
          pulled++
        } else if (remote.clientUpdatedAt > local.updatedAt) {
          txDao.updateTransaction(
            local.copy(
              amountCents = remote.amountCents.coerceAtLeast(1L),
              dateMillis = remote.dateMillis.coerceAtLeast(1L),
              txType = FinanceTxType.fromName(remote.txType).name,
              category = remote.category,
              bucket = BudgetBucket.fromName(remote.bucket).name,
              accountId = resolvedAccountId,
              accountSyncId = remote.accountSyncId,
              toAccountId = resolvedToAccountId,
              toAccountSyncId = remote.toAccountSyncId,
              notes = remote.notes,
              recurringRuleSyncId = remote.recurringRuleSyncId,
              updatedAt = remote.clientUpdatedAt,
            )
          )
          pulled++
        }
      }

      for (local in txDao.getAllTransactionsOnce()) {
        val remote = remoteTxs[local.syncId]
        val dto =
          FinanceTransactionDto(
            id = local.syncId,
            amountCents = local.amountCents.coerceIn(1L, 100_000_000_000L),
            dateMillis = local.dateMillis.coerceAtLeast(1L),
            txType = FinanceTxType.fromName(local.txType).name,
            category = local.category.take(60).ifBlank { "Other" },
            bucket = BudgetBucket.fromName(local.bucket).name,
            accountSyncId = local.accountSyncId,
            toAccountSyncId = local.toAccountSyncId,
            notes = local.notes.take(300),
            hasReceipt = !local.receiptPath.isNullOrBlank(),
            recurringRuleSyncId = local.recurringRuleSyncId,
            clientUpdatedAt = local.updatedAt.coerceAtLeast(0L),
          )
        val docRef = userDoc(uid).collection("financeTransactions").document(local.syncId)
        currentPath = docRef.path
        if (remote == null) {
          currentOp = OperationType.CREATE
          docRef.set(dto.toCreateMap()).await()
          pushed++
        } else if (local.updatedAt > remote.clientUpdatedAt) {
          currentOp = OperationType.UPDATE
          docRef.update(dto.toUpdateMap()).await()
          pushed++
        }
      }

      Result.success(
        CloudSyncSummary(
          pushedCount = pushed,
          pulledCount = pulled,
          syncedAtMillis = System.currentTimeMillis(),
        )
      )
    } catch (e: CancellationException) {
      throw e
    } catch (e: Exception) {
      handleFirestoreError(e, currentOp, currentPath)
      Result.failure(e)
    }
  }

  suspend fun deleteRemoteDocumentIfSignedIn(collectionName: String, syncId: String): Result<Unit> {
    val uid = auth?.currentUser?.uid ?: return Result.success(Unit)
    if (syncId.isBlank()) return Result.success(Unit)
    val docRef = userDoc(uid).collection(collectionName).document(syncId)
    return try {
      docRef.delete().await()
      Result.success(Unit)
    } catch (e: CancellationException) {
      throw e
    } catch (e: Exception) {
      handleFirestoreError(e, OperationType.DELETE, docRef.path)
      Result.failure(e)
    }
  }
}
