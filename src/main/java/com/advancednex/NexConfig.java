package com.advancednex;

import java.awt.Color;
import net.runelite.client.config.Alpha;
import net.runelite.client.config.Config;
import net.runelite.client.config.ConfigGroup;
import net.runelite.client.config.ConfigItem;

@ConfigGroup(NexConfig.GROUP)
public interface NexConfig extends Config
{
    String GROUP = "advancednexcalculator";

    enum Display
    {
        OFF("Off"),
        COMPACT("Compact"),
        ICON("Minimal"), // Keep the saved key from the old icon layout.
        DETAILED("Detailed");

        private final String text;

        Display(String text)
        {
            this.text = text;
        }

        @Override
        public String toString()
        {
            return text;
        }
    }

    enum Appearance
    {
        CLASSIC("Classic"),
        MODERN("Modern");

        private final String label;

        Appearance(String label)
        {
            this.label = label;
        }

        @Override
        public String toString()
        {
            return label;
        }
    }

    @ConfigItem(keyName = "overlayDisplay", name = "Overlay style",
        description = "Choose how the Nex fight estimate appears in the game view", position = 0)
    default Display overlayDisplay()
    {
        return Display.COMPACT;
    }

    @ConfigItem(keyName = "overlayAppearance", name = "Overlay appearance",
        description = "Choose the classic bordered panel or the previous modern look", position = 1)
    default Appearance overlayAppearance()
    {
        return Appearance.CLASSIC;
    }

    @ConfigItem(keyName = "overlayAfterFight", name = "Show after kill",
        description = "Keep the final estimate visible for about 30 seconds", position = 2)
    default boolean overlayAfterFight()
    {
        return true;
    }

    @ConfigItem(keyName = "overlayStreaks", name = "Show dry streaks",
        description = "Include personal and team dry streaks on the overlay", position = 3)
    default boolean overlayStreaks()
    {
        return false;
    }

    @ConfigItem(keyName = "overlayRoll", name = "Show odds as 1 in N",
        description = "Use reciprocal odds in place of a percentage", position = 4)
    default boolean overlayRoll()
    {
        return true;
    }

    @ConfigItem(keyName = "overlayTitleColor", name = "Title colour",
        description = "Heading colour in Classic appearance", position = 5)
    default Color overlayTitleColor()
    {
        return new Color(255, 200, 56);
    }

    @ConfigItem(keyName = "overlayTextColor", name = "Text colour",
        description = "Colour of overlay labels and values in both appearances", position = 6)
    default Color overlayTextColor()
    {
        return Color.WHITE;
    }

    @ConfigItem(keyName = "overlayContributionColor", name = "Contribution colour",
        description = "Contribution percentage colour in Classic appearance", position = 7)
    default Color overlayContributionColor()
    {
        return new Color(255, 110, 96);
    }

    @Alpha
    @ConfigItem(keyName = "overlayBackgroundColor", name = "Background colour",
        description = "Background colour and transparency in Classic appearance", position = 8)
    default Color overlayBackgroundColor()
    {
        return new Color(46, 46, 46, 145);
    }
}
