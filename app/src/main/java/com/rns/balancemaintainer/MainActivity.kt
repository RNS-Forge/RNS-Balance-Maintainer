package com.rns.balancemaintainer

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.*
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.AccountBalance
import androidx.compose.material.icons.filled.AutoAwesome
import androidx.compose.material.icons.filled.Dashboard
import androidx.compose.material.icons.filled.ExitToApp
import androidx.compose.material.icons.filled.Menu
import androidx.compose.material.icons.filled.Person
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.hilt.navigation.compose.hiltViewModel
import com.rns.balancemaintainer.ui.screens.AiAssistantScreen
import com.rns.balancemaintainer.ui.screens.AuthScreen
import com.rns.balancemaintainer.ui.screens.DashboardScreen
import com.rns.balancemaintainer.ui.screens.SourcePersonsScreen
import com.rns.balancemaintainer.ui.screens.TargetPersonsScreen
import com.rns.balancemaintainer.ui.theme.BorderSlate
import com.rns.balancemaintainer.ui.theme.DeepNavy
import com.rns.balancemaintainer.ui.theme.LightBlueTint
import com.rns.balancemaintainer.ui.theme.MutedSlate
import com.rns.balancemaintainer.ui.theme.PureWhite
import com.rns.balancemaintainer.ui.theme.RnsBalanceMaintainerTheme
import com.rns.balancemaintainer.ui.theme.RoyalBlue
import com.rns.balancemaintainer.ui.viewmodel.MainViewModel
import dagger.hilt.android.AndroidEntryPoint
import kotlinx.coroutines.launch

enum class AppSection(val title: String) {
    DASHBOARD("Dashboard"),
    SOURCE_PERSONS("Source Persons"),
    TARGET_PERSONS("Target Persons & Banks"),
    AI_ASSISTANT("RNS AI Assistant")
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

                val navItems = listOf(
                    Triple(AppSection.DASHBOARD, Icons.Default.Dashboard, "Dashboard"),
                    Triple(AppSection.SOURCE_PERSONS, Icons.Default.Person, "Source Persons"),
                    Triple(AppSection.TARGET_PERSONS, Icons.Default.AccountBalance, "Target Persons & Banks"),
                    Triple(AppSection.AI_ASSISTANT, Icons.Default.AutoAwesome, "RNS AI Assistant")
                )

                navItems.forEach { (section, icon, label) ->
                    NavigationDrawerItem(
                        label = { Text(label, fontWeight = FontWeight.Medium) },
                        icon = { Icon(icon, contentDescription = null) },
                        selected = currentSection == section,
                        onClick = {
                            currentSection = section
                            scope.launch { drawerState.close() }
                        },
                        colors = NavigationDrawerItemDefaults.colors(
                            selectedContainerColor = LightBlueTint,
                            selectedIconColor = RoyalBlue,
                            selectedTextColor = RoyalBlue,
                            unselectedIconColor = MutedSlate,
                            unselectedTextColor = DeepNavy
                        ),
                        modifier = Modifier.padding(horizontal = 12.dp, vertical = 2.dp)
                    )
                }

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
            Box(modifier = Modifier.padding(padding).fillMaxSize()) {
                when (currentSection) {
                    AppSection.DASHBOARD -> DashboardScreen(
                        uiState = uiState,
                        onRecordTransaction = viewModel::recordTransaction
                    )
                    AppSection.SOURCE_PERSONS -> SourcePersonsScreen(
                        sourcePersons = uiState.sourcePersons,
                        onAddSourcePerson = viewModel::addSourcePerson
                    )
                    AppSection.TARGET_PERSONS -> TargetPersonsScreen(
                        targetPersons = uiState.targetPersons,
                        onAddTargetPerson = viewModel::addTargetPerson
                    )
                    AppSection.AI_ASSISTANT -> AiAssistantScreen(
                        messages = uiState.aiMessages,
                        isLoading = uiState.isAiLoading,
                        onSendPrompt = viewModel::sendAiPrompt
                    )
                }
            }
        }
    }
}
