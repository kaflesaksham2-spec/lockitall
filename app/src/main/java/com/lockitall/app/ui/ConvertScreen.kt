package com.lockitall.app.ui

import androidx.compose.foundation.BorderStroke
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
import androidx.compose.material3.Button
import androidx.compose.material3.Surface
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
    val cost = minutes * MinutesRepo.TOKENS_PER_MINUTE
    val canConvert = tokens >= cost

    Column(
        Modifier
            .fillMaxSize()
            .verticalScroll(rememberScrollState())
            .padding(horizontal = 16.dp, vertical = 12.dp)
    ) {
        Text(
            text = "CONVERT scrn points TO SCREEN TIME",
            color = Muted,
            fontSize = 11.sp,
            fontWeight = FontWeight.SemiBold,
            letterSpacing = 1.sp
        )
        Spacer(Modifier.height(6.dp))
        Text(
            text = "Turn your scrn points into screen time for blocked apps. 10 scrn points = 1 minute.",
            color = Paper,
            fontSize = 14.sp,
            lineHeight = 20.sp
        )
        Spacer(Modifier.height(14.dp))

        Surface(
            color = Panel,
            shape = RoundedCornerShape(12.dp),
            border = BorderStroke(1.dp, LineColor),
            modifier = Modifier.fillMaxWidth()
        ) {
            Column(Modifier.padding(18.dp)) {
                Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                    BalanceBlock("scrn points", tokens, Amber)
                    BalanceBlock("screen time", screenMinutes, WinGreen, "min")
                }
                Spacer(Modifier.height(16.dp))
                Text("CHOOSE MINUTES", color = Muted, fontSize = 11.sp, fontWeight = FontWeight.SemiBold, letterSpacing = 1.sp)
                Spacer(Modifier.height(8.dp))
                Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    CONVERT_OPTIONS.forEach { option ->
                        val on = option == minutes
                        Box(
                            Modifier
                                .weight(1f)
                                .height(40.dp)
                                .clip(RoundedCornerShape(6.dp))
                                .background(if (on) Amber else PanelRaised)
                                .border(1.dp, if (on) Amber else LineStrong, RoundedCornerShape(6.dp))
                                .clickable { minutes = option; message = null },
                            contentAlignment = Alignment.Center
                        ) {
                            Text(
                                text = "${option}m",
                                color = if (on) OnAmber else Paper,
                                fontFamily = Display,
                                fontSize = 17.sp,
                                fontWeight = FontWeight.SemiBold
                            )
                        }
                    }
                }
                Spacer(Modifier.height(14.dp))
                Text(
                    text = "Cost: $cost scrn points  →  $minutes minute${if (minutes == 1) "" else "s"} of screen time",
                    color = Paper,
                    fontSize = 14.sp,
                    fontWeight = FontWeight.SemiBold
                )
                Spacer(Modifier.height(14.dp))
                Button(
                    onClick = {
                        message = if (MinutesRepo.convertToScreenTime(minutes)) {
                            "Converted $cost scrn points to $minutes minute${if (minutes == 1) "" else "s"} of screen time."
                        } else {
                            "Not enough scrn points."
                        }
                    },
                    enabled = canConvert,
                    modifier = Modifier.fillMaxWidth().height(54.dp),
                    shape = RoundedCornerShape(8.dp)
                ) {
                    Text(
                        text = "Convert to $minutes min",
                        fontFamily = Display,
                        fontSize = 19.sp,
                        fontWeight = FontWeight.SemiBold
                    )
                }
                if (!canConvert) {
                    Spacer(Modifier.height(8.dp))
                    Text(
                        text = "You need $cost scrn points. Earn more in Habits or Arcade.",
                        color = Vermilion,
                        fontSize = 13.sp,
                        fontWeight = FontWeight.Medium
                    )
                }
                message?.let {
                    Spacer(Modifier.height(8.dp))
                    Text(it, color = WinGreen, fontSize = 13.sp, fontWeight = FontWeight.Medium)
                }
            }
        }
        Spacer(Modifier.height(12.dp))
        Text(
            text = "Screen time is spent only while a blocked app is open. It pauses when you leave that app or turn off the screen.",
            color = Faint,
            fontSize = 11.sp,
            lineHeight = 16.sp,
            textAlign = TextAlign.Start
        )
        Spacer(Modifier.height(8.dp))
    }
}

@Composable
private fun BalanceBlock(
    label: String,
    value: Int,
    color: androidx.compose.ui.graphics.Color,
    suffix: String = ""
) {
    Column(horizontalAlignment = Alignment.Start) {
        Text(
            text = "$value${if (suffix.isEmpty()) "" else " $suffix"}",
            color = color,
            fontFamily = Display,
            fontSize = 34.sp,
            fontWeight = FontWeight.Bold,
            lineHeight = 34.sp
        )
        Text(label, color = Muted, fontSize = 12.sp, fontWeight = FontWeight.SemiBold)
    }
}
