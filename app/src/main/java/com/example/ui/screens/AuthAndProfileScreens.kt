package com.example.ui.screens

import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.net.Uri
import android.util.Base64
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.pager.HorizontalPager
import androidx.compose.foundation.pager.rememberPagerState
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.AccountCircle
import androidx.compose.material.icons.filled.AutoAwesome
import androidx.compose.material.icons.filled.Call
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.Draw
import androidx.compose.material.icons.filled.Key
import androidx.compose.material.icons.filled.Lock
import androidx.compose.material.icons.filled.OndemandVideo
import androidx.compose.material.icons.filled.PhoneAndroid
import androidx.compose.material.icons.filled.Public
import androidx.compose.material.icons.filled.ScreenShare
import androidx.compose.material.icons.filled.Security
import androidx.compose.material.icons.filled.VerifiedUser
import androidx.compose.material3.Button
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Tab
import androidx.compose.material3.TabRow
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.credentials.CredentialManager
import com.example.R
import com.example.data.model.PrivateAccount
import com.example.data.model.UserProfile
import com.example.data.remote.AuthRepository
import com.example.data.remote.findActivity
import com.example.ui.theme.TealAccent
import com.example.ui.theme.VioletPrimary
import com.google.firebase.auth.PhoneAuthProvider
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import java.io.ByteArrayOutputStream

@Composable
fun SplashScreen(onFinished: () -> Unit) {
    LaunchedEffect(Unit) {
        delay(950L)
        onFinished()
    }
    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(
                Brush.verticalGradient(
                    listOf(
                        MaterialTheme.colorScheme.background,
                        VioletPrimary.copy(alpha = 0.25f),
                        TealAccent.copy(alpha = 0.16f),
                        MaterialTheme.colorScheme.background
                    )
                )
            ),
        contentAlignment = Alignment.Center
    ) {
        Column(
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(16.dp),
            modifier = Modifier.padding(32.dp)
        ) {
            Box(
                modifier = Modifier
                    .size(96.dp)
                    .clip(RoundedCornerShape(28.dp))
                    .background(Brush.linearGradient(listOf(VioletPrimary, TealAccent))),
                contentAlignment = Alignment.Center
            ) {
                Icon(
                    imageVector = Icons.Default.Public,
                    contentDescription = "TOGETHER logo",
                    tint = Color.White,
                    modifier = Modifier.size(54.dp)
                )
            }
            Text(
                text = "TOGETHER",
                style = MaterialTheme.typography.displaySmall,
                fontWeight = FontWeight.ExtraBold,
                color = MaterialTheme.colorScheme.onBackground
            )
            Text(
                text = "Global Presence Platform",
                style = MaterialTheme.typography.titleMedium,
                color = MaterialTheme.colorScheme.secondary
            )
            Spacer(Modifier.height(12.dp))
            CircularProgressIndicator(color = MaterialTheme.colorScheme.primary)
        }
    }
}

private data class OnboardingSlide(
    val title: String,
    val description: String,
    val icon: ImageVector
)

@Composable
fun OnboardingScreen(onComplete: () -> Unit) {
    val slides = remember {
        listOf(
            OnboardingSlide(
                "Zero-Trust E2EE Messaging",
                "Private 1-to-1 and group chats encrypted end-to-end with ECDH P-256 and AES-256-GCM.",
                Icons.Default.Lock
            ),
            OnboardingSlide(
                "Dual Send: Person or AI ✨",
                "Two independent send buttons inside every chat—deliver encrypted messages to friends or ask Gemini AI privately.",
                Icons.Default.AutoAwesome
            ),
            OnboardingSlide(
                "HD Voice, Video & Together Watch",
                "Encrypted WebRTC calls and synchronized Watch Rooms with live room chat and host controls.",
                Icons.Default.OndemandVideo
            ),
            OnboardingSlide(
                "Dual Screen & Live Whiteboard",
                "Share phone screens simultaneously via MediaProjection and sketch ideas together in real time.",
                Icons.Default.ScreenShare
            ),
            OnboardingSlide(
                "Advanced Privacy Controls",
                "Control blue ticks, last seen, online status, chat locks with biometrics, screenshot protection, and custom themes.",
                Icons.Default.Security
            )
        )
    }
    val pagerState = rememberPagerState(pageCount = { slides.size })
    val scope = rememberCoroutineScope()

    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(MaterialTheme.colorScheme.background)
            .statusBarsPadding()
            .navigationBarsPadding()
            .padding(24.dp),
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Text(
                "TOGETHER",
                style = MaterialTheme.typography.titleLarge,
                fontWeight = FontWeight.Bold
            )
            TextButton(
                onClick = onComplete,
                modifier = Modifier.testTag("onboarding_skip_button")
            ) {
                Text("Skip")
            }
        }

        Image(
            painter = painterResource(id = R.drawable.img_hero_nebula),
            contentDescription = "TOGETHER platform nebula illustration",
            contentScale = ContentScale.Crop,
            modifier = Modifier
                .fillMaxWidth()
                .height(170.dp)
                .clip(RoundedCornerShape(24.dp))
        )

        Spacer(Modifier.height(20.dp))

        HorizontalPager(
            state = pagerState,
            modifier = Modifier.weight(1f)
        ) { page ->
            val slide = slides[page]
            Column(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(horizontal = 12.dp),
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.Center
            ) {
                Box(
                    modifier = Modifier
                        .size(72.dp)
                        .clip(CircleShape)
                        .background(Brush.linearGradient(listOf(VioletPrimary, TealAccent))),
                    contentAlignment = Alignment.Center
                ) {
                    Icon(slide.icon, contentDescription = slide.title, tint = Color.White, modifier = Modifier.size(36.dp))
                }
                Spacer(Modifier.height(20.dp))
                Text(
                    slide.title,
                    style = MaterialTheme.typography.headlineSmall,
                    fontWeight = FontWeight.Bold,
                    textAlign = TextAlign.Center
                )
                Spacer(Modifier.height(10.dp))
                Text(
                    slide.description,
                    style = MaterialTheme.typography.bodyLarge,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    textAlign = TextAlign.Center
                )
            }
        }

        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            repeat(slides.size) { idx ->
                val selected = pagerState.currentPage == idx
                Box(
                    modifier = Modifier
                        .height(8.dp)
                        .width(if (selected) 24.dp else 8.dp)
                        .clip(CircleShape)
                        .background(if (selected) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.outline)
                )
            }
        }

        Spacer(Modifier.height(20.dp))

        GradientButton(
            text = if (pagerState.currentPage == slides.lastIndex) "Get Started" else "Next",
            testTagName = "onboarding_next_button",
            onClick = {
                if (pagerState.currentPage < slides.lastIndex) {
                    scope.launch { pagerState.animateScrollToPage(pagerState.currentPage + 1) }
                } else {
                    onComplete()
                }
            },
            modifier = Modifier.widthIn(max = 420.dp)
        )
    }
}

@Composable
fun AuthScreen(
    onAuthenticated: () -> Unit
) {
    val context = LocalContext.current
    val activityContext = remember(context) { context.findActivity() ?: context }
    val scope = rememberCoroutineScope()
    val credentialManager = remember(activityContext) { CredentialManager.create(activityContext) }

    var selectedTab by remember { mutableIntStateOf(0) }
    var isLoading by remember { mutableStateOf(false) }
    var errorMessage by remember { mutableStateOf<String?>(null) }
    var infoMessage by remember { mutableStateOf<String?>(null) }
    var autoSignInJob by remember { mutableStateOf<Job?>(null) }

    // Phone Auth OTP states
    var selectedCountry by remember { mutableStateOf(GLOBAL_COUNTRIES.first()) }
    var showCountryDialog by remember { mutableStateOf(false) }
    var localPhone by remember { mutableStateOf("") }
    var verificationId by remember { mutableStateOf<String?>(null) }
    var otpCode by remember { mutableStateOf("") }

    // Attempt Credential Manager silent auto-sign-in once
    LaunchedEffect(Unit) {
        autoSignInJob = scope.launch {
            AuthRepository.attemptAutoSignIn(
                context = activityContext,
                credentialManager = credentialManager,
                onAuthSuccess = onAuthenticated,
                onUnauthenticated = {},
                scope = this
            )
        }
    }

    if (showCountryDialog) {
        CountryCodePickerDialog(
            onDismiss = { showCountryDialog = false },
            onSelect = {
                selectedCountry = it
                showCountryDialog = false
            }
        )
    }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(MaterialTheme.colorScheme.background)
            .statusBarsPadding()
            .navigationBarsPadding()
            .verticalScroll(rememberScrollState())
            .padding(24.dp),
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
        Column(modifier = Modifier.widthIn(max = 520.dp), horizontalAlignment = Alignment.CenterHorizontally) {
            Image(
                painter = painterResource(id = R.drawable.img_hero_nebula),
                contentDescription = "TOGETHER hero banner",
                contentScale = ContentScale.Crop,
                modifier = Modifier
                    .fillMaxWidth()
                    .height(150.dp)
                    .clip(RoundedCornerShape(22.dp))
            )
            Spacer(Modifier.height(18.dp))
            Text(
                "Welcome to TOGETHER",
                style = MaterialTheme.typography.headlineMedium,
                fontWeight = FontWeight.ExtraBold
            )
            Text(
                "Global encrypted messaging, live collaboration & shared AI",
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                textAlign = TextAlign.Center
            )
            Spacer(Modifier.height(20.dp))

            TabRow(selectedTabIndex = selectedTab) {
                Tab(
                    selected = selectedTab == 0,
                    onClick = { selectedTab = 0; errorMessage = null },
                    text = { Text("Google Sign-In") }
                )
                Tab(
                    selected = selectedTab == 1,
                    onClick = { selectedTab = 1; errorMessage = null },
                    text = { Text("Phone OTP") }
                )
            }
            Spacer(Modifier.height(20.dp))

            if (errorMessage != null) {
                Surface(
                    color = MaterialTheme.colorScheme.error.copy(alpha = 0.14f),
                    shape = RoundedCornerShape(14.dp),
                    modifier = Modifier.fillMaxWidth().testTag("auth_error_banner")
                ) {
                    Text(
                        text = errorMessage!!,
                        color = MaterialTheme.colorScheme.error,
                        style = MaterialTheme.typography.bodySmall,
                        modifier = Modifier.padding(12.dp)
                    )
                }
                Spacer(Modifier.height(14.dp))
            }
            if (infoMessage != null) {
                Surface(
                    color = MaterialTheme.colorScheme.secondaryContainer,
                    shape = RoundedCornerShape(14.dp),
                    modifier = Modifier.fillMaxWidth().testTag("auth_info_banner")
                ) {
                    Text(
                        text = infoMessage!!,
                        style = MaterialTheme.typography.bodySmall,
                        modifier = Modifier.padding(12.dp)
                    )
                }
                Spacer(Modifier.height(14.dp))
            }

            if (selectedTab == 0) {
                GlassCard {
                    Text(
                        "Zero-Trust Google Identity",
                        style = MaterialTheme.typography.titleMedium,
                        fontWeight = FontWeight.Bold
                    )
                    Spacer(Modifier.height(6.dp))
                    Text(
                        "Authenticate with your verified Google account via Android Credential Manager. Persistent sessions and optional Google Authenticator 2FA protect your private vault.",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    Spacer(Modifier.height(18.dp))
                    GradientButton(
                        text = if (isLoading) "Signing in..." else "Continue with Google",
                        enabled = !isLoading,
                        testTagName = "google_sign_in_button",
                        onClick = {
                            autoSignInJob?.cancel()
                            isLoading = true
                            errorMessage = null
                            infoMessage = null
                            AuthRepository.onGoogleSignInClicked(
                                context = activityContext,
                                credentialManager = credentialManager,
                                onAuthSuccess = {
                                    isLoading = false
                                    onAuthenticated()
                                },
                                onAuthError = { msg ->
                                    isLoading = false
                                    errorMessage = msg
                                },
                                onAuthCancelled = {
                                    isLoading = false
                                    infoMessage = "Sign-in cancelled. Tap Continue with Google to retry."
                                },
                                scope = scope
                            )
                        }
                    )
                }
            } else {
                GlassCard {
                    Text(
                        "International Phone Verification",
                        style = MaterialTheme.typography.titleMedium,
                        fontWeight = FontWeight.Bold
                    )
                    Spacer(Modifier.height(12.dp))
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        OutlinedButton(
                            onClick = { showCountryDialog = true },
                            modifier = Modifier.heightIn(min = 56.dp)
                        ) {
                            Text("${isoToFlagEmoji(selectedCountry.iso)} ${selectedCountry.iso} ${selectedCountry.dialCode}")
                        }
                        OutlinedTextField(
                            value = localPhone,
                            onValueChange = { localPhone = it.filter(Char::isDigit) },
                            label = { Text("Phone Number") },
                            singleLine = true,
                            modifier = Modifier.weight(1f)
                        )
                    }
                    Spacer(Modifier.height(12.dp))
                    if (verificationId == null) {
                        GradientButton(
                            text = if (isLoading) "Sending SMS OTP..." else "Send Verification Code",
                            enabled = !isLoading && localPhone.length >= 6,
                            testTagName = "send_phone_otp_button",
                            onClick = {
                                isLoading = true
                                errorMessage = null
                                val e164 = "${selectedCountry.dialCode}$localPhone"
                                AuthRepository.startPhoneVerification(
                                    context = context,
                                    phoneE164 = e164,
                                    onCodeSent = { verId ->
                                        isLoading = false
                                        verificationId = verId
                                        infoMessage = "SMS code sent to $e164."
                                    },
                                    onAutoVerified = { cred ->
                                        scope.launch {
                                            val res = AuthRepository.completePhoneVerification(cred, false)
                                            isLoading = false
                                            res.onSuccess { onAuthenticated() }
                                                .onFailure { errorMessage = it.localizedMessage }
                                        }
                                    },
                                    onError = { msg ->
                                        isLoading = false
                                        errorMessage = msg
                                    }
                                )
                            }
                        )
                    } else {
                        OutlinedTextField(
                            value = otpCode,
                            onValueChange = { if (it.length <= 6 && it.all(Char::isDigit)) otpCode = it },
                            label = { Text("6-Digit SMS Code") },
                            singleLine = true,
                            modifier = Modifier.fillMaxWidth()
                        )
                        Spacer(Modifier.height(10.dp))
                        GradientButton(
                            text = if (isLoading) "Verifying..." else "Verify & Sign In",
                            enabled = !isLoading && otpCode.length == 6,
                            testTagName = "verify_phone_otp_button",
                            onClick = {
                                val verId = verificationId ?: return@GradientButton
                                isLoading = true
                                val cred = PhoneAuthProvider.getCredential(verId, otpCode)
                                scope.launch {
                                    val res = AuthRepository.completePhoneVerification(cred, false)
                                    isLoading = false
                                    res.onSuccess { onAuthenticated() }
                                        .onFailure { errorMessage = it.localizedMessage }
                                }
                            }
                        )
                    }
                }
            }

            Spacer(Modifier.height(18.dp))
            GlassCard {
                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                    Icon(Icons.Default.VerifiedUser, contentDescription = "Account recovery info", tint = MaterialTheme.colorScheme.secondary)
                    Column {
                        Text("Account Recovery & Security", fontWeight = FontWeight.SemiBold, style = MaterialTheme.typography.titleSmall)
                        Text(
                            "Signed in with Google? Your account recovers seamlessly on any device via Google Identity. If 2FA is active, use Google Authenticator or one of your 8 backup codes.",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }
            }
        }
    }
}

@Composable
fun TwoFactorVerifyScreen(
    account: PrivateAccount,
    onVerified: (String) -> Boolean,
    onSignOut: () -> Unit
) {
    var code by remember { mutableStateOf("") }
    var error by remember { mutableStateOf<String?>(null) }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(MaterialTheme.colorScheme.background)
            .statusBarsPadding()
            .navigationBarsPadding()
            .padding(24.dp),
        verticalArrangement = Arrangement.Center,
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
        Column(modifier = Modifier.widthIn(max = 460.dp), horizontalAlignment = Alignment.CenterHorizontally) {
            Icon(
                Icons.Default.Key,
                contentDescription = "Two-Factor Verification",
                tint = MaterialTheme.colorScheme.secondary,
                modifier = Modifier.size(64.dp)
            )
            Spacer(Modifier.height(16.dp))
            Text("Two-Step Verification", style = MaterialTheme.typography.headlineSmall, fontWeight = FontWeight.Bold)
            Spacer(Modifier.height(6.dp))
            Text(
                "Enter the 6-digit code from Google Authenticator or an 8-character backup recovery code (e.g. ABCD-1234).",
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                textAlign = TextAlign.Center
            )
            Spacer(Modifier.height(20.dp))
            OutlinedTextField(
                value = code,
                onValueChange = { code = it; error = null },
                label = { Text("6-digit TOTP or Backup Code") },
                singleLine = true,
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("two_factor_code_input")
            )
            if (error != null) {
                Spacer(Modifier.height(8.dp))
                Text(error!!, color = MaterialTheme.colorScheme.error, style = MaterialTheme.typography.bodySmall)
            }
            Spacer(Modifier.height(16.dp))
            GradientButton(
                text = "Verify Identity",
                enabled = code.trim().length >= 6,
                testTagName = "verify_two_factor_button",
                onClick = {
                    val ok = onVerified(code)
                    if (!ok) {
                        error = "Invalid authenticator or backup recovery code. Please check device clock & try again."
                    }
                }
            )
            Spacer(Modifier.height(12.dp))
            TextButton(onClick = onSignOut) {
                Text("Sign out (${account.email.ifBlank { "Account" }})")
            }
        }
    }
}

@Composable
fun ProfileSetupScreen(
    existingProfile: UserProfile?,
    existingPrivate: PrivateAccount?,
    defaultDisplayName: String,
    isEditMode: Boolean,
    onCheckUsername: suspend (String) -> Boolean,
    onSaveProfile: suspend (
        displayName: String,
        username: String,
        phoneE164: String,
        bio: String,
        country: String,
        statusText: String,
        avatarBase64OrUrl: String,
        oldUsername: String?
    ) -> Result<Unit>,
    onDone: () -> Unit
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()

    var displayName by remember(existingProfile) {
        mutableStateOf(existingProfile?.displayName?.ifBlank { defaultDisplayName } ?: defaultDisplayName)
    }
    var username by remember(existingProfile) { mutableStateOf(existingProfile?.username ?: "") }
    var selectedCountry by remember(existingProfile, existingPrivate) {
        val byName = GLOBAL_COUNTRIES.firstOrNull {
            !existingProfile?.country.isNullOrBlank() && it.name.equals(existingProfile?.country, ignoreCase = true)
        }
        val byDial = existingPrivate?.phoneE164?.takeIf { it.startsWith("+") }?.let { phone ->
            GLOBAL_COUNTRIES
                .sortedByDescending { it.dialCode.length }
                .firstOrNull { phone.startsWith(it.dialCode) }
        }
        mutableStateOf(byName ?: byDial ?: GLOBAL_COUNTRIES.first())
    }
    var phoneDigits by remember(existingPrivate) {
        mutableStateOf(
            existingPrivate?.phoneE164
                ?.removePrefix(selectedCountry.dialCode)
                ?.filter(Char::isDigit)
                .orEmpty()
        )
    }
    var bio by remember(existingProfile) { mutableStateOf(existingProfile?.bio ?: "") }
    var statusText by remember(existingProfile) {
        mutableStateOf(existingProfile?.statusText ?: "Available on TOGETHER")
    }
    var avatarData by remember(existingProfile) { mutableStateOf(existingProfile?.avatarUrl ?: "") }

    var showCountryDialog by remember { mutableStateOf(false) }
    var usernameAvailable by remember { mutableStateOf<Boolean?>(null) }
    var isSaving by remember { mutableStateOf(false) }
    var errorMsg by remember { mutableStateOf<String?>(null) }

    val photoPicker = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.PickVisualMedia()
    ) { uri: Uri? ->
        if (uri != null) {
            runCatching {
                context.contentResolver.openInputStream(uri)?.use { stream ->
                    val raw = BitmapFactory.decodeStream(stream)
                    if (raw != null) {
                        val scaled = Bitmap.createScaledBitmap(raw, 256, 256, true)
                        val out = ByteArrayOutputStream()
                        scaled.compress(Bitmap.CompressFormat.JPEG, 80, out)
                        avatarData = "data:image/jpeg;base64," + Base64.encodeToString(out.toByteArray(), Base64.NO_WRAP)
                    }
                }
            }
        }
    }

    if (showCountryDialog) {
        CountryCodePickerDialog(
            onDismiss = { showCountryDialog = false },
            onSelect = {
                selectedCountry = it
                showCountryDialog = false
            }
        )
    }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(MaterialTheme.colorScheme.background)
            .statusBarsPadding()
            .navigationBarsPadding()
            .verticalScroll(rememberScrollState())
            .padding(20.dp),
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
        Column(
            modifier = Modifier.widthIn(max = 560.dp),
            verticalArrangement = Arrangement.spacedBy(14.dp)
        ) {
            Text(
                text = if (isEditMode) "Edit Profile" else "Create Your TOGETHER Profile",
                style = MaterialTheme.typography.headlineSmall,
                fontWeight = FontWeight.ExtraBold
            )
            Text(
                text = if (isEditMode) "Update your global identity, phone link, and profile details."
                else "Complete your profile to unlock encrypted chats, calls, and live collaboration.",
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )

            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(16.dp),
                modifier = Modifier.fillMaxWidth()
            ) {
                Box(
                    modifier = Modifier
                        .minimumInteractiveComponentSize()
                        .clickable {
                            photoPicker.launch(
                                PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly)
                            )
                        }
                ) {
                    TogetherAvatar(avatarUrl = avatarData, displayName = displayName.ifBlank { "T" }, size = 80.dp)
                }
                Column {
                    OutlinedButton(
                        onClick = {
                            photoPicker.launch(
                                PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly)
                            )
                        },
                        modifier = Modifier.testTag("pick_avatar_button")
                    ) {
                        Icon(Icons.Default.AccountCircle, contentDescription = null)
                        Spacer(Modifier.width(8.dp))
                        Text("Choose Profile Photo")
                    }
                    Text(
                        "Zero-permission Android Photo Picker",
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            }

            OutlinedTextField(
                value = displayName,
                onValueChange = { displayName = it },
                label = { Text("Display Name *") },
                singleLine = true,
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("profile_display_name_input")
            )

            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                OutlinedTextField(
                    value = username,
                    onValueChange = {
                        username = it.lowercase().filter { ch -> ch.isLetterOrDigit() || ch == '_' || ch == '.' }
                        usernameAvailable = null
                    },
                    label = { Text("Unique @username *") },
                    prefix = { Text("@") },
                    singleLine = true,
                    modifier = Modifier
                        .weight(1f)
                        .testTag("profile_username_input")
                )
                OutlinedButton(
                    onClick = {
                        scope.launch {
                            usernameAvailable = onCheckUsername(username)
                        }
                    },
                    modifier = Modifier.heightIn(min = 52.dp)
                ) {
                    Text("Check")
                }
            }
            if (usernameAvailable != null) {
                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    Icon(
                        Icons.Default.CheckCircle,
                        contentDescription = null,
                        tint = if (usernameAvailable == true) Color(0xFF22C55E) else MaterialTheme.colorScheme.error,
                        modifier = Modifier.size(16.dp)
                    )
                    Text(
                        text = if (usernameAvailable == true) "@$username is available!" else "@$username is taken or invalid.",
                        style = MaterialTheme.typography.bodySmall,
                        color = if (usernameAvailable == true) Color(0xFF22C55E) else MaterialTheme.colorScheme.error
                    )
                }
            }

            Row(
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                OutlinedButton(
                    onClick = { showCountryDialog = true },
                    modifier = Modifier
                        .heightIn(min = 56.dp)
                        .testTag("profile_country_picker_button")
                ) {
                    Text("${isoToFlagEmoji(selectedCountry.iso)} ${selectedCountry.iso} (${selectedCountry.dialCode})")
                }
                OutlinedTextField(
                    value = phoneDigits,
                    onValueChange = { phoneDigits = it.filter(Char::isDigit) },
                    label = { Text("Phone (${selectedCountry.name})") },
                    placeholder = { Text("e.g. 3001234567") },
                    singleLine = true,
                    modifier = Modifier
                        .weight(1f)
                        .testTag("profile_phone_input")
                )
            }

            OutlinedTextField(
                value = statusText,
                onValueChange = { statusText = it },
                label = { Text("Status / Tagline") },
                singleLine = true,
                modifier = Modifier.fillMaxWidth()
            )

            OutlinedTextField(
                value = bio,
                onValueChange = { bio = it },
                label = { Text("Bio / About") },
                minLines = 3,
                maxLines = 4,
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("profile_bio_input")
            )

            if (errorMsg != null) {
                Text(errorMsg!!, color = MaterialTheme.colorScheme.error, style = MaterialTheme.typography.bodySmall)
            }

            GradientButton(
                text = if (isSaving) "Saving & Generating E2EE Keys..." else if (isEditMode) "Save Profile Changes" else "Complete Setup & Enter TOGETHER",
                enabled = !isSaving && displayName.isNotBlank() && username.length >= 3,
                testTagName = "save_profile_button",
                onClick = {
                    isSaving = true
                    errorMsg = null
                    val fullPhone = if (phoneDigits.isNotBlank()) "${selectedCountry.dialCode}$phoneDigits" else ""
                    scope.launch {
                        val res = onSaveProfile(
                            displayName,
                            username,
                            fullPhone,
                            bio,
                            selectedCountry.name,
                            statusText,
                            avatarData,
                            existingProfile?.username
                        )
                        isSaving = false
                        res.onSuccess { onDone() }
                            .onFailure { errorMsg = it.localizedMessage ?: "Failed to save profile." }
                    }
                }
            )
            if (isEditMode) {
                OutlinedButton(
                    onClick = onDone,
                    modifier = Modifier
                        .fillMaxWidth()
                        .heightIn(min = 48.dp)
                ) {
                    Text("Back")
                }
            }
        }
    }
}
