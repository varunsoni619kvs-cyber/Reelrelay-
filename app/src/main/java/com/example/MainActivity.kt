package com.example

import android.graphics.Color
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.SystemBarStyle
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.widthIn
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.History
import androidx.compose.material.icons.filled.Link
import androidx.compose.material.icons.filled.Movie
import androidx.compose.material.icons.outlined.History
import androidx.compose.material.icons.outlined.Link
import androidx.compose.material.icons.outlined.Movie
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.NavigationBar
import androidx.compose.material3.NavigationBarItem
import androidx.compose.material3.NavigationBarItemDefaults
import androidx.compose.material3.NavigationRail
import androidx.compose.material3.NavigationRailItem
import androidx.compose.material3.NavigationRailItemDefaults
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Snackbar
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
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import androidx.credentials.CredentialManager
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import androidx.lifecycle.viewmodel.initializer
import androidx.lifecycle.viewmodel.viewModelFactory
import androidx.navigation.NavType
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import androidx.navigation.compose.currentBackStackEntryAsState
import androidx.navigation.compose.rememberNavController
import androidx.navigation.navArgument
import com.example.data.firestore.AutomationRepository
import com.example.data.instagram.InstagramGraphApi
import com.example.data.instagram.InstagramSessionStore
import com.example.data.instagram.InstagramSyncService
import com.example.model.UiState
import com.example.ui.auth.AuthScreen
import com.example.ui.auth.GoogleAuthHelper
import com.example.ui.screens.ActivityScreen
import com.example.ui.screens.ConnectScreen
import com.example.ui.screens.ReelEditorScreen
import com.example.ui.screens.ReelsDashboardScreen
import com.example.ui.theme.BrushedAluminum
import com.example.ui.theme.CharcoalBase
import com.example.ui.theme.DarkInk
import com.example.ui.theme.ErrorCoral
import com.example.ui.theme.ErrorCoralContainer
import com.example.ui.theme.PlatinumSilver
import com.example.ui.theme.ReelRelayGradients
import com.example.ui.theme.ReelRelayTheme
import com.example.ui.theme.SlateElevated
import com.example.ui.viewmodel.ReelRelayViewModel
import com.google.firebase.Firebase
import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.auth.auth
import kotlinx.coroutines.launch

const val ROUTE_REELS = "reels"
const val ROUTE_ACTIVITY = "activity"
const val ROUTE_CONNECT = "connect"
const val ROUTE_EDITOR = "editor/{reelId}"

private data class TopTabItem(
    val route: String,
    val labelRes: Int,
    val selectedIcon: ImageVector,
    val unselectedIcon: ImageVector,
    val testTag: String
)

private val topTabs = listOf(
    TopTabItem(
        route = ROUTE_REELS,
        labelRes = R.string.nav_reels,
        selectedIcon = Icons.Filled.Movie,
        unselectedIcon = Icons.Outlined.Movie,
        testTag = "nav_tab_reels"
    ),
    TopTabItem(
        route = ROUTE_ACTIVITY,
        labelRes = R.string.nav_activity,
        selectedIcon = Icons.Filled.History,
        unselectedIcon = Icons.Outlined.History,
        testTag = "nav_tab_activity"
    ),
    TopTabItem(
        route = ROUTE_CONNECT,
        labelRes = R.string.nav_connect,
        selectedIcon = Icons.Filled.Link,
        unselectedIcon = Icons.Outlined.Link,
        testTag = "nav_tab_connect"
    )
)

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        enableEdgeToEdge(
            statusBarStyle = SystemBarStyle.dark(Color.TRANSPARENT),
            navigationBarStyle = SystemBarStyle.dark(Color.TRANSPARENT)
        )
        super.onCreate(savedInstanceState)
        // Enable Screen Privacy Shield by default until user preference loads
        window.setFlags(
            android.view.WindowManager.LayoutParams.FLAG_SECURE,
            android.view.WindowManager.LayoutParams.FLAG_SECURE
        )
        setContent {
            ReelRelayTheme {
                ReelRelayRoot(
                    onUpdateScreenPrivacy = { enabled ->
                        if (enabled) {
                            window.setFlags(
                                android.view.WindowManager.LayoutParams.FLAG_SECURE,
                                android.view.WindowManager.LayoutParams.FLAG_SECURE
                            )
                        } else {
                            window.clearFlags(android.view.WindowManager.LayoutParams.FLAG_SECURE)
                        }
                    }
                )
            }
        }
    }
}

@Composable
fun ReelRelayRoot(
    onUpdateScreenPrivacy: (Boolean) -> Unit = {}
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val credentialManager = remember(context) { CredentialManager.create(context) }
    val securityStore = remember(context) { com.example.security.SecurityVaultStore(context.applicationContext) }
    val sessionStore = remember(context) { InstagramSessionStore(context.applicationContext) }
    val securitySettings by securityStore.settingsFlow.collectAsStateWithLifecycle(
        initialValue = com.example.security.SecuritySettings()
    )

    val firebaseReady = remember(context) {
        com.google.firebase.FirebaseApp.getApps(context).isNotEmpty()
    }

    var currentUser by remember {
        mutableStateOf(if (firebaseReady) Firebase.auth.currentUser else null)
    }
    var vaultUnlocked by remember { mutableStateOf(false) }

    LaunchedEffect(securitySettings.screenPrivacyEnabled) {
        onUpdateScreenPrivacy(securitySettings.screenPrivacyEnabled)
    }

    // Re-lock vault automatically when app moves to background
    val lifecycleOwner = androidx.lifecycle.compose.LocalLifecycleOwner.current
    DisposableEffect(lifecycleOwner, securitySettings.vaultLockEnabled) {
        val observer = androidx.lifecycle.LifecycleEventObserver { _, event ->
            if (event == androidx.lifecycle.Lifecycle.Event.ON_STOP && securitySettings.vaultLockEnabled) {
                vaultUnlocked = false
            }
        }
        lifecycleOwner.lifecycle.addObserver(observer)
        onDispose { lifecycleOwner.lifecycle.removeObserver(observer) }
    }

    if (firebaseReady) {
        DisposableEffect(Unit) {
            val listener = FirebaseAuth.AuthStateListener { auth ->
                currentUser = auth.currentUser
            }
            Firebase.auth.addAuthStateListener(listener)
            onDispose { Firebase.auth.removeAuthStateListener(listener) }
        }
    }

    val user = currentUser
    if (firebaseReady && user == null) {
        AuthScreen(onAuthSuccess = { currentUser = Firebase.auth.currentUser })
    } else if (securitySettings.vaultLockEnabled && !vaultUnlocked) {
        com.example.ui.auth.AppLockScreen(
            settings = securitySettings,
            onVerifyPasscode = { candidate -> securityStore.verifyPasscode(candidate) },
            onUnlocked = { vaultUnlocked = true },
            onForgotSignOutAndWipe = {
                scope.launch {
                    sessionStore.clearSession()
                    securityStore.disableVaultPasscode()
                    if (firebaseReady) {
                        GoogleAuthHelper.signOut(
                            credentialManager = credentialManager,
                            scope = scope,
                            onSignOutComplete = {
                                vaultUnlocked = false
                                currentUser = null
                            }
                        )
                    } else {
                        vaultUnlocked = false
                    }
                }
            }
        )
    } else {
        val activeUserId = if (firebaseReady) user!!.uid else "local_device"
        key(activeUserId) {
            AuthenticatedReelRelayApp(
                currentUserId = activeUserId,
                isLocalMode = !firebaseReady,
                userEmail = user?.email,
                userName = user?.displayName,
                securityStore = securityStore,
                securitySettings = securitySettings,
                onVaultLockEnabled = { vaultUnlocked = true },
                onSignedOut = {
                    vaultUnlocked = false
                    currentUser = null
                }
            )
        }
    }
}

@Composable
private fun AuthenticatedReelRelayApp(
    currentUserId: String,
    isLocalMode: Boolean,
    userEmail: String?,
    userName: String?,
    securityStore: com.example.security.SecurityVaultStore,
    securitySettings: com.example.security.SecuritySettings,
    onVaultLockEnabled: () -> Unit,
    onSignedOut: () -> Unit
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val credentialManager = remember(context) { CredentialManager.create(context) }

    val viewModel: ReelRelayViewModel = viewModel(
        key = currentUserId,
        factory = viewModelFactory {
            initializer {
                val repo: com.example.data.firestore.AutomationStore = if (isLocalMode) {
                    com.example.data.local.LocalAutomationStore(context.applicationContext)
                } else {
                    AutomationRepository(context.applicationContext)
                }
                val sessionStore = InstagramSessionStore(context.applicationContext)
                val api = InstagramGraphApi.create()
                val syncService = InstagramSyncService(api = api, store = repo)
                ReelRelayViewModel(
                    store = repo,
                    sessionStore = sessionStore,
                    syncService = syncService
                )
            }
        }
    )

    val reelsState by viewModel.reelsState.collectAsStateWithLifecycle()
    val logsState by viewModel.logsState.collectAsStateWithLifecycle()
    val instagramSession by viewModel.instagramSession.collectAsStateWithLifecycle()
    val actionState by viewModel.actionState.collectAsStateWithLifecycle()

    val snackbarHostState = remember { SnackbarHostState() }

    LaunchedEffect(actionState.message) {
        val msg = actionState.message ?: return@LaunchedEffect
        snackbarHostState.showSnackbar(msg)
        viewModel.clearMessage()
    }

    val navController = rememberNavController()
    val backStackEntry by navController.currentBackStackEntryAsState()
    val currentRoute = backStackEntry?.destination?.route ?: ROUTE_REELS
    val showNavigationChrome = currentRoute in setOf(ROUTE_REELS, ROUTE_ACTIVITY, ROUTE_CONNECT)

    BoxWithConstraints(
        modifier = Modifier
            .fillMaxSize()
            .background(ReelRelayGradients.ScreenBackground)
    ) {
        val useNavigationRail = maxWidth >= 600.dp

        Row(modifier = Modifier.fillMaxSize()) {
            if (useNavigationRail && showNavigationChrome) {
                NavigationRail(
                    containerColor = CharcoalBase,
                    contentColor = PlatinumSilver
                ) {
                    topTabs.forEach { tab ->
                        val selected = currentRoute == tab.route
                        NavigationRailItem(
                            selected = selected,
                            onClick = {
                                if (!selected) {
                                    navController.navigate(tab.route) {
                                        popUpTo(ROUTE_REELS) { saveState = true }
                                        launchSingleTop = true
                                        restoreState = true
                                    }
                                }
                            },
                            icon = {
                                Icon(
                                    imageVector = if (selected) tab.selectedIcon else tab.unselectedIcon,
                                    contentDescription = stringResource(tab.labelRes)
                                )
                            },
                            label = { Text(stringResource(tab.labelRes)) },
                            colors = NavigationRailItemDefaults.colors(
                                selectedIconColor = DarkInk,
                                selectedTextColor = PlatinumSilver,
                                indicatorColor = PlatinumSilver,
                                unselectedIconColor = BrushedAluminum,
                                unselectedTextColor = BrushedAluminum
                            ),
                            modifier = Modifier.testTag(tab.testTag)
                        )
                    }
                }
            }

            Scaffold(
                containerColor = androidx.compose.ui.graphics.Color.Transparent,
                contentWindowInsets = WindowInsets.safeDrawing,
                snackbarHost = {
                    SnackbarHost(hostState = snackbarHostState) { data ->
                        Snackbar(
                            snackbarData = data,
                            containerColor = if (actionState.isError) ErrorCoralContainer else SlateElevated,
                            contentColor = if (actionState.isError) ErrorCoral else PlatinumSilver
                        )
                    }
                },
                bottomBar = {
                    if (!useNavigationRail && showNavigationChrome) {
                        NavigationBar(
                            containerColor = CharcoalBase,
                            contentColor = PlatinumSilver
                        ) {
                            topTabs.forEach { tab ->
                                val selected = currentRoute == tab.route
                                NavigationBarItem(
                                    selected = selected,
                                    onClick = {
                                        if (!selected) {
                                            navController.navigate(tab.route) {
                                                popUpTo(ROUTE_REELS) { saveState = true }
                                                launchSingleTop = true
                                                restoreState = true
                                            }
                                        }
                                    },
                                    icon = {
                                        Icon(
                                            imageVector = if (selected) tab.selectedIcon else tab.unselectedIcon,
                                            contentDescription = stringResource(tab.labelRes)
                                        )
                                    },
                                    label = { Text(stringResource(tab.labelRes)) },
                                    colors = NavigationBarItemDefaults.colors(
                                        selectedIconColor = DarkInk,
                                        selectedTextColor = PlatinumSilver,
                                        indicatorColor = PlatinumSilver,
                                        unselectedIconColor = BrushedAluminum,
                                        unselectedTextColor = BrushedAluminum
                                    ),
                                    modifier = Modifier.testTag(tab.testTag)
                                )
                            }
                        }
                    }
                }
            ) { innerPadding ->
                Box(
                    modifier = Modifier
                        .fillMaxSize()
                        .padding(innerPadding)
                ) {
                    NavHost(
                        navController = navController,
                        startDestination = ROUTE_REELS
                    ) {
                        composable(ROUTE_REELS) {
                            ReelsDashboardScreen(
                                reelsState = reelsState,
                                instagramSession = instagramSession,
                                isSyncing = actionState.syncingInstagram,
                                onSyncAndRun = { viewModel.syncAndRunNow() },
                                onToggleAutomation = { id, enabled ->
                                    viewModel.toggleAutomation(id, enabled)
                                },
                                onOpenReelEditor = { reelId ->
                                    navController.navigate("editor/$reelId")
                                },
                                onOpenConnectTab = {
                                    navController.navigate(ROUTE_CONNECT) {
                                        popUpTo(ROUTE_REELS) { saveState = true }
                                        launchSingleTop = true
                                        restoreState = true
                                    }
                                },
                                onAddReelLink = { url, title, triggerWord, dmMessage, replyEnabled, replyText ->
                                    viewModel.addReelByLink(
                                        rawUrl = url,
                                        rawTitle = title,
                                        defaultTriggerWord = triggerWord,
                                        defaultDmMessage = dmMessage,
                                        publicReplyEnabled = replyEnabled,
                                        publicReplyText = replyText,
                                        onCreated = { reelId ->
                                            navController.navigate("editor/$reelId")
                                        }
                                    )
                                }
                            )
                        }

                        composable(ROUTE_ACTIVITY) {
                            ActivityScreen(
                                logsState = logsState,
                                onDeleteLog = { viewModel.deleteLog(it) }
                            )
                        }

                        composable(ROUTE_CONNECT) {
                            ConnectScreen(
                                instagramSession = instagramSession,
                                securitySettings = securitySettings,
                                userEmail = userEmail,
                                userName = userName,
                                isConnecting = actionState.connectingInstagram,
                                isSyncing = actionState.syncingInstagram,
                                onConnectInstagram = { token -> viewModel.connectInstagram(token) },
                                onDisconnectInstagram = { viewModel.disconnectInstagram() },
                                onSyncAndRun = { viewModel.syncAndRunNow() },
                                onToggleScreenPrivacy = { enabled ->
                                    scope.launch { securityStore.setScreenPrivacyEnabled(enabled) }
                                },
                                onEnableVaultPasscode = { passcode, callback ->
                                    scope.launch {
                                        val res = securityStore.enableVaultPasscode(passcode)
                                        if (res.isSuccess) {
                                            onVaultLockEnabled()
                                            callback(null)
                                            snackbarHostState.showSnackbar("App Vault Passcode enabled.")
                                        } else {
                                            callback(res.exceptionOrNull()?.localizedMessage ?: "Invalid passcode.")
                                        }
                                    }
                                },
                                onDisableVaultPasscode = {
                                    scope.launch {
                                        securityStore.disableVaultPasscode()
                                        snackbarHostState.showSnackbar("App Vault Passcode disabled.")
                                    }
                                },
                                onSignOut = {
                                    GoogleAuthHelper.signOut(
                                        credentialManager = credentialManager,
                                        scope = scope,
                                        onSignOutComplete = onSignedOut
                                    )
                                },
                                isLocalMode = isLocalMode
                            )
                        }

                        composable(
                            route = ROUTE_EDITOR,
                            arguments = listOf(navArgument("reelId") { type = NavType.StringType })
                        ) { entry ->
                            val reelId = entry.arguments?.getString("reelId").orEmpty()
                            val reels = (reelsState as? UiState.Success)?.data.orEmpty()
                            val targetReel = reels.firstOrNull { it.id == reelId }

                            if (targetReel != null) {
                                ReelEditorScreen(
                                    reel = targetReel,
                                    isSaving = actionState.busy,
                                    isInstagramConnected = instagramSession.connected,
                                    isSyncing = actionState.syncingInstagram,
                                    onBack = { navController.popBackStack() },
                                    onSave = { updated ->
                                        viewModel.saveReelRule(updated) {
                                            navController.popBackStack()
                                        }
                                    },
                                    onDelete = { id ->
                                        viewModel.deleteReel(id) {
                                            navController.popBackStack()
                                        }
                                    },
                                    onLogTestTrigger = { reelDraft, sampleComment, evalResult ->
                                        viewModel.logTestTrigger(reelDraft, sampleComment, evalResult)
                                    },
                                    onScanPastComments = { reelDraft ->
                                        viewModel.scanPastCommentsForReel(reelDraft)
                                    }
                                )
                            } else {
                                LaunchedEffect(reelId) {
                                    navController.popBackStack()
                                }
                            }
                        }
                    }
                }
            }
        }
    }
}

