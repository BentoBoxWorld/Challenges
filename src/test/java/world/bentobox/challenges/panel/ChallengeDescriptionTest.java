package world.bentobox.challenges.panel;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.ArgumentMatchers.anyDouble;
import static org.mockito.ArgumentMatchers.anyInt;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;

import java.util.ArrayList;
import java.util.EnumMap;
import java.util.EnumSet;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.Set;
import java.util.UUID;

import org.bukkit.Material;
import org.bukkit.Statistic;
import org.bukkit.Tag;
import org.bukkit.World.Environment;
import org.bukkit.entity.EntityType;
import org.bukkit.inventory.ItemStack;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

import com.google.common.collect.ImmutableSet;

import world.bentobox.bentobox.database.objects.Island;
import world.bentobox.bentobox.hooks.VaultHook;
import world.bentobox.challenges.database.object.Challenge;
import world.bentobox.challenges.database.object.Challenge.ChallengeType;
import world.bentobox.challenges.database.object.ChallengeLevel;
import world.bentobox.challenges.database.object.requirements.InventoryRequirements;
import world.bentobox.challenges.database.object.requirements.IslandRequirements;
import world.bentobox.challenges.database.object.requirements.OtherRequirements;
import world.bentobox.challenges.database.object.requirements.Requirements;
import world.bentobox.challenges.database.object.requirements.StatisticRequirements;
import world.bentobox.challenges.database.object.requirements.StatisticRequirements.StatisticRec;
import world.bentobox.challenges.utils.LevelStatus;

/**
 * Tests the texts that {@link CommonPanel} shows for challenges and levels.
 */
class ChallengeDescriptionTest extends AbstractPanelTest {

    private static final String REQUIREMENTS = "challenges.gui.descriptions.challenge.requirements.";
    private static final String REWARDS = "challenges.gui.descriptions.challenge.rewards.";
    private static final String STATUS = "challenges.gui.descriptions.challenge.status.";
    private static final String LEVEL = "challenges.gui.descriptions.level.";

    private Challenge challenge;

    @Override
    @BeforeEach
    protected void setUp() throws Exception {
        super.setUp();
        challenge = challenge("test");
    }

    private void type(ChallengeType type, Requirements requirements) {
        challenge.setChallengeType(type);
        challenge.setRequirements(requirements);
    }

    private String describe() {
        return String.join("\n", parent().generateChallengeDescription(challenge, user));
    }

    private void assertShown(String text, String... parts) {
        for (String part : parts) {
            assertTrue(text.contains(part), () -> part + " is not in " + text);
        }
    }

    private void economy() {
        VaultHook vault = mock(VaultHook.class);
        when(vault.format(anyDouble())).thenAnswer(inv -> "$" + inv.getArgument(0));
        when(addon.isEconomyProvided()).thenReturn(true);
        when(plugin.getVault()).thenReturn(Optional.of(vault));
    }

    private void completed(long times) {
        when(manager.isChallengeComplete(player.getUniqueId(), world, challenge)).thenReturn(true);
        when(manager.getChallengeTimes(user, world, challenge)).thenReturn(times);
    }

    @Test
    void testStatus() {
        challenge.setRepeatable(true);
        challenge.setMaxTimes(3);
        assertFalse(describe().contains(STATUS));

        completed(2);
        assertShown(describe(), STATUS + "completed-times-of 3 2", REQUIREMENTS);

        completed(3);
        assertShown(describe(), STATUS + "completed-times-reached 3");
        // What is needed does not matter any more
        assertFalse(describe().contains(REQUIREMENTS));

        challenge.setMaxTimes(0);
        assertShown(describe(), STATUS + "completed-times 3");

        challenge.setRepeatable(false);
        assertShown(describe(), STATUS + "completed");
        assertFalse(describe().contains(REQUIREMENTS));
    }

    @Test
    void testPlaceholderInDescription() {
        challenge.setDescription(List.of("Type /[label] challenges", "", "Second line"));

        assertShown(describe(), "Type /island challenges");
    }

    @Test
    void testEnvironment() {
        challenge.setEnvironment(EnumSet.of(Environment.NORMAL, Environment.NETHER, Environment.THE_END));
        assertFalse(describe().contains("environment-single"));

        challenge.setEnvironment(EnumSet.of(Environment.NETHER));
        assertShown(describe(), REQUIREMENTS + "environment-single");
        assertFalse(describe().contains("environment-title"));

        challenge.setEnvironment(EnumSet.of(Environment.NETHER, Environment.THE_END));
        assertShown(describe(), REQUIREMENTS + "environment-title");
    }

    @Test
    void testOnlyMissingPermissionsAreShown() {
        challenge.getRequirements().setRequiredPermissions(Set.of("perm.a", "perm.b"));
        assertShown(describe(), "permissions-title", "permissions-list perm.a", "permissions-list perm.b");

        when(user.hasPermission("perm.a")).thenReturn(true);
        assertShown(describe(), "permission-single perm.b");
        assertFalse(describe().contains("perm.a"));

        when(user.hasPermission("perm.b")).thenReturn(true);
        assertFalse(describe().contains("permission-single"));
    }

    @Test
    void testInventory() {
        InventoryRequirements requirements = new InventoryRequirements();
        requirements.setRequiredItems(List.of(new ItemStack(Material.STONE, 4), new ItemStack(Material.DIAMOND)));
        requirements.setTakeItems(true);
        type(ChallengeType.INVENTORY_TYPE, requirements);

        assertShown(describe(), "inventory.item-title", "inventory.items-value 4", "inventory.item-value", "inventory.warning");

        requirements.setTakeItems(false);
        assertFalse(describe().contains("inventory.warning"));
    }

    @Test
    void testIsland() {
        IslandRequirements requirements = new IslandRequirements();
        type(ChallengeType.ISLAND_TYPE, requirements);
        String empty = describe();
        assertFalse(empty.contains("blocks-title") || empty.contains("entities-title") || empty.contains("biomes-title"));

        requirements.setRequiredBlocks(new EnumMap<>(Map.of(Material.STONE, 6, Material.DIRT, 1)));
        requirements.setRequiredMaterialTags(new HashMap<>(Map.of(Tag.LOGS, 7, Tag.WOOL, 1)));
        requirements.setRequiredEntities(new EnumMap<>(Map.of(EntityType.COW, 8, EntityType.PIG, 1)));
        requirements.setRequiredEntityTypeTags(new HashMap<>(Map.of(Tag.ENTITY_TYPES_SKELETONS, 9, Tag.ENTITY_TYPES_RAIDERS, 1)));
        requirements.setRequiredBiomes(Set.of("minecraft:plains"));
        requirements.setSearchRadius(33);
        requirements.setRemoveBlocks(true);
        requirements.setRemoveEntities(true);

        assertShown(describe(), "island.blocks-title", "island.blocks-value 6", "island.blocks-value 7", "island.block-value",
            "island.entities-title", "island.entities-value 8", "island.blocks-value 9", "island.entity-value",
            "island.biomes-title", "island.biome-value Plains", "island.search-radius 33",
            "island.warning-block", "island.warning-entity");
    }

    @Test
    void testOther() {
        OtherRequirements requirements = new OtherRequirements();
        requirements.setRequiredExperience(11);
        requirements.setTakeExperience(true);
        requirements.setRequiredMoney(12);
        requirements.setTakeMoney(true);
        requirements.setRequiredIslandLevel(13);
        type(ChallengeType.OTHER_TYPE, requirements);

        String text = describe();
        assertShown(text, "other.experience 11", "other.experience-warning");
        // Nobody can have money or levels without the plugins
        assertFalse(text.contains("other.money") || text.contains("other.level"));

        economy();
        when(addon.isLevelProvided()).thenReturn(true);
        assertShown(describe(), "other.money 12.0", "other.money-warning", "other.level 13");
    }

    @Test
    void testStatistics() {
        StatisticRequirements requirements = new StatisticRequirements();
        type(ChallengeType.STATISTIC_TYPE, requirements);
        assertFalse(describe().contains("statistic."));

        requirements.setStatisticList(List.of(
            new StatisticRec(Statistic.JUMP, null, null, 21, true),
            new StatisticRec(Statistic.MINE_BLOCK, null, Material.STONE, 22, false),
            new StatisticRec(Statistic.CRAFT_ITEM, null, Material.STICK, 1, false),
            new StatisticRec(Statistic.KILL_ENTITY, EntityType.COW, null, 23, false),
            new StatisticRec(Statistic.KILL_ENTITY, EntityType.PIG, null, 1, false)));

        String text = describe();
        assertShown(text, "statistic.warning", " 21", " 22 ", " 23 ");
        assertEquals(2, text.split("statistic.multiple-target", -1).length - 1);
        assertEquals(2, text.split("statistic.single-target", -1).length - 1);
        assertEquals(1, text.split("statistic.warning", -1).length - 1);
    }

    @Test
    void testFirstReward() {
        challenge.setRewardText("");
        assertFalse(describe().contains(REWARDS));

        challenge.setRewardText("One two three four five six seven eight nine ten");
        challenge.setRewardItems(List.of(new ItemStack(Material.STONE, 4), new ItemStack(Material.DIAMOND)));
        challenge.setRewardExperience(31);
        challenge.setRewardMoney(32);
        challenge.setRewardCommands(List.of("say hi"));
        String text = describe();
        // Long lines are wrapped at 30 characters
        assertShown(text, "One two three four five six\n", "rewards.items-value 4", "rewards.item-value",
            "rewards.experience 31", "rewards.command say hi");
        assertFalse(text.contains("rewards.money"));

        economy();
        assertShown(describe(), "rewards.money $32.0");

        challenge.setHideRewardItems(true);
        assertFalse(describe().contains("rewards.items-value"));
    }

    @Test
    void testRepeatReward() {
        challenge.setRepeatable(true);
        challenge.setRewardText("First time");
        challenge.setRepeatRewardText("");
        completed(1);
        assertFalse(describe().contains(REWARDS));

        challenge.setRepeatRewardText("Every time");
        challenge.setRepeatItemReward(List.of(new ItemStack(Material.STONE, 4)));
        challenge.setRepeatExperienceReward(31);
        challenge.setRepeatMoneyReward(32);
        challenge.setRepeatRewardCommands(List.of("say again"));
        economy();

        String text = describe();
        assertShown(text, "Every time", "rewards.items-value 4", "rewards.experience 31", "rewards.money $32.0",
            "rewards.command say again");
        assertFalse(text.contains("First time"));
    }

    @Test
    void testCoolDown() {
        challenge.setRepeatable(true);
        assertFalse(describe().contains("cooldown."));

        challenge.setTimeout(60_000);
        assertShown(describe(), "cooldown.timeout");
        assertFalse(describe().contains("cooldown.wait-time"));

        when(manager.isBreachingTimeOut(user, world, challenge)).thenReturn(true);
        when(manager.getLastCompletionDate(user, world, challenge)).thenReturn(System.currentTimeMillis());
        assertShown(describe(), "cooldown.wait-time");
    }

    @Test
    void testTeam() {
        challenge.setTeamChallenge(true);
        challenge.setTeamPresence(1);
        assertShown(describe(), "challenge.team-required");

        Island island = mock(Island.class);
        when(island.getMemberSet()).thenReturn(ImmutableSet.of(player.getUniqueId(), UUID.randomUUID()));
        when(islands.getIsland(world, user)).thenReturn(island);
        // One of two is online, and two are needed
        assertShown(describe(), "challenge.team-requirement 1 2 2");

        challenge.setTeamPresence(0);
        assertFalse(describe().contains("team-requirement"));

        completed(1);
        challenge.setTeamPresence(1);
        challenge.setRepeatable(false);
        assertFalse(describe().contains("team-requirement"));
    }

    private ChallengeLevel level() {
        ChallengeLevel level = new ChallengeLevel();
        level.setUniqueId("bskyblock_level");
        level.setFriendlyName("Level");
        level.setUnlockMessage("You did it");
        level.setWaiverAmount(2);
        level.setRewardText("Level reward");
        level.setRewardItems(new ArrayList<>(List.of(new ItemStack(Material.STONE, 4))));
        level.setRewardExperience(41);
        level.setRewardMoney(42);
        level.setRewardCommands(List.of("say level"));
        return level;
    }

    @Test
    void testLevelForAdmins() {
        ChallengeLevel level = level();
        economy();
        when(user.getPermissionValue(anyString(), anyInt())).thenReturn(3);

        String text = String.join("\n", parent().generateLevelDescription(level));

        assertShown(text, "You did it", LEVEL + "waiver 5", "Level reward", "rewards.items-value 4",
            "rewards.experience 41", "rewards.money 42.0", "rewards.command say level");

        when(user.getPermissionValue(anyString(), anyInt())).thenReturn(-1);
        assertShown(String.join("\n", parent().generateLevelDescription(level)), LEVEL + "waiver 2");

        // There is nothing to skip to after the last level
        when(manager.isLastLevel(level, world)).thenReturn(true);
        assertFalse(String.join("\n", parent().generateLevelDescription(level)).contains("waiver"));
    }

    private String describe(ChallengeLevel level, boolean complete, boolean unlocked) {
        return String.join("\n", parent().generateLevelDescription(new LevelStatus(level, null, 6, complete, unlocked), user));
    }

    @Test
    void testLevelForPlayers() {
        ChallengeLevel level = level();
        when(manager.getLevelChallenges(level)).thenReturn(List.of(challenge, challenge("other")));
        completed(1);

        String locked = describe(level, false, false);
        assertShown(locked, LEVEL + "status.locked", LEVEL + "status.missing-challenges 6");
        assertFalse(locked.contains("You did it") || locked.contains("Level reward") || locked.contains("waiver"));

        when(user.getPermissionValue(anyString(), anyInt())).thenReturn(-1);
        assertShown(describe(level, false, true), "You did it", "Level reward", LEVEL + "waiver 2",
            LEVEL + "status.completed-challenges-of 1 2");

        String complete = describe(level, true, true);
        assertShown(complete, LEVEL + "status.completed");
        assertFalse(complete.contains("waiver"));
    }

    @Test
    void testLevelWithoutRewards() {
        ChallengeLevel level = new ChallengeLevel();
        level.setUniqueId("bskyblock_level");

        assertFalse(describe(level, false, true).contains(LEVEL + "rewards"));
    }
}
