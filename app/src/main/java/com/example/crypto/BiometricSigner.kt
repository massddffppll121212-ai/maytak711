package com.example.crypto

import android.content.Context
import android.os.Build
import android.security.keystore.KeyGenParameterSpec
import android.security.keystore.KeyPermanentlyInvalidatedException
import android.security.keystore.KeyProperties
import androidx.biometric.BiometricManager
import androidx.biometric.BiometricPrompt
import androidx.core.content.ContextCompat
import androidx.fragment.app.FragmentActivity
import java.security.KeyPairGenerator
import java.security.KeyStore
import java.security.PrivateKey
import java.security.Signature
import java.security.spec.ECGenParameterSpec

data class BiometricSignatureResult(
    val credentialId: String,
    val signatureHex: String,
    val biometricVerified: Boolean,
    val verificationMethod: String
)

enum class BiometricAvailability {
    BIOMETRIC_OR_DEVICE_CREDENTIAL,
    DEVICE_CREDENTIAL_ONLY,
    PASSKEY_APP_FALLBACK_REQUIRED
}

object BiometricSigner {

    private const val KEYSTORE_PROVIDER = "AndroidKeyStore"

    private fun canonicalAlias(prefix: String, uid: String): String {
        val digest = AgreementHasher.computeSha256(uid.ifBlank { "default_signer" }).take(24)
        return "${prefix}_$digest"
    }

    fun checkAvailability(context: Context): BiometricAvailability {
        val manager = BiometricManager.from(context)
        return if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.R) {
            val bioStrong = manager.canAuthenticate(BiometricManager.Authenticators.BIOMETRIC_STRONG)
            val bioOrCred = manager.canAuthenticate(
                BiometricManager.Authenticators.BIOMETRIC_STRONG or
                    BiometricManager.Authenticators.DEVICE_CREDENTIAL
            )
            when {
                bioStrong == BiometricManager.BIOMETRIC_SUCCESS -> BiometricAvailability.BIOMETRIC_OR_DEVICE_CREDENTIAL
                bioOrCred == BiometricManager.BIOMETRIC_SUCCESS -> BiometricAvailability.DEVICE_CREDENTIAL_ONLY
                else -> BiometricAvailability.PASSKEY_APP_FALLBACK_REQUIRED
            }
        } else {
            val bioWeak = manager.canAuthenticate(BiometricManager.Authenticators.BIOMETRIC_WEAK)
            if (bioWeak == BiometricManager.BIOMETRIC_SUCCESS) {
                BiometricAvailability.BIOMETRIC_OR_DEVICE_CREDENTIAL
            } else {
                @Suppress("DEPRECATION")
                val bioOrCred = manager.canAuthenticate(
                    BiometricManager.Authenticators.BIOMETRIC_WEAK or
                        BiometricManager.Authenticators.DEVICE_CREDENTIAL
                )
                if (bioOrCred == BiometricManager.BIOMETRIC_SUCCESS) {
                    BiometricAvailability.DEVICE_CREDENTIAL_ONLY
                } else {
                    BiometricAvailability.PASSKEY_APP_FALLBACK_REQUIRED
                }
            }
        }
    }

    /**
     * Generates or loads an auth-bound hardware EC signing key for BiometricPrompt CryptoObject signing.
     */
    private fun initBiometricBoundSignature(uid: String): Pair<String, Signature> {
        val alias = canonicalAlias("meethaq_bio_key", uid)
        val keyStore = KeyStore.getInstance(KEYSTORE_PROVIDER).apply { load(null) }

        fun generateAuthBoundKey() {
            if (keyStore.containsAlias(alias)) {
                keyStore.deleteEntry(alias)
            }
            val generator = KeyPairGenerator.getInstance(
                KeyProperties.KEY_ALGORITHM_EC,
                KEYSTORE_PROVIDER
            )
            val builder = KeyGenParameterSpec.Builder(
                alias,
                KeyProperties.PURPOSE_SIGN or KeyProperties.PURPOSE_VERIFY
            )
                .setAlgorithmParameterSpec(ECGenParameterSpec("secp256r1"))
                .setDigests(KeyProperties.DIGEST_SHA256)
                .setUserAuthenticationRequired(true)

            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.R) {
                builder.setUserAuthenticationParameters(
                    0,
                    KeyProperties.AUTH_BIOMETRIC_STRONG or KeyProperties.AUTH_DEVICE_CREDENTIAL
                )
            }
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.N) {
                builder.setInvalidatedByBiometricEnrollment(true)
            }
            generator.initialize(builder.build())
            generator.generateKeyPair()
        }

        if (!keyStore.containsAlias(alias)) {
            generateAuthBoundKey()
        }

        val sig = Signature.getInstance("SHA256withECDSA")
        try {
            val privateKey = keyStore.getKey(alias, null) as? PrivateKey
                ?: throw IllegalStateException("Auth-bound biometric key unavailable")
            sig.initSign(privateKey)
        } catch (_: KeyPermanentlyInvalidatedException) {
            generateAuthBoundKey()
            val refreshedKey = keyStore.getKey(alias, null) as? PrivateKey
                ?: throw IllegalStateException("Refreshed biometric key unavailable")
            sig.initSign(refreshedKey)
        }

        val cert = keyStore.getCertificate(alias)
        val pubBytes = cert?.publicKey?.encoded ?: alias.toByteArray()
        val credentialId = "cred_" + AgreementHasher.computeBytesSha256(pubBytes).take(24)
        return credentialId to sig
    }

    /**
     * Generates or loads a keystore-backed EC signing key for explicit Passkey fallback on devices
     * without enrolled hardware biometrics or screen lock credentials.
     */
    fun getOrCreateKeystoreCredentialId(uid: String): String {
        val alias = canonicalAlias("meethaq_passkey", uid)
        val keyStore = KeyStore.getInstance(KEYSTORE_PROVIDER).apply { load(null) }
        if (!keyStore.containsAlias(alias)) {
            val generator = KeyPairGenerator.getInstance(
                KeyProperties.KEY_ALGORITHM_EC,
                KEYSTORE_PROVIDER
            )
            val spec = KeyGenParameterSpec.Builder(
                alias,
                KeyProperties.PURPOSE_SIGN or KeyProperties.PURPOSE_VERIFY
            )
                .setAlgorithmParameterSpec(ECGenParameterSpec("secp256r1"))
                .setDigests(KeyProperties.DIGEST_SHA256)
                .build()
            generator.initialize(spec)
            generator.generateKeyPair()
        }
        val cert = keyStore.getCertificate(alias)
        val pubBytes = cert?.publicKey?.encoded ?: alias.toByteArray()
        return "cred_" + AgreementHasher.computeBytesSha256(pubBytes).take(24)
    }

    fun signChallengeWithKeystore(uid: String, challengePayload: String): Pair<String, String> {
        val alias = canonicalAlias("meethaq_passkey", uid)
        val credentialId = getOrCreateKeystoreCredentialId(uid)
        val keyStore = KeyStore.getInstance(KEYSTORE_PROVIDER).apply { load(null) }
        val privateKey = keyStore.getKey(alias, null) as? PrivateKey
            ?: throw IllegalStateException("مفتاح التوقيع الآمن غير متوفر في AndroidKeyStore.")
        val sig = Signature.getInstance("SHA256withECDSA")
        sig.initSign(privateKey)
        sig.update(challengePayload.toByteArray(Charsets.UTF_8))
        val signedBytes = sig.sign()
        return credentialId to AgreementHasher.computeBytesSha256(signedBytes)
    }

    fun authenticateAndSign(
        activity: FragmentActivity,
        uid: String,
        agreementCode: String,
        versionHash: String,
        onSuccess: (BiometricSignatureResult) -> Unit,
        onRequireDevicePasskeyFallback: (reason: String) -> Unit,
        onError: (String) -> Unit
    ) {
        val availability = checkAvailability(activity)
        if (availability == BiometricAvailability.PASSKEY_APP_FALLBACK_REQUIRED) {
            onRequireDevicePasskeyFallback(
                "لا تتوفر بصمة حيوية أو قفل شاشة مفعّل على هذا الجهاز حالياً. يمكنك المتابعة بمفتاح Passkey المحمي على الجهاز."
            )
            return
        }

        val challengePayload = "$agreementCode|$versionHash|${System.currentTimeMillis()}"
        val cryptoInit: Pair<String, Signature>? = if (
            Build.VERSION.SDK_INT >= Build.VERSION_CODES.R ||
            availability == BiometricAvailability.BIOMETRIC_OR_DEVICE_CREDENTIAL
        ) {
            runCatching { initBiometricBoundSignature(uid) }.getOrNull()
        } else {
            null
        }

        val executor = ContextCompat.getMainExecutor(activity)
        val callback = object : BiometricPrompt.AuthenticationCallback() {
            override fun onAuthenticationSucceeded(result: BiometricPrompt.AuthenticationResult) {
                val signedPair: Pair<String, String> = try {
                    val authedSignature = result.cryptoObject?.signature
                    if (authedSignature != null && cryptoInit != null) {
                        authedSignature.update(challengePayload.toByteArray(Charsets.UTF_8))
                        val bytes = authedSignature.sign()
                        cryptoInit.first to AgreementHasher.computeBytesSha256(bytes)
                    } else {
                        signChallengeWithKeystore(uid, challengePayload)
                    }
                } catch (_: Exception) {
                    onError("تعذّر التوقيع عبر مفتاح الأمان المحلي على هذا الجهاز.")
                    return
                }
                val (credentialId, signatureHex) = signedPair
                val isBiometric = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.R) {
                    result.authenticationType == BiometricPrompt.AUTHENTICATION_RESULT_TYPE_BIOMETRIC
                } else {
                    availability == BiometricAvailability.BIOMETRIC_OR_DEVICE_CREDENTIAL
                }
                val method = if (isBiometric) {
                    "BIOMETRIC_KEYSTORE"
                } else {
                    "DEVICE_CREDENTIAL_PASSKEY"
                }
                onSuccess(
                    BiometricSignatureResult(
                        credentialId = credentialId,
                        signatureHex = signatureHex,
                        biometricVerified = isBiometric,
                        verificationMethod = method
                    )
                )
            }

            override fun onAuthenticationError(errorCode: Int, errString: CharSequence) {
                when (errorCode) {
                    BiometricPrompt.ERROR_NO_BIOMETRICS,
                    BiometricPrompt.ERROR_HW_NOT_PRESENT,
                    BiometricPrompt.ERROR_NO_DEVICE_CREDENTIAL -> {
                        onRequireDevicePasskeyFallback(errString.toString())
                    }
                    BiometricPrompt.ERROR_USER_CANCELED,
                    BiometricPrompt.ERROR_NEGATIVE_BUTTON,
                    BiometricPrompt.ERROR_CANCELED -> {
                        onError("تم إلغاء التحقق البيومتري.")
                    }
                    else -> onError("تعذّر إتمام التحقق البيومتري: $errString")
                }
            }
        }

        val prompt = BiometricPrompt(activity, executor, callback)
        val builder = BiometricPrompt.PromptInfo.Builder()
            .setTitle("التوقيع البيومتري الموثّق")
            .setSubtitle("تأكيد الهوية لتوقيع الميثاق $agreementCode")
            .setDescription("تبقى بيانات البصمة داخل جهازك فقط ويتم حفظ معرّف المفتاح credentialId فقط.")

        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.R) {
            builder.setAllowedAuthenticators(
                BiometricManager.Authenticators.BIOMETRIC_STRONG or
                    BiometricManager.Authenticators.DEVICE_CREDENTIAL
            )
        } else if (cryptoInit != null && availability == BiometricAvailability.BIOMETRIC_OR_DEVICE_CREDENTIAL) {
            builder.setNegativeButtonText("إلغاء")
        } else {
            @Suppress("DEPRECATION")
            builder.setDeviceCredentialAllowed(true)
        }

        try {
            val sigToBind = cryptoInit?.second
            if (sigToBind != null && (
                    Build.VERSION.SDK_INT >= Build.VERSION_CODES.R ||
                        availability == BiometricAvailability.BIOMETRIC_OR_DEVICE_CREDENTIAL
                    )
            ) {
                prompt.authenticate(builder.build(), BiometricPrompt.CryptoObject(sigToBind))
            } else {
                prompt.authenticate(builder.build())
            }
        } catch (e: Exception) {
            onRequireDevicePasskeyFallback(
                e.localizedMessage ?: "تعذّر تشغيل نافذة البصمة، تم التبديل لمفتاح الجهاز."
            )
        }
    }
}
