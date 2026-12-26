package world.bentobox.challenges.managers;


import java.util.ArrayList;
import java.util.Collection;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.TreeMap;
import java.util.UUID;
import java.util.concurrent.atomic.AtomicReference;

import org.bukkit.Bukkit;
import org.bukkit.World;
import org.bukkit.scheduler.BukkitTask;
import org.eclipse.jdt.annotation.Nullable;

import world.bentobox.bentobox.api.addons.GameModeAddon;
import world.bentobox.bentobox.database.objects.Island;
import world.bentobox.bentobox.util.Util;
import world.bentobox.challenges.ChallengesAddon;
import world.bentobox.challenges.database.object.Challenge;
import world.bentobox.challenges.database.object.ChallengesPlayerData;


/**
 * Ranks who has completed the most challenges in each game mode, for the top placeholders.
 * Building the ranking reads every player data record from the database, so it is rebuilt on
 * a timer and placeholders only read the last result.
 */
public class TopCompletedCache
{
    /**
     * How many places the placeholders cover.
     */
    public static final int SIZE = 10;

    /**
     * How often the ranking is rebuilt: every 5 minutes.
     */
    private static final long REFRESH_TICKS = 5 * 60 * 20L;

    /**
     * One place in the ranking.
     * @param name player name, or island owner name when data is stored per island
     * @param count number of different challenges completed
     */
    public record Entry(String name, long count) {}

    private final ChallengesAddon addon;

    private final List<GameModeAddon> gameModes = new ArrayList<>();

    /**
     * Game mode name to its ranking, best first. Replaced as a whole on each rebuild.
     */
    private final AtomicReference<Map<String, List<Entry>>> rankings = new AtomicReference<>(Map.of());

    private volatile boolean loading;

    private BukkitTask task;


    public TopCompletedCache(ChallengesAddon addon)
    {
        this.addon = addon;
    }


    /**
     * @param gameMode game mode to keep a ranking for
     */
    public void addGameMode(GameModeAddon gameMode)
    {
        this.gameModes.add(gameMode);
    }


    /**
     * Start rebuilding the ranking on a timer, first one second from now.
     */
    public void start()
    {
        this.stop();
        this.task = Bukkit.getScheduler().runTaskTimer(this.addon.getPlugin(), this::refresh, 20L, REFRESH_TICKS);
    }


    public void stop()
    {
        if (this.task != null)
        {
            this.task.cancel();
            this.task = null;
        }
    }


    /**
     * Load the stored player data off the main thread, then rank it back on the main thread
     * together with the data already in memory.
     */
    void refresh()
    {
        if (this.loading)
        {
            return;
        }

        this.loading = true;
        Bukkit.getScheduler().runTaskAsynchronously(this.addon.getPlugin(), () -> {
            List<ChallengesPlayerData> stored = null;
            try
            {
                stored = this.addon.getChallengesManager().loadAllPlayerData();
            }
            catch (RuntimeException e)
            {
                this.addon.logError("Could not load player data for the top completed placeholders: " + e.getMessage());
            }
            finally
            {
                List<ChallengesPlayerData> result = stored;
                Bukkit.getScheduler().runTask(this.addon.getPlugin(), () -> {
                    try
                    {
                        if (result != null)
                        {
                            this.rebuild(result);
                        }
                    }
                    finally
                    {
                        this.loading = false;
                    }
                });
            }
        });
    }


    /**
     * @param stored player data records read from the database
     */
    void rebuild(Collection<ChallengesPlayerData> stored)
    {
        Map<String, ChallengesPlayerData> records = new TreeMap<>(String.CASE_INSENSITIVE_ORDER);
        stored.forEach(data -> records.put(data.getUniqueId(), data));
        // What is in memory may be newer than what has been saved
        records.putAll(this.addon.getChallengesManager().getCachedPlayerData());

        Map<String, List<Entry>> result = new HashMap<>();
        this.gameModes.forEach(gameMode ->
            result.put(gameMode.getDescription().getName(), this.rank(gameMode.getOverWorld(), records)));
        this.rankings.set(Map.copyOf(result));
    }


    /**
     * Ranks by UUID and only looks up the names of the top places, because a name that is not
     * cached is read from the database.
     */
    private List<Entry> rank(World world, Map<String, ChallengesPlayerData> records)
    {
        List<Challenge> challenges = this.addon.getChallengesManager().getAllChallenges(world);
        boolean islandData = this.addon.getChallengesSettings().isStoreAsIslandData();
        Map<UUID, Long> counts = new HashMap<>();

        records.forEach((id, data) -> {
            UUID player = islandData ? this.getIslandOwner(world, id) : toUUID(id);

            if (player != null)
            {
                long count = islandData ?
                    // Everything for an island is in its own record
                    challenges.stream().filter(c -> data.getTimes(c.getUniqueId()) > 0).count() :
                    this.countForPlayer(world, player, data, challenges, records);

                if (count > 0)
                {
                    counts.merge(player, count, Math::max);
                }
            }
        });

        List<Map.Entry<UUID, Long>> sorted = counts.entrySet().stream()
            .sorted(Map.Entry.<UUID, Long>comparingByValue().reversed().thenComparing(Map.Entry.comparingByKey()))
            .toList();
        List<Entry> entries = new ArrayList<>();

        for (Map.Entry<UUID, Long> e : sorted)
        {
            if (entries.size() >= SIZE)
            {
                break;
            }

            String name = this.addon.getPlayers().getName(e.getKey());

            if (!name.isBlank())
            {
                entries.add(new Entry(name, e.getValue()));
            }
        }

        return List.copyOf(entries);
    }


    /**
     * @return owner of the island with the given id, or null if it is not an island in this world
     */
    @Nullable
    private UUID getIslandOwner(World world, String id)
    {
        Island island = this.addon.getIslands().getIslandById(id).orElse(null);

        return island != null && Util.sameWorld(world, island.getWorld()) ? island.getOwner() : null;
    }


    /**
     * Team challenges are kept in the island's record, the rest in the player's.
     */
    private long countForPlayer(World world,
        UUID player,
        ChallengesPlayerData data,
        List<Challenge> challenges,
        Map<String, ChallengesPlayerData> records)
    {
        Island island = this.addon.getIslands().getIsland(world, player);
        ChallengesPlayerData teamData = island == null ? data : records.get(island.getUniqueId());

        return challenges.stream().filter(c -> {
            ChallengesPlayerData source = c.isTeamChallenge() ? teamData : data;
            return source != null && source.getTimes(c.getUniqueId()) > 0;
        }).count();
    }


    @Nullable
    private static UUID toUUID(String id)
    {
        try
        {
            return UUID.fromString(id);
        }
        catch (IllegalArgumentException _)
        {
            // An island record
            return null;
        }
    }


    /**
     * @param gameMode game mode name
     * @param place place in the ranking, starting at 1
     * @return that place, or null if there is nobody there yet
     */
    @Nullable
    public Entry get(String gameMode, int place)
    {
        List<Entry> ranking = this.rankings.get().getOrDefault(gameMode, List.of());
        return place < 1 || place > ranking.size() ? null : ranking.get(place - 1);
    }
}
