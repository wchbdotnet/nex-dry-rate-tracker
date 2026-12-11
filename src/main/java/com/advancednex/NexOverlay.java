package com.advancednex;

import java.awt.Color;
import java.awt.Dimension;
import java.awt.Graphics2D;
import java.awt.Rectangle;
import javax.inject.Inject;
import net.runelite.client.ui.ColorScheme;
import net.runelite.client.ui.overlay.OverlayPanel;
import net.runelite.client.ui.overlay.OverlayPosition;
import net.runelite.client.ui.overlay.components.LineComponent;
import net.runelite.client.ui.overlay.components.TitleComponent;

final class NexOverlay extends OverlayPanel
{
    private static final Color MODERN_BACKGROUND = new Color(25, 28, 35, 220);
    private static final Color MODERN_STREAK = new Color(0xB46BFF);
    private static final Rectangle CLASSIC_PADDING = new Rectangle(7, 5, 7, 5);
    private static final Rectangle MODERN_PADDING = new Rectangle(4, 4, 4, 4);
    private final NexConfig config;
    private NexPanel.FightView view;
    private boolean inArena;
    private int personalDry;
    private int teamDry;

    @Inject
    NexOverlay(NexConfig config)
    {
        this.config = config;
        setPosition(OverlayPosition.TOP_LEFT);
    }

    void setInArena(boolean inArena)
    {
        this.inArena = inArena;
    }

    void update(NexPanel.FightView next, NexStats stats)
    {
        view = next;
        if (stats != null)
        {
            updateStreaks(stats);
        }
    }

    void updateStreaks(NexStats stats)
    {
        personalDry = stats.personalDry;
        teamDry = stats.teamDry;
    }

    @Override
    public Dimension render(Graphics2D graphics)
    {
        NexConfig.Display style = config.overlayDisplay();
        if (style == NexConfig.Display.OFF || !inArena)
        {
            return null;
        }


        Color text = config.overlayTextColor();
        boolean classic = config.overlayAppearance() == NexConfig.Appearance.CLASSIC;
        Color accent = classic ? config.overlayTitleColor() : MODERN_STREAK;
        if (view == null || view.finished && !config.overlayAfterFight())
        {
            panelComponent.setBorder(classic ? CLASSIC_PADDING : MODERN_PADDING);
            panelComponent.setPreferredSize(new Dimension(classic ? 162 : 139, 0));
            panelComponent.setBackgroundColor(classic ? config.overlayBackgroundColor() : MODERN_BACKGROUND);
            line("Nex", "Waiting for fight", classic ? accent : ColorScheme.BRAND_ORANGE, text);
        }
        else
        {
            String odds = config.overlayRoll() ? view.roll : view.chance;
            if (classic)
            {
                renderClassic(style, odds, text, accent);
            }
            else
            {
                renderModern(style, odds, text);
            }
            if (!view.completeSample)
            {
                line("Partial fight", "", accent, accent);
            }
        }
        if (config.overlayStreaks())
        {
            line("Dry (you / team)", personalDry + " / " + teamDry, text, accent);
        }
        return super.render(graphics);
    }

    private void renderClassic(NexConfig.Display style, String odds, Color text, Color title)
    {
        panelComponent.setBorder(CLASSIC_PADDING);
        panelComponent.setPreferredSize(new Dimension(style == NexConfig.Display.DETAILED ? 180
            : style == NexConfig.Display.COMPACT ? 162 : 150, 0));
        panelComponent.setBackgroundColor(config.overlayBackgroundColor());
        panelComponent.getChildren().add(TitleComponent.builder().text(AdvancedNexPlugin.NAME).color(title).build());
        line("Drop rate", "-".equals(odds) ? "N/A" : odds, text, text);
        line("Contribution", view.details[0], text, config.overlayContributionColor());
        if (style != NexConfig.Display.ICON)
        {
            line("Players", view.playerCount, text, text);
        }
        if (style == NexConfig.Display.DETAILED)
        {
            line("Damage", view.details[1], text, text);
            line("Avg. players", view.details[2], text, text);
            line("Time", view.details[4], text, text);
            if (view.finished)
            {
                line("MVP", view.details[3], text, text);
            }
        }
    }

    private void renderModern(NexConfig.Display style, String odds, Color text)
    {
        panelComponent.setBorder(MODERN_PADDING);
        panelComponent.setPreferredSize(new Dimension(style == NexConfig.Display.DETAILED ? 173
            : style == NexConfig.Display.ICON && !config.overlayStreaks() && view.completeSample ? 112 : 139, 0));
        panelComponent.setBackgroundColor(MODERN_BACKGROUND);
        if (style == NexConfig.Display.DETAILED)
        {
            panelComponent.getChildren().add(TitleComponent.builder()
                .text("Nex estimate").color(ColorScheme.BRAND_ORANGE).build());
            line("Unique odds", odds, text, ColorScheme.BRAND_ORANGE);
            line("Contribution", view.details[0], text, text);
            line("Damage", view.details[1], text, text);
            line("Players (avg.)", view.playerCount + " (" + view.details[2] + ")", text, text);
            line("Time", view.details[4], text, text);
            if (view.finished)
            {
                line("MVP", view.details[3], text, MODERN_STREAK);
            }
            return;
        }
        if (style == NexConfig.Display.ICON)
        {
            line("Nex odds", odds.replace(" / ", "/"), text, ColorScheme.BRAND_ORANGE);
            line("Share", view.details[0], text, text);
            return;
        }
        line("Nex odds", odds, text, ColorScheme.BRAND_ORANGE);
        line("Damage share", view.details[0], text, text);
        line("Players", view.playerCount, text, text);
    }

    private void line(String left, String right, Color labelColor, Color valueColor)
    {
        panelComponent.getChildren().add(LineComponent.builder()
            .left(left).right(right).leftColor(labelColor).rightColor(valueColor).build());
    }
}
