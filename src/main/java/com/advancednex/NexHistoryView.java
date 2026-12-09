package com.advancednex;

import java.awt.BorderLayout;
import java.awt.Component;
import java.awt.Dimension;
import java.util.List;
import java.util.Locale;
import javax.swing.JLabel;
import javax.swing.JOptionPane;
import javax.swing.JPanel;
import javax.swing.JScrollPane;
import javax.swing.JTable;
import javax.swing.JTextArea;
import javax.swing.ListSelectionModel;
import javax.swing.table.AbstractTableModel;

final class NexHistoryView
{
    private NexHistoryView()
    {
    }

    static void open(Component parent, List<NexKill> live, List<NexKill> imported)
    {
        String[] columns = {"When", "KC", "Size", "Contribution", "Any unique"};
        AbstractTableModel model = new AbstractTableModel()
        {
            @Override public int getRowCount()
            {
                return live.size() + imported.size();
            }

            @Override public int getColumnCount()
            {
                return columns.length;
            }

            @Override public String getColumnName(int column)
            {
                return columns[column];
            }

            @Override public Object getValueAt(int row, int column)
            {
                NexKill kill = killAt(live, imported, row);
                switch (column)
                {
                    case 0: return kill.timestamp;
                    case 1: return kill.kc > 0 ? Integer.toString(kill.kc) : "—";
                    case 2: return kill.startingPlayers > 0 ? Integer.toString(kill.startingPlayers)
                        : String.format(Locale.ROOT, "%.1f avg", kill.players);
                    case 3: return percent(kill.share);
                    default: return kill.estimated ? percent(kill.probability()) : "—";
                }
            }
        };
        JTable table = new JTable(model);
        table.getColumnModel().getColumn(0).setPreferredWidth(150);
        table.setSelectionMode(ListSelectionModel.SINGLE_SELECTION);
        JScrollPane listing = new JScrollPane(table);
        listing.setPreferredSize(new Dimension(510, 228));
        JTextArea detail = text();
        table.getSelectionModel().addListSelectionListener(event ->
        {
            if (!event.getValueIsAdjusting() && table.getSelectedRow() >= 0)
            {
                detail.setText(describe(killAt(live, imported, table.getSelectedRow())));
                detail.setCaretPosition(0);
            }
        });
        JPanel dialog = new JPanel(new BorderLayout(0, 7));
        dialog.add(new JLabel("Latest kills first. Select a kill for drop details."), BorderLayout.NORTH);
        dialog.add(listing, BorderLayout.CENTER);
        JScrollPane details = new JScrollPane(detail);
        details.setPreferredSize(new Dimension(510, 178));
        dialog.add(details, BorderLayout.SOUTH);
        table.setRowSelectionInterval(0, 0);
        JOptionPane.showMessageDialog(parent, dialog, "Nex kill history", JOptionPane.PLAIN_MESSAGE);
    }

    static void openKill(Component parent, NexKill kill)
    {
        JTextArea detail = text();
        detail.setText(describe(kill));
        detail.setCaretPosition(0);
        JScrollPane panel = new JScrollPane(detail);
        panel.setPreferredSize(new Dimension(410, 240));
        JOptionPane.showMessageDialog(parent, panel, "Nex kill details", JOptionPane.PLAIN_MESSAGE);
    }

    private static NexKill killAt(List<NexKill> live, List<NexKill> imported, int row)
    {
        return row < live.size() ? live.get(live.size() - row - 1)
            : imported.get(imported.size() - (row - live.size()) - 1);
    }

    private static JTextArea text()
    {
        JTextArea detail = new JTextArea();
        detail.setEditable(false);
        detail.setLineWrap(true);
        detail.setWrapStyleWord(true);
        return detail;
    }

    static String describe(NexKill kill)
    {
        StringBuilder detail = new StringBuilder(kill.timestamp);
        if (kill.kc > 0)
        {
            detail.append("   ·   KC ").append(kill.kc);
        }
        detail.append('\n');
        if (kill.startingPlayers > 0)
        {
            detail.append("Starting size  ").append(kill.startingPlayers).append('\n');
        }
        detail.append("Average visible players  ").append(String.format(Locale.ROOT, "%.2f", kill.players))
            .append("\nContribution  ").append(percent(kill.share));
        if (!kill.imported)
        {
            detail.append("  (").append(kill.damage).append(" / ").append(kill.teamDamage).append(" damage)")
                .append("\nMVP  ").append(kill.mvp ? "Yes" : "No");
        }
        detail.append("\nFight time  ").append(String.format(Locale.ROOT, "%.1f s", kill.seconds));
        detail.append("\nAny personal unique  ").append(kill.estimated ? percent(kill.probability()) : "Unavailable");
        if (kill.roll > 0)
        {
            detail.append("  ·  1 in ").append(kill.roll);
        }
        detail.append("\n\n");
        if (kill.imported)
        {
            detail.append("Imported fight. The old log recorded damage share, time and average players. Odds use the base estimate.");
        }
        else if (kill.drops.isEmpty())
        {
            detail.append("No unique observed.");
        }
        for (NexFight.Drop drop : kill.drops)
        {
            detail.append(drop.item.label).append("  ·  ").append(drop.recipient).append('\n');
            if (kill.estimated)
            {
                detail.append("Your estimated chance for this item  ")
                    .append(percent(kill.probability() * drop.item.weight)).append('\n');
            }
        }
        return detail.toString();
    }

    private static String percent(double probability)
    {
        return String.format(Locale.ROOT, "%.4f%%", probability * 100);
    }
}
