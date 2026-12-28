package com.oushadhamitra.app.core

import android.app.Activity
import android.hardware.biometrics.BiometricManager
import android.hardware.biometrics.BiometricPrompt
import android.os.Build
import android.os.CancellationSignal
import androidx.annotation.RequiresApi

@RequiresApi(30)
private const val methods =
    BiometricManager.Authenticators.BIOMETRIC_STRONG or
        BiometricManager.Authenticators.DEVICE_CREDENTIAL

fun Activity.canLock() =
    Build.VERSION.SDK_INT >= 30 &&
        getSystemService(BiometricManager::class.java)?.canAuthenticate(methods) ==
            BiometricManager.BIOMETRIC_SUCCESS

@RequiresApi(30)
fun Activity.unlock(success: () -> Unit) {
    BiometricPrompt.Builder(this)
        .setTitle("Unlock Oushadha Mitra")
        .setAllowedAuthenticators(methods)
        .build()
        .authenticate(
            CancellationSignal(),
            mainExecutor,
            object : BiometricPrompt.AuthenticationCallback() {
                override fun onAuthenticationSucceeded(
                    result: BiometricPrompt.AuthenticationResult
                ) {
                    success()
                }
            },
        )
}
