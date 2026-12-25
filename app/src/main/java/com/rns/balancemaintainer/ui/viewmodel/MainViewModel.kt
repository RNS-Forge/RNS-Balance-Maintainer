package com.rns.balancemaintainer.ui.viewmodel

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.rns.balancemaintainer.data.model.AppAccount
import com.rns.balancemaintainer.data.model.BalanceTransaction
import com.rns.balancemaintainer.data.model.SourcePerson
import com.rns.balancemaintainer.data.model.SourcePersonSummary
import com.rns.balancemaintainer.data.model.TargetPerson
import com.rns.balancemaintainer.data.remote.GroqAiService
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
    val isLoading: Boolean = false,
    val errorMessage: String? = null,
    val sourcePersons: List<SourcePerson> = emptyList(),
    val targetPersons: List<TargetPerson> = emptyList(),
    val transactions: List<BalanceTransaction> = emptyList(),
    val sourceSummaries: List<SourcePersonSummary> = emptyList(),
    val totalMaintainedBalance: Double = 0.0,
    val aiMessages: List<AiChatMessage> = listOf(
        AiChatMessage(
            isUser = false,
            text = "RNS AI Assistant ready. Ask about your maintained balances, source persons, or target bank transfers."
        )
    ),
    val isAiLoading: Boolean = false
)

@HiltViewModel
class MainViewModel @Inject constructor(
    private val repository: RnsRepository,
    private val groqAiService: GroqAiService
) : ViewModel() {

    private val _uiState = MutableStateFlow(RnsUiState())
    val uiState: StateFlow<RnsUiState> = _uiState.asStateFlow()

    fun clearError() {
        _uiState.update { it.copy(errorMessage = null) }
    }

    fun login(email: String, password: String) {
        viewModelScope.launch {
            _uiState.update { it.copy(isLoading = true, errorMessage = null) }
            repository.login(email, password)
                .onSuccess { account ->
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
                    _uiState.update { it.copy(currentUser = account, isLoading = false) }
                    refreshAll()
                }
                .onFailure { err ->
                    _uiState.update { it.copy(isLoading = false, errorMessage = err.message ?: "Registration failed") }
                }
        }
    }

    fun logout() {
        _uiState.value = RnsUiState()
    }

    fun refreshAll() {
        val email = _uiState.value.currentUser?.email ?: return
        viewModelScope.launch {
            _uiState.update { it.copy(isLoading = true, errorMessage = null) }
            val sources = repository.getSourcePersons(email).getOrElse { emptyList() }
            val targets = repository.getTargetPersons(email).getOrElse { emptyList() }
            val txs = repository.getTransactions(email).getOrElse { emptyList() }

            val summaries = sources.map { person ->
                val personTxs = txs.filter { it.sourcePersonId == person.id }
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

            _uiState.update {
                it.copy(
                    isLoading = false,
                    sourcePersons = sources,
                    targetPersons = targets,
                    transactions = txs,
                    sourceSummaries = summaries,
                    totalMaintainedBalance = totalBalance
                )
            }
        }
    }

    fun addSourcePerson(name: String, phone: String?, notes: String?) {
        val email = _uiState.value.currentUser?.email ?: return
        viewModelScope.launch {
            _uiState.update { it.copy(isLoading = true) }
            repository.addSourcePerson(
                SourcePerson(
                    ownerEmail = email,
                    name = name.trim(),
                    phone = phone?.trim()?.takeIf { it.isNotEmpty() },
                    notes = notes?.trim()?.takeIf { it.isNotEmpty() }
                )
            ).onFailure { err ->
                _uiState.update { it.copy(errorMessage = err.message) }
            }
            refreshAll()
        }
    }

    fun addTargetPerson(name: String, bankName: String, accountNumber: String?, ifsc: String?) {
        val email = _uiState.value.currentUser?.email ?: return
        viewModelScope.launch {
            _uiState.update { it.copy(isLoading = true) }
            repository.addTargetPerson(
                TargetPerson(
                    ownerEmail = email,
                    name = name.trim(),
                    bankName = bankName.trim(),
                    accountNumber = accountNumber?.trim()?.takeIf { it.isNotEmpty() },
                    ifscOrRouting = ifsc?.trim()?.takeIf { it.isNotEmpty() }
                )
            ).onFailure { err ->
                _uiState.update { it.copy(errorMessage = err.message) }
            }
            refreshAll()
        }
    }

    fun recordTransaction(
        sourcePersonId: Long,
        targetPersonId: Long?,
        type: String,
        amount: Double,
        note: String?
    ) {
        val email = _uiState.value.currentUser?.email ?: return
        viewModelScope.launch {
            _uiState.update { it.copy(isLoading = true) }
            repository.addTransaction(
                BalanceTransaction(
                    ownerEmail = email,
                    sourcePersonId = sourcePersonId,
                    targetPersonId = targetPersonId,
                    type = type,
                    amount = amount,
                    note = note?.trim()?.takeIf { it.isNotEmpty() }
                )
            ).onFailure { err ->
                _uiState.update { it.copy(errorMessage = err.message) }
            }
            refreshAll()
        }
    }

    fun sendAiPrompt(prompt: String) {
        if (prompt.isBlank()) return
        val state = _uiState.value
        val contextBuilder = StringBuilder().apply {
            appendLine("Total Maintained Balance: ${state.totalMaintainedBalance}")
            appendLine("Source Persons (${state.sourceSummaries.size}):")
            state.sourceSummaries.forEach {
                appendLine("- ${it.person.name}: Balance=${it.currentBalance}, Received=${it.totalReceived}, Sent=${it.totalSent}")
            }
            appendLine("Target Persons & Banks (${state.targetPersons.size}):")
            state.targetPersons.forEach {
                appendLine("- ${it.name} (${it.bankName})")
            }
        }

        _uiState.update {
            it.copy(
                aiMessages = it.aiMessages + AiChatMessage(isUser = true, text = prompt),
                isAiLoading = true
            )
        }

        viewModelScope.launch {
            val reply = groqAiService.askFinancialAssistant(prompt, contextBuilder.toString())
                .getOrElse { "Error: ${it.message}" }
            _uiState.update {
                it.copy(
                    aiMessages = it.aiMessages + AiChatMessage(isUser = false, text = reply),
                    isAiLoading = false
                )
            }
        }
    }
}
