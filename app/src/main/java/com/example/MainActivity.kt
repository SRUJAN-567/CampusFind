package com.example

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.BackHandler
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.navigationBars
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.Chat
import androidx.compose.material.icons.automirrored.outlined.Chat
import androidx.compose.material.icons.filled.AddBox
import androidx.compose.material.icons.filled.Explore
import androidx.compose.material.icons.filled.Home
import androidx.compose.material.icons.filled.Person
import androidx.compose.material.icons.outlined.AddBox
import androidx.compose.material.icons.outlined.Explore
import androidx.compose.material.icons.outlined.Home
import androidx.compose.material.icons.outlined.Person
import androidx.compose.material3.Badge
import androidx.compose.material3.BadgedBox
import androidx.compose.material3.Icon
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
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.unit.dp
import androidx.credentials.CredentialManager
import androidx.lifecycle.ViewModelProvider.AndroidViewModelFactory.Companion.APPLICATION_KEY
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import androidx.lifecycle.viewmodel.initializer
import androidx.lifecycle.viewmodel.viewModelFactory
import com.example.data.model.CampusItem
import com.example.data.model.ThemeMode
import com.example.data.model.UiState
import com.example.data.prefs.SettingsRepository
import com.example.data.remote.CampusAdsManager
import com.example.data.remote.MilestoneVisionAgent
import com.example.data.remote.attemptAutoSignIn
import com.example.data.remote.configureAppCheck
import com.example.data.remote.signOutUser
import com.example.data.repository.CampusFindRepository
import com.example.ui.components.CampusAdaptiveBannerAd
import com.example.ui.components.ItemDetailSheet
import com.example.ui.components.findActivity
import com.example.ui.screens.AuthScreen
import com.example.ui.screens.ExploreFriendsScreen
import com.example.ui.screens.ItemsFeedScreen
import com.example.ui.screens.ProfileAchievementsScreen
import com.example.ui.screens.ReportItemSheet
import com.example.ui.screens.SettingsScreen
import com.example.ui.screens.SocialChatScreen
import com.example.ui.theme.CampusFindTheme
import com.example.ui.viewmodel.CampusFindViewModel
import com.example.ui.viewmodel.SettingsViewModel
import com.google.firebase.Firebase
import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.auth.auth
import com.google.firebase.firestore.FirebaseFirestore

private enum class CampusTab(
    val label: String,
    val selectedIcon: ImageVector,
    val unselectedIcon: ImageVector
) {
    FEED("Feed", Icons.Filled.Home, Icons.Outlined.Home),
    EXPLORE("Explore", Icons.Filled.Explore, Icons.Outlined.Explore),
    POST("Post", Icons.Filled.AddBox, Icons.Outlined.AddBox),
    DMS("DMs", Icons.AutoMirrored.Filled.Chat, Icons.AutoMirrored.Outlined.Chat),
    PROFILE("Profile", Icons.Filled.Person, Icons.Outlined.Person)
}

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)

        // STEP 1: Configure App Check with launch intent before any UI, ViewModels, or Firebase operations
        configureAppCheck(this, intent)

        // STEP 2: Initialize Google Mobile Ads SDK for Banner, Native, Interstitial, and Rewarded ads
        CampusAdsManager.initialize(this)

        enableEdgeToEdge()
        setContent {
            val settingsViewModel: SettingsViewModel = viewModel(
                factory = viewModelFactory {
                    initializer {
                        val app = checkNotNull(this[APPLICATION_KEY])
                        SettingsViewModel(SettingsRepository(app))
                    }
                }
            )
            val appSettings by settingsViewModel.settings.collectAsStateWithLifecycle()
            val systemDark = isSystemInDarkTheme()
            val useDarkTheme = when (appSettings.themeMode) {
                ThemeMode.SYSTEM -> systemDark
                ThemeMode.LIGHT -> false
                ThemeMode.DARK -> true
            }

            CampusFindTheme(darkTheme = useDarkTheme) {
                AppContent(settingsViewModel = settingsViewModel)
            }
        }
    }
}

@Composable
private fun AppContent(settingsViewModel: SettingsViewModel) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val credentialManager = remember(context) { CredentialManager.create(context) }

    var currentUser by remember { mutableStateOf(Firebase.auth.currentUser) }
    var pendingUniversityEmail by remember { mutableStateOf("") }
    var pendingRecoveryMobile by remember { mutableStateOf("") }

    DisposableEffect(Unit) {
        val listener = FirebaseAuth.AuthStateListener { auth ->
            currentUser = auth.currentUser
        }
        Firebase.auth.addAuthStateListener(listener)
        onDispose { Firebase.auth.removeAuthStateListener(listener) }
    }

    LaunchedEffect(Unit) {
        if (Firebase.auth.currentUser == null) {
            attemptAutoSignIn(
                context = context,
                credentialManager = credentialManager,
                onAuthSuccess = { currentUser = Firebase.auth.currentUser },
                onUnauthenticated = {},
                scope = scope
            )
        }
    }

    val user = currentUser
    if (user == null) {
        AuthScreen(
            universityEmail = pendingUniversityEmail,
            recoveryMobile = pendingRecoveryMobile,
            onUniversityEmailChange = { pendingUniversityEmail = it },
            onRecoveryMobileChange = { pendingRecoveryMobile = it },
            onAuthSuccess = { currentUser = Firebase.auth.currentUser }
        )
    } else {
        val uid = user.uid
        key(uid) {
            val viewModel: CampusFindViewModel = viewModel(
                key = uid,
                factory = viewModelFactory {
                    initializer {
                        val app = checkNotNull(this[APPLICATION_KEY]) {
                            "APPLICATION_KEY missing from CreationExtras"
                        }
                        val databaseId = app.getString(R.string.firestore_database_id)
                        val db = FirebaseFirestore.getInstance(databaseId)
                        CampusFindViewModel(
                            repository = CampusFindRepository(db),
                            currentUserId = uid,
                            visionAgent = MilestoneVisionAgent(),
                            initialUniversityEmail = pendingUniversityEmail,
                            initialMobileNumber = pendingRecoveryMobile
                        )
                    }
                }
            )
            MainCampusShell(
                currentUserId = uid,
                viewModel = viewModel,
                settingsViewModel = settingsViewModel,
                onSignOut = {
                    signOutUser(credentialManager, scope) {
                        currentUser = null
                    }
                }
            )
        }
    }
}

@Composable
private fun MainCampusShell(
    currentUserId: String,
    viewModel: CampusFindViewModel,
    settingsViewModel: SettingsViewModel,
    onSignOut: () -> Unit
) {
    var activeTab by remember { mutableStateOf(CampusTab.FEED) }
    var showSettings by remember { mutableStateOf(false) }
    var selectedDetailItem by remember { mutableStateOf<CampusItem?>(null) }
    var showReportSheet by remember { mutableStateOf(false) }
    var reportInitialType by remember { mutableStateOf("LOST") }

    val context = LocalContext.current
    val snackbarHostState = remember { SnackbarHostState() }

    val settings by settingsViewModel.settings.collectAsStateWithLifecycle()
    val myProfileState by viewModel.myProfileState.collectAsStateWithLifecycle()
    val privateInfoState by viewModel.privateInfoState.collectAsStateWithLifecycle()
    val campusItemsState by viewModel.campusItemsState.collectAsStateWithLifecycle()
    val friendshipsState by viewModel.friendshipsState.collectAsStateWithLifecycle()
    val chatsState by viewModel.chatsState.collectAsStateWithLifecycle()
    val activeChatThread by viewModel.activeChatThread.collectAsStateWithLifecycle()
    val activeMessagesState by viewModel.activeMessagesState.collectAsStateWithLifecycle()
    val achievementsState by viewModel.achievementsState.collectAsStateWithLifecycle()
    val activeCommentsState by viewModel.activeCommentsState.collectAsStateWithLifecycle()
    val activeLikesState by viewModel.activeLikesState.collectAsStateWithLifecycle()
    val milestonesState by viewModel.milestonesState.collectAsStateWithLifecycle()
    val userSearchState by viewModel.userSearchState.collectAsStateWithLifecycle()
    val milestoneVerifyState by viewModel.milestoneVerifyState.collectAsStateWithLifecycle()
    val statusMessage by viewModel.statusMessage.collectAsStateWithLifecycle()
    val isBusy by viewModel.isBusy.collectAsStateWithLifecycle()

    LaunchedEffect(statusMessage) {
        val msg = statusMessage ?: return@LaunchedEffect
        snackbarHostState.showSnackbar(msg)
        viewModel.clearStatusMessage()
    }

    val friendships = (friendshipsState as? UiState.Success)?.data.orEmpty()
    val pendingFriendRequests = friendships.count {
        it.status == "PENDING" && it.recipientId == currentUserId
    }

    if (activeTab != CampusTab.FEED && activeChatThread == null && !showSettings) {
        BackHandler { activeTab = CampusTab.FEED }
    }

    fun selectTab(tab: CampusTab) {
        showSettings = false
        if (tab == CampusTab.POST) {
            reportInitialType = "LOST"
            showReportSheet = true
        } else {
            activeTab = tab
        }
    }

    BoxWithConstraints(modifier = Modifier.fillMaxSize()) {
        val useRail = maxWidth >= 600.dp

        Scaffold(
            contentWindowInsets = WindowInsets.safeDrawing,
            snackbarHost = { SnackbarHost(hostState = snackbarHostState) },
            bottomBar = {
                if (activeChatThread == null && !showSettings) {
                    Column(modifier = Modifier.fillMaxWidth()) {
                        CampusAdaptiveBannerAd()
                        if (!useRail) {
                            NavigationBar(windowInsets = WindowInsets.navigationBars) {
                                CampusTab.entries.forEach { tab ->
                                    val selected = activeTab == tab && tab != CampusTab.POST
                                    NavigationBarItem(
                                        selected = selected,
                                        onClick = { selectTab(tab) },
                                        modifier = Modifier.testTag("nav_${tab.name.lowercase()}"),
                                        icon = {
                                            if (tab == CampusTab.EXPLORE && pendingFriendRequests > 0) {
                                                BadgedBox(badge = { Badge { Text(pendingFriendRequests.toString()) } }) {
                                                    Icon(
                                                        imageVector = if (selected) tab.selectedIcon else tab.unselectedIcon,
                                                        contentDescription = tab.label
                                                    )
                                                }
                                            } else {
                                                Icon(
                                                    imageVector = if (selected) tab.selectedIcon else tab.unselectedIcon,
                                                    contentDescription = tab.label
                                                )
                                            }
                                        },
                                        label = { Text(tab.label) }
                                    )
                                }
                            }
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
                    NavigationRail {
                        CampusTab.entries.forEach { tab ->
                            val selected = activeTab == tab && tab != CampusTab.POST
                            NavigationRailItem(
                                selected = selected,
                                onClick = { selectTab(tab) },
                                modifier = Modifier.testTag("rail_${tab.name.lowercase()}"),
                                icon = {
                                    if (tab == CampusTab.EXPLORE && pendingFriendRequests > 0) {
                                        BadgedBox(badge = { Badge { Text(pendingFriendRequests.toString()) } }) {
                                            Icon(
                                                imageVector = if (selected) tab.selectedIcon else tab.unselectedIcon,
                                                contentDescription = tab.label
                                            )
                                        }
                                    } else {
                                        Icon(
                                            imageVector = if (selected) tab.selectedIcon else tab.unselectedIcon,
                                            contentDescription = tab.label
                                        )
                                    }
                                },
                                label = { Text(tab.label) }
                            )
                        }
                    }
                }

                Box(modifier = Modifier.weight(1f).fillMaxSize()) {
                    if (showSettings) {
                        SettingsScreen(
                            settings = settings,
                            myProfileState = myProfileState,
                            privateInfoState = privateInfoState,
                            onThemeModeChange = settingsViewModel::setThemeMode,
                            onNearbyAlertsChange = settingsViewModel::setNearbyLostAlerts,
                            onFriendAlertsChange = settingsViewModel::setFriendRequestAlerts,
                            onChatAlertsChange = settingsViewModel::setChatAlerts,
                            onShowResolvedChange = settingsViewModel::setShowResolvedInFeed,
                            onDiscoverableChange = settingsViewModel::setDiscoverableByUsername,
                            onBack = { showSettings = false },
                            onSignOut = onSignOut
                        )
                    } else {
                        when (activeTab) {
                            CampusTab.FEED -> ItemsFeedScreen(
                                currentUserId = currentUserId,
                                myProfileState = myProfileState,
                                itemsState = campusItemsState,
                                showResolvedInFeed = settings.showResolvedInFeed,
                                onSelectItem = { selectedDetailItem = it },
                                onOpenReportSheet = { initialType ->
                                    reportInitialType = initialType
                                    showReportSheet = true
                                },
                                onChatWithPoster = { item ->
                                    viewModel.startChatWithUser(
                                        otherUserId = item.userId,
                                        otherUserName = item.authorName,
                                        relatedItemTitle = item.title
                                    ) {
                                        activeTab = CampusTab.DMS
                                    }
                                },
                                onOpenExplore = { activeTab = CampusTab.EXPLORE },
                                onOpenMessages = { activeTab = CampusTab.DMS },
                                onOpenProfile = { activeTab = CampusTab.PROFILE }
                            )

                            CampusTab.EXPLORE -> ExploreFriendsScreen(
                                currentUserId = currentUserId,
                                itemsState = campusItemsState,
                                friendshipsState = friendshipsState,
                                userSearchState = userSearchState,
                                onSearchUsername = viewModel::searchStudentByUsername,
                                onClearSearch = viewModel::clearUserSearch,
                                onSendFriendRequest = viewModel::sendFriendRequest,
                                onAcceptFriendRequest = viewModel::acceptFriendRequest,
                                onDeclineFriendRequest = viewModel::declineOrRemoveFriend,
                                onStartChat = { uid, name ->
                                    viewModel.startChatWithUser(uid, name) {
                                        activeTab = CampusTab.DMS
                                    }
                                },
                                onSelectItem = { selectedDetailItem = it }
                            )

                            CampusTab.POST -> {
                                // Handled via ReportItemSheet modal; render feed underneath
                                ItemsFeedScreen(
                                    currentUserId = currentUserId,
                                    myProfileState = myProfileState,
                                    itemsState = campusItemsState,
                                    showResolvedInFeed = settings.showResolvedInFeed,
                                    onSelectItem = { selectedDetailItem = it },
                                    onOpenReportSheet = { initialType ->
                                        reportInitialType = initialType
                                        showReportSheet = true
                                    },
                                    onChatWithPoster = { item ->
                                        viewModel.startChatWithUser(
                                            otherUserId = item.userId,
                                            otherUserName = item.authorName,
                                            relatedItemTitle = item.title
                                        ) {
                                            activeTab = CampusTab.DMS
                                        }
                                    },
                                    onOpenExplore = { activeTab = CampusTab.EXPLORE },
                                    onOpenMessages = { activeTab = CampusTab.DMS },
                                    onOpenProfile = { activeTab = CampusTab.PROFILE }
                                )
                            }

                            CampusTab.DMS -> SocialChatScreen(
                                currentUserId = currentUserId,
                                myProfileState = myProfileState,
                                chatsState = chatsState,
                                friendshipsState = friendshipsState,
                                activeChatThread = activeChatThread,
                                activeMessagesState = activeMessagesState,
                                onOpenChat = viewModel::openChatThread,
                                onSendMessage = { text, onSent ->
                                    viewModel.sendMessage(text, activeChatThread?.relatedItemTitle, onSent)
                                },
                                onSendFriendRequest = viewModel::sendFriendRequest,
                                onAcceptFriendRequest = viewModel::acceptFriendRequest,
                                onDeclineOrRemoveFriend = viewModel::declineOrRemoveFriend,
                                onStartChatWithFriend = { uid, name ->
                                    viewModel.startChatWithUser(uid, name) {}
                                },
                                onShowMessage = viewModel::showStatus
                            )

                            CampusTab.PROFILE -> ProfileAchievementsScreen(
                                currentUserId = currentUserId,
                                todayDateKey = viewModel.todayDateKey(),
                                myProfileState = myProfileState,
                                privateInfoState = privateInfoState,
                                campusItemsState = campusItemsState,
                                milestonesState = milestonesState,
                                achievementsState = achievementsState,
                                activeCommentsState = activeCommentsState,
                                activeLikesState = activeLikesState,
                                milestoneVerifyState = milestoneVerifyState,
                                isBusy = isBusy,
                                onUpdateProfile = viewModel::updateProfile,
                                onVerifyMilestoneWithPhoto = viewModel::verifyMilestoneWithPhoto,
                                onResetMilestoneVerify = viewModel::resetMilestoneVerifyState,
                                onPostAchievement = viewModel::postAchievement,
                                onToggleLike = viewModel::toggleLike,
                                onOpenComments = viewModel::openCommentsForPost,
                                onAddComment = viewModel::addComment,
                                onSelectItem = { selectedDetailItem = it },
                                onOpenSettings = { showSettings = true },
                                onClaimAdRewardBonus = viewModel::claimAdRewardBonus,
                                onShowMessage = viewModel::showStatus
                            )
                        }
                    }
                }
            }
        }
    }

    selectedDetailItem?.let { item ->
        ItemDetailSheet(
            item = item,
            currentUserId = currentUserId,
            onDismiss = { selectedDetailItem = null },
            onChatWithStudent = { targetItem ->
                selectedDetailItem = null
                viewModel.startChatWithUser(
                    otherUserId = targetItem.userId,
                    otherUserName = targetItem.authorName,
                    relatedItemTitle = targetItem.title
                ) {
                    showSettings = false
                    activeTab = CampusTab.DMS
                }
            },
            onResolveItem = { targetItem ->
                selectedDetailItem = null
                viewModel.resolveItem(targetItem)
            },
            onDeleteItem = { targetItem ->
                selectedDetailItem = null
                viewModel.deleteItem(targetItem.id)
            }
        )
    }

    if (showReportSheet) {
        ReportItemSheet(
            initialType = reportInitialType,
            isBusy = isBusy,
            onDismiss = { showReportSheet = false },
            onShowMessage = viewModel::showStatus,
            onSubmit = { type, title, desc, cat, loc, photo ->
                viewModel.reportItem(
                    type = type,
                    title = title,
                    description = desc,
                    category = cat,
                    locationName = loc,
                    photoBase64 = photo
                ) {
                    showReportSheet = false
                    activeTab = CampusTab.FEED
                    context.findActivity()?.let { activity ->
                        CampusAdsManager.showInterstitialIfReady(activity)
                    }
                }
            }
        )
    }
}
