package com.example

import android.Manifest
import android.content.Intent
import android.graphics.Color as AndroidColor
import android.os.Build
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.SystemBarStyle
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.AutoAwesome
import androidx.compose.material.icons.filled.Folder
import androidx.compose.material.icons.filled.Home
import androidx.compose.material.icons.filled.Shield
import androidx.compose.material.icons.outlined.AutoAwesome
import androidx.compose.material.icons.outlined.DocumentScanner
import androidx.compose.material.icons.outlined.Folder
import androidx.compose.material.icons.outlined.Home
import androidx.compose.material.icons.outlined.Shield
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.FloatingActionButton
import androidx.compose.material3.Icon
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
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.unit.dp
import androidx.credentials.CredentialManager
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.ViewModelProvider.AndroidViewModelFactory.Companion.APPLICATION_KEY
import androidx.lifecycle.compose.LocalLifecycleOwner
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import androidx.lifecycle.viewmodel.initializer
import androidx.lifecycle.viewmodel.viewModelFactory
import com.example.core.AugurAlertScheduler
import com.example.core.AugurNotificationManager
import com.example.core.NotificationPreferences
import com.example.core.NotificationPreferencesRepository
import com.example.core.ThemeMode
import com.example.core.ThemePreferencesRepository
import com.example.core.authStateFlow
import com.example.core.configureAppCheck
import com.example.core.signOutUser
import com.example.data.AugurAiService
import com.example.data.AugurRepository
import com.example.ui.AugurViewModel
import com.example.ui.DataUiState
import com.example.ui.screens.AiConsentScreen
import com.example.ui.screens.AssistantScreen
import com.example.ui.screens.AugurSplashScreen
import com.example.ui.screens.AuthAndOnboardingScreen
import com.example.ui.screens.DashboardScreen
import com.example.ui.screens.DocumentDetailScreen
import com.example.ui.screens.ProfileSettingsScreen
import com.example.ui.screens.ScanUploadDocumentDialog
import com.example.ui.screens.TrackersScreen
import com.example.ui.screens.VaultScreen
import com.example.ui.theme.AugurTheme
import com.google.firebase.Firebase
import com.google.firebase.auth.auth
import com.google.firebase.firestore.FirebaseFirestore
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch

class MainActivity : ComponentActivity() {

    private val _notificationTargetTab = MutableStateFlow<Int?>(null)
    val notificationTargetTab: StateFlow<Int?> = _notificationTargetTab.asStateFlow()

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)

        // STEP 1: Configure Firebase App Check with launch intent before any UI, ViewModels, or Firebase ops
        configureAppCheck(this, intent)

        // STEP 2: Create Android notification channels early
        AugurNotificationManager.ensureChannels(this)
        extractNotificationTab(intent)

        // STEP 3: Enable modern edge-to-edge display (system bar contrast updated reactively inside Compose)
        enableEdgeToEdge()

        // STEP 4: Render Theme-Aware, Auth-Gated Augur Compose UI
        setContent {
            AugurRootApp(
                activity = this,
                notificationTargetTabFlow = notificationTargetTab,
                onConsumeNotificationTab = { _notificationTargetTab.value = null }
            )
        }
    }

    override fun onNewIntent(intent: Intent) {
        super.onNewIntent(intent)
        setIntent(intent)
        extractNotificationTab(intent)
    }

    private fun extractNotificationTab(intent: Intent?) {
        val tab = intent?.getIntExtra(AugurNotificationManager.EXTRA_TARGET_TRACKER_TAB, -1) ?: -1
        if (tab in 0..3) {
            _notificationTargetTab.value = tab
        }
    }
}

private enum class TopDestination(
    val label: String,
    val selectedIcon: ImageVector,
    val unselectedIcon: ImageVector
) {
    HOME("Home", Icons.Filled.Home, Icons.Outlined.Home),
    VAULT("Vault", Icons.Filled.Folder, Icons.Outlined.Folder),
    TRACKERS("Trackers", Icons.Filled.Shield, Icons.Outlined.Shield),
    ASSISTANT("Ask Augur", Icons.Filled.AutoAwesome, Icons.Outlined.AutoAwesome)
}

private enum class RootStage {
    SPLASH,
    UNAUTHENTICATED,
    AUTHENTICATED
}

@Composable
private fun AugurRootApp(
    activity: ComponentActivity,
    notificationTargetTabFlow: StateFlow<Int?>,
    onConsumeNotificationTab: () -> Unit
) {
    val context = LocalContext.current
    val themeRepo = remember(context.applicationContext) {
        ThemePreferencesRepository(context.applicationContext)
    }
    val scope = rememberCoroutineScope()

    // Persisted ThemeMode from DataStore — defaults to System default for new users
    val savedThemeMode by themeRepo.themeModeFlow.collectAsStateWithLifecycle(initialValue = ThemeMode.SYSTEM)
    val systemDark = isSystemInDarkTheme()
    val darkTheme = when (savedThemeMode) {
        ThemeMode.DARK -> true
        ThemeMode.LIGHT -> false
        ThemeMode.SYSTEM -> systemDark
    }

    // Keep Android status bar & navigation bar icons readable in both Light and Dark modes
    DisposableEffect(activity, darkTheme) {
        activity.enableEdgeToEdge(
            statusBarStyle = if (darkTheme) {
                SystemBarStyle.dark(AndroidColor.TRANSPARENT)
            } else {
                SystemBarStyle.light(AndroidColor.TRANSPARENT, AndroidColor.TRANSPARENT)
            },
            navigationBarStyle = if (darkTheme) {
                SystemBarStyle.dark(AndroidColor.TRANSPARENT)
            } else {
                SystemBarStyle.light(AndroidColor.TRANSPARENT, AndroidColor.TRANSPARENT)
            }
        )
        onDispose {}
    }

    val auth = Firebase.auth
    val currentUser by auth.authStateFlow().collectAsStateWithLifecycle(initialValue = auth.currentUser)

    var splashDone by remember { mutableStateOf(false) }
    LaunchedEffect(Unit) {
        delay(650L)
        splashDone = true
    }

    val stage = when {
        !splashDone -> RootStage.SPLASH
        currentUser == null -> RootStage.UNAUTHENTICATED
        else -> RootStage.AUTHENTICATED
    }

    AugurTheme(darkTheme = darkTheme) {
        Surface(
            modifier = Modifier.fillMaxSize(),
            color = MaterialTheme.colorScheme.background
        ) {
            AnimatedContent(
                targetState = stage,
                transitionSpec = {
                    fadeIn(animationSpec = tween(260)) togetherWith fadeOut(animationSpec = tween(200))
                },
                label = "augurRootStage"
            ) { targetStage ->
                when (targetStage) {
                    RootStage.SPLASH -> AugurSplashScreen()
                    RootStage.UNAUTHENTICATED -> AuthAndOnboardingScreen(onAuthSuccess = {})
                    RootStage.AUTHENTICATED -> {
                        val user = currentUser
                        if (user != null) {
                            key(user.uid) {
                                AugurAuthenticatedShell(
                                    currentUserId = user.uid,
                                    userDisplayName = user.displayName.orEmpty()
                                        .ifBlank { user.email?.substringBefore("@") ?: "Augur User" },
                                    userEmail = user.email.orEmpty(),
                                    currentThemeMode = savedThemeMode,
                                    onUpdateLocalThemeMode = { mode ->
                                        scope.launch { themeRepo.setThemeMode(mode) }
                                    },
                                    notificationTargetTabFlow = notificationTargetTabFlow,
                                    onConsumeNotificationTab = onConsumeNotificationTab
                                )
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun AugurAuthenticatedShell(
    currentUserId: String,
    userDisplayName: String,
    userEmail: String,
    currentThemeMode: ThemeMode,
    onUpdateLocalThemeMode: (ThemeMode) -> Unit,
    notificationTargetTabFlow: StateFlow<Int?>,
    onConsumeNotificationTab: () -> Unit
) {
    val viewModel: AugurViewModel = viewModel(
        key = currentUserId,
        factory = viewModelFactory {
            initializer {
                val app = checkNotNull(this[APPLICATION_KEY]) {
                    "APPLICATION_KEY missing from CreationExtras"
                }
                val databaseId = app.getString(R.string.firestore_database_id)
                val db = FirebaseFirestore.getInstance(databaseId)
                AugurViewModel(
                    repository = AugurRepository(db),
                    aiService = AugurAiService(),
                    currentUserId = currentUserId,
                    initialDisplayName = userDisplayName
                )
            }
        }
    )

    val profileState by viewModel.profileState.collectAsStateWithLifecycle()
    val documentsState by viewModel.documentsState.collectAsStateWithLifecycle()
    val warrantiesState by viewModel.warrantiesState.collectAsStateWithLifecycle()
    val subscriptionsState by viewModel.subscriptionsState.collectAsStateWithLifecycle()
    val purchasesState by viewModel.purchasesState.collectAsStateWithLifecycle()
    val remindersState by viewModel.remindersState.collectAsStateWithLifecycle()
    val assistantState by viewModel.assistantMessagesState.collectAsStateWithLifecycle()
    val aiOpState by viewModel.aiOpState.collectAsStateWithLifecycle()
    val assistantStreamState by viewModel.assistantStreamState.collectAsStateWithLifecycle()
    val snackbarMsg by viewModel.snackbarMessage.collectAsStateWithLifecycle()
    val pendingNotifTab by notificationTargetTabFlow.collectAsStateWithLifecycle()

    val profile = (profileState as? DataUiState.Success)?.data
    val documents = (documentsState as? DataUiState.Success)?.data.orEmpty()
    val warranties = (warrantiesState as? DataUiState.Success)?.data.orEmpty()
    val subscriptions = (subscriptionsState as? DataUiState.Success)?.data.orEmpty()
    val purchases = (purchasesState as? DataUiState.Success)?.data.orEmpty()
    val reminders = (remindersState as? DataUiState.Success)?.data.orEmpty()
    val assistantMessages = (assistantState as? DataUiState.Success)?.data.orEmpty()

    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val snackbarHostState = remember { SnackbarHostState() }
    val credentialManager = remember(context) { CredentialManager.create(context) }

    // Notification preferences & Android 13+ POST_NOTIFICATIONS runtime permission state
    val notifPrefsRepo = remember(context.applicationContext) {
        NotificationPreferencesRepository(context.applicationContext)
    }
    val notifPrefs by notifPrefsRepo.preferencesFlow.collectAsStateWithLifecycle(
        initialValue = NotificationPreferences()
    )
    var hasNotifPermission by remember {
        mutableStateOf(AugurNotificationManager.hasNotificationPermission(context))
    }

    val lifecycleOwner = LocalLifecycleOwner.current
    DisposableEffect(lifecycleOwner, context) {
        val observer = LifecycleEventObserver { _, event ->
            if (event == Lifecycle.Event.ON_RESUME) {
                hasNotifPermission = AugurNotificationManager.hasNotificationPermission(context)
            }
        }
        lifecycleOwner.lifecycle.addObserver(observer)
        onDispose { lifecycleOwner.lifecycle.removeObserver(observer) }
    }

    val requestNotifPermissionLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.RequestPermission()
    ) { granted ->
        hasNotifPermission = granted && AugurNotificationManager.hasNotificationPermission(context)
        scope.launch {
            snackbarHostState.showSnackbar(
                if (hasNotifPermission) {
                    "Early AutoPay, renewal, and warranty alerts are now active."
                } else {
                    "Notifications are off. You can enable them anytime in Android App Settings."
                }
            )
        }
    }

    val requestNotificationsPermission: () -> Unit = {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            requestNotifPermissionLauncher.launch(Manifest.permission.POST_NOTIFICATIONS)
        } else {
            hasNotifPermission = AugurNotificationManager.hasNotificationPermission(context)
            if (!hasNotifPermission) {
                scope.launch {
                    snackbarHostState.showSnackbar("Enable notifications for Augur in Android Settings to receive early alerts.")
                }
            }
        }
    }

    // Automatically arm & sync local early notifications whenever trackers or preferences update
    LaunchedEffect(
        subscriptions,
        warranties,
        reminders,
        profile?.reminderOffsets,
        notifPrefs,
        hasNotifPermission
    ) {
        AugurAlertScheduler.syncAllAlerts(
            context = context,
            subscriptions = subscriptions,
            warranties = warranties,
            reminders = reminders,
            reminderOffsets = profile?.reminderOffsets ?: listOf(30L, 7L, 3L, 1L),
            prefs = notifPrefs
        )
    }

    // Sync cloud Firestore theme preference down to local DataStore when signing in on a device
    var cloudThemeSynced by remember(currentUserId) { mutableStateOf(false) }
    var userChangedThemeLocally by remember(currentUserId) { mutableStateOf(false) }
    LaunchedEffect(profile?.darkModePreference) {
        val cloudPref = profile?.darkModePreference
        if (!cloudThemeSynced && !userChangedThemeLocally && !cloudPref.isNullOrBlank()) {
            cloudThemeSynced = true
            val cloudMode = ThemeMode.fromStorageKey(cloudPref)
            if (cloudMode != currentThemeMode) {
                onUpdateLocalThemeMode(cloudMode)
            }
        }
    }

    var consentDismissedForSession by remember { mutableStateOf(false) }
    var currentDest by remember { mutableStateOf(TopDestination.HOME) }
    var trackerTabIndex by remember { mutableIntStateOf(0) }
    var activeDocumentId by remember { mutableStateOf<String?>(null) }
    var showProfileScreen by remember { mutableStateOf(false) }
    var showScanDialog by remember { mutableStateOf(false) }
    var scanAutoAgreement by remember { mutableStateOf(false) }

    // Deep-link from tapped early notification directly into Warranties / Subscriptions / Reminders
    LaunchedEffect(pendingNotifTab) {
        val targetTab = pendingNotifTab
        if (targetTab != null && targetTab in 0..3) {
            showProfileScreen = false
            activeDocumentId = null
            trackerTabIndex = targetTab
            currentDest = TopDestination.TRACKERS
            onConsumeNotificationTab()
        }
    }

    LaunchedEffect(snackbarMsg) {
        if (!snackbarMsg.isNullOrBlank()) {
            snackbarHostState.showSnackbar(snackbarMsg!!)
            viewModel.consumeSnackbar()
        }
    }

    // Automatically open newly extracted document for mandatory user review!
    LaunchedEffect(aiOpState.lastCreatedDocId) {
        val newId = aiOpState.lastCreatedDocId
        if (!newId.isNullOrBlank()) {
            activeDocumentId = newId
            viewModel.consumeLastCreatedDocId()
        }
    }

    Surface(modifier = Modifier.fillMaxSize(), color = MaterialTheme.colorScheme.background) {
        // Show AI Disclosure & Consent screen on first sign-in until user decides
        if (profile != null && !profile.aiConsentAccepted && !consentDismissedForSession) {
            AiConsentScreen(
                onAcceptConsent = {
                    viewModel.acceptAiConsent()
                    consentDismissedForSession = true
                },
                onContinueWithoutAi = {
                    consentDismissedForSession = true
                }
            )
            return@Surface
        }

        // Secondary full-screen destinations with BackHandler
        if (showProfileScreen) {
            ProfileSettingsScreen(
                email = userEmail,
                profile = profile,
                currentThemeMode = currentThemeMode,
                notificationPreferences = notifPrefs,
                hasNotificationPermission = hasNotifPermission,
                documents = documents,
                warranties = warranties,
                subscriptions = subscriptions,
                purchases = purchases,
                onBack = { showProfileScreen = false },
                onToggleAiConsent = { viewModel.setAiConsent(it) },
                onChangeTheme = { mode ->
                    userChangedThemeLocally = true
                    onUpdateLocalThemeMode(mode)
                    viewModel.updateDarkModePreference(mode.storageKey)
                },
                onChangeCurrency = { viewModel.updateCurrency(it) },
                onChangeReminderOffsets = { viewModel.updateReminderOffsets(it) },
                onRequestNotificationPermission = requestNotificationsPermission,
                onUpdateNotificationPrefs = { updated ->
                    scope.launch {
                        notifPrefsRepo.setAlertsEnabled(updated.alertsEnabled)
                        notifPrefsRepo.setAutopayAlertsEnabled(updated.autopayAlertsEnabled)
                        notifPrefsRepo.setSubscriptionAlertsEnabled(updated.subscriptionAlertsEnabled)
                        notifPrefsRepo.setWarrantyAlertsEnabled(updated.warrantyAlertsEnabled)
                        notifPrefsRepo.setAgreementAlertsEnabled(updated.agreementAlertsEnabled)
                        notifPrefsRepo.setAutopayLeadDays(updated.autopayLeadDays)
                    }
                },
                onSendTestNotification = {
                    if (!hasNotifPermission) {
                        requestNotificationsPermission()
                    } else {
                        val sent = AugurNotificationManager.sendPreviewAutoPayNotification(context)
                        scope.launch {
                            snackbarHostState.showSnackbar(
                                if (sent) "Test AutoPay prevention alert sent! Check your notification shade."
                                else "Please allow notifications for Augur first."
                            )
                        }
                    }
                },
                onSignOut = {
                    AugurAlertScheduler.cancelAllScheduledAlerts(context)
                    signOutUser(credentialManager, scope)
                },
                onDeleteAllData = {
                    AugurAlertScheduler.cancelAllScheduledAlerts(context)
                    viewModel.deleteAccountData {
                        signOutUser(credentialManager, scope)
                    }
                },
                onShowMessage = { msg -> scope.launch { snackbarHostState.showSnackbar(msg) } }
            )
            return@Surface
        }

        val selectedDoc = activeDocumentId?.let { id -> documents.firstOrNull { it.id == id } }
        if (selectedDoc != null) {
            DocumentDetailScreen(
                document = selectedDoc,
                aiOpState = aiOpState,
                onBack = { activeDocumentId = null },
                onConfirmExtraction = { title, cat, fields, corrected, createLinked ->
                    viewModel.confirmDocumentExtraction(selectedDoc, title, cat, fields, corrected, createLinked)
                },
                onRunAgreementAnalysis = { viewModel.runAgreementAnalysis(selectedDoc) },
                onRunSuspiciousCheck = { viewModel.runSuspiciousIndicatorCheck(selectedDoc) },
                onCreateWarrantyFromDoc = { viewModel.extractAndCreateWarrantyFromDocument(selectedDoc) },
                onToggleClauseReviewed = { idx -> viewModel.toggleClauseReviewed(selectedDoc, idx) },
                onDeleteDocument = { viewModel.deleteDocument(selectedDoc.id) },
                onShowMessage = { msg -> scope.launch { snackbarHostState.showSnackbar(msg) } }
            )
            return@Surface
        }

        // Adaptive Navigation Shell (NavigationRail on Expanded screens, NavigationBar on Handheld)
        BoxWithConstraints(modifier = Modifier.fillMaxSize()) {
            val useRail = maxWidth >= 600.dp

            Row(modifier = Modifier.fillMaxSize()) {
                if (useRail) {
                    NavigationRail(
                        containerColor = MaterialTheme.colorScheme.surface,
                        contentColor = MaterialTheme.colorScheme.onSurface
                    ) {
                        TopDestination.entries.forEach { dest ->
                            val selected = currentDest == dest
                            NavigationRailItem(
                                selected = selected,
                                onClick = { currentDest = dest },
                                icon = {
                                    Icon(
                                        imageVector = if (selected) dest.selectedIcon else dest.unselectedIcon,
                                        contentDescription = dest.label
                                    )
                                },
                                label = { Text(dest.label) }
                            )
                        }
                    }
                }

                Scaffold(
                    modifier = Modifier.weight(1f),
                    containerColor = MaterialTheme.colorScheme.background,
                    snackbarHost = { SnackbarHost(snackbarHostState) },
                    floatingActionButton = {
                        if (currentDest == TopDestination.HOME || currentDest == TopDestination.VAULT) {
                            FloatingActionButton(
                                onClick = {
                                    scanAutoAgreement = false
                                    showScanDialog = true
                                },
                                containerColor = MaterialTheme.colorScheme.primary,
                                contentColor = MaterialTheme.colorScheme.onPrimary,
                                modifier = Modifier.testTag("main_scan_fab")
                            ) {
                                Icon(Icons.Outlined.DocumentScanner, contentDescription = "Scan or upload document")
                            }
                        }
                    },
                    bottomBar = {
                        if (!useRail) {
                            NavigationBar(
                                containerColor = MaterialTheme.colorScheme.surface,
                                contentColor = MaterialTheme.colorScheme.onSurface
                            ) {
                                TopDestination.entries.forEach { dest ->
                                    val selected = currentDest == dest
                                    NavigationBarItem(
                                        selected = selected,
                                        onClick = { currentDest = dest },
                                        icon = {
                                            Icon(
                                                imageVector = if (selected) dest.selectedIcon else dest.unselectedIcon,
                                                contentDescription = dest.label
                                            )
                                        },
                                        label = { Text(dest.label) },
                                        modifier = Modifier.testTag("nav_${dest.name.lowercase()}")
                                    )
                                }
                            }
                        }
                    }
                ) { innerPadding ->
                    Box(modifier = Modifier.padding(innerPadding)) {
                        when (currentDest) {
                            TopDestination.HOME -> DashboardScreen(
                                profile = profile,
                                documents = documents,
                                warranties = warranties,
                                subscriptions = subscriptions,
                                reminders = reminders,
                                aiOpState = aiOpState,
                                hasNotificationPermission = hasNotifPermission,
                                autopayLeadDays = notifPrefs.autopayLeadDays,
                                onRequestNotificationPermission = requestNotificationsPermission,
                                onOpenScanDialog = { autoAgreement ->
                                    scanAutoAgreement = autoAgreement
                                    showScanDialog = true
                                },
                                onOpenDocument = { docId -> activeDocumentId = docId },
                                onNavigateToTrackers = { tab ->
                                    trackerTabIndex = tab
                                    currentDest = TopDestination.TRACKERS
                                },
                                onNavigateToAssistant = { currentDest = TopDestination.ASSISTANT },
                                onNavigateToProfile = { showProfileScreen = true }
                            )

                            TopDestination.VAULT -> VaultScreen(
                                documents = documents,
                                aiOpState = aiOpState,
                                onOpenDocument = { docId -> activeDocumentId = docId },
                                onOpenScanDialog = {
                                    scanAutoAgreement = false
                                    showScanDialog = true
                                }
                            )

                            TopDestination.TRACKERS -> TrackersScreen(
                                initialTab = trackerTabIndex,
                                currency = profile?.currency ?: "INR",
                                warranties = warranties,
                                subscriptions = subscriptions,
                                purchases = purchases,
                                reminders = reminders,
                                alertsEnabled = hasNotifPermission && notifPrefs.alertsEnabled,
                                autopayLeadDays = notifPrefs.autopayLeadDays,
                                onAddWarranty = viewModel::addWarrantyManual,
                                onDeleteWarranty = viewModel::deleteWarranty,
                                onAddSubscription = viewModel::addSubscriptionManual,
                                onUpdateSubscriptionAutopay = viewModel::updateSubscriptionAutopay,
                                onDeleteSubscription = viewModel::deleteSubscription,
                                onAddPurchase = viewModel::addPurchaseManual,
                                onDeletePurchase = viewModel::deletePurchase,
                                onAddCustomReminder = viewModel::addCustomReminder,
                                onSnoozeReminder = viewModel::snoozeReminder,
                                onCompleteReminder = viewModel::completeReminder,
                                onDeleteReminder = viewModel::deleteReminder
                            )

                            TopDestination.ASSISTANT -> AssistantScreen(
                                messages = assistantMessages,
                                streamState = assistantStreamState,
                                onSendQuestion = viewModel::askAssistant,
                                onClearHistory = viewModel::clearAssistantChat,
                                onOpenDocument = { docId -> activeDocumentId = docId }
                            )
                        }
                    }
                }
            }
        }

        if (showScanDialog) {
            ScanUploadDocumentDialog(
                initialAutoAgreement = scanAutoAgreement,
                onDismiss = { showScanDialog = false },
                onSubmitText = { title, text, autoAgreement ->
                    viewModel.scanAndExtractDocument(
                        rawTextInput = text,
                        imageBitmap = null,
                        hintTitle = title,
                        sourceType = "TEXT",
                        autoRunAgreementAnalysis = autoAgreement
                    )
                },
                onSubmitImage = { title, bitmap, sourceType, autoAgreement ->
                    viewModel.scanAndExtractDocument(
                        rawTextInput = null,
                        imageBitmap = bitmap,
                        hintTitle = title,
                        sourceType = sourceType,
                        autoRunAgreementAnalysis = autoAgreement
                    )
                }
            )
        }

        if (!aiOpState.errorMessage.isNullOrBlank()) {
            AlertDialog(
                onDismissRequest = { viewModel.clearAiError() },
                title = { Text("Document Processing Notice") },
                text = { Text(aiOpState.errorMessage.orEmpty()) },
                confirmButton = {
                    TextButton(onClick = { viewModel.clearAiError() }) { Text("OK") }
                }
            )
        }
    }
}
