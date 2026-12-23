package com.dpjha.slidingnumbersplus

import com.dpjha.slidingnumbersplus.game.Item
import com.dpjha.slidingnumbersplus.ui.screens.SplashScreen
import androidx.compose.runtime.remember
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.runtime.getValue
import android.content.ActivityNotFoundException
import android.Manifest
import android.content.Intent
import android.os.Build
import android.net.Uri
import android.os.Bundle
import android.provider.Settings
import androidx.activity.ComponentActivity
import androidx.activity.compose.BackHandler
import androidx.activity.compose.setContent
import androidx.activity.result.contract.ActivityResultContracts
import com.dpjha.slidingnumbersplus.game.ReminderPlan
import com.dpjha.slidingnumbersplus.services.Reminder
import com.dpjha.slidingnumbersplus.ui.screens.ReminderOffer
import androidx.core.view.WindowCompat
import androidx.activity.viewModels
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.scaleIn
import androidx.compose.animation.togetherWith
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawingPadding
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.clipToBounds
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.dpjha.slidingnumbersplus.services.Ads
import com.dpjha.slidingnumbersplus.services.BannerAd
import com.dpjha.slidingnumbersplus.services.AdsPause
import com.dpjha.slidingnumbersplus.services.PlayGamesService
import com.dpjha.slidingnumbersplus.services.Telemetry
import com.dpjha.slidingnumbersplus.services.askForReview
import com.dpjha.slidingnumbersplus.ui.AppViewModel
import com.dpjha.slidingnumbersplus.ui.Screen
import com.dpjha.slidingnumbersplus.ui.art.Backdrop
import com.dpjha.slidingnumbersplus.ui.art.Palette
import com.dpjha.slidingnumbersplus.ui.screens.Celebration
import com.dpjha.slidingnumbersplus.ui.screens.GameScreen
import com.dpjha.slidingnumbersplus.ui.screens.HomeActions
import com.dpjha.slidingnumbersplus.ui.screens.HomeScreen
import com.dpjha.slidingnumbersplus.ui.screens.LevelsScreen
import com.dpjha.slidingnumbersplus.ui.screens.PassportScreen
import com.dpjha.slidingnumbersplus.ui.screens.RankingsScreen
import com.dpjha.slidingnumbersplus.ui.screens.SettingsScreen
import com.dpjha.slidingnumbersplus.ui.screens.RewardsScreen
import com.dpjha.slidingnumbersplus.ui.screens.ShopScreen
import com.dpjha.slidingnumbersplus.ui.screens.StatsScreen
import com.dpjha.slidingnumbersplus.ui.screens.ThemesScreen
import com.dpjha.slidingnumbersplus.ui.theme.Cream
import com.dpjha.slidingnumbersplus.ui.theme.Ink
import com.dpjha.slidingnumbersplus.ui.theme.SlidingNumbersTheme
import com.dpjha.slidingnumbersplus.game.Rules
import kotlinx.coroutines.delay

private const val INSTAGRAM = "https://www.instagram.com/pixelpocket.apps/"

class MainActivity : ComponentActivity() {
    private val vm: AppViewModel by viewModels()
    private lateinit var ads: Ads

    private var reminderOn by mutableStateOf(false)
    private var offeringReminder by mutableStateOf(false)
    /** Where the reminder was asked for: offer or settings. */
    private var reminderSource = "settings"
    private val askNotifications = registerForActivityResult(ActivityResultContracts.RequestPermission()) { reminderAnswered() }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        // Draw behind the system bars. The theme makes the bars transparent with light icons, so no
        // deprecated window colour calls are needed (Android 15+ is edge-to-edge regardless).
        WindowCompat.setDecorFitsSystemWindows(window, false)
        ads = Ads(this)
        ads.start()
        val calm = Settings.Global.getFloat(contentResolver, Settings.Global.ANIMATOR_DURATION_SCALE, 1f) == 0f
        val coldStart = savedInstanceState == null
        if (coldStart) openFromReminder(intent)
        setContent {
            SlidingNumbersTheme {
                var splash by remember { mutableStateOf(coldStart) }
                Box(Modifier.fillMaxSize()) {
                    App(calm, splash)
                    if (splash) SplashScreen(calm) { splash = false }
                }
            }
        }
    }

    override fun onNewIntent(intent: Intent) {
        super.onNewIntent(intent)
        openFromReminder(intent)
    }

    private fun openFromReminder(from: Intent) {
        // Android hands the same intent back when the game is reopened from the recent apps list
        val again = from.flags and Intent.FLAG_ACTIVITY_LAUNCHED_FROM_HISTORY != 0
        if (again || !from.getBooleanExtra(Reminder.EXTRA_DAILY, false)) return
        Telemetry.reminderOpened()
        vm.openDaily()
    }

    private fun turnReminderOn(source: String) {
        reminderSource = source
        if (Build.VERSION.SDK_INT >= 33 && !Reminder.allowed(this)) askNotifications.launch(Manifest.permission.POST_NOTIFICATIONS)
        else reminderAnswered()
    }

    /** The player wants the reminder, and Android has had its say. */
    private fun reminderAnswered() {
        val allowed = Reminder.allowed(this)
        Reminder.set(this, allowed)
        reminderOn = allowed
        Telemetry.reminderChoice(if (allowed) "yes" else "blocked", reminderSource)
        vm.message = if (allowed) "Reminder on, around 7 in the evening" else "Allow notifications for this game in your phone's settings"
        if (reminderSource == "offer") continueAfterWin()
    }

    private fun turnReminderOff(source: String) {
        Reminder.set(this, false)
        reminderOn = false
        Telemetry.reminderChoice("no", source)
        if (source == "offer") continueAfterWin() else vm.message = "Reminder off"
    }

    override fun onResume() {
        super.onResume()
        Reminder.gameOpened(this)
        reminderOn = Reminder.on(this)
        vm.audio.resume()
        PlayGamesService.sync(this, { vm.player }, vm::mergeCloud)
    }

    override fun onPause() {
        Reminder.appOpen = false
        vm.audio.pause()
        super.onPause()
    }

    override fun onStop() {
        if (!isChangingConfigurations) vm.reportQuit("left_app")
        PlayGamesService.sync(this, { vm.player }, vm::mergeCloud)
        super.onStop()
    }

    @Composable
    private fun App(calm: Boolean, splash: Boolean) {
        val screen = vm.screen
        val spec = vm.sceneSpec
        BackHandler(enabled = screen != Screen.HOME) { vm.back() }
        // an empty booster is marked "Ad" with what it pays, so tapping it plays the ad straight away
        LaunchedEffect(screen) { vm.audio.inPuzzle = screen == Screen.GAME }
        val page = if (screen == Screen.GAME && vm.attempt?.daily == true) "daily" else screen.name.lowercase()
        LaunchedEffect(page) { Telemetry.screen(page) }
        val wanted = vm.emptyBooster
        LaunchedEffect(wanted) {
            if (wanted == null) return@LaunchedEffect
            vm.emptyBooster = null
            when {
                AdsPause.active() -> vm.refill(wanted, "free")
                !ads.hasRewarded -> vm.message = "Get more in the shop."
                ads.rewardedReady -> ads.showRewarded { vm.refill(wanted, "ad") }
                else -> {
                    ads.retryRewarded()
                    vm.message = "Ad not ready yet. Try again in a few seconds."
                }
            }
        }

        val result = vm.result
        LaunchedEffect(result) {
            if (result == null) return@LaunchedEffect
            PlayGamesService.report(this@MainActivity, result.player)
            // ask for a rating once, after a good moment well into the game
            if (result.stars == 3 && result.player.reached >= 9 && !result.player.reviewAsked) {
                delay(4_000)
                if (offeringReminder) return@LaunchedEffect // one question at a time; the rating can wait
                vm.markReviewAsked()
                askForReview(this@MainActivity)
            }
        }

        Box(Modifier.fillMaxSize().background(Ink)) {
            // hold the city still behind the menus that cover it
            val covered = screen != Screen.HOME && screen != Screen.GAME
            Backdrop(Palette(spec.cityIndex, spec.mood), playing = screen == Screen.GAME, calm = calm || covered, celebrate = vm.result != null)
            if (screen != Screen.HOME && screen != Screen.GAME) Box(Modifier.fillMaxSize().background(Color(0xE0120A30)))
            val won = screen == Screen.GAME && vm.result != null
            if (won && vm.winShown) {
                Box(Modifier.fillMaxSize().background(Brush.verticalGradient(0.15f to Color.Transparent, 0.65f to Color(0xC810082C))))
            }
            Column(Modifier.fillMaxSize().safeDrawingPadding(), horizontalAlignment = Alignment.CenterHorizontally) {
            // AdMob policy: nothing may cover the banner, and the banner may cover nothing.
            // The game area is clipped to its own space, so no effect can spill onto the ad.
            Box(Modifier.weight(1f).fillMaxWidth().clipToBounds(), contentAlignment = Alignment.TopCenter) {
                AnimatedContent(
                    targetState = screen,
                    modifier = Modifier.widthIn(max = 440.dp).fillMaxHeight().padding(horizontal = 16.dp, vertical = 8.dp),
                    transitionSpec = { (fadeIn(tween(220)) + scaleIn(tween(220), 1.04f)) togetherWith fadeOut(tween(150)) },
                    label = "screen",
                ) { target ->
                    when (target) {
                        Screen.HOME -> HomeScreen(vm, calm, homeActions())
                        Screen.LEVELS -> LevelsScreen(vm)
                        Screen.GAME -> vm.attempt?.let { attempt -> GameScreen(vm, attempt, calm, ::nextLevel) }
                        Screen.REWARDS -> RewardsScreen(vm)
                        Screen.THEMES -> ThemesScreen(vm)
                        Screen.SHOP -> if (AdsPause.active()) ShopScreen(vm, { freeCoins() }, free = true)
                        else ShopScreen(vm, if (ads.rewardedReady) ({ ads.showRewarded { vm.addCoins(Rules.AD_COINS) } }) else null)
                        Screen.PASSPORT -> PassportScreen(vm)
                        Screen.STATS -> StatsScreen(vm)
                        Screen.RANKINGS -> RankingsScreen(vm, homeActions())
                        Screen.SETTINGS -> SettingsScreen(vm, homeActions())
                    }
                }
                // lists fade out at the bottom, so a half-shown card reads as "scroll for more"
                if (screen != Screen.HOME && screen != Screen.GAME) {
                    Box(
                        Modifier.align(Alignment.BottomCenter).fillMaxWidth().height(28.dp)
                            .background(Brush.verticalGradient(listOf(Color.Transparent, Ink))),
                    )
                }
                Message()
                if (won && !calm) Celebration(vm.audio)
            }
            // Banner on menus only: never on the puzzle screen, so a tap meant for the board or
            // the boosters cannot land on an ad. No ad is loaded while the splash screen covers it.
            if (ads.hasBanner && screen != Screen.GAME) {
                // a solid band with a divider keeps the ad visibly apart from the game
                Box(Modifier.fillMaxWidth().height(1.dp).background(Cream.copy(alpha = 0.18f)))
                BannerAd(ads.ready && !splash, Modifier.background(Ink).padding(top = 12.dp))
            }
            }
            if (offeringReminder) ReminderOffer(
                yes = {
                    offeringReminder = false
                    turnReminderOn("offer")
                },
                no = {
                    offeringReminder = false
                    turnReminderOff("offer")
                },
            )
        }
    }

    @Composable
    private fun androidx.compose.foundation.layout.BoxScope.Message() {
        val message = vm.message ?: return
        LaunchedEffect(message) {
            delay(2200)
            vm.message = null
        }
        Text(
            message,
            Modifier.align(Alignment.BottomCenter).padding(bottom = 100.dp, start = 24.dp, end = 24.dp)
                .clip(RoundedCornerShape(14.dp)).background(Cream).padding(horizontal = 14.dp, vertical = 9.dp),
            color = Ink, fontSize = 13.sp, textAlign = TextAlign.Center,
        )
    }

    private var lastFreeCoins = 0L

    /** While ads are paused the shop's coin gift is free, once every few minutes. */
    private fun freeCoins() {
        val now = System.currentTimeMillis()
        if (now - lastFreeCoins < 5 * 60_000L) {
            vm.message = "Come back in a few minutes for more"
        } else {
            lastFreeCoins = now
            vm.addCoins(Rules.AD_COINS)
        }
    }

    private fun nextLevel() {
        val a = vm.attempt
        if (a != null && ReminderPlan.offers(Reminder.asked(this), a.spec.level, a.daily)) offeringReminder = true else continueAfterWin()
    }

    /** A short ad now and then between levels, never in the first city. */
    private fun continueAfterWin() {
        val wins = vm.player.stats.wins
        if (vm.attempt?.daily != true && vm.player.reached > 6 && wins % 4 == 0) ads.showInterstitial { vm.next() } else vm.next()
    }

    private fun homeActions() = HomeActions(
        share = {
            Telemetry.tapped("share")
            val text = "I'm on level ${vm.player.level} of Sliding Numbers: City Puzzle. Come travel with me: ${storeLink()}"
            startActivity(Intent.createChooser(Intent(Intent.ACTION_SEND).setType("text/plain").putExtra(Intent.EXTRA_TEXT, text), "Share"))
        },
        follow = {
            Telemetry.tapped("follow")
            view(INSTAGRAM)
        },
        rate = {
            Telemetry.tapped("rate")
            try {
                startActivity(Intent(Intent.ACTION_VIEW, Uri.parse("market://details?id=$packageName")))
            } catch (e: ActivityNotFoundException) {
                view(storeLink())
            }
        },
        openBoard = if (PlayGamesService.configured(this)) {
            { board -> PlayGamesService.open(this, vm.player, board) { why -> vm.message = "Could not open this right now ($why)" } }
        } else {
            null
        },
        adPrivacy = if (ads.privacyChoicesNeeded) ({ ads.showPrivacyChoices() }) else null,
        reminderOn = reminderOn,
        toggleReminder = { if (reminderOn) turnReminderOff("settings") else turnReminderOn("settings") },
    )

    private fun storeLink() = "https://play.google.com/store/apps/details?id=com.dpjha.slidingnumbersplus"

    private fun view(url: String) {
        try {
            startActivity(Intent(Intent.ACTION_VIEW, Uri.parse(url)))
        } catch (e: ActivityNotFoundException) {
            vm.message = "No app can open this link"
        }
    }
}
