package com.lockitall.app.ui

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
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.lockitall.app.R

/** First screen after sign-in: the user agrees to what LockItAll saves before any data is stored. */
@Composable
fun ConsentScreen(
    email: String,
    onAgree: () -> Unit,
    onSignOut: () -> Unit
) {
    val context = LocalContext.current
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
                painter = painterResource(R.drawable.ic_mascot_happy),
                contentDescription = "Loki the Lock, the LockItAll mascot",
                modifier = Modifier.size(44.dp)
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
            text = "Before you start.",
            color = Paper,
            fontFamily = Display,
            fontSize = 31.sp,
            fontWeight = FontWeight.SemiBold,
            lineHeight = 32.sp
        )
        Spacer(Modifier.height(8.dp))
        Text(
            text = "LockItAll saves your progress and activity so your habits follow you to a new phone. Please read what is saved.",
            color = Muted,
            fontSize = 14.sp,
            lineHeight = 20.sp
        )
        Spacer(Modifier.height(16.dp))
        ConsentItem("Account", "Your email, name and date of birth.")
        ConsentItem("Progress", "Your scrn points, screen time, block list, 13+ setting, goals and the habits you pick each month.")
        ConsentItem("Words", "Your journal and gratitude words, saved to your account.")
        ConsentItem("Activity", "Your habit history, goals and onboarding times. The admin can see habit totals, points and streaks, but not your tab history or app-open counts.")
        ConsentItem("Wrapped", "Weekly, monthly and yearly stories built from your saved habit data. App names and late-night use stay on this phone and are never uploaded.")
        ConsentItem("Reminder", "Reminders every 2 hours from 8:00 to 22:00, plus two streak nudges a day. Loki picks the wording and tone on this phone only. Reminders stay on while you are signed in.")
        ConsentItem("Phone", "Your phone model, Android version, app version and last open time, so the admin can count installs and active phones.")
        ConsentItem("Crash reports", "Crash data helps fix bugs. It is collected only after you agree.")
        Spacer(Modifier.height(10.dp))
        Text(
            text = "Who can see it: only you and the app's admin (kaflesaksham2@gmail.com). That is the only admin account. The admin cannot read your journal and gratitude words, tab history or app opens. Proof photos are sent to Groq's API for the AI check and are not kept. No ads. You can export or delete all your data on the About page. Deleting your account removes local data, cloud data, backup and the account.",
            color = Muted,
            fontSize = 13.sp,
            lineHeight = 19.sp
        )
        Spacer(Modifier.height(8.dp))
        Row {
            Text(
                text = "Privacy Policy",
                color = Amber,
                fontSize = 13.sp,
                modifier = Modifier
                    .clickable { openUrl(context, "https://lockitall.web.app/privacy") }
                    .padding(vertical = 6.dp)
            )
            Text("  ·  ", color = Faint, fontSize = 13.sp, modifier = Modifier.padding(vertical = 6.dp))
            Text(
                text = "Terms",
                color = Amber,
                fontSize = 13.sp,
                modifier = Modifier
                    .clickable { openUrl(context, "https://lockitall.web.app/terms") }
                    .padding(vertical = 6.dp)
            )
        }
        Spacer(Modifier.height(14.dp))
        Button(
            onClick = onAgree,
            modifier = Modifier.fillMaxWidth().height(54.dp),
            shape = RoundedCornerShape(8.dp)
        ) {
            Text(
                text = "I agree · Continue",
                fontFamily = Display,
                fontSize = 19.sp,
                fontWeight = FontWeight.SemiBold,
                letterSpacing = 0.8.sp
            )
        }
        Spacer(Modifier.height(6.dp))
        Text(
            text = email,
            color = Faint,
            fontSize = 12.sp,
            textAlign = TextAlign.Center,
            modifier = Modifier.fillMaxWidth()
        )
        TextButton(
            onClick = onSignOut,
            contentPadding = PaddingValues(horizontal = 0.dp, vertical = 4.dp),
            colors = ButtonDefaults.textButtonColors(contentColor = Muted),
            modifier = Modifier.fillMaxWidth()
        ) {
            Text("Sign out", fontSize = 14.sp, fontWeight = FontWeight.SemiBold)
        }
        Spacer(Modifier.height(12.dp))
    }
}

@Composable
private fun ConsentItem(title: String, body: String) {
    Row(Modifier.fillMaxWidth().padding(vertical = 7.dp)) {
        Text(
            text = title.uppercase(),
            color = Amber,
            fontFamily = Display,
            fontSize = 17.sp,
            fontWeight = FontWeight.SemiBold,
            letterSpacing = 0.8.sp,
            modifier = Modifier.width(92.dp)
        )
        Text(body, color = Paper, fontSize = 13.sp, lineHeight = 19.sp, modifier = Modifier.weight(1f))
    }
}
