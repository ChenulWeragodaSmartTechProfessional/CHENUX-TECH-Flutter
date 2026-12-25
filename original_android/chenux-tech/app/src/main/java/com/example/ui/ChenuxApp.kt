package com.example.ui

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.navigationBars
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.AutoAwesome
import androidx.compose.material.icons.outlined.Build
import androidx.compose.material.icons.outlined.Home
import androidx.compose.material.icons.outlined.Newspaper
import androidx.compose.material.icons.outlined.Person
import androidx.compose.material.icons.rounded.AutoAwesome
import androidx.compose.material.icons.rounded.Build
import androidx.compose.material.icons.rounded.Home
import androidx.compose.material.icons.rounded.Newspaper
import androidx.compose.material.icons.rounded.Person
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.NavigationBar
import androidx.compose.material3.NavigationBarItem
import androidx.compose.material3.NavigationBarItemDefaults
import androidx.compose.material3.NavigationRail
import androidx.compose.material3.NavigationRailItem
import androidx.compose.material3.NavigationRailItemDefaults
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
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
import androidx.compose.ui.unit.dp
import androidx.credentials.CredentialManager
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import androidx.lifecycle.viewmodel.initializer
import androidx.lifecycle.viewmodel.viewModelFactory
import com.example.PulseDeepLink
import com.example.core.LocalAppStrings
import com.example.core.signOut
import com.example.core.stringsForLanguage
import com.example.data.Article
import com.example.data.ChenuxRepository
import com.example.data.OfficialArticles
import com.example.data.PulseRepository
import com.example.data.VideoItem
import com.example.ui.components.CyberBackdrop
import com.example.ui.screens.AdminDashboardScreen
import com.example.ui.screens.AiScreen
import com.example.ui.screens.AuthScreen
import com.example.ui.screens.CompetitionsScreen
import com.example.ui.screens.HomeScreen
import com.example.ui.screens.NewsScreen
import com.example.ui.screens.ProfileScreen
import com.example.ui.screens.PulsePreferencesScreen
import com.example.ui.screens.PulseScreen
import com.example.ui.screens.SettingsScreen
import com.example.ui.screens.SplashScreen
import com.example.ui.screens.ToolsScreen
import com.example.ui.screens.VideosScreen
import com.example.ui.theme.ChenuxTechTheme
import com.example.ui.theme.LocalChenuxColors
import com.google.firebase.Firebase
import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.auth.auth

private enum class MainTab(
    val selectedIcon: ImageVector,
    val unselectedIcon: ImageVector
) {
    HOME(Icons.Rounded.Home, Icons.Outlined.Home),
    NEWS(Icons.Rounded.Newspaper, Icons.Outlined.Newspaper),
    AI(Icons.Rounded.AutoAwesome, Icons.Outlined.AutoAwesome),
    TOOLS(Icons.Rounded.Build, Icons.Outlined.Build),
    PROFILE(Icons.Rounded.Person, Icons.Outlined.Person)
}

private enum class SubScreen {
    NONE, VIDEOS, COMPETITIONS, SETTINGS, ADMIN, PULSE, PULSE_PREFS
}

@Composable
fun ChenuxRootApp(
    deepLink: PulseDeepLink = PulseDeepLink(),
    onDeepLinkHandled: () -> Unit = {}
) {
    var showSplash by remember { mutableStateOf(true) }
    var currentUser by remember { mutableStateOf(Firebase.auth.currentUser) }

    DisposableEffect(Unit) {
        val listener = FirebaseAuth.AuthStateListener { auth ->
            currentUser = auth.currentUser
        }
        Firebase.auth.addAuthStateListener(listener)
        onDispose { Firebase.auth.removeAuthStateListener(listener) }
    }

    if (showSplash) {
        ChenuxTechTheme(darkTheme = true) {
            SplashScreen(onFinished = { showSplash = false })
        }
        return
    }

    val user = currentUser
    if (user == null) {
        ChenuxTechTheme(darkTheme = true) {
            AuthScreen(onAuthSuccess = { currentUser = Firebase.auth.currentUser })
        }
    } else {
        key(user.uid) {
            AuthenticatedChenuxShell(
                currentUserId = user.uid,
                deepLink = deepLink,
                onDeepLinkHandled = onDeepLinkHandled
            )
        }
    }
}

@Composable
private fun AuthenticatedChenuxShell(
    currentUserId: String,
    deepLink: PulseDeepLink,
    onDeepLinkHandled: () -> Unit
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val credentialManager = remember { CredentialManager.create(context) }

    val vm: ChenuxViewModel = viewModel(
        key = currentUserId,
        factory = viewModelFactory {
            initializer {
                ChenuxViewModel(ChenuxRepository(context.applicationContext))
            }
        }
    )

    val pulseVm: PulseViewModel = viewModel(
        key = "pulse_$currentUserId",
        factory = viewModelFactory {
            initializer {
                PulseViewModel(
                    repository = PulseRepository(context.applicationContext),
                    appContext = context.applicationContext
                )
            }
        }
    )

    val darkTheme by vm.darkTheme.collectAsStateWithLifecycle()
    val languageCode by vm.languageCode.collectAsStateWithLifecycle()
    val notificationsEnabled by vm.notificationsEnabled.collectAsStateWithLifecycle()
    val profile by vm.userProfile.collectAsStateWithLifecycle()
    val bookmarks by vm.bookmarks.collectAsStateWithLifecycle()
    val remoteArticles by vm.remoteArticles.collectAsStateWithLifecycle()
    val remoteVideos by vm.remoteVideos.collectAsStateWithLifecycle()
    val remoteCompetitions by vm.remoteCompetitions.collectAsStateWithLifecycle()
    val notifications by vm.notifications.collectAsStateWithLifecycle()
    val appConfig by vm.appConfig.collectAsStateWithLifecycle()
    val myEntries by vm.myCompetitionEntries.collectAsStateWithLifecycle()
    val leaderboardEntries by vm.leaderboardEntries.collectAsStateWithLifecycle()
    val adminEntries by vm.adminEntries.collectAsStateWithLifecycle()
    val adminUsers by vm.adminUsers.collectAsStateWithLifecycle()
    val chatThreads by vm.chatThreads.collectAsStateWithLifecycle()
    val activeChatId by vm.activeChatId.collectAsStateWithLifecycle()
    val activeMessages by vm.activeMessages.collectAsStateWithLifecycle()
    val aiStreamState by vm.aiStreamState.collectAsStateWithLifecycle()
    val statusBanner by vm.statusBanner.collectAsStateWithLifecycle()

    val pulsePrefs by pulseVm.preferences.collectAsStateWithLifecycle()
    val pulseStories by pulseVm.stories.collectAsStateWithLifecycle()
    val pulseSources by pulseVm.sources.collectAsStateWithLifecycle()
    val pulseDigests by pulseVm.digests.collectAsStateWithLifecycle()
    val pulseConfig by pulseVm.pulseConfig.collectAsStateWithLifecycle()
    val pulseStats by pulseVm.pulseStats.collectAsStateWithLifecycle()
    val pulseScheduled by pulseVm.scheduledNotifications.collectAsStateWithLifecycle()
    val pulseBanner by pulseVm.banner.collectAsStateWithLifecycle()
    val fcmTokenStatus by pulseVm.fcmTokenStatus.collectAsStateWithLifecycle()
    val liveDigestText by pulseVm.liveDigestText.collectAsStateWithLifecycle()
    val isSummarizing by pulseVm.isSummarizing.collectAsStateWithLifecycle()
    val isSyncingPulseFeeds by pulseVm.isSyncingFeeds.collectAsStateWithLifecycle()
    val pulseSyncProgressText by pulseVm.syncProgressText.collectAsStateWithLifecycle()

    val snackbarHostState = remember { SnackbarHostState() }
    LaunchedEffect(statusBanner) {
        statusBanner?.let {
            snackbarHostState.showSnackbar(it)
            vm.clearBanner()
        }
    }
    LaunchedEffect(pulseBanner) {
        pulseBanner?.let {
            snackbarHostState.showSnackbar(it)
            pulseVm.clearBanner()
        }
    }

    // Merge real Firestore articles with the 5 official CHENUX TECH Sinhala articles (deduplicated by ID).
    val articles = remember(remoteArticles) {
        val remoteIds = remoteArticles.map { it.id }.toSet()
        remoteArticles + OfficialArticles.officialPosts.filterNot { it.id in remoteIds }
    }
    val videos = remoteVideos
    val competitions = remoteCompetitions

    var activeTab by remember { mutableStateOf(MainTab.HOME) }
    var subScreen by remember { mutableStateOf(SubScreen.NONE) }
    var pendingToolId by remember { mutableStateOf<String?>(null) }
    var pendingArticle by remember { mutableStateOf<Article?>(null) }
    var pendingVideo by remember { mutableStateOf<VideoItem?>(null) }
    var pendingPulseStoryId by remember { mutableStateOf<String?>(null) }

    LaunchedEffect(deepLink.eventKey) {
        if (deepLink.openPulse) {
            pendingPulseStoryId = deepLink.storyId
            subScreen = SubScreen.PULSE
            onDeepLinkHandled()
        }
    }

    BackHandler(enabled = subScreen != SubScreen.NONE || pendingArticle != null) {
        when {
            subScreen == SubScreen.PULSE_PREFS -> subScreen = SubScreen.PULSE
            subScreen != SubScreen.NONE -> {
                subScreen = SubScreen.NONE
                pendingVideo = null
            }
            pendingArticle != null -> pendingArticle = null
        }
    }

    val strings = remember(languageCode) { stringsForLanguage(languageCode) }
    val displayName = profile?.displayName?.ifBlank { null }
        ?: Firebase.auth.currentUser?.displayName
        ?: "CHENUX Member"
    val combinedCompScore = myEntries
        .filter { it.reviewStatus != "disqualified" }
        .sumOf { it.score.toInt() }

    val handleSignOut = {
        signOut(credentialManager = credentialManager, scope = scope)
    }

    ChenuxTechTheme(darkTheme = darkTheme) {
        CompositionLocalProvider(LocalAppStrings provides strings) {
            val semantic = LocalChenuxColors.current
            BoxWithConstraints(modifier = Modifier.fillMaxSize()) {
                val useNavRail = maxWidth >= 600.dp

                val tabLabels = mapOf(
                    MainTab.HOME to strings.navHome,
                    MainTab.NEWS to strings.navNews,
                    MainTab.AI to strings.navAi,
                    MainTab.TOOLS to strings.navTools,
                    MainTab.PROFILE to strings.navProfile
                )

                val navItemColors = NavigationBarItemDefaults.colors(
                    selectedIconColor = semantic.chipSelectedText,
                    selectedTextColor = semantic.accentText,
                    indicatorColor = semantic.chipSelectedBg,
                    unselectedIconColor = MaterialTheme.colorScheme.onSurfaceVariant,
                    unselectedTextColor = MaterialTheme.colorScheme.onSurfaceVariant
                )

                val railItemColors = NavigationRailItemDefaults.colors(
                    selectedIconColor = semantic.chipSelectedText,
                    selectedTextColor = semantic.accentText,
                    indicatorColor = semantic.chipSelectedBg,
                    unselectedIconColor = MaterialTheme.colorScheme.onSurfaceVariant,
                    unselectedTextColor = MaterialTheme.colorScheme.onSurfaceVariant
                )

                CyberBackdrop {
                    Scaffold(
                        containerColor = Color.Transparent,
                        contentWindowInsets = WindowInsets.safeDrawing,
                        snackbarHost = { SnackbarHost(snackbarHostState) },
                        bottomBar = {
                            if (!useNavRail && subScreen == SubScreen.NONE) {
                                NavigationBar(
                                    containerColor = MaterialTheme.colorScheme.surface.copy(alpha = 0.96f),
                                    contentColor = MaterialTheme.colorScheme.onSurface,
                                    windowInsets = WindowInsets.navigationBars
                                ) {
                                    MainTab.entries.forEach { tab ->
                                        val selected = activeTab == tab
                                        NavigationBarItem(
                                            selected = selected,
                                            onClick = {
                                                activeTab = tab
                                                if (tab != MainTab.TOOLS) pendingToolId = null
                                                if (tab != MainTab.NEWS) pendingArticle = null
                                            },
                                            icon = {
                                                Icon(
                                                    if (selected) tab.selectedIcon else tab.unselectedIcon,
                                                    contentDescription = tabLabels[tab]
                                                )
                                            },
                                            label = { Text(tabLabels[tab] ?: "") },
                                            colors = navItemColors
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
                            if (useNavRail && subScreen == SubScreen.NONE) {
                                NavigationRail(
                                    containerColor = MaterialTheme.colorScheme.surface.copy(alpha = 0.94f),
                                    contentColor = MaterialTheme.colorScheme.onSurface,
                                    modifier = Modifier.statusBarsPadding()
                                ) {
                                    Spacer(Modifier.weight(1f))
                                    MainTab.entries.forEach { tab ->
                                        val selected = activeTab == tab
                                        NavigationRailItem(
                                            selected = selected,
                                            onClick = {
                                                activeTab = tab
                                                if (tab != MainTab.TOOLS) pendingToolId = null
                                                if (tab != MainTab.NEWS) pendingArticle = null
                                            },
                                            icon = {
                                                Icon(
                                                    if (selected) tab.selectedIcon else tab.unselectedIcon,
                                                    contentDescription = tabLabels[tab]
                                                )
                                            },
                                            label = { Text(tabLabels[tab] ?: "") },
                                            colors = railItemColors
                                        )
                                    }
                                    Spacer(Modifier.weight(1f))
                                }
                            }

                            Box(modifier = Modifier.weight(1f).fillMaxSize()) {
                                when (subScreen) {
                                    SubScreen.PULSE -> PulseScreen(
                                        stories = pulseStories,
                                        sources = pulseSources,
                                        digests = pulseDigests,
                                        bookmarks = bookmarks,
                                        languageCode = languageCode,
                                        initialStoryId = pendingPulseStoryId,
                                        liveDigestText = liveDigestText,
                                        isSummarizing = isSummarizing,
                                        onClearInitialStory = { pendingPulseStoryId = null },
                                        onBack = { subScreen = SubScreen.NONE },
                                        onOpenPreferences = { subScreen = SubScreen.PULSE_PREFS },
                                        onToggleBookmark = { st ->
                                            vm.toggleBookmark(st.id, "pulse_story", st.title, st.category)
                                        },
                                        onGenerateBrief = pulseVm::generateBriefFromRealStories
                                    )
                                    SubScreen.PULSE_PREFS -> PulsePreferencesScreen(
                                        prefs = pulsePrefs,
                                        fcmStatus = fcmTokenStatus,
                                        onSave = { updated -> pulseVm.savePreferences(updated) },
                                        onRefreshToken = pulseVm::refreshFcmToken,
                                        onBack = { subScreen = SubScreen.PULSE }
                                    )
                                    SubScreen.VIDEOS -> VideosScreen(
                                        videos = videos,
                                        bookmarks = bookmarks,
                                        initialVideo = pendingVideo,
                                        onBack = { subScreen = SubScreen.NONE; pendingVideo = null },
                                        onToggleBookmark = { v ->
                                            vm.toggleBookmark(v.id, "video", v.title, v.category)
                                        }
                                    )
                                    SubScreen.COMPETITIONS -> CompetitionsScreen(
                                        competitions = competitions,
                                        myEntries = myEntries,
                                        leaderboardEntries = leaderboardEntries,
                                        onBack = { subScreen = SubScreen.NONE },
                                        onRegister = vm::registerForCompetition,
                                        onSubmitResult = vm::submitCompetitionResult,
                                        onRecordLeaveEvent = vm::recordCompetitionLeaveEvent
                                    )
                                    SubScreen.SETTINGS -> SettingsScreen(
                                        darkTheme = darkTheme,
                                        languageCode = languageCode,
                                        notificationsEnabled = notificationsEnabled,
                                        onSetDarkTheme = vm::setDarkTheme,
                                        onSetLanguage = vm::setLanguage,
                                        onSetNotifications = vm::setNotificationsEnabled,
                                        onOpenPulsePreferences = { subScreen = SubScreen.PULSE_PREFS },
                                        onBack = { subScreen = SubScreen.NONE },
                                        onSignOut = handleSignOut
                                    )
                                    SubScreen.ADMIN -> AdminDashboardScreen(
                                        isAdmin = vm.isAdminUser,
                                        appConfig = appConfig,
                                        videos = videos,
                                        competitions = competitions,
                                        allEntries = adminEntries,
                                        allUsers = adminUsers,
                                        pulseStories = pulseStories,
                                        pulseSources = pulseSources,
                                        pulseScheduled = pulseScheduled,
                                        pulseConfig = pulseConfig,
                                        pulseStats = pulseStats,
                                        isSyncingPulseFeeds = isSyncingPulseFeeds,
                                        pulseSyncProgressText = pulseSyncProgressText,
                                        isPulseSummarizing = isSummarizing,
                                        onBack = { subScreen = SubScreen.NONE },
                                        onPublishArticle = vm::adminPublishArticle,
                                        onPublishVideo = vm::adminPublishVideo,
                                        onUpdateVideo = vm::adminUpdateVideo,
                                        onSwapVideoOrder = vm::adminSwapVideoOrder,
                                        onDeleteVideo = vm::adminDeleteVideo,
                                        onCreateCompetition = vm::adminCreateCompetition,
                                        onReviewEntry = vm::adminReviewEntry,
                                        onAnnounceWinner = vm::adminAnnounceWinner,
                                        onUpdateConfig = vm::adminUpdateConfig,
                                        onBroadcastNotification = vm::adminBroadcastNotification,
                                        onSyncPulseFeedsNow = pulseVm::adminSyncOfficialFeedsNow,
                                        onGeneratePulseDigestNow = pulseVm::adminGenerateDailyDigestNow,
                                        onSendPulsePreviewNotification = pulseVm::adminSendLocalPreviewNotification,
                                        onModeratePulseStory = pulseVm::adminModerateStory,
                                        onDeletePulseStory = pulseVm::adminDeleteStory,
                                        onSeedPulseSources = pulseVm::adminSeedOfficialSources,
                                        onAddPulseSource = pulseVm::adminAddSource,
                                        onTogglePulseSource = pulseVm::adminToggleSource,
                                        onSchedulePulseNotification = pulseVm::adminScheduleNotification,
                                        onCancelPulseNotification = pulseVm::adminCancelScheduledNotification,
                                        onSavePulseConfig = pulseVm::adminSavePulseConfig
                                    )
                                    SubScreen.NONE -> when (activeTab) {
                                        MainTab.HOME -> HomeScreen(
                                            displayName = displayName,
                                            articles = articles,
                                            videos = videos,
                                            competitions = competitions,
                                            notifications = notifications,
                                            pulseApprovedCount = pulseStories.count { it.status == "approved" },
                                            onOpenPulse = { subScreen = SubScreen.PULSE },
                                            onOpenAi = { activeTab = MainTab.AI },
                                            onOpenTools = { activeTab = MainTab.TOOLS },
                                            onOpenToolById = { id -> pendingToolId = id; activeTab = MainTab.TOOLS },
                                            onOpenNews = { pendingArticle = null; activeTab = MainTab.NEWS },
                                            onOpenArticle = { art -> pendingArticle = art; activeTab = MainTab.NEWS },
                                            onOpenVideos = { pendingVideo = null; subScreen = SubScreen.VIDEOS },
                                            onOpenVideo = { vid -> pendingVideo = vid; subScreen = SubScreen.VIDEOS },
                                            onOpenCompetitions = { subScreen = SubScreen.COMPETITIONS },
                                            onOpenProfile = { activeTab = MainTab.PROFILE }
                                        )
                                        MainTab.NEWS -> NewsScreen(
                                            articles = articles,
                                            bookmarks = bookmarks,
                                            initialArticle = pendingArticle,
                                            onClearInitialArticle = { pendingArticle = null },
                                            onOpenPulse = { subScreen = SubScreen.PULSE },
                                            onToggleBookmark = { a ->
                                                vm.toggleBookmark(a.id, "article", a.title, a.category)
                                            }
                                        )
                                        MainTab.AI -> AiScreen(
                                            threads = chatThreads,
                                            activeChatId = activeChatId,
                                            messages = activeMessages,
                                            streamState = aiStreamState,
                                            aiEnabled = appConfig.aiEnabled,
                                            aiModelLabel = appConfig.aiModel,
                                            onSelectChat = vm::selectChat,
                                            onDeleteChat = vm::deleteChat,
                                            onSendMessage = vm::sendAiMessage
                                        )
                                        MainTab.TOOLS -> ToolsScreen(initialToolId = pendingToolId)
                                        MainTab.PROFILE -> ProfileScreen(
                                            profile = profile,
                                            userEmail = vm.userEmail,
                                            isAdmin = vm.isAdminUser,
                                            bookmarks = bookmarks,
                                            combinedCompScore = combinedCompScore,
                                            onUpdateDisplayName = vm::updateDisplayName,
                                            onOpenSettings = { subScreen = SubScreen.SETTINGS },
                                            onOpenPulsePreferences = { subScreen = SubScreen.PULSE_PREFS },
                                            onOpenAdmin = { subScreen = SubScreen.ADMIN },
                                            onSignOut = handleSignOut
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
}
