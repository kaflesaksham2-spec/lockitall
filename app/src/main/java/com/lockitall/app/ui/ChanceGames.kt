package com.lockitall.app.ui

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.runtime.withFrameNanos
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.rotate
import androidx.compose.ui.graphics.drawscope.withTransform
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.lockitall.app.data.MinutesRepo
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import java.util.Locale
import kotlin.math.atan2
import kotlin.math.exp
import kotlin.math.floor
import kotlin.math.ln
import kotlin.math.roundToInt
import kotlin.random.Random

internal const val CHANCE_MIN_WAGER = 1
private val QUICK_WAGERS = listOf(1, 10, 50, 100)

internal fun clampWager(tokens: Int, wager: Int): Int =
    wager.coerceIn(CHANCE_MIN_WAGER, tokens.coerceAtLeast(CHANCE_MIN_WAGER))

internal data class ChanceOutcome(
    val won: Boolean,
    val headline: String,
    val title: String,
    val detail: String,
    val accent: Color? = null
)

private fun formatMultiplier(multiplier: Double): String = String.format(Locale.US, "%.2fx", multiplier)

private fun formatMultiplierCents(cents: Int): String = formatMultiplier(cents / 100.0)

private fun tokenCap(value: Long): Int = value.coerceIn(0L, MinutesRepo.MAX_TOKENS.toLong()).toInt()

@Composable
private fun ChanceGameCard(
    title: String,
    tag: String,
    tagColor: Color,
    borderColor: Color = LineColor,
    outcome: ChanceOutcome?,
    onReset: () -> Unit,
    resultExtra: (@Composable () -> Unit)? = null,
    content: @Composable ColumnScope.() -> Unit
) {
    Surface(
        color = Panel,
        shape = RoundedCornerShape(16.dp),
        border = BorderStroke(2.dp, borderColor),
        modifier = Modifier.fillMaxWidth()
    ) {
        val current = outcome
        if (current != null) {
            Column(
                Modifier.fillMaxWidth().padding(18.dp),
                horizontalAlignment = Alignment.CenterHorizontally
            ) {
                if (resultExtra != null) {
                    resultExtra()
                    Spacer(Modifier.height(14.dp))
                }
                ResultPanel(
                    won = current.won,
                    headline = current.headline,
                    title = current.title,
                    detail = current.detail,
                    buttonText = "Play again",
                    onButton = onReset,
                    accent = current.accent ?: if (current.won) WinGreen else Vermilion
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
                        text = title,
                        color = Paper,
                        fontFamily = Display,
                        fontSize = 23.sp,
                        fontWeight = FontWeight.Bold,
                        letterSpacing = 0.6.sp,
                        lineHeight = 24.sp,
                        modifier = Modifier.weight(1f)
                    )
                    Tag(tag, tagColor)
                }
                Spacer(Modifier.height(10.dp))
                content()
            }
        }
    }
}

@Composable
private fun FieldLabel(text: String) {
    Text(
        text = text,
        color = Muted,
        fontSize = 11.sp,
        fontWeight = FontWeight.SemiBold,
        letterSpacing = 1.sp
    )
}

/**
 * Wager picker shared by every chance game. The player can type any amount
 * from 1 up to their current scrn points balance.
 */
@Composable
internal fun WagerInput(tokens: Int, wager: Int, onWager: (Int) -> Unit) {
    val maxBet = tokens.coerceAtLeast(CHANCE_MIN_WAGER)
    var text by remember { mutableStateOf(wager.toString()) }

    LaunchedEffect(wager) {
        if (text.toIntOrNull() != wager) text = wager.toString()
    }

    Column(Modifier.fillMaxWidth()) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            OutlinedTextField(
                value = text,
                onValueChange = { raw ->
                    val digits = raw.filter { it.isDigit() }.take(7)
                    text = digits
                    if (digits.isEmpty()) {
                        onWager(CHANCE_MIN_WAGER)
                    } else {
                        val parsed = digits.toIntOrNull() ?: CHANCE_MIN_WAGER
                        onWager(parsed.coerceIn(CHANCE_MIN_WAGER, maxBet))
                    }
                },
                modifier = Modifier.weight(1f),
                singleLine = true,
                textStyle = TextStyle(
                    color = Paper,
                    fontFamily = Display,
                    fontSize = 22.sp,
                    fontWeight = FontWeight.SemiBold
                ),
                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                shape = RoundedCornerShape(8.dp),
                colors = OutlinedTextFieldDefaults.colors(
                    focusedBorderColor = Amber,
                    unfocusedBorderColor = LineStrong,
                    cursorColor = Amber,
                    focusedTextColor = Paper,
                    unfocusedTextColor = Paper,
                    focusedContainerColor = Ink,
                    unfocusedContainerColor = Ink
                )
            )
            StepButton(
                label = "−",
                enabled = wager > CHANCE_MIN_WAGER,
                onClick = { onWager((wager - 1).coerceAtLeast(CHANCE_MIN_WAGER)) }
            )
            StepButton(
                label = "+",
                enabled = wager < tokens,
                onClick = { onWager((wager + 1).coerceAtMost(maxBet)) }
            )
        }
        Spacer(Modifier.height(8.dp))
        Row(
            modifier = Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()),
            horizontalArrangement = Arrangement.spacedBy(6.dp)
        ) {
            QUICK_WAGERS.forEach { amount ->
                QuickChip(
                    label = amount.toString(),
                    selected = wager == amount,
                    enabled = tokens >= amount,
                    onClick = { onWager(amount) }
                )
            }
            QuickChip(
                label = "MAX",
                selected = tokens > 0 && wager == tokens,
                enabled = tokens > 0,
                onClick = { onWager(tokens) }
            )
        }
        Spacer(Modifier.height(6.dp))
        Text(
            text = "Min $CHANCE_MIN_WAGER · Max $maxBet scrn points",
            color = Faint,
            fontSize = 11.sp
        )
    }
}

@Composable
private fun StepButton(label: String, enabled: Boolean, onClick: () -> Unit) {
    val shape = RoundedCornerShape(8.dp)
    Box(
        modifier = Modifier
            .width(48.dp)
            .height(56.dp)
            .clip(shape)
            .background(if (enabled) PanelRaised else Ink)
            .border(1.dp, if (enabled) LineStrong else LineColor, shape)
            .clickable(enabled = enabled, onClick = onClick),
        contentAlignment = Alignment.Center
    ) {
        Text(
            text = label,
            color = if (enabled) Paper else Muted.copy(alpha = 0.45f),
            fontFamily = Display,
            fontSize = 24.sp,
            fontWeight = FontWeight.Bold
        )
    }
}

@Composable
private fun QuickChip(label: String, selected: Boolean, enabled: Boolean, onClick: () -> Unit) {
    val shape = RoundedCornerShape(6.dp)
    Box(
        modifier = Modifier
            .height(34.dp)
            .clip(shape)
            .background(if (selected && enabled) Amber else Ink)
            .border(
                width = 1.dp,
                color = when {
                    !enabled -> LineColor
                    selected -> Amber
                    else -> LineStrong
                },
                shape = shape
            )
            .clickable(enabled = enabled, onClick = onClick)
            .padding(horizontal = 13.dp),
        contentAlignment = Alignment.Center
    ) {
        Text(
            text = label,
            color = when {
                !enabled -> Muted.copy(alpha = 0.45f)
                selected -> OnAmber
                else -> Paper
            },
            fontFamily = Display,
            fontSize = 16.sp,
            fontWeight = FontWeight.SemiBold
        )
    }
}

@Composable
private fun BalanceLine(tokens: Int) {
    Text(
        text = "Your balance: $tokens scrn points (${tokens / 10} min).",
        color = Muted,
        fontSize = 13.sp
    )
}

@Composable
private fun NeedMinimum(tokens: Int) {
    if (tokens < CHANCE_MIN_WAGER) {
        Spacer(Modifier.height(8.dp))
        Text(
            text = "You need at least $CHANCE_MIN_WAGER scrn point to play. Earn some in Habits or Arcade first.",
            color = Vermilion,
            fontSize = 13.sp,
            fontWeight = FontWeight.Medium
        )
    }
}

@Composable
private fun PlayButton(text: String, enabled: Boolean, onClick: () -> Unit) {
    Button(
        onClick = onClick,
        enabled = enabled,
        modifier = Modifier.fillMaxWidth().height(54.dp),
        shape = RoundedCornerShape(8.dp)
    ) {
        Text(
            text = text,
            fontFamily = Display,
            fontSize = 19.sp,
            fontWeight = FontWeight.SemiBold,
            letterSpacing = 0.8.sp
        )
    }
}

// ---------------------------------------------------------------------------
// Blackjack
// ---------------------------------------------------------------------------

private data class PlayingCard(val rank: String, val suit: String) {
    val label: String get() = "$rank$suit"
}

private val CARD_SUITS = listOf("♠", "♥", "♦", "♣")
private val CARD_RANKS = listOf("A", "2", "3", "4", "5", "6", "7", "8", "9", "10", "J", "Q", "K")
private enum class BlackjackPhase { IDLE, PLAYER, DONE }

private fun newDeck(): MutableList<PlayingCard> {
    val cards = ArrayList<PlayingCard>(52)
    for (suit in CARD_SUITS) {
        for (rank in CARD_RANKS) cards.add(PlayingCard(rank, suit))
    }
    cards.shuffle(Random)
    return cards
}

private fun cardValue(rank: String): Int = when (rank) {
    "A" -> 11
    "J", "Q", "K" -> 10
    else -> rank.toIntOrNull() ?: 0
}

private fun handValue(cards: List<PlayingCard>): Int {
    var total = cards.sumOf { cardValue(it.rank) }
    var aces = cards.count { it.rank == "A" }
    while (total > 21 && aces > 0) {
        total -= 10
        aces -= 1
    }
    return total
}

private fun isNatural(cards: List<PlayingCard>): Boolean = cards.size == 2 && handValue(cards) == 21

@Composable
internal fun BlackjackCard(tokens: Int) {
    var wager by remember { mutableIntStateOf(CHANCE_MIN_WAGER) }
    var activeWager by remember { mutableIntStateOf(0) }
    var deck by remember { mutableStateOf(emptyList<PlayingCard>()) }
    var player by remember { mutableStateOf(emptyList<PlayingCard>()) }
    var dealer by remember { mutableStateOf(emptyList<PlayingCard>()) }
    var phase by remember { mutableStateOf(BlackjackPhase.IDLE) }
    var showDealer by remember { mutableStateOf(false) }
    var outcome by remember { mutableStateOf<ChanceOutcome?>(null) }

    LaunchedEffect(tokens) {
        wager = clampWager(tokens, wager)
    }

    fun reset() {
        outcome = null
        phase = BlackjackPhase.IDLE
        player = emptyList()
        dealer = emptyList()
        deck = emptyList()
        showDealer = false
        activeWager = 0
    }

    fun resolve(
        finalPlayer: List<PlayingCard>,
        finalDealer: List<PlayingCard>,
        stake: Int,
        natural: Boolean
    ) {
        val playerTotal = handValue(finalPlayer)
        val dealerTotal = handValue(finalDealer)
        val playerNatural = natural && isNatural(finalPlayer)
        val dealerNatural = isNatural(finalDealer)

        var payout = 0
        var won = false
        var headline: String
        var title: String
        var accent: Color? = null

        when {
            playerTotal > 21 -> {
                headline = "YOU LOSE"
                title = "You lost $stake scrn points"
            }
            playerNatural && dealerNatural -> {
                payout = stake
                headline = "PUSH"
                title = "Your wager is returned"
                accent = Amber
            }
            playerNatural -> {
                val profit = (stake * 3 + 1) / 2
                payout = stake + profit
                won = true
                headline = "BLACKJACK!"
                title = "+$profit scrn points"
            }
            dealerNatural -> {
                headline = "YOU LOSE"
                title = "You lost $stake scrn points"
            }
            dealerTotal > 21 -> {
                payout = stake * 2
                won = true
                headline = "YOU WIN!"
                title = "+$stake scrn points"
            }
            playerTotal > dealerTotal -> {
                payout = stake * 2
                won = true
                headline = "YOU WIN!"
                title = "+$stake scrn points"
            }
            playerTotal == dealerTotal -> {
                payout = stake
                headline = "PUSH"
                title = "Your wager is returned"
                accent = Amber
            }
            else -> {
                headline = "YOU LOSE"
                title = "You lost $stake scrn points"
            }
        }

        if (payout > 0) MinutesRepo.addTokens(payout)
        val newBalance = MinutesRepo.tokens.value

        val detail = when {
            playerTotal > 21 -> "You went over 21. Dealer $dealerTotal, you $playerTotal. New balance: $newBalance scrn points."
            playerNatural && dealerNatural -> "Both hands have blackjack. New balance: $newBalance scrn points."
            playerNatural -> "Dealer $dealerTotal, you $playerTotal. Blackjack pays 3:2. New balance: $newBalance scrn points."
            dealerNatural -> "Dealer has blackjack. Dealer $dealerTotal, you $playerTotal. New balance: $newBalance scrn points."
            dealerTotal > 21 -> "Dealer busted with $dealerTotal. You have $playerTotal. New balance: $newBalance scrn points."
            playerTotal > dealerTotal -> "Dealer $dealerTotal, you $playerTotal. New balance: $newBalance scrn points."
            playerTotal == dealerTotal -> "Dealer $dealerTotal, you $playerTotal. New balance: $newBalance scrn points."
            else -> "Dealer $dealerTotal, you $playerTotal. New balance: $newBalance scrn points."
        }

        outcome = ChanceOutcome(won = won, headline = headline, title = title, detail = detail, accent = accent)
        phase = BlackjackPhase.DONE
    }

    fun stand(finalPlayer: List<PlayingCard>) {
        if (phase != BlackjackPhase.PLAYER) return
        val nextDeck = deck.toMutableList()
        val finalDealer = dealer.toMutableList()
        while (handValue(finalDealer) < 17 && nextDeck.isNotEmpty()) {
            finalDealer.add(nextDeck.removeAt(0))
        }
        deck = nextDeck
        dealer = finalDealer
        showDealer = true
        resolve(finalPlayer, finalDealer, activeWager, natural = false)
    }

    fun hit() {
        if (phase != BlackjackPhase.PLAYER) return
        val nextDeck = deck.toMutableList()
        if (nextDeck.isEmpty()) return
        val card = nextDeck.removeAt(0)
        deck = nextDeck
        val nextPlayer = player + card
        player = nextPlayer
        when {
            handValue(nextPlayer) > 21 -> {
                showDealer = true
                resolve(nextPlayer, dealer, activeWager, natural = false)
            }
            handValue(nextPlayer) == 21 -> stand(nextPlayer)
        }
    }

    fun deal() {
        if (phase != BlackjackPhase.IDLE || tokens < wager || wager < CHANCE_MIN_WAGER) return
        val stake = wager
        MinutesRepo.addTokens(-stake)
        val nextDeck = newDeck()
        val nextPlayer = listOf(nextDeck.removeAt(0), nextDeck.removeAt(0))
        val nextDealer = listOf(nextDeck.removeAt(0), nextDeck.removeAt(0))
        activeWager = stake
        deck = nextDeck
        player = nextPlayer
        dealer = nextDealer
        showDealer = false
        outcome = null
        if (isNatural(nextPlayer) || isNatural(nextDealer)) {
            showDealer = true
            resolve(nextPlayer, nextDealer, stake, natural = true)
        } else {
            phase = BlackjackPhase.PLAYER
        }
    }

    ChanceGameCard(
        title = "BLACKJACK",
        tag = "3:2 BLACKJACK",
        tagColor = Amber,
        outcome = outcome,
        onReset = { reset() }
    ) {
        if (phase == BlackjackPhase.IDLE) {
            Text(
                text = "Beat the dealer without going over 21. Dealer stands on 17. Blackjack pays 3:2, a normal win pays 1:1, and a push returns your wager. 10 scrn points = 1 minute.",
                color = Muted,
                fontSize = 14.sp,
                lineHeight = 20.sp
            )
            Spacer(Modifier.height(14.dp))
            FieldLabel("WAGER · scrn points")
            Spacer(Modifier.height(6.dp))
            WagerInput(tokens = tokens, wager = wager, onWager = { wager = it })
            Spacer(Modifier.height(10.dp))
            BalanceLine(tokens)
            NeedMinimum(tokens)
            Spacer(Modifier.height(14.dp))
            PlayButton(
                text = "Deal for $wager scrn points",
                enabled = tokens >= wager && tokens >= CHANCE_MIN_WAGER,
                onClick = { deal() }
            )
        } else {
            HandBlock(
                label = "DEALER",
                cards = dealer,
                hideSecond = !showDealer,
                total = if (showDealer) handValue(dealer) else null
            )
            Spacer(Modifier.height(12.dp))
            HandBlock(
                label = "YOU",
                cards = player,
                hideSecond = false,
                total = handValue(player)
            )
            Spacer(Modifier.height(14.dp))
            if (phase == BlackjackPhase.PLAYER) {
                Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                    Button(
                        onClick = { hit() },
                        modifier = Modifier.weight(1f).height(54.dp),
                        shape = RoundedCornerShape(8.dp)
                    ) {
                        Text(
                            text = "Hit",
                            fontFamily = Display,
                            fontSize = 19.sp,
                            fontWeight = FontWeight.SemiBold,
                            letterSpacing = 0.8.sp
                        )
                    }
                    Button(
                        onClick = { stand(player) },
                        modifier = Modifier.weight(1f).height(54.dp),
                        shape = RoundedCornerShape(8.dp),
                        colors = ButtonDefaults.buttonColors(containerColor = PanelRaised, contentColor = Paper)
                    ) {
                        Text(
                            text = "Stand",
                            fontFamily = Display,
                            fontSize = 19.sp,
                            fontWeight = FontWeight.SemiBold,
                            letterSpacing = 0.8.sp
                        )
                    }
                }
                Spacer(Modifier.height(8.dp))
                Text(
                    text = "Wager: $activeWager scrn points. Dealer stands on 17.",
                    color = Muted,
                    fontSize = 13.sp
                )
            }
        }
    }
}

@Composable
private fun HandBlock(label: String, cards: List<PlayingCard>, hideSecond: Boolean, total: Int?) {
    Column(Modifier.fillMaxWidth()) {
        Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
            Text(
                text = label,
                color = Muted,
                fontSize = 11.sp,
                fontWeight = FontWeight.SemiBold,
                letterSpacing = 1.sp
            )
            Spacer(Modifier.weight(1f))
            Text(
                text = if (total != null) "TOTAL $total" else "TOTAL ?",
                color = Paper,
                fontFamily = Display,
                fontSize = 18.sp,
                fontWeight = FontWeight.SemiBold,
                letterSpacing = 0.6.sp
            )
        }
        Spacer(Modifier.height(6.dp))
        Row(
            modifier = Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()),
            horizontalArrangement = Arrangement.spacedBy(6.dp)
        ) {
            cards.forEachIndexed { index, card ->
                val hidden = hideSecond && index == 1
                Box(
                    modifier = Modifier
                        .width(44.dp)
                        .height(62.dp)
                        .clip(RoundedCornerShape(6.dp))
                        .background(if (hidden) PanelRaised else Paper)
                        .border(1.dp, LineStrong, RoundedCornerShape(6.dp)),
                    contentAlignment = Alignment.Center
                ) {
                    Text(
                        text = if (hidden) "?" else card.label,
                        color = if (hidden) Muted else Ink,
                        fontFamily = Display,
                        fontSize = 18.sp,
                        fontWeight = FontWeight.Bold
                    )
                }
            }
        }
    }
}

// ---------------------------------------------------------------------------
// Mines
// ---------------------------------------------------------------------------

private const val MINES_COUNT = 5
private const val MINES_MAX_SAFE = 10
private val MINES_MULTIPLIERS = doubleArrayOf(
    1.20, 1.52, 1.94, 2.51, 3.29,
    4.39, 5.95, 8.25, 11.68, 17.00
)
private enum class MinesPhase { IDLE, PLAYING, DONE }

@Composable
internal fun MinesCard(tokens: Int) {
    var wager by remember { mutableIntStateOf(CHANCE_MIN_WAGER) }
    var activeWager by remember { mutableIntStateOf(0) }
    var mines by remember { mutableStateOf(emptySet<Int>()) }
    var revealed by remember { mutableStateOf(emptySet<Int>()) }
    var phase by remember { mutableStateOf(MinesPhase.IDLE) }
    var outcome by remember { mutableStateOf<ChanceOutcome?>(null) }

    LaunchedEffect(tokens) {
        wager = clampWager(tokens, wager)
    }

    fun reset() {
        outcome = null
        phase = MinesPhase.IDLE
        mines = emptySet()
        revealed = emptySet()
        activeWager = 0
    }

    fun cashOut(count: Int = revealed.size) {
        if (phase != MinesPhase.PLAYING || count <= 0) return
        val stake = activeWager
        val multiplier = MINES_MULTIPLIERS[(count - 1).coerceIn(0, MINES_MULTIPLIERS.size - 1)]
        val payout = tokenCap((stake * multiplier).roundToInt().toLong())
        MinutesRepo.addTokens(payout)
        val newBalance = MinutesRepo.tokens.value
        val profit = payout - stake
        outcome = ChanceOutcome(
            won = true,
            headline = "CASHED OUT",
            title = "+$profit scrn points",
            detail = "You revealed $count safe tiles and cashed out at ${formatMultiplier(multiplier)}. New balance: $newBalance scrn points."
        )
        phase = MinesPhase.DONE
    }

    fun start() {
        if (phase != MinesPhase.IDLE || tokens < wager || wager < CHANCE_MIN_WAGER) return
        val stake = wager
        MinutesRepo.addTokens(-stake)
        activeWager = stake
        mines = (0 until 25).shuffled(Random).take(MINES_COUNT).toSet()
        revealed = emptySet()
        outcome = null
        phase = MinesPhase.PLAYING
    }

    fun reveal(index: Int) {
        if (phase != MinesPhase.PLAYING || index in revealed) return
        val safeCount = revealed.size
        if (index in mines) {
            revealed = revealed + index
            outcome = ChanceOutcome(
                won = false,
                headline = "BOOM",
                title = "You lost $activeWager scrn points",
                detail = "You hit a mine after $safeCount safe tiles. New balance: ${MinutesRepo.tokens.value} scrn points."
            )
            phase = MinesPhase.DONE
        } else {
            val next = revealed + index
            revealed = next
            if (next.size >= MINES_MAX_SAFE) cashOut(next.size)
        }
    }

    ChanceGameCard(
        title = "MINES",
        tag = "5 MINES",
        tagColor = Vermilion,
        borderColor = Vermilion.copy(alpha = 0.35f),
        outcome = outcome,
        onReset = { reset() }
    ) {
        if (phase == MinesPhase.IDLE) {
            Text(
                text = "Five mines hide in a 5x5 grid. Reveal safe tiles to raise the multiplier, then cash out before you hit a mine. You can reveal at most 10 safe tiles.",
                color = Muted,
                fontSize = 14.sp,
                lineHeight = 20.sp
            )
            Spacer(Modifier.height(14.dp))
            FieldLabel("WAGER · scrn points")
            Spacer(Modifier.height(6.dp))
            WagerInput(tokens = tokens, wager = wager, onWager = { wager = it })
            Spacer(Modifier.height(10.dp))
            BalanceLine(tokens)
            NeedMinimum(tokens)
            Spacer(Modifier.height(14.dp))
            PlayButton(
                text = "Start digging for $wager scrn points",
                enabled = tokens >= wager && tokens >= CHANCE_MIN_WAGER,
                onClick = { start() }
            )
        } else {
            val safeCount = revealed.size
            val currentMultiplier = if (safeCount == 0) 1.0 else MINES_MULTIPLIERS[safeCount - 1]
            val nextMultiplier = if (safeCount < MINES_MAX_SAFE) MINES_MULTIPLIERS[safeCount] else null
            val payoutNow = tokenCap((activeWager * currentMultiplier).roundToInt().toLong())

            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                Tag("$safeCount / $MINES_MAX_SAFE SAFE", WinGreen)
                Spacer(Modifier.weight(1f))
                Tag(formatMultiplier(currentMultiplier), Amber)
            }
            Spacer(Modifier.height(12.dp))
            Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                for (row in 0 until 5) {
                    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        for (col in 0 until 5) {
                            val index = row * 5 + col
                            val safe = index in revealed
                            val isMine = index in mines
                            val gameOver = phase == MinesPhase.DONE
                            val shape = RoundedCornerShape(6.dp)
                            Box(
                                modifier = Modifier
                                    .weight(1f)
                                    .aspectRatio(1f)
                                    .clip(shape)
                                    .background(
                                        when {
                                            gameOver && isMine -> Vermilion.copy(alpha = 0.22f)
                                            safe -> WinGreen.copy(alpha = 0.18f)
                                            else -> PanelRaised
                                        }
                                    )
                                    .border(
                                        width = 1.dp,
                                        color = when {
                                            gameOver && isMine -> Vermilion.copy(alpha = 0.8f)
                                            safe -> WinGreen.copy(alpha = 0.7f)
                                            else -> LineStrong
                                        },
                                        shape = shape
                                    )
                                    .clickable(enabled = !safe && !gameOver) { reveal(index) },
                                contentAlignment = Alignment.Center
                            ) {
                                Text(
                                    text = when {
                                        gameOver && isMine -> "MINE"
                                        safe -> "SAFE"
                                        else -> "?"
                                    },
                                    color = when {
                                        gameOver && isMine -> Vermilion
                                        safe -> WinGreen
                                        else -> Faint
                                    },
                                    fontFamily = Display,
                                    fontSize = 11.sp,
                                    fontWeight = FontWeight.SemiBold
                                )
                            }
                        }
                    }
                }
            }
            Spacer(Modifier.height(12.dp))
            Text(
                text = if (nextMultiplier != null) {
                    "Wager: $activeWager scrn points. Next safe tile: ${formatMultiplier(nextMultiplier)}."
                } else {
                    "Wager: $activeWager scrn points."
                },
                color = Muted,
                fontSize = 13.sp
            )
            Spacer(Modifier.height(12.dp))
            Button(
                onClick = { cashOut() },
                enabled = safeCount > 0,
                modifier = Modifier.fillMaxWidth().height(54.dp),
                shape = RoundedCornerShape(8.dp),
                colors = ButtonDefaults.buttonColors(containerColor = WinGreen, contentColor = Ink)
            ) {
                Text(
                    text = if (safeCount == 0) "Pick a tile first" else "Cash out $payoutNow scrn points",
                    fontFamily = Display,
                    fontSize = 19.sp,
                    fontWeight = FontWeight.SemiBold,
                    letterSpacing = 0.8.sp
                )
            }
        }
    }
}

// ---------------------------------------------------------------------------
// Dice
// ---------------------------------------------------------------------------

private enum class DiceBet(val label: String) {
    UNDER("UNDER 7"),
    SEVEN("SEVEN"),
    OVER("OVER 7")
}

private fun dicePayout(bet: DiceBet, wager: Int): Int = when (bet) {
    DiceBet.SEVEN -> (wager * 5.76).roundToInt()
    else -> (wager * 2.30).roundToInt()
}

@Composable
private fun DiceFace(value: Int, modifier: Modifier = Modifier, rotation: Float = 0f) {
    Canvas(modifier.graphicsLayer { rotationZ = rotation }) {
        val side = size.minDimension
        val pad = side * 0.05f
        val radius = side * 0.16f
        val face = Size(side - pad * 2, side - pad * 2)

        // Soft drop shadow under the die.
        drawRoundRect(
            color = Color.Black.copy(alpha = 0.45f),
            topLeft = Offset(pad + side * 0.035f, pad + side * 0.045f),
            size = face,
            cornerRadius = CornerRadius(radius, radius)
        )
        // Ivory face with a slight gradient, like a real die.
        drawRoundRect(
            brush = Brush.linearGradient(
                colors = listOf(Color(0xFFFFFDF4), Color(0xFFDCD5C1)),
                start = Offset(pad, pad),
                end = Offset(pad + face.width, pad + face.height)
            ),
            topLeft = Offset(pad, pad),
            size = face,
            cornerRadius = CornerRadius(radius, radius)
        )
        // Inner bevel.
        val bevel = side * 0.055f
        drawRoundRect(
            color = Paper.copy(alpha = 0.65f),
            topLeft = Offset(pad + bevel, pad + bevel),
            size = Size(face.width - bevel * 2, face.height - bevel * 2),
            cornerRadius = CornerRadius(radius * 0.72f, radius * 0.72f),
            style = Stroke(width = side * 0.012f)
        )
        drawRoundRect(
            color = LineStrong,
            topLeft = Offset(pad, pad),
            size = face,
            cornerRadius = CornerRadius(radius, radius),
            style = Stroke(width = side * 0.022f)
        )

        val pipRadius = side * 0.078f
        fun spot(x: Float, y: Float) = Offset(
            pad + face.width * x,
            pad + face.height * y
        )
        val topLeft = spot(0.28f, 0.28f)
        val topRight = spot(0.72f, 0.28f)
        val midLeft = spot(0.28f, 0.5f)
        val center = spot(0.5f, 0.5f)
        val midRight = spot(0.72f, 0.5f)
        val bottomLeft = spot(0.28f, 0.72f)
        val bottomRight = spot(0.72f, 0.72f)

        val pips = when (value.coerceIn(1, 6)) {
            1 -> listOf(center)
            2 -> listOf(topLeft, bottomRight)
            3 -> listOf(topLeft, center, bottomRight)
            4 -> listOf(topLeft, topRight, bottomLeft, bottomRight)
            5 -> listOf(topLeft, topRight, center, bottomLeft, bottomRight)
            else -> listOf(topLeft, midLeft, bottomLeft, topRight, midRight, bottomRight)
        }
        pips.forEach { p ->
            // Slight inset shadow makes the pip look pressed into the face.
            drawCircle(
                color = Color.Black.copy(alpha = 0.22f),
                radius = pipRadius * 1.06f,
                center = Offset(p.x + side * 0.012f, p.y + side * 0.016f)
            )
            drawCircle(color = Color(0xFF3B3B3B), radius = pipRadius, center = p)
        }
    }
}

@Composable
private fun DicePair(die1: Int, die2: Int, modifier: Modifier = Modifier) {
    Row(
        modifier = modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.Center,
        verticalAlignment = Alignment.CenterVertically
    ) {
        DiceFace(value = die1, rotation = -6f, modifier = Modifier.size(96.dp))
        Spacer(Modifier.width(24.dp))
        DiceFace(value = die2, rotation = 6f, modifier = Modifier.size(96.dp))
    }
}

@Composable
internal fun DiceCard(tokens: Int) {
    var wager by remember { mutableIntStateOf(CHANCE_MIN_WAGER) }
    var bet by remember { mutableStateOf(DiceBet.UNDER) }
    var die1 by remember { mutableIntStateOf(5) }
    var die2 by remember { mutableIntStateOf(2) }
    var rolling by remember { mutableStateOf(false) }
    var outcome by remember { mutableStateOf<ChanceOutcome?>(null) }
    val scope = rememberCoroutineScope()

    LaunchedEffect(tokens) {
        wager = clampWager(tokens, wager)
    }

    fun roll() {
        if (rolling || outcome != null || tokens < wager || wager < CHANCE_MIN_WAGER) return
        val stake = wager
        MinutesRepo.addTokens(-stake)
        rolling = true
        scope.launch {
            repeat(10) {
                die1 = Random.nextInt(1, 7)
                die2 = Random.nextInt(1, 7)
                delay(55)
            }
            val final1 = Random.nextInt(1, 7)
            val final2 = Random.nextInt(1, 7)
            die1 = final1
            die2 = final2
            rolling = false
            val sum = final1 + final2
            val won = when (bet) {
                DiceBet.UNDER -> sum < 7
                DiceBet.SEVEN -> sum == 7
                DiceBet.OVER -> sum > 7
            }
            val payout = if (won) dicePayout(bet, stake) else 0
            if (payout > 0) MinutesRepo.addTokens(payout)
            val newBalance = MinutesRepo.tokens.value
            val profit = payout - stake
            outcome = ChanceOutcome(
                won = won,
                headline = if (won) "YOU WIN!" else "YOU LOSE",
                title = if (won) "+$profit scrn points" else "You lost $stake scrn points",
                detail = "You rolled $final1 + $final2 = $sum. You bet ${bet.label}. New balance: $newBalance scrn points."
            )
        }
    }

    ChanceGameCard(
        title = "DICE",
        tag = "2 DICE",
        tagColor = Amber,
        outcome = outcome,
        onReset = { outcome = null },
        resultExtra = { DicePair(die1 = die1, die2 = die2) }
    ) {
        Text(
            text = "Roll two real dice. Under 7 or Over 7 pays 2.30x. Exactly 7 pays 5.76x. The payout includes your wager.",
            color = Muted,
            fontSize = 14.sp,
            lineHeight = 20.sp
        )
        Spacer(Modifier.height(14.dp))
        DicePair(die1 = die1, die2 = die2)
        Spacer(Modifier.height(14.dp))
        FieldLabel("YOUR BET")
        Spacer(Modifier.height(6.dp))
        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            DiceBet.entries.forEach { option ->
                WagerOption(
                    label = option.label,
                    selected = bet == option,
                    enabled = !rolling,
                    onClick = { bet = option },
                    modifier = Modifier.weight(1f),
                    fontSize = 14.sp
                )
            }
        }
        Spacer(Modifier.height(12.dp))
        FieldLabel("WAGER · scrn points")
        Spacer(Modifier.height(6.dp))
        WagerInput(tokens = tokens, wager = wager, onWager = { wager = it })
        Spacer(Modifier.height(10.dp))
        BalanceLine(tokens)
        Spacer(Modifier.height(4.dp))
        Text(
            text = if (bet == DiceBet.SEVEN) {
                "Win chance: 16.7% (6 of 36). 10 scrn points = 1 minute."
            } else {
                "Win chance: 41.7% (15 of 36). 10 scrn points = 1 minute."
            },
            color = Muted,
            fontSize = 13.sp
        )
        NeedMinimum(tokens)
        Spacer(Modifier.height(14.dp))
        PlayButton(
            text = if (rolling) "Rolling…" else "Roll dice for $wager scrn points",
            enabled = !rolling && tokens >= wager && tokens >= CHANCE_MIN_WAGER,
            onClick = { roll() }
        )
    }
}

// ---------------------------------------------------------------------------
// Crash
// ---------------------------------------------------------------------------

private enum class CrashPhase { IDLE, RUNNING, DONE }

private fun newCrashCents(): Int {
    val u = Random.nextDouble()
    val raw = (0.97 / (1.0 - u)).coerceIn(1.0, 100.0)
    return floor(raw * 100.0).toInt().coerceIn(100, 10_000)
}

private fun crashProgress(cents: Int): Float {
    val multiplier = (cents / 100.0).coerceAtLeast(1.0)
    return (ln(multiplier) / ln(100.0)).coerceIn(0.0, 1.0).toFloat()
}

private fun planePath(): Path = Path().apply {
    moveTo(24f, 0f)
    lineTo(8f, -4f)
    lineTo(-2f, -4f)
    lineTo(-10f, -18f)
    lineTo(-15f, -18f)
    lineTo(-11f, -4f)
    lineTo(-20f, -4f)
    lineTo(-25f, -9f)
    lineTo(-28f, -9f)
    lineTo(-25f, 0f)
    lineTo(-28f, 9f)
    lineTo(-25f, 9f)
    lineTo(-20f, 4f)
    lineTo(-11f, 4f)
    lineTo(-15f, 18f)
    lineTo(-10f, 18f)
    lineTo(-2f, 4f)
    lineTo(8f, 4f)
    close()
}

/**
 * Arcade-style crash chart: a plane climbs a curved path and leaves a trail.
 * The trail turns red when the plane crashes.
 */
@Composable
private fun CrashGraph(
    progress: Float,
    crashed: Boolean,
    modifier: Modifier = Modifier
) {
    val p = progress.coerceIn(0f, 1f)
    Canvas(modifier) {
        val w = size.width
        val h = size.height
        val originX = w * 0.08f
        val originY = h * 0.88f
        val travelX = w * 0.80f
        val climbY = h * 0.74f

        // Background grid.
        val gridColor = LineColor.copy(alpha = 0.7f)
        for (i in 1..4) {
            val gx = w * i / 5f
            drawLine(color = gridColor, start = Offset(gx, 0f), end = Offset(gx, h), strokeWidth = 1.dp.toPx())
            val gy = h * i / 5f
            drawLine(color = gridColor, start = Offset(0f, gy), end = Offset(w, gy), strokeWidth = 1.dp.toPx())
        }

        fun curvePoint(t: Float): Offset {
            val x = originX + travelX * t
            val y = originY - climbY * Math.pow(t.toDouble(), 1.45).toFloat()
            return Offset(x, y)
        }

        // The plane sits on the runway before takeoff and when the round starts.
        if (p > 0f) {
            val trail = Path().apply {
                val steps = 48
                for (i in 0..steps) {
                    val t = p * i / steps
                    val point = curvePoint(t)
                    if (i == 0) moveTo(point.x, point.y) else lineTo(point.x, point.y)
                }
            }
            val trailColor = if (crashed) Vermilion else Amber
            drawPath(
                path = trail,
                color = trailColor.copy(alpha = 0.22f),
                style = Stroke(width = 10.dp.toPx(), cap = StrokeCap.Round)
            )
            drawPath(
                path = trail,
                color = trailColor,
                style = Stroke(width = 3.5.dp.toPx(), cap = StrokeCap.Round)
            )
        }

        val pos = curvePoint(p)
        val dt = 0.002f
        val a = curvePoint((p - dt).coerceAtLeast(0f))
        val b = curvePoint((p + dt).coerceAtMost(1f))
        val dx = (b.x - a.x).coerceAtLeast(0.001f)
        val dy = b.y - a.y
        var angle = Math.toDegrees(atan2(dy.toDouble(), dx.toDouble())).toFloat()
        if (p <= 0.001f) angle = -28f
        if (crashed) angle += 34f

        val scale = h * 0.0065f
        val plane = planePath()
        val planeColor = if (crashed) Vermilion else Paper
        val outline = if (crashed) Vermilion else Amber
        val shadowDx = 2.dp.toPx()
        val shadowDy = 3.dp.toPx()
        val noseDx = 3.dp.toPx()
        val noseDy = 3.dp.toPx()

        // Shadow under the plane.
        withTransform({
            translate(pos.x + shadowDx, pos.y + shadowDy)
            rotate(angle, Offset.Zero)
            scale(scale, scale, Offset.Zero)
        }) {
            drawPath(path = plane, color = Color.Black.copy(alpha = 0.35f))
        }
        withTransform({
            translate(pos.x, pos.y)
            rotate(angle, Offset.Zero)
            scale(scale, scale, Offset.Zero)
        }) {
            drawPath(path = plane, color = planeColor)
            drawPath(path = plane, color = outline, style = Stroke(width = 1.6f))
        }

        // Nose highlight so the plane reads clearly against the dark panel.
        if (!crashed) {
            drawCircle(color = OnAmber, radius = 1.8.dp.toPx(), center = Offset(pos.x + noseDx, pos.y - noseDy))
        }

        // Small burst lines on a crash.
        if (crashed) {
            val burst = Vermilion.copy(alpha = 0.9f)
            val r1 = 12.dp.toPx()
            val r2 = 20.dp.toPx()
            listOf(-70f, -25f, 20f, 65f, 110f).forEach { deg ->
                val rad = Math.toRadians(deg.toDouble()).toFloat()
                val ux = kotlin.math.cos(rad)
                val uy = kotlin.math.sin(rad)
                drawLine(
                    color = burst,
                    start = Offset(pos.x + ux * r1, pos.y + uy * r1),
                    end = Offset(pos.x + ux * r2, pos.y + uy * r2),
                    strokeWidth = 2.dp.toPx(),
                    cap = StrokeCap.Round
                )
            }
        }
    }
}

@Composable
internal fun CrashCard(tokens: Int) {
    var wager by remember { mutableIntStateOf(CHANCE_MIN_WAGER) }
    var activeWager by remember { mutableIntStateOf(0) }
    var multiplierCents by remember { mutableIntStateOf(100) }
    var crashCents by remember { mutableIntStateOf(100) }
    var phase by remember { mutableStateOf(CrashPhase.IDLE) }
    var outcome by remember { mutableStateOf<ChanceOutcome?>(null) }

    LaunchedEffect(tokens) {
        wager = clampWager(tokens, wager)
    }

    fun reset() {
        outcome = null
        phase = CrashPhase.IDLE
        activeWager = 0
        multiplierCents = 100
        crashCents = 100
    }

    fun start() {
        if (phase != CrashPhase.IDLE || tokens < wager || wager < CHANCE_MIN_WAGER) return
        val stake = wager
        MinutesRepo.addTokens(-stake)
        activeWager = stake
        multiplierCents = 100
        crashCents = newCrashCents()
        outcome = null
        phase = CrashPhase.RUNNING
    }

    fun cashOut() {
        if (phase != CrashPhase.RUNNING) return
        val cents = multiplierCents
        val stake = activeWager
        phase = CrashPhase.DONE
        val payout = tokenCap((stake * cents / 100.0).roundToInt().toLong())
        MinutesRepo.addTokens(payout)
        val newBalance = MinutesRepo.tokens.value
        val profit = payout - stake
        outcome = ChanceOutcome(
            won = true,
            headline = "CASHED OUT",
            title = "+$profit scrn points",
            detail = "You cashed out at ${formatMultiplierCents(cents)}. New balance: $newBalance scrn points."
        )
    }

    LaunchedEffect(phase) {
        if (phase != CrashPhase.RUNNING) return@LaunchedEffect
        val startNanos = withFrameNanos { it }
        var lastCents = 100
        while (phase == CrashPhase.RUNNING) {
            val now = withFrameNanos { it }
            if (phase != CrashPhase.RUNNING) break
            val seconds = (now - startNanos) / 1_000_000_000.0
            val cents = floor(exp(0.16 * seconds) * 100.0).toInt().coerceAtLeast(100)
            if (cents >= crashCents) {
                multiplierCents = crashCents
                val stake = activeWager
                outcome = ChanceOutcome(
                    won = false,
                    headline = "FLEW AWAY",
                    title = "You lost $stake scrn points",
                    detail = "The plane flew away at ${formatMultiplierCents(crashCents)}. New balance: ${MinutesRepo.tokens.value} scrn points."
                )
                phase = CrashPhase.DONE
                break
            }
            if (cents != lastCents) {
                multiplierCents = cents
                lastCents = cents
            }
        }
    }

    ChanceGameCard(
        title = "CRASH",
        tag = "CASH OUT ANY TIME",
        tagColor = Vermilion,
        borderColor = Vermilion.copy(alpha = 0.35f),
        outcome = outcome,
        onReset = { reset() },
        resultExtra = {
            Box(
                Modifier
                    .fillMaxWidth()
                    .height(150.dp)
                    .clip(RoundedCornerShape(16.dp))
                    .background(PanelRaised)
                    .border(1.dp, LineColor, RoundedCornerShape(16.dp))
            ) {
                CrashGraph(
                    progress = crashProgress(crashCents),
                    crashed = true,
                    modifier = Modifier.fillMaxWidth().height(150.dp)
                )
                Text(
                    text = "FLEW AWAY AT ${formatMultiplierCents(crashCents)}",
                    color = Vermilion,
                    fontFamily = Display,
                    fontSize = 16.sp,
                    fontWeight = FontWeight.Bold,
                    letterSpacing = 0.8.sp,
                    modifier = Modifier.align(Alignment.TopStart).padding(10.dp)
                )
            }
        }
    ) {
        if (phase == CrashPhase.IDLE) {
            Text(
                text = "Watch the plane climb. The multiplier starts at 1.00x and rises until the plane flies away. Tap Cash out before that to keep your wager times the multiplier. If the plane flies away first, you lose your wager.",
                color = Muted,
                fontSize = 14.sp,
                lineHeight = 20.sp
            )
            Spacer(Modifier.height(12.dp))
            Box(
                Modifier
                    .fillMaxWidth()
                    .height(130.dp)
                    .clip(RoundedCornerShape(16.dp))
                    .background(PanelRaised)
                    .border(1.dp, LineColor, RoundedCornerShape(16.dp))
            ) {
                CrashGraph(
                    progress = 0f,
                    crashed = false,
                    modifier = Modifier.fillMaxWidth().height(130.dp)
                )
                Text(
                    text = "READY FOR TAKEOFF",
                    color = Amber,
                    fontFamily = Display,
                    fontSize = 15.sp,
                    fontWeight = FontWeight.Bold,
                    letterSpacing = 0.8.sp,
                    modifier = Modifier.align(Alignment.TopStart).padding(10.dp)
                )
            }
            Spacer(Modifier.height(14.dp))
            FieldLabel("WAGER · scrn points")
            Spacer(Modifier.height(6.dp))
            WagerInput(tokens = tokens, wager = wager, onWager = { wager = it })
            Spacer(Modifier.height(10.dp))
            BalanceLine(tokens)
            NeedMinimum(tokens)
            Spacer(Modifier.height(14.dp))
            PlayButton(
                text = "Start flight for $wager scrn points",
                enabled = tokens >= wager && tokens >= CHANCE_MIN_WAGER,
                onClick = { start() }
            )
        } else {
            val payoutNow = tokenCap((activeWager * multiplierCents / 100.0).roundToInt().toLong())
            val progress = crashProgress(multiplierCents)

            Box(
                Modifier
                    .fillMaxWidth()
                    .height(220.dp)
                    .clip(RoundedCornerShape(16.dp))
                    .background(PanelRaised)
                    .border(1.dp, LineColor, RoundedCornerShape(16.dp))
            ) {
                CrashGraph(
                    progress = progress,
                    crashed = false,
                    modifier = Modifier.fillMaxWidth().height(220.dp)
                )
                Column(
                    modifier = Modifier.align(Alignment.TopStart).padding(12.dp)
                ) {
                    Text(
                        text = "CURRENT MULTIPLIER",
                        color = Muted,
                        fontSize = 10.sp,
                        fontWeight = FontWeight.SemiBold,
                        letterSpacing = 1.sp
                    )
                    Text(
                        text = formatMultiplierCents(multiplierCents),
                        color = Amber,
                        fontFamily = Display,
                        fontSize = 50.sp,
                        fontWeight = FontWeight.Bold,
                        lineHeight = 48.sp
                    )
                }
                Tag(
                    text = "LIVE",
                    color = WinGreen,
                    modifier = Modifier.align(Alignment.TopEnd).padding(10.dp)
                )
            }
            Spacer(Modifier.height(14.dp))
            Text(
                text = "Wager: $activeWager scrn points. Tap cash out before the plane flies away.",
                color = Muted,
                fontSize = 13.sp
            )
            Spacer(Modifier.height(12.dp))
            Button(
                onClick = { cashOut() },
                modifier = Modifier.fillMaxWidth().height(56.dp),
                shape = RoundedCornerShape(8.dp),
                colors = ButtonDefaults.buttonColors(containerColor = WinGreen, contentColor = Ink)
            ) {
                Text(
                    text = "Cash out $payoutNow scrn points at ${formatMultiplierCents(multiplierCents)}",
                    fontFamily = Display,
                    fontSize = 18.sp,
                    fontWeight = FontWeight.SemiBold,
                    letterSpacing = 0.8.sp
                )
            }
        }
    }
}
