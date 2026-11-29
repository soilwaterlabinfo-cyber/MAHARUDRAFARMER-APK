package com.example

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.BackHandler
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.AccountBalanceWallet
import androidx.compose.material.icons.filled.AdminPanelSettings
import androidx.compose.material.icons.filled.Agriculture
import androidx.compose.material.icons.filled.Home
import androidx.compose.material.icons.filled.Language
import androidx.compose.material.icons.filled.Person
import androidx.compose.material.icons.outlined.AccountBalanceWallet
import androidx.compose.material.icons.outlined.Agriculture
import androidx.compose.material.icons.outlined.Home
import androidx.compose.material.icons.outlined.Person
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.NavigationBar
import androidx.compose.material3.NavigationBarItem
import androidx.compose.material3.NavigationRail
import androidx.compose.material3.NavigationRailItem
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.credentials.CredentialManager
import androidx.lifecycle.ViewModelProvider.AndroidViewModelFactory.Companion.APPLICATION_KEY
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import androidx.lifecycle.viewmodel.initializer
import androidx.lifecycle.viewmodel.viewModelFactory
import com.example.auth.authStateFlow
import com.example.auth.signOut
import com.example.data.FpoRepository
import com.example.model.CompanySettings
import com.example.ui.screens.AdminPanelScreen
import com.example.ui.screens.AuthScreen
import com.example.ui.screens.FarmerDashboardScreen
import com.example.ui.screens.ProjectsScreen
import com.example.ui.screens.ReportsAndProfileScreen
import com.example.ui.screens.SharesScreen
import com.example.ui.strings.AppLang
import com.example.ui.strings.stringsFor
import com.example.ui.theme.MaharudraFpoTheme
import com.example.viewmodel.FpoViewModel
import com.example.viewmodel.UiState
import com.google.firebase.Firebase
import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.auth.FirebaseUser
import com.google.firebase.auth.auth
import com.google.firebase.firestore.FirebaseFirestore
import kotlinx.coroutines.launch

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        setContent {
            MaharudraFpoTheme {
                AppNavigation()
            }
        }
    }
}

@Composable
fun AppNavigation(auth: FirebaseAuth = Firebase.auth) {
    val currentUser by auth.authStateFlow().collectAsStateWithLifecycle(initialValue = auth.currentUser)
    val user = currentUser
    if (user == null) {
        AuthScreen(onAuthSuccess = { })
    } else {
        key(user.uid) {
            MaharudraMainShell(currentUser = user)
        }
    }
}

private data class NavTabItem(
    val label: String,
    val selectedIcon: ImageVector,
    val unselectedIcon: ImageVector,
    val testTag: String
)

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun MaharudraMainShell(currentUser: FirebaseUser) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val credentialManager = remember(context) { CredentialManager.create(context) }

    val viewModel: FpoViewModel = viewModel(
        key = currentUser.uid,
        factory = viewModelFactory {
            initializer {
                val app = checkNotNull(this[APPLICATION_KEY]) {
                    "APPLICATION_KEY missing from CreationExtras"
                }
                val databaseId = app.getString(R.string.firestore_database_id)
                val db = FirebaseFirestore.getInstance(databaseId)
                FpoViewModel(FpoRepository(db), currentUser.uid, currentUser)
            }
        }
    )

    val lang by viewModel.currentLang.collectAsStateWithLifecycle()
    val isAdmin by viewModel.isAdmin.collectAsStateWithLifecycle()
    val isAdminMode by viewModel.isAdminMode.collectAsStateWithLifecycle()
    val isSubmitting by viewModel.isSubmitting.collectAsStateWithLifecycle()

    val settingsState by viewModel.companySettingsState.collectAsStateWithLifecycle()
    val memberState by viewModel.memberProfileState.collectAsStateWithLifecycle()
    val shareTxState by viewModel.myShareTransactionsState.collectAsStateWithLifecycle()
    val projectsState by viewModel.publishedProjectsState.collectAsStateWithLifecycle()
    val projectTxState by viewModel.myProjectTransactionsState.collectAsStateWithLifecycle()
    val grievancesState by viewModel.myGrievancesState.collectAsStateWithLifecycle()

    val allMembersState by viewModel.allMembersState.collectAsStateWithLifecycle()
    val allShareTxState by viewModel.allShareTransactionsState.collectAsStateWithLifecycle()
    val allProjectsAdminState by viewModel.allProjectsAdminState.collectAsStateWithLifecycle()
    val allProjectTxState by viewModel.allProjectTransactionsState.collectAsStateWithLifecycle()
    val allGrievancesState by viewModel.allGrievancesState.collectAsStateWithLifecycle()
    val auditLogsState by viewModel.auditLogsState.collectAsStateWithLifecycle()

    val strings = stringsFor(lang)
    val snackbarHostState = remember { SnackbarHostState() }
    var selectedTab by remember { mutableIntStateOf(0) }

    LaunchedEffect(Unit) {
        viewModel.events.collect { msg ->
            snackbarHostState.showSnackbar(msg)
        }
    }

    // Return to Dashboard tab on system back when in sub-tabs or Admin mode
    BackHandler(enabled = selectedTab != 0 || isAdminMode) {
        if (isAdminMode) {
            viewModel.setAdminMode(false)
        } else {
            selectedTab = 0
        }
    }

    val settings = (settingsState as? UiState.Success)?.data ?: CompanySettings()
    val member = (memberState as? UiState.Success)?.data
    val shareTx = (shareTxState as? UiState.Success)?.data.orEmpty()
    val projects = (projectsState as? UiState.Success)?.data.orEmpty()
    val projectTx = (projectTxState as? UiState.Success)?.data.orEmpty()
    val grievances = (grievancesState as? UiState.Success)?.data.orEmpty()

    val navItems = listOf(
        NavTabItem(strings.navDashboard, Icons.Filled.Home, Icons.Outlined.Home, "nav_tab_dashboard"),
        NavTabItem(strings.navShares, Icons.Filled.AccountBalanceWallet, Icons.Outlined.AccountBalanceWallet, "nav_tab_shares"),
        NavTabItem(strings.navProjects, Icons.Filled.Agriculture, Icons.Outlined.Agriculture, "nav_tab_projects"),
        NavTabItem(strings.navMore, Icons.Filled.Person, Icons.Outlined.Person, "nav_tab_profile")
    )

    Scaffold(
        contentWindowInsets = WindowInsets.safeDrawing,
        snackbarHost = { SnackbarHost(snackbarHostState) },
        topBar = {
            TopAppBar(
                title = {
                    Column {
                        Text(
                            text = if (isAdminMode) "${strings.appTitle} • ${strings.adminPanel}" else strings.appTitle,
                            style = MaterialTheme.typography.titleMedium,
                            fontWeight = FontWeight.Bold,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                        Text(
                            text = if (isAdminMode) "Board & Accounts Control" else strings.farmerPortal,
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                },
                actions = {
                    if (isAdmin) {
                        FilterChip(
                            selected = isAdminMode,
                            onClick = { viewModel.setAdminMode(!isAdminMode) },
                            leadingIcon = {
                                Icon(
                                    imageVector = Icons.Filled.AdminPanelSettings,
                                    contentDescription = strings.adminPanel
                                )
                            },
                            label = {
                                Text(if (isAdminMode) "Farmer View" else "Admin")
                            },
                            modifier = Modifier.testTag("toggle_admin_mode_chip")
                        )
                        Spacer(modifier = Modifier.width(4.dp))
                    }
                    IconButton(
                        onClick = { viewModel.toggleLanguage() },
                        modifier = Modifier.testTag("topbar_language_toggle")
                    ) {
                        Icon(
                            imageVector = Icons.Filled.Language,
                            contentDescription = "Switch Language (${lang.label})"
                        )
                    }
                },
                colors = TopAppBarDefaults.topAppBarColors(
                    containerColor = MaterialTheme.colorScheme.surface
                )
            )
        },
        bottomBar = {
            if (!isAdminMode) {
                BoxWithConstraints {
                    if (maxWidth < 600.dp) {
                        NavigationBar {
                            navItems.forEachIndexed { index, item ->
                                NavigationBarItem(
                                    selected = selectedTab == index,
                                    onClick = { selectedTab = index },
                                    icon = {
                                        Icon(
                                            imageVector = if (selectedTab == index) item.selectedIcon else item.unselectedIcon,
                                            contentDescription = item.label
                                        )
                                    },
                                    label = { Text(item.label, maxLines = 1, overflow = TextOverflow.Ellipsis) },
                                    modifier = Modifier.testTag(item.testTag)
                                )
                            }
                        }
                    }
                }
            }
        }
    ) { innerPadding ->
        BoxWithConstraints(
            modifier = Modifier
                .fillMaxSize()
                .padding(innerPadding)
        ) {
            val useRail = maxWidth >= 600.dp && !isAdminMode
            Row(modifier = Modifier.fillMaxSize()) {
                if (useRail) {
                    NavigationRail {
                        navItems.forEachIndexed { index, item ->
                            NavigationRailItem(
                                selected = selectedTab == index,
                                onClick = { selectedTab = index },
                                icon = {
                                    Icon(
                                        imageVector = if (selectedTab == index) item.selectedIcon else item.unselectedIcon,
                                        contentDescription = item.label
                                    )
                                },
                                label = { Text(item.label) },
                                modifier = Modifier.testTag(item.testTag)
                            )
                        }
                    }
                }

                Box(
                    modifier = Modifier.fillMaxSize(),
                    contentAlignment = Alignment.TopCenter
                ) {
                    val contentModifier = Modifier
                        .widthIn(max = 840.dp)
                        .fillMaxSize()

                    if (isAdminMode && isAdmin) {
                        Box(modifier = contentModifier) {
                            AdminPanelScreen(
                                settings = settings,
                                members = (allMembersState as? UiState.Success)?.data.orEmpty(),
                                shareTransactions = (allShareTxState as? UiState.Success)?.data.orEmpty(),
                                projects = (allProjectsAdminState as? UiState.Success)?.data.orEmpty(),
                                projectTransactions = (allProjectTxState as? UiState.Success)?.data.orEmpty(),
                                grievances = (allGrievancesState as? UiState.Success)?.data.orEmpty(),
                                auditLogs = (auditLogsState as? UiState.Success)?.data.orEmpty(),
                                isSubmitting = isSubmitting,
                                onBootstrapDefaults = { viewModel.adminBootstrapCatalog() },
                                onReviewMemberKyc = { m, approve, num -> viewModel.adminReviewMemberKyc(m, approve, num) },
                                onReviewShareTx = { tx, approve, rem -> viewModel.adminReviewShareTransaction(tx, approve, rem) },
                                onVerifyProjectTx = { ptx, verify, notes -> viewModel.adminVerifyProjectTransaction(ptx, verify, notes) },
                                onAddProjectLedgerEntry = { p, t, amt, ref, notes -> viewModel.adminAddProjectAccountEntry(p, t, amt, ref, notes) },
                                onCreateProject = { te, tm, cat, de, dm, tgt, min, ret, util ->
                                    viewModel.adminCreateProject(te, tm, cat, de, dm, tgt, min, ret, util)
                                },
                                onUpdateSettings = { price, minS, reg, phone, email, addr ->
                                    viewModel.adminUpdateCompanySettings(price, minS, reg, phone, email, addr)
                                },
                                onResolveGrievance = { id, rep -> viewModel.adminResolveGrievance(id, rep) }
                            )
                        }
                    } else {
                        Box(modifier = contentModifier) {
                            val errorMessage = listOf(memberState, shareTxState, projectsState)
                                .filterIsInstance<UiState.Error>()
                                .firstOrNull()?.message

                            if (errorMessage != null) {
                                Surface(
                                    color = MaterialTheme.colorScheme.errorContainer,
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .padding(16.dp)
                                ) {
                                    Text(
                                        text = errorMessage,
                                        color = MaterialTheme.colorScheme.onErrorContainer,
                                        modifier = Modifier.padding(14.dp)
                                    )
                                }
                            } else if (memberState is UiState.Loading && shareTxState is UiState.Loading) {
                                Column(
                                    modifier = Modifier.fillMaxSize(),
                                    verticalArrangement = Arrangement.Center,
                                    horizontalAlignment = Alignment.CenterHorizontally
                                ) {
                                    CircularProgressIndicator()
                                }
                            } else {
                                when (selectedTab) {
                                    0 -> FarmerDashboardScreen(
                                        member = member,
                                        settings = settings,
                                        shareTransactions = shareTx,
                                        projectTransactions = projectTx,
                                        lang = lang,
                                        strings = strings,
                                        onNavigateToShares = { selectedTab = 1 },
                                        onNavigateToProjects = { selectedTab = 2 },
                                        onNavigateToProfile = { selectedTab = 3 },
                                        onNavigateToReports = { selectedTab = 3 },
                                        onNavigateToGrievance = { selectedTab = 3 }
                                    )
                                    1 -> SharesScreen(
                                        member = member,
                                        settings = settings,
                                        shareTransactions = shareTx,
                                        isSubmitting = isSubmitting,
                                        lang = lang,
                                        strings = strings,
                                        onSubmitSharePurchase = { count, mode, utr ->
                                            viewModel.submitSharePurchase(
                                                memberName = member?.fullName?.ifBlank { currentUser.displayName ?: "Farmer" }
                                                    ?: (currentUser.displayName ?: "Farmer"),
                                                memberNumber = member?.memberNumber ?: "",
                                                sharesCount = count,
                                                sharePrice = settings.sharePrice,
                                                minShares = settings.minShares,
                                                paymentMode = mode,
                                                utrReference = utr
                                            )
                                        },
                                        onShowMessage = { msg ->
                                            scope.launch { snackbarHostState.showSnackbar(msg) }
                                        }
                                    )
                                    2 -> ProjectsScreen(
                                        projects = projects,
                                        myProjectTransactions = projectTx,
                                        isSubmitting = isSubmitting,
                                        lang = lang,
                                        strings = strings,
                                        onInvestInProject = { proj, amt, ref, notes ->
                                            viewModel.submitProjectInvestment(
                                                project = proj,
                                                memberName = member?.fullName?.ifBlank { currentUser.displayName ?: "Farmer" }
                                                    ?: (currentUser.displayName ?: "Farmer"),
                                                amount = amt,
                                                paymentRef = ref,
                                                notes = notes
                                            )
                                        }
                                    )
                                    3 -> ReportsAndProfileScreen(
                                        member = member,
                                        userContactLabel = currentUser.phoneNumber?.ifBlank { currentUser.email }
                                            ?: currentUser.email ?: "",
                                        authPhoneNumber = currentUser.phoneNumber ?: "",
                                        settings = settings,
                                        shareTransactions = shareTx,
                                        projects = projects,
                                        projectTransactions = projectTx,
                                        grievances = grievances,
                                        isSubmitting = isSubmitting,
                                        lang = lang,
                                        strings = strings,
                                        onSaveMemberProfile = { name, mob, vil, tal, dist, aadhaar, acres ->
                                            viewModel.saveMemberProfile(name, mob, vil, tal, dist, aadhaar, acres)
                                        },
                                        onSubmitGrievance = { cat, sub, msg ->
                                            viewModel.submitGrievance(
                                                memberName = member?.fullName?.ifBlank { currentUser.displayName ?: "Farmer" }
                                                    ?: (currentUser.displayName ?: "Farmer"),
                                                category = cat,
                                                subject = sub,
                                                message = msg
                                            )
                                        },
                                        onToggleLanguage = { viewModel.toggleLanguage() },
                                        onSignOut = {
                                            signOut(credentialManager, scope)
                                        }
                                    )
                                }
                            }
                        }
                    }
                }
            }
        }
    }
}
