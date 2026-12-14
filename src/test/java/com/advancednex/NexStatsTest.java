package com.advancednex;

import com.google.gson.Gson;
import net.runelite.api.ChatMessageType;
import org.junit.Test;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertTrue;

public class NexStatsTest
{
    @Test
    public void usesOriginalContributionRollAndMvpCap()
    {
        assertEquals(0, NexOdds.roll(0, false));
        assertEquals(215, NexOdds.roll(0.20, false));
        assertEquals(196, NexOdds.roll(0.20, true));
        assertEquals(43, NexOdds.roll(1, true));
        assertEquals(30, NexOdds.killsPerHour(139), 1e-12);
        assertEquals(0.19, NexOdds.chanceOver(0.10, 2), 1e-12);
    }

    @Test
    public void recordsMultipleDropsAndDeduplicatesPersonalMessages()
    {
        NexStats stats = new NexStats();
        stats.record(new NexKill(fight(true, true)));
        NexFight drop = fight(true, true);
        AdvancedNexPlugin.recordFightMessage(drop, ChatMessageType.FRIENDSCHATNOTIFICATION,
            "Test Player has received a drop: Torva full helm (damaged) (Nex).", "test player");
        AdvancedNexPlugin.recordFightMessage(drop, ChatMessageType.GAMEMESSAGE,
            "Nex dropped: 1 x Torva full helm (damaged), 2,000 x Coins.", "test player");
        AdvancedNexPlugin.recordFightMessage(drop, ChatMessageType.FRIENDSCHATNOTIFICATION,
            "player a has received a drop: Torva full helm.", "test player");
        AdvancedNexPlugin.recordFightMessage(drop, ChatMessageType.SPAM,
            "player b received a drop: 1 x Torva full helm.", "test player");
        AdvancedNexPlugin.recordFightMessage(drop, ChatMessageType.PUBLICCHAT,
            "player c has received a drop: Torva full helm.", "test player");
        AdvancedNexPlugin.recordFightMessage(drop, ChatMessageType.GAMEMESSAGE,
            "Your Nex kill count is: 4,398.", "test player");
        stats.record(new NexKill(drop));

        assertEquals(2, stats.kills);
        assertEquals(0, stats.personalDry);
        assertEquals(0, stats.teamDry);
        assertEquals(1, stats.longestPersonal);
        assertEquals(0, stats.dryLog, 0);
        assertEquals(1, (int) stats.personal.get(NexUnique.HELM));
        assertEquals(2, (int) stats.seen.get(NexUnique.HELM));
        assertEquals(3, stats.recent.size());
        assertEquals(4398, stats.recent.get(0).kc);
        assertEquals(1, stats.recent.get(0).dry);
    }

    @Test
    public void separatesPersonalEligibilityAndOddsCoverage()
    {
        NexStats stats = new NexStats();
        stats.record(new NexKill(fight(true, true)));
        stats.record(new NexKill(fight(true, false)));
        stats.record(new NexKill(fight(false, true)));
        NexFight teamDrop = fight(true, true);
        AdvancedNexPlugin.recordFightMessage(teamDrop, ChatMessageType.FRIENDSCHATNOTIFICATION,
            "Teammate received a drop: Nihil horn (Nex)", "test player");
        stats.record(new NexKill(teamDrop));

        assertEquals(1, (int) stats.seen.get(NexUnique.HORN));
        assertEquals("Teammate", stats.recent.get(0).recipient);
        assertEquals(4, stats.kills);
        assertEquals(3, stats.personalDry);
        assertEquals(0, stats.teamDry);
        assertEquals(3, stats.longestTeam);
        assertEquals(3, stats.samples);
        assertEquals(Math.pow(1 - 1.0 / 215, 2), Math.exp(stats.dryLog), 1e-12);
    }

    @Test
    public void backdatesCorrectionsAndReplaysStreaksAfterReload()
    {
        NexFight historical = fight(true, true);
        historical.kc = 100;
        NexKill kill = new NexKill(historical);
        NexKill dry = new NexKill(fight(true, true));
        NexFight.Drop teammate = new NexFight.Drop(NexUnique.VAMBRACES, false, "Teammate");

        NexKill corrected = kill.withDrop(teammate);
        org.junit.Assert.assertSame(corrected, corrected.withDrop(teammate));
        Gson gson = new Gson();
        NexKill reloaded = gson.fromJson(gson.toJson(corrected), NexKill.class);
        NexStats stats = NexStats.replay(java.util.List.of(dry, reloaded, dry), null);
        assertEquals(3, stats.personalDry);
        assertEquals(1, stats.teamDry);
        assertEquals(100, stats.recent.get(0).kc);
        assertEquals(1, stats.recent.get(0).dry);

        corrected = reloaded.withDrop(new NexFight.Drop(NexUnique.HORN, true, "You"));
        stats = NexStats.replay(java.util.List.of(dry, corrected, dry), null);
        assertEquals(1, stats.personalDry);
        assertEquals(1, stats.teamDry);
        assertEquals(1, stats.longestPersonal);
        assertEquals(1, stats.longestTeam);
        assertEquals(1, (int) stats.personal.get(NexUnique.HORN));
        assertEquals(1, (int) stats.seen.get(NexUnique.VAMBRACES));
        assertEquals(3, stats.overallSamples());
        assertEquals(kill.timestamp, corrected.timestamp);
    }

    @Test
    public void historyIsBoundedAndRoundTrips()
    {
        NexStats stats = new NexStats();
        for (int i = 1; i <= 10; i++)
        {
            NexFight fight = fight(true, true);
            fight.kc = i;
            fight.drop(NexUnique.VAMBRACES, "", true);
            stats.record(new NexKill(fight));
        }
        Gson gson = new Gson();
        NexStats loaded = gson.fromJson(gson.toJson(stats), NexStats.class);

        assertEquals(8, loaded.recent.size());
        assertEquals(10, loaded.recent.get(0).kc);
        assertEquals(3, loaded.recent.get(7).kc);
        assertEquals(10, (int) loaded.personal.get(NexUnique.VAMBRACES));
        assertTrue(loaded.expected > 0);
        assertEquals(NexUnique.BODY, NexUnique.fromDrop("Torva platebody (damaged)"));
    }

    @Test
    public void combinesEachKillsOddsAcrossSizesAndImportedHistory()
    {
        NexStats stats = new NexStats();
        NexFight small = fight(true, true);
        small.damage = small.teamDamage / 2;
        small.mvp = true;
        stats.record(new NexKill(small));
        stats.record(new NexKill(fight(true, true)));
        stats.record(new NexKill(fight(false, true)));
        stats.legacy = LegacyNexLog.fromEntries(java.util.List.of(
            new NexKill("2026-01-01 10:00:00", 60, 0.10, 10)));

        assertEquals(3, stats.overallSamples());
        assertEquals(1 - (1 - 1.0 / 79) * (1 - 1.0 / 215) * (1 - 1.0 / 430),
            stats.overallChance(), 1e-12);
    }

    static NexFight fight(boolean full, boolean eligible)
    {
        NexFight fight = new NexFight(0, full);
        fight.deathTick = 150;
        fight.damage = 620;
        fight.teamDamage = 3100;
        fight.sampleTicks = 150;
        fight.playerTicks = 750;
        fight.eligible = eligible;
        return fight;
    }
}
