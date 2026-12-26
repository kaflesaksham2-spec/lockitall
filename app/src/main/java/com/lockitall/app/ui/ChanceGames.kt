package com.lockitall.app.ui

import androidx.compose.foundation.BorderStroke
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
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.runtime.withFrameNanos
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.lockitall.app.data.MinutesRepo
import java.util.Locale
import kotlin.math.exp
import kotlin.math.floor
import kotlin.math.roundToInt
import kotlin.random.Random

private const val CHANCE_MIN_WAGER = 50
private val CHANCE_WAGERS = listOf(50, 100, 200)

internal data class ChanceOutcome(
    val won: Boolean,
    val headline: String,
    val title: String,
    val detail: String,
    val accent: Color? = null
)

private fun affordableWager(tokens: Int, wager: Int): Int = when {
    tokens >= wager -> wager
    tokens >= 100 && wager > 100 -> 100
    else -> 50
}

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
    content: @Composable ColumnScope.() -> Unit
) {
    Surface(
        color = Panel,
        shape = RoundedCornerShape(12.dp),
        border = BorderStroke(1.dp, borderColor),
        modifier = Modifier.fillMaxWidth()
    ) {
        val current = outcome
        if (current != null) {
            Box(Modifier.fillMaxWidth().padding(18.dp), contentAlignment = Alignment.Center) {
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

@Composable
private fun WagerRow(tokens: Int, wager: Int, onWager: (Int) -> Unit) {
    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
        CHANCE_WAGERS.forEach { amount ->
            WagerOption(
                label = amount.toString(),
                selected = wager == amount,
                enabled = tokens >= amount,
                onClick = { onWager(amount) },
                modifier = Modifier.weight(1f)
            )
        }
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
            text = "You need at least $CHANCE_MIN_WAGER scrn points to play. Earn some in Habits or Arcade first.",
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
    var wager by remember { mutableIntStateOf(50) }
    var activeWager by remember { mutableIntStateOf(0) }
    var deck by remember { mutableStateOf(emptyList<PlayingCard>()) }
    var player by remember { mutableStateOf(emptyList<PlayingCard>()) }
    var dealer by remember { mutableStateOf(emptyList<PlayingCard>()) }
    var phase by remember { mutableStateOf(BlackjackPhase.IDLE) }
    var showDealer by remember { mutableStateOf(false) }
    var outcome by remember { mutableStateOf<ChanceOutcome?>(null) }

    LaunchedEffect(tokens) {
        wager = affordableWager(tokens, wager)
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
        var detail: String
        var accent: Color? = null

        when {
            playerTotal > 21 -> {
                headline = "YOU LOSE"
                title = "You lost $stake scrn points"
                detail = "You went over 21. Dealer $dealerTotal, you $playerTotal. New balance: ${MinutesRepo.tokens.value} scrn points."
            }
            playerNatural && dealerNatural -> {
                payout = stake
                headline = "PUSH"
                title = "Your wager is returned"
                detail = "Both hands have blackjack. New balance: ${MinutesRepo.tokens.value} scrn points."
                accent = Amber
            }
            playerNatural -> {
                val profit = stake * 3 / 2
                payout = stake + profit
                won = true
                headline = "BLACKJACK!"
                title = "+$profit scrn points"
                detail = "Dealer $dealerTotal, you $playerTotal. Blackjack pays 3:2. New balance: ${MinutesRepo.tokens.value} scrn points."
            }
            dealerNatural -> {
                headline = "YOU LOSE"
                title = "You lost $stake scrn points"
                detail = "Dealer has blackjack. Dealer $dealerTotal, you $playerTotal. New balance: ${MinutesRepo.tokens.value} scrn points."
            }
            dealerTotal > 21 -> {
                payout = stake * 2
                won = true
                headline = "YOU WIN!"
                title = "+$stake scrn points"
                detail = "Dealer busted with $dealerTotal. You have $playerTotal. New balance: ${MinutesRepo.tokens.value} scrn points."
            }
            playerTotal > dealerTotal -> {
                payout = stake * 2
                won = true
                headline = "YOU WIN!"
                title = "+$stake scrn points"
                detail = "Dealer $dealerTotal, you $playerTotal. New balance: ${MinutesRepo.tokens.value} scrn points."
            }
            playerTotal == dealerTotal -> {
                payout = stake
                headline = "PUSH"
                title = "Your wager is returned"
                detail = "Dealer $dealerTotal, you $playerTotal. New balance: ${MinutesRepo.tokens.value} scrn points."
                accent = Amber
            }
            else -> {
                headline = "YOU LOSE"
                title = "You lost $stake scrn points"
                detail = "Dealer $dealerTotal, you $playerTotal. New balance: ${MinutesRepo.tokens.value} scrn points."
            }
        }

        if (payout > 0) MinutesRepo.addTokens(payout)

        // Put the real new balance in the detail after the payout is applied.
        val newBalance = MinutesRepo.tokens.value
        detail = when {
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
        if (phase != BlackjackPhase.IDLE || tokens < wager) return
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
            WagerRow(tokens = tokens, wager = wager, onWager = { wager = it })
            Spacer(Modifier.height(10.dp))
            BalanceLine(tokens)
            NeedMinimum(tokens)
            Spacer(Modifier.height(14.dp))
            PlayButton(text = "Deal cards", enabled = tokens >= wager, onClick = { deal() })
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
    var wager by remember { mutableIntStateOf(50) }
    var activeWager by remember { mutableIntStateOf(0) }
    var mines by remember { mutableStateOf(emptySet<Int>()) }
    var revealed by remember { mutableStateOf(emptySet<Int>()) }
    var phase by remember { mutableStateOf(MinesPhase.IDLE) }
    var outcome by remember { mutableStateOf<ChanceOutcome?>(null) }

    LaunchedEffect(tokens) {
        wager = affordableWager(tokens, wager)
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
        if (phase != MinesPhase.IDLE || tokens < wager) return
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
            WagerRow(tokens = tokens, wager = wager, onWager = { wager = it })
            Spacer(Modifier.height(10.dp))
            BalanceLine(tokens)
            NeedMinimum(tokens)
            Spacer(Modifier.height(14.dp))
            PlayButton(text = "Start digging", enabled = tokens >= wager, onClick = { start() })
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
                            val shape = RoundedCornerShape(6.dp)
                            Box(
                                modifier = Modifier
                                    .weight(1f)
                                    .aspectRatio(1f)
                                    .clip(shape)
                                    .background(if (safe) WinGreen.copy(alpha = 0.18f) else PanelRaised)
                                    .border(
                                        width = 1.dp,
                                        color = if (safe) WinGreen.copy(alpha = 0.7f) else LineStrong,
                                        shape = shape
                                    )
                                    .clickable(enabled = !safe) { reveal(index) },
                                contentAlignment = Alignment.Center
                            ) {
                                Text(
                                    text = if (safe) "SAFE" else "?",
                                    color = if (safe) WinGreen else Faint,
                                    fontFamily = Display,
                                    fontSize = 12.sp,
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
    DiceBet.SEVEN -> wager * 144 / 25
    else -> wager * 23 / 10
}

@Composable
internal fun DiceCard(tokens: Int) {
    var wager by remember { mutableIntStateOf(50) }
    var bet by remember { mutableStateOf(DiceBet.UNDER) }
    var outcome by remember { mutableStateOf<ChanceOutcome?>(null) }

    LaunchedEffect(tokens) {
        wager = affordableWager(tokens, wager)
    }

    fun roll() {
        if (outcome != null || tokens < wager) return
        val stake = wager
        MinutesRepo.addTokens(-stake)
        val die1 = Random.nextInt(1, 7)
        val die2 = Random.nextInt(1, 7)
        val sum = die1 + die2
        val won = when (bet) {
            DiceBet.UNDER -> sum < 7
            DiceBet.SEVEN -> sum == 7
            DiceBet.OVER -> sum > 7
        }
        if (won) {
            MinutesRepo.addTokens(dicePayout(bet, stake))
        }
        val newBalance = MinutesRepo.tokens.value
        val payout = if (won) dicePayout(bet, stake) else 0
        val profit = payout - stake
        outcome = ChanceOutcome(
            won = won,
            headline = if (won) "YOU WIN!" else "YOU LOSE",
            title = if (won) "+$profit scrn points" else "You lost $stake scrn points",
            detail = "You rolled $die1 + $die2 = $sum. You bet ${bet.label}. New balance: $newBalance scrn points."
        )
    }

    ChanceGameCard(
        title = "DICE",
        tag = "2 DICE",
        tagColor = Amber,
        outcome = outcome,
        onReset = { outcome = null }
    ) {
        Text(
            text = "Two dice decide the roll. Under 7 or Over 7 wins on 15 of 36 rolls and pays 2.30x. Exactly 7 wins on 6 of 36 rolls and pays 5.76x. The payout includes your wager.",
            color = Muted,
            fontSize = 14.sp,
            lineHeight = 20.sp
        )
        Spacer(Modifier.height(14.dp))
        FieldLabel("YOUR BET")
        Spacer(Modifier.height(6.dp))
        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            DiceBet.entries.forEach { option ->
                WagerOption(
                    label = option.label,
                    selected = bet == option,
                    enabled = true,
                    onClick = { bet = option },
                    modifier = Modifier.weight(1f),
                    fontSize = 15.sp
                )
            }
        }
        Spacer(Modifier.height(12.dp))
        FieldLabel("WAGER · scrn points")
        Spacer(Modifier.height(6.dp))
        WagerRow(tokens = tokens, wager = wager, onWager = { wager = it })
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
        PlayButton(text = "Roll dice", enabled = tokens >= wager, onClick = { roll() })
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

@Composable
internal fun CrashCard(tokens: Int) {
    var wager by remember { mutableIntStateOf(50) }
    var activeWager by remember { mutableIntStateOf(0) }
    var multiplierCents by remember { mutableIntStateOf(100) }
    var crashCents by remember { mutableIntStateOf(100) }
    var phase by remember { mutableStateOf(CrashPhase.IDLE) }
    var outcome by remember { mutableStateOf<ChanceOutcome?>(null) }

    LaunchedEffect(tokens) {
        wager = affordableWager(tokens, wager)
    }

    fun reset() {
        outcome = null
        phase = CrashPhase.IDLE
        activeWager = 0
        multiplierCents = 100
        crashCents = 100
    }

    fun start() {
        if (phase != CrashPhase.IDLE || tokens < wager) return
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
                    headline = "CRASHED",
                    title = "You lost $stake scrn points",
                    detail = "The multiplier crashed at ${formatMultiplierCents(crashCents)}. New balance: ${MinutesRepo.tokens.value} scrn points."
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
        onReset = { reset() }
    ) {
        if (phase == CrashPhase.IDLE) {
            Text(
                text = "The multiplier starts at 1.00x and rises until it crashes. Tap Cash out before the crash to keep your wager times the multiplier. If it crashes first, you lose your wager.",
                color = Muted,
                fontSize = 14.sp,
                lineHeight = 20.sp
            )
            Spacer(Modifier.height(14.dp))
            FieldLabel("WAGER · scrn points")
            Spacer(Modifier.height(6.dp))
            WagerRow(tokens = tokens, wager = wager, onWager = { wager = it })
            Spacer(Modifier.height(10.dp))
            BalanceLine(tokens)
            NeedMinimum(tokens)
            Spacer(Modifier.height(14.dp))
            PlayButton(text = "Start flight", enabled = tokens >= wager, onClick = { start() })
        } else {
            val payoutNow = tokenCap((activeWager * multiplierCents / 100.0).roundToInt().toLong())
            val progress = ((multiplierCents - 100) / 900f).coerceIn(0.02f, 1f)

            Text(
                text = "CURRENT MULTIPLIER",
                color = Muted,
                fontSize = 11.sp,
                fontWeight = FontWeight.SemiBold,
                letterSpacing = 1.sp
            )
            Spacer(Modifier.height(6.dp))
            Text(
                text = formatMultiplierCents(multiplierCents),
                color = Amber,
                fontFamily = Display,
                fontSize = 58.sp,
                fontWeight = FontWeight.Bold,
                lineHeight = 56.sp,
                textAlign = TextAlign.Center,
                modifier = Modifier.fillMaxWidth()
            )
            Spacer(Modifier.height(12.dp))
            Box(
                Modifier
                    .fillMaxWidth()
                    .height(8.dp)
                    .clip(RoundedCornerShape(4.dp))
                    .background(PanelRaised)
            ) {
                Box(
                    Modifier
                        .fillMaxWidth(progress)
                        .fillMaxHeight()
                        .background(Amber)
                )
            }
            Spacer(Modifier.height(14.dp))
            Text(
                text = "Wager: $activeWager scrn points. It can crash at any moment.",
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
                    text = "Cash out $payoutNow scrn points",
                    fontFamily = Display,
                    fontSize = 19.sp,
                    fontWeight = FontWeight.SemiBold,
                    letterSpacing = 0.8.sp
                )
            }
        }
    }
}
