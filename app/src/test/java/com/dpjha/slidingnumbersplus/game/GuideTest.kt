package com.dpjha.slidingnumbersplus.game

import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertTrue

class GuideTest {
    private val fresh = Player()
    private val clearedOne = Player(level = 2, reached = 2, stars = mapOf(1 to 3), stats = Stats(wins = 1))

    @Test
    fun onlySomeoneWithNoWinsStartsOnTheBoard() {
        assertTrue(Guide.startsOnBoard(fresh))
        assertFalse(Guide.startsOnBoard(clearedOne))
        assertFalse(Guide.startsOnBoard(Player.fromLegacy(14, 17, true)))
        // a daily win before level 1 also means they know the game
        assertFalse(Guide.startsOnBoard(Player(stats = Stats(wins = 1, dailyWins = 1))))
    }

    @Test
    fun guideLeadsLevelOneUntilItIsCleared() {
        assertTrue(Guide.leads(fresh, 1, daily = false))
        assertFalse(Guide.leads(clearedOne, 1, daily = false))
        assertFalse(Guide.leads(fresh, 0, daily = true))
    }

    @Test
    fun freeHelpCoversTheFirstFiveLevelsOnce() {
        for (level in 1..5) assertTrue(Guide.helps(fresh, level, daily = false))
        assertFalse(Guide.helps(fresh, 6, daily = false))
        assertFalse(Guide.helps(clearedOne, 1, daily = false))
    }

    @Test
    fun firstLevelsBuildUpGently() {
        assertEquals(listOf(2, 4, 6, 10, 14), (1..5).map { Levels.spec(it).best })
        assertTrue(Levels.spec(6).best > Levels.spec(5).best)
    }

    @Test
    fun followingTheGuideSolvesLevelOneInTheFewestMoves() {
        val session = Session.start(Levels.spec(1))
        val engine = session.engine
        while (!session.solved && session.moves < 10) session.tap(Solver.hint(engine.rows, engine.cols, engine.tiles())!!)
        assertTrue(session.solved)
        assertEquals(2, session.moves)
        assertEquals(3, session.stars)
        assertFalse(session.assisted)
    }
}
