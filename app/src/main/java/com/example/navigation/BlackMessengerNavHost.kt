package com.example.navigation

import android.content.Intent
import android.widget.Toast
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.AccountCircle
import androidx.compose.material.icons.filled.Call
import androidx.compose.material.icons.filled.CloudUpload
import androidx.compose.material.icons.filled.DarkMode
import androidx.compose.material.icons.filled.Forum
import androidx.compose.material.icons.filled.Hub
import androidx.compose.material.icons.filled.LightMode
import androidx.compose.material.icons.filled.People
import androidx.compose.material.icons.outlined.AccountCircle
import androidx.compose.material.icons.outlined.CloudUpload
import androidx.compose.material.icons.outlined.Forum
import androidx.compose.material.icons.outlined.Hub
import androidx.compose.material.icons.outlined.People
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.VerticalDivider
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.hilt.lifecycle.viewmodel.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.navigation.NavDestination.Companion.hasRoute
import androidx.navigation.NavDestination.Companion.hierarchy
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import androidx.navigation.compose.currentBackStackEntryAsState
import androidx.navigation.compose.rememberNavController
import androidx.navigation.toRoute
import com.example.call.model.CallState
import com.example.call.model.formatCallDurationMmSs
import com.example.core.designsystem.BlackMonolithMark
import com.example.core.designsystem.SignalPulseDot
import com.example.core.model.ChatSummary
import com.example.core.model.SystemMode
import com.example.ui.auth.BlackAuthScreen
import com.example.ui.auth.TelegramAuthScreen
import com.example.ui.callactive.ActiveCallScreen
import com.example.ui.callactive.CallViewModel
import com.example.ui.callincoming.IncomingCallScreen
import com.example.ui.calls.CallsScreen
import com.example.ui.chatdetail.ChatDetailScreen
import com.example.ui.chats.ChatListScreen
import com.example.ui.contacts.ContactsScreen
import com.example.ui.diagnostics.ArchitectureScreen
import com.example.ui.home.HomeScreen
import com.example.ui.onboarding.OnboardingScreen
import com.example.ui.onboarding.SplashScreen
import com.example.ui.profile.BlackProfileScreen
import com.example.ui.settings.SettingsScreen
import com.example.ui.space.BlackSpaceScreen
import com.example.ui.theme.LocalBlackExtendedColors
import com.example.ui.update.AppUpdateViewModel
import com.example.ui.update.MandatoryUpdateGuardBanner
import com.example.ui.update.UpdateAvailableDialog
import com.example.ui.uploads.UploadManagerScreen
import kotlin.reflect.KClass

private val DOCK_ROUTE_CLASSES: List<KClass<*>> = listOf(
    HomeRoute::class,
    SpaceRoute::class,
    ContactsRoute::class,
    UploadManagerRoute::class,
    ProfileRoute::class
)

private data class CommandDockItem(
    val route: Any,
    val routeClass: KClass<*>,
    val label: String,
    val selectedIcon: ImageVector,
    val unselectedIcon: ImageVector,
    val testTag: String,
    val badgeCount: Int = 0
)

@Composable
fun BlackMessengerNavHost(
    openUpdatesOnLaunch: Boolean = false,
    drawerViewModel: DrawerViewModel = hiltViewModel(),
    callViewModel: CallViewModel = hiltViewModel(),
    appUpdateViewModel: AppUpdateViewModel = hiltViewModel()
) {
    val navController = rememberNavController()
    val context = LocalContext.current
    val backStackEntry by navController.currentBackStackEntryAsState()
    val currentDestination = backStackEntry?.destination
    val previousDestination = navController.previousBackStackEntry?.destination
    val dockTelemetry by drawerViewModel.uiState.collectAsStateWithLifecycle()
    val callState by callViewModel.callState.collectAsStateWithLifecycle()
    val callControlState by callViewModel.controlState.collectAsStateWithLifecycle()
    val localVideoTrack by callViewModel.localVideoTrack.collectAsStateWithLifecycle()
    val remoteVideoTrack by callViewModel.remoteVideoTrack.collectAsStateWithLifecycle()
    val callFeedback by callViewModel.callFeedback.collectAsStateWithLifecycle()
    val updateUiState by appUpdateViewModel.uiState.collectAsStateWithLifecycle()
    val ext = LocalBlackExtendedColors.current

    var sessionSnoozedUpdateDialog by remember { mutableStateOf(false) }
    var handledNotificationDeepLink by remember { mutableStateOf(false) }

    val unknownSourcesLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.StartActivityForResult()
    ) {
        appUpdateViewModel.refreshInstallPermission()
    }

    LaunchedEffect(Unit) {
        appUpdateViewModel.consentLaunchEvents.collect { consentIntent ->
            runCatching {
                context.startActivity(consentIntent)
            }
        }
    }

    fun isSelected(routeClass: KClass<*>): Boolean =
        currentDestination?.hierarchy?.any { it.hasRoute(routeClass) } == true

    val isUploadOverlayFromSecondary = isSelected(UploadManagerRoute::class) &&
        previousDestination != null &&
        DOCK_ROUTE_CLASSES.none { cls -> previousDestination.hierarchy.any { it.hasRoute(cls) } }

    val isOnActiveCallScreen = isSelected(ActiveCallRoute::class)
    val isOnSettingsScreen = isSelected(SettingsRoute::class)
    val isPastIntroScreens = !isSelected(SplashRoute::class) && !isSelected(OnboardingRoute::class)
    val showCommandDock = DOCK_ROUTE_CLASSES.any { isSelected(it) } && !isUploadOverlayFromSecondary && !isOnActiveCallScreen

    LaunchedEffect(isPastIntroScreens, openUpdatesOnLaunch) {
        if (isPastIntroScreens) {
            appUpdateViewModel.checkOnStartup()
            if (openUpdatesOnLaunch && !handledNotificationDeepLink) {
                handledNotificationDeepLink = true
                navController.navigate(SettingsRoute) { launchSingleTop = true }
            }
        }
    }

    var lastNavigatedPhaseKey by remember { mutableStateOf<String?>(null) }
    LaunchedEffect(callState) {
        when (val st = callState) {
            is CallState.OutgoingRinging -> {
                val key = "OUT:${st.startedAtMs}"
                if (lastNavigatedPhaseKey != key) {
                    lastNavigatedPhaseKey = key
                    navController.navigate(ActiveCallRoute) { launchSingleTop = true }
                }
            }
            is CallState.Connecting -> {
                val key = "CONN:${st.callId}"
                if (lastNavigatedPhaseKey != key && !isOnActiveCallScreen) {
                    lastNavigatedPhaseKey = key
                    navController.navigate(ActiveCallRoute) { launchSingleTop = true }
                }
            }
            CallState.Idle -> {
                lastNavigatedPhaseKey = null
                if (isOnActiveCallScreen) {
                    navController.popBackStack()
                }
            }
            else -> Unit
        }
    }

    fun navigateTopLevel(route: Any) {
        navController.navigate(route) {
            popUpTo<HomeRoute> {
                saveState = true
            }
            launchSingleTop = true
            restoreState = true
        }
    }

    fun openChatDetail(chat: ChatSummary) {
        if (updateUiState.isMandatoryFeatureGuardActive && chat.mode == SystemMode.BLACK) {
            Toast.makeText(
                context,
                "Update required before using live BLACK Mode sessions below v${updateUiState.activeUpdate?.manifest?.minSupportedVersion ?: 1}.",
                Toast.LENGTH_SHORT
            ).show()
            navController.navigate(SettingsRoute) { launchSingleTop = true }
            return
        }
        navController.navigate(
            ChatDetailRoute(
                modeName = chat.mode.name,
                chatId = chat.id,
                title = chat.title,
                isPreview = chat.isPreviewData
            )
        )
    }

    val dockItems = listOf(
        CommandDockItem(
            route = HomeRoute,
            routeClass = HomeRoute::class,
            label = "HOME",
            selectedIcon = Icons.Filled.Forum,
            unselectedIcon = Icons.Outlined.Forum,
            testTag = "nav_home"
        ),
        CommandDockItem(
            route = SpaceRoute,
            routeClass = SpaceRoute::class,
            label = "SPACE",
            selectedIcon = Icons.Filled.Hub,
            unselectedIcon = Icons.Outlined.Hub,
            testTag = "nav_space"
        ),
        CommandDockItem(
            route = ContactsRoute,
            routeClass = ContactsRoute::class,
            label = "CONNECT",
            selectedIcon = Icons.Filled.People,
            unselectedIcon = Icons.Outlined.People,
            testTag = "nav_contacts"
        ),
        CommandDockItem(
            route = UploadManagerRoute,
            routeClass = UploadManagerRoute::class,
            label = "TRANSFER",
            selectedIcon = Icons.Filled.CloudUpload,
            unselectedIcon = Icons.Outlined.CloudUpload,
            testTag = "nav_uploads",
            badgeCount = dockTelemetry.activeUploads
        ),
        CommandDockItem(
            route = ProfileRoute,
            routeClass = ProfileRoute::class,
            label = "PROFILE",
            selectedIcon = Icons.Filled.AccountCircle,
            unselectedIcon = Icons.Outlined.AccountCircle,
            testTag = "nav_profile"
        )
    )

    BoxWithConstraints(
        modifier = Modifier
            .fillMaxSize()
            .background(ext.voidBackground)
    ) {
        val isWideScreen = maxWidth >= 600.dp

        Row(modifier = Modifier.fillMaxSize()) {
            if (isWideScreen && showCommandDock) {
                MonolithCommandRail(
                    items = dockItems,
                    isSelected = ::isSelected,
                    isDark = ext.isDark,
                    onToggleTheme = { drawerViewModel.toggleLightDark(ext.isDark) },
                    onNavigate = ::navigateTopLevel
                )
            }

            Box(
                modifier = Modifier
                    .weight(1f)
                    .fillMaxHeight()
            ) {
                NavHost(
                    navController = navController,
                    startDestination = SplashRoute
                ) {
                    composable<SplashRoute> {
                        SplashScreen(
                            onNavigateToOnboarding = {
                                navController.navigate(OnboardingRoute) {
                                    popUpTo<SplashRoute> { inclusive = true }
                                }
                            },
                            onNavigateToHome = {
                                navController.navigate(HomeRoute) {
                                    popUpTo<SplashRoute> { inclusive = true }
                                }
                            }
                        )
                    }
                    composable<OnboardingRoute> {
                        OnboardingScreen(
                            onFinished = {
                                navController.navigate(HomeRoute) {
                                    popUpTo<OnboardingRoute> { inclusive = true }
                                }
                            }
                        )
                    }
                    composable<HomeRoute> {
                        HomeScreen(
                            onOpenTelegramChats = { navController.navigate(TelegramRoute) },
                            onOpenBlackChats = { navController.navigate(BlackRoute) },
                            onOpenTelegramAuth = { navController.navigate(TelegramAuthRoute) },
                            onOpenBlackAuth = { navController.navigate(BlackAuthRoute) },
                            onOpenUploadManager = { navigateTopLevel(UploadManagerRoute) },
                            onOpenArchitecture = { navController.navigate(ArchitectureRoute) },
                            onOpenContacts = { navigateTopLevel(ContactsRoute) },
                            onOpenSettings = { navController.navigate(SettingsRoute) },
                            onOpenProfile = { navigateTopLevel(ProfileRoute) },
                            onOpenCalls = { navController.navigate(CallsRoute) },
                            onOpenChat = { chat -> openChatDetail(chat) }
                        )
                    }
                    composable<SpaceRoute> {
                        BlackSpaceScreen(
                            onOpenChat = { chat -> openChatDetail(chat) },
                            onOpenTelegramConsole = { navController.navigate(TelegramRoute) },
                            onOpenBlackConsole = { navController.navigate(BlackRoute) }
                        )
                    }
                    composable<TelegramRoute> {
                        ChatListScreen(
                            mode = SystemMode.TELEGRAM,
                            onBack = { navController.popBackStack() },
                            onOpenChat = { chat -> openChatDetail(chat) },
                            onOpenAuth = { navController.navigate(TelegramAuthRoute) },
                            onOpenUploads = { navController.navigate(UploadManagerRoute) },
                            onOpenContacts = { navigateTopLevel(ContactsRoute) }
                        )
                    }
                    composable<BlackRoute> {
                        ChatListScreen(
                            mode = SystemMode.BLACK,
                            onBack = { navController.popBackStack() },
                            onOpenChat = { chat -> openChatDetail(chat) },
                            onOpenAuth = { navController.navigate(BlackAuthRoute) },
                            onOpenUploads = { navController.navigate(UploadManagerRoute) },
                            onOpenContacts = { navigateTopLevel(ContactsRoute) }
                        )
                    }
                    composable<ContactsRoute> {
                        ContactsScreen(
                            onOpenTelegramAuth = { navController.navigate(TelegramAuthRoute) },
                            onOpenBlackAuth = { navController.navigate(BlackAuthRoute) },
                            onStartChat = { chat -> openChatDetail(chat) },
                            onStartBlackCall = { peerUserId, peerUsername, displayName, callType ->
                                callViewModel.startDirectCall(
                                    calleeId = peerUserId,
                                    calleeUsername = peerUsername,
                                    peerDisplayName = displayName,
                                    conversationId = null,
                                    callType = callType,
                                    onStarted = {
                                        navController.navigate(ActiveCallRoute) { launchSingleTop = true }
                                    }
                                )
                            }
                        )
                    }
                    composable<CallsRoute> {
                        if (updateUiState.isMandatoryFeatureGuardActive) {
                            Box(
                                modifier = Modifier
                                    .fillMaxSize()
                                    .background(ext.voidBackground)
                                    .statusBarsPadding()
                                    .padding(20.dp),
                                contentAlignment = Alignment.Center
                            ) {
                                updateUiState.activeUpdate?.manifest?.let { manifest ->
                                    MandatoryUpdateGuardBanner(
                                        manifest = manifest,
                                        onOpenUpdateSettings = {
                                            navController.navigate(SettingsRoute) { launchSingleTop = true }
                                        }
                                    )
                                }
                            }
                        } else {
                            CallsScreen(
                                onBack = { navController.popBackStack() },
                                onOpenBlackAuth = { navController.navigate(BlackAuthRoute) },
                                onCallStarted = {
                                    navController.navigate(ActiveCallRoute) { launchSingleTop = true }
                                }
                            )
                        }
                    }
                    composable<ProfileRoute> {
                        BlackProfileScreen(
                            onOpenSettings = { navController.navigate(SettingsRoute) },
                            onOpenBlackAuth = { navController.navigate(BlackAuthRoute) },
                            onOpenTelegramAuth = { navController.navigate(TelegramAuthRoute) },
                            onOpenUploadManager = { navigateTopLevel(UploadManagerRoute) },
                            onOpenCalls = { navController.navigate(CallsRoute) },
                            onOpenArchitecture = { navController.navigate(ArchitectureRoute) },
                            onReplayOnboarding = {
                                navController.navigate(OnboardingRoute) {
                                    popUpTo<HomeRoute> { inclusive = true }
                                }
                            }
                        )
                    }
                    composable<SettingsRoute> {
                        SettingsScreen(
                            onBack = { navController.popBackStack() },
                            onOpenBlackAuth = { navController.navigate(BlackAuthRoute) },
                            onOpenTelegramAuth = { navController.navigate(TelegramAuthRoute) },
                            onOpenUploadManager = { navController.navigate(UploadManagerRoute) },
                            onOpenArchitecture = { navController.navigate(ArchitectureRoute) },
                            onReplayOnboarding = {
                                navController.navigate(OnboardingRoute) {
                                    popUpTo<HomeRoute> { inclusive = true }
                                }
                            }
                        )
                    }
                    composable<ChatDetailRoute> { entry ->
                        val args = entry.toRoute<ChatDetailRoute>()
                        val mode = runCatching { SystemMode.valueOf(args.modeName) }
                            .getOrDefault(SystemMode.BLACK)
                        ChatDetailScreen(
                            mode = mode,
                            chatId = args.chatId,
                            title = args.title,
                            isPreview = args.isPreview,
                            onBack = { navController.popBackStack() },
                            onOpenUploadManager = { navController.navigate(UploadManagerRoute) },
                            onStartBlackCall = { chatId, title, callType ->
                                callViewModel.startDirectCall(
                                    calleeId = null,
                                    calleeUsername = null,
                                    peerDisplayName = title,
                                    conversationId = chatId,
                                    callType = callType,
                                    onStarted = {
                                        navController.navigate(ActiveCallRoute) { launchSingleTop = true }
                                    }
                                )
                            }
                        )
                    }
                    composable<UploadManagerRoute> {
                        UploadManagerScreen(
                            showBackButton = isUploadOverlayFromSecondary,
                            onBack = { navController.popBackStack() }
                        )
                    }
                    composable<TelegramAuthRoute> {
                        TelegramAuthScreen(onBack = { navController.popBackStack() })
                    }
                    composable<BlackAuthRoute> {
                        BlackAuthScreen(onBack = { navController.popBackStack() })
                    }
                    composable<ArchitectureRoute> {
                        ArchitectureScreen(onBack = { navController.popBackStack() })
                    }
                    composable<ActiveCallRoute> {
                        ActiveCallScreen(
                            callState = callState,
                            controlState = callControlState,
                            localVideoTrack = localVideoTrack,
                            remoteVideoTrack = remoteVideoTrack,
                            eglContext = callViewModel.eglContext,
                            feedbackMessage = callFeedback,
                            onToggleMute = callViewModel::toggleMute,
                            onToggleSpeaker = callViewModel::toggleSpeaker,
                            onToggleCamera = callViewModel::toggleCamera,
                            onSwitchCamera = callViewModel::switchCamera,
                            onEndCall = callViewModel::endCall,
                            onMinimize = { navController.popBackStack() },
                            onDismissEnded = {
                                callViewModel.dismissEndedState()
                                navController.popBackStack()
                            }
                        )
                    }
                }

                // Minimized ongoing call quick-return strip
                val minimizedCallLabel = when (val st = callState) {
                    is CallState.OutgoingRinging -> "Ringing ${st.peerDisplayName}..."
                    is CallState.Connecting -> "Connecting ${st.peerDisplayName}..."
                    is CallState.Active -> "${st.peerDisplayName} · ${formatCallDurationMmSs(st.durationSeconds)}"
                    is CallState.Reconnecting -> "${st.peerDisplayName} · Reconnecting..."
                    else -> null
                }
                if (minimizedCallLabel != null && !isOnActiveCallScreen) {
                    Surface(
                        modifier = Modifier
                            .align(Alignment.TopCenter)
                            .statusBarsPadding()
                            .padding(horizontal = 16.dp, vertical = 6.dp)
                            .fillMaxWidth()
                            .clip(RoundedCornerShape(14.dp))
                            .testTag("minimized_call_return_bar")
                            .clickable {
                                navController.navigate(ActiveCallRoute) { launchSingleTop = true }
                            },
                        shape = RoundedCornerShape(14.dp),
                        color = ext.cyanAccent,
                        shadowElevation = 6.dp
                    ) {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(horizontal = 14.dp, vertical = 9.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            SignalPulseDot(color = Color(0xFF05070A), isActive = true)
                            Icon(
                                imageVector = Icons.Filled.Call,
                                contentDescription = "Active BLACK call",
                                tint = Color(0xFF05070A),
                                modifier = Modifier.size(16.dp)
                            )
                            Text(
                                text = "BLACK CALL · $minimizedCallLabel · Tap to return",
                                style = MaterialTheme.typography.labelMedium,
                                color = Color(0xFF05070A),
                                fontWeight = FontWeight.Bold,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                        }
                    }
                }

                if (!isWideScreen && showCommandDock) {
                    FloatingGraphiteCommandDock(
                        items = dockItems,
                        isSelected = ::isSelected,
                        onNavigate = ::navigateTopLevel,
                        modifier = Modifier.align(Alignment.BottomCenter)
                    )
                }
            }
        }

        val incoming = callState as? CallState.IncomingRinging
        if (incoming != null) {
            IncomingCallScreen(
                incomingState = incoming,
                onAccept = { cameraGranted ->
                    callViewModel.acceptIncomingCall(cameraGranted)
                },
                onReject = callViewModel::rejectIncomingCall,
                onPermissionDenied = callViewModel::onIncomingPermissionDenied
            )
        } else {
            val activeUpdate = updateUiState.activeUpdate
            if (isPastIntroScreens && !isOnSettingsScreen && !isOnActiveCallScreen && activeUpdate != null) {
                if (updateUiState.shouldShowStartupPrompt && !sessionSnoozedUpdateDialog) {
                    UpdateAvailableDialog(
                        state = updateUiState,
                        onUpdateNow = appUpdateViewModel::startOrRetryDownload,
                        onInstallUpdate = appUpdateViewModel::installDownloadedApk,
                        onGrantInstallPermission = {
                            unknownSourcesLauncher.launch(appUpdateViewModel.createUnknownSourcesSettingsIntent())
                        },
                        onDismissLater = {
                            sessionSnoozedUpdateDialog = true
                            appUpdateViewModel.dismissUpdateForVersion(activeUpdate.manifest.versionCode)
                        }
                    )
                } else if (
                    updateUiState.isMandatoryFeatureGuardActive &&
                    (callState is CallState.Idle || callState is CallState.Ended)
                ) {
                    Box(
                        modifier = Modifier
                            .align(Alignment.TopCenter)
                            .statusBarsPadding()
                            .padding(horizontal = 16.dp, vertical = 8.dp)
                    ) {
                        MandatoryUpdateGuardBanner(
                            manifest = activeUpdate.manifest,
                            onOpenUpdateSettings = {
                                navController.navigate(SettingsRoute) { launchSingleTop = true }
                            }
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun FloatingGraphiteCommandDock(
    items: List<CommandDockItem>,
    isSelected: (KClass<*>) -> Boolean,
    onNavigate: (Any) -> Unit,
    modifier: Modifier = Modifier
) {
    val ext = LocalBlackExtendedColors.current
    Surface(
        modifier = modifier
            .fillMaxWidth()
            .navigationBarsPadding()
            .padding(horizontal = 14.dp, vertical = 10.dp),
        shape = RoundedCornerShape(24.dp),
        color = ext.dockSurface,
        border = BorderStroke(1.dp, ext.cardBorder),
        shadowElevation = if (ext.isDark) 8.dp else 6.dp
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 6.dp, vertical = 6.dp),
            horizontalArrangement = Arrangement.SpaceEvenly,
            verticalAlignment = Alignment.CenterVertically
        ) {
            items.forEach { item ->
                val selected = isSelected(item.routeClass)
                val accent = ext.cyanAccent
                Box(
                    modifier = Modifier
                        .weight(1f)
                        .clip(RoundedCornerShape(16.dp))
                        .background(if (selected) accent.copy(alpha = 0.14f) else Color.Transparent)
                        .minimumInteractiveComponentSize()
                        .testTag(item.testTag)
                        .clickable { onNavigate(item.route) }
                        .padding(vertical = 7.dp, horizontal = 4.dp),
                    contentAlignment = Alignment.Center
                ) {
                    Column(
                        horizontalAlignment = Alignment.CenterHorizontally,
                        verticalArrangement = Arrangement.spacedBy(3.dp)
                    ) {
                        Box(contentAlignment = Alignment.TopEnd) {
                            Icon(
                                imageVector = if (selected) item.selectedIcon else item.unselectedIcon,
                                contentDescription = item.label,
                                tint = if (selected) accent else ext.subtleText,
                                modifier = Modifier.size(21.dp)
                            )
                            if (item.badgeCount > 0) {
                                Box(
                                    modifier = Modifier
                                        .size(8.dp)
                                        .clip(RoundedCornerShape(4.dp))
                                        .background(accent)
                                )
                            }
                        }
                        Text(
                            text = item.label,
                            style = MaterialTheme.typography.labelSmall,
                            color = if (selected) accent else ext.subtleText,
                            fontWeight = if (selected) FontWeight.Bold else FontWeight.Medium,
                            maxLines = 1,
                            overflow = TextOverflow.Clip
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun MonolithCommandRail(
    items: List<CommandDockItem>,
    isSelected: (KClass<*>) -> Boolean,
    isDark: Boolean,
    onToggleTheme: () -> Unit,
    onNavigate: (Any) -> Unit
) {
    val ext = LocalBlackExtendedColors.current
    Row(modifier = Modifier.fillMaxHeight()) {
        Column(
            modifier = Modifier
                .width(88.dp)
                .fillMaxHeight()
                .background(ext.cardSurface)
                .statusBarsPadding()
                .navigationBarsPadding()
                .padding(vertical = 14.dp, horizontal = 8.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.SpaceBetween
        ) {
            BlackMonolithMark(size = 38.dp)

            Column(
                verticalArrangement = Arrangement.spacedBy(10.dp),
                horizontalAlignment = Alignment.CenterHorizontally
            ) {
                items.forEach { item ->
                    val selected = isSelected(item.routeClass)
                    val accent = ext.cyanAccent
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(RoundedCornerShape(16.dp))
                            .background(if (selected) accent.copy(alpha = 0.14f) else Color.Transparent)
                            .minimumInteractiveComponentSize()
                            .testTag(item.testTag)
                            .clickable { onNavigate(item.route) }
                            .padding(vertical = 10.dp, horizontal = 4.dp),
                        horizontalAlignment = Alignment.CenterHorizontally,
                        verticalArrangement = Arrangement.spacedBy(4.dp)
                    ) {
                        Icon(
                            imageVector = if (selected) item.selectedIcon else item.unselectedIcon,
                            contentDescription = item.label,
                            tint = if (selected) accent else ext.subtleText,
                            modifier = Modifier.size(22.dp)
                        )
                        Text(
                            text = item.label,
                            style = MaterialTheme.typography.labelSmall,
                            color = if (selected) accent else ext.subtleText,
                            fontWeight = if (selected) FontWeight.Bold else FontWeight.Medium,
                            maxLines = 1
                        )
                    }
                }
            }

            IconButton(
                onClick = onToggleTheme,
                modifier = Modifier
                    .minimumInteractiveComponentSize()
                    .testTag("rail_theme_toggle_btn")
            ) {
                Icon(
                    imageVector = if (isDark) Icons.Filled.LightMode else Icons.Filled.DarkMode,
                    contentDescription = "Toggle theme",
                    tint = ext.cyanAccent
                )
            }
        }
        VerticalDivider(thickness = 1.dp, color = ext.divider)
    }
}
