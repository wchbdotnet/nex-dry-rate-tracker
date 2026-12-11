package com.advancednex;

import com.google.gson.Gson;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;
import net.runelite.client.config.ConfigManager;

final class NexHistory
{
    private static final int CHUNK_SIZE = 24;
    private static final String GROUP = NexConfig.GROUP;
    private static final String LIVE = "liveKillsV1_";
    private static final String LEGACY = "legacyKillsV1_";
    private static final String LEGACY_SLOT = "legacySlotV1";
    private final ConfigManager config;
    private final Gson gson;

    NexHistory(ConfigManager config, Gson gson)
    {
        this.config = config;
        this.gson = gson;
    }

    List<NexKill> live()
    {
        return read(LIVE);
    }

    List<NexKill> legacy()
    {
        return read(legacyKey(legacySlot()));
    }

    void append(List<NexKill> previous, NexKill kill)
    {
        int index = previous.size() / CHUNK_SIZE;
        int from = index * CHUNK_SIZE;
        List<NexKill> chunk = new ArrayList<>(previous.subList(from, previous.size()));
        chunk.add(kill);
        put(LIVE + index, chunk);
    }

    void replaceLiveKill(List<NexKill> kills, int index, NexKill corrected)
    {
        int chunkIndex = index / CHUNK_SIZE;
        int from = chunkIndex * CHUNK_SIZE;
        List<NexKill> chunk = new ArrayList<>(kills.subList(from, Math.min(from + CHUNK_SIZE, kills.size())));
        chunk.set(index - from, corrected);
        put(LIVE + chunkIndex, chunk);
    }

    void replaceLegacy(List<NexKill> kills)
    {
        boolean previous = legacySlot();
        String staging = legacyKey(!previous);
        clear(staging);
        for (int from = 0; from < kills.size(); from += CHUNK_SIZE)
        {
            put(staging + from / CHUNK_SIZE, kills.subList(from, Math.min(from + CHUNK_SIZE, kills.size())));
        }
        config.setRSProfileConfiguration(GROUP, LEGACY_SLOT, Boolean.toString(!previous));
        clear(legacyKey(previous));
    }

    void reset()
    {
        clear(LIVE);
        clear(legacyKey(true));
        clear(legacyKey(false));
        config.unsetRSProfileConfiguration(GROUP, LEGACY_SLOT);
    }

    private boolean legacySlot()
    {
        return Boolean.parseBoolean(config.getRSProfileConfiguration(GROUP, LEGACY_SLOT));
    }

    private static String legacyKey(boolean slot)
    {
        return LEGACY + (slot ? "b_" : "a_");
    }

    private List<NexKill> read(String prefix)
    {
        List<NexKill> kills = new ArrayList<>();
        for (int index = 0; ; index++)
        {
            String json = config.getRSProfileConfiguration(GROUP, prefix + index);
            if (json == null)
            {
                return kills;
            }
            kills.addAll(Arrays.asList(gson.fromJson(json, NexKill[].class)));
        }
    }

    private void put(String key, List<NexKill> kills)
    {
        config.setRSProfileConfiguration(GROUP, key, gson.toJson(kills));
    }

    private void clear(String prefix)
    {
        int end = 0;
        while (config.getRSProfileConfiguration(GROUP, prefix + end) != null)
        {
            end++;
        }
        for (int i = end - 1; i >= 0; i--)
        {
            config.unsetRSProfileConfiguration(GROUP, prefix + i);
        }
    }
}
