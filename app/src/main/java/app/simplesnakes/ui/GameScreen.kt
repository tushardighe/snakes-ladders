package app.simplesnakes.ui

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicText
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.rememberTextMeasurer
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import app.simplesnakes.Busy
import app.simplesnakes.GameViewModel
import app.simplesnakes.R
import app.simplesnakes.Said
import app.simplesnakes.UiState
import app.simplesnakes.domain.Opponent
import app.simplesnakes.domain.Player

/** Her one screen (PRD 5). Sizes are mockup pixels through [LocalScale]. */
@Composable
@Suppress("ModifierParameter") // [insets] goes on the layout only; the cards cover the whole screen.
fun GameScreen(state: UiState, vm: GameViewModel, insets: Modifier = Modifier) {
    Box(Modifier.fillMaxSize()) {
        if (state.loaded) Box(insets.fillMaxSize()) { GameLayout(state, vm) }

        Card(visible = state.askNew, onOutside = vm::dismissNewGame) { NewGameCard(vm) }

        // The card keeps its wording while it fades out after New game.
        var finish by remember { mutableStateOf(Player.One to Opponent.Tablet) }
        state.winner?.let { finish = it to state.opponent }
        Card(visible = state.winner != null, onOutside = {}) { FinishCard(finish.first, finish.second, vm) }
    }
}

@Composable
private fun GameLayout(state: UiState, vm: GameViewModel) {
    val s = LocalScale.current
    val rows = Arrangement.spacedBy(s.dp(18))
    BoxWithConstraints(Modifier.fillMaxSize().padding(s.dp(40))) {
        if (maxWidth > maxHeight) {
            // Landscape: the board on the left, everything else in a column on the right.
            val side = minOf(maxHeight, s.dp(770))
            Row(
                Modifier.fillMaxSize(),
                horizontalArrangement = Arrangement.spacedBy(s.dp(36)),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                BoardView(state.one, state.two, state.glideMillis, Modifier.size(side))
                Column(Modifier.weight(1f).fillMaxHeight(), verticalArrangement = rows) {
                    HeadlineRow(state, vm, maxLines = 3, Modifier.fillMaxWidth().height(s.dp(84)))
                    BoxWithConstraints(Modifier.fillMaxWidth().weight(1f)) {
                        val room = maxWidth
                        Column(
                            Modifier.fillMaxSize(),
                            verticalArrangement = Arrangement.SpaceAround,
                            horizontalAlignment = Alignment.CenterHorizontally,
                        ) {
                            WhoIsWhere(state, room)
                            DiceView(state.die, sidePx = 170, paddingPx = 16)
                        }
                    }
                    RollButton(state, vm, Modifier.fillMaxWidth().height(s.dp(100)))
                    ActionButton(stringResource(R.string.new_game), vm::onNewGame, Modifier.fillMaxWidth().height(s.dp(100)))
                }
            }
        } else {
            // Portrait: one column. On a squarer screen the board gives way to keep the rows below it.
            val others = s.dp(84 + 112 + 100) + s.dp(18) * 3
            val side = minOf(maxWidth, maxHeight - others).coerceAtLeast(0.dp)
            Column(Modifier.fillMaxSize(), verticalArrangement = rows, horizontalAlignment = Alignment.CenterHorizontally) {
                HeadlineRow(state, vm, maxLines = 2, Modifier.fillMaxWidth().height(s.dp(84)))
                BoardView(state.one, state.two, state.glideMillis, Modifier.size(side))
                BoxWithConstraints(Modifier.fillMaxWidth().weight(1f)) {
                    val room = maxWidth - s.dp(112 + 64)
                    Row(
                        Modifier.fillMaxSize(),
                        horizontalArrangement = Arrangement.SpaceAround,
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        WhoIsWhere(state, room)
                        DiceView(state.die, sidePx = 112, paddingPx = 10)
                    }
                }
                Row(Modifier.fillMaxWidth().height(s.dp(100)), horizontalArrangement = Arrangement.spacedBy(s.dp(12))) {
                    RollButton(state, vm, Modifier.weight(3f).fillMaxHeight())
                    ActionButton(stringResource(R.string.new_game), vm::onNewGame, Modifier.weight(2f).fillMaxHeight())
                }
            }
        }
    }
}

/** The game's name until there is something to say, then the last roll; the flower on the right. */
@Composable
private fun HeadlineRow(state: UiState, vm: GameViewModel, maxLines: Int, modifier: Modifier) {
    val s = LocalScale.current
    Row(modifier, verticalAlignment = Alignment.CenterVertically) {
        val space = Modifier.weight(1f).fillMaxHeight().padding(end = s.dp(12))
        val said = state.said
        if (said == null) {
            FitText(
                stringResource(R.string.title),
                s.text(34, color = LocalAccent.current, lineHeight = 1.12f),
                space,
                maxLines = 2,
                align = Alignment.CenterStart,
            )
        } else {
            FitText(message(said, state.opponent), s.text(27, lineHeight = 1.1f), space, maxLines = maxLines, align = Alignment.CenterStart)
        }
        HoldFlower(s.dp(76), onHeld = vm::openSetup)
    }
}

/** "You rolled 4." and, once the token is on its way, "A ladder! Up to 15." Numbers stay Western. */
@Composable
private fun message(said: Said, opponent: Opponent): String {
    val move = said.move
    val rolled = stringResource(
        when {
            opponent == Opponent.Person && move.player == Player.One -> R.string.circle_rolled
            opponent == Opponent.Person -> R.string.square_rolled
            move.player == Player.One -> R.string.you_rolled
            else -> R.string.tablet_rolled
        },
        move.die.toString(),
    )
    if (!said.withJump || !move.jumped) return rolled
    val jump = stringResource(if (move.climbed) R.string.ladder_up else R.string.snake_down, move.to.toString())
    return "$rolled $jump"
}

/** Two lines, each starting with a small copy of the token: "You: square 5", "Tablet: square 9". */
@Composable
private fun WhoIsWhere(state: UiState, maxWidth: Dp) {
    val s = LocalScale.current
    val person = state.opponent == Opponent.Person
    val first = stringResource(if (person) R.string.where_circle else R.string.where_you, state.one.toString())
    val second = stringResource(if (person) R.string.where_square else R.string.where_tablet, state.two.toString())

    // Both lines share one size: 32, or the largest smaller size at which the longer one fits.
    val measurer = rememberTextMeasurer()
    val base = s.text(32)
    val room = with(LocalDensity.current) { (maxWidth - s.dp(44 + 16)).toPx() }
    val style = remember(first, second, base, room) {
        var size = base.fontSize.value
        var candidate = base
        repeat(10) {
            candidate = base.copy(fontSize = size.sp, lineHeight = (size * 1.15f).sp)
            if (listOf(first, second).all { measurer.measure(it, candidate, maxLines = 1).size.width <= room }) return@remember candidate
            size *= 0.94f
        }
        candidate
    }

    Column(verticalArrangement = Arrangement.spacedBy(s.dp(14))) {
        val gap = Arrangement.spacedBy(s.dp(16))
        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = gap) {
            Canvas(Modifier.size(s.dp(44))) { drawCircleToken(center, size.minDimension) }
            BasicText(first, style = style, maxLines = 1, softWrap = false)
        }
        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = gap) {
            Canvas(Modifier.size(s.dp(44))) { drawSquareToken(center, size.minDimension, s.dp(9).toPx()) }
            BasicText(second, style = style, maxLines = 1, softWrap = false)
        }
    }
}

/** The dice shows the last roll and is not a button; it is blank before the first roll. */
@Composable
private fun DiceView(face: Int, sidePx: Int, paddingPx: Int) {
    val s = LocalScale.current
    val description = if (face == 0) stringResource(R.string.dice) else stringResource(R.string.dice_shows, face.toString())
    Canvas(Modifier.size(s.dp(sidePx)).semantics { contentDescription = description }) {
        val border = s.dp(6).toPx()
        val radius = s.dp(28).toPx()
        drawRoundRect(Palette.White, cornerRadius = CornerRadius(radius))
        drawRoundRect(
            Palette.Ink,
            Offset(border / 2, border / 2),
            Size(size.width - border, size.height - border),
            CornerRadius(radius - border / 2),
            style = Stroke(border),
        )
        val start = border + s.dp(paddingPx).toPx()
        val cell = (size.width - 2 * start) / 3
        for (dot in DOTS[face]) {
            drawCircle(Palette.Ink, cell * 0.36f, Offset(start + (dot % 3 + 0.5f) * cell, start + (dot / 3 + 0.5f) * cell))
        }
    }
}

/** Which of the nine places on a 3 x 3 grid hold a dot, for a blank dice and for 1 to 6. */
private val DOTS = listOf(
    emptyList(), listOf(4), listOf(0, 8), listOf(0, 4, 8), listOf(0, 2, 6, 8), listOf(0, 2, 4, 6, 8), listOf(0, 2, 3, 5, 6, 8),
)

/**
 * Against the tablet the button fades to 35 percent, and says so in words, while it is not her
 * turn. In a two-person game it names whose roll it is and is always shown at full strength.
 */
@Composable
private fun RollButton(state: UiState, vm: GameViewModel, modifier: Modifier) {
    val person = state.opponent == Opponent.Person
    val label = when {
        person && state.turn == Player.One -> R.string.circle_roll
        person -> R.string.square_roll
        state.busy == Busy.Tablet -> R.string.tablet_playing
        else -> R.string.roll
    }
    val faded = !person && state.busy != Busy.No
    ActionButton(
        stringResource(label),
        vm::onRoll,
        modifier.graphicsLayer { alpha = if (faded) 0.35f else 1f },
        fill = LocalAccent.current,
        textColor = Palette.White,
        border = 0.dp,
        fontPx = 36,
    )
}

/** A centred white card over the dimmed screen, fading in and out over 150 ms. */
@Composable
private fun Card(visible: Boolean, onOutside: () -> Unit, content: @Composable () -> Unit) {
    val s = LocalScale.current
    AnimatedVisibility(visible, enter = fadeIn(tween(150)), exit = fadeOut(tween(150))) {
        Box(
            Modifier
                .fillMaxSize()
                .background(Palette.Scrim)
                .pointerInput(onOutside) { detectTapGestures { onOutside() } },
            contentAlignment = Alignment.Center,
        ) {
            Box(
                Modifier
                    .width(s.dp(640))
                    .clip(RoundedCornerShape(s.dp(40)))
                    .background(Palette.White)
                    // Taps on the card itself are not taps outside it.
                    .pointerInput(Unit) { detectTapGestures { } }
                    .padding(s.dp(48)),
            ) { content() }
        }
    }
}

@Composable
private fun NewGameCard(vm: GameViewModel) {
    val s = LocalScale.current
    Column(
        Modifier.fillMaxWidth(),
        verticalArrangement = Arrangement.spacedBy(s.dp(20)),
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        BasicText(
            stringResource(R.string.new_game_question),
            style = s.text(50, lineHeight = 1.1f).copy(textAlign = TextAlign.Center),
        )
        BasicText(
            stringResource(R.string.new_game_warning),
            style = s.text(30, weight = 700, color = Palette.SecondaryText).copy(textAlign = TextAlign.Center),
        )
        Row(
            Modifier.fillMaxWidth().padding(top = s.dp(12)).height(s.dp(110)),
            horizontalArrangement = Arrangement.spacedBy(s.dp(16)),
        ) {
            val fill = Modifier.weight(1f).fillMaxHeight()
            ActionButton(stringResource(R.string.keep_playing), vm::onKeepPlaying, fill, fontPx = 34)
            ActionButton(
                stringResource(R.string.new_game),
                vm::onConfirmNewGame,
                fill,
                fill = LocalAccent.current,
                textColor = Palette.White,
                border = 0.dp,
                fontPx = 34,
            )
        }
    }
}

/** The same card whoever wins: a flower, a kind line, and New game (PRD 5.7). */
@Composable
private fun FinishCard(winner: Player, opponent: Opponent, vm: GameViewModel) {
    val s = LocalScale.current
    val (title, line) = when {
        opponent == Opponent.Person && winner == Player.One -> R.string.circle_won to R.string.first_to_last
        opponent == Opponent.Person -> R.string.square_won to R.string.first_to_last
        winner == Player.One -> R.string.you_won to R.string.you_reached_first
        else -> R.string.well_played to R.string.tablet_first
    }
    Column(
        Modifier.fillMaxWidth(),
        verticalArrangement = Arrangement.spacedBy(s.dp(18)),
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        Flower(s.dp(140))
        BasicText(
            stringResource(title),
            style = s.text(60, color = LocalAccent.current, lineHeight = 1.1f).copy(textAlign = TextAlign.Center),
        )
        BasicText(
            stringResource(line),
            style = s.text(30, weight = 700, color = Palette.SecondaryText).copy(textAlign = TextAlign.Center),
        )
        ActionButton(
            stringResource(R.string.new_game),
            vm::onConfirmNewGame,
            Modifier.padding(top = s.dp(12)).size(s.dp(330), s.dp(110)),
            fill = LocalAccent.current,
            textColor = Palette.White,
            border = 0.dp,
            fontPx = 36,
        )
    }
}
