package com.lockitall.app.ui

import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.tween
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp

const val PRIVACY_TEXT =
    "LockItAll saves your account email, name, date of birth, scrn points, screen time, block list, 13+ setting, goals, monthly habits, habit history, usage events, Wrapped, and journal and gratitude words. It also saves your phone model, Android version, app version and last open time to count installs. Proof photos are sent to Groq's API for the first AI check; the check on your phone is the offline fallback, and photos are not kept. Only you and the admin (kaflesaksham2@gmail.com) can read your saved data. The admin cannot read your journal and gratitude words, and cannot change your data. The step count stays on this phone. It does not read your messages or see what you type."

/** The scrn points balance shown in the top bar: a small counter tab, like on a cabinet. */
@Composable
fun BalanceChip(tokens: Int, screenMinutes: Int, modifier: Modifier = Modifier) {
    Surface(
        modifier = modifier,
        shape = RoundedCornerShape(6.dp),
        color = PanelRaised,
        border = BorderStroke(1.dp, LineColor)
    ) {
        Row(
            modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Text(
                text = tokens.toString(),
                color = Amber,
                fontFamily = Display,
                fontWeight = FontWeight.Bold,
                fontSize = 19.sp,
                lineHeight = 19.sp
            )
            Spacer(Modifier.width(5.dp))
            Column {
                Text(
                    text = "scrn points",
                    color = Muted,
                    fontSize = 10.sp,
                    fontWeight = FontWeight.SemiBold,
                    letterSpacing = 0.8.sp,
                    lineHeight = 11.sp
                )
                Text(
                    text = "${screenMinutes} MIN",
                    color = Faint,
                    fontSize = 9.sp,
                    fontWeight = FontWeight.SemiBold,
                    letterSpacing = 0.6.sp,
                    lineHeight = 10.sp
                )
            }
        }
    }
}

/** Small outlined tag for facts like "45% win chance". Never a pill, never glowing. */
@Composable
fun Tag(text: String, color: Color, modifier: Modifier = Modifier) {
    Surface(
        modifier = modifier,
        shape = RoundedCornerShape(4.dp),
        color = Color.Transparent,
        border = BorderStroke(1.dp, color.copy(alpha = 0.5f))
    ) {
        Text(
            text = text,
            color = color,
            fontSize = 11.sp,
            fontWeight = FontWeight.SemiBold,
            letterSpacing = 0.5.sp,
            maxLines = 1,
            modifier = Modifier.padding(horizontal = 7.dp, vertical = 3.dp)
        )
    }
}

/**
 * Win / lose panel. It fades and rises in quickly, so the change of state is
 * clear without bouncing or shaking.
 */
@Composable
fun ResultPanel(
    won: Boolean,
    headline: String,
    title: String,
    detail: String,
    buttonText: String,
    onButton: () -> Unit,
    modifier: Modifier = Modifier,
    accent: Color = if (won) WinGreen else Vermilion
) {
    val appear = remember { Animatable(0f) }
    LaunchedEffect(Unit) {
        appear.animateTo(1f, tween(durationMillis = 180))
    }

    Column(
        modifier = modifier
            .fillMaxWidth()
            .graphicsLayer {
                alpha = appear.value
                translationY = (1f - appear.value) * 14f
            }
            .clip(RoundedCornerShape(12.dp))
            .background(Panel)
            .border(1.dp, accent.copy(alpha = 0.7f), RoundedCornerShape(12.dp))
            .padding(22.dp),
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
        Text(
            text = headline,
            color = accent,
            fontFamily = Display,
            fontSize = 36.sp,
            fontWeight = FontWeight.Bold,
            letterSpacing = 1.sp,
            lineHeight = 36.sp,
            textAlign = TextAlign.Center
        )
        Spacer(Modifier.height(10.dp))
        Text(
            text = title,
            color = Paper,
            fontSize = 18.sp,
            fontWeight = FontWeight.SemiBold,
            textAlign = TextAlign.Center
        )
        Spacer(Modifier.height(6.dp))
        Text(
            text = detail,
            color = Muted,
            fontSize = 14.sp,
            textAlign = TextAlign.Center,
            lineHeight = 20.sp
        )
        Spacer(Modifier.height(20.dp))
        Button(
            onClick = onButton,
            modifier = Modifier.fillMaxWidth().height(54.dp),
            shape = RoundedCornerShape(8.dp),
            colors = ButtonDefaults.buttonColors(containerColor = accent, contentColor = Ink)
        ) {
            Text(
                text = buttonText,
                fontFamily = Display,
                fontSize = 19.sp,
                fontWeight = FontWeight.SemiBold,
                letterSpacing = 0.8.sp
            )
        }
    }
}
