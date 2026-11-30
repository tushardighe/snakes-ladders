package app.simplesnakes.ui

import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.snap
import androidx.compose.animation.core.tween
import androidx.compose.animation.core.animateFloatAsState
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
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.geometry.RoundRect
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Paint
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.clipPath
import androidx.compose.ui.graphics.drawscope.drawIntoCanvas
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

private const val CIRCLE = 76f
private const val SQUARE = 70f
private const val SQUARE_BORDER = 10f
private const val HALO = 4f
private const val TOKEN_GAP = 6f

/** Two tokens on one square shrink to this, so the pair still fits inside it. */
private const val SHARED = 0.75f

/** The size of the numbers, which fill their squares, and how tall a digit is as a share of that size. */
private const val NUMBER = 84f
private const val DIGIT_HEIGHT = 0.7f

/** How strongly the ladders and snakes are painted, under the numbers. */
private const val FADE = 0.55f

// Where a ladder's foot and top and the tip of a snake's tail sit in their squares, as fractions of
// the square from its top-left corner: all at its edges, so they show beside the number.
private val LADDER_FOOT = Offset(0.5f, 0.9f)
private val LADDER_TOP = Offset(0.5f, 0.14f)
private val SNAKE_TAIL = Offset(0.86f, 0.88f)

/**
 * How far two ladders' feet and tops are moved sideways, by the square at the foot. The ladder from
 * 3 leaves room beside it for the tail that ends on 10; the ladder from 20 stands more upright, so
 * the snake from 34 crosses it instead of lying along it.
 */
private val LADDER_SHIFT = mapOf(3 to (-0.1f to -0.1f), 20 to (-0.15f to 0.15f))

/** Where a snake's head sits in its square, the size of its waves and how many half-waves it has. */
private class Bend(val head: Offset, val size: Float, val halfWaves: Int)

/** Each snake by the square its head is on, shaped so that no snake hides a head or lies along a ladder. */
private val BENDS = mapOf(
    34 to Bend(Offset(0.66f, 0.7f), 20f, 3),
    28 to Bend(Offset(0.4f, 0.72f), -12f, 2),
    17 to Bend(Offset(0.66f, 0.7f), 20f, 3),
)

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
                val style = textStyle((NUMBER * px).toSp(), color = Palette.Number, lineHeight = 1.05f)
                val edge = style.copy(color = Palette.White, drawStyle = Stroke(5 * px, join = StrokeJoin.Round))
                val numbers = (1..Board.LAST).map { measurer.measure(it.toString(), style) }
                val edges = (1..Board.LAST).map { measurer.measure(it.toString(), edge) }
                val faded = Paint().apply { alpha = FADE }
                val inside = Path().apply {
                    addRoundRect(RoundRect(FRAME * px, FRAME * px, (BOARD - FRAME) * px, (BOARD - FRAME) * px, CornerRadius(16 * px)))
                }
                val snakes = Board.SNAKES.map { (head, tail) ->
                    val bend = BENDS.getValue(head)
                    Snake(place(head, bend.head), place(tail, SNAKE_TAIL), bend.size, bend.halfWaves)
                }
                onDrawBehind {
                    clipPath(inside) {
                        drawSquares(px)
                        // The ladders and snakes are painted together as one faded layer, so the numbers
                        // on top of them stay the strongest thing in each square.
                        drawIntoCanvas { it.saveLayer(Rect(Offset.Zero, size), faded) }
                        withTransform({
                            translate(FRAME * px, FRAME * px)
                            scale(unit, unit, Offset.Zero)
                        }) {
                            for ((foot, top) in Board.LADDERS) {
                                val (atFoot, atTop) = LADDER_SHIFT[foot] ?: (0f to 0f)
                                drawLadder(
                                    place(foot, LADDER_FOOT + Offset(atFoot, 0f)),
                                    place(top, LADDER_TOP + Offset(atTop, 0f)),
                                )
                            }
                            for (snake in snakes) drawSnakeBody(snake, accent)
                            for (snake in snakes) drawSnakeHead(snake, accent)
                        }
                        drawIntoCanvas { it.restore() }
                        // Each number fills its square, over the ladders and snakes, with a thin white edge.
                        // A square with a token on it shows the token instead of its number.
                        for (square in 1..Board.LAST) {
                            if (square == one || square == two) continue
                            val text = numbers[square - 1]
                            val middle = Offset(
                                (FRAME + (Board.column(square) + 0.5f) * CELL) * px,
                                (FRAME + (Board.SIDE - 1 - Board.row(square) + 0.5f) * CELL) * px,
                            )
                            val digitMiddle = text.firstBaseline - NUMBER * px * DIGIT_HEIGHT / 2
                            val topLeft = middle - Offset(text.size.width / 2f, digitMiddle)
                            drawText(edges[square - 1], topLeft = topLeft)
                            drawText(text, topLeft = topLeft)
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

        // Two tokens on one square stand side by side, a little smaller, so both stay fully visible.
        val together = one == two
        val glide = if (glideMillis <= 0) snap() else tween<Offset>(glideMillis, easing = FastOutSlowInEasing)
        val circleAt by animateOffsetAsState(
            tokenCentre(one, if (together) -(TOKEN_GAP + SQUARE * SHARED) / 2 else 0f), glide, label = "circle",
        )
        val squareAt by animateOffsetAsState(
            tokenCentre(two, if (together) (TOKEN_GAP + CIRCLE * SHARED) / 2 else 0f), glide, label = "square",
        )
        val shrink by animateFloatAsState(if (together) SHARED else 1f, tween(200), label = "shared")
        Canvas(Modifier.matchParentSize()) {
            val px = size.minDimension / BOARD
            val token = px * shrink
            drawCircleToken(circleAt * px, CIRCLE * token, halo = HALO * token)
            drawSquareToken(squareAt * px, SQUARE * token, SQUARE_BORDER * token, halo = HALO * token)
        }
    }
}

/** The point [within] the square numbered [square], on the 600 unit drawing. */
private fun place(square: Int, within: Offset) = Offset(
    (Board.column(square) + within.x) * UNIT_CELL,
    (Board.SIDE - 1 - Board.row(square) + within.y) * UNIT_CELL,
)

/** Where a token on [square] is drawn, in mockup pixels: in the middle of the square. */
private fun tokenCentre(square: Int, shift: Float) = Offset(
    FRAME + (Board.column(square) + 0.5f) * CELL + shift,
    FRAME + (Board.SIDE - Board.row(square) - 0.5f) * CELL,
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
        drawLine(Palette.SoftLine, Offset(at, 0f), Offset(at, size.height), strokeWidth = 3 * px)
        drawLine(Palette.SoftLine, Offset(0f, at), Offset(size.width, at), strokeWidth = 3 * px)
    }
}

/**
 * Two straight rails 42 apart with a rung about every 40 units: wood with a dark outline, on a white
 * casing that keeps it apart from whatever it crosses.
 */
private fun DrawScope.drawLadder(foot: Offset, top: Offset) {
    val along = top - foot
    val length = along.getDistance()
    val side = Offset(-along.y, along.x) / length * 21f
    val gaps = (length / 40f).toInt()
    val rungs = (1 until gaps).map { foot + along * (it.toFloat() / gaps) }

    fun layer(colour: Color, rail: Float, rung: Float) {
        for (at in rungs) drawLine(colour, at + side, at - side, strokeWidth = rung)
        drawLine(colour, foot + side, top + side, strokeWidth = rail, cap = StrokeCap.Round)
        drawLine(colour, foot - side, top - side, strokeWidth = rail, cap = StrokeCap.Round)
    }
    layer(Palette.White, rail = 24f, rung = 22f)
    layer(Palette.Ink, rail = 15f, rung = 13f)
    layer(Palette.Wood, rail = 7f, rung = 5f)
}

/**
 * A snake's shape on the 600 unit drawing: [halfWaves] half-waves of [bend] units between head and
 * tail, a body that narrows to a point at the tail, and a head that faces away from the body.
 */
private class Snake(val head: Offset, tail: Offset, bend: Float, halfWaves: Int) {
    val body = Path()
    val dots = ArrayList<Offset>()
    val eyes: List<Offset>
    val pupils: List<Offset>
    val tongue = Path()

    init {
        val along = tail - head
        val across = Offset(-along.y, along.x) / along.getDistance()
        val points = (0..SEGMENTS).map { i ->
            val t = i.toFloat() / SEGMENTS
            head + along * t + across * (bend * sin(halfWaves * PI * t).toFloat())
        }

        // The outline: down one side of the centre line and back up the other.
        val left = ArrayList<Offset>()
        val right = ArrayList<Offset>()
        for (i in points.indices) {
            val heading = unit(points[minOf(i + 1, SEGMENTS)] - points[maxOf(i - 1, 0)])
            val normal = Offset(-heading.y, heading.x) * halfWidth(i.toFloat() / SEGMENTS)
            left += points[i] + normal
            right += points[i] - normal
        }
        body.moveTo(left[0].x, left[0].y)
        for (point in left.drop(1) + right.reversed()) body.lineTo(point.x, point.y)
        body.close()

        // A dot every 26 units along the body, from clear of the head to where the tail narrows.
        var next = 46f
        var walked = 0f
        for ((i, pair) in points.zipWithNext().withIndex()) {
            val (from, to) = pair
            val step = hypot(to.x - from.x, to.y - from.y)
            while (next <= walked + step) {
                if (i < SEGMENTS * TAPER_FROM) dots += from + (to - from) * ((next - walked) / step)
                next += 26f
            }
            walked += step
        }

        val forward = unit(points[0] - points[1])
        val sideways = Offset(-forward.y, forward.x)
        eyes = listOf(head + forward * 5f + sideways * 12f, head + forward * 5f - sideways * 12f)
        pupils = eyes.map { it + forward * 3f }
        val fork = head + forward * 42f
        tongue.moveTo(head.x, head.y)
        tongue.lineTo(fork.x, fork.y)
        for (tip in listOf(fork + forward * 10f + sideways * 8f, fork + forward * 10f - sideways * 8f)) {
            tongue.moveTo(fork.x, fork.y)
            tongue.lineTo(tip.x, tip.y)
        }
    }

    private fun unit(v: Offset) = v / v.getDistance()

    /** 13 units for most of the body, then narrowing to 3 at the tip of the tail. */
    private fun halfWidth(t: Float) =
        if (t <= TAPER_FROM) 13f else 13f - 10f * (t - TAPER_FROM) / (1f - TAPER_FROM)

    private companion object {
        const val SEGMENTS = 60
        const val TAPER_FROM = 0.65f
    }
}

// White casing, dark outline, then the colour: the snake reads on any square and over a ladder.
private fun DrawScope.drawSnakeBody(snake: Snake, colour: Color) {
    val round = StrokeJoin.Round
    drawPath(snake.body, Palette.White, style = Stroke(20f, join = round))
    drawPath(snake.body, Palette.Ink, style = Stroke(10f, join = round))
    drawPath(snake.body, colour)
    for (dot in snake.dots) drawCircle(Palette.White, 4.5f, dot)
}

private fun DrawScope.drawSnakeHead(snake: Snake, colour: Color) {
    drawCircle(Palette.White, 36f, snake.head)
    drawPath(snake.tongue, Palette.Ink, style = Stroke(5f, cap = StrokeCap.Round, join = StrokeJoin.Round))
    drawCircle(Palette.Ink, 31f, snake.head)
    drawCircle(colour, 26f, snake.head)
    for (eye in snake.eyes) drawCircle(Palette.White, 9f, eye)
    for (pupil in snake.pupils) drawCircle(Palette.Ink, 5f, pupil)
}

/** Her token: a blue disc with a dark rim. */
fun DrawScope.drawCircleToken(centre: Offset, diameter: Float, halo: Float = 0f) {
    if (halo > 0f) drawCircle(Palette.White, diameter / 2 + halo, centre)
    drawCircle(Palette.Ink, diameter / 2, centre)
    drawCircle(Palette.TokenBlue, diameter * 0.39f, centre)
}

/** The tablet's token: a yellow square with a thick dark border. */
fun DrawScope.drawSquareToken(centre: Offset, side: Float, border: Float, halo: Float = 0f) {
    fun square(colour: Color, width: Float) =
        drawRect(colour, centre - Offset(width / 2, width / 2), Size(width, width))
    if (halo > 0f) square(Palette.White, side + 2 * halo)
    square(Palette.Ink, side)
    square(Palette.Strong, side - 2 * border)
}
