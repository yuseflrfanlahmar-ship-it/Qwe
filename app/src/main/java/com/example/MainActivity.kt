package com.example

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.BackHandler
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.AccountBalance
import androidx.compose.material.icons.outlined.Dashboard
import androidx.compose.material.icons.outlined.Inventory2
import androidx.compose.material.icons.outlined.PointOfSale
import androidx.compose.material.icons.rounded.AccountBalance
import androidx.compose.material.icons.rounded.AdminPanelSettings
import androidx.compose.material.icons.rounded.Assessment
import androidx.compose.material.icons.rounded.DarkMode
import androidx.compose.material.icons.rounded.Dashboard
import androidx.compose.material.icons.rounded.Groups
import androidx.compose.material.icons.rounded.Inventory2
import androidx.compose.material.icons.rounded.LightMode
import androidx.compose.material.icons.rounded.Menu
import androidx.compose.material.icons.rounded.PointOfSale
import androidx.compose.material.icons.rounded.Settings
import androidx.compose.material.icons.rounded.ShoppingBag
import androidx.compose.material3.DrawerValue
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalDrawerSheet
import androidx.compose.material3.ModalNavigationDrawer
import androidx.compose.material3.NavigationBar
import androidx.compose.material3.NavigationBarItem
import androidx.compose.material3.NavigationDrawerItem
import androidx.compose.material3.NavigationRail
import androidx.compose.material3.NavigationRailItem
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.material3.rememberDrawerState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.credentials.CredentialManager
import androidx.lifecycle.ViewModelProvider.AndroidViewModelFactory.Companion.APPLICATION_KEY
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import androidx.lifecycle.viewmodel.initializer
import androidx.lifecycle.viewmodel.viewModelFactory
import com.example.data.AccountingRepository
import com.example.data.WorkspaceMode
import com.example.ui.AccountingViewModel
import com.example.ui.AuthScreen
import com.example.ui.screens.AccountingScreen
import com.example.ui.screens.ContactsScreen
import com.example.ui.screens.DashboardScreen
import com.example.ui.screens.InventoryScreen
import com.example.ui.screens.InvoicesScreen
import com.example.ui.screens.ReportsScreen
import com.example.ui.screens.SettingsScreen
import com.example.ui.screens.UsersRolesScreen
import com.example.ui.signOutUser
import com.example.ui.theme.AlMizanTheme
import com.example.ui.theme.LocalFinancialColors
import com.google.firebase.Firebase
import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.auth.auth
import com.google.firebase.firestore.FirebaseFirestore
import kotlinx.coroutines.launch

enum class AppDestination(
    val titleAr: String,
    val selectedIcon: ImageVector,
    val unselectedIcon: ImageVector,
    val inPrimaryBar: Boolean = false,
) {
    DASHBOARD("الرئيسية", Icons.Rounded.Dashboard, Icons.Outlined.Dashboard, true),
    SALES("المبيعات", Icons.Rounded.PointOfSale, Icons.Outlined.PointOfSale, true),
    PURCHASES("المشتريات", Icons.Rounded.ShoppingBag, Icons.Rounded.ShoppingBag, false),
    INVENTORY("المخزون", Icons.Rounded.Inventory2, Icons.Outlined.Inventory2, true),
    ACCOUNTING("المحاسبة", Icons.Rounded.AccountBalance, Icons.Outlined.AccountBalance, true),
    CONTACTS("العملاء والموردون", Icons.Rounded.Groups, Icons.Rounded.Groups, false),
    REPORTS("التقارير", Icons.Rounded.Assessment, Icons.Rounded.Assessment, false),
    USERS("الصلاحيات والسجل", Icons.Rounded.AdminPanelSettings, Icons.Rounded.AdminPanelSettings, false),
    SETTINGS("الإعدادات", Icons.Rounded.Settings, Icons.Rounded.Settings, false),
}

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        setContent {
            AlMizanRoot()
        }
    }
}

@Composable
private fun AlMizanRoot() {
    var currentUser by remember { mutableStateOf(Firebase.auth.currentUser) }
    var localDemoActive by rememberSaveable { mutableStateOf(false) }
    var localDemoUser by rememberSaveable { mutableStateOf("مدير") }
    var authDarkMode by rememberSaveable { mutableStateOf(false) }

    DisposableEffect(Unit) {
        val listener = FirebaseAuth.AuthStateListener { auth ->
            currentUser = auth.currentUser
        }
        Firebase.auth.addAuthStateListener(listener)
        onDispose { Firebase.auth.removeAuthStateListener(listener) }
    }

    val user = currentUser
    when {
        user != null -> {
            val uid = user.uid
            key(uid) {
                val vm: AccountingViewModel = viewModel(
                    key = uid,
                    factory = viewModelFactory {
                        initializer {
                            val app = checkNotNull(this[APPLICATION_KEY])
                            val dbId = app.getString(R.string.firestore_database_id)
                            val db = FirebaseFirestore.getInstance(dbId)
                            AccountingViewModel(
                                repository = AccountingRepository(db),
                                currentUserId = uid,
                                userEmail = user.email.orEmpty(),
                                userDisplayName = user.displayName.orEmpty(),
                            )
                        }
                    }
                )
                AuthenticatedAppShell(viewModel = vm, onLocalExit = {})
            }
        }
        localDemoActive -> {
            key("local_demo_session") {
                val vm: AccountingViewModel = viewModel(
                    key = "local_demo_session",
                    factory = viewModelFactory {
                        initializer {
                            AccountingViewModel(
                                repository = null,
                                currentUserId = "demo_local",
                                userEmail = "demo@almizan.app",
                                userDisplayName = localDemoUser,
                                initialMode = WorkspaceMode.DEMO,
                            )
                        }
                    }
                )
                AuthenticatedAppShell(
                    viewModel = vm,
                    onLocalExit = { localDemoActive = false },
                )
            }
        }
        else -> {
            AlMizanTheme(darkTheme = authDarkMode) {
                AuthScreen(
                    isDarkMode = authDarkMode,
                    onToggleDarkMode = { authDarkMode = !authDarkMode },
                    onAuthSuccess = {
                        localDemoActive = false
                        currentUser = Firebase.auth.currentUser
                    },
                    onDemoLoginSuccess = { name ->
                        localDemoUser = name
                        localDemoActive = true
                    },
                )
            }
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun AuthenticatedAppShell(
    viewModel: AccountingViewModel,
    onLocalExit: () -> Unit,
) {
    val state by viewModel.uiState.collectAsStateWithLifecycle()
    val context = LocalContext.current
    val credentialManager = remember(context) { CredentialManager.create(context) }
    val scope = rememberCoroutineScope()
    val drawerState = rememberDrawerState(DrawerValue.Closed)
    val snackbarHostState = remember { SnackbarHostState() }
    var current by rememberSaveable { mutableStateOf(AppDestination.DASHBOARD) }

    LaunchedEffect(state.message, state.error) {
        state.message?.let {
            snackbarHostState.showSnackbar(it)
            viewModel.clearFeedback()
        }
        state.error?.let {
            snackbarHostState.showSnackbar(it)
            viewModel.clearFeedback()
        }
    }

    if (current != AppDestination.DASHBOARD) {
        BackHandler { current = AppDestination.DASHBOARD }
    }

    AlMizanTheme(darkTheme = state.profile.darkModeEnabled) {
        val fin = LocalFinancialColors.current
        ModalNavigationDrawer(
            drawerState = drawerState,
            drawerContent = {
                ModalDrawerSheet(
                    drawerContainerColor = MaterialTheme.colorScheme.surface,
                ) {
                    Spacer(Modifier.height(20.dp))
                    Text(
                        text = "الميزان المحاسبي",
                        style = MaterialTheme.typography.headlineSmall,
                        color = MaterialTheme.colorScheme.primary,
                        fontWeight = FontWeight.Bold,
                        modifier = Modifier.padding(horizontal = 20.dp),
                    )
                    Text(
                        text = if (state.mode == WorkspaceMode.DEMO) "وضع تجريبي منفصل" else state.profile.companyName,
                        style = MaterialTheme.typography.bodySmall,
                        color = fin.gold,
                        modifier = Modifier.padding(horizontal = 20.dp, vertical = 4.dp),
                    )
                    HorizontalDivider(Modifier.padding(vertical = 12.dp))
                    AppDestination.entries.forEach { dest ->
                        NavigationDrawerItem(
                            icon = { Icon(dest.selectedIcon, contentDescription = dest.titleAr) },
                            label = { Text(dest.titleAr) },
                            selected = current == dest,
                            onClick = {
                                current = dest
                                scope.launch { drawerState.close() }
                            },
                            modifier = Modifier.padding(horizontal = 12.dp, vertical = 2.dp),
                        )
                    }
                }
            },
        ) {
            BoxWithConstraints(modifier = Modifier.fillMaxSize()) {
                val isWide = maxWidth >= 700.dp
                Scaffold(
                    containerColor = MaterialTheme.colorScheme.background,
                    snackbarHost = { SnackbarHost(snackbarHostState) },
                    topBar = {
                        TopAppBar(
                            colors = TopAppBarDefaults.topAppBarColors(
                                containerColor = MaterialTheme.colorScheme.surface,
                                titleContentColor = MaterialTheme.colorScheme.onSurface,
                            ),
                            navigationIcon = {
                                IconButton(
                                    onClick = { scope.launch { drawerState.open() } },
                                    modifier = Modifier.testTag("drawer_menu_button"),
                                ) {
                                    Icon(Icons.Rounded.Menu, contentDescription = "القائمة الجانبية")
                                }
                            },
                            title = {
                                Text(
                                    text = current.titleAr,
                                    style = MaterialTheme.typography.titleLarge,
                                    fontWeight = FontWeight.Bold,
                                )
                            },
                            actions = {
                                IconButton(
                                    onClick = { viewModel.toggleDarkMode() },
                                    modifier = Modifier.testTag("topbar_theme_toggle"),
                                ) {
                                    Icon(
                                        imageVector = if (state.profile.darkModeEnabled) Icons.Rounded.LightMode else Icons.Rounded.DarkMode,
                                        contentDescription = "تبديل الوضع الليلي/النهاري المريح",
                                        tint = fin.gold,
                                    )
                                }
                            },
                        )
                    },
                    bottomBar = {
                        if (!isWide) {
                            NavigationBar(
                                containerColor = MaterialTheme.colorScheme.surface,
                                tonalElevation = 2.dp,
                            ) {
                                AppDestination.entries.filter { it.inPrimaryBar }.forEach { dest ->
                                    NavigationBarItem(
                                        selected = current == dest,
                                        onClick = { current = dest },
                                        icon = {
                                            Icon(
                                                imageVector = if (current == dest) dest.selectedIcon else dest.unselectedIcon,
                                                contentDescription = dest.titleAr,
                                            )
                                        },
                                        label = { Text(dest.titleAr) },
                                    )
                                }
                            }
                        }
                    },
                ) { padding ->
                    Row(
                        modifier = Modifier
                            .fillMaxSize()
                            .padding(padding)
                    ) {
                        if (isWide) {
                            NavigationRail(
                                containerColor = MaterialTheme.colorScheme.surface,
                                modifier = Modifier.fillMaxHeight().width(88.dp),
                            ) {
                                AppDestination.entries.take(6).forEach { dest ->
                                    NavigationRailItem(
                                        selected = current == dest,
                                        onClick = { current = dest },
                                        icon = {
                                            Icon(
                                                imageVector = if (current == dest) dest.selectedIcon else dest.unselectedIcon,
                                                contentDescription = dest.titleAr,
                                            )
                                        },
                                        label = { Text(dest.titleAr, maxLines = 1) },
                                    )
                                }
                            }
                        }
                        Box(modifier = Modifier.weight(1f).fillMaxHeight()) {
                            when (current) {
                                AppDestination.DASHBOARD -> DashboardScreen(
                                    state = state,
                                    onNavigateSales = { current = AppDestination.SALES },
                                    onNavigatePurchases = { current = AppDestination.PURCHASES },
                                    onNavigateInventory = { current = AppDestination.INVENTORY },
                                    onNavigateAccounting = { current = AppDestination.ACCOUNTING },
                                    onNavigateContacts = { current = AppDestination.CONTACTS },
                                    onToggleDemoMode = {
                                        viewModel.switchMode(
                                            if (state.mode == WorkspaceMode.REAL) WorkspaceMode.DEMO else WorkspaceMode.REAL
                                        )
                                    },
                                )
                                AppDestination.SALES -> InvoicesScreen(
                                    state = state,
                                    isSalesMode = true,
                                    onPostInvoice = viewModel::postInvoice,
                                    onCancelInvoice = viewModel::cancelInvoice,
                                )
                                AppDestination.PURCHASES -> InvoicesScreen(
                                    state = state,
                                    isSalesMode = false,
                                    onPostInvoice = viewModel::postInvoice,
                                    onCancelInvoice = viewModel::cancelInvoice,
                                )
                                AppDestination.INVENTORY -> InventoryScreen(
                                    state = state,
                                    onSaveProduct = viewModel::saveProduct,
                                    onDeleteProduct = viewModel::deleteProduct,
                                )
                                AppDestination.ACCOUNTING -> AccountingScreen(
                                    state = state,
                                    onPostJournal = viewModel::postManualJournal,
                                    onPostVoucher = viewModel::postVoucher,
                                )
                                AppDestination.CONTACTS -> ContactsScreen(
                                    state = state,
                                    onSaveContact = viewModel::saveContact,
                                )
                                AppDestination.REPORTS -> ReportsScreen(state = state)
                                AppDestination.USERS -> UsersRolesScreen(
                                    state = state,
                                    onSaveStaff = viewModel::saveStaff,
                                )
                                AppDestination.SETTINGS -> SettingsScreen(
                                    state = state,
                                    onToggleDarkMode = viewModel::toggleDarkMode,
                                    onSwitchMode = viewModel::switchMode,
                                    onSaveSettings = viewModel::saveSettings,
                                    onSignOut = {
                                        onLocalExit()
                                        signOutUser(credentialManager, scope)
                                    },
                                )
                            }
                        }
                    }
                }
            }
        }
    }
}
