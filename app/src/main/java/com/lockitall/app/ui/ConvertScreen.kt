package com.lockitall.app.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.lockitall.app.data.MinutesRepo

private val CONVERT_OPTIONS = listOf(1, 5, 10, 15, 30)

@Composable
fun ConvertScreen(tokens: Int, screenMinutes: Int) {
    var minutes by remember { mutableIntStateOf(5) }
    var message by remember { mutableStateOf<String?>(null) }
    val cost = MinutesRepo.bundleCost(minutes)
    val isBundle = minutes == 5
    val canConvert = tokens >= cost

    Column(
        Modifier
            .fillMaxSize()
            .verticalScroll(rememberScrollState())
            .padding(horizontal = 16.dp, vertical = 12.dp)
    ) {
        Text(
            text = "CONVERT",
            color = Muted,
            fontSize = 11.sp,
            fontWeight = FontWeight.Bold,
            letterSpacing = 1.sp
        )
        Spacer(Modifier.height(2.dp))
        Text(
            text = "Turn points into time.",
            color = Paper,
            fontFamily = Display,
            fontSize = 29.sp,
            fontWeight = FontWeight.Bold,
            lineHeight = 30.sp
        )
        Spacer(Modifier.height(4.dp))
        Text(
            text = "Turn your scrn points into screen time for blocked apps. 10 scrn points = 1 minute, or 5 minutes for 45 scrn points.",
            color = Muted,
            fontSize = 14.sp,
            lineHeight = 20.sp
        )
        Spacer(Modifier.height(14.dp))

        DuoCard {
            Column(Modifier.padding(18.dp)) {
                Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                    StatTile(Modifier.weight(1f), "scrn points", tokens.toString(), Amber, AmberWash)
                    StatTile(Modifier.weight(1f), "screen time", "$screenMinutes min", Blue, BlueWash)
                }
                Spacer(Modifier.height(18.dp))
                Text(
                    text = "CHOOSE MINUTES",
                    color = Muted,
                    fontSize = 11.sp,
                    fontWeight = FontWeight.Bold,
                    letterSpacing = 1.sp
                )
                Spacer(Modifier.height(8.dp))
                Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    CONVERT_OPTIONS.forEach { option ->
                        MinuteTile(
                            option = option,
                            selected = option == minutes,
                            modifier = Modifier.weight(1f),
                            onClick = { minutes = option; message = null }
                        )
                    }
                }
                Spacer(Modifier.height(16.dp))
                Text(
                    text = if (isBundle) "Bundle: $cost scrn points (save 5)  →  5 minutes of screen time"
                    else "Cost: $cost scrn points  →  $minutes minute${if (minutes == 1) "" else "s"} of screen time",
                    color = Paper,
                    fontSize = 14.sp,
                    fontWeight = FontWeight.SemiBold
                )
                if (isBundle) {
                    Spacer(Modifier.height(2.dp))
                    Text(
                        text = "Pick 5m for the bundle: 45 scrn points instead of 50.",
                        color = WinGreen,
                        fontSize = 12.sp,
                        fontWeight = FontWeight.SemiBold
                    )
                }
                Spacer(Modifier.height(14.dp))
                ChunkyButton(
                    text = "Convert to $minutes min",
                    onClick = {
                        message = if (MinutesRepo.convertToScreenTime(minutes)) {
                            "Converted $cost scrn points to $minutes minute${if (minutes == 1) "" else "s"} of screen time."
                        } else {
                            "Not enough scrn points."
                        }
                    },
                    enabled = canConvert,
                    modifier = Modifier.fillMaxWidth()
                )
                if (!canConvert) {
                    Spacer(Modifier.height(10.dp))
                    Text(
                        text = "You need $cost scrn points. Earn more in Habits or Arcade.",
                        color = Vermilion,
                        fontSize = 13.sp,
                        fontWeight = FontWeight.SemiBold
                    )
                }
                message?.let {
                    Spacer(Modifier.height(10.dp))
                    Text(
                        text = it,
                        color = WinGreen,
                        fontSize = 13.sp,
                        fontWeight = FontWeight.Bold
                    )
                }
            }
        }
        Spacer(Modifier.height(12.dp))
        Text(
            text = "Screen time is spent only while a blocked app is open. It pauses when you leave that app or turn off the screen.",
            color = Faint,
            fontSize = 12.sp,
            lineHeight = 17.sp,
            textAlign = TextAlign.Start
        )
        Spacer(Modifier.height(8.dp))
    }
}

/** Big number tile: light wash fill with a bold coloured figure. */
@Composable
private fun StatTile(
    modifier: Modifier = Modifier,
    label: String,
    value: String,
    color: Color,
    wash: Color
) {
    Column(
        modifier
            .clip(RoundedCornerShape(14.dp))
            .background(wash)
            .padding(horizontal = 12.dp, vertical = 10.dp)
    ) {
        Text(
            text = value,
            color = color,
            fontFamily = Display,
            fontWeight = FontWeight.Bold,
            fontSize = 31.sp,
            lineHeight = 32.sp,
            maxLines = 1
        )
        Text(label, color = Paper, fontSize = 12.sp, fontWeight = FontWeight.SemiBold)
    }
}

/** Answer-card style option with a 3D lip. Selected turns light blue. */
@Composable
private fun MinuteTile(
    option: Int,
    selected: Boolean,
    modifier: Modifier = Modifier,
    onClick: () -> Unit
) {
    val face = if (selected) BlueWash else Panel
    val edge = if (selected) Blue else LineColor
    val lip = if (selected) BlueLip else LineColor
    val textColor = if (selected) Blue else Paper
    Box(
        modifier = modifier
            .height(54.dp)
            .clip(RoundedCornerShape(14.dp))
            .background(lip)
            .clickable(onClick = onClick)
    ) {
        Box(
            Modifier
                .fillMaxWidth()
                .height(51.dp)
                .clip(RoundedCornerShape(14.dp))
                .background(face)
                .border(2.dp, edge, RoundedCornerShape(14.dp)),
            contentAlignment = Alignment.Center
        ) {
            Text(
                text = "${option}m",
                color = textColor,
                fontFamily = Display,
                fontSize = 18.sp,
                fontWeight = FontWeight.Bold
            )
        }
    }
}
