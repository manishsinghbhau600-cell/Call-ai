package com.example.ui.navigation

import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.History
import androidx.compose.material.icons.outlined.Home
import androidx.compose.material.icons.outlined.Person
import androidx.compose.material.icons.outlined.Tune
import androidx.compose.material.icons.rounded.AutoAwesome
import androidx.compose.material.icons.rounded.History
import androidx.compose.material.icons.rounded.Home
import androidx.compose.material.icons.rounded.Person
import androidx.compose.material.icons.rounded.Tune
import androidx.compose.material3.ExtendedFloatingActionButton
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.NavigationBar
import androidx.compose.material3.NavigationBarItem
import androidx.compose.material3.NavigationBarItemDefaults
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
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.unit.dp
import androidx.credentials.CredentialManager
import androidx.lifecycle.ViewModelProvider.AndroidViewModelFactory.Companion.APPLICATION_KEY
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
import com.example.R
import com.example.auth.signOutFromGoogle
import com.example.data.model.PlanTier
import com.example.data.repository.CallAiRepository
import com.example.data.repository.GeminiAiRepository
import com.example.ui.screens.AppSettingsScreen
import com.example.ui.screens.AssistantSettingsScreen
import com.example.ui.screens.AuthScreen
import com.example.ui.screens.CallDetailsScreen
import com.example.ui.screens.CallHistoryScreen
import com.example.ui.screens.CallSummaryScreen
import com.example.ui.screens.CustomInstructionsScreen
import com.example.ui.screens.FullTranscriptScreen
import com.example.ui.screens.HelpSupportScreen
import com.example.ui.screens.HomeDashboardScreen
import com.example.ui.screens.LanguageSelectionScreen
import com.example.ui.screens.LiveCallScreen
import com.example.ui.screens.OnboardingScreen
import com.example.ui.screens.PaymentScreen
import com.example.ui.screens.PrivacyPermissionsScreen
import com.example.ui.screens.ProfileScreen
import com.example.ui.screens.SplashScreen
import com.example.ui.screens.SubscriptionPlansScreen
import com.example.ui.screens.VoiceSelectionScreen
import com.example.viewmodel.CallAiViewModel
import com.google.firebase.Firebase
import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.auth.auth
import com.google.firebase.firestore.FirebaseFirestore

private data class BottomTab(
    val route: String,
    val label: String,
    val selectedIcon: ImageVector,
    val unselectedIcon: ImageVector,
    val testTag: String,
)

private val bottomTabs = listOf(
    BottomTab(CallAiRoutes.HOME, "Home", Icons.Rounded.Home, Icons.Outlined.Home, "tab_home"),
    BottomTab(CallAiRoutes.CALL_HISTORY, "History", Icons.Rounded.History, Icons.Outlined.History, "tab_history"),
    BottomTab(CallAiRoutes.ASSISTANT_SETTINGS, "Assistant", Icons.Rounded.Tune, Icons.Outlined.Tune, "tab_assistant"),
    BottomTab(CallAiRoutes.PROFILE, "Profile", Icons.Rounded.Person, Icons.Outlined.Person, "tab_profile"),
)

@Composable
fun CallAiApp() {
    var showSplash by remember { mutableStateOf(true) }
    var seenOnboarding by remember { mutableStateOf(false) }
    var currentUser by remember { mutableStateOf(Firebase.auth.currentUser) }

    DisposableEffect(Unit) {
        val listener = FirebaseAuth.AuthStateListener { auth ->
            currentUser = auth.currentUser
        }
        Firebase.auth.addAuthStateListener(listener)
        onDispose { Firebase.auth.removeAuthStateListener(listener) }
    }

    when {
        showSplash -> SplashScreen(onFinished = { showSplash = false })
        currentUser == null && !seenOnboarding -> OnboardingScreen(
            onComplete = { seenOnboarding = true }
        )
        currentUser == null -> AuthScreen(
            onAuthSuccess = { currentUser = Firebase.auth.currentUser }
        )
        else -> {
            val user = currentUser!!
            key(user.uid) {
                AuthenticatedCallAiShell(
                    userId = user.uid,
                    displayName = user.displayName ?: "Call AI User",
                    email = user.email,
                    photoUrl = user.photoUrl?.toString(),
                    showOnboardingInitially = !seenOnboarding,
                )
            }
        }
    }
}

@Composable
private fun AuthenticatedCallAiShell(
    userId: String,
    displayName: String,
    email: String?,
    photoUrl: String?,
    showOnboardingInitially: Boolean,
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val credentialManager = remember(context) { CredentialManager.create(context) }

    val viewModel: CallAiViewModel = viewModel(
        key = userId,
        factory = viewModelFactory {
            initializer {
                val app = checkNotNull(this[APPLICATION_KEY]) { "APPLICATION_KEY missing" }
                val dbId = app.getString(R.string.firestore_database_id)
                val db = FirebaseFirestore.getInstance(dbId)
                CallAiViewModel(
                    repository = CallAiRepository(db),
                    aiRepository = GeminiAiRepository(),
                    currentUserId = userId,
                )
            }
        },
    )

    LaunchedEffect(userId) {
        viewModel.initializeUser(displayName, email, photoUrl)
        viewModel.syncScreenedEvents(context)
    }

    val profile by viewModel.profile.collectAsStateWithLifecycle()
    val config by viewModel.assistantConfig.collectAsStateWithLifecycle()
    val calls by viewModel.calls.collectAsStateWithLifecycle()
    val reminders by viewModel.reminders.collectAsStateWithLifecycle()
    val planConfigs by viewModel.planConfigs.collectAsStateWithLifecycle()
    val liveSession by viewModel.liveSession.collectAsStateWithLifecycle()
    val selectedTranscript by viewModel.selectedTranscript.collectAsStateWithLifecycle()
    val bannerMessage by viewModel.bannerMessage.collectAsStateWithLifecycle()
    val errorBanner by viewModel.errorBanner.collectAsStateWithLifecycle()
    val busy by viewModel.busy.collectAsStateWithLifecycle()

    val activePlan = viewModel.activePlanConfig(profile, planConfigs)
    val isPremium = profile?.effectivePremium == true

    val navController = rememberNavController()
    val backStackEntry by navController.currentBackStackEntryAsState()
    val currentRoute = backStackEntry?.destination?.route
    val showBottomBar = currentRoute in setOf(
        CallAiRoutes.HOME,
        CallAiRoutes.CALL_HISTORY,
        CallAiRoutes.PROFILE,
    )

    val snackbarHostState = remember { SnackbarHostState() }
    LaunchedEffect(bannerMessage, errorBanner) {
        val msg = errorBanner ?: bannerMessage
        if (!msg.isNullOrBlank()) {
            snackbarHostState.showSnackbar(msg)
            viewModel.clearMessages()
        }
    }

    val startDest = remember(showOnboardingInitially) {
        CallAiRoutes.HOME
    }

    Scaffold(
        snackbarHost = { SnackbarHost(snackbarHostState) },
        containerColor = MaterialTheme.colorScheme.background,
        floatingActionButton = {
            if (currentRoute == CallAiRoutes.HOME) {
                ExtendedFloatingActionButton(
                    onClick = { navController.navigate(CallAiRoutes.LIVE_CALL) },
                    icon = { Icon(Icons.Rounded.AutoAwesome, contentDescription = "Start Live AI Call") },
                    text = { Text("Live AI Call") },
                    containerColor = MaterialTheme.colorScheme.primary,
                    contentColor = Color.White,
                    modifier = Modifier.testTag("home_live_ai_fab"),
                )
            }
        },
        bottomBar = {
            if (showBottomBar) {
                NavigationBar(
                    containerColor = MaterialTheme.colorScheme.surface,
                    tonalElevation = 0.dp,
                ) {
                    bottomTabs.forEach { tab ->
                        val selected = currentRoute == tab.route
                        NavigationBarItem(
                            selected = selected,
                            onClick = {
                                if (tab.route == CallAiRoutes.ASSISTANT_SETTINGS) {
                                    navController.navigate(tab.route)
                                } else {
                                    navController.navigate(tab.route) {
                                        popUpTo(CallAiRoutes.HOME) { saveState = true }
                                        launchSingleTop = true
                                        restoreState = true
                                    }
                                }
                            },
                            icon = {
                                Icon(
                                    imageVector = if (selected) tab.selectedIcon else tab.unselectedIcon,
                                    contentDescription = tab.label,
                                )
                            },
                            label = { Text(tab.label) },
                            colors = NavigationBarItemDefaults.colors(
                                selectedIconColor = MaterialTheme.colorScheme.primary,
                                selectedTextColor = MaterialTheme.colorScheme.primary,
                                indicatorColor = MaterialTheme.colorScheme.primaryContainer,
                            ),
                            modifier = Modifier.testTag(tab.testTag),
                        )
                    }
                }
            }
        },
    ) { innerPadding ->
        Box(
            modifier = Modifier
                .fillMaxSize()
                .padding(innerPadding),
        ) {
            NavHost(
                navController = navController,
                startDestination = startDest,
            ) {
                composable(CallAiRoutes.SPLASH) {
                    SplashScreen(onFinished = { navController.navigate(CallAiRoutes.HOME) { popUpTo(0) } })
                }
                composable(CallAiRoutes.ONBOARDING) {
                    OnboardingScreen(onComplete = {
                        viewModel.completeOnboarding()
                        navController.popBackStack()
                    })
                }
                composable(CallAiRoutes.HOME) {
                    HomeDashboardScreen(
                        profile = profile,
                        config = config,
                        planConfig = activePlan,
                        calls = calls,
                        reminders = reminders,
                        onToggleAssistant = { enabled ->
                            viewModel.saveAssistantSettings(
                                context = context,
                                assistantEnabled = enabled,
                                successToast = if (enabled) "Call AI screening enabled" else "Call AI paused",
                            )
                        },
                        onStartLiveCall = { navController.navigate(CallAiRoutes.LIVE_CALL) },
                        onOpenCallDetails = { id -> navController.navigate(CallAiRoutes.callDetails(id)) },
                        onOpenCallHistory = { navController.navigate(CallAiRoutes.CALL_HISTORY) },
                        onOpenAssistantSettings = { navController.navigate(CallAiRoutes.ASSISTANT_SETTINGS) },
                        onOpenVoices = { navController.navigate(CallAiRoutes.VOICE_SELECTION) },
                        onOpenLanguages = { navController.navigate(CallAiRoutes.LANGUAGE_SELECTION) },
                        onOpenInstructions = { navController.navigate(CallAiRoutes.CUSTOM_INSTRUCTIONS) },
                        onOpenPlans = { navController.navigate(CallAiRoutes.SUBSCRIPTION_PLANS) },
                        onOpenPrivacy = { navController.navigate(CallAiRoutes.PRIVACY_PERMISSIONS) },
                        onToggleReminder = viewModel::toggleReminder,
                    )
                }
                composable(CallAiRoutes.CALL_HISTORY) {
                    CallHistoryScreen(
                        calls = calls,
                        planConfig = activePlan,
                        onOpenCallDetails = { id -> navController.navigate(CallAiRoutes.callDetails(id)) },
                        onOpenPlans = { navController.navigate(CallAiRoutes.SUBSCRIPTION_PLANS) },
                    )
                }
                composable(CallAiRoutes.ASSISTANT_SETTINGS) {
                    AssistantSettingsScreen(
                        config = config,
                        onBack = { navController.popBackStack() },
                        onUpdateConfig = { enabled, unknownOnly, autoPrompt, spam, unknown ->
                            viewModel.saveAssistantSettings(
                                context = context,
                                assistantEnabled = enabled,
                                screenUnknownOnly = unknownOnly,
                                autoTakeoverPrompt = autoPrompt,
                                spamAction = spam,
                                unknownAction = unknown,
                            )
                        },
                        onOpenVoices = { navController.navigate(CallAiRoutes.VOICE_SELECTION) },
                        onOpenLanguages = { navController.navigate(CallAiRoutes.LANGUAGE_SELECTION) },
                        onOpenInstructions = { navController.navigate(CallAiRoutes.CUSTOM_INSTRUCTIONS) },
                    )
                }
                composable(CallAiRoutes.LIVE_CALL) {
                    LiveCallScreen(
                        state = liveSession,
                        config = config,
                        onBack = {
                            viewModel.dismissLiveSession()
                            navController.popBackStack()
                        },
                        onStartSession = viewModel::startLiveSession,
                        onTickTimer = viewModel::tickLiveDuration,
                        onSendCallerSpeech = viewModel::sendCallerMessage,
                        onSendUserMessage = viewModel::sendUserMessageDuringTakeover,
                        onTakeOver = viewModel::takeOverLiveCall,
                        onEndAndSummarize = viewModel::endAndSummarizeLiveSession,
                        onCallSaved = { savedId ->
                            navController.navigate(CallAiRoutes.callDetails(savedId)) {
                                popUpTo(CallAiRoutes.HOME)
                            }
                        },
                    )
                }
                composable(
                    route = CallAiRoutes.CALL_DETAILS,
                    arguments = listOf(navArgument("callId") { type = NavType.StringType }),
                ) { entry ->
                    val callId = entry.arguments?.getString("callId").orEmpty()
                    val record = calls.firstOrNull { it.id == callId }
                    CallDetailsScreen(
                        record = record,
                        onBack = { navController.popBackStack() },
                        onOpenSummary = { navController.navigate(CallAiRoutes.callSummary(it)) },
                        onOpenTranscript = { navController.navigate(CallAiRoutes.fullTranscript(it)) },
                        onSaveNote = viewModel::saveCallNote,
                        onAddReminder = viewModel::addReminder,
                        onDeleteCall = { id ->
                            viewModel.deleteCall(id) { navController.popBackStack() }
                        },
                    )
                }
                composable(
                    route = CallAiRoutes.CALL_SUMMARY,
                    arguments = listOf(navArgument("callId") { type = NavType.StringType }),
                ) { entry ->
                    val callId = entry.arguments?.getString("callId").orEmpty()
                    CallSummaryScreen(
                        record = calls.firstOrNull { it.id == callId },
                        isPremium = isPremium,
                        onBack = { navController.popBackStack() },
                        onOpenPlans = { navController.navigate(CallAiRoutes.SUBSCRIPTION_PLANS) },
                    )
                }
                composable(
                    route = CallAiRoutes.FULL_TRANSCRIPT,
                    arguments = listOf(navArgument("callId") { type = NavType.StringType }),
                ) { entry ->
                    val callId = entry.arguments?.getString("callId").orEmpty()
                    val record = calls.firstOrNull { it.id == callId }
                    FullTranscriptScreen(
                        callId = callId,
                        callerName = record?.callerName ?: "Caller",
                        transcript = selectedTranscript,
                        fullAccessEnabled = activePlan.fullTranscriptEnabled,
                        onLoadTranscript = viewModel::observeCallTranscript,
                        onBack = { navController.popBackStack() },
                        onOpenPlans = { navController.navigate(CallAiRoutes.SUBSCRIPTION_PLANS) },
                    )
                }
                composable(CallAiRoutes.VOICE_SELECTION) {
                    VoiceSelectionScreen(
                        selectedVoiceId = config.selectedVoiceId,
                        languageCode = config.selectedLanguageCode,
                        isPremium = isPremium,
                        onBack = { navController.popBackStack() },
                        onSelectVoice = { id ->
                            viewModel.saveAssistantSettings(
                                context = context,
                                selectedVoiceId = id,
                                successToast = "Voice updated",
                            )
                        },
                        onOpenPlans = { navController.navigate(CallAiRoutes.SUBSCRIPTION_PLANS) },
                    )
                }
                composable(CallAiRoutes.LANGUAGE_SELECTION) {
                    LanguageSelectionScreen(
                        selectedLanguageCode = config.selectedLanguageCode,
                        isPremium = isPremium,
                        onBack = { navController.popBackStack() },
                        onSelectLanguage = { code ->
                            viewModel.saveAssistantSettings(
                                context = context,
                                selectedLanguageCode = code,
                                successToast = "Language updated",
                            )
                        },
                        onOpenPlans = { navController.navigate(CallAiRoutes.SUBSCRIPTION_PLANS) },
                    )
                }
                composable(CallAiRoutes.CUSTOM_INSTRUCTIONS) {
                    CustomInstructionsScreen(
                        config = config,
                        customInstructionsEnabled = activePlan.customInstructionsEnabled,
                        onBack = { navController.popBackStack() },
                        onSave = { greeting, instructions ->
                            viewModel.saveAssistantSettings(
                                context = context,
                                greetingMessage = greeting,
                                customInstructions = instructions,
                                successToast = "Personalization saved",
                            )
                        },
                        onOpenPlans = { navController.navigate(CallAiRoutes.SUBSCRIPTION_PLANS) },
                    )
                }
                composable(CallAiRoutes.SUBSCRIPTION_PLANS) {
                    SubscriptionPlansScreen(
                        profile = profile,
                        planConfigs = planConfigs,
                        onBack = { navController.popBackStack() },
                        onSelectPlan = { tier -> navController.navigate(CallAiRoutes.payment(tier.name)) },
                        onRestoreNotice = {
                            viewModel.syncScreenedEvents(context)
                        },
                    )
                }
                composable(
                    route = CallAiRoutes.PAYMENT,
                    arguments = listOf(navArgument("tier") { type = NavType.StringType }),
                ) { entry ->
                    val tier = PlanTier.safeParse(entry.arguments?.getString("tier"))
                    PaymentScreen(
                        tier = tier,
                        profile = profile,
                        busy = busy,
                        onBack = { navController.popBackStack() },
                        onStartTrial = { selectedTier ->
                            viewModel.startFreeTrial(selectedTier) {
                                navController.popBackStack(CallAiRoutes.HOME, inclusive = false)
                            }
                        },
                        onCancelToFree = {
                            viewModel.cancelSubscriptionToFree()
                            navController.popBackStack()
                        },
                    )
                }
                composable(CallAiRoutes.PROFILE) {
                    ProfileScreen(
                        profile = profile,
                        onSaveProfile = viewModel::updateProfile,
                        onOpenPlans = { navController.navigate(CallAiRoutes.SUBSCRIPTION_PLANS) },
                        onOpenAppSettings = { navController.navigate(CallAiRoutes.APP_SETTINGS) },
                        onOpenPrivacy = { navController.navigate(CallAiRoutes.PRIVACY_PERMISSIONS) },
                        onOpenHelp = { navController.navigate(CallAiRoutes.HELP_SUPPORT) },
                        onSignOut = { signOutFromGoogle(credentialManager, scope) },
                        onDeleteAccount = {
                            viewModel.deleteAccount {
                                signOutFromGoogle(credentialManager, scope)
                            }
                        },
                    )
                }
                composable(CallAiRoutes.APP_SETTINGS) {
                    AppSettingsScreen(
                        onBack = { navController.popBackStack() },
                        onSyncScreenedCalls = { viewModel.syncScreenedEvents(context) },
                        onOpenPrivacy = { navController.navigate(CallAiRoutes.PRIVACY_PERMISSIONS) },
                        onOpenHelp = { navController.navigate(CallAiRoutes.HELP_SUPPORT) },
                    )
                }
                composable(CallAiRoutes.PRIVACY_PERMISSIONS) {
                    PrivacyPermissionsScreen(onBack = { navController.popBackStack() })
                }
                composable(CallAiRoutes.HELP_SUPPORT) {
                    HelpSupportScreen(onBack = { navController.popBackStack() })
                }
            }
        }
    }
}
