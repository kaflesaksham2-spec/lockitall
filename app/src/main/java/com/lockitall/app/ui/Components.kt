package com.lockitall.app.ui

import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.tween
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsPressedAsState
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.TextUnit
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp

const val PRIVACY_TEXT =
    "LockItAll saves your account email, name, date of birth, onboarding goal and times, scrn points, screen time, block list, 13+ setting, goals, monthly habits, habit history, reminders, Wrapped, and journal and gratitude words. It also saves your phone model, Android version, app version and last open time to count installs. Proof photos are checked on your phone for blur or darkness first, then sent through our proxy to an AI provider (Google Gemini, Groq, Cerebras or OpenRouter, whichever answers); the on-phone check is the offline fallback, and photos are not kept. If you join a study group, your name and weekly active-day count are saved in that group and can be read by its members. Your points ledger and photo-check counts stay on your phone only. Only you and the admin (kaflesaksham2@gmail.com) can read your saved data. The admin can see your name, date of birth, points, streaks and habit totals, but not your journal, gratitude words, tab history or app opens. The admin cannot change your data. Wrapped app names and late-night use stay on this phone and are never uploaded. Reminders run every 2 hours from 8:00 to 22:00 and stay on while you are signed in. You can export or delete your data on the About page. Deleting your account removes local data, cloud data, backup and the account."

/**
 * Chunky 3D button, Duolingo style: a bright face over a darker lip.
 * Pressing it sinks the face onto the lip, so every tap feels real.
 */
@Composable
fun ChunkyButton(
    text: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    enabled: Boolean = true,
    face: Color = Amber,
    lip: Color = AmberLip,
    content: Color = OnAmber,
    height: Dp = 54.dp,
    fontSize: TextUnit = 19.sp
) {
    val interaction = remember { MutableInteractionSource() }
    val pressed by interaction.collectIsPressedAsState()
    val sink = if (pressed && enabled) 4.dp else 0.dp
    Box(
        modifier = modifier
            .height(height)
            .clip(RoundedCornerShape(16.dp))
            .background(if (enabled) lip else LineColor)
            .clickable(
                interactionSource = interaction,
                indication = null,
                enabled = enabled,
                onClick = onClick
            )
    ) {
        Box(
            Modifier
                .fillMaxWidth()
                .fillMaxHeight()
                .padding(bottom = 4.dp)
                .offset(y = sink)
                .clip(RoundedCornerShape(16.dp))
                .background(if (enabled) face else PanelRaised),
            contentAlignment = Alignment.Center
        ) {
            Text(
                text = text,
                color = if (enabled) content else Faint,
                fontFamily = Display,
                fontWeight = FontWeight.Bold,
                fontSize = fontSize,
                letterSpacing = 0.7.sp,
                maxLines = 1,
                modifier = Modifier.padding(horizontal = 10.dp)
            )
        }
    }
}

/** Soft 16dp card with a 2dp border and a 4dp bottom lip, like Duolingo cards. */
@Composable
fun DuoCard(
    modifier: Modifier = Modifier,
    color: Color = Panel,
    border: Color = LineColor,
    lip: Color = border,
    content: @Composable () -> Unit
) {
    Box(
        modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(16.dp))
            .background(lip)
    ) {
        Surface(
            color = color,
            shape = RoundedCornerShape(16.dp),
            border = BorderStroke(2.dp, border),
            modifier = Modifier.fillMaxWidth().padding(bottom = 4.dp)
        ) { content() }
    }
}

/** Rounded pill progress bar with a bright fill and a small top shine. */
@Composable
fun ProgressPill(
    progress: Float,
    modifier: Modifier = Modifier,
    fill: Color = Amber,
    track: Color = LineColor,
    height: Dp = 14.dp
) {
    val safe = progress.coerceIn(0f, 1f)
    Box(
        modifier
            .fillMaxWidth()
            .height(height)
            .clip(RoundedCornerShape(50))
            .background(track)
    ) {
        if (safe > 0f) {
            Box(
                Modifier
                    .fillMaxWidth(safe)
                    .fillMaxHeight()
                    .clip(RoundedCornerShape(50))
                    .background(fill)
            )
        }
    }
}

/** The scrn points balance shown in the top bar: a chunky stat pill. */
@Composable
fun BalanceChip(tokens: Int, screenMinutes: Int, modifier: Modifier = Modifier) {
    Surface(
        modifier = modifier,
        shape = RoundedCornerShape(14.dp),
        color = Panel,
        border = BorderStroke(2.dp, LineColor)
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
                fontSize = 22.sp,
                lineHeight = 22.sp
            )
            Spacer(Modifier.width(6.dp))
            Column {
                Text(
                    text = "scrn points",
                    color = Muted,
                    fontSize = 10.sp,
                    fontWeight = FontWeight.SemiBold,
                    letterSpacing = 0.4.sp,
                    lineHeight = 11.sp
                )
                Text(
                    text = "${screenMinutes} MIN",
                    color = Blue,
                    fontSize = 10.sp,
                    fontWeight = FontWeight.Bold,
                    letterSpacing = 0.4.sp,
                    lineHeight = 11.sp
                )
            }
        }
    }
}

/** Small filled pill tag for facts like "Photo" or "+20 scrn points". */
@Composable
fun Tag(text: String, color: Color, modifier: Modifier = Modifier) {
    Surface(
        modifier = modifier,
        shape = RoundedCornerShape(50),
        color = color.copy(alpha = 0.14f),
        border = BorderStroke(2.dp, color.copy(alpha = 0.55f))
    ) {
        Text(
            text = text,
            color = color,
            fontSize = 11.sp,
            fontWeight = FontWeight.Bold,
            letterSpacing = 0.4.sp,
            maxLines = 1,
            modifier = Modifier.padding(horizontal = 9.dp, vertical = 3.dp)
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
    accent: Color = if (won) WinGreen else Vermilion,
    secondaryText: String? = null,
    onSecondary: (() -> Unit)? = null
) {
    val appear = remember { Animatable(0f) }
    LaunchedEffect(Unit) {
        appear.animateTo(1f, tween(durationMillis = 180))
    }
    val wash = if (won) AmberWash else VermilionWash
    val lip = if (won) AmberLip else VermilionLip

    Box(
        modifier = modifier
            .fillMaxWidth()
            .graphicsLayer {
                alpha = appear.value
                translationY = (1f - appear.value) * 14f
            }
            .clip(RoundedCornerShape(18.dp))
            .background(lip)
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(bottom = 5.dp)
                .clip(RoundedCornerShape(18.dp))
                .background(Panel)
                .border(2.dp, accent.copy(alpha = 0.65f), RoundedCornerShape(18.dp))
                .padding(22.dp),
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            Surface(
                shape = RoundedCornerShape(50),
                color = wash
            ) {
                Text(
                    text = headline,
                    color = accent,
                    fontFamily = Display,
                    fontSize = 34.sp,
                    fontWeight = FontWeight.Bold,
                    letterSpacing = 1.sp,
                    lineHeight = 34.sp,
                    textAlign = TextAlign.Center,
                    modifier = Modifier.padding(horizontal = 18.dp, vertical = 8.dp)
                )
            }
            Spacer(Modifier.height(14.dp))
            Text(
                text = title,
                color = Paper,
                fontSize = 18.sp,
                fontWeight = FontWeight.Bold,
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
            ChunkyButton(
                text = buttonText,
                onClick = onButton,
                modifier = Modifier.fillMaxWidth(),
                face = if (won) Amber else Vermilion,
                lip = lip
            )
            if (secondaryText != null && onSecondary != null) {
                Spacer(Modifier.height(10.dp))
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(50.dp)
                        .clip(RoundedCornerShape(16.dp))
                        .background(Panel)
                        .border(2.dp, LineColor, RoundedCornerShape(16.dp))
                        .clickable(onClick = onSecondary),
                    contentAlignment = Alignment.Center
                ) {
                    Text(
                        text = secondaryText,
                        color = Blue,
                        fontFamily = Display,
                        fontSize = 17.sp,
                        fontWeight = FontWeight.Bold,
                        letterSpacing = 0.6.sp
                    )
                }
            }
        }
    }
}
