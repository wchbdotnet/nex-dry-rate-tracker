package com.advancednex;

// Contribution and MVP model adapted from Nex Droprate Calculator (BSD-2-Clause).
final class NexOdds
{
    private NexOdds()
    {
    }

    static int roll(double share, boolean mvp)
    {
        double adjusted = Math.min(1, share * (mvp ? 1.10 : 1));
        return adjusted > 0 ? (int) Math.ceil(43 / adjusted) : 0;
    }

    static double chance(int roll)
    {
        return roll > 0 ? 1.0 / roll : 0;
    }

    static double killsPerHour(double ticks)
    {
        return ticks > 0 ? 6000 / (ticks + 61) : 0;
    }

    static double chanceOver(double chance, double kills)
    {
        return -Math.expm1(kills * Math.log1p(-chance));
    }
}
