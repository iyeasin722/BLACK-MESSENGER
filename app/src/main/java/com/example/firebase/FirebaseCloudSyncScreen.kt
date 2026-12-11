package com.example.firebase

import android.widget.Toast
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.automirrored.filled.Logout
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Bookmark
import androidx.compose.material.icons.filled.CloudDone
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.Extension
import androidx.compose.material.icons.filled.OpenInNew
import androidx.compose.material.icons.filled.PushPin
import androidx.compose.material.icons.outlined.PushPin
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FloatingActionButton
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Surface
import androidx.compose.material3.Tab
import androidx.compose.material3.TabRow
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import com.example.core.designsystem.BannerTone
import com.example.core.designsystem.IntegrationBanner
import com.example.ui.theme.LocalBlackExtendedColors
import com.google.firebase.Firebase
import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.auth.FirebaseUser
import com.google.firebase.auth.auth
import dagger.hilt.EntryPoint
import dagger.hilt.InstallIn
import dagger.hilt.android.EntryPointAccessors
import dagger.hilt.components.SingletonComponent
import kotlinx.coroutines.launch

@EntryPoint
@InstallIn(SingletonComponent::class)
interface CloudSyncEntryPoint {
    fun firebaseCloudRepository(): FirebaseCloudRepository
}

@Composable
fun FirebaseCloudSyncRouteScreen(
    onBack: () -> Unit,
    onOpenMiniAppUrl: (String) -> Unit
) {
    val context = LocalContext.current
    val repository = remember(context) {
        EntryPointAccessors.fromApplication(
            context.applicationContext,
            CloudSyncEntryPoint::class.java
        ).firebaseCloudRepository()
    }
    var currentUser by remember { mutableStateOf<FirebaseUser?>(Firebase.auth.currentUser) }

    DisposableEffect(Unit) {
        val listener = FirebaseAuth.AuthStateListener { auth ->
            currentUser = auth.currentUser
        }
        Firebase.auth.addAuthStateListener(listener)
        onDispose {
            Firebase.auth.removeAuthStateListener(listener)
        }
    }

    val signedInUser = currentUser
    if (signedInUser == null) {
        FirebaseGoogleAuthGate(
            onBack = onBack,
            onSignedIn = { currentUser = it }
        )
    } else {
        key(signedInUser.uid) {
            CloudSyncVaultContent(
                user = signedInUser,
                repository = repository,
                onBack = onBack,
                onOpenMiniAppUrl = onOpenMiniAppUrl
            )
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun FirebaseGoogleAuthGate(
    onBack: () -> Unit,
    onSignedIn: (FirebaseUser) -> Unit
) {
    val ext = LocalBlackExtendedColors.current
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    var isSigningIn by remember { mutableStateOf(false) }
    var errorMessage by remember { mutableStateOf<String?>(null) }

    Scaffold(
        containerColor = ext.voidBackground,
        topBar = {
            TopAppBar(
                title = { Text("Cloud Vault & Sync", fontWeight = FontWeight.Bold) },
                navigationIcon = {
                    IconButton(
                        onClick = onBack,
                        modifier = Modifier.minimumInteractiveComponentSize()
                    ) {
                        Icon(
                            imageVector = Icons.AutoMirrored.Filled.ArrowBack,
                            contentDescription = "Back"
                        )
                    }
                },
                colors = TopAppBarDefaults.topAppBarColors(
                    containerColor = ext.topBarSurface,
                    titleContentColor = MaterialTheme.colorScheme.onSurface
                )
            )
        }
    ) { innerPadding ->
        Box(
            modifier = Modifier
                .fillMaxSize()
                .padding(innerPadding)
                .padding(20.dp),
            contentAlignment = Alignment.Center
        ) {
            Surface(
                modifier = Modifier
                    .fillMaxWidth()
                    .widthIn(max = 460.dp),
                shape = RoundedCornerShape(24.dp),
                color = ext.cardSurface,
                border = BorderStroke(0.9.dp, ext.cardBorder)
            ) {
                Column(
                    modifier = Modifier.padding(24.dp),
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.spacedBy(14.dp)
                ) {
                    Box(
                        modifier = Modifier
                            .size(64.dp)
                            .clip(CircleShape)
                            .background(ext.cyanAccent.copy(alpha = 0.14f)),
                        contentAlignment = Alignment.Center
                    ) {
                        Icon(
                            imageVector = Icons.Filled.CloudDone,
                            contentDescription = "Firebase Cloud Sync",
                            tint = ext.cyanAccent,
                            modifier = Modifier.size(32.dp)
                        )
                    }
                    Text(
                        text = "Sign In with Google for Cloud Vault",
                        style = MaterialTheme.typography.titleLarge,
                        fontWeight = FontWeight.Bold,
                        color = MaterialTheme.colorScheme.onSurface
                    )
                    Text(
                        text = "Sync your encrypted notes, saved Telegram links, and pinned Mini Apps privately to Firebase Firestore using your Google account.",
                        style = MaterialTheme.typography.bodyMedium,
                        color = ext.subtleText
                    )

                    if (errorMessage != null) {
                        IntegrationBanner(
                            title = "Sign-In Notice",
                            body = errorMessage.orEmpty(),
                            tone = BannerTone.WARNING,
                            onDismiss = { errorMessage = null }
                        )
                    }

                    Button(
                        onClick = {
                            if (isSigningIn) return@Button
                            isSigningIn = true
                            errorMessage = null
                            scope.launch {
                                when (val res = FirebaseCredentialAuth.signInWithGoogle(context)) {
                                    is GoogleAuthAttemptResult.Success -> onSignedIn(res.user)
                                    GoogleAuthAttemptResult.Cancelled -> Unit
                                    is GoogleAuthAttemptResult.Failure -> errorMessage = res.message
                                }
                                isSigningIn = false
                            }
                        },
                        enabled = !isSigningIn,
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(50.dp)
                            .testTag("firebase_google_signin_btn"),
                        shape = RoundedCornerShape(14.dp),
                        colors = ButtonDefaults.buttonColors(
                            containerColor = ext.cyanAccent,
                            contentColor = if (ext.isDark) Color(0xFF061018) else Color.White
                        )
                    ) {
                        if (isSigningIn) {
                            CircularProgressIndicator(
                                modifier = Modifier.size(20.dp),
                                strokeWidth = 2.dp,
                                color = if (ext.isDark) Color(0xFF061018) else Color.White
                            )
                            Spacer(modifier = Modifier.width(10.dp))
                        }
                        Text(
                            text = if (isSigningIn) "Connecting Google Account..." else "Continue with Google",
                            fontWeight = FontWeight.Bold
                        )
                    }
                }
            }
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun CloudSyncVaultContent(
    user: FirebaseUser,
    repository: FirebaseCloudRepository,
    onBack: () -> Unit,
    onOpenMiniAppUrl: (String) -> Unit
) {
    val ext = LocalBlackExtendedColors.current
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val vm: FirebaseCloudSyncViewModel = viewModel(
        key = user.uid,
        factory = FirebaseCloudSyncViewModel.provideFactory(user.uid, repository)
    )
    val bookmarksState by vm.bookmarksState.collectAsStateWithLifecycle()
    val miniAppsState by vm.miniAppsState.collectAsStateWithLifecycle()
    val actionError by vm.actionError.collectAsStateWithLifecycle()

    var selectedTab by remember { mutableIntStateOf(0) }
    var showAddBookmarkDialog by remember { mutableStateOf(false) }
    var showPinAppDialog by remember { mutableStateOf(false) }

    Scaffold(
        containerColor = ext.voidBackground,
        topBar = {
            TopAppBar(
                title = {
                    Column {
                        Text(
                            text = "Cloud Vault & Mini Apps",
                            fontWeight = FontWeight.Bold,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                        Text(
                            text = user.email ?: user.displayName ?: "Google Synced",
                            style = MaterialTheme.typography.labelSmall,
                            color = ext.cyanAccent,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                },
                navigationIcon = {
                    IconButton(
                        onClick = onBack,
                        modifier = Modifier.minimumInteractiveComponentSize()
                    ) {
                        Icon(
                            imageVector = Icons.AutoMirrored.Filled.ArrowBack,
                            contentDescription = "Back"
                        )
                    }
                },
                actions = {
                    IconButton(
                        onClick = {
                            scope.launch {
                                FirebaseCredentialAuth.signOut(context)
                            }
                        },
                        modifier = Modifier
                            .minimumInteractiveComponentSize()
                            .testTag("firebase_signout_btn")
                    ) {
                        Icon(
                            imageVector = Icons.AutoMirrored.Filled.Logout,
                            contentDescription = "Sign out Google Cloud Sync",
                            tint = ext.danger
                        )
                    }
                },
                colors = TopAppBarDefaults.topAppBarColors(
                    containerColor = ext.topBarSurface,
                    titleContentColor = MaterialTheme.colorScheme.onSurface
                )
            )
        },
        floatingActionButton = {
            FloatingActionButton(
                onClick = {
                    if (selectedTab == 0) showAddBookmarkDialog = true else showPinAppDialog = true
                },
                containerColor = ext.cyanAccent,
                contentColor = if (ext.isDark) Color(0xFF061018) else Color.White,
                modifier = Modifier
                    .navigationBarsPadding()
                    .testTag("cloud_vault_add_fab")
            ) {
                Icon(
                    imageVector = Icons.Filled.Add,
                    contentDescription = if (selectedTab == 0) "Add Cloud Bookmark" else "Pin Mini App"
                )
            }
        }
    ) { innerPadding ->
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(innerPadding)
                .widthIn(max = 840.dp)
        ) {
            if (actionError != null) {
                Box(modifier = Modifier.padding(horizontal = 14.dp, vertical = 6.dp)) {
                    IntegrationBanner(
                        title = "Cloud Sync Error",
                        body = actionError.orEmpty(),
                        tone = BannerTone.WARNING,
                        onDismiss = vm::clearActionError
                    )
                }
            }

            TabRow(
                selectedTabIndex = selectedTab,
                containerColor = ext.topBarSurface,
                contentColor = ext.cyanAccent
            ) {
                Tab(
                    selected = selectedTab == 0,
                    onClick = { selectedTab = 0 },
                    text = { Text("Saved Bookmarks") },
                    icon = { Icon(Icons.Filled.Bookmark, contentDescription = null, modifier = Modifier.size(18.dp)) }
                )
                Tab(
                    selected = selectedTab == 1,
                    onClick = { selectedTab = 1 },
                    text = { Text("Pinned Mini Apps") },
                    icon = { Icon(Icons.Filled.Extension, contentDescription = null, modifier = Modifier.size(18.dp)) }
                )
            }

            when (selectedTab) {
                0 -> BookmarksTabContent(
                    state = bookmarksState,
                    onTogglePin = vm::toggleBookmarkPinned,
                    onDelete = vm::deleteBookmark,
                    onOpenLink = { url ->
                        if (url.contains("t.me", ignoreCase = true)) {
                            onOpenMiniAppUrl(url)
                        } else {
                            Toast.makeText(context, "Saved link: $url", Toast.LENGTH_SHORT).show()
                        }
                    }
                )
                else -> PinnedMiniAppsTabContent(
                    state = miniAppsState,
                    onOpenApp = { app -> onOpenMiniAppUrl(app.launchUrl) },
                    onDelete = vm::deleteMiniApp
                )
            }
        }
    }

    if (showAddBookmarkDialog) {
        AddBookmarkDialog(
            onDismiss = { showAddBookmarkDialog = false },
            onSave = { title, note, link, category, pinned ->
                vm.addBookmark(title, note, link, category, pinned)
                showAddBookmarkDialog = false
            }
        )
    }

    if (showPinAppDialog) {
        PinMiniAppDialog(
            onDismiss = { showPinAppDialog = false },
            onSave = { bot, title, startParam ->
                vm.pinMiniApp(bot, title, startParam)
                showPinAppDialog = false
            }
        )
    }
}

@Composable
private fun BookmarksTabContent(
    state: CloudCollectionState<CloudBookmark>,
    onTogglePin: (CloudBookmark) -> Unit,
    onDelete: (String) -> Unit,
    onOpenLink: (String) -> Unit
) {
    val ext = LocalBlackExtendedColors.current
    when (state) {
        CloudCollectionState.Loading -> Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
            CircularProgressIndicator(color = ext.cyanAccent)
        }
        is CloudCollectionState.Error -> Box(Modifier.fillMaxSize().padding(20.dp), contentAlignment = Alignment.Center) {
            Text(state.message, color = ext.danger)
        }
        is CloudCollectionState.Success -> {
            if (state.items.isEmpty()) {
                Box(Modifier.fillMaxSize().padding(24.dp), contentAlignment = Alignment.Center) {
                    Text(
                        text = "No cloud bookmarks yet. Tap + to store notes or t.me links across devices.",
                        color = ext.subtleText
                    )
                }
            } else {
                LazyColumn(
                    modifier = Modifier.fillMaxSize(),
                    contentPadding = PaddingValues(14.dp),
                    verticalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    items(state.items, key = { it.id }) { item ->
                        Surface(
                            modifier = Modifier.fillMaxWidth(),
                            shape = RoundedCornerShape(16.dp),
                            color = ext.cardSurface,
                            border = BorderStroke(0.8.dp, ext.cardBorder)
                        ) {
                            Column(
                                modifier = Modifier.padding(14.dp),
                                verticalArrangement = Arrangement.spacedBy(6.dp)
                            ) {
                                Row(verticalAlignment = Alignment.CenterVertically) {
                                    Text(
                                        text = item.category,
                                        style = MaterialTheme.typography.labelSmall,
                                        color = ext.cyanAccent,
                                        fontWeight = FontWeight.Bold,
                                        modifier = Modifier
                                            .clip(RoundedCornerShape(8.dp))
                                            .background(ext.cyanAccent.copy(alpha = 0.14f))
                                            .padding(horizontal = 8.dp, vertical = 3.dp)
                                    )
                                    Spacer(Modifier.weight(1f))
                                    IconButton(
                                        onClick = { onTogglePin(item) },
                                        modifier = Modifier.minimumInteractiveComponentSize()
                                    ) {
                                        Icon(
                                            imageVector = if (item.pinned) Icons.Filled.PushPin else Icons.Outlined.PushPin,
                                            contentDescription = "Pin bookmark",
                                            tint = if (item.pinned) ext.cyanAccent else ext.subtleText
                                        )
                                    }
                                    IconButton(
                                        onClick = { onDelete(item.id) },
                                        modifier = Modifier.minimumInteractiveComponentSize()
                                    ) {
                                        Icon(
                                            imageVector = Icons.Filled.Delete,
                                            contentDescription = "Delete bookmark",
                                            tint = ext.danger
                                        )
                                    }
                                }
                                Text(
                                    text = item.title,
                                    style = MaterialTheme.typography.titleMedium,
                                    fontWeight = FontWeight.SemiBold,
                                    color = MaterialTheme.colorScheme.onSurface
                                )
                                item.note?.takeIf { it.isNotBlank() }?.let { note ->
                                    Text(
                                        text = note,
                                        style = MaterialTheme.typography.bodySmall,
                                        color = ext.subtleText
                                    )
                                }
                                item.link?.takeIf { it.isNotBlank() }?.let { link ->
                                    Row(
                                        modifier = Modifier
                                            .clip(RoundedCornerShape(8.dp))
                                            .clickable { onOpenLink(link) }
                                            .padding(vertical = 4.dp),
                                        verticalAlignment = Alignment.CenterVertically,
                                        horizontalArrangement = Arrangement.spacedBy(6.dp)
                                    ) {
                                        Icon(
                                            imageVector = Icons.Filled.OpenInNew,
                                            contentDescription = "Open link",
                                            tint = ext.cyanAccent,
                                            modifier = Modifier.size(16.dp)
                                        )
                                        Text(
                                            text = link,
                                            style = MaterialTheme.typography.labelMedium,
                                            color = ext.cyanAccent,
                                            maxLines = 1,
                                            overflow = TextOverflow.Ellipsis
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

@Composable
private fun PinnedMiniAppsTabContent(
    state: CloudCollectionState<PinnedMiniApp>,
    onOpenApp: (PinnedMiniApp) -> Unit,
    onDelete: (String) -> Unit
) {
    val ext = LocalBlackExtendedColors.current
    when (state) {
        CloudCollectionState.Loading -> Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
            CircularProgressIndicator(color = ext.cyanAccent)
        }
        is CloudCollectionState.Error -> Box(Modifier.fillMaxSize().padding(20.dp), contentAlignment = Alignment.Center) {
            Text(state.message, color = ext.danger)
        }
        is CloudCollectionState.Success -> {
            if (state.items.isEmpty()) {
                Box(Modifier.fillMaxSize().padding(24.dp), contentAlignment = Alignment.Center) {
                    Text(
                        text = "No pinned Telegram Mini Apps yet. Tap + to pin any @bot Mini App shortcut to the cloud.",
                        color = ext.subtleText
                    )
                }
            } else {
                LazyColumn(
                    modifier = Modifier.fillMaxSize(),
                    contentPadding = PaddingValues(14.dp),
                    verticalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    items(state.items, key = { it.id }) { app ->
                        Surface(
                            modifier = Modifier.fillMaxWidth(),
                            shape = RoundedCornerShape(16.dp),
                            color = ext.cardSurface,
                            border = BorderStroke(0.8.dp, ext.cardBorder)
                        ) {
                            Row(
                                modifier = Modifier.padding(14.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(12.dp)
                            ) {
                                Box(
                                    modifier = Modifier
                                        .size(44.dp)
                                        .clip(CircleShape)
                                        .background(ext.cyanAccent.copy(alpha = 0.14f)),
                                    contentAlignment = Alignment.Center
                                ) {
                                    Icon(
                                        imageVector = Icons.Filled.Extension,
                                        contentDescription = app.title,
                                        tint = ext.cyanAccent
                                    )
                                }
                                Column(modifier = Modifier.weight(1f)) {
                                    Text(
                                        text = app.title,
                                        style = MaterialTheme.typography.titleMedium,
                                        fontWeight = FontWeight.SemiBold,
                                        color = MaterialTheme.colorScheme.onSurface
                                    )
                                    Text(
                                        text = "@${app.botUsername}" + (app.startParam?.let { " · ?startapp=$it" } ?: ""),
                                        style = MaterialTheme.typography.bodySmall,
                                        color = ext.subtleText,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis
                                    )
                                }
                                OutlinedButton(onClick = { onOpenApp(app) }) {
                                    Text("Open")
                                }
                                IconButton(
                                    onClick = { onDelete(app.id) },
                                    modifier = Modifier.minimumInteractiveComponentSize()
                                ) {
                                    Icon(
                                        imageVector = Icons.Filled.Delete,
                                        contentDescription = "Remove pinned Mini App",
                                        tint = ext.danger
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

@Composable
private fun AddBookmarkDialog(
    onDismiss: () -> Unit,
    onSave: (String, String?, String?, String, Boolean) -> Unit
) {
    val ext = LocalBlackExtendedColors.current
    var title by remember { mutableStateOf("") }
    var note by remember { mutableStateOf("") }
    var link by remember { mutableStateOf("") }
    var category by remember { mutableStateOf("Note") }
    var pinned by remember { mutableStateOf(false) }

    AlertDialog(
        onDismissRequest = onDismiss,
        containerColor = ext.elevatedSurface,
        title = { Text("New Cloud Bookmark") },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                OutlinedTextField(
                    value = title,
                    onValueChange = { title = it },
                    label = { Text("Title") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
                OutlinedTextField(
                    value = note,
                    onValueChange = { note = it },
                    label = { Text("Note (Optional)") },
                    maxLines = 3,
                    modifier = Modifier.fillMaxWidth()
                )
                OutlinedTextField(
                    value = link,
                    onValueChange = { link = it },
                    label = { Text("t.me or https:// link (Optional)") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
                Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    listOf("Note", "Link", "Channel", "Contact").forEach { cat ->
                        FilterChip(
                            selected = category == cat,
                            onClick = { category = cat },
                            label = { Text(cat) }
                        )
                    }
                }
                FilterChip(
                    selected = pinned,
                    onClick = { pinned = !pinned },
                    label = { Text(if (pinned) "Pinned" else "Pin to top") }
                )
            }
        },
        confirmButton = {
            Button(
                onClick = { onSave(title, note, link, category, pinned) },
                enabled = title.trim().isNotEmpty(),
                colors = ButtonDefaults.buttonColors(containerColor = ext.cyanAccent)
            ) {
                Text("Save")
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) { Text("Cancel", color = ext.subtleText) }
        }
    )
}

@Composable
private fun PinMiniAppDialog(
    onDismiss: () -> Unit,
    onSave: (String, String, String?) -> Unit
) {
    val ext = LocalBlackExtendedColors.current
    var botUsername by remember { mutableStateOf("") }
    var title by remember { mutableStateOf("") }
    var startParam by remember { mutableStateOf("") }

    AlertDialog(
        onDismissRequest = onDismiss,
        containerColor = ext.elevatedSurface,
        title = { Text("Pin Telegram Mini App") },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                OutlinedTextField(
                    value = botUsername,
                    onValueChange = { botUsername = it },
                    label = { Text("Bot Username (e.g. wallet)") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
                OutlinedTextField(
                    value = title,
                    onValueChange = { title = it },
                    label = { Text("Display Title") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
                OutlinedTextField(
                    value = startParam,
                    onValueChange = { startParam = it },
                    label = { Text("Start Param ?startapp= (Optional)") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
            }
        },
        confirmButton = {
            Button(
                onClick = { onSave(botUsername, title, startParam.takeIf { it.isNotBlank() }) },
                enabled = botUsername.trim().removePrefix("@").isNotEmpty(),
                colors = ButtonDefaults.buttonColors(containerColor = ext.cyanAccent)
            ) {
                Text("Pin to Cloud")
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) { Text("Cancel", color = ext.subtleText) }
        }
    )
}
