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

    NexKill withDrop(NexFight.Drop drop)
    {
        for (NexFight.Drop existing : drops)
        {
            if (existing.item == drop.item && existing.personal == drop.personal
                && (drop.personal || existing.recipient.equalsIgnoreCase(drop.recipient)))
            {
                return this;
            }
        }
        return new NexKill(this, drop);
    }

    private NexKill(NexKill kill, NexFight.Drop drop)
    {
        timestamp = kill.timestamp;
        kc = kill.kc;
        startingPlayers = kill.startingPlayers;
        players = kill.players;
        damage = kill.damage;
        teamDamage = kill.teamDamage;
        share = kill.share;
        seconds = kill.seconds;
        fullSample = kill.fullSample;
        eligible = kill.eligible || drop.personal;
        estimated = fullSample && eligible;
        mvp = kill.mvp;
        imported = kill.imported;
        roll = estimated ? NexOdds.roll(share, mvp) : 0;
        drops = new ArrayList<>(kill.drops);
        drops.add(drop);
    }

    double probability()
    {
        return NexOdds.chance(roll);
    }
}
