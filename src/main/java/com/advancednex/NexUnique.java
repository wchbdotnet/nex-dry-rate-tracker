package com.advancednex;

import java.util.Locale;
import net.runelite.api.gameval.ItemID;

enum NexUnique
{
    HELM("Torva full helm", ItemID.BROKEN_TORVA_HELM, 2),
    BODY("Torva platebody", ItemID.BROKEN_TORVA_CHEST, 2),
    LEGS("Torva platelegs", ItemID.BROKEN_TORVA_LEGS, 2),
    VAMBRACES("Zaryte vambraces", ItemID.ZARYTE_VAMBRACES, 3),
    HORN("Nihil horn", ItemID.NIHIL_HORN, 2),
    HILT("Ancient hilt", ItemID.GODWARS_GODSWORD_HILT_ANCIENT, 1);

    final String label;
    final int id;
    final double weight;

    NexUnique(String label, int id, int weight)
    {
        this.label = label;
        this.id = id;
        this.weight = weight / 12.0;
    }

    static NexUnique fromId(int id)
    {
        for (NexUnique item : values())
        {
            if (item.id == id)
            {
                return item;
            }
        }
        return null;
    }

    static NexUnique fromDrop(String text)
    {
        String name = text.trim().toLowerCase(Locale.ROOT);
        for (NexUnique item : values())
        {
            String label = item.label.toLowerCase(Locale.ROOT);
            if (name.equals(label) || name.equals(label + " (damaged)"))
            {
                return item;
            }
        }
        return null;
    }
}
