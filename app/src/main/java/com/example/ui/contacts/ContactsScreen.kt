package com.example.ui.contacts

import android.Manifest
import android.content.Context
import android.content.pm.PackageManager
import android.provider.ContactsContract
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.Chat
import androidx.compose.material.icons.filled.Block
import androidx.compose.material.icons.filled.Call
import androidx.compose.material.icons.filled.MoreVert
import androidx.compose.material.icons.filled.Search
import androidx.compose.material.icons.filled.Videocam
import androidx.compose.material.icons.outlined.Contacts
import androidx.compose.material.icons.outlined.Key
import androidx.compose.material.icons.outlined.PersonAdd
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import androidx.core.content.ContextCompat
import androidx.hilt.lifecycle.viewmodel.compose.hiltViewModel
import androidx.lifecycle.ViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewModelScope
import com.example.R
import com.example.call.model.BlackPeerUserDto
import com.example.call.model.CallType
import com.example.core.data.local.BlockedUserEntity
import com.example.core.data.local.ModerationDao
import com.example.core.designsystem.BannerTone
import com.example.core.designsystem.BlackMastheadBar
import com.example.core.designsystem.BlackMonogramTile
import com.example.core.designsystem.HonestStatusChip
import com.example.core.designsystem.IntegrationBanner
import com.example.core.designsystem.SectionHeader
import com.example.core.designsystem.SystemModeBadge
import com.example.core.model.ChatSummary
import com.example.core.model.ChatType
import com.example.core.model.ContactProfile
import com.example.core.model.SystemMode
import com.example.core.model.ThemePreference
import com.example.data.black.BlackRepository
import com.example.tdlib.TdLibAuthState
import com.example.tdlib.TdLibContact
import com.example.tdlib.TelegramRepository
import com.example.ui.theme.BlackMessengerTheme
import com.example.ui.theme.LocalBlackExtendedColors
import dagger.hilt.android.lifecycle.HiltViewModel
import dagger.hilt.android.qualifiers.ApplicationContext
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import javax.inject.Inject

data class ContactsUiState(
    val searchQuery: String = "",
    val selectedModeFilter: SystemMode? = null,
    val showDemoContacts: Boolean = true,
    val hasDevicePermission: Boolean = false,
    val isTelegramSignedIn: Boolean = false,
    val contacts: List<ContactProfile> = emptyList(),
    val blockedUsers: List<BlockedUserEntity> = emptyList(),
    val statusBanner: String? = null
)

@HiltViewModel
class ContactsViewModel @Inject constructor(
    @ApplicationContext private val context: Context,
    private val moderationDao: ModerationDao,
    private val telegramRepository: TelegramRepository,
    private val blackRepository: BlackRepository
) : ViewModel() {

    private val searchQuery = MutableStateFlow("")
    private val selectedMode = MutableStateFlow<SystemMode?>(null)
    private val showDemo = MutableStateFlow(true)
    private val deviceContacts = MutableStateFlow<List<ContactProfile>>(emptyList())
    private val remoteTelegramMatches = MutableStateFlow<List<TdLibContact>>(emptyList())
    private val remoteBlackPeers = MutableStateFlow<List<BlackPeerUserDto>>(emptyList())
    private val statusBanner = MutableStateFlow<String?>(null)
    private val hasPermission = MutableStateFlow(checkContactsPermission())

    val uiState: StateFlow<ContactsUiState> = combine<Any?, ContactsUiState>(
        searchQuery,
        selectedMode,
        showDemo,
        hasPermission,
        deviceContacts,
        telegramRepository.contacts,
        remoteTelegramMatches,
        remoteBlackPeers,
        telegramRepository.authState,
        moderationDao.observeBlockedUsers(),
        statusBanner
    ) { values ->
        val query = values[0] as String
        val modeFilter = values[1] as SystemMode?
        val includeDemo = values[2] as Boolean
        val permitted = values[3] as Boolean
        @Suppress("UNCHECKED_CAST")
        val localDevice = values[4] as List<ContactProfile>
        @Suppress("UNCHECKED_CAST")
        val tdContacts = values[5] as List<TdLibContact>
        @Suppress("UNCHECKED_CAST")
        val tdSearchMatches = values[6] as List<TdLibContact>
        @Suppress("UNCHECKED_CAST")
        val blackPeers = values[7] as List<BlackPeerUserDto>
        val tdAuth = values[8] as TdLibAuthState
        @Suppress("UNCHECKED_CAST")
        val blocked = values[9] as List<BlockedUserEntity>
        val banner = values[10] as String?

        val blockedIds = blocked.map { it.compositeUserId }.toSet()
        val liveTelegram = (if (query.isBlank()) tdContacts else (tdContacts + tdSearchMatches).distinctBy { it.userId })
            .map { it.toContactProfile() }
        val liveBlack = blackPeers.map { peer ->
            ContactProfile(
                id = peer.id,
                mode = SystemMode.BLACK,
                displayName = peer.displayName,
                usernameOrPhone = "@${peer.username}",
                statusNote = "BLACK Server peer · WebRTC Voice & Video ready",
                isBlocked = false,
                isPreviewData = false,
                isDeviceContact = false
            )
        }

        val allContacts = buildList {
            addAll(liveBlack)
            addAll(liveTelegram)
            addAll(localDevice)
            if (includeDemo) {
                addAll(sampleDemoContacts())
            }
        }.map { contact ->
            val composite = "${contact.mode.name}:${contact.id}"
            contact.copy(isBlocked = composite in blockedIds)
        }.filter { contact ->
            val matchesMode = modeFilter == null || contact.mode == modeFilter
            val matchesQuery = query.isBlank() ||
                contact.displayName.contains(query, ignoreCase = true) ||
                contact.usernameOrPhone.contains(query, ignoreCase = true) ||
                contact.statusNote.contains(query, ignoreCase = true)
            matchesMode && matchesQuery
        }

        ContactsUiState(
            searchQuery = query,
            selectedModeFilter = modeFilter,
            showDemoContacts = includeDemo,
            hasDevicePermission = permitted,
            isTelegramSignedIn = tdAuth is TdLibAuthState.Ready,
            contacts = allContacts,
            blockedUsers = blocked,
            statusBanner = banner
        )
    }.stateIn(
        scope = viewModelScope,
        started = SharingStarted.WhileSubscribed(5_000),
        initialValue = ContactsUiState(hasDevicePermission = checkContactsPermission())
    )

    init {
        if (hasPermission.value) {
            loadDeviceContacts()
        }
        viewModelScope.launch {
            if (telegramRepository.authState.value is TdLibAuthState.Ready) {
                telegramRepository.loadContacts()
            }
        }
        loadBlackPeers("")
    }

    private fun loadBlackPeers(query: String) {
        viewModelScope.launch {
            if (blackRepository.getCurrentSession() != null) {
                blackRepository.searchPeers(query).onSuccess { peers ->
                    remoteBlackPeers.value = peers
                }
            }
        }
    }

    fun updateSearchQuery(query: String) {
        searchQuery.value = query
        loadBlackPeers(query)
        if (query.trim().length >= 2 && telegramRepository.authState.value is TdLibAuthState.Ready) {
            viewModelScope.launch {
                remoteTelegramMatches.value = telegramRepository.searchContacts(query)
            }
        } else if (query.isBlank()) {
            remoteTelegramMatches.value = emptyList()
        }
    }

    fun openContactChat(contact: ContactProfile, onChatReady: (ChatSummary) -> Unit) {
        if (!contact.isPreviewData && !contact.isDeviceContact && contact.mode == SystemMode.TELEGRAM) {
            val userId = contact.id.toLongOrNull()
            if (userId != null) {
                viewModelScope.launch {
                    statusBanner.value = null
                    val res = telegramRepository.openOrCreatePrivateChat(userId)
                    res.onSuccess { tdChat ->
                        onChatReady(tdChat.toChatSummary())
                    }.onFailure { err ->
                        statusBanner.value = err.message ?: "Unable to open Telegram private chat."
                    }
                }
                return
            }
        }
        onChatReady(
            ChatSummary(
                id = contact.id,
                mode = contact.mode,
                title = contact.displayName,
                handleOrSubtitle = contact.usernameOrPhone,
                chatType = ChatType.PRIVATE,
                lastMessagePreview = contact.statusNote,
                timestampLabel = if (contact.isPreviewData) "DEMO" else "CONTACT",
                isPreviewData = contact.isPreviewData || contact.isDeviceContact
            )
        )
    }

    fun selectModeFilter(mode: SystemMode?) {
        selectedMode.value = mode
    }

    fun toggleDemoContacts(enabled: Boolean) {
        showDemo.value = enabled
    }

    fun onPermissionResult(granted: Boolean) {
        hasPermission.value = granted
        if (granted) {
            loadDeviceContacts()
        }
    }

    fun loadDeviceContacts() {
        if (!checkContactsPermission()) return
        viewModelScope.launch {
            val loaded = withContext(Dispatchers.IO) {
                readLocalPhoneContacts()
            }
            deviceContacts.value = loaded
        }
    }

    fun blockContact(contact: ContactProfile) {
        viewModelScope.launch {
            moderationDao.blockUser(
                BlockedUserEntity(
                    compositeUserId = "${contact.mode.name}:${contact.id}",
                    mode = contact.mode.name,
                    userId = contact.id,
                    displayName = contact.displayName,
                    reason = "Blocked from BLACK Connect directory",
                    blockedAtEpochMs = System.currentTimeMillis()
                )
            )
        }
    }

    fun unblock(compositeUserId: String) {
        viewModelScope.launch {
            moderationDao.unblockUser(compositeUserId)
        }
    }

    private fun checkContactsPermission(): Boolean {
        return ContextCompat.checkSelfPermission(
            context,
            Manifest.permission.READ_CONTACTS
        ) == PackageManager.PERMISSION_GRANTED
    }

    private fun readLocalPhoneContacts(): List<ContactProfile> {
        val list = mutableListOf<ContactProfile>()
        val seenNumbers = mutableSetOf<String>()
        runCatching {
            val projection = arrayOf(
                ContactsContract.CommonDataKinds.Phone.CONTACT_ID,
                ContactsContract.CommonDataKinds.Phone.DISPLAY_NAME,
                ContactsContract.CommonDataKinds.Phone.NUMBER
            )
            context.contentResolver.query(
                ContactsContract.CommonDataKinds.Phone.CONTENT_URI,
                projection,
                null,
                null,
                "${ContactsContract.CommonDataKinds.Phone.DISPLAY_NAME} ASC"
            )?.use { cursor ->
                val idIdx = cursor.getColumnIndex(ContactsContract.CommonDataKinds.Phone.CONTACT_ID)
                val nameIdx = cursor.getColumnIndex(ContactsContract.CommonDataKinds.Phone.DISPLAY_NAME)
                val numIdx = cursor.getColumnIndex(ContactsContract.CommonDataKinds.Phone.NUMBER)
                while (cursor.moveToNext() && list.size < 40) {
                    val id = if (idIdx >= 0) cursor.getString(idIdx) ?: continue else continue
                    val name = if (nameIdx >= 0) cursor.getString(nameIdx) ?: "Device Contact" else "Device Contact"
                    val phone = if (numIdx >= 0) cursor.getString(numIdx)?.trim() ?: "" else ""
                    if (phone.isNotBlank() && seenNumbers.add(phone)) {
                        list.add(
                            ContactProfile(
                                id = "dev_$id",
                                mode = SystemMode.TELEGRAM,
                                displayName = name,
                                usernameOrPhone = phone,
                                statusNote = "Local device contact (read on-device only; never uploaded automatically)",
                                isBlocked = false,
                                isPreviewData = false,
                                isDeviceContact = true
                            )
                        )
                    }
                }
            }
        }
        return list
    }

    companion object {
        fun sampleDemoContacts(): List<ContactProfile> = listOf(
            ContactProfile(
                id = "demo_yeasin",
                mode = SystemMode.BLACK,
                displayName = "Yeasin Ali [DEMO]",
                usernameOrPhone = "@yeasin_ali",
                statusNote = "BLACK Core Architect · Powered by Yeasin XYZ",
                isPreviewData = true
            ),
            ContactProfile(
                id = "demo_sara",
                mode = SystemMode.BLACK,
                displayName = "Sara Ahmed [DEMO]",
                usernameOrPhone = "@sara_sec",
                statusNote = "Keystore & backend security reviewer",
                isPreviewData = true
            ),
            ContactProfile(
                id = "demo_rafi",
                mode = SystemMode.TELEGRAM,
                displayName = "Rafi Hasan [DEMO]",
                usernameOrPhone = "@rafi_tdlib",
                statusNote = "Telegram MTProto tester",
                isPreviewData = true
            )
        )
    }
}

@Composable
fun ContactsScreen(
    onOpenTelegramAuth: () -> Unit,
    onOpenBlackAuth: () -> Unit,
    onStartChat: (ChatSummary) -> Unit,
    onStartBlackCall: (peerUserId: String?, peerUsername: String?, displayName: String, CallType) -> Unit = { _, _, _, _ -> },
    viewModel: ContactsViewModel = hiltViewModel()
) {
    val state by viewModel.uiState.collectAsStateWithLifecycle()
    val context = LocalContext.current
    var pendingCallLaunch by remember { mutableStateOf<Pair<ContactProfile, CallType>?>(null) }
    var callPermissionNotice by remember { mutableStateOf<String?>(null) }

    val permissionLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.RequestPermission()
    ) { granted ->
        viewModel.onPermissionResult(granted)
    }

    val callPermissionLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.RequestMultiplePermissions()
    ) { results ->
        val pending = pendingCallLaunch
        pendingCallLaunch = null
        val micOk = results[Manifest.permission.RECORD_AUDIO] == true ||
            ContextCompat.checkSelfPermission(context, Manifest.permission.RECORD_AUDIO) == PackageManager.PERMISSION_GRANTED
        val camOk = results[Manifest.permission.CAMERA] == true ||
            ContextCompat.checkSelfPermission(context, Manifest.permission.CAMERA) == PackageManager.PERMISSION_GRANTED
        if (pending != null) {
            val (contact, callType) = pending
            when {
                !micOk -> callPermissionNotice = "Microphone permission is required to call ${contact.displayName}."
                callType == CallType.VIDEO && !camOk -> callPermissionNotice = "Camera permission is required for video calls."
                else -> {
                    callPermissionNotice = null
                    onStartBlackCall(
                        contact.id,
                        contact.usernameOrPhone.removePrefix("@"),
                        contact.displayName,
                        callType
                    )
                }
            }
        }
    }

    fun requestAndCallContact(contact: ContactProfile, callType: CallType) {
        val micOk = ContextCompat.checkSelfPermission(context, Manifest.permission.RECORD_AUDIO) == PackageManager.PERMISSION_GRANTED
        val camOk = ContextCompat.checkSelfPermission(context, Manifest.permission.CAMERA) == PackageManager.PERMISSION_GRANTED
        if (micOk && (callType != CallType.VIDEO || camOk)) {
            callPermissionNotice = null
            onStartBlackCall(
                contact.id,
                contact.usernameOrPhone.removePrefix("@"),
                contact.displayName,
                callType
            )
        } else {
            pendingCallLaunch = contact to callType
            val perms = if (callType == CallType.VIDEO) {
                arrayOf(Manifest.permission.RECORD_AUDIO, Manifest.permission.CAMERA)
            } else {
                arrayOf(Manifest.permission.RECORD_AUDIO)
            }
            callPermissionLauncher.launch(perms)
        }
    }

    ContactsContent(
        state = state.copy(statusBanner = callPermissionNotice ?: state.statusBanner),
        onSearchQueryChange = viewModel::updateSearchQuery,
        onSelectModeFilter = viewModel::selectModeFilter,
        onToggleDemoContacts = viewModel::toggleDemoContacts,
        onRequestContactsPermission = {
            val alreadyGranted = ContextCompat.checkSelfPermission(
                context,
                Manifest.permission.READ_CONTACTS
            ) == PackageManager.PERMISSION_GRANTED
            if (alreadyGranted) {
                viewModel.onPermissionResult(true)
            } else {
                permissionLauncher.launch(Manifest.permission.READ_CONTACTS)
            }
        },
        onOpenTelegramAuth = onOpenTelegramAuth,
        onOpenBlackAuth = onOpenBlackAuth,
        onStartContactChat = { contact -> viewModel.openContactChat(contact, onStartChat) },
        onCallContact = { contact, callType -> requestAndCallContact(contact, callType) },
        onBlockContact = viewModel::blockContact,
        onUnblockUser = viewModel::unblock
    )
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun ContactsContent(
    state: ContactsUiState,
    onSearchQueryChange: (String) -> Unit,
    onSelectModeFilter: (SystemMode?) -> Unit,
    onToggleDemoContacts: (Boolean) -> Unit,
    onRequestContactsPermission: () -> Unit,
    onOpenTelegramAuth: () -> Unit,
    onOpenBlackAuth: () -> Unit,
    onStartContactChat: (ContactProfile) -> Unit,
    onCallContact: (ContactProfile, CallType) -> Unit = { _, _ -> },
    onBlockContact: (ContactProfile) -> Unit,
    onUnblockUser: (String) -> Unit
) {
    val ext = LocalBlackExtendedColors.current
    var selectedContact by remember { mutableStateOf<ContactProfile?>(null) }
    var showPermissionExplanationDialog by remember { mutableStateOf(false) }
    var isSearchActive by remember { mutableStateOf(false) }
    var menuExpanded by remember { mutableStateOf(false) }

    val filterTabs: List<Triple<String, SystemMode?, String>> = listOf(
        Triple("All Entities", null, "contacts_filter_all"),
        Triple("Telegram", SystemMode.TELEGRAM, "contacts_filter_telegram"),
        Triple("BLACK", SystemMode.BLACK, "contacts_filter_black")
    )

    Scaffold(
        containerColor = ext.voidBackground,
        topBar = {
            BlackMastheadBar(
                title = "BLACK CONNECT",
                subtitle = "${state.contacts.size} ENTITIES · ${state.blockedUsers.size} BLOCKED",
                isSearchActive = isSearchActive,
                searchQuery = state.searchQuery,
                searchPlaceholder = "Discover @username, phone or identity...",
                searchTestTag = "contacts_search_input",
                onSearchQueryChange = onSearchQueryChange,
                onCloseSearch = {
                    isSearchActive = false
                    onSearchQueryChange("")
                },
                actions = {
                    IconButton(
                        onClick = { isSearchActive = true },
                        modifier = Modifier.minimumInteractiveComponentSize()
                    ) {
                        Icon(Icons.Filled.Search, contentDescription = "Search directory", tint = ext.cyanAccent)
                    }
                    Box {
                        IconButton(
                            onClick = { menuExpanded = true },
                            modifier = Modifier.minimumInteractiveComponentSize()
                        ) {
                            Icon(Icons.Filled.MoreVert, contentDescription = "More options", tint = ext.subtleText)
                        }
                        DropdownMenu(
                            expanded = menuExpanded,
                            onDismissRequest = { menuExpanded = false }
                        ) {
                            DropdownMenuItem(
                                text = {
                                    Text(if (state.showDemoContacts) "Hide Demo Entities" else "Show Demo Entities")
                                },
                                onClick = {
                                    menuExpanded = false
                                    onToggleDemoContacts(!state.showDemoContacts)
                                },
                                modifier = Modifier.testTag("contacts_demo_switch")
                            )
                            DropdownMenuItem(
                                text = { Text("Telegram TDLib Auth") },
                                onClick = {
                                    menuExpanded = false
                                    onOpenTelegramAuth()
                                }
                            )
                            DropdownMenuItem(
                                text = { Text("BLACK Account") },
                                onClick = {
                                    menuExpanded = false
                                    onOpenBlackAuth()
                                }
                            )
                        }
                    }
                }
            )
        }
    ) { innerPadding ->
        Box(
            modifier = Modifier
                .fillMaxSize()
                .padding(innerPadding)
                .background(ext.voidBackground),
            contentAlignment = Alignment.TopCenter
        ) {
            LazyColumn(
                modifier = Modifier
                    .fillMaxSize()
                    .widthIn(max = 840.dp),
                contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 6.dp, bottom = 104.dp),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                item {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .horizontalScroll(rememberScrollState()),
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        filterTabs.forEach { (label, mode, tag) ->
                            val selected = state.selectedModeFilter == mode
                            val accent = if (mode == SystemMode.TELEGRAM) ext.telegramAccent else ext.cyanAccent
                            Surface(
                                modifier = Modifier
                                    .clip(RoundedCornerShape(12.dp))
                                    .minimumInteractiveComponentSize()
                                    .testTag(tag)
                                    .clickable { onSelectModeFilter(mode) },
                                shape = RoundedCornerShape(12.dp),
                                color = if (selected) accent.copy(alpha = 0.16f) else ext.cardSurface,
                                border = BorderStroke(1.dp, if (selected) accent else ext.cardBorder)
                            ) {
                                Box(
                                    modifier = Modifier.padding(horizontal = 14.dp, vertical = 9.dp),
                                    contentAlignment = Alignment.Center
                                ) {
                                    Text(
                                        text = label,
                                        style = MaterialTheme.typography.labelLarge,
                                        color = if (selected) accent else ext.subtleText,
                                        fontWeight = if (selected) FontWeight.Bold else FontWeight.Medium
                                    )
                                }
                            }
                        }
                    }
                }

                if (state.statusBanner != null) {
                    item {
                        IntegrationBanner(
                            title = "Telegram Contacts",
                            body = state.statusBanner,
                            tone = BannerTone.INFO
                        )
                    }
                }

                // Opt-in Discovery Action Cards
                item {
                    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        Surface(
                            modifier = Modifier
                                .fillMaxWidth()
                                .clip(MaterialTheme.shapes.large)
                                .minimumInteractiveComponentSize()
                                .testTag("contacts_request_permission_btn")
                                .clickable {
                                    if (!state.hasDevicePermission) {
                                        showPermissionExplanationDialog = true
                                    } else {
                                        onRequestContactsPermission()
                                    }
                                },
                            shape = MaterialTheme.shapes.large,
                            color = ext.cardSurface,
                            border = BorderStroke(1.dp, ext.cyanAccent.copy(alpha = 0.36f))
                        ) {
                            Row(
                                modifier = Modifier.padding(horizontal = 14.dp, vertical = 12.dp),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Box(
                                    modifier = Modifier
                                        .size(38.dp)
                                        .clip(RoundedCornerShape(11.dp))
                                        .background(ext.cyanAccent.copy(alpha = 0.14f)),
                                    contentAlignment = Alignment.Center
                                ) {
                                    Icon(
                                        imageVector = if (state.hasDevicePermission) Icons.Outlined.Contacts else Icons.Outlined.PersonAdd,
                                        contentDescription = "Device Contacts",
                                        tint = ext.cyanAccent,
                                        modifier = Modifier.size(20.dp)
                                    )
                                }
                                Spacer(modifier = Modifier.width(12.dp))
                                Column(modifier = Modifier.weight(1f)) {
                                    Text(
                                        text = if (state.hasDevicePermission) "Refresh Device Contacts" else "Bridge Local Device Contacts",
                                        style = MaterialTheme.typography.titleSmall,
                                        color = ext.cyanAccent,
                                        fontWeight = FontWeight.SemiBold
                                    )
                                    Text(
                                        text = stringResource(R.string.contacts_permission_rationale),
                                        style = MaterialTheme.typography.bodySmall,
                                        color = ext.subtleText,
                                        maxLines = 2,
                                        overflow = TextOverflow.Ellipsis
                                    )
                                }
                            }
                        }

                        Surface(
                            modifier = Modifier
                                .fillMaxWidth()
                                .clip(MaterialTheme.shapes.large)
                                .minimumInteractiveComponentSize()
                                .clickable {
                                    if (state.selectedModeFilter == SystemMode.TELEGRAM) onOpenTelegramAuth() else onOpenBlackAuth()
                                },
                            shape = MaterialTheme.shapes.large,
                            color = ext.cardSurface,
                            border = BorderStroke(1.dp, ext.cardBorder)
                        ) {
                            Row(
                                modifier = Modifier.padding(horizontal = 14.dp, vertical = 12.dp),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Icon(Icons.Outlined.Key, contentDescription = "Account setup", tint = ext.subtleText, modifier = Modifier.size(20.dp))
                                Spacer(modifier = Modifier.width(12.dp))
                                Text(
                                    text = if (state.selectedModeFilter == SystemMode.TELEGRAM) {
                                        "Manage Telegram TDLib Credentials"
                                    } else {
                                        "Manage BLACK / Telegram Accounts"
                                    },
                                    style = MaterialTheme.typography.titleSmall,
                                    color = MaterialTheme.colorScheme.onSurface
                                )
                            }
                        }
                    }
                }

                item {
                    SectionHeader(
                        title = "Identity Directory",
                        subtitle = "${state.contacts.size} discovered"
                    )
                }

                if (state.contacts.isEmpty()) {
                    item {
                        Surface(
                            modifier = Modifier.fillMaxWidth(),
                            shape = MaterialTheme.shapes.large,
                            color = ext.cardSurface,
                            border = BorderStroke(1.dp, ext.cardBorder)
                        ) {
                            Text(
                                text = "No matching identities. Adjust search, enable device contacts, or sign in.",
                                style = MaterialTheme.typography.bodySmall,
                                color = ext.subtleText,
                                modifier = Modifier.padding(20.dp)
                            )
                        }
                    }
                } else {
                    items(state.contacts, key = { "${it.mode.name}_${it.id}" }) { contact ->
                        val accent = if (contact.mode == SystemMode.TELEGRAM) ext.telegramAccent else ext.cyanAccent
                        Surface(
                            modifier = Modifier
                                .fillMaxWidth()
                                .clip(MaterialTheme.shapes.large)
                                .testTag("contact_card_${contact.id}")
                                .clickable { selectedContact = contact },
                            shape = MaterialTheme.shapes.large,
                            color = ext.cardSurface,
                            border = BorderStroke(1.dp, ext.cardBorder)
                        ) {
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(horizontal = 12.dp, vertical = 10.dp),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                BlackMonogramTile(name = contact.displayName, mode = contact.mode, sizeDp = 48)
                                Spacer(modifier = Modifier.width(12.dp))
                                Column(
                                    modifier = Modifier.weight(1f),
                                    verticalArrangement = Arrangement.spacedBy(3.dp)
                                ) {
                                    Row(
                                        verticalAlignment = Alignment.CenterVertically,
                                        horizontalArrangement = Arrangement.spacedBy(6.dp)
                                    ) {
                                        Text(
                                            text = contact.displayName,
                                            style = MaterialTheme.typography.titleSmall,
                                            color = MaterialTheme.colorScheme.onSurface,
                                            fontWeight = FontWeight.SemiBold,
                                            maxLines = 1,
                                            overflow = TextOverflow.Ellipsis,
                                            modifier = Modifier.weight(1f, fill = false)
                                        )
                                        SystemModeBadge(mode = contact.mode)
                                        if (contact.isBlocked) {
                                            HonestStatusChip(label = "BLOCKED", accentColor = ext.danger)
                                        }
                                    }
                                    Text(
                                        text = "${contact.usernameOrPhone} · ${contact.statusNote}",
                                        style = MaterialTheme.typography.bodySmall,
                                        color = ext.subtleText,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis
                                    )
                                }
                                IconButton(
                                    onClick = { onStartContactChat(contact) },
                                    modifier = Modifier
                                        .minimumInteractiveComponentSize()
                                        .testTag("contact_chat_btn_${contact.id}")
                                ) {
                                    Icon(
                                        imageVector = Icons.AutoMirrored.Filled.Chat,
                                        contentDescription = "New signal with ${contact.displayName}",
                                        tint = accent
                                    )
                                }
                            }
                        }
                    }
                }

                item {
                    SectionHeader(
                        title = "Blocked Entities Vault",
                        subtitle = "${state.blockedUsers.size} restricted"
                    )
                }

                if (state.blockedUsers.isEmpty()) {
                    item {
                        Surface(
                            modifier = Modifier.fillMaxWidth(),
                            shape = MaterialTheme.shapes.large,
                            color = ext.cardSurface,
                            border = BorderStroke(1.dp, ext.cardBorder)
                        ) {
                            Text(
                                text = "Vault clear. Blocked accounts from conversations or this directory appear here.",
                                style = MaterialTheme.typography.bodySmall,
                                color = ext.subtleText,
                                modifier = Modifier.padding(16.dp)
                            )
                        }
                    }
                } else {
                    items(state.blockedUsers, key = { it.compositeUserId }) { user ->
                        Surface(
                            modifier = Modifier.fillMaxWidth(),
                            shape = MaterialTheme.shapes.large,
                            color = ext.cardSurface,
                            border = BorderStroke(1.dp, ext.danger.copy(alpha = 0.35f))
                        ) {
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(horizontal = 14.dp, vertical = 10.dp),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Row(
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(12.dp),
                                    modifier = Modifier.weight(1f)
                                ) {
                                    Icon(Icons.Filled.Block, contentDescription = null, tint = ext.danger)
                                    Column {
                                        Text(user.displayName, style = MaterialTheme.typography.titleSmall)
                                        Text(
                                            text = "${user.mode} · ${user.reason}",
                                            style = MaterialTheme.typography.bodySmall,
                                            color = ext.subtleText
                                        )
                                    }
                                }
                                TextButton(onClick = { onUnblockUser(user.compositeUserId) }) {
                                    Text("Unblock", color = ext.cyanAccent)
                                }
                            }
                        }
                    }
                }
            }
        }
    }

    if (showPermissionExplanationDialog) {
        AlertDialog(
            onDismissRequest = { showPermissionExplanationDialog = false },
            containerColor = ext.elevatedSurface,
            title = { Text("Device Contacts Permission") },
            text = {
                Text(
                    "BLACK MESSENGER requests READ_CONTACTS solely to display contacts stored on your device locally inside BLACK Connect. " +
                        "No address book data is uploaded automatically."
                )
            },
            confirmButton = {
                Button(
                    onClick = {
                        showPermissionExplanationDialog = false
                        onRequestContactsPermission()
                    },
                    colors = ButtonDefaults.buttonColors(
                        containerColor = ext.cyanAccent,
                        contentColor = if (ext.isDark) Color(0xFF05070A) else Color.White
                    ),
                    modifier = Modifier.testTag("confirm_contacts_permission_btn")
                ) {
                    Text("Continue")
                }
            },
            dismissButton = {
                TextButton(onClick = { showPermissionExplanationDialog = false }) {
                    Text("Not Now", color = ext.subtleText)
                }
            }
        )
    }

    selectedContact?.let { contact ->
        ModalBottomSheet(
            onDismissRequest = { selectedContact = null },
            containerColor = ext.elevatedSurface
        ) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 20.dp, vertical = 10.dp)
                    .padding(bottom = 28.dp),
                verticalArrangement = Arrangement.spacedBy(14.dp)
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(14.dp)
                ) {
                    BlackMonogramTile(name = contact.displayName, mode = contact.mode, sizeDp = 58)
                    Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                        Text(
                            text = contact.displayName,
                            style = MaterialTheme.typography.titleLarge,
                            fontWeight = FontWeight.Bold
                        )
                        Text(
                            text = contact.usernameOrPhone,
                            style = MaterialTheme.typography.labelLarge,
                            color = ext.cyanAccent
                        )
                        SystemModeBadge(mode = contact.mode)
                    }
                }

                Text(
                    text = contact.statusNote,
                    style = MaterialTheme.typography.bodyMedium,
                    color = ext.subtleText
                )

                if (contact.mode == SystemMode.BLACK && !contact.isPreviewData) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        Button(
                            onClick = {
                                val target = contact
                                selectedContact = null
                                onCallContact(target, CallType.VOICE)
                            },
                            shape = RoundedCornerShape(12.dp),
                            modifier = Modifier
                                .weight(1f)
                                .minimumInteractiveComponentSize()
                                .testTag("contact_sheet_voice_call_btn"),
                            colors = ButtonDefaults.buttonColors(
                                containerColor = ext.cyanAccent,
                                contentColor = if (ext.isDark) Color(0xFF05070A) else Color.White
                            )
                        ) {
                            Icon(Icons.Filled.Call, contentDescription = null)
                            Spacer(modifier = Modifier.width(6.dp))
                            Text("Voice Call")
                        }
                        OutlinedButton(
                            onClick = {
                                val target = contact
                                selectedContact = null
                                onCallContact(target, CallType.VIDEO)
                            },
                            shape = RoundedCornerShape(12.dp),
                            border = BorderStroke(1.dp, ext.cyanAccent),
                            modifier = Modifier
                                .weight(1f)
                                .minimumInteractiveComponentSize()
                                .testTag("contact_sheet_video_call_btn")
                        ) {
                            Icon(Icons.Filled.Videocam, contentDescription = null, tint = ext.cyanAccent)
                            Spacer(modifier = Modifier.width(6.dp))
                            Text("Video Call", color = ext.cyanAccent)
                        }
                    }
                } else if (contact.mode == SystemMode.TELEGRAM && !contact.isPreviewData && !contact.isDeviceContact) {
                    HonestStatusChip(
                        label = "Telegram Calling Pending · libtgcalls missing",
                        accentColor = ext.warning
                    )
                }

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    Button(
                        onClick = {
                            selectedContact = null
                            onStartContactChat(contact)
                        },
                        shape = RoundedCornerShape(12.dp),
                        modifier = Modifier
                            .weight(1f)
                            .minimumInteractiveComponentSize()
                            .testTag("contact_sheet_start_chat_btn"),
                        colors = ButtonDefaults.buttonColors(
                            containerColor = ext.cyanAccent,
                            contentColor = if (ext.isDark) Color(0xFF05070A) else Color.White
                        )
                    ) {
                        Icon(Icons.AutoMirrored.Filled.Chat, contentDescription = null)
                        Spacer(modifier = Modifier.width(6.dp))
                        Text("Open Signal")
                    }

                    OutlinedButton(
                        onClick = {
                            if (contact.isBlocked) {
                                onUnblockUser("${contact.mode.name}:${contact.id}")
                            } else {
                                onBlockContact(contact)
                            }
                            selectedContact = null
                        },
                        shape = RoundedCornerShape(12.dp),
                        border = BorderStroke(1.dp, ext.danger.copy(alpha = 0.5f)),
                        modifier = Modifier
                            .weight(1f)
                            .minimumInteractiveComponentSize()
                    ) {
                        Icon(Icons.Filled.Block, contentDescription = null, tint = ext.danger)
                        Spacer(modifier = Modifier.width(6.dp))
                        Text(
                            text = if (contact.isBlocked) "Unblock" else "Block",
                            color = ext.danger
                        )
                    }
                }
            }
        }
    }
}

@Preview(showBackground = true)
@Composable
private fun ContactsDarkPreview() {
    BlackMessengerTheme(themePreference = ThemePreference.DARK) {
        ContactsContent(
            state = ContactsUiState(
                contacts = ContactsViewModel.sampleDemoContacts()
            ),
            onSearchQueryChange = {},
            onSelectModeFilter = {},
            onToggleDemoContacts = {},
            onRequestContactsPermission = {},
            onOpenTelegramAuth = {},
            onOpenBlackAuth = {},
            onStartContactChat = {},
            onBlockContact = {},
            onUnblockUser = {}
        )
    }
}
