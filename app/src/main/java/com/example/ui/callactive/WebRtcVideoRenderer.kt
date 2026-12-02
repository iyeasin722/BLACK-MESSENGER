package com.example.ui.callactive

import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.viewinterop.AndroidView
import org.webrtc.EglBase
import org.webrtc.RendererCommon
import org.webrtc.SurfaceViewRenderer
import org.webrtc.VideoTrack

@Composable
fun WebRtcVideoRenderer(
    videoTrack: VideoTrack?,
    eglContext: EglBase.Context?,
    mirror: Boolean,
    isOverlayPip: Boolean = false,
    modifier: Modifier = Modifier
) {
    val context = LocalContext.current
    val renderer = remember(context) { SurfaceViewRenderer(context) }

    DisposableEffect(renderer, eglContext) {
        if (eglContext != null) {
            runCatching {
                renderer.init(eglContext, null)
                renderer.setScalingType(RendererCommon.ScalingType.SCALE_ASPECT_FILL)
                renderer.setEnableHardwareScaler(true)
                renderer.setZOrderMediaOverlay(isOverlayPip)
            }
        }
        onDispose {
            runCatching { renderer.release() }
        }
    }

    DisposableEffect(renderer, videoTrack) {
        if (videoTrack != null) {
            runCatching { videoTrack.addSink(renderer) }
        }
        onDispose {
            if (videoTrack != null) {
                runCatching { videoTrack.removeSink(renderer) }
            }
        }
    }

    AndroidView(
        factory = { renderer },
        update = { view ->
            view.setMirror(mirror)
        },
        modifier = modifier
    )
}
