package com.example

import android.os.Bundle
import android.view.WindowManager
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.runtime.DisposableEffect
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
import com.example.security.configureAppCheck
import com.example.ui.navigation.SignedInTogetherShell
import com.example.ui.screens.AuthScreen
import com.example.ui.screens.OnboardingScreen
import com.example.ui.screens.SplashScreen
import com.example.ui.theme.TogetherTheme
import com.example.ui.viewmodel.MainAppViewModel
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import com.google.firebase.Firebase
import com.google.firebase.FirebaseApp
import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.auth.FirebaseUser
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
            val firebaseReady = remember { FirebaseApp.getApps(context).isNotEmpty() }
            var firebaseUser by remember(firebaseReady) {
                mutableStateOf<FirebaseUser?>(if (firebaseReady) Firebase.auth.currentUser else null)
            }
            DisposableEffect(firebaseReady) {
                if (!firebaseReady) {
                    onDispose { }
                } else {
                    val auth = Firebase.auth
                    firebaseUser = auth.currentUser
                    val listener = FirebaseAuth.AuthStateListener { firebaseAuth ->
                        firebaseUser = firebaseAuth.currentUser
                    }
                    auth.addAuthStateListener(listener)
                    onDispose { auth.removeAuthStateListener(listener) }
                }
            }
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
                    !firebaseReady -> {
                        Surface(modifier = Modifier.fillMaxSize(), color = MaterialTheme.colorScheme.background) {
                            Column(
                                modifier = Modifier.fillMaxSize().padding(24.dp),
                                verticalArrangement = Arrangement.Center,
                                horizontalAlignment = Alignment.CenterHorizontally
                            ) {
                                Text("Firebase Configuration Missing", style = MaterialTheme.typography.headlineSmall)
                                Spacer(Modifier.height(12.dp))
                                Text(
                                    "This APK was built without app/google-services.json. Add the GOOGLE_SERVICES_JSON secret in GitHub repository Settings -> Secrets and variables -> Actions, then re-run the build.",
                                    style = MaterialTheme.typography.bodyMedium,
                                    textAlign = TextAlign.Center
                                )
                            }
                        }
                    }
                    !onboardingDone && firebaseUser == null -> {
                        OnboardingScreen(
                            onComplete = {
                                scope.launch { settingsStore.setOnboardingCompleted(true) }
                            }
                        )
                    }
                    firebaseUser == null -> {
                        AuthScreen(
                            onAuthenticated = {
                                if (firebaseReady) {
                                    firebaseUser = Firebase.auth.currentUser
                                }
                            }
                        )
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
