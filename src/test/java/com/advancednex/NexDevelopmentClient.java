package com.advancednex;

import net.runelite.client.RuneLite;
import net.runelite.client.externalplugins.ExternalPluginManager;

public final class NexDevelopmentClient
{
    @SuppressWarnings("unchecked")
    public static void main(String[] args) throws Exception
    {
        ExternalPluginManager.loadBuiltin(AdvancedNexPlugin.class);
        RuneLite.main(args);
    }
}
