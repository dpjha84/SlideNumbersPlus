# Sliding Numbers: City Puzzle 3.0: handoff

Name (chosen by DP, replaces "Sliding Numbers+"): Play Store title **Sliding Numbers: City Puzzle** (set in Play Console), launcher label **Sliding Numbers**. Suggested short description: "Slide the tiles, solve number puzzles and tour the world's cities". The package name is unchanged.

## Who and what
- Owner: DP, studio **Pixel Pocket** (Instagram @pixelpocket.apps).
- Native Kotlin/Compose rebuild of **Sliding Numbers+**, now Sliding Numbers: City Puzzle (`com.dpjha.slidingnumbersplus`), versionCode 314, upgrading the existing Play listing. It follows his ColorSort game's systems and polish, with sliding-puzzle gameplay.
- `main` is the latest released code (DP's rule since 23 Dec 2026, for all his apps). Start a feature branch from `main`, and bring it back into `main` on DP's say-so. `v3-rewrite` and the **Sync main to v3-rewrite** workflow are no longer used.
- Once a version is live on Play, run **Publish GitHub release** (`release.yml`) with the ID of the CI run whose AAB was uploaded: it tags that commit and attaches those exact files.
- There is no Android SDK in the cloud workspace: **CI is the only compiler**. Push, then read the result.

## Locked design
DP approved the web preview and asked for the full build. The reference is `docs/design/locked/preview.html` (`build.py` embeds the instrument samples). Keep these:
- Living city backdrop: city × sunrise/day/sunset/night × clear/rain/snow/autumn/spring. Each city's five levels walk through different skies (`Levels.moods`).
- The board carries the same city, season and time: translucent tiles, themed rim, weather inside the board.
- Sliding must feel instant: 45 ms glide, swipe commits at 20% of a cell.
- Sound stays soft (he asked twice to lower it). Recorded instruments: tonejs-instruments, CC BY 3.0, so keep the credit line.
- Boards, rows × cols: 3×3, 4×3, 4×4, 5×4, 5×5, 6×5, 6×6.

## What is built
| Area | Where |
|---|---|
| Engine, levels, par, moods, daily puzzle | `game/PuzzleEngine.kt`, `game/Levels.kt`, `game/BoardTable.kt` (pre-solved boards: par = about 2.5 x best moves + 2) |
| Moves, undo, free moves, hints | `game/Session.kt`, `game/Solver.kt` |
| Save format, economy, streak, chests, achievements, cloud merge | `game/Player.kt`, `game/Rules.kt` |
| Saving and upgrade from the 2.x and MAUI builds | `data/GameStore.kt` |
| Scenes, tiles, board, sound | `ui/art/`, `ui/board/`, `audio/` |
| Home, levels, game and win, rewards, themes, shop, passport, stats | `ui/screens/` |
| Play Games, ads with consent, review prompt | `services/` |

`ui/art/Landmarks.kt` serves cities 8 to 21 and is a **simple first draft**. They also share three music tracks with the first seven. The daily puzzle only uses the first seven cities for that reason.

## Checking changes
- `Build` (`.github/workflows/build.yml`, every push): unit tests, debug APK, signed release AAB and APK.
- `Emulator screenshots` (`tools/ci_screens.py`): plays level 1 to the win card, resumes a saved board, visits later skies, and checks that both older save formats keep the player's level. It runs when that script or its workflow changes. Thumbnails are printed into the log as base64 (`IMG <path> <data>`).
- Debug builds use the id `com.dpjha.slidingnumbersplus.debug`, so they install beside the Play version.

## Not verified
- No real phone yet: smoothness, battery, sound levels, vibration and swipe feel are unjudged. The emulator renders in software, so its frame times mean nothing.
- Play Games has no ids, so it has never run. Real ads only load in a release build and have not been seen.
- Upgrade over the real Play install (same signing key) is untried.

## Needed from DP before release
1. Signing secrets in GitHub (`ANDROID_KEYSTORE_BASE64`, `ANDROID_KEYSTORE_PASSWORD`, `ANDROID_KEY_ALIAS`, `ANDROID_KEY_PASSWORD`). They are empty, so the CI bundle is **unsigned**. Never commit a keystore.
2. AdMob: ids are in `gradle.properties` (release only; debug uses Google test ids). Banner on every screen, interstitial every 4th win after the first city, rewarded in the shop. In the AdMob console, publish a consent message under Privacy & messaging.
3. Play Games ids in `res/values/play_games_ids.xml`. Empty ids hide the button.
4. Play Console: data safety and ads declarations must match the ads decision.

## Possible next steps
Richer art and music for cities 8 to 21, city arrival card, daily leaderboard, level-jump debug shortcut, store graphics and launch reel.

Music (DP, 27 Nov): silent outside the puzzle screen, fades in over about 2.5 s on a puzzle, and stays off if another app is already playing unless the player switches it on by hand.

## Ads

Nothing may cover the banner and the banner may cover nothing: it sits in its own band under a divider.
**AdMob suspension:** the account was suspended for invalid traffic (notice 3 Dec 2026, 29 days). `AdsPause` in `services/Ads.kt` switches ads off until 5 Jan 2027 UTC: no SDK start, no banner, no between-level ads; empty boosters refill free, and the Shop coin gift is free every 5 minutes. After that date ads return with no new release. Never tap live ads, never open a second AdMob account.

Failed full-screen ad loads are retried three times (30 s, 60 s, 120 s). The AdMob account needs a published consent message for this app.

## Points and leaderboards

`game/Points.kt` scores each solve. Total points and daily points go to two Play Games leaderboards using the ids in `res/values/play_games_ids.xml` (Cloud project 835736831035, still named "Default Gemini Project"; do not delete it). Achievement ids are still empty. The debug build cannot sign in, so test through Play internal testing.

## Rankings and Settings

Players never see the words "Play Games". Home has a **Rankings** button: a page with the Total and Daily point leaderboards (each opens its own board) and an Achievements card. **Settings** (a link under the home buttons) holds sound, share, rate, follow, ad privacy choices and the about text. The 13 achievements in `Rules.achievements` are mirrored to Play Games once their ids are filled in `play_games_ids.xml`, in the same order as the file. The sign-in error text in brackets is kept on purpose while sign-in is being tested.

## Session state, 9 Dec 2026 (for Claude Code)
Build: versionCode 316 on branch v3-rewrite, CI green, signed with the upload key (SHA1 67:84:3A:C2:34:67:93:C6:67:FF:82:14:E5:DD:2B:7B:A9:7F:50:87). GitHub Actions is the only compiler; check runs with `gh api repos/dpjha84/SlideNumbersPlus/actions/runs?head_sha=<sha>`.

Play Games sign-in ("not signed in") was fixed on the Google side, not in code. Play lists two app signing keys for this app; only the newer (SHA-1 8B:7A:34:93:7B:66:08:3C:54:FD:20:65:34:62:55:44:78:44:F1:AC) was registered. A second Android OAuth client for the previous key (SHA-1 0E:58:F9:BA:89:27:C8:D8:60:13:16:B5:E9:3C:B2:E5:5F:0B:6D:C9) was created in Google Cloud project 835736831035 and added as a second Play Games credential, then published. Leaderboards now work for DP.

Achievements: 13 created and published in Play Console (920 of 2000 points) via bulk import; zip and CSVs are built from docs/store/achievements/ (docs/store/achievements.zip). IDs are wired in app/src/main/res/values/play_games_ids.xml. Achievements can take a few hours to show for players. Still to confirm on a device: Rankings → Achievements after installing 316.

Ads: AdMob is suspended (invalid traffic). In-app ads are paused until 5 Jan 2027 UTC (AdsPause.UNTIL_MS in services/Ads.kt), rewards are free meanwhile. The menu-only banner DP agreed to is built in 3.1.0 (versionCode 317): when ads return the banner shows on every screen except the puzzle screen (MainActivity, `screen != Screen.GAME`). Between-level and rewarded ads are unchanged.

3.1.0 also lowers the home-screen animation cost: the backdrop clock sleeps between updates and runs at about 15 fps (25 for rain) instead of 30 (`sceneStep` in ui/art/Backdrop.kt). Still to judge on a real phone.

Google Ads (user acquisition, separate from AdMob): campaign "Sliding Numbers | Android | India | Installs", id 24620507479, account PixelPocket (108-592-8407), INR 25/day, India, English and Hindi, maximise installs, no target CPI. Published 9 Dec. Image assets in docs/store/ads/. WatchPilot campaign in the same account is disapproved; Cloneout and ColorSort are ended. Scheduled tasks: a one-off check ~3h after launch, and a daily check at 11:17 IST (trigger trig_01NFGJB6ZpQH8uB6AaZasGeB) that reports and fixes ad issues; it never raises the budget above INR 25.

Firebase (3.1.0, branch release/3.1): Crashlytics and Analytics, app "sliding-numbers" (com.dpjha.slidingnumbersplus) in Firebase project movieverse-dd226. Only the release id is registered; debug builds skip Firebase. google-services.json is not in git: CI writes it from the GOOGLE_SERVICES_JSON secret, and without it the build has Firebase off. Events: level_start/level_end, daily_start/daily_complete, booster_used, spend_virtual_currency (services/Telemetry.kt). Analytics collects no advertising id. Play data safety must list crash logs, diagnostics and app interactions. The Firebase API key was in git history before it was moved out; restrict it to the Android app in Google Cloud and close the GitHub secret alert.

First-launch help and cleaner data (3.1.1, versionCode 318, branch feature/first-launch-guide). Firebase for 10 to 22 Dec: 40 first opens, 31 started a level, 5 finished one.
- A player with no wins opens straight on level 1 (`Guide.startsOnBoard`); a finger points at each next tile. Levels 1 to 5 now need 2, 4, 6, 10 and 14 moves (`BoardTable`), and carry a line of help.
- A hinted tile glows until the board changes. In levels 2 to 5 a stuck player (15 s without a move, or over 1.5 times the 3-star target) is offered a free hint.
- New events: tutorial_begin/tutorial_complete (level 1) and level_quit (level_name, how = home/restart/left_app, moves, placed). Register how, moves, placed and level_name as custom dimensions/metrics in Google Analytics to see them in reports.
- Progress events: screen_view per page (home, levels, game, daily, shop...), streak_chest, booster_empty, booster_refill (source ad/free), reward_claimed, theme_selected, promo_tap (share/rate/follow). level_start carries resumed; level_end and daily_complete carry first_clear, so replays can be left out. User properties: level_reached, daily_streak, daily_wins. Register the ones you report on as custom dimensions/metrics in Google Analytics; they only fill from the day they are registered.
- Daily reminder (319, branch feature/daily-reminder): opt-in, one notification around 19:00 local while the daily is unsolved (services/Reminder.kt, WorkManager; rules in game/ReminderPlan.kt). Offered once, on leaving the win card after level 3 or a daily; switch in Settings. Never between 22:00 and 19:00, never while the game is open, silent after 7 ignored in a row until the game is opened. Tapping it opens the daily. State is per phone (prefs "reminder"), not in the cloud save. Events: reminder_choice (answer, source), reminder_sent (in_row), reminder_opened.
- Test devices send no analytics (`services/TestDevice.kt`): emulators, Test Lab, copies not installed from Play, phones with USB debugging on, and any phone marked by tapping the version line in Settings seven times. The manifest starts analytics off, so not even first_open leaks. Crashlytics stays on.

Open items: verify 316 achievements on device; check 3.1.0 home-screen smoothness on a phone; optional Instagram post for Rankings; review Google Ads results after a few days.
