package app.simplesnakes

import android.app.Application
import android.os.SystemClock
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import app.simplesnakes.domain.Dice
import app.simplesnakes.domain.FetchError
import app.simplesnakes.domain.Game
import app.simplesnakes.domain.GameCodec
import app.simplesnakes.domain.Move
import app.simplesnakes.domain.Opponent
import app.simplesnakes.domain.Player
import app.simplesnakes.domain.SettingLine
import app.simplesnakes.domain.Settings
import app.simplesnakes.domain.SheetCache
import app.simplesnakes.domain.SheetSettings
import app.simplesnakes.platform.FetchResult
import app.simplesnakes.platform.SheetFetcher
import app.simplesnakes.platform.Sounds
import app.simplesnakes.platform.Storage
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import kotlinx.coroutines.withTimeoutOrNull
import kotlin.random.Random

enum class Screen { Game, Setup }

/** Why Roll is not taking taps: her own token is still moving, or the tablet is playing. */
enum class Busy { No, Own, Tablet }

/** The headline's message: a roll, and whether its ladder or snake has been announced yet. */
data class Said(val move: Move, val withJump: Boolean)

/** What the Setup screen shows about the sheet. */
data class SetupState(
    val link: String = "",
    val fetching: Boolean = false,
    val fetchedAt: Long = 0,
    val error: FetchError? = null,
    val lines: List<SettingLine> = emptyList(),
)

/**
 * What is on screen. While a move is being shown this runs behind the saved game: the tokens, the
 * dice and the headline catch up with it step by step.
 */
data class UiState(
    /** False until the saved game has been read. */
    val loaded: Boolean = false,
    /** The opponent of the game being played, which is not always the one in the settings. */
    val opponent: Opponent = Opponent.Tablet,
    val one: Int = 1,
    val two: Int = 1,
    /** The face the dice shows, 0 for blank. */
    val die: Int = 0,
    /** How long the tokens take to reach [one] and [two]; 0 places them at once. */
    val glideMillis: Int = 0,
    val said: Said? = null,
    val turn: Player = Player.One,
    val busy: Busy = Busy.No,
    val winner: Player? = null,
    val settings: Settings = Settings(),
    val screen: Screen = Screen.Game,
    /** The "Start a new game?" card is showing. */
    val askNew: Boolean = false,
    val setup: SetupState = SetupState(),
)

class GameViewModel(app: Application) : AndroidViewModel(app) {

    private val storage = Storage(app)
    private val sounds = Sounds()

    // Saves run one at a time, in order, and are not cancelled when the screen goes away.
    private val saver = CoroutineScope(SupervisorJob() + Dispatchers.IO.limitedParallelism(1))

    private val _state = MutableStateFlow(UiState())
    val state: StateFlow<UiState> = _state.asStateFlow()

    /** The game as saved. It is always at rest: in a game against the tablet it is her turn or over. */
    private var game: Game? = null

    private var showing: Job? = null

    /** Set by a rotation: the move being shown completes at once (PRD 5.9). */
    private val hurry = MutableStateFlow(false)

    private var sheet = SheetCache()
    private var loaded = false
    private var fetch: Job? = null
    private val lastTap = HashMap<String, Long>()

    init {
        viewModelScope.launch {
            val (cache, saved) = withContext(Dispatchers.IO) { storage.readSheet() to storage.readGame() }
            sheet = cache
            publishSheet()
            loaded = true
            // No save, or a damaged one, is a fresh game (PRD 11).
            var start = saved?.let(GameCodec::decode) ?: Game(opponent = _state.value.settings.opponent)
            // A save never stops on the tablet's turn, but if one did, the tablet plays it now.
            if (start.opponent == Opponent.Tablet && start.turn == Player.Two && start.winner == null) {
                start = start.roll(Dice.roll())
                save(start)
            }
            game = start
            rest(start)
            fetchIfStale()
        }
    }

    // ---- Playing ----

    /**
     * Her one move. The dice for her roll, and for the tablet's answer, are thrown and the result
     * saved straight away, so closing the app at any moment leaves a finished turn. The screen then
     * plays it back at a pace she can follow.
     */
    fun onRoll() {
        val before = game ?: return
        if (_state.value.busy != Busy.No || before.winner != null || !accept("roll")) return
        click()
        var after = before.roll(Dice.roll())
        val moves = mutableListOf(after.last!!)
        if (after.opponent == Opponent.Tablet && after.winner == null) {
            after = after.roll(Dice.roll())
            moves += after.last!!
        }
        game = after
        save(after)
        showing = viewModelScope.launch {
            for (move in moves) show(move, after.opponent)
            rest(after)
            // A gentle chime for her win, or for either player of a two-person game. Never a sad sound.
            val cheer = after.winner == Player.One || (after.winner != null && after.opponent == Opponent.Person)
            if (cheer && _state.value.settings.sounds) sounds.chime()
        }
    }

    /** Plays one roll on screen: the tumbling dice, the walk square by square, then any ladder or snake. */
    private suspend fun show(move: Move, opponent: Opponent) {
        if (opponent == Opponent.Tablet && move.player == Player.Two) {
            _state.update { it.copy(busy = Busy.Tablet) }
            delay(TABLET_WAITS_MILLIS * pace)
        } else {
            _state.update { it.copy(busy = Busy.Own) }
        }
        hurry.value = false

        var face = _state.value.die
        repeat(TUMBLE_FACES) {
            if (hurry.value) return@repeat
            face = (1..6).filter { it != face }.random(Random)
            _state.update { it.copy(die = face) }
            pause(TUMBLE_MILLIS / TUMBLE_FACES)
        }
        _state.update { it.copy(die = move.die, said = Said(move, withJump = false)) }

        for (square in move.from + 1..move.landed) {
            place(move.player, square, STEP_GLIDE_MILLIS)
            pause(STEP_MILLIS)
        }
        if (move.jumped) {
            _state.update { it.copy(said = Said(move, withJump = true)) }
            place(move.player, move.to, SLIDE_MILLIS)
            pause(SLIDE_MILLIS)
        }
    }

    private fun place(player: Player, square: Int, glideMillis: Long) {
        val glide = if (hurry.value) 0 else (glideMillis * pace).toInt()
        _state.update {
            if (player == Player.One) it.copy(one = square, glideMillis = glide) else it.copy(two = square, glideMillis = glide)
        }
    }

    /** Waits, twice as long at the slow pace, and not at all once the move has been hurried. */
    private suspend fun pause(millis: Long) {
        if (!hurry.value) withTimeoutOrNull(millis * pace) { hurry.first { it } }
    }

    private val pace: Int get() = _state.value.settings.pace.factor

    /** Puts [game] on screen as it stands, with nothing moving. */
    private fun rest(game: Game) = _state.update {
        it.copy(
            loaded = true,
            opponent = game.opponent,
            one = game.one,
            two = game.two,
            die = game.last?.die ?: 0,
            glideMillis = 0,
            said = game.last?.let { move -> Said(move, withJump = true) },
            turn = game.turn,
            busy = Busy.No,
            winner = game.winner,
            askNew = it.askNew && game.winner == null,
        )
    }

    /** The screen was rotated: the move being shown completes at once. */
    fun onRotated() {
        if (showing?.isActive == true) hurry.value = true
    }

    /** The app left the foreground: the whole turn is completed, so she returns to a board at rest. */
    fun onBackgrounded() {
        if (showing?.isActive != true) return
        showing?.cancel()
        game?.let(::rest)
    }

    fun onNewGame() {
        val state = _state.value
        if (!state.loaded || !accept("new")) return
        click()
        if (state.winner != null) newGame() else _state.update { it.copy(askNew = true) }
    }

    fun onKeepPlaying() {
        if (!_state.value.askNew || !accept("keep")) return
        click()
        dismissNewGame()
    }

    /** Tapping outside the card, or system Back. */
    fun dismissNewGame() = _state.update { it.copy(askNew = false) }

    fun onConfirmNewGame() {
        if (!_state.value.loaded || !accept("confirm")) return
        click()
        newGame()
    }

    /** The opponent setting takes effect here, never during a game (PRD 8.2). */
    private fun newGame() {
        showing?.cancel()
        val fresh = Game(opponent = _state.value.settings.opponent)
        game = fresh
        save(fresh)
        _state.update { it.copy(askNew = false) }
        rest(fresh)
    }

    /** Debounce: a second tap on the same control within 300 ms is ignored (PRD 5). */
    private fun accept(control: String): Boolean {
        val now = SystemClock.elapsedRealtime()
        val last = lastTap[control]
        if (last != null && now - last < DEBOUNCE_MILLIS) return false
        lastTap[control] = now
        return true
    }

    private fun click() {
        if (_state.value.settings.sounds) sounds.click()
    }

    private fun save(game: Game) {
        saver.launch { storage.writeGame(GameCodec.encode(game)) }
    }

    // ---- Setup and the settings sheet ----

    fun openSetup() = _state.update { it.copy(screen = Screen.Setup, askNew = false) }

    fun closeSetup() = _state.update { it.copy(screen = Screen.Game) }

    fun onSaveLink(text: String) {
        val link = text.trim()
        fetch?.cancel()
        // With the link removed there is no sheet, so the game returns to the defaults.
        sheet = if (link.isEmpty()) SheetCache() else sheet.copy(link = link, error = null)
        persistSheet()
        publishSheet(fetching = false)
        fetchNow()
    }

    fun onRefresh() = fetchNow()

    /** The app came to the foreground (PRD 8.3). */
    fun onForegrounded() {
        if (loaded) fetchIfStale()
    }

    private fun fetchIfStale() {
        val age = System.currentTimeMillis() - sheet.fetchedAt
        if (age > STALE_MILLIS || age < 0) fetchNow()
    }

    private fun fetchNow() {
        val link = sheet.link
        if (link.isEmpty() || fetch?.isActive == true) return
        val url = SheetSettings.fetchUrl(link)
        if (url == null) {
            sheet = sheet.copy(error = FetchError.BadLink)
            persistSheet()
            publishSheet()
            return
        }
        fetch = viewModelScope.launch {
            publishSheet(fetching = true)
            val result = withContext(Dispatchers.IO) { SheetFetcher.fetch(url) }
            sheet = when (result) {
                is FetchResult.Ok ->
                    // Google answers with the first tab when there is none named Snakes, so a tab
                    // holding no setting at all is an error, and the last good settings stay.
                    if (SheetSettings.parse(result.text).recognised) {
                        sheet.copy(csv = result.text, fetchedAt = System.currentTimeMillis(), error = null)
                    } else {
                        sheet.copy(error = FetchError.NoSnakesTab)
                    }
                FetchResult.Unreachable -> sheet.copy(error = FetchError.Unreachable)
                FetchResult.NotASheet -> sheet.copy(error = FetchError.NotShared)
            }
            persistSheet()
            publishSheet(fetching = false)
        }
    }

    private fun persistSheet() {
        val cache = sheet
        saver.launch { storage.writeSheet(cache) }
    }

    /** Puts the settings now in force, and what Setup says about them, on screen. */
    private fun publishSheet(fetching: Boolean = _state.value.setup.fetching) {
        val report = SheetSettings.parse(sheet.csv)
        _state.update {
            it.copy(
                settings = report.settings,
                setup = SetupState(sheet.link, fetching, sheet.fetchedAt, sheet.error, report.lines),
            )
        }
    }

    override fun onCleared() {
        sounds.release()
    }

    private companion object {
        const val DEBOUNCE_MILLIS = 300L
        const val STALE_MILLIS = 15 * 60 * 1000L

        // PRD 5.6. Every one of these is doubled at the slow pace.
        const val TUMBLE_MILLIS = 600L
        const val TUMBLE_FACES = 8
        const val STEP_MILLIS = 250L
        /** The token reaches each square a little before the next step, so the steps can be counted. */
        const val STEP_GLIDE_MILLIS = 190L
        const val SLIDE_MILLIS = 600L
        const val TABLET_WAITS_MILLIS = 1500L
    }
}
