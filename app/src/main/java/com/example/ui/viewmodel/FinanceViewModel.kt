package com.example.ui.viewmodel

import android.app.Application
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.example.data.local.AppDatabase
import com.example.data.local.FinanceAccountEntity
import com.example.data.local.FinanceTransactionEntity
import com.example.data.local.MonthlyBudgetEntity
import com.example.data.local.RecurringTransactionEntity
import com.example.data.local.SettingsStore
import com.example.data.remote.FinanceCloudRepository
import com.example.data.repository.FinanceRepository
import com.example.domain.model.AccountType
import com.example.domain.model.BudgetAllocationSummary
import com.example.domain.model.BudgetAllocatorEngine
import com.example.domain.model.BudgetBucket
import com.example.domain.model.CategorySpendSlice
import com.example.domain.model.CurrencyOption
import com.example.domain.model.FinanceDateHelper
import com.example.domain.model.FinanceMonthSummary
import com.example.domain.model.FinanceTxType
import com.example.domain.model.MonthlyCashFlowPoint
import com.example.domain.model.RecurrenceFrequency
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Job
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.collect
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

data class FinanceLedgerFilterState(
  val searchQuery: String = "",
  val selectedType: FinanceTxType? = null,
  val selectedBucket: BudgetBucket? = null,
  val selectedAccountId: Long? = null,
  val monthScoped: Boolean = true,
)

data class FinanceSyncState(
  val isSyncing: Boolean = false,
  val statusMessage: String? = null,
)

class FinanceViewModel(application: Application) : AndroidViewModel(application) {
  private val db = AppDatabase.getInstance(application)
  private val settingsStore = SettingsStore(application)
  private val cloudRepository = FinanceCloudRepository.createIfAvailable(application)
  private val repository = FinanceRepository(db, settingsStore, cloudRepository)

  private val _selectedMonthKey = MutableStateFlow(FinanceDateHelper.currentMonthKey())
  val selectedMonthKey: StateFlow<String> = _selectedMonthKey.asStateFlow()

  private val _ledgerFilters = MutableStateFlow(FinanceLedgerFilterState())
  val ledgerFilters: StateFlow<FinanceLedgerFilterState> = _ledgerFilters.asStateFlow()

  private val _syncState = MutableStateFlow(FinanceSyncState())
  val syncState: StateFlow<FinanceSyncState> = _syncState.asStateFlow()

  private val _feedbackEvent = MutableStateFlow<Pair<String, Boolean>?>(null)
  val feedbackEvent: StateFlow<Pair<String, Boolean>?> = _feedbackEvent.asStateFlow()

  private var cloudObserverJob: Job? = null

  val accounts: StateFlow<List<FinanceAccountEntity>> =
    repository.allAccounts.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

  val allBudgets: StateFlow<List<MonthlyBudgetEntity>> =
    repository.allBudgets.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

  val allTransactions: StateFlow<List<FinanceTransactionEntity>> =
    repository.allTransactions.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

  val recurringRules: StateFlow<List<RecurringTransactionEntity>> =
    repository.allRecurringRules.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

  val monthSummary: StateFlow<FinanceMonthSummary> =
    combine(_selectedMonthKey, allTransactions, accounts) { monthKey, txs, accs ->
      computeMonthSummary(monthKey, txs, accs)
    }.stateIn(
      viewModelScope,
      SharingStarted.WhileSubscribed(5000),
      FinanceMonthSummary(
        monthKey = FinanceDateHelper.currentMonthKey(),
        monthLabel = FinanceDateHelper.formatMonthFullLabel(FinanceDateHelper.currentMonthKey()),
      ),
    )

  val budgetAllocation: StateFlow<BudgetAllocationSummary> =
    combine(_selectedMonthKey, allBudgets, allTransactions) { monthKey, budgets, txs ->
      computeBudgetAllocation(monthKey, budgets, txs)
    }.stateIn(
      viewModelScope,
      SharingStarted.WhileSubscribed(5000),
      BudgetAllocatorEngine.allocate(
        monthKey = FinanceDateHelper.currentMonthKey(),
        monthlyIncomeTargetCents = 0L,
        actualMonthlyIncomeCents = 0L,
        needsPercent = 50,
        wantsPercent = 30,
        savingsPercent = 20,
        needsSpentCents = 0L,
        wantsSpentCents = 0L,
        savingsSpentCents = 0L,
      ),
    )

  val cashFlowSeries: StateFlow<List<MonthlyCashFlowPoint>> =
    combine(_selectedMonthKey, allTransactions) { anchorMonthKey, txs ->
      computeCashFlowSeries(anchorMonthKey, txs)
    }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

  val filteredTransactions: StateFlow<List<FinanceTransactionEntity>> =
    combine(_selectedMonthKey, _ledgerFilters, allTransactions, accounts) { monthKey, filter, txs, accs ->
      val (monthStart, monthEnd) = FinanceDateHelper.monthRangeMillis(monthKey)
      val accountNames = accs.associate { it.id to it.name }
      val q = filter.searchQuery.trim().lowercase()
      txs.filter { tx ->
        val matchesMonth = !filter.monthScoped || tx.dateMillis in monthStart until monthEnd
        val matchesType = filter.selectedType == null || tx.txType == filter.selectedType.name
        val matchesBucket = filter.selectedBucket == null || tx.bucket == filter.selectedBucket.name
        val matchesAccount =
          filter.selectedAccountId == null ||
            tx.accountId == filter.selectedAccountId ||
            tx.toAccountId == filter.selectedAccountId
        val accName = accountNames[tx.accountId]?.lowercase().orEmpty()
        val toAccName = tx.toAccountId?.let { accountNames[it]?.lowercase() }.orEmpty()
        val matchesQuery =
          q.isEmpty() ||
            tx.category.lowercase().contains(q) ||
            tx.notes.lowercase().contains(q) ||
            accName.contains(q) ||
            toAccName.contains(q)
        matchesMonth && matchesType && matchesBucket && matchesAccount && matchesQuery
      }
    }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

  init {
    viewModelScope.launch {
      runCatching {
        repository.ensureStarterAccountsSeeded()
        val posted = repository.processDueRecurring()
        if (posted > 0) {
          emitFeedback("$posted recurring transaction(s) auto-posted", isError = false)
        }
      }
    }
  }

  fun clearFeedbackEvent() {
    _feedbackEvent.value = null
  }

  private fun emitFeedback(message: String, isError: Boolean) {
    _feedbackEvent.value = message to isError
  }

  fun selectMonthKey(monthKey: String) {
    _selectedMonthKey.value = monthKey
  }

  fun shiftMonth(delta: Int) {
    _selectedMonthKey.update { FinanceDateHelper.shiftMonthKey(it, delta) }
  }

  fun setSearchQuery(query: String) {
    _ledgerFilters.update { it.copy(searchQuery = query) }
  }

  fun setTypeFilter(txType: FinanceTxType?) {
    _ledgerFilters.update { it.copy(selectedType = txType) }
  }

  fun setBucketFilter(bucket: BudgetBucket?) {
    _ledgerFilters.update { it.copy(selectedBucket = bucket) }
  }

  fun setAccountFilter(accountId: Long?) {
    _ledgerFilters.update { it.copy(selectedAccountId = accountId) }
  }

  fun setMonthScopedFilter(monthScoped: Boolean) {
    _ledgerFilters.update { it.copy(monthScoped = monthScoped) }
  }

  fun saveMonthlyBudget(
    monthlyIncomeCents: Long,
    needsPercent: Int,
    wantsPercent: Int,
    savingsPercent: Int,
  ) {
    val monthKey = _selectedMonthKey.value
    viewModelScope.launch {
      runCatching {
        repository.saveMonthlyBudget(
          monthKey = monthKey,
          monthlyIncomeCents = monthlyIncomeCents,
          needsPercent = needsPercent,
          wantsPercent = wantsPercent,
          savingsPercent = savingsPercent,
        )
      }.onSuccess {
        emitFeedback("Saved 50/30/20 budget for ${FinanceDateHelper.formatMonthFullLabel(monthKey)}", false)
      }.onFailure { err ->
        emitFeedback(err.message ?: "Failed to save budget", true)
      }
    }
  }

  fun upsertAccount(
    accountId: Long? = null,
    name: String,
    accountType: AccountType,
    balanceCents: Long,
    archived: Boolean = false,
  ) {
    viewModelScope.launch {
      runCatching {
        repository.upsertAccount(
          accountId = accountId,
          name = name,
          accountType = accountType,
          balanceCents = balanceCents,
          archived = archived,
        )
      }.onSuccess {
        emitFeedback(if (accountId == null) "Added account \"$name\"" else "Updated \"$name\"", false)
      }.onFailure { err ->
        emitFeedback(err.message ?: "Could not save account", true)
      }
    }
  }

  fun deleteAccount(account: FinanceAccountEntity) {
    viewModelScope.launch {
      runCatching { repository.deleteAccount(account) }
        .onSuccess { emitFeedback("Updated \"${account.name}\"", false) }
        .onFailure { err -> emitFeedback(err.message ?: "Could not remove account", true) }
    }
  }

  fun logTransaction(
    amountCents: Long,
    dateMillis: Long,
    txType: FinanceTxType,
    category: String,
    bucket: BudgetBucket,
    accountId: Long,
    toAccountId: Long? = null,
    notes: String = "",
    receiptPath: String? = null,
    alsoCreateRecurringFrequency: RecurrenceFrequency? = null,
    onSuccessCallback: () -> Unit = {},
  ) {
    viewModelScope.launch {
      runCatching {
        var recurringSyncId: String? = null
        if (alsoCreateRecurringFrequency != null) {
          val nextDue = FinanceDateHelper.advanceDueDate(dateMillis, alsoCreateRecurringFrequency)
          val ruleId =
            repository.saveRecurringRule(
              title = category,
              amountCents = amountCents,
              txType = txType,
              category = category,
              bucket = bucket,
              accountId = accountId,
              toAccountId = toAccountId,
              frequency = alsoCreateRecurringFrequency,
              nextDueDateMillis = nextDue,
              active = true,
              notes = notes,
            )
          recurringSyncId = db.recurringTransactionDao().getRecurringById(ruleId)?.syncId
        }
        repository.logTransaction(
          amountCents = amountCents,
          dateMillis = dateMillis,
          txType = txType,
          category = category,
          bucket = bucket,
          accountId = accountId,
          toAccountId = toAccountId,
          notes = notes,
          receiptPath = receiptPath,
          recurringRuleSyncId = recurringSyncId,
        )
      }.onSuccess {
        emitFeedback("Logged ${txType.label.lowercase()}: $category", false)
        onSuccessCallback()
      }.onFailure { err ->
        emitFeedback(err.message ?: "Could not save transaction", true)
      }
    }
  }

  fun updateTransaction(
    txId: Long,
    amountCents: Long,
    dateMillis: Long,
    txType: FinanceTxType,
    category: String,
    bucket: BudgetBucket,
    accountId: Long,
    toAccountId: Long? = null,
    notes: String = "",
    receiptPath: String? = null,
    onSuccessCallback: () -> Unit = {},
  ) {
    viewModelScope.launch {
      runCatching {
        repository.updateTransaction(
          txId = txId,
          amountCents = amountCents,
          dateMillis = dateMillis,
          txType = txType,
          category = category,
          bucket = bucket,
          accountId = accountId,
          toAccountId = toAccountId,
          notes = notes,
          receiptPath = receiptPath,
        )
      }.onSuccess {
        emitFeedback("Updated transaction", false)
        onSuccessCallback()
      }.onFailure { err ->
        emitFeedback(err.message ?: "Could not update transaction", true)
      }
    }
  }

  fun deleteTransaction(txId: Long) {
    viewModelScope.launch {
      runCatching { repository.deleteTransaction(txId) }
        .onSuccess { emitFeedback("Transaction deleted & balance adjusted", false) }
        .onFailure { err -> emitFeedback(err.message ?: "Could not delete transaction", true) }
    }
  }

  fun saveRecurringRule(
    ruleId: Long? = null,
    title: String,
    amountCents: Long,
    txType: FinanceTxType,
    category: String,
    bucket: BudgetBucket,
    accountId: Long,
    toAccountId: Long? = null,
    frequency: RecurrenceFrequency,
    nextDueDateMillis: Long,
    active: Boolean = true,
    notes: String = "",
  ) {
    viewModelScope.launch {
      runCatching {
        repository.saveRecurringRule(
          ruleId = ruleId,
          title = title,
          amountCents = amountCents,
          txType = txType,
          category = category,
          bucket = bucket,
          accountId = accountId,
          toAccountId = toAccountId,
          frequency = frequency,
          nextDueDateMillis = nextDueDateMillis,
          active = active,
          notes = notes,
        )
      }.onSuccess {
        emitFeedback("Saved recurring schedule \"$title\"", false)
      }.onFailure { err ->
        emitFeedback(err.message ?: "Could not save recurring rule", true)
      }
    }
  }

  fun toggleRecurringActive(rule: RecurringTransactionEntity, active: Boolean) {
    viewModelScope.launch {
      runCatching { repository.toggleRecurringActive(rule, active) }
        .onFailure { err -> emitFeedback(err.message ?: "Failed to update schedule", true) }
    }
  }

  fun deleteRecurringRule(rule: RecurringTransactionEntity) {
    viewModelScope.launch {
      runCatching { repository.deleteRecurringRule(rule) }
        .onSuccess { emitFeedback("Removed \"${rule.title}\"", false) }
        .onFailure { err -> emitFeedback(err.message ?: "Could not delete rule", true) }
    }
  }

  fun processDueRecurringNow() {
    viewModelScope.launch {
      runCatching { repository.processDueRecurring() }
        .onSuccess { posted ->
          emitFeedback(
            if (posted > 0) "Posted $posted due transaction(s)" else "All recurring schedules are up to date",
            false,
          )
        }
        .onFailure { err -> emitFeedback(err.message ?: "Failed to post recurring rules", true) }
    }
  }

  fun loadSampleFinanceData() {
    viewModelScope.launch {
      runCatching { repository.loadSampleFinanceData() }
        .onSuccess { emitFeedback("Sample personal finance ledger loaded", false) }
        .onFailure { err -> emitFeedback(err.message ?: "Could not load sample finance data", true) }
    }
  }

  fun clearAllFinanceData() {
    viewModelScope.launch {
      runCatching {
        repository.clearAllFinanceData()
        repository.ensureStarterAccountsSeeded()
      }.onSuccess {
        emitFeedback("Finance ledger reset cleanly", false)
      }.onFailure { err ->
        emitFeedback(err.message ?: "Failed to reset finance data", true)
      }
    }
  }

  fun setCloudSyncEnabled(enabled: Boolean) {
    viewModelScope.launch {
      repository.setCloudSyncEnabled(enabled)
      if (enabled) {
        syncNow()
      }
    }
  }

  fun startScopedCloudObserver(uid: String?) {
    cloudObserverJob?.cancel()
    if (uid.isNullOrBlank()) return
    val stream = repository.observeRemoteTransactionCount(uid) ?: return
    cloudObserverJob =
      viewModelScope.launch {
        try {
          stream.collect()
        } catch (e: CancellationException) {
          throw e
        } catch (e: Exception) {
          _syncState.update { it.copy(statusMessage = e.localizedMessage ?: "Cloud listener paused") }
        }
      }
  }

  suspend fun stopCloudObserverBeforeSignOut() {
    cloudObserverJob?.cancel()
    cloudObserverJob = null
    repository.setCloudSyncEnabled(false)
  }

  fun syncNow() {
    if (_syncState.value.isSyncing) return
    viewModelScope.launch {
      _syncState.update { it.copy(isSyncing = true, statusMessage = null) }
      val result = repository.syncWithCloud()
      result
        .onSuccess { summary ->
          _syncState.update {
            it.copy(
              isSyncing = false,
              statusMessage = "Synced (${summary.pushedCount} pushed, ${summary.pulledCount} pulled)",
            )
          }
          emitFeedback(
            "Cloud sync complete (${summary.pushedCount} pushed, ${summary.pulledCount} pulled)",
            false,
          )
        }
        .onFailure { err ->
          _syncState.update {
            it.copy(isSyncing = false, statusMessage = err.localizedMessage ?: "Sync failed")
          }
          emitFeedback(err.localizedMessage ?: "Cloud sync failed", true)
        }
    }
  }

  fun buildFilteredTransactionsCsv(currency: CurrencyOption): String =
    repository.buildTransactionsCsv(filteredTransactions.value, accounts.value, currency)

  fun buildMonthlySummaryCsv(currency: CurrencyOption): String =
    repository.buildMonthlySummaryCsv(
      summary = monthSummary.value,
      budget = budgetAllocation.value,
      accounts = accounts.value,
      cashFlowSeries = cashFlowSeries.value,
      currency = currency,
    )

  private fun computeMonthSummary(
    monthKey: String,
    allTxs: List<FinanceTransactionEntity>,
    accounts: List<FinanceAccountEntity>,
  ): FinanceMonthSummary {
    val (start, end) = FinanceDateHelper.monthRangeMillis(monthKey)
    val monthTxs = allTxs.filter { it.dateMillis in start until end }

    val totalIncome =
      monthTxs.filter { it.txType == FinanceTxType.INCOME.name }.sumOf { it.amountCents }
    val expenses = monthTxs.filter { it.txType == FinanceTxType.EXPENSE.name }
    val totalExpense = expenses.sumOf { it.amountCents }
    val savingsTransfers =
      monthTxs
        .filter { it.txType == FinanceTxType.TRANSFER.name && it.bucket == BudgetBucket.SAVINGS.name }
        .sumOf { it.amountCents }

    val bucketTotals = mutableMapOf<BudgetBucket, Long>()
    for (tx in expenses) {
      val bucket = BudgetBucket.fromName(tx.bucket).let {
        if (it in BudgetBucket.ruleBuckets) it else BudgetBucket.WANTS
      }
      bucketTotals[bucket] = (bucketTotals[bucket] ?: 0L) + tx.amountCents
    }
    if (savingsTransfers > 0L) {
      bucketTotals[BudgetBucket.SAVINGS] = (bucketTotals[BudgetBucket.SAVINGS] ?: 0L) + savingsTransfers
    }

    val totalAllocatedSpend = bucketTotals.values.sum().coerceAtLeast(1L)
    val bucketSlices =
      BudgetBucket.ruleBuckets
        .mapNotNull { b ->
          val amt = bucketTotals[b] ?: 0L
          if (amt <= 0L) null
          else
            CategorySpendSlice(
              label = b.shortLabel,
              bucket = b,
              amountCents = amt,
              sharePercent = (amt.toDouble() / totalAllocatedSpend.toDouble()) * 100.0,
            )
        }
        .sortedByDescending { it.amountCents }

    val catAgg = mutableMapOf<Pair<String, BudgetBucket>, Long>()
    for (tx in expenses) {
      val b = BudgetBucket.fromName(tx.bucket)
      val key = tx.category to b
      catAgg[key] = (catAgg[key] ?: 0L) + tx.amountCents
    }
    val totalExpSafe = totalExpense.coerceAtLeast(1L)
    val categorySlices =
      catAgg.entries
        .map { (key, amt) ->
          CategorySpendSlice(
            label = key.first,
            bucket = key.second,
            amountCents = amt,
            sharePercent = (amt.toDouble() / totalExpSafe.toDouble()) * 100.0,
          )
        }
        .sortedByDescending { it.amountCents }

    val netWorth = accounts.filter { !it.archived }.sumOf { it.balanceCents }

    return FinanceMonthSummary(
      monthKey = monthKey,
      monthLabel = FinanceDateHelper.formatMonthFullLabel(monthKey),
      totalIncomeCents = totalIncome,
      totalExpenseCents = totalExpense,
      savingsTransferCents = savingsTransfers,
      netWorthCents = netWorth,
      transactionCount = monthTxs.size,
      bucketSlices = bucketSlices,
      categorySlices = categorySlices,
    )
  }

  private fun computeBudgetAllocation(
    monthKey: String,
    budgets: List<MonthlyBudgetEntity>,
    allTxs: List<FinanceTransactionEntity>,
  ): BudgetAllocationSummary {
    val (start, end) = FinanceDateHelper.monthRangeMillis(monthKey)
    val monthTxs = allTxs.filter { it.dateMillis in start until end }

    val actualIncome =
      monthTxs.filter { it.txType == FinanceTxType.INCOME.name }.sumOf { it.amountCents }

    val budgetEntity =
      budgets.firstOrNull { it.monthKey == monthKey }
        ?: budgets.maxByOrNull { it.monthKey }

    val targetIncome = budgetEntity?.monthlyIncomeCents ?: actualIncome
    val needsPct = budgetEntity?.needsPercent ?: 50
    val wantsPct = budgetEntity?.wantsPercent ?: 30
    val savingsPct = budgetEntity?.savingsPercent ?: 20

    var needsSpent = 0L
    var wantsSpent = 0L
    var savingsSpent = 0L

    for (tx in monthTxs) {
      val bucket = BudgetBucket.fromName(tx.bucket)
      if (tx.txType == FinanceTxType.EXPENSE.name) {
        when (bucket) {
          BudgetBucket.NEEDS -> needsSpent += tx.amountCents
          BudgetBucket.SAVINGS -> savingsSpent += tx.amountCents
          else -> wantsSpent += tx.amountCents
        }
      } else if (tx.txType == FinanceTxType.TRANSFER.name && bucket == BudgetBucket.SAVINGS) {
        savingsSpent += tx.amountCents
      }
    }

    return BudgetAllocatorEngine.allocate(
      monthKey = monthKey,
      monthlyIncomeTargetCents = targetIncome,
      actualMonthlyIncomeCents = actualIncome,
      needsPercent = needsPct,
      wantsPercent = wantsPct,
      savingsPercent = savingsPct,
      needsSpentCents = needsSpent,
      wantsSpentCents = wantsSpent,
      savingsSpentCents = savingsSpent,
    )
  }

  private fun computeCashFlowSeries(
    anchorMonthKey: String,
    allTxs: List<FinanceTransactionEntity>,
  ): List<MonthlyCashFlowPoint> {
    return FinanceDateHelper.recentMonthKeys(anchorMonthKey, count = 6).map { mKey ->
      val (start, end) = FinanceDateHelper.monthRangeMillis(mKey)
      val mTxs = allTxs.filter { it.dateMillis in start until end }
      val inc = mTxs.filter { it.txType == FinanceTxType.INCOME.name }.sumOf { it.amountCents }
      val exp = mTxs.filter { it.txType == FinanceTxType.EXPENSE.name }.sumOf { it.amountCents }
      MonthlyCashFlowPoint(
        monthKey = mKey,
        label = FinanceDateHelper.formatMonthShortLabel(mKey),
        incomeCents = inc,
        expenseCents = exp,
      )
    }
  }
}
