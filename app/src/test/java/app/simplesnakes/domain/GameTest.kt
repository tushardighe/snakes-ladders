package app.simplesnakes.domain

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import kotlin.random.Random

class GameTest {

    /** A game with [player] to move from [square]. */
    private fun at(player: Player, square: Int) = Game(
        one = if (player == Player.One) square else 2,
        two = if (player == Player.Two) square else 2,
        turn = player,
    )

    @Test
    fun numberingSnakesUpFromTheBottomLeft() {
        assertEquals(0 to 0, Board.column(1) to Board.row(1))
        assertEquals(5 to 0, Board.column(6) to Board.row(6))
        // 7 is directly above 6.
        assertEquals(5 to 1, Board.column(7) to Board.row(7))
        assertEquals(0 to 1, Board.column(12) to Board.row(12))
        assertEquals(0 to 2, Board.column(13) to Board.row(13))
        // 36 is top-left.
        assertEquals(0 to 5, Board.column(36) to Board.row(36))
        assertEquals(5 to 5, Board.column(31) to Board.row(31))
        assertEquals(36, (1..36).map { Board.column(it) to Board.row(it) }.toSet().size)
    }

    @Test
    fun laddersClimbAndSnakesSlide() {
        val jumps = mapOf(3 to 15, 11 to 26, 20 to 33, 34 to 19, 28 to 10, 17 to 5)
        for ((from, to) in jumps) {
            for (player in Player.entries) {
                val after = at(player, from - 1).roll(1)
                assertEquals(to, after.position(player))
                assertEquals(Move(player, 1, from - 1, from, to), after.last)
                assertEquals(to > from, after.last!!.climbed)
            }
        }
        assertEquals(jumps, Board.LADDERS + Board.SNAKES)
        assertTrue(Board.LADDERS.all { (from, to) -> to > from })
        assertTrue(Board.SNAKES.all { (from, to) -> to < from })
    }

    @Test
    fun anOrdinarySquareIsJustAStep() {
        val after = Game().roll(3)
        assertEquals(4, after.one)
        assertEquals(1, after.two)
        assertEquals(false, after.last!!.jumped)
    }

    @Test
    fun sheGoesFirstAndTurnsAlternateEvenOnASix() {
        var game = Game()
        assertEquals(Player.One, game.turn)
        game = game.roll(6)
        assertEquals(Player.Two, game.turn)
        game = game.roll(6)
        assertEquals(Player.One, game.turn)
        assertEquals(7 to 7, game.one to game.two)
    }

    @Test
    fun reachingOrPassingTheLastSquareWins() {
        assertEquals(Player.One, at(Player.One, 35).roll(1).winner)
        val passed = at(Player.One, 33).roll(6)
        assertEquals(Player.One, passed.winner)
        assertEquals(36, passed.one)
        assertEquals(36, passed.last!!.landed)
        assertEquals(Player.Two, at(Player.Two, 31).roll(5).winner)
        assertNull(at(Player.One, 30).roll(5).winner)
    }

    @Test(expected = IllegalStateException::class)
    fun nobodyRollsAfterTheFinish() {
        at(Player.One, 35).roll(1).roll(1)
    }

    @Test
    fun theDiceAreFair() {
        val random = Random(20261130)
        val counts = IntArray(7)
        repeat(10_000) { counts[Dice.roll(random)]++ }
        assertEquals(0, counts[0])
        for (face in 1..6) assertTrue("face $face came up ${counts[face]} times", counts[face] in 1500..1850)
    }

    @Test
    fun aGameSurvivesSaving() {
        var game = Game(opponent = Opponent.Person)
        assertEquals(game, GameCodec.decode(GameCodec.encode(game)))
        val random = Random(7)
        while (game.winner == null) {
            game = game.roll(Dice.roll(random))
            assertEquals(game, GameCodec.decode(GameCodec.encode(game)))
        }
        assertNotNull(game.winner)
    }

    @Test
    fun aDamagedSaveIsRejected() {
        for (text in listOf(
            "",
            "{",
            "not a game",
            """{"one":0}""",
            """{"one":37,"two":1}""",
            // Nobody rests at the foot of a ladder.
            """{"one":3,"two":1,"turn":"Two","last":{"player":"One","die":2,"from":1,"landed":3,"to":3}}""",
            // A position with no roll behind it.
            """{"one":9,"two":4}""",
            """{"one":5,"two":1,"turn":"Two","last":{"player":"One","die":7,"from":1,"landed":5,"to":5}}""",
            """{"one":5,"two":1,"turn":"One","last":{"player":"One","die":4,"from":1,"landed":5,"to":5}}""",
        )) assertNull(text, GameCodec.decode(text))
    }
}
