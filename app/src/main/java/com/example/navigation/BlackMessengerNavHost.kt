package com.example.navigation

import android.content.Context
import android.content.Intent
import android.net.Uri
import android.provider.Settings
import android.widget.Toast
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.ActivityResultLauncher
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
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
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.Logout
import androidx.compose.material.icons.filled.AccountCircle
import androidx.compose.material.icons.filled.Bookmark
import androidx.compose.material.icons.filled.Call
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.CloudDone
import androidx.compose.material.icons.filled.CloudUpload
import androidx.compose.material.icons.filled.DarkMode
import androidx.compose.material.icons.filled.Forum
import androidx.compose.material.icons.filled.Home
import androidx.compose.material.icons.filled.Info
import androidx.compose.material.icons.filled.KeyboardArrowDown
import androidx.compose.material.icons.filled.KeyboardArrowUp
import androidx.compose.material.icons.filled.LightMode
import androidx.compose.material.icons.filled.Lock
import androidx.compose.material.icons.filled.Movie
import androidx.compose.material.icons.filled.Notifications
import androidx.compose.material.icons.filled.People
import androidx.compose.material.icons.filled.PersonAdd
import androidx.compose.material.icons.filled.Settings
import androidx.compose.material.icons.filled.Storage
import androidx.compose.material.icons.outlined.Forum
import androidx.compose.material.icons.outlined.Home
import androidx.compose.material.icons.outlined.People
import androidx.compose.material.icons.outlined.Settings
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.DrawerValue
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalDrawerSheet
import androidx.compose.material3.ModalNavigationDrawer
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.VerticalDivider
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.material3.rememberDrawerState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.hilt.lifecycle.viewmodel.compose.hiltViewModel
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.compose.LocalLifecycleOwner
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.navigation.NavDestination.Companion.hasRoute
import androidx.navigation.NavDestination.Companion.hierarchy
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import androidx.navigation.compose.currentBackStackEntryAsState
import androidx.navigation.compose.rememberNavController
import androidx.navigation.toRoute
import com.example.BuildConfig
import com.example.R
import androidx.compose.material3.CircularProgressIndicator
import com.example.core.designsystem.BlackMonolithMark
import com.example.core.designsystem.BlackMonogramTile
import com.example.core.model.ChatSummary
import com.example.firebase.FirebaseCloudSyncRouteScreen
import com.example.tdlib.TdLibAuthState
import com.example.tdlib.TelegramAccountSummary
import com.example.ui.auth.LoginScreen
import com.example.ui.auth.TelegramAuthScreen
import com.example.ui.black.BlackHubScreen
import com.example.ui.calls.ActiveCallOverlay
import com.example.ui.calls.CallsScreen
import com.example.ui.chatdetail.ChatDetailScreen
import com.example.ui.chatdetail.TelegramWebAppDialog
import com.example.ui.chats.ChatListScreen
import com.example.ui.contacts.ContactsScreen
import com.example.ui.diagnostics.ArchitectureScreen
import com.example.ui.home.HomeScreen
import com.example.ui.onboarding.OnboardingScreen
import com.example.ui.onboarding.SplashScreen
import com.example.ui.profile.BlackProfileScreen
import com.example.ui.settings.NotificationSettingsScreen
import com.example.ui.settings.PrivacySecurityScreen
import com.example.ui.settings.SettingsScreen
import com.example.ui.settings.StorageScreen
import com.example.ui.theme.LocalBlackExtendedColors
import com.example.ui.update.AppUpdateViewModel
import com.example.ui.update.MandatoryUpdateGuardBanner
import com.example.ui.update.UpdateAvailableDialog
import com.example.ui.uploads.UploadManagerScreen
import com.example.ui.videoplayer.VideoPlayerDestination
import kotlinx.coroutines.launch
import kotlin.reflect.KClass

val MAIN_SECTION_ROUTES: List<KClass<*>> = listOf(
    HomeRoute::class,
    TelegramRoute::class,
    BlackRoute::class,
    ContactsRoute::class,
    SettingsRoute::class
)

private val TOP_LEVEL_DRAWER_ROUTES: List<KClass<*>> = listOf(
    HomeRoute::class,
    TelegramRoute::class,
    BlackRoute::class,
    ChatsRoute::class,
    ContactsRoute::class,
    SettingsRoute::class,
    ProfileRoute::class
)

private val PUBLIC_AUTH_ROUTES: List<KClass<*>> = listOf(
    SplashRoute::class,
    OnboardingRoute::class,
    LoginRoute::class
)

enum class AuthGateDecision {
    ALLOW,
    SHOW_LOADING,
    REDIRECT_TO_LOGIN
}

object AuthNavigationPolicy {
    fun isPublicAuthRoute(routeClass: KClass<*>?): Boolean =
        routeClass != null && PUBLIC_AUTH_ROUTES.contains(routeClass)

    fun isAuthTransitionInProgress(authState: TdLibAuthState): Boolean =
        authState is TdLibAuthState.Uninitialized ||
            authState is TdLibAuthState.WaitTdlibParameters ||
            authState is TdLibAuthState.LoggingOut ||
            authState is TdLibAuthState.Closing

    fun evaluateProtectedRoute(authState: TdLibAuthState): AuthGateDecision = when {
        authState is TdLibAuthState.Ready -> AuthGateDecision.ALLOW
        isAuthTransitionInProgress(authState) -> AuthGateDecision.SHOW_LOADING
        else -> AuthGateDecision.REDIRECT_TO_LOGIN
    }

    fun shouldRedirectProtectedRouteToLogin(
        isOnPublicAuthRoute: Boolean,
        authState: TdLibAuthState
    ): Boolean = !isOnPublicAuthRoute && authState !is TdLibAuthState.Ready
}

private data class RailItem(
    val route: Any,
    val routeClass: KClass<*>,
    val label: String,
    val selectedIcon: ImageVector,
    val unselectedIcon: ImageVector,
    val testTag: String,
    val badgeCount: Int = 0,
    val useBrandMark: Boolean = false
)

@Composable
fun BlackMessengerNavHost(
    openUpdatesOnLaunch: Boolean = false,
    openUpdatesSignal: Int = if (openUpdatesOnLaunch) 1 else 0,
    drawerViewModel: DrawerViewModel = hiltViewModel(),
    appUpdateViewModel: AppUpdateViewModel = hiltViewModel()
) {
    val navController = rememberNavController()
    val context = LocalContext.current
    val lifecycleOwner = LocalLifecycleOwner.current
    val backStackEntry by navController.currentBackStackEntryAsState()
    val currentDestination = backStackEntry?.destination
    val drawerTelemetry by drawerViewModel.uiState.collectAsStateWithLifecycle()
    val updateUiState by appUpdateViewModel.uiState.collectAsStateWithLifecycle()
    val ext = LocalBlackExtendedColors.current

    val drawerState = rememberDrawerState(initialValue = DrawerValue.Closed)
    val drawerScope = rememberCoroutineScope()

    var sessionSnoozedUpdateDialog by remember { mutableStateOf(false) }
    var lastHandledOpenUpdatesSignal by remember { mutableIntStateOf(0) }

    val unknownSourcesLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.StartActivityForResult()
    ) {
        appUpdateViewModel.refreshInstallPermission()
    }

    DisposableEffect(lifecycleOwner) {
        val observer = LifecycleEventObserver { _, event ->
            if (event == Lifecycle.Event.ON_RESUME) {
                appUpdateViewModel.refreshInstallPermission()
            }
        }
        lifecycleOwner.lifecycle.addObserver(observer)
        onDispose {
            lifecycleOwner.lifecycle.removeObserver(observer)
        }
    }

    LaunchedEffect(Unit) {
        appUpdateViewModel.consentLaunchEvents.collect { consentIntent ->
            runCatching {
                consentIntent.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
                context.startActivity(consentIntent)
            }.onFailure { err ->
                appUpdateViewModel.onConsentLaunchFailed(
                    err.message ?: "Unable to launch Android system package installer."
                )
            }
        }
    }

    fun isSelected(routeClass: KClass<*>): Boolean =
        currentDestination?.hierarchy?.any { it.hasRoute(routeClass) } == true

    val isAuthenticated = drawerTelemetry.authState is TdLibAuthState.Ready
    val isOnPublicAuthRoute = PUBLIC_AUTH_ROUTES.any { isSelected(it) }
    val isOnSettingsScreen = isSelected(SettingsRoute::class)
    val isPastIntroScreens = isAuthenticated && !isOnPublicAuthRoute
    val allowDrawerGestures = isAuthenticated && TOP_LEVEL_DRAWER_ROUTES.any { isSelected(it) }

    LaunchedEffect(drawerTelemetry.authState, currentDestination, isOnPublicAuthRoute) {
        if (currentDestination != null &&
            AuthNavigationPolicy.shouldRedirectProtectedRouteToLogin(
                isOnPublicAuthRoute = isOnPublicAuthRoute,
                authState = drawerTelemetry.authState
            )
        ) {
            if (drawerState.isOpen) {
                drawerState.close()
            }
            navController.navigate(LoginRoute) {
                popUpTo(navController.graph.id) { inclusive = true }
                launchSingleTop = true
            }
        }
    }

    LaunchedEffect(isAuthenticated, isPastIntroScreens, openUpdatesSignal) {
        if (isAuthenticated && isPastIntroScreens) {
            appUpdateViewModel.checkOnStartup()
            if (openUpdatesSignal > lastHandledOpenUpdatesSignal) {
                lastHandledOpenUpdatesSignal = openUpdatesSignal
                navController.navigate(SettingsRoute) { launchSingleTop = true }
            }
        }
    }

    fun navigateTopLevel(route: Any) {
        if (!isAuthenticated) {
            navController.navigate(LoginRoute) {
                popUpTo(navController.graph.id) { inclusive = true }
                launchSingleTop = true
            }
            return
        }
        navController.navigate(route) {
            popUpTo<HomeRoute> {
                saveState = true
            }
            launchSingleTop = true
            restoreState = true
        }
    }

    fun navigateFromDrawer(route: Any) {
        drawerScope.launch { drawerState.close() }
        if (!isAuthenticated && route !is LoginRoute && route !is OnboardingRoute) {
            navController.navigate(LoginRoute) {
                popUpTo(navController.graph.id) { inclusive = true }
                launchSingleTop = true
            }
            return
        }
        if (route is HomeRoute || route is TelegramRoute || route is BlackRoute) {
            navigateTopLevel(route)
        } else {
            navController.navigate(route) { launchSingleTop = true }
        }
    }

    fun openChatDetail(chat: ChatSummary) {
        if (!isAuthenticated) {
            navController.navigate(LoginRoute) {
                popUpTo(navController.graph.id) { inclusive = true }
                launchSingleTop = true
            }
            return
        }
        if (updateUiState.isMandatoryFeatureGuardActive) {
            Toast.makeText(
                context,
                "Update required before opening chats below v${updateUiState.activeUpdate?.manifest?.minSupportedVersion ?: 1}.",
                Toast.LENGTH_SHORT
            ).show()
            navController.navigate(SettingsRoute) { launchSingleTop = true }
            return
        }
        navController.navigate(
            ChatDetailRoute(
                chatId = chat.id,
                title = chat.title
            )
        )
    }

    val railItems = listOf(
        RailItem(
            route = HomeRoute,
            routeClass = HomeRoute::class,
            label = stringResource(R.string.nav_home),
            selectedIcon = Icons.Filled.Home,
            unselectedIcon = Icons.Outlined.Home,
            testTag = "nav_home"
        ),
        RailItem(
            route = TelegramRoute,
            routeClass = TelegramRoute::class,
            label = stringResource(R.string.nav_telegram),
            selectedIcon = Icons.Filled.Forum,
            unselectedIcon = Icons.Outlined.Forum,
            testTag = "nav_telegram",
            badgeCount = drawerTelemetry.totalUnreadCount
        ),
        RailItem(
            route = BlackRoute,
            routeClass = BlackRoute::class,
            label = stringResource(R.string.nav_black),
            selectedIcon = Icons.Filled.Lock,
            unselectedIcon = Icons.Filled.Lock,
            testTag = "nav_black",
            badgeCount = drawerTelemetry.activeUploads,
            useBrandMark = true
        ),
        RailItem(
            route = ContactsRoute(),
            routeClass = ContactsRoute::class,
            label = stringResource(R.string.nav_contacts),
            selectedIcon = Icons.Filled.People,
            unselectedIcon = Icons.Outlined.People,
            testTag = "nav_contacts"
        ),
        RailItem(
            route = SettingsRoute,
            routeClass = SettingsRoute::class,
            label = stringResource(R.string.nav_settings),
            selectedIcon = Icons.Filled.Settings,
            unselectedIcon = Icons.Outlined.Settings,
            testTag = "nav_settings"
        )
    )

    ModalNavigationDrawer(
        drawerState = drawerState,
        gesturesEnabled = allowDrawerGestures,
        drawerContent = {
            TelegramNavigationDrawerSheet(
                drawerTelemetry = drawerTelemetry,
                hasUpdateAvailable = updateUiState.activeUpdate != null,
                onToggleTheme = { drawerViewModel.toggleLightDark(ext.isDark) },
                onHeaderClick = {
                    navigateFromDrawer(
                        if (drawerTelemetry.isTelegramReady) ProfileRoute else LoginRoute
                    )
                },
                onSwitchAccount = { accountId ->
                    drawerScope.launch { drawerState.close() }
                    drawerViewModel.switchAccount(accountId)
                },
                onAddAccount = {
                    drawerScope.launch { drawerState.close() }
                    drawerViewModel.startAddAccount {
                        navController.navigate(LoginRoute) { launchSingleTop = true }
                    }
                },
                onRemoveAccount = { accountId ->
                    drawerViewModel.removeAccount(accountId)
                },
                onOpenSavedMessages = {
                    drawerScope.launch { drawerState.close() }
                    drawerViewModel.openSavedMessages(
                        onChatReady = { openChatDetail(it) },
                        onError = { Toast.makeText(context, it, Toast.LENGTH_SHORT).show() }
                    )
                },
                onNavigate = ::navigateFromDrawer
            )
        }
    ) {
        BoxWithConstraints(
            modifier = Modifier
                .fillMaxSize()
                .background(ext.voidBackground)
        ) {
            val isWideScreen = maxWidth >= 600.dp

            Row(modifier = Modifier.fillMaxSize()) {
                if (isWideScreen && allowDrawerGestures) {
                    TelegramNavigationRail(
                        items = railItems,
                        isSelected = ::isSelected,
                        isDark = ext.isDark,
                        onOpenMenu = { drawerScope.launch { drawerState.open() } },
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
                                onNavigateToLogin = {
                                    navController.navigate(LoginRoute) {
                                        popUpTo<SplashRoute> { inclusive = true }
                                    }
                                },
                                onNavigateToHome = {
                                    val target = if (drawerTelemetry.authState is TdLibAuthState.Ready) {
                                        HomeRoute
                                    } else {
                                        LoginRoute
                                    }
                                    navController.navigate(target) {
                                        popUpTo<SplashRoute> { inclusive = true }
                                    }
                                }
                            )
                        }
                        composable<OnboardingRoute> {
                            OnboardingScreen(
                                onFinished = {
                                    val target = if (drawerTelemetry.authState is TdLibAuthState.Ready) {
                                        HomeRoute
                                    } else {
                                        LoginRoute
                                    }
                                    navController.navigate(target) {
                                        popUpTo<OnboardingRoute> { inclusive = true }
                                    }
                                },
                                onStartMessaging = {
                                    navController.navigate(LoginRoute) { launchSingleTop = true }
                                }
                            )
                        }
                        composable<HomeRoute> {
                            RequireTelegramAuth(authState = drawerTelemetry.authState) {
                                HomeScreen(
                                    hasFloatingBottomBar = !isWideScreen,
                                    onOpenDrawer = { drawerScope.launch { drawerState.open() } },
                                    onOpenChats = { navigateTopLevel(TelegramRoute) },
                                    onOpenTelegramSection = { navigateTopLevel(TelegramRoute) },
                                    onOpenBlackSection = { navigateTopLevel(BlackRoute) },
                                    onOpenTelegramAuth = { navController.navigate(LoginRoute) },
                                    onOpenUploadManager = { navController.navigate(UploadManagerRoute) },
                                    onOpenArchitecture = { navController.navigate(ArchitectureRoute) },
                                    onOpenContacts = { navigateTopLevel(ContactsRoute()) },
                                    onOpenSecretContacts = { navController.navigate(ContactsRoute(secretChatMode = true)) },
                                    onOpenSettings = { navigateTopLevel(SettingsRoute) },
                                    onOpenProfile = { navController.navigate(ProfileRoute) { launchSingleTop = true } },
                                    onOpenCalls = { navController.navigate(CallsRoute) },
                                    onOpenVideoPlayer = { navController.navigate(VideoPlayerRoute()) { launchSingleTop = true } },
                                    onOpenChat = { chat -> openChatDetail(chat) }
                                )
                            }
                        }
                        composable<TelegramRoute> {
                            RequireTelegramAuth(authState = drawerTelemetry.authState) {
                                ChatListScreen(
                                    title = stringResource(R.string.nav_telegram),
                                    subtitleOverride = stringResource(R.string.telegram_mode_subtitle),
                                    showBackButton = false,
                                    showMenuButton = true,
                                    hasFloatingBottomBar = !isWideScreen,
                                    onOpenDrawer = { drawerScope.launch { drawerState.open() } },
                                    onBack = { navController.popBackStack() },
                                    onOpenChat = { chat -> openChatDetail(chat) },
                                    onOpenAuth = { navController.navigate(LoginRoute) },
                                    onOpenUploads = { navController.navigate(UploadManagerRoute) },
                                    onOpenContacts = { navigateTopLevel(ContactsRoute()) }
                                )
                            }
                        }
                        composable<BlackRoute> {
                            RequireTelegramAuth(authState = drawerTelemetry.authState) {
                                BlackHubScreen(
                                    state = drawerTelemetry,
                                    hasFloatingBottomBar = !isWideScreen,
                                    onOpenDrawer = { drawerScope.launch { drawerState.open() } },
                                    onOpenProfile = { navController.navigate(ProfileRoute) { launchSingleTop = true } },
                                    onOpenTelegramAuth = { navController.navigate(LoginRoute) },
                                    onOpenTelegramSection = { navigateTopLevel(TelegramRoute) },
                                    onOpenSecretContacts = { navController.navigate(ContactsRoute(secretChatMode = true)) },
                                    onOpenVideoPlayer = { navController.navigate(VideoPlayerRoute()) { launchSingleTop = true } },
                                    onOpenCalls = { navController.navigate(CallsRoute) },
                                    onOpenSavedMessages = {
                                        drawerViewModel.openSavedMessages(
                                            onChatReady = { openChatDetail(it) },
                                            onError = { Toast.makeText(context, it, Toast.LENGTH_SHORT).show() }
                                        )
                                    },
                                    onOpenUploadManager = { navController.navigate(UploadManagerRoute) },
                                    onOpenCloudSync = { navController.navigate(CloudSyncRoute) { launchSingleTop = true } },
                                    onOpenPrivacySecurity = { navController.navigate(PrivacySecurityRoute) },
                                    onOpenArchitecture = { navController.navigate(ArchitectureRoute) },
                                    onOpenSettings = { navigateTopLevel(SettingsRoute) }
                                )
                            }
                        }
                        composable<ChatsRoute> {
                            RequireTelegramAuth(authState = drawerTelemetry.authState) {
                                ChatListScreen(
                                    showBackButton = true,
                                    onBack = { navController.popBackStack() },
                                    onOpenChat = { chat -> openChatDetail(chat) },
                                    onOpenAuth = { navController.navigate(LoginRoute) },
                                    onOpenUploads = { navController.navigate(UploadManagerRoute) },
                                    onOpenContacts = { navController.navigate(ContactsRoute()) }
                                )
                            }
                        }
                        composable<ContactsRoute> { entry ->
                            val args = entry.toRoute<ContactsRoute>()
                            RequireTelegramAuth(authState = drawerTelemetry.authState) {
                                ContactsScreen(
                                    secretChatMode = args.secretChatMode,
                                    onBack = { navController.popBackStack() },
                                    onOpenTelegramAuth = { navController.navigate(LoginRoute) },
                                    onStartChat = { chat -> openChatDetail(chat) },
                                    onOpenPrivacySecurity = { navController.navigate(PrivacySecurityRoute) }
                                )
                            }
                        }
                        composable<CallsRoute> {
                            RequireTelegramAuth(authState = drawerTelemetry.authState) {
                                CallsScreen(
                                    onBack = { navController.popBackStack() },
                                    onOpenTelegramAuth = { navController.navigate(LoginRoute) },
                                    onOpenArchitecture = { navController.navigate(ArchitectureRoute) },
                                    onOpenChat = { chat -> openChatDetail(chat) }
                                )
                            }
                        }
                        composable<ProfileRoute> {
                            RequireTelegramAuth(authState = drawerTelemetry.authState) {
                                BlackProfileScreen(
                                    onBack = { navController.popBackStack() },
                                    onOpenSettings = { navController.navigate(SettingsRoute) },
                                    onOpenTelegramAuth = { navController.navigate(LoginRoute) },
                                    onOpenPrivacySecurity = { navController.navigate(PrivacySecurityRoute) },
                                    onOpenStorage = { navController.navigate(StorageRoute) },
                                    onOpenNotifications = { navController.navigate(NotificationSettingsRoute) },
                                    onOpenUploadManager = { navController.navigate(UploadManagerRoute) },
                                    onOpenCalls = { navController.navigate(CallsRoute) },
                                    onOpenArchitecture = { navController.navigate(ArchitectureRoute) },
                                    onReplayOnboarding = {
                                        navController.navigate(OnboardingRoute) {
                                            popUpTo<HomeRoute> { inclusive = true }
                                        }
                                    },
                                    onOpenLink = { rawUrl ->
                                        drawerViewModel.openMiniAppOrLink(
                                            rawInput = rawUrl,
                                            onOpenChat = { chat -> openChatDetail(chat) },
                                            onNotice = { msg -> Toast.makeText(context, msg, Toast.LENGTH_SHORT).show() },
                                            onFallbackExternal = { external -> openExternalUrlWithToast(context, external) }
                                        )
                                    }
                                )
                            }
                        }
                        composable<SettingsRoute> {
                            RequireTelegramAuth(authState = drawerTelemetry.authState) {
                                SettingsScreen(
                                    onBack = { navController.popBackStack() },
                                    onOpenTelegramAuth = { navController.navigate(LoginRoute) },
                                    onOpenPrivacySecurity = { navController.navigate(PrivacySecurityRoute) },
                                    onOpenStorage = { navController.navigate(StorageRoute) },
                                    onOpenNotifications = { navController.navigate(NotificationSettingsRoute) },
                                    onOpenUploadManager = { navController.navigate(UploadManagerRoute) },
                                    onOpenArchitecture = { navController.navigate(ArchitectureRoute) },
                                    onReplayOnboarding = {
                                        navController.navigate(OnboardingRoute) {
                                            popUpTo<HomeRoute> { inclusive = true }
                                        }
                                    },
                                    onOpenCalls = { navController.navigate(CallsRoute) },
                                    onOpenCloudSync = {
                                        navController.navigate(CloudSyncRoute) { launchSingleTop = true }
                                    }
                                )
                            }
                        }
                        composable<PrivacySecurityRoute> {
                            RequireTelegramAuth(authState = drawerTelemetry.authState) {
                                PrivacySecurityScreen(
                                    onBack = { navController.popBackStack() },
                                    onOpenTelegramAuth = { navController.navigate(LoginRoute) }
                                )
                            }
                        }
                        composable<StorageRoute> {
                            RequireTelegramAuth(authState = drawerTelemetry.authState) {
                                StorageScreen(
                                    onBack = { navController.popBackStack() },
                                    onOpenUploadManager = { navController.navigate(UploadManagerRoute) }
                                )
                            }
                        }
                        composable<NotificationSettingsRoute> {
                            RequireTelegramAuth(authState = drawerTelemetry.authState) {
                                NotificationSettingsScreen(
                                    onBack = { navController.popBackStack() }
                                )
                            }
                        }
                        composable<ChatDetailRoute> { entry ->
                            val args = entry.toRoute<ChatDetailRoute>()
                            RequireTelegramAuth(authState = drawerTelemetry.authState) {
                                ChatDetailScreen(
                                    chatId = args.chatId,
                                    title = args.title,
                                    onBack = { navController.popBackStack() },
                                    onOpenUploadManager = { navController.navigate(UploadManagerRoute) },
                                    onOpenTelegramAuth = { navController.navigate(LoginRoute) },
                                    onOpenChat = { chat -> openChatDetail(chat) },
                                    onOpenInVideoPlayer = { msg, chatTitle ->
                                        val key = drawerViewModel.openMessageVideoInPlayer(msg, chatTitle)
                                        navController.navigate(VideoPlayerRoute(initialVideoKey = key)) {
                                            launchSingleTop = true
                                        }
                                    }
                                )
                            }
                        }
                        composable<UploadManagerRoute> {
                            RequireTelegramAuth(authState = drawerTelemetry.authState) {
                                UploadManagerScreen(
                                    showBackButton = true,
                                    onBack = { navController.popBackStack() }
                                )
                            }
                        }
                        composable<LoginRoute> {
                            val hasPreviousOnboarding = navController.previousBackStackEntry?.destination?.hasRoute(OnboardingRoute::class) == true
                            val canReturnToSession = drawerTelemetry.isTelegramReady || drawerTelemetry.accounts.isNotEmpty() || hasPreviousOnboarding
                            LoginScreen(
                                canNavigateBack = canReturnToSession,
                                onBack = {
                                    if (canReturnToSession) {
                                        navController.popBackStack()
                                    }
                                },
                                onLoginSuccess = {
                                    if (drawerTelemetry.authState is TdLibAuthState.Ready) {
                                        drawerViewModel.markOnboardingCompleted()
                                        navController.navigate(HomeRoute) {
                                            popUpTo(navController.graph.id) { inclusive = true }
                                            launchSingleTop = true
                                        }
                                    }
                                }
                            )
                        }
                        composable<TelegramAuthRoute> {
                            RequireTelegramAuth(authState = drawerTelemetry.authState) {
                                TelegramAuthScreen(onBack = { navController.popBackStack() })
                            }
                        }
                        composable<ArchitectureRoute> {
                            RequireTelegramAuth(authState = drawerTelemetry.authState) {
                                ArchitectureScreen(onBack = { navController.popBackStack() })
                            }
                        }
                        composable<CloudSyncRoute> {
                            RequireTelegramAuth(authState = drawerTelemetry.authState) {
                                FirebaseCloudSyncRouteScreen(
                                    onBack = { navController.popBackStack() },
                                    onOpenMiniAppUrl = { url ->
                                        drawerViewModel.openMiniAppOrLink(
                                            rawInput = url,
                                            onOpenChat = { chat -> openChatDetail(chat) },
                                            onNotice = { msg -> Toast.makeText(context, msg, Toast.LENGTH_SHORT).show() },
                                            onFallbackExternal = { external -> openExternalUrlWithToast(context, external) }
                                        )
                                    }
                                )
                            }
                        }
                        composable<VideoPlayerRoute> { entry ->
                            val args = entry.toRoute<VideoPlayerRoute>()
                            RequireTelegramAuth(authState = drawerTelemetry.authState) {
                                VideoPlayerDestination(
                                    initialVideoKey = args.initialVideoKey,
                                    onBack = { navController.popBackStack() }
                                )
                            }
                        }
                    }
                }
            }

            val isSecretContactsScreen = isSelected(ContactsRoute::class) &&
                runCatching { backStackEntry?.toRoute<ContactsRoute>()?.secretChatMode == true }.getOrDefault(false)
            val showFloatingBottomBar = isAuthenticated &&
                !isWideScreen &&
                !isSecretContactsScreen &&
                MAIN_SECTION_ROUTES.any { isSelected(it) }

            if (showFloatingBottomBar) {
                Box(
                    modifier = Modifier
                        .align(Alignment.BottomCenter)
                        .fillMaxWidth()
                        .navigationBarsPadding()
                        .padding(horizontal = 12.dp, vertical = 10.dp),
                    contentAlignment = Alignment.Center
                ) {
                    TelegramFloatingBottomNavBar(
                        isHomeSelected = isSelected(HomeRoute::class),
                        isTelegramSelected = isSelected(TelegramRoute::class),
                        isBlackSelected = isSelected(BlackRoute::class),
                        isContactsSelected = isSelected(ContactsRoute::class),
                        isSettingsSelected = isSelected(SettingsRoute::class),
                        unreadCount = drawerTelemetry.totalUnreadCount,
                        activeUploads = drawerTelemetry.activeUploads,
                        onSelectHome = { navigateTopLevel(HomeRoute) },
                        onSelectTelegram = { navigateTopLevel(TelegramRoute) },
                        onSelectBlack = { navigateTopLevel(BlackRoute) },
                        onSelectContacts = { navigateTopLevel(ContactsRoute()) },
                        onSelectSettings = { navigateTopLevel(SettingsRoute) }
                    )
                }
            }

            val activeUpdate = updateUiState.activeUpdate
            if (isAuthenticated && isPastIntroScreens && !isOnSettingsScreen && activeUpdate != null) {
                if (updateUiState.shouldShowStartupPrompt && !sessionSnoozedUpdateDialog) {
                    UpdateAvailableDialog(
                        state = updateUiState,
                        onUpdateNow = appUpdateViewModel::startOrRetryDownload,
                        onInstallUpdate = appUpdateViewModel::installDownloadedApk,
                        onGrantInstallPermission = {
                            launchUnknownSourcesSettings(
                                context = context,
                                launcher = unknownSourcesLauncher,
                                primaryIntent = appUpdateViewModel.createUnknownSourcesSettingsIntent()
                            )
                        },
                        onOpenDownloadInBrowser = {
                            val fallbackUrl = activeUpdate.manifest.apkUrl
                                .takeIf { it.startsWith("https://", ignoreCase = true) }
                                ?: "https://iyeasin722.github.io/BLACK-MESSENGER/"
                            openExternalUrlWithToast(context, fallbackUrl)
                        },
                        onDismissLater = {
                            sessionSnoozedUpdateDialog = true
                            appUpdateViewModel.dismissUpdateForVersion(activeUpdate.manifest.versionCode)
                        }
                    )
                } else if (updateUiState.isMandatoryFeatureGuardActive) {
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

            if (isAuthenticated) {
                drawerTelemetry.activeWebApp?.let { webLaunch ->
                    TelegramWebAppDialog(
                        launch = webLaunch,
                        onClose = drawerViewModel::closeWebApp,
                        onOpenExternal = { externalUrl -> openExternalUrlWithToast(context, externalUrl) },
                        onOpenTelegramLink = { tgUrl ->
                            drawerViewModel.closeWebApp()
                            drawerViewModel.openMiniAppOrLink(
                                rawInput = tgUrl,
                                onOpenChat = { chat -> openChatDetail(chat) },
                                onNotice = { msg -> Toast.makeText(context, msg, Toast.LENGTH_SHORT).show() },
                                onFallbackExternal = { external -> openExternalUrlWithToast(context, external) }
                            )
                        },
                        onSendWebAppData = drawerViewModel::sendWebAppData
                    )
                }

                drawerTelemetry.activeCall?.let { currentCall ->
                    ActiveCallOverlay(
                        call = currentCall,
                        onAccept = drawerViewModel::acceptCall,
                        onAcceptVoiceOnly = drawerViewModel::acceptCallVoiceOnly,
                        onEndOrDecline = drawerViewModel::endOrDeclineCall,
                        onToggleMute = drawerViewModel::toggleCallMute,
                        onToggleSpeaker = drawerViewModel::toggleCallSpeaker,
                        onToggleCamera = drawerViewModel::toggleCallCamera,
                        onSwitchCamera = drawerViewModel::switchCallCamera,
                        onAttachVideoSinks = drawerViewModel::attachCallVideoSinks,
                        onSubmitRating = drawerViewModel::submitCallRating,
                        onDismiss = drawerViewModel::dismissCallOverlay
                    )
                }
            }
        }
    }
}

@Composable
fun RequireTelegramAuth(
    authState: TdLibAuthState,
    content: @Composable () -> Unit
) {
    if (AuthNavigationPolicy.evaluateProtectedRoute(authState) == AuthGateDecision.ALLOW) {
        content()
    } else {
        val statusText = when (authState) {
            TdLibAuthState.LoggingOut -> "Signing out of Telegram..."
            TdLibAuthState.Closing -> "Closing session..."
            TdLibAuthState.Uninitialized,
            TdLibAuthState.WaitTdlibParameters -> "Checking Telegram authorization..."
            else -> "Redirecting to Telegram Sign In..."
        }
        Box(
            modifier = Modifier
                .fillMaxSize()
                .background(Color(0xFF050505))
                .testTag("auth_gate_loading"),
            contentAlignment = Alignment.Center
        ) {
            Column(
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.spacedBy(16.dp),
                modifier = Modifier.padding(24.dp)
            ) {
                BlackMonolithMark(size = 64.dp, accent = Color(0xFF06B6D4))
                CircularProgressIndicator(
                    color = Color(0xFF06B6D4),
                    modifier = Modifier.size(32.dp)
                )
                Text(
                    text = statusText,
                    style = MaterialTheme.typography.bodyMedium,
                    color = Color.White,
                    fontWeight = FontWeight.Medium
                )
            }
        }
    }
}

@Composable
fun TelegramFloatingBottomNavBar(
    isHomeSelected: Boolean,
    isTelegramSelected: Boolean,
    isBlackSelected: Boolean,
    isContactsSelected: Boolean,
    isSettingsSelected: Boolean,
    unreadCount: Int,
    activeUploads: Int = 0,
    onSelectHome: () -> Unit,
    onSelectTelegram: () -> Unit,
    onSelectBlack: () -> Unit,
    onSelectContacts: () -> Unit,
    onSelectSettings: () -> Unit
) {
    val ext = LocalBlackExtendedColors.current
    val pillContainer = if (ext.isDark) ext.cardSurface.copy(alpha = 0.96f) else Color.White.copy(alpha = 0.96f)
    val activeAccent = ext.cyanAccent
    val activePillBg = activeAccent.copy(alpha = if (ext.isDark) 0.16f else 0.12f)
    val inactiveTint = if (ext.isDark) ext.subtleText else MaterialTheme.colorScheme.onSurfaceVariant

    Surface(
        modifier = Modifier
            .fillMaxWidth()
            .widthIn(max = 520.dp)
            .testTag("floating_bottom_nav_bar"),
        shape = RoundedCornerShape(50),
        color = pillContainer,
        border = BorderStroke(1.dp, ext.cardBorder.copy(alpha = 0.85f)),
        shadowElevation = 12.dp,
        tonalElevation = 6.dp
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 5.dp, vertical = 4.dp),
            horizontalArrangement = Arrangement.SpaceEvenly,
            verticalAlignment = Alignment.CenterVertically
        ) {
            FloatingBottomNavItem(
                label = stringResource(R.string.nav_home),
                selected = isHomeSelected,
                activeAccent = activeAccent,
                activePillBg = activePillBg,
                testTag = "bottom_nav_home",
                onClick = onSelectHome,
                modifier = Modifier.weight(1f),
                iconContent = {
                    Icon(
                        imageVector = if (isHomeSelected) Icons.Filled.Home else Icons.Outlined.Home,
                        contentDescription = stringResource(R.string.nav_home),
                        tint = if (isHomeSelected) activeAccent else inactiveTint,
                        modifier = Modifier.size(21.dp)
                    )
                }
            )
            FloatingBottomNavItem(
                label = stringResource(R.string.nav_telegram),
                selected = isTelegramSelected,
                activeAccent = ext.telegramAccent,
                activePillBg = ext.telegramAccent.copy(alpha = if (ext.isDark) 0.16f else 0.12f),
                testTag = "bottom_nav_telegram",
                onClick = onSelectTelegram,
                modifier = Modifier.weight(1f),
                iconContent = {
                    Box(contentAlignment = Alignment.TopEnd) {
                        Icon(
                            imageVector = if (isTelegramSelected) Icons.Filled.Forum else Icons.Outlined.Forum,
                            contentDescription = stringResource(R.string.nav_telegram),
                            tint = if (isTelegramSelected) ext.telegramAccent else inactiveTint,
                            modifier = Modifier.size(21.dp)
                        )
                        if (unreadCount > 0) {
                            Surface(
                                shape = RoundedCornerShape(10.dp),
                                color = ext.telegramAccent,
                                modifier = Modifier.padding(start = 12.dp)
                            ) {
                                Text(
                                    text = if (unreadCount > 99) "99+" else unreadCount.toString(),
                                    style = MaterialTheme.typography.labelSmall.copy(fontSize = 8.sp),
                                    color = Color.White,
                                    fontWeight = FontWeight.Bold,
                                    modifier = Modifier.padding(horizontal = 4.dp, vertical = 0.5.dp)
                                )
                            }
                        }
                    }
                }
            )
            FloatingBottomNavItem(
                label = stringResource(R.string.nav_black),
                selected = isBlackSelected,
                activeAccent = activeAccent,
                activePillBg = activePillBg,
                testTag = "bottom_nav_black",
                onClick = onSelectBlack,
                modifier = Modifier.weight(1f),
                iconContent = {
                    Box(contentAlignment = Alignment.TopEnd) {
                        BlackMonolithMark(
                            size = 22.dp,
                            accent = if (isBlackSelected) activeAccent else inactiveTint
                        )
                        if (activeUploads > 0) {
                            Box(
                                modifier = Modifier
                                    .size(7.dp)
                                    .clip(CircleShape)
                                    .background(activeAccent)
                            )
                        }
                    }
                }
            )
            FloatingBottomNavItem(
                label = stringResource(R.string.nav_contacts),
                selected = isContactsSelected,
                activeAccent = activeAccent,
                activePillBg = activePillBg,
                testTag = "bottom_nav_contacts",
                onClick = onSelectContacts,
                modifier = Modifier.weight(1f),
                iconContent = {
                    Icon(
                        imageVector = if (isContactsSelected) Icons.Filled.People else Icons.Outlined.People,
                        contentDescription = stringResource(R.string.nav_contacts),
                        tint = if (isContactsSelected) activeAccent else inactiveTint,
                        modifier = Modifier.size(21.dp)
                    )
                }
            )
            FloatingBottomNavItem(
                label = stringResource(R.string.nav_settings),
                selected = isSettingsSelected,
                activeAccent = activeAccent,
                activePillBg = activePillBg,
                testTag = "bottom_nav_settings",
                onClick = onSelectSettings,
                modifier = Modifier.weight(1f),
                iconContent = {
                    Icon(
                        imageVector = if (isSettingsSelected) Icons.Filled.Settings else Icons.Outlined.Settings,
                        contentDescription = stringResource(R.string.nav_settings),
                        tint = if (isSettingsSelected) activeAccent else inactiveTint,
                        modifier = Modifier.size(21.dp)
                    )
                }
            )
        }
    }
}

@Composable
private fun FloatingBottomNavItem(
    label: String,
    selected: Boolean,
    activeAccent: Color,
    activePillBg: Color,
    testTag: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    iconContent: @Composable () -> Unit
) {
    Column(
        modifier = modifier
            .clip(RoundedCornerShape(50))
            .background(if (selected) activePillBg else Color.Transparent)
            .minimumInteractiveComponentSize()
            .testTag(testTag)
            .clickable { onClick() }
            .padding(vertical = 6.dp, horizontal = 6.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(2.dp)
    ) {
        iconContent()
        Text(
            text = label,
            style = MaterialTheme.typography.labelSmall.copy(fontSize = 11.sp),
            color = if (selected) activeAccent else MaterialTheme.colorScheme.onSurface,
            fontWeight = if (selected) FontWeight.Bold else FontWeight.Medium,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis
        )
    }
}

private fun launchUnknownSourcesSettings(
    context: Context,
    launcher: ActivityResultLauncher<Intent>,
    primaryIntent: Intent
) {
    val appDetailsIntent = Intent(
        Settings.ACTION_APPLICATION_DETAILS_SETTINGS,
        Uri.parse("package:${context.packageName}")
    )
    val securityIntent = Intent(Settings.ACTION_SECURITY_SETTINGS)
    val launched = runCatching { launcher.launch(primaryIntent); true }.getOrDefault(false) ||
        runCatching { launcher.launch(appDetailsIntent); true }.getOrDefault(false) ||
        runCatching { launcher.launch(securityIntent); true }.getOrDefault(false)
    if (!launched) {
        Toast.makeText(
            context,
            "Open Settings -> Apps -> BLACK MESSENGER -> Install unknown apps to allow updates.",
            Toast.LENGTH_LONG
        ).show()
    }
}

private fun openExternalUrlWithToast(context: Context, url: String) {
    val lower = url.lowercase()
    if (lower.startsWith("tg://") ||
        lower.startsWith("https://t.me/") ||
        lower.startsWith("http://t.me/") ||
        lower.startsWith("https://telegram.me/") ||
        lower.startsWith("http://telegram.me/") ||
        lower.startsWith("https://telegram.dog/")
    ) {
        Toast.makeText(context, "Opening Telegram links inside BLACK MESSENGER.", Toast.LENGTH_SHORT).show()
        return
    }
    val opened = runCatching {
        context.startActivity(
            Intent(Intent.ACTION_VIEW, Uri.parse(url)).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        )
        true
    }.getOrDefault(false)
    if (!opened) {
        Toast.makeText(context, "No browser app found to open $url", Toast.LENGTH_SHORT).show()
    }
}

@Composable
private fun TelegramNavigationDrawerSheet(
    drawerTelemetry: DrawerUiState,
    hasUpdateAvailable: Boolean,
    onToggleTheme: () -> Unit,
    onHeaderClick: () -> Unit,
    onSwitchAccount: (String) -> Unit,
    onAddAccount: () -> Unit,
    onRemoveAccount: (String) -> Unit,
    onOpenSavedMessages: () -> Unit,
    onNavigate: (Any) -> Unit
) {
    val ext = LocalBlackExtendedColors.current
    var isAccountsExpanded by remember(drawerTelemetry.accounts.size) {
        mutableStateOf(drawerTelemetry.accounts.size > 1)
    }
    var accountPendingRemoval by remember { mutableStateOf<TelegramAccountSummary?>(null) }

    ModalDrawerSheet(
        modifier = Modifier.width(304.dp),
        drawerContainerColor = ext.cardSurface,
        drawerContentColor = MaterialTheme.colorScheme.onSurface
    ) {
        Column(
            modifier = Modifier
                .fillMaxHeight()
                .verticalScroll(rememberScrollState())
                .navigationBarsPadding()
        ) {
            // Classic Telegram Drawer Header with expandable Multi-Account Switcher
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .background(ext.drawerHeaderBackground)
                    .statusBarsPadding()
                    .padding(horizontal = 18.dp, vertical = 16.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.Top
                ) {
                    Box(
                        modifier = Modifier
                            .minimumInteractiveComponentSize()
                            .clickable { onHeaderClick() }
                            .testTag("drawer_profile_avatar_btn")
                    ) {
                        BlackMonogramTile(
                            name = drawerTelemetry.displayName,
                            sizeDp = 64,
                            photoPath = drawerTelemetry.profilePhotoPath
                        )
                    }
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(2.dp)
                    ) {
                        IconButton(
                            onClick = onAddAccount,
                            modifier = Modifier
                                .minimumInteractiveComponentSize()
                                .testTag("drawer_quick_add_account_btn")
                        ) {
                            Icon(
                                imageVector = Icons.Filled.PersonAdd,
                                contentDescription = "Add Telegram account",
                                tint = Color.White
                            )
                        }
                        IconButton(
                            onClick = onToggleTheme,
                            modifier = Modifier
                                .minimumInteractiveComponentSize()
                                .testTag("drawer_theme_toggle_btn")
                        ) {
                            Icon(
                                imageVector = if (ext.isDark) Icons.Filled.LightMode else Icons.Filled.DarkMode,
                                contentDescription = "Toggle night mode",
                                tint = Color.White
                            )
                        }
                    }
                }

                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .minimumInteractiveComponentSize()
                        .clickable { isAccountsExpanded = !isAccountsExpanded }
                        .testTag("drawer_accounts_toggle_btn"),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Column(
                        modifier = Modifier.weight(1f),
                        verticalArrangement = Arrangement.spacedBy(2.dp)
                    ) {
                        Text(
                            text = drawerTelemetry.displayName,
                            style = MaterialTheme.typography.titleMedium,
                            color = Color.White,
                            fontWeight = FontWeight.Bold,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                        Text(
                            text = when {
                                drawerTelemetry.accounts.size > 1 ->
                                    "${drawerTelemetry.secondaryLine} · ${drawerTelemetry.accounts.size} accounts"
                                drawerTelemetry.isTelegramReady ->
                                    "${drawerTelemetry.secondaryLine} · Tap to add account"
                                else ->
                                    drawerTelemetry.secondaryLine
                            },
                            style = MaterialTheme.typography.bodySmall,
                            color = Color.White.copy(alpha = 0.80f),
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }

                    Icon(
                        imageVector = if (isAccountsExpanded) {
                            Icons.Filled.KeyboardArrowUp
                        } else {
                            Icons.Filled.KeyboardArrowDown
                        },
                        contentDescription = if (isAccountsExpanded) {
                            "Collapse accounts"
                        } else {
                            "Switch Telegram account"
                        },
                        tint = Color.White
                    )
                }
            }

            AnimatedVisibility(visible = isAccountsExpanded) {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .background(ext.elevatedSurface.copy(alpha = 0.65f))
                ) {
                    drawerTelemetry.accounts.forEach { account ->
                        val isActive = account.accountId == drawerTelemetry.activeAccountId
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .minimumInteractiveComponentSize()
                                .testTag("drawer_account_row_${account.accountId}")
                                .clickable {
                                    isAccountsExpanded = false
                                    onSwitchAccount(account.accountId)
                                }
                                .padding(start = 18.dp, end = 6.dp, top = 8.dp, bottom = 8.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(12.dp)
                        ) {
                            Box(contentAlignment = Alignment.BottomEnd) {
                                BlackMonogramTile(
                                    name = account.displayName,
                                    sizeDp = 38,
                                    photoPath = account.profilePhotoPath
                                )
                                if (isActive) {
                                    Icon(
                                        imageVector = Icons.Filled.CheckCircle,
                                        contentDescription = "Active account",
                                        tint = ext.success,
                                        modifier = Modifier
                                            .size(16.dp)
                                            .clip(CircleShape)
                                            .background(ext.cardSurface)
                                    )
                                }
                            }

                            Column(
                                modifier = Modifier.weight(1f),
                                verticalArrangement = Arrangement.spacedBy(1.dp)
                            ) {
                                Text(
                                    text = account.displayName,
                                    style = MaterialTheme.typography.bodyMedium,
                                    fontWeight = if (isActive) FontWeight.Bold else FontWeight.Medium,
                                    color = if (isActive) ext.cyanAccent else MaterialTheme.colorScheme.onSurface,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                                Text(
                                    text = listOfNotNull(
                                        account.phoneMasked.takeIf { it.isNotBlank() },
                                        account.username?.let { "@$it" }
                                    ).joinToString(" · "),
                                    style = MaterialTheme.typography.labelSmall,
                                    color = ext.subtleText,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                            }

                            if (account.unreadCount > 0) {
                                Surface(
                                    shape = RoundedCornerShape(10.dp),
                                    color = ext.cyanAccent
                                ) {
                                    Text(
                                        text = account.unreadCount.toString(),
                                        style = MaterialTheme.typography.labelSmall,
                                        color = if (ext.isDark) Color(0xFF061018) else Color.White,
                                        fontWeight = FontWeight.Bold,
                                        modifier = Modifier.padding(horizontal = 7.dp, vertical = 2.dp)
                                    )
                                }
                            }

                            IconButton(
                                onClick = { accountPendingRemoval = account },
                                modifier = Modifier
                                    .minimumInteractiveComponentSize()
                                    .testTag("drawer_remove_account_${account.accountId}")
                            ) {
                                Icon(
                                    imageVector = Icons.AutoMirrored.Filled.Logout,
                                    contentDescription = "Sign out ${account.displayName}",
                                    tint = ext.subtleText,
                                    modifier = Modifier.size(18.dp)
                                )
                            }
                        }
                    }

                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .minimumInteractiveComponentSize()
                            .testTag("drawer_add_account_btn")
                            .clickable {
                                isAccountsExpanded = false
                                onAddAccount()
                            }
                            .padding(horizontal = 20.dp, vertical = 12.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(20.dp)
                    ) {
                        Icon(
                            imageVector = Icons.Filled.PersonAdd,
                            contentDescription = "Add Account",
                            tint = ext.cyanAccent,
                            modifier = Modifier.size(22.dp)
                        )
                        Text(
                            text = "Add Account",
                            style = MaterialTheme.typography.bodyLarge,
                            color = ext.cyanAccent,
                            fontWeight = FontWeight.SemiBold
                        )
                    }

                    HorizontalDivider(
                        thickness = 0.6.dp,
                        color = ext.divider
                    )
                }
            }

            Spacer(modifier = Modifier.height(6.dp))

            DrawerMenuRow(
                icon = Icons.Filled.Home,
                label = stringResource(R.string.nav_home),
                onClick = { onNavigate(HomeRoute) },
                testTag = "drawer_home_btn"
            )
            DrawerMenuRow(
                icon = Icons.Filled.Forum,
                label = stringResource(R.string.nav_telegram),
                badgeText = drawerTelemetry.totalUnreadCount.takeIf { it > 0 }?.toString(),
                onClick = { onNavigate(TelegramRoute) },
                testTag = "drawer_telegram_btn"
            )
            DrawerMenuRow(
                icon = Icons.Filled.Lock,
                label = stringResource(R.string.black_hub_title),
                onClick = { onNavigate(BlackRoute) },
                testTag = "drawer_black_btn"
            )
            DrawerMenuRow(
                icon = Icons.Filled.AccountCircle,
                label = "My Profile",
                onClick = { onNavigate(ProfileRoute) },
                testTag = "drawer_profile_btn"
            )
            DrawerMenuRow(
                icon = Icons.Filled.People,
                label = "Contacts",
                onClick = { onNavigate(ContactsRoute()) },
                testTag = "drawer_contacts_btn"
            )
            DrawerMenuRow(
                icon = Icons.Filled.Bookmark,
                label = "Saved Messages",
                onClick = onOpenSavedMessages,
                testTag = "drawer_saved_messages_btn"
            )
            DrawerMenuRow(
                icon = Icons.Filled.Call,
                label = "Calls",
                onClick = { onNavigate(CallsRoute) },
                testTag = "drawer_calls_btn"
            )
            DrawerMenuRow(
                icon = Icons.Filled.Movie,
                label = "BLACK VIDEO PLAYER",
                onClick = { onNavigate(VideoPlayerRoute()) },
                testTag = "drawer_video_player_btn"
            )
            DrawerMenuRow(
                icon = Icons.Filled.CloudUpload,
                label = "Transfer Queue",
                badgeText = drawerTelemetry.activeUploads.takeIf { it > 0 }?.toString(),
                onClick = { onNavigate(UploadManagerRoute) },
                testTag = "drawer_uploads_btn"
            )
            DrawerMenuRow(
                icon = Icons.Filled.CloudDone,
                label = "Cloud Vault & Sync",
                onClick = { onNavigate(CloudSyncRoute) },
                testTag = "drawer_cloud_sync_btn"
            )
            DrawerMenuRow(
                icon = Icons.Filled.Settings,
                label = "Settings",
                badgeText = if (hasUpdateAvailable) "Update" else null,
                onClick = { onNavigate(SettingsRoute) },
                testTag = "drawer_settings_btn"
            )

            HorizontalDivider(
                modifier = Modifier.padding(vertical = 8.dp),
                thickness = 0.6.dp,
                color = ext.divider
            )

            DrawerMenuRow(
                icon = Icons.Filled.Lock,
                label = "Privacy and Security",
                onClick = { onNavigate(PrivacySecurityRoute) },
                testTag = "drawer_privacy_btn"
            )
            DrawerMenuRow(
                icon = Icons.Filled.Storage,
                label = "Data and Storage",
                onClick = { onNavigate(StorageRoute) },
                testTag = "drawer_storage_btn"
            )
            DrawerMenuRow(
                icon = Icons.Filled.Notifications,
                label = "Notifications and Sounds",
                onClick = { onNavigate(NotificationSettingsRoute) },
                testTag = "drawer_notifications_btn"
            )
            DrawerMenuRow(
                icon = Icons.Filled.Info,
                label = "BLACK MESSENGER Info",
                onClick = { onNavigate(ArchitectureRoute) },
                testTag = "drawer_info_btn"
            )

            Spacer(modifier = Modifier.weight(1f, fill = false))
            Spacer(modifier = Modifier.height(16.dp))

            Text(
                text = "${stringResource(R.string.app_name)} v${BuildConfig.VERSION_NAME}\n${stringResource(R.string.brand_powered_by)}",
                style = MaterialTheme.typography.labelSmall,
                color = ext.subtleText,
                lineHeight = 16.sp,
                modifier = Modifier.padding(horizontal = 20.dp, vertical = 12.dp)
            )
        }
    }

    val pendingRemoval = accountPendingRemoval
    if (pendingRemoval != null) {
        AlertDialog(
            onDismissRequest = { accountPendingRemoval = null },
            containerColor = ext.elevatedSurface,
            title = { Text("Sign Out Account?") },
            text = {
                Text(
                    "Remove ${pendingRemoval.displayName} (${pendingRemoval.phoneMasked}) from BLACK MESSENGER? " +
                        "Other signed-in accounts remain active."
                )
            },
            confirmButton = {
                Button(
                    onClick = {
                        val id = pendingRemoval.accountId
                        accountPendingRemoval = null
                        onRemoveAccount(id)
                    },
                    colors = ButtonDefaults.buttonColors(
                        containerColor = ext.danger,
                        contentColor = Color.White
                    )
                ) {
                    Text("Sign Out")
                }
            },
            dismissButton = {
                TextButton(onClick = { accountPendingRemoval = null }) {
                    Text("Cancel", color = ext.subtleText)
                }
            }
        )
    }
}

@Composable
private fun DrawerMenuRow(
    icon: ImageVector,
    label: String,
    badgeText: String? = null,
    testTag: String,
    onClick: () -> Unit
) {
    val ext = LocalBlackExtendedColors.current
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .minimumInteractiveComponentSize()
            .testTag(testTag)
            .clickable { onClick() }
            .padding(horizontal = 20.dp, vertical = 12.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Icon(
            imageVector = icon,
            contentDescription = label,
            tint = ext.subtleText,
            modifier = Modifier.size(22.dp)
        )
        Spacer(modifier = Modifier.width(20.dp))
        Text(
            text = label,
            style = MaterialTheme.typography.bodyLarge,
            color = MaterialTheme.colorScheme.onSurface,
            fontWeight = FontWeight.Medium,
            modifier = Modifier.weight(1f),
            maxLines = 1,
            overflow = TextOverflow.Ellipsis
        )
        if (badgeText != null) {
            Surface(
                shape = RoundedCornerShape(10.dp),
                color = ext.cyanAccent
            ) {
                Text(
                    text = badgeText,
                    style = MaterialTheme.typography.labelSmall,
                    color = if (ext.isDark) Color(0xFF061018) else Color.White,
                    fontWeight = FontWeight.Bold,
                    modifier = Modifier.padding(horizontal = 8.dp, vertical = 2.dp)
                )
            }
        }
    }
}

@Composable
private fun TelegramNavigationRail(
    items: List<RailItem>,
    isSelected: (KClass<*>) -> Boolean,
    isDark: Boolean,
    onOpenMenu: () -> Unit,
    onToggleTheme: () -> Unit,
    onNavigate: (Any) -> Unit
) {
    val ext = LocalBlackExtendedColors.current
    Row(modifier = Modifier.fillMaxHeight()) {
        Column(
            modifier = Modifier
                .width(80.dp)
                .fillMaxHeight()
                .background(ext.topBarSurface)
                .statusBarsPadding()
                .navigationBarsPadding()
                .padding(vertical = 12.dp, horizontal = 8.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.SpaceBetween
        ) {
            IconButton(
                onClick = onOpenMenu,
                modifier = Modifier.minimumInteractiveComponentSize()
            ) {
                Icon(
                    imageVector = Icons.Filled.Forum,
                    contentDescription = "Menu",
                    tint = ext.cyanAccent
                )
            }

            Column(
                verticalArrangement = Arrangement.spacedBy(8.dp),
                horizontalAlignment = Alignment.CenterHorizontally
            ) {
                items.forEach { item ->
                    val selected = isSelected(item.routeClass)
                    val accent = ext.cyanAccent
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(RoundedCornerShape(14.dp))
                            .background(if (selected) accent.copy(alpha = 0.14f) else Color.Transparent)
                            .minimumInteractiveComponentSize()
                            .testTag(item.testTag)
                            .clickable { onNavigate(item.route) }
                            .padding(vertical = 8.dp, horizontal = 4.dp),
                        horizontalAlignment = Alignment.CenterHorizontally,
                        verticalArrangement = Arrangement.spacedBy(3.dp)
                    ) {
                        Box(contentAlignment = Alignment.TopEnd) {
                            if (item.useBrandMark) {
                                BlackMonolithMark(
                                    size = 22.dp,
                                    accent = if (selected) accent else ext.subtleText
                                )
                            } else {
                                Icon(
                                    imageVector = if (selected) item.selectedIcon else item.unselectedIcon,
                                    contentDescription = item.label,
                                    tint = if (selected) accent else ext.subtleText,
                                    modifier = Modifier.size(22.dp)
                                )
                            }
                            if (item.badgeCount > 0) {
                                Box(
                                    modifier = Modifier
                                        .size(8.dp)
                                        .clip(CircleShape)
                                        .background(accent)
                                )
                            }
                        }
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
        VerticalDivider(thickness = 0.6.dp, color = ext.divider)
    }
}
