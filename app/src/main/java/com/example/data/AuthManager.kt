package com.example.data

import android.app.Activity
import android.content.Context
import android.content.ContextWrapper
import android.content.pm.PackageManager
import android.os.Build
import android.util.Log
import androidx.credentials.ClearCredentialStateRequest
import androidx.credentials.CredentialManager
import androidx.credentials.CustomCredential
import androidx.credentials.GetCredentialRequest
import androidx.credentials.exceptions.GetCredentialCancellationException
import androidx.credentials.exceptions.GetCredentialException
import androidx.credentials.exceptions.NoCredentialException
import com.example.R
import com.google.android.libraries.identity.googleid.GetGoogleIdOption
import com.google.android.libraries.identity.googleid.GetSignInWithGoogleOption
import com.google.android.libraries.identity.googleid.GoogleIdTokenCredential
import com.google.android.libraries.identity.googleid.GoogleIdTokenCredential.Companion.TYPE_GOOGLE_ID_TOKEN_CREDENTIAL
import com.google.firebase.Firebase
import com.google.firebase.FirebaseTooManyRequestsException
import com.google.firebase.auth.EmailAuthProvider
import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.auth.FirebaseAuthException
import com.google.firebase.auth.FirebaseUser
import com.google.firebase.auth.GoogleAuthProvider
import com.google.firebase.auth.OAuthProvider
import com.google.firebase.auth.auth
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.NonCancellable
import kotlinx.coroutines.channels.awaitClose
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.callbackFlow
import kotlinx.coroutines.launch
import kotlinx.coroutines.tasks.await
import kotlinx.coroutines.withContext
import java.security.MessageDigest
import java.util.Locale

object AuthManager {

    private const val TAG = "Auth"
    private const val REGISTERED_DEBUG_SHA1 = "438c36ad567ed8203cabea6c2a0731693eb4cb3d"

    fun FirebaseAuth.authStateFlow(): Flow<FirebaseUser?> = callbackFlow {
        val listener = FirebaseAuth.AuthStateListener { auth ->
            val user = try { auth.currentUser } catch (_: Throwable) { null }
            trySend(user)
        }
        try {
            addAuthStateListener(listener)
        } catch (e: Throwable) {
            Log.w(TAG, "addAuthStateListener warning", e)
            trySend(null)
        }
        awaitClose {
            try {
                removeAuthStateListener(listener)
            } catch (_: Throwable) { }
        }
    }

    /**
     * تحويل أخطاء المصادقة إلى رسائل عامة آمنة لا تكشف وجود الحساب أو تفاصيل داخلية.
     */
    fun toGenericAuthError(error: Throwable?): String {
        return when (error) {
            is NoCredentialException ->
                "لا يوجد حساب Google مسجّل على هذا الجهاز حالياً. أضف حساب Google أو استخدم الدخول عبر متصفح Google أدناه."
            is GetCredentialException ->
                "تعذّر إتمام الدخول عبر نافذة Google السريعة. يمكنك المحاولة مجدداً أو استخدام الدخول عبر متصفح Google أدناه."
            is FirebaseTooManyRequestsException ->
                "تم تجاوز عدد المحاولات المسموح به مؤقتاً. يرجى المحاولة لاحقاً."
            is FirebaseAuthException -> {
                val code = error.errorCode
                when {
                    code.contains("TOO_MANY_REQUESTS", ignoreCase = true) ->
                        "تم تجاوز الحد المسموح للمحاولات. يرجى المحاولة لاحقاً."
                    code.contains("CREDENTIAL_ALREADY_IN_USE", ignoreCase = true) ->
                        "هذا الحساب مرتبط بمستخدم آخر بالفعل."
                    code.contains("WEB_CONTEXT_CANCELED", ignoreCase = true) ->
                        "تم إلغاء نافذة تسجيل الدخول عبر المتصفح. يمكنك المحاولة مجدداً."
                    code.contains("OPERATION_NOT_ALLOWED", ignoreCase = true) ||
                        code.contains("APP_NOT_AUTHORIZED", ignoreCase = true) ||
                        code.contains("MISSING_CLIENT_IDENTIFIER", ignoreCase = true) ->
                        "طريقة المصادقة المحددة غير مفعّلة حالياً، يرجى المحاولة مجدداً."
                    code.contains("NETWORK", ignoreCase = true) ->
                        "تعذّر الاتصال بالخادم، تحقق من اتصالك بالإنترنت."
                    else -> "تعذّر إتمام تسجيل الدخول. يرجى التحقق من اتصالك والمحاولة عبر Google."
                }
            }
            else -> "حدث خطأ غير متوقع، يرجى المحاولة لاحقاً."
        }
    }

    private tailrec fun Context.findActivity(): Activity? = when (this) {
        is Activity -> this
        is ContextWrapper -> baseContext.findActivity()
        else -> null
    }

    private fun resolveWebClientId(context: Context): String? {
        return try {
            context.getString(R.string.default_web_client_id).trim().takeIf { it.isNotEmpty() }
        } catch (_: Exception) {
            null
        }
    }

    @Suppress("DEPRECATION")
    private fun isRegisteredDebugSha1(context: Context): Boolean? {
        return try {
            val pm = context.packageManager ?: return null
            val pkgName = context.packageName
            val signatures = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.P) {
                val info = pm.getPackageInfo(pkgName, PackageManager.GET_SIGNING_CERTIFICATES)
                val signingInfo = info.signingInfo ?: return null
                if (signingInfo.hasMultipleSigners()) {
                    signingInfo.apkContentsSigners
                } else {
                    signingInfo.signingCertificateHistory
                }
            } else {
                pm.getPackageInfo(pkgName, PackageManager.GET_SIGNATURES).signatures
            } ?: return null

            val digest = MessageDigest.getInstance("SHA-1")
            val sha1List = signatures.map { sig ->
                digest.digest(sig.toByteArray()).joinToString("") { "%02x".format(it) }
                    .lowercase(Locale.US)
            }
            if (sha1List.isEmpty()) null else sha1List.any { it == REGISTERED_DEBUG_SHA1 }
        } catch (_: Throwable) {
            null
        }
    }

    private fun isPlayServicesMisconfiguredCancel(error: GetCredentialCancellationException): Boolean {
        val msg = listOfNotNull(error.errorMessage?.toString(), error.message)
            .joinToString(" ")
            .lowercase(Locale.US)
        return msg.contains("28444") ||
            msg.contains("developer") ||
            msg.contains("sync") ||
            msg.contains("blocked") ||
            msg.contains("caller") ||
            msg.contains("reauth") ||
            msg.contains("16:")
    }

    fun consumePendingGoogleBrowserSignIn(
        context: Context,
        onAuthSuccess: () -> Unit,
        onAuthError: (String) -> Unit
    ) {
        try {
            val pendingTask = Firebase.auth.pendingAuthResult ?: return
            pendingTask
                .addOnSuccessListener {
                    AuthRateLimiter(context).resetOnSuccess()
                    onAuthSuccess()
                }
                .addOnFailureListener { e ->
                    Log.w(TAG, "Pending Google browser auth failed: ${e.message}", e)
                    onAuthError(toGenericAuthError(e))
                }
        } catch (e: Throwable) {
            Log.w(TAG, "consumePendingGoogleBrowserSignIn warning: ${e.message}")
        }
    }

    fun signInWithGoogleViaBrowser(
        context: Context,
        onAuthSuccess: () -> Unit,
        onAuthError: (String) -> Unit,
        onAuthCancelled: () -> Unit = {}
    ) {
        val activity = context.findActivity() ?: run {
            onAuthError("تعذّر إتمام الطلب حالياً، حاول لاحقاً.")
            return
        }
        try {
            val provider = OAuthProvider.newBuilder("google.com")
                .addCustomParameter("prompt", "select_account")
                .build()

            Firebase.auth.startActivityForSignInWithProvider(activity, provider)
                .addOnSuccessListener {
                    AuthRateLimiter(context).resetOnSuccess()
                    onAuthSuccess()
                }
                .addOnFailureListener { e ->
                    Log.w(TAG, "Google browser OAuth failed: ${e.message}", e)
                    if (e is FirebaseAuthException && e.errorCode.contains("WEB_CONTEXT_CANCELED", ignoreCase = true)) {
                        onAuthCancelled()
                    } else {
                        AuthRateLimiter(context).recordFailure()
                        onAuthError(toGenericAuthError(e))
                    }
                }
        } catch (e: Exception) {
            Log.e(TAG, "startActivityForSignInWithProvider failed", e)
            onAuthError(toGenericAuthError(e))
        }
    }

    fun attemptAutoSignIn(
        context: Context,
        credentialManager: CredentialManager?,
        scope: CoroutineScope,
        onAuthSuccess: () -> Unit,
        onUnauthenticated: () -> Unit
    ) {
        if (credentialManager == null) {
            onUnauthenticated()
            return
        }
        val currentUser = try {
            Firebase.auth.currentUser
        } catch (_: Throwable) {
            null
        }
        if (currentUser != null) {
            onAuthSuccess()
            return
        }
        if (isRegisteredDebugSha1(context) == false) {
            onUnauthenticated()
            return
        }
        try {
            val clientId = resolveWebClientId(context) ?: run {
                onUnauthenticated()
                return
            }

            val googleIdOption = GetGoogleIdOption.Builder()
                .setFilterByAuthorizedAccounts(true)
                .setServerClientId(clientId)
                .setAutoSelectEnabled(true)
                .build()

            val request = GetCredentialRequest.Builder()
                .addCredentialOption(googleIdOption)
                .build()

            scope.launch {
                try {
                    val activityContext = context.findActivity() ?: run {
                        onUnauthenticated()
                        return@launch
                    }
                    val cred = credentialManager.getCredential(activityContext, request).credential
                    if (cred is CustomCredential && cred.type == TYPE_GOOGLE_ID_TOKEN_CREDENTIAL) {
                        val token = GoogleIdTokenCredential.createFrom(cred.data).idToken
                        Firebase.auth.signInWithCredential(GoogleAuthProvider.getCredential(token, null)).await()
                        AuthRateLimiter(context).resetOnSuccess()
                        onAuthSuccess()
                    } else {
                        onUnauthenticated()
                    }
                } catch (_: Throwable) {
                    onUnauthenticated()
                }
            }
        } catch (e: Throwable) {
            Log.w(TAG, "attemptAutoSignIn option building failed", e)
            onUnauthenticated()
        }
    }

    fun onGoogleSignInClicked(
        context: Context,
        credentialManager: CredentialManager?,
        scope: CoroutineScope,
        onAuthSuccess: () -> Unit,
        onAuthError: (String) -> Unit,
        onAuthCancelled: () -> Unit,
        onFallbackAvailable: () -> Unit = {}
    ) {
        val rateLimiter = AuthRateLimiter(context)
        val status = rateLimiter.checkAllowed()
        if (!status.allowed) {
            val mins = ((status.waitSeconds + 59L) / 60L).coerceAtLeast(1L)
            onAuthError("تم إيقاف محاولات الدخول مؤقتاً. يرجى المحاولة بعد $mins دقيقة.")
            return
        }

        val activity = context.findActivity() ?: run {
            onAuthError("تعذّر إتمام الطلب حالياً، حاول لاحقاً.")
            return
        }

        // If Play Services Credential Manager is unavailable OR the APK's SHA-1 does not match the
        // Firebase OAuth SHA-1 (e.g. fresh CI debug key), Credential Manager immediately aborts with
        // GetCredentialCancellationException. Route directly to Firebase Google OAuth via browser.
        if (credentialManager == null || isRegisteredDebugSha1(activity) == false) {
            Log.w(TAG, "CredentialManager skipped (null=${credentialManager == null}, sha1Mismatch=true); using Google web OAuth.")
            signInWithGoogleViaBrowser(
                context = activity,
                onAuthSuccess = onAuthSuccess,
                onAuthError = onAuthError,
                onAuthCancelled = onAuthCancelled
            )
            return
        }

        val clientId = resolveWebClientId(activity) ?: run {
            onAuthError(activity.getString(R.string.error_config_missing))
            return
        }

        val signInOption = GetSignInWithGoogleOption.Builder(serverClientId = clientId).build()
        val request = GetCredentialRequest.Builder()
            .addCredentialOption(signInOption)
            .build()

        scope.launch {
            try {
                val cred = credentialManager.getCredential(activity, request).credential
                if (cred is CustomCredential && cred.type == TYPE_GOOGLE_ID_TOKEN_CREDENTIAL) {
                    val token = GoogleIdTokenCredential.createFrom(cred.data).idToken
                    Firebase.auth.signInWithCredential(GoogleAuthProvider.getCredential(token, null)).await()
                    rateLimiter.resetOnSuccess()
                    onAuthSuccess()
                } else {
                    rateLimiter.recordFailure()
                    onFallbackAvailable()
                    onAuthError("تعذّر التحقق من بيانات الاعتماد، حاول عبر متصفح Google أدناه.")
                }
            } catch (e: GetCredentialCancellationException) {
                Log.w(TAG, "Google Sign-In flow cancelled or dismissed: ${e.message}", e)
                if (isPlayServicesMisconfiguredCancel(e)) {
                    signInWithGoogleViaBrowser(
                        context = activity,
                        onAuthSuccess = onAuthSuccess,
                        onAuthError = onAuthError,
                        onAuthCancelled = onAuthCancelled
                    )
                } else {
                    onFallbackAvailable()
                    onAuthCancelled()
                }
            } catch (e: GetCredentialException) {
                Log.w(TAG, "Credential Manager error: ${e.message}", e)
                onFallbackAvailable()
                onAuthError(toGenericAuthError(e))
            } catch (e: Exception) {
                Log.e(TAG, "Google Sign-In failed", e)
                rateLimiter.recordFailure()
                onFallbackAvailable()
                onAuthError(toGenericAuthError(e))
            }
        }
    }

    fun hasPasswordProvider(user: FirebaseUser?): Boolean {
        return user?.providerData?.any { it.providerId == EmailAuthProvider.PROVIDER_ID } == true
    }

    suspend fun updateLocalPasswordIfSupported(newPassword: String): Result<Unit> {
        val user = try {
            Firebase.auth.currentUser
        } catch (_: Throwable) {
            null
        } ?: return Result.failure(IllegalStateException("يجب تسجيل الدخول أولاً."))
        if (!hasPasswordProvider(user)) {
            return Result.failure(
                IllegalStateException("حسابك مسجّل وموثّق عبر Google ولا يستخدم كلمة مرور محلية.")
            )
        }
        if (newPassword.length < 8) {
            return Result.failure(IllegalArgumentException("كلمة المرور يجب أن تكون 8 أحرف على الأقل."))
        }
        return try {
            user.updatePassword(newPassword).await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            Log.e(TAG, "Password update failed", e)
            Result.failure(IllegalStateException(toGenericAuthError(e)))
        }
    }

    fun signOut(
        credentialManager: CredentialManager?,
        scope: CoroutineScope,
        onSignOutComplete: () -> Unit = {}
    ) {
        scope.launch {
            withContext(NonCancellable) {
                try {
                    credentialManager?.clearCredentialState(ClearCredentialStateRequest())
                } catch (e: Throwable) {
                    Log.w(TAG, "Failed to clear credential state: ${e.message}")
                } finally {
                    try {
                        Firebase.auth.signOut()
                    } catch (e: Throwable) {
                        Log.w(TAG, "Firebase.auth.signOut warning: ${e.message}")
                    }
                    onSignOutComplete()
                }
            }
        }
    }
}

