package com.dpjha.slidingnumbersplus.ui.screens

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import com.dpjha.slidingnumbersplus.services.Telemetry
import com.dpjha.slidingnumbersplus.services.TestDevice
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.rotate
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.IntSize
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.core.content.res.ResourcesCompat
import com.dpjha.slidingnumbersplus.R
import com.dpjha.slidingnumbersplus.ui.Screen
import com.dpjha.slidingnumbersplus.services.Board
import com.dpjha.slidingnumbersplus.BuildConfig
import com.dpjha.slidingnumbersplus.game.Item
import com.dpjha.slidingnumbersplus.game.Levels
import com.dpjha.slidingnumbersplus.game.Reward
import com.dpjha.slidingnumbersplus.game.Rules
import com.dpjha.slidingnumbersplus.ui.AppViewModel
import com.dpjha.slidingnumbersplus.ui.Card
import com.dpjha.slidingnumbersplus.ui.Chip
import com.dpjha.slidingnumbersplus.ui.Pill
import com.dpjha.slidingnumbersplus.ui.ScreenHeader
import com.dpjha.slidingnumbersplus.ui.Small
import com.dpjha.slidingnumbersplus.ui.Title
import com.dpjha.slidingnumbersplus.ui.Token
import com.dpjha.slidingnumbersplus.ui.art.Palette
import com.dpjha.slidingnumbersplus.ui.art.renderTile
import com.dpjha.slidingnumbersplus.ui.art.tileHue
import com.dpjha.slidingnumbersplus.ui.count
import com.dpjha.slidingnumbersplus.ui.press
import com.dpjha.slidingnumbersplus.ui.theme.Cream
import com.dpjha.slidingnumbersplus.ui.theme.Display
import com.dpjha.slidingnumbersplus.ui.theme.Gold
import com.dpjha.slidingnumbersplus.ui.theme.Ink
import com.dpjha.slidingnumbersplus.ui.theme.Teal
import com.dpjha.slidingnumbersplus.ui.today
import kotlin.math.roundToInt

@Composable
private fun Page(vm: AppViewModel, title: String, subtitle: String, content: @Composable ColumnScope.() -> Unit) {
    Column(Modifier.fillMaxSize()) {
        ScreenHeader(title, subtitle, vm::back)
        Row(Modifier.fillMaxWidth().padding(vertical = 10.dp), horizontalArrangement = Arrangement.spacedBy(8.dp, Alignment.CenterHorizontally)) {
            Chip(Token.COIN, count(vm.player.coins))
            Chip(Token.GEM, count(vm.player.gems))
        }
        Column(Modifier.weight(1f).verticalScroll(rememberScrollState()), verticalArrangement = Arrangement.spacedBy(10.dp), content = content)
    }
}

private fun describe(r: Reward): String = listOfNotNull(
    if (r.coins > 0) "${r.coins} coins" else null,
    if (r.gems > 0) "${r.gems} ${if (r.gems == 1) "gem" else "gems"}" else null,
    if (r.xp > 0) "${r.xp} XP" else null,
).joinToString(", ")

@Composable
private fun Bar(fraction: Float, modifier: Modifier = Modifier) {
    Box(modifier.fillMaxWidth().height(8.dp).clip(CircleShape).background(Color.White.copy(alpha = 0.16f))) {
        Box(Modifier.fillMaxWidth(fraction.coerceIn(0f, 1f)).height(8.dp).clip(CircleShape).background(Gold))
    }
}

@Composable
fun RewardsScreen(vm: AppViewModel) {
    val player = vm.player
    val rank = Rules.rank(player.xp)
    val from = Rules.xpForRank(rank)
    val to = Rules.xpForRank(rank + 1)
    Page(vm, "Rewards", "Achievements and streak chests") {
        Card {
            Title("Traveller rank $rank", 19)
            Small("${player.xp - from} of ${to - from} XP to the next rank")
            Bar((player.xp - from).toFloat() / (to - from), Modifier.padding(top = 8.dp))
        }
        Card {
            val streak = Rules.liveStreak(player, today())
            Title("Daily streak: $streak", 19)
            for (day in Rules.chestDays) {
                val chest = Rules.chestFor(day)!!
                Small("Day $day chest: ${chest.coins} coins, ${chest.gems} gems", Modifier.padding(top = 4.dp), color = if (streak >= day) Gold else Cream.copy(alpha = 0.8f))
            }
        }
        val claimable = Rules.claimable(player).map { it.id }.toSet()
        val ordered = Rules.achievements.sortedBy { if (it.id in claimable) 0 else if (it.id in player.claimedAchievements) 2 else 1 }
        for (a in ordered) {
            val claimed = a.id in player.claimedAchievements
            val value = a.progress(player).coerceAtMost(a.target)
            Card {
                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                    Column(Modifier.weight(1f)) {
                        Title(a.title, 17)
                        Small("${a.detail}. ${describe(a.reward)}")
                        if (!claimed) Bar(value.toFloat() / a.target, Modifier.padding(top = 6.dp))
                    }
                    when {
                        claimed -> Icon(Icons.Rounded.CheckCircle, "Claimed", Modifier.size(28.dp), tint = Teal)
                        a.id in claimable -> Pill("Claim", Gold, Color(0xFF4A2400)) { vm.claim(a.id) }
                        else -> Small("$value/${a.target}")
                    }
                }
            }
        }
    }
}

@Composable
fun ThemesScreen(vm: AppViewModel) {
    val player = vm.player
    val context = LocalContext.current
    val density = LocalDensity.current.density
    val font = remember { ResourcesCompat.getFont(context, R.font.lilita_one) }
    val spec = vm.homeSpec
    val palette = Palette(spec.cityIndex, spec.mood)
    Page(vm, "Themes", "Tile styles") {
        for (skin in Rules.skins) {
            val owned = skin.id in player.ownedSkins
            val selected = player.skin == skin.id
            val side = (56 * density).roundToInt()
            val tiles = remember(skin.id, palette.id) {
                (1..3).map { renderTile(it, it == 3, side, density, skin.id, palette, tileHue(palette, it, 3, 3), font) }
            }
            Card {
                // The price gets its own row with the name, so long prices are never cut off.
                Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                        Column(Modifier.weight(1f)) { Title(skin.title, 18) }
                        val price = if (skin.gems > 0) "${skin.gems} gems" else "${skin.coins} coins"
                        Pill(
                            if (selected) "In use" else if (owned) "Use" else price,
                            if (owned) Teal else Gold,
                            if (owned) Color(0xFF05332D) else Color(0xFF4A2400),
                            enabled = !selected,
                        ) { vm.chooseSkin(skin.id) }
                    }
                    Canvas(Modifier.size(180.dp, 56.dp)) {
                        tiles.forEachIndexed { i, image ->
                            drawImage(image, dstOffset = androidx.compose.ui.unit.IntOffset(i * (side + (6 * density).roundToInt()), 0), dstSize = IntSize(side, side))
                        }
                    }
                }
            }
        }
    }
}

/** [watchAd] is null when rewarded ads are not available. */
@Composable
fun ShopScreen(vm: AppViewModel, watchAd: (() -> Unit)?, free: Boolean = false) {
    val player = vm.player
    Page(vm, "Shop", "Spend coins on boosters") {
        for (item in Item.values()) {
            val have = when (item) {
                Item.HINTS -> player.hints
                Item.UNDOS -> player.undos
                Item.FREES -> player.frees
                Item.FREEZE -> player.freezes
            }
            Card {
                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                    Column(Modifier.weight(1f)) {
                        Title(item.title, 18)
                        Small("${item.detail}. You have $have")
                    }
                    Pill("${item.coins} coins", Gold, Color(0xFF4A2400), enabled = player.coins >= item.coins) { vm.buy(item) }
                }
            }
        }
        Card {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Column(Modifier.weight(1f)) {
                    Title("Tile themes", 18)
                    Small("Glass, neon, wood, marble and more")
                }
                Pill("Browse") { vm.open(Screen.THEMES) }
            }
        }
        if (watchAd != null) {
            Card {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Column(Modifier.weight(1f)) {
                        Title("Free coins", 18)
                        Small(if (free) "A gift from us: ${Rules.AD_COINS} coins" else "Watch a short ad for ${Rules.AD_COINS} coins")
                    }
                    Pill(if (free) "Claim" else "Watch", onClick = watchAd)
                }
            }
        }
    }
}

@Composable
fun PassportScreen(vm: AppViewModel) {
    val player = vm.player
    val finished = ((player.reached - 1) / Levels.LEVELS_PER_CITY).coerceAtMost(Levels.cities.size)
    Page(vm, "Passport", "$finished of ${Levels.cities.size} cities stamped") {
        Column(Modifier.fillMaxWidth().clip(RoundedCornerShape(20.dp)).background(Cream).padding(12.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
            Levels.cities.withIndex().chunked(3).forEach { row ->
                Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceEvenly) {
                    for ((i, city) in row) {
                        val got = i < finished
                        val ink = if (got) Color(0xFFB8324F) else Ink.copy(alpha = 0.3f)
                        Box(
                            Modifier.size(92.dp).rotate(if (got) -12f + (i * 7) % 24 else 0f).border(2.dp, ink, CircleShape),
                            contentAlignment = Alignment.Center,
                        ) {
                            Text(
                                "$city\n${if (got) "★" else "…"}", textAlign = TextAlign.Center,
                                style = TextStyle(fontFamily = Display, fontSize = 13.sp, lineHeight = 16.sp, color = ink),
                            )
                        }
                    }
                }
            }
        }
    }
}

@Composable
fun StatsScreen(vm: AppViewModel) {
    val player = vm.player
    val s = player.stats
    Page(vm, "Stats", "Your journey so far") {
        Card {
            val lines = listOf(
                "Total points" to player.totalPoints, "Daily points" to player.dailyPoints,
                "Highest level" to player.reached, "Stars" to player.totalStars, "Puzzles solved" to s.wins,
                "3-star solves" to s.threeStarWins, "Solved without boosters" to s.noAssistWins, "Moves made" to s.totalMoves,
                "Hints used" to s.hintsUsed, "Daily puzzles solved" to s.dailyWins, "Best daily streak" to s.bestStreak,
            )
            for ((label, value) in lines) {
                Row(Modifier.fillMaxWidth().padding(vertical = 4.dp), horizontalArrangement = Arrangement.SpaceBetween) {
                    Text(label, fontSize = 14.sp)
                    Text(count(value), style = TextStyle(fontFamily = Display, fontSize = 17.sp, color = Gold))
                }
            }
        }
    }
}

@Composable
private fun BoardRow(label: String, value: Int, open: ((Board) -> Unit)?, board: Board) {
    Row(Modifier.fillMaxWidth().padding(top = 8.dp), horizontalArrangement = Arrangement.spacedBy(10.dp), verticalAlignment = Alignment.CenterVertically) {
        Column(Modifier.weight(1f)) {
            Text(label, fontSize = 14.sp)
            Text(count(value), style = TextStyle(fontFamily = Display, fontSize = 20.sp, color = Gold))
        }
        if (open != null) Pill("View", onClick = { open(board) })
    }
}

@Composable
fun RankingsScreen(vm: AppViewModel, actions: HomeActions) {
    val player = vm.player
    val open = actions.openBoard
    Page(vm, "Rankings", "See how you compare") {
        Card {
            Title("Leaderboards", 18)
            BoardRow("Total points", player.totalPoints, open, Board.TOTAL)
            BoardRow("Daily puzzle points", player.dailyPoints, open, Board.DAILY)
            Small("Every solve scores up to 1,000 points. Fewer moves earn more, and boosters cap a solve at 700.", Modifier.padding(top = 10.dp))
        }
        Card {
            val earned = Rules.achievements.count { it.progress(player) >= it.target }
            Title("Achievements", 18)
            Row(Modifier.fillMaxWidth().padding(top = 8.dp), horizontalArrangement = Arrangement.spacedBy(10.dp), verticalAlignment = Alignment.CenterVertically) {
                Column(Modifier.weight(1f)) {
                    Text("$earned of ${Rules.achievements.size} earned", fontSize = 14.sp)
                    Small("Claim the coins and gems for each one in Rewards.", Modifier.padding(top = 2.dp))
                }
                if (open != null) Pill("View", onClick = { open(Board.ACHIEVEMENTS) })
            }
            Pill("Open Rewards", Gold, Color(0xFF4A2400), modifier = Modifier.padding(top = 10.dp)) { vm.open(Screen.REWARDS) }
        }
    }
}

@Composable
fun SettingsScreen(vm: AppViewModel, actions: HomeActions) {
    val player = vm.player
    Page(vm, "Settings", "Sound, privacy and more") {
        Card {
            Title("Your journey", 18)
            for ((label, button, target) in listOf(
                Triple("Cities you have stamped", "Passport", Screen.PASSPORT),
                Triple("Solves, stars and streaks", "Stats", Screen.STATS),
                Triple("Change how tiles look", "Themes", Screen.THEMES),
            )) {
                Row(Modifier.fillMaxWidth().padding(top = 8.dp), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                    Text(label, fontSize = 14.sp)
                    Pill(button) { vm.open(target) }
                }
            }
        }
        Card {
            Title("Sound", 18)
            for ((label, on, toggle) in listOf(
                Triple("Music", player.musicOn, vm::toggleMusic),
                Triple("Sound effects", player.soundOn, vm::toggleSound),
                Triple("Vibration", player.hapticsOn, vm::toggleHaptics),
            )) {
                Row(Modifier.fillMaxWidth().padding(top = 8.dp), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                    Text(label, fontSize = 14.sp)
                    Pill(if (on) "On" else "Off", if (on) Teal else Color.White.copy(alpha = 0.2f), if (on) Color(0xFF05332D) else Cream) { toggle() }
                }
            }
        }
        Card {
            Title("Reminder", 18)
            Row(Modifier.fillMaxWidth().padding(top = 8.dp), horizontalArrangement = Arrangement.spacedBy(10.dp), verticalAlignment = Alignment.CenterVertically) {
                Column(Modifier.weight(1f)) {
                    Text("Daily puzzle", fontSize = 14.sp)
                    Small("Around 7 in the evening, if you have not solved it yet")
                }
                val on = actions.reminderOn
                Pill(if (on) "On" else "Off", if (on) Teal else Color.White.copy(alpha = 0.2f), if (on) Color(0xFF05332D) else Cream) { actions.toggleReminder() }
            }
        }
        Card {
            Title("Spread the word", 18)
            for ((label, button, action) in listOf(
                Triple("Tell a friend", "Share", actions.share),
                Triple("Enjoying the game?", "Rate us", actions.rate),
                Triple("News and new puzzles", "Follow us", actions.follow),
            )) {
                Row(Modifier.fillMaxWidth().padding(top = 8.dp), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                    Text(label, fontSize = 14.sp)
                    Pill(button, onClick = action)
                }
            }
        }
        val adPrivacy = actions.adPrivacy
        if (adPrivacy != null) {
            Card {
                Title("Privacy", 18)
                Row(Modifier.fillMaxWidth().padding(top = 8.dp), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                    Text("Ad privacy choices", fontSize = 14.sp)
                    Pill("Review", onClick = adPrivacy)
                }
            }
        }
        Card {
            Title("About", 18)
            val context = LocalContext.current
            var taps by remember { mutableIntStateOf(0) }
            var testing by remember { mutableStateOf(TestDevice.reason(context)) }
            // seven taps mark this phone as a test device, or clear the mark
            Small(
                "Sliding Numbers: City Puzzle, version ${BuildConfig.VERSION_NAME}",
                Modifier.padding(top = 6.dp).clickable(remember { MutableInteractionSource() }, indication = null) {
                    if (++taps < 7) return@clickable
                    taps = 0
                    TestDevice.mark(context, !TestDevice.marked(context))
                    Telemetry.applyTestDevice(context)
                    testing = TestDevice.reason(context)
                    vm.message = if (testing != null) "Test device: play data is not sent" else "Play data is sent again"
                },
            )
            testing?.let { Small("Test device, play data not sent ($it)", Modifier.padding(top = 2.dp)) }
            Small("Made by Pixel Pocket", Modifier.padding(top = 2.dp))
            Small("Instrument samples: tonejs-instruments, CC BY 3.0", Modifier.padding(top = 2.dp))
        }
    }
}
