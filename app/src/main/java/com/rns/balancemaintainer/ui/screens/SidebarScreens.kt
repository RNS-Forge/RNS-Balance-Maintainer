package com.rns.balancemaintainer.ui.screens

import android.Manifest
import android.content.Intent
import android.content.pm.PackageManager
import android.os.Build
import android.provider.Settings
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectHorizontalDragGestures
import androidx.compose.foundation.layout.*
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalLifecycleOwner
import androidx.compose.ui.unit.IntOffset
import androidx.core.content.ContextCompat
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import com.rns.balancemaintainer.edeath.EdeathAccessibilityService
import com.rns.balancemaintainer.edeath.EdeathNotificationListener
import com.rns.balancemaintainer.edeath.EdeathPreferences
import kotlin.math.roundToInt
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.AccountBalance
import androidx.compose.material.icons.filled.AccountBalanceWallet
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.ArrowBack
import androidx.compose.material.icons.filled.ArrowDownward
import androidx.compose.material.icons.filled.ArrowUpward
import androidx.compose.material.icons.filled.CallEnd
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.ContentCopy
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.DeleteForever
import androidx.compose.material.icons.filled.Edit
import androidx.compose.material.icons.filled.ExitToApp
import androidx.compose.material.icons.filled.Mic
import androidx.compose.material.icons.filled.MicOff
import androidx.compose.material.icons.filled.Person
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.filled.RecordVoiceOver
import androidx.compose.material.icons.filled.Send
import androidx.compose.material.icons.filled.Stop
import androidx.compose.material.icons.filled.TrendingUp
import androidx.compose.material.icons.filled.VolumeOff
import androidx.compose.material.icons.filled.VolumeUp
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalClipboardManager
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.withStyle
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.rns.balancemaintainer.data.local.DashboardPreferences
import com.rns.balancemaintainer.data.model.BalanceTransaction
import com.rns.balancemaintainer.data.model.SourcePerson
import com.rns.balancemaintainer.data.model.SourcePersonSummary
import com.rns.balancemaintainer.data.model.StockBalance
import com.rns.balancemaintainer.data.model.StockInvestment
import com.rns.balancemaintainer.data.model.TargetPerson
import com.rns.balancemaintainer.ui.components.MascotMood
import com.rns.balancemaintainer.ui.components.RnsRingAnimatedMascot
import com.rns.balancemaintainer.ui.components.VoiceOption
import com.rns.balancemaintainer.ui.components.VoiceStylePreset
import com.rns.balancemaintainer.ui.components.isNightSleepTime
import com.rns.balancemaintainer.ui.theme.*
import com.rns.balancemaintainer.ui.viewmodel.AiChatMessage
import com.rns.balancemaintainer.ui.viewmodel.RnsUiState
import java.text.NumberFormat
import java.util.Locale

@Composable
fun PersonsScreen(
    personSummaries: List<SourcePersonSummary>,
    addTrigger: Int = 0,
    onAddPerson: (name: String, phone: String?, bankName: String?, accountNumber: String?, ifsc: String?, notes: String?) -> Unit,
    onUpdatePerson: (id: Long, name: String, phone: String?, bankName: String?, accountNumber: String?, ifsc: String?, notes: String?) -> Unit,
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
        modifier = Modifier
            .fillMaxSize()
            .background(OffWhiteSurface)
            .padding(16.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        item {
            Text(
                text = "Persons",
                fontSize = 18.sp,
                fontWeight = FontWeight.Bold,
                color = DeepNavy
            )
            Text(
                text = "Manage all persons for receiving, sending, and maintaining balances",
                fontSize = 13.sp,
                color = MutedSlate
            )
        }

        if (personSummaries.isEmpty()) {
            item {
                Card(
                    colors = CardDefaults.cardColors(containerColor = PureWhite),
                    border = BorderStroke(1.dp, BorderSlate),
                    shape = RoundedCornerShape(12.dp),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Text(
                        text = "No persons added yet. Tap + -> Add Person to get started.",
                        color = MutedSlate,
                        fontSize = 13.sp,
                        modifier = Modifier.padding(16.dp)
                    )
                }
            }
        } else {
            items(personSummaries) { summary ->
                val person = summary.person
                Card(
                    colors = CardDefaults.cardColors(containerColor = PureWhite),
                    border = BorderStroke(1.dp, BorderSlate),
                    shape = RoundedCornerShape(12.dp),
                    modifier = Modifier.fillMaxWidth()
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
                                if (!person.bankName.isNullOrBlank()) {
                                    Text("Bank: ${person.bankName}", fontSize = 12.sp, color = RoyalBlue, fontWeight = FontWeight.Medium)
                                }
                                if (!person.accountNumber.isNullOrBlank()) {
                                    Text("A/C: ${person.accountNumber}", fontSize = 12.sp, color = MutedSlate)
                                }
                                if (!person.phone.isNullOrBlank()) {
                                    Text("Phone: ${person.phone}", fontSize = 12.sp, color = MutedSlate)
                                }
                                if (!person.notes.isNullOrBlank()) {
                                    Text(person.notes, fontSize = 12.sp, color = MutedSlate)
                                }
                            }
                        }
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
                                    modifier = Modifier.size(32.dp)
                                ) {
                                    Icon(Icons.Default.Edit, contentDescription = "Edit / Rename", tint = RoyalBlue, modifier = Modifier.size(18.dp))
                                }
                                IconButton(
                                    onClick = { deletingPerson = person },
                                    modifier = Modifier.size(32.dp)
                                ) {
                                    Icon(Icons.Default.Delete, contentDescription = "Delete", tint = ErrorRed, modifier = Modifier.size(18.dp))
                                }
                            }
                        }
                    }
                }
            }
        }
    }

    if (showAddDialog) {
        PersonFormDialog(
            title = "Add Person",
            initial = null,
            onDismiss = { showAddDialog = false },
            onConfirm = { name, phone, bankName, accountNumber, ifsc, notes ->
                onAddPerson(name, phone, bankName, accountNumber, ifsc, notes)
                showAddDialog = false
            }
        )
    }

    editingPerson?.let { current ->
        PersonFormDialog(
            title = "Edit / Rename Person",
            initial = current,
            onDismiss = { editingPerson = null },
            onConfirm = { name, phone, bankName, accountNumber, ifsc, notes ->
                onUpdatePerson(current.id, name, phone, bankName, accountNumber, ifsc, notes)
                editingPerson = null
            }
        )
    }

    deletingPerson?.let { target ->
        AlertDialog(
            onDismissRequest = { deletingPerson = null },
            containerColor = PureWhite,
            title = { Text("Delete ${target.name}?", fontWeight = FontWeight.Bold, color = DeepNavy) },
            text = {
                Text(
                    "This will remove ${target.name} and their linked transactions from Supabase.",
                    color = MutedSlate,
                    fontSize = 13.sp
                )
            },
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
private fun PersonFormDialog(
    title: String,
    initial: SourcePerson?,
    onDismiss: () -> Unit,
    onConfirm: (name: String, phone: String?, bankName: String?, accountNumber: String?, ifsc: String?, notes: String?) -> Unit
) {
    var name by remember { mutableStateOf(initial?.name ?: "") }
    var phone by remember { mutableStateOf(initial?.phone ?: "") }
    var bankName by remember { mutableStateOf(initial?.bankName ?: "") }
    var accountNumber by remember { mutableStateOf(initial?.accountNumber ?: "") }
    var ifsc by remember { mutableStateOf(initial?.ifscOrRouting ?: "") }
    var notes by remember { mutableStateOf(initial?.notes ?: "") }
    AlertDialog(
        onDismissRequest = onDismiss,
        containerColor = PureWhite,
        title = { Text(title, fontWeight = FontWeight.Bold, color = DeepNavy) },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                OutlinedTextField(value = name, onValueChange = { name = it }, label = { Text("Full Name") }, singleLine = true, modifier = Modifier.fillMaxWidth())
                OutlinedTextField(value = phone, onValueChange = { phone = it }, label = { Text("Phone (Optional)") }, singleLine = true, modifier = Modifier.fillMaxWidth())
                OutlinedTextField(value = bankName, onValueChange = { bankName = it }, label = { Text("Bank Name (Optional)") }, singleLine = true, modifier = Modifier.fillMaxWidth())
                OutlinedTextField(value = accountNumber, onValueChange = { accountNumber = it }, label = { Text("Account Number (Optional)") }, singleLine = true, modifier = Modifier.fillMaxWidth())
                OutlinedTextField(value = ifsc, onValueChange = { ifsc = it }, label = { Text("IFSC / Routing (Optional)") }, singleLine = true, modifier = Modifier.fillMaxWidth())
                OutlinedTextField(value = notes, onValueChange = { notes = it }, label = { Text("Notes (Optional)") }, singleLine = true, modifier = Modifier.fillMaxWidth())
            }
        },
        confirmButton = {
            Button(
                onClick = { onConfirm(name, phone, bankName, accountNumber, ifsc, notes) },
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
fun TargetPersonsScreen(
    targetPersons: List<TargetPerson>,
    addTrigger: Int = 0,
    onAddTargetPerson: (name: String, bankName: String, accountNumber: String?, ifsc: String?) -> Unit
) {
    var showAddDialog by remember { mutableStateOf(false) }
    LaunchedEffect(addTrigger) {
        if (addTrigger > 0) showAddDialog = true
    }

    LazyColumn(
        modifier = Modifier
            .fillMaxSize()
            .background(OffWhiteSurface)
            .padding(16.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
            item {
                Text(
                    text = "Target Persons & Banks",
                    fontSize = 18.sp,
                    fontWeight = FontWeight.Bold,
                    color = DeepNavy
                )
                Text(
                    text = "Recipients and bank accounts for outgoing transfers",
                    fontSize = 13.sp,
                    color = MutedSlate
                )
            }

            items(targetPersons) { target ->
                Card(
                    colors = CardDefaults.cardColors(containerColor = PureWhite),
                    border = BorderStroke(1.dp, BorderSlate),
                    shape = RoundedCornerShape(12.dp),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Row(
                        modifier = Modifier.padding(16.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Surface(
                            color = LightBlueTint,
                            shape = RoundedCornerShape(8.dp),
                            modifier = Modifier.size(40.dp)
                        ) {
                            Box(contentAlignment = Alignment.Center) {
                                Icon(Icons.Default.AccountBalance, contentDescription = null, tint = RoyalBlue)
                            }
                        }
                        Spacer(modifier = Modifier.width(12.dp))
                        Column {
                            Text(target.name, fontWeight = FontWeight.SemiBold, fontSize = 15.sp, color = DeepNavy)
                            Text("Bank: ${target.bankName}", fontSize = 13.sp, color = RoyalBlue, fontWeight = FontWeight.Medium)
                            if (!target.accountNumber.isNullOrBlank()) {
                                Text("A/C: ${target.accountNumber}", fontSize = 12.sp, color = MutedSlate)
                            }
                            if (!target.ifscOrRouting.isNullOrBlank()) {
                                Text("IFSC/Routing: ${target.ifscOrRouting}", fontSize = 12.sp, color = MutedSlate)
                            }
                        }
                    }
                }
            }
        }

    if (showAddDialog) {
        var name by remember { mutableStateOf("") }
        var bankName by remember { mutableStateOf("") }
        var accountNumber by remember { mutableStateOf("") }
        var ifsc by remember { mutableStateOf("") }
        AlertDialog(
            onDismissRequest = { showAddDialog = false },
            containerColor = PureWhite,
            title = { Text("Add Target Person & Bank", fontWeight = FontWeight.Bold, color = DeepNavy) },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    OutlinedTextField(value = name, onValueChange = { name = it }, label = { Text("Target Person Name") }, singleLine = true)
                    OutlinedTextField(value = bankName, onValueChange = { bankName = it }, label = { Text("Bank Name") }, singleLine = true)
                    OutlinedTextField(value = accountNumber, onValueChange = { accountNumber = it }, label = { Text("Account Number (Optional)") }, singleLine = true)
                    OutlinedTextField(value = ifsc, onValueChange = { ifsc = it }, label = { Text("IFSC / Routing (Optional)") }, singleLine = true)
                }
            },
            confirmButton = {
                Button(
                    onClick = {
                        onAddTargetPerson(name, bankName, accountNumber, ifsc)
                        showAddDialog = false
                    },
                    enabled = name.isNotBlank() && bankName.isNotBlank(),
                    colors = ButtonDefaults.buttonColors(containerColor = RoyalBlue)
                ) { Text("Save") }
            },
            dismissButton = {
                TextButton(onClick = { showAddDialog = false }) { Text("Cancel", color = MutedSlate) }
            }
        )
    }
}

@Composable
fun AiAssistantScreen(
    messages: List<AiChatMessage>,
    isLoading: Boolean,
    onSendPrompt: (String) -> Unit,
    onBack: (() -> Unit)? = null,
    voiceEnabled: Boolean = false,
    voiceStyle: String = VoiceStylePreset.NATURAL.id,
    voiceName: String = "",
    availableVoices: List<VoiceOption> = emptyList(),
    isSpeaking: Boolean = false,
    speakingLines: List<String> = emptyList(),
    speakingLineIndex: Int = -1,
    speakingWordStart: Int = -1,
    speakingWordEnd: Int = -1,
    onToggleVoice: (Boolean) -> Unit = {},
    onSelectVoice: (String, String) -> Unit = { _, _ -> },
    onPreviewVoice: (String, String) -> Unit = { _, _ -> },
    onSpeakText: (String) -> Unit = {},
    onStopSpeaking: () -> Unit = {}
) {
    var input by remember { mutableStateOf("") }
    var showVoicePicker by remember { mutableStateOf(false) }
    val listState = rememberLazyListState()

    LaunchedEffect(messages.size) {
        if (messages.isNotEmpty()) {
            listState.animateScrollToItem(messages.size - 1)
        }
    }

    if (showVoicePicker) {
        VoicePickerDialog(
            currentStyle = voiceStyle,
            currentVoiceName = voiceName,
            availableVoices = availableVoices,
            onSelectVoice = onSelectVoice,
            onPreviewVoice = onPreviewVoice,
            onStopSpeaking = onStopSpeaking,
            onDismiss = { showVoicePicker = false }
        )
    }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(OffWhiteSurface)
            .statusBarsPadding()
            .navigationBarsPadding()
            .imePadding()
    ) {
        if (isSpeaking && speakingLines.isNotEmpty()) {
            SpokenLinesTeleprompter(
                lines = speakingLines,
                activeIndex = speakingLineIndex,
                activeWordStart = speakingWordStart,
                activeWordEnd = speakingWordEnd,
                onStopSpeaking = onStopSpeaking,
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 12.dp, vertical = 6.dp)
            )
        }

        Surface(color = PureWhite, modifier = Modifier.fillMaxWidth()) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 8.dp, vertical = 10.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                if (onBack != null) {
                    IconButton(onClick = onBack) {
                        Icon(Icons.Default.ArrowBack, contentDescription = "Back", tint = RoyalBlue)
                    }
                } else {
                    Spacer(modifier = Modifier.width(8.dp))
                }
                val chatMood = when {
                    isSpeaking -> MascotMood.SPEAKING
                    isLoading -> MascotMood.THINKING
                    isNightSleepTime() -> MascotMood.SLEEP
                    messages.size > 1 -> MascotMood.HAPPY
                    else -> MascotMood.GREET
                }
                RnsRingAnimatedMascot(
                    mood = chatMood,
                    sizeDp = 50.dp,
                    ringTrackColor = LightBlueTint,
                    ringSweepColor = RoyalBlue
                )
                Spacer(modifier = Modifier.width(10.dp))
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = "Jaya • RNS Banks",
                        fontSize = 18.sp,
                        fontWeight = FontWeight.Bold,
                        color = DeepNavy
                    )
                    Text(
                        text = when {
                            isSpeaking -> "Jaya is speaking..."
                            isLoading -> "Thinking..."
                            else -> "Your friendly banker & balance maintainer"
                        },
                        fontSize = 12.sp,
                        color = MutedSlate
                    )
                }
                IconButton(onClick = { showVoicePicker = true }) {
                    Icon(
                        imageVector = Icons.Default.RecordVoiceOver,
                        contentDescription = "Choose Voice",
                        tint = RoyalBlue
                    )
                }
                IconButton(
                    onClick = {
                        if (isSpeaking) {
                            onStopSpeaking()
                        } else {
                            onToggleVoice(!voiceEnabled)
                        }
                    }
                ) {
                    Icon(
                        imageVector = when {
                            isSpeaking -> Icons.Default.Stop
                            voiceEnabled -> Icons.Default.VolumeUp
                            else -> Icons.Default.VolumeOff
                        },
                        contentDescription = if (isSpeaking) "Stop speaking" else "Toggle auto voice",
                        tint = if (voiceEnabled || isSpeaking) RoyalBlue else MutedSlate
                    )
                }
            }
        }
        HorizontalDivider(color = BorderSlate)

        LazyColumn(
            state = listState,
            modifier = Modifier
                .weight(1f)
                .fillMaxWidth()
                .padding(horizontal = 16.dp, vertical = 12.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            items(messages) { msg ->
                val clipboardManager = LocalClipboardManager.current
                var copied by remember(msg.text) { mutableStateOf(false) }

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = if (msg.isUser) Arrangement.End else Arrangement.Start
                ) {
                    Surface(
                        color = if (msg.isUser) RoyalBlue else PureWhite,
                        border = if (msg.isUser) null else BorderStroke(1.dp, BorderSlate),
                        shape = RoundedCornerShape(12.dp),
                        modifier = Modifier.widthIn(max = 320.dp)
                    ) {
                        Column(modifier = Modifier.padding(12.dp)) {
                            if (msg.isUser) {
                                Text(
                                    text = msg.text,
                                    color = PureWhite,
                                    fontSize = 14.sp
                                )
                            } else {
                                Text(
                                    text = formatAiMarkdown(msg.text),
                                    color = DeepNavy,
                                    fontSize = 14.sp,
                                    lineHeight = 20.sp
                                )
                                Spacer(modifier = Modifier.height(6.dp))
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.End
                                ) {
                                    TextButton(
                                        onClick = { onSpeakText(msg.text) },
                                        contentPadding = PaddingValues(horizontal = 8.dp, vertical = 2.dp),
                                        modifier = Modifier.height(28.dp)
                                    ) {
                                        Icon(
                                            imageVector = Icons.Default.VolumeUp,
                                            contentDescription = "Listen",
                                            tint = RoyalBlue,
                                            modifier = Modifier.size(14.dp)
                                        )
                                        Spacer(modifier = Modifier.width(4.dp))
                                        Text(
                                            text = "Listen",
                                            color = RoyalBlue,
                                            fontSize = 11.sp,
                                            fontWeight = FontWeight.Medium
                                        )
                                    }
                                    Spacer(modifier = Modifier.width(4.dp))
                                    TextButton(
                                        onClick = {
                                            clipboardManager.setText(AnnotatedString(msg.text))
                                            copied = true
                                        },
                                        contentPadding = PaddingValues(horizontal = 8.dp, vertical = 2.dp),
                                        modifier = Modifier.height(28.dp)
                                    ) {
                                        Icon(
                                            imageVector = if (copied) Icons.Default.Check else Icons.Default.ContentCopy,
                                            contentDescription = "Copy response",
                                            tint = RoyalBlue,
                                            modifier = Modifier.size(14.dp)
                                        )
                                        Spacer(modifier = Modifier.width(4.dp))
                                        Text(
                                            text = if (copied) "Copied" else "Copy",
                                            color = RoyalBlue,
                                            fontSize = 11.sp,
                                            fontWeight = FontWeight.Medium
                                        )
                                    }
                                }
                            }
                        }
                    }
                }
            }
            if (isLoading) {
                item {
                    CircularProgressIndicator(
                        color = RoyalBlue,
                        modifier = Modifier.size(24.dp),
                        strokeWidth = 2.dp
                    )
                }
            }
        }

        if (isSpeaking && speakingLines.isNotEmpty()) {
            SpokenLinesTeleprompter(
                lines = speakingLines,
                activeIndex = speakingLineIndex,
                activeWordStart = speakingWordStart,
                activeWordEnd = speakingWordEnd,
                onStopSpeaking = onStopSpeaking,
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 12.dp, vertical = 6.dp)
            )
        }

        Surface(color = PureWhite, modifier = Modifier.fillMaxWidth()) {
            Column {
                HorizontalDivider(color = BorderSlate)
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 12.dp, vertical = 10.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    OutlinedTextField(
                        value = input,
                        onValueChange = { input = it },
                        placeholder = { Text("Ask about balances, masters, or DB...") },
                        maxLines = 3,
                        modifier = Modifier.weight(1f)
                    )
                    Spacer(modifier = Modifier.width(8.dp))
                    IconButton(
                        onClick = {
                            if (input.isNotBlank()) {
                                onSendPrompt(input)
                                input = ""
                            }
                        },
                        enabled = !isLoading && input.isNotBlank()
                    ) {
                        Icon(Icons.Default.Send, contentDescription = "Send", tint = RoyalBlue)
                    }
                }
            }
        }
    }
}

private fun formatAiMarkdown(raw: String): AnnotatedString {
    val lines = raw.lines()
    return buildAnnotatedString {
        lines.forEachIndexed { lineIdx, rawLine ->
            val trimmed = rawLine.trimStart()
            val headingMatch = Regex("^#{1,6}\\s*(.*)$").find(trimmed)
            val isHeading = headingMatch != null
            val cleanLine = when {
                headingMatch != null -> headingMatch.groupValues[1]
                trimmed.matches(Regex("^[-*_]{3,}$")) -> ""
                trimmed.startsWith("* ") -> "• " + trimmed.removePrefix("* ")
                trimmed.startsWith("- ") -> "• " + trimmed.removePrefix("- ")
                else -> rawLine
            }
                .replace("`", "")
                .replace("__", "")

            if (isHeading) {
                withStyle(SpanStyle(fontWeight = FontWeight.Bold, color = RoyalBlue)) {
                    appendBoldSegments(cleanLine.replace("**", "").replace("*", ""))
                }
            } else {
                appendBoldSegments(cleanLine)
            }

            if (lineIdx < lines.lastIndex) {
                append("\n")
            }
        }
    }
}

private fun AnnotatedString.Builder.appendBoldSegments(text: String) {
    var cursor = 0
    while (cursor < text.length) {
        val start = text.indexOf("**", cursor)
        if (start == -1) {
            append(text.substring(cursor).replace("*", ""))
            break
        }
        val end = text.indexOf("**", start + 2)
        if (end == -1) {
            append(text.substring(cursor).replace("**", "").replace("*", ""))
            break
        }
        if (start > cursor) {
            append(text.substring(cursor, start).replace("*", ""))
        }
        withStyle(SpanStyle(fontWeight = FontWeight.Bold)) {
            append(text.substring(start + 2, end).replace("*", ""))
        }
        cursor = end + 2
    }
}

@Composable
fun StockScreen(
    stockBalances: List<StockBalance>,
    totalStockBalance: Double,
    addTrigger: Int = 0,
    onAddStock: (personName: String, accountNumber: String, bankName: String, amount: Double) -> Unit,
    onUpdateStock: (id: Long, personName: String, accountNumber: String, bankName: String, amount: Double) -> Unit,
    onDeleteStock: (id: Long) -> Unit
) {
    val currency = remember { NumberFormat.getCurrencyInstance(Locale("en", "IN")) }
    var showAddDialog by remember { mutableStateOf(false) }
    var editingStock by remember { mutableStateOf<StockBalance?>(null) }
    LaunchedEffect(addTrigger) {
        if (addTrigger > 0) showAddDialog = true
    }

    LazyColumn(
        modifier = Modifier
            .fillMaxSize()
            .background(OffWhiteSurface)
            .padding(16.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
            item {
                Card(
                    colors = CardDefaults.cardColors(containerColor = RoyalBlue),
                    shape = RoundedCornerShape(14.dp),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Column(modifier = Modifier.padding(18.dp)) {
                        Text(
                            text = "TOTAL STOCK BALANCE",
                            color = PureWhite.copy(alpha = 0.8f),
                            fontSize = 11.sp,
                            fontWeight = FontWeight.SemiBold,
                            letterSpacing = 1.sp
                        )
                        Spacer(modifier = Modifier.height(6.dp))
                        Text(
                            text = currency.format(totalStockBalance),
                            color = PureWhite,
                            fontSize = 26.sp,
                            fontWeight = FontWeight.Bold
                        )
                        Spacer(modifier = Modifier.height(4.dp))
                        Text(
                            text = "${stockBalances.size} Separate Account(s)",
                            color = PureWhite.copy(alpha = 0.85f),
                            fontSize = 13.sp
                        )
                    }
                }
            }

            if (stockBalances.isEmpty()) {
                item {
                    Card(
                        colors = CardDefaults.cardColors(containerColor = PureWhite),
                        border = BorderStroke(1.dp, BorderSlate),
                        shape = RoundedCornerShape(12.dp),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Text(
                            text = "No stock balances added yet. Tap + to add a person, account, bank name, and amount.",
                            color = MutedSlate,
                            fontSize = 13.sp,
                            modifier = Modifier.padding(16.dp)
                        )
                    }
                }
            } else {
                items(stockBalances) { stock ->
                    Card(
                        colors = CardDefaults.cardColors(containerColor = PureWhite),
                        border = BorderStroke(1.dp, BorderSlate),
                        shape = RoundedCornerShape(12.dp),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Row(
                            modifier = Modifier
                                .padding(16.dp)
                                .fillMaxWidth(),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.SpaceBetween
                        ) {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                modifier = Modifier.weight(1f)
                            ) {
                                Surface(
                                    color = LightBlueTint,
                                    shape = RoundedCornerShape(8.dp),
                                    modifier = Modifier.size(40.dp)
                                ) {
                                    Box(contentAlignment = Alignment.Center) {
                                        Icon(
                                            Icons.Default.AccountBalanceWallet,
                                            contentDescription = null,
                                            tint = RoyalBlue
                                        )
                                    }
                                }
                                Spacer(modifier = Modifier.width(12.dp))
                                Column {
                                    Text(
                                        text = stock.personName,
                                        fontWeight = FontWeight.SemiBold,
                                        fontSize = 15.sp,
                                        color = DeepNavy
                                    )
                                    Text(
                                        text = stock.bankName,
                                        fontSize = 13.sp,
                                        color = RoyalBlue,
                                        fontWeight = FontWeight.Medium
                                    )
                                    Text(
                                        text = "A/C: ${stock.accountNumber}",
                                        fontSize = 12.sp,
                                        color = MutedSlate
                                    )
                                }
                            }
                            Column(horizontalAlignment = Alignment.End) {
                                Text(
                                    text = currency.format(stock.amount),
                                    fontWeight = FontWeight.Bold,
                                    fontSize = 15.sp,
                                    color = DeepNavy
                                )
                                Row {
                                    IconButton(
                                        onClick = { editingStock = stock },
                                        modifier = Modifier.size(32.dp)
                                    ) {
                                        Icon(
                                            Icons.Default.Edit,
                                            contentDescription = "Edit",
                                            tint = RoyalBlue,
                                            modifier = Modifier.size(18.dp)
                                        )
                                    }
                                    IconButton(
                                        onClick = { onDeleteStock(stock.id) },
                                        modifier = Modifier.size(32.dp)
                                    ) {
                                        Icon(
                                            Icons.Default.Delete,
                                            contentDescription = "Delete",
                                            tint = ErrorRed,
                                            modifier = Modifier.size(18.dp)
                                        )
                                    }
                                }
                            }
                        }
                    }
                }
            }
        }

    if (showAddDialog) {
        StockDialog(
            title = "Add Stock Balance",
            initial = null,
            onDismiss = { showAddDialog = false },
            onConfirm = { personName, accountNumber, bankName, amount ->
                onAddStock(personName, accountNumber, bankName, amount)
                showAddDialog = false
            }
        )
    }

    editingStock?.let { current ->
        StockDialog(
            title = "Edit Stock Balance",
            initial = current,
            onDismiss = { editingStock = null },
            onConfirm = { personName, accountNumber, bankName, amount ->
                onUpdateStock(current.id, personName, accountNumber, bankName, amount)
                editingStock = null
            }
        )
    }
}

@Composable
private fun StockDialog(
    title: String,
    initial: StockBalance?,
    onDismiss: () -> Unit,
    onConfirm: (personName: String, accountNumber: String, bankName: String, amount: Double) -> Unit
) {
    var personName by remember { mutableStateOf(initial?.personName ?: "") }
    var accountNumber by remember { mutableStateOf(initial?.accountNumber ?: "") }
    var bankName by remember { mutableStateOf(initial?.bankName ?: "") }
    var amountText by remember { mutableStateOf(initial?.amount?.toString() ?: "") }

    AlertDialog(
        onDismissRequest = onDismiss,
        containerColor = PureWhite,
        title = { Text(title, fontWeight = FontWeight.Bold, color = DeepNavy) },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                OutlinedTextField(
                    value = personName,
                    onValueChange = { personName = it },
                    label = { Text("Person Name") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
                OutlinedTextField(
                    value = accountNumber,
                    onValueChange = { accountNumber = it },
                    label = { Text("Account Number") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
                OutlinedTextField(
                    value = bankName,
                    onValueChange = { bankName = it },
                    label = { Text("Bank Name") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
                OutlinedTextField(
                    value = amountText,
                    onValueChange = { amountText = it },
                    label = { Text("Amount") },
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
            }
        },
        confirmButton = {
            val amount = amountText.toDoubleOrNull()
            Button(
                onClick = {
                    if (amount != null && amount >= 0) {
                        onConfirm(personName, accountNumber, bankName, amount)
                    }
                },
                enabled = personName.isNotBlank() && accountNumber.isNotBlank() && bankName.isNotBlank() && (amount != null && amount >= 0),
                colors = ButtonDefaults.buttonColors(containerColor = RoyalBlue)
            ) {
                Text("Save")
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) {
                Text("Cancel", color = MutedSlate)
            }
        }
    )
}

@Composable
fun TransactionsWithBankScreen(
    uiState: RnsUiState,
    addTrigger: Int = 0,
    onRecordTransaction: (sourceId: Long, targetId: Long?, bankName: String?, type: String, amount: Double, note: String?) -> Unit,
    onUpdateTransaction: (id: Long, sourceId: Long, targetId: Long?, bankName: String?, type: String, amount: Double, note: String?) -> Unit,
    onDeleteTransaction: (id: Long) -> Unit
) {
    val currency = remember { NumberFormat.getCurrencyInstance(Locale("en", "IN")) }
    var selectedBankFilter by remember { mutableStateOf("All Banks") }
    var showReceiveDialog by remember { mutableStateOf(false) }
    var showSendDialog by remember { mutableStateOf(false) }
    var editingTx by remember { mutableStateOf<BalanceTransaction?>(null) }
    var deletingTx by remember { mutableStateOf<BalanceTransaction?>(null) }
    LaunchedEffect(addTrigger) {
        if (addTrigger > 0 && uiState.sourcePersons.isNotEmpty()) {
            showReceiveDialog = true
        }
    }

    val availableBanks = remember(uiState.sourcePersons, uiState.targetPersons, uiState.stockBalances, uiState.transactions) {
        (uiState.sourcePersons.mapNotNull { it.bankName } +
            uiState.targetPersons.map { it.bankName } +
            uiState.stockBalances.map { it.bankName } +
            uiState.transactions.mapNotNull { it.bankName } +
            listOf("HDFC Bank", "SBI", "ICICI Bank", "Axis Bank", "Kotak Bank", "Cash"))
            .map { it.trim() }
            .filter { it.isNotEmpty() }
            .distinct()
    }

    val filterOptions = remember(uiState.transactions, uiState.sourcePersons, uiState.targetPersons) {
        val usedBanks = uiState.transactions.mapNotNull { tx ->
            tx.bankName?.takeIf { it.isNotBlank() }
                ?: uiState.sourcePersons.find { it.id == tx.targetPersonId }?.bankName?.takeIf { it.isNotBlank() }
                ?: uiState.targetPersons.find { it.id == tx.targetPersonId }?.bankName
        }.distinct()
        listOf("All Banks") + usedBanks
    }

    val filteredTransactions = remember(uiState.transactions, selectedBankFilter, uiState.sourcePersons, uiState.targetPersons) {
        if (selectedBankFilter == "All Banks") {
            uiState.transactions
        } else {
            uiState.transactions.filter { tx ->
                val bank = tx.bankName?.takeIf { it.isNotBlank() }
                    ?: uiState.sourcePersons.find { it.id == tx.targetPersonId }?.bankName?.takeIf { it.isNotBlank() }
                    ?: uiState.targetPersons.find { it.id == tx.targetPersonId }?.bankName
                bank == selectedBankFilter
            }
        }
    }

    LazyColumn(
        modifier = Modifier
            .fillMaxSize()
            .background(OffWhiteSurface)
            .padding(16.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        item {
            LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                items(filterOptions) { bank ->
                    FilterChip(
                        selected = selectedBankFilter == bank,
                        onClick = { selectedBankFilter = bank },
                        label = { Text(bank, fontSize = 12.sp) },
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

        if (filteredTransactions.isEmpty()) {
            item {
                Card(
                    colors = CardDefaults.cardColors(containerColor = PureWhite),
                    border = BorderStroke(1.dp, BorderSlate),
                    shape = RoundedCornerShape(12.dp),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Text(
                        text = "No transactions recorded yet.",
                        color = MutedSlate,
                        fontSize = 13.sp,
                        modifier = Modifier.padding(16.dp)
                    )
                }
            }
        } else {
            items(filteredTransactions) { tx ->
                val sourceName = uiState.sourcePersons.find { it.id == tx.sourcePersonId }?.name ?: "Person #${tx.sourcePersonId}"
                val targetPerson = uiState.sourcePersons.find { it.id == tx.targetPersonId }
                val legacyTarget = uiState.targetPersons.find { it.id == tx.targetPersonId }
                val targetName = targetPerson?.name ?: legacyTarget?.name
                val bankLabel = tx.bankName?.takeIf { it.isNotBlank() } ?: targetPerson?.bankName ?: legacyTarget?.bankName ?: "Direct"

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
                                Text(
                                    text = if (targetName != null) "$sourceName -> $targetName" else sourceName,
                                    fontWeight = FontWeight.SemiBold,
                                    fontSize = 14.sp,
                                    color = DeepNavy
                                )
                                Text(
                                    text = "Bank: $bankLabel" + (if (!tx.note.isNullOrBlank()) " | ${tx.note}" else ""),
                                    fontSize = 12.sp,
                                    color = MutedSlate
                                )
                                val dateStr = formatTxDateTime(tx.createdAt)
                                if (dateStr.isNotEmpty()) {
                                    Text(text = dateStr, fontSize = 11.sp, color = MutedSlate)
                                }
                            }
                        }
                        Column(horizontalAlignment = Alignment.End) {
                            Text(
                                text = (if (tx.type == "RECEIVED") "+ " else "- ") + currency.format(tx.amount),
                                fontWeight = FontWeight.Bold,
                                fontSize = 14.sp,
                                color = if (tx.type == "RECEIVED") SuccessGreen else DeepNavy
                            )
                            Row {
                                IconButton(
                                    onClick = { editingTx = tx },
                                    modifier = Modifier.size(32.dp)
                                ) {
                                    Icon(Icons.Default.Edit, contentDescription = "Edit", tint = RoyalBlue, modifier = Modifier.size(18.dp))
                                }
                                IconButton(
                                    onClick = { deletingTx = tx },
                                    modifier = Modifier.size(32.dp)
                                ) {
                                    Icon(Icons.Default.Delete, contentDescription = "Delete", tint = ErrorRed, modifier = Modifier.size(18.dp))
                                }
                            }
                        }
                    }
                }
            }
        }
    }

    if (showReceiveDialog) {
        TransactionDialog(
            title = "Receive Money",
            sourcePersons = uiState.sourcePersons,
            targetPersons = uiState.sourcePersons,
            availableBanks = availableBanks,
            requireTarget = false,
            initialType = "RECEIVED",
            allowTypeSwitch = false,
            onDismiss = { showReceiveDialog = false },
            onConfirm = { sourceId, targetId, bankName, type, amount, note ->
                onRecordTransaction(sourceId, targetId, bankName, type, amount, note)
                showReceiveDialog = false
            }
        )
    }

    if (showSendDialog) {
        TransactionDialog(
            title = "Send Money (From -> To)",
            sourcePersons = uiState.sourcePersons,
            targetPersons = uiState.sourcePersons,
            availableBanks = availableBanks,
            requireTarget = false,
            initialType = "SENT",
            allowTypeSwitch = false,
            onDismiss = { showSendDialog = false },
            onConfirm = { sourceId, targetId, bankName, type, amount, note ->
                onRecordTransaction(sourceId, targetId, bankName, type, amount, note)
                showSendDialog = false
            }
        )
    }

    editingTx?.let { tx ->
        TransactionDialog(
            title = "Edit Transaction",
            sourcePersons = uiState.sourcePersons,
            targetPersons = uiState.sourcePersons,
            availableBanks = availableBanks,
            requireTarget = false,
            initialSourceId = tx.sourcePersonId,
            initialTargetId = tx.targetPersonId,
            initialBankName = tx.bankName,
            initialType = tx.type,
            allowTypeSwitch = true,
            initialAmount = tx.amount,
            initialNote = tx.note,
            onDismiss = { editingTx = null },
            onConfirm = { sourceId, targetId, bankName, type, amount, note ->
                onUpdateTransaction(tx.id, sourceId, targetId, bankName, type, amount, note)
                editingTx = null
            }
        )
    }

    deletingTx?.let { tx ->
        AlertDialog(
            onDismissRequest = { deletingTx = null },
            containerColor = PureWhite,
            title = { Text("Delete Transaction?", fontWeight = FontWeight.Bold, color = DeepNavy) },
            text = {
                Text(
                    "Delete this ${tx.type.lowercase()} entry of ${currency.format(tx.amount)}?",
                    color = MutedSlate,
                    fontSize = 13.sp
                )
            },
            confirmButton = {
                Button(
                    onClick = {
                        onDeleteTransaction(tx.id)
                        deletingTx = null
                    },
                    colors = ButtonDefaults.buttonColors(containerColor = ErrorRed)
                ) { Text("Delete") }
            },
            dismissButton = {
                TextButton(onClick = { deletingTx = null }) { Text("Cancel", color = MutedSlate) }
            }
        )
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun StockInvestedScreen(
    uiState: RnsUiState,
    addTrigger: Int = 0,
    onAddInvestment: (
        investedForName: String,
        isSelfAmount: Boolean,
        sourcePersonId: Long?,
        sourceBankName: String?,
        investmentType: String,
        title: String,
        amount: Double,
        note: String?
    ) -> Unit,
    onUpdateInvestment: (
        id: Long,
        investedForName: String,
        sourceBankName: String?,
        investmentType: String,
        title: String,
        amount: Double,
        note: String?
    ) -> Unit,
    onDeleteInvestment: (id: Long) -> Unit
) {
    val stockInvestments = uiState.stockInvestments
    val totalInvestedBalance = uiState.totalInvestedBalance
    val currency = remember { NumberFormat.getCurrencyInstance(Locale("en", "IN")) }
    var showAddDialog by remember { mutableStateOf(false) }
    var editingInv by remember { mutableStateOf<com.rns.balancemaintainer.data.model.StockInvestment?>(null) }
    LaunchedEffect(addTrigger) {
        if (addTrigger > 0) showAddDialog = true
    }

    val availableBanks = remember(uiState.sourcePersons, uiState.targetPersons, uiState.stockBalances, uiState.transactions) {
        (uiState.sourcePersons.mapNotNull { it.bankName } +
            uiState.targetPersons.map { it.bankName } +
            uiState.stockBalances.map { it.bankName } +
            uiState.transactions.mapNotNull { it.bankName } +
            listOf("HDFC Bank", "SBI", "ICICI Bank", "Axis Bank", "Kotak Bank", "Cash"))
            .map { it.trim() }
            .filter { it.isNotEmpty() }
            .distinct()
    }

    val groupedByPerson = remember(stockInvestments, uiState.stockBalances) {
        stockInvestments.groupBy { inv ->
            inv.investedForName?.takeIf { it.isNotBlank() }
                ?: uiState.stockBalances.find { it.id == inv.stockBalanceId }?.personName
                ?: "Self"
        }
    }

    LazyColumn(
        modifier = Modifier
            .fillMaxSize()
            .background(OffWhiteSurface)
            .padding(16.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        item {
            Card(
                colors = CardDefaults.cardColors(containerColor = RoyalBlue),
                shape = RoundedCornerShape(14.dp),
                modifier = Modifier.fillMaxWidth()
            ) {
                Column(modifier = Modifier.padding(18.dp)) {
                    Text(
                        text = "TOTAL INVESTED (IPO & STOCK)",
                        color = PureWhite.copy(alpha = 0.8f),
                        fontSize = 11.sp,
                        fontWeight = FontWeight.SemiBold,
                        letterSpacing = 1.sp
                    )
                    Spacer(modifier = Modifier.height(6.dp))
                    Text(
                        text = currency.format(totalInvestedBalance),
                        color = PureWhite,
                        fontSize = 26.sp,
                        fontWeight = FontWeight.Bold
                    )
                    Spacer(modifier = Modifier.height(4.dp))
                    Text(
                        text = "${stockInvestments.size} Investment(s) Recorded",
                        color = PureWhite.copy(alpha = 0.85f),
                        fontSize = 13.sp
                    )
                }
            }
        }

        if (stockInvestments.isEmpty()) {
            item {
                Card(
                    colors = CardDefaults.cardColors(containerColor = PureWhite),
                    border = BorderStroke(1.dp, BorderSlate),
                    shape = RoundedCornerShape(12.dp),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Text(
                        text = "No investments recorded yet. Tap + -> Add Investment to add an IPO or Stock investment.",
                        color = MutedSlate,
                        fontSize = 13.sp,
                        modifier = Modifier.padding(16.dp)
                    )
                }
            }
        } else {
            item {
                Text(
                    text = "Invested by Name",
                    fontSize = 15.sp,
                    fontWeight = FontWeight.Bold,
                    color = DeepNavy
                )
            }

            items(groupedByPerson.entries.toList()) { (personName, entries) ->
                val personTotal = entries.sumOf { it.investedAmount }
                Card(
                    colors = CardDefaults.cardColors(containerColor = PureWhite),
                    border = BorderStroke(1.dp, BorderSlate),
                    shape = RoundedCornerShape(12.dp),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Row(
                        modifier = Modifier.padding(14.dp).fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.weight(1f)) {
                            Surface(
                                color = LightBlueTint,
                                shape = RoundedCornerShape(8.dp),
                                modifier = Modifier.size(36.dp)
                            ) {
                                Box(contentAlignment = Alignment.Center) {
                                    Icon(Icons.Default.TrendingUp, contentDescription = null, tint = RoyalBlue, modifier = Modifier.size(18.dp))
                                }
                            }
                            Spacer(modifier = Modifier.width(10.dp))
                            Column {
                                Text(personName, fontWeight = FontWeight.SemiBold, fontSize = 14.sp, color = DeepNavy)
                                Text("${entries.size} investment(s)", fontSize = 12.sp, color = MutedSlate)
                            }
                        }
                        Text(
                            text = currency.format(personTotal),
                            fontWeight = FontWeight.Bold,
                            fontSize = 15.sp,
                            color = RoyalBlue
                        )
                    }
                }
            }

            item {
                Text(
                    text = "Investment Entries",
                    fontSize = 15.sp,
                    fontWeight = FontWeight.Bold,
                    color = DeepNavy
                )
            }

            items(stockInvestments) { inv ->
                val investedFor = inv.investedForName?.takeIf { it.isNotBlank() }
                    ?: uiState.stockBalances.find { it.id == inv.stockBalanceId }?.personName
                    ?: "Self"
                val sourcePerson = uiState.sourcePersons.find { it.id == inv.sourcePersonId }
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
                                Surface(
                                    color = LightBlueTint,
                                    shape = RoundedCornerShape(6.dp)
                                ) {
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
                            Text(
                                text = "In Name: $investedFor",
                                fontSize = 12.sp,
                                color = MutedSlate
                            )
                            Text(
                                text = if (inv.isSelfAmount || sourcePerson == null) {
                                    "Source: Self Amount" + (inv.sourceBankName?.let { " ($it)" } ?: "")
                                } else {
                                    "Deducted from: ${sourcePerson.name}" + (inv.sourceBankName?.let { " ($it)" } ?: "")
                                },
                                fontSize = 12.sp,
                                color = if (inv.isSelfAmount || sourcePerson == null) RoyalBlue else ErrorRed
                            )
                            if (!inv.note.isNullOrBlank()) {
                                Text(inv.note, fontSize = 12.sp, color = MutedSlate)
                            }
                        }
                        Column(horizontalAlignment = Alignment.End) {
                            Text(
                                text = currency.format(inv.investedAmount),
                                fontWeight = FontWeight.Bold,
                                fontSize = 14.sp,
                                color = DeepNavy
                            )
                            Row {
                                IconButton(
                                    onClick = { editingInv = inv },
                                    modifier = Modifier.size(32.dp)
                                ) {
                                    Icon(Icons.Default.Edit, contentDescription = "Edit / Rename", tint = RoyalBlue, modifier = Modifier.size(18.dp))
                                }
                                IconButton(
                                    onClick = { onDeleteInvestment(inv.id) },
                                    modifier = Modifier.size(32.dp)
                                ) {
                                    Icon(Icons.Default.Delete, contentDescription = "Delete", tint = ErrorRed, modifier = Modifier.size(18.dp))
                                }
                            }
                        }
                    }
                }
            }
        }
    }

    if (showAddDialog) {
        var investedForName by remember { mutableStateOf(uiState.sourcePersons.firstOrNull()?.name ?: "") }
        var nameDropdownExpanded by remember { mutableStateOf(false) }
        var isSelfAmount by remember { mutableStateOf(false) }
        var selectedSource by remember { mutableStateOf(uiState.sourceSummaries.firstOrNull()) }
        var sourceExpanded by remember { mutableStateOf(false) }
        var sourceBank by remember { mutableStateOf(availableBanks.firstOrNull() ?: "") }
        var bankExpanded by remember { mutableStateOf(false) }
        var investmentType by remember { mutableStateOf("Stock") }
        var title by remember { mutableStateOf("") }
        var amountText by remember { mutableStateOf("") }
        var note by remember { mutableStateOf("") }

        AlertDialog(
            onDismissRequest = { showAddDialog = false },
            containerColor = PureWhite,
            title = { Text("Add Stock / IPO Investment", fontWeight = FontWeight.Bold, color = DeepNavy) },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    // 1. In whose name we are investing (pick from Persons or type)
                    ExposedDropdownMenuBox(
                        expanded = nameDropdownExpanded,
                        onExpandedChange = { nameDropdownExpanded = it }
                    ) {
                        OutlinedTextField(
                            value = investedForName,
                            onValueChange = { investedForName = it },
                            label = { Text("In Whose Name Investing") },
                            trailingIcon = { ExposedDropdownMenuDefaults.TrailingIcon(expanded = nameDropdownExpanded) },
                            singleLine = true,
                            modifier = Modifier.menuAnchor().fillMaxWidth()
                        )
                        if (uiState.sourcePersons.isNotEmpty()) {
                            ExposedDropdownMenu(
                                expanded = nameDropdownExpanded,
                                onDismissRequest = { nameDropdownExpanded = false }
                            ) {
                                uiState.sourcePersons.forEach { person ->
                                    DropdownMenuItem(
                                        text = { Text(person.name) },
                                        onClick = {
                                            investedForName = person.name
                                            nameDropdownExpanded = false
                                        }
                                    )
                                }
                            }
                        }
                    }

                    // 2. Toggle: Self Amount vs From Person's Account
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        FilterChip(
                            selected = !isSelfAmount,
                            onClick = { isSelfAmount = false },
                            label = { Text("From Person", fontSize = 12.sp, fontWeight = FontWeight.SemiBold) },
                            colors = FilterChipDefaults.filterChipColors(
                                selectedContainerColor = RoyalBlue,
                                selectedLabelColor = PureWhite,
                                containerColor = OffWhiteSurface,
                                labelColor = DeepNavy
                            )
                        )
                        FilterChip(
                            selected = isSelfAmount,
                            onClick = { isSelfAmount = true },
                            label = { Text("Self Amount", fontSize = 12.sp, fontWeight = FontWeight.SemiBold) },
                            colors = FilterChipDefaults.filterChipColors(
                                selectedContainerColor = RoyalBlue,
                                selectedLabelColor = PureWhite,
                                containerColor = OffWhiteSurface,
                                labelColor = DeepNavy
                            )
                        )
                    }

                    if (!isSelfAmount && uiState.sourceSummaries.isNotEmpty()) {
                        ExposedDropdownMenuBox(
                            expanded = sourceExpanded,
                            onExpandedChange = { sourceExpanded = it }
                        ) {
                            OutlinedTextField(
                                value = selectedSource?.let {
                                    "${it.person.name} (Bal: ${currency.format(it.currentBalance)})"
                                } ?: "Select Person",
                                onValueChange = {},
                                readOnly = true,
                                label = { Text("From Whose Account") },
                                trailingIcon = { ExposedDropdownMenuDefaults.TrailingIcon(expanded = sourceExpanded) },
                                modifier = Modifier.menuAnchor().fillMaxWidth()
                            )
                            ExposedDropdownMenu(
                                expanded = sourceExpanded,
                                onDismissRequest = { sourceExpanded = false }
                            ) {
                                uiState.sourceSummaries.forEach { summary ->
                                    DropdownMenuItem(
                                        text = { Text("${summary.person.name} (Bal: ${currency.format(summary.currentBalance)})") },
                                        onClick = {
                                            selectedSource = summary
                                            if (!summary.person.bankName.isNullOrBlank()) {
                                                sourceBank = summary.person.bankName
                                            }
                                            sourceExpanded = false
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
                            value = sourceBank,
                            onValueChange = { sourceBank = it },
                            label = { Text("Bank Account") },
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
                                        sourceBank = bank
                                        bankExpanded = false
                                    }
                                )
                            }
                        }
                    }

                    // 3. IPO or Stock toggle
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        listOf("Stock", "IPO").forEach { typeOption ->
                            FilterChip(
                                selected = investmentType == typeOption,
                                onClick = { investmentType = typeOption },
                                label = { Text(typeOption, fontWeight = FontWeight.SemiBold) },
                                colors = FilterChipDefaults.filterChipColors(
                                    selectedContainerColor = RoyalBlue,
                                    selectedLabelColor = PureWhite,
                                    containerColor = OffWhiteSurface,
                                    labelColor = DeepNavy
                                )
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
                val amount = amountText.toDoubleOrNull()
                Button(
                    onClick = {
                        if (amount != null && amount > 0) {
                            onAddInvestment(
                                investedForName.trim().ifEmpty { "Self" },
                                isSelfAmount,
                                if (isSelfAmount) null else selectedSource?.person?.id,
                                sourceBank.trim().ifEmpty { null },
                                investmentType,
                                title.trim().ifEmpty { investmentType },
                                amount,
                                note
                            )
                            showAddDialog = false
                        }
                    },
                    enabled = (amount != null && amount > 0),
                    colors = ButtonDefaults.buttonColors(containerColor = RoyalBlue)
                ) { Text("Save") }
            },
            dismissButton = {
                TextButton(onClick = { showAddDialog = false }) { Text("Cancel", color = MutedSlate) }
            }
        )
    }

    editingInv?.let { current ->
        var editForName by remember { mutableStateOf(current.investedForName ?: "") }
        var editType by remember { mutableStateOf(current.investmentType) }
        var editTitle by remember { mutableStateOf(current.investmentTitle) }
        var editBank by remember { mutableStateOf(current.sourceBankName ?: "") }
        var editAmountText by remember { mutableStateOf(current.investedAmount.toString()) }
        var editNote by remember { mutableStateOf(current.note ?: "") }

        AlertDialog(
            onDismissRequest = { editingInv = null },
            containerColor = PureWhite,
            title = { Text("Edit / Rename Investment", fontWeight = FontWeight.Bold, color = DeepNavy) },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    OutlinedTextField(
                        value = editForName,
                        onValueChange = { editForName = it },
                        label = { Text("In Whose Name Investing (Optional)") },
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth()
                    )
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        listOf("Stock", "IPO").forEach { typeOption ->
                            FilterChip(
                                selected = editType == typeOption,
                                onClick = { editType = typeOption },
                                label = { Text(typeOption, fontWeight = FontWeight.SemiBold) },
                                colors = FilterChipDefaults.filterChipColors(
                                    selectedContainerColor = RoyalBlue,
                                    selectedLabelColor = PureWhite,
                                    containerColor = OffWhiteSurface,
                                    labelColor = DeepNavy
                                )
                            )
                        }
                    }
                    OutlinedTextField(
                        value = editTitle,
                        onValueChange = { editTitle = it },
                        label = { Text("$editType Name (Optional)") },
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth()
                    )
                    OutlinedTextField(
                        value = editBank,
                        onValueChange = { editBank = it },
                        label = { Text("Bank Account (Optional)") },
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth()
                    )
                    OutlinedTextField(
                        value = editAmountText,
                        onValueChange = { editAmountText = it },
                        label = { Text("Invested Amount") },
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth()
                    )
                    OutlinedTextField(
                        value = editNote,
                        onValueChange = { editNote = it },
                        label = { Text("Note (Optional)") },
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth()
                    )
                }
            },
            confirmButton = {
                val amount = editAmountText.toDoubleOrNull()
                Button(
                    onClick = {
                        if (amount != null && amount > 0) {
                            onUpdateInvestment(
                                current.id,
                                editForName,
                                editBank,
                                editType,
                                editTitle,
                                amount,
                                editNote
                            )
                            editingInv = null
                        }
                    },
                    enabled = (amount != null && amount > 0),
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
fun SettingsScreen(
    uiState: RnsUiState,
    onUpdateDisplayName: (String) -> Unit,
    onUpdateDashboardPrefs: ((DashboardPreferences) -> DashboardPreferences) -> Unit,
    onTogglePersonOnDashboard: (Long) -> Unit,
    onClearAllData: () -> Unit,
    onLogout: () -> Unit,
    onDismissStatus: () -> Unit,
    availableVoices: List<VoiceOption> = emptyList(),
    onPreviewVoice: (String, String) -> Unit = { _, _ -> },
    onStopSpeaking: () -> Unit = {}
) {
    val user = uiState.currentUser ?: return
    var displayNameInput by remember(user.displayName) { mutableStateOf(user.displayName) }
    var showClearConfirm by remember { mutableStateOf(false) }
    var showLogoutConfirm by remember { mutableStateOf(false) }
    var showVoicePicker by remember { mutableStateOf(false) }

    if (showVoicePicker) {
        val dash = uiState.dashboardPrefs
        VoicePickerDialog(
            currentStyle = dash.voiceStyle,
            currentVoiceName = dash.voiceName,
            availableVoices = availableVoices,
            onSelectVoice = { style, vName ->
                onUpdateDashboardPrefs { it.copy(voiceStyle = style, voiceName = vName) }
            },
            onPreviewVoice = onPreviewVoice,
            onStopSpeaking = onStopSpeaking,
            onDismiss = { showVoicePicker = false }
        )
    }

    LazyColumn(
        modifier = Modifier
            .fillMaxSize()
            .background(OffWhiteSurface)
            .padding(16.dp),
        verticalArrangement = Arrangement.spacedBy(16.dp)
    ) {
        if (uiState.statusMessage != null) {
            item {
                Surface(
                    color = LightBlueTint,
                    shape = RoundedCornerShape(10.dp),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Row(
                        modifier = Modifier.padding(horizontal = 14.dp, vertical = 10.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        Text(
                            text = uiState.statusMessage,
                            color = RoyalBlue,
                            fontSize = 13.sp,
                            modifier = Modifier.weight(1f)
                        )
                        TextButton(onClick = onDismissStatus) {
                            Text("OK", color = RoyalBlue)
                        }
                    }
                }
            }
        }

        // Profile Card
        item {
            Card(
                colors = CardDefaults.cardColors(containerColor = PureWhite),
                border = BorderStroke(1.dp, BorderSlate),
                shape = RoundedCornerShape(12.dp),
                modifier = Modifier.fillMaxWidth()
            ) {
                Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
                    Text(
                        text = "Profile Options",
                        fontSize = 16.sp,
                        fontWeight = FontWeight.Bold,
                        color = DeepNavy
                    )
                    OutlinedTextField(
                        value = user.email,
                        onValueChange = {},
                        readOnly = true,
                        label = { Text("Account Email") },
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth()
                    )
                    OutlinedTextField(
                        value = displayNameInput,
                        onValueChange = { displayNameInput = it },
                        label = { Text("Display Name") },
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth()
                    )
                    Button(
                        onClick = { onUpdateDisplayName(displayNameInput) },
                        enabled = !uiState.isLoading && displayNameInput.isNotBlank() && displayNameInput.trim() != user.displayName,
                        colors = ButtonDefaults.buttonColors(containerColor = RoyalBlue),
                        shape = RoundedCornerShape(10.dp),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Text("Update Profile Name", fontWeight = FontWeight.SemiBold)
                    }
                }
            }
        }

        // Dashboard Customization Card
        item {
            val dashPrefs = uiState.dashboardPrefs
            Card(
                colors = CardDefaults.cardColors(containerColor = PureWhite),
                border = BorderStroke(1.dp, BorderSlate),
                shape = RoundedCornerShape(12.dp),
                modifier = Modifier.fillMaxWidth()
            ) {
                Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text(
                        text = "Dashboard Customization",
                        fontSize = 16.sp,
                        fontWeight = FontWeight.Bold,
                        color = DeepNavy
                    )
                    Text(
                        text = "Choose what sections and person balances appear on your Dashboard",
                        fontSize = 12.sp,
                        color = MutedSlate
                    )

                    DashboardToggleRow("KPI Summary Grid", dashPrefs.showKpiGrid) { checked ->
                        onUpdateDashboardPrefs { it.copy(showKpiGrid = checked) }
                    }
                    DashboardToggleRow("Person Balances Section", dashPrefs.showPersonBalances) { checked ->
                        onUpdateDashboardPrefs { it.copy(showPersonBalances = checked) }
                    }
                    DashboardToggleRow("Recent Transactions", dashPrefs.showRecentTransactions) { checked ->
                        onUpdateDashboardPrefs { it.copy(showRecentTransactions = checked) }
                    }
                    HorizontalDivider(color = BorderSlate, modifier = Modifier.padding(vertical = 4.dp))
                    DashboardToggleRow("Voice Companion (Mic & Speaker)", dashPrefs.voiceCompanionEnabled) { checked ->
                        onUpdateDashboardPrefs { it.copy(voiceCompanionEnabled = checked) }
                    }

                    val activePreset = VoiceStylePreset.fromId(dashPrefs.voiceStyle)
                    val activeVoiceLabel = if (dashPrefs.voiceName.isNotBlank()) {
                        availableVoices.firstOrNull { it.name == dashPrefs.voiceName }?.label ?: "Custom Device Voice"
                    } else {
                        activePreset.label
                    }
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(top = 4.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = "Chat & Companion Voice",
                                fontSize = 14.sp,
                                fontWeight = FontWeight.SemiBold,
                                color = DeepNavy
                            )
                            Text(
                                text = activeVoiceLabel,
                                fontSize = 12.sp,
                                color = RoyalBlue
                            )
                        }
                        Row(horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                            IconButton(
                                onClick = { onPreviewVoice(dashPrefs.voiceStyle, dashPrefs.voiceName) }
                            ) {
                                Icon(
                                    imageVector = Icons.Default.PlayArrow,
                                    contentDescription = "Test voice",
                                    tint = RoyalBlue
                                )
                            }
                            OutlinedButton(
                                onClick = { showVoicePicker = true },
                                contentPadding = PaddingValues(horizontal = 12.dp, vertical = 6.dp)
                            ) {
                                Text("Choose", fontSize = 12.sp, color = RoyalBlue)
                            }
                        }
                    }

                    if (uiState.sourcePersons.isNotEmpty()) {
                        HorizontalDivider(color = BorderSlate, modifier = Modifier.padding(vertical = 4.dp))
                        Text(
                            text = "Persons Shown on Dashboard",
                            fontSize = 13.sp,
                            fontWeight = FontWeight.SemiBold,
                            color = DeepNavy
                        )
                        uiState.sourcePersons.forEach { person ->
                            val isVisible = person.id !in dashPrefs.hiddenPersonIds
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.SpaceBetween
                            ) {
                                Text(person.name, fontSize = 14.sp, color = DeepNavy)
                                Checkbox(
                                    checked = isVisible,
                                    onCheckedChange = { onTogglePersonOnDashboard(person.id) },
                                    colors = CheckboxDefaults.colors(checkedColor = RoyalBlue)
                                )
                            }
                        }
                    }
                }
            }
        }

        // Data & Session Actions
        item {
            Card(
                colors = CardDefaults.cardColors(containerColor = PureWhite),
                border = BorderStroke(1.dp, BorderSlate),
                shape = RoundedCornerShape(12.dp),
                modifier = Modifier.fillMaxWidth()
            ) {
                Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
                    Text(
                        text = "Data & Session",
                        fontSize = 16.sp,
                        fontWeight = FontWeight.Bold,
                        color = DeepNavy
                    )
                    Text(
                        text = "Your login session stays active on this device until you manually sign out.",
                        fontSize = 12.sp,
                        color = MutedSlate
                    )
                    OutlinedButton(
                        onClick = { showClearConfirm = true },
                        enabled = !uiState.isLoading,
                        border = BorderStroke(1.dp, ErrorRed),
                        colors = ButtonDefaults.outlinedButtonColors(contentColor = ErrorRed),
                        shape = RoundedCornerShape(10.dp),
                        modifier = Modifier.fillMaxWidth().height(46.dp)
                    ) {
                        Icon(Icons.Default.DeleteForever, contentDescription = null, modifier = Modifier.size(18.dp))
                        Spacer(modifier = Modifier.width(8.dp))
                        Text("Clear All App Data", fontWeight = FontWeight.SemiBold)
                    }
                    Button(
                        onClick = { showLogoutConfirm = true },
                        colors = ButtonDefaults.buttonColors(containerColor = DeepNavy, contentColor = PureWhite),
                        shape = RoundedCornerShape(10.dp),
                        modifier = Modifier.fillMaxWidth().height(46.dp)
                    ) {
                        Icon(Icons.Default.ExitToApp, contentDescription = null, modifier = Modifier.size(18.dp))
                        Spacer(modifier = Modifier.width(8.dp))
                        Text("Sign Out", fontWeight = FontWeight.SemiBold)
                    }
                }
            }
        }

        // Standalone Edeath Background Personal Assistant (Zero App/DB Connectivity)
        item {
            EdeathSwipeCard()
        }
    }

    if (showClearConfirm) {
        AlertDialog(
            onDismissRequest = { showClearConfirm = false },
            containerColor = PureWhite,
            title = { Text("Clear All Data?", fontWeight = FontWeight.Bold, color = DeepNavy) },
            text = {
                Text(
                    "This will permanently delete all your Source Persons, Target Persons, Transactions, Stock Balances, and Investments from Supabase. Your account login will remain.",
                    color = MutedSlate,
                    fontSize = 13.sp
                )
            },
            confirmButton = {
                Button(
                    onClick = {
                        showClearConfirm = false
                        onClearAllData()
                    },
                    colors = ButtonDefaults.buttonColors(containerColor = ErrorRed)
                ) { Text("Clear Data") }
            },
            dismissButton = {
                TextButton(onClick = { showClearConfirm = false }) { Text("Cancel", color = MutedSlate) }
            }
        )
    }

    if (showLogoutConfirm) {
        AlertDialog(
            onDismissRequest = { showLogoutConfirm = false },
            containerColor = PureWhite,
            title = { Text("Sign Out?", fontWeight = FontWeight.Bold, color = DeepNavy) },
            text = {
                Text(
                    "Are you sure you want to sign out from this device?",
                    color = MutedSlate,
                    fontSize = 13.sp
                )
            },
            confirmButton = {
                Button(
                    onClick = {
                        showLogoutConfirm = false
                        onLogout()
                    },
                    colors = ButtonDefaults.buttonColors(containerColor = RoyalBlue)
                ) { Text("Sign Out") }
            },
            dismissButton = {
                TextButton(onClick = { showLogoutConfirm = false }) { Text("Cancel", color = MutedSlate) }
            }
        )
    }
}

@Composable
private fun DashboardToggleRow(
    label: String,
    checked: Boolean,
    onCheckedChange: (Boolean) -> Unit
) {
    Row(
        modifier = Modifier.fillMaxWidth(),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.SpaceBetween
    ) {
        Text(label, fontSize = 14.sp, color = DeepNavy)
        Switch(
            checked = checked,
            onCheckedChange = onCheckedChange,
            colors = SwitchDefaults.colors(
                checkedThumbColor = PureWhite,
                checkedTrackColor = RoyalBlue
            )
        )
    }
}

@Composable
fun VoicePickerDialog(
    currentStyle: String,
    currentVoiceName: String,
    availableVoices: List<VoiceOption>,
    onSelectVoice: (styleId: String, voiceName: String) -> Unit,
    onPreviewVoice: (styleId: String, voiceName: String) -> Unit,
    onStopSpeaking: () -> Unit = {},
    onDismiss: () -> Unit
) {
    val closeDialog = {
        onStopSpeaking()
        onDismiss()
    }
    AlertDialog(
        onDismissRequest = closeDialog,
        containerColor = PureWhite,
        title = {
            Column {
                Text(
                    text = "Choose Chat Voice",
                    fontSize = 18.sp,
                    fontWeight = FontWeight.Bold,
                    color = DeepNavy
                )
                Text(
                    text = "Tap any style or device voice, or press play to preview",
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
                verticalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                Text(
                    text = "Voice Styles",
                    fontSize = 13.sp,
                    fontWeight = FontWeight.SemiBold,
                    color = RoyalBlue
                )
                VoiceStylePreset.entries.forEach { preset ->
                    val isSelected = currentVoiceName.isBlank() && currentStyle == preset.id
                    Surface(
                        shape = RoundedCornerShape(10.dp),
                        color = if (isSelected) LightBlueTint else OffWhiteSurface,
                        border = BorderStroke(1.dp, if (isSelected) RoyalBlue else BorderSlate),
                        modifier = Modifier
                            .fillMaxWidth()
                            .clickable {
                                onSelectVoice(preset.id, "")
                                onPreviewVoice(preset.id, "")
                            }
                    ) {
                        Row(
                            modifier = Modifier.padding(horizontal = 12.dp, vertical = 10.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Column(modifier = Modifier.weight(1f)) {
                                Text(
                                    text = preset.label,
                                    fontSize = 14.sp,
                                    fontWeight = FontWeight.SemiBold,
                                    color = DeepNavy
                                )
                                Text(
                                    text = preset.description,
                                    fontSize = 11.sp,
                                    color = MutedSlate
                                )
                            }
                            IconButton(
                                onClick = { onPreviewVoice(preset.id, "") },
                                modifier = Modifier.size(32.dp)
                            ) {
                                Icon(
                                    imageVector = Icons.Default.PlayArrow,
                                    contentDescription = "Preview ${preset.label}",
                                    tint = RoyalBlue,
                                    modifier = Modifier.size(18.dp)
                                )
                            }
                        }
                    }
                }

                if (availableVoices.isNotEmpty()) {
                    Spacer(modifier = Modifier.height(6.dp))
                    Text(
                        text = "Device Voices (${availableVoices.size} available)",
                        fontSize = 13.sp,
                        fontWeight = FontWeight.SemiBold,
                        color = RoyalBlue
                    )
                    availableVoices.take(20).forEach { voice ->
                        val isSelected = currentVoiceName == voice.name
                        Surface(
                            shape = RoundedCornerShape(10.dp),
                            color = if (isSelected) LightBlueTint else OffWhiteSurface,
                            border = BorderStroke(1.dp, if (isSelected) RoyalBlue else BorderSlate),
                            modifier = Modifier
                                .fillMaxWidth()
                                .clickable {
                                    onSelectVoice(currentStyle, voice.name)
                                    onPreviewVoice(currentStyle, voice.name)
                                }
                        ) {
                            Row(
                                modifier = Modifier.padding(horizontal = 12.dp, vertical = 8.dp),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Column(modifier = Modifier.weight(1f)) {
                                    Text(
                                        text = voice.label,
                                        fontSize = 13.sp,
                                        fontWeight = FontWeight.Medium,
                                        color = DeepNavy
                                    )
                                    Text(
                                        text = voice.qualityLabel,
                                        fontSize = 11.sp,
                                        color = MutedSlate
                                    )
                                }
                                IconButton(
                                    onClick = { onPreviewVoice(currentStyle, voice.name) },
                                    modifier = Modifier.size(32.dp)
                                ) {
                                    Icon(
                                        imageVector = Icons.Default.PlayArrow,
                                        contentDescription = "Preview ${voice.label}",
                                        tint = RoyalBlue,
                                        modifier = Modifier.size(18.dp)
                                    )
                                }
                            }
                        }
                    }
                }
            }
        },
        confirmButton = {
            TextButton(onClick = closeDialog) {
                Text("Done", color = RoyalBlue, fontWeight = FontWeight.SemiBold)
            }
        }
    )
}

@Composable
fun SpokenLinesTeleprompter(
    lines: List<String>,
    activeIndex: Int,
    activeWordStart: Int = -1,
    activeWordEnd: Int = -1,
    onStopSpeaking: () -> Unit,
    modifier: Modifier = Modifier,
    maxHeightDp: Int = 140
) {
    val listState = rememberLazyListState()
    LaunchedEffect(activeIndex, lines.size) {
        if (activeIndex in lines.indices) {
            listState.animateScrollToItem(activeIndex)
        }
    }

    Surface(
        color = PureWhite,
        border = BorderStroke(1.dp, RoyalBlue.copy(alpha = 0.35f)),
        shape = RoundedCornerShape(12.dp),
        shadowElevation = 4.dp,
        modifier = modifier
    ) {
        Column(modifier = Modifier.padding(10.dp)) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Icon(
                        imageVector = Icons.Default.VolumeUp,
                        contentDescription = null,
                        tint = RoyalBlue,
                        modifier = Modifier.size(16.dp)
                    )
                    Spacer(modifier = Modifier.width(6.dp))
                    Text(
                        text = "Jaya Speaking",
                        fontSize = 12.sp,
                        fontWeight = FontWeight.Bold,
                        color = RoyalBlue
                    )
                }
                TextButton(
                    onClick = onStopSpeaking,
                    contentPadding = PaddingValues(horizontal = 8.dp, vertical = 0.dp),
                    modifier = Modifier.height(26.dp)
                ) {
                    Icon(
                        imageVector = Icons.Default.Stop,
                        contentDescription = "Stop",
                        tint = ErrorRed,
                        modifier = Modifier.size(14.dp)
                    )
                    Spacer(modifier = Modifier.width(4.dp))
                    Text("Stop", fontSize = 11.sp, color = ErrorRed, fontWeight = FontWeight.SemiBold)
                }
            }
            Spacer(modifier = Modifier.height(6.dp))
            LazyColumn(
                state = listState,
                modifier = Modifier
                    .fillMaxWidth()
                    .heightIn(max = maxHeightDp.dp),
                verticalArrangement = Arrangement.spacedBy(4.dp)
            ) {
                itemsIndexed(lines) { index, line ->
                    val isActive = index == activeIndex
                    val annotatedLine = buildAnnotatedString {
                        if (isActive && activeWordStart in 0 until line.length && activeWordEnd > activeWordStart) {
                            val safeEnd = activeWordEnd.coerceAtMost(line.length)
                            if (activeWordStart > 0) {
                                append(line.substring(0, activeWordStart))
                            }
                            withStyle(
                                SpanStyle(
                                    background = RoyalBlue,
                                    color = PureWhite,
                                    fontWeight = FontWeight.ExtraBold
                                )
                            ) {
                                append(line.substring(activeWordStart, safeEnd))
                            }
                            if (safeEnd < line.length) {
                                append(line.substring(safeEnd))
                            }
                        } else {
                            append(line)
                        }
                    }
                    Surface(
                        color = if (isActive) LightBlueTint else PureWhite,
                        shape = RoundedCornerShape(8.dp),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Text(
                            text = annotatedLine,
                            fontSize = if (isActive) 13.5.sp else 12.5.sp,
                            fontWeight = if (isActive) FontWeight.SemiBold else FontWeight.Normal,
                            color = if (isActive) DeepNavy else MutedSlate,
                            lineHeight = 20.sp,
                            modifier = Modifier.padding(horizontal = 8.dp, vertical = 5.dp)
                        )
                    }
                }
            }
        }
    }
}

@Composable
fun LiveJayaScreen(
    isListening: Boolean,
    isSpeaking: Boolean,
    isThinking: Boolean,
    speakingLines: List<String>,
    speakingLineIndex: Int,
    speakingWordStart: Int = -1,
    speakingWordEnd: Int = -1,
    lastReplyText: String,
    lastUserText: String,
    continuousTalk: Boolean,
    voiceStyle: String,
    voiceName: String,
    availableVoices: List<VoiceOption>,
    onToggleContinuousTalk: (Boolean) -> Unit,
    onMicTap: () -> Unit,
    onStopSpeaking: () -> Unit,
    onSelectVoice: (String, String) -> Unit,
    onPreviewVoice: (String, String) -> Unit,
    onClose: () -> Unit
) {
    var showVoicePicker by remember { mutableStateOf(false) }

    if (showVoicePicker) {
        VoicePickerDialog(
            currentStyle = voiceStyle,
            currentVoiceName = voiceName,
            availableVoices = availableVoices,
            onSelectVoice = onSelectVoice,
            onPreviewVoice = onPreviewVoice,
            onStopSpeaking = onStopSpeaking,
            onDismiss = { showVoicePicker = false }
        )
    }

    val mood = when {
        isListening -> MascotMood.LISTENING
        isSpeaking -> MascotMood.SPEAKING
        isThinking -> MascotMood.THINKING
        else -> MascotMood.GREET
    }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(OffWhiteSurface)
            .statusBarsPadding()
            .navigationBarsPadding()
            .padding(16.dp),
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            Column {
                Text(
                    text = "Jaya • Live Banker",
                    fontSize = 18.sp,
                    fontWeight = FontWeight.Bold,
                    color = DeepNavy
                )
                Text(
                    text = "RNS Banks • Friendly Live Assistant",
                    fontSize = 12.sp,
                    color = MutedSlate
                )
            }
            Row(verticalAlignment = Alignment.CenterVertically) {
                IconButton(onClick = { showVoicePicker = true }) {
                    Icon(
                        imageVector = Icons.Default.RecordVoiceOver,
                        contentDescription = "Choose Voice",
                        tint = RoyalBlue
                    )
                }
                IconButton(onClick = {
                    onStopSpeaking()
                    onClose()
                }) {
                    Icon(
                        imageVector = Icons.Default.CallEnd,
                        contentDescription = "End Live Talk",
                        tint = ErrorRed
                    )
                }
            }
        }

        Spacer(modifier = Modifier.height(16.dp))

        RnsRingAnimatedMascot(
            mood = mood,
            sizeDp = 156.dp,
            ringTrackColor = LightBlueTint,
            ringSweepColor = if (isListening) ErrorRed else RoyalBlue
        )

        Spacer(modifier = Modifier.height(12.dp))

        Surface(
            color = when {
                isListening -> ErrorRed.copy(alpha = 0.12f)
                isSpeaking -> LightBlueTint
                else -> PureWhite
            },
            shape = RoundedCornerShape(20.dp),
            border = BorderStroke(1.dp, if (isListening) ErrorRed else RoyalBlue.copy(alpha = 0.35f))
        ) {
            Text(
                text = when {
                    isListening -> "Jaya is listening to you..."
                    isThinking -> "Jaya is checking your RNS Banks data..."
                    isSpeaking -> "Jaya is speaking (tap mic to interrupt)"
                    else -> "Tap the mic to talk with Jaya"
                },
                fontSize = 13.sp,
                fontWeight = FontWeight.SemiBold,
                color = if (isListening) ErrorRed else RoyalBlue,
                modifier = Modifier.padding(horizontal = 16.dp, vertical = 8.dp)
            )
        }

        if (lastUserText.isNotBlank()) {
            Spacer(modifier = Modifier.height(10.dp))
            Text(
                text = "You: \"$lastUserText\"",
                fontSize = 12.sp,
                color = MutedSlate,
                maxLines = 2
            )
        }

        Spacer(modifier = Modifier.height(14.dp))

        Box(
            modifier = Modifier
                .weight(1f)
                .fillMaxWidth()
        ) {
            if (isSpeaking && speakingLines.isNotEmpty()) {
                SpokenLinesTeleprompter(
                    lines = speakingLines,
                    activeIndex = speakingLineIndex,
                    activeWordStart = speakingWordStart,
                    activeWordEnd = speakingWordEnd,
                    onStopSpeaking = onStopSpeaking,
                    maxHeightDp = 320,
                    modifier = Modifier.fillMaxSize()
                )
            } else {
                Surface(
                    color = PureWhite,
                    border = BorderStroke(1.dp, BorderSlate),
                    shape = RoundedCornerShape(14.dp),
                    modifier = Modifier.fillMaxSize()
                ) {
                    Column(
                        modifier = Modifier
                            .fillMaxSize()
                            .verticalScroll(rememberScrollState())
                            .padding(16.dp),
                        verticalArrangement = Arrangement.Center,
                        horizontalAlignment = Alignment.CenterHorizontally
                    ) {
                        Text(
                            text = formatAiMarkdown(
                                lastReplyText.ifBlank {
                                    "Hi! I am your friend Jaya, working as a banker and maintainer in RNS Banks. How can I help you today?"
                                }
                            ),
                            fontSize = 15.sp,
                            lineHeight = 22.sp,
                            color = DeepNavy
                        )
                    }
                }
            }
        }

        Spacer(modifier = Modifier.height(14.dp))

        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Switch(
                    checked = continuousTalk,
                    onCheckedChange = onToggleContinuousTalk,
                    colors = SwitchDefaults.colors(
                        checkedThumbColor = PureWhite,
                        checkedTrackColor = RoyalBlue
                    )
                )
                Spacer(modifier = Modifier.width(8.dp))
                Text("Live Auto-Listen", fontSize = 13.sp, color = DeepNavy)
            }

            Surface(
                shape = CircleShape,
                color = when {
                    isSpeaking -> ErrorRed
                    isListening -> ErrorRed
                    else -> RoyalBlue
                },
                shadowElevation = 6.dp,
                modifier = Modifier
                    .size(64.dp)
                    .clickable {
                        if (isSpeaking) {
                            onStopSpeaking()
                        } else {
                            onMicTap()
                        }
                    }
            ) {
                Box(contentAlignment = Alignment.Center) {
                    Icon(
                        imageVector = when {
                            isSpeaking -> Icons.Default.Stop
                            isListening -> Icons.Default.MicOff
                            else -> Icons.Default.Mic
                        },
                        contentDescription = "Talk to Jaya",
                        tint = PureWhite,
                        modifier = Modifier.size(28.dp)
                    )
                }
            }
        }
    }
}

@Composable
private fun EdeathSwipeCard() {
    val context = LocalContext.current
    val density = LocalDensity.current
    var edeathEnabled by remember { mutableStateOf(EdeathPreferences.isEnabled(context)) }
    var notifAccessGranted by remember { mutableStateOf(EdeathNotificationListener.isPermissionGranted(context)) }
    var accessibilityGranted by remember { mutableStateOf(EdeathAccessibilityService.isEnabled(context)) }

    val lifecycleOwner = LocalLifecycleOwner.current
    DisposableEffect(lifecycleOwner) {
        val observer = LifecycleEventObserver { _, event ->
            if (event == Lifecycle.Event.ON_RESUME) {
                edeathEnabled = EdeathPreferences.isEnabled(context)
                notifAccessGranted = EdeathNotificationListener.isPermissionGranted(context)
                accessibilityGranted = EdeathAccessibilityService.isEnabled(context)
            }
        }
        lifecycleOwner.lifecycle.addObserver(observer)
        onDispose { lifecycleOwner.lifecycle.removeObserver(observer) }
    }

    val permissionsLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.RequestMultiplePermissions()
    ) { results ->
        val micOk = results[Manifest.permission.RECORD_AUDIO] == true ||
            ContextCompat.checkSelfPermission(context, Manifest.permission.RECORD_AUDIO) == PackageManager.PERMISSION_GRANTED
        if (micOk) {
            edeathEnabled = true
            EdeathPreferences.startService(context)
        }
    }

    fun turnOnEdeath() {
        val needed = mutableListOf<String>()
        if (ContextCompat.checkSelfPermission(context, Manifest.permission.RECORD_AUDIO) != PackageManager.PERMISSION_GRANTED) {
            needed.add(Manifest.permission.RECORD_AUDIO)
        }
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU &&
            ContextCompat.checkSelfPermission(context, Manifest.permission.POST_NOTIFICATIONS) != PackageManager.PERMISSION_GRANTED
        ) {
            needed.add(Manifest.permission.POST_NOTIFICATIONS)
        }
        if (needed.isNotEmpty()) {
            permissionsLauncher.launch(needed.toTypedArray())
        } else {
            edeathEnabled = true
            EdeathPreferences.startService(context)
        }
    }

    fun turnOffEdeath() {
        edeathEnabled = false
        EdeathPreferences.stopService(context)
    }

    Card(
        colors = CardDefaults.cardColors(containerColor = PureWhite),
        border = BorderStroke(1.dp, if (edeathEnabled) RoyalBlue else BorderSlate),
        shape = RoundedCornerShape(12.dp),
        modifier = Modifier.fillMaxWidth()
    ) {
        Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = "Edeath • Personal AI",
                        fontSize = 16.sp,
                        fontWeight = FontWeight.Bold,
                        color = DeepNavy
                    )
                    Text(
                        text = "Always-on background assistant (no app DB access)",
                        fontSize = 12.sp,
                        color = MutedSlate
                    )
                }
                Surface(
                    color = if (edeathEnabled) LightBlueTint else OffWhiteSurface,
                    shape = RoundedCornerShape(8.dp)
                ) {
                    Text(
                        text = if (edeathEnabled) "LISTENING" else "OFF",
                        fontSize = 11.sp,
                        fontWeight = FontWeight.Bold,
                        color = if (edeathEnabled) RoyalBlue else MutedSlate,
                        modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp)
                    )
                }
            }

            // Swipe Left-to-Right to ON, Right-to-Left to OFF
            var trackWidthPx by remember { mutableStateOf(0f) }
            val thumbSizeDp = 44.dp
            val thumbSizePx = with(density) { thumbSizeDp.toPx() }
            val maxOffsetPx = (trackWidthPx - thumbSizePx - with(density) { 8.dp.toPx() }).coerceAtLeast(0f)
            var dragOffsetX by remember(edeathEnabled, maxOffsetPx) {
                mutableStateOf(if (edeathEnabled) maxOffsetPx else 0f)
            }

            Surface(
                color = if (edeathEnabled) RoyalBlue.copy(alpha = 0.14f) else OffWhiteSurface,
                border = BorderStroke(1.dp, if (edeathEnabled) RoyalBlue else BorderSlate),
                shape = RoundedCornerShape(28.dp),
                modifier = Modifier
                    .fillMaxWidth()
                    .height(52.dp)
                    .onSizeChanged { trackWidthPx = it.width.toFloat() }
                    .pointerInput(edeathEnabled, maxOffsetPx) {
                        detectHorizontalDragGestures(
                            onDragEnd = {
                                if (dragOffsetX > maxOffsetPx * 0.55f) {
                                    dragOffsetX = maxOffsetPx
                                    if (!edeathEnabled) turnOnEdeath()
                                } else {
                                    dragOffsetX = 0f
                                    if (edeathEnabled) turnOffEdeath()
                                }
                            },
                            onDragCancel = {
                                dragOffsetX = if (edeathEnabled) maxOffsetPx else 0f
                            },
                            onHorizontalDrag = { change, dragAmount ->
                                change.consume()
                                dragOffsetX = (dragOffsetX + dragAmount).coerceIn(0f, maxOffsetPx)
                            }
                        )
                    }
            ) {
                Box(
                    modifier = Modifier
                        .fillMaxSize()
                        .padding(horizontal = 4.dp),
                    contentAlignment = Alignment.CenterStart
                ) {
                    Text(
                        text = if (edeathEnabled) "← Swipe left to turn OFF" else "Swipe right to turn ON →",
                        fontSize = 13.sp,
                        fontWeight = FontWeight.SemiBold,
                        color = if (edeathEnabled) RoyalBlue else MutedSlate,
                        modifier = Modifier.align(Alignment.Center)
                    )
                    Surface(
                        shape = CircleShape,
                        color = if (edeathEnabled) RoyalBlue else MutedSlate,
                        shadowElevation = 4.dp,
                        modifier = Modifier
                            .offset { IntOffset(dragOffsetX.roundToInt(), 0) }
                            .size(thumbSizeDp)
                    ) {
                        Box(contentAlignment = Alignment.Center) {
                            Icon(
                                imageVector = if (edeathEnabled) Icons.Default.Mic else Icons.Default.MicOff,
                                contentDescription = "Swipe Edeath",
                                tint = PureWhite,
                                modifier = Modifier.size(20.dp)
                            )
                        }
                    }
                }
            }

            // Optional Android System Permissions for Full Control
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                OutlinedButton(
                    onClick = {
                        runCatching {
                            context.startActivity(Intent(Settings.ACTION_NOTIFICATION_LISTENER_SETTINGS))
                        }
                    },
                    modifier = Modifier.weight(1f),
                    contentPadding = PaddingValues(horizontal = 8.dp, vertical = 6.dp)
                ) {
                    Text(
                        text = if (notifAccessGranted) "Messages: Ready" else "Allow Read Messages",
                        fontSize = 11.sp,
                        color = if (notifAccessGranted) RoyalBlue else DeepNavy
                    )
                }
                OutlinedButton(
                    onClick = {
                        runCatching {
                            context.startActivity(Intent(Settings.ACTION_ACCESSIBILITY_SETTINGS))
                        }
                    },
                    modifier = Modifier.weight(1f),
                    contentPadding = PaddingValues(horizontal = 8.dp, vertical = 6.dp)
                ) {
                    Text(
                        text = if (accessibilityGranted) "Control: Ready" else "Allow Device Control",
                        fontSize = 11.sp,
                        color = if (accessibilityGranted) RoyalBlue else DeepNavy
                    )
                }
            }
        }
    }
}
