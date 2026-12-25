<h1 align="center">
  <img src="docs/quest-banner.png" width="100%" alt="Quest">
</h1>

<p align="center">
  <strong>Quest is an Android habit tracker that turns daily tasks into a pixel-art RPG.</strong><br>
  Check off quests on your home screen to earn XP and level up your character.
</p>

<p align="center">
  <img src="https://img.shields.io/badge/Android-8.0%2B-3DDC84?style=flat-square" alt="Android 8.0 and up">
  <img src="https://img.shields.io/badge/Kotlin-7F52FF?style=flat-square" alt="Kotlin">
  <img src="https://img.shields.io/badge/Jetpack-Compose-4285F4?style=flat-square" alt="Jetpack Compose">
  <img src="https://img.shields.io/badge/Jetpack-Glance-F2C14E?style=flat-square" alt="Jetpack Glance">
</p>

<p align="center">
  <a href="#your-first-quest">Your first quest</a> ·
  <a href="#home-screen-widget">Widget</a> ·
  <a href="#character-progression">Progression</a> ·
  <a href="#daily-history">History</a> ·
  <a href="#under-the-hood">Under the hood</a> ·
  <a href="#build-and-test">Build and test</a>
</p>

<p align="center">
  <img src="docs/screenshots/widget-4x4.gif" width="380" alt="Home screen widget: checking off the last three quests raises XP from 335 to 400"><br>
  <sub>Checking off the last three quests from the home screen. Screenshots use sample data.</sub>
</p>

## Your first quest

Want to read ten pages a day? Make it a quest that raises your character’s intelligence each time you finish.

1. Open the **Quests** tab (☰), tap `+`, and name your quest `Read 10 pages`.
2. Choose **INT** as the stat, set the difficulty to **Normal**, select **Every day**, and tap **Create**.
3. Add the **Quest** widget to your home screen. Once you’ve read ten pages, check the box to earn **20 XP** and **+1 INT**.

If reading was your last quest of the day, you also earn a **25 XP** all-clear bonus. That’s **45 XP** in one tap. Checked a box by mistake? Tap it again to undo the completion and its rewards.

<p align="center">
  <img src="docs/screenshots/today.png" width="30%" alt="Today tab with the character summary and today’s quest list">
  <img src="docs/screenshots/character.png" width="30%" alt="Character tab with the level 30 hero, stats, and equipment tier">
  <img src="docs/screenshots/history.png" width="30%" alt="History tab with streaks, a heatmap, and completion and XP charts"><br>
  <sub>The Today, Character, and History tabs</sub>
</p>

## Home screen widget

Resize the widget to choose how much of your day you want to see.

| Example size | What you can do |
| --- | --- |
| **2×2** | See your character, level, XP bar, and current streak. |
| **4×2** | Check off quests or undo them from the list beside your character. |
| **4×4** | See all four stats, your streak, and a history grid below the quest list. |

<p align="center">
  <img src="docs/screenshots/widget-4x2.png" height="240" alt="4×2 widget with the character and quest list">
  <img src="docs/screenshots/widget-2x2.png" height="240" alt="2×2 widget with the character, level, XP bar, and streak"><br>
  <sub>The 4×2 and 2×2 layouts</sub>
</p>

The layout adapts to the space your launcher provides. On supported Samsung Galaxy devices, you can also add the widget to your lock screen using **LockStar** in Good Lock.

## Character progression

<p align="center">
  <img src="app/src/main/res/drawable-nodpi/hero_tier_01.png" width="9%" alt="Level 1">
  <img src="app/src/main/res/drawable-nodpi/hero_tier_02.png" width="9%" alt="Level 10">
  <img src="app/src/main/res/drawable-nodpi/hero_tier_03.png" width="9%" alt="Level 20">
  <img src="app/src/main/res/drawable-nodpi/hero_tier_04.png" width="9%" alt="Level 30">
  <img src="app/src/main/res/drawable-nodpi/hero_tier_05.png" width="9%" alt="Level 40">
  <img src="app/src/main/res/drawable-nodpi/hero_tier_06.png" width="9%" alt="Level 50">
  <img src="app/src/main/res/drawable-nodpi/hero_tier_07.png" width="9%" alt="Level 60">
  <img src="app/src/main/res/drawable-nodpi/hero_tier_08.png" width="9%" alt="Level 70">
  <img src="app/src/main/res/drawable-nodpi/hero_tier_09.png" width="9%" alt="Level 80">
  <img src="app/src/main/res/drawable-nodpi/hero_tier_10.png" width="9%" alt="Level 90">
</p>

Your character starts at **level 1** and can reach **level 99**. The ten sprites above show the equipment you unlock along the way. Your first upgrade comes at level 10, with another every ten levels through level 90.

You choose which stat each quest improves. For example, you might assign **STR** to workouts, **INT** to reading, **DEX** to drawing, and **VIT** to a consistent bedtime.

| Difficulty | Experience | Stat gain |
| --- | ---: | ---: |
| Easy | 10 XP | +1 |
| Normal | 20 XP | +1 |
| Hard | 40 XP | +2 |

## Daily history

Each day starts at **4 AM local time**. If you finish reading at 1 AM on Tuesday, it counts toward Monday.

- **Daily quests** repeat on the days of the week you choose. A one-time **TODO** carries over each day until you finish it.
- If tomorrow’s schedule is empty, **Plan tomorrow** appears on today’s list. Scheduling a quest for tomorrow completes it automatically.
- Complete every quest by the end of the day to extend your streak. Leaving a quest unfinished resets the streak, even if the task carries over. Days with no scheduled quests leave your streak intact.

The **History** tab shows 53 weeks of daily completion rates in a heatmap. Weekly XP and stat growth charts show how your habits shape your character over time.

## Under the hood

- **The day ends on schedule.** Periodic WorkManager jobs drifted to around 7 AM on a Galaxy A34, so the widget still showed yesterday’s quests in the morning. An AlarmManager alarm now closes the day, even in Doze: just after 4 AM if you allow exact alarms, or a little later if you don’t. WorkManager stays as a backup, and opening the app or refreshing the widget closes any days missed while the phone was off.
- **One widget works on both the home and lock screens.** With Glance’s `Exact` and `Responsive` size modes, the widget never got past its loading message in LockStar. Quest uses `SizeMode.Single`, tracks size changes itself, and redraws the layout to fit.
- **Pixel art stays sharp.** Launchers smooth images when they resize them. Quest draws its sprites, borders, and history grid as bitmaps at the exact size they appear on screen.
- **Undoing a quest is exact.** The app stores total XP and calculates the level from it. Unchecking a quest subtracts its rewards, along with any level or all-clear bonus that depended on them.
- **Game rules don’t depend on Android.** The `domain` package is pure Kotlin, so its unit tests run without a device or emulator. Quest sources and completion checks sit behind interfaces, which leaves room for other implementations.

## Build and test

Open the project root in Android Studio and install **Android SDK Platform 37**. The Gradle daemon uses **JDK 25**. Run the `app` configuration on a device or emulator with **Android 8.0 (API 26)** or later.

Quest works offline without an account or a backend. It stores quests and character progress on the device in a Room database. If Android backup is turned on, that data can be included in the device’s backup.

To run the unit tests and build a debug APK from the project root, use the command for your platform.

**Windows PowerShell**

```powershell
.\gradlew.bat :app:testDebugUnitTest :app:assembleDebug
```

**macOS / Linux**

```sh
sh gradlew :app:testDebugUnitTest :app:assembleDebug
```

Gradle writes the APK to `app/build/outputs/apk/debug/app-debug.apk`.

### Code guide

| Path | What you’ll find |
| --- | --- |
| [domain](app/src/main/java/io/github/dydgh2011/quest/domain) | Pure Kotlin rules for scheduling quests, awarding XP, leveling up, and closing out each day |
| [data](app/src/main/java/io/github/dydgh2011/quest/data) | Room persistence and daily rollover scheduling with AlarmManager and WorkManager |
| [ui](app/src/main/java/io/github/dydgh2011/quest/ui) | Jetpack Compose screens for Today, Quests, Character, and History |
| [widget](app/src/main/java/io/github/dydgh2011/quest/widget) | Responsive Jetpack Glance layouts and quest checkbox actions |
| [tests](app/src/test/java/io/github/dydgh2011/quest/domain) | Unit tests for day boundaries, reward reversals, streaks, and other game rules |

You can adjust rewards by difficulty and the daily reset time in [GameConfig.kt](app/src/main/java/io/github/dydgh2011/quest/domain/GameConfig.kt).

## Project history

Development began in October 2026. I re-created this repository in December 2026 because the original history contained personal information, so earlier commits are not shown.

I designed the app and used it for a week to find what to improve. AI coding agents wrote most of the code, and the interface is still being reworked.

## Credits

- **Galmuri11** · Lee Minseo (quiple) · [SIL Open Font License 1.1](app/src/main/assets/licenses/galmuri_OFL.txt)
- **Fantasy UI Borders** · Kenney · [CC0 1.0](app/src/main/assets/licenses/kenney_fantasy_ui_borders_CC0.txt)
