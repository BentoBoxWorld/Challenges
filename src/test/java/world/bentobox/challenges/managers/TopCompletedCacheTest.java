package world.bentobox.challenges.managers;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.Mockito.doAnswer;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.times;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.UUID;

import org.bukkit.Bukkit;
import org.bukkit.World;
import org.bukkit.scheduler.BukkitScheduler;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

import world.bentobox.bentobox.database.objects.Island;
import world.bentobox.bentobox.managers.PlayersManager;
import world.bentobox.challenges.AbstractChallengesTest;
import world.bentobox.challenges.database.object.Challenge;
import world.bentobox.challenges.database.object.ChallengesPlayerData;

/**
 * Tests the ranking behind the top completed challenge placeholders.
 */
class TopCompletedCacheTest extends AbstractChallengesTest {

    private PlayersManager pm;
    private TopCompletedCache cache;
    private final List<Challenge> challenges = new ArrayList<>();

    @Override
    @BeforeEach
    protected void setUp() {
        super.setUp();
        pm = mock(PlayersManager.class);
        when(addon.getPlayers()).thenReturn(pm);
        when(addon.getChallengesSettings()).thenReturn(settings);
        when(gameMode.getOverWorld()).thenReturn(world);
        when(cm.getAllChallenges(world)).thenReturn(challenges);
        when(cm.getCachedPlayerData()).thenReturn(Map.of());
        challenges.add(challenge("bskyblock_one", false));
        challenges.add(challenge("bskyblock_two", false));
        challenges.add(challenge("bskyblock_three", false));

        cache = new TopCompletedCache(addon);
        cache.addGameMode(gameMode);
    }

    private Challenge challenge(String id, boolean team) {
        Challenge c = mock(Challenge.class);
        when(c.getUniqueId()).thenReturn(id);
        when(c.isTeamChallenge()).thenReturn(team);
        return c;
    }

    private ChallengesPlayerData player(String name, String... done) {
        UUID id = UUID.randomUUID();
        when(pm.getName(id)).thenReturn(name);
        return data(id.toString(), done);
    }

    private ChallengesPlayerData data(String id, String... done) {
        ChallengesPlayerData data = new ChallengesPlayerData(id);
        for (String challenge : done) {
            data.setChallengeDone(challenge);
        }
        return data;
    }

    private String name(int place) {
        TopCompletedCache.Entry entry = cache.get(GAME_MODE_NAME, place);
        return entry == null ? null : entry.name();
    }

    @Test
    void testPlayersAreRankedByCompletedChallenges() {
        cache.rebuild(List.of(player("one", "bskyblock_one"),
                player("three", "bskyblock_one", "bskyblock_two", "bskyblock_three"),
                player("none"),
                player("two", "bskyblock_one", "bskyblock_two")));

        assertEquals("three", name(1));
        assertEquals(3, cache.get(GAME_MODE_NAME, 1).count());
        assertEquals("two", name(2));
        assertEquals("one", name(3));
        assertNull(name(4), "Players with nothing completed are not ranked");
    }

    @Test
    void testOtherGameModesAreNotCounted() {
        cache.rebuild(List.of(player("tasty", "bskyblock_one", "acidisland_one", "acidisland_two")));

        assertEquals(1, cache.get(GAME_MODE_NAME, 1).count());
    }

    @Test
    void testCompletingTheSameChallengeTwiceCountsOnce() {
        ChallengesPlayerData data = player("tasty", "bskyblock_one");
        data.addChallengeDone("bskyblock_one", 5);
        cache.rebuild(List.of(data));

        assertEquals(1, cache.get(GAME_MODE_NAME, 1).count());
    }

    @Test
    void testTeamChallengesComeFromTheIslandRecord() {
        challenges.add(challenge("bskyblock_team", true));
        ChallengesPlayerData member = player("tasty", "bskyblock_one");
        when(island.getUniqueId()).thenReturn("BSkyBlockIsland1");
        when(im.getIsland(world, UUID.fromString(member.getUniqueId()))).thenReturn(island);

        cache.rebuild(List.of(member, data("BSkyBlockIsland1", "bskyblock_team")));

        assertEquals("tasty", name(1));
        assertEquals(2, cache.get(GAME_MODE_NAME, 1).count());
        assertNull(name(2), "The island record is not a player of its own");
    }

    @Test
    void testIslandDataIsRankedByOwner() {
        when(settings.isStoreAsIslandData()).thenReturn(true);
        UUID owner = UUID.randomUUID();
        when(pm.getName(owner)).thenReturn("owner");
        when(island.getOwner()).thenReturn(owner);
        when(island.getWorld()).thenReturn(world);
        when(im.getIslandById(anyString())).thenReturn(Optional.empty());
        when(im.getIslandById("BSkyBlockIsland1")).thenReturn(Optional.of(island));

        cache.rebuild(List.of(data("BSkyBlockIsland1", "bskyblock_one", "bskyblock_two"),
                data("BSkyBlockGone", "bskyblock_one")));

        assertEquals("owner", name(1));
        assertEquals(2, cache.get(GAME_MODE_NAME, 1).count());
        assertNull(name(2), "Records without an island are skipped");
    }

    @Test
    void testDataInMemoryWinsOverStoredData() {
        ChallengesPlayerData stored = player("tasty", "bskyblock_one");
        ChallengesPlayerData live = data(stored.getUniqueId(), "bskyblock_one", "bskyblock_two");
        when(cm.getCachedPlayerData()).thenReturn(Map.of(live.getUniqueId(), live));

        cache.rebuild(List.of(stored));

        assertEquals(2, cache.get(GAME_MODE_NAME, 1).count());
    }

    @Test
    void testOnlyTheTopTenAreKept() {
        List<ChallengesPlayerData> players = new ArrayList<>();
        for (int i = 0; i < 15; i++) {
            players.add(player("p" + i, "bskyblock_one"));
        }
        cache.rebuild(players);

        assertEquals(1, cache.get(GAME_MODE_NAME, TopCompletedCache.SIZE).count());
        assertNull(cache.get(GAME_MODE_NAME, TopCompletedCache.SIZE + 1));
        assertNull(cache.get(GAME_MODE_NAME, 0));
        assertNull(cache.get("AcidIsland", 1), "Unknown game modes have no ranking");
    }
    @Test
    void testOnlyTheTopTenNamesAreLookedUp() {
        List<ChallengesPlayerData> players = new ArrayList<>();
        for (int i = 0; i < 15; i++) {
            players.add(player("p" + i, "bskyblock_one"));
        }
        cache.rebuild(players);
        verify(pm, times(TopCompletedCache.SIZE)).getName(any(UUID.class));
    }

    @Test
    void testRankingCarriesOnAfterALoadFails() {
        BukkitScheduler sch = mock(BukkitScheduler.class);
        mockedBukkit.when(Bukkit::getScheduler).thenReturn(sch);
        doAnswer(i -> {
            i.getArgument(1, Runnable.class).run();
            return null;
        }).when(sch).runTaskAsynchronously(any(), any(Runnable.class));
        doAnswer(i -> {
            i.getArgument(1, Runnable.class).run();
            return null;
        }).when(sch).runTask(any(), any(Runnable.class));
        when(cm.loadAllPlayerData()).thenThrow(new IllegalStateException("database down"))
                .thenReturn(List.of(player("tasty", "bskyblock_one")));

        cache.refresh();
        assertNull(name(1));
        // The next refresh is not blocked by the failed one
        cache.refresh();
        assertEquals("tasty", name(1));
    }
}
