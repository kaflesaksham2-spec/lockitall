package com.lockitall.app.ui

import android.content.Context
import android.content.Intent
import android.net.Uri
import androidx.compose.foundation.BorderStroke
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
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.lockitall.app.R
import com.lockitall.app.data.AuthRepo
import com.lockitall.app.data.SignInException
import kotlinx.coroutines.launch

const val PRIVACY_URL = "https://lockitall.web.app/privacy"
const val TERMS_URL = "https://lockitall.web.app/terms"

/**
 * The one sign-in screen for the app. Sign-in and sign-up share it: no tabs,
 * no heading or welcome text, no card. Shield artwork on top, the buttons low
 * where the thumb rests, policy links at the bottom. The button used last time
 * carries a small "Last used" badge.
 */
@Composable
fun SignInScreen(lastMethod: String?) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    var emailOpen by rememberSaveable { mutableStateOf(false) }
    var email by rememberSaveable { mutableStateOf("") }
    var password by rememberSaveable { mutableStateOf("") }
    var busy by remember { mutableStateOf(false) }
    var message by remember { mutableStateOf<String?>(null) }
    var notice by remember { mutableStateOf<String?>(null) }

    fun start(block: suspend () -> Unit) {
        if (busy) return
        busy = true
        message = null
        notice = null
        scope.launch {
            try {
                block()
            } catch (e: SignInException) {
                if (!e.message.isNullOrBlank()) message = e.message
            } catch (_: Exception) {
                message = "Could not sign in. Check your internet and try again."
            } finally {
                busy = false
            }
        }
    }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(Ink)
            .statusBarsPadding()
            .navigationBarsPadding()
            .padding(horizontal = 24.dp)
    ) {
        // Artwork at the top: the shield mark and wordmark.
        Box(
            modifier = Modifier.fillMaxWidth().weight(1f),
            contentAlignment = Alignment.Center
        ) {
            Column(horizontalAlignment = Alignment.CenterHorizontally) {
                Image(
                    painter = painterResource(R.drawable.ic_logo),
                    contentDescription = "LockItAll shield",
                    modifier = Modifier.size(156.dp)
                )
                Spacer(Modifier.height(14.dp))
                Text(
                    text = "LOCKITALL",
                    color = Amber,
                    fontFamily = Display,
                    fontWeight = FontWeight.Bold,
                    fontSize = 34.sp,
                    letterSpacing = 5.sp
                )
            }
        }

        if (!emailOpen) {
            GoogleButton(
                lastUsed = lastMethod == "google",
                enabled = !busy,
                onClick = { start { AuthRepo.continueWithGoogle(context) } }
            )
            Spacer(Modifier.height(12.dp))
            QuietButton(
                text = "Continue with email",
                lastUsed = lastMethod == "email",
                enabled = !busy,
                onClick = {
                    message = null
                    notice = null
                    emailOpen = true
                }
            )
        } else {
            val fieldColors = OutlinedTextFieldDefaults.colors(
                focusedTextColor = Paper,
                unfocusedTextColor = Paper,
                disabledTextColor = Muted,
                focusedContainerColor = Panel,
                unfocusedContainerColor = Panel,
                disabledContainerColor = Panel,
                cursorColor = Amber,
                focusedBorderColor = Amber,
                unfocusedBorderColor = LineStrong,
                disabledBorderColor = LineColor,
                focusedLabelColor = Amber,
                unfocusedLabelColor = Muted
            )
            OutlinedTextField(
                value = email,
                onValueChange = { email = it },
                enabled = !busy,
                singleLine = true,
                label = { Text("Email") },
                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Email),
                shape = RoundedCornerShape(8.dp),
                colors = fieldColors,
                modifier = Modifier.fillMaxWidth()
            )
            Spacer(Modifier.height(10.dp))
            OutlinedTextField(
                value = password,
                onValueChange = { password = it },
                enabled = !busy,
                singleLine = true,
                label = { Text("Password") },
                visualTransformation = PasswordVisualTransformation(),
                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Password),
                shape = RoundedCornerShape(8.dp),
                colors = fieldColors,
                modifier = Modifier.fillMaxWidth()
            )
            Spacer(Modifier.height(16.dp))
            Button(
                onClick = {
                    val clean = email.trim()
                    when {
                        clean.isEmpty() || !clean.contains("@") || !clean.contains(".") ->
                            message = "Enter a valid email address."
                        password.length < 8 ->
                            message = "Use at least 8 characters for the password."
                        else -> start { AuthRepo.continueWithEmail(context, clean, password) }
                    }
                },
                enabled = !busy,
                modifier = Modifier.fillMaxWidth().height(56.dp),
                shape = RoundedCornerShape(8.dp),
                colors = ButtonDefaults.buttonColors(
                    containerColor = Amber,
                    contentColor = OnAmber,
                    disabledContainerColor = Amber.copy(alpha = 0.45f),
                    disabledContentColor = OnAmber
                )
            ) {
                Text(
                    text = if (busy) "Please wait…" else "Continue with email",
                    fontFamily = Display,
                    fontWeight = FontWeight.SemiBold,
                    fontSize = 19.sp,
                    letterSpacing = 0.6.sp
                )
            }
            Spacer(Modifier.height(4.dp))
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Text(
                    text = "Forgot password?",
                    color = Amber,
                    fontSize = 13.sp,
                    modifier = Modifier
                        .clickable(enabled = !busy) {
                            val clean = email.trim()
                            if (clean.isEmpty() || !clean.contains("@") || !clean.contains(".")) {
                                message = "Enter your email above first."
                            } else {
                                start {
                                    AuthRepo.sendReset(clean)
                                    notice = "If that email has an account, a reset link is on the way."
                                }
                            }
                        }
                        .padding(vertical = 10.dp, horizontal = 2.dp)
                )
                Text(
                    text = "Use Google instead",
                    color = Muted,
                    fontSize = 13.sp,
                    modifier = Modifier
                        .clickable(enabled = !busy) {
                            message = null
                            notice = null
                            emailOpen = false
                        }
                        .padding(vertical = 10.dp, horizontal = 2.dp)
                )
            }
        }

        message?.let {
            Spacer(Modifier.height(10.dp))
            Text(
                text = it,
                color = Vermilion,
                fontSize = 13.sp,
                lineHeight = 18.sp,
                textAlign = TextAlign.Center,
                modifier = Modifier.fillMaxWidth()
            )
        }
        notice?.let {
            Spacer(Modifier.height(10.dp))
            Text(
                text = it,
                color = WinGreen,
                fontSize = 13.sp,
                lineHeight = 18.sp,
                textAlign = TextAlign.Center,
                modifier = Modifier.fillMaxWidth()
            )
        }

        Spacer(Modifier.height(14.dp))
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.Center,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Text(
                text = "Privacy Policy",
                color = Muted,
                fontSize = 12.sp,
                modifier = Modifier
                    .clickable { openUrl(context, PRIVACY_URL) }
                    .padding(8.dp)
            )
            Text("·", color = Faint, fontSize = 12.sp)
            Text(
                text = "Terms",
                color = Muted,
                fontSize = 12.sp,
                modifier = Modifier
                    .clickable { openUrl(context, TERMS_URL) }
                    .padding(8.dp)
            )
        }
        Spacer(Modifier.height(8.dp))
    }
}

@Composable
private fun GoogleButton(lastUsed: Boolean, enabled: Boolean, onClick: () -> Unit) {
    OutlinedButton(
        onClick = onClick,
        enabled = enabled,
        modifier = Modifier.fillMaxWidth().height(56.dp),
        shape = RoundedCornerShape(16.dp),
        border = BorderStroke(2.dp, LineColor),
        colors = ButtonDefaults.outlinedButtonColors(
            containerColor = Panel,
            contentColor = Paper,
            disabledContainerColor = PanelRaised,
            disabledContentColor = Faint
        )
    ) {
        Image(
            painter = painterResource(R.drawable.ic_google),
            contentDescription = null,
            modifier = Modifier.size(20.dp)
        )
        Spacer(Modifier.width(10.dp))
        Text(
            text = "Continue with Google",
            fontFamily = Display,
            fontWeight = FontWeight.SemiBold,
            fontSize = 19.sp,
            letterSpacing = 0.6.sp
        )
        if (lastUsed) {
            Spacer(Modifier.width(10.dp))
            LastUsedBadge(onPaper = true)
        }
    }
}

@Composable
private fun QuietButton(text: String, lastUsed: Boolean, enabled: Boolean, onClick: () -> Unit) {
    OutlinedButton(
        onClick = onClick,
        enabled = enabled,
        modifier = Modifier.fillMaxWidth().height(54.dp),
        shape = RoundedCornerShape(8.dp),
        border = BorderStroke(2.dp, LineStrong),
        colors = ButtonDefaults.outlinedButtonColors(
            containerColor = Color.Transparent,
            contentColor = Paper,
            disabledContentColor = Muted
        )
    ) {
        Text(
            text = text,
            fontFamily = Display,
            fontWeight = FontWeight.SemiBold,
            fontSize = 18.sp,
            letterSpacing = 0.6.sp
        )
        if (lastUsed) {
            Spacer(Modifier.width(10.dp))
            LastUsedBadge(onPaper = false)
        }
    }
}

@Composable
private fun LastUsedBadge(onPaper: Boolean) {
    val color = if (onPaper) Muted else Amber
    Surface(
        shape = RoundedCornerShape(4.dp),
        color = Color.Transparent,
        border = BorderStroke(2.dp, color.copy(alpha = 0.5f))
    ) {
        Text(
            text = "Last used",
            color = color,
            fontSize = 11.sp,
            fontWeight = FontWeight.SemiBold,
            letterSpacing = 0.5.sp,
            maxLines = 1,
            modifier = Modifier.padding(horizontal = 7.dp, vertical = 3.dp)
        )
    }
}

internal fun openUrl(context: Context, url: String) {
    try {
        context.startActivity(Intent(Intent.ACTION_VIEW, Uri.parse(url)))
    } catch (_: Exception) {
    }
}
