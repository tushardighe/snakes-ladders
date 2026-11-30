package app.simplesnakes.ui

import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.snap
import androidx.compose.animation.core.tween
import androidx.compose.animation.core.animateOffsetAsState
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Spacer
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawWithCache
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.RoundRect
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.clipPath
import androidx.compose.ui.graphics.drawscope.withTransform
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.drawText
import androidx.compose.ui.text.rememberTextMeasurer
import app.simplesnakes.R
import app.simplesnakes.domain.Board
import kotlin.math.PI
import kotlin.math.hypot
import kotlin.math.sin

// The board is drawn on the mockup's own measures: a 770 pixel square with a 6 pixel frame, and
// inside the frame a 600 unit drawing for the ladders and snakes (PRD 5.2).
private const val BOARD = 770f
private const val FRAME = 6f
private const val INNER = BOARD - 2 * FRAME
private const val CELL = INNER / Board.SIDE
private const val UNITS = 600f
private const val UNIT_CELL = UNITS / Board.SIDE

private const val CIRCLE = 56f
private const val SQUARE = 52f
private const val SQUARE_BORDER = 10f
private const val HALO = 5f
private const val TOKEN_GAP = 6f

/**
 * The board with both tokens. [one] and [two] are the squares the tokens are on or heading for;
 * they glide there over [glideMillis].
 */
@Composable
fun BoardView(one: Int, two: Int, glideMillis: Int, modifier: Modifier = Modifier) {
    val accent = LocalAccent.current
    val measurer = rememberTextMeasurer()
    val description = stringResource(R.string.board)
    Box(modifier.semantics { contentDescription = description }) {
        Spacer(
            Modifier.matchParentSize().drawWithCache {
                val px = size.minDimension / BOARD
                val unit = px * INNER / UNITS
                val style = textStyle((36 * px).toSp(), lineHeight = 1.2f)
                val numbers = (1..Board.LAST).map { measurer.measure(it.toString(), style) }
                val inside = Path().apply {
                    addRoundRect(RoundRect(FRAME * px, FRAME * px, (BOARD - FRAME) * px, (BOARD - FRAME) * px, CornerRadius(16 * px)))
                }
                val snakes = Board.SNAKES.map { (head, tail) -> Snake(centre(head), centre(tail)) }
                onDrawBehind {
                    clipPath(inside) {
                        drawSquares(px)
                        withTransform({
                            translate(FRAME * px, FRAME * px)
                            scale(unit, unit, Offset.Zero)
                        }) {
                            for ((foot, top) in Board.LADDERS) drawLadder(centre(foot), centre(top))
                            for (snake in snakes) drawSnake(snake, accent)
                        }
                        // Each number sits on a white patch so it reads where a snake or ladder passes behind.
                        for (square in 1..Board.LAST) {
                            val text = numbers[square - 1]
                            val corner = Offset(
                                (FRAME + Board.column(square) * CELL + 6) * px,
                                (FRAME + (Board.SIDE - 1 - Board.row(square)) * CELL + 6) * px,
                            )
                            drawRoundRect(
                                Palette.White.copy(alpha = 0.9f),
                                corner,
                                Size(text.size.width + 18 * px, text.size.height.toFloat()),
                                CornerRadius(12 * px),
                            )
                            drawText(text, topLeft = corner + Offset(9 * px, 0f))
                        }
                    }
                    drawRoundRect(
                        Palette.Ink,
                        Offset(FRAME / 2 * px, FRAME / 2 * px),
                        Size((BOARD - FRAME) * px, (BOARD - FRAME) * px),
                        CornerRadius((22 - FRAME / 2) * px),
                        style = Stroke(FRAME * px),
                    )
                }
            },
        )

        // Two tokens on one square stand side by side, so both stay fully visible.
        val together = one == two
        val glide = if (glideMillis <= 0) snap() else tween<Offset>(glideMillis, easing = FastOutSlowInEasing)
        val circleAt by animateOffsetAsState(
            tokenCentre(one, if (together) -(TOKEN_GAP + SQUARE) / 2 else 0f), glide, label = "circle",
        )
        val squareAt by animateOffsetAsState(
            tokenCentre(two, if (together) (TOKEN_GAP + CIRCLE) / 2 else 0f), glide, label = "square",
        )
        Canvas(Modifier.matchParentSize()) {
            val px = size.minDimension / BOARD
            drawCircleToken(circleAt * px, CIRCLE * px, halo = HALO * px)
            drawSquareToken(squareAt * px, SQUARE * px, SQUARE_BORDER * px, halo = HALO * px)
        }
    }
}

/** The centre of [square] on the 600 unit drawing. */
private fun centre(square: Int) = Offset(
    (Board.column(square) + 0.5f) * UNIT_CELL,
    (Board.SIDE - 1 - Board.row(square) + 0.5f) * UNIT_CELL,
)

/** Where a token on [square] is drawn, in mockup pixels: in the lower half, 10 above the bottom edge. */
private fun tokenCentre(square: Int, shift: Float) = Offset(
    FRAME + (Board.column(square) + 0.5f) * CELL + shift,
    FRAME + (Board.SIDE - Board.row(square)) * CELL - 10 - CIRCLE / 2,
)

private fun DrawScope.drawSquares(px: Float) {
    drawRect(Palette.White)
    for (row in 0 until Board.SIDE) for (column in 0 until Board.SIDE) {
        if ((row + column) % 2 == 1) {
            drawRect(Palette.BoardTint, Offset((FRAME + column * CELL) * px, (FRAME + row * CELL) * px), Size(CELL * px, CELL * px))
        }
    }
    for (i in 1 until Board.SIDE) {
        val at = (FRAME + i * CELL - 1) * px
        drawLine(Palette.SoftLine, Offset(at, 0f), Offset(at, size.height), strokeWidth = 2 * px)
        drawLine(Palette.SoftLine, Offset(0f, at), Offset(size.width, at), strokeWidth = 2 * px)
    }
}

/** Two straight rails 34 apart with a rung about every 42 units. */
private fun DrawScope.drawLadder(foot: Offset, top: Offset) {
    val along = top - foot
    val length = along.getDistance()
    val side = Offset(-along.y, along.x) / length * 17f
    drawLine(Palette.Ink, foot + side, top + side, strokeWidth = 8f, cap = StrokeCap.Round)
    drawLine(Palette.Ink, foot - side, top - side, strokeWidth = 8f, cap = StrokeCap.Round)
    val gaps = (length / 42f).toInt()
    for (i in 1 until gaps) {
        val at = foot + along * (i.toFloat() / gaps)
        drawLine(Palette.Ink, at + side, at - side, strokeWidth = 8f, cap = StrokeCap.Round)
    }
}

/** A snake's shape on the 600 unit drawing: three half-waves of 20 units between head and tail. */
private class Snake(val head: Offset, tail: Offset) {
    val body = Path()
    val dots = ArrayList<Offset>()
    val eyes: List<Offset>

    init {
        val along = tail - head
        val across = Offset(-along.y, along.x) / along.getDistance()
        eyes = listOf(head + across * 9f, head - across * 9f)

        val points = (0..SEGMENTS).map { i ->
            val t = i.toFloat() / SEGMENTS
            head + along * t + across * (20f * sin(3 * PI * t).toFloat())
        }
        body.moveTo(points[0].x, points[0].y)
        for (point in points.drop(1)) body.lineTo(point.x, point.y)

        // A dot every 20 units along the body, starting clear of the head.
        var next = 40f
        var walked = 0f
        for ((from, to) in points.zipWithNext()) {
            val step = hypot(to.x - from.x, to.y - from.y)
            while (next <= walked + step) {
                dots += from + (to - from) * ((next - walked) / step)
                next += 20f
            }
            walked += step
        }
    }

    private companion object {
        const val SEGMENTS = 60
    }
}

private fun DrawScope.drawSnake(snake: Snake, colour: Color) {
    drawPath(snake.body, colour, style = Stroke(24f, cap = StrokeCap.Round, join = StrokeJoin.Round))
    for (dot in snake.dots) drawCircle(Palette.White, 3.5f, dot)
    drawCircle(colour, 24f, snake.head)
    for (eye in snake.eyes) drawCircle(Palette.White, 5f, eye)
}

/** Her token: a solid circle. */
fun DrawScope.drawCircleToken(centre: Offset, diameter: Float, halo: Float = 0f) {
    if (halo > 0f) drawCircle(Palette.White, diameter / 2 + halo, centre)
    drawCircle(Palette.Ink, diameter / 2, centre)
}

/** The tablet's token: a hollow square. */
fun DrawScope.drawSquareToken(centre: Offset, side: Float, border: Float, halo: Float = 0f) {
    fun square(colour: Color, width: Float) =
        drawRect(colour, centre - Offset(width / 2, width / 2), Size(width, width))
    if (halo > 0f) square(Palette.White, side + 2 * halo)
    square(Palette.Ink, side)
    square(Palette.White, side - 2 * border)
}
