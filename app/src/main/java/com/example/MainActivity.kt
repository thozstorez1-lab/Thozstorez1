package com.example

import android.app.Application
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.AccountBalanceWallet
import androidx.compose.material.icons.filled.AdminPanelSettings
import androidx.compose.material.icons.filled.Dns
import androidx.compose.material.icons.filled.Hub
import androidx.compose.material.icons.filled.ShoppingBag
import androidx.compose.material.icons.outlined.AccountBalanceWallet
import androidx.compose.material.icons.outlined.AdminPanelSettings
import androidx.compose.material.icons.outlined.Dns
import androidx.compose.material.icons.outlined.Hub
import androidx.compose.material.icons.outlined.ShoppingBag
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.NavigationBar
import androidx.compose.material3.NavigationBarItem
import androidx.compose.material3.NavigationRail
import androidx.compose.material3.NavigationRailItem
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import androidx.credentials.CredentialManager
import androidx.lifecycle.ViewModelProvider.AndroidViewModelFactory.Companion.APPLICATION_KEY
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import androidx.lifecycle.viewmodel.initializer
import androidx.lifecycle.viewmodel.viewModelFactory
import kotlinx.coroutines.launch
import androidx.navigation.NavGraph.Companion.findStartDestination
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import androidx.navigation.compose.currentBackStackEntryAsState
import androidx.navigation.compose.rememberNavController
import com.example.auth.signOut
import com.example.data.ExternalIntegrationsService
import com.example.data.PanelKuRepository
import com.example.model.AdminIntegrationSecrets
import com.example.model.PublicSettings
import com.example.model.UiState
import com.example.model.UserProfile
import com.example.ui.MainViewModel
import com.example.ui.screens.AdminScreen
import com.example.ui.screens.AuthScreen
import com.example.ui.screens.AutomationHubScreen
import com.example.ui.screens.DashboardScreen
import com.example.ui.screens.MarketplaceScreen
import com.example.ui.screens.PanelCreateScreen
import com.example.ui.theme.PanelKuTheme
import com.google.firebase.Firebase
import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.auth.auth
import com.google.firebase.firestore.FirebaseFirestore

const val ROUTE_DASHBOARD = "dashboard"
const val ROUTE_PANEL = "panel"
const val ROUTE_MARKETPLACE = "marketplace"
const val ROUTE_HUB = "hub"
const val ROUTE_ADMIN = "admin"

private enum class NavItem(
    val route: String,
    val label: String,
    val selectedIcon: ImageVector,
    val unselectedIcon: ImageVector,
) {
    Dashboard(ROUTE_DASHBOARD, "Saldo", Icons.Filled.AccountBalanceWallet, Icons.Outlined.AccountBalanceWallet),
    Panel(ROUTE_PANEL, "Panel", Icons.Filled.Dns, Icons.Outlined.Dns),
    Marketplace(ROUTE_MARKETPLACE, "Produk", Icons.Filled.ShoppingBag, Icons.Outlined.ShoppingBag),
    Hub(ROUTE_HUB, "Hub", Icons.Filled.Hub, Icons.Outlined.Hub),
    Admin(ROUTE_ADMIN, "Admin", Icons.Filled.AdminPanelSettings, Icons.Outlined.AdminPanelSettings),
}

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        setContent {
            PanelKuTheme(darkTheme = true) {
                AppRoot()
            }
        }
    }
}

@Composable
fun AppRoot() {
    var currentUser by remember { mutableStateOf(Firebase.auth.currentUser) }

    DisposableEffect(Unit) {
        val listener = FirebaseAuth.AuthStateListener { auth ->
            currentUser = auth.currentUser
        }
        Firebase.auth.addAuthStateListener(listener)
        onDispose { Firebase.auth.removeAuthStateListener(listener) }
    }

    val user = currentUser
    if (user == null) {
        AuthScreen(
            onAuthSuccess = { currentUser = Firebase.auth.currentUser }
        )
    } else {
        key(user.uid) {
            AuthenticatedShell(
                currentUserId = user.uid,
                userEmail = user.email.orEmpty(),
                userDisplayName = user.displayName.orEmpty(),
                isEmailVerified = user.isEmailVerified
            )
        }
    }
}

@Composable
private fun AuthenticatedShell(
    currentUserId: String,
    userEmail: String,
    userDisplayName: String,
    isEmailVerified: Boolean,
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val credentialManager = remember { CredentialManager.create(context) }

    val viewModel: MainViewModel = viewModel(
        key = currentUserId,
        factory = viewModelFactory {
            initializer {
                val app: Application = checkNotNull(this[APPLICATION_KEY])
                val databaseId = app.getString(R.string.firestore_database_id)
                val db = FirebaseFirestore.getInstance(databaseId)
                MainViewModel(
                    repository = PanelKuRepository(db),
                    integrations = ExternalIntegrationsService(),
                    currentUserId = currentUserId,
                    userEmail = userEmail,
                    userDisplayName = userDisplayName,
                    isEmailVerified = isEmailVerified
                )
            }
        }
    )

    val isAdmin by viewModel.isAdmin.collectAsStateWithLifecycle()
    val isBusy by viewModel.isBusy.collectAsStateWithLifecycle()
    val profileState by viewModel.userProfileState.collectAsStateWithLifecycle()
    val settingsState by viewModel.publicSettingsState.collectAsStateWithLifecycle()
    val secretsState by viewModel.adminSecretsState.collectAsStateWithLifecycle()
    val productsState by viewModel.productsState.collectAsStateWithLifecycle()
    val purchasesState by viewModel.purchasesState.collectAsStateWithLifecycle()
    val submissionsState by viewModel.submissionsState.collectAsStateWithLifecycle()
    val transactionsState by viewModel.transactionsState.collectAsStateWithLifecycle()
    val lastGitHubResult by viewModel.lastGitHubResult.collectAsStateWithLifecycle()
    val lastKipayUrl by viewModel.lastKipayPaymentUrl.collectAsStateWithLifecycle()

    val snackbarHostState = remember { SnackbarHostState() }
    LaunchedEffect(Unit) {
        viewModel.events.collect { msg ->
            snackbarHostState.showSnackbar(msg)
        }
    }

    val navController = rememberNavController()
    val navBackStackEntry by navController.currentBackStackEntryAsState()
    val currentRoute = navBackStackEntry?.destination?.route ?: ROUTE_DASHBOARD

    val navItems = remember(isAdmin) {
        if (isAdmin) NavItem.entries else NavItem.entries.filter { it != NavItem.Admin }
    }

    fun navigateTab(route: String) {
        navController.navigate(route) {
            popUpTo(navController.graph.findStartDestination().id) {
                saveState = true
            }
            launchSingleTop = true
            restoreState = true
        }
    }

    val userProfile = (profileState as? UiState.Success)?.data ?: UserProfile(userId = currentUserId, email = userEmail, displayName = userDisplayName)
    val publicSettings = (settingsState as? UiState.Success)?.data ?: PublicSettings()
    val secrets = (secretsState as? UiState.Success)?.data ?: AdminIntegrationSecrets()

    BoxWithConstraints(modifier = Modifier.fillMaxSize()) {
        val useRail = maxWidth >= 680.dp

        Scaffold(
            contentWindowInsets = WindowInsets.safeDrawing,
            containerColor = MaterialTheme.colorScheme.background,
            snackbarHost = { SnackbarHost(snackbarHostState) },
            bottomBar = {
                if (!useRail) {
                    NavigationBar(containerColor = MaterialTheme.colorScheme.surface) {
                        navItems.forEach { item ->
                            val selected = currentRoute == item.route
                            NavigationBarItem(
                                selected = selected,
                                onClick = { navigateTab(item.route) },
                                icon = {
                                    Icon(
                                        imageVector = if (selected) item.selectedIcon else item.unselectedIcon,
                                        contentDescription = item.label
                                    )
                                },
                                label = { Text(item.label, maxLines = 1) }
                            )
                        }
                    }
                }
            }
        ) { innerPadding ->
            Row(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(innerPadding)
            ) {
                if (useRail) {
                    NavigationRail(containerColor = MaterialTheme.colorScheme.surface) {
                        navItems.forEach { item ->
                            val selected = currentRoute == item.route
                            NavigationRailItem(
                                selected = selected,
                                onClick = { navigateTab(item.route) },
                                icon = {
                                    Icon(
                                        imageVector = if (selected) item.selectedIcon else item.unselectedIcon,
                                        contentDescription = item.label
                                    )
                                },
                                label = { Text(item.label) }
                            )
                        }
                    }
                }

                NavHost(
                    navController = navController,
                    startDestination = ROUTE_DASHBOARD,
                    modifier = Modifier.weight(1f)
                ) {
                    composable(ROUTE_DASHBOARD) {
                        DashboardScreen(
                            userProfileState = profileState,
                            purchasesState = purchasesState,
                            transactionsState = transactionsState,
                            publicSettings = publicSettings,
                            isAdmin = isAdmin,
                            lastKipayUrl = lastKipayUrl,
                            onTopUpKipay = viewModel::requestTopUpKipay,
                            onRequestWithdraw = viewModel::requestWithdraw,
                            onClearKipayDialog = viewModel::clearKipayPaymentDialog,
                            onNavigateToPanel = { navigateTab(ROUTE_PANEL) },
                            onNavigateToMarketplace = { navigateTab(ROUTE_MARKETPLACE) },
                            onSignOut = {
                                signOut(credentialManager, scope)
                            },
                            onNotify = { msg ->
                                scope.launch { snackbarHostState.showSnackbar(msg) }
                            }
                        )
                    }

                    composable(ROUTE_PANEL) {
                        PanelCreateScreen(
                            userProfile = userProfile,
                            publicSettings = publicSettings,
                            isAdmin = isAdmin,
                            isPanelConfigured = secrets.panelDomain.isNotBlank() && secrets.pltaKey.isNotBlank(),
                            isBusy = isBusy,
                            onCreatePanel = viewModel::createPterodactylPanel,
                            onOpenAdminSettings = {
                                if (isAdmin) navigateTab(ROUTE_ADMIN)
                            }
                        )
                    }

                    composable(ROUTE_MARKETPLACE) {
                        MarketplaceScreen(
                            userProfile = userProfile,
                            productsState = productsState,
                            submissionsState = submissionsState,
                            isBusy = isBusy,
                            onBuyProduct = viewModel::buyProduct,
                            onSubmitFile = viewModel::submitUserFileForApproval
                        )
                    }

                    composable(ROUTE_HUB) {
                        AutomationHubScreen(
                            isAdmin = isAdmin,
                            secrets = secrets,
                            isBusy = isBusy,
                            lastGitHubResult = lastGitHubResult,
                            automationIdeas = viewModel.automationIdeas,
                            onGenerateHtmlPreview = viewModel::generateHtmlPreview,
                            onGenerateTelegramScript = viewModel::generateTelegramScript,
                            onUploadHtmlToGitHub = viewModel::uploadDashboardHtmlToGitHub,
                            onNotify = { msg ->
                                scope.launch { snackbarHostState.showSnackbar(msg) }
                            }
                        )
                    }

                    if (isAdmin) {
                        composable(ROUTE_ADMIN) {
                            AdminScreen(
                                publicSettings = publicSettings,
                                secrets = secrets,
                                products = (productsState as? UiState.Success)?.data.orEmpty(),
                                submissions = (submissionsState as? UiState.Success)?.data.orEmpty(),
                                transactions = (transactionsState as? UiState.Success)?.data.orEmpty(),
                                isBusy = isBusy,
                                onSaveSettings = viewModel::saveAdminSettings,
                                onTestPterodactyl = viewModel::testPterodactylConnection,
                                onTestTelegram = viewModel::testTelegramConnection,
                                onSaveProduct = viewModel::saveProductAdmin,
                                onDeleteProduct = viewModel::deleteProductAdmin,
                                onApproveSubmission = viewModel::approveSubmission,
                                onRejectSubmission = viewModel::rejectSubmission,
                                onConfirmDeposit = viewModel::confirmKipayDeposit,
                                onMarkWithdrawPaid = viewModel::markWithdrawPaid,
                                onQuickAddOwnBalance = viewModel::adminQuickAddBalance
                            )
                        }
                    }
                }
            }
        }
    }
}
