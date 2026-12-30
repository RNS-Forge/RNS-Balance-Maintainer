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
    val isAiLoading: Boolean = false
)

@HiltViewModel
class MainViewModel @Inject constructor(
    private val repository: RnsRepository,
    private val groqAiService: GroqAiService,
    private val sessionManager: SessionManager
) : ViewModel() {

    private val _uiState = MutableStateFlow(RnsUiState())
    val uiState: StateFlow<RnsUiState> = _uiState.asStateFlow()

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

    fun addMaster(name: String, bankAccount: String?, bankName: String?, upiId: String? = null) {
        val email = _uiState.value.currentUser?.email ?: return
        viewModelScope.launch {
            _uiState.update { it.copy(isLoading = true, errorMessage = null) }
            repository.addMaster(
                MasterAccountInsert(
                    ownerEmail = email,
                    name = name.trim(),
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

    fun updateMaster(id: Long, name: String, bankAccount: String?, bankName: String?, upiId: String? = null) {
        viewModelScope.launch {
            _uiState.update { it.copy(isLoading = true, errorMessage = null) }
            repository.updateMaster(
                id = id,
                update = MasterAccountUpdate(
                    name = name.trim(),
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
}
