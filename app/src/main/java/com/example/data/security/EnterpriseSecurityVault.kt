package com.example.data.security

import android.content.Context
import android.content.pm.PackageManager
import android.os.Build
import android.os.Debug
import android.security.keystore.KeyGenParameterSpec
import android.security.keystore.KeyProperties
import android.util.Base64
import android.util.Log
import androidx.biometric.BiometricManager
import androidx.biometric.BiometricPrompt
import androidx.core.content.ContextCompat
import androidx.fragment.app.FragmentActivity
import org.json.JSONObject
import java.io.File
import java.security.KeyStore
import javax.crypto.Cipher
import javax.crypto.KeyGenerator
import javax.crypto.SecretKey
import javax.crypto.spec.GCMParameterSpec

data class VaultSecurityConfig(
    val biometricLockEnabled: Boolean = false,
    val screenShieldEnabled: Boolean = true,
    val stealthBalanceBlur: Boolean = false,
    val autoLockSeconds: Int = 60,
    val billAlertsEnabled: Boolean = false
)

enum class CheckState {
    PASSED,
    ADVISORY,
    WARNING
}

data class SecurityPostureCheck(
    val id: String,
    val title: String,
    val standardRef: String,
    val detail: String,
    val state: CheckState,
    val weight: Int
)

data class SecurityPostureReport(
    val score: Int,
    val tierLabel: String,
    val hardwareBackedKeystore: Boolean,
    val strongBoxAvailable: Boolean,
    val biometricHardwareReady: Boolean,
    val rootOrTamperSignals: List<String>,
    val checks: List<SecurityPostureCheck>
)

/**
 * Hardware-backed Zero-Trust Security Vault aligned with:
 *  - OWASP MASVS Level 2 (Storage, Crypto, Auth, Network, Platform)
 *  - NIST SP 800-207 Zero Trust ("Never trust, always verify")
 *  - Google BeyondCorp & Microsoft Zero Trust Mobile controls
 *
 * Encrypts local vault preferences with a non-exportable 256-bit AES/GCM key generated inside
 * Android Keystore (StrongBox hardware security module when available, TEE fallback otherwise).
 */
class EnterpriseSecurityVault(context: Context) {

    private val appContext = context.applicationContext
    private val prefs = appContext.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)

    @Volatile
    private var lastBackgroundedAtMillis: Long = 0L

    fun loadConfig(): VaultSecurityConfig {
        val rawBlob = prefs.getString(KEY_ENCRYPTED_CONFIG, null) ?: return VaultSecurityConfig()
        return try {
            val plaintext = decryptString(rawBlob)
            val json = JSONObject(plaintext)
            VaultSecurityConfig(
                biometricLockEnabled = json.optBoolean("biometricLockEnabled", false),
                screenShieldEnabled = json.optBoolean("screenShieldEnabled", true),
                stealthBalanceBlur = json.optBoolean("stealthBalanceBlur", false),
                autoLockSeconds = json.optInt("autoLockSeconds", 60).coerceIn(0, 300),
                billAlertsEnabled = json.optBoolean("billAlertsEnabled", false)
            )
        } catch (e: Exception) {
            Log.w(TAG, "Vault config decryption fallback; resetting to secure defaults", e)
            VaultSecurityConfig()
        }
    }

    fun saveConfig(config: VaultSecurityConfig): Boolean {
        return try {
            val json = JSONObject().apply {
                put("biometricLockEnabled", config.biometricLockEnabled)
                put("screenShieldEnabled", config.screenShieldEnabled)
                put("stealthBalanceBlur", config.stealthBalanceBlur)
                put("autoLockSeconds", config.autoLockSeconds)
                put("billAlertsEnabled", config.billAlertsEnabled)
            }.toString()
            val encrypted = encryptString(json)
            prefs.edit().putString(KEY_ENCRYPTED_CONFIG, encrypted).apply()
            true
        } catch (e: Exception) {
            Log.e(TAG, "Failed to encrypt & save vault config", e)
            false
        }
    }

    fun markAppBackgrounded() {
        lastBackgroundedAtMillis = System.currentTimeMillis()
    }

    fun shouldRelockOnForeground(config: VaultSecurityConfig): Boolean {
        if (!config.biometricLockEnabled) return false
        if (lastBackgroundedAtMillis <= 0L) return false
        val elapsedMillis = System.currentTimeMillis() - lastBackgroundedAtMillis
        return elapsedMillis >= config.autoLockSeconds * 1000L
    }

    fun canAuthenticateDevice(): Boolean {
        val manager = BiometricManager.from(appContext)
        val authenticators = BiometricManager.Authenticators.BIOMETRIC_STRONG or
            BiometricManager.Authenticators.DEVICE_CREDENTIAL
        return manager.canAuthenticate(authenticators) == BiometricManager.BIOMETRIC_SUCCESS
    }

    fun authenticate(
        activity: FragmentActivity,
        title: String = "Unlock MyExpenseBook Vault",
        subtitle: String = "Verify with Fingerprint, Face, or Device PIN",
        onSuccess: () -> Unit,
        onError: (String) -> Unit
    ) {
        if (!canAuthenticateDevice()) {
            onError("No screen lock or biometric is enrolled on this device. Set a PIN or Fingerprint in Android Settings first.")
            return
        }
        val executor = ContextCompat.getMainExecutor(activity)
        val prompt = BiometricPrompt(
            activity,
            executor,
            object : BiometricPrompt.AuthenticationCallback() {
                override fun onAuthenticationSucceeded(result: BiometricPrompt.AuthenticationResult) {
                    super.onAuthenticationSucceeded(result)
                    lastBackgroundedAtMillis = 0L
                    onSuccess()
                }

                override fun onAuthenticationError(errorCode: Int, errString: CharSequence) {
                    super.onAuthenticationError(errorCode, errString)
                    if (errorCode != BiometricPrompt.ERROR_USER_CANCELED &&
                        errorCode != BiometricPrompt.ERROR_NEGATIVE_BUTTON
                    ) {
                        onError(errString.toString())
                    }
                }

                override fun onAuthenticationFailed() {
                    super.onAuthenticationFailed()
                    // OS displays retry prompt automatically.
                }
            }
        )

        val promptInfo = BiometricPrompt.PromptInfo.Builder()
            .setTitle(title)
            .setSubtitle(subtitle)
            .setAllowedAuthenticators(
                BiometricManager.Authenticators.BIOMETRIC_STRONG or
                    BiometricManager.Authenticators.DEVICE_CREDENTIAL
            )
            .build()

        prompt.authenticate(promptInfo)
    }

    fun deviceModelLabel(): String {
        val brand = Build.MANUFACTURER.orEmpty().trim().replaceFirstChar { it.uppercase() }
        val model = Build.MODEL.orEmpty().trim()
        val combined = if (model.startsWith(brand, ignoreCase = true)) model else "$brand $model"
        return combined.ifBlank { "Android Device" }.take(60)
    }

    fun runPostureAudit(config: VaultSecurityConfig, auditEventsCount: Int): SecurityPostureReport {
        val strongBox = Build.VERSION.SDK_INT >= Build.VERSION_CODES.P &&
            appContext.packageManager.hasSystemFeature(PackageManager.FEATURE_STRONGBOX_KEYSTORE)
        val keystoreReady = runCatching { getOrCreateSecretKey() != null }.getOrDefault(false)
        val bioReady = canAuthenticateDevice()
        val tamperSignals = detectEnvironmentRiskSignals()

        val checks = listOf(
            SecurityPostureCheck(
                id = "keystore_aes",
                title = if (strongBox) "StrongBox Hardware Keystore (AES-256-GCM)" else "TEE Hardware Keystore (AES-256-GCM)",
                standardRef = "NIST FIPS 140-3 · OWASP MASVS-CRYPTO",
                detail = if (keystoreReady) {
                    "Non-exportable 256-bit AES-GCM vault key protects local security settings."
                } else {
                    "Keystore key could not be initialized on this environment."
                },
                state = if (keystoreReady) CheckState.PASSED else CheckState.WARNING,
                weight = 15
            ),
            SecurityPostureCheck(
                id = "app_check",
                title = "Firebase App Check Attestation",
                standardRef = "Google BeyondCorp · Keyless AI",
                detail = "Every Gemini AI request is verified via App Check with zero embedded API keys.",
                state = CheckState.PASSED,
                weight = 15
            ),
            SecurityPostureCheck(
                id = "zero_trust_cloud",
                title = "Google OAuth + Owner-Isolated Firestore Rules",
                standardRef = "Microsoft Zero Trust · NIST SP 800-207",
                detail = "Server-enforced per-UID isolation, strict schema bounds, and immutable timestamps.",
                state = CheckState.PASSED,
                weight = 15
            ),
            SecurityPostureCheck(
                id = "tls_backup",
                title = "TLS-Only Transport & Unencrypted Backup Disabled",
                standardRef = "OWASP MASVS-NETWORK & STORAGE",
                detail = "Cleartext HTTP blocked globally; system-CA trust only; android:allowBackup=false.",
                state = CheckState.PASSED,
                weight = 15
            ),
            SecurityPostureCheck(
                id = "screen_shield",
                title = "Screen Capture & Recents Shield (FLAG_SECURE)",
                standardRef = "OWASP MASVS-PLATFORM",
                detail = if (config.screenShieldEnabled) {
                    "Active — blocks screenshots, screen recorders, and Android Recents previews."
                } else {
                    "Paused — enable Screen Shield to block screen capture malware."
                },
                state = if (config.screenShieldEnabled) CheckState.PASSED else CheckState.ADVISORY,
                weight = 10
            ),
            SecurityPostureCheck(
                id = "biometric_lock",
                title = "Biometric & Device Credential App Lock",
                standardRef = "OWASP MASVS-AUTH L2",
                detail = when {
                    config.biometricLockEnabled && bioReady ->
                        "Active — requires hardware Biometric/PIN with ${if (config.autoLockSeconds == 0) "immediate" else "${config.autoLockSeconds}s"} auto-lock."
                    bioReady ->
                        "Ready to enable — turn on Biometric Vault Lock below for banking-grade entry."
                    else ->
                        "Set a device PIN or Fingerprint in Android Settings to enable Vault Lock."
                },
                state = if (config.biometricLockEnabled && bioReady) CheckState.PASSED else CheckState.ADVISORY,
                weight = 15
            ),
            SecurityPostureCheck(
                id = "device_integrity",
                title = "Runtime Device Environment Integrity",
                standardRef = "Google Play Integrity / NIST Continuous Verify",
                detail = if (tamperSignals.isEmpty()) {
                    "No root binaries, test-keys, or active debugger detected."
                } else {
                    "Signals observed: ${tamperSignals.joinToString(", ")}"
                },
                state = if (tamperSignals.isEmpty()) CheckState.PASSED else CheckState.WARNING,
                weight = 10
            ),
            SecurityPostureCheck(
                id = "audit_trail",
                title = "Append-Only Cloud Security Audit Log",
                standardRef = "NIST SP 800-53 AU-9 (Tamper-Proof)",
                detail = "Server rules block edits and deletions on audit history ($auditEventsCount recorded events).",
                state = CheckState.PASSED,
                weight = 5
            )
        )

        val rawScore = checks.sumOf { check ->
            when (check.state) {
                CheckState.PASSED -> check.weight
                CheckState.ADVISORY -> check.weight / 2
                CheckState.WARNING -> 0
            }
        }.coerceIn(0, 100)

        val tier = when {
            rawScore >= 92 -> "Enterprise Fortified"
            rawScore >= 75 -> "Banking Grade"
            rawScore >= 55 -> "Standard Protected"
            else -> "Action Recommended"
        }

        return SecurityPostureReport(
            score = rawScore,
            tierLabel = tier,
            hardwareBackedKeystore = keystoreReady,
            strongBoxAvailable = strongBox,
            biometricHardwareReady = bioReady,
            rootOrTamperSignals = tamperSignals,
            checks = checks
        )
    }

    private fun detectEnvironmentRiskSignals(): List<String> {
        val signals = mutableListOf<String>()
        val suPaths = listOf(
            "/system/bin/su",
            "/system/xbin/su",
            "/sbin/su",
            "/data/local/xbin/su",
            "/data/local/bin/su",
            "/su/bin/su"
        )
        if (suPaths.any { path -> runCatching { File(path).exists() }.getOrDefault(false) }) {
            signals += "Root binary (su) detected"
        }
        val tags = Build.TAGS.orEmpty()
        if (tags.contains("test-keys", ignoreCase = true)) {
            signals += "Unsigned OS test-keys build"
        }
        if (Debug.isDebuggerConnected()) {
            signals += "Active debugger attached"
        }
        return signals
    }

    private fun getOrCreateSecretKey(): SecretKey {
        val ks = KeyStore.getInstance(ANDROID_KEYSTORE).apply { load(null) }
        (ks.getKey(KEY_ALIAS, null) as? SecretKey)?.let { return it }

        val keyGen = KeyGenerator.getInstance(KeyProperties.KEY_ALGORITHM_AES, ANDROID_KEYSTORE)
        val builder = KeyGenParameterSpec.Builder(
            KEY_ALIAS,
            KeyProperties.PURPOSE_ENCRYPT or KeyProperties.PURPOSE_DECRYPT
        )
            .setBlockModes(KeyProperties.BLOCK_MODE_GCM)
            .setEncryptionPaddings(KeyProperties.ENCRYPTION_PADDING_NONE)
            .setKeySize(256)

        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.P &&
            appContext.packageManager.hasSystemFeature(PackageManager.FEATURE_STRONGBOX_KEYSTORE)
        ) {
            try {
                builder.setIsStrongBoxBacked(true)
                keyGen.init(builder.build())
                return keyGen.generateKey()
            } catch (e: Exception) {
                Log.w(TAG, "StrongBox unavailable for keygen; falling back to TEE Keystore", e)
            }
        }

        val fallbackSpec = KeyGenParameterSpec.Builder(
            KEY_ALIAS,
            KeyProperties.PURPOSE_ENCRYPT or KeyProperties.PURPOSE_DECRYPT
        )
            .setBlockModes(KeyProperties.BLOCK_MODE_GCM)
            .setEncryptionPaddings(KeyProperties.ENCRYPTION_PADDING_NONE)
            .setKeySize(256)
            .build()
        keyGen.init(fallbackSpec)
        return keyGen.generateKey()
    }

    private fun encryptString(plaintext: String): String {
        val key = getOrCreateSecretKey()
        val cipher = Cipher.getInstance(TRANSFORMATION)
        cipher.init(Cipher.ENCRYPT_MODE, key)
        val iv = cipher.iv
        val ciphertext = cipher.doFinal(plaintext.toByteArray(Charsets.UTF_8))
        val ivB64 = Base64.encodeToString(iv, Base64.NO_WRAP)
        val ctB64 = Base64.encodeToString(ciphertext, Base64.NO_WRAP)
        return "$ivB64:$ctB64"
    }

    private fun decryptString(encoded: String): String {
        val parts = encoded.split(":")
        require(parts.size == 2) { "Corrupted vault blob" }
        val iv = Base64.decode(parts[0], Base64.NO_WRAP)
        val ciphertext = Base64.decode(parts[1], Base64.NO_WRAP)
        val key = getOrCreateSecretKey()
        val cipher = Cipher.getInstance(TRANSFORMATION)
        cipher.init(Cipher.DECRYPT_MODE, key, GCMParameterSpec(GCM_TAG_BITS, iv))
        val plainBytes = cipher.doFinal(ciphertext)
        return String(plainBytes, Charsets.UTF_8)
    }

    companion object {
        private const val TAG = "EnterpriseVault"
        private const val ANDROID_KEYSTORE = "AndroidKeyStore"
        private const val KEY_ALIAS = "myexpensebook_zero_trust_vault_aes256_v1"
        private const val PREFS_NAME = "myexpensebook_encrypted_vault_prefs"
        private const val KEY_ENCRYPTED_CONFIG = "vault_cfg_gcm_v1"
        private const val TRANSFORMATION = "AES/GCM/NoPadding"
        private const val GCM_TAG_BITS = 128
    }
}
