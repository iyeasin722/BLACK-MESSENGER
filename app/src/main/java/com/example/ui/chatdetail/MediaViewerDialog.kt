package com.example.ui.chatdetail

import android.content.ContentValues
import android.content.Context
import android.content.Intent
import android.graphics.BitmapFactory
import android.net.Uri
import android.os.Build
import android.os.Environment
import android.provider.MediaStore
import android.view.ViewGroup
import android.widget.Toast
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.gestures.detectTransformGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.automirrored.filled.VolumeOff
import androidx.compose.material.icons.automirrored.filled.VolumeUp
import androidx.compose.material.icons.filled.CloudDownload
import androidx.compose.material.icons.filled.Download
import androidx.compose.material.icons.filled.Lock
import androidx.compose.material.icons.filled.Movie
import androidx.compose.material.icons.filled.Pause
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.filled.Share
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Slider
import androidx.compose.material3.SliderDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.viewinterop.AndroidView
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import androidx.core.content.FileProvider
import androidx.media3.common.C
import androidx.media3.common.MediaItem
import androidx.media3.common.PlaybackException
import androidx.media3.common.Player
import androidx.media3.exoplayer.ExoPlayer
import androidx.media3.ui.AspectRatioFrameLayout
import androidx.media3.ui.PlayerView
import com.example.core.model.AttachmentKind
import com.example.core.model.ChatMessage
import com.example.tdlib.formatByteSize
import com.example.ui.theme.LocalBlackExtendedColors
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.io.File
import java.util.Locale

@Composable
internal fun MediaViewerDialog(
    message: ChatMessage,
    onDismiss: () -> Unit,
    onRequestDownload: (ChatMessage) -> Unit,
    onOpenInVideoPlayer: ((ChatMessage) -> Unit)? = null
) {
    val context = LocalContext.current
    val ext = LocalBlackExtendedColors.current
    val scope = rememberCoroutineScope()
    val kind = message.attachmentKind ?: AttachmentKind.IMAGE
    val localFile = remember(message.localFilePath) {
        message.localFilePath?.let { File(it) }?.takeIf { it.exists() }
    }

    LaunchedEffect(message.id, localFile) {
        if (localFile == null && message.tdFileId != null && !message.isDownloading) {
            onRequestDownload(message)
        }
    }

    Dialog(
        onDismissRequest = onDismiss,
        properties = DialogProperties(
            usePlatformDefaultWidth = false,
            dismissOnBackPress = true,
            dismissOnClickOutside = false
        )
    ) {
        Box(
            modifier = Modifier
                .fillMaxSize()
                .background(Color.Black)
        ) {
            when {
                localFile == null -> {
                    MediaDownloadPlaceholder(
                        message = message,
                        accent = ext.cyanAccent,
                        onRequestDownload = { onRequestDownload(message) }
                    )
                }
                kind == AttachmentKind.VIDEO -> {
                    FullScreenVideoPlayer(
                        videoFile = localFile,
                        isLooping = message.isAnimation,
                        mimeType = message.attachmentMimeType ?: "video/mp4",
                        accent = ext.cyanAccent
                    )
                }
                else -> {
                    ZoomablePhotoCanvas(
                        photoFile = localFile,
                        mimeType = message.attachmentMimeType ?: "image/*",
                        contentDescription = message.attachmentName ?: "Telegram photo",
                        accent = ext.cyanAccent
                    )
                }
            }

            // Top overlay toolbar
            Surface(
                modifier = Modifier
                    .fillMaxWidth()
                    .align(Alignment.TopCenter),
                color = Color.Black.copy(alpha = 0.62f)
            ) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .statusBarsPadding()
                        .padding(horizontal = 6.dp, vertical = 6.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    IconButton(
                        onClick = onDismiss,
                        modifier = Modifier
                            .minimumInteractiveComponentSize()
                            .testTag("media_viewer_close_btn")
                    ) {
                        Icon(
                            imageVector = Icons.AutoMirrored.Filled.ArrowBack,
                            contentDescription = "Close media viewer",
                            tint = Color.White
                        )
                    }
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = message.senderName,
                            style = MaterialTheme.typography.titleSmall,
                            color = Color.White,
                            fontWeight = FontWeight.Bold,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                        Text(
                            text = buildString {
                                append(message.timestampLabel)
                                message.attachmentSizeBytes?.takeIf { it > 0L }?.let {
                                    append(" · ")
                                    append(formatByteSize(it))
                                }
                            },
                            style = MaterialTheme.typography.labelSmall,
                            color = Color.White.copy(alpha = 0.72f),
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                    if (kind == AttachmentKind.VIDEO && onOpenInVideoPlayer != null) {
                        IconButton(
                            onClick = {
                                onDismiss()
                                onOpenInVideoPlayer(message)
                            },
                            modifier = Modifier
                                .minimumInteractiveComponentSize()
                                .testTag("media_viewer_open_black_player_btn")
                        ) {
                            Icon(
                                imageVector = Icons.Filled.Movie,
                                contentDescription = "Open in BLACK VIDEO PLAYER",
                                tint = ext.cyanAccent
                            )
                        }
                    }
                    if (message.hasProtectedContent) {
                        Surface(
                            shape = RoundedCornerShape(8.dp),
                            color = Color(0xFFF59E0B).copy(alpha = 0.2f),
                            border = BorderStroke(0.8.dp, Color(0xFFF59E0B).copy(alpha = 0.65f)),
                            modifier = Modifier
                                .padding(end = 6.dp)
                                .testTag("media_viewer_protected_badge")
                        ) {
                            Row(
                                modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(4.dp)
                            ) {
                                Icon(
                                    imageVector = Icons.Filled.Lock,
                                    contentDescription = "Protected content",
                                    tint = Color(0xFFF59E0B),
                                    modifier = Modifier.size(13.dp)
                                )
                                Text(
                                    text = "Protected",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = Color(0xFFF59E0B)
                                )
                            }
                        }
                    } else if (localFile != null) {
                        IconButton(
                            onClick = {
                                scope.launch {
                                    val saved = saveMediaToGallery(
                                        context = context,
                                        file = localFile,
                                        isVideo = kind == AttachmentKind.VIDEO,
                                        mimeType = message.attachmentMimeType
                                            ?: if (kind == AttachmentKind.VIDEO) "video/mp4" else "image/jpeg",
                                        displayName = message.attachmentName ?: localFile.name
                                    )
                                    Toast.makeText(
                                        context,
                                        if (saved) "Saved to Gallery" else "Could not save media",
                                        Toast.LENGTH_SHORT
                                    ).show()
                                }
                            },
                            modifier = Modifier
                                .minimumInteractiveComponentSize()
                                .testTag("media_viewer_save_btn")
                        ) {
                            Icon(
                                imageVector = Icons.Filled.Download,
                                contentDescription = "Save to gallery",
                                tint = Color.White
                            )
                        }
                        IconButton(
                            onClick = {
                                shareLocalMediaFile(
                                    context = context,
                                    file = localFile,
                                    mimeType = message.attachmentMimeType
                                        ?: if (kind == AttachmentKind.VIDEO) "video/mp4" else "image/jpeg"
                                )
                            },
                            modifier = Modifier
                                .minimumInteractiveComponentSize()
                                .testTag("media_viewer_share_btn")
                        ) {
                            Icon(
                                imageVector = Icons.Filled.Share,
                                contentDescription = "Share media",
                                tint = Color.White
                            )
                        }
                    }
                }
            }

            if (message.text.isNotBlank()) {
                Surface(
                    modifier = Modifier
                        .fillMaxWidth()
                        .align(Alignment.BottomCenter)
                        .padding(bottom = if (kind == AttachmentKind.VIDEO && localFile != null) 96.dp else 0.dp),
                    color = Color.Black.copy(alpha = 0.58f)
                ) {
                    Text(
                        text = message.text,
                        style = MaterialTheme.typography.bodyMedium,
                        color = Color.White,
                        modifier = Modifier
                            .navigationBarsPadding()
                            .padding(horizontal = 16.dp, vertical = 12.dp)
                    )
                }
            }
        }
    }
}

private sealed interface PhotoDecodeState {
    data object Loading : PhotoDecodeState
    data class Loaded(val bitmap: ImageBitmap) : PhotoDecodeState
    data object Failed : PhotoDecodeState
}

@Composable
private fun ZoomablePhotoCanvas(
    photoFile: File,
    mimeType: String,
    contentDescription: String,
    accent: Color
) {
    val context = LocalContext.current
    val decodeState by produceState<PhotoDecodeState>(
        initialValue = PhotoDecodeState.Loading,
        key1 = photoFile.absolutePath,
        key2 = photoFile.length()
    ) {
        value = withContext(Dispatchers.IO) {
            val decoded = runCatching {
                decodeSampledImageBitmap(photoFile, maxDimensionPx = 2048)
            }.getOrNull()
            if (decoded != null) PhotoDecodeState.Loaded(decoded) else PhotoDecodeState.Failed
        }
    }
    var scale by remember(photoFile.absolutePath) { mutableFloatStateOf(1f) }
    var offset by remember(photoFile.absolutePath) { mutableStateOf(Offset.Zero) }

    Box(
        modifier = Modifier
            .fillMaxSize()
            .pointerInput(photoFile.absolutePath) {
                detectTapGestures(
                    onDoubleTap = {
                        if (scale > 1.2f) {
                            scale = 1f
                            offset = Offset.Zero
                        } else {
                            scale = 2.5f
                        }
                    }
                )
            }
            .pointerInput(photoFile.absolutePath) {
                detectTransformGestures { _, pan, zoom, _ ->
                    val nextScale = (scale * zoom).coerceIn(1f, 5f)
                    scale = nextScale
                    offset = if (nextScale <= 1.02f) {
                        Offset.Zero
                    } else {
                        offset + pan
                    }
                }
            },
        contentAlignment = Alignment.Center
    ) {
        when (val state = decodeState) {
            PhotoDecodeState.Loading -> {
                CircularProgressIndicator(color = Color.White)
            }
            is PhotoDecodeState.Loaded -> {
                Image(
                    bitmap = state.bitmap,
                    contentDescription = contentDescription,
                    contentScale = ContentScale.Fit,
                    modifier = Modifier
                        .fillMaxSize()
                        .graphicsLayer {
                            scaleX = scale
                            scaleY = scale
                            translationX = offset.x
                            translationY = offset.y
                        }
                )
            }
            PhotoDecodeState.Failed -> {
                Column(
                    modifier = Modifier.padding(24.dp),
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    Text(
                        text = "Unable to preview this image in-app.",
                        style = MaterialTheme.typography.titleSmall,
                        color = Color.White
                    )
                    Button(
                        onClick = { openLocalDocumentFile(context, photoFile, mimeType) },
                        colors = ButtonDefaults.buttonColors(containerColor = accent, contentColor = Color.Black),
                        modifier = Modifier
                            .minimumInteractiveComponentSize()
                            .testTag("photo_open_external_btn")
                    ) {
                        Text("Open with External App")
                    }
                }
            }
        }
    }
}

private fun decodeSampledImageBitmap(file: File, maxDimensionPx: Int): ImageBitmap? {
    if (!file.exists() || file.length() <= 0L) return null
    val bounds = BitmapFactory.Options().apply { inJustDecodeBounds = true }
    BitmapFactory.decodeFile(file.absolutePath, bounds)
    if (bounds.outWidth <= 0 || bounds.outHeight <= 0) {
        return BitmapFactory.decodeFile(file.absolutePath)?.asImageBitmap()
    }
    var sampleSize = 1
    while (
        (bounds.outWidth / sampleSize) > maxDimensionPx ||
        (bounds.outHeight / sampleSize) > maxDimensionPx
    ) {
        sampleSize *= 2
    }
    val opts = BitmapFactory.Options().apply { inSampleSize = sampleSize.coerceAtLeast(1) }
    return BitmapFactory.decodeFile(file.absolutePath, opts)?.asImageBitmap()
}

@androidx.annotation.OptIn(androidx.media3.common.util.UnstableApi::class)
@Composable
private fun FullScreenVideoPlayer(
    videoFile: File,
    isLooping: Boolean,
    mimeType: String,
    accent: Color
) {
    val context = LocalContext.current
    var isPlaying by remember { mutableStateOf(true) }
    var isMuted by remember { mutableStateOf(isLooping) }
    var durationMs by remember { mutableIntStateOf(0) }
    var positionMs by remember { mutableIntStateOf(0) }
    var playbackError by remember(videoFile.absolutePath) { mutableStateOf(false) }

    val exoPlayer = remember(videoFile.absolutePath) {
        ExoPlayer.Builder(context).build().apply {
            setMediaItem(
                MediaItem.Builder()
                    .setUri(Uri.fromFile(videoFile))
                    .setMimeType(mimeType.takeIf { it.startsWith("video/") })
                    .build()
            )
            repeatMode = if (isLooping) Player.REPEAT_MODE_ONE else Player.REPEAT_MODE_OFF
            volume = if (isMuted) 0f else 1f
            prepare()
            playWhenReady = true
        }
    }

    LaunchedEffect(exoPlayer) {
        val listener = object : Player.Listener {
            override fun onIsPlayingChanged(playing: Boolean) {
                isPlaying = playing
            }

            override fun onPlaybackStateChanged(playbackState: Int) {
                if (playbackState == Player.STATE_READY) {
                    val d = exoPlayer.duration
                    if (d > 0L && d != C.TIME_UNSET) durationMs = d.toInt()
                } else if (playbackState == Player.STATE_ENDED && !isLooping) {
                    isPlaying = false
                }
            }

            override fun onPlayerError(error: PlaybackException) {
                playbackError = true
                isPlaying = false
            }
        }
        exoPlayer.addListener(listener)
        while (isActive) {
            val d = exoPlayer.duration
            if (d > 0L && d != C.TIME_UNSET) durationMs = d.toInt()
            positionMs = exoPlayer.currentPosition.coerceAtLeast(0L).toInt()
            delay(250L)
        }
    }

    DisposableEffect(exoPlayer) {
        onDispose {
            exoPlayer.release()
        }
    }

    Box(modifier = Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
        if (playbackError) {
            Column(
                modifier = Modifier.padding(24.dp),
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                Text(
                    text = "This video codec could not be decoded on this device.",
                    style = MaterialTheme.typography.titleSmall,
                    color = Color.White
                )
                Button(
                    onClick = { openLocalDocumentFile(context, videoFile, mimeType) },
                    colors = ButtonDefaults.buttonColors(containerColor = accent, contentColor = Color.Black),
                    modifier = Modifier
                        .minimumInteractiveComponentSize()
                        .testTag("video_open_external_btn")
                ) {
                    Text("Open in External Player")
                }
            }
        } else {
            AndroidView(
                modifier = Modifier.fillMaxSize(),
                factory = { ctx ->
                    PlayerView(ctx).apply {
                        player = exoPlayer
                        useController = false
                        resizeMode = AspectRatioFrameLayout.RESIZE_MODE_FIT
                        layoutParams = ViewGroup.LayoutParams(
                            ViewGroup.LayoutParams.MATCH_PARENT,
                            ViewGroup.LayoutParams.MATCH_PARENT
                        )
                    }
                }
            )
        }

        // Bottom playback controls
        Surface(
            modifier = Modifier
                .fillMaxWidth()
                .align(Alignment.BottomCenter),
            color = Color.Black.copy(alpha = 0.68f)
        ) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .navigationBarsPadding()
                    .padding(horizontal = 16.dp, vertical = 10.dp),
                verticalArrangement = Arrangement.spacedBy(4.dp)
            ) {
                if (durationMs > 0) {
                    Slider(
                        value = positionMs.coerceIn(0, durationMs).toFloat(),
                        onValueChange = { target ->
                            val targetInt = target.toInt()
                            positionMs = targetInt
                            exoPlayer.seekTo(targetInt.toLong())
                        },
                        valueRange = 0f..durationMs.toFloat(),
                        colors = SliderDefaults.colors(
                            thumbColor = accent,
                            activeTrackColor = accent,
                            inactiveTrackColor = Color.White.copy(alpha = 0.28f)
                        )
                    )
                }
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        IconButton(
                            onClick = {
                                if (exoPlayer.isPlaying) {
                                    exoPlayer.pause()
                                    isPlaying = false
                                } else {
                                    if (durationMs > 0 && positionMs >= durationMs - 250) {
                                        exoPlayer.seekTo(0L)
                                    }
                                    exoPlayer.play()
                                    isPlaying = true
                                }
                            },
                            modifier = Modifier
                                .minimumInteractiveComponentSize()
                                .clip(CircleShape)
                                .background(accent.copy(alpha = 0.22f))
                                .testTag("video_play_pause_btn")
                        ) {
                            Icon(
                                imageVector = if (isPlaying) Icons.Filled.Pause else Icons.Filled.PlayArrow,
                                contentDescription = if (isPlaying) "Pause video" else "Play video",
                                tint = Color.White
                            )
                        }
                        Spacer(modifier = Modifier.width(12.dp))
                        Text(
                            text = "${formatDurationMs(positionMs)} / ${formatDurationMs(durationMs)}",
                            style = MaterialTheme.typography.labelMedium,
                            color = Color.White
                        )
                    }
                    IconButton(
                        onClick = {
                            isMuted = !isMuted
                            exoPlayer.volume = if (isMuted) 0f else 1f
                        },
                        modifier = Modifier
                            .minimumInteractiveComponentSize()
                            .testTag("video_mute_btn")
                    ) {
                        Icon(
                            imageVector = if (isMuted) Icons.AutoMirrored.Filled.VolumeOff else Icons.AutoMirrored.Filled.VolumeUp,
                            contentDescription = if (isMuted) "Unmute video" else "Mute video",
                            tint = Color.White
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun MediaDownloadPlaceholder(
    message: ChatMessage,
    accent: Color,
    onRequestDownload: () -> Unit
) {
    val total = message.attachmentSizeBytes ?: 0L
    val downloaded = message.transferredBytes ?: 0L
    val fraction = if (total > 0L) (downloaded.toFloat() / total.toFloat()).coerceIn(0f, 1f) else 0f

    Column(
        modifier = Modifier
            .fillMaxSize()
            .padding(28.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.Center
    ) {
        if (message.isDownloading) {
            CircularProgressIndicator(color = accent)
            Spacer(modifier = Modifier.height(14.dp))
            Text(
                text = "Downloading from Telegram MTProto...",
                style = MaterialTheme.typography.titleSmall,
                color = Color.White
            )
            if (total > 0L) {
                Spacer(modifier = Modifier.height(8.dp))
                LinearProgressIndicator(
                    progress = { fraction },
                    modifier = Modifier
                        .fillMaxWidth(0.75f)
                        .height(6.dp)
                        .clip(RoundedCornerShape(3.dp)),
                    color = accent,
                    trackColor = Color.White.copy(alpha = 0.2f)
                )
                Spacer(modifier = Modifier.height(6.dp))
                Text(
                    text = "${formatByteSize(downloaded)} / ${formatByteSize(total)}",
                    style = MaterialTheme.typography.labelSmall,
                    color = Color.White.copy(alpha = 0.78f)
                )
            }
        } else {
            Icon(
                imageVector = Icons.Filled.CloudDownload,
                contentDescription = "Download media",
                tint = accent,
                modifier = Modifier.size(48.dp)
            )
            Spacer(modifier = Modifier.height(12.dp))
            Text(
                text = message.attachmentName ?: "Telegram Media",
                style = MaterialTheme.typography.titleSmall,
                color = Color.White
            )
            Spacer(modifier = Modifier.height(12.dp))
            Button(
                onClick = onRequestDownload,
                colors = ButtonDefaults.buttonColors(containerColor = accent, contentColor = Color.Black),
                modifier = Modifier.minimumInteractiveComponentSize()
            ) {
                Text("Download (${formatByteSize(total)})")
            }
        }
    }
}

private fun formatDurationMs(ms: Int): String {
    val totalSec = (ms / 1000).coerceAtLeast(0)
    val mins = totalSec / 60
    val secs = totalSec % 60
    return String.format(Locale.US, "%d:%02d", mins, secs)
}

internal fun shareLocalMediaFile(context: Context, file: File, mimeType: String) {
    runCatching {
        val uri = FileProvider.getUriForFile(context, "${context.packageName}.fileprovider", file)
        val intent = Intent(Intent.ACTION_SEND).apply {
            type = mimeType.ifBlank { "*/*" }
            putExtra(Intent.EXTRA_STREAM, uri)
            addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
        }
        context.startActivity(Intent.createChooser(intent, "Share via"))
    }.onFailure {
        Toast.makeText(context, "Unable to share file: ${it.message}", Toast.LENGTH_SHORT).show()
    }
}

internal fun openLocalDocumentFile(context: Context, file: File, mimeType: String) {
    runCatching {
        val uri = FileProvider.getUriForFile(context, "${context.packageName}.fileprovider", file)
        val intent = Intent(Intent.ACTION_VIEW).apply {
            setDataAndType(uri, mimeType.ifBlank { "*/*" })
            addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
        }
        context.startActivity(Intent.createChooser(intent, "Open document"))
    }.onFailure {
        shareLocalMediaFile(context, file, mimeType)
    }
}

internal suspend fun saveMediaToGallery(
    context: Context,
    file: File,
    isVideo: Boolean,
    mimeType: String,
    displayName: String
): Boolean = withContext(Dispatchers.IO) {
    if (!file.exists()) return@withContext false
    if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
        val resolver = context.contentResolver
        val collection = if (isVideo) {
            MediaStore.Video.Media.getContentUri(MediaStore.VOLUME_EXTERNAL_PRIMARY)
        } else {
            MediaStore.Images.Media.getContentUri(MediaStore.VOLUME_EXTERNAL_PRIMARY)
        }
        val relDir = if (isVideo) {
            "${Environment.DIRECTORY_MOVIES}/BLACK MESSENGER"
        } else {
            "${Environment.DIRECTORY_PICTURES}/BLACK MESSENGER"
        }
        val values = ContentValues().apply {
            put(MediaStore.MediaColumns.DISPLAY_NAME, displayName)
            put(MediaStore.MediaColumns.MIME_TYPE, mimeType)
            put(MediaStore.MediaColumns.RELATIVE_PATH, relDir)
            put(MediaStore.MediaColumns.IS_PENDING, 1)
        }
        val uri = resolver.insert(collection, values) ?: return@withContext false
        return@withContext runCatching {
            resolver.openOutputStream(uri)?.use { out ->
                file.inputStream().use { input -> input.copyTo(out) }
            } ?: error("Output stream unavailable")
            values.clear()
            values.put(MediaStore.MediaColumns.IS_PENDING, 0)
            resolver.update(uri, values, null, null)
            true
        }.getOrElse {
            runCatching { resolver.delete(uri, null, null) }
            false
        }
    } else {
        // Pre-Android 10: share intent avoids requiring legacy WRITE_EXTERNAL_STORAGE
        withContext(Dispatchers.Main) {
            shareLocalMediaFile(context, file, mimeType)
        }
        true
    }
}
