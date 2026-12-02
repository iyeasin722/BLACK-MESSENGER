package com.example.ui.callactive

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.example.call.model.CallControlState
import com.example.call.model.CallState
import com.example.call.model.CallType
import com.example.call.repository.BlackCallRepository
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch
import org.webrtc.EglBase
import org.webrtc.VideoTrack
import javax.inject.Inject

@HiltViewModel
class CallViewModel @Inject constructor(
    private val callRepository: BlackCallRepository
) : ViewModel() {

    val callState: StateFlow<CallState> = callRepository.callState
    val controlState: StateFlow<CallControlState> = callRepository.controlState
    val localVideoTrack: StateFlow<VideoTrack?> = callRepository.localVideoTrack
    val remoteVideoTrack: StateFlow<VideoTrack?> = callRepository.remoteVideoTrack
    val eglContext: EglBase.Context? get() = callRepository.eglContext

    private val _callFeedback = MutableStateFlow<String?>(null)
    val callFeedback: StateFlow<String?> = _callFeedback.asStateFlow()

    fun startDirectCall(
        calleeId: String?,
        calleeUsername: String?,
        peerDisplayName: String,
        conversationId: String?,
        callType: CallType,
        onStarted: () -> Unit = {}
    ) {
        viewModelScope.launch {
            _callFeedback.value = null
            val res = callRepository.startOutgoingCall(
                calleeId = calleeId,
                calleeUsername = calleeUsername,
                peerDisplayName = peerDisplayName,
                conversationId = conversationId,
                callType = callType
            )
            res.onSuccess { onStarted() }
                .onFailure { err -> _callFeedback.value = err.message ?: "Unable to start BLACK call." }
        }
    }

    fun acceptIncomingCall(cameraPermissionGranted: Boolean) {
        viewModelScope.launch {
            _callFeedback.value = null
            val res = callRepository.acceptIncomingCall()
            if (res.isSuccess && !cameraPermissionGranted) {
                val active = callRepository.callState.value
                val isVideo = (active as? CallState.Connecting)?.callType == CallType.VIDEO
                if (isVideo) {
                    callRepository.toggleCamera()
                    _callFeedback.value = "Camera permission denied — joined with audio only."
                }
            }
            res.onFailure { err ->
                _callFeedback.value = err.message ?: "Unable to accept call."
            }
        }
    }

    fun rejectIncomingCall() {
        viewModelScope.launch {
            callRepository.rejectIncomingCall("REJECTED")
        }
    }

    fun onIncomingPermissionDenied() {
        viewModelScope.launch {
            _callFeedback.value = "Microphone permission is required for BLACK Mode calls."
            callRepository.rejectIncomingCall("PERMISSION_DENIED")
        }
    }

    fun endCall() {
        viewModelScope.launch {
            callRepository.endCurrentCall("COMPLETED")
        }
    }

    fun toggleMute() = callRepository.toggleMute()

    fun toggleSpeaker() = callRepository.toggleSpeaker()

    fun toggleCamera() = callRepository.toggleCamera()

    fun switchCamera() = callRepository.switchCamera()

    fun dismissEndedState() {
        _callFeedback.value = null
        callRepository.dismissEndedState()
    }

    fun clearFeedback() {
        _callFeedback.value = null
    }
}
