package com.advancednex;

import com.google.gson.Gson;
import com.google.inject.Provides;
import java.io.BufferedReader;
import java.io.IOException;
import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.List;
import java.util.Objects;
import java.util.concurrent.ScheduledExecutorService;
import java.util.regex.Matcher;
import java.util.regex.Pattern;
import javax.inject.Inject;
import javax.swing.SwingUtilities;
import net.runelite.api.ChatMessageType;
import net.runelite.api.Client;
import net.runelite.api.GameState;
import net.runelite.api.Hitsplat;
import net.runelite.api.NPC;
import net.runelite.api.Player;
import net.runelite.api.coords.WorldPoint;
import net.runelite.api.events.ChatMessage;
import net.runelite.api.events.GameStateChanged;
import net.runelite.api.events.GameTick;
import net.runelite.api.events.HitsplatApplied;
import net.runelite.api.events.VarbitChanged;
import net.runelite.api.gameval.NpcID;
import net.runelite.api.gameval.VarbitID;
import net.runelite.client.callback.ClientThread;
import net.runelite.client.config.ConfigManager;
import net.runelite.client.eventbus.Subscribe;
import net.runelite.client.events.ServerNpcLoot;
import net.runelite.client.game.ItemManager;
import net.runelite.client.plugins.Plugin;
import net.runelite.client.plugins.PluginDescriptor;
import net.runelite.client.ui.ClientToolbar;
import net.runelite.client.ui.NavigationButton;
import net.runelite.client.ui.overlay.OverlayManager;
import net.runelite.client.util.Filepath;
import net.runelite.client.util.Text;

@PluginDescriptor(
    name = AdvancedNexPlugin.NAME,
    internalName = "nex-dry-rate-tracker",
    description = "Nex droprate calculator with personal and team dry streaks, kill history, and unique drop logs.",
    tags = {"nex", "droprate", "drop", "rate", "calculator", "dry", "tracker", "streak", "loot"}
)
public final class AdvancedNexPlugin extends Plugin
{
    static final String NAME = "Nex Dry Rate Tracker";
    private static final String START = "Nex|Fill my soul with smoke!";
    private static final String LOOT_PREFIX = "Nex dropped:";
    private static final Pattern KC = Pattern.compile("^Your Nex kill count is: ([\\d,]+)\\.?$");
    private static final Pattern BROADCAST = Pattern.compile("^(.+?) (?:has )?received a drop: (?:[\\d,]+ x )?(.+?)(?: \\(Nex\\))?[.!]?$");
    private static final int LOOT_TICKS = 4;
    private static final int NEX_ARENA_REGION = 11601;

    @Inject private Client client;
    @Inject private ClientThread clientThread;
    @Inject private ClientToolbar toolbar;
    @Inject private ConfigManager config;
    @Inject private ItemManager items;
    @Inject private Gson gson;
    @Inject private OverlayManager overlays;
    @Inject private NexOverlay overlay;
    @Inject private ScheduledExecutorService executor;

    private volatile NexPanel panel;
    private NavigationButton navigation;
    private String profile;
    private NexStats stats = new NexStats();
    private NexHistory history;
    private List<NexKill> kills = new ArrayList<>();
    private NexFight fight;
    private NexPanel.FightView lastFight;
    private int overlayUntil = -1;
    private int importRevision;
    private int tick;
    private int barrier;
    private int announcedStart = -1;
    private boolean sawSpawning;

    @Override
    protected void startUp()
    {
        history = new NexHistory(config, gson);
        NexPanel opened = new NexPanel(items, () -> clientThread.invoke(this::reset),
            path -> clientThread.invoke(() -> importHistory(path)),
            (kill, drop) -> clientThread.invoke(() -> correctDrop(kill, drop)));
        panel = opened;
        navigation = NavigationButton.builder()
            .tooltip(NAME)
            .icon(NexPanel.toolbarIcon())
            .panel(opened)
            .build();
        toolbar.addNavigation(navigation);
        overlays.add(overlay);
        clientThread.invoke(() ->
        {
            if (panel == opened)
            {
                loadProfile();
            }
        });
    }

    @Override
    protected void shutDown()
    {
        toolbar.removeNavigation(navigation);
        overlays.remove(overlay);
        panel = null;
        clientThread.invoke(() ->
        {
            if (panel == null)
            {
                clearFight();
                lastFight = null;
                overlay.update(null, null);
                profile = null;
                kills.clear();
                stats = new NexStats();
            }
        });
    }

    @Subscribe
    public void onGameStateChanged(GameStateChanged event)
    {
        if (event.getGameState() == GameState.LOGIN_SCREEN || event.getGameState() == GameState.HOPPING
            || event.getGameState() == GameState.LOGGING_IN || event.getGameState() == GameState.CONNECTION_LOST)
        {
            if (fight != null && fight.deathTick >= 0 && Objects.equals(profile, config.getRSProfileKey()))
            {
                finish();
            }
            clearFight();
            overlay.setInArena(false);
            overlay.update(null, null);
            overlayUntil = -1;
        }
    }

    @Subscribe
    public void onVarbitChanged(VarbitChanged event)
    {
        if (event.getVarbitId() != VarbitID.NEX_BARRIER)
        {
            return;
        }
        int next = event.getValue();
        markCompletion(next);
        if (next < 2 && (fight == null || fight.deathTick < 0))
        {
            clearFight();
            publishFight();
        }
        barrier = next;
    }

    @Subscribe
    public void onGameTick(GameTick ignored)
    {
        tick++;
        Player localPlayer = client.getLocalPlayer();
        overlay.setInArena(localPlayer != null && client.getGameState() == GameState.LOGGED_IN
            && WorldPoint.fromLocalInstance(client, localPlayer.getLocalLocation()).getRegionID() == NEX_ARENA_REGION);
        if (overlayUntil >= 0 && tick >= overlayUntil)
        {
            overlay.update(null, null);
            overlayUntil = -1;
        }
        String currentProfile = config.getRSProfileKey();
        if (!Objects.equals(profile, currentProfile))
        {
            loadProfile();
        }
        if (profile == null)
        {
            return;
        }
        int nextBarrier = client.getVarbitValue(VarbitID.NEX_BARRIER);
        markCompletion(nextBarrier);
        barrier = nextBarrier;
        if (fight != null && fight.deathTick >= 0)
        {
            if (tick >= fight.deathTick + LOOT_TICKS)
            {
                finish();
            }
            return;
        }
        if (barrier != 3)
        {
            if (fight != null)
            {
                clearFight();
                publishFight();
            }
            return;
        }

        if (fight == null)
        {
            if (announcedStart >= 0 && tick >= announcedStart)
            {
                fight = new NexFight(tick, true);
                announcedStart = -1;
                sawSpawning = false;
            }
            else if (announcedStart < 0)
            {
                for (NPC npc : client.getTopLevelWorldView().npcs())
                {
                    if (npc.getId() == NpcID.NEX_SPAWNING)
                    {
                        sawSpawning = true;
                    }
                    else if (activeNex(npc.getId()))
                    {
                        fight = new NexFight(tick, sawSpawning);
                        sawSpawning = false;
                        break;
                    }
                }
            }
        }

        if (fight != null)
        {
            Player player = client.getLocalPlayer();
            if (player != null)
            {
                int region = player.getWorldLocation().getRegionID();
                int playerCount = 0;
                for (Player other : client.getTopLevelWorldView().players())
                {
                    if (other.getWorldLocation().getRegionID() == region)
                    {
                        playerCount++;
                    }
                }
                fight.currentPlayers = playerCount;
                if (fight.sampleTicks == 0 && fight.completeSample)
                {
                    fight.startingPlayers = fight.currentPlayers;
                }
                fight.playerTicks += fight.currentPlayers;
                fight.sampleTicks++;
            }
            publishFight();
        }
    }

    @Subscribe
    public void onHitsplatApplied(HitsplatApplied event)
    {
        if (fight == null || fight.deathTick >= 0 && tick > fight.deathTick
            || !(event.getActor() instanceof NPC) || !encounterNpc(((NPC) event.getActor()).getId()))
        {
            return;
        }
        Hitsplat hit = event.getHitsplat();
        if (hit.isMine() || hit.isOthers())
        {
            fight.teamDamage += hit.getAmount();
            if (hit.isMine())
            {
                fight.damage += hit.getAmount();
            }
        }
    }

    @Subscribe
    public void onChatMessage(ChatMessage event)
    {
        String message = Text.removeTags(event.getMessage()).replace('\u00a0', ' ').trim();
        if ((event.getType() == ChatMessageType.NPC_SAY || event.getType() == ChatMessageType.GAMEMESSAGE)
            && START.equals(message))
        {
            announcedStart = tick + 4;
            return;
        }
        if (fight != null)
        {
            Player local = client.getLocalPlayer();
            recordFightMessage(fight, event.getType(), message, local == null ? null : local.getName());
        }
    }

    @Subscribe
    public void onServerNpcLoot(ServerNpcLoot event)
    {
        if (fight == null || event.getComposition() == null
            || !(activeNex(event.getComposition().getId()) || event.getComposition().getId() == NpcID.NEX_DYING))
        {
            return;
        }

        fight.eligible = true;
        event.getItems().forEach(stack ->
        {
            NexUnique item = NexUnique.fromId(stack.getId());
            if (item != null)
            {
                fight.drop(item, "", true);
            }
        });
    }

    static void recordFightMessage(NexFight fight, ChatMessageType type, String message, String localName)
    {
        if (type == ChatMessageType.GAMEMESSAGE || type == ChatMessageType.SPAM)
        {
            if ("You were the MVP for this fight!".equals(message))
            {
                fight.mvp = true;
                return;
            }
            if (message.startsWith(LOOT_PREFIX))
            {
                fight.eligible = true;
                for (String drop : message.substring(LOOT_PREFIX.length()).trim().split(", (?=\\D|\\d+[ ,])"))
                {
                    acceptDrop(fight, drop.replaceFirst("^[\\d,]+ x ", "").replaceFirst("[.!]$", ""), "", true);
                }
                return;
            }
            Matcher kc = KC.matcher(message);
            if (kc.matches())
            {
                fight.kc = Integer.parseInt(kc.group(1).replace(",", ""));
                fight.eligible = true;
                return;
            }
        }
        else if (type != ChatMessageType.FRIENDSCHATNOTIFICATION)
        {
            return;
        }

        Matcher broadcast = BROADCAST.matcher(message);
        if (broadcast.matches())
        {
            String recipient = broadcast.group(1).trim();
            boolean own = recipient.equalsIgnoreCase("you")
                || localName != null && Text.standardize(recipient).equals(Text.standardize(localName));
            acceptDrop(fight, broadcast.group(2), recipient, own);
        }
    }

    private static void acceptDrop(NexFight fight, String name, String recipient, boolean own)
    {
        NexUnique item = NexUnique.fromDrop(name);
        if (item != null)
        {
            fight.drop(item, recipient, own);
            fight.eligible |= own;
        }
    }

    private void markCompletion(int nextBarrier)
    {
        if (fight != null && fight.deathTick < 0 && barrier == 3 && nextBarrier == 2)
        {
            fight.deathTick = tick;
            fight.finishedAt = LegacyNexLog.now();
        }
    }

    private void loadProfile()
    {
        clearFight();
        lastFight = null;
        importRevision++;
        profile = config.getRSProfileKey();
        stats = new NexStats();
        kills = new ArrayList<>();
        if (profile != null)
        {
            kills = history.live();
            stats = NexStats.replay(kills, LegacyNexLog.fromEntries(history.legacy()));
        }
        publishStats();
        publishFight();
    }

    private void finish()
    {
        NexFight finished = fight;
        fight = null;
        NexKill kill = new NexKill(finished);
        history.append(kills, kill);
        kills.add(kill);
        if (stats.firstLive == null)
        {
            stats.firstLive = kill.timestamp;
        }
        stats.record(kill);
        lastFight = new NexPanel.FightView(finished, tick);
        overlayUntil = tick + 50;
        publishStats();
        drawFight(finished);
    }

    private void reset()
    {
        if (profile == null || !Objects.equals(profile, config.getRSProfileKey()))
        {
            return;
        }
        stats = new NexStats();
        kills.clear();
        importRevision++;
        lastFight = null;
        history.reset();
        publishStats();
        publishFight();
    }

    private void correctDrop(NexKill selected, NexFight.Drop drop)
    {
        NexPanel target = panel;
        if (target == null || profile == null || !profile.equals(config.getRSProfileKey()))
        {
            return;
        }

        int index = kills.indexOf(selected);
        if (index < 0)
        {
            SwingUtilities.invokeLater(() -> target.showHistoryResult("This kill changed. Reopen Kill history and select it again."));
            return;
        }

        NexKill corrected = selected.withDrop(drop);
        if (corrected == selected)
        {
            SwingUtilities.invokeLater(() -> target.showHistoryResult("This drop is already recorded for that kill."));
            return;
        }
        history.replaceLiveKill(kills, index, corrected);
        kills.set(index, corrected);
        stats = NexStats.replay(kills, stats.legacy);
        overlay.updateStreaks(stats);
        publishStats();
    }

    private void importHistory(Filepath path)
    {
        String targetProfile = profile;
        NexPanel targetPanel = panel;
        if (targetPanel == null || targetProfile == null || !targetProfile.equals(config.getRSProfileKey()))
        {
            return;
        }
        int revision = ++importRevision;
        String firstLive = stats.firstLive == null && fight != null ? fight.finishedAt : stats.firstLive;
        LocalDateTime cutoff = LegacyNexLog.cutoff(firstLive);
        executor.execute(() ->
        {
            LegacyNexLog history;
            try (BufferedReader reader = path.openBufferedReader())
            {
                history = LegacyNexLog.read(reader, cutoff);
            }
            catch (IOException exception)
            {
                clientThread.invoke(() -> completeImport(targetPanel, targetProfile, revision, null));
                return;
            }
            clientThread.invoke(() -> completeImport(targetPanel, targetProfile, revision, history));
        });
    }

    private void completeImport(NexPanel target, String targetProfile, int revision, LegacyNexLog history)
    {
        if (target != panel || revision != importRevision || !targetProfile.equals(config.getRSProfileKey()))
        {
            return;
        }
        String message;
        if (history == null)
        {
            message = "Could not read the selected Nex log.";
        }
        else if (history.kills == 0)
        {
            message = "No historical kills found before live tracking.";
        }
        else if (!history.extendsHistory(stats.legacy))
        {
            message = "This file omits part of your imported history. Select the full log.";
        }
        else
        {
            this.history.replaceLegacy(history.entries);
            stats.legacy = history;
            publishStats();
            message = String.format("%,d historical kills loaded. %,d overlapping and %,d invalid rows skipped.",
                history.kills, history.overlaps, history.rejected);
        }
        String result = message;
        SwingUtilities.invokeLater(() -> target.showImportResult(result));
    }

    private void clearFight()
    {
        fight = null;
        barrier = 0;
        announcedStart = -1;
        sawSpawning = false;
    }

    private void publishStats()
    {
        NexPanel target = panel;
        if (target != null)
        {
            // Freeze the profile totals for use on the Swing event thread.
            NexStats snapshot = gson.fromJson(gson.toJson(stats), NexStats.class);
            List<NexKill> live = List.copyOf(kills);
            List<NexKill> imported = stats.legacy == null ? List.of() : List.copyOf(stats.legacy.entries);
            boolean loggedIn = profile != null;
            SwingUtilities.invokeLater(() ->
            {
                target.showStats(snapshot, loggedIn);
                target.showHistory(live, imported);
            });
        }
    }

    private void publishFight()
    {
        drawFight(fight);
    }

    private void drawFight(NexFight source)
    {
        NexPanel target = panel;
        if (target != null)
        {
            NexPanel.FightView view = source == null ? lastFight : new NexPanel.FightView(source, tick);
            overlay.update(source == null ? null : view, stats);
            SwingUtilities.invokeLater(() -> target.showFight(view));
        }
    }

    private static boolean activeNex(int id)
    {
        return id == NpcID.NEX || id == NpcID.NEX_SOULSPLIT || id == NpcID.NEX_DEFLECT;
    }

    private static boolean encounterNpc(int id)
    {
        return activeNex(id) || id == NpcID.NEX_DYING || id == NpcID.NEX_SMOKEMAGE
            || id == NpcID.NEX_SHADOWMAGE || id == NpcID.NEX_BLOODMAGE || id == NpcID.NEX_ICEMAGE
            || id == NpcID.NEX_PRISON_BLOOD_REAVER_BOSS;
    }

    @Provides
    NexConfig provideConfig(ConfigManager manager)
    {
        return manager.getConfig(NexConfig.class);
    }
}
