package com.example.ui.chatdetail

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.EmojiEmotions
import androidx.compose.material.icons.filled.GifBox
import androidx.compose.material.icons.filled.Timer
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.RadioButton
import androidx.compose.material3.RadioButtonDefaults
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import coil.compose.AsyncImage
import com.example.tdlib.TdLibAnimationUi
import com.example.tdlib.TdLibStickerItem
import com.example.tdlib.TdLibStickerSetUi
import com.example.ui.theme.LocalBlackExtendedColors
import java.io.File as JavaFile

@Composable
fun AutoDeleteTimerDialog(
    currentSeconds: Int,
    accent: Color,
    onSelectDuration: (Int) -> Unit,
    onDismiss: () -> Unit
) {
    val ext = LocalBlackExtendedColors.current
    val options = remember {
        listOf(
            0 to "Off",
            86_400 to "24 hours",
            604_800 to "7 days",
            2_592_000 to "1 month"
        )
    }
    AlertDialog(
        onDismissRequest = onDismiss,
        containerColor = ext.elevatedSurface,
        icon = { Icon(Icons.Filled.Timer, contentDescription = null, tint = accent) },
        title = { Text("Auto-Delete Messages") },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                Text(
                    text = "New messages sent in this chat will be automatically deleted for everyone after:",
                    style = MaterialTheme.typography.bodySmall,
                    color = ext.subtleText
                )
                Spacer(modifier = Modifier.height(6.dp))
                options.forEach { (seconds, label) ->
                    val selected = currentSeconds == seconds
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .minimumInteractiveComponentSize()
                            .clip(RoundedCornerShape(10.dp))
                            .clickable {
                                onSelectDuration(seconds)
                                onDismiss()
                            }
                            .testTag("auto_delete_option_$seconds")
                            .padding(horizontal = 6.dp, vertical = 4.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        RadioButton(
                            selected = selected,
                            onClick = {
                                onSelectDuration(seconds)
                                onDismiss()
                            },
                            colors = RadioButtonDefaults.colors(selectedColor = accent)
                        )
                        Spacer(modifier = Modifier.width(8.dp))
                        Text(
                            text = label,
                            style = MaterialTheme.typography.bodyMedium,
                            color = MaterialTheme.colorScheme.onSurface,
                            fontWeight = if (selected) FontWeight.SemiBold else FontWeight.Normal
                        )
                    }
                }
            }
        },
        confirmButton = {
            TextButton(onClick = onDismiss) {
                Text("Close", color = ext.subtleText)
            }
        }
    )
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun StickerAndGifBottomSheet(
    stickerSets: List<TdLibStickerSetUi>,
    savedAnimations: List<TdLibAnimationUi>,
    isLoading: Boolean,
    accent: Color,
    onSelectSticker: (TdLibStickerItem) -> Unit,
    onSelectAnimation: (TdLibAnimationUi) -> Unit,
    onRetryLoad: () -> Unit,
    onDismiss: () -> Unit
) {
    val ext = LocalBlackExtendedColors.current
    var activeTab by remember { mutableIntStateOf(0) } // 0 = Stickers, 1 = GIFs
    var selectedSetIndex by remember { mutableIntStateOf(0) }
    val safeSetIndex = selectedSetIndex.coerceIn(0, (stickerSets.size - 1).coerceAtLeast(0))

    ModalBottomSheet(
        onDismissRequest = onDismiss,
        containerColor = ext.elevatedSurface
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .navigationBarsPadding()
                .padding(bottom = 12.dp)
        ) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 16.dp, vertical = 4.dp),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                val tabs = listOf(
                    Triple(0, "Stickers", Icons.Filled.EmojiEmotions),
                    Triple(1, "GIFs", Icons.Filled.GifBox)
                )
                tabs.forEach { (idx, label, icon) ->
                    val selected = activeTab == idx
                    Row(
                        modifier = Modifier
                            .weight(1f)
                            .minimumInteractiveComponentSize()
                            .clip(RoundedCornerShape(12.dp))
                            .background(if (selected) accent.copy(alpha = 0.16f) else ext.voidBackground)
                            .border(
                                width = 1.dp,
                                color = if (selected) accent else ext.divider,
                                shape = RoundedCornerShape(12.dp)
                            )
                            .testTag(if (idx == 0) "stickers_tab" else "gifs_tab")
                            .clickable { activeTab = idx }
                            .padding(horizontal = 12.dp, vertical = 8.dp),
                        horizontalArrangement = Arrangement.Center,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Icon(
                            imageVector = icon,
                            contentDescription = null,
                            tint = if (selected) accent else ext.subtleText,
                            modifier = Modifier.size(18.dp)
                        )
                        Spacer(modifier = Modifier.width(6.dp))
                        Text(
                            text = label,
                            style = MaterialTheme.typography.labelLarge,
                            color = if (selected) accent else MaterialTheme.colorScheme.onSurface,
                            fontWeight = if (selected) FontWeight.Bold else FontWeight.Medium
                        )
                    }
                }
            }

            Spacer(modifier = Modifier.height(8.dp))
            HorizontalDivider(thickness = 0.6.dp, color = ext.divider)

            if (isLoading && stickerSets.isEmpty() && savedAnimations.isEmpty()) {
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(240.dp),
                    contentAlignment = Alignment.Center
                ) {
                    CircularProgressIndicator(color = accent)
                }
            } else if (activeTab == 0) {
                if (stickerSets.isEmpty()) {
                    EmptyStickersOrGifsPlaceholder(
                        message = "No installed Telegram sticker packs found.",
                        accent = accent,
                        onRetryLoad = onRetryLoad
                    )
                } else {
                    LazyRow(
                        modifier = Modifier.fillMaxWidth(),
                        contentPadding = PaddingValues(horizontal = 12.dp, vertical = 8.dp),
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        itemsIndexed(stickerSets, key = { _, s -> s.id }) { index, set ->
                            val selected = index == safeSetIndex
                            Box(
                                modifier = Modifier
                                    .minimumInteractiveComponentSize()
                                    .clip(RoundedCornerShape(10.dp))
                                    .background(if (selected) accent.copy(alpha = 0.18f) else ext.voidBackground)
                                    .border(
                                        width = 1.dp,
                                        color = if (selected) accent else ext.divider,
                                        shape = RoundedCornerShape(10.dp)
                                    )
                                    .testTag("sticker_set_tab_${set.id}")
                                    .clickable { selectedSetIndex = index }
                                    .padding(horizontal = 12.dp, vertical = 8.dp),
                                contentAlignment = Alignment.Center
                            ) {
                                Text(
                                    text = set.title,
                                    style = MaterialTheme.typography.labelMedium,
                                    color = if (selected) accent else MaterialTheme.colorScheme.onSurface,
                                    fontWeight = if (selected) FontWeight.Bold else FontWeight.Normal,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                            }
                        }
                    }

                    val currentStickers = stickerSets.getOrNull(safeSetIndex)?.stickers.orEmpty()
                    LazyVerticalGrid(
                        columns = GridCells.Adaptive(minSize = 72.dp),
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(280.dp),
                        contentPadding = PaddingValues(horizontal = 12.dp, vertical = 8.dp),
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        verticalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        items(currentStickers, key = { it.fileId }) { sticker ->
                            val previewPath = sticker.thumbnailLocalPath ?: sticker.localPath?.takeIf { !sticker.isAnimatedTgs && !sticker.isVideoWebm }
                            Box(
                                modifier = Modifier
                                    .aspectRatio(1f)
                                    .minimumInteractiveComponentSize()
                                    .clip(RoundedCornerShape(12.dp))
                                    .background(ext.voidBackground)
                                    .testTag("sticker_item_${sticker.fileId}")
                                    .clickable {
                                        onSelectSticker(sticker)
                                        onDismiss()
                                    },
                                contentAlignment = Alignment.Center
                            ) {
                                if (!previewPath.isNullOrBlank()) {
                                    AsyncImage(
                                        model = JavaFile(previewPath),
                                        contentDescription = "Sticker ${sticker.emoji}",
                                        contentScale = ContentScale.Fit,
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .padding(6.dp)
                                    )
                                } else {
                                    Text(
                                        text = sticker.emoji.ifBlank { "Sticker" },
                                        fontSize = 28.sp
                                    )
                                }
                            }
                        }
                    }
                }
            } else {
                if (savedAnimations.isEmpty()) {
                    EmptyStickersOrGifsPlaceholder(
                        message = "No saved GIFs in your Telegram account yet.",
                        accent = accent,
                        onRetryLoad = onRetryLoad
                    )
                } else {
                    LazyVerticalGrid(
                        columns = GridCells.Adaptive(minSize = 96.dp),
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(300.dp),
                        contentPadding = PaddingValues(horizontal = 12.dp, vertical = 10.dp),
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        verticalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        items(savedAnimations, key = { it.fileId }) { anim ->
                            val previewPath = anim.thumbnailLocalPath ?: anim.localPath
                            Box(
                                modifier = Modifier
                                    .aspectRatio(1.2f)
                                    .minimumInteractiveComponentSize()
                                    .clip(RoundedCornerShape(12.dp))
                                    .background(ext.voidBackground)
                                    .border(0.6.dp, ext.divider, RoundedCornerShape(12.dp))
                                    .testTag("gif_item_${anim.fileId}")
                                    .clickable {
                                        onSelectAnimation(anim)
                                        onDismiss()
                                    },
                                contentAlignment = Alignment.Center
                            ) {
                                if (!previewPath.isNullOrBlank()) {
                                    AsyncImage(
                                        model = JavaFile(previewPath),
                                        contentDescription = "Saved GIF",
                                        contentScale = ContentScale.Crop,
                                        modifier = Modifier.fillMaxWidth()
                                    )
                                }
                                Box(
                                    modifier = Modifier
                                        .align(Alignment.BottomStart)
                                        .padding(6.dp)
                                        .clip(RoundedCornerShape(6.dp))
                                        .background(Color.Black.copy(alpha = 0.6f))
                                        .padding(horizontal = 5.dp, vertical = 2.dp)
                                ) {
                                    Text(
                                        text = if (anim.durationSec > 0) "GIF · ${anim.durationSec}s" else "GIF",
                                        style = MaterialTheme.typography.labelSmall,
                                        color = Color.White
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
private fun EmptyStickersOrGifsPlaceholder(
    message: String,
    accent: Color,
    onRetryLoad: () -> Unit
) {
    val ext = LocalBlackExtendedColors.current
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .height(240.dp)
            .padding(24.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.Center
    ) {
        Text(
            text = message,
            style = MaterialTheme.typography.bodyMedium,
            color = ext.subtleText
        )
        Spacer(modifier = Modifier.height(10.dp))
        TextButton(onClick = onRetryLoad) {
            Text("Refresh from Telegram", color = accent)
        }
    }
}
