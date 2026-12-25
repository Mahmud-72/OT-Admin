package com.example.security

import android.content.Context
import android.hardware.biometrics.BiometricPrompt
import android.os.Build
import android.os.CancellationSignal
import com.example.core.AdminConstants
import com.example.core.findActivity
import com.example.model.AppLockConfig
import java.security.MessageDigest
import java.security.SecureRandom

object AppLockCrypto {
  private const val HASH_ITERATIONS = 2000

  fun generateSaltHex(): String {
    val bytes = ByteArray(16)
    SecureRandom().nextBytes(bytes)
    return bytes.joinToString("") { "%02x".format(it) }
  }

  /**
   * Computes an iterated SHA-256 digest binding the PIN, random per-user salt, and UID.
   * Raw PIN is never persisted anywhere.
   */
  fun hashPin(pin: String, saltHex: String, uid: String): String {
    val md = MessageDigest.getInstance("SHA-256")
    var digest = "$uid:$saltHex:$pin".toByteArray(Charsets.UTF_8)
    repeat(HASH_ITERATIONS) {
      md.reset()
      md.update(saltHex.toByteArray(Charsets.UTF_8))
      digest = md.digest(digest)
    }
    return digest.joinToString("") { "%02x".format(it) }
  }

  fun verifyPin(pin: String, config: AppLockConfig, uid: String): Boolean {
    if (config.pinHash.isBlank() || config.pinSalt.isBlank()) return false
    val computed = hashPin(pin, config.pinSalt, uid).toByteArray(Charsets.UTF_8)
    val expected = config.pinHash.toByteArray(Charsets.UTF_8)
    return MessageDigest.isEqual(computed, expected)
  }

  fun computeLockoutUntilMs(failedAttempts: Int, nowMs: Long = System.currentTimeMillis()): Long {
    if (failedAttempts < AdminConstants.PIN_MAX_ATTEMPTS) return 0L
    val multiplier = 1L shl (failedAttempts - AdminConstants.PIN_MAX_ATTEMPTS).coerceIn(0, 4)
    val duration = (AdminConstants.PIN_BASE_LOCKOUT_MS * multiplier).coerceAtMost(AdminConstants.PIN_MAX_LOCKOUT_MS)
    return nowMs + duration
  }
}

object BiometricUnlockHelper {
  fun canUseBiometricPrompt(): Boolean = Build.VERSION.SDK_INT >= Build.VERSION_CODES.P

  fun showPrompt(
    context: Context,
    title: String = "Unlock OT Admin",
    subtitle: String = "Use your fingerprint or face to continue",
    onSuccess: () -> Unit,
    onFallbackToPin: () -> Unit,
    onError: (String) -> Unit,
  ) {
    val activity = context.findActivity() ?: run {
      onFallbackToPin()
      return
    }
    if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.P) {
      runCatching {
        val signal = CancellationSignal()
        val prompt = BiometricPrompt.Builder(activity)
          .setTitle(title)
          .setSubtitle(subtitle)
          .setNegativeButton("Use PIN", activity.mainExecutor) { _, _ -> onFallbackToPin() }
          .build()
        prompt.authenticate(
          signal,
          activity.mainExecutor,
          object : BiometricPrompt.AuthenticationCallback() {
            override fun onAuthenticationSucceeded(result: BiometricPrompt.AuthenticationResult?) {
              onSuccess()
            }

            override fun onAuthenticationError(errorCode: Int, errString: CharSequence?) {
              if (errorCode == BiometricPrompt.BIOMETRIC_ERROR_USER_CANCELED ||
                errorCode == BiometricPrompt.BIOMETRIC_ERROR_CANCELED
              ) {
                onFallbackToPin()
              } else {
                onError(errString?.toString() ?: "Biometric unavailable. Use your PIN.")
              }
            }

            override fun onAuthenticationFailed() {
              onError("Fingerprint not recognized. Try again or use PIN.")
            }
          },
        )
      }.onFailure {
        onError("Biometric sensor unavailable on this device. Use your PIN.")
      }
    } else {
      onError("Use your PIN on this Android version.")
    }
  }
}
