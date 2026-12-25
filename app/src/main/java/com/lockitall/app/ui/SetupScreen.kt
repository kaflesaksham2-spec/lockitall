package com.lockitall.app.ui

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Column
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
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.lockitall.app.R

@Composable
fun SetupScreen(
    hasUsage: Boolean,
    hasOverlay: Boolean,
    hasNotif: Boolean,
    onOpenUsage: () -> Unit,
    onOpenOverlay: () -> Unit,
    onAskNotifications: () -> Unit,
    onContinue: () -> Unit
) {
    val ready = hasUsage && hasOverlay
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
        Spacer(Modifier.height(18.dp))
        Text(
            text = "Lock the apps that steal your time. Win your minutes in the arcade.",
            color = Paper,
            fontFamily = Display,
            fontSize = 31.sp,
            fontWeight = FontWeight.SemiBold,
            lineHeight = 32.sp
        )
        Spacer(Modifier.height(10.dp))
        Text(
            text = "Three quick steps. Each button opens the right Android settings screen for you.",
            color = Muted,
            fontSize = 14.sp,
            lineHeight = 20.sp
        )
        Spacer(Modifier.height(22.dp))

        HorizontalDivider(color = LineColor)
        SetupStep(
            number = "01",
            title = "Usage access",
            done = hasUsage,
            status = if (hasUsage) "Done" else "Needed",
            explanation = "Lets LockItAll see which app is open, so it knows when you open a blocked app. It cannot read your messages or see what you type.",
            hint = "In the list, tap LockItAll, turn on \"Permit usage access\", then press Back.",
            buttonText = "Open Usage Access settings",
            onClick = onOpenUsage
        )
        SetupStep(
            number = "02",
            title = "Display over other apps",
            done = hasOverlay,
            status = if (hasOverlay) "Done" else "Needed",
            explanation = "Lets LockItAll show the shield on top of a blocked app when you have 0 minutes.",
            hint = "Turn on \"Allow display over other apps\" for LockItAll, then press Back.",
            buttonText = "Open Display settings",
            onClick = onOpenOverlay
        )
        SetupStep(
            number = "03",
            title = "Notifications (optional)",
            done = hasNotif,
            status = if (hasNotif) "On" else "Optional",
            explanation = "Shows a small ongoing notice while LockItAll protects your apps, so Android keeps the shield running.",
            hint = "Allow LockItAll to send notifications, then press Back.",
            buttonText = "Allow notifications",
            onClick = onAskNotifications
        )

        Spacer(Modifier.height(20.dp))
        Surface(
            color = Panel,
            shape = RoundedCornerShape(8.dp),
            border = BorderStroke(1.dp, LineColor),
            modifier = Modifier.fillMaxWidth()
        ) {
            Column(Modifier.padding(14.dp)) {
                Text(
                    text = "YOUR PRIVACY",
                    color = Amber,
                    fontFamily = Display,
                    fontWeight = FontWeight.SemiBold,
                    fontSize = 13.sp,
                    letterSpacing = 1.4.sp
                )
                Spacer(Modifier.height(6.dp))
                Text(PRIVACY_TEXT, color = Muted, fontSize = 13.sp, lineHeight = 19.sp)
            }
        }

        Spacer(Modifier.height(20.dp))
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
        Spacer(Modifier.height(12.dp))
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
    Column(Modifier.fillMaxWidth().padding(vertical = 18.dp)) {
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
                Spacer(Modifier.height(6.dp))
                Text(explanation, color = Muted, fontSize = 14.sp, lineHeight = 20.sp)
            }
        }
        Spacer(Modifier.height(10.dp))
        Column(Modifier.padding(start = 42.dp)) {
            if (!done) {
                Surface(
                    color = Panel,
                    shape = RoundedCornerShape(8.dp),
                    border = BorderStroke(1.dp, LineColor),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Text(
                        text = "After the screen opens: $hint",
                        color = Paper,
                        fontSize = 13.sp,
                        lineHeight = 18.sp,
                        modifier = Modifier.padding(12.dp)
                    )
                }
                Spacer(Modifier.height(12.dp))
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
                        text = if (title.startsWith("Notifications")) "On (optional) — nothing else to do here." else "Done — nothing else to do here.",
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
