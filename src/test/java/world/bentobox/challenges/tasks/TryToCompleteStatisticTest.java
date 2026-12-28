package world.bentobox.challenges.tasks;

import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyInt;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import java.util.List;
import java.util.Set;
import java.util.UUID;

import org.bukkit.Bukkit;
import org.bukkit.Material;
import org.bukkit.Statistic;
import org.bukkit.World;
import org.bukkit.entity.EntityType;
import org.bukkit.entity.Player;
import org.bukkit.inventory.ItemStack;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

import com.google.common.collect.ImmutableSet;

import world.bentobox.challenges.AbstractChallengesTest;
import world.bentobox.challenges.database.object.Challenge;
import world.bentobox.challenges.database.object.Challenge.ChallengeType;
import world.bentobox.challenges.database.object.requirements.StatisticRequirements;
import world.bentobox.challenges.database.object.requirements.StatisticRequirements.StatisticRec;

/**
 * Tests that {@link TryToComplete} reduces statistics after a challenge is completed, if the challenge says so.
 */
class TryToCompleteStatisticTest extends AbstractChallengesTest {

    private Challenge challenge;

    @Override
    @BeforeEach
    protected void setUp() {
        super.setUp();
        challenge = new Challenge();
        challenge.setUniqueId(GAME_MODE_NAME + "_test");
        challenge.setFriendlyName("name");
        challenge.setDeployed(true);
        challenge.setIcon(new ItemStack(Material.EMERALD));
        challenge.setEnvironment(Set.of(World.Environment.NORMAL));
        challenge.setRepeatable(true);
        challenge.setMaxTimes(0);
    }

    private boolean complete(int times, StatisticRec... recs) {
        StatisticRequirements requirements = new StatisticRequirements();
        requirements.setStatisticList(List.of(recs));
        challenge.setChallengeType(ChallengeType.STATISTIC_TYPE);
        challenge.setRequirements(requirements);
        return TryToComplete.complete(addon, user, challenge, world, "island", "perm.", times);
    }

    private static StatisticRec jump(boolean reduce) {
        return new StatisticRec(Statistic.JUMP, null, null, 10, reduce);
    }

    private void jumps(int count) {
        when(cm.getStatisticData(any(), any(), eq(Statistic.JUMP))).thenReturn(count);
        when(player.getStatistic(Statistic.JUMP)).thenReturn(count);
    }

    /**
     * Adds a member to the island who has jumped as often.
     */
    private Player member(int count) {
        UUID uuid = UUID.randomUUID();
        UUID offline = UUID.randomUUID();
        Player member = mock(Player.class);
        when(member.getStatistic(Statistic.JUMP)).thenReturn(count);
        mockedBukkit.when(() -> Bukkit.getPlayer(playerUUID)).thenReturn(player);
        mockedBukkit.when(() -> Bukkit.getPlayer(uuid)).thenReturn(member);
        mockedBukkit.when(() -> Bukkit.getPlayer(offline)).thenReturn(null);
        when(island.getMemberSet()).thenReturn(ImmutableSet.of(playerUUID, offline, uuid));
        when(im.getIsland(world, user)).thenReturn(island);
        when(settings.isStoreAsIslandData()).thenReturn(true);
        return member;
    }

    @Test
    void testNotReduced() {
        jumps(15);

        assertTrue(complete(1, jump(false)));

        verify(player, never()).setStatistic(any(Statistic.class), anyInt());
    }

    @Test
    void testNotReducedIfNotMet() {
        jumps(9);

        assertFalse(complete(1, jump(true)));

        verify(player, never()).setStatistic(any(Statistic.class), anyInt());
    }

    @Test
    void testReducedForEachCompletion() {
        jumps(35);

        assertTrue(complete(5, jump(true)));

        // Three times is all that 35 jumps are enough for
        verify(player).setStatistic(Statistic.JUMP, 5);
    }

    @Test
    void testMaterialAndEntity() {
        when(cm.getStatisticData(any(), any(), eq(Statistic.MINE_BLOCK), eq(Material.STONE))).thenReturn(12);
        when(player.getStatistic(Statistic.MINE_BLOCK, Material.STONE)).thenReturn(12);
        when(cm.getStatisticData(any(), any(), eq(Statistic.CRAFT_ITEM), eq(Material.STICK))).thenReturn(13);
        when(player.getStatistic(Statistic.CRAFT_ITEM, Material.STICK)).thenReturn(13);
        when(cm.getStatisticData(any(), any(), eq(Statistic.KILL_ENTITY), eq(EntityType.COW))).thenReturn(14);
        when(player.getStatistic(Statistic.KILL_ENTITY, EntityType.COW)).thenReturn(14);

        assertTrue(complete(1,
            new StatisticRec(Statistic.MINE_BLOCK, null, Material.STONE, 10, true),
            new StatisticRec(Statistic.CRAFT_ITEM, null, Material.STICK, 10, true),
            new StatisticRec(Statistic.KILL_ENTITY, EntityType.COW, null, 10, true)));

        verify(player).setStatistic(Statistic.MINE_BLOCK, Material.STONE, 2);
        verify(player).setStatistic(Statistic.CRAFT_ITEM, Material.STICK, 3);
        verify(player).setStatistic(Statistic.KILL_ENTITY, EntityType.COW, 4);
    }

    /**
     * With island data, others pay what the player does not have.
     */
    @Test
    void testIslandMembersPayTheRest() {
        when(cm.getStatisticData(any(), any(), eq(Statistic.JUMP))).thenReturn(10);
        when(player.getStatistic(Statistic.JUMP)).thenReturn(4);
        Player member = member(20);

        assertTrue(complete(1, jump(true)));

        verify(player).setStatistic(Statistic.JUMP, 0);
        verify(member).setStatistic(Statistic.JUMP, 14);
    }

    @Test
    void testIslandMembersKeepTheirsIfNotNeeded() {
        jumps(10);
        Player member = member(20);

        assertTrue(complete(1, jump(true)));

        verify(player).setStatistic(Statistic.JUMP, 0);
        verify(member, never()).setStatistic(any(Statistic.class), anyInt());
    }
}
