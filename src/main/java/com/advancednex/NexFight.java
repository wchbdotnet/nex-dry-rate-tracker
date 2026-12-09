package com.advancednex;

import java.util.LinkedHashMap;
import java.util.Map;

final class NexFight
{
    final boolean completeSample;
    final int startTick;
    final Map<String, Drop> drops = new LinkedHashMap<>();
    int damage;
    int teamDamage;
    int startingPlayers;
    int currentPlayers;
    int sampleTicks;
    long playerTicks;
    int deathTick = -1;
    int kc;
    String finishedAt;
    boolean eligible;
    boolean mvp;

    NexFight(int startTick, boolean completeSample)
    {
        this.startTick = startTick;
        this.completeSample = completeSample;
    }

    double share()
    {
        return teamDamage > 0 ? (double) damage / teamDamage : 0;
    }

    int ticks(int now)
    {
        return Math.max(0, (deathTick < 0 ? now : deathTick) - startTick);
    }

    double players()
    {
        return sampleTicks > 0 ? (double) playerTicks / sampleTicks : 0;
    }

    void drop(NexUnique item, String recipient, boolean personal)
    {
        String key = item.name() + "/" + (personal ? "" : recipient.toLowerCase(java.util.Locale.ROOT));
        drops.putIfAbsent(key, new Drop(item, personal, personal ? "You" : recipient));
    }

    static final class Drop
    {
        final NexUnique item;
        final boolean personal;
        final String recipient;

        Drop(NexUnique item, boolean personal, String recipient)
        {
            this.item = item;
            this.personal = personal;
            this.recipient = recipient;
        }
    }
}
