package com.example.ui.contacts

import android.Manifest
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.net.Uri
import android.provider.ContactsContract
import android.widget.Toast
import androidx.activity.compose.BackHandler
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
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.Chat
import androidx.compose.material.icons.filled.Block
import androidx.compose.material.icons.filled.Call
import androidx.compose.material.icons.filled.Lock
import androidx.compose.material.icons.filled.MoreVert
import androidx.compose.material.icons.filled.Person
import androidx.compose.material.icons.filled.PersonRemove
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material.icons.filled.Search
import androidx.compose.material.icons.filled.Security
import androidx.compose.material.icons.filled.Videocam
import androidx.compose.material.icons.outlined.Call
import androidx.compose.material.icons.outlined.Contacts
import androidx.compose.material.icons.outlined.Key
import androidx.compose.material.icons.outlined.PersonAdd
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.HorizontalDivider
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
import com.example.core.designsystem.BannerTone
import com.example.core.designsystem.BlackMastheadBar
import com.example.core.designsystem.BlackMonogramTile
import com.example.core.designsystem.ChatTypeBadge
import com.example.core.designsystem.HonestStatusChip
import com.example.core.designsystem.IntegrationBanner
import com.example.core.designsystem.SectionHeader
import com.example.core.model.ChatSummary
import com.example.core.model.ChatType
import com.example.core.model.ContactProfile
import com.example.core.model.ThemePreference
import com.example.tdlib.TdLibAuthState
import com.example.tdlib.TdLibChat
import com.example.tdlib.TdLibContact
import com.example.tdlib.TdLibPeerProfile
import com.example.tdlib.TdLibProfilePostsUi
import com.example.tdlib.TelegramLinkResolution
import com.example.tdlib.TelegramRepository
import com.example.tdlib.TelegramWebAppLaunch
import com.example.ui.chatdetail.AddOrEditContactDialog
import com.example.ui.chatdetail.PeerProfileBottomSheet
import com.example.ui.chatdetail.TelegramWebAppDialog
import com.example.ui.chatdetail.isTelegramLinkUrl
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

enum class ContactFilter(val label: String) {
    ALL("All"),
    TELEGRAM("Telegram Contacts"),
    BOTS("Bots"),
    DEVICE("Device"),
    BLOCKED("Blocked")
}

private data class PeerSheetState(
    val show: Boolean = false,
    val isLoading: Boolean = false,
    val profile: TdLibPeerProfile? = null
)

data class ContactsUiState(
    val searchQuery: String = "",
    val selectedFilter: ContactFilter = ContactFilter.ALL,
    val hasDevicePermission: Boolean = false,
    val isTelegramSignedIn: Boolean = false,
    val contacts: List<ContactProfile> = emptyList(),
    val publicDiscoveryChats: List<ChatSummary> = emptyList(),
    val blockedContacts: List<ContactProfile> = emptyList(),
    val savedContactIds: Set<Long> = emptySet(),
    val peerProfile: TdLibPeerProfile? = null,
    val isLoadingPeerProfile: Boolean = false,
    val showPeerProfileSheet: Boolean = false,
    val peerPosts: TdLibProfilePostsUi = TdLibProfilePostsUi(),
    val shareableGroupChats: List<ChatSummary> = emptyList(),
    val activeWebApp: TelegramWebAppLaunch? = null,
    val statusBanner: String? = null
)

@HiltViewModel
class ContactsViewModel @Inject constructor(
    @ApplicationContext private val context: Context,
    private val telegramRepository: TelegramRepository
) : ViewModel() {

    private val searchQuery = MutableStateFlow("")
    private val selectedFilter = MutableStateFlow(ContactFilter.ALL)
    private val deviceContacts = MutableStateFlow<List<ContactProfile>>(emptyList())
    private val remoteTelegramMatches = MutableStateFlow<List<TdLibContact>>(emptyList())
    private val publicDiscoveryMatches = MutableStateFlow<List<TdLibChat>>(emptyList())
    private val statusBanner = MutableStateFlow<String?>(null)
    private val hasPermission = MutableStateFlow(checkContactsPermission())
    private val peerSheetState = MutableStateFlow(PeerSheetState())
    private val activeWebApp = MutableStateFlow<TelegramWebAppLaunch?>(null)

    val uiState: StateFlow<ContactsUiState> = combine<Any?, ContactsUiState>(
        searchQuery,
        selectedFilter,
        hasPermission,
        deviceContacts,
        telegramRepository.contacts,
        remoteTelegramMatches,
        publicDiscoveryMatches,
        telegramRepository.blockedContacts,
        telegramRepository.authState,
        statusBanner,
        telegramRepository.contactUserIds,
        peerSheetState,
        telegramRepository.peerPostsByUserId,
        telegramRepository.chats,
        activeWebApp
    ) { values ->
        val query = values[0] as String
        val filter = values[1] as ContactFilter
        val permitted = values[2] as Boolean
        @Suppress("UNCHECKED_CAST")
        val localDevice = values[3] as List<ContactProfile>
        @Suppress("UNCHECKED_CAST")
        val tdContacts = values[4] as List<TdLibContact>
        @Suppress("UNCHECKED_CAST")
        val tdSearchMatches = values[5] as List<TdLibContact>
        @Suppress("UNCHECKED_CAST")
        val publicChats = values[6] as List<TdLibChat>
        @Suppress("UNCHECKED_CAST")
        val tdBlocked = values[7] as List<TdLibContact>
        val tdAuth = values[8] as TdLibAuthState
        val banner = values[9] as String?
        @Suppress("UNCHECKED_CAST")
        val savedIds = values[10] as Set<Long>
        val sheet = values[11] as PeerSheetState
        @Suppress("UNCHECKED_CAST")
        val peerPostsMap = values[12] as Map<Long, TdLibProfilePostsUi>
        @Suppress("UNCHECKED_CAST")
        val tdChats = values[13] as List<TdLibChat>
        val webLaunch = values[14] as TelegramWebAppLaunch?

        val blockedUi = tdBlocked.map { it.toContactProfile().copy(isBlocked = true) }
        val blockedIds = tdBlocked.map { it.userId.toString() }.toSet()

        val liveTelegram = (if (query.isBlank()) tdContacts else (tdContacts + tdSearchMatches).distinctBy { it.userId })
            .map { contact ->
                val ui = contact.toContactProfile()
                ui.copy(isBlocked = ui.isBlocked || ui.id in blockedIds)
            }

        val combined = when (filter) {
            ContactFilter.ALL -> (liveTelegram + localDevice).distinctBy { "${it.isDeviceContact}:${it.id}" }
            ContactFilter.TELEGRAM -> liveTelegram.filter { !it.isBot }
            ContactFilter.BOTS -> liveTelegram.filter { it.isBot }
            ContactFilter.DEVICE -> localDevice
            ContactFilter.BLOCKED -> blockedUi
        }.filter { contact ->
            query.isBlank() ||
                contact.displayName.contains(query, ignoreCase = true) ||
                contact.usernameOrPhone.contains(query, ignoreCase = true) ||
                contact.statusNote.contains(query, ignoreCase = true)
        }

        val shareableGroups = tdChats
            .filter { !it.isSecret && (it.chatType == ChatType.GROUP || (it.chatType == ChatType.CHANNEL && it.canPostMessages)) }
            .map { it.toChatSummary() }
        val activePeerPosts = sheet.profile?.userId?.let { peerPostsMap[it] } ?: TdLibProfilePostsUi(isLoading = sheet.isLoading)

        ContactsUiState(
            searchQuery = query,
            selectedFilter = filter,
            hasDevicePermission = permitted,
            isTelegramSignedIn = tdAuth is TdLibAuthState.Ready,
            contacts = combined,
            publicDiscoveryChats = if (query.trim().length >= 3) publicChats.map { it.toChatSummary() } else emptyList(),
            blockedContacts = blockedUi,
            savedContactIds = savedIds,
            peerProfile = sheet.profile,
            isLoadingPeerProfile = sheet.isLoading,
            showPeerProfileSheet = sheet.show,
            peerPosts = activePeerPosts,
            shareableGroupChats = shareableGroups,
            activeWebApp = webLaunch,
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
            telegramRepository.authState.collect { auth ->
                if (auth is TdLibAuthState.Ready) {
                    telegramRepository.loadContacts()
                    telegramRepository.loadBlockedUsers()
                }
            }
        }
    }

    fun refreshTelegramDirectory() {
        viewModelScope.launch {
            if (telegramRepository.authState.value is TdLibAuthState.Ready) {
                telegramRepository.loadContacts()
                telegramRepository.loadBlockedUsers()
            }
        }
    }

    fun updateSearchQuery(query: String) {
        searchQuery.value = query
        val trimmed = query.trim()
        if (trimmed.length >= 2 && telegramRepository.authState.value is TdLibAuthState.Ready) {
            viewModelScope.launch {
                remoteTelegramMatches.value = telegramRepository.searchContacts(trimmed)
                if (trimmed.length >= 3) {
                    telegramRepository.searchPublicChats(trimmed).onSuccess {
                        publicDiscoveryMatches.value = it
                    }
                } else {
                    publicDiscoveryMatches.value = emptyList()
                }
            }
        } else {
            remoteTelegramMatches.value = emptyList()
            publicDiscoveryMatches.value = emptyList()
        }
    }

    fun selectFilter(filter: ContactFilter) {
        selectedFilter.value = filter
    }

    fun openContactChat(contact: ContactProfile, onChatReady: (ChatSummary) -> Unit) {
        if (contact.isDeviceContact) {
            // Try matching against loaded Telegram contacts by normalized phone digits
            val targetDigits = contact.usernameOrPhone.filter { it.isDigit() }.takeLast(9)
            val matched = if (targetDigits.length >= 7) {
                telegramRepository.contacts.value.firstOrNull {
                    it.phoneNumber.filter { c -> c.isDigit() }.endsWith(targetDigits)
                }
            } else null
            if (matched != null) {
                openPrivateTelegramUser(matched.userId, onChatReady)
            } else {
                statusBanner.value = "${contact.displayName} is only stored on your device. Search their @username or sync contacts in Telegram."
            }
            return
        }
        val userId = contact.id.toLongOrNull()
        if (userId != null) {
            openPrivateTelegramUser(userId, onChatReady)
        }
    }

    fun startSecretChat(contact: ContactProfile, onChatReady: (ChatSummary) -> Unit) {
        val userId = contact.id.toLongOrNull()
        if (userId == null || contact.isDeviceContact) {
            statusBanner.value = "Secret Chats can only be started with verified Telegram contacts."
            return
        }
        viewModelScope.launch {
            statusBanner.value = null
            telegramRepository.createSecretChat(userId)
                .onSuccess { chat -> onChatReady(chat.toChatSummary()) }
                .onFailure { err -> statusBanner.value = err.message ?: "Unable to start Secret Chat." }
        }
    }

    private fun openPrivateTelegramUser(userId: Long, onChatReady: (ChatSummary) -> Unit) {
        viewModelScope.launch {
            statusBanner.value = null
            telegramRepository.openOrCreatePrivateChat(userId)
                .onSuccess { tdChat -> onChatReady(tdChat.toChatSummary()) }
                .onFailure { err -> statusBanner.value = err.message ?: "Unable to open Telegram private chat." }
        }
    }

    fun openPeerProfile(userId: Long) {
        if (userId <= 0L) return
        peerSheetState.value = PeerSheetState(show = true, isLoading = true, profile = null)
        viewModelScope.launch {
            launch {
                val res = telegramRepository.loadPeerProfile(userId)
                peerSheetState.value = PeerSheetState(
                    show = true,
                    isLoading = false,
                    profile = res.getOrNull()
                )
                res.exceptionOrNull()?.let { err ->
                    statusBanner.value = err.message ?: "Unable to load Telegram profile."
                }
            }
            launch {
                telegramRepository.loadPeerProfilePosts(userId)
            }
        }
    }

    fun dismissPeerProfile() {
        peerSheetState.value = peerSheetState.value.copy(show = false)
    }

    fun openPeerMiniApp(userId: Long, title: String, chatId: Long?) {
        viewModelScope.launch {
            telegramRepository.openMainMiniApp(
                botUserId = userId,
                chatId = chatId ?: 0L,
                title = title
            ).onSuccess { launch ->
                peerSheetState.value = peerSheetState.value.copy(show = false)
                activeWebApp.value = launch
            }.onFailure { err ->
                statusBanner.value = err.message ?: "Unable to launch Mini App."
            }
        }
    }

    fun addBotToGroup(botUserId: Long, targetChatId: Long, botName: String) {
        viewModelScope.launch {
            telegramRepository.addBotToChat(botUserId, targetChatId).onSuccess {
                statusBanner.value = "Added $botName to chat."
            }.onFailure { err ->
                statusBanner.value = err.message ?: "Unable to add bot to group or channel."
            }
        }
    }

    fun restartBot(userId: Long, onChatReady: (ChatSummary) -> Unit) {
        viewModelScope.launch {
            telegramRepository.setUserBlocked(userId, false)
            telegramRepository.openOrCreatePrivateChat(userId).onSuccess { chat ->
                telegramRepository.startBot(chat.id, userId, "")
                peerSheetState.value = peerSheetState.value.copy(show = false)
                onChatReady(chat.toChatSummary())
            }.onFailure { err ->
                statusBanner.value = err.message ?: "Unable to restart bot."
            }
        }
    }

    fun openTelegramLink(rawLink: String, onChatReady: (ChatSummary) -> Unit) {
        val clean = rawLink.trim()
        if (clean.isEmpty()) return
        viewModelScope.launch {
            telegramRepository.resolveAndOpenTelegramLink(clean).onSuccess { res ->
                when (res) {
                    is TelegramLinkResolution.OpenChat -> {
                        peerSheetState.value = peerSheetState.value.copy(show = false)
                        onChatReady(res.chat)
                    }
                    is TelegramLinkResolution.OpenWebApp -> {
                        peerSheetState.value = peerSheetState.value.copy(show = false)
                        activeWebApp.value = res.launch
                    }
                    is TelegramLinkResolution.OpenExternalUrl -> {
                        peerSheetState.value = peerSheetState.value.copy(show = false)
                        activeWebApp.value = TelegramWebAppLaunch(
                            launchId = 0L,
                            url = res.url,
                            title = res.url.removePrefix("https://").removePrefix("http://").substringBefore("/")
                        )
                    }
                    is TelegramLinkResolution.Notice -> {
                        statusBanner.value = res.message
                    }
                }
            }.onFailure { err ->
                statusBanner.value = err.message ?: "Could not open link: $clean"
            }
        }
    }

    fun sendWebAppData(data: String) {
        val active = activeWebApp.value
        val clean = data.trim()
        if (clean.isNotEmpty() && active != null && active.botUserId > 0L) {
            viewModelScope.launch {
                telegramRepository.openOrCreatePrivateChat(active.botUserId).onSuccess { chat ->
                    telegramRepository.sendTextMessage(chat.id, clean)
                    statusBanner.value = "Mini App data sent to ${active.title}."
                }
                closeWebApp()
            }
        } else {
            closeWebApp()
        }
    }

    fun closeWebApp() {
        val current = activeWebApp.value
        activeWebApp.value = null
        if (current != null && current.launchId > 0L) {
            viewModelScope.launch {
                telegramRepository.closeBotWebApp(current.launchId)
            }
        }
    }

    fun addContactByPhoneOrUsername(phoneOrUsername: String, firstName: String, lastName: String) {
        viewModelScope.launch {
            statusBanner.value = null
            telegramRepository.addContactByPhoneOrUsername(phoneOrUsername, firstName, lastName)
                .onSuccess { added ->
                    val label = added?.displayName ?: firstName.ifBlank { phoneOrUsername }
                    statusBanner.value = "Added $label to Telegram contacts."
                }
                .onFailure { err ->
                    statusBanner.value = err.message ?: "Unable to add Telegram contact."
                }
        }
    }

    fun addExistingContact(userId: Long, firstName: String, lastName: String) {
        viewModelScope.launch {
            telegramRepository.addContact(userId, firstName, lastName)
                .onSuccess {
                    statusBanner.value = "Saved ${firstName.trim()} to Telegram contacts."
                    if (peerSheetState.value.show) {
                        val refreshed = telegramRepository.loadPeerProfile(userId).getOrNull()
                        peerSheetState.value = peerSheetState.value.copy(profile = refreshed)
                    }
                }
                .onFailure { err ->
                    statusBanner.value = err.message ?: "Failed to save Telegram contact."
                }
        }
    }

    fun removeContact(userId: Long, displayName: String) {
        viewModelScope.launch {
            telegramRepository.removeContact(userId)
                .onSuccess {
                    statusBanner.value = "Removed $displayName from Telegram contacts."
                    if (peerSheetState.value.show) {
                        val refreshed = telegramRepository.loadPeerProfile(userId).getOrNull()
                        peerSheetState.value = peerSheetState.value.copy(profile = refreshed)
                    }
                }
                .onFailure { err ->
                    statusBanner.value = err.message ?: "Failed to remove contact."
                }
        }
    }

    fun openChatByUserId(userId: Long, onChatReady: (ChatSummary) -> Unit) {
        peerSheetState.value = peerSheetState.value.copy(show = false)
        openPrivateTelegramUser(userId, onChatReady)
    }

    fun startSecretChatByUserId(userId: Long, onChatReady: (ChatSummary) -> Unit) {
        viewModelScope.launch {
            statusBanner.value = null
            telegramRepository.createSecretChat(userId)
                .onSuccess { chat ->
                    peerSheetState.value = peerSheetState.value.copy(show = false)
                    onChatReady(chat.toChatSummary())
                }
                .onFailure { err -> statusBanner.value = err.message ?: "Unable to start Secret Chat." }
        }
    }

    fun toggleBlockByUserId(userId: Long, currentlyBlocked: Boolean, displayName: String) {
        viewModelScope.launch {
            val nextBlocked = !currentlyBlocked
            telegramRepository.setUserBlocked(userId, nextBlocked)
                .onSuccess {
                    statusBanner.value = if (nextBlocked) "Blocked $displayName via Telegram." else "Unblocked $displayName."
                    if (peerSheetState.value.show) {
                        val refreshed = telegramRepository.loadPeerProfile(userId).getOrNull()
                        peerSheetState.value = peerSheetState.value.copy(profile = refreshed)
                    }
                }
                .onFailure { err ->
                    statusBanner.value = err.message ?: "Failed to update Telegram block status."
                }
        }
    }

    fun toggleBlockContact(contact: ContactProfile) {
        val userId = contact.id.toLongOrNull() ?: return
        if (contact.isDeviceContact) return
        toggleBlockByUserId(userId, contact.isBlocked, contact.displayName)
    }

    fun startTelegramCall(userId: Long, isVideo: Boolean) {
        if (userId <= 0L) return
        viewModelScope.launch {
            telegramRepository.startTelegramCall(userId = userId, isVideo = isVideo)
                .onSuccess { peerSheetState.value = peerSheetState.value.copy(show = false) }
                .onFailure { err ->
                    statusBanner.value = err.message ?: "Unable to start Telegram call."
                }
        }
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

    fun dismissBanner() {
        statusBanner.value = null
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
                while (cursor.moveToNext() && list.size < 60) {
                    val id = if (idIdx >= 0) cursor.getString(idIdx) ?: continue else continue
                    val name = if (nameIdx >= 0) cursor.getString(nameIdx) ?: "Device Contact" else "Device Contact"
                    val phone = if (numIdx >= 0) cursor.getString(numIdx)?.trim() ?: "" else ""
                    if (phone.isNotBlank() && seenNumbers.add(phone)) {
                        list.add(
                            ContactProfile(
                                id = "dev_$id",
                                displayName = name,
                                usernameOrPhone = phone,
                                statusNote = "On-device contact (read locally; tap to match Telegram)",
                                isBlocked = false,
                                isBot = false,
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
}

@Composable
fun ContactsScreen(
    secretChatMode: Boolean = false,
    onBack: () -> Unit = {},
    onOpenTelegramAuth: () -> Unit,
    onStartChat: (ChatSummary) -> Unit,
    onOpenPrivacySecurity: () -> Unit,
    viewModel: ContactsViewModel = hiltViewModel()
) {
    val state by viewModel.uiState.collectAsStateWithLifecycle()
    val context = LocalContext.current

    val permissionLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.RequestPermission()
    ) { granted ->
        viewModel.onPermissionResult(granted)
    }

    var pendingCallTarget by remember { mutableStateOf<Pair<Long, Boolean>?>(null) }
    val callPermissionLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.RequestMultiplePermissions()
    ) { results ->
        val audioOk = results[Manifest.permission.RECORD_AUDIO] == true ||
            ContextCompat.checkSelfPermission(context, Manifest.permission.RECORD_AUDIO) == PackageManager.PERMISSION_GRANTED
        val req = pendingCallTarget
        pendingCallTarget = null
        if (!audioOk) {
            Toast.makeText(context, "Microphone permission is required for Telegram calls.", Toast.LENGTH_LONG).show()
        } else if (req != null) {
            val cameraOk = ContextCompat.checkSelfPermission(context, Manifest.permission.CAMERA) == PackageManager.PERMISSION_GRANTED
            val effectiveVideo = req.second && cameraOk
            if (req.second && !cameraOk) {
                Toast.makeText(context, "Camera denied — placing Telegram voice call instead.", Toast.LENGTH_SHORT).show()
            }
            viewModel.startTelegramCall(req.first, effectiveVideo)
        }
    }

    fun launchContactCall(userId: Long, isVideo: Boolean) {
        val needed = buildList {
            if (ContextCompat.checkSelfPermission(context, Manifest.permission.RECORD_AUDIO) != PackageManager.PERMISSION_GRANTED) {
                add(Manifest.permission.RECORD_AUDIO)
            }
            if (isVideo && ContextCompat.checkSelfPermission(context, Manifest.permission.CAMERA) != PackageManager.PERMISSION_GRANTED) {
                add(Manifest.permission.CAMERA)
            }
        }
        if (needed.isEmpty()) {
            viewModel.startTelegramCall(userId, isVideo)
        } else {
            pendingCallTarget = userId to isVideo
            callPermissionLauncher.launch(needed.toTypedArray())
        }
    }

    ContactsContent(
        state = state,
        secretChatMode = secretChatMode,
        onBack = onBack,
        onSearchQueryChange = viewModel::updateSearchQuery,
        onSelectFilter = viewModel::selectFilter,
        onRefreshDirectory = viewModel::refreshTelegramDirectory,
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
        onOpenPrivacySecurity = onOpenPrivacySecurity,
        onStartContactChat = { contact -> viewModel.openContactChat(contact, onStartChat) },
        onStartSecretChat = { contact -> viewModel.startSecretChat(contact, onStartChat) },
        onOpenPublicChat = onStartChat,
        onToggleBlock = viewModel::toggleBlockContact,
        onOpenPeerProfile = viewModel::openPeerProfile,
        onDismissPeerProfile = viewModel::dismissPeerProfile,
        onAddContactByInput = viewModel::addContactByPhoneOrUsername,
        onAddExistingContact = viewModel::addExistingContact,
        onRemoveContact = viewModel::removeContact,
        onOpenChatByUserId = { uid -> viewModel.openChatByUserId(uid, onStartChat) },
        onStartSecretChatByUserId = { uid -> viewModel.startSecretChatByUserId(uid, onStartChat) },
        onToggleBlockByUserId = viewModel::toggleBlockByUserId,
        onOpenPeerMiniApp = viewModel::openPeerMiniApp,
        onAddBotToGroup = viewModel::addBotToGroup,
        onRestartBot = { uid -> viewModel.restartBot(uid, onStartChat) },
        onOpenTelegramLink = { url -> viewModel.openTelegramLink(url, onStartChat) },
        onSendWebAppData = viewModel::sendWebAppData,
        onCloseWebApp = viewModel::closeWebApp,
        onDismissBanner = viewModel::dismissBanner,
        onStartTelegramCall = ::launchContactCall
    )
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun ContactsContent(
    state: ContactsUiState,
    secretChatMode: Boolean = false,
    onBack: () -> Unit = {},
    onSearchQueryChange: (String) -> Unit,
    onSelectFilter: (ContactFilter) -> Unit,
    onRefreshDirectory: () -> Unit,
    onRequestContactsPermission: () -> Unit,
    onOpenTelegramAuth: () -> Unit,
    onOpenPrivacySecurity: () -> Unit,
    onStartContactChat: (ContactProfile) -> Unit,
    onStartSecretChat: (ContactProfile) -> Unit,
    onOpenPublicChat: (ChatSummary) -> Unit,
    onToggleBlock: (ContactProfile) -> Unit,
    onOpenPeerProfile: (Long) -> Unit = {},
    onDismissPeerProfile: () -> Unit = {},
    onAddContactByInput: (String, String, String) -> Unit = { _, _, _ -> },
    onAddExistingContact: (Long, String, String) -> Unit = { _, _, _ -> },
    onRemoveContact: (Long, String) -> Unit = { _, _ -> },
    onOpenChatByUserId: (Long) -> Unit = {},
    onStartSecretChatByUserId: (Long) -> Unit = {},
    onToggleBlockByUserId: (Long, Boolean, String) -> Unit = { _, _, _ -> },
    onOpenPeerMiniApp: (Long, String, Long?) -> Unit = { _, _, _ -> },
    onAddBotToGroup: (Long, Long, String) -> Unit = { _, _, _ -> },
    onRestartBot: (Long) -> Unit = {},
    onOpenTelegramLink: (String) -> Unit = {},
    onSendWebAppData: (String) -> Unit = {},
    onCloseWebApp: () -> Unit = {},
    onDismissBanner: () -> Unit = {},
    onStartTelegramCall: (Long, Boolean) -> Unit = { _, _ -> }
) {
    val ext = LocalBlackExtendedColors.current
    val context = LocalContext.current
    var selectedContact by remember { mutableStateOf<ContactProfile?>(null) }
    var showPermissionExplanationDialog by remember { mutableStateOf(false) }
    var showAddContactDialog by remember { mutableStateOf(false) }
    var prefillPhoneForAdd by remember { mutableStateOf("") }
    var prefillFirstForAdd by remember { mutableStateOf("") }
    var prefillLastForAdd by remember { mutableStateOf("") }
    var isSearchActive by remember { mutableStateOf(false) }
    var menuExpanded by remember { mutableStateOf(false) }

    BackHandler(enabled = isSearchActive) {
        isSearchActive = false
        onSearchQueryChange("")
    }

    Scaffold(
        containerColor = ext.voidBackground,
        topBar = {
            Column(modifier = Modifier.fillMaxWidth()) {
                BlackMastheadBar(
                    title = if (secretChatMode) "New Secret Chat" else "Contacts",
                    subtitle = if (secretChatMode) {
                        "End-to-End Encrypted"
                    } else if (state.contacts.isNotEmpty() || state.blockedContacts.isNotEmpty()) {
                        "${state.contacts.size} people · ${state.blockedContacts.size} blocked"
                    } else null,
                    showBack = true,
                    onBack = onBack,
                    backTestTag = "contacts_back_btn",
                    isSearchActive = isSearchActive,
                    searchQuery = state.searchQuery,
                    searchPlaceholder = "Search contacts, phone or @username...",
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
                            Icon(
                                Icons.Filled.Search,
                                contentDescription = "Search contacts",
                                tint = MaterialTheme.colorScheme.onSurface
                            )
                        }
                        if (state.isTelegramSignedIn) {
                            IconButton(
                                onClick = {
                                    prefillPhoneForAdd = ""
                                    prefillFirstForAdd = ""
                                    prefillLastForAdd = ""
                                    showAddContactDialog = true
                                },
                                modifier = Modifier
                                    .minimumInteractiveComponentSize()
                                    .testTag("contacts_add_btn")
                            ) {
                                Icon(
                                    Icons.Outlined.PersonAdd,
                                    contentDescription = "Add Telegram contact",
                                    tint = ext.cyanAccent
                                )
                            }
                        }
                        IconButton(
                            onClick = onRefreshDirectory,
                            modifier = Modifier.minimumInteractiveComponentSize()
                        ) {
                            Icon(
                                Icons.Filled.Refresh,
                                contentDescription = "Refresh Telegram contacts",
                                tint = ext.cyanAccent
                            )
                        }
                        Box {
                            IconButton(
                                onClick = { menuExpanded = true },
                                modifier = Modifier.minimumInteractiveComponentSize()
                            ) {
                                Icon(
                                    Icons.Filled.MoreVert,
                                    contentDescription = "More options",
                                    tint = MaterialTheme.colorScheme.onSurface
                                )
                            }
                            DropdownMenu(
                                expanded = menuExpanded,
                                onDismissRequest = { menuExpanded = false }
                            ) {
                                DropdownMenuItem(
                                    text = { Text("Telegram Account & Login") },
                                    onClick = {
                                        menuExpanded = false
                                        onOpenTelegramAuth()
                                    }
                                )
                                DropdownMenuItem(
                                    text = { Text("Privacy, Blocked & Sessions") },
                                    onClick = {
                                        menuExpanded = false
                                        onOpenPrivacySecurity()
                                    }
                                )
                            }
                        }
                    }
                )

                // Classic Telegram underlined filter tab strip
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .background(ext.topBarSurface)
                ) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .horizontalScroll(rememberScrollState())
                            .padding(horizontal = 12.dp),
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        ContactFilter.entries.forEach { filter ->
                            val selected = state.selectedFilter == filter
                            val accent = if (filter == ContactFilter.BLOCKED) ext.danger else ext.cyanAccent
                            Column(
                                modifier = Modifier
                                    .minimumInteractiveComponentSize()
                                    .testTag("contacts_filter_${filter.name.lowercase()}")
                                    .clickable { onSelectFilter(filter) }
                                    .padding(horizontal = 10.dp),
                                horizontalAlignment = Alignment.CenterHorizontally
                            ) {
                                Text(
                                    text = filter.label,
                                    style = MaterialTheme.typography.labelLarge,
                                    color = if (selected) accent else ext.subtleText,
                                    fontWeight = if (selected) FontWeight.Bold else FontWeight.Medium,
                                    modifier = Modifier.padding(vertical = 10.dp)
                                )
                                Box(
                                    modifier = Modifier
                                        .width(28.dp)
                                        .height(3.dp)
                                        .clip(RoundedCornerShape(topStart = 3.dp, topEnd = 3.dp))
                                        .background(if (selected) accent else Color.Transparent)
                                )
                            }
                        }
                    }
                    HorizontalDivider(thickness = 0.6.dp, color = ext.divider)
                }
            }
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
                contentPadding = PaddingValues(bottom = 112.dp)
            ) {
                if (secretChatMode) {
                    item {
                        Box(modifier = Modifier.padding(horizontal = 16.dp, vertical = 8.dp)) {
                            IntegrationBanner(
                                title = "Secret Chat Mode",
                                body = "Tap any verified Telegram contact below to start an end-to-end encrypted Secret Chat.",
                                tone = BannerTone.SECURITY
                            )
                        }
                    }
                }

                if (state.statusBanner != null) {
                    item {
                        Box(modifier = Modifier.padding(horizontal = 16.dp, vertical = 8.dp)) {
                            IntegrationBanner(
                                title = "Telegram Contacts",
                                body = state.statusBanner,
                                tone = BannerTone.INFO,
                                onDismiss = onDismissBanner
                            )
                        }
                    }
                }

                if (!state.isTelegramSignedIn) {
                    item {
                        Box(modifier = Modifier.padding(horizontal = 16.dp, vertical = 8.dp)) {
                            IntegrationBanner(
                                title = "Sign In Required",
                                body = "Sign in with your Telegram phone number to load your synchronized Telegram contacts, blocked users, and Secret Chats.",
                                tone = BannerTone.WARNING
                            )
                        }
                    }
                }

                // Classic Telegram flat action rows
                item {
                    Column(modifier = Modifier.fillMaxWidth()) {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .minimumInteractiveComponentSize()
                                .testTag("contacts_request_permission_btn")
                                .clickable {
                                    if (!state.hasDevicePermission) {
                                        showPermissionExplanationDialog = true
                                    } else {
                                        onRequestContactsPermission()
                                    }
                                }
                                .padding(horizontal = 16.dp, vertical = 12.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Box(
                                modifier = Modifier
                                    .size(40.dp)
                                    .clip(CircleShape)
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
                            Spacer(modifier = Modifier.width(14.dp))
                            Column(modifier = Modifier.weight(1f)) {
                                Text(
                                    text = if (state.hasDevicePermission) "Refresh Device Contacts" else "Match Local Device Contacts",
                                    style = MaterialTheme.typography.titleSmall,
                                    color = ext.cyanAccent,
                                    fontWeight = FontWeight.SemiBold
                                )
                                Text(
                                    text = stringResource(R.string.contacts_permission_rationale),
                                    style = MaterialTheme.typography.bodySmall,
                                    color = ext.subtleText,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                            }
                        }
                        HorizontalDivider(
                            modifier = Modifier.padding(start = 70.dp),
                            thickness = 0.6.dp,
                            color = ext.divider
                        )
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .minimumInteractiveComponentSize()
                                .clickable { onOpenTelegramAuth() }
                                .padding(horizontal = 16.dp, vertical = 12.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Box(
                                modifier = Modifier
                                    .size(40.dp)
                                    .clip(CircleShape)
                                    .background(ext.telegramAccent.copy(alpha = 0.14f)),
                                contentAlignment = Alignment.Center
                            ) {
                                Icon(
                                    imageVector = Icons.Outlined.Key,
                                    contentDescription = null,
                                    tint = ext.telegramAccent,
                                    modifier = Modifier.size(20.dp)
                                )
                            }
                            Spacer(modifier = Modifier.width(14.dp))
                            Text(
                                text = if (state.isTelegramSignedIn) "Telegram Account & Sync" else "Sign In to Telegram",
                                style = MaterialTheme.typography.titleSmall,
                                color = MaterialTheme.colorScheme.onSurface,
                                modifier = Modifier.weight(1f)
                            )
                        }
                        HorizontalDivider(
                            modifier = Modifier.padding(start = 70.dp),
                            thickness = 0.6.dp,
                            color = ext.divider
                        )
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .minimumInteractiveComponentSize()
                                .clickable { onOpenPrivacySecurity() }
                                .padding(horizontal = 16.dp, vertical = 12.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Box(
                                modifier = Modifier
                                    .size(40.dp)
                                    .clip(CircleShape)
                                    .background(ext.success.copy(alpha = 0.14f)),
                                contentAlignment = Alignment.Center
                            ) {
                                Icon(
                                    imageVector = Icons.Filled.Security,
                                    contentDescription = null,
                                    tint = ext.success,
                                    modifier = Modifier.size(20.dp)
                                )
                            }
                            Spacer(modifier = Modifier.width(14.dp))
                            Text(
                                text = "Privacy, Sessions & Blocked Users",
                                style = MaterialTheme.typography.titleSmall,
                                color = MaterialTheme.colorScheme.onSurface,
                                modifier = Modifier.weight(1f)
                            )
                        }
                        Box(
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(10.dp)
                                .background(ext.elevatedSurface.copy(alpha = 0.5f))
                        )
                    }
                }

                if (state.publicDiscoveryChats.isNotEmpty()) {
                    item {
                        SectionHeader(
                            title = "Global Telegram Search",
                            subtitle = "${state.publicDiscoveryChats.size} public results",
                            modifier = Modifier.padding(horizontal = 16.dp, vertical = 10.dp)
                        )
                    }
                    items(state.publicDiscoveryChats, key = { "pub_${it.id}" }) { chat ->
                        Column(
                            modifier = Modifier
                                .fillMaxWidth()
                                .clickable { onOpenPublicChat(chat) }
                        ) {
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(horizontal = 16.dp, vertical = 10.dp),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                BlackMonogramTile(
                                    name = chat.title,
                                    accentOverride = ext.telegramAccent,
                                    sizeDp = 48,
                                    photoPath = chat.photoPath
                                )
                                Spacer(modifier = Modifier.width(13.dp))
                                Column(modifier = Modifier.weight(1f)) {
                                    Row(
                                        verticalAlignment = Alignment.CenterVertically,
                                        horizontalArrangement = Arrangement.spacedBy(6.dp)
                                    ) {
                                        Text(
                                            text = chat.title,
                                            style = MaterialTheme.typography.titleMedium,
                                            fontWeight = FontWeight.SemiBold,
                                            maxLines = 1,
                                            overflow = TextOverflow.Ellipsis,
                                            modifier = Modifier.weight(1f, fill = false)
                                        )
                                        ChatTypeBadge(chatType = chat.chatType)
                                    }
                                    Text(
                                        text = chat.handleOrSubtitle,
                                        style = MaterialTheme.typography.bodySmall,
                                        color = ext.subtleText,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis
                                    )
                                }
                                Icon(Icons.AutoMirrored.Filled.Chat, contentDescription = "Open chat", tint = ext.cyanAccent)
                            }
                            HorizontalDivider(
                                modifier = Modifier.padding(start = 77.dp),
                                thickness = 0.6.dp,
                                color = ext.divider
                            )
                        }
                    }
                }

                item {
                    SectionHeader(
                        title = "Directory",
                        subtitle = "${state.contacts.size} shown",
                        modifier = Modifier.padding(horizontal = 16.dp, vertical = 10.dp)
                    )
                }

                if (state.contacts.isEmpty()) {
                    item {
                        Text(
                            text = if (state.isTelegramSignedIn) {
                                "No matching contacts. Try searching a global @username (3+ chars) or enable device contacts."
                            } else {
                                "Sign in to Telegram to populate your contacts list."
                            },
                            style = MaterialTheme.typography.bodySmall,
                            color = ext.subtleText,
                            modifier = Modifier.padding(horizontal = 16.dp, vertical = 20.dp)
                        )
                    }
                } else {
                    items(state.contacts, key = { "${it.isDeviceContact}_${it.id}" }) { contact ->
                        val accent = when {
                            contact.isBlocked -> ext.danger
                            contact.isBot -> ext.telegramAccent
                            else -> ext.cyanAccent
                        }
                        Column(
                            modifier = Modifier
                                .fillMaxWidth()
                                .testTag("contact_card_${contact.id}")
                                .clickable {
                                    if (secretChatMode && !contact.isDeviceContact && !contact.isBot) {
                                        onStartSecretChat(contact)
                                    } else {
                                        selectedContact = contact
                                    }
                                }
                        ) {
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(horizontal = 16.dp, vertical = 10.dp),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                BlackMonogramTile(
                                    name = contact.displayName,
                                    accentOverride = if (contact.isBlocked) ext.danger else null,
                                    sizeDp = 48,
                                    photoPath = contact.photoPath,
                                    isSecret = secretChatMode && !contact.isDeviceContact && !contact.isBot
                                )
                                Spacer(modifier = Modifier.width(13.dp))
                                Column(
                                    modifier = Modifier.weight(1f),
                                    verticalArrangement = Arrangement.spacedBy(2.dp)
                                ) {
                                    Row(
                                        verticalAlignment = Alignment.CenterVertically,
                                        horizontalArrangement = Arrangement.spacedBy(6.dp)
                                    ) {
                                        Text(
                                            text = contact.displayName,
                                            style = MaterialTheme.typography.titleMedium,
                                            color = MaterialTheme.colorScheme.onSurface,
                                            fontWeight = FontWeight.SemiBold,
                                            maxLines = 1,
                                            overflow = TextOverflow.Ellipsis,
                                            modifier = Modifier.weight(1f, fill = false)
                                        )
                                        if (contact.isBot) {
                                            ChatTypeBadge(chatType = ChatType.BOT)
                                        } else if (contact.isDeviceContact) {
                                            HonestStatusChip(label = "DEVICE", accentColor = ext.subtleText)
                                        }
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
                                    onClick = {
                                        if (secretChatMode && !contact.isDeviceContact && !contact.isBot) {
                                            onStartSecretChat(contact)
                                        } else {
                                            onStartContactChat(contact)
                                        }
                                    },
                                    modifier = Modifier
                                        .minimumInteractiveComponentSize()
                                        .testTag("contact_chat_btn_${contact.id}")
                                ) {
                                    Icon(
                                        imageVector = if (secretChatMode && !contact.isDeviceContact && !contact.isBot) Icons.Filled.Lock else Icons.AutoMirrored.Filled.Chat,
                                        contentDescription = "Message ${contact.displayName}",
                                        tint = if (secretChatMode && !contact.isDeviceContact && !contact.isBot) ext.success else accent
                                    )
                                }
                            }
                            HorizontalDivider(
                                modifier = Modifier.padding(start = 77.dp),
                                thickness = 0.6.dp,
                                color = ext.divider
                            )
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
                Text(stringResource(R.string.contacts_permission_rationale))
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
                    BlackMonogramTile(name = contact.displayName, sizeDp = 58, photoPath = contact.photoPath)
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
                        if (contact.isBlocked) {
                            HonestStatusChip(label = "BLOCKED USER", accentColor = ext.danger)
                        }
                    }
                }

                Text(
                    text = contact.statusNote,
                    style = MaterialTheme.typography.bodyMedium,
                    color = ext.subtleText
                )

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
                        Text("Open Chat")
                    }

                    if (!contact.isDeviceContact && !contact.isBot) {
                        OutlinedButton(
                            onClick = {
                                selectedContact = null
                                onStartSecretChat(contact)
                            },
                            shape = RoundedCornerShape(12.dp),
                            border = BorderStroke(1.dp, ext.success),
                            modifier = Modifier
                                .weight(1f)
                                .minimumInteractiveComponentSize()
                                .testTag("contact_sheet_secret_chat_btn")
                        ) {
                            Icon(Icons.Filled.Lock, contentDescription = null, tint = ext.success)
                            Spacer(modifier = Modifier.width(6.dp))
                            Text("Secret Chat", color = ext.success)
                        }
                    }
                }

                val phoneDigits = contact.usernameOrPhone.filter { it.isDigit() }
                val hasPhone = contact.usernameOrPhone.startsWith("+") || phoneDigits.length >= 6
                val contactUserId = contact.id.toLongOrNull()
                if (!contact.isDeviceContact && !contact.isBot && contactUserId != null) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        Button(
                            onClick = {
                                selectedContact = null
                                onStartTelegramCall(contactUserId, false)
                            },
                            shape = RoundedCornerShape(12.dp),
                            colors = ButtonDefaults.buttonColors(
                                containerColor = ext.cyanAccent,
                                contentColor = if (ext.isDark) Color(0xFF05070A) else Color.White
                            ),
                            modifier = Modifier
                                .weight(1f)
                                .minimumInteractiveComponentSize()
                                .testTag("contact_sheet_tg_call_btn")
                        ) {
                            Icon(Icons.Filled.Call, contentDescription = null)
                            Spacer(modifier = Modifier.width(6.dp))
                            Text("TG Voice", fontWeight = FontWeight.Bold)
                        }
                        OutlinedButton(
                            onClick = {
                                selectedContact = null
                                onStartTelegramCall(contactUserId, true)
                            },
                            shape = RoundedCornerShape(12.dp),
                            border = BorderStroke(1.dp, ext.telegramAccent),
                            modifier = Modifier
                                .weight(1f)
                                .minimumInteractiveComponentSize()
                                .testTag("contact_sheet_tg_video_btn")
                        ) {
                            Icon(Icons.Filled.Videocam, contentDescription = null, tint = ext.telegramAccent)
                            Spacer(modifier = Modifier.width(6.dp))
                            Text("TG Video", color = ext.telegramAccent)
                        }
                    }
                }
                if (hasPhone) {
                    OutlinedButton(
                        onClick = {
                            val tel = if (contact.usernameOrPhone.startsWith("+")) {
                                contact.usernameOrPhone.filter { it.isDigit() || it == '+' }
                            } else {
                                "+$phoneDigits"
                            }
                            runCatching {
                                context.startActivity(
                                    Intent(Intent.ACTION_DIAL, Uri.parse("tel:$tel"))
                                        .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
                                )
                            }.onFailure {
                                Toast.makeText(context, "No dialer app available.", Toast.LENGTH_SHORT).show()
                            }
                        },
                        shape = RoundedCornerShape(12.dp),
                        border = BorderStroke(1.dp, ext.cyanAccent),
                        modifier = Modifier
                            .fillMaxWidth()
                            .minimumInteractiveComponentSize()
                            .testTag("contact_sheet_phone_call_btn")
                    ) {
                        Icon(Icons.Outlined.Call, contentDescription = null, tint = ext.cyanAccent)
                        Spacer(modifier = Modifier.width(6.dp))
                        Text("Phone Call (GSM)", color = ext.cyanAccent)
                    }
                }

                if (!contact.isDeviceContact) {
                    val userId = contact.id.toLongOrNull()
                    if (userId != null) {
                        OutlinedButton(
                            onClick = {
                                selectedContact = null
                                onOpenPeerProfile(userId)
                            },
                            shape = RoundedCornerShape(12.dp),
                            border = BorderStroke(1.dp, ext.cyanAccent.copy(alpha = 0.6f)),
                            modifier = Modifier
                                .fillMaxWidth()
                                .minimumInteractiveComponentSize()
                                .testTag("contact_sheet_view_profile_btn")
                        ) {
                            Icon(Icons.Filled.Person, contentDescription = null, tint = ext.cyanAccent)
                            Spacer(modifier = Modifier.width(6.dp))
                            Text("View Full Profile", color = ext.cyanAccent)
                        }

                        if (!contact.isBot) {
                            val isSaved = userId in state.savedContactIds
                            OutlinedButton(
                                onClick = {
                                    selectedContact = null
                                    if (isSaved) {
                                        onRemoveContact(userId, contact.displayName)
                                    } else {
                                        val parts = contact.displayName.trim().split(" ", limit = 2)
                                        onAddExistingContact(
                                            userId,
                                            parts.getOrElse(0) { contact.displayName },
                                            parts.getOrElse(1) { "" }
                                        )
                                    }
                                },
                                shape = RoundedCornerShape(12.dp),
                                border = BorderStroke(
                                    1.dp,
                                    (if (isSaved) ext.danger else ext.success).copy(alpha = 0.55f)
                                ),
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .minimumInteractiveComponentSize()
                                    .testTag(if (isSaved) "contact_sheet_remove_btn" else "contact_sheet_add_btn")
                            ) {
                                Icon(
                                    imageVector = if (isSaved) Icons.Filled.PersonRemove else Icons.Outlined.PersonAdd,
                                    contentDescription = null,
                                    tint = if (isSaved) ext.danger else ext.success
                                )
                                Spacer(modifier = Modifier.width(6.dp))
                                Text(
                                    text = if (isSaved) "Remove from Contacts" else "Add to Telegram Contacts",
                                    color = if (isSaved) ext.danger else ext.success
                                )
                            }
                        }
                    }

                    OutlinedButton(
                        onClick = {
                            onToggleBlock(contact)
                            selectedContact = null
                        },
                        shape = RoundedCornerShape(12.dp),
                        border = BorderStroke(1.dp, ext.danger.copy(alpha = 0.5f)),
                        modifier = Modifier
                            .fillMaxWidth()
                            .minimumInteractiveComponentSize()
                    ) {
                        Icon(Icons.Filled.Block, contentDescription = null, tint = ext.danger)
                        Spacer(modifier = Modifier.width(6.dp))
                        Text(
                            text = if (contact.isBlocked) "Unblock Telegram User" else "Block Telegram User",
                            color = ext.danger
                        )
                    }
                } else if (state.isTelegramSignedIn) {
                    OutlinedButton(
                        onClick = {
                            val parts = contact.displayName.trim().split(" ", limit = 2)
                            prefillPhoneForAdd = contact.usernameOrPhone
                            prefillFirstForAdd = parts.getOrElse(0) { contact.displayName }
                            prefillLastForAdd = parts.getOrElse(1) { "" }
                            selectedContact = null
                            showAddContactDialog = true
                        },
                        shape = RoundedCornerShape(12.dp),
                        border = BorderStroke(1.dp, ext.success.copy(alpha = 0.6f)),
                        modifier = Modifier
                            .fillMaxWidth()
                            .minimumInteractiveComponentSize()
                            .testTag("contact_sheet_import_to_tg_btn")
                    ) {
                        Icon(Icons.Outlined.PersonAdd, contentDescription = null, tint = ext.success)
                        Spacer(modifier = Modifier.width(6.dp))
                        Text("Add to Telegram Contacts", color = ext.success)
                    }
                }
            }
        }
    }

    if (showAddContactDialog) {
        AddOrEditContactDialog(
            title = "Add Telegram Contact",
            requirePhoneOrUsername = true,
            initialPhoneOrUsername = prefillPhoneForAdd,
            initialFirstName = prefillFirstForAdd,
            initialLastName = prefillLastForAdd,
            confirmLabel = "Add Contact",
            onConfirm = { identifier, first, last ->
                showAddContactDialog = false
                onAddContactByInput(identifier, first, last)
            },
            onDismiss = { showAddContactDialog = false }
        )
    }

    if (state.showPeerProfileSheet) {
        val profile = state.peerProfile
        PeerProfileBottomSheet(
            profile = profile,
            isLoading = state.isLoadingPeerProfile,
            fallbackName = profile?.displayName ?: "Telegram User",
            fallbackPhotoPath = profile?.photoPath,
            canToggleMute = false,
            canStartSecretChat = true,
            peerPosts = state.peerPosts,
            shareableGroupChats = state.shareableGroupChats,
            onDismiss = onDismissPeerProfile,
            onMessageClick = profile?.let { p -> { onOpenChatByUserId(p.userId) } },
            onAddOrEditContact = profile?.let { p -> { first, last -> onAddExistingContact(p.userId, first, last) } },
            onRemoveContact = profile?.let { p -> { onRemoveContact(p.userId, p.displayName) } },
            onToggleBlock = profile?.let { p -> { onToggleBlockByUserId(p.userId, p.isBlocked, p.displayName) } },
            onStartSecretChat = profile?.let { p -> { onStartSecretChatByUserId(p.userId) } },
            onLinkClick = { rawUrl -> onOpenTelegramLink(rawUrl) },
            onOpenMiniApp = profile?.let { p -> { onOpenPeerMiniApp(p.userId, p.displayName, p.botChatId) } },
            onRestartBot = profile?.let { p -> { onRestartBot(p.userId) } },
            onAddBotToGroup = profile?.let { p -> { chatId -> onAddBotToGroup(p.userId, chatId, p.displayName) } },
            onVoiceCallClick = profile?.takeIf { !it.isBot }?.let { p -> { onStartTelegramCall(p.userId, false) } },
            onVideoCallClick = profile?.takeIf { !it.isBot }?.let { p -> { onStartTelegramCall(p.userId, true) } }
        )
    }

    state.activeWebApp?.let { webLaunch ->
        TelegramWebAppDialog(
            launch = webLaunch,
            onClose = onCloseWebApp,
            onOpenExternal = { externalUrl ->
                if (isTelegramLinkUrl(externalUrl)) {
                    onCloseWebApp()
                    onOpenTelegramLink(externalUrl)
                } else {
                    runCatching {
                        context.startActivity(
                            Intent(Intent.ACTION_VIEW, Uri.parse(externalUrl)).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
                        )
                    }.onFailure {
                        Toast.makeText(context, "No browser app found for $externalUrl", Toast.LENGTH_SHORT).show()
                    }
                }
            },
            onOpenTelegramLink = { tgUrl ->
                onCloseWebApp()
                onOpenTelegramLink(tgUrl)
            },
            onSendWebAppData = onSendWebAppData
        )
    }
}

@Preview(showBackground = true)
@Composable
private fun ContactsDarkPreview() {
    BlackMessengerTheme(themePreference = ThemePreference.DARK) {
        ContactsContent(
            state = ContactsUiState(
                isTelegramSignedIn = true
            ),
            onSearchQueryChange = {},
            onSelectFilter = {},
            onRefreshDirectory = {},
            onRequestContactsPermission = {},
            onOpenTelegramAuth = {},
            onOpenPrivacySecurity = {},
            onStartContactChat = {},
            onStartSecretChat = {},
            onOpenPublicChat = {},
            onToggleBlock = {}
        )
    }
}
