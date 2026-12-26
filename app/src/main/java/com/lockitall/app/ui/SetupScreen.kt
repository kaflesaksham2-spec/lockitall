package com.lockitall.app.ui

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.systemBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.lockitall.app.R
import com.lockitall.app.data.SyncManager
import com.lockitall.app.data.SyncStatus
import kotlinx.coroutines.launch

@Composable
fun SetupScreen(
    hasUsage: Boolean,
    hasOverlay: Boolean,
    hasNotif: Boolean,
    onOpenUsage: () -> Unit,
    onOpenOverlay: () -> Unit,
    onAskNotifications: () -> Unit,
    onContinue: () -> Unit,
    accountEmail: String,
    onSignOut: () -> Unit,
    onDeleteAccount: suspend () -> String?
) {
    val ready = hasUsage && hasOverlay
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val sync by SyncManager.status.collectAsState()
    val syncLabel = when (sync) {
        SyncStatus.SYNCED -> "Synced to your account"
        SyncStatus.SYNCING -> "Syncing to your account…"
        SyncStatus.OFFLINE -> "Offline — changes sync when the connection returns"
        SyncStatus.SIGNED_OUT -> "Not synced"
    }
    val syncColor = when (sync) {
        SyncStatus.SYNCED -> WinGreen
        SyncStatus.SYNCING -> Amber
        SyncStatus.OFFLINE -> Vermilion
        SyncStatus.SIGNED_OUT -> Faint
    }
    var confirmingDelete by remember { mutableStateOf(false) }
    var deleting by remember { mutableStateOf(false) }
    var accountMessage by remember { mutableStateOf<String?>(null) }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(Ink)
            .systemBarsPadding()
            .verticalScroll(rememberScrollState())
            .padding(horizontal = 20.dp, vertical = 18.dp)
    ) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Image(
                painter = painterResource(R.drawable.ic_logo),
                contentDescription = null,
                modifier = Modifier.size(38.dp)
            )
            Spacer(Modifier.width(9.dp))
            Text(
                text = "LOCKITALL",
                color = Amber,
                fontFamily = Display,
                fontSize = 24.sp,
                fontWeight = FontWeight.Bold,
                letterSpacing = 1.8.sp
            )
        }
        Spacer(Modifier.height(14.dp))
        Text(
            text = "Three steps to start.",
            color = Paper,
            fontFamily = Display,
            fontSize = 31.sp,
            fontWeight = FontWeight.SemiBold,
            lineHeight = 32.sp
        )
        Spacer(Modifier.height(16.dp))

        HorizontalDivider(color = LineColor)
        SetupStep(
            number = "01",
            title = "Usage access",
            done = hasUsage,
            status = if (hasUsage) "Done" else "Needed",
            explanation = "Lets LockItAll see which app is open.",
            hint = "Tap LockItAll and turn on \"Permit usage access\", then press Back.",
            buttonText = "Open Usage Access settings",
            onClick = onOpenUsage
        )
        SetupStep(
            number = "02",
            title = "Display over other apps",
            done = hasOverlay,
            status = if (hasOverlay) "Done" else "Needed",
            explanation = "Lets LockItAll show the shield over blocked apps at 0 minutes.",
            hint = "Turn on \"Allow display over other apps\", then press Back.",
            buttonText = "Open Display settings",
            onClick = onOpenOverlay
        )
        SetupStep(
            number = "03",
            title = "Notifications (optional)",
            done = hasNotif,
            status = if (hasNotif) "On" else "Optional",
            explanation = "Keeps the shield running in the background.",
            hint = "Allow notifications, then press Back.",
            buttonText = "Allow notifications",
            onClick = onAskNotifications
        )

        Spacer(Modifier.height(18.dp))
        Text(PRIVACY_TEXT, color = Muted, fontSize = 13.sp, lineHeight = 19.sp)
        Spacer(Modifier.height(4.dp))
        Row {
            Text(
                text = "Privacy Policy",
                color = Amber,
                fontSize = 13.sp,
                modifier = Modifier
                    .clickable { openUrl(context, PRIVACY_URL) }
                    .padding(vertical = 6.dp)
            )
            Text("  ·  ", color = Faint, fontSize = 13.sp, modifier = Modifier.padding(vertical = 6.dp))
            Text(
                text = "Terms",
                color = Amber,
                fontSize = 13.sp,
                modifier = Modifier
                    .clickable { openUrl(context, TERMS_URL) }
                    .padding(vertical = 6.dp)
            )
        }

        Spacer(Modifier.height(18.dp))
        Button(
            onClick = onContinue,
            enabled = ready,
            modifier = Modifier.fillMaxWidth().height(54.dp),
            shape = RoundedCornerShape(8.dp)
        ) {
            Text(
                text = "Continue to block list",
                fontFamily = Display,
                fontSize = 19.sp,
                fontWeight = FontWeight.SemiBold,
                letterSpacing = 0.8.sp
            )
        }
        if (!ready) {
            Spacer(Modifier.height(8.dp))
            Text(
                text = "Finish steps 1 and 2 to continue. Step 3 is optional.",
                color = Muted,
                fontSize = 13.sp,
                textAlign = TextAlign.Center,
                modifier = Modifier.fillMaxWidth()
            )
        }

        Spacer(Modifier.height(22.dp))
        HorizontalDivider(color = LineColor)
        Spacer(Modifier.height(14.dp))

        Text(
            text = "ACCOUNT",
            color = Amber,
            fontFamily = Display,
            fontWeight = FontWeight.SemiBold,
            fontSize = 13.sp,
            letterSpacing = 1.4.sp
        )
        Spacer(Modifier.height(4.dp))
        Text(
            text = accountEmail.ifBlank { "Signed in" },
            color = Paper,
            fontSize = 14.sp
        )
        Spacer(Modifier.height(2.dp))
        Text(syncLabel, color = syncColor, fontSize = 12.sp, fontWeight = FontWeight.SemiBold)
        Spacer(Modifier.height(2.dp))
        Row(verticalAlignment = Alignment.CenterVertically) {
            TextButton(
                onClick = {
                    accountMessage = null
                    onSignOut()
                },
                contentPadding = PaddingValues(horizontal = 0.dp, vertical = 4.dp)
            ) {
                Text("Sign out", color = Amber, fontSize = 14.sp, fontWeight = FontWeight.SemiBold)
            }
            Spacer(Modifier.width(20.dp))
            TextButton(
                onClick = { accountMessage = null; confirmingDelete = true },
                enabled = !deleting,
                contentPadding = PaddingValues(horizontal = 0.dp, vertical = 4.dp),
                colors = ButtonDefaults.textButtonColors(contentColor = Vermilion)
            ) {
                Text("Delete account", color = Vermilion, fontSize = 14.sp, fontWeight = FontWeight.SemiBold)
            }
        }
        if (confirmingDelete) {
            Surface(
                color = Panel,
                shape = RoundedCornerShape(8.dp),
                border = BorderStroke(1.dp, LineColor),
                modifier = Modifier.fillMaxWidth()
            ) {
                Column(Modifier.padding(12.dp)) {
                    Text(
                        text = "Delete your account and its synced data (scrn points, screen time, block list, goals and habit progress)? This cannot be undone.",
                        color = Paper,
                        fontSize = 13.sp,
                        lineHeight = 18.sp
                    )
                    Spacer(Modifier.height(8.dp))
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        TextButton(
                            onClick = {
                                if (deleting) return@TextButton
                                deleting = true
                                accountMessage = null
                                scope.launch {
                                    val error = onDeleteAccount()
                                    deleting = false
                                    confirmingDelete = false
                                    if (error != null) accountMessage = error
                                }
                            },
                            enabled = !deleting,
                            contentPadding = PaddingValues(horizontal = 8.dp, vertical = 4.dp),
                            colors = ButtonDefaults.textButtonColors(contentColor = Vermilion)
                        ) {
                            Text(
                                text = if (deleting) "Deleting…" else "Delete forever",
                                fontSize = 14.sp,
                                fontWeight = FontWeight.SemiBold
                            )
                        }
                        TextButton(
                            onClick = { confirmingDelete = false },
                            enabled = !deleting,
                            contentPadding = PaddingValues(horizontal = 8.dp, vertical = 4.dp)
                        ) {
                            Text("Cancel", color = Muted, fontSize = 14.sp, fontWeight = FontWeight.SemiBold)
                        }
                    }
                }
            }
        }
        if (accountMessage != null) {
            Spacer(Modifier.height(6.dp))
            Text(accountMessage!!, color = Vermilion, fontSize = 13.sp, lineHeight = 18.sp)
        }
        Spacer(Modifier.height(16.dp))
    }
}

@Composable
private fun SetupStep(
    number: String,
    title: String,
    done: Boolean,
    status: String,
    explanation: String,
    hint: String,
    buttonText: String,
    onClick: () -> Unit
) {
    Column(Modifier.fillMaxWidth().padding(vertical = 16.dp)) {
        Row(verticalAlignment = Alignment.Top) {
            Text(
                text = number,
                color = if (done) LineStrong else Amber,
                fontFamily = Display,
                fontWeight = FontWeight.Bold,
                fontSize = 30.sp,
                lineHeight = 30.sp,
                modifier = Modifier.width(42.dp)
            )
            Column(Modifier.weight(1f)) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Text(
                        text = title,
                        color = Paper,
                        fontFamily = Display,
                        fontSize = 22.sp,
                        fontWeight = FontWeight.SemiBold,
                        lineHeight = 24.sp,
                        modifier = Modifier.weight(1f)
                    )
                    Tag(status, if (done) WinGreen else Amber)
                }
                Spacer(Modifier.height(4.dp))
                Text(explanation, color = Muted, fontSize = 14.sp, lineHeight = 20.sp)
            }
        }
        Spacer(Modifier.height(10.dp))
        Column(Modifier.padding(start = 42.dp)) {
            if (!done) {
                Text(
                    text = "After the screen opens: $hint",
                    color = Paper,
                    fontSize = 13.sp,
                    lineHeight = 18.sp
                )
                Spacer(Modifier.height(10.dp))
                Button(
                    onClick = onClick,
                    modifier = Modifier.fillMaxWidth().height(50.dp),
                    shape = RoundedCornerShape(8.dp)
                ) {
                    Text(
                        text = buttonText,
                        fontFamily = Display,
                        fontWeight = FontWeight.SemiBold,
                        fontSize = 17.sp,
                        letterSpacing = 0.6.sp
                    )
                }
            } else {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Text(
                        text = if (title.startsWith("Notifications")) "On (optional)" else "Done",
                        color = WinGreen,
                        fontSize = 13.sp,
                        fontWeight = FontWeight.Medium
                    )
                }
            }
        }
    }
    HorizontalDivider(color = LineColor)
}
