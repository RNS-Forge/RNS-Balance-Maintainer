package com.rns.balancemaintainer.ui.viewmodel

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.rns.balancemaintainer.data.local.DashboardPreferences
import com.rns.balancemaintainer.data.local.SessionManager
import com.rns.balancemaintainer.data.model.*
import com.rns.balancemaintainer.data.remote.GroqAiService
import com.rns.balancemaintainer.data.remote.GroqMessage
import com.rns.balancemaintainer.data.repository.RnsRepository
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import javax.inject.Inject

data class AiChatMessage(val isUser: Boolean, val text: String)

data class WhatsAppBalanceNotification(
    val personName: String,
    val phoneNumber: String,
    val isAdded: Boolean,
    val amount: Double,
    val previousBalance: Double,
    val currentBalance: Double,
    val note: String? = null,
    val viaSuperMoney: Boolean = false,
    val txnRef: String? = null,
    val upiTxnId: String? = null,
    val paymentStatus: String = "MANUAL"
)

data class WhatsAppStatementRequest(
    val summary: SourcePersonSummary,
    val transactions: List<BalanceTransaction>
)

data class RnsUiState(
    val currentUser: AppAccount? = null,
    val isSessionRestoring: Boolean = true,
    val isLoading: Boolean = false,
    val errorMessage: String? = null,
    val statusMessage: String? = null,
    val masters: List<MasterAccount> = emptyList(),
    val selectedMasterId: Long? = null,
    val selectedPersonId: Long? = null,
    val sourcePersons: List<SourcePerson> = emptyList(),
    val targetPersons: List<TargetPerson> = emptyList(),
    val transactions: List<BalanceTransaction> = emptyList(),
    val stockBalances: List<StockBalance> = emptyList(),
    val stockInvestments: List<StockInvestment> = emptyList(),
    val sourceSummaries: List<SourcePersonSummary> = emptyList(),
    val totalMaintainedBalance: Double = 0.0,
    val totalStockBalance: Double = 0.0,
    val totalInvestedBalance: Double = 0.0,
    val dashboardPrefs: DashboardPreferences = DashboardPreferences(),
    val aiMessages: List<AiChatMessage> = listOf(
        AiChatMessage(
            isUser = false,
            text = "Hi! I am your friend Jaya, working as a banker and maintainer in RNS Banks. Ask me about your maintained balances, source persons, target bank transfers, or stock balances!"
        )
    ),
    val isAiLoading: Boolean = false,
    val pendingWhatsAppNotification: WhatsAppBalanceNotification? = null,
    val pendingWhatsAppStatement: WhatsAppStatementRequest? = null
)

@HiltViewModel
class MainViewModel @Inject constructor(
    private val repository: RnsRepository,
    private val groqAiService: GroqAiService,
    private val sessionManager: SessionManager
) : ViewModel() {

    private val _uiState = MutableStateFlow(RnsUiState())
    val uiState: StateFlow<RnsUiState> = _uiState.asStateFlow()
    private val pendingUpiNotifications = mutableMapOf<String, WhatsAppBalanceNotification>()

    init {
        viewModelScope.launch {
            val saved = sessionManager.getSavedSession()
            val dashPrefs = sessionManager.getDashboardPreferences()
            _uiState.update {
                it.copy(
                    currentUser = saved,
                    dashboardPrefs = dashPrefs,
                    isSessionRestoring = false
                )
            }
            if (saved != null) {
                refreshAll()
            }
        }
    }

    fun updateDashboardPrefs(update: (DashboardPreferences) -> DashboardPreferences) {
        val next = update(_uiState.value.dashboardPrefs)
        _uiState.update { it.copy(dashboardPrefs = next) }
        viewModelScope.launch {
            sessionManager.saveDashboardPreferences(next)
        }
    }

    fun togglePersonOnDashboard(personId: Long) {
        updateDashboardPrefs { prefs ->
            val nextHidden = if (personId in prefs.hiddenPersonIds) {
                prefs.hiddenPersonIds - personId
            } else {
                prefs.hiddenPersonIds + personId
            }
            prefs.copy(hiddenPersonIds = nextHidden)
        }
    }

    fun clearError() {
        _uiState.update { it.copy(errorMessage = null) }
    }

    fun clearStatus() {
        _uiState.update { it.copy(statusMessage = null) }
    }

    fun dismissWhatsAppNotification() {
        _uiState.update { it.copy(pendingWhatsAppNotification = null) }
    }

    fun dismissWhatsAppStatement() {
        _uiState.update { it.copy(pendingWhatsAppStatement = null) }
    }

    fun login(email: String, password: String) {
        viewModelScope.launch {
            _uiState.update { it.copy(isLoading = true, errorMessage = null) }
            repository.login(email, password)
                .onSuccess { account ->
                    sessionManager.saveSession(account)
                    _uiState.update { it.copy(currentUser = account, isLoading = false) }
                    refreshAll()
                }
                .onFailure { err ->
                    _uiState.update { it.copy(isLoading = false, errorMessage = err.message ?: "Login failed") }
                }
        }
    }

    fun register(email: String, displayName: String, password: String) {
        viewModelScope.launch {
            _uiState.update { it.copy(isLoading = true, errorMessage = null) }
            repository.register(email, displayName, password)
                .onSuccess { account ->
                    sessionManager.saveSession(account)
                    _uiState.update { it.copy(currentUser = account, isLoading = false) }
                    refreshAll()
                }
                .onFailure { err ->
                    _uiState.update { it.copy(isLoading = false, errorMessage = err.message ?: "Registration failed") }
                }
        }
    }

    fun logout() {
        viewModelScope.launch {
            sessionManager.clearSession()
            _uiState.value = RnsUiState(isSessionRestoring = false)
        }
    }

    fun updateDisplayName(newName: String) {
        val user = _uiState.value.currentUser ?: return
        if (newName.isBlank()) return
        viewModelScope.launch {
            _uiState.update { it.copy(isLoading = true, errorMessage = null, statusMessage = null) }
            repository.updateProfileName(user.email, newName)
                .onSuccess {
                    val updated = user.copy(displayName = newName.trim())
                    sessionManager.saveSession(updated)
                    _uiState.update {
                        it.copy(
                            currentUser = updated,
                            isLoading = false,
                            statusMessage = "Profile name updated."
                        )
                    }
                }
                .onFailure { err ->
                    _uiState.update {
                        it.copy(isLoading = false, errorMessage = err.message ?: "Failed to update profile")
                    }
                }
        }
    }

    fun clearAllUserData() {
        val email = _uiState.value.currentUser?.email ?: return
        viewModelScope.launch {
            _uiState.update { it.copy(isLoading = true, errorMessage = null, statusMessage = null) }
            repository.clearAllUserData(email)
                .onSuccess {
                    _uiState.update { it.copy(statusMessage = "All ledger and stock data cleared.") }
                    refreshAll()
                }
                .onFailure { err ->
                    _uiState.update {
                        it.copy(isLoading = false, errorMessage = err.message ?: "Failed to clear data")
                    }
                }
        }
    }

    fun selectMaster(masterId: Long?) {
        _uiState.update { it.copy(selectedMasterId = masterId, selectedPersonId = null) }
    }

    fun selectPerson(personId: Long?) {
        _uiState.update { it.copy(selectedPersonId = personId) }
    }

    fun addMaster(name: String, phone: String? = null, bankAccount: String?, bankName: String?, upiId: String? = null) {
        val email = _uiState.value.currentUser?.email ?: return
        viewModelScope.launch {
            _uiState.update { it.copy(isLoading = true, errorMessage = null) }
            repository.addMaster(
                MasterAccountInsert(
                    ownerEmail = email,
                    name = name.trim(),
                    phone = phone?.trim()?.takeIf { it.isNotEmpty() },
                    bankAccount = bankAccount?.trim()?.takeIf { it.isNotEmpty() },
                    bankName = bankName?.trim()?.takeIf { it.isNotEmpty() },
                    upiId = upiId?.trim()?.takeIf { it.isNotEmpty() },
                    createdAt = System.currentTimeMillis()
                )
            ).onFailure { err ->
                _uiState.update { it.copy(isLoading = false, errorMessage = err.message ?: "Failed to add master") }
                return@launch
            }
            refreshAll()
        }
    }

    fun updateMaster(id: Long, name: String, phone: String? = null, bankAccount: String?, bankName: String?, upiId: String? = null) {
        viewModelScope.launch {
            _uiState.update { it.copy(isLoading = true, errorMessage = null) }
            repository.updateMaster(
                id = id,
                update = MasterAccountUpdate(
                    name = name.trim(),
                    phone = phone?.trim()?.takeIf { it.isNotEmpty() },
                    bankAccount = bankAccount?.trim()?.takeIf { it.isNotEmpty() },
                    bankName = bankName?.trim()?.takeIf { it.isNotEmpty() },
                    upiId = upiId?.trim()?.takeIf { it.isNotEmpty() }
                )
            ).onFailure { err ->
                _uiState.update { it.copy(isLoading = false, errorMessage = err.message ?: "Failed to update master") }
                return@launch
            }
            refreshAll()
        }
    }

    fun deleteMaster(id: Long) {
        viewModelScope.launch {
            _uiState.update { it.copy(isLoading = true, errorMessage = null) }
            repository.deleteMaster(id).onFailure { err ->
                _uiState.update { it.copy(isLoading = false, errorMessage = err.message ?: "Failed to delete master") }
                return@launch
            }
            if (_uiState.value.selectedMasterId == id) {
                _uiState.update { it.copy(selectedMasterId = null, selectedPersonId = null) }
            }
            refreshAll()
        }
    }

    fun refreshAll() {
        val email = _uiState.value.currentUser?.email ?: return
        viewModelScope.launch {
            _uiState.update { it.copy(isLoading = true, errorMessage = null) }
            val mastersRes = repository.getMasters(email)
            val sourcesRes = repository.getSourcePersons(email)
            val targetsRes = repository.getTargetPersons(email)
            val txsRes = repository.getTransactions(email)
            val stocksRes = repository.getStockBalances(email)
            val investmentsRes = repository.getStockInvestments(email)

            val firstError = mastersRes.exceptionOrNull()
                ?: sourcesRes.exceptionOrNull()
                ?: targetsRes.exceptionOrNull()
                ?: txsRes.exceptionOrNull()
                ?: stocksRes.exceptionOrNull()
                ?: investmentsRes.exceptionOrNull()

            val masters = mastersRes.getOrElse { emptyList() }
            val sources = sourcesRes.getOrElse { emptyList() }
            val targets = targetsRes.getOrElse { emptyList() }
            val txs = txsRes.getOrElse { emptyList() }
            val stocks = stocksRes.getOrElse { emptyList() }
            val investments = investmentsRes.getOrElse { emptyList() }

            val countedStatuses = setOf("MANUAL", "CLIENT_SUCCESS_UNVERIFIED", "VERIFIED", "SUBMITTED")
            val summaries = sources.map { person ->
                val personTxs = txs.filter { it.sourcePersonId == person.id && it.paymentStatus in countedStatuses }
                val received = personTxs.filter { it.type == "RECEIVED" }.sumOf { it.amount }
                val sent = personTxs.filter { it.type == "SENT" }.sumOf { it.amount }
                SourcePersonSummary(
                    person = person,
                    totalReceived = received,
                    totalSent = sent,
                    currentBalance = received - sent
                )
            }
            val totalBalance = summaries.sumOf { it.currentBalance }
            val totalStock = stocks.sumOf { it.amount }
            val totalInvested = investments.sumOf { it.investedAmount }

            _uiState.update { state ->
                val validSelectedMaster = state.selectedMasterId?.takeIf { id -> masters.any { it.id == id } }
                    ?: masters.firstOrNull()?.id
                state.copy(
                    isLoading = false,
                    errorMessage = firstError?.message,
                    masters = masters,
                    selectedMasterId = validSelectedMaster,
                    sourcePersons = sources,
                    targetPersons = targets,
                    transactions = txs,
                    stockBalances = stocks,
                    stockInvestments = investments,
                    sourceSummaries = summaries,
                    totalMaintainedBalance = totalBalance,
                    totalStockBalance = totalStock,
                    totalInvestedBalance = totalInvested
                )
            }
        }
    }

    fun addSourcePerson(
        name: String,
        phone: String?,
        bankName: String? = null,
        accountNumber: String? = null,
        ifsc: String? = null,
        upiId: String? = null,
        notes: String? = null,
        masterId: Long? = _uiState.value.selectedMasterId
    ) {
        val email = _uiState.value.currentUser?.email ?: return
        viewModelScope.launch {
            _uiState.update { it.copy(isLoading = true, errorMessage = null) }
            repository.addSourcePerson(
                SourcePersonInsert(
                    ownerEmail = email,
                    masterId = masterId,
                    name = name.trim(),
                    phone = phone?.trim()?.takeIf { it.isNotEmpty() },
                    bankName = bankName?.trim()?.takeIf { it.isNotEmpty() },
                    accountNumber = accountNumber?.trim()?.takeIf { it.isNotEmpty() },
                    ifscOrRouting = ifsc?.trim()?.takeIf { it.isNotEmpty() },
                    upiId = upiId?.trim()?.takeIf { it.isNotEmpty() },
                    notes = notes?.trim()?.takeIf { it.isNotEmpty() },
                    createdAt = System.currentTimeMillis()
                )
            ).onFailure { err ->
                _uiState.update { it.copy(isLoading = false, errorMessage = err.message ?: "Failed to add person") }
                return@launch
            }
            refreshAll()
        }
    }

    fun updateSourcePerson(
        id: Long,
        name: String,
        phone: String?,
        bankName: String?,
        accountNumber: String?,
        ifsc: String?,
        upiId: String? = null,
        notes: String?
    ) {
        viewModelScope.launch {
            _uiState.update { it.copy(isLoading = true, errorMessage = null) }
            repository.updateSourcePerson(
                id = id,
                update = SourcePersonUpdate(
                    name = name.trim(),
                    phone = phone?.trim()?.takeIf { it.isNotEmpty() },
                    bankName = bankName?.trim()?.takeIf { it.isNotEmpty() },
                    accountNumber = accountNumber?.trim()?.takeIf { it.isNotEmpty() },
                    ifscOrRouting = ifsc?.trim()?.takeIf { it.isNotEmpty() },
                    upiId = upiId?.trim()?.takeIf { it.isNotEmpty() },
                    notes = notes?.trim()?.takeIf { it.isNotEmpty() }
                )
            ).onFailure { err ->
                _uiState.update { it.copy(isLoading = false, errorMessage = err.message ?: "Failed to update person") }
                return@launch
            }
            refreshAll()
        }
    }

    fun deleteSourcePerson(id: Long) {
        viewModelScope.launch {
            _uiState.update { it.copy(isLoading = true, errorMessage = null) }
            repository.deleteSourcePerson(id).onFailure { err ->
                _uiState.update { it.copy(isLoading = false, errorMessage = err.message ?: "Failed to delete person") }
                return@launch
            }
            refreshAll()
        }
    }

    fun addTargetPerson(name: String, bankName: String, accountNumber: String?, ifsc: String?) {
        val email = _uiState.value.currentUser?.email ?: return
        viewModelScope.launch {
            _uiState.update { it.copy(isLoading = true, errorMessage = null) }
            repository.addTargetPerson(
                TargetPersonInsert(
                    ownerEmail = email,
                    name = name.trim(),
                    bankName = bankName.trim(),
                    accountNumber = accountNumber?.trim()?.takeIf { it.isNotEmpty() },
                    ifscOrRouting = ifsc?.trim()?.takeIf { it.isNotEmpty() },
                    createdAt = System.currentTimeMillis()
                )
            ).onFailure { err ->
                _uiState.update { it.copy(isLoading = false, errorMessage = err.message ?: "Failed to add target person") }
                return@launch
            }
            refreshAll()
        }
    }

    fun recordTransaction(
        sourcePersonId: Long,
        targetPersonId: Long?,
        bankName: String?,
        type: String,
        amount: Double,
        note: String?,
        masterId: Long? = _uiState.value.selectedMasterId,
        txnRef: String? = null,
        paymentStatus: String = "MANUAL"
    ) {
        val email = _uiState.value.currentUser?.email ?: return
        val person = _uiState.value.sourcePersons.find { it.id == sourcePersonId }
        val previousBalance = _uiState.value.sourceSummaries
            .find { it.person.id == sourcePersonId }
            ?.currentBalance
            ?: _uiState.value.transactions
                .filter { it.sourcePersonId == sourcePersonId }
                .let { list ->
                    list.filter { it.type == "RECEIVED" }.sumOf { it.amount } -
                        list.filter { it.type == "SENT" }.sumOf { it.amount }
                }
        val isAdded = (type == "RECEIVED")
        val nextBalance = if (isAdded) previousBalance + amount else previousBalance - amount

        viewModelScope.launch {
            _uiState.update { it.copy(isLoading = true, errorMessage = null) }
            repository.addTransaction(
                BalanceTransactionInsert(
                    ownerEmail = email,
                    masterId = masterId,
                    sourcePersonId = sourcePersonId,
                    targetPersonId = targetPersonId,
                    bankName = bankName?.trim()?.takeIf { it.isNotEmpty() },
                    type = type,
                    amount = amount,
                    note = note?.trim()?.takeIf { it.isNotEmpty() },
                    txnRef = txnRef,
                    paymentStatus = paymentStatus,
                    createdAt = System.currentTimeMillis()
                )
            ).onFailure { err ->
                _uiState.update { it.copy(isLoading = false, errorMessage = err.message ?: "Failed to record transaction") }
                return@launch
            }
            refreshAll()
            if (person != null) {
                val notif = WhatsAppBalanceNotification(
                    personName = person.name,
                    phoneNumber = person.phone.orEmpty(),
                    isAdded = isAdded,
                    amount = amount,
                    previousBalance = previousBalance,
                    currentBalance = nextBalance,
                    note = note?.trim()?.takeIf { n -> n.isNotEmpty() },
                    viaSuperMoney = (paymentStatus != "MANUAL"),
                    txnRef = txnRef,
                    paymentStatus = paymentStatus
                )
                if (paymentStatus == "MANUAL") {
                    _uiState.update { it.copy(pendingWhatsAppNotification = notif) }
                } else if (paymentStatus == "PENDING_UPI" && !txnRef.isNullOrBlank()) {
                    pendingUpiNotifications[txnRef] = notif
                }
            }
        }
    }

    fun completeUpiTransaction(
        txnRef: String,
        paymentStatus: String,
        upiTxnId: String?,
        approvalRef: String?
    ) {
        viewModelScope.launch {
            _uiState.update { it.copy(isLoading = true) }
            repository.updateTransactionPaymentByRef(
                txnRef = txnRef,
                update = BalanceTransactionPaymentUpdate(
                    paymentStatus = paymentStatus,
                    upiTxnId = upiTxnId,
                    approvalRef = approvalRef
                )
            ).onFailure { err ->
                _uiState.update { it.copy(errorMessage = err.message ?: "Failed to update UPI payment status") }
            }
            refreshAll()
            val pending = pendingUpiNotifications.remove(txnRef)
            if (pending != null && (paymentStatus == "CLIENT_SUCCESS_UNVERIFIED" || paymentStatus == "SUBMITTED")) {
                _uiState.update {
                    it.copy(
                        pendingWhatsAppNotification = pending.copy(
                            viaSuperMoney = true,
                            txnRef = txnRef,
                            upiTxnId = upiTxnId,
                            paymentStatus = paymentStatus
                        )
                    )
                }
            }
        }
    }

    fun updateTransaction(
        id: Long,
        sourcePersonId: Long,
        targetPersonId: Long?,
        bankName: String?,
        type: String,
        amount: Double,
        note: String?
    ) {
        viewModelScope.launch {
            _uiState.update { it.copy(isLoading = true, errorMessage = null) }
            repository.updateTransaction(
                id = id,
                update = BalanceTransactionUpdate(
                    sourcePersonId = sourcePersonId,
                    targetPersonId = targetPersonId,
                    bankName = bankName?.trim()?.takeIf { it.isNotEmpty() },
                    type = type,
                    amount = amount,
                    note = note?.trim()?.takeIf { it.isNotEmpty() }
                )
            ).onFailure { err ->
                _uiState.update { it.copy(isLoading = false, errorMessage = err.message ?: "Failed to update transaction") }
                return@launch
            }
            refreshAll()
        }
    }

    fun deleteTransaction(id: Long) {
        viewModelScope.launch {
            _uiState.update { it.copy(isLoading = true, errorMessage = null) }
            repository.deleteTransaction(id).onFailure { err ->
                _uiState.update { it.copy(isLoading = false, errorMessage = err.message ?: "Failed to delete transaction") }
                return@launch
            }
            refreshAll()
        }
    }

    fun addStockBalance(personName: String, accountNumber: String, bankName: String, amount: Double) {
        val email = _uiState.value.currentUser?.email ?: return
        viewModelScope.launch {
            _uiState.update { it.copy(isLoading = true, errorMessage = null) }
            val now = System.currentTimeMillis()
            repository.addStockBalance(
                StockBalanceInsert(
                    ownerEmail = email,
                    personName = personName.trim(),
                    accountNumber = accountNumber.trim(),
                    bankName = bankName.trim(),
                    amount = amount,
                    createdAt = now,
                    updatedAt = now
                )
            ).onFailure { err ->
                _uiState.update { it.copy(isLoading = false, errorMessage = err.message ?: "Failed to add stock balance") }
                return@launch
            }
            refreshAll()
        }
    }

    fun updateStockBalance(id: Long, personName: String, accountNumber: String, bankName: String, amount: Double) {
        viewModelScope.launch {
            _uiState.update { it.copy(isLoading = true, errorMessage = null) }
            repository.updateStockBalance(
                id = id,
                update = StockBalanceUpdate(
                    personName = personName.trim(),
                    accountNumber = accountNumber.trim(),
                    bankName = bankName.trim(),
                    amount = amount,
                    updatedAt = System.currentTimeMillis()
                )
            ).onFailure { err ->
                _uiState.update { it.copy(isLoading = false, errorMessage = err.message ?: "Failed to update stock balance") }
                return@launch
            }
            refreshAll()
        }
    }

    fun deleteStockBalance(id: Long) {
        viewModelScope.launch {
            _uiState.update { it.copy(isLoading = true, errorMessage = null) }
            repository.deleteStockBalance(id).onFailure { err ->
                _uiState.update { it.copy(isLoading = false, errorMessage = err.message ?: "Failed to delete stock balance") }
                return@launch
            }
            refreshAll()
        }
    }

    fun addStockInvestment(
        investedForName: String,
        isSelfAmount: Boolean,
        sourcePersonId: Long?,
        sourceBankName: String?,
        investmentType: String,
        investmentTitle: String,
        investedAmount: Double,
        note: String?,
        masterId: Long? = _uiState.value.selectedMasterId
    ) {
        val email = _uiState.value.currentUser?.email ?: return
        viewModelScope.launch {
            _uiState.update { it.copy(isLoading = true, errorMessage = null) }
            val now = System.currentTimeMillis()

            repository.addStockInvestment(
                StockInvestmentInsert(
                    ownerEmail = email,
                    masterId = masterId,
                    stockBalanceId = null,
                    investedForName = investedForName.trim(),
                    isSelfAmount = isSelfAmount,
                    sourcePersonId = if (isSelfAmount) null else sourcePersonId,
                    sourceBankName = sourceBankName?.trim()?.takeIf { it.isNotEmpty() },
                    investmentType = investmentType,
                    investmentTitle = investmentTitle.trim(),
                    investedAmount = investedAmount,
                    note = note?.trim()?.takeIf { it.isNotEmpty() },
                    createdAt = now
                )
            ).onFailure { err ->
                _uiState.update { it.copy(isLoading = false, errorMessage = err.message ?: "Failed to add investment") }
                return@launch
            }

            // Deduct from selected Person's balance via SENT transaction when not Self Amount
            if (!isSelfAmount && sourcePersonId != null) {
                repository.addTransaction(
                    BalanceTransactionInsert(
                        ownerEmail = email,
                        masterId = masterId,
                        sourcePersonId = sourcePersonId,
                        targetPersonId = null,
                        bankName = sourceBankName?.trim()?.takeIf { it.isNotEmpty() },
                        type = "SENT",
                        amount = investedAmount,
                        note = "$investmentType: ${investmentTitle.trim()} (For ${investedForName.trim()})",
                        paymentStatus = "MANUAL",
                        createdAt = now
                    )
                ).onFailure { err ->
                    _uiState.update {
                        it.copy(
                            isLoading = false,
                            errorMessage = err.message ?: "Investment saved, but failed to deduct from person balance"
                        )
                    }
                    refreshAll()
                    return@launch
                }
            }
            refreshAll()
        }
    }

    fun deleteStockInvestment(id: Long) {
        viewModelScope.launch {
            _uiState.update { it.copy(isLoading = true, errorMessage = null) }
            repository.deleteStockInvestment(id).onFailure { err ->
                _uiState.update { it.copy(isLoading = false, errorMessage = err.message ?: "Failed to delete investment") }
                return@launch
            }
            refreshAll()
        }
    }

    fun updateStockInvestment(
        id: Long,
        investedForName: String,
        sourceBankName: String?,
        investmentType: String,
        investmentTitle: String,
        investedAmount: Double,
        note: String?
    ) {
        viewModelScope.launch {
            _uiState.update { it.copy(isLoading = true, errorMessage = null) }
            repository.updateStockInvestment(
                id = id,
                update = StockInvestmentUpdate(
                    investedForName = investedForName.trim().ifEmpty { "Self" },
                    sourceBankName = sourceBankName?.trim()?.takeIf { it.isNotEmpty() },
                    investmentType = investmentType,
                    investmentTitle = investmentTitle.trim().ifEmpty { investmentType },
                    investedAmount = investedAmount,
                    note = note?.trim()?.takeIf { it.isNotEmpty() }
                )
            ).onFailure { err ->
                _uiState.update { it.copy(isLoading = false, errorMessage = err.message ?: "Failed to update investment") }
                return@launch
            }
            refreshAll()
        }
    }

    fun sendAiPrompt(prompt: String, onReply: ((String) -> Unit)? = null) {
        if (prompt.isBlank()) return
        val state = _uiState.value
        val activeMaster = state.masters.find { it.id == state.selectedMasterId }
        val contextBuilder = StringBuilder().apply {
            appendLine("Signed-in User: ${state.currentUser?.displayName ?: "User"} (${state.currentUser?.email ?: ""})")
            appendLine("Selected Master: ${activeMaster?.name ?: "None"}")
            appendLine("Total Maintained Balance Across All Masters: ${state.totalMaintainedBalance}")
            appendLine("Total Invested in Stock/IPO: ${state.totalInvestedBalance}")
            appendLine()
            appendLine("Masters (${state.masters.size}):")
            state.masters.forEach { m ->
                val mPersons = state.sourceSummaries.filter { it.person.masterId == m.id }
                val mBal = mPersons.sumOf { it.currentBalance }
                appendLine("- Master '${m.name}' (ID=${m.id}, Bank=${m.bankName ?: "N/A"}, A/C=${m.bankAccount ?: "N/A"}): Balance=$mBal, Persons=${mPersons.size}")
            }
            appendLine()
            appendLine("Persons (${state.sourceSummaries.size}):")
            state.sourceSummaries.forEach { s ->
                val mName = state.masters.find { it.id == s.person.masterId }?.name ?: "Unassigned"
                appendLine("- ${s.person.name} [Master: $mName]: CurrentBalance=${s.currentBalance}, Added=${s.totalReceived}, Minus=${s.totalSent}, Bank=${s.person.bankName ?: "N/A"}")
            }
            appendLine()
            appendLine("Recent Transactions (showing up to 20 of ${state.transactions.size}):")
            state.transactions.take(20).forEach { tx ->
                val pName = state.sourcePersons.find { it.id == tx.sourcePersonId }?.name ?: "Person #${tx.sourcePersonId}"
                val action = if (tx.type == "RECEIVED") "ADDED" else "MINUS"
                appendLine("- $action ${tx.amount} for $pName (Bank: ${tx.bankName ?: "N/A"}, Note: ${tx.note ?: "None"})")
            }
            appendLine()
            appendLine("Stock & IPO Investments (${state.stockInvestments.size}):")
            state.stockInvestments.take(20).forEach { inv ->
                val mName = state.masters.find { it.id == inv.masterId }?.name ?: "General"
                val srcName = if (inv.isSelfAmount) "Self Amount" else (state.sourcePersons.find { it.id == inv.sourcePersonId }?.name ?: "Person")
                appendLine("- [${inv.investmentType}] ${inv.investmentTitle}: Amount=${inv.investedAmount}, InName=${inv.investedForName ?: "Self"}, Source=$srcName, Master=$mName")
            }
        }

        val history = state.aiMessages.drop(1).map {
            GroqMessage(role = if (it.isUser) "user" else "assistant", content = it.text)
        }

        _uiState.update {
            it.copy(
                aiMessages = it.aiMessages + AiChatMessage(isUser = true, text = prompt),
                isAiLoading = true
            )
        }

        val actionReply = tryExecuteChatbotAction(prompt, state)
        if (actionReply != null) {
            _uiState.update {
                it.copy(
                    aiMessages = it.aiMessages + AiChatMessage(isUser = false, text = actionReply),
                    isAiLoading = false
                )
            }
            onReply?.invoke(actionReply)
            return
        }

        viewModelScope.launch {
            val reply = groqAiService.askFinancialAssistant(prompt, contextBuilder.toString(), history)
                .getOrElse { "Error: ${it.message}" }
            _uiState.update {
                it.copy(
                    aiMessages = it.aiMessages + AiChatMessage(isUser = false, text = reply),
                    isAiLoading = false
                )
            }
            onReply?.invoke(reply)
        }
    }

    private fun tryExecuteChatbotAction(prompt: String, state: RnsUiState): String? {
        val lower = prompt.lowercase()
        val personsSorted = state.sourcePersons.sortedByDescending { it.name.length }

        fun findMentionedPerson(): SourcePerson? {
            return personsSorted.firstOrNull { p ->
                p.name.isNotBlank() && Regex("\\b${Regex.escape(p.name.lowercase())}\\b").containsMatchIn(lower)
            } ?: personsSorted.firstOrNull { p ->
                p.name.isNotBlank() && lower.contains(p.name.lowercase())
            }
        }

        // 1. Add or Minus amount via chat/voice
        val isAddCmd = Regex("\\b(add|credit|deposit|received)\\b").containsMatchIn(lower)
        val isMinusCmd = Regex("\\b(minus|subtract|deduct|debit|remove)\\b").containsMatchIn(lower)
        if (isAddCmd || isMinusCmd) {
            val amountMatch = Regex("(\\d+(?:\\.\\d{1,2})?)").find(prompt)
            val amount = amountMatch?.groupValues?.get(1)?.toDoubleOrNull()
            val person = findMentionedPerson()
            if (amount != null && amount > 0 && person != null) {
                val note = Regex("\\bnote\\s+(.+)$", RegexOption.IGNORE_CASE)
                    .find(prompt)?.groupValues?.get(1)?.trim()
                val prevBal = state.sourceSummaries.find { it.person.id == person.id }?.currentBalance ?: 0.0
                val nextBal = if (isAddCmd) prevBal + amount else prevBal - amount
                val type = if (isAddCmd) "RECEIVED" else "SENT"
                recordTransaction(
                    sourcePersonId = person.id,
                    targetPersonId = null,
                    bankName = person.bankName,
                    type = type,
                    amount = amount,
                    note = note,
                    masterId = person.masterId,
                    txnRef = null,
                    paymentStatus = "MANUAL"
                )
                val verb = if (isAddCmd) "added" else "subtracted"
                return "Done! I $verb ₹${"%.2f".format(amount)} for ${person.name}. Previous balance was ₹${"%.2f".format(prevBal)}, and current balance is ₹${"%.2f".format(nextBal)}. I have opened the WhatsApp notification popup for you."
            }
        }

        // 2. Send / Update Current Balance, Receipt, or History on WhatsApp via chat/voice
        val wantsWhatsApp = "whatsapp" in lower || "send" in lower || "share" in lower || "notify" in lower || "update" in lower
        val mentionsBalanceOrHistory = "balance" in lower || "history" in lower || "receipt" in lower || "statement" in lower || "transaction" in lower
        if (wantsWhatsApp && mentionsBalanceOrHistory) {
            val person = findMentionedPerson()
            if (person != null) {
                val summary = state.sourceSummaries.find { it.person.id == person.id }
                    ?: SourcePersonSummary(person = person, totalReceived = 0.0, totalSent = 0.0, currentBalance = 0.0)
                val personTxs = state.transactions.filter { it.sourcePersonId == person.id }
                _uiState.update {
                    it.copy(
                        pendingWhatsAppStatement = WhatsAppStatementRequest(
                            summary = summary,
                            transactions = personTxs
                        )
                    )
                }
                return "Sure! I opened the WhatsApp balance and history options for ${person.name}. Their current balance is ₹${"%.2f".format(summary.currentBalance)}."
            }

            val master = state.masters.sortedByDescending { it.name.length }.firstOrNull { m ->
                m.name.isNotBlank() && lower.contains(m.name.lowercase())
            }
            if (master != null) {
                val mPersons = state.sourcePersons.filter { it.masterId == master.id }
                val mPersonIds = mPersons.map { it.id }.toSet()
                val mTxs = state.transactions.filter { it.masterId == master.id || it.sourcePersonId in mPersonIds }
                val added = mTxs.filter { it.type == "RECEIVED" }.sumOf { it.amount }
                val minus = mTxs.filter { it.type == "SENT" }.sumOf { it.amount }
                val mSummary = SourcePersonSummary(
                    person = SourcePerson(
                        id = -master.id,
                        ownerEmail = master.ownerEmail,
                        masterId = master.id,
                        name = "${master.name} (Master)",
                        phone = master.phone,
                        bankName = master.bankName,
                        accountNumber = master.bankAccount,
                        upiId = master.upiId
                    ),
                    totalReceived = added,
                    totalSent = minus,
                    currentBalance = added - minus
                )
                _uiState.update {
                    it.copy(
                        pendingWhatsAppStatement = WhatsAppStatementRequest(
                            summary = mSummary,
                            transactions = mTxs
                        )
                    )
                }
                return "Sure! I opened the WhatsApp account balance and history options for Master ${master.name}. Account balance is ₹${"%.2f".format(mSummary.currentBalance)}."
            }
        }

        return null
    }
}
