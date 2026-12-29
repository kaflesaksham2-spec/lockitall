package com.lockitall.app.ui

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.SwitchDefaults
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.runtime.withFrameNanos
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.TextUnit
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.lockitall.app.data.MinutesRepo
import com.lockitall.app.loki.LokiEvent
import com.lockitall.app.loki.LokiReactor
import java.util.Locale
import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.roundToInt
import kotlin.random.Random
import kotlinx.coroutines.launch

// ---------------------------------------------------------------------------
// Arcade shell: three tabs
// ---------------------------------------------------------------------------

private val ARCADE_TABS = listOf("Minigames", "Skill", "Chance")

@Composable
fun ArcadeScreen(
    tokens: Int,
    selectedTab: Int,
    onTabSelected: (Int) -> Unit,
    age13: Boolean,
    onAgeChange: (Boolean) -> Unit
) {
    Column(Modifier.fillMaxSize()) {
        Row(Modifier.fillMaxWidth().padding(horizontal = 6.dp)) {
            ARCADE_TABS.forEachIndexed { index, title ->
                val on = selectedTab == index
                Column(
                    modifier = Modifier
                        .weight(1f)
                        .selectable(selected = on, role = Role.Tab) { onTabSelected(index) },
                    horizontalAlignment = Alignment.CenterHorizontally
                ) {
                    Spacer(Modifier.height(12.dp))
                    Text(
                        text = title.uppercase(),
                        color = if (on) Amber else Muted,
                        fontFamily = Display,
                        fontSize = 17.sp,
                        fontWeight = if (on) FontWeight.Bold else FontWeight.SemiBold,
                        letterSpacing = 1.2.sp,
                        lineHeight = 18.sp
                    )
                    Spacer(Modifier.height(10.dp))
                    Box(
                        Modifier
                            .fillMaxWidth()
                            .height(2.dp)
                            .background(if (on) Amber else Color.Transparent)
                    )
                }
            }
        }
        HorizontalDivider(color = LineColor, thickness = 2.dp)

        when (selectedTab) {
            1 -> Column(Modifier.fillMaxSize().padding(horizontal = 16.dp, vertical = 12.dp)) {
                Text(
                    text = "SKILL CHALLENGE · WIN +10 scrn points (1 MIN)",
                    color = Muted,
                    fontSize = 11.sp,
                    fontWeight = FontWeight.SemiBold,
                    letterSpacing = 1.sp
                )
                Spacer(Modifier.height(10.dp))
                StopBarGame(
                    modifier = Modifier.weight(1f).fillMaxWidth(),
                    onEarn = { MinutesRepo.addTokens(it, "Stop the Bar") }
                )
            }
            2 -> ChanceTab(tokens = tokens, age13 = age13, onAgeChange = onAgeChange)
            else -> Column(Modifier.fillMaxSize().padding(horizontal = 16.dp, vertical = 12.dp)) {
                Text(
                    text = "ARCADE MINIGAME · WIN +10 scrn points (1 MIN)",
                    color = Muted,
                    fontSize = 11.sp,
                    fontWeight = FontWeight.SemiBold,
                    letterSpacing = 1.sp
                )
                Spacer(Modifier.height(10.dp))
                TargetTapGame(
                    modifier = Modifier.weight(1f).fillMaxWidth(),
                    onEarn = { MinutesRepo.addTokens(it, "Target Tap") }
                )
            }
        }
    }
}

@Composable
private fun GameIntro(
    number: String,
    title: String,
    rules: String,
    reward: String,
    onStart: () -> Unit
) {
    Column(
        modifier = Modifier.fillMaxSize().padding(horizontal = 24.dp),
        verticalArrangement = Arrangement.Center,
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
        Text(
            text = number,
            color = Faint,
            fontFamily = Display,
            fontWeight = FontWeight.SemiBold,
            fontSize = 15.sp,
            letterSpacing = 2.sp
        )
        Spacer(Modifier.height(8.dp))
        Text(
            text = title,
            color = Paper,
            fontFamily = Display,
            fontSize = 36.sp,
            fontWeight = FontWeight.Bold,
            letterSpacing = 1.sp,
            lineHeight = 36.sp,
            textAlign = TextAlign.Center
        )
        Spacer(Modifier.height(12.dp))
        Text(
            text = rules,
            color = Muted,
            fontSize = 15.sp,
            textAlign = TextAlign.Center,
            lineHeight = 22.sp
        )
        Spacer(Modifier.height(14.dp))
        Text(
            text = reward,
            color = WinGreen,
            fontSize = 13.sp,
            fontWeight = FontWeight.SemiBold,
            letterSpacing = 0.4.sp,
            textAlign = TextAlign.Center
        )
        Spacer(Modifier.height(26.dp))
        Button(
            onClick = onStart,
            modifier = Modifier.fillMaxWidth().height(56.dp),
            shape = RoundedCornerShape(8.dp)
        ) {
            Text(
                text = "Start",
                fontFamily = Display,
                fontSize = 20.sp,
                fontWeight = FontWeight.SemiBold,
                letterSpacing = 1.sp
            )
        }
    }
}

// ---------------------------------------------------------------------------
// TAB 1: Target Tap (reflex, +10 minutes)
// ---------------------------------------------------------------------------

private const val TAP_TARGETS = 12
private const val TAP_GAME_MS = 9_000L
private const val TAP_REWARD = 10

private enum class TapPhase { IDLE, PLAYING, WON, LOST }

@Composable
fun TargetTapGame(modifier: Modifier = Modifier, onEarn: (Int) -> Unit) {
    var phase by remember { mutableStateOf(TapPhase.IDLE) }
    var hits by remember { mutableIntStateOf(0) }
    var timeLeft by remember { mutableLongStateOf(TAP_GAME_MS) }
    var targetX by remember { mutableFloatStateOf(0.5f) }
    var targetY by remember { mutableFloatStateOf(0.5f) }

    fun start() {
        hits = 0
        timeLeft = TAP_GAME_MS
        targetX = Random.nextFloat()
        targetY = Random.nextFloat()
        phase = TapPhase.PLAYING
    }

    LaunchedEffect(phase) {
        if (phase == TapPhase.WON) onEarn(TAP_REWARD)
        if (phase == TapPhase.PLAYING) {
            val startNanos = withFrameNanos { it }
            while (true) {
                val now = withFrameNanos { it }
                val elapsedMs = (now - startNanos) / 1_000_000L
                val left = TAP_GAME_MS - elapsedMs
                timeLeft = if (left > 0L) left else 0L
                if (left <= 0L) {
                    phase = TapPhase.LOST
                    break
                }
            }
        }
    }

    Box(
        modifier
            .clip(RoundedCornerShape(16.dp))
            .background(Panel)
            .border(1.dp, LineColor, RoundedCornerShape(16.dp))
    ) {
        if (phase == TapPhase.IDLE) {
            GameIntro(
                number = "GAME 01",
                title = "TARGET TAP",
                rules = "Tap 12 smaller targets in 9 seconds. Each target jumps to a new spot.",
                reward = "Win: +10 scrn points (1 minute)   ·   Lose: nothing",
                onStart = { start() }
            )
        } else {
            BoxWithConstraints(Modifier.fillMaxSize()) {
                val targetSize = 68.dp
                val hudHeight = 96.dp
                val maxX = (maxWidth - targetSize).coerceAtLeast(0.dp)
                val maxY = (maxHeight - targetSize - hudHeight).coerceAtLeast(0.dp)
                val fraction = (timeLeft.toFloat() / TAP_GAME_MS.toFloat()).coerceIn(0f, 1f)
                val lowTime = timeLeft in 1..3000

                Row(
                    modifier = Modifier.fillMaxWidth().padding(start = 18.dp, end = 18.dp, top = 16.dp),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.Top
                ) {
                    Column {
                        Text(
                            text = "TARGETS $hits / $TAP_TARGETS",
                            color = Muted,
                            fontSize = 11.sp,
                            fontWeight = FontWeight.SemiBold,
                            letterSpacing = 1.sp
                        )
                        Spacer(Modifier.height(2.dp))
                        Text(
                            text = String.format(Locale.US, "%.1f s left", timeLeft / 1000f),
                            color = if (lowTime) Vermilion else Paper,
                            fontFamily = Display,
                            fontSize = 30.sp,
                            fontWeight = FontWeight.Bold,
                            lineHeight = 30.sp
                        )
                    }
                    Tag("+$TAP_REWARD scrn points", WinGreen)
                }

                // Time bar under the HUD.
                Box(
                    Modifier
                        .padding(horizontal = 18.dp)
                        .offset(y = 82.dp)
                        .fillMaxWidth()
                        .height(4.dp)
                        .clip(RoundedCornerShape(2.dp))
                        .background(PanelRaised)
                ) {
                    Box(
                        Modifier
                            .fillMaxWidth(fraction)
                            .fillMaxHeight()
                            .background(if (lowTime) Vermilion else Amber)
                    )
                }

                if (phase == TapPhase.PLAYING) {
                    Box(
                        Modifier
                            .offset(x = maxX * targetX, y = hudHeight + maxY * targetY)
                            .size(targetSize)
                            .clip(CircleShape)
                            .background(Amber)
                            .border(3.dp, Ink, CircleShape)
                            .clickable(
                                interactionSource = remember { MutableInteractionSource() },
                                indication = null
                            ) {
                                val next = hits + 1
                                hits = next
                                if (next >= TAP_TARGETS) {
                                    phase = TapPhase.WON
                                } else {
                                    targetX = Random.nextFloat()
                                    targetY = Random.nextFloat()
                                }
                            },
                        contentAlignment = Alignment.Center
                    ) {
                        Text(
                            text = "TAP",
                            color = OnAmber,
                            fontFamily = Display,
                            fontSize = 17.sp,
                            fontWeight = FontWeight.Bold,
                            letterSpacing = 1.sp
                        )
                    }
                }

                if (phase == TapPhase.WON || phase == TapPhase.LOST) {
                    Box(
                        Modifier
                            .fillMaxSize()
                            .background(Ink.copy(alpha = 0.93f))
                            .padding(18.dp),
                        contentAlignment = Alignment.Center
                    ) {
                        ResultPanel(
                            won = phase == TapPhase.WON,
                            headline = if (phase == TapPhase.WON) "YOU WIN!" else "TIME'S UP",
                            title = if (phase == TapPhase.WON) "+$TAP_REWARD scrn points added"
                            else "You tapped $hits of $TAP_TARGETS",
                            detail = if (phase == TapPhase.WON) "Your balance went up by $TAP_REWARD scrn points (1 minute)."
                            else "No scrn points lost. Try again!",
                            buttonText = "Play again",
                            onButton = { start() }
                        )
                    }
                }
            }
        }
    }
}

// ---------------------------------------------------------------------------
// TAB 2: Stop the Bar (precision and timing, +15 minutes)
// ---------------------------------------------------------------------------

private const val BAR_TRIES = 4
private const val BAR_REQUIRED_WINS = 3
private const val BAR_REWARD = 10
private val BAR_ZONE_WIDTHS = floatArrayOf(0.18f, 0.14f, 0.11f, 0.08f)
private const val BAR_MIN_POS = 0.06f
private const val BAR_MAX_POS = 0.94f

private enum class BarPhase { IDLE, RUNNING, HIT, MISS, WON, LOST }

@Composable
fun StopBarGame(modifier: Modifier = Modifier, onEarn: (Int) -> Unit) {
    var phase by remember { mutableStateOf(BarPhase.IDLE) }
    var tryIndex by remember { mutableIntStateOf(0) }
    var wins by remember { mutableIntStateOf(0) }
    var losses by remember { mutableIntStateOf(0) }
    var zoneStart by remember { mutableFloatStateOf(0.30f) }
    var zoneWidth by remember { mutableFloatStateOf(BAR_ZONE_WIDTHS[0]) }
    var barPos by remember { mutableFloatStateOf(BAR_MIN_POS) }

    fun newZone(index: Int) {
        val w = BAR_ZONE_WIDTHS[index.coerceIn(0, BAR_TRIES - 1)]
        zoneWidth = w
        zoneStart = 0.08f + Random.nextFloat() * (0.84f - w)
    }

    fun startTry(index: Int) {
        tryIndex = index
        barPos = BAR_MIN_POS
        newZone(index)
        phase = BarPhase.RUNNING
    }

    fun restart() {
        wins = 0
        losses = 0
        startTry(0)
    }

    fun stopBar() {
        if (phase != BarPhase.RUNNING) return
        val hit = barPos >= zoneStart && barPos <= zoneStart + zoneWidth
        if (hit) wins += 1 else losses += 1
        phase = when {
            wins >= BAR_REQUIRED_WINS -> BarPhase.WON
            losses > BAR_TRIES - BAR_REQUIRED_WINS -> BarPhase.LOST
            tryIndex >= BAR_TRIES - 1 -> BarPhase.LOST
            hit -> BarPhase.HIT
            else -> BarPhase.MISS
        }
    }

    LaunchedEffect(phase) {
        when (phase) {
            BarPhase.WON -> onEarn(BAR_REWARD)
            BarPhase.RUNNING -> {
                val startNanos = withFrameNanos { it }
                // Each try is a little faster. The green zone also gets smaller.
                val period = 1.45f - 0.12f * tryIndex
                while (true) {
                    val now = withFrameNanos { it }
                    val t = (now - startNanos) / 1_000_000_000f
                    val wave = 0.5f - 0.5f * cos(2f * PI.toFloat() * t / period)
                    barPos = BAR_MIN_POS + (BAR_MAX_POS - BAR_MIN_POS) * wave
                }
            }
            else -> Unit
        }
    }

    Box(
        modifier
            .clip(RoundedCornerShape(16.dp))
            .background(Panel)
            .border(1.dp, LineColor, RoundedCornerShape(16.dp))
    ) {
        if (phase == BarPhase.IDLE) {
            GameIntro(
                number = "GAME 02",
                title = "STOP THE BAR",
                rules = "A bar slides left and right. Tap STOP when the bar is inside the green zone. Win 3 out of 4 tries. The green zone shrinks and the bar speeds up each try.",
                reward = "Win: +10 scrn points (1 minute)   ·   Lose: try again, no cost",
                onStart = { restart() }
            )
        } else {
            Column(
                modifier = Modifier.fillMaxSize().padding(horizontal = 18.dp, vertical = 16.dp),
                verticalArrangement = Arrangement.Center,
                horizontalAlignment = Alignment.CenterHorizontally
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp, Alignment.CenterHorizontally)
                ) {
                    Tag("TRY ${(tryIndex + 1).coerceAtMost(BAR_TRIES)} OF $BAR_TRIES", Paper)
                    Tag("WINS $wins / $BAR_REQUIRED_WINS", WinGreen)
                    Tag("ZONE ${(zoneWidth * 100).roundToInt()}%", Amber)
                }
                Spacer(Modifier.height(26.dp))

                BoxWithConstraints(
                    Modifier
                        .fillMaxWidth()
                        .height(84.dp)
                        .clip(RoundedCornerShape(8.dp))
                        .background(PanelRaised)
                        .border(1.dp, LineColor, RoundedCornerShape(8.dp))
                ) {
                    val trackW = maxWidth
                    // Green zone
                    Box(
                        Modifier
                            .offset(x = trackW * zoneStart)
                            .width(trackW * zoneWidth)
                            .fillMaxHeight()
                            .padding(vertical = 7.dp)
                            .clip(RoundedCornerShape(4.dp))
                            .background(WinGreen.copy(alpha = 0.22f))
                            .border(2.dp, WinGreen, RoundedCornerShape(4.dp))
                    )
                    // Moving bar
                    Box(
                        Modifier
                            .offset(x = trackW * barPos - 7.dp, y = 10.dp)
                            .width(14.dp)
                            .height(64.dp)
                            .clip(RoundedCornerShape(4.dp))
                            .background(Amber)
                    )
                }

                Spacer(Modifier.height(16.dp))
                when (phase) {
                    BarPhase.HIT -> Text(
                        text = "HIT! That is 1 win. Keep going.",
                        color = WinGreen,
                        fontWeight = FontWeight.SemiBold,
                        fontSize = 16.sp,
                        textAlign = TextAlign.Center
                    )
                    BarPhase.MISS -> Text(
                        text = "Missed the green zone. Shake it off.",
                        color = Vermilion,
                        fontWeight = FontWeight.SemiBold,
                        fontSize = 16.sp,
                        textAlign = TextAlign.Center
                    )
                    else -> Text(
                        text = "Tap STOP when the bar is inside the green zone.",
                        color = Muted,
                        fontSize = 14.sp,
                        textAlign = TextAlign.Center
                    )
                }
                Spacer(Modifier.height(18.dp))
                when (phase) {
                    BarPhase.RUNNING -> Button(
                        onClick = { stopBar() },
                        modifier = Modifier.fillMaxWidth().height(60.dp),
                        shape = RoundedCornerShape(8.dp)
                    ) {
                        Text(
                            text = "STOP!",
                            fontFamily = Display,
                            fontSize = 25.sp,
                            fontWeight = FontWeight.Bold,
                            letterSpacing = 1.sp
                        )
                    }
                    BarPhase.HIT, BarPhase.MISS -> Button(
                        onClick = { startTry(tryIndex + 1) },
                        modifier = Modifier.fillMaxWidth().height(54.dp),
                        shape = RoundedCornerShape(8.dp)
                    ) {
                        Text(
                            text = "Next try",
                            fontFamily = Display,
                            fontSize = 19.sp,
                            fontWeight = FontWeight.SemiBold,
                            letterSpacing = 0.8.sp
                        )
                    }
                    else -> Unit
                }
            }
        }

        if (phase == BarPhase.WON || phase == BarPhase.LOST) {
            Box(
                Modifier
                    .fillMaxSize()
                    .background(Ink.copy(alpha = 0.93f))
                    .padding(18.dp),
                contentAlignment = Alignment.Center
            ) {
                ResultPanel(
                    won = phase == BarPhase.WON,
                    headline = if (phase == BarPhase.WON) "YOU WIN!" else "SO CLOSE",
                    title = if (phase == BarPhase.WON) "+$BAR_REWARD scrn points added"
                    else "You won $wins of $BAR_TRIES tries",
                    detail = if (phase == BarPhase.WON) "Your balance went up by $BAR_REWARD scrn points (1 minute)."
                    else "No scrn points lost. Try again — it costs nothing.",
                    buttonText = "Play again",
                    onButton = { restart() }
                )
            }
        }
    }
}

// ---------------------------------------------------------------------------
// TAB 3: Games of chance
// ---------------------------------------------------------------------------

private data class ChanceResult(val won: Boolean, val title: String, val detail: String)

@Composable
private fun ArcadeSwitch(checked: Boolean, onCheckedChange: (Boolean) -> Unit) {
    Switch(
        checked = checked,
        onCheckedChange = onCheckedChange,
        colors = SwitchDefaults.colors(
            checkedThumbColor = OnAmber,
            checkedTrackColor = Amber,
            checkedBorderColor = Amber,
            uncheckedThumbColor = Muted,
            uncheckedTrackColor = PanelRaised,
            uncheckedBorderColor = LineStrong
        )
    )
}

private val CHANCE_GAMES = listOf(
    "blackjack" to "BLACKJACK",
    "mines" to "MINES",
    "dice" to "DICE",
    "crash" to "CRASH",
    "double" to "DOUBLE",
    "high" to "HIGH STAKES"
)

@Composable
private fun GameTab(label: String, selected: Boolean, onClick: () -> Unit) {
    val shape = RoundedCornerShape(8.dp)
    Box(
        modifier = Modifier
            .height(40.dp)
            .clip(shape)
            .background(if (selected) Amber else Ink)
            .border(1.dp, if (selected) Amber else LineStrong, shape)
            .clickable(onClick = onClick)
            .padding(horizontal = 14.dp),
        contentAlignment = Alignment.Center
    ) {
        Text(
            text = label,
            color = if (selected) OnAmber else Paper,
            fontFamily = Display,
            fontSize = 16.sp,
            fontWeight = FontWeight.SemiBold,
            letterSpacing = 0.6.sp,
            maxLines = 1
        )
    }
}

@Composable
fun ChanceTab(tokens: Int, age13: Boolean, onAgeChange: (Boolean) -> Unit) {
    var selectedGame by rememberSaveable { mutableStateOf("blackjack") }
    Column(
        Modifier
            .fillMaxSize()
            .verticalScroll(rememberScrollState())
            .padding(horizontal = 16.dp, vertical = 12.dp)
    ) {
        Surface(
            color = Panel,
            shape = RoundedCornerShape(8.dp),
            border = BorderStroke(2.dp, LineColor),
            modifier = Modifier.fillMaxWidth()
        ) {
            Row(
                modifier = Modifier.padding(12.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Box(Modifier.size(6.dp).clip(CircleShape).background(WinGreen))
                Spacer(Modifier.width(10.dp))
                Text(
                    text = "Just for fun — not real money. No purchases. Chance games are only for users 13 and older.",
                    color = Paper,
                    fontSize = 13.sp,
                    fontWeight = FontWeight.Medium,
                    lineHeight = 19.sp
                )
            }
        }
        Spacer(Modifier.height(14.dp))

        if (!age13) {
            Surface(
                color = Panel,
                shape = RoundedCornerShape(16.dp),
                border = BorderStroke(2.dp, LineColor),
                modifier = Modifier.fillMaxWidth()
            ) {
                Column(Modifier.padding(18.dp)) {
                    Text(
                        text = "Are you 13 or older?",
                        color = Paper,
                        fontFamily = Display,
                        fontSize = 26.sp,
                        fontWeight = FontWeight.Bold,
                        lineHeight = 28.sp
                    )
                    Spacer(Modifier.height(8.dp))
                    Text(
                        text = "Chance games are only for users 13 and older. Confirm your age to see Blackjack, Mines, Dice, Crash, Double or Nothing and High Stakes Mode. Each game opens in its own tab.",
                        color = Muted,
                        fontSize = 14.sp,
                        lineHeight = 20.sp
                    )
                    Spacer(Modifier.height(14.dp))
                    Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                        Text(
                            text = "I am 13 or older",
                            color = Paper,
                            fontWeight = FontWeight.SemiBold,
                            fontSize = 15.sp,
                            modifier = Modifier.weight(1f)
                        )
                        ArcadeSwitch(checked = false, onCheckedChange = { if (it) onAgeChange(true) })
                    }
                }
            }
        } else {
            Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                Text(
                    text = "Chance games are on (13+). Turn off to hide them.",
                    color = Muted,
                    fontSize = 13.sp,
                    modifier = Modifier.weight(1f)
                )
                ArcadeSwitch(checked = true, onCheckedChange = { if (!it) onAgeChange(false) })
            }
            Spacer(Modifier.height(10.dp))
            Row(
                modifier = Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                CHANCE_GAMES.forEach { (key, label) ->
                    GameTab(
                        label = label,
                        selected = selectedGame == key,
                        onClick = { selectedGame = key }
                    )
                }
            }
            Spacer(Modifier.height(14.dp))
            when (selectedGame) {
                "mines" -> MinesCard(tokens = tokens)
                "dice" -> DiceCard(tokens = tokens)
                "crash" -> CrashCard(tokens = tokens)
                "double" -> DoubleOrNothingCard(tokens = tokens)
                "high" -> HighStakesCard(tokens = tokens)
                else -> BlackjackCard(tokens = tokens)
            }
            Spacer(Modifier.height(8.dp))
        }
    }
}

@Composable
private fun DoubleOrNothingCard(tokens: Int) {
    var wager by remember { mutableIntStateOf(CHANCE_MIN_WAGER) }
    var result by remember { mutableStateOf<ChanceResult?>(null) }
    val canPlay = tokens >= wager && tokens >= CHANCE_MIN_WAGER

    // If the balance dropped below the chosen wager, pull the wager down.
    LaunchedEffect(tokens) {
        wager = clampWager(tokens, wager)
    }

    Surface(
        color = Panel,
        shape = RoundedCornerShape(16.dp),
        border = BorderStroke(2.dp, LineColor),
        modifier = Modifier.fillMaxWidth()
    ) {
        val current = result
        if (current != null) {
            Box(Modifier.fillMaxWidth().padding(18.dp), contentAlignment = Alignment.Center) {
                ResultPanel(
                    won = current.won,
                    headline = if (current.won) "YOU WIN!" else "YOU LOSE",
                    title = current.title,
                    detail = current.detail,
                    buttonText = "Play again",
                    onButton = { result = null }
                )
            }
        } else {
            Column(Modifier.fillMaxWidth().padding(18.dp)) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    Text(
                        text = "DOUBLE OR NOTHING",
                        color = Paper,
                        fontFamily = Display,
                        fontSize = 23.sp,
                        fontWeight = FontWeight.Bold,
                        letterSpacing = 0.6.sp,
                        lineHeight = 24.sp,
                        modifier = Modifier.weight(1f)
                    )
                    Tag("45% WIN", Vermilion)
                }
                Spacer(Modifier.height(10.dp))
                Text(
                    text = "Wager any amount from 1 scrn point up to your whole balance. Win chance is 45% on every play. 10 scrn points = 1 minute.",
                    color = Muted,
                    fontSize = 14.sp,
                    lineHeight = 20.sp
                )
                Spacer(Modifier.height(14.dp))
                WagerInput(tokens = tokens, wager = wager, onWager = { wager = it })
                Spacer(Modifier.height(14.dp))
                Text(
                    text = "If you win: +$wager scrn points (you get double your wager back).\nIf you lose: -$wager scrn points.",
                    color = Paper,
                    fontSize = 14.sp,
                    lineHeight = 20.sp
                )
                Spacer(Modifier.height(8.dp))
                Text("Your balance: $tokens scrn points (${tokens / 10} min).", color = Muted, fontSize = 13.sp)
                if (tokens < CHANCE_MIN_WAGER) {
                    Spacer(Modifier.height(8.dp))
                    Text(
                        text = "You need at least 1 scrn point to play. Earn some in Habits or Arcade first.",
                        color = Vermilion,
                        fontSize = 13.sp,
                        fontWeight = FontWeight.Medium
                    )
                }
                Spacer(Modifier.height(16.dp))
                Button(
                    onClick = {
                        if (canPlay) {
                            val stake = wager
                            MinutesRepo.addTokens(-stake, "Double or Nothing stake")
                            val won = Random.nextInt(100) < 45
                            if (won) MinutesRepo.addTokens(stake * 2, "Double or Nothing win")
                            val newBalance = MinutesRepo.tokens.value
                            result = ChanceResult(
                                won = won,
                                title = if (won) "You won +$stake scrn points" else "You lost $stake scrn points",
                                detail = if (won) "You get double your wager back. New balance: $newBalance scrn points."
                                else "The wager is gone. New balance: $newBalance scrn points."
                            )
                        }
                    },
                    enabled = canPlay,
                    modifier = Modifier.fillMaxWidth().height(54.dp),
                    shape = RoundedCornerShape(8.dp)
                ) {
                    Text(
                        text = "Play for $wager scrn points",
                        fontFamily = Display,
                        fontSize = 19.sp,
                        fontWeight = FontWeight.SemiBold,
                        letterSpacing = 0.8.sp
                    )
                }
            }
        }
    }
}

@Composable
private fun HighStakesCard(tokens: Int) {
    val context = androidx.compose.ui.platform.LocalContext.current
    val scope = rememberCoroutineScope()
    var result by remember { mutableStateOf<ChanceResult?>(null) }
    var showWarning by remember { mutableStateOf(false) }
    val canPlay = tokens > 0

    fun play() {
        if (tokens <= 0) return
        val won = Random.nextInt(100) < 50
        val newBalance = if (won) {
            (tokens.toLong() * 2L).coerceAtMost(1_000_000L).toInt()
        } else {
            0
        }
        MinutesRepo.addTokens(newBalance - tokens, "High Stakes")
        if (won) kotlinx.coroutines.CoroutineScope(kotlinx.coroutines.Dispatchers.Main).launch { runCatching { LokiReactor.react(context, LokiEvent.HIGH_STAKES_WIN) } }
        result = ChanceResult(
            won = won,
            title = if (won) "Your balance doubled to $newBalance scrn points" else "You lost all your scrn points",
            detail = if (won) "You risked it all and won. New balance: $newBalance scrn points."
            else "Your balance is now 0 scrn points. Earn more in Habits or Arcade."
        )
    }

    if (showWarning) {
        AlertDialog(
            onDismissRequest = { showWarning = false },
            confirmButton = {
                TextButton(onClick = { showWarning = false; play() }) {
                    Text("I understand — play", color = Vermilion, fontWeight = FontWeight.SemiBold)
                }
            },
            dismissButton = {
                TextButton(onClick = { showWarning = false }) {
                    Text("Cancel", color = Muted, fontWeight = FontWeight.Medium)
                }
            },
            title = {
                Text(
                    text = "High Stakes Mode",
                    fontFamily = Display,
                    fontWeight = FontWeight.Bold,
                    fontSize = 26.sp,
                    letterSpacing = 0.8.sp
                )
            },
            text = {
                Column {
                    Text(
                        text = "You can lose all your scrn points.",
                        color = Vermilion,
                        fontSize = 16.sp,
                        fontWeight = FontWeight.SemiBold
                    )
                    Spacer(Modifier.height(8.dp))
                    Text(
                        text = "You will wager all $tokens scrn points. Win chance: 50%.\n\nIf you win, your balance doubles to ${tokens * 2} scrn points.\nIf you lose, your balance goes to 0.",
                        color = Paper,
                        fontSize = 15.sp,
                        lineHeight = 21.sp
                    )
                }
            },
            containerColor = Panel,
            titleContentColor = Paper,
            textContentColor = Muted
        )
    }

    Surface(
        color = Panel,
        shape = RoundedCornerShape(16.dp),
        border = BorderStroke(2.dp, Vermilion.copy(alpha = 0.45f)),
        modifier = Modifier.fillMaxWidth()
    ) {
        val current = result
        if (current != null) {
            Box(Modifier.fillMaxWidth().padding(18.dp), contentAlignment = Alignment.Center) {
                ResultPanel(
                    won = current.won,
                    headline = if (current.won) "YOU WIN!" else "YOU LOSE",
                    title = current.title,
                    detail = current.detail,
                    buttonText = "Play again",
                    onButton = { result = null }
                )
            }
        } else {
            Column(Modifier.fillMaxWidth().padding(18.dp)) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    Text(
                        text = "HIGH STAKES MODE",
                        color = Vermilion,
                        fontFamily = Display,
                        fontSize = 23.sp,
                        fontWeight = FontWeight.Bold,
                        letterSpacing = 0.6.sp,
                        lineHeight = 24.sp,
                        modifier = Modifier.weight(1f)
                    )
                    Tag("50% WIN", Paper)
                }
                Spacer(Modifier.height(10.dp))
                Text(
                    text = "Wager your ENTIRE balance. Win chance is 50%.",
                    color = Muted,
                    fontSize = 14.sp,
                    lineHeight = 20.sp
                )
                Spacer(Modifier.height(6.dp))
                Text(
                    text = "Win: your whole balance doubles.\nLose: your balance goes to 0.",
                    color = Paper,
                    fontSize = 14.sp,
                    lineHeight = 20.sp
                )
                Spacer(Modifier.height(10.dp))
                Text(
                    text = "Your whole balance: $tokens scrn points (${tokens / 10} min).",
                    color = Amber,
                    fontFamily = Display,
                    fontSize = 19.sp,
                    fontWeight = FontWeight.SemiBold,
                    letterSpacing = 0.4.sp
                )
                Spacer(Modifier.height(14.dp))
                Button(
                    onClick = { showWarning = true },
                    enabled = canPlay,
                    modifier = Modifier.fillMaxWidth().height(54.dp),
                    shape = RoundedCornerShape(8.dp),
                    colors = ButtonDefaults.buttonColors(containerColor = Vermilion, contentColor = Ink)
                ) {
                    Text(
                        text = "Start High Stakes",
                        fontFamily = Display,
                        fontSize = 19.sp,
                        fontWeight = FontWeight.SemiBold,
                        letterSpacing = 0.8.sp
                    )
                }
                if (!canPlay) {
                    Spacer(Modifier.height(8.dp))
                    Text(
                        text = "You have 0 scrn points to wager. Earn some in Habits or Arcade first.",
                        color = Vermilion,
                        fontSize = 13.sp,
                        fontWeight = FontWeight.Medium
                    )
                }
            }
        }
    }
}

@Composable
internal fun WagerOption(
    label: String,
    selected: Boolean,
    enabled: Boolean,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    fontSize: TextUnit = 19.sp
) {
    val shape = RoundedCornerShape(8.dp)
    val contentColor = when {
        !enabled -> Muted.copy(alpha = 0.45f)
        selected -> OnAmber
        else -> Paper
    }
    Box(
        modifier = modifier
            .height(50.dp)
            .clip(shape)
            .background(
                when {
                    selected && enabled -> Amber
                    else -> Ink
                }
            )
            .border(
                width = 1.dp,
                color = when {
                    !enabled -> LineColor
                    selected -> Amber
                    else -> LineStrong
                },
                shape = shape
            )
            .clickable(enabled = enabled, onClick = onClick),
        contentAlignment = Alignment.Center
    ) {
        Text(
            text = label,
            color = contentColor,
            fontFamily = Display,
            fontWeight = FontWeight.SemiBold,
            fontSize = fontSize,
            letterSpacing = 0.4.sp,
            maxLines = 1
        )
    }
}
