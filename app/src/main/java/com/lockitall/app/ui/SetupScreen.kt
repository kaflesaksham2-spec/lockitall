package com.lockitall.app.ui

import android.content.Intent
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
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
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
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
import androidx.core.content.FileProvider
import com.lockitall.app.R
import com.lockitall.app.data.AuthRepo
import com.lockitall.app.data.HabitRepo
import com.lockitall.app.data.SyncManager
import com.lockitall.app.data.SyncStatus
import com.lockitall.app.data.UserData
import kotlinx.coroutines.launch
import java.io.File

/**
 * First-run setup and the About page. It holds everything the user can change:
 * phone permissions, month habits, name and date of birth, reminders, Wrapped,
 * data export, and the account.
 */
@Composable
fun SetupScreen(
    firstRun: Boolean,
    hasUsage: Boolean,
    hasOverlay: Boolean,
    hasNotif: Boolean,
    onOpenUsage: () -> Unit,
    onOpenOverlay: () -> Unit,
    onAskNotifications: () -> Unit,
    onContinue: () -> Unit,
    accountEmail: String,
    onSignOut: () -> Unit,
    onDeleteAccount: suspend () -> String?,
    onChangeMonth: () -> Unit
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
    var verifyMessage by remember { mutableStateOf<String?>(null) }
    var verifying by remember { mutableStateOf(false) }

    // Profile, month, reminder, export and Wrapped state.
    val currentMonth = remember { UserData.monthKey() }
    var nameInput by remember { mutableStateOf("") }
    var dobDay by remember { mutableStateOf("") }
    var dobMonth by remember { mutableStateOf("") }
    var dobYear by remember { mutableStateOf("") }
    var profileMessage by remember { mutableStateOf<String?>(null) }
    var profileOk by remember { mutableStateOf(false) }
    var savedName by remember { mutableStateOf("") }
    var savedDob by remember { mutableStateOf("") }
    var reminderOn by remember { mutableStateOf(false) }
    var reminderBusy by remember { mutableStateOf(false) }
    var chosenNow by remember { mutableStateOf<List<String>>(emptyList()) }
    var wrappedOpen by remember { mutableStateOf(false) }
    var exportBusy by remember { mutableStateOf(false) }
    var exportMessage by remember { mutableStateOf<String?>(null) }

    LaunchedEffect(Unit) {
        nameInput = UserData.name(context)
        val saved = UserData.dob(context)
        savedName = nameInput
        savedDob = saved
        val (d, m, y) = splitDob(saved)
        dobDay = d
        dobMonth = m
        dobYear = y
        reminderOn = UserData.reminderTime(context).isNotEmpty()
        chosenNow = UserData.chosenFor(context, currentMonth)
    }

    val currentUser = AuthRepo.currentUser()
    val adminNeedsVerify = UserData.isAdminEmail(accountEmail) && currentUser?.isEmailVerified == false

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
            text = if (firstRun) "Three steps to start." else "About & settings.",
            color = Paper,
            fontFamily = Display,
            fontSize = 31.sp,
            fontWeight = FontWeight.SemiBold,
            lineHeight = 32.sp
        )
        if (!firstRun) {
            Spacer(Modifier.height(6.dp))
            Text(
                text = "Everything about your account, habits and phone is here. Change it any time.",
                color = Muted,
                fontSize = 14.sp,
                lineHeight = 20.sp
            )
        }
        Spacer(Modifier.height(16.dp))

        if (firstRun) {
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
                explanation = "Keeps the shield running in the background and shows your reminders.",
                hint = "Allow notifications, then press Back.",
                buttonText = "Allow notifications",
                onClick = onAskNotifications
            )

            Spacer(Modifier.height(18.dp))
            Text(PRIVACY_TEXT, color = Muted, fontSize = 13.sp, lineHeight = 19.sp)
            Spacer(Modifier.height(4.dp))
            PolicyLinks()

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
        }

        // ----- This month's habits -----
        Spacer(Modifier.height(22.dp))
        HorizontalDivider(color = LineColor)
        Spacer(Modifier.height(14.dp))
        SectionTitle("YOUR MONTH")
        val allHabits = HabitRepo.all()
        val monthNames = chosenNow.mapNotNull { id -> allHabits.firstOrNull { it.id == id }?.title }
        Text(
            text = UserData.monthLabel(currentMonth),
            color = Paper,
            fontSize = 15.sp,
            fontWeight = FontWeight.SemiBold
        )
        Spacer(Modifier.height(3.dp))
        Text(
            text = if (monthNames.isEmpty()) "No habits picked for this month yet." else monthNames.joinToString(" · "),
            color = Muted,
            fontSize = 13.sp,
            lineHeight = 19.sp
        )
        Spacer(Modifier.height(6.dp))
        TextButton(
            onClick = onChangeMonth,
            contentPadding = PaddingValues(horizontal = 0.dp, vertical = 4.dp)
        ) {
            Text("Change this month's habits", color = Amber, fontSize = 14.sp, fontWeight = FontWeight.SemiBold)
        }

        // ----- Profile -----
        Spacer(Modifier.height(14.dp))
        HorizontalDivider(color = LineColor)
        Spacer(Modifier.height(14.dp))
        SectionTitle("YOUR DETAILS")
        OutlinedTextField(
            value = nameInput,
            onValueChange = { nameInput = it.take(40); profileMessage = null },
            label = { Text("Name") },
            singleLine = true,
            modifier = Modifier.fillMaxWidth()
        )
        Spacer(Modifier.height(10.dp))
        Text("Date of birth", color = Muted, fontSize = 12.sp, fontWeight = FontWeight.SemiBold)
        Spacer(Modifier.height(6.dp))
        DobFields(
            day = dobDay,
            month = dobMonth,
            year = dobYear,
            onDay = { dobDay = it; profileMessage = null },
            onMonth = { dobMonth = it; profileMessage = null },
            onYear = { dobYear = it; profileMessage = null }
        )
        Spacer(Modifier.height(4.dp))
        Text(
            text = "Your name and date of birth are saved with your account.",
            color = Faint,
            fontSize = 11.sp,
            lineHeight = 15.sp
        )
        profileMessage?.let {
            Spacer(Modifier.height(6.dp))
            Text(it, color = if (profileOk) WinGreen else Vermilion, fontSize = 13.sp)
        }
        Spacer(Modifier.height(8.dp))
        val joinedDob = joinDob(dobDay, dobMonth, dobYear)
        val anyDobTyped = dobDay.isNotEmpty() || dobMonth.isNotEmpty() || dobYear.isNotEmpty()
        val profileDirty = nameInput.trim() != savedName.trim() || joinedDob != savedDob || (anyDobTyped && joinedDob.isEmpty())
        Button(
            onClick = {
                val cleanName = nameInput.trim()
                if (cleanName.isEmpty()) {
                    profileMessage = "Type your name to save."
                    profileOk = false
                    return@Button
                }
                if (anyDobTyped && !UserData.validDob(joinedDob)) {
                    profileMessage = "Enter a real date of birth. For example: day 27, month 12, year 2010."
                    profileOk = false
                    return@Button
                }
                scope.launch {
                    UserData.setProfile(context, cleanName, joinedDob)
                    savedName = cleanName
                    savedDob = joinedDob
                    profileMessage = "Saved to your account."
                    profileOk = true
                }
            },
            enabled = profileDirty,
            modifier = Modifier.fillMaxWidth().height(48.dp),
            shape = RoundedCornerShape(8.dp)
        ) {
            Text("Save details", fontFamily = Display, fontSize = 17.sp, fontWeight = FontWeight.SemiBold)
        }

        // ----- Reminders -----
        Spacer(Modifier.height(16.dp))
        HorizontalDivider(color = LineColor)
        Spacer(Modifier.height(14.dp))
        SectionTitle("REMINDERS")
        Text(
            text = "Reminders run every 2 hours, from 8:00 to 22:00, on this phone. They are free and need no server.",
            color = Muted,
            fontSize = 13.sp,
            lineHeight = 18.sp
        )
        Spacer(Modifier.height(8.dp))
        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
            listOf(false to "Off", true to "On").forEach { (value, label) ->
                val on = reminderOn == value
                Box(
                    Modifier
                        .weight(1f)
                        .height(38.dp)
                        .clickable {
                            if (reminderBusy) return@clickable
                            reminderBusy = true
                            reminderOn = value
                            scope.launch {
                                UserData.setReminderTime(context, if (value) "08:00" else "")
                                reminderBusy = false
                            }
                        },
                    contentAlignment = Alignment.Center
                ) {
                    Surface(
                        color = if (on) Amber else PanelRaised,
                        shape = RoundedCornerShape(6.dp),
                        border = BorderStroke(1.dp, if (on) Amber else LineStrong),
                        modifier = Modifier.fillMaxSize()
                    ) {
                        Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                            Text(
                                text = label,
                                color = if (on) OnAmber else Paper,
                                fontFamily = Display,
                                fontSize = 16.sp,
                                fontWeight = FontWeight.SemiBold
                            )
                        }
                    }
                }
            }
        }
        Spacer(Modifier.height(4.dp))
        Text(
            text = if (reminderOn) "Reminders are on. Next one in 2 hours or less." else "Reminders are off.",
            color = Faint,
            fontSize = 11.sp
        )

        // ----- Wrapped -----
        Spacer(Modifier.height(16.dp))
        HorizontalDivider(color = LineColor)
        Spacer(Modifier.height(14.dp))
        SectionTitle("WRAPPED")
        Text(
            text = "Wrapped opens only at set times:\n" +
                "• Weekly: Saturday and Sunday.\n" +
                "• Monthly: the last 5 days of each month.\n" +
                "• Yearly: the last 5 days of December.",
            color = Muted,
            fontSize = 13.sp,
            lineHeight = 19.sp
        )
        Spacer(Modifier.height(8.dp))
        Button(
            onClick = { wrappedOpen = true },
            modifier = Modifier.fillMaxWidth().height(48.dp),
            shape = RoundedCornerShape(8.dp),
            colors = ButtonDefaults.buttonColors(containerColor = PanelRaised, contentColor = Amber)
        ) {
            Text("Open Wrapped", fontFamily = Display, fontSize = 16.sp, fontWeight = FontWeight.SemiBold)
        }

        // ----- Your data -----
        Spacer(Modifier.height(16.dp))
        HorizontalDivider(color = LineColor)
        Spacer(Modifier.height(14.dp))
        SectionTitle("YOUR DATA")
        Text(
            text = "Export everything saved about you as a JSON file.",
            color = Muted,
            fontSize = 13.sp,
            lineHeight = 18.sp
        )
        Spacer(Modifier.height(8.dp))
        Button(
            onClick = {
                if (exportBusy) return@Button
                exportBusy = true
                exportMessage = null
                scope.launch {
                    runCatching {
                        val json = UserData.exportJson(context)
                        val dir = File(context.cacheDir, "exports").apply { mkdirs() }
                        val file = File(dir, "lockitall-data.json")
                        file.writeText(json)
                        val uri = FileProvider.getUriForFile(context, "${context.packageName}.files", file)
                        val send = Intent(Intent.ACTION_SEND).apply {
                            type = "application/json"
                            putExtra(Intent.EXTRA_STREAM, uri)
                            putExtra(Intent.EXTRA_SUBJECT, "My LockItAll data")
                            addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
                        }
                        context.startActivity(Intent.createChooser(send, "Share your LockItAll data"))
                    }.onFailure { exportMessage = "Could not create the export file." }
                    exportBusy = false
                }
            },
            enabled = !exportBusy,
            modifier = Modifier.fillMaxWidth().height(48.dp),
            shape = RoundedCornerShape(8.dp),
            colors = ButtonDefaults.buttonColors(containerColor = PanelRaised, contentColor = Paper)
        ) {
            Text(if (exportBusy) "Preparing…" else "Export my data", fontFamily = Display, fontSize = 16.sp, fontWeight = FontWeight.SemiBold)
        }
        exportMessage?.let {
            Spacer(Modifier.height(6.dp))
            Text(it, color = Vermilion, fontSize = 13.sp)
        }

        // ----- Account -----
        Spacer(Modifier.height(22.dp))
        HorizontalDivider(color = LineColor)
        Spacer(Modifier.height(14.dp))

        SectionTitle("ACCOUNT")
        Spacer(Modifier.height(4.dp))
        Text(
            text = accountEmail.ifBlank { "Signed in" },
            color = Paper,
            fontSize = 14.sp
        )
        Spacer(Modifier.height(2.dp))
        Text(syncLabel, color = syncColor, fontSize = 12.sp, fontWeight = FontWeight.SemiBold)
        Spacer(Modifier.height(2.dp))
        if (adminNeedsVerify) {
            Spacer(Modifier.height(6.dp))
            Text(
                text = "This is the admin email. Verify your email to open the Admin tab.",
                color = Amber,
                fontSize = 12.sp,
                lineHeight = 17.sp
            )
            TextButton(
                onClick = {
                    if (verifying) return@TextButton
                    verifying = true
                    verifyMessage = null
                    scope.launch {
                        val err = AuthRepo.sendVerificationEmail()
                        verifying = false
                        verifyMessage = err ?: "Verification email sent. Open the link, sign out, then sign in again."
                    }
                },
                enabled = !verifying,
                contentPadding = PaddingValues(horizontal = 0.dp, vertical = 4.dp)
            ) {
                Text(if (verifying) "Sending…" else "Send verification email", color = Amber, fontSize = 13.sp, fontWeight = FontWeight.SemiBold)
            }
            verifyMessage?.let {
                Text(it, color = Muted, fontSize = 12.sp, lineHeight = 17.sp)
            }
        }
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
                        text = "Delete your account and all saved data (scrn points, screen time, block list, goals, profile, chosen habits, journal and gratitude words, habit history, usage events and Wrapped)? This cannot be undone.",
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

        // ----- Phone permissions and app info (About page) -----
        if (!firstRun) {
            Spacer(Modifier.height(22.dp))
            HorizontalDivider(color = LineColor)
            Spacer(Modifier.height(14.dp))
            SectionTitle("PHONE PERMISSIONS")
            Spacer(Modifier.height(6.dp))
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
                explanation = "Keeps the shield running in the background and shows your reminders.",
                hint = "Allow notifications, then press Back.",
                buttonText = "Allow notifications",
                onClick = onAskNotifications
            )

            Spacer(Modifier.height(8.dp))
            SectionTitle("ABOUT LOCKITALL")
            Spacer(Modifier.height(6.dp))
            Text(
                text = "LockItAll helps you spend less time in chosen apps. You earn scrn points with real-world habits and convert them to screen time. 10 scrn points = 1 minute.",
                color = Muted,
                fontSize = 13.sp,
                lineHeight = 19.sp
            )
            Spacer(Modifier.height(10.dp))
            Text(PRIVACY_TEXT, color = Muted, fontSize = 13.sp, lineHeight = 19.sp)
            Spacer(Modifier.height(4.dp))
            PolicyLinks()

            Spacer(Modifier.height(16.dp))
            Button(
                onClick = onContinue,
                modifier = Modifier.fillMaxWidth().height(54.dp),
                shape = RoundedCornerShape(8.dp)
            ) {
                Text(
                    text = "Back to the app",
                    fontFamily = Display,
                    fontSize = 19.sp,
                    fontWeight = FontWeight.SemiBold,
                    letterSpacing = 0.8.sp
                )
            }
        }
        Spacer(Modifier.height(16.dp))
    }

    if (wrappedOpen) {
        WrappedDialog(onDismiss = { wrappedOpen = false })
    }
}

@Composable
private fun PolicyLinks() {
    val context = LocalContext.current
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
}

@Composable
private fun SectionTitle(text: String) {
    Text(
        text = text,
        color = Amber,
        fontFamily = Display,
        fontWeight = FontWeight.SemiBold,
        fontSize = 13.sp,
        letterSpacing = 1.4.sp
    )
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
