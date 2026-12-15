package com.example.voip

import android.content.Context
import android.media.AudioAttributes
import android.media.AudioDeviceCallback
import android.media.AudioDeviceInfo
import android.media.AudioFocusRequest
import android.media.AudioManager
import android.os.Build
import android.os.Handler
import android.os.Looper
import androidx.annotation.RequiresApi
import dagger.hilt.android.qualifiers.ApplicationContext
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import javax.inject.Inject
import javax.inject.Singleton

enum class CallAudioOutputRoute {
    EARPIECE,
    SPEAKER,
    BLUETOOTH,
    WIRED_HEADSET
}

/**
 * Manages Android communication audio focus, MODE_IN_COMMUNICATION, and multi-API
 * AudioManager communication device routing (Speaker, Earpiece, Wired, Bluetooth HFP/BLE Audio)
 * with safe thread affinity and restoration when a call ends.
 */
@Singleton
class CallAudioRouter @Inject constructor(
    @ApplicationContext private val context: Context
) {
    private val audioManager: AudioManager?
        get() = context.getSystemService(Context.AUDIO_SERVICE) as? AudioManager

    private val mainHandler: Handler by lazy { Handler(Looper.getMainLooper()) }

    @Volatile
    private var savedAudioMode: Int? = null
    @Volatile
    private var savedSpeakerState: Boolean? = null
    @Volatile
    private var savedBluetoothScoOn: Boolean? = null
    @Volatile
    private var startedBluetoothSco: Boolean = false
    @Volatile
    private var audioFocusRequest: AudioFocusRequest? = null
    @Volatile
    private var isSessionActive: Boolean = false
    @Volatile
    private var preferredSpeakerOn: Boolean = false
    @Volatile
    private var audioDeviceCallback: AudioDeviceCallback? = null
    @Volatile
    private var focusListenerCallback: ((Int) -> Unit)? = null

    private val _currentRoute = MutableStateFlow(CallAudioOutputRoute.EARPIECE)
    val currentRoute: StateFlow<CallAudioOutputRoute> = _currentRoute.asStateFlow()

    private val _hasAudioFocus = MutableStateFlow(false)
    val hasAudioFocus: StateFlow<Boolean> = _hasAudioFocus.asStateFlow()

    private val audioFocusChangeListener = AudioManager.OnAudioFocusChangeListener { focusChange ->
        when (focusChange) {
            AudioManager.AUDIOFOCUS_GAIN -> _hasAudioFocus.value = true
            AudioManager.AUDIOFOCUS_LOSS,
            AudioManager.AUDIOFOCUS_LOSS_TRANSIENT,
            AudioManager.AUDIOFOCUS_LOSS_TRANSIENT_CAN_DUCK -> _hasAudioFocus.value = false
        }
        focusListenerCallback?.invoke(focusChange)
    }

    fun setAudioFocusObserver(onFocusChanged: ((Int) -> Unit)?) {
        focusListenerCallback = onFocusChanged
    }

    fun acquireCallAudioSession(speakerOn: Boolean) {
        val am = audioManager ?: return
        preferredSpeakerOn = speakerOn
        runCatching {
            if (!isSessionActive) {
                savedAudioMode = am.mode
                @Suppress("DEPRECATION")
                savedSpeakerState = am.isSpeakerphoneOn
                @Suppress("DEPRECATION")
                savedBluetoothScoOn = am.isBluetoothScoOn
                isSessionActive = true
                registerDeviceCallback(am)
            }
            am.mode = AudioManager.MODE_IN_COMMUNICATION
            requestCommunicationAudioFocus(am)
            applyOutputRoute(am, speakerOn)
        }
    }

    fun setSpeakerphoneEnabled(enabled: Boolean) {
        preferredSpeakerOn = enabled
        val am = audioManager ?: return
        runCatching {
            if (isSessionActive) {
                am.mode = AudioManager.MODE_IN_COMMUNICATION
            }
            applyOutputRoute(am, enabled)
        }
    }

    fun releaseCallAudioSession() {
        val am = audioManager
        if (am != null) {
            runCatching {
                unregisterDeviceCallback(am)
                if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
                    am.clearCommunicationDevice()
                } else {
                    stopLegacyBluetoothSco(am)
                }
                if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
                    audioFocusRequest?.let { am.abandonAudioFocusRequest(it) }
                } else {
                    @Suppress("DEPRECATION")
                    am.abandonAudioFocus(audioFocusChangeListener)
                }
                savedSpeakerState?.let {
                    @Suppress("DEPRECATION")
                    am.isSpeakerphoneOn = it
                }
                savedBluetoothScoOn?.let { prevSco ->
                    @Suppress("DEPRECATION")
                    am.isBluetoothScoOn = prevSco
                }
                savedAudioMode?.let { am.mode = it }
            }
        }
        audioFocusRequest = null
        savedSpeakerState = null
        savedBluetoothScoOn = null
        savedAudioMode = null
        startedBluetoothSco = false
        isSessionActive = false
        preferredSpeakerOn = false
        _hasAudioFocus.value = false
        _currentRoute.value = CallAudioOutputRoute.EARPIECE
    }

    private fun requestCommunicationAudioFocus(am: AudioManager) {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            if (audioFocusRequest == null) {
                val req = AudioFocusRequest.Builder(AudioManager.AUDIOFOCUS_GAIN_TRANSIENT)
                    .setAudioAttributes(
                        AudioAttributes.Builder()
                            .setUsage(AudioAttributes.USAGE_VOICE_COMMUNICATION)
                            .setContentType(AudioAttributes.CONTENT_TYPE_SPEECH)
                            .build()
                    )
                    .setOnAudioFocusChangeListener(audioFocusChangeListener, mainHandler)
                    .build()
                audioFocusRequest = req
                val grant = am.requestAudioFocus(req)
                _hasAudioFocus.value = grant == AudioManager.AUDIOFOCUS_REQUEST_GRANTED
            }
        } else {
            @Suppress("DEPRECATION")
            val grant = am.requestAudioFocus(
                audioFocusChangeListener,
                AudioManager.STREAM_VOICE_CALL,
                AudioManager.AUDIOFOCUS_GAIN_TRANSIENT
            )
            _hasAudioFocus.value = grant == AudioManager.AUDIOFOCUS_REQUEST_GRANTED
        }
    }

    private fun applyOutputRoute(am: AudioManager, speakerOn: Boolean) {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
            applyModernCommunicationDevice(am, speakerOn)
            return
        }
        applyLegacyCommunicationDevice(am, speakerOn)
    }

    @Suppress("DEPRECATION")
    private fun applyLegacyCommunicationDevice(am: AudioManager, speakerOn: Boolean) {
        if (speakerOn) {
            stopLegacyBluetoothSco(am)
            am.isSpeakerphoneOn = true
            _currentRoute.value = CallAudioOutputRoute.SPEAKER
            return
        }

        val outputs = runCatching { am.getDevices(AudioManager.GET_DEVICES_OUTPUTS).toList() }
            .getOrDefault(emptyList())
        val hasBluetooth = outputs.any {
            it.type == AudioDeviceInfo.TYPE_BLUETOOTH_SCO ||
                it.type == AudioDeviceInfo.TYPE_BLUETOOTH_A2DP
        }
        if (hasBluetooth && am.isBluetoothScoAvailableOffCall &&
            CallPermissionsHelper.hasBluetoothConnectPermission(context)
        ) {
            am.isSpeakerphoneOn = false
            runCatching {
                am.startBluetoothSco()
                am.isBluetoothScoOn = true
                startedBluetoothSco = true
            }
            _currentRoute.value = CallAudioOutputRoute.BLUETOOTH
            return
        }

        stopLegacyBluetoothSco(am)
        val hasWired = outputs.any {
            it.type == AudioDeviceInfo.TYPE_WIRED_HEADSET ||
                it.type == AudioDeviceInfo.TYPE_WIRED_HEADPHONES ||
                (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O && it.type == AudioDeviceInfo.TYPE_USB_HEADSET)
        }
        am.isSpeakerphoneOn = false
        _currentRoute.value = if (hasWired) CallAudioOutputRoute.WIRED_HEADSET else CallAudioOutputRoute.EARPIECE
    }

    @Suppress("DEPRECATION")
    private fun stopLegacyBluetoothSco(am: AudioManager) {
        if (startedBluetoothSco || am.isBluetoothScoOn) {
            runCatching {
                am.isBluetoothScoOn = false
                am.stopBluetoothSco()
            }
            startedBluetoothSco = false
        }
    }

    @RequiresApi(Build.VERSION_CODES.S)
    private fun applyModernCommunicationDevice(am: AudioManager, speakerOn: Boolean) {
        val available = runCatching { am.availableCommunicationDevices }.getOrDefault(emptyList())
        if (speakerOn) {
            val speaker = available.firstOrNull { it.type == AudioDeviceInfo.TYPE_BUILTIN_SPEAKER }
            if (speaker != null && am.setCommunicationDevice(speaker)) {
                _currentRoute.value = CallAudioOutputRoute.SPEAKER
                return
            }
            @Suppress("DEPRECATION")
            am.isSpeakerphoneOn = true
            _currentRoute.value = CallAudioOutputRoute.SPEAKER
            return
        }

        if (CallPermissionsHelper.hasBluetoothConnectPermission(context)) {
            val bluetooth = selectPreferredBluetoothDevice(available)
            if (bluetooth != null && am.setCommunicationDevice(bluetooth)) {
                _currentRoute.value = CallAudioOutputRoute.BLUETOOTH
                return
            }
        }

        val wired = available.firstOrNull {
            it.type == AudioDeviceInfo.TYPE_WIRED_HEADSET ||
                it.type == AudioDeviceInfo.TYPE_WIRED_HEADPHONES ||
                it.type == AudioDeviceInfo.TYPE_USB_HEADSET
        }
        if (wired != null && am.setCommunicationDevice(wired)) {
            _currentRoute.value = CallAudioOutputRoute.WIRED_HEADSET
            return
        }

        val earpiece = available.firstOrNull { it.type == AudioDeviceInfo.TYPE_BUILTIN_EARPIECE }
        if (earpiece != null && am.setCommunicationDevice(earpiece)) {
            _currentRoute.value = CallAudioOutputRoute.EARPIECE
            return
        }

        am.clearCommunicationDevice()
        @Suppress("DEPRECATION")
        am.isSpeakerphoneOn = false
        _currentRoute.value = CallAudioOutputRoute.EARPIECE
    }

    @RequiresApi(Build.VERSION_CODES.S)
    private fun selectPreferredBluetoothDevice(devices: List<AudioDeviceInfo>): AudioDeviceInfo? {
        val priorityOrder = listOf(
            AudioDeviceInfo.TYPE_BLE_HEADSET,
            AudioDeviceInfo.TYPE_BLE_SPEAKER,
            AudioDeviceInfo.TYPE_HEARING_AID,
            AudioDeviceInfo.TYPE_BLUETOOTH_SCO
        )
        for (targetType in priorityOrder) {
            devices.firstOrNull { it.type == targetType }?.let { return it }
        }
        return null
    }

    private fun registerDeviceCallback(am: AudioManager) {
        if (audioDeviceCallback != null) return
        val cb = object : AudioDeviceCallback() {
            override fun onAudioDevicesAdded(addedDevices: Array<out AudioDeviceInfo>?) {
                if (isSessionActive && !preferredSpeakerOn) {
                    applyOutputRoute(am, speakerOn = false)
                }
            }

            override fun onAudioDevicesRemoved(removedDevices: Array<out AudioDeviceInfo>?) {
                if (isSessionActive) {
                    applyOutputRoute(am, speakerOn = preferredSpeakerOn)
                }
            }
        }
        audioDeviceCallback = cb
        am.registerAudioDeviceCallback(cb, mainHandler)
    }

    private fun unregisterDeviceCallback(am: AudioManager) {
        audioDeviceCallback?.let { cb ->
            runCatching { am.unregisterAudioDeviceCallback(cb) }
        }
        audioDeviceCallback = null
    }
}
