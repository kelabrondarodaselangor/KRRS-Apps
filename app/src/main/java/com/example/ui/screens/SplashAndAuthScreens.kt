package com.example.ui.screens

import android.content.Intent
import android.net.Uri
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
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
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Security
import androidx.compose.material.icons.filled.VerifiedUser
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Checkbox
import androidx.compose.material3.CheckboxDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.scale
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.credentials.CredentialManager
import com.example.R
import com.example.data.GoogleSignInButton
import com.example.data.PreferencesManager
import com.example.data.attemptAutoSignIn
import com.example.ui.components.KrrsCard
import com.example.ui.theme.KrrsBackground
import com.example.ui.theme.KrrsDarkText
import com.example.ui.theme.KrrsError
import com.example.ui.theme.KrrsErrorSoft
import com.example.ui.theme.KrrsNavy
import com.example.ui.theme.KrrsNavyDark
import com.example.ui.theme.KrrsNavyLight
import com.example.ui.theme.KrrsSecondaryText
import com.example.ui.theme.KrrsTurquoise
import com.example.ui.theme.KrrsTurquoiseSoft
import com.example.ui.theme.KrrsWhite
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.launch

@Composable
fun SplashScreen(
    preferencesManager: PreferencesManager,
    onFinished: () -> Unit
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val credentialManager = remember(context) { CredentialManager.create(context) }

    val pulseTransition = rememberInfiniteTransition(label = "splash_pulse")
    val scale by pulseTransition.animateFloat(
        initialValue = 0.95f,
        targetValue = 1.04f,
        animationSpec = infiniteRepeatable(
            animation = tween(900, easing = FastOutSlowInEasing),
            repeatMode = RepeatMode.Reverse
        ),
        label = "logo_scale"
    )

    LaunchedEffect(Unit) {
        val prefs = preferencesManager.preferencesFlow.first()
        var done = false
        if (prefs.rememberMe) {
            attemptAutoSignIn(
                context = context,
                credentialManager = credentialManager,
                onAuthSuccess = { done = true },
                onUnauthenticated = { done = true },
                scope = scope
            )
        } else {
            done = true
        }
        delay(1200)
        while (!done) {
            delay(100)
        }
        onFinished()
    }

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(
                Brush.verticalGradient(
                    colors = listOf(KrrsNavyDark, KrrsNavy, KrrsNavyLight)
                )
            )
            .statusBarsPadding()
            .navigationBarsPadding(),
        contentAlignment = Alignment.Center
    ) {
        Column(
            horizontalAlignment = Alignment.CenterHorizontally,
            modifier = Modifier.padding(32.dp)
        ) {
            Image(
                painter = painterResource(id = R.drawable.img_krrs_emblem),
                contentDescription = "KRRS Emblem",
                contentScale = ContentScale.Fit,
                modifier = Modifier
                    .size(124.dp)
                    .scale(scale)
                    .clip(RoundedCornerShape(28.dp))
                    .background(KrrsWhite)
                    .border(2.5.dp, KrrsTurquoise, RoundedCornerShape(28.dp))
                    .padding(8.dp)
            )
            Spacer(modifier = Modifier.height(24.dp))
            Text(
                text = "KRRS MANAGEMENT SYSTEM",
                style = MaterialTheme.typography.headlineSmall,
                color = KrrsWhite,
                fontWeight = FontWeight.Bold,
                textAlign = TextAlign.Center
            )
            Spacer(modifier = Modifier.height(6.dp))
            Text(
                text = "Kelab Ronda Roda Selangor",
                style = MaterialTheme.typography.bodyLarge,
                color = KrrsTurquoise,
                textAlign = TextAlign.Center
            )
            Spacer(modifier = Modifier.height(36.dp))
            CircularProgressIndicator(
                modifier = Modifier.size(34.dp),
                color = KrrsTurquoise,
                trackColor = KrrsWhite.copy(alpha = 0.2f),
                strokeWidth = 3.dp
            )
            Spacer(modifier = Modifier.height(14.dp))
            Text(
                text = "Initializing secure workspace...",
                style = MaterialTheme.typography.labelMedium,
                color = KrrsWhite.copy(alpha = 0.75f)
            )
        }
    }
}

@Composable
fun AuthScreen(
    preferencesManager: PreferencesManager,
    onAuthSuccess: () -> Unit
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    var rememberMe by remember { mutableStateOf(true) }
    var errorMessage by remember { mutableStateOf<String?>(null) }
    var showHelpDialog by remember { mutableStateOf(false) }

    LaunchedEffect(Unit) {
        rememberMe = preferencesManager.preferencesFlow.first().rememberMe
    }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(KrrsBackground)
            .verticalScroll(rememberScrollState())
            .navigationBarsPadding(),
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
        // Curved Navy Hero Header
        Surface(
            modifier = Modifier.fillMaxWidth(),
            shape = RoundedCornerShape(bottomStart = 36.dp, bottomEnd = 36.dp),
            shadowElevation = 8.dp
        ) {
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .background(
                        Brush.linearGradient(listOf(KrrsNavyDark, KrrsNavy, KrrsNavyLight))
                    )
                    .statusBarsPadding()
                    .padding(horizontal = 24.dp, vertical = 32.dp),
                contentAlignment = Alignment.Center
            ) {
                Column(horizontalAlignment = Alignment.CenterHorizontally) {
                    Image(
                        painter = painterResource(id = R.drawable.img_krrs_emblem),
                        contentDescription = "KRRS Club Logo",
                        contentScale = ContentScale.Fit,
                        modifier = Modifier
                            .size(96.dp)
                            .clip(RoundedCornerShape(22.dp))
                            .background(KrrsWhite)
                            .border(2.dp, KrrsTurquoise, RoundedCornerShape(22.dp))
                            .padding(6.dp)
                    )
                    Spacer(modifier = Modifier.height(16.dp))
                    Text(
                        text = "KRRS MANAGEMENT SYSTEM",
                        style = MaterialTheme.typography.titleLarge,
                        color = KrrsWhite,
                        fontWeight = FontWeight.Bold,
                        textAlign = TextAlign.Center
                    )
                    Spacer(modifier = Modifier.height(4.dp))
                    Text(
                        text = "Kelab Ronda Roda Selangor",
                        style = MaterialTheme.typography.bodyMedium,
                        color = KrrsTurquoise,
                        textAlign = TextAlign.Center
                    )
                }
            }
        }

        Spacer(modifier = Modifier.height(24.dp))

        Column(
            modifier = Modifier
                .widthIn(max = 520.dp)
                .padding(horizontal = 20.dp)
        ) {
            KrrsCard(modifier = Modifier.fillMaxWidth()) {
                Column(modifier = Modifier.padding(22.dp)) {
                    Text(
                        text = "Secure Club Sign-In",
                        style = MaterialTheme.typography.headlineSmall,
                        color = KrrsDarkText,
                        fontWeight = FontWeight.Bold
                    )
                    Spacer(modifier = Modifier.height(6.dp))
                    Text(
                        text = "Sign in with your verified Google account to access KRRS membership, finance, meetings, and attendance records according to your assigned club role.",
                        style = MaterialTheme.typography.bodySmall,
                        color = KrrsSecondaryText
                    )

                    Spacer(modifier = Modifier.height(18.dp))

                    if (!errorMessage.isNullOrBlank()) {
                        Surface(
                            color = KrrsErrorSoft,
                            shape = RoundedCornerShape(12.dp),
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Text(
                                text = errorMessage!!,
                                style = MaterialTheme.typography.bodySmall,
                                color = KrrsError,
                                modifier = Modifier.padding(12.dp)
                            )
                        }
                        Spacer(modifier = Modifier.height(14.dp))
                    }

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Checkbox(
                                checked = rememberMe,
                                onCheckedChange = { checked ->
                                    rememberMe = checked
                                    scope.launch { preferencesManager.setRememberMe(checked) }
                                },
                                colors = CheckboxDefaults.colors(
                                    checkedColor = KrrsNavy,
                                    checkmarkColor = KrrsTurquoise
                                ),
                                modifier = Modifier.testTag("remember_me_checkbox")
                            )
                            Text(
                                text = "Remember my session",
                                style = MaterialTheme.typography.bodyMedium,
                                color = KrrsDarkText
                            )
                        }
                        TextButton(
                            onClick = { showHelpDialog = true },
                            modifier = Modifier.testTag("forgot_password_button")
                        ) {
                            Text(
                                text = "Account Help?",
                                color = KrrsNavy,
                                style = MaterialTheme.typography.labelMedium,
                                fontWeight = FontWeight.SemiBold
                            )
                        }
                    }

                    Spacer(modifier = Modifier.height(12.dp))

                    GoogleSignInButton(
                        onAuthSuccess = {
                            errorMessage = null
                            onAuthSuccess()
                        },
                        onAuthError = { msg -> errorMessage = msg }
                    )

                    Spacer(modifier = Modifier.height(16.dp))

                    Surface(
                        color = KrrsTurquoiseSoft,
                        shape = RoundedCornerShape(12.dp),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Row(
                            modifier = Modifier.padding(12.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Icon(
                                imageVector = Icons.Default.VerifiedUser,
                                contentDescription = null,
                                tint = KrrsNavy,
                                modifier = Modifier.size(20.dp)
                            )
                            Spacer(modifier = Modifier.width(10.dp))
                            Text(
                                text = "Protected by Google Identity & Role-Based Access Control (Administrator, Chairman, Secretary, Treasurer, Committee Member).",
                                style = MaterialTheme.typography.bodySmall,
                                color = KrrsDarkText
                            )
                        }
                    }
                }
            }
        }
        Spacer(modifier = Modifier.height(32.dp))
    }

    if (showHelpDialog) {
        AlertDialog(
            onDismissRequest = { showHelpDialog = false },
            icon = {
                Icon(Icons.Default.Security, contentDescription = null, tint = KrrsNavy)
            },
            title = {
                Text("Account & Password Recovery", fontWeight = FontWeight.Bold)
            },
            text = {
                Text(
                    "KRRS Management System uses Google Sign-In for passwordless cryptographic security. If you need to reset your Google Account password or recover access, visit Google Account Recovery. Contact the KRRS Club Administrator to update your committee role.",
                    style = MaterialTheme.typography.bodyMedium
                )
            },
            confirmButton = {
                TextButton(
                    onClick = {
                        showHelpDialog = false
                        val intent = Intent(
                            Intent.ACTION_VIEW,
                            Uri.parse("https://accounts.google.com/signin/recovery")
                        )
                        context.startActivity(intent)
                    }
                ) {
                    Text("Open Google Recovery", color = KrrsNavy, fontWeight = FontWeight.SemiBold)
                }
            },
            dismissButton = {
                TextButton(onClick = { showHelpDialog = false }) {
                    Text("Close")
                }
            }
        )
    }
}
