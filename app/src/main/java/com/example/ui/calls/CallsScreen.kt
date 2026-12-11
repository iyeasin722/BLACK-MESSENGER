package com.example.ui.calls

import android.content.Context
import android.content.Intent
import android.net.Uri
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
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.Send
import androidx.compose.material.icons.filled.Architecture
import androidx.compose.material.icons.filled.Call
import androidx.compose.material.icons.filled.Key
import androidx.compose.material.icons.filled.Mic
import androidx.compose.material.icons.filled.Search
import androidx.compose.material.icons.outlined.Call
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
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
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.hilt.lifecycle.viewmodel.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.example.R
import com.example.core.designsystem.BannerTone
import com.example.core.designsystem.BlackMastheadBar
import com.example.core.designsystem.BlackMonogramTile
import com.example.core.designsystem.HonestStatusChip
import com.example.core.designsystem.IntegrationBanner
import com.example.core.designsystem.SectionHeader
import com.example.core.designsystem.SignalPulseDot
import com.example.core.model.ChatSummary
import com.example.tdlib.TdLibContact
import com.example.ui.chatdetail.TelegramVoipNoticeDialog
import com.example.ui.theme.LocalBlackExtendedColors

@Composable
fun CallsScreen(
    onBack: () -> Unit = {},
    onOpenTelegramAuth: () -> Unit = {},
    onOpenArchitecture: () -> Unit = {},
    onOpenChat: (ChatSummary) -> Unit = {},
    viewModel: CallsViewModel = hiltViewModel()
) {
    val state by viewModel.uiState.collectAsStateWithLifecycle()
    val context = LocalContext.current

    CallsScreenContent(
        state = state,
        onBack = onBack,
        onOpenTelegramAuth = onOpenTelegramAuth,
        onOpenArchitecture = onOpenArchitecture,
        onSearchQueryChange = viewModel::updateSearchQuery,
        onOpenVoiceChat = onOpenChat,
        onOpenContactVoiceChat = { userId ->
            viewModel.openContactChat(
                userId = userId,
                onChatReady = onOpenChat,
                onError = { msg -> Toast.makeText(context, msg, Toast.LENGTH_SHORT).show() }
            )
        }
    )
}

@Composable
fun CallsScreenContent(
    state: CallsUiState,
    onBack: () -> Unit = {},
    onOpenTelegramAuth: () -> Unit = {},
    onOpenArchitecture: () -> Unit = {},
    onSearchQueryChange: (String) -> Unit = {},
    onOpenVoiceChat: (ChatSummary) -> Unit = {},
    onOpenContactVoiceChat: (Long) -> Unit = {}
) {
    val ext = LocalBlackExtendedColors.current
    val context = LocalContext.current
    var dialNumberInput by remember { mutableStateOf("") }
    var pendingVoipNotice by remember { mutableStateOf<PendingVoipCallInfo?>(null) }

    Scaffold(
        containerColor = ext.voidBackground,
        topBar = {
            BlackMastheadBar(
                title = "CALLS & DIALER",
                subtitle = state.accountLabel.uppercase(),
                showBack = true,
                onBack = onBack,
                backTestTag = "calls_back_btn"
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
                contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 8.dp, bottom = 32.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                item {
                    Surface(
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("calls_phone_dialer_card"),
                        shape = MaterialTheme.shapes.extraLarge,
                        color = ext.cardSurface,
                        border = BorderStroke(1.dp, ext.cyanAccent.copy(alpha = 0.35f))
                    ) {
                        Column(
                            modifier = Modifier.padding(16.dp),
                            verticalArrangement = Arrangement.spacedBy(12.dp)
                        ) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Column {
                                    Text(
                                        text = "Quick Phone Dialer",
                                        style = MaterialTheme.typography.titleMedium,
                                        fontWeight = FontWeight.Bold
                                    )
                                    Text(
                                        text = "Dial any number via device Phone app or Telegram link",
                                        style = MaterialTheme.typography.bodySmall,
                                        color = ext.subtleText
                                    )
                                }
                                HonestStatusChip(label = "READY", accentColor = ext.success)
                            }

                            OutlinedTextField(
                                value = dialNumberInput,
                                onValueChange = { dialNumberInput = it },
                                label = { Text("Phone number") },
                                placeholder = { Text("+8801XXXXXXXXX") },
                                singleLine = true,
                                keyboardOptions = KeyboardOptions(
                                    keyboardType = KeyboardType.Phone,
                                    imeAction = ImeAction.Done
                                ),
                                shape = RoundedCornerShape(12.dp),
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .testTag("calls_dial_number_input")
                            )

                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.spacedBy(10.dp)
                            ) {
                                Button(
                                    onClick = { launchPhoneDialer(context, dialNumberInput) },
                                    enabled = dialNumberInput.any { it.isDigit() },
                                    shape = RoundedCornerShape(12.dp),
                                    colors = ButtonDefaults.buttonColors(
                                        containerColor = ext.cyanAccent,
                                        contentColor = if (ext.isDark) Color(0xFF05070A) else Color.White
                                    ),
                                    modifier = Modifier
                                        .weight(1f)
                                        .minimumInteractiveComponentSize()
                                        .testTag("calls_dial_btn")
                                ) {
                                    Icon(Icons.Outlined.Call, contentDescription = null, modifier = Modifier.size(18.dp))
                                    Spacer(modifier = Modifier.width(6.dp))
                                    Text("Phone Dial", fontWeight = FontWeight.Bold)
                                }
                                OutlinedButton(
                                    onClick = {
                                        val digits = dialNumberInput.filter { it.isDigit() }
                                        if (digits.isEmpty()) {
                                            Toast.makeText(context, "Enter a phone number first.", Toast.LENGTH_SHORT).show()
                                        } else {
                                            pendingVoipNotice = PendingVoipCallInfo(
                                                peerName = if (dialNumberInput.startsWith("+")) dialNumberInput else "+$digits",
                                                phoneDigits = digits,
                                                username = null,
                                                userId = null
                                            )
                                        }
                                    },
                                    enabled = dialNumberInput.any { it.isDigit() },
                                    shape = RoundedCornerShape(12.dp),
                                    border = BorderStroke(1.dp, ext.telegramAccent),
                                    modifier = Modifier
                                        .weight(1f)
                                        .minimumInteractiveComponentSize()
                                        .testTag("calls_tg_dial_btn")
                                ) {
                                    Icon(Icons.AutoMirrored.Filled.Send, contentDescription = null, tint = ext.telegramAccent, modifier = Modifier.size(16.dp))
                                    Spacer(modifier = Modifier.width(6.dp))
                                    Text("Telegram VoIP", color = ext.telegramAccent)
                                }
                            }
                        }
                    }
                }

                item {
                    OutlinedTextField(
                        value = state.searchQuery,
                        onValueChange = onSearchQueryChange,
                        placeholder = { Text("Search contacts by name, phone, or @username...") },
                        leadingIcon = { Icon(Icons.Filled.Search, contentDescription = "Search contacts", tint = ext.cyanAccent) },
                        singleLine = true,
                        shape = RoundedCornerShape(14.dp),
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("calls_search_input")
                    )
                }

                if (state.callableContacts.isNotEmpty()) {
                    item {
                        SectionHeader(
                            title = "Telegram Contacts",
                            subtitle = "${state.callableContacts.size} contacts"
                        )
                    }
                    items(state.callableContacts, key = { "contact_${it.userId}" }) { contact ->
                        CallableContactRow(
                            contact = contact,
                            onPhoneCall = { launchPhoneDialer(context, contact.phoneNumber) },
                            onTelegramCall = {
                                pendingVoipNotice = PendingVoipCallInfo(
                                    peerName = contact.displayName,
                                    phoneDigits = contact.phoneNumber.filter { it.isDigit() },
                                    username = contact.username,
                                    userId = contact.userId
                                )
                            },
                            onVoiceNoteChat = { onOpenContactVoiceChat(contact.userId) }
                        )
                    }
                } else if (state.recentVoiceChats.isNotEmpty()) {
                    item {
                        SectionHeader(
                            title = "Recent Private Chats",
                            subtitle = "Tap mic to send encrypted voice note"
                        )
                    }
                    items(state.recentVoiceChats, key = { "chat_${it.id}" }) { chat ->
                        Surface(
                            modifier = Modifier
                                .fillMaxWidth()
                                .clickable { onOpenVoiceChat(chat) },
                            shape = MaterialTheme.shapes.large,
                            color = ext.cardSurface,
                            border = BorderStroke(1.dp, ext.cardBorder)
                        ) {
                            Row(
                                modifier = Modifier.padding(12.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(12.dp)
                            ) {
                                BlackMonogramTile(
                                    name = chat.title,
                                    sizeDp = 44,
                                    photoPath = chat.photoPath
                                )
                                Column(modifier = Modifier.weight(1f)) {
                                    Text(
                                        text = chat.title,
                                        style = MaterialTheme.typography.titleSmall,
                                        fontWeight = FontWeight.SemiBold,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis
                                    )
                                    Text(
                                        text = "Open chat for Telegram voice notes",
                                        style = MaterialTheme.typography.bodySmall,
                                        color = ext.subtleText,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis
                                    )
                                }
                                IconButton(
                                    onClick = { onOpenVoiceChat(chat) },
                                    modifier = Modifier.minimumInteractiveComponentSize()
                                ) {
                                    Icon(Icons.Filled.Mic, contentDescription = "Open chat voice note", tint = ext.success)
                                }
                            }
                        }
                    }
                }

                item {
                    IntegrationBanner(
                        title = "In-App TDLib MTProto VoIP Boundary",
                        body = stringResource(R.string.calls_future_notice),
                        tone = BannerTone.WARNING
                    )
                }

                item {
                    Surface(
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("telegram_calls_capability_card"),
                        shape = MaterialTheme.shapes.extraLarge,
                        color = ext.cardSurface,
                        border = BorderStroke(1.dp, ext.telegramAccent.copy(alpha = 0.40f))
                    ) {
                        Column(
                            modifier = Modifier.padding(18.dp),
                            verticalArrangement = Arrangement.spacedBy(12.dp)
                        ) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Row(
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                                ) {
                                    Box(
                                        modifier = Modifier
                                            .size(44.dp)
                                            .clip(RoundedCornerShape(14.dp))
                                            .background(ext.warning.copy(alpha = 0.14f)),
                                        contentAlignment = Alignment.Center
                                    ) {
                                        Icon(
                                            imageVector = Icons.Outlined.Call,
                                            contentDescription = "Telegram Calling Status",
                                            tint = ext.warning
                                        )
                                    }
                                    Column {
                                        Text(
                                            text = "Native In-App VoIP Engine",
                                            style = MaterialTheme.typography.titleMedium,
                                            fontWeight = FontWeight.Bold
                                        )
                                        Text(
                                            text = "TDLib ${state.telegramCapability.tdlibVersion} · ${state.connectionState.label}",
                                            style = MaterialTheme.typography.labelSmall,
                                            color = ext.cyanAccent
                                        )
                                    }
                                }
                                SignalPulseDot(
                                    color = if (state.isTelegramReady) ext.success else ext.warning,
                                    isActive = state.isTelegramReady
                                )
                            }

                            HonestStatusChip(
                                label = state.telegramCapability.statusLabel.uppercase(),
                                accentColor = ext.warning
                            )

                            Text(
                                text = state.telegramCapability.technicalBlocker,
                                style = MaterialTheme.typography.bodySmall,
                                color = ext.subtleText
                            )

                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.spacedBy(10.dp)
                            ) {
                                if (!state.isTelegramReady) {
                                    Button(
                                        onClick = onOpenTelegramAuth,
                                        shape = RoundedCornerShape(12.dp),
                                        colors = ButtonDefaults.buttonColors(
                                            containerColor = ext.cyanAccent,
                                            contentColor = if (ext.isDark) Color(0xFF05070A) else Color.White
                                        ),
                                        modifier = Modifier
                                            .weight(1f)
                                            .minimumInteractiveComponentSize()
                                    ) {
                                        Icon(Icons.Filled.Key, contentDescription = null, modifier = Modifier.size(18.dp))
                                        Spacer(modifier = Modifier.width(6.dp))
                                        Text("Telegram Login")
                                    }
                                }
                                OutlinedButton(
                                    onClick = onOpenArchitecture,
                                    shape = RoundedCornerShape(12.dp),
                                    border = BorderStroke(1.dp, ext.cyanAccent),
                                    modifier = Modifier
                                        .weight(1f)
                                        .minimumInteractiveComponentSize()
                                ) {
                                    Icon(Icons.Filled.Architecture, contentDescription = null, tint = ext.cyanAccent, modifier = Modifier.size(18.dp))
                                    Spacer(modifier = Modifier.width(6.dp))
                                    Text("Architecture", color = ext.cyanAccent)
                                }
                            }
                        }
                    }
                }
            }
        }
    }

    pendingVoipNotice?.let { target ->
        val cleanUser = target.username?.trim()?.removePrefix("@")?.takeIf { it.isNotEmpty() }
        val deepLink = when {
            cleanUser != null -> "tg://resolve?domain=$cleanUser"
            target.phoneDigits.isNotEmpty() -> "tg://resolve?phone=${target.phoneDigits}"
            else -> null
        }
        TelegramVoipNoticeDialog(
            peerName = target.peerName,
            phoneDigits = target.phoneDigits,
            telegramDeepLink = deepLink,
            onPhoneDial = if (target.phoneDigits.isNotEmpty()) {
                { launchPhoneDialer(context, target.phoneDigits) }
            } else null,
            onSendVoiceNote = target.userId?.let { uid ->
                { onOpenContactVoiceChat(uid) }
            },
            onOpenOfficialTelegram = { launchTelegramPeerCall(context, target.phoneDigits, target.username) },
            onDismiss = { pendingVoipNotice = null }
        )
    }
}

private data class PendingVoipCallInfo(
    val peerName: String,
    val phoneDigits: String,
    val username: String?,
    val userId: Long?
)

@Composable
private fun CallableContactRow(
    contact: TdLibContact,
    onPhoneCall: () -> Unit,
    onTelegramCall: () -> Unit,
    onVoiceNoteChat: () -> Unit
) {
    val ext = LocalBlackExtendedColors.current
    Surface(
        modifier = Modifier
            .fillMaxWidth()
            .testTag("callable_contact_${contact.userId}"),
        shape = MaterialTheme.shapes.large,
        color = ext.cardSurface,
        border = BorderStroke(1.dp, ext.cardBorder)
    ) {
        Column(modifier = Modifier.fillMaxWidth()) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 12.dp, vertical = 10.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                BlackMonogramTile(
                    name = contact.displayName,
                    sizeDp = 44,
                    photoPath = contact.photoPath
                )
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = contact.displayName,
                        style = MaterialTheme.typography.titleSmall,
                        fontWeight = FontWeight.SemiBold,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                    val meta = listOfNotNull(
                        contact.phoneNumber.takeIf { it.isNotBlank() }?.let {
                            if (it.startsWith("+")) it else "+$it"
                        },
                        contact.username?.let { "@$it" }
                    ).joinToString(" · ").ifBlank { contact.statusLabel }
                    Text(
                        text = meta,
                        style = MaterialTheme.typography.bodySmall,
                        color = ext.subtleText,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }
                if (contact.phoneNumber.isNotBlank()) {
                    IconButton(
                        onClick = onPhoneCall,
                        modifier = Modifier.minimumInteractiveComponentSize()
                    ) {
                        Icon(
                            imageVector = Icons.Outlined.Call,
                            contentDescription = "Dial phone number",
                            tint = ext.success
                        )
                    }
                }
                if (contact.phoneNumber.isNotBlank() || contact.username != null) {
                    IconButton(
                        onClick = onTelegramCall,
                        modifier = Modifier.minimumInteractiveComponentSize()
                    ) {
                        Icon(
                            imageVector = Icons.Filled.Call,
                            contentDescription = "Open Telegram call",
                            tint = ext.cyanAccent
                        )
                    }
                }
                IconButton(
                    onClick = onVoiceNoteChat,
                    modifier = Modifier.minimumInteractiveComponentSize()
                ) {
                    Icon(
                        imageVector = Icons.Filled.Mic,
                        contentDescription = "Send voice note in chat",
                        tint = ext.telegramAccent
                    )
                }
            }
            HorizontalDivider(thickness = 0.4.dp, color = ext.divider)
        }
    }
}

private fun launchPhoneDialer(context: Context, rawPhone: String) {
    val cleaned = rawPhone.filter { it.isDigit() || it == '+' }
    if (cleaned.none { it.isDigit() }) {
        Toast.makeText(context, "Enter a valid phone number to dial.", Toast.LENGTH_SHORT).show()
        return
    }
    val e164 = if (cleaned.startsWith("+")) cleaned else "+$cleaned"
    val opened = runCatching {
        context.startActivity(
            Intent(Intent.ACTION_DIAL, Uri.parse("tel:$e164")).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        )
        true
    }.getOrDefault(false)
    if (!opened) {
        Toast.makeText(context, "No phone dialer app available.", Toast.LENGTH_SHORT).show()
    }
}

private fun launchTelegramPeerCall(context: Context, rawPhone: String?, rawUsername: String?) {
    val cleanUser = rawUsername?.trim()?.removePrefix("@")?.takeIf { it.isNotEmpty() }
    val digits = rawPhone?.filter { it.isDigit() }.orEmpty()
    val deepLink = when {
        cleanUser != null -> "tg://resolve?domain=$cleanUser"
        digits.isNotEmpty() -> "tg://resolve?phone=$digits"
        else -> null
    }
    if (deepLink == null) {
        Toast.makeText(context, "No username or phone number available for Telegram call.", Toast.LENGTH_SHORT).show()
        return
    }
    val opened = runCatching {
        context.startActivity(
            Intent(Intent.ACTION_VIEW, Uri.parse(deepLink)).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        )
        true
    }.getOrDefault(false)
    if (!opened) {
        if (digits.isNotEmpty()) {
            Toast.makeText(
                context,
                "Telegram app is not installed; opening phone dialer instead.",
                Toast.LENGTH_SHORT
            ).show()
            launchPhoneDialer(context, digits)
        } else {
            Toast.makeText(
                context,
                "Install the official Telegram app to place VoIP calls or use Voice Notes in chat.",
                Toast.LENGTH_LONG
            ).show()
        }
    }
}

