package com.advancednex;

import java.util.ArrayList;
import java.util.List;

final class NexKill
{
    final String timestamp;
    final int kc;
    final int startingPlayers;
    final double players;
    final int damage;
    final int teamDamage;
    final double share;
    final double seconds;
    final int roll;
    final boolean fullSample;
    final boolean estimated;
    final boolean mvp;
    final boolean eligible;
    final boolean imported;
    final List<NexFight.Drop> drops;

    NexKill(NexFight fight)
    {
        timestamp = fight.finishedAt == null ? LegacyNexLog.now() : fight.finishedAt;
        kc = fight.kc;
        startingPlayers = fight.startingPlayers;
        players = fight.players();
        damage = fight.damage;
        teamDamage = fight.teamDamage;
        share = fight.share();
        seconds = fight.ticks(fight.deathTick) * 0.6;
        fullSample = fight.completeSample && teamDamage > 0 && seconds > 0;
        estimated = fullSample && fight.eligible;
        mvp = fight.mvp;
        eligible = fight.eligible;
        imported = false;
        roll = estimated ? NexOdds.roll(share, mvp) : 0;
        drops = new ArrayList<>(fight.drops.values());
    }

    NexKill(String timestamp, double seconds, double share, double players)
    {
        this.timestamp = timestamp;
        this.seconds = seconds;
        this.share = share;
        this.players = players;
        kc = startingPlayers = damage = teamDamage = 0;
        roll = NexOdds.roll(share, false);
        fullSample = estimated = imported = true;
        eligible = mvp = false;
        drops = List.of();
    }

    double probability()
    {
        return NexOdds.chance(roll);
    }
}
