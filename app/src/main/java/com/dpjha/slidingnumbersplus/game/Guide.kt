package com.dpjha.slidingnumbersplus.game

/** Help for people who have never played a sliding puzzle. It stops at each level once that level is cleared. */
object Guide {
    /** Levels where a stuck player is offered a hint that costs nothing. */
    const val FREE_HELP_LEVELS = 5

    /** Pause without a move, in milliseconds, that counts as being stuck. */
    const val STUCK_AFTER_MS = 15_000L

    /** Someone who has not solved anything yet goes straight to the board instead of the menu. */
    fun startsOnBoard(player: Player): Boolean = player.reached == 1 && player.stats.wins == 0

    /** Level 1 is played hand in hand: every next tile is pointed at. */
    fun leads(player: Player, level: Int, daily: Boolean): Boolean = !daily && level == 1 && 1 !in player.stars

    fun helps(player: Player, level: Int, daily: Boolean): Boolean =
        !daily && level in 1..FREE_HELP_LEVELS && level !in player.stars

    /** Using far more moves than the board needs counts as stuck too, however quickly they are made. */
    fun lost(moves: Int, par: Int): Boolean = moves > par * 3 / 2

    /** The line above the board. [nextTile] is the tile being pointed at in level 1, or 0 while it is worked out. */
    fun line(level: Int, moved: Boolean, nextTile: Int): String? = when (level) {
        1 -> when {
            nextTile == 0 -> "Put the numbers in order, 1 to 8"
            !moved -> "Put the numbers in order, 1 to 8.\nTap $nextTile to slide it into the gap"
            else -> "Now tap $nextTile"
        }
        2 -> "Any tile in line with the gap can slide.\nFinish with 1 to 8 in order and the gap last"
        3 -> "Fill the top row first, then work down.\nStuck? Tap Hint"
        else -> null
    }
}
