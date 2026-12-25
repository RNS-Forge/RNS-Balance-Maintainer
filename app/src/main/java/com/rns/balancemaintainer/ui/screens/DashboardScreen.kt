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
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.rns.balancemaintainer.data.model.SourcePerson
import com.rns.balancemaintainer.data.model.TargetPerson
import com.rns.balancemaintainer.ui.theme.*
import com.rns.balancemaintainer.ui.viewmodel.RnsUiState
import java.text.NumberFormat
import java.util.Locale

@Composable
fun DashboardScreen(
    uiState: RnsUiState,
    onRecordTransaction: (sourceId: Long, targetId: Long?, type: String, amount: Double, note: String?) -> Unit
) {
    val currency = remember { NumberFormat.getCurrencyInstance(Locale("en", "IN")) }
    var showReceiveDialog by remember { mutableStateOf(false) }
    var showSendDialog by remember { mutableStateOf(false) }

    val totalReceived = remember(uiState.sourceSummaries) { uiState.sourceSummaries.sumOf { it.totalReceived } }
    val totalSent = remember(uiState.sourceSummaries) { uiState.sourceSummaries.sumOf { it.totalSent } }

    LazyColumn(
        modifier = Modifier
            .fillMaxSize()
            .background(OffWhiteSurface)
            .padding(16.dp),
        verticalArrangement = Arrangement.spacedBy(16.dp)
    ) {
        // Executive 2x2 KPI Grid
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
                        title = "SOURCE PERSONS",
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
                        title = "TOTAL RECEIVED",
                        value = currency.format(totalReceived),
                        containerColor = PureWhite,
                        titleColor = MutedSlate,
                        valueColor = SuccessGreen,
                        modifier = Modifier.weight(1f)
                    )
                    KpiCard(
                        title = "TOTAL SENT",
                        value = currency.format(totalSent),
                        containerColor = PureWhite,
                        titleColor = MutedSlate,
                        valueColor = RoyalBlue,
                        modifier = Modifier.weight(1f)
                    )
                }
            }
        }

        // Quick Actions
        item {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                Button(
                    onClick = { showReceiveDialog = true },
                    enabled = uiState.sourcePersons.isNotEmpty(),
                    colors = ButtonDefaults.buttonColors(containerColor = PureWhite, contentColor = RoyalBlue),
                    border = BorderStroke(1.dp, RoyalBlue),
                    shape = RoundedCornerShape(10.dp),
                    modifier = Modifier.weight(1f).height(46.dp)
                ) {
                    Icon(Icons.Default.ArrowDownward, contentDescription = null, modifier = Modifier.size(18.dp))
                    Spacer(modifier = Modifier.width(6.dp))
                    Text("Receive", fontWeight = FontWeight.SemiBold)
                }
                Button(
                    onClick = { showSendDialog = true },
                    enabled = uiState.sourcePersons.isNotEmpty() && uiState.targetPersons.isNotEmpty(),
                    colors = ButtonDefaults.buttonColors(containerColor = RoyalBlue, contentColor = PureWhite),
                    shape = RoundedCornerShape(10.dp),
                    modifier = Modifier.weight(1f).height(46.dp)
                ) {
                    Icon(Icons.Default.ArrowUpward, contentDescription = null, modifier = Modifier.size(18.dp))
                    Spacer(modifier = Modifier.width(6.dp))
                    Text("Send to Target", fontWeight = FontWeight.SemiBold)
                }
            }
        }

        // Horizontal Source Person Cards
        item {
            Text(
                text = "Source Person Balances",
                fontSize = 16.sp,
                fontWeight = FontWeight.Bold,
                color = DeepNavy
            )
        }

        item {
            if (uiState.sourceSummaries.isEmpty()) {
                Card(
                    colors = CardDefaults.cardColors(containerColor = PureWhite),
                    border = BorderStroke(1.dp, BorderSlate),
                    shape = RoundedCornerShape(12.dp),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Text(
                        text = "No source persons added yet. Open the sidebar to add a Source Person.",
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
                    items(uiState.sourceSummaries) { summary ->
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

        // Recent Transactions
        item {
            Text(
                text = "Recent Transactions",
                fontSize = 16.sp,
                fontWeight = FontWeight.Bold,
                color = DeepNavy
            )
        }

        items(uiState.transactions.take(15)) { tx ->
            val sourceName = uiState.sourcePersons.find { it.id == tx.sourcePersonId }?.name ?: "Source #${tx.sourcePersonId}"
            val target = uiState.targetPersons.find { it.id == tx.targetPersonId }
            val subtitle = if (tx.type == "SENT" && target != null) {
                "To ${target.name} (${target.bankName})"
            } else {
                tx.note ?: "Balance entry"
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

    if (showReceiveDialog) {
        TransactionDialog(
            title = "Receive from Source Person",
            sourcePersons = uiState.sourcePersons,
            targetPersons = emptyList(),
            requireTarget = false,
            onDismiss = { showReceiveDialog = false },
            onConfirm = { sourceId, _, amount, note ->
                onRecordTransaction(sourceId, null, "RECEIVED", amount, note)
                showReceiveDialog = false
            }
        )
    }

    if (showSendDialog) {
        TransactionDialog(
            title = "Send to Target Person / Bank",
            sourcePersons = uiState.sourcePersons,
            targetPersons = uiState.targetPersons,
            requireTarget = true,
            onDismiss = { showSendDialog = false },
            onConfirm = { sourceId, targetId, amount, note ->
                onRecordTransaction(sourceId, targetId, "SENT", amount, note)
                showSendDialog = false
            }
        )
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
private fun TransactionDialog(
    title: String,
    sourcePersons: List<SourcePerson>,
    targetPersons: List<TargetPerson>,
    requireTarget: Boolean,
    onDismiss: () -> Unit,
    onConfirm: (Long, Long?, Double, String?) -> Unit
) {
    var selectedSource by remember { mutableStateOf(sourcePersons.firstOrNull()) }
    var selectedTarget by remember { mutableStateOf(targetPersons.firstOrNull()) }
    var amountText by remember { mutableStateOf("") }
    var noteText by remember { mutableStateOf("") }
    var sourceExpanded by remember { mutableStateOf(false) }
    var targetExpanded by remember { mutableStateOf(false) }

    AlertDialog(
        onDismissRequest = onDismiss,
        containerColor = PureWhite,
        title = { Text(title, fontWeight = FontWeight.Bold, color = DeepNavy, fontSize = 17.sp) },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                ExposedDropdownMenuBox(
                    expanded = sourceExpanded,
                    onExpandedChange = { sourceExpanded = it }
                ) {
                    OutlinedTextField(
                        value = selectedSource?.name ?: "Select Source Person",
                        onValueChange = {},
                        readOnly = true,
                        label = { Text("Source Person") },
                        trailingIcon = { ExposedDropdownMenuDefaults.TrailingIcon(expanded = sourceExpanded) },
                        modifier = Modifier.menuAnchor().fillMaxWidth()
                    )
                    ExposedDropdownMenu(
                        expanded = sourceExpanded,
                        onDismissRequest = { sourceExpanded = false }
                    ) {
                        sourcePersons.forEach { person ->
                            DropdownMenuItem(
                                text = { Text(person.name) },
                                onClick = {
                                    selectedSource = person
                                    sourceExpanded = false
                                }
                            )
                        }
                    }
                }

                if (requireTarget) {
                    ExposedDropdownMenuBox(
                        expanded = targetExpanded,
                        onExpandedChange = { targetExpanded = it }
                    ) {
                        OutlinedTextField(
                            value = selectedTarget?.let { "${it.name} (${it.bankName})" } ?: "Select Target Person",
                            onValueChange = {},
                            readOnly = true,
                            label = { Text("Target Person & Bank") },
                            trailingIcon = { ExposedDropdownMenuDefaults.TrailingIcon(expanded = targetExpanded) },
                            modifier = Modifier.menuAnchor().fillMaxWidth()
                        )
                        ExposedDropdownMenu(
                            expanded = targetExpanded,
                            onDismissRequest = { targetExpanded = false }
                        ) {
                            targetPersons.forEach { target ->
                                DropdownMenuItem(
                                    text = { Text("${target.name} (${target.bankName})") },
                                    onClick = {
                                        selectedTarget = target
                                        targetExpanded = false
                                    }
                                )
                            }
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
                        onConfirm(src.id, selectedTarget?.id, amount, noteText)
                    }
                },
                enabled = selectedSource != null && (!requireTarget || selectedTarget != null) && (amount != null && amount > 0),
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
