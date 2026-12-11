package com.advancednex;

import java.util.ArrayList;
import java.util.EnumMap;
import java.util.List;
import java.util.Map;

final class NexStats
{
    int kills;
    int latestKc;
    int firstKc;
    int personalDry;
    int teamDry;
    int longestPersonal;
    int longestTeam;
    int samples;
    int oddsSamples;
    int dryOddsSamples;
    int mvps;
    long ticks;
    long damage;
    long teamDamage;
    double shares;
    double players;
    double expected;
    double dryLog;
    double overallLog;
    String firstLive;
    LegacyNexLog legacy;
    final Map<NexUnique, Integer> personal = new EnumMap<>(NexUnique.class);
    final Map<NexUnique, Integer> seen = new EnumMap<>(NexUnique.class);
    final List<Recent> recent = new ArrayList<>();

    static NexStats replay(List<NexKill> kills, LegacyNexLog legacy)
    {
        NexStats stats = new NexStats();
        stats.legacy = legacy;
        stats.firstLive = kills.isEmpty() ? null : kills.get(0).timestamp;
        for (NexKill kill : kills)
        {
            stats.record(kill);
        }
        return stats;
    }

    void record(NexKill fight)
    {
        kills++;
        latestKc = Math.max(latestKc, fight.kc);
        if (firstKc == 0 && fight.kc > 0)
        {
            firstKc = fight.kc;
        }
        boolean personalUnique = false;
        int dryBefore = personalDry;
        int teamDryBefore = teamDry;
        for (NexFight.Drop drop : fight.drops)
        {
            (drop.personal ? personal : seen).merge(drop.item, 1, Integer::sum);
            recent.add(0, new Recent(drop.item, drop.personal, drop.recipient, fight.kc, kills,
                drop.personal ? dryBefore : teamDryBefore));
            personalUnique |= drop.personal;
        }
        if (recent.size() > 8)
        {
            recent.subList(8, recent.size()).clear();
        }

        // Team streak counts all observed completions. Personal requires positive reward evidence.
        teamDry = fight.drops.isEmpty() ? teamDry + 1 : 0;
        if (personalUnique)
        {
            personalDry = 0;
            dryOddsSamples = 0;
            dryLog = 0;
        }
        else if (fight.eligible)
        {
            personalDry++;
        }
        longestPersonal = Math.max(longestPersonal, personalDry);
        longestTeam = Math.max(longestTeam, teamDry);

        if (fight.fullSample)
        {
            samples++;
            ticks += Math.round(fight.seconds / 0.6);
            damage += fight.damage;
            teamDamage += fight.teamDamage;
            shares += fight.share;
            players += fight.players;
            mvps += fight.mvp ? 1 : 0;
        }
        if (fight.estimated)
        {
            double chance = fight.probability();
            double logMiss = Math.log1p(-chance);
            oddsSamples++;
            overallLog += logMiss;
            expected += chance;
            if (!personalUnique)
            {
                dryLog += logMiss;
                dryOddsSamples++;
            }
        }
    }

    double averageChance()
    {
        return oddsSamples > 0 ? expected / oddsSamples : 0;
    }

    int overallSamples()
    {
        return oddsSamples + (legacy == null ? 0 : legacy.kills);
    }

    double overallChance()
    {
        return -Math.expm1(overallLog + (legacy == null ? 0 : legacy.logMiss));
    }

    static final class Recent
    {
        final NexUnique item;
        final boolean personal;
        final String recipient;
        final int kc;
        final int kill;
        final int dry;

        Recent(NexUnique item, boolean personal, String recipient, int kc, int kill, int dry)
        {
            this.item = item;
            this.personal = personal;
            this.recipient = recipient;
            this.kc = kc;
            this.kill = kill;
            this.dry = dry;
        }
    }
}
