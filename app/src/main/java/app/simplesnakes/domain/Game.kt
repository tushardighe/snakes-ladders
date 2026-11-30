package app.simplesnakes.domain

import kotlinx.serialization.Serializable
import kotlinx.serialization.json.Json
import kotlin.random.Random

/** The fixed board of PRD 5.2: 36 squares, numbered from the bottom-left corner, snaking upward. */
object Board {
    const val SIDE = 6
    const val LAST = SIDE * SIDE

    val LADDERS: Map<Int, Int> = mapOf(3 to 15, 11 to 26, 20 to 33)
    val SNAKES: Map<Int, Int> = mapOf(34 to 19, 28 to 10, 17 to 5)

    /** Where a token landing on [square] is carried to, or null on an ordinary square. */
    fun jump(square: Int): Int? = LADDERS[square] ?: SNAKES[square]

    /** Row of [square], 0 at the bottom. */
    fun row(square: Int): Int = (square - 1) / SIDE

    /** Column of [square], 0 on the left. Even rows run left to right, odd rows right to left. */
    fun column(square: Int): Int {
        val along = (square - 1) % SIDE
        return if (row(square) % 2 == 0) along else SIDE - 1 - along
    }
}

/** [One] is her, or Circle in a two-person game. [Two] is the tablet, or Square. */
@Serializable
enum class Player {
    One, Two;

    val other: Player get() = if (this == One) Two else One
}

object Dice {
    /** A fair roll, 1 to 6, the same for both players. */
    fun roll(random: Random = Random.Default): Int = random.nextInt(1, 7)
}

/**
 * One roll: the token walks from [from] to [landed], and when that is the foot of a ladder or the
 * head of a snake it is then carried to [to]. Otherwise [to] equals [landed].
 */
@Serializable
data class Move(val player: Player, val die: Int, val from: Int, val landed: Int, val to: Int) {
    val jumped: Boolean get() = to != landed
    val climbed: Boolean get() = to > landed
}

/** Everything that is saved about the game (PRD 11). Immutable; [roll] returns the next state. */
@Serializable
data class Game(
    val one: Int = 1,
    val two: Int = 1,
    val turn: Player = Player.One,
    val opponent: Opponent = Opponent.Tablet,
    /** The most recent roll, null before the first. It carries the dice value and the headline. */
    val last: Move? = null,
) {
    val winner: Player?
        get() = when (Board.LAST) {
            one -> Player.One
            two -> Player.Two
            else -> null
        }

    fun position(player: Player): Int = if (player == Player.One) one else two

    /**
     * The player whose turn it is rolls [die]. Reaching or passing the last square wins; a six
     * gives no extra turn.
     */
    fun roll(die: Int): Game {
        require(die in 1..6) { "die $die" }
        check(winner == null) { "the game is over" }
        val from = position(turn)
        val landed = minOf(Board.LAST, from + die)
        val to = Board.jump(landed) ?: landed
        val move = Move(turn, die, from, landed, to)
        return copy(
            one = if (turn == Player.One) to else one,
            two = if (turn == Player.Two) to else two,
            turn = turn.other,
            last = move,
        )
    }
}

/** The saved game as text. A save that cannot be a real game decodes to null (PRD 11). */
object GameCodec {

    private val json = Json { ignoreUnknownKeys = true }

    fun encode(game: Game): String = json.encodeToString(Game.serializer(), game)

    fun decode(text: String): Game? = try {
        json.decodeFromString(Game.serializer(), text).takeIf(::plausible)
    } catch (_: Exception) {
        null
    }

    private fun plausible(game: Game): Boolean {
        fun rests(square: Int) = square in 1..Board.LAST && Board.jump(square) == null
        if (!rests(game.one) || !rests(game.two)) return false
        if (game.one == Board.LAST && game.two == Board.LAST) return false
        val last = game.last ?: return game.one == 1 && game.two == 1 && game.turn == Player.One
        return last.die in 1..6 &&
            last.from in 1 until Board.LAST &&
            last.landed == minOf(Board.LAST, last.from + last.die) &&
            last.to == (Board.jump(last.landed) ?: last.landed) &&
            game.position(last.player) == last.to &&
            game.turn == last.player.other
    }
}
