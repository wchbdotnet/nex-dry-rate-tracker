/*
 * Sidebar styling adapted from Dry Rate Tracker by georgebunn97 (Bunni Pig).
 * Copyright (c) 2025, georgebunn97
 * Distributed under the BSD 2-Clause license in META-INF/LICENSE-dry-rate-tracker.txt.
 */
package com.advancednex;

import java.awt.BorderLayout;
import java.awt.Color;
import java.awt.Component;
import java.awt.Container;
import java.awt.Cursor;
import java.awt.Dimension;
import java.awt.Font;
import java.awt.GridBagConstraints;
import java.awt.GridBagLayout;
import java.awt.GridLayout;
import java.awt.Insets;
import java.awt.event.ActionEvent;
import java.awt.event.MouseAdapter;
import java.awt.event.MouseEvent;
import java.awt.image.BufferedImage;
import java.nio.file.Path;
import java.util.List;
import java.util.Locale;
import java.util.function.Consumer;
import javax.swing.AbstractAction;
import javax.swing.BorderFactory;
import javax.swing.Box;
import javax.swing.BoxLayout;
import javax.swing.ImageIcon;
import javax.swing.JButton;
import javax.swing.JLabel;
import javax.swing.JOptionPane;
import javax.swing.JPanel;
import javax.swing.KeyStroke;
import javax.swing.SwingConstants;
import javax.swing.SwingUtilities;
import net.runelite.client.RuneLite;
import net.runelite.api.gameval.ItemID;
import net.runelite.client.game.ItemManager;
import net.runelite.client.ui.ColorScheme;
import net.runelite.client.ui.FontManager;
import net.runelite.client.ui.PluginPanel;
import net.runelite.client.util.AsyncBufferedImage;
import net.runelite.client.util.Filepath;
import net.runelite.client.util.ImageUtil;

final class NexPanel extends PluginPanel
{
    private static final Color CARD = ColorScheme.DARKER_GRAY_COLOR;
    private static final Color TILE = ColorScheme.DARK_GRAY_COLOR;
    private static final Color TEXT = Color.WHITE;
    private static final Color MUTED = ColorScheme.LIGHT_GRAY_COLOR;
    private static final Color FAINT = ColorScheme.MEDIUM_GRAY_COLOR;
    private static final Color PERSONAL = ColorScheme.BRAND_ORANGE;
    private static final Color TEAM = new Color(0xB46BFF);
    private static final String EMPTY = "-";

    private final JLabel status = small("Sign in to track Nex");
    private final StatTile personalTile = new StatTile("Personal dry", PERSONAL);
    private final StatTile teamTile = new StatTile("Team dry", TEAM);
    private final StatTile overallTile = new StatTile("Overall unique chance", PERSONAL);
    private final JPanel details = column();
    private final JPanel tables = column();
    private final JPanel extra = column();
    private final JPanel totals = column();
    private final JPanel legacy = column();
    private final JLabel fightLabel = small("Waiting for Nex");
    private final JLabel fightOdds = body(EMPTY, PERSONAL);
    private final JLabel currentChance = body(EMPTY, TEXT);
    private final JLabel currentRoll = body(EMPTY, TEXT);
    private final JLabel[] fightValues = new JLabel[5];
    private final JButton history = button("Kill history", MUTED);
    private final JButton importLog = button("Import Nex log", MUTED);
    private final JButton reset = button("Reset", ColorScheme.PROGRESS_ERROR_COLOR);
    private final ItemManager items;
    private List<NexKill> liveKills = List.of();
    private List<NexKill> importedKills = List.of();
    private String legacyCharacter;

    NexPanel(ItemManager items, Runnable resetAction, Consumer<Filepath> importAction)
    {
        this.items = items;
        setBackground(TILE);
        setLayout(new BorderLayout());
        setBorder(BorderFactory.createEmptyBorder(10, 10, 10, 10));

        JPanel content = column();
        add(content, BorderLayout.NORTH);
        JLabel title = title(AdvancedNexPlugin.NAME);
        title.setBorder(BorderFactory.createEmptyBorder(0, 2, 8, 0));
        content.add(title);

        JPanel card = new JPanel(new BorderLayout());
        card.setAlignmentX(LEFT_ALIGNMENT);
        card.setBackground(CARD);
        content.add(card);
        card.add(header(), BorderLayout.NORTH);
        card.add(details, BorderLayout.CENTER);
        details.setBorder(BorderFactory.createCompoundBorder(
            BorderFactory.createMatteBorder(1, 0, 0, 0, TILE), BorderFactory.createEmptyBorder(8, 8, 8, 8)));
        details.add(tables);

        extra.setVisible(false);
        JButton toggle = button("Details", MUTED);
        toggle.addActionListener(event ->
        {
            extra.setVisible(!extra.isVisible());
            toggle.setText(extra.isVisible() ? "Less" : "Details");
            revalidate();
            repaint();
        });
        history.addActionListener(event -> NexHistoryView.open(this, liveKills, importedKills));
        history.setEnabled(false);
        reset.addActionListener(event ->
        {
            int response = JOptionPane.showConfirmDialog(this, "Clear all Nex tracking for this profile?",
                "Reset Nex history", JOptionPane.OK_CANCEL_OPTION, JOptionPane.WARNING_MESSAGE);
            if (response == JOptionPane.OK_OPTION)
            {
                resetAction.run();
            }
        });

        JPanel footer = new JPanel(new BorderLayout(3, 0));
        footer.setAlignmentX(LEFT_ALIGNMENT);
        footer.setOpaque(false);
        footer.add(history, BorderLayout.WEST);
        JPanel actions = new JPanel(new GridLayout(1, 2, 3, 0));
        actions.setOpaque(false);
        actions.add(toggle);
        actions.add(reset);
        footer.add(actions, BorderLayout.EAST);
        details.add(Box.createVerticalStrut(8));
        details.add(footer);
        details.add(extra);
        buildExtra(importAction);
        showStats(new NexStats(), false);
    }

    private JPanel header()
    {
        JPanel header = new JPanel(new GridBagLayout());
        header.setOpaque(false);
        header.setBorder(BorderFactory.createEmptyBorder(8, 8, 8, 8));

        GridBagConstraints c = new GridBagConstraints();
        c.gridheight = 2;
        c.insets = new Insets(0, 0, 0, 6);
        header.add(itemIcon(ItemID.NEXPET, false, "Nexling"), c);
        c.gridx = 1;
        c.gridy = 0;
        c.gridheight = 1;
        c.weightx = 1;
        c.fill = GridBagConstraints.HORIZONTAL;
        c.anchor = GridBagConstraints.SOUTHWEST;
        c.insets = new Insets(0, 0, 1, 0);
        header.add(title("Nex"), c);
        c.gridy = 1;
        c.anchor = GridBagConstraints.NORTHWEST;
        c.insets = new Insets(0, 0, 0, 0);
        header.add(status, c);

        JPanel streaks = new JPanel(new GridLayout(1, 2, 6, 0));
        streaks.setOpaque(false);
        streaks.add(personalTile);
        streaks.add(teamTile);
        personalTile.setToolTipText("Eligible kills since a unique in your name");
        teamTile.setToolTipText("Observed kills since anyone received a unique");
        c.gridx = 0;
        c.gridy = 2;
        c.gridwidth = 2;
        c.insets = new Insets(8, 0, 0, 0);
        header.add(streaks, c);
        c.gridy = 3;
        c.insets = new Insets(6, 0, 0, 0);
        header.add(overallTile, c);
        return header;
    }

    private void buildExtra(Consumer<Filepath> importAction)
    {
        extra.add(Box.createVerticalStrut(12));
        extra.add(section("Fight estimate"));
        extra.add(fightLabel);
        line(extra, "Unique chance", currentChance);
        line(extra, "Unique roll", currentRoll);
        String[] captions = {"Contribution", "Damage", "Avg. players", "MVP", "Time"};
        for (int i = 0; i < captions.length; i++)
        {
            fightValues[i] = line(extra, captions[i], body(EMPTY, TEXT));
        }

        extra.add(Box.createVerticalStrut(10));
        extra.add(section("Fight averages"));
        extra.add(totals);
        extra.add(Box.createVerticalStrut(10));
        extra.add(section("Legacy history"));
        extra.add(legacy);
        importLog.setAlignmentX(LEFT_ALIGNMENT);
        importLog.setToolTipText("Import data from previous Nex Calc plugins");
        importLog.addActionListener(event ->
        {
            Filepath.Chooser chooser = new Filepath.Chooser().setIsOpen().setAcceptsFiles()
                .setDialogTitle("Choose your Nex Calculator nex-kills.log")
                .addExtensionFilter("Nex kill logs", "log", "csv");
            String windowsHome = System.getenv("USERPROFILE");
            Path installedDirectory = windowsHome == null || windowsHome.isBlank()
                ? null : Path.of(windowsHome, ".runelite");
            Filepath directory = LegacyNexLog.defaultDirectory(RuneLite.RUNELITE_DIR.toPath(),
                installedDirectory, legacyCharacter);
            if (directory != null)
            {
                chooser.setCurrentDirectory(directory);
            }
            List<Filepath> files = chooser.showDialog(this);
            if (files != null && !files.isEmpty())
            {
                importAction.accept(files.get(0));
            }
        });
        extra.add(importLog);
    }

    void setLegacyCharacter(String character)
    {
        legacyCharacter = character;
    }

    void showFight(FightView view)
    {
        fightLabel.setText(view == null ? "Waiting for Nex" : view.status);
        fightOdds.setText(view == null ? EMPTY : view.roll);
        currentChance.setText(view == null ? EMPTY : view.chance);
        currentRoll.setText(view == null ? EMPTY : view.roll);
        for (int i = 0; i < fightValues.length; i++)
        {
            fightValues[i].setText(view == null ? EMPTY : view.details[i]);
        }
    }

    void showStats(NexStats stats, boolean hasProfile)
    {
        status.setText(!hasProfile ? "Sign in to track Nex" : stats.firstKc > 0
            ? "Live tracking since KC " + count(stats.firstKc)
            : stats.kills > 0 ? "Live tracking · KC pending" : "Live tracking starts next kill");
        status.setToolTipText(stats.latestKc > 0 ? "Last observed KC " + count(stats.latestKc) : null);
        personalTile.setValue(stats.kills > 0 ? count(stats.personalDry) : EMPTY);
        teamTile.setValue(stats.kills > 0 ? count(stats.teamDry) : EMPTY);
        overallTile.setValue(stats.overallSamples() > 0 ? overallPercent(stats.overallChance()) : EMPTY);
        long total = stats.kills + (stats.legacy == null ? 0L : stats.legacy.kills);
        overallTile.setToolTipText("Chance of at least one personal unique · " + count(stats.overallSamples())
            + " of " + count(total) + " kills modeled");
        reset.setEnabled(hasProfile && (stats.kills > 0 || stats.legacy != null));
        importLog.setEnabled(hasProfile);

        tables.removeAll();
        JPanel statsTable = table();
        GridBagConstraints c = tableConstraints();
        tableHeader(statsTable, c, "Stats", "You", "Team");
        int mine = stats.personal.values().stream().mapToInt(Integer::intValue).sum();
        int seen = stats.seen.values().stream().mapToInt(Integer::intValue).sum();
        tableRow(statsTable, c, null, "Live completions", MUTED, "", count(stats.kills), TEXT);
        tableRow(statsTable, c, null, "Uniques", MUTED, count(mine), count(mine + seen), TEAM);
        tableRow(statsTable, c, null, "Longest dry", MUTED, count(stats.longestPersonal), count(stats.longestTeam), TEAM);
        tables.add(statsTable);
        if (stats.legacy != null)
        {
            JLabel imported = body(count(stats.legacy.kills), TEXT);
            imported.setToolTipText("Imported fight records. Drops and in-game KC come from live tracking.");
            line(tables, "Imported kills", imported);
        }
        line(tables, "Fight roll", fightOdds);
        if (total > 0)
        {
            JLabel modeled = small(count(stats.overallSamples()) + " of " + count(total) + " kills modeled");
            modeled.setToolTipText("Includes live and imported kills with estimated odds");
            tables.add(modeled);
        }

        tables.add(Box.createVerticalStrut(12));
        JPanel uniqueTable = table();
        c = tableConstraints();
        tableHeader(uniqueTable, c, "Uniques", "You", "Seen");
        for (NexUnique item : NexUnique.values())
        {
            int own = stats.personal.getOrDefault(item, 0);
            int other = stats.seen.getOrDefault(item, 0);
            tableRow(uniqueTable, c, itemIcon(item.id, own == 0, item.label), item.label,
                own > 0 ? TEXT : other > 0 ? MUTED : FAINT, count(own), count(other), other > 0 ? TEAM : FAINT);
        }
        tables.add(uniqueTable);

        tables.add(Box.createVerticalStrut(12));
        JLabel recentHeading = section("Recent uniques");
        recentHeading.setBorder(BorderFactory.createEmptyBorder(0, 0, 4, 0));
        tables.add(recentHeading);
        if (stats.recent.isEmpty())
        {
            tables.add(small("Nothing tracked yet."));
        }
        for (NexStats.Recent drop : stats.recent)
        {
            tables.add(dropRow(drop));
            tables.add(Box.createVerticalStrut(2));
        }

        updateExtra(stats);
        revalidate();
        repaint();
    }

    private void updateExtra(NexStats stats)
    {
        totals.removeAll();
        if (stats.samples == 0)
        {
            totals.add(small("No complete fight samples."));
        }
        else
        {
            double perHour = NexOdds.killsPerHour((double) stats.ticks / stats.samples);
            detail(totals, "Full fight samples", count(stats.samples));
            detail(totals, "Average unique", stats.oddsSamples == 0 ? EMPTY : percent(stats.averageChance()));
            detail(totals, "Average contribution", percent(stats.shares / stats.samples));
            detail(totals, "Average damage", count(Math.round((double) stats.damage / stats.samples))
                + " / " + count(Math.round((double) stats.teamDamage / stats.samples)));
            detail(totals, "Avg. players", decimal(stats.players / stats.samples));
            detail(totals, "Average time", duration(Math.round((double) stats.ticks / stats.samples)));
            detail(totals, "MVPs", count(stats.mvps));
            detail(totals, "Expected uniques", decimal(stats.expected));
            detail(totals, "Est. kills / hour", decimal(perHour));
            detail(totals, "Est. unique / hour", stats.oddsSamples == 0 ? EMPTY
                : percent(NexOdds.chanceOver(stats.averageChance(), perHour)));
        }
        if (stats.dryOddsSamples > 0)
        {
            detail(totals, "Chance still dry", percent(Math.exp(stats.dryLog)));
        }

        legacy.removeAll();
        if (stats.legacy == null)
        {
            legacy.add(small("No legacy kills imported."));
        }
        else
        {
            LegacyNexLog log = stats.legacy;
            detail(legacy, "Avg. contribution", percent(log.shares / log.kills));
            detail(legacy, "Avg. players", decimal(log.players / log.kills));
            detail(legacy, "Avg. time", duration(Math.round(log.seconds / log.kills / 0.6)));
            detail(legacy, "Avg. base odds", percent(log.expected / log.kills));
        }
    }

    private JPanel dropRow(NexStats.Recent drop)
    {
        JPanel row = new JPanel(new BorderLayout(6, 0));
        row.setAlignmentX(LEFT_ALIGNMENT);
        row.setBackground(TILE);
        row.setBorder(BorderFactory.createCompoundBorder(
            BorderFactory.createMatteBorder(0, 2, 0, 0, drop.personal ? PERSONAL : TEAM),
            BorderFactory.createEmptyBorder(2, 4, 2, 4)));
        row.add(itemIcon(drop.item.id, false, drop.item.label), BorderLayout.WEST);

        JPanel text = new JPanel(new GridLayout(2, 1));
        text.setOpaque(false);
        text.add(shrinkable(body(drop.item.label, TEXT)));
        JPanel meta = new JPanel(new BorderLayout(4, 0));
        meta.setOpaque(false);
        meta.add(shrinkable(body(drop.recipient, drop.personal ? PERSONAL : MUTED)), BorderLayout.CENTER);
        String atKill = drop.kc > 0 ? "KC " + count(drop.kc) : "Kill " + count(drop.kill);
        meta.add(small(atKill + " · " + count(drop.dry) + " dry"), BorderLayout.EAST);
        text.add(meta);
        row.add(text, BorderLayout.CENTER);
        row.setMaximumSize(new Dimension(Integer.MAX_VALUE, row.getPreferredSize().height));

        String tooltip = drop.item.label + " · " + drop.recipient + " · " + atKill + " · View kill details";
        row.setToolTipText(tooltip);
        row.getAccessibleContext().setAccessibleName(tooltip);
        row.setCursor(Cursor.getPredefinedCursor(Cursor.HAND_CURSOR));
        row.setFocusable(true);
        AbstractAction open = new AbstractAction()
        {
            @Override
            public void actionPerformed(ActionEvent event)
            {
                if (drop.kill > 0 && drop.kill <= liveKills.size())
                {
                    NexHistoryView.openKill(NexPanel.this, liveKills.get(drop.kill - 1));
                }
            }
        };
        row.getInputMap().put(KeyStroke.getKeyStroke("ENTER"), "openKill");
        row.getInputMap().put(KeyStroke.getKeyStroke("SPACE"), "openKill");
        row.getActionMap().put("openKill", open);
        listen(row, new MouseAdapter()
        {
            @Override
            public void mouseClicked(MouseEvent e)
            {
                if (SwingUtilities.isLeftMouseButton(e))
                {
                    open.actionPerformed(null);
                }
            }
        });
        return row;
    }

    private static void listen(Component component, MouseAdapter listener)
    {
        component.addMouseListener(listener);
        if (component instanceof Container)
        {
            for (Component child : ((Container) component).getComponents())
            {
                listen(child, listener);
            }
        }
    }

    void showHistory(List<NexKill> live, List<NexKill> imported)
    {
        liveKills = live;
        importedKills = imported;
        history.setEnabled(!live.isEmpty() || !imported.isEmpty());
    }

    void showImportResult(String result)
    {
        JOptionPane.showMessageDialog(this, result, "Nex log import", JOptionPane.INFORMATION_MESSAGE);
    }

    private JLabel itemIcon(int id, boolean dimmed, String tooltip)
    {
        JLabel icon = new JLabel();
        icon.setPreferredSize(new Dimension(36, 32));
        icon.setHorizontalAlignment(SwingConstants.CENTER);
        icon.setToolTipText(tooltip);
        BufferedImage sprite = items == null ? null : items.getImage(id);
        if (sprite != null)
        {
            Runnable apply = () -> icon.setIcon(new ImageIcon(dimmed
                ? ImageUtil.alphaOffset(ImageUtil.grayscaleImage(sprite), 0.35f) : sprite));
            apply.run();
            if (sprite instanceof AsyncBufferedImage)
            {
                ((AsyncBufferedImage) sprite).onLoaded(() -> SwingUtilities.invokeLater(apply));
            }
        }
        return icon;
    }

    private static JPanel table()
    {
        JPanel table = new JPanel(new GridBagLayout());
        table.setOpaque(false);
        table.setAlignmentX(LEFT_ALIGNMENT);
        return table;
    }

    private static GridBagConstraints tableConstraints()
    {
        GridBagConstraints c = new GridBagConstraints();
        c.gridy = -1;
        c.fill = GridBagConstraints.HORIZONTAL;
        c.anchor = GridBagConstraints.WEST;
        return c;
    }

    private static void tableHeader(JPanel table, GridBagConstraints c, String name, String you, String team)
    {
        c.gridy++;
        c.insets = new Insets(0, 0, 4, 0);
        c.gridx = 0;
        c.gridwidth = 2;
        c.weightx = 1;
        table.add(shrinkable(section(name)), c);
        c.gridwidth = 1;
        c.weightx = 0;
        c.gridx = 2;
        table.add(countColumn(section(you)), c);
        c.gridx = 3;
        table.add(countColumn(section(team)), c);
    }

    private static void tableRow(JPanel table, GridBagConstraints c, JLabel icon, String name, Color nameColor,
        String own, String team, Color teamColor)
    {
        c.gridy++;
        c.insets = new Insets(1, 0, 1, 0);
        c.gridwidth = 1;
        c.gridx = 0;
        c.weightx = 0;
        JLabel title = shrinkable(body(name, nameColor));
        title.setToolTipText(name);
        if (icon == null)
        {
            c.gridwidth = 2;
        }
        else
        {
            table.add(icon, c);
            title.setBorder(BorderFactory.createEmptyBorder(0, 6, 0, 2));
            c.gridx = 1;
        }
        c.weightx = 1;
        table.add(title, c);
        c.gridwidth = 1;
        c.weightx = 0;
        c.gridx = 2;
        table.add(countColumn(body(own, "0".equals(own) ? FAINT : PERSONAL)), c);
        c.gridx = 3;
        table.add(countColumn(body(team, teamColor)), c);
    }

    private static JLabel countColumn(JLabel label)
    {
        label.setHorizontalAlignment(SwingConstants.RIGHT);
        Dimension size = new Dimension(28, label.getPreferredSize().height);
        label.setPreferredSize(size);
        label.setMinimumSize(size);
        return label;
    }

    private static JLabel shrinkable(JLabel label)
    {
        label.setMinimumSize(new Dimension(0, label.getPreferredSize().height));
        return label;
    }

    private static JPanel column()
    {
        JPanel panel = new JPanel();
        panel.setLayout(new BoxLayout(panel, BoxLayout.Y_AXIS));
        panel.setAlignmentX(LEFT_ALIGNMENT);
        panel.setOpaque(false);
        return panel;
    }

    private static void detail(JPanel parent, String name, String value)
    {
        line(parent, name, body(value, TEXT));
    }

    private static JLabel line(JPanel parent, String name, JLabel value)
    {
        JPanel line = new JPanel(new BorderLayout(4, 0));
        line.setOpaque(false);
        line.setAlignmentX(LEFT_ALIGNMENT);
        line.add(body(name, MUTED), BorderLayout.WEST);
        value.setHorizontalAlignment(SwingConstants.RIGHT);
        line.add(value, BorderLayout.CENTER);
        parent.add(line);
        return value;
    }

    private static JButton button(String text, Color color)
    {
        JButton button = new JButton(text);
        button.setFont(FontManager.getRunescapeSmallFont());
        button.setForeground(color);
        button.setBackground(TILE);
        button.setBorder(BorderFactory.createEmptyBorder(3, 8, 3, 8));
        button.setCursor(Cursor.getPredefinedCursor(Cursor.HAND_CURSOR));
        return button;
    }

    private static JLabel title(String text)
    {
        return label(text, FontManager.getRunescapeBoldFont(), TEXT);
    }

    private static JLabel section(String text)
    {
        return small(text.toUpperCase(Locale.ROOT));
    }

    private static JLabel small(String text)
    {
        return body(text, FAINT);
    }

    private static JLabel body(String text, Color color)
    {
        return label(text, FontManager.getRunescapeSmallFont(), color);
    }

    private static JLabel label(String text, Font font, Color color)
    {
        JLabel label = new JLabel(text);
        label.setFont(font);
        label.setForeground(color);
        label.setAlignmentX(LEFT_ALIGNMENT);
        return label;
    }

    static BufferedImage toolbarIcon()
    {
        return ImageUtil.loadImageResource(NexPanel.class, "toolbar-icon.png");
    }

    private static String duration(long ticks)
    {
        long seconds = Math.round(ticks * 0.6);
        return String.format(Locale.ROOT, "%d:%02d", seconds / 60, seconds % 60);
    }

    private static String count(long value)
    {
        return String.format(Locale.ROOT, "%,d", value);
    }

    private static String decimal(double value)
    {
        return String.format(Locale.ROOT, "%.2f", value);
    }

    private static String percent(double probability)
    {
        return String.format(Locale.ROOT, "%.3f%%", probability * 100);
    }

    private static String overallPercent(double probability)
    {
        return probability > 0.9999 ? ">99.99%" : String.format(Locale.ROOT, "%.2f%%", probability * 100);
    }

    private static final class StatTile extends JPanel
    {
        private final JLabel value = label(EMPTY, FontManager.getRunescapeBoldFont().deriveFont(20f), TEXT);

        StatTile(String caption, Color accent)
        {
            setLayout(new BorderLayout());
            setBackground(TILE);
            setBorder(BorderFactory.createCompoundBorder(
                BorderFactory.createMatteBorder(2, 0, 0, 0, accent), BorderFactory.createEmptyBorder(4, 6, 4, 6)));
            value.setHorizontalAlignment(SwingConstants.CENTER);
            JLabel label = body(caption, accent);
            label.setHorizontalAlignment(SwingConstants.CENTER);
            add(value, BorderLayout.CENTER);
            add(label, BorderLayout.SOUTH);
        }

        void setValue(String text)
        {
            value.setText(text);
        }

        @Override
        public void setToolTipText(String text)
        {
            super.setToolTipText(text);
            value.setToolTipText(text);
        }
    }

    static final class FightView
    {
        final String status;
        final String chance;
        final String roll;
        final String[] details;
        final boolean finished;
        final boolean completeSample;
        final String playerCount;

        FightView(NexFight fight, int now)
        {
            finished = fight.deathTick >= 0;
            completeSample = fight.completeSample;
            playerCount = fight.startingPlayers > 0 && fight.currentPlayers != fight.startingPlayers
                ? fight.currentPlayers + " / " + fight.startingPlayers : count(fight.currentPlayers);
            status = !fight.completeSample ? "Partial fight · odds unavailable"
                : !finished ? "Current fight · provisional"
                : fight.eligible ? "Last fight · complete" : "Last fight · eligibility unconfirmed";
            int oneIn = fight.completeSample && (!finished || fight.eligible)
                ? NexOdds.roll(fight.share(), fight.mvp) : 0;
            chance = oneIn == 0 ? EMPTY : percent(NexOdds.chance(oneIn));
            roll = oneIn == 0 ? EMPTY : "1 / " + count(oneIn);
            String damageShare = String.format(Locale.ROOT, "%.2f%%", fight.share() * 100);
            details = new String[]{damageShare, count(fight.damage) + " / " + count(fight.teamDamage),
                decimal(fight.players()), fight.mvp ? "Yes" : finished ? "No" : EMPTY, duration(fight.ticks(now))};
        }
    }
}
