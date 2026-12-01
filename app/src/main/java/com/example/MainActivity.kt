package com.example

import android.content.Intent
import android.os.Bundle
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.fragment.app.FragmentActivity
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.platform.LocalContext
import androidx.credentials.CredentialManager
import androidx.lifecycle.ViewModelProvider.AndroidViewModelFactory.Companion.APPLICATION_KEY
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import androidx.lifecycle.viewmodel.initializer
import androidx.lifecycle.viewmodel.viewModelFactory
import com.example.data.AgreementRepository
import com.example.data.AuthManager
import com.example.data.AuthManager.authStateFlow
import com.example.model.ThemePreference
import com.example.ui.MeethaqAuthenticatedApp
import com.example.ui.screens.AuthScreen
import com.example.ui.screens.InvitePublicScreen
import com.example.ui.screens.extractInviteToken
import com.example.ui.theme.MeethaqTheme
import com.example.ui.viewmodel.MeethaqViewModel
import com.google.firebase.Firebase
import com.google.firebase.FirebaseApp
import com.google.firebase.FirebaseOptions
import com.google.firebase.auth.auth
import com.google.firebase.firestore.FirebaseFirestore
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.flowOf
import java.util.Locale

class MainActivity : FragmentActivity() {
    private val pendingInviteTokenFlow = MutableStateFlow<String?>(null)
    private val pendingAgreementToOpenFlow = MutableStateFlow<String?>(null)

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        ensureFirebase()
        try {
            enableEdgeToEdge()
        } catch (e: Throwable) {
            android.util.Log.w("MainActivity", "enableEdgeToEdge warning", e)
        }
        try {
            extractInviteToken(intent?.dataString)?.let { token ->
                pendingInviteTokenFlow.value = token
            }
        } catch (e: Throwable) {
            android.util.Log.w("MainActivity", "extractInviteToken warning", e)
        }
        setContent {
            AppNavigation(
                pendingInviteTokenFlow = pendingInviteTokenFlow,
                pendingAgreementToOpenFlow = pendingAgreementToOpenFlow
            )
        }
    }

    private fun ensureFirebase() {
        try {
            if (FirebaseApp.getApps(this).isEmpty()) {
                val options = FirebaseOptions.Builder()
                    .setApplicationId("1:492893012879:android:6971178760e546aa9981fa")
                    .setApiKey("AIzaSyBCYhGua7HRznZb9mUIDjx0-vgR9cn7H-0")
                    .setProjectId("gen-lang-client-0199534867")
                    .setGcmSenderId("492893012879")
                    .setStorageBucket("gen-lang-client-0199534867.firebasestorage.app")
                    .build()
                FirebaseApp.initializeApp(this, options)
                android.util.Log.i("MainActivity", "FirebaseApp initialized via fallback options.")
            }
        } catch (e: Throwable) {
            android.util.Log.e("MainActivity", "Failed to initialize FirebaseApp", e)
        }
    }

    override fun onNewIntent(intent: Intent) {
        super.onNewIntent(intent)
        setIntent(intent)
        try {
            extractInviteToken(intent.dataString)?.let { token ->
                pendingInviteTokenFlow.value = token
            }
        } catch (e: Throwable) {
            android.util.Log.w("MainActivity", "onNewIntent extractInviteToken warning", e)
        }
    }
}

@Composable
fun AppNavigation(
    pendingInviteTokenFlow: MutableStateFlow<String?>,
    pendingAgreementToOpenFlow: MutableStateFlow<String?>
) {
    val auth = remember {
        try {
            Firebase.auth
        } catch (e: Throwable) {
            android.util.Log.e("AppNavigation", "Firebase.auth access error", e)
            null
        }
    }
    val initialUser = remember(auth) {
        try {
            auth?.currentUser
        } catch (e: Throwable) {
            android.util.Log.w("AppNavigation", "Firebase currentUser initial access warning", e)
            null
        }
    }
    val currentUser by (auth?.authStateFlow() ?: flowOf(null))
        .collectAsStateWithLifecycle(initialValue = initialUser)
    var unauthThemePreference by remember { mutableStateOf(ThemePreference.SYSTEM) }

    val pendingInviteToken by pendingInviteTokenFlow.collectAsStateWithLifecycle()
    val pendingAgreementToOpen by pendingAgreementToOpenFlow.collectAsStateWithLifecycle()
    var bypassInviteForSignIn by remember { mutableStateOf(false) }

    val user = currentUser
    // ProtectedRoute Gate: redirects all internal screens to AuthScreen when unauthenticated,
    // except public /invite/{token} preview + OTP verification flow.
    if (user == null) {
        MeethaqTheme(themePreference = unauthThemePreference) {
            val activeToken = pendingInviteToken
            if (activeToken != null && !bypassInviteForSignIn) {
                InvitePublicScreen(
                    token = activeToken,
                    isSignedIn = false,
                    currentUserEmail = "",
                    currentUserPhone = "",
                    onBack = { pendingInviteTokenFlow.value = null },
                    onRequestSignIn = { bypassInviteForSignIn = true },
                    onVerifiedAndReady = { agreementId ->
                        pendingAgreementToOpenFlow.value = agreementId
                        pendingInviteTokenFlow.value = null
                        bypassInviteForSignIn = false
                    }
                )
            } else {
                AuthScreen(
                    themePreference = unauthThemePreference,
                    onToggleTheme = { unauthThemePreference = it },
                    onAuthSuccess = { bypassInviteForSignIn = false },
                    onOpenInviteToken = { token ->
                        bypassInviteForSignIn = false
                        pendingInviteTokenFlow.value = token
                    }
                )
            }
        }
    } else {
        val uid = user.uid
        val email = user.email?.trim()?.lowercase(Locale.US).orEmpty()
        val phone = user.phoneNumber?.trim().orEmpty()
        val displayName = user.displayName?.trim()?.takeIf { it.isNotEmpty() }
            ?: email.substringBefore("@").ifEmpty { phone.ifEmpty { "مستخدم ميثاق" } }
        val photoUrl = user.photoUrl?.toString()

        LaunchedEffect(uid) {
            bypassInviteForSignIn = false
        }

        key(uid) {
            val context = LocalContext.current
            val scope = rememberCoroutineScope()
            val credentialManager = remember(context) {
                try {
                    CredentialManager.create(context)
                } catch (e: Throwable) {
                    android.util.Log.w("MainActivity", "CredentialManager.create failed", e)
                    null
                }
            }

            val viewModel: MeethaqViewModel = viewModel(
                key = uid,
                factory = viewModelFactory {
                    initializer {
                        val app = checkNotNull(this[APPLICATION_KEY]) {
                            "APPLICATION_KEY missing from CreationExtras"
                        }
                        val databaseId = try {
                            app.getString(R.string.firestore_database_id)
                        } catch (_: Exception) {
                            "ai-studio-android-meethaq-004c6469-042b-420a-85ea-1dfcb68163c7"
                        }
                        val db = try {
                            FirebaseFirestore.getInstance(databaseId)
                        } catch (e: Exception) {
                            android.util.Log.w("MainActivity", "Using default Firestore instance", e)
                            FirebaseFirestore.getInstance()
                        }
                        MeethaqViewModel(
                            repository = AgreementRepository(db),
                            appContext = app.applicationContext,
                            currentUserId = uid,
                            currentUserEmail = email,
                            currentUserPhone = phone
                        )
                    }
                }
            )

            val themePreference by viewModel.themePreference.collectAsStateWithLifecycle()
            val userProfile by viewModel.userProfile.collectAsStateWithLifecycle()
            val sessionRevoked by viewModel.sessionRevokedExternally.collectAsStateWithLifecycle()
            val effectivePhone = userProfile?.phone?.ifBlank { phone } ?: phone

            LaunchedEffect(sessionRevoked) {
                if (sessionRevoked) {
                    AuthManager.signOut(
                        credentialManager = credentialManager,
                        scope = scope
                    )
                }
            }

            MeethaqTheme(themePreference = themePreference) {
                val activeToken = pendingInviteToken
                if (activeToken != null) {
                    InvitePublicScreen(
                        token = activeToken,
                        isSignedIn = true,
                        currentUserEmail = email,
                        currentUserPhone = effectivePhone,
                        onBack = { pendingInviteTokenFlow.value = null },
                        onRequestSignIn = { pendingInviteTokenFlow.value = null },
                        onVerifiedAndReady = { agreementId ->
                            viewModel.selectAgreement(agreementId)
                            pendingAgreementToOpenFlow.value = agreementId
                            pendingInviteTokenFlow.value = null
                        }
                    )
                } else {
                    MeethaqAuthenticatedApp(
                        viewModel = viewModel,
                        displayName = displayName,
                        photoUrl = photoUrl,
                        pendingAgreementToOpen = pendingAgreementToOpen,
                        onConsumedPendingAgreement = { pendingAgreementToOpenFlow.value = null },
                        onOpenInviteToken = { token -> pendingInviteTokenFlow.value = token },
                        onSignOutClick = {
                            viewModel.revokeSession(viewModel.currentSessionId) {
                                AuthManager.signOut(
                                    credentialManager = credentialManager,
                                    scope = scope
                                )
                            }
                        },
                        onSignOutAllDevicesClick = {
                            viewModel.revokeAllSessions {
                                AuthManager.signOut(
                                    credentialManager = credentialManager,
                                    scope = scope
                                )
                            }
                        }
                    )
                }
            }
        }
    }
}

