package com.example.service

import android.Manifest
import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.content.IntentFilter
import android.content.pm.PackageManager
import android.os.Build
import android.telephony.PhoneStateListener
import android.telephony.TelephonyCallback
import android.telephony.TelephonyManager
import androidx.annotation.RequiresApi
import androidx.core.content.ContextCompat

/**
 * Observes telephony state transitions using TelephonyCallback (API 31+) or PhoneStateListener (API < 31),
 * paired with ACTION_PHONE_STATE_CHANGED to capture incoming caller numbers accurately on Android 9+.
 * Strictly filters out outgoing calls so ONLY incoming calls are recorded.
 */
class CallStateObserver(
    private val context: Context,
    private val onIncomingCallRinging: (phoneNumber: String?) -> Unit,
    private val onIncomingCallAnswered: (phoneNumber: String?) -> Unit,
    private val onCallEnded: () -> Unit,
    private val onDiagnostic: (String) -> Unit
) {
    private val telephonyManager =
        context.getSystemService(Context.TELEPHONY_SERVICE) as? TelephonyManager

    private var lastCallState: Int = TelephonyManager.CALL_STATE_IDLE
    private var isIncomingCallFlow: Boolean = false
    private var isRecordingActive: Boolean = false
    private var capturedIncomingNumber: String? = null
    private var isRegistered: Boolean = false

    private var telephonyCallback: TelephonyCallback? = null

    @Suppress("DEPRECATION")
    private var legacyListener: PhoneStateListener? = null

    private val phoneStateBroadcastReceiver = object : BroadcastReceiver() {
        override fun onReceive(ctx: Context?, intent: Intent?) {
            if (intent?.action != TelephonyManager.ACTION_PHONE_STATE_CHANGED) return
            val stateStr = intent.getStringExtra(TelephonyManager.EXTRA_STATE) ?: return

            @Suppress("DEPRECATION")
            val incomingExtra = intent.getStringExtra(TelephonyManager.EXTRA_INCOMING_NUMBER)
            if (!incomingExtra.isNullOrBlank()) {
                capturedIncomingNumber = incomingExtra
                onDiagnostic("Número entrante detectado vía broadcast: $incomingExtra")
            }

            val mappedState = when (stateStr) {
                TelephonyManager.EXTRA_STATE_RINGING -> TelephonyManager.CALL_STATE_RINGING
                TelephonyManager.EXTRA_STATE_OFFHOOK -> TelephonyManager.CALL_STATE_OFFHOOK
                TelephonyManager.EXTRA_STATE_IDLE -> TelephonyManager.CALL_STATE_IDLE
                else -> return
            }
            handleCallStateTransition(mappedState, incomingExtra)
        }
    }

    fun start() {
        if (isRegistered) return
        val hasPhonePermission = ContextCompat.checkSelfPermission(
            context,
            Manifest.permission.READ_PHONE_STATE
        ) == PackageManager.PERMISSION_GRANTED

        if (!hasPhonePermission) {
            onDiagnostic("CallStateObserver no iniciado: falta READ_PHONE_STATE")
            return
        }

        runCatching {
            val filter = IntentFilter(TelephonyManager.ACTION_PHONE_STATE_CHANGED)
            ContextCompat.registerReceiver(
                context,
                phoneStateBroadcastReceiver,
                filter,
                ContextCompat.RECEIVER_EXPORTED
            )

            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
                registerApi31Callback()
            } else {
                registerLegacyListener()
            }
            isRegistered = true
            onDiagnostic("CallStateObserver registrado (SDK ${Build.VERSION.SDK_INT})")
        }.onFailure { err ->
            onDiagnostic("Error al registrar CallStateObserver: ${err.message}")
        }
    }

    fun stop() {
        if (!isRegistered) return
        runCatching {
            context.unregisterReceiver(phoneStateBroadcastReceiver)
        }
        runCatching {
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
                telephonyCallback?.let { telephonyManager?.unregisterTelephonyCallback(it) }
                telephonyCallback = null
            } else {
                @Suppress("DEPRECATION")
                legacyListener?.let {
                    telephonyManager?.listen(it, PhoneStateListener.LISTEN_NONE)
                }
                legacyListener = null
            }
        }
        isRegistered = false
    }

    @RequiresApi(Build.VERSION_CODES.S)
    private fun registerApi31Callback() {
        val callback = object : TelephonyCallback(), TelephonyCallback.CallStateListener {
            override fun onCallStateChanged(state: Int) {
                handleCallStateTransition(state, null)
            }
        }
        telephonyCallback = callback
        telephonyManager?.registerTelephonyCallback(context.mainExecutor, callback)
    }

    @Suppress("DEPRECATION")
    private fun registerLegacyListener() {
        val listener = object : PhoneStateListener() {
            @Deprecated("Deprecated in Java")
            override fun onCallStateChanged(state: Int, phoneNumber: String?) {
                handleCallStateTransition(state, phoneNumber)
            }
        }
        legacyListener = listener
        telephonyManager?.listen(listener, PhoneStateListener.LISTEN_CALL_STATE)
    }

    @Synchronized
    private fun handleCallStateTransition(newState: Int, incomingNumber: String?) {
        if (!incomingNumber.isNullOrBlank()) {
            capturedIncomingNumber = incomingNumber
        }

        if (newState == lastCallState) return

        when (newState) {
            TelephonyManager.CALL_STATE_RINGING -> {
                if (lastCallState == TelephonyManager.CALL_STATE_IDLE) {
                    isIncomingCallFlow = true
                    onIncomingCallRinging(capturedIncomingNumber)
                }
            }

            TelephonyManager.CALL_STATE_OFFHOOK -> {
                if (lastCallState == TelephonyManager.CALL_STATE_RINGING && isIncomingCallFlow) {
                    if (!isRecordingActive) {
                        isRecordingActive = true
                        onIncomingCallAnswered(capturedIncomingNumber)
                    }
                } else if (lastCallState == TelephonyManager.CALL_STATE_IDLE) {
                    // Outgoing call started directly from IDLE -> OFFHOOK: explicitly ignored.
                    isIncomingCallFlow = false
                    capturedIncomingNumber = null
                    onDiagnostic("Llamada saliente detectada e ignorada por política de solo entrantes.")
                }
            }

            TelephonyManager.CALL_STATE_IDLE -> {
                if (isRecordingActive) {
                    isRecordingActive = false
                    onCallEnded()
                }
                isIncomingCallFlow = false
                capturedIncomingNumber = null
            }
        }

        lastCallState = newState
    }
}
