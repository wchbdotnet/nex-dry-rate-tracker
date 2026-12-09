package com.advancednex;

import java.io.BufferedReader;
import java.io.StringReader;
import java.nio.file.Files;
import java.nio.file.Path;
import java.time.LocalDateTime;
import org.junit.Rule;
import org.junit.Test;
import org.junit.rules.TemporaryFolder;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertNull;
import static org.junit.Assert.assertTrue;

public class LegacyNexLogTest
{
    @Rule public final TemporaryFolder temporary = new TemporaryFolder();

    @Test
    public void chooserPrefersTheCharacterLogAndFallsBackToTheInstalledFolder() throws Exception
    {
        Path isolated = temporary.newFolder("isolated").toPath();
        Path installed = temporary.newFolder("installed").toPath();
        assertNull(LegacyNexLog.defaultDirectory(isolated, installed, "Test Player"));

        Path installedFolder = Files.createDirectory(installed.resolve("nex-droprate-calculator"));
        assertEquals(installedFolder.toString(),
            LegacyNexLog.defaultDirectory(isolated, installed, "Test Player").toString());
        Path character = Files.createDirectory(installedFolder.resolve("Test Player"));
        Files.createFile(character.resolve("nex-kills.log"));
        assertEquals(character.toString(),
            LegacyNexLog.defaultDirectory(isolated, installed, "Test Player").toString());

        Path customFolder = Files.createDirectory(isolated.resolve("nex-droprate-calculator"));
        assertEquals(customFolder.toString(),
            LegacyNexLog.defaultDirectory(isolated, installed, "Test Player").toString());
    }

    @Test
    public void importsOfficialFormatIncludingDecimalCommaAndSkipsOverlap() throws Exception
    {
        String original = "2026-01-02 12:00:00,00h 01m 00.0s,20.00%,5.00\n";
        String local = "2026-01-02 12:05:00,00h 02m 00,0s,10,00%,10,00\n";
        String csv = "\uFEFFtimestamp,kill_time,contribution,avg_players\n" + original + original + local
            + "2026-01-02 12:10:00,00h 01m 00.0s,30%,3.00\n"
            + "invalid unfinished line\n";
        LegacyNexLog log = LegacyNexLog.read(new BufferedReader(new StringReader(csv)),
            LocalDateTime.of(2026, 1, 2, 12, 10));
        assertEquals(2, log.kills);
        assertEquals(1, log.overlaps);
        assertEquals(1, log.rejected);
        assertEquals(180, log.seconds, 1e-9);
        assertEquals(0.30, log.shares, 1e-9);
        assertEquals(15, log.players, 1e-9);
        assertEquals(215, log.entries.get(0).roll);
        assertEquals(430, log.entries.get(1).roll);
        assertTrue(log.entries.get(0).imported);
        assertFalse(log.entries.get(0).eligible);
        assertEquals(0, log.entries.get(0).drops.size());
        assertTrue(LegacyNexLog.fromEntries(log.entries).extendsHistory(log));
        assertFalse(LegacyNexLog.fromEntries(log.entries.subList(1, 2)).extendsHistory(log));
    }

}
