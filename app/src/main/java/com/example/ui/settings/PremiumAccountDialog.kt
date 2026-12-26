package com.example.ui.settings

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.PersonAdd
import androidx.compose.material.icons.filled.Star
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.example.core.designsystem.HonestStatusChip
import com.example.ui.theme.LocalBlackExtendedColors

private val PremiumPerkTitles = listOf(
    "4 GB full-resolution cloud uploads & priority downloads",
    "HD video streaming & faster media sync",
    "Verified Premium star badge across profiles & accounts",
    "Expanded pinned chats, folders & saved collections"
)

@Composable
internal fun PremiumAccountDialog(
    displayName: String,
    isSignedIn: Boolean,
    isPremium: Boolean,
    premiumAccountsCount: Int,
    onOpenAddAccount: () -> Unit,
    onDismiss: () -> Unit
) {
    val ext = LocalBlackExtendedColors.current
    val statusLabel = when {
        !isSignedIn -> "NOT SIGNED IN"
        isPremium -> "PREMIUM ACTIVE"
        else -> "STANDARD"
    }
    val statusColor = when {
        !isSignedIn -> ext.subtleText
        isPremium -> ext.warning
        else -> ext.cyanAccent
    }

    AlertDialog(
        onDismissRequest = onDismiss,
        containerColor = ext.elevatedSurface,
        title = {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                Box(
                    modifier = Modifier
                        .size(34.dp)
                        .clip(CircleShape)
                        .background(ext.warning.copy(alpha = 0.16f)),
                    contentAlignment = Alignment.Center
                ) {
                    Icon(
                        imageVector = Icons.Filled.Star,
                        contentDescription = "Premium Account",
                        tint = ext.warning,
                        modifier = Modifier.size(20.dp)
                    )
                }
                Text(
                    text = "Premium Account",
                    style = MaterialTheme.typography.titleLarge,
                    fontWeight = FontWeight.Bold
                )
            }
        },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                Surface(
                    shape = RoundedCornerShape(12.dp),
                    color = ext.cardSurface,
                    border = BorderStroke(1.dp, ext.cardBorder),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 12.dp, vertical = 10.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        Column(
                            modifier = Modifier.weight(1f),
                            verticalArrangement = Arrangement.spacedBy(2.dp)
                        ) {
                            Text(
                                text = displayName,
                                style = MaterialTheme.typography.bodyLarge,
                                fontWeight = FontWeight.SemiBold,
                                color = MaterialTheme.colorScheme.onSurface
                            )
                            Text(
                                text = if (premiumAccountsCount > 0) {
                                    "$premiumAccountsCount saved Premium account(s)"
                                } else {
                                    "Synced directly from Telegram TDLib"
                                },
                                style = MaterialTheme.typography.bodySmall,
                                color = ext.subtleText
                            )
                        }
                        HonestStatusChip(label = statusLabel, accentColor = statusColor)
                    }
                }

                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    PremiumPerkTitles.forEach { perk ->
                        Row(
                            verticalAlignment = Alignment.Top,
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            Icon(
                                imageVector = Icons.Filled.CheckCircle,
                                contentDescription = null,
                                tint = if (isPremium) ext.warning else ext.cyanAccent,
                                modifier = Modifier
                                    .padding(top = 2.dp)
                                    .size(16.dp)
                            )
                            Text(
                                text = perk,
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurface
                            )
                        }
                    }
                }

                Text(
                    text = "Premium status syncs automatically from your official Telegram account via TDLib. " +
                        "Add a Telegram Premium account to unlock its badge and perks with no duplicate billing.",
                    style = MaterialTheme.typography.bodySmall,
                    color = ext.subtleText
                )
            }
        },
        confirmButton = {
            Button(
                onClick = onOpenAddAccount,
                colors = ButtonDefaults.buttonColors(
                    containerColor = ext.cyanAccent,
                    contentColor = if (ext.isDark) Color(0xFF05070A) else Color.White
                ),
                modifier = Modifier
                    .minimumInteractiveComponentSize()
                    .testTag("premium_add_account_btn")
            ) {
                Icon(
                    imageVector = Icons.Filled.PersonAdd,
                    contentDescription = null,
                    modifier = Modifier.size(16.dp)
                )
                Spacer(modifier = Modifier.width(6.dp))
                Text(if (isSignedIn) "Add Account" else "Sign In")
            }
        },
        dismissButton = {
            TextButton(
                onClick = onDismiss,
                modifier = Modifier.minimumInteractiveComponentSize()
            ) {
                Text("Close", color = ext.subtleText)
            }
        }
    )
}
