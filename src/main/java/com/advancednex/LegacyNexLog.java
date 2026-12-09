package com.advancednex;

import java.io.BufferedReader;
import java.io.IOException;
import java.nio.file.Path;
import java.time.LocalDateTime;
import java.time.format.DateTimeFormatter;
import java.time.format.DateTimeParseException;
import java.time.format.ResolverStyle;
import java.util.HashSet;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;
import java.util.Locale;
import java.util.Set;
import java.util.regex.Matcher;
import java.util.regex.Pattern;
import net.runelite.client.util.Filepath;

final class LegacyNexLog
{
    private static final String FOLDER = "nex-droprate-calculator";
    private static final String FILENAME = "nex-kills.log";
    private static final String HEADER = "timestamp,kill_time,contribution,avg_players";
    private static final DateTimeFormatter STAMP = DateTimeFormatter.ofPattern("uuuu-MM-dd HH:mm:ss", Locale.ROOT)
        .withResolverStyle(ResolverStyle.STRICT);
    private static final Pattern ROW = Pattern.compile(
        "^([^,]+),(\\d+)h (\\d{2})m (\\d{2}[.,]\\d)s,(\\d+(?:[.,]\\d+)?)%,(\\d+(?:[.,]\\d+)?)$");

    int kills;
    int rejected;
    int overlaps;
    double seconds;
    double shares;
    double players;
    double expected;
    double logMiss;
    String first;
    String last;
    final transient List<NexKill> entries = new ArrayList<>();

    static Filepath defaultDirectory(Path clientDirectory, Path installedDirectory, String character)
    {
        // Only set the chooser's location. Reading a log still requires the user's selection.
        Filepath folder = Filepath.Unchecked.getLegacyPluginDirectory(clientDirectory, FOLDER);
        if (!folder.isDirectory() && installedDirectory != null)
        {
            folder = Filepath.Unchecked.getLegacyPluginDirectory(installedDirectory, FOLDER);
        }
        if (!folder.isDirectory())
        {
            return null;
        }
        if (character != null && !character.isBlank())
        {
            try
            {
                Filepath characterFolder = folder.joinSegment(character);
                if (characterFolder.joinSegment(FILENAME).isFile())
                {
                    return characterFolder;
                }
            }
            catch (IllegalArgumentException ignored)
            {
                // A character name may not be valid as a directory name on this platform.
            }
        }
        return folder;
    }

    static LegacyNexLog read(BufferedReader reader, LocalDateTime cutoff) throws IOException
    {
        LegacyNexLog history = new LegacyNexLog();
        Set<String> seen = new HashSet<>();
        String line;
        while ((line = reader.readLine()) != null)
        {
            line = line.replace("\uFEFF", "").trim();
            if (line.isEmpty() || HEADER.equalsIgnoreCase(line) || !seen.add(line))
            {
                continue;
            }
            Matcher row = ROW.matcher(line);
            if (!row.matches())
            {
                history.rejected++;
                continue;
            }
            try
            {
                LocalDateTime timestamp = LocalDateTime.parse(row.group(1), STAMP);
                if (!timestamp.isBefore(cutoff))
                {
                    history.overlaps++;
                    continue;
                }
                double duration = Long.parseLong(row.group(2)) * 3600.0 + Integer.parseInt(row.group(3)) * 60
                    + number(row.group(4));
                double share = number(row.group(5)) / 100;
                double players = number(row.group(6));
                if (duration <= 0 || share > 1 || !Double.isFinite(players))
                {
                    history.rejected++;
                    continue;
                }

                String stamp = timestamp.format(STAMP);
                history.entries.add(new NexKill(stamp, duration, share, players));
            }
            catch (DateTimeParseException | NumberFormatException invalid)
            {
                history.rejected++;
            }
        }
        history.entries.sort(Comparator.comparing(kill -> kill.timestamp));
        history.summarize();
        return history;
    }

    static LegacyNexLog fromEntries(List<NexKill> entries)
    {
        if (entries.isEmpty())
        {
            return null;
        }
        LegacyNexLog history = new LegacyNexLog();
        history.entries.addAll(entries);
        history.summarize();
        return history;
    }

    private void summarize()
    {
        kills = entries.size();
        if (kills == 0)
        {
            return;
        }
        first = entries.get(0).timestamp;
        last = entries.get(kills - 1).timestamp;
        for (NexKill kill : entries)
        {
            seconds += kill.seconds;
            shares += kill.share;
            players += kill.players;
            expected += kill.probability();
            logMiss += Math.log1p(-kill.probability());
        }
    }

    boolean extendsHistory(LegacyNexLog previous)
    {
        return previous == null || kills >= previous.kills && first.compareTo(previous.first) <= 0
            && last.compareTo(previous.last) >= 0;
    }

    static LocalDateTime cutoff(String firstLive)
    {
        return firstLive == null ? LocalDateTime.now() : LocalDateTime.parse(firstLive, STAMP);
    }

    static String now()
    {
        return LocalDateTime.now().format(STAMP);
    }

    private static double number(String decimal)
    {
        return Double.parseDouble(decimal.replace(',', '.'));
    }
}
