# Nex Dry Rate Tracker

Nex Dry Rate Tracker is a RuneLite plugin for tracking personal and team dry streaks, estimating personal unique odds from observed damage, and logging the six tradeable Nex uniques.

## Using the sidebar

1. Enable **Nex Dry Rate Tracker** in RuneLite and open its sidebar tab.
2. Enter Nex's arena before the fight begins. The open Nex view shows personal and team dry streaks, your overall unique chance, live odds, and observed drops.
3. Open **Kill history** to inspect any logged kill. Each row shows the KC when available, observed team size, contribution, and estimated personal unique chance. Select a kill for damage, duration, MVP, recipients, and odds for the specific items that dropped. Selecting a recent drop opens the same details.
4. The overlay defaults to **Compact** with the **Classic** appearance. Use **Overlay appearance** to switch to the previous **Modern** look, then choose **Compact**, **Minimal**, or **Detailed**. The text colour, odds format, dry streaks, and post-kill visibility apply to both appearances. Classic also has heading, contribution, and translucent background colours.

**Personal dry** counts tracked kills with evidence that you qualified for loot. **Team dry** counts observed kills since any unique appeared in the local game messages, including yours. Missed messages or fights can leave gaps. The six tradeable uniques drive the streaks. Nexling uses a separate roll.

The estimate follows Nex Droprate Calculator's model of a 1-in-43 base roll scaled by observed damage share, with a 10% relative MVP bonus capped at a full share. **Overall chance of a unique** is one minus the product of all modeled kills' miss chances. Each kill contributes its own odds, so the calculation works across mixed team sizes. The coverage line shows how many logged kills supplied usable estimates.

Under **Details**, the hourly projection adds the original calculator's 61-tick respawn allowance. **Chance still dry** uses the product of the miss probabilities of measured eligible kills in your active streak. A fight first seen in progress can still contribute streak and drop evidence. Live odds require a full observed fight and the finished estimate uses loot eligibility evidence. The client can only sample damage and players it sees.

History is stored in RuneLite's per-account and per-game-mode configuration. The plugin makes no network requests of its own.

## Correct a missed unique

Open **Kill history**, select the live-tracked kill by KC, then choose **Correct drop**. Pick the item and whether it was yours or a teammate's. The saved correction updates the unique log and rebuilds both dry streaks. Imported rows have no recorded KC or drop data.

## Import from Nex Droprate Calculator

In **Details**, select **Import Nex log**. In the file picker, navigate to `.runelite/nex-droprate-calculator`, open your character's folder if present, and select `nex-kills.log`. An older root-level `.runelite/nex-kills.log` also works if it contains the same columns and belongs to the current character. Import works on the signed-in profile and leaves the original file intact. Selecting the same full log again refreshes the import without duplicating it. Rows at or after your first live tracked kill are excluded to avoid overlaps.

The old log records timestamps, fight times, contribution, and average player counts. Its kills appear in **Kill history**, the **Imported kills** count in Stats, and the overall odds estimate. The card header shows the first KC observed by live tracking as soon as the client reports one. Drops, streaks, and in-game KC come from live tracking.

## Feedback

Report bugs and feature requests in [GitHub Issues](https://github.com/wchbdotnet/nex-dry-rate-tracker/issues). Include the RuneLite version and what you observed.

## Build and run

Use JDK 21 to run Gradle. The plugin compiles to Java 11 bytecode.

```powershell
.\gradlew.bat clean build
.\gradlew.bat run
```

To build against a specific client version, add `-PruneLiteVersion=<version>`. The `run` task loads the plugin through RuneLite's development entry point.

## Credits

- Contribution and MVP estimates are adapted from [Nex Droprate Calculator](https://github.com/Worley03/nex-droprate-calculator/tree/48217ba0e2915e9553c922d73034c5f2866fc4a7) by Smug Pepe, W0RL3Y, and contributors. The BSD 2-Clause notice is included.
- The sidebar typography, paired streak counters, stats and loot grids, and recent-drop rows are adapted from Bunni Pig's [Dry Rate Tracker](https://github.com/georgebunn97/dry-rate/tree/c2e889ccc9767c9fd901ae64cd3e0a5404e96a85). Its BSD 2-Clause notice is included.
- The plugin icon uses a close crop of the supplied Old School RuneScape Nex artwork with a shadow and contrasting backdrop.
- The development launcher and Gradle scaffold follow the [RuneLite example plugin](https://github.com/runelite/example-plugin).
