package com.example

import android.content.Intent
import android.os.Bundle
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.fragment.app.FragmentActivity
import androidx.lifecycle.ViewModelProvider.AndroidViewModelFactory.Companion.APPLICATION_KEY
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import androidx.lifecycle.viewmodel.initializer
import androidx.lifecycle.viewmodel.viewModelFactory
import com.example.data.AgreementRepository
import com.example.data.DEFAULT_LOCAL_NAME
import com.example.data.LOCAL_USER_ID
import com.example.ui.MeethaqApp
import com.example.ui.theme.MeethaqTheme
import com.example.ui.viewmodel.MeethaqViewModel

class MainActivity : FragmentActivity() {

    private var pendingDeepLinkUri by mutableStateOf<String?>(null)

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        pendingDeepLinkUri = intent?.data?.toString()
        try {
            enableEdgeToEdge()
        } catch (e: Throwable) {
            android.util.Log.w("MainActivity", "enableEdgeToEdge warning", e)
        }
        setContent {
            MeethaqRoot(
                pendingDeepLinkUri = pendingDeepLinkUri,
                onDeepLinkConsumed = { pendingDeepLinkUri = null }
            )
        }
    }

    override fun onNewIntent(intent: Intent) {
        super.onNewIntent(intent)
        setIntent(intent)
        intent.data?.toString()?.let { uri ->
            pendingDeepLinkUri = uri
        }
    }
}

@Composable
fun MeethaqRoot(
    pendingDeepLinkUri: String? = null,
    onDeepLinkConsumed: () -> Unit = {}
) {
    val viewModel: MeethaqViewModel = viewModel(
        key = LOCAL_USER_ID,
        factory = viewModelFactory {
            initializer {
                val app = checkNotNull(this[APPLICATION_KEY]) {
                    "APPLICATION_KEY missing from CreationExtras"
                }
                MeethaqViewModel(
                    repository = AgreementRepository(app.applicationContext),
                    appContext = app.applicationContext,
                    currentUserId = LOCAL_USER_ID,
                    currentUserEmail = "",
                    currentUserPhone = ""
                )
            }
        }
    )

    val themePreference by viewModel.themePreference.collectAsStateWithLifecycle()
    val userProfile by viewModel.userProfile.collectAsStateWithLifecycle()
    val displayName = userProfile?.fullName?.trim()?.takeIf { it.isNotEmpty() } ?: DEFAULT_LOCAL_NAME
    val photoUrl = userProfile?.photoURL

    MeethaqTheme(themePreference = themePreference) {
        MeethaqApp(
            viewModel = viewModel,
            displayName = displayName,
            photoUrl = photoUrl,
            pendingDeepLinkUri = pendingDeepLinkUri,
            onDeepLinkConsumed = onDeepLinkConsumed
        )
    }
}
