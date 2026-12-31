package com.rns.balancemaintainer.ui.screens

import android.content.Intent
import android.net.Uri
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.AccountBalance
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.ArrowBack
import androidx.compose.material.icons.filled.ArrowDownward
import androidx.compose.material.icons.filled.ArrowUpward
import androidx.compose.material.icons.filled.ChevronRight
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.Edit
import androidx.compose.material.icons.filled.Payment
import androidx.compose.material.icons.filled.Person
import androidx.compose.material.icons.filled.ReceiptLong
import androidx.compose.material.icons.filled.Remove
import androidx.compose.material.icons.filled.Send
import androidx.compose.material.icons.filled.TrendingUp
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.rns.balancemaintainer.data.model.BalanceTransaction
import com.rns.balancemaintainer.data.model.MasterAccount
import com.rns.balancemaintainer.data.model.SourcePerson
import com.rns.balancemaintainer.data.model.SourcePersonSummary
import com.rns.balancemaintainer.data.model.StockInvestment
import com.rns.balancemaintainer.edeath.EdeathAccessibilityService
import com.rns.balancemaintainer.ui.payment.ReceiptShareHelper
import com.rns.balancemaintainer.ui.payment.SuperMoneyPaymentHelper
import com.rns.balancemaintainer.ui.theme.*
import com.rns.balancemaintainer.ui.viewmodel.RnsUiState
import com.rns.balancemaintainer.ui.viewmodel.WhatsAppBalanceNotification
import java.text.NumberFormat
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

enum class MasterTab(val title: String) {
    PERSONS("Persons"),
    STOCK("Stock"),
    TRANSACTIONS("Transactions")
}

@Composable
fun MasterWorkspaceScreen(
    master: MasterAccount,
    uiState: RnsUiState,
    selectedTab: MasterTab,
    onSelectTab: (MasterTab) -> Unit,
    addTrigger: Int,
    onSelectPerson: (Long?) -> Unit,
    onUpdateMaster: (id: Long, name: String, phone: String?, bankAccount: String?, bankName: String?, upiId: String?) -> Unit,
    onDeleteMaster: (id: Long) -> Unit,
    onAddPerson: (name: String, phone: String?, bankName: String?, accountNumber: String?, ifsc: String?, upiId: String?, notes: String?, masterId: Long?) -> Unit,
    onUpdatePerson: (id: Long, name: String, phone: String?, bankName: String?, accountNumber: String?, ifsc: String?, upiId: String?, notes: String?) -> Unit,
    onDeletePerson: (id: Long) -> Unit,
    onRecordTransaction: (sourceId: Long, targetId: Long?, bankName: String?, type: String, amount: Double, note: String?, masterId: Long?, txnRef: String?, paymentStatus: String) -> Unit,
    onCompleteUpiTransaction: (txnRef: String, paymentStatus: String, upiTxnId: String?, approvalRef: String?) -> Unit,
    onUpdateTransaction: (id: Long, sourceId: Long, targetId: Long?, bankName: String?, type: String, amount: Double, note: String?) -> Unit,
    onDeleteTransaction: (id: Long) -> Unit,
    onAddInvestment: (investedForName: String, isSelfAmount: Boolean, sourcePersonId: Long?, sourceBankName: String?, investmentType: String, title: String, amount: Double, note: String?, masterId: Long?) -> Unit,
    onUpdateInvestment: (id: Long, investedForName: String, sourceBankName: String?, investmentType: String, title: String, amount: Double, note: String?) -> Unit,
    onDeleteInvestment: (id: Long) -> Unit
) {
    val masterPersons = remember(uiState.sourcePersons, master.id) {
        uiState.sourcePersons.filter { it.masterId == master.id }
    }
    val masterTransactions = remember(uiState.transactions, master.id, masterPersons) {
        val personIds = masterPersons.map { it.id }.toSet()
        uiState.transactions.filter { it.masterId == master.id || it.sourcePersonId in personIds }
    }
    val masterSummaries = remember(masterPersons, masterTransactions) {
        masterPersons.map { person ->
            val pTxs = masterTransactions.filter { it.sourcePersonId == person.id }
            val added = pTxs.filter { it.type == "RECEIVED" }.sumOf { it.amount }
            val minus = pTxs.filter { it.type == "SENT" }.sumOf { it.amount }
            SourcePersonSummary(
                person = person,
                totalReceived = added,
                totalSent = minus,
                currentBalance = added - minus
            )
        }
    }
    val masterInvestments = remember(uiState.stockInvestments, master.id) {
        uiState.stockInvestments.filter { it.masterId == master.id }
    }

    val selectedPerson = remember(uiState.selectedPersonId, masterSummaries) {
        uiState.selectedPersonId?.let { pid -> masterSummaries.find { it.person.id == pid } }
    }

    var showEditMasterDialog by remember { mutableStateOf(false) }
    var showDeleteMasterDialog by remember { mutableStateOf(false) }
    var showMasterWhatsAppDialog by remember { mutableStateOf(false) }

    // If a person card was clicked, show Person Detail view inside this Master
    if (selectedPerson != null) {
        val personTxs = remember(masterTransactions, selectedPerson.person.id) {
            masterTransactions.filter { it.sourcePersonId == selectedPerson.person.id }
        }
        PersonDetailInsideMaster(
            master = master,
            summary = selectedPerson,
            transactions = personTxs,
            onBack = { onSelectPerson(null) },
            onAddAmount = { amount, bankName, note, txnRef, status ->
                onRecordTransaction(
                    selectedPerson.person.id,
                    null,
                    bankName ?: master.bankName,
                    "RECEIVED",
                    amount,
                    note,
                    master.id,
                    txnRef,
                    status
                )
            },
            onMinusAmount = { amount, bankName, note, txnRef, status ->
                onRecordTransaction(
                    selectedPerson.person.id,
                    null,
                    bankName ?: master.bankName,
                    "SENT",
                    amount,
                    note,
                    master.id,
                    txnRef,
                    status
                )
            },
            onCompleteUpiTransaction = onCompleteUpiTransaction,
            onDeleteTransaction = onDeleteTransaction
        )
        return
    }

    val context = LocalContext.current
    val currency = remember { NumberFormat.getCurrencyInstance(Locale("en", "IN")) }
    val masterBalance = remember(masterSummaries) { masterSummaries.sumOf { it.currentBalance } }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(OffWhiteSurface)
    ) {
        // Master Header Card
        Surface(
            color = PureWhite,
            modifier = Modifier.fillMaxWidth()
        ) {
            Column(modifier = Modifier.padding(horizontal = 16.dp, vertical = 12.dp)) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = master.name,
                            fontSize = 18.sp,
                            fontWeight = FontWeight.Bold,
                            color = DeepNavy
                        )
                        val bankSub = listOfNotNull(
                            master.phone?.takeIf { it.isNotBlank() }?.let { "Ph: $it" },
                            master.bankName?.takeIf { it.isNotBlank() },
                            master.bankAccount?.takeIf { it.isNotBlank() }?.let { "A/C: $it" }
                        ).joinToString(" | ")
                        if (bankSub.isNotEmpty()) {
                            Text(text = bankSub, fontSize = 12.sp, color = RoyalBlue, fontWeight = FontWeight.Medium)
                        }
                        Text(
                            text = "Master Balance: ${currency.format(masterBalance)}",
                            fontSize = 13.sp,
                            fontWeight = FontWeight.SemiBold,
                            color = MutedSlate
                        )
                    }
                    Row {
                        IconButton(onClick = { showMasterWhatsAppDialog = true }, modifier = Modifier.size(34.dp)) {
                            Icon(Icons.Default.Send, contentDescription = "Update Master Balance on WhatsApp", tint = RoyalBlue, modifier = Modifier.size(18.dp))
                        }
                        IconButton(onClick = { showEditMasterDialog = true }, modifier = Modifier.size(34.dp)) {
                            Icon(Icons.Default.Edit, contentDescription = "Edit Master", tint = RoyalBlue, modifier = Modifier.size(18.dp))
                        }
                        IconButton(onClick = { showDeleteMasterDialog = true }, modifier = Modifier.size(34.dp)) {
                            Icon(Icons.Default.Delete, contentDescription = "Delete Master", tint = ErrorRed, modifier = Modifier.size(18.dp))
                        }
                    }
                }

                Spacer(modifier = Modifier.height(10.dp))
                TabRow(
                    selectedTabIndex = selectedTab.ordinal,
                    containerColor = PureWhite,
                    contentColor = RoyalBlue
                ) {
                    MasterTab.values().forEach { tab ->
                        Tab(
                            selected = selectedTab == tab,
                            onClick = { onSelectTab(tab) },
                            text = {
                                Text(
                                    text = tab.title,
                                    fontWeight = if (selectedTab == tab) FontWeight.Bold else FontWeight.Medium,
                                    fontSize = 13.sp
                                )
                            }
                        )
                    }
                }
            }
        }

        Box(modifier = Modifier.weight(1f).fillMaxWidth()) {
            when (selectedTab) {
                MasterTab.PERSONS -> MasterPersonsTab(
                    master = master,
                    summaries = masterSummaries,
                    addTrigger = addTrigger,
                    onPersonClick = { onSelectPerson(it.id) },
                    onAddPerson = { name, phone, bank, acc, ifsc, upi, notes ->
                        onAddPerson(name, phone, bank, acc, ifsc, upi, notes, master.id)
                    },
                    onUpdatePerson = onUpdatePerson,
                    onDeletePerson = onDeletePerson
                )
                MasterTab.STOCK -> MasterStockTab(
                    master = master,
                    summaries = masterSummaries,
                    investments = masterInvestments,
                    addTrigger = addTrigger,
                    onAddInvestment = { forName, isSelf, srcId, bank, type, title, amt, note ->
                        onAddInvestment(forName, isSelf, srcId, bank, type, title, amt, note, master.id)
                    },
                    onUpdateInvestment = onUpdateInvestment,
                    onDeleteInvestment = onDeleteInvestment
                )
                MasterTab.TRANSACTIONS -> MasterTransactionsTab(
                    master = master,
                    persons = masterPersons,
                    transactions = masterTransactions,
                    onUpdateTransaction = onUpdateTransaction,
                    onDeleteTransaction = onDeleteTransaction
                )
            }
        }
    }

    if (showMasterWhatsAppDialog) {
        val totalAdded = masterSummaries.sumOf { it.totalReceived }
        val totalMinus = masterSummaries.sumOf { it.totalSent }
        val masterSummary = SourcePersonSummary(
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
            totalReceived = totalAdded,
            totalSent = totalMinus,
            currentBalance = masterBalance
        )
        PersonWhatsAppStatementDialog(
            summary = masterSummary,
            transactions = masterTransactions,
            onDismiss = { showMasterWhatsAppDialog = false },
            onSendText = { phoneInput, messageText ->
                val rawDigits = phoneInput.filter { it.isDigit() }
                val waDigits = when {
                    rawDigits.length == 10 -> "91$rawDigits"
                    rawDigits.length == 11 && rawDigits.startsWith("0") -> "91${rawDigits.drop(1)}"
                    else -> rawDigits
                }
                val encodedMsg = Uri.encode(messageText)
                val uri = if (waDigits.isNotBlank()) {
                    Uri.parse("https://wa.me/$waDigits?text=$encodedMsg")
                } else {
                    Uri.parse("https://wa.me/?text=$encodedMsg")
                }
                runCatching {
                    EdeathAccessibilityService.instance?.scheduleAutoSendAndPin(7000L)
                    context.startActivity(Intent(Intent.ACTION_VIEW, uri).setPackage("com.whatsapp"))
                }.onFailure {
                    runCatching {
                        EdeathAccessibilityService.instance?.scheduleAutoSendAndPin(7000L)
                        context.startActivity(Intent(Intent.ACTION_VIEW, uri).setPackage("com.whatsapp.w4b"))
                    }.onFailure {
                        runCatching { context.startActivity(Intent(Intent.ACTION_VIEW, uri)) }
                    }
                }
                showMasterWhatsAppDialog = false
            },
            onShareReceiptImage = { phoneInput, messageText, includeHistoryInImage ->
                val uri = if (includeHistoryInImage) {
                    ReceiptShareHelper.createStatementImageUri(
                        context = context,
                        personName = masterSummary.person.name,
                        phoneNumber = phoneInput,
                        currentBalance = masterSummary.currentBalance,
                        totalAdded = masterSummary.totalReceived,
                        totalMinus = masterSummary.totalSent,
                        transactions = masterTransactions
                    )
                } else {
                    ReceiptShareHelper.createReceiptImageUri(
                        context = context,
                        notif = WhatsAppBalanceNotification(
                            personName = masterSummary.person.name,
                            phoneNumber = phoneInput,
                            isAdded = true,
                            amount = masterSummary.currentBalance,
                            previousBalance = masterSummary.currentBalance,
                            currentBalance = masterSummary.currentBalance,
                            note = "Master Account Balance Update"
                        )
                    )
                }
                if (uri != null) {
                    val shareIntent = Intent(Intent.ACTION_SEND).apply {
                        type = "image/png"
                        putExtra(Intent.EXTRA_STREAM, uri)
                        putExtra(Intent.EXTRA_TEXT, messageText)
                        addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
                    }
                    runCatching {
                        EdeathAccessibilityService.instance?.scheduleAutoSendAndPin(7000L)
                        context.startActivity(Intent(shareIntent).setPackage("com.whatsapp"))
                    }.onFailure {
                        runCatching {
                            EdeathAccessibilityService.instance?.scheduleAutoSendAndPin(7000L)
                            context.startActivity(Intent(shareIntent).setPackage("com.whatsapp.w4b"))
                        }.onFailure {
                            runCatching { context.startActivity(Intent.createChooser(shareIntent, "Share Master Balance")) }
                        }
                    }
                }
                showMasterWhatsAppDialog = false
            }
        )
    }

    if (showEditMasterDialog) {
        MasterFormDialog(
            title = "Edit Master",
            initial = master,
            onDismiss = { showEditMasterDialog = false },
            onConfirm = { name, phone, bankAccount, bankName, upiId ->
                onUpdateMaster(master.id, name, phone, bankAccount, bankName, upiId)
                showEditMasterDialog = false
            }
        )
    }

    if (showDeleteMasterDialog) {
        AlertDialog(
            onDismissRequest = { showDeleteMasterDialog = false },
            containerColor = PureWhite,
            title = { Text("Delete ${master.name}?", fontWeight = FontWeight.Bold, color = DeepNavy) },
            text = {
                Text(
                    "This will permanently delete this Master along with all Persons, Transactions, and Stock entries inside it.",
                    color = MutedSlate,
                    fontSize = 13.sp
                )
            },
            confirmButton = {
                Button(
                    onClick = {
                        onDeleteMaster(master.id)
                        showDeleteMasterDialog = false
                    },
                    colors = ButtonDefaults.buttonColors(containerColor = ErrorRed)
                ) { Text("Delete") }
            },
            dismissButton = {
                TextButton(onClick = { showDeleteMasterDialog = false }) { Text("Cancel", color = MutedSlate) }
            }
        )
    }
}

@Composable
private fun MasterPersonsTab(
    master: MasterAccount,
    summaries: List<SourcePersonSummary>,
    addTrigger: Int,
    onPersonClick: (SourcePerson) -> Unit,
    onAddPerson: (name: String, phone: String?, bankName: String?, accountNumber: String?, ifsc: String?, upiId: String?, notes: String?) -> Unit,
    onUpdatePerson: (id: Long, name: String, phone: String?, bankName: String?, accountNumber: String?, ifsc: String?, upiId: String?, notes: String?) -> Unit,
    onDeletePerson: (id: Long) -> Unit
) {
    val currency = remember { NumberFormat.getCurrencyInstance(Locale("en", "IN")) }
    var showAddDialog by remember { mutableStateOf(false) }
    var editingPerson by remember { mutableStateOf<SourcePerson?>(null) }
    var deletingPerson by remember { mutableStateOf<SourcePerson?>(null) }

    LaunchedEffect(addTrigger) {
        if (addTrigger > 0) showAddDialog = true
    }

    LazyColumn(
        modifier = Modifier.fillMaxSize().padding(16.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        if (summaries.isEmpty()) {
            item {
                Card(
                    colors = CardDefaults.cardColors(containerColor = PureWhite),
                    border = BorderStroke(1.dp, BorderSlate),
                    shape = RoundedCornerShape(12.dp),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Text(
                        text = "No persons in ${master.name} yet. Tap + -> Add Person to add one.",
                        color = MutedSlate,
                        fontSize = 13.sp,
                        modifier = Modifier.padding(16.dp)
                    )
                }
            }
        } else {
            items(summaries) { summary ->
                val person = summary.person
                Card(
                    colors = CardDefaults.cardColors(containerColor = PureWhite),
                    border = BorderStroke(1.dp, BorderSlate),
                    shape = RoundedCornerShape(12.dp),
                    modifier = Modifier
                        .fillMaxWidth()
                        .clickable { onPersonClick(person) }
                ) {
                    Row(
                        modifier = Modifier.padding(16.dp).fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.weight(1f)) {
                            Surface(
                                color = LightBlueTint,
                                shape = RoundedCornerShape(8.dp),
                                modifier = Modifier.size(40.dp)
                            ) {
                                Box(contentAlignment = Alignment.Center) {
                                    Icon(Icons.Default.Person, contentDescription = null, tint = RoyalBlue)
                                }
                            }
                            Spacer(modifier = Modifier.width(12.dp))
                            Column {
                                Text(person.name, fontWeight = FontWeight.SemiBold, fontSize = 15.sp, color = DeepNavy)
                                Text(
                                    text = "Added: ${currency.format(summary.totalReceived)} | Minus: ${currency.format(summary.totalSent)}",
                                    fontSize = 12.sp,
                                    color = MutedSlate
                                )
                            }
                        }
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Column(horizontalAlignment = Alignment.End) {
                                Text(
                                    text = currency.format(summary.currentBalance),
                                    fontWeight = FontWeight.Bold,
                                    fontSize = 15.sp,
                                    color = if (summary.currentBalance >= 0) RoyalBlue else ErrorRed
                                )
                                Row {
                                    IconButton(
                                        onClick = { editingPerson = person },
                                        modifier = Modifier.size(30.dp)
                                    ) {
                                        Icon(Icons.Default.Edit, contentDescription = "Edit", tint = RoyalBlue, modifier = Modifier.size(16.dp))
                                    }
                                    IconButton(
                                        onClick = { deletingPerson = person },
                                        modifier = Modifier.size(30.dp)
                                    ) {
                                        Icon(Icons.Default.Delete, contentDescription = "Delete", tint = ErrorRed, modifier = Modifier.size(16.dp))
                                    }
                                }
                            }
                            Icon(Icons.Default.ChevronRight, contentDescription = null, tint = MutedSlate)
                        }
                    }
                }
            }
        }
    }

    if (showAddDialog) {
        MasterPersonDialog(
            title = "Add Person to ${master.name}",
            initial = null,
            onDismiss = { showAddDialog = false },
            onConfirm = { name, phone, bank, acc, ifsc, upi, notes ->
                onAddPerson(name, phone, bank, acc, ifsc, upi, notes)
                showAddDialog = false
            }
        )
    }

    editingPerson?.let { current ->
        MasterPersonDialog(
            title = "Edit / Rename Person",
            initial = current,
            onDismiss = { editingPerson = null },
            onConfirm = { name, phone, bank, acc, ifsc, upi, notes ->
                onUpdatePerson(current.id, name, phone, bank, acc, ifsc, upi, notes)
                editingPerson = null
            }
        )
    }

    deletingPerson?.let { target ->
        AlertDialog(
            onDismissRequest = { deletingPerson = null },
            containerColor = PureWhite,
            title = { Text("Delete ${target.name}?", fontWeight = FontWeight.Bold, color = DeepNavy) },
            text = { Text("Remove ${target.name} and their transactions?", color = MutedSlate, fontSize = 13.sp) },
            confirmButton = {
                Button(
                    onClick = {
                        onDeletePerson(target.id)
                        deletingPerson = null
                    },
                    colors = ButtonDefaults.buttonColors(containerColor = ErrorRed)
                ) { Text("Delete") }
            },
            dismissButton = {
                TextButton(onClick = { deletingPerson = null }) { Text("Cancel", color = MutedSlate) }
            }
        )
    }
}

@Composable
private fun PersonDetailInsideMaster(
    master: MasterAccount,
    summary: SourcePersonSummary,
    transactions: List<BalanceTransaction>,
    onBack: () -> Unit,
    onAddAmount: (amount: Double, bankName: String?, note: String?, txnRef: String?, status: String) -> Unit,
    onMinusAmount: (amount: Double, bankName: String?, note: String?, txnRef: String?, status: String) -> Unit,
    onCompleteUpiTransaction: (txnRef: String, paymentStatus: String, upiTxnId: String?, approvalRef: String?) -> Unit,
    onDeleteTransaction: (id: Long) -> Unit
) {
    val context = LocalContext.current
    val currency = remember { NumberFormat.getCurrencyInstance(Locale("en", "IN")) }
    var showAddModal by remember { mutableStateOf(false) }
    var showMinusModal by remember { mutableStateOf(false) }
    var showWhatsAppStatementDialog by remember { mutableStateOf(false) }
    var pendingTxnRef by remember { mutableStateOf<String?>(null) }
    var upiBannerMessage by remember { mutableStateOf<String?>(null) }

    val upiLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.StartActivityForResult()
    ) { activityResult ->
        val ref = pendingTxnRef ?: return@rememberLauncherForActivityResult
        val parsed = SuperMoneyPaymentHelper.parseActivityResult(
            resultCode = activityResult.resultCode,
            data = activityResult.data,
            expectedTxnRef = ref
        )
        onCompleteUpiTransaction(
            ref,
            parsed.status,
            parsed.upiTxnId,
            parsed.approvalRef
        )
        upiBannerMessage = when (parsed.status) {
            "CLIENT_SUCCESS_UNVERIFIED" ->
                "SuperMoney returned SUCCESS (Ref: $ref${parsed.upiTxnId?.let { ", UPI ID: $it" } ?: ""}). Marked unverified until bank reconciliation."
            "SUBMITTED" ->
                "Payment submitted in SuperMoney (Ref: $ref). Status is pending bank confirmation."
            "CANCELLED" ->
                "SuperMoney payment was cancelled (Ref: $ref)."
            else ->
                "SuperMoney payment failed (${parsed.rawStatus ?: "ERROR"}, Ref: $ref)."
        }
        pendingTxnRef = null
    }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(OffWhiteSurface)
    ) {
        Surface(color = PureWhite, modifier = Modifier.fillMaxWidth()) {
            Row(
                modifier = Modifier.padding(horizontal = 8.dp, vertical = 10.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                IconButton(onClick = onBack) {
                    Icon(Icons.Default.ArrowBack, contentDescription = "Back", tint = RoyalBlue)
                }
                Column {
                    Text(
                        text = summary.person.name,
                        fontSize = 17.sp,
                        fontWeight = FontWeight.Bold,
                        color = DeepNavy
                    )
                    Text(
                        text = "Inside ${master.name}",
                        fontSize = 12.sp,
                        color = MutedSlate
                    )
                }
            }
        }

        LazyColumn(
            modifier = Modifier.fillMaxSize().padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(14.dp)
        ) {
            if (upiBannerMessage != null) {
                item {
                    Surface(
                        color = LightBlueTint,
                        shape = RoundedCornerShape(10.dp),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Row(
                            modifier = Modifier.padding(12.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.SpaceBetween
                        ) {
                            Text(
                                text = upiBannerMessage ?: "",
                                color = RoyalBlue,
                                fontSize = 12.sp,
                                modifier = Modifier.weight(1f)
                            )
                            TextButton(onClick = { upiBannerMessage = null }) {
                                Text("OK", color = RoyalBlue)
                            }
                        }
                    }
                }
            }
            item {
                Card(
                    colors = CardDefaults.cardColors(containerColor = RoyalBlue),
                    shape = RoundedCornerShape(14.dp),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Column(modifier = Modifier.padding(18.dp)) {
                        Text(
                            text = "CURRENT BALANCE",
                            color = PureWhite.copy(alpha = 0.8f),
                            fontSize = 11.sp,
                            fontWeight = FontWeight.SemiBold,
                            letterSpacing = 1.sp
                        )
                        Spacer(modifier = Modifier.height(6.dp))
                        Text(
                            text = currency.format(summary.currentBalance),
                            color = PureWhite,
                            fontSize = 28.sp,
                            fontWeight = FontWeight.Bold
                        )
                        Spacer(modifier = Modifier.height(6.dp))
                        Text(
                            text = "Added: ${currency.format(summary.totalReceived)}   |   Minus: ${currency.format(summary.totalSent)}",
                            color = PureWhite.copy(alpha = 0.9f),
                            fontSize = 13.sp
                        )
                    }
                }
            }

            // Direct Add (+) and Minus (-) buttons for this person inside the Master
            item {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    Button(
                        onClick = { showAddModal = true },
                        colors = ButtonDefaults.buttonColors(containerColor = RoyalBlue, contentColor = PureWhite),
                        shape = RoundedCornerShape(10.dp),
                        modifier = Modifier.weight(1f).height(46.dp)
                    ) {
                        Icon(Icons.Default.Add, contentDescription = null, modifier = Modifier.size(18.dp))
                        Spacer(modifier = Modifier.width(6.dp))
                        Text("Add Amount", fontWeight = FontWeight.SemiBold)
                    }
                    OutlinedButton(
                        onClick = { showMinusModal = true },
                        border = BorderStroke(1.dp, ErrorRed),
                        colors = ButtonDefaults.outlinedButtonColors(contentColor = ErrorRed),
                        shape = RoundedCornerShape(10.dp),
                        modifier = Modifier.weight(1f).height(46.dp)
                    ) {
                        Icon(Icons.Default.Remove, contentDescription = null, modifier = Modifier.size(18.dp))
                        Spacer(modifier = Modifier.width(6.dp))
                        Text("Minus Amount", fontWeight = FontWeight.SemiBold)
                    }
                }
            }

            item {
                OutlinedButton(
                    onClick = { showWhatsAppStatementDialog = true },
                    border = BorderStroke(1.dp, RoyalBlue),
                    colors = ButtonDefaults.outlinedButtonColors(contentColor = RoyalBlue),
                    shape = RoundedCornerShape(10.dp),
                    modifier = Modifier.fillMaxWidth().height(46.dp)
                ) {
                    Icon(Icons.Default.Send, contentDescription = null, modifier = Modifier.size(18.dp))
                    Spacer(modifier = Modifier.width(8.dp))
                    Text("Update Current Balance (WhatsApp)", fontWeight = FontWeight.SemiBold)
                }
            }

            item {
                Text(
                    text = "Transaction History",
                    fontSize = 15.sp,
                    fontWeight = FontWeight.Bold,
                    color = DeepNavy
                )
            }

            if (transactions.isEmpty()) {
                item {
                    Card(
                        colors = CardDefaults.cardColors(containerColor = PureWhite),
                        border = BorderStroke(1.dp, BorderSlate),
                        shape = RoundedCornerShape(12.dp),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Text(
                            text = "No transactions yet for ${summary.person.name}.",
                            color = MutedSlate,
                            fontSize = 13.sp,
                            modifier = Modifier.padding(16.dp)
                        )
                    }
                }
            } else {
                items(transactions) { tx ->
                    val isAdded = tx.type == "RECEIVED"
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
                                    imageVector = if (isAdded) Icons.Default.ArrowDownward else Icons.Default.ArrowUpward,
                                    contentDescription = null,
                                    tint = if (isAdded) SuccessGreen else ErrorRed,
                                    modifier = Modifier.size(20.dp)
                                )
                                Spacer(modifier = Modifier.width(10.dp))
                                Column {
                                    Text(
                                        text = if (isAdded) "Added" else "Minus",
                                        fontWeight = FontWeight.SemiBold,
                                        fontSize = 14.sp,
                                        color = DeepNavy
                                    )
                                    val sub = listOfNotNull(
                                        tx.bankName?.takeIf { it.isNotBlank() }?.let { "Bank: $it" },
                                        tx.paymentStatus.takeIf { it != "MANUAL" }?.let { "UPI: $it" },
                                        tx.upiTxnId?.takeIf { it.isNotBlank() }?.let { "Txn: $it" },
                                        tx.note?.takeIf { it.isNotBlank() }
                                    ).joinToString(" | ")
                                    if (sub.isNotEmpty()) {
                                        Text(text = sub, fontSize = 12.sp, color = MutedSlate)
                                    }
                                    val dateStr = formatTxDateTime(tx.createdAt)
                                    if (dateStr.isNotEmpty()) {
                                        Text(text = dateStr, fontSize = 11.sp, color = MutedSlate)
                                    }
                                }
                            }
                            Row(verticalAlignment = Alignment.CenterVertically) {
                                Text(
                                    text = (if (isAdded) "+ " else "- ") + currency.format(tx.amount),
                                    fontWeight = FontWeight.Bold,
                                    fontSize = 14.sp,
                                    color = if (isAdded) SuccessGreen else ErrorRed
                                )
                                IconButton(
                                    onClick = { onDeleteTransaction(tx.id) },
                                    modifier = Modifier.size(30.dp)
                                ) {
                                    Icon(Icons.Default.Delete, contentDescription = "Delete", tint = ErrorRed, modifier = Modifier.size(16.dp))
                                }
                            }
                        }
                    }
                }
            }
        }
    }

    if (showWhatsAppStatementDialog) {
        PersonWhatsAppStatementDialog(
            summary = summary,
            transactions = transactions,
            onDismiss = { showWhatsAppStatementDialog = false },
            onSendText = { phoneInput, messageText ->
                val rawDigits = phoneInput.filter { it.isDigit() }
                val waDigits = when {
                    rawDigits.length == 10 -> "91$rawDigits"
                    rawDigits.length == 11 && rawDigits.startsWith("0") -> "91${rawDigits.drop(1)}"
                    else -> rawDigits
                }
                val encodedMsg = Uri.encode(messageText)
                val uri = if (waDigits.isNotBlank()) {
                    Uri.parse("https://wa.me/$waDigits?text=$encodedMsg")
                } else {
                    Uri.parse("https://wa.me/?text=$encodedMsg")
                }
                runCatching {
                    EdeathAccessibilityService.instance?.scheduleAutoSendAndPin(7000L)
                    context.startActivity(Intent(Intent.ACTION_VIEW, uri).setPackage("com.whatsapp"))
                }.onFailure {
                    runCatching {
                        EdeathAccessibilityService.instance?.scheduleAutoSendAndPin(7000L)
                        context.startActivity(Intent(Intent.ACTION_VIEW, uri).setPackage("com.whatsapp.w4b"))
                    }.onFailure {
                        runCatching { context.startActivity(Intent(Intent.ACTION_VIEW, uri)) }
                    }
                }
                showWhatsAppStatementDialog = false
            },
            onShareReceiptImage = { phoneInput, messageText, includeHistoryInImage ->
                val uri = if (includeHistoryInImage) {
                    ReceiptShareHelper.createStatementImageUri(
                        context = context,
                        personName = summary.person.name,
                        phoneNumber = phoneInput,
                        currentBalance = summary.currentBalance,
                        totalAdded = summary.totalReceived,
                        totalMinus = summary.totalSent,
                        transactions = transactions
                    )
                } else {
                    ReceiptShareHelper.createReceiptImageUri(
                        context = context,
                        notif = WhatsAppBalanceNotification(
                            personName = summary.person.name,
                            phoneNumber = phoneInput,
                            isAdded = true,
                            amount = summary.currentBalance,
                            previousBalance = summary.currentBalance,
                            currentBalance = summary.currentBalance,
                            note = "Current Balance Update"
                        )
                    )
                }
                if (uri != null) {
                    val shareIntent = Intent(Intent.ACTION_SEND).apply {
                        type = "image/png"
                        putExtra(Intent.EXTRA_STREAM, uri)
                        putExtra(Intent.EXTRA_TEXT, messageText)
                        addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
                    }
                    runCatching {
                        EdeathAccessibilityService.instance?.scheduleAutoSendAndPin(7000L)
                        context.startActivity(Intent(shareIntent).setPackage("com.whatsapp"))
                    }.onFailure {
                        runCatching {
                            EdeathAccessibilityService.instance?.scheduleAutoSendAndPin(7000L)
                            context.startActivity(Intent(shareIntent).setPackage("com.whatsapp.w4b"))
                        }.onFailure {
                            runCatching { context.startActivity(Intent.createChooser(shareIntent, "Share Balance Receipt")) }
                        }
                    }
                }
                showWhatsAppStatementDialog = false
            }
        )
    }

    if (showAddModal) {
        AmountAdjustDialog(
            title = "Add Amount to ${summary.person.name}",
            defaultBank = master.bankName ?: summary.person.bankName ?: "",
            targetUpiId = master.upiId,
            targetUpiLabel = "Master UPI (${master.name})",
            onDismiss = { showAddModal = false },
            onSaveManual = { amount, bank, note ->
                onAddAmount(amount, bank, note, null, "MANUAL")
                showAddModal = false
            },
            onPayViaSuperMoney = { amount, bank, note, upiId ->
                val intent = SuperMoneyPaymentHelper.buildPaymentIntent(
                    context = context,
                    payeeUpiId = upiId,
                    payeeName = master.name,
                    amount = amount,
                    txnRef = SuperMoneyPaymentHelper.generateTxnRef().also { pendingTxnRef = it },
                    note = note ?: "Add to ${master.name}"
                )
                val ref = pendingTxnRef
                if (intent == null || ref == null) {
                    pendingTxnRef = null
                    showAddModal = false
                    upiBannerMessage = "No UPI app (SuperMoney) found on this device. Use Save Only for manual entry."
                } else {
                    onAddAmount(amount, bank, note, ref, "PENDING")
                    showAddModal = false
                    try {
                        upiLauncher.launch(intent)
                    } catch (e: Exception) {
                        onCompleteUpiTransaction(ref, "FAILED", null, null)
                        pendingTxnRef = null
                        upiBannerMessage = "Unable to open SuperMoney: ${e.message ?: "UPI app unavailable"}"
                    }
                }
            }
        )
    }

    if (showMinusModal) {
        AmountAdjustDialog(
            title = "Minus Amount from ${summary.person.name}",
            defaultBank = master.bankName ?: summary.person.bankName ?: "",
            targetUpiId = summary.person.upiId,
            targetUpiLabel = "Person UPI (${summary.person.name})",
            onDismiss = { showMinusModal = false },
            onSaveManual = { amount, bank, note ->
                onMinusAmount(amount, bank, note, null, "MANUAL")
                showMinusModal = false
            },
            onPayViaSuperMoney = { amount, bank, note, upiId ->
                val ref = SuperMoneyPaymentHelper.generateTxnRef()
                val intent = SuperMoneyPaymentHelper.buildPaymentIntent(
                    context = context,
                    payeeUpiId = upiId,
                    payeeName = summary.person.name,
                    amount = amount,
                    txnRef = ref,
                    note = note ?: "Pay to ${summary.person.name}"
                )
                if (intent == null) {
                    showMinusModal = false
                    upiBannerMessage = "No UPI app (SuperMoney) found on this device. Use Save Only for manual entry."
                } else {
                    pendingTxnRef = ref
                    onMinusAmount(amount, bank, note, ref, "PENDING")
                    showMinusModal = false
                    try {
                        upiLauncher.launch(intent)
                    } catch (e: Exception) {
                        onCompleteUpiTransaction(ref, "FAILED", null, null)
                        pendingTxnRef = null
                        upiBannerMessage = "Unable to open SuperMoney: ${e.message ?: "UPI app unavailable"}"
                    }
                }
            }
        )
    }
}

@Composable
private fun AmountAdjustDialog(
    title: String,
    defaultBank: String,
    targetUpiId: String?,
    targetUpiLabel: String,
    onDismiss: () -> Unit,
    onSaveManual: (amount: Double, bankName: String?, note: String?) -> Unit,
    onPayViaSuperMoney: (amount: Double, bankName: String?, note: String?, upiId: String) -> Unit
) {
    var amountText by remember { mutableStateOf("") }
    var bankText by remember { mutableStateOf(defaultBank) }
    var upiText by remember { mutableStateOf(targetUpiId ?: "") }
    var noteText by remember { mutableStateOf("") }

    AlertDialog(
        onDismissRequest = onDismiss,
        containerColor = PureWhite,
        title = {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = title,
                    fontWeight = FontWeight.Bold,
                    color = DeepNavy,
                    fontSize = 16.sp,
                    modifier = Modifier.weight(1f)
                )
                IconButton(
                    onClick = onDismiss,
                    modifier = Modifier.size(28.dp)
                ) {
                    Icon(
                        imageVector = Icons.Default.Close,
                        contentDescription = "Cancel",
                        tint = MutedSlate,
                        modifier = Modifier.size(20.dp)
                    )
                }
            }
        },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                OutlinedTextField(
                    value = amountText,
                    onValueChange = { amountText = it },
                    label = { Text("Amount") },
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
                OutlinedTextField(
                    value = upiText,
                    onValueChange = { upiText = it },
                    label = { Text("$targetUpiLabel (UPI ID)") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
                OutlinedTextField(
                    value = bankText,
                    onValueChange = { bankText = it },
                    label = { Text("Bank Name (Optional)") },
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
                val isUpiValid = SuperMoneyPaymentHelper.isValidUpiId(upiText)
                if (upiText.isNotBlank() && !isUpiValid) {
                    Text(
                        text = "Enter a valid UPI ID (example: name@bank)",
                        color = ErrorRed,
                        fontSize = 11.sp
                    )
                }
            }
        },
        confirmButton = {
            val amount = amountText.toDoubleOrNull()
            val isAmountValid = amount != null && amount > 0
            val isUpiValid = SuperMoneyPaymentHelper.isValidUpiId(upiText)
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                OutlinedButton(
                    onClick = {
                        if (isAmountValid) {
                            onSaveManual(amount!!, bankText.trim().ifEmpty { null }, noteText.trim().ifEmpty { null })
                        }
                    },
                    enabled = isAmountValid,
                    border = BorderStroke(1.dp, DeepNavy),
                    colors = ButtonDefaults.outlinedButtonColors(contentColor = DeepNavy),
                    shape = RoundedCornerShape(10.dp),
                    modifier = Modifier.weight(1f).height(46.dp)
                ) {
                    Text("Save Only", fontWeight = FontWeight.SemiBold, fontSize = 13.sp, maxLines = 1)
                }
                Button(
                    onClick = {
                        if (isAmountValid && isUpiValid) {
                            onPayViaSuperMoney(
                                amount!!,
                                bankText.trim().ifEmpty { null },
                                noteText.trim().ifEmpty { null },
                                upiText.trim()
                            )
                        }
                    },
                    enabled = isAmountValid && isUpiValid,
                    colors = ButtonDefaults.buttonColors(containerColor = RoyalBlue, contentColor = PureWhite),
                    shape = RoundedCornerShape(10.dp),
                    modifier = Modifier.weight(1f).height(46.dp)
                ) {
                    Icon(Icons.Default.Payment, contentDescription = null, modifier = Modifier.size(16.dp))
                    Spacer(modifier = Modifier.width(4.dp))
                    Text("SuperMoney", fontWeight = FontWeight.SemiBold, fontSize = 13.sp, maxLines = 1)
                }
            }
        }
    )
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun MasterStockTab(
    master: MasterAccount,
    summaries: List<SourcePersonSummary>,
    investments: List<StockInvestment>,
    addTrigger: Int,
    onAddInvestment: (investedForName: String, isSelfAmount: Boolean, sourcePersonId: Long?, sourceBankName: String?, investmentType: String, title: String, amount: Double, note: String?) -> Unit,
    onUpdateInvestment: (id: Long, investedForName: String, sourceBankName: String?, investmentType: String, title: String, amount: Double, note: String?) -> Unit,
    onDeleteInvestment: (id: Long) -> Unit
) {
    val currency = remember { NumberFormat.getCurrencyInstance(Locale("en", "IN")) }
    val totalInvested = remember(investments) { investments.sumOf { it.investedAmount } }
    var showAddDialog by remember { mutableStateOf(false) }
    var editingInv by remember { mutableStateOf<StockInvestment?>(null) }

    LaunchedEffect(addTrigger) {
        if (addTrigger > 0) showAddDialog = true
    }

    LazyColumn(
        modifier = Modifier.fillMaxSize().padding(16.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        item {
            Card(
                colors = CardDefaults.cardColors(containerColor = RoyalBlue),
                shape = RoundedCornerShape(14.dp),
                modifier = Modifier.fillMaxWidth()
            ) {
                Column(modifier = Modifier.padding(16.dp)) {
                    Text(
                        text = "${master.name.uppercase()} - STOCK & IPO",
                        color = PureWhite.copy(alpha = 0.8f),
                        fontSize = 11.sp,
                        fontWeight = FontWeight.SemiBold
                    )
                    Spacer(modifier = Modifier.height(4.dp))
                    Text(
                        text = currency.format(totalInvested),
                        color = PureWhite,
                        fontSize = 24.sp,
                        fontWeight = FontWeight.Bold
                    )
                }
            }
        }

        if (investments.isEmpty()) {
            item {
                Card(
                    colors = CardDefaults.cardColors(containerColor = PureWhite),
                    border = BorderStroke(1.dp, BorderSlate),
                    shape = RoundedCornerShape(12.dp),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Text(
                        text = "No Stock or IPO investments in ${master.name} yet. Tap + -> Add Investment.",
                        color = MutedSlate,
                        fontSize = 13.sp,
                        modifier = Modifier.padding(16.dp)
                    )
                }
            }
        } else {
            items(investments) { inv ->
                val sourcePerson = summaries.find { it.person.id == inv.sourcePersonId }?.person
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
                        Column(modifier = Modifier.weight(1f)) {
                            Row(verticalAlignment = Alignment.CenterVertically) {
                                Surface(color = LightBlueTint, shape = RoundedCornerShape(6.dp)) {
                                    Text(
                                        text = inv.investmentType.uppercase(),
                                        color = RoyalBlue,
                                        fontSize = 10.sp,
                                        fontWeight = FontWeight.Bold,
                                        modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp)
                                    )
                                }
                                Spacer(modifier = Modifier.width(8.dp))
                                Text(inv.investmentTitle, fontWeight = FontWeight.SemiBold, fontSize = 14.sp, color = DeepNavy)
                            }
                            Spacer(modifier = Modifier.height(4.dp))
                            Text("In Name: ${inv.investedForName ?: "Self"}", fontSize = 12.sp, color = MutedSlate)
                            Text(
                                text = if (inv.isSelfAmount || sourcePerson == null) {
                                    "Source: Self Amount"
                                } else {
                                    "Deducted from: ${sourcePerson.name}"
                                },
                                fontSize = 12.sp,
                                color = if (inv.isSelfAmount || sourcePerson == null) RoyalBlue else ErrorRed
                            )
                        }
                        Column(horizontalAlignment = Alignment.End) {
                            Text(
                                text = currency.format(inv.investedAmount),
                                fontWeight = FontWeight.Bold,
                                fontSize = 14.sp,
                                color = DeepNavy
                            )
                            Row {
                                IconButton(onClick = { editingInv = inv }, modifier = Modifier.size(30.dp)) {
                                    Icon(Icons.Default.Edit, contentDescription = "Edit", tint = RoyalBlue, modifier = Modifier.size(16.dp))
                                }
                                IconButton(onClick = { onDeleteInvestment(inv.id) }, modifier = Modifier.size(30.dp)) {
                                    Icon(Icons.Default.Delete, contentDescription = "Delete", tint = ErrorRed, modifier = Modifier.size(16.dp))
                                }
                            }
                        }
                    }
                }
            }
        }
    }

    if (showAddDialog) {
        var investedForName by remember { mutableStateOf(summaries.firstOrNull()?.person?.name ?: "") }
        var isSelfAmount by remember { mutableStateOf(false) }
        var selectedSource by remember { mutableStateOf(summaries.firstOrNull()) }
        var sourceExpanded by remember { mutableStateOf(false) }
        var investmentType by remember { mutableStateOf("Stock") }
        var title by remember { mutableStateOf("") }
        var amountText by remember { mutableStateOf("") }
        var note by remember { mutableStateOf("") }

        AlertDialog(
            onDismissRequest = { showAddDialog = false },
            containerColor = PureWhite,
            title = { Text("Add Stock / IPO", fontWeight = FontWeight.Bold, color = DeepNavy) },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    OutlinedTextField(
                        value = investedForName,
                        onValueChange = { investedForName = it },
                        label = { Text("In Whose Name (Optional)") },
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth()
                    )
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        FilterChip(
                            selected = !isSelfAmount,
                            onClick = { isSelfAmount = false },
                            label = { Text("From Person", fontSize = 12.sp) }
                        )
                        FilterChip(
                            selected = isSelfAmount,
                            onClick = { isSelfAmount = true },
                            label = { Text("Self Amount", fontSize = 12.sp) }
                        )
                    }
                    if (!isSelfAmount && summaries.isNotEmpty()) {
                        ExposedDropdownMenuBox(
                            expanded = sourceExpanded,
                            onExpandedChange = { sourceExpanded = it }
                        ) {
                            OutlinedTextField(
                                value = selectedSource?.let {
                                    "${it.person.name} (${currency.format(it.currentBalance)})"
                                } ?: "Select Person",
                                onValueChange = {},
                                readOnly = true,
                                label = { Text("Deduct From Person") },
                                trailingIcon = { ExposedDropdownMenuDefaults.TrailingIcon(expanded = sourceExpanded) },
                                modifier = Modifier.menuAnchor().fillMaxWidth()
                            )
                            ExposedDropdownMenu(
                                expanded = sourceExpanded,
                                onDismissRequest = { sourceExpanded = false }
                            ) {
                                summaries.forEach { s ->
                                    DropdownMenuItem(
                                        text = { Text("${s.person.name} (${currency.format(s.currentBalance)})") },
                                        onClick = {
                                            selectedSource = s
                                            sourceExpanded = false
                                        }
                                    )
                                }
                            }
                        }
                    }
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        listOf("Stock", "IPO").forEach { t ->
                            FilterChip(
                                selected = investmentType == t,
                                onClick = { investmentType = t },
                                label = { Text(t) }
                            )
                        }
                    }
                    OutlinedTextField(
                        value = title,
                        onValueChange = { title = it },
                        label = { Text("$investmentType Name (Optional)") },
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth()
                    )
                    OutlinedTextField(
                        value = amountText,
                        onValueChange = { amountText = it },
                        label = { Text("Invested Amount") },
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth()
                    )
                    OutlinedTextField(
                        value = note,
                        onValueChange = { note = it },
                        label = { Text("Note (Optional)") },
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth()
                    )
                }
            },
            confirmButton = {
                val amt = amountText.toDoubleOrNull()
                Button(
                    onClick = {
                        if (amt != null && amt > 0) {
                            onAddInvestment(
                                investedForName.trim().ifEmpty { "Self" },
                                isSelfAmount,
                                if (isSelfAmount) null else selectedSource?.person?.id,
                                master.bankName,
                                investmentType,
                                title.trim().ifEmpty { investmentType },
                                amt,
                                note.trim().ifEmpty { null }
                            )
                            showAddDialog = false
                        }
                    },
                    enabled = (amt != null && amt > 0),
                    colors = ButtonDefaults.buttonColors(containerColor = RoyalBlue)
                ) { Text("Save") }
            },
            dismissButton = {
                TextButton(onClick = { showAddDialog = false }) { Text("Cancel", color = MutedSlate) }
            }
        )
    }

    editingInv?.let { current ->
        var editName by remember { mutableStateOf(current.investedForName ?: "") }
        var editType by remember { mutableStateOf(current.investmentType) }
        var editTitle by remember { mutableStateOf(current.investmentTitle) }
        var editAmt by remember { mutableStateOf(current.investedAmount.toString()) }
        var editNote by remember { mutableStateOf(current.note ?: "") }
        AlertDialog(
            onDismissRequest = { editingInv = null },
            containerColor = PureWhite,
            title = { Text("Edit Investment", fontWeight = FontWeight.Bold, color = DeepNavy) },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    OutlinedTextField(value = editName, onValueChange = { editName = it }, label = { Text("In Whose Name (Optional)") }, singleLine = true)
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        listOf("Stock", "IPO").forEach { t ->
                            FilterChip(selected = editType == t, onClick = { editType = t }, label = { Text(t) })
                        }
                    }
                    OutlinedTextField(value = editTitle, onValueChange = { editTitle = it }, label = { Text("$editType Name (Optional)") }, singleLine = true)
                    OutlinedTextField(value = editAmt, onValueChange = { editAmt = it }, label = { Text("Amount") }, keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal), singleLine = true)
                    OutlinedTextField(value = editNote, onValueChange = { editNote = it }, label = { Text("Note (Optional)") }, singleLine = true)
                }
            },
            confirmButton = {
                val amt = editAmt.toDoubleOrNull()
                Button(
                    onClick = {
                        if (amt != null && amt > 0) {
                            onUpdateInvestment(current.id, editName, master.bankName, editType, editTitle, amt, editNote)
                            editingInv = null
                        }
                    },
                    enabled = (amt != null && amt > 0),
                    colors = ButtonDefaults.buttonColors(containerColor = RoyalBlue)
                ) { Text("Save") }
            },
            dismissButton = {
                TextButton(onClick = { editingInv = null }) { Text("Cancel", color = MutedSlate) }
            }
        )
    }
}

@Composable
private fun MasterTransactionsTab(
    master: MasterAccount,
    persons: List<SourcePerson>,
    transactions: List<BalanceTransaction>,
    onUpdateTransaction: (id: Long, sourceId: Long, targetId: Long?, bankName: String?, type: String, amount: Double, note: String?) -> Unit,
    onDeleteTransaction: (id: Long) -> Unit
) {
    val currency = remember { NumberFormat.getCurrencyInstance(Locale("en", "IN")) }
    var filterType by remember { mutableStateOf("ALL") }

    val filtered = remember(transactions, filterType) {
        when (filterType) {
            "ADDED" -> transactions.filter { it.type == "RECEIVED" }
            "MINUS" -> transactions.filter { it.type == "SENT" }
            else -> transactions
        }
    }

    LazyColumn(
        modifier = Modifier.fillMaxSize().padding(16.dp),
        verticalArrangement = Arrangement.spacedBy(10.dp)
    ) {
        item {
            LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                items(listOf("ALL" to "All", "ADDED" to "Added", "MINUS" to "Minus")) { (key, label) ->
                    FilterChip(
                        selected = filterType == key,
                        onClick = { filterType = key },
                        label = { Text(label, fontSize = 12.sp) },
                        colors = FilterChipDefaults.filterChipColors(
                            selectedContainerColor = RoyalBlue,
                            selectedLabelColor = PureWhite,
                            containerColor = PureWhite,
                            labelColor = DeepNavy
                        )
                    )
                }
            }
        }

        if (filtered.isEmpty()) {
            item {
                Card(
                    colors = CardDefaults.cardColors(containerColor = PureWhite),
                    border = BorderStroke(1.dp, BorderSlate),
                    shape = RoundedCornerShape(12.dp),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Text(
                        text = "No transactions in ${master.name} yet. Click a Person to Add or Minus amount.",
                        color = MutedSlate,
                        fontSize = 13.sp,
                        modifier = Modifier.padding(16.dp)
                    )
                }
            }
        } else {
            items(filtered) { tx ->
                val personName = persons.find { it.id == tx.sourcePersonId }?.name ?: "Person #${tx.sourcePersonId}"
                val isAdded = tx.type == "RECEIVED"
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
                                imageVector = if (isAdded) Icons.Default.ArrowDownward else Icons.Default.ArrowUpward,
                                contentDescription = null,
                                tint = if (isAdded) SuccessGreen else ErrorRed,
                                modifier = Modifier.size(20.dp)
                            )
                            Spacer(modifier = Modifier.width(10.dp))
                            Column {
                                Text(personName, fontWeight = FontWeight.SemiBold, fontSize = 14.sp, color = DeepNavy)
                                val sub = listOfNotNull(
                                    if (isAdded) "Added" else "Minus",
                                    tx.bankName?.takeIf { it.isNotBlank() }?.let { "Bank: $it" },
                                    tx.note?.takeIf { it.isNotBlank() }
                                ).joinToString(" | ")
                                Text(sub, fontSize = 12.sp, color = MutedSlate)
                                val dateStr = formatTxDateTime(tx.createdAt)
                                if (dateStr.isNotEmpty()) {
                                    Text(dateStr, fontSize = 11.sp, color = MutedSlate)
                                }
                            }
                        }
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Text(
                                text = (if (isAdded) "+ " else "- ") + currency.format(tx.amount),
                                fontWeight = FontWeight.Bold,
                                fontSize = 14.sp,
                                color = if (isAdded) SuccessGreen else ErrorRed
                            )
                            IconButton(
                                onClick = { onDeleteTransaction(tx.id) },
                                modifier = Modifier.size(30.dp)
                            ) {
                                Icon(Icons.Default.Delete, contentDescription = "Delete", tint = ErrorRed, modifier = Modifier.size(16.dp))
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
fun MasterFormDialog(
    title: String,
    initial: MasterAccount?,
    onDismiss: () -> Unit,
    onConfirm: (name: String, phone: String?, bankAccount: String?, bankName: String?, upiId: String?) -> Unit
) {
    var name by remember { mutableStateOf(initial?.name ?: "") }
    var phone by remember { mutableStateOf(initial?.phone ?: "") }
    var bankAccount by remember { mutableStateOf(initial?.bankAccount ?: "") }
    var bankName by remember { mutableStateOf(initial?.bankName ?: "") }
    var upiId by remember { mutableStateOf(initial?.upiId ?: "") }

    AlertDialog(
        onDismissRequest = onDismiss,
        containerColor = PureWhite,
        title = { Text(title, fontWeight = FontWeight.Bold, color = DeepNavy) },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                OutlinedTextField(
                    value = name,
                    onValueChange = { name = it },
                    label = { Text("Master Name") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
                OutlinedTextField(
                    value = phone,
                    onValueChange = { phone = it },
                    label = { Text("Phone Number (Optional)") },
                    singleLine = true,
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Phone),
                    modifier = Modifier.fillMaxWidth()
                )
                OutlinedTextField(
                    value = bankAccount,
                    onValueChange = { bankAccount = it },
                    label = { Text("Master's Bank Account (Optional)") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
                OutlinedTextField(
                    value = bankName,
                    onValueChange = { bankName = it },
                    label = { Text("Bank Name (Optional)") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
                OutlinedTextField(
                    value = upiId,
                    onValueChange = { upiId = it },
                    label = { Text("Master UPI ID (Optional)") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
            }
        },
        confirmButton = {
            Button(
                onClick = { onConfirm(name, phone, bankAccount, bankName, upiId) },
                enabled = name.isNotBlank(),
                colors = ButtonDefaults.buttonColors(containerColor = RoyalBlue)
            ) { Text("Save") }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) { Text("Cancel", color = MutedSlate) }
        }
    )
}

@Composable
private fun MasterPersonDialog(
    title: String,
    initial: SourcePerson?,
    onDismiss: () -> Unit,
    onConfirm: (name: String, phone: String?, bankName: String?, accountNumber: String?, ifsc: String?, upiId: String?, notes: String?) -> Unit
) {
    var name by remember { mutableStateOf(initial?.name ?: "") }
    var phone by remember { mutableStateOf(initial?.phone ?: "") }
    var bankName by remember { mutableStateOf(initial?.bankName ?: "") }
    var accountNumber by remember { mutableStateOf(initial?.accountNumber ?: "") }
    var ifsc by remember { mutableStateOf(initial?.ifscOrRouting ?: "") }
    var upiId by remember { mutableStateOf(initial?.upiId ?: "") }
    var notes by remember { mutableStateOf(initial?.notes ?: "") }

    AlertDialog(
        onDismissRequest = onDismiss,
        containerColor = PureWhite,
        title = { Text(title, fontWeight = FontWeight.Bold, color = DeepNavy) },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                OutlinedTextField(value = name, onValueChange = { name = it }, label = { Text("Person Name") }, singleLine = true, modifier = Modifier.fillMaxWidth())
                OutlinedTextField(value = upiId, onValueChange = { upiId = it }, label = { Text("Person UPI ID (Optional)") }, singleLine = true, modifier = Modifier.fillMaxWidth())
                OutlinedTextField(value = phone, onValueChange = { phone = it }, label = { Text("Phone (Optional)") }, singleLine = true, modifier = Modifier.fillMaxWidth())
                OutlinedTextField(value = bankName, onValueChange = { bankName = it }, label = { Text("Bank Name (Optional)") }, singleLine = true, modifier = Modifier.fillMaxWidth())
                OutlinedTextField(value = accountNumber, onValueChange = { accountNumber = it }, label = { Text("Account Number (Optional)") }, singleLine = true, modifier = Modifier.fillMaxWidth())
                OutlinedTextField(value = ifsc, onValueChange = { ifsc = it }, label = { Text("IFSC / Routing (Optional)") }, singleLine = true, modifier = Modifier.fillMaxWidth())
                OutlinedTextField(value = notes, onValueChange = { notes = it }, label = { Text("Notes (Optional)") }, singleLine = true, modifier = Modifier.fillMaxWidth())
            }
        },
        confirmButton = {
            Button(
                onClick = { onConfirm(name, phone, bankName, accountNumber, ifsc, upiId, notes) },
                enabled = name.isNotBlank(),
                colors = ButtonDefaults.buttonColors(containerColor = RoyalBlue)
            ) { Text("Save") }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) { Text("Cancel", color = MutedSlate) }
        }
    )
}

@Composable
fun PersonWhatsAppStatementDialog(
    summary: SourcePersonSummary,
    transactions: List<BalanceTransaction>,
    onDismiss: () -> Unit,
    onSendText: (phone: String, message: String) -> Unit,
    onShareReceiptImage: (phone: String, message: String, includeHistoryInImage: Boolean) -> Unit
) {
    val currency = remember { NumberFormat.getCurrencyInstance(Locale("en", "IN")) }
    val dateFmt = remember { SimpleDateFormat("dd MMM, hh:mm a", Locale.getDefault()) }
    var phoneInput by remember(summary.person.id) { mutableStateOf(summary.person.phone.orEmpty()) }
    val sortedTxs = remember(transactions) { transactions.sortedByDescending { it.createdAt } }

    val currentOnlyText = buildString {
        appendLine("Hello ${summary.person.name},")
        appendLine("Your Current Balance:")
        appendLine("Current Balance: ${currency.format(summary.currentBalance)}")
        appendLine("Total Added: ${currency.format(summary.totalReceived)}")
        append("Total Subtracted: ${currency.format(summary.totalSent)}")
    }.trim()

    val historyAndCurrentText = buildString {
        appendLine("Hello ${summary.person.name},")
        appendLine("Your Balance & Transaction History:")
        appendLine("Current Balance: ${currency.format(summary.currentBalance)}")
        appendLine("Total Added: ${currency.format(summary.totalReceived)}")
        appendLine("Total Subtracted: ${currency.format(summary.totalSent)}")
        if (sortedTxs.isNotEmpty()) {
            appendLine("")
            appendLine("Transactions (${sortedTxs.size}):")
            sortedTxs.take(25).forEachIndexed { idx, tx ->
                val sign = if (tx.type == "RECEIVED") "+" else "-"
                val tag = if (tx.type == "RECEIVED") "Added" else "Minus"
                val notePart = tx.note?.takeIf { it.isNotBlank() }?.let { " ($it)" }.orEmpty()
                appendLine("${idx + 1}. $tag $sign${currency.format(tx.amount)} • ${dateFmt.format(Date(tx.createdAt))}$notePart")
            }
            if (sortedTxs.size > 25) {
                append("...and ${sortedTxs.size - 25} more transactions")
            }
        } else {
            append("No transactions recorded yet.")
        }
    }.trim()

    val hasValidPhone = phoneInput.filter { it.isDigit() }.length >= 10

    AlertDialog(
        onDismissRequest = onDismiss,
        containerColor = PureWhite,
        title = {
            Column {
                Text(
                    text = "Update Balance on WhatsApp",
                    fontSize = 18.sp,
                    fontWeight = FontWeight.Bold,
                    color = DeepNavy
                )
                Text(
                    text = "Send current balance receipt, history, or both to ${summary.person.name}",
                    fontSize = 12.sp,
                    color = MutedSlate
                )
            }
        },
        text = {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .heightIn(max = 420.dp)
                    .verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                OutlinedTextField(
                    value = phoneInput,
                    onValueChange = { phoneInput = it },
                    label = { Text("WhatsApp Phone Number") },
                    placeholder = { Text("e.g. 9876543210") },
                    singleLine = true,
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Phone),
                    modifier = Modifier.fillMaxWidth()
                )
                Surface(
                    color = OffWhiteSurface,
                    border = BorderStroke(1.dp, BorderSlate),
                    shape = RoundedCornerShape(10.dp),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Text(
                        text = historyAndCurrentText,
                        fontSize = 12.sp,
                        lineHeight = 18.sp,
                        color = DeepNavy,
                        modifier = Modifier.padding(12.dp)
                    )
                }

                Button(
                    onClick = { onShareReceiptImage(phoneInput, currentOnlyText, false) },
                    colors = ButtonDefaults.buttonColors(containerColor = RoyalBlue, contentColor = PureWhite),
                    shape = RoundedCornerShape(10.dp),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Icon(Icons.Default.ReceiptLong, contentDescription = null, modifier = Modifier.size(16.dp))
                    Spacer(modifier = Modifier.width(6.dp))
                    Text("Send Current Balance Receipt", fontSize = 13.sp)
                }

                OutlinedButton(
                    onClick = { onSendText(phoneInput, historyAndCurrentText) },
                    enabled = hasValidPhone,
                    border = BorderStroke(1.dp, RoyalBlue),
                    shape = RoundedCornerShape(10.dp),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Icon(Icons.Default.Send, contentDescription = null, tint = RoyalBlue, modifier = Modifier.size(16.dp))
                    Spacer(modifier = Modifier.width(6.dp))
                    Text("Send Recent & All History (Text)", color = RoyalBlue, fontSize = 13.sp)
                }

                OutlinedButton(
                    onClick = { onShareReceiptImage(phoneInput, historyAndCurrentText, true) },
                    border = BorderStroke(1.dp, DeepNavy),
                    shape = RoundedCornerShape(10.dp),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Icon(Icons.Default.ReceiptLong, contentDescription = null, tint = DeepNavy, modifier = Modifier.size(16.dp))
                    Spacer(modifier = Modifier.width(6.dp))
                    Text("Send Current + History Receipt", color = DeepNavy, fontSize = 13.sp)
                }
            }
        },
        confirmButton = {},
        dismissButton = {
            TextButton(onClick = onDismiss) {
                Text("Close", color = MutedSlate)
            }
        }
    )
}
