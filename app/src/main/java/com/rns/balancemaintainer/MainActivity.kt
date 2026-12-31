package com.rns.balancemaintainer

import android.Manifest
import android.content.Intent
import android.content.pm.PackageManager
import android.net.Uri
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.compose.setContent
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectDragGestures
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.core.content.ContextCompat
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.AccountBalance
import androidx.compose.material.icons.filled.AccountBalanceWallet
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.AutoAwesome
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.Dashboard
import androidx.compose.material.icons.filled.ExitToApp
import androidx.compose.material.icons.filled.ExpandLess
import androidx.compose.material.icons.filled.ExpandMore
import androidx.compose.material.icons.filled.Menu
import androidx.compose.material.icons.filled.Mic
import androidx.compose.material.icons.filled.Person
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material.icons.filled.Send
import androidx.compose.material.icons.filled.Settings
import androidx.compose.material.icons.filled.SwapHoriz
import androidx.compose.material.icons.filled.TrendingUp
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.hilt.navigation.compose.hiltViewModel
import com.rns.balancemaintainer.ui.components.BankingLoadingOverlay
import com.rns.balancemaintainer.ui.components.MascotMood
import com.rns.balancemaintainer.ui.components.RnsBankerCharacter
import com.rns.balancemaintainer.ui.components.RnsRingAnimatedMascot
import com.rns.balancemaintainer.ui.components.VoiceCompanionManager
import com.rns.balancemaintainer.ui.components.VoiceOption
import com.rns.balancemaintainer.ui.components.isNightSleepTime
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlin.math.roundToInt
import com.rns.balancemaintainer.ui.screens.AiAssistantScreen
import com.rns.balancemaintainer.ui.screens.AuthScreen
import com.rns.balancemaintainer.ui.screens.DashboardScreen
import com.rns.balancemaintainer.ui.screens.LiveJayaScreen
import com.rns.balancemaintainer.ui.screens.MasterFormDialog
import com.rns.balancemaintainer.ui.screens.MasterTab
import com.rns.balancemaintainer.ui.screens.MasterWorkspaceScreen
import com.rns.balancemaintainer.ui.screens.PersonWhatsAppStatementDialog
import com.rns.balancemaintainer.ui.screens.SettingsScreen
import com.rns.balancemaintainer.ui.screens.StockInvestedScreen
import com.rns.balancemaintainer.ui.theme.BorderSlate
import com.rns.balancemaintainer.ui.theme.DeepNavy
import com.rns.balancemaintainer.ui.theme.ErrorRed
import com.rns.balancemaintainer.ui.theme.LightBlueTint
import com.rns.balancemaintainer.ui.theme.MutedSlate
import com.rns.balancemaintainer.ui.theme.OffWhiteSurface
import com.rns.balancemaintainer.ui.theme.PureWhite
import com.rns.balancemaintainer.ui.theme.RnsBalanceMaintainerTheme
import com.rns.balancemaintainer.ui.theme.RoyalBlue
import com.rns.balancemaintainer.edeath.EdeathAccessibilityService
import com.rns.balancemaintainer.ui.payment.ReceiptShareHelper
import com.rns.balancemaintainer.ui.viewmodel.MainViewModel
import com.rns.balancemaintainer.ui.viewmodel.WhatsAppBalanceNotification
import java.text.NumberFormat
import java.util.Locale
import dagger.hilt.android.AndroidEntryPoint
import kotlinx.coroutines.launch

enum class AppSection(val title: String) {
    DASHBOARD("Dashboard"),
    MASTER_WORKSPACE("Master"),
    STOCK_INVESTED("Stock - Invested"),
    SETTINGS("Settings")
}

@AndroidEntryPoint
class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setContent {
            RnsBalanceMaintainerTheme {
                RnsRootApp()
            }
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun RnsRootApp(viewModel: MainViewModel = hiltViewModel()) {
    val uiState by viewModel.uiState.collectAsState()

    if (uiState.isSessionRestoring) {
        Box(
            modifier = Modifier.fillMaxSize().background(PureWhite),
            contentAlignment = Alignment.Center
        ) {
            CircularProgressIndicator(color = RoyalBlue)
        }
        return
    }

    if (uiState.currentUser == null) {
        AuthScreen(
            isLoading = uiState.isLoading,
            errorMessage = uiState.errorMessage,
            onLogin = viewModel::login,
            onRegister = viewModel::register,
            onClearError = viewModel::clearError
        )
        return
    }

    val drawerState = rememberDrawerState(initialValue = DrawerValue.Closed)
    val scope = rememberCoroutineScope()
    var currentSection by remember { mutableStateOf(AppSection.DASHBOARD) }
    var selectedMasterTab by remember { mutableStateOf(MasterTab.PERSONS) }
    var showAddMasterDialog by remember { mutableStateOf(false) }
    var showAiSheet by remember { mutableStateOf(false) }
    var showLiveJayaScreen by remember { mutableStateOf(false) }
    var fabMenuExpanded by remember { mutableStateOf(false) }
    var addTriggerCount by remember { mutableStateOf(0) }

    val context = LocalContext.current
    var isListening by remember { mutableStateOf(false) }
    var isSpeaking by remember { mutableStateOf(false) }
    var speakingLines by remember { mutableStateOf<List<String>>(emptyList()) }
    var speakingLineIndex by remember { mutableStateOf(-1) }
    var speakingWordStart by remember { mutableStateOf(-1) }
    var speakingWordEnd by remember { mutableStateOf(-1) }
    var liveContinuousTalk by remember { mutableStateOf(true) }
    var liveLastUserText by remember { mutableStateOf("") }
    var liveLastReplyText by remember { mutableStateOf("") }
    var mascotTapCount by remember { mutableStateOf(0) }
    var mascotTapJob by remember { mutableStateOf<Job?>(null) }
    var companionBubble by remember { mutableStateOf<String?>(null) }
    var mascotOffsetX by remember { mutableStateOf(16f) }
    var mascotOffsetY by remember { mutableStateOf(0f) }
    var lastInteractionMillis by remember { mutableStateOf(System.currentTimeMillis()) }
    var isIdleSleeping by remember { mutableStateOf(false) }
    var isGreeting by remember { mutableStateOf(true) }

    LaunchedEffect(Unit) {
        delay(3500)
        isGreeting = false
    }

    LaunchedEffect(lastInteractionMillis) {
        isIdleSleeping = false
        delay(5 * 60 * 1000L) // 5 minutes inactivity -> sleep
        isIdleSleeping = true
    }

    fun markActive() {
        lastInteractionMillis = System.currentTimeMillis()
        isIdleSleeping = false
    }

    lateinit var voiceManager: VoiceCompanionManager
    fun handleVoiceCommand(spokenText: String) {
        liveLastUserText = spokenText
        val lower = spokenText.lowercase()
        when {
            !showLiveJayaScreen && "dashboard" in lower -> {
                currentSection = AppSection.DASHBOARD
                val msg = "Opening Dashboard now!"
                companionBubble = msg
                liveLastReplyText = msg
                voiceManager.speak(msg)
            }
            !showLiveJayaScreen && "settings" in lower -> {
                currentSection = AppSection.SETTINGS
                val msg = "Opening Settings!"
                companionBubble = msg
                liveLastReplyText = msg
                voiceManager.speak(msg)
            }
            !showLiveJayaScreen && ("stock" in lower || "invest" in lower) -> {
                currentSection = AppSection.STOCK_INVESTED
                val msg = "Opening Stock Investments!"
                companionBubble = msg
                liveLastReplyText = msg
                voiceManager.speak(msg)
            }
            !showLiveJayaScreen && "add master" in lower -> {
                showAddMasterDialog = true
                val msg = "Sure! Let's add a new Master."
                companionBubble = msg
                liveLastReplyText = msg
                voiceManager.speak(msg)
            }
            !showLiveJayaScreen && ("refresh" in lower || "sync" in lower) -> {
                viewModel.refreshAll()
                val msg = "Refreshing your ledger from Supabase!"
                companionBubble = msg
                liveLastReplyText = msg
                voiceManager.speak(msg)
            }
            !showLiveJayaScreen && lower.startsWith("open ") -> {
                val query = lower.removePrefix("open ").trim()
                val matched = uiState.masters.find { it.name.lowercase().contains(query) }
                if (matched != null) {
                    viewModel.selectMaster(matched.id)
                    selectedMasterTab = MasterTab.PERSONS
                    currentSection = AppSection.MASTER_WORKSPACE
                    val msg = "Opening Master ${matched.name}!"
                    companionBubble = msg
                    liveLastReplyText = msg
                    voiceManager.speak(msg)
                } else {
                    companionBubble = "Asking Jaya..."
                    viewModel.sendAiPrompt(spokenText) { reply ->
                        companionBubble = reply.take(140)
                        liveLastReplyText = reply
                        voiceManager.speak(reply)
                    }
                }
            }
            else -> {
                companionBubble = "Thinking..."
                viewModel.sendAiPrompt(spokenText) { reply ->
                    companionBubble = reply.take(140)
                    liveLastReplyText = reply
                    voiceManager.speak(reply)
                }
            }
        }
    }

    var availableVoices by remember { mutableStateOf<List<VoiceOption>>(emptyList()) }

    voiceManager = remember {
        VoiceCompanionManager(
            context = context,
            onListeningChanged = { isListening = it },
            onSpeakingChanged = { isSpeaking = it },
            onResultText = { text -> handleVoiceCommand(text) },
            onErrorText = { err -> companionBubble = err },
            onVoicesLoaded = { voices -> availableVoices = voices },
            onSpeakingLinesChanged = { lines, idx ->
                speakingLines = lines
                speakingLineIndex = idx
            },
            onSpeakingWordChanged = { lineIdx, start, end ->
                if (lineIdx >= 0) speakingLineIndex = lineIdx
                speakingWordStart = start
                speakingWordEnd = end
            },
            onSpeechCompleted = {
                if (showLiveJayaScreen && liveContinuousTalk) {
                    val granted = ContextCompat.checkSelfPermission(
                        context,
                        Manifest.permission.RECORD_AUDIO
                    ) == PackageManager.PERMISSION_GRANTED
                    if (granted) {
                        voiceManager.startListening()
                    }
                }
            }
        )
    }
    LaunchedEffect(uiState.dashboardPrefs.voiceStyle, uiState.dashboardPrefs.voiceName) {
        voiceManager.applyVoiceSettings(
            uiState.dashboardPrefs.voiceStyle,
            uiState.dashboardPrefs.voiceName
        )
    }
    DisposableEffect(Unit) {
        onDispose { voiceManager.release() }
    }

    val micPermissionLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.RequestPermission()
    ) { granted ->
        if (granted) {
            voiceManager.startListening()
        } else {
            companionBubble = "Microphone permission is needed for voice commands."
        }
    }

    LaunchedEffect(showLiveJayaScreen) {
        if (showLiveJayaScreen) {
            val intro = "Hi! I am your friend Jaya, working as a banker and maintainer in RNS Banks. How can I help you today?"
            liveLastReplyText = intro
            voiceManager.speak(intro)
        }
    }

    val renderWhatsAppDialogs: @Composable () -> Unit = {
        uiState.pendingWhatsAppNotification?.let { notif ->
            WhatsAppBalanceNotifyDialog(
                notification = notif,
                onDismiss = { viewModel.dismissWhatsAppNotification() },
                onSendWhatsApp = { phoneInput, messageText ->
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
                    val launched = runCatching {
                        EdeathAccessibilityService.instance?.scheduleAutoSendAndPin(7000L)
                        context.startActivity(Intent(Intent.ACTION_VIEW, uri).setPackage("com.whatsapp"))
                        true
                    }.getOrElse {
                        runCatching {
                            EdeathAccessibilityService.instance?.scheduleAutoSendAndPin(7000L)
                            context.startActivity(Intent(Intent.ACTION_VIEW, uri).setPackage("com.whatsapp.w4b"))
                            true
                        }.getOrElse {
                            runCatching {
                                context.startActivity(Intent(Intent.ACTION_VIEW, uri))
                                true
                            }.getOrDefault(false)
                        }
                    }
                    if (!launched) {
                        companionBubble = "WhatsApp is not installed on this device."
                    }
                    viewModel.dismissWhatsAppNotification()
                },
                onShareReceiptImage = { phoneInput, messageText ->
                    val updatedNotif = notif.copy(phoneNumber = phoneInput)
                    val receiptUri = ReceiptShareHelper.createReceiptImageUri(context, updatedNotif)
                    if (receiptUri != null) {
                        val shareIntent = Intent(Intent.ACTION_SEND).apply {
                            type = "image/png"
                            putExtra(Intent.EXTRA_STREAM, receiptUri)
                            putExtra(Intent.EXTRA_TEXT, messageText)
                            addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
                        }
                        val launched = runCatching {
                            EdeathAccessibilityService.instance?.scheduleAutoSendAndPin(7000L)
                            context.startActivity(Intent(shareIntent).setPackage("com.whatsapp"))
                            true
                        }.getOrElse {
                            runCatching {
                                EdeathAccessibilityService.instance?.scheduleAutoSendAndPin(7000L)
                                context.startActivity(Intent(shareIntent).setPackage("com.whatsapp.w4b"))
                                true
                            }.getOrElse {
                                runCatching {
                                    context.startActivity(Intent.createChooser(shareIntent, "Share Payment Receipt"))
                                    true
                                }.getOrDefault(false)
                            }
                        }
                        if (!launched) {
                            companionBubble = "Unable to share receipt image."
                        }
                    } else {
                        companionBubble = "Could not generate receipt image."
                    }
                    viewModel.dismissWhatsAppNotification()
                }
            )
        }

        uiState.pendingWhatsAppStatement?.let { req ->
            PersonWhatsAppStatementDialog(
                summary = req.summary,
                transactions = req.transactions,
                onDismiss = { viewModel.dismissWhatsAppStatement() },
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
                        context.startActivity(Intent(Intent.ACTION_VIEW, uri).setPackage("com.whatsapp"))
                    }.onFailure {
                        runCatching {
                            context.startActivity(Intent(Intent.ACTION_VIEW, uri).setPackage("com.whatsapp.w4b"))
                        }.onFailure {
                            runCatching { context.startActivity(Intent(Intent.ACTION_VIEW, uri)) }
                        }
                    }
                    viewModel.dismissWhatsAppStatement()
                },
                onShareReceiptImage = { phoneInput, messageText, includeHistoryInImage ->
                    val uri = if (includeHistoryInImage) {
                        ReceiptShareHelper.createStatementImageUri(
                            context = context,
                            personName = req.summary.person.name,
                            phoneNumber = phoneInput,
                            currentBalance = req.summary.currentBalance,
                            totalAdded = req.summary.totalReceived,
                            totalMinus = req.summary.totalSent,
                            transactions = req.transactions
                        )
                    } else {
                        ReceiptShareHelper.createReceiptImageUri(
                            context = context,
                            notif = WhatsAppBalanceNotification(
                                personName = req.summary.person.name,
                                phoneNumber = phoneInput,
                                isAdded = true,
                                amount = req.summary.currentBalance,
                                previousBalance = req.summary.currentBalance,
                                currentBalance = req.summary.currentBalance,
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
                            context.startActivity(Intent(shareIntent).setPackage("com.whatsapp"))
                        }.onFailure {
                            runCatching {
                                context.startActivity(Intent(shareIntent).setPackage("com.whatsapp.w4b"))
                            }.onFailure {
                                runCatching { context.startActivity(Intent.createChooser(shareIntent, "Share Balance Receipt")) }
                            }
                        }
                    }
                    viewModel.dismissWhatsAppStatement()
                }
            )
        }
    }

    if (showLiveJayaScreen) {
        LiveJayaScreen(
            isListening = isListening,
            isSpeaking = isSpeaking,
            isThinking = uiState.isAiLoading,
            speakingLines = speakingLines,
            speakingLineIndex = speakingLineIndex,
            speakingWordStart = speakingWordStart,
            speakingWordEnd = speakingWordEnd,
            lastReplyText = liveLastReplyText,
            lastUserText = liveLastUserText,
            continuousTalk = liveContinuousTalk,
            voiceStyle = uiState.dashboardPrefs.voiceStyle,
            voiceName = uiState.dashboardPrefs.voiceName,
            availableVoices = availableVoices,
            onToggleContinuousTalk = { liveContinuousTalk = it },
            onMicTap = {
                val granted = ContextCompat.checkSelfPermission(
                    context,
                    Manifest.permission.RECORD_AUDIO
                ) == PackageManager.PERMISSION_GRANTED
                if (granted) {
                    if (isListening) voiceManager.stopListening() else voiceManager.startListening()
                } else {
                    micPermissionLauncher.launch(Manifest.permission.RECORD_AUDIO)
                }
            },
            onStopSpeaking = { voiceManager.stopSpeaking() },
            onSelectVoice = { style, vName ->
                viewModel.updateDashboardPrefs { it.copy(voiceStyle = style, voiceName = vName) }
            },
            onPreviewVoice = { style, vName -> voiceManager.previewVoice(style, vName) },
            onClose = {
                voiceManager.stopListening()
                voiceManager.stopSpeaking()
                showLiveJayaScreen = false
            }
        )
        renderWhatsAppDialogs()
        return
    }

    if (showAiSheet) {
        AiAssistantScreen(
            messages = uiState.aiMessages,
            isLoading = uiState.isAiLoading,
            onSendPrompt = { prompt ->
                viewModel.sendAiPrompt(prompt) { reply ->
                    if (uiState.dashboardPrefs.voiceCompanionEnabled) {
                        voiceManager.speak(reply)
                    }
                }
            },
            onBack = {
                voiceManager.stopSpeaking()
                showAiSheet = false
            },
            voiceEnabled = uiState.dashboardPrefs.voiceCompanionEnabled,
            voiceStyle = uiState.dashboardPrefs.voiceStyle,
            voiceName = uiState.dashboardPrefs.voiceName,
            availableVoices = availableVoices,
            isSpeaking = isSpeaking,
            speakingLines = speakingLines,
            speakingLineIndex = speakingLineIndex,
            speakingWordStart = speakingWordStart,
            speakingWordEnd = speakingWordEnd,
            onToggleVoice = { enabled ->
                viewModel.updateDashboardPrefs { it.copy(voiceCompanionEnabled = enabled) }
            },
            onSelectVoice = { style, vName ->
                viewModel.updateDashboardPrefs { it.copy(voiceStyle = style, voiceName = vName) }
            },
            onPreviewVoice = { style, vName ->
                voiceManager.previewVoice(style, vName)
            },
            onSpeakText = { text ->
                voiceManager.speak(text)
            },
            onStopSpeaking = {
                voiceManager.stopSpeaking()
            }
        )
        renderWhatsAppDialogs()
        return
    }

    fun navigateTo(section: AppSection) {
        currentSection = section
        fabMenuExpanded = false
        addTriggerCount = 0
        scope.launch { drawerState.close() }
    }

    ModalNavigationDrawer(
        drawerState = drawerState,
        drawerContent = {
            ModalDrawerSheet(
                drawerContainerColor = PureWhite,
                modifier = Modifier.width(290.dp)
            ) {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .background(PureWhite)
                        .padding(20.dp)
                ) {
                    Image(
                        painter = painterResource(id = R.drawable.ic_rns_logo),
                        contentDescription = "RNS Logo",
                        modifier = Modifier.size(48.dp)
                    )
                    Spacer(modifier = Modifier.height(12.dp))
                    Text(
                        text = "RNS Balance Maintainer",
                        fontWeight = FontWeight.Bold,
                        fontSize = 17.sp,
                        color = DeepNavy
                    )
                    Text(
                        text = uiState.currentUser?.displayName ?: "",
                        fontSize = 13.sp,
                        color = RoyalBlue,
                        fontWeight = FontWeight.Medium
                    )
                    Text(
                        text = uiState.currentUser?.email ?: "",
                        fontSize = 12.sp,
                        color = MutedSlate
                    )
                }
                HorizontalDivider(color = BorderSlate)
                Spacer(modifier = Modifier.height(8.dp))

                var mastersMenuExpanded by remember { mutableStateOf(true) }
                var stockMenuExpanded by remember { mutableStateOf(true) }

                NavigationDrawerItem(
                    label = { Text("Dashboard", fontWeight = FontWeight.Medium) },
                    icon = { Icon(Icons.Default.Dashboard, contentDescription = null) },
                    selected = currentSection == AppSection.DASHBOARD,
                    onClick = { navigateTo(AppSection.DASHBOARD) },
                    colors = NavigationDrawerItemDefaults.colors(
                        selectedContainerColor = LightBlueTint,
                        selectedIconColor = RoyalBlue,
                        selectedTextColor = RoyalBlue,
                        unselectedIconColor = MutedSlate,
                        unselectedTextColor = DeepNavy
                    ),
                    modifier = Modifier.padding(horizontal = 12.dp, vertical = 2.dp)
                )

                // Expandable Add Masters Dropdown
                NavigationDrawerItem(
                    label = { Text("Add Masters", fontWeight = FontWeight.Medium) },
                    icon = { Icon(Icons.Default.AccountBalance, contentDescription = null) },
                    badge = {
                        Icon(
                            imageVector = if (mastersMenuExpanded) Icons.Default.ExpandLess else Icons.Default.ExpandMore,
                            contentDescription = null
                        )
                    },
                    selected = currentSection == AppSection.MASTER_WORKSPACE,
                    onClick = { mastersMenuExpanded = !mastersMenuExpanded },
                    colors = NavigationDrawerItemDefaults.colors(
                        selectedContainerColor = LightBlueTint.copy(alpha = 0.5f),
                        selectedIconColor = RoyalBlue,
                        selectedTextColor = RoyalBlue,
                        unselectedIconColor = MutedSlate,
                        unselectedTextColor = DeepNavy
                    ),
                    modifier = Modifier.padding(horizontal = 12.dp, vertical = 2.dp)
                )

                if (mastersMenuExpanded) {
                    NavigationDrawerItem(
                        label = { Text("Add Master", fontWeight = FontWeight.SemiBold, color = RoyalBlue) },
                        icon = { Icon(Icons.Default.Add, contentDescription = null, tint = RoyalBlue, modifier = Modifier.size(18.dp)) },
                        selected = false,
                        onClick = {
                            scope.launch { drawerState.close() }
                            showAddMasterDialog = true
                        },
                        colors = NavigationDrawerItemDefaults.colors(
                            unselectedIconColor = RoyalBlue,
                            unselectedTextColor = RoyalBlue
                        ),
                        modifier = Modifier.padding(start = 28.dp, end = 12.dp, top = 2.dp, bottom = 2.dp)
                    )

                    uiState.masters.forEach { master ->
                        NavigationDrawerItem(
                            label = { Text(master.name, fontWeight = FontWeight.Normal) },
                            icon = { Icon(Icons.Default.Person, contentDescription = null, modifier = Modifier.size(18.dp)) },
                            selected = currentSection == AppSection.MASTER_WORKSPACE && uiState.selectedMasterId == master.id,
                            onClick = {
                                viewModel.selectMaster(master.id)
                                selectedMasterTab = MasterTab.PERSONS
                                navigateTo(AppSection.MASTER_WORKSPACE)
                            },
                            colors = NavigationDrawerItemDefaults.colors(
                                selectedContainerColor = LightBlueTint,
                                selectedIconColor = RoyalBlue,
                                selectedTextColor = RoyalBlue,
                                unselectedIconColor = MutedSlate,
                                unselectedTextColor = DeepNavy
                            ),
                            modifier = Modifier.padding(start = 28.dp, end = 12.dp, top = 2.dp, bottom = 2.dp)
                        )
                    }
                }

                // Expandable Stock Dropdown (Invested only, no Stock Persons)
                NavigationDrawerItem(
                    label = { Text("Stock", fontWeight = FontWeight.Medium) },
                    icon = { Icon(Icons.Default.AccountBalanceWallet, contentDescription = null) },
                    badge = {
                        Icon(
                            imageVector = if (stockMenuExpanded) Icons.Default.ExpandLess else Icons.Default.ExpandMore,
                            contentDescription = null
                        )
                    },
                    selected = currentSection == AppSection.STOCK_INVESTED,
                    onClick = { stockMenuExpanded = !stockMenuExpanded },
                    colors = NavigationDrawerItemDefaults.colors(
                        selectedContainerColor = LightBlueTint.copy(alpha = 0.5f),
                        selectedIconColor = RoyalBlue,
                        selectedTextColor = RoyalBlue,
                        unselectedIconColor = MutedSlate,
                        unselectedTextColor = DeepNavy
                    ),
                    modifier = Modifier.padding(horizontal = 12.dp, vertical = 2.dp)
                )

                if (stockMenuExpanded) {
                    NavigationDrawerItem(
                        label = { Text("Invested", fontWeight = FontWeight.Normal) },
                        icon = { Icon(Icons.Default.TrendingUp, contentDescription = null, modifier = Modifier.size(18.dp)) },
                        selected = currentSection == AppSection.STOCK_INVESTED,
                        onClick = { navigateTo(AppSection.STOCK_INVESTED) },
                        colors = NavigationDrawerItemDefaults.colors(
                            selectedContainerColor = LightBlueTint,
                            selectedIconColor = RoyalBlue,
                            selectedTextColor = RoyalBlue,
                            unselectedIconColor = MutedSlate,
                            unselectedTextColor = DeepNavy
                        ),
                        modifier = Modifier.padding(start = 28.dp, end = 12.dp, top = 2.dp, bottom = 2.dp)
                    )
                }

                NavigationDrawerItem(
                    label = { Text("Settings", fontWeight = FontWeight.Medium) },
                    icon = { Icon(Icons.Default.Settings, contentDescription = null) },
                    selected = currentSection == AppSection.SETTINGS,
                    onClick = { navigateTo(AppSection.SETTINGS) },
                    colors = NavigationDrawerItemDefaults.colors(
                        selectedContainerColor = LightBlueTint,
                        selectedIconColor = RoyalBlue,
                        selectedTextColor = RoyalBlue,
                        unselectedIconColor = MutedSlate,
                        unselectedTextColor = DeepNavy
                    ),
                    modifier = Modifier.padding(horizontal = 12.dp, vertical = 2.dp)
                )

                Spacer(modifier = Modifier.weight(1f))
                HorizontalDivider(color = BorderSlate)
                NavigationDrawerItem(
                    label = { Text("Sign Out", fontWeight = FontWeight.Medium) },
                    icon = { Icon(Icons.Default.ExitToApp, contentDescription = null) },
                    selected = false,
                    onClick = {
                        scope.launch { drawerState.close() }
                        viewModel.logout()
                    },
                    colors = NavigationDrawerItemDefaults.colors(
                        unselectedIconColor = MutedSlate,
                        unselectedTextColor = DeepNavy
                    ),
                    modifier = Modifier.padding(12.dp)
                )
            }
        }
    ) {
        Scaffold(
            topBar = {
                TopAppBar(
                    title = {
                        Text(
                            text = currentSection.title,
                            fontWeight = FontWeight.Bold,
                            fontSize = 18.sp,
                            color = DeepNavy
                        )
                    },
                    navigationIcon = {
                        IconButton(onClick = { scope.launch { drawerState.open() } }) {
                            Icon(Icons.Default.Menu, contentDescription = "Menu", tint = RoyalBlue)
                        }
                    },
                    actions = {
                        IconButton(onClick = { viewModel.refreshAll() }) {
                            Icon(Icons.Default.Refresh, contentDescription = "Refresh", tint = RoyalBlue)
                        }
                    },
                    colors = TopAppBarDefaults.topAppBarColors(containerColor = PureWhite)
                )
            }
        ) { padding ->
            BoxWithConstraints(modifier = Modifier.padding(padding).fillMaxSize()) {
                val density = LocalDensity.current
                val maxDragX = with(density) { (maxWidth - 76.dp).toPx().coerceAtLeast(0f) }
                val minDragY = with(density) { -(maxHeight - 90.dp).toPx().coerceAtLeast(0f) }
                Column(modifier = Modifier.fillMaxSize()) {
                if (uiState.errorMessage != null) {
                    Surface(
                        color = MaterialTheme.colorScheme.error.copy(alpha = 0.08f),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Row(
                            modifier = Modifier.padding(horizontal = 16.dp, vertical = 10.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.SpaceBetween
                        ) {
                            Text(
                                text = uiState.errorMessage ?: "",
                                color = MaterialTheme.colorScheme.error,
                                fontSize = 12.sp,
                                modifier = Modifier.weight(1f)
                            )
                            TextButton(onClick = viewModel::clearError) {
                                Text("Dismiss", color = MaterialTheme.colorScheme.error)
                            }
                        }
                    }
                }
                Box(modifier = Modifier.weight(1f).fillMaxWidth()) {
                    when (currentSection) {
                        AppSection.DASHBOARD -> DashboardScreen(
                            uiState = uiState,
                            addTrigger = addTriggerCount,
                            onOpenMaster = { masterId ->
                                viewModel.selectMaster(masterId)
                                selectedMasterTab = MasterTab.PERSONS
                                navigateTo(AppSection.MASTER_WORKSPACE)
                            },
                            onRecordTransaction = { src, tgt, bank, type, amt, note ->
                                viewModel.recordTransaction(src, tgt, bank, type, amt, note)
                            }
                        )
                        AppSection.MASTER_WORKSPACE -> {
                            val activeMaster = uiState.masters.find { it.id == uiState.selectedMasterId }
                            if (activeMaster != null) {
                                MasterWorkspaceScreen(
                                    master = activeMaster,
                                    uiState = uiState,
                                    selectedTab = selectedMasterTab,
                                    onSelectTab = {
                                        selectedMasterTab = it
                                        addTriggerCount = 0
                                        fabMenuExpanded = false
                                    },
                                    addTrigger = addTriggerCount,
                                    onSelectPerson = viewModel::selectPerson,
                                    onUpdateMaster = viewModel::updateMaster,
                                    onDeleteMaster = viewModel::deleteMaster,
                                    onAddPerson = viewModel::addSourcePerson,
                                    onUpdatePerson = viewModel::updateSourcePerson,
                                    onDeletePerson = viewModel::deleteSourcePerson,
                                    onRecordTransaction = viewModel::recordTransaction,
                                    onCompleteUpiTransaction = viewModel::completeUpiTransaction,
                                    onUpdateTransaction = viewModel::updateTransaction,
                                    onDeleteTransaction = viewModel::deleteTransaction,
                                    onAddInvestment = viewModel::addStockInvestment,
                                    onUpdateInvestment = viewModel::updateStockInvestment,
                                    onDeleteInvestment = viewModel::deleteStockInvestment
                                )
                            } else {
                                Box(modifier = Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                                    Text(
                                        text = "No Master selected. Open the sidebar -> Add Masters -> Add Master.",
                                        color = MutedSlate
                                    )
                                }
                            }
                        }
                        AppSection.STOCK_INVESTED -> StockInvestedScreen(
                            uiState = uiState,
                            addTrigger = addTriggerCount,
                            onAddInvestment = viewModel::addStockInvestment,
                            onUpdateInvestment = viewModel::updateStockInvestment,
                            onDeleteInvestment = viewModel::deleteStockInvestment
                        )
                        AppSection.SETTINGS -> SettingsScreen(
                            uiState = uiState,
                            onUpdateDisplayName = viewModel::updateDisplayName,
                            onUpdateDashboardPrefs = viewModel::updateDashboardPrefs,
                            onTogglePersonOnDashboard = viewModel::togglePersonOnDashboard,
                            onClearAllData = viewModel::clearAllUserData,
                            onLogout = viewModel::logout,
                            onDismissStatus = viewModel::clearStatus,
                            availableVoices = availableVoices,
                            onPreviewVoice = { style, vName ->
                                voiceManager.previewVoice(style, vName)
                            },
                            onStopSpeaking = {
                                voiceManager.stopSpeaking()
                            }
                        )
                    }

                    // Floating Interactive Banking Assistant Companion (all 12 reactions + 5-min idle & night sleep)
                    val mascotMood = when {
                        isListening -> MascotMood.LISTENING
                        isSpeaking -> MascotMood.SPEAKING
                        uiState.isLoading || uiState.isAiLoading -> MascotMood.THINKING
                        uiState.errorMessage != null -> MascotMood.SORRY
                        uiState.statusMessage != null -> MascotMood.SUCCESS
                        isIdleSleeping || isNightSleepTime() -> MascotMood.SLEEP
                        currentSection == AppSection.SETTINGS -> MascotMood.PRIVACY
                        isGreeting -> MascotMood.GREET
                        companionBubble != null -> MascotMood.HAPPY
                        else -> MascotMood.IDLE
                    }
                    Column(
                        horizontalAlignment = Alignment.Start,
                        modifier = Modifier
                            .align(Alignment.BottomStart)
                            .offset { IntOffset(mascotOffsetX.roundToInt(), mascotOffsetY.roundToInt()) }
                            .padding(bottom = 16.dp)
                            .pointerInput(maxDragX, minDragY) {
                                detectDragGestures { change, dragAmount ->
                                    change.consume()
                                    markActive()
                                    mascotOffsetX = (mascotOffsetX + dragAmount.x).coerceIn(0f, maxDragX)
                                    mascotOffsetY = (mascotOffsetY + dragAmount.y).coerceIn(minDragY, 0f)
                                }
                            }
                    ) {
                        if (companionBubble != null) {
                            Surface(
                                color = PureWhite,
                                border = BorderStroke(1.dp, RoyalBlue.copy(alpha = 0.4f)),
                                shape = RoundedCornerShape(12.dp),
                                shadowElevation = 6.dp,
                                modifier = Modifier
                                    .widthIn(max = 220.dp)
                                    .padding(bottom = 6.dp)
                                    .clickable {
                                        markActive()
                                        companionBubble = null
                                    }
                            ) {
                                Text(
                                    text = companionBubble ?: "",
                                    color = DeepNavy,
                                    fontSize = 12.sp,
                                    modifier = Modifier.padding(horizontal = 10.dp, vertical = 8.dp)
                                )
                            }
                        }

                        Surface(
                            shape = RoundedCornerShape(36.dp),
                            color = PureWhite,
                            border = BorderStroke(1.5.dp, RoyalBlue.copy(alpha = 0.45f)),
                            shadowElevation = 8.dp,
                            modifier = Modifier.clickable {
                                markActive()
                                val wasSpeaking = isSpeaking
                                if (wasSpeaking) {
                                    voiceManager.stopSpeaking()
                                    companionBubble = null
                                }
                                mascotTapCount += 1
                                mascotTapJob?.cancel()
                                if (mascotTapCount >= 3) {
                                    mascotTapCount = 0
                                    voiceManager.stopSpeaking()
                                    voiceManager.stopListening()
                                    showLiveJayaScreen = true
                                } else {
                                    val shouldTriggerSingleTap = !wasSpeaking
                                    mascotTapJob = scope.launch {
                                        delay(340L)
                                        val count = mascotTapCount
                                        mascotTapCount = 0
                                        if (count == 1 && shouldTriggerSingleTap) {
                                            if (uiState.dashboardPrefs.voiceCompanionEnabled) {
                                                val granted = ContextCompat.checkSelfPermission(
                                                    context,
                                                    Manifest.permission.RECORD_AUDIO
                                                ) == PackageManager.PERMISSION_GRANTED
                                                if (granted) {
                                                    if (isListening) voiceManager.stopListening() else voiceManager.startListening()
                                                } else {
                                                    micPermissionLauncher.launch(Manifest.permission.RECORD_AUDIO)
                                                }
                                            } else {
                                                showAiSheet = true
                                            }
                                        }
                                    }
                                }
                            }
                        ) {
                            Box(contentAlignment = Alignment.BottomEnd, modifier = Modifier.padding(4.dp)) {
                                RnsRingAnimatedMascot(
                                    mood = mascotMood,
                                    sizeDp = 62.dp,
                                    ringTrackColor = LightBlueTint,
                                    ringSweepColor = RoyalBlue
                                )
                                if (uiState.dashboardPrefs.voiceCompanionEnabled) {
                                    Surface(
                                        color = if (isListening) ErrorRed else RoyalBlue,
                                        shape = RoundedCornerShape(10.dp),
                                        modifier = Modifier.size(22.dp)
                                    ) {
                                        Box(contentAlignment = Alignment.Center) {
                                            Icon(
                                                imageVector = Icons.Default.Mic,
                                                contentDescription = "Voice",
                                                tint = PureWhite,
                                                modifier = Modifier.size(13.dp)
                                            )
                                        }
                                    }
                                }
                            }
                        }
                    }

                    // Single + Speed-Dial button; clicking it reveals RNS AI and Add options
                    val addActionLabel = when (currentSection) {
                        AppSection.DASHBOARD -> "Add Master"
                        AppSection.MASTER_WORKSPACE -> when {
                            uiState.selectedPersonId != null -> null
                            selectedMasterTab == MasterTab.PERSONS -> "Add Person"
                            selectedMasterTab == MasterTab.STOCK -> "Add Investment"
                            else -> null
                        }
                        AppSection.STOCK_INVESTED -> "Add Investment"
                        AppSection.SETTINGS -> null
                    }

                    Column(
                        horizontalAlignment = Alignment.End,
                        verticalArrangement = Arrangement.spacedBy(10.dp),
                        modifier = Modifier
                            .align(Alignment.BottomEnd)
                            .padding(16.dp)
                    ) {
                        if (fabMenuExpanded) {
                            // 1. RNS AI Button
                            Surface(
                                onClick = {
                                    fabMenuExpanded = false
                                    showAiSheet = true
                                },
                                shape = RoundedCornerShape(12.dp),
                                color = PureWhite,
                                border = BorderStroke(1.5.dp, RoyalBlue),
                                shadowElevation = 6.dp
                            ) {
                                Row(
                                    verticalAlignment = Alignment.CenterVertically,
                                    modifier = Modifier.padding(horizontal = 14.dp, vertical = 10.dp)
                                ) {
                                    Icon(
                                        imageVector = Icons.Default.AutoAwesome,
                                        contentDescription = "RNS AI",
                                        tint = RoyalBlue,
                                        modifier = Modifier.size(20.dp)
                                    )
                                    Spacer(modifier = Modifier.width(8.dp))
                                    Text(
                                        text = "RNS AI",
                                        color = RoyalBlue,
                                        fontWeight = FontWeight.SemiBold,
                                        fontSize = 13.sp
                                    )
                                }
                            }

                            // 2. Page Add Button (when applicable)
                            if (addActionLabel != null) {
                                Surface(
                                    onClick = {
                                        fabMenuExpanded = false
                                        if (currentSection == AppSection.DASHBOARD) {
                                            showAddMasterDialog = true
                                        } else {
                                            addTriggerCount += 1
                                        }
                                    },
                                    shape = RoundedCornerShape(12.dp),
                                    color = RoyalBlue,
                                    shadowElevation = 6.dp
                                ) {
                                    Row(
                                        verticalAlignment = Alignment.CenterVertically,
                                        modifier = Modifier.padding(horizontal = 14.dp, vertical = 10.dp)
                                    ) {
                                        Icon(
                                            imageVector = Icons.Default.Add,
                                            contentDescription = addActionLabel,
                                            tint = PureWhite,
                                            modifier = Modifier.size(20.dp)
                                        )
                                        Spacer(modifier = Modifier.width(8.dp))
                                        Text(
                                            text = addActionLabel,
                                            color = PureWhite,
                                            fontWeight = FontWeight.SemiBold,
                                            fontSize = 13.sp
                                        )
                                    }
                                }
                            }
                        }

                        FloatingActionButton(
                            onClick = { fabMenuExpanded = !fabMenuExpanded },
                            containerColor = RoyalBlue,
                            contentColor = PureWhite,
                            shape = RoundedCornerShape(16.dp)
                        ) {
                            Icon(
                                imageVector = if (fabMenuExpanded) Icons.Default.Close else Icons.Default.Add,
                                contentDescription = "Actions"
                            )
                        }
                    }
                }
            }
            }
        }
    }

    if (showAddMasterDialog) {
        MasterFormDialog(
            title = "Add Master",
            initial = null,
            onDismiss = { showAddMasterDialog = false },
            onConfirm = { name, phone, bankAccount, bankName, upiId ->
                viewModel.addMaster(name, phone, bankAccount, bankName, upiId)
                showAddMasterDialog = false
            }
        )
    }

    renderWhatsAppDialogs()

    if (uiState.isLoading) {
        BankingLoadingOverlay()
    }
}

@Composable
private fun WhatsAppBalanceNotifyDialog(
    notification: WhatsAppBalanceNotification,
    onDismiss: () -> Unit,
    onSendWhatsApp: (phone: String, message: String) -> Unit,
    onShareReceiptImage: (phone: String, message: String) -> Unit
) {
    val currency = remember { NumberFormat.getCurrencyInstance(Locale("en", "IN")) }
    var phoneInput by remember(notification) { mutableStateOf(notification.phoneNumber) }

    val actionLabel = if (notification.isAdded) "Added" else "Subtracted"
    val signPrefix = if (notification.isAdded) "+" else "-"
    val messageText = buildString {
        appendLine("Hello ${notification.personName},")
        if (notification.viaSuperMoney) {
            appendLine("Paid via SuperMoney:")
        } else {
            appendLine("Your balance has been updated:")
        }
        appendLine("Previous Balance: ${currency.format(notification.previousBalance)}")
        appendLine("$actionLabel Now: $signPrefix${currency.format(notification.amount)}")
        appendLine("Current Balance: ${currency.format(notification.currentBalance)}")
        if (!notification.upiTxnId.isNullOrBlank()) {
            appendLine("UPI Txn ID: ${notification.upiTxnId}")
        }
        if (!notification.txnRef.isNullOrBlank()) {
            appendLine("Ref: ${notification.txnRef}")
        }
        if (!notification.note.isNullOrBlank()) {
            append("Note: ${notification.note}")
        }
    }.trim()

    AlertDialog(
        onDismissRequest = onDismiss,
        containerColor = PureWhite,
        title = {
            Column {
                Text(
                    text = if (notification.viaSuperMoney) "SuperMoney Payment Done" else "Send WhatsApp Notification",
                    fontSize = 18.sp,
                    fontWeight = FontWeight.Bold,
                    color = DeepNavy
                )
                Text(
                    text = "Notify ${notification.personName} or share receipt image on WhatsApp",
                    fontSize = 12.sp,
                    color = MutedSlate
                )
            }
        },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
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
                        text = messageText,
                        fontSize = 13.sp,
                        lineHeight = 19.sp,
                        color = DeepNavy,
                        modifier = Modifier.padding(12.dp)
                    )
                }
                OutlinedButton(
                    onClick = { onShareReceiptImage(phoneInput, messageText) },
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Icon(
                        imageVector = Icons.Default.Send,
                        contentDescription = null,
                        tint = RoyalBlue,
                        modifier = Modifier.size(16.dp)
                    )
                    Spacer(modifier = Modifier.width(6.dp))
                    Text("Share Receipt Screenshot on WhatsApp", color = RoyalBlue, fontSize = 13.sp)
                }
            }
        },
        confirmButton = {
            Button(
                onClick = { onSendWhatsApp(phoneInput, messageText) },
                enabled = phoneInput.filter { it.isDigit() }.length >= 10,
                colors = ButtonDefaults.buttonColors(
                    containerColor = RoyalBlue,
                    contentColor = PureWhite
                )
            ) {
                Icon(
                    imageVector = Icons.Default.Send,
                    contentDescription = null,
                    modifier = Modifier.size(16.dp)
                )
                Spacer(modifier = Modifier.width(6.dp))
                Text("Send Text")
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) {
                Text("Skip", color = MutedSlate)
            }
        }
    )
}
