package com.advancednex;

import com.formdev.flatlaf.FlatDarkLaf;
import java.awt.Color;
import java.awt.Container;
import java.awt.Dimension;
import java.awt.Graphics2D;
import java.awt.image.BufferedImage;
import java.io.IOException;
import java.io.InputStream;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;
import java.util.Locale;
import java.util.Properties;
import javax.imageio.ImageIO;
import javax.swing.JLabel;
import javax.swing.JScrollPane;
import javax.swing.SwingUtilities;
import net.runelite.client.plugins.PluginDescriptor;
import net.runelite.client.util.Text;
import org.junit.Test;

import static org.junit.Assert.assertNotNull;
import static org.junit.Assert.assertNull;
import static org.junit.Assert.assertTrue;
import static org.junit.Assert.assertEquals;

public class NexPresentationTest
{
    @Test
    public void pluginHubMetadataMatchesBothSearches() throws IOException
    {
        Properties metadata = new Properties();
        try (InputStream stream = Files.newInputStream(Path.of("runelite-plugin.properties")))
        {
            metadata.load(stream);
        }
        String name = metadata.getProperty("displayName");
        List<String> tags = List.of(metadata.getProperty("tags").split(","));
        PluginDescriptor descriptor = AdvancedNexPlugin.class.getAnnotation(PluginDescriptor.class);
        assertEquals("Nex Dry Rate Tracker", name);
        assertEquals(name, descriptor.name());
        assertEquals(tags, List.of(descriptor.tags()));

        List<String> keywords = new ArrayList<>(tags);
        keywords.add(name.toLowerCase(Locale.ROOT));
        assertTrue(Text.matchesSearchTerms(List.of("nex", "droprate", "calculator"), keywords));
        assertTrue(Text.matchesSearchTerms(List.of("dry", "rate", "tracker"), keywords));
    }

    @Test
    public void rootIconFitsHubAndToolbarIconLoads() throws IOException
    {
        BufferedImage hub = ImageIO.read(Path.of("icon.png").toFile());
        assertTrue(hub.getWidth() <= 48 && hub.getHeight() <= 72);
        assertTrue(hub.getColorModel().hasAlpha());
        BufferedImage toolbar = NexPanel.toolbarIcon();
        assertEquals(18, toolbar.getWidth());
        assertEquals(18, toolbar.getHeight());
        assertTrue(toolbar.getColorModel().hasAlpha());
    }

    @Test
    public void sidebarScrollsAndKeepsHistoryAccessible() throws Exception
    {
        SwingUtilities.invokeAndWait(() ->
        {
            FlatDarkLaf.setup();
            NexPanel panel = new NexPanel(null, () -> { }, path -> { }, (kill, drop) -> { });
            NexStats stats = new NexStats();
            NexKill imported = new NexKill("2026-12-01 10:00:00", 120, 0.1, 10);
            stats.legacy = LegacyNexLog.fromEntries(List.of(imported));
            panel.showStats(stats, true);
            assertTrue(hasLabel(panel, "Imported kills"));
            assertTrue(hasLabel(panel, "Live tracking starts next kill"));
            NexFight fight = NexStatsTest.fight(true, true);
            fight.kc = 321;
            fight.startingPlayers = 5;
            fight.drop(NexUnique.BODY, "Teammate", false);
            NexKill kill = new NexKill(fight);
            stats.record(kill);
            panel.showStats(stats, true);
            panel.showHistory(List.of(kill), List.of(imported));
            assertTrue(hasLabel(panel, "Live tracking since KC 321"));
            panel.showFight(new NexPanel.FightView(fight, 151));
            Container wrapper = panel.getWrappedPanel();
            wrapper.setSize(242, 360);
            layout(wrapper);

            JScrollPane scroll = (JScrollPane) wrapper.getComponent(0);
            assertTrue(scroll.getVerticalScrollBar().isVisible());
            assertTrue(NexHistoryView.describe(kill).contains("Torva platebody  ·  Teammate"));
            assertTrue(NexHistoryView.describe(kill).contains("KC 321"));
            assertTrue(NexHistoryView.describe(kill).contains("0.0775%"));
        });
    }

    @Test
    public void rendersAllEnabledOverlayVariants()
    {
        BufferedImage image = new BufferedImage(220, 180, BufferedImage.TYPE_INT_ARGB);
        Graphics2D graphics = image.createGraphics();
        try
        {
            int previousHeight = 0;
            for (NexConfig.Display style : List.of(NexConfig.Display.OFF, NexConfig.Display.ICON,
                NexConfig.Display.COMPACT, NexConfig.Display.DETAILED))
            {
                NexOverlay overlay = new NexOverlay(new NexConfig()
                {
                    @Override public Display overlayDisplay()
                    {
                        return style;
                    }

                    @Override public boolean overlayStreaks()
                    {
                        return true;
                    }

                    @Override public Color overlayBackgroundColor()
                    {
                        return new Color(31, 100, 146);
                    }
                });
                NexFight fight = NexStatsTest.fight(true, true);
                overlay.setInArena(true);
                overlay.update(new NexPanel.FightView(fight, 150), new NexStats());
                overlay.render(graphics);
                Dimension size = overlay.render(graphics);
                if (style == NexConfig.Display.OFF)
                {
                    assertNull(size);
                }
                else
                {
                    assertNotNull(size);
                    assertTrue(size.width > 0 && size.height > previousHeight);
                    assertEquals(new Color(31, 100, 146).getRGB(), image.getRGB(4, 4));
                    previousHeight = size.height;
                }
            }
        }
        finally
        {
            graphics.dispose();
        }
    }

    private static boolean hasLabel(Container root, String text)
    {
        return Arrays.stream(root.getComponents()).anyMatch(component ->
            component instanceof JLabel && text.equals(((JLabel) component).getText())
                || component instanceof Container && hasLabel((Container) component, text));
    }

    @Test
    public void defaultsToCompactAndFormatsDamageShareToTwoPlaces()
    {
        NexConfig defaults = new NexConfig() { };
        assertEquals(NexConfig.Display.COMPACT, defaults.overlayDisplay());
        assertEquals(NexConfig.Appearance.CLASSIC, defaults.overlayAppearance());
        assertEquals("Minimal", NexConfig.Display.valueOf("ICON").toString());
        NexFight fight = NexStatsTest.fight(true, true);
        fight.damage = 480;
        fight.teamDamage = 1000;
        assertEquals("48.00%", new NexPanel.FightView(fight, 150).details[0]);

        fight.damage = 555;
        assertEquals("55.50%", new NexPanel.FightView(fight, 150).details[0]);
    }

    @Test
    public void modernAppearanceRemainsAvailableForEveryLayout()
    {
        BufferedImage image = new BufferedImage(220, 180, BufferedImage.TYPE_INT_ARGB);
        Graphics2D graphics = image.createGraphics();
        try
        {
            for (NexConfig.Display layout : List.of(NexConfig.Display.ICON, NexConfig.Display.COMPACT,
                NexConfig.Display.DETAILED))
            {
                NexOverlay overlay = new NexOverlay(new NexConfig()
                {
                    @Override public Display overlayDisplay()
                    {
                        return layout;
                    }

                    @Override public Appearance overlayAppearance()
                    {
                        return Appearance.MODERN;
                    }
                });
                overlay.setInArena(true);
                overlay.update(new NexPanel.FightView(NexStatsTest.fight(true, true), 150), new NexStats());
                overlay.render(graphics);
                Dimension size = overlay.render(graphics);
                assertTrue(size.width >= 112 && size.height > 0);
            }
        }
        finally
        {
            graphics.dispose();
        }
    }

    private static void layout(Container root)
    {
        root.doLayout();
        for (java.awt.Component component : root.getComponents())
        {
            if (component instanceof Container)
            {
                layout((Container) component);
            }
        }
    }
}
