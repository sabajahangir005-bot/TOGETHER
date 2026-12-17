package com.example

import android.os.Bundle
import android.view.WindowManager
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.credentials.CredentialManager
import androidx.fragment.app.FragmentActivity
import androidx.lifecycle.viewmodel.compose.viewModel
import com.example.data.local.SettingsDataStore
import com.example.data.model.TogetherSettings
import com.example.data.remote.AuthRepository
import com.example.data.remote.authStateFlow
import com.example.security.configureAppCheck
import com.example.ui.navigation.SignedInTogetherShell
import com.example.ui.screens.AuthScreen
import com.example.ui.screens.OnboardingScreen
import com.example.ui.screens.SplashScreen
import com.example.ui.theme.TogetherTheme
import com.example.ui.viewmodel.MainAppViewModel
import com.google.firebase.Firebase
import com.google.firebase.auth.auth
import kotlinx.coroutines.launch

class MainActivity : FragmentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        enableEdgeToEdge()
        super.onCreate(savedInstanceState)

        // MUST execute before any ViewModel or Firebase.ai / Firestore call
        configureAppCheck(this, intent)

        setContent {
            val context = this
            val scope = rememberCoroutineScope()
            val settingsStore = remember { SettingsDataStore(context.applicationContext) }
            val settings by settingsStore.settingsFlow.collectAsState(initial = TogetherSettings())
            val onboardingDone by settingsStore.onboardingCompleted.collectAsState(initial = false)
            val firebaseUser by Firebase.auth.authStateFlow().collectAsState(initial = Firebase.auth.currentUser)
            val credentialManager = remember { CredentialManager.create(context) }

            var splashFinished by remember { mutableStateOf(false) }

            // Enforce FLAG_SECURE whenever Screenshot Protection is enabled in Privacy Settings
            LaunchedEffect(settings.screenshotProtection) {
                if (settings.screenshotProtection) {
                    window.setFlags(
                        WindowManager.LayoutParams.FLAG_SECURE,
                        WindowManager.LayoutParams.FLAG_SECURE
                    )
                } else {
                    window.clearFlags(WindowManager.LayoutParams.FLAG_SECURE)
                }
            }

            TogetherTheme(
                themeMode = settings.themeMode,
                accentPreset = settings.accentPreset,
                fontOption = settings.fontOption,
                fontScale = settings.fontScale
            ) {
                when {
                    !splashFinished -> {
                        SplashScreen(onFinished = { splashFinished = true })
                    }
                    !onboardingDone && firebaseUser == null -> {
                        OnboardingScreen(
                            onComplete = {
                                scope.launch { settingsStore.setOnboardingCompleted(true) }
                            }
                        )
                    }
                    firebaseUser == null -> {
                        AuthScreen(onAuthenticated = {})
                    }
                    else -> {
                        val user = firebaseUser!!
                        key(user.uid) {
                            val vm: MainAppViewModel = viewModel(
                                key = "together_vm_${user.uid}",
                                factory = MainAppViewModel.factory(context.applicationContext, user.uid)
                            )
                            SignedInTogetherShell(
                                vm = vm,
                                firebaseDisplayName = user.displayName ?: user.email?.substringBefore("@") ?: "TOGETHER User",
                                onSignOut = {
                                    AuthRepository.signOut(credentialManager, scope)
                                }
                            )
                        }
                    }
                }
            }
        }
    }
}
