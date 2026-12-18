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
import androidx.fragment.app.FragmentActivity
import androidx.lifecycle.viewmodel.compose.viewModel
import com.example.data.local.SettingsDataStore
import com.example.data.model.TogetherSettings
import com.example.data.remote.AuthRepository
import com.example.security.configureAppCheck
import com.example.ui.navigation.SignedInTogetherShell
import com.example.ui.screens.AuthScreen
import com.example.ui.screens.OnboardingScreen
import com.example.ui.screens.SplashScreen
import com.example.ui.theme.TogetherTheme
import com.example.ui.viewmodel.MainAppViewModel
import kotlinx.coroutines.launch

class MainActivity : FragmentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        enableEdgeToEdge()
        super.onCreate(savedInstanceState)

        // Initialize App Check safely when Firebase is bundled (does not block dev-mode mobile login)
        runCatching { configureAppCheck(this, intent) }

        setContent {
            val context = this
            val scope = rememberCoroutineScope()
            val settingsStore = remember { SettingsDataStore(context.applicationContext) }
            val settings by settingsStore.settingsFlow.collectAsState(initial = TogetherSettings())
            val onboardingDone by settingsStore.onboardingCompleted.collectAsState(initial = false)
            val activeSession by AuthRepository.observeSession(context.applicationContext).collectAsState()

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
                    !onboardingDone && activeSession == null -> {
                        OnboardingScreen(
                            onComplete = {
                                scope.launch { settingsStore.setOnboardingCompleted(true) }
                            }
                        )
                    }
                    activeSession == null -> {
                        AuthScreen(
                            onAuthenticated = {
                                scope.launch {
                                    if (!onboardingDone) settingsStore.setOnboardingCompleted(true)
                                }
                            }
                        )
                    }
                    else -> {
                        val session = activeSession!!
                        key(session.userId) {
                            val vm: MainAppViewModel = viewModel(
                                key = "together_vm_${session.userId}",
                                factory = MainAppViewModel.factory(context.applicationContext, session.userId)
                            )
                            SignedInTogetherShell(
                                vm = vm,
                                firebaseDisplayName = session.displayName,
                                onSignOut = {
                                    AuthRepository.signOut(context.applicationContext)
                                }
                            )
                        }
                    }
                }
            }
        }
    }
}
