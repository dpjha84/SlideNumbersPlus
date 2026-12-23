package com.dpjha.slidingnumbersplus.ui

import android.app.Application
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.dpjha.slidingnumbersplus.audio.GameAudio
import com.dpjha.slidingnumbersplus.audio.Sfx
import com.dpjha.slidingnumbersplus.data.GameStore
import com.dpjha.slidingnumbersplus.game.Item
import com.dpjha.slidingnumbersplus.game.Guide
import com.dpjha.slidingnumbersplus.game.LevelSpec
import com.dpjha.slidingnumbersplus.game.Levels
import com.dpjha.slidingnumbersplus.game.Player
import com.dpjha.slidingnumbersplus.game.PuzzleEngine
import com.dpjha.slidingnumbersplus.game.Rules
import com.dpjha.slidingnumbersplus.game.SavedBoard
import com.dpjha.slidingnumbersplus.game.Session
import com.dpjha.slidingnumbersplus.game.Solver
import com.dpjha.slidingnumbersplus.game.Weather
import com.dpjha.slidingnumbersplus.game.WinResult
import com.dpjha.slidingnumbersplus.services.Telemetry
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

enum class Screen { HOME, LEVELS, GAME, REWARDS, THEMES, SHOP, PASSPORT, STATS, RANKINGS, SETTINGS }

/** One board being played. [id] changes whenever the board is dealt afresh. */
class Attempt(val spec: LevelSpec, val session: Session, val daily: Boolean, val id: Int) {
    /** The last way of leaving that was reported, so the same one is not counted twice. */
    var quit: Pair<String, Int>? = null
}

fun today(): Long = System.currentTimeMillis() / 86_400_000L

class AppViewModel(application: Application) : AndroidViewModel(application) {
    private val store = GameStore(application)
    val audio = GameAudio(application)

    var player by mutableStateOf(store.load())
        private set
    var screen by mutableStateOf(Screen.HOME)
        private set
    var attempt by mutableStateOf<Attempt?>(null)
        private set
    var result by mutableStateOf<WinResult?>(null)
        private set
    /** Bumped after every change to the board, so counters redraw. */
    var turn by mutableIntStateOf(0)
        private set
    /** True once the win card is up, after the tiles have taken their bow. */
    var winShown by mutableStateOf(false)
    var message by mutableStateOf<String?>(null)
    /** The booster the player just asked for and has none of: an ad can refill it. */
    var emptyBooster by mutableStateOf<Item?>(null)
    var hintBusy by mutableStateOf(false)
        private set

    private var deals = 0
    /** The board a hint was last paid for, and the tile it named. */
    private var lastHint: Pair<List<Int>, Int>? = null

    init {
        audio.soundOn = player.soundOn
        audio.hapticsOn = player.hapticsOn
        audio.musicOn = player.musicOn
        reportProgress()
        // a first-time player meets the puzzle, not the menu
        if (Guide.startsOnBoard(player)) start(1, fresh = false) else applyScene()
    }

    /** The level whose city and sky are behind the menus. */
    val homeSpec: LevelSpec get() = Levels.spec(player.level)

    /** The city and sky on screen now. */
    val sceneSpec: LevelSpec get() = if (screen == Screen.GAME) attempt?.spec ?: homeSpec else homeSpec

    private fun applyScene() {
        val spec = sceneSpec
        audio.setScene(spec.cityIndex, spec.mood.weather == Weather.RAIN)
    }

    private fun update(next: Player) {
        player = next
        store.save(next)
    }

    private fun reportProgress() = Telemetry.progress(player, Rules.liveStreak(player, today()))

    fun click() = audio.play(Sfx.CLICK)

    /** Settings or Shop, when the page on screen was opened from one of them; back returns there. */
    private var parent: Screen? = null

    fun open(target: Screen) {
        click()
        val sub = target == Screen.PASSPORT || target == Screen.STATS || target == Screen.THEMES
        parent = if (sub && (screen == Screen.SETTINGS || screen == Screen.SHOP)) screen else null
        screen = target
        applyScene()
    }

    /** The back arrow and the system back: one level up, or home. */
    fun back() {
        val up = parent
        if (up != null && screen != Screen.GAME) {
            parent = null
            click()
            screen = up
            applyScene()
        } else {
            goHome()
        }
    }

    fun goHome() {
        reportQuit("home")
        click()
        result = null
        screen = Screen.HOME
        applyScene()
    }

    /** Shows another city on the home screen. Only unlocked levels can be picked. */
    fun selectLevel(level: Int) {
        click()
        update(player.copy(level = level.coerceIn(1, player.reached)))
        applyScene()
    }

    fun play(level: Int = player.level, fresh: Boolean = false) {
        if (level > player.reached) {
            message = "Finish level ${level - 1} to open this one"
            return
        }
        click()
        start(level, fresh)
    }

    private fun start(level: Int, fresh: Boolean) {
        val spec = Levels.spec(level)
        val saved = player.board?.takeIf { !fresh && it.level == level }
        val session = if (saved != null) {
            val engine = PuzzleEngine(spec.shape.rows, spec.shape.cols, saved.tiles.toIntArray())
            Session(engine, Levels.par(spec), saved.moves, saved.history, saved.freeLeft, saved.assisted)
        } else {
            Session.start(spec)
        }
        val kept = if (saved == null && player.board?.level == level) null else player.board
        update(player.copy(level = level, board = kept))
        deal(Attempt(spec, session, false, ++deals))
    }

    fun playDaily() {
        click()
        val spec = Levels.daily(today())
        deal(Attempt(spec, Session.start(spec), true, ++deals))
    }

    /** From the reminder: straight to today's puzzle, unless it is solved or already on the board. */
    fun openDaily() {
        val a = attempt
        if (screen == Screen.GAME && a != null && a.daily && result == null) return
        if (Rules.dailyDone(player, today())) goHome() else playDaily()
    }

    private fun deal(next: Attempt) {
        if (next.daily) Telemetry.dailyStart() else Telemetry.levelStart(next.spec.level, next.spec.city, next.session.moves > 0)
        if (next.session.moves == 0 && Guide.leads(player, next.spec.level, next.daily)) Telemetry.guideStart()
        Telemetry.onBoard(next.spec.level, next.daily)
        attempt = next
        lastHint = null
        winShown = false
        result = null
        hintBusy = false
        turn++
        screen = Screen.GAME
        applyScene()
    }

    fun restart() {
        val a = attempt ?: return
        reportQuit("restart")
        if (a.daily) playDaily() else play(a.spec.level, fresh = true)
    }

    /** Records where a player gave up on a board. */
    fun reportQuit(how: String) {
        val a = attempt ?: return
        if (screen != Screen.GAME || result != null || a.session.solved) return
        val now = how to a.session.moves
        if (a.quit == now) return
        a.quit = now
        Telemetry.levelQuit(if (a.daily) 0 else a.spec.level, how, a.session.moves, a.session.engine.inPlaceCount())
    }

    /** Taps a board cell. Returns false when that tile cannot move. */
    fun press(index: Int): Boolean {
        val a = attempt ?: return false
        if (result != null || a.session.solved) return true
        if (a.session.tap(index).isEmpty()) {
            audio.play(Sfx.BLOCK)
            audio.buzz(14)
            return false
        }
        audio.play(Sfx.SLIDE)
        audio.buzz(8, 60)
        changed(a)
        return true
    }

    private fun changed(a: Attempt) {
        turn++
        if (a.session.solved) {
            finish(a)
        } else if (!a.daily) {
            val s = a.session
            update(player.copy(board = SavedBoard(a.spec.level, s.engine.tiles().toList(), s.moves, s.history, s.freeLeft, s.assisted)))
        }
    }

    private fun finish(a: Attempt) {
        if (Guide.leads(player, a.spec.level, a.daily)) Telemetry.guideEnd()
        val won = if (a.daily) {
            Rules.winDaily(player, today(), a.session, a.spec.best)
        } else {
            Rules.winLevel(player, a.spec.level, a.session, a.spec.best)
        }
        update(won.player)
        result = won
        val s = a.session
        if (a.daily) Telemetry.dailyEnd(won.stars, s.moves, won.player.streak, won.firstClear)
        else Telemetry.levelEnd(a.spec.level, won.stars, s.moves, s.assisted, won.firstClear)
        if (won.chest != null) Telemetry.streakChest(won.player.streak)
        reportProgress()
    }

    fun undo() {
        val a = attempt ?: return
        if (result != null) return
        if (!a.session.canUndo) {
            message = "Make a move first"
            return
        }
        if (player.undos <= 0) {
            ranOut(Item.UNDOS)
            return
        }
        if (a.session.undo().isEmpty()) return
        update(player.copy(undos = player.undos - 1))
        Telemetry.boosterUsed("undo", a.spec.level)
        audio.play(Sfx.SLIDE)
        changed(a)
    }

    /** Looks for the next tile to move and calls [show] with its number. [free] leaves the player's own hints alone. */
    fun hint(free: Boolean = false, show: (Int) -> Unit) {
        val a = attempt ?: return
        if (result != null || hintBusy) return
        val paid = lastHint
        if (paid != null && paid.first == a.session.engine.tiles().toList()) return show(paid.second)
        if (!free && player.hints <= 0) {
            ranOut(Item.HINTS)
            return
        }
        click()
        hintBusy = true
        val engine = a.session.engine
        val tiles = engine.tiles()
        viewModelScope.launch {
            val cell = withContext(Dispatchers.Default) { Solver.hint(engine.rows, engine.cols, tiles) }
            if (attempt === a) hintBusy = false
            // ignore the answer if the board moved on while we were thinking
            if (cell == null || attempt !== a || !engine.tiles().contentEquals(tiles)) return@launch
            a.session.markAssisted()
            update(player.copy(hints = if (free) player.hints else player.hints - 1, stats = player.stats.copy(hintsUsed = player.stats.hintsUsed + 1)))
            Telemetry.boosterUsed(if (free) "free_hint" else "hint", a.spec.level)
            val tile = engine.tileAt(cell)
            lastHint = tiles.toList() to tile
            show(tile)
        }
    }

    fun useFreeMoves() {
        val a = attempt ?: return
        if (result != null) return
        if (a.session.freeLeft > 0) {
            message = "${a.session.freeLeft} free moves still running"
            return
        }
        if (player.frees <= 0) {
            ranOut(Item.FREES)
            return
        }
        click()
        a.session.grantFreeMoves(Rules.FREE_MOVES_PER_PACK)
        update(player.copy(frees = player.frees - 1))
        Telemetry.boosterUsed("free_moves", a.spec.level)
        message = "Your next ${Rules.FREE_MOVES_PER_PACK} moves don't count"
        changed(a)
    }

    private fun ranOut(item: Item) {
        emptyBooster = item
        Telemetry.boosterEmpty(item.name.lowercase())
    }

    /** Pays out for a rewarded ad watched to the end, or for nothing while ads are paused. */
    fun refill(item: Item, source: String) {
        update(Rules.refill(player, item))
        Telemetry.boosterRefill(item.name.lowercase(), source)
        audio.play(Sfx.COIN)
        message = "You got ${Rules.refillText(item)}"
    }

    fun next() {
        val a = attempt ?: return goHome()
        if (a.daily) goHome() else play(a.spec.level + 1, fresh = true)
    }

    fun buy(item: Item) {
        val next = Rules.buy(player, item)
        if (next == null) {
            message = if (item == Item.FREEZE && player.freezes >= Rules.MAX_FREEZES) "You can hold ${Rules.MAX_FREEZES} freezes" else "Not enough coins"
            return
        }
        audio.play(Sfx.COIN)
        update(next)
        Telemetry.purchase(item.name.lowercase(), item.coins)
    }

    fun chooseSkin(id: String) {
        val next = Rules.chooseSkin(player, id)
        if (next == null) {
            message = "Not enough to unlock this theme yet"
            return
        }
        click()
        val bought = Rules.skins.firstOrNull { it.id == id && id !in player.ownedSkins }
        update(next)
        if (bought != null) {
            if (bought.gems > 0) Telemetry.purchase("theme_$id", bought.gems, "gems") else Telemetry.purchase("theme_$id", bought.coins)
        }
        Telemetry.themeSelected(id)
    }

    fun claim(id: String) {
        audio.play(Sfx.COIN)
        update(Rules.claim(player, id))
        Telemetry.rewardClaimed(id)
    }

    fun addCoins(coins: Int) {
        audio.play(Sfx.COIN)
        update(player.copy(coins = player.coins + coins))
    }

    fun markReviewAsked() = update(player.copy(reviewAsked = true))

    /** Applies a save that came from the cloud. */
    fun mergeCloud(cloud: Player) {
        val merged = Rules.merge(player, cloud)
        // a returning player on a new phone was dropped into level 1 before their save arrived
        val a = attempt
        if (screen == Screen.GAME && a != null && !a.daily && a.session.moves == 0 && player.reached == 1 && merged.reached > 1) {
            attempt = null
            screen = Screen.HOME
            update(merged.copy(level = merged.level.coerceAtMost(merged.reached)))
            reportProgress()
            applyScene()
            return
        }
        // do not swap the board under the player's finger
        update(merged.copy(level = if (screen == Screen.GAME) player.level else merged.level.coerceAtMost(merged.reached)))
        reportProgress()
    }

    fun toggleMusic() {
        update(player.copy(musicOn = !player.musicOn))
        audio.musicOn = player.musicOn
        message = if (!player.musicOn) "Music off" else if (screen == Screen.GAME) "Music on" else "Music on. It plays during puzzles."
    }

    fun toggleSound() {
        update(player.copy(soundOn = !player.soundOn))
        audio.soundOn = player.soundOn
        click()
        message = if (player.soundOn) "Sound on" else "Sound off"
    }

    fun toggleHaptics() {
        update(player.copy(hapticsOn = !player.hapticsOn))
        audio.hapticsOn = player.hapticsOn
        audio.buzz(30)
        message = if (player.hapticsOn) "Vibration on" else "Vibration off"
    }

    override fun onCleared() = audio.release()
}
