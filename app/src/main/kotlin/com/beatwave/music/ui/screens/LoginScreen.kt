/**
 * Matrix Wave — Upgraded One-Tap Google & Liquid Glass Login Screen (C) 2026
 * Licensed under GPL-3.0
 */

package com.beatwave.music.ui.screens

import android.annotation.SuppressLint
import android.app.Activity
import android.content.Context
import android.content.ContextWrapper
import android.net.Uri
import android.view.ViewGroup
import android.webkit.CookieManager
import android.webkit.JavascriptInterface
import android.webkit.WebChromeClient
import android.webkit.WebResourceError
import android.webkit.WebResourceRequest
import android.webkit.WebView
import android.webkit.WebViewClient
import androidx.activity.compose.BackHandler
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.AccountCircle
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.CloudOff
import androidx.compose.material.icons.rounded.ErrorOutline
import androidx.compose.material.icons.rounded.HelpOutline
import androidx.compose.material.icons.rounded.Key
import androidx.compose.material.icons.rounded.Lock
import androidx.compose.material.icons.rounded.PersonOutline
import androidx.compose.material.icons.rounded.Refresh
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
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
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalUriHandler
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.viewinterop.AndroidView
import androidx.hilt.lifecycle.viewmodel.compose.hiltViewModel
import androidx.navigation.NavController
import androidx.webkit.WebSettingsCompat
import androidx.webkit.WebViewFeature
import com.beatwave.music.LocalPlayerAwareWindowInsets
import com.beatwave.music.R
import com.beatwave.music.auth.AuthProviderType
import com.beatwave.music.auth.AuthSessionManager
import com.beatwave.music.auth.AuthState
import com.beatwave.music.auth.GoogleOneTapAuthHelper
import com.beatwave.music.auth.GoogleOneTapOutcome
import com.beatwave.music.constants.SavedAccount
import com.beatwave.music.ui.component.IconButton
import com.beatwave.music.ui.component.MatrixGlassCard
import com.beatwave.music.ui.theme.LocalMatrixPalette
import com.beatwave.music.ui.utils.appTopBarWindowInsets
import com.beatwave.music.ui.utils.backToMain
import com.beatwave.music.utils.reportException
import com.beatwave.music.viewmodels.AccountSettingsViewModel
import com.music.innertube.YouTube
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlinx.coroutines.withTimeoutOrNull
import timber.log.Timber
import java.util.concurrent.atomic.AtomicInteger
import java.util.concurrent.atomic.AtomicReference

/**
 * Holds the cookie/visitorData/channel-list from a completed Google login while
 * [ChannelPickerScreen] is on screen when the account has more than one YouTube
 * channel. Transient, in-memory only.
 */
object PendingChannelLogin {
    var cookie: String = ""
    var visitorData: String = ""
    var channels: List<SavedAccount> = emptyList()
}

private enum class LoginFlowMode {
    LANDING,
    GOOGLE_WEB_SIGN_IN,
}

@SuppressLint("SetJavaScriptEnabled")
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun LoginScreen(
    navController: NavController,
    accountSettingsViewModel: AccountSettingsViewModel = hiltViewModel(),
) {
    val context = LocalContext.current
    val activity = remember(context) { context.findLoginActivity() }
    val uriHandler = LocalUriHandler.current
    val coroutineScope = rememberCoroutineScope()
    val palette = LocalMatrixPalette.current

    // Google identity from a completed One-Tap that still needs its YouTube Music library linked.
    // Restored when the user re-opens Login (e.g. Account screen's "Connect YT Music" button),
    // or set right after One-Tap succeeds below.
    val initialPendingLink = remember {
        (accountSettingsViewModel.authState.value as? AuthState.Authenticated)?.profile
            ?.takeIf { it.provider == AuthProviderType.GOOGLE_ONE_TAP && !it.hasYouTubeMusicSession }
    }
    var linkGoogleName by remember { mutableStateOf(initialPendingLink?.displayName) }
    var linkHintEmail by remember { mutableStateOf(initialPendingLink?.email) }

    var flowMode by remember {
        mutableStateOf(
            if (initialPendingLink != null) LoginFlowMode.GOOGLE_WEB_SIGN_IN else LoginFlowMode.LANDING,
        )
    }
    var isAuthenticating by remember { mutableStateOf(false) }
    var showSlowAuthHelper by remember { mutableStateOf(false) }
    var authJob by remember { mutableStateOf<Job?>(null) }
    var authErrorMessage by remember { mutableStateOf<String?>(null) }
    var showAdvancedTokenDialog by remember { mutableStateOf(false) }
    var rawCookieInput by remember { mutableStateOf("") }
    var rawVisitorInput by remember { mutableStateOf("") }

    var hasNavigatedAfterSignIn by remember { mutableStateOf(false) }

    LaunchedEffect(isAuthenticating) {
        if (isAuthenticating) {
            showSlowAuthHelper = false
            delay(2_500L)
            if (isAuthenticating) showSlowAuthHelper = true
        } else {
            showSlowAuthHelper = false
        }
    }

    DisposableEffect(Unit) {
        onDispose { authJob?.cancel() }
    }

    fun cancelPrimarySignIn() {
        authJob?.cancel()
        authJob = null
        isAuthenticating = false
        showSlowAuthHelper = false
    }

    fun navigateAfterSignIn() {
        if (hasNavigatedAfterSignIn) return
        hasNavigatedAfterSignIn = true
        navController.navigate("account") {
            popUpTo("login") { inclusive = true }
            launchSingleTop = true
        }
    }

    fun launchPrimaryGoogleSignIn() {
        authErrorMessage = null
        if (linkGoogleName != null) {
            // Google identity already confirmed via One-Tap: only the YouTube Music step remains.
            flowMode = LoginFlowMode.GOOGLE_WEB_SIGN_IN
            return
        }
        if (GoogleOneTapAuthHelper.isConfigured() && activity != null) {
            authJob?.cancel()
            isAuthenticating = true
            authJob = coroutineScope.launch {
                val outcome = GoogleOneTapAuthHelper.signInWithGoogle(activity)
                when (outcome) {
                    is GoogleOneTapOutcome.Success -> {
                        accountSettingsViewModel.completeGoogleOneTap(outcome.profile) { profile ->
                            isAuthenticating = false
                            if (profile.hasYouTubeMusicSession) {
                                navigateAfterSignIn()
                            } else {
                                // One-Tap gives identity only (no YouTube Music cookie):
                                // continue straight into the Connect YouTube Music step.
                                linkGoogleName = profile.displayName
                                linkHintEmail = profile.email
                                flowMode = LoginFlowMode.GOOGLE_WEB_SIGN_IN
                            }
                        }
                    }
                    GoogleOneTapOutcome.Cancelled -> {
                        isAuthenticating = false
                        // Silent cancellation — never show an error unnecessarily
                    }
                    GoogleOneTapOutcome.NotConfigured,
                    GoogleOneTapOutcome.NoAccountsAvailable,
                    -> {
                        isAuthenticating = false
                        // Seamlessly launch Google / YouTube Music sign-in flow
                        flowMode = LoginFlowMode.GOOGLE_WEB_SIGN_IN
                    }
                    is GoogleOneTapOutcome.Error -> {
                        isAuthenticating = false
                        authErrorMessage = outcome.userMessage
                    }
                }
            }
        } else {
            // Streamlined Google / YouTube Music OAuth session sign-in (works immediately with zero external setup)
            flowMode = LoginFlowMode.GOOGLE_WEB_SIGN_IN
        }
    }

    when (flowMode) {
        LoginFlowMode.LANDING -> {
            Scaffold(
                containerColor = Color.Transparent,
                topBar = {
                    TopAppBar(
                        windowInsets = appTopBarWindowInsets(),
                        title = { Text(stringResource(R.string.login)) },
                        navigationIcon = {
                            IconButton(
                                onClick = navController::navigateUp,
                                onLongClick = navController::backToMain,
                            ) {
                                Icon(painterResource(R.drawable.arrow_back), contentDescription = "Back")
                            }
                        },
                        colors = TopAppBarDefaults.topAppBarColors(containerColor = Color.Transparent),
                    )
                },
            ) { innerPadding ->
                Box(
                    modifier = Modifier
                        .fillMaxSize()
                        .background(
                            Brush.verticalGradient(
                                listOf(
                                    Color(0xFF060B18),
                                    palette.surfaceDeep,
                                    Color(0xFF04070F),
                                ),
                            ),
                        ),
                ) {
                    Column(
                        modifier = Modifier
                            .fillMaxSize()
                            .padding(innerPadding)
                            .navigationBarsPadding()
                            .verticalScroll(rememberScrollState())
                            .padding(horizontal = 22.dp, vertical = 16.dp),
                        horizontalAlignment = Alignment.CenterHorizontally,
                        verticalArrangement = Arrangement.spacedBy(16.dp),
                    ) {
                        Spacer(Modifier.height(12.dp))

                        // 1. Minimal Liquid Glass Brand Header
                        Image(
                            painter = painterResource(R.drawable.beatwave_logo),
                            contentDescription = "Matrix Wave",
                            modifier = Modifier
                                .size(76.dp)
                                .clip(RoundedCornerShape(22.dp)),
                        )
                        Text(
                            text = "Sign in to Matrix Wave",
                            style = MaterialTheme.typography.headlineSmall,
                            fontWeight = FontWeight.Bold,
                            textAlign = TextAlign.Center,
                        )
                        Text(
                            text = "Sync your Google & YouTube Music playlists, albums, and artists seamlessly.",
                            style = MaterialTheme.typography.bodyMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            textAlign = TextAlign.Center,
                        )

                        // Error Banner (only when a real failure occurs — never on cancel)
                        authErrorMessage?.let { err ->
                            Surface(
                                shape = RoundedCornerShape(14.dp),
                                color = Color(0x33F87171),
                                border = BorderStroke(1.dp, Color(0x88F87171)),
                                modifier = Modifier.fillMaxWidth(),
                            ) {
                                Row(
                                    modifier = Modifier.padding(12.dp),
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(10.dp),
                                ) {
                                    Icon(Icons.Rounded.ErrorOutline, null, tint = Color(0xFFFCA5A5))
                                    Text(
                                        text = err,
                                        style = MaterialTheme.typography.bodySmall,
                                        color = Color(0xFFFCA5A5),
                                        modifier = Modifier.weight(1f),
                                    )
                                    androidx.compose.material3.IconButton(
                                        onClick = { authErrorMessage = null },
                                        modifier = Modifier.size(24.dp),
                                    ) {
                                        Icon(Icons.Rounded.Close, "Dismiss", tint = Color(0xFFFCA5A5), modifier = Modifier.size(16.dp))
                                    }
                                }
                            }
                        }

                        // 2. Primary Authentication Card
                        MatrixGlassCard(modifier = Modifier.fillMaxWidth()) {
                            Column(
                                modifier = Modifier.padding(18.dp),
                                verticalArrangement = Arrangement.spacedBy(12.dp),
                            ) {
                                // Primary One-Click Google Button
                                Button(
                                    onClick = { launchPrimaryGoogleSignIn() },
                                    enabled = !isAuthenticating,
                                    shape = RoundedCornerShape(16.dp),
                                    colors = ButtonDefaults.buttonColors(
                                        containerColor = Color.White,
                                        contentColor = Color(0xFF111827),
                                    ),
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .height(54.dp),
                                ) {
                                    if (isAuthenticating) {
                                        CircularProgressIndicator(
                                            modifier = Modifier.size(20.dp),
                                            strokeWidth = 2.dp,
                                            color = Color(0xFF111827),
                                        )
                                        Spacer(Modifier.width(10.dp))
                                        Text("Signing in...", fontWeight = FontWeight.SemiBold)
                                    } else {
                                        Icon(
                                            imageVector = Icons.Rounded.AccountCircle,
                                            contentDescription = null,
                                            tint = Color(0xFF2563EB),
                                            modifier = Modifier.size(22.dp),
                                        )
                                        Spacer(Modifier.width(10.dp))
                                        Text(
                                            text = "Continue with Google",
                                            style = MaterialTheme.typography.titleSmall,
                                            fontWeight = FontWeight.Bold,
                                        )
                                    }
                                }

                                // If Play Services is slow on mobile data, give an instant escape hatch
                                if (showSlowAuthHelper && isAuthenticating) {
                                    Row(
                                        modifier = Modifier.fillMaxWidth(),
                                        verticalAlignment = Alignment.CenterVertically,
                                        horizontalArrangement = Arrangement.SpaceBetween,
                                    ) {
                                        Text(
                                            text = "Taking too long?",
                                            style = MaterialTheme.typography.labelSmall,
                                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                                        )
                                        Row(horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                                            TextButton(
                                                onClick = { cancelPrimarySignIn() },
                                            ) {
                                                Text("Cancel")
                                            }
                                            TextButton(
                                                onClick = {
                                                    cancelPrimarySignIn()
                                                    flowMode = LoginFlowMode.GOOGLE_WEB_SIGN_IN
                                                },
                                            ) {
                                                Text("Use Web Sign-In")
                                            }
                                        }
                                    }
                                }

                                // If native One-Tap is configured, also allow direct YouTube Music Web sign-in
                                if (GoogleOneTapAuthHelper.isConfigured()) {
                                    OutlinedButton(
                                        onClick = {
                                            cancelPrimarySignIn()
                                            flowMode = LoginFlowMode.GOOGLE_WEB_SIGN_IN
                                        },
                                        shape = RoundedCornerShape(14.dp),
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .height(48.dp),
                                    ) {
                                        Text("Connect YouTube Music Library")
                                    }
                                }

                                HorizontalDivider(color = Color.White.copy(alpha = 0.08f))

                                // Secondary: Guest / Local-Only Mode
                                OutlinedButton(
                                    onClick = {
                                        accountSettingsViewModel.enterGuestMode {
                                            navController.navigateUp()
                                        }
                                    },
                                    shape = RoundedCornerShape(14.dp),
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .height(48.dp),
                                ) {
                                    Icon(Icons.Rounded.PersonOutline, null, modifier = Modifier.size(18.dp))
                                    Spacer(Modifier.width(8.dp))
                                    Text("Continue without account (Guest)")
                                }
                            }
                        }

                        // 3. Secondary Options (Uncluttered Row)
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceEvenly,
                        ) {
                            TextButton(onClick = { showAdvancedTokenDialog = true }) {
                                Icon(Icons.Rounded.Key, null, modifier = Modifier.size(16.dp))
                                Spacer(Modifier.width(6.dp))
                                Text("Advanced Token")
                            }
                            TextButton(
                                onClick = {
                                    runCatching { uriHandler.openUri("https://accounts.google.com/signin/recovery") }
                                },
                            ) {
                                Icon(Icons.Rounded.HelpOutline, null, modifier = Modifier.size(16.dp))
                                Spacer(Modifier.width(6.dp))
                                Text("Account Recovery")
                            }
                        }

                        // 4. Privacy & Security Guarantee
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(horizontal = 8.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.Lock,
                                contentDescription = null,
                                tint = palette.secondaryAccent,
                                modifier = Modifier.size(16.dp),
                            )
                            Text(
                                text = "Matrix Wave never sees or stores your Google password. Session tokens are encrypted with Android Keystore, and local music, videos, and IPTV always work offline.",
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                            )
                        }

                        Spacer(Modifier.height(72.dp))
                    }
                }
            }
        }

        LoginFlowMode.GOOGLE_WEB_SIGN_IN -> {
            GoogleWebSignInStep(
                navController = navController,
                accountSettingsViewModel = accountSettingsViewModel,
                onCancelToLanding = { flowMode = LoginFlowMode.LANDING },
                onSignInComplete = { navigateAfterSignIn() },
                linkedGoogleName = linkGoogleName,
                hintEmail = linkHintEmail,
                // Already signed in with Google via One-Tap: allow finishing later from Account.
                onSkip = if (linkGoogleName != null) ({ navigateAfterSignIn() }) else null,
            )
        }
    }

    // Advanced Cookie / Token Sign-In Dialog
    if (showAdvancedTokenDialog) {
        AlertDialog(
            onDismissRequest = { showAdvancedTokenDialog = false },
            title = { Text("Advanced Token Sign-In") },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    Text(
                        text = "Paste a valid YouTube Music session cookie (must include SAPISID). Stored encrypted via Android Keystore.",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                    OutlinedTextField(
                        value = rawCookieInput,
                        onValueChange = { rawCookieInput = it },
                        label = { Text("InnerTube Cookie") },
                        maxLines = 4,
                        modifier = Modifier.fillMaxWidth(),
                    )
                    OutlinedTextField(
                        value = rawVisitorInput,
                        onValueChange = { rawVisitorInput = it },
                        label = { Text("Visitor Data (optional)") },
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth(),
                    )
                }
            },
            confirmButton = {
                TextButton(
                    enabled = AuthSessionManager.hasValidSapisid(rawCookieInput),
                    onClick = {
                        showAdvancedTokenDialog = false
                        isAuthenticating = true
                        accountSettingsViewModel.saveTokenAndRestart(
                            context = context,
                            cookie = rawCookieInput.trim(),
                            visitorData = rawVisitorInput.trim(),
                            dataSyncId = "",
                            accountName = "",
                            accountEmail = "",
                            accountChannelHandle = "",
                        ) { ok, err ->
                            isAuthenticating = false
                            if (ok) navigateAfterSignIn()
                            else authErrorMessage = err ?: "Could not verify token."
                        }
                    },
                ) {
                    Text("Sign In")
                }
            },
            dismissButton = {
                TextButton(onClick = { showAdvancedTokenDialog = false }) { Text("Cancel") }
            },
        )
    }
}

@SuppressLint("SetJavaScriptEnabled")
@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun GoogleWebSignInStep(
    navController: NavController,
    accountSettingsViewModel: AccountSettingsViewModel,
    onCancelToLanding: () -> Unit,
    onSignInComplete: () -> Unit,
    linkedGoogleName: String? = null,
    hintEmail: String? = null,
    onSkip: (() -> Unit)? = null,
) {
    val context = LocalContext.current
    val coroutineScope = rememberCoroutineScope()
    val isLinkingAfterOneTap = linkedGoogleName != null
    val signInUrl = remember(hintEmail) { buildGoogleSignInUrl(hintEmail) }

    var hasCompletedLogin by remember { mutableStateOf(false) }
    var isFinalizingSession by remember { mutableStateOf(false) }
    var detachWebView by remember { mutableStateOf(false) }
    var loadProgress by remember { mutableIntStateOf(15) }
    var webErrorMessage by remember { mutableStateOf<String?>(null) }
    var showLinkIntro by remember { mutableStateOf(isLinkingAfterOneTap) }

    val liveVisitorData = remember { AtomicReference("") }
    val liveDataSyncId = remember { AtomicReference("") }
    val webViewRef = remember { mutableStateOf<WebView?>(null) }
    val validationAttempts = remember { AtomicInteger(0) }

    // Unmount and destroy the WebView BEFORE navigating away from the "login" route.
    // MainActivity re-enables Modifier.layerBackdrop() as soon as currentRoute leaves
    // WebViewRoutes; leaving a live WebView attached during NavHost's 180ms exitTransition
    // can trigger a RenderThread / Chromium crash right after login succeeds.
    fun navigateAfterWebViewDetached(navigate: () -> Unit) {
        detachWebView = true
        webViewRef.value = null
        coroutineScope.launch {
            delay(48)
            navigate()
        }
    }

    Box(modifier = Modifier.fillMaxSize()) {
        if (!detachWebView) {
        AndroidView(
            modifier = Modifier
                .windowInsetsPadding(LocalPlayerAwareWindowInsets.current)
                .fillMaxSize(),
            onRelease = { webView ->
                if (webViewRef.value === webView) webViewRef.value = null
                webView.cleanlyDestroy()
            },
            factory = { webViewContext ->
                WebView(webViewContext).apply {
                    webChromeClient = object : WebChromeClient() {
                        override fun onProgressChanged(view: WebView?, newProgress: Int) {
                            if (!detachWebView) loadProgress = newProgress
                        }
                    }
                    webViewClient = object : WebViewClient() {
                        override fun onReceivedError(
                            view: WebView?,
                            request: WebResourceRequest?,
                            error: WebResourceError?,
                        ) {
                            if (!detachWebView && !hasCompletedLogin && request?.isForMainFrame == true) {
                                webErrorMessage = "Could not reach Google Sign-In. Check your internet connection and tap Retry."
                            }
                        }

                        override fun onPageFinished(view: WebView, url: String?) {
                            if (detachWebView) return
                            loadUrl("javascript:Android.onRetrieveVisitorData(window.yt && window.yt.config_ ? window.yt.config_.VISITOR_DATA : '')")
                            loadUrl("javascript:Android.onRetrieveDataSyncId(window.yt && window.yt.config_ ? window.yt.config_.DATASYNC_ID : '')")

                            if (url?.startsWith("https://music.youtube.com") == true && !hasCompletedLogin) {
                                val cookie = CookieManager.getInstance().getCookie(url)
                                if (!AuthSessionManager.hasValidSapisid(cookie)) return
                                val validCookie = cookie!!
                                hasCompletedLogin = true
                                isFinalizingSession = true

                                coroutineScope.launch {
                                    // Poll briefly (max 1.5s) for visitorData; InnerTube works even if it arrives later.
                                    var waitedMs = 0
                                    while (liveVisitorData.get().isBlank() && waitedMs < 1_500) {
                                        delay(50)
                                        waitedMs += 50
                                    }
                                    val newVisitorData = liveVisitorData.get()

                                    YouTube.cookie = validCookie
                                    YouTube.dataSyncId = liveDataSyncId.get().ifBlank { null }
                                    YouTube.visitorData = newVisitorData.ifBlank { null }

                                    val channelsResult = withTimeoutOrNull(6_000L) {
                                        YouTube.getAccountChannels().mapCatching { raw ->
                                            raw.mapNotNull { c ->
                                                c.dataSyncId?.let { id ->
                                                    SavedAccount(id, c.name, c.channelHandle, c.thumbnailUrl)
                                                }
                                            }
                                        }
                                    }

                                    // If channel lookup timed out on slow mobile data, still complete sign-in immediately
                                    // using the verified SAPISID cookie; channels & profile refresh in the background.
                                    val channels = channelsResult?.getOrNull()
                                    if (channels != null || channelsResult == null) {
                                        val resolvedChannels = channels.orEmpty()
                                        webViewRef.value?.stopLoading()

                                        if (resolvedChannels.size > 1) {
                                            PendingChannelLogin.cookie = validCookie
                                            PendingChannelLogin.visitorData = newVisitorData
                                            PendingChannelLogin.channels = resolvedChannels
                                            navigateAfterWebViewDetached {
                                                isFinalizingSession = false
                                                navController.navigate("channel_picker") {
                                                    popUpTo("login") { inclusive = true }
                                                }
                                            }
                                        } else {
                                            accountSettingsViewModel.applyChannelAndRestart(
                                                context = context,
                                                cookie = validCookie,
                                                visitorData = newVisitorData,
                                                chosenDataSyncId = liveDataSyncId.get()
                                                    .ifBlank { resolvedChannels.firstOrNull()?.dataSyncId.orEmpty() },
                                                allChannels = resolvedChannels,
                                            ) { ok, err ->
                                                if (ok) {
                                                    navigateAfterWebViewDetached {
                                                        isFinalizingSession = false
                                                        onSignInComplete()
                                                    }
                                                } else {
                                                    isFinalizingSession = false
                                                    hasCompletedLogin = false
                                                    webErrorMessage = err ?: "Authentication validation failed. Tap Retry."
                                                }
                                            }
                                        }
                                    } else {
                                        val err = channelsResult.exceptionOrNull()
                                        Timber.w(err, "Login: account channel validation failed")
                                        hasCompletedLogin = false
                                        isFinalizingSession = false
                                        if (err != null) reportException(err)
                                        val attempt = validationAttempts.incrementAndGet()
                                        if (attempt <= 2) {
                                            webViewRef.value?.reload()
                                        } else {
                                            webErrorMessage = "Google authentication could not be verified. Check your connection and tap Retry."
                                        }
                                    }
                                }
                            }
                        }
                    }
                    settings.apply {
                        javaScriptEnabled = true
                        setSupportZoom(true)
                        builtInZoomControls = true
                        displayZoomControls = false
                        userAgentString = userAgentString.replace("; wv", "")
                    }
                    if (WebViewFeature.isFeatureSupported(WebViewFeature.REQUESTED_WITH_HEADER_ALLOW_LIST)) {
                        WebSettingsCompat.setRequestedWithHeaderOriginAllowList(settings, emptySet())
                    }
                    addJavascriptInterface(
                        object {
                            @JavascriptInterface
                            fun onRetrieveVisitorData(newVisitorData: String?) {
                                if (!newVisitorData.isNullOrBlank() && newVisitorData != "null") {
                                    liveVisitorData.set(android.net.Uri.decode(newVisitorData))
                                }
                            }

                            @JavascriptInterface
                            fun onRetrieveDataSyncId(newDataSyncId: String?) {
                                if (!newDataSyncId.isNullOrBlank() && newDataSyncId != "null") {
                                    liveDataSyncId.set(android.net.Uri.decode(newDataSyncId))
                                }
                            }
                        },
                        "Android",
                    )
                    webViewRef.value = this
                    loadUrl(signInUrl)
                }
            },
        )
        }

        Column(modifier = Modifier.fillMaxWidth()) {
            TopAppBar(
                windowInsets = appTopBarWindowInsets(),
                title = {
                    if (isLinkingAfterOneTap) {
                        Column {
                            Text("Connect YouTube Music")
                            Text(
                                text = "Step 2 of 2",
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                            )
                        }
                    } else {
                        Text("Continue with Google")
                    }
                },
                navigationIcon = {
                    IconButton(
                        onClick = onCancelToLanding,
                        onLongClick = navController::backToMain,
                    ) {
                        Icon(painterResource(R.drawable.arrow_back), contentDescription = "Back")
                    }
                },
                actions = {
                    if (onSkip != null && !isFinalizingSession) {
                        TextButton(onClick = { navigateAfterWebViewDetached(onSkip) }) { Text("Skip") }
                    }
                },
            )
            if (loadProgress in 1..99 || isFinalizingSession) {
                LinearProgressIndicator(
                    progress = { if (isFinalizingSession) 1f else loadProgress / 100f },
                    modifier = Modifier.fillMaxWidth(),
                )
            }
        }

        // Step 2 intro after One-Tap: explains why YouTube Music still needs to be connected.
        // The WebView keeps loading behind this card, so "Connect" reveals it instantly.
        if (showLinkIntro && !isFinalizingSession && webErrorMessage == null) {
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .background(Color(0xF2060B18)),
                contentAlignment = Alignment.Center,
            ) {
                MatrixGlassCard(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(24.dp),
                ) {
                    Column(
                        modifier = Modifier.padding(20.dp),
                        horizontalAlignment = Alignment.CenterHorizontally,
                        verticalArrangement = Arrangement.spacedBy(12.dp),
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.CheckCircle,
                            contentDescription = null,
                            modifier = Modifier.size(40.dp),
                            tint = Color(0xFF34D399),
                        )
                        Text(
                            text = "Google account connected",
                            style = MaterialTheme.typography.titleMedium,
                            fontWeight = FontWeight.Bold,
                            textAlign = TextAlign.Center,
                        )
                        val who = listOfNotNull(
                            linkedGoogleName?.takeIf { it.isNotBlank() },
                            hintEmail?.takeIf { it.isNotBlank() }?.let { "($it)" },
                        ).joinToString(" ")
                        Text(
                            text = buildString {
                                if (who.isNotBlank()) append("Signed in as $who. ")
                                append("One more step: sign in to YouTube Music with the same Google account to sync your playlists, albums, and artists.")
                            },
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            textAlign = TextAlign.Center,
                        )
                        Button(
                            onClick = { showLinkIntro = false },
                            shape = RoundedCornerShape(14.dp),
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(48.dp),
                        ) {
                            Text("Connect YouTube Music", fontWeight = FontWeight.SemiBold)
                        }
                        if (onSkip != null) {
                            TextButton(onClick = { navigateAfterWebViewDetached(onSkip) }) {
                                Text("Skip for now")
                            }
                        }
                    }
                }
            }
        }

        // Clean Finalizing Overlay
        if (isFinalizingSession) {
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .background(Color.Black.copy(alpha = 0.65f)),
                contentAlignment = Alignment.Center,
            ) {
                MatrixGlassCard(modifier = Modifier.padding(24.dp)) {
                    Row(
                        modifier = Modifier.padding(20.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(12.dp),
                    ) {
                        CircularProgressIndicator(modifier = Modifier.size(22.dp), strokeWidth = 2.5.dp)
                        Text("Securing your Google session...", style = MaterialTheme.typography.titleSmall)
                    }
                }
            }
        }

        // Network / Validation Error Recovery Overlay
        webErrorMessage?.let { err ->
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .background(Color(0xE6060B18)),
                contentAlignment = Alignment.Center,
            ) {
                MatrixGlassCard(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(24.dp),
                ) {
                    Column(
                        modifier = Modifier.padding(20.dp),
                        horizontalAlignment = Alignment.CenterHorizontally,
                        verticalArrangement = Arrangement.spacedBy(12.dp),
                    ) {
                        Icon(Icons.Rounded.CloudOff, null, modifier = Modifier.size(36.dp), tint = Color(0xFFFCA5A5))
                        Text("Sign-In Interrupted", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
                        Text(err, style = MaterialTheme.typography.bodySmall, textAlign = TextAlign.Center)
                        Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                            OutlinedButton(onClick = onCancelToLanding) { Text("Back") }
                            Button(
                                onClick = {
                                    webErrorMessage = null
                                    validationAttempts.set(0)
                                    webViewRef.value?.loadUrl(signInUrl)
                                },
                            ) {
                                Icon(Icons.Rounded.Refresh, null, modifier = Modifier.size(16.dp))
                                Spacer(Modifier.width(6.dp))
                                Text("Retry")
                            }
                        }
                    }
                }
            }
        }
    }

    BackHandler {
        if (webViewRef.value?.canGoBack() == true) {
            webViewRef.value?.goBack()
        } else {
            onCancelToLanding()
        }
    }
}

private fun WebView.cleanlyDestroy() {
    runCatching {
        stopLoading()
        removeJavascriptInterface("Android")
        webViewClient = WebViewClient()
        webChromeClient = null
        loadUrl("about:blank")
        clearHistory()
        clearFormData()
        (parent as? ViewGroup)?.removeView(this)
        removeAllViews()
        destroy()
    }
}

private tailrec fun Context.findLoginActivity(): Activity? = when (this) {
    is Activity -> this
    is ContextWrapper -> baseContext.findLoginActivity()
    else -> null
}

/**
 * Google sign-in page that continues to YouTube Music. When the user already picked an account
 * via One-Tap, its email is passed as a best-effort prefill hint (`Email`) so the same account
 * is used; Google may ignore the hint, in which case the normal account chooser appears.
 */
private fun buildGoogleSignInUrl(hintEmail: String?): String {
    val base = "https://accounts.google.com/ServiceLogin?continue=https%3A%2F%2Fmusic.youtube.com"
    val email = hintEmail?.trim().orEmpty()
    return if (email.isBlank()) base else "$base&Email=${Uri.encode(email)}"
}
