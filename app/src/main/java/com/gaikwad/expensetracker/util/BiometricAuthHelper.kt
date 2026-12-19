package com.gaikwad.expensetracker.util

import android.content.Context
import android.content.ContextWrapper
import android.content.Intent
import android.content.pm.PackageManager
import android.os.Build
import android.provider.Settings
import androidx.biometric.BiometricManager
import androidx.biometric.BiometricPrompt
import androidx.core.content.ContextCompat
import androidx.fragment.app.FragmentActivity
import java.util.concurrent.Executor

data class BiometricCapability(
    val isAvailable: Boolean = false,
    val canEnroll: Boolean = false,
    val hasHardware: Boolean = false,
    val hasFingerprint: Boolean = false,
    val hasFace: Boolean = false,
    val hasOtherBiometrics: Boolean = false,
    val statusCode: Int = BiometricManager.BIOMETRIC_ERROR_NO_HARDWARE,
    val statusDescription: String = "Checking biometric hardware..."
) {
    val availabilitySummary: String
        get() = buildList {
            if (hasFingerprint) add("Fingerprint")
            if (hasFace) add("Face")
            if (hasOtherBiometrics) add("Other Biometrics")
        }.ifEmpty {
            if (hasHardware) listOf("System Biometrics") else listOf("None detected")
        }.joinToString(" • ")
}

object BiometricAuthHelper {

    private const val ALLOWED_AUTHENTICATORS =
        BiometricManager.Authenticators.BIOMETRIC_STRONG or BiometricManager.Authenticators.BIOMETRIC_WEAK

    fun checkBiometricCapability(context: Context): BiometricCapability {
        val biometricManager = BiometricManager.from(context)
        val canAuth = biometricManager.canAuthenticate(ALLOWED_AUTHENTICATORS)

        val pm = context.packageManager
        val fpFeature = pm?.hasSystemFeature(PackageManager.FEATURE_FINGERPRINT) == true
        val faceFeature = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
            pm?.hasSystemFeature(PackageManager.FEATURE_FACE) == true
        } else {
            false
        }
        val irisFeature = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
            pm?.hasSystemFeature(PackageManager.FEATURE_IRIS) == true
        } else {
            false
        }

        val isAvailable = canAuth == BiometricManager.BIOMETRIC_SUCCESS
        val canEnroll = canAuth == BiometricManager.BIOMETRIC_ERROR_NONE_ENROLLED
        val hasHardware = canAuth != BiometricManager.BIOMETRIC_ERROR_NO_HARDWARE &&
            canAuth != BiometricManager.BIOMETRIC_ERROR_UNSUPPORTED

        val hasFingerprint = fpFeature || (hasHardware && !faceFeature && !irisFeature)
        val hasFace = faceFeature
        val hasOtherBiometrics = irisFeature || (isAvailable && !hasFingerprint && !hasFace)

        val statusDesc = when (canAuth) {
            BiometricManager.BIOMETRIC_SUCCESS ->
                "Biometric authentication is ready on this device"
            BiometricManager.BIOMETRIC_ERROR_NO_HARDWARE ->
                "This device does not have biometric hardware"
            BiometricManager.BIOMETRIC_ERROR_HW_UNAVAILABLE ->
                "Biometric hardware is temporarily unavailable"
            BiometricManager.BIOMETRIC_ERROR_NONE_ENROLLED ->
                "No fingerprint or face is enrolled in Android Settings"
            BiometricManager.BIOMETRIC_ERROR_SECURITY_UPDATE_REQUIRED ->
                "Biometric security update required by your device"
            BiometricManager.BIOMETRIC_ERROR_UNSUPPORTED ->
                "Biometric authentication is not supported on this Android version"
            else ->
                "Biometric authentication is currently unavailable"
        }

        return BiometricCapability(
            isAvailable = isAvailable,
            canEnroll = canEnroll,
            hasHardware = hasHardware,
            hasFingerprint = hasFingerprint,
            hasFace = hasFace,
            hasOtherBiometrics = hasOtherBiometrics,
            statusCode = canAuth,
            statusDescription = statusDesc
        )
    }

    fun promptBiometricUnlock(
        activity: FragmentActivity,
        title: String = "Unlock Gaikwad Expense Tracker",
        subtitle: String = "Authenticate with fingerprint, face, or device biometrics",
        negativeButtonText: String = "Use PIN",
        onSuccess: () -> Unit,
        onError: (Int, String) -> Unit,
        onCancelled: () -> Unit = {},
        onAttemptFailed: () -> Unit = {}
    ) {
        val executor: Executor = ContextCompat.getMainExecutor(activity)
        val callback = object : BiometricPrompt.AuthenticationCallback() {
            override fun onAuthenticationSucceeded(result: BiometricPrompt.AuthenticationResult) {
                super.onAuthenticationSucceeded(result)
                onSuccess()
            }

            override fun onAuthenticationError(errorCode: Int, errString: CharSequence) {
                super.onAuthenticationError(errorCode, errString)
                when (errorCode) {
                    BiometricPrompt.ERROR_NEGATIVE_BUTTON,
                    BiometricPrompt.ERROR_USER_CANCELED,
                    BiometricPrompt.ERROR_CANCELED -> onCancelled()
                    else -> onError(errorCode, errString.toString())
                }
            }

            override fun onAuthenticationFailed() {
                super.onAuthenticationFailed()
                onAttemptFailed()
            }
        }

        val biometricPrompt = BiometricPrompt(activity, executor, callback)
        val promptInfo = BiometricPrompt.PromptInfo.Builder()
            .setTitle(title)
            .setSubtitle(subtitle)
            .setNegativeButtonText(negativeButtonText)
            .setAllowedAuthenticators(ALLOWED_AUTHENTICATORS)
            .build()

        try {
            biometricPrompt.authenticate(promptInfo)
        } catch (e: Exception) {
            onError(-1, e.localizedMessage ?: "Failed to start biometric prompt")
        }
    }

    fun openBiometricEnrollmentSettings(context: Context): Boolean {
        val intents = buildList {
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.R) {
                add(
                    Intent(Settings.ACTION_BIOMETRIC_ENROLL).apply {
                        putExtra(Settings.EXTRA_BIOMETRIC_AUTHENTICATORS_ALLOWED, ALLOWED_AUTHENTICATORS)
                    }
                )
            }
            @Suppress("DEPRECATION")
            add(Intent(Settings.ACTION_FINGERPRINT_ENROLL))
            add(Intent(Settings.ACTION_SECURITY_SETTINGS))
        }
        for (intent in intents) {
            try {
                intent.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
                if (intent.resolveActivity(context.packageManager) != null) {
                    context.startActivity(intent)
                    return true
                }
            } catch (_: Exception) {
            }
        }
        return false
    }
}

tailrec fun Context.findFragmentActivity(): FragmentActivity? = when (this) {
    is FragmentActivity -> this
    is ContextWrapper -> baseContext.findFragmentActivity()
    else -> null
}
