package com.dpjha.slidingnumbersplus.game

/** What a solve is worth on the leaderboards: 100 for finishing, up to 900 more for few moves. */
object Points {
    const val ASSISTED_CAP = 700

    fun of(best: Int, moves: Int, assisted: Boolean): Int {
        val points = 100 + (900 * best / moves.coerceAtLeast(1)).coerceAtMost(900)
        return if (assisted) points.coerceAtMost(ASSISTED_CAP) else points
    }

    /** For levels cleared before points were kept: about the least their stars could have earned. */
    fun forStars(stars: Int): Int = when (stars) {
        3 -> 450
        2 -> 350
        1 -> 200
        else -> 0
    }
}
