package com.rns.balancemaintainer.ui.screens

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.AccountBalance
import androidx.compose.material.icons.filled.ArrowDownward
import androidx.compose.material.icons.filled.ArrowUpward
import androidx.compose.material.icons.filled.Person
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.rns.balancemaintainer.data.model.SourcePerson
import com.rns.balancemaintainer.ui.components.MascotMood
import com.rns.balancemaintainer.ui.components.RnsAmbientBackground
import com.rns.balancemaintainer.ui.components.RnsRingAnimatedMascot
import com.rns.balancemaintainer.ui.components.isNightSleepTime
import com.rns.balancemaintainer.data.model.TargetPerson
import com.rns.balancemaintainer.ui.theme.*
import com.rns.balancemaintainer.ui.viewmodel.RnsUiState
import java.text.NumberFormat
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

fun formatTxDateTime(epochMillis: Long): String {
    if (epochMillis <= 0L) return ""
    return SimpleDateFormat("dd MMM yyyy, hh:mm a", Locale.getDefault()).format(Date(epochMillis))
}

@Composable
fun DashboardScreen(
    uiState: RnsUiState,
    addTrigger: Int = 0,
    onOpenMaster: (Long) -> Unit = {},
    onRecordTransaction: (sourceId: Long, targetId: Long?, bankName: String?, type: String, amount: Double, note: String?) -> Unit
) {
    val currency = remember { NumberFormat.getCurrencyInstance(Locale("en", "IN")) }

    val totalReceived = remember(uiState.sourceSummaries) { uiState.sourceSummaries.sumOf { it.totalReceived } }
    val totalSent = remember(uiState.sourceSummaries) { uiState.sourceSummaries.sumOf { it.totalSent } }
    val prefs = uiState.dashboardPrefs
    val visibleSummaries = remember(uiState.sourceSummaries, prefs.hiddenPersonIds) {
        uiState.sourceSummaries.filter { it.person.id !in prefs.hiddenPersonIds }
    }

    RnsAmbientBackground {
        LazyColumn(
            modifier = Modifier
                .fillMaxSize()
                .padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(16.dp)
        ) {
            // Gradient Hero Banner with Cartoon Banker Mascot
            item {
                Card(
                    shape = RoundedCornerShape(18.dp),
                    colors = CardDefaults.cardColors(containerColor = Color.Transparent),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .background(
                                Brush.linearGradient(
                                    colors = listOf(RoyalBlue, AccentBlue, Color(0xFF1E3A8A))
                                )
                            )
                            .padding(18.dp)
                    ) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.SpaceBetween
                        ) {
                            Column(modifier = Modifier.weight(1f)) {
                                Text(
                                    text = "RNS EXECUTIVE LEDGER",
                                    color = PureWhite.copy(alpha = 0.8f),
                                    fontSize = 11.sp,
                                    fontWeight = FontWeight.SemiBold,
                                    letterSpacing = 1.sp
                                )
                                Spacer(modifier = Modifier.height(6.dp))
                                Text(
                                    text = currency.format(uiState.totalMaintainedBalance),
                                    color = PureWhite,
                                    fontSize = 28.sp,
                                    fontWeight = FontWeight.Bold
                                )
                                Spacer(modifier = Modifier.height(4.dp))
                                Text(
                                    text = "${uiState.masters.size} Master(s)  |  ${uiState.sourcePersons.size} Person(s)",
                                    color = PureWhite.copy(alpha = 0.88f),
                                    fontSize = 12.sp
                                )
                            }
                            val heroMood = when {
                                uiState.isLoading -> MascotMood.THINKING
                                uiState.errorMessage != null -> MascotMood.ALERT
                                isNightSleepTime() -> MascotMood.SLEEP
                                else -> MascotMood.HAPPY
                            }
                            RnsRingAnimatedMascot(
                                mood = heroMood,
                                sizeDp = 94.dp
                            )
                        }
                    }
                }
            }

            // Executive 2x2 KPI Grid
        if (prefs.showKpiGrid) {
            item {
                Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        KpiCard(
                            title = "MAINTAINED BALANCE",
                            value = currency.format(uiState.totalMaintainedBalance),
                            containerColor = RoyalBlue,
                            titleColor = PureWhite.copy(alpha = 0.8f),
                            valueColor = PureWhite,
                            modifier = Modifier.weight(1f)
                        )
                        KpiCard(
                            title = "PERSONS",
                            value = "${uiState.sourcePersons.size} Active",
                            containerColor = PureWhite,
                            titleColor = MutedSlate,
                            valueColor = DeepNavy,
                            modifier = Modifier.weight(1f)
                        )
                    }
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        KpiCard(
                            title = "TOTAL ADDED",
                            value = currency.format(totalReceived),
                            containerColor = PureWhite,
                            titleColor = MutedSlate,
                            valueColor = SuccessGreen,
                            modifier = Modifier.weight(1f)
                        )
                        KpiCard(
                            title = "TOTAL MINUS",
                            value = currency.format(totalSent),
                            containerColor = PureWhite,
                            titleColor = MutedSlate,
                            valueColor = RoyalBlue,
                            modifier = Modifier.weight(1f)
                        )
                    }
                }
            }
        }

        // Masters Overview
        if (uiState.masters.isNotEmpty()) {
            item {
                Text(
                    text = "Masters Overview",
                    fontSize = 16.sp,
                    fontWeight = FontWeight.Bold,
                    color = DeepNavy
                )
            }
            item {
                LazyRow(
                    horizontalArrangement = Arrangement.spacedBy(12.dp),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    items(uiState.masters) { master ->
                        val masterPersonIds = uiState.sourcePersons
                            .filter { it.masterId == master.id }
                            .map { it.id }
                            .toSet()
                        val masterBal = uiState.sourceSummaries
                            .filter { it.person.id in masterPersonIds }
                            .sumOf { it.currentBalance }
                        Card(
                            onClick = { onOpenMaster(master.id) },
                            colors = CardDefaults.cardColors(containerColor = PureWhite),
                            border = BorderStroke(1.dp, RoyalBlue.copy(alpha = 0.4f)),
                            shape = RoundedCornerShape(12.dp),
                            modifier = Modifier.width(200.dp)
                        ) {
                            Column(modifier = Modifier.padding(14.dp)) {
                                Text(
                                    text = master.name,
                                    fontWeight = FontWeight.Bold,
                                    fontSize = 15.sp,
                                    color = DeepNavy,
                                    maxLines = 1
                                )
                                if (!master.bankName.isNullOrBlank()) {
                                    Text(
                                        text = master.bankName,
                                        fontSize = 12.sp,
                                        color = RoyalBlue,
                                        maxLines = 1
                                    )
                                }
                                Spacer(modifier = Modifier.height(8.dp))
                                Text(
                                    text = currency.format(masterBal),
                                    fontWeight = FontWeight.Bold,
                                    fontSize = 18.sp,
                                    color = if (masterBal >= 0) RoyalBlue else ErrorRed
                                )
                                Text(
                                    text = "${masterPersonIds.size} Person(s)",
                                    fontSize = 11.sp,
                                    color = MutedSlate
                                )
                            }
                        }
                    }
                }
            }
        }

        // Horizontal Person Balances
        if (prefs.showPersonBalances) {
            item {
                Text(
                    text = "Person Balances",
                    fontSize = 16.sp,
                    fontWeight = FontWeight.Bold,
                    color = DeepNavy
                )
            }

            item {
                if (visibleSummaries.isEmpty()) {
                    Card(
                        colors = CardDefaults.cardColors(containerColor = PureWhite),
                        border = BorderStroke(1.dp, BorderSlate),
                        shape = RoundedCornerShape(12.dp),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Text(
                            text = if (uiState.sourcePersons.isEmpty()) {
                                "No persons added yet. Open the sidebar -> Persons to add a Person."
                            } else {
                                "All person balances are hidden in Settings -> Dashboard Customization."
                            },
                            color = MutedSlate,
                            fontSize = 13.sp,
                            modifier = Modifier.padding(16.dp)
                        )
                    }
                } else {
                    LazyRow(
                        horizontalArrangement = Arrangement.spacedBy(12.dp),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        items(visibleSummaries) { summary ->
                            Card(
                                colors = CardDefaults.cardColors(containerColor = PureWhite),
                                border = BorderStroke(1.dp, BorderSlate),
                                shape = RoundedCornerShape(12.dp),
                                modifier = Modifier.width(200.dp)
                            ) {
                                Column(modifier = Modifier.padding(14.dp)) {
                                    Row(verticalAlignment = Alignment.CenterVertically) {
                                        Surface(
                                            color = LightBlueTint,
                                            shape = RoundedCornerShape(8.dp),
                                            modifier = Modifier.size(32.dp)
                                        ) {
                                            Box(contentAlignment = Alignment.Center) {
                                                Icon(Icons.Default.Person, contentDescription = null, tint = RoyalBlue, modifier = Modifier.size(18.dp))
                                            }
                                        }
                                        Spacer(modifier = Modifier.width(8.dp))
                                        Text(
                                            text = summary.person.name,
                                            fontWeight = FontWeight.SemiBold,
                                            fontSize = 14.sp,
                                            color = DeepNavy,
                                            maxLines = 1
                                        )
                                    }
                                    Spacer(modifier = Modifier.height(10.dp))
                                    Text(
                                        text = currency.format(summary.currentBalance),
                                        fontWeight = FontWeight.Bold,
                                        fontSize = 18.sp,
                                        color = if (summary.currentBalance >= 0) RoyalBlue else ErrorRed
                                    )
                                    Spacer(modifier = Modifier.height(4.dp))
                                    Text(
                                        text = "In: ${currency.format(summary.totalReceived)}",
                                        fontSize = 11.sp,
                                        color = MutedSlate
                                    )
                                    Text(
                                        text = "Out: ${currency.format(summary.totalSent)}",
                                        fontSize = 11.sp,
                                        color = MutedSlate
                                    )
                                }
                            }
                        }
                    }
                }
            }
        }

        // Recent Transactions
        if (prefs.showRecentTransactions) {
            item {
                Text(
                    text = "Recent Transactions",
                    fontSize = 16.sp,
                    fontWeight = FontWeight.Bold,
                    color = DeepNavy
                )
            }

            items(uiState.transactions.take(15)) { tx ->
                val sourceName = uiState.sourcePersons.find { it.id == tx.sourcePersonId }?.name ?: "Person #${tx.sourcePersonId}"
                val targetName = uiState.sourcePersons.find { it.id == tx.targetPersonId }?.name
                    ?: uiState.targetPersons.find { it.id == tx.targetPersonId }?.name
                val bankLabel = tx.bankName?.takeIf { it.isNotBlank() }
                val subtitle = buildString {
                    if (targetName != null) append("To $targetName")
                    if (!bankLabel.isNullOrBlank()) {
                        if (isNotEmpty()) append(" | ")
                        append("Bank: $bankLabel")
                    }
                    if (!tx.note.isNullOrBlank()) {
                        if (isNotEmpty()) append(" | ")
                        append(tx.note)
                    }
                    if (isEmpty()) append("Balance entry")
                }

                Card(
                    colors = CardDefaults.cardColors(containerColor = PureWhite),
                    border = BorderStroke(1.dp, BorderSlate),
                    shape = RoundedCornerShape(10.dp),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Row(
                        modifier = Modifier.padding(14.dp).fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.weight(1f)) {
                            Icon(
                                imageVector = if (tx.type == "RECEIVED") Icons.Default.ArrowDownward else Icons.Default.AccountBalance,
                                contentDescription = null,
                                tint = if (tx.type == "RECEIVED") SuccessGreen else RoyalBlue,
                                modifier = Modifier.size(20.dp)
                            )
                            Spacer(modifier = Modifier.width(10.dp))
                            Column {
                                Text(text = sourceName, fontWeight = FontWeight.SemiBold, fontSize = 14.sp, color = DeepNavy)
                                Text(text = subtitle, fontSize = 12.sp, color = MutedSlate)
                                val dateStr = formatTxDateTime(tx.createdAt)
                                if (dateStr.isNotEmpty()) {
                                    Text(text = dateStr, fontSize = 11.sp, color = MutedSlate)
                                }
                            }
                        }
                        Text(
                            text = (if (tx.type == "RECEIVED") "+ " else "- ") + currency.format(tx.amount),
                            fontWeight = FontWeight.Bold,
                            fontSize = 14.sp,
                            color = if (tx.type == "RECEIVED") SuccessGreen else DeepNavy
                        )
                    }
                }
            }
        }
    }
    }
}

@Composable
private fun KpiCard(
    title: String,
    value: String,
    containerColor: Color,
    titleColor: Color,
    valueColor: Color,
    modifier: Modifier = Modifier
) {
    Card(
        colors = CardDefaults.cardColors(containerColor = containerColor),
        border = if (containerColor == PureWhite) BorderStroke(1.dp, BorderSlate) else null,
        shape = RoundedCornerShape(12.dp),
        modifier = modifier
    ) {
        Column(modifier = Modifier.padding(14.dp)) {
            Text(
                text = title,
                color = titleColor,
                fontSize = 10.sp,
                fontWeight = FontWeight.SemiBold,
                letterSpacing = 0.8.sp
            )
            Spacer(modifier = Modifier.height(6.dp))
            Text(
                text = value,
                color = valueColor,
                fontSize = 18.sp,
                fontWeight = FontWeight.Bold,
                maxLines = 1
            )
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun TransactionDialog(
    title: String,
    sourcePersons: List<SourcePerson>,
    targetPersons: List<SourcePerson>,
    availableBanks: List<String>,
    requireTarget: Boolean,
    initialSourceId: Long? = null,
    initialTargetId: Long? = null,
    initialBankName: String? = null,
    initialType: String = "RECEIVED",
    allowTypeSwitch: Boolean = false,
    initialAmount: Double? = null,
    initialNote: String? = null,
    onDismiss: () -> Unit,
    onConfirm: (Long, Long?, String?, String, Double, String?) -> Unit
) {
    var selectedType by remember(initialType) { mutableStateOf(initialType) }
    var selectedSource by remember(initialSourceId, sourcePersons) {
        mutableStateOf(
            initialSourceId?.let { id -> sourcePersons.find { it.id == id } } ?: sourcePersons.firstOrNull()
        )
    }
    var selectedTarget by remember(initialTargetId, targetPersons) {
        mutableStateOf(
            initialTargetId?.let { id -> targetPersons.find { it.id == id } }
                ?: if (requireTarget) targetPersons.firstOrNull() else null
        )
    }
    var selectedBank by remember(initialBankName, selectedSource) {
        mutableStateOf(
            initialBankName
                ?: selectedSource?.bankName?.takeIf { it.isNotBlank() }
                ?: availableBanks.firstOrNull()
                ?: ""
        )
    }
    var amountText by remember(initialAmount) { mutableStateOf(initialAmount?.toString() ?: "") }
    var noteText by remember(initialNote) { mutableStateOf(initialNote ?: "") }
    var sourceExpanded by remember { mutableStateOf(false) }
    var targetExpanded by remember { mutableStateOf(false) }
    var bankExpanded by remember { mutableStateOf(false) }

    AlertDialog(
        onDismissRequest = onDismiss,
        containerColor = PureWhite,
        title = { Text(title, fontWeight = FontWeight.Bold, color = DeepNavy, fontSize = 17.sp) },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                if (allowTypeSwitch) {
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        listOf("RECEIVED", "SENT").forEach { typeOption ->
                            FilterChip(
                                selected = selectedType == typeOption,
                                onClick = { selectedType = typeOption },
                                label = { Text(typeOption, fontSize = 12.sp, fontWeight = FontWeight.SemiBold) },
                                colors = FilterChipDefaults.filterChipColors(
                                    selectedContainerColor = RoyalBlue,
                                    selectedLabelColor = PureWhite,
                                    containerColor = OffWhiteSurface,
                                    labelColor = DeepNavy
                                )
                            )
                        }
                    }
                }

                ExposedDropdownMenuBox(
                    expanded = sourceExpanded,
                    onExpandedChange = { sourceExpanded = it }
                ) {
                    OutlinedTextField(
                        value = selectedSource?.let {
                            if (!it.bankName.isNullOrBlank()) "${it.name} (${it.bankName})" else it.name
                        } ?: "Select From Person",
                        onValueChange = {},
                        readOnly = true,
                        label = { Text("From Person") },
                        trailingIcon = { ExposedDropdownMenuDefaults.TrailingIcon(expanded = sourceExpanded) },
                        modifier = Modifier.menuAnchor().fillMaxWidth()
                    )
                    ExposedDropdownMenu(
                        expanded = sourceExpanded,
                        onDismissRequest = { sourceExpanded = false }
                    ) {
                        sourcePersons.forEach { person ->
                            DropdownMenuItem(
                                text = {
                                    Text(
                                        if (!person.bankName.isNullOrBlank()) "${person.name} (${person.bankName})" else person.name
                                    )
                                },
                                onClick = {
                                    selectedSource = person
                                    if (!person.bankName.isNullOrBlank()) {
                                        selectedBank = person.bankName
                                    }
                                    sourceExpanded = false
                                }
                            )
                        }
                    }
                }

                if (targetPersons.isNotEmpty()) {
                    ExposedDropdownMenuBox(
                        expanded = targetExpanded,
                        onExpandedChange = { targetExpanded = it }
                    ) {
                        OutlinedTextField(
                            value = selectedTarget?.let {
                                if (!it.bankName.isNullOrBlank()) "${it.name} (${it.bankName})" else it.name
                            } ?: if (requireTarget) "Select To Person" else "None (Self / External)",
                            onValueChange = {},
                            readOnly = true,
                            label = { Text(if (requireTarget) "To Person" else "To Person (Optional)") },
                            trailingIcon = { ExposedDropdownMenuDefaults.TrailingIcon(expanded = targetExpanded) },
                            modifier = Modifier.menuAnchor().fillMaxWidth()
                        )
                        ExposedDropdownMenu(
                            expanded = targetExpanded,
                            onDismissRequest = { targetExpanded = false }
                        ) {
                            if (!requireTarget) {
                                DropdownMenuItem(
                                    text = { Text("None (Self / External)") },
                                    onClick = {
                                        selectedTarget = null
                                        targetExpanded = false
                                    }
                                )
                            }
                            targetPersons.forEach { target ->
                                DropdownMenuItem(
                                    text = {
                                        Text(
                                            if (!target.bankName.isNullOrBlank()) "${target.name} (${target.bankName})" else target.name
                                        )
                                    },
                                    onClick = {
                                        selectedTarget = target
                                        if (!target.bankName.isNullOrBlank()) {
                                            selectedBank = target.bankName
                                        }
                                        targetExpanded = false
                                    }
                                )
                            }
                        }
                    }
                }

                ExposedDropdownMenuBox(
                    expanded = bankExpanded,
                    onExpandedChange = { bankExpanded = it }
                ) {
                    OutlinedTextField(
                        value = selectedBank,
                        onValueChange = { selectedBank = it },
                        label = { Text("Bank Name (Optional)") },
                        trailingIcon = { ExposedDropdownMenuDefaults.TrailingIcon(expanded = bankExpanded) },
                        singleLine = true,
                        modifier = Modifier.menuAnchor().fillMaxWidth()
                    )
                    ExposedDropdownMenu(
                        expanded = bankExpanded,
                        onDismissRequest = { bankExpanded = false }
                    ) {
                        availableBanks.forEach { bank ->
                            DropdownMenuItem(
                                text = { Text(bank) },
                                onClick = {
                                    selectedBank = bank
                                    bankExpanded = false
                                }
                            )
                        }
                    }
                }

                OutlinedTextField(
                    value = amountText,
                    onValueChange = { amountText = it },
                    label = { Text("Amount") },
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )

                OutlinedTextField(
                    value = noteText,
                    onValueChange = { noteText = it },
                    label = { Text("Note (Optional)") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
            }
        },
        confirmButton = {
            val amount = amountText.toDoubleOrNull()
            Button(
                onClick = {
                    val src = selectedSource ?: return@Button
                    if (amount != null && amount > 0) {
                        onConfirm(
                            src.id,
                            selectedTarget?.id,
                            selectedBank.trim().ifEmpty { null },
                            selectedType,
                            amount,
                            noteText
                        )
                    }
                },
                enabled = selectedSource != null &&
                    (!requireTarget || selectedTarget != null) &&
                    (amount != null && amount > 0),
                colors = ButtonDefaults.buttonColors(containerColor = RoyalBlue)
            ) {
                Text("Confirm")
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) {
                Text("Cancel", color = MutedSlate)
            }
        }
    )
}
