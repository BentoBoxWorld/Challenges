package world.bentobox.challenges.panel.admin;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.atLeastOnce;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import java.util.Collections;
import java.util.EnumMap;
import java.util.EnumSet;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.Set;
import java.util.function.Function;
import java.util.function.Supplier;
import java.util.stream.Stream;

import org.bukkit.Material;
import org.bukkit.Statistic;
import org.bukkit.Tag;
import org.bukkit.World.Environment;
import org.bukkit.entity.EntityType;
import org.bukkit.event.inventory.ClickType;
import org.bukkit.inventory.ItemStack;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.Arguments;
import org.junit.jupiter.params.provider.CsvSource;
import org.junit.jupiter.params.provider.MethodSource;

import world.bentobox.challenges.database.object.Challenge;
import world.bentobox.challenges.database.object.Challenge.ChallengeType;
import world.bentobox.challenges.database.object.requirements.InventoryRequirements;
import world.bentobox.challenges.database.object.requirements.IslandRequirements;
import world.bentobox.challenges.database.object.requirements.OtherRequirements;
import world.bentobox.challenges.database.object.requirements.Requirements;
import world.bentobox.challenges.database.object.requirements.StatisticRequirements;
import world.bentobox.challenges.database.object.requirements.StatisticRequirements.StatisticRec;
import world.bentobox.challenges.panel.AbstractPanelTest;

/**
 * Tests that the buttons of {@link EditChallengePanel} change the value they belong to. The text buttons are
 * tested in {@link EditPanelsTest}.
 */
class EditChallengePanelTest extends AbstractPanelTest {

    /** The tabs */
    private static final int PROPERTIES = 2;
    private static final int REQUIREMENTS = 4;
    private static final int REWARDS = 6;

    private Challenge challenge;

    @Override
    @BeforeEach
    protected void setUp() throws Exception {
        super.setUp();
        challenge = challenge("test");
        setRequirements(ChallengeType.OTHER_TYPE, new OtherRequirements());
    }

    private void setRequirements(ChallengeType type, Requirements requirements) {
        challenge.setChallengeType(type);
        challenge.setRequirements(requirements);
    }

    private void open(int tab) {
        EditChallengePanel.open(addon, user, world, "island", "bskyblock.", challenge);
        assertTitle("edit-challenge");
        click(tab);
        assertTrue(item(tab).isGlow());
    }

    /* ---- Numbers ---- */

    private static Arguments number(int tab, int slot, String name, Function<Challenge, Object> getter, Object expected) {
        return Arguments.of(tab, slot, name, getter, expected);
    }

    static Stream<Arguments> numbers() {
        return Stream.of(
            number(PROPERTIES, 25, "order", Challenge::getOrder, 7),
            number(PROPERTIES, 37, "team_presence", Challenge::getTeamPresence, 0.07),
            number(REQUIREMENTS, 10, "required_experience",
                c -> c.<OtherRequirements>getRequirements().getRequiredExperience(), 7),
            number(REQUIREMENTS, 12, "required_money",
                c -> c.<OtherRequirements>getRequirements().getRequiredMoney(), 7.0),
            number(REQUIREMENTS, 23, "required_level",
                c -> c.<OtherRequirements>getRequirements().getRequiredIslandLevel(), 7L),
            number(REWARDS, 20, "reward_experience", Challenge::getRewardExperience, 7),
            number(REWARDS, 29, "reward_money", Challenge::getRewardMoney, 7.0),
            number(REWARDS, 37, "reward_chance", Challenge::getRewardChance, 7),
            number(REWARDS, 38, "reward_island_level", Challenge::getRewardIslandLevel, 7L),
            // Asked in seconds, stored in milliseconds
            number(REWARDS, 13, "cool_down", Challenge::getTimeout, 7000L),
            number(REWARDS, 23, "repeat_count", Challenge::getMaxTimes, 7),
            number(REWARDS, 25, "repeat_reward_experience", Challenge::getRepeatExperienceReward, 7),
            number(REWARDS, 34, "repeat_reward_money", Challenge::getRepeatMoneyReward, 7.0),
            number(REWARDS, 43, "repeat_reward_island_level", Challenge::getRepeatIslandLevel, 7L));
    }

    @ParameterizedTest(name = "{2}")
    @MethodSource("numbers")
    void testNumbers(int tab, int slot, String name, Function<Challenge, Object> getter, Object expected) {
        challenge.setRepeatable(true);
        challenge.setTeamChallenge(true);
        open(tab);
        assertEquals(BUTTON + name + ".name", item(slot).getName());
        Object before = getter.apply(challenge);
        assertNotEquals(expected, before);

        click(slot);
        assertEquals("createNumericInput", asked.getMethod().getName());
        answer(null);
        assertEquals(before, getter.apply(challenge));

        click(slot);
        answer(7);
        assertEquals(expected, getter.apply(challenge));
        // The panel is still on the same tab
        assertEquals(BUTTON + name + ".name", item(slot).getName());
        verify(manager, atLeastOnce()).saveChallenge(challenge);
    }

    @Test
    void testSearchRadiusIsLimitedByIslandDistance() {
        IslandRequirements requirements = new IslandRequirements();
        setRequirements(ChallengeType.ISLAND_TYPE, requirements);
        when(plugin.getIWM().getAddon(world)).thenReturn(Optional.empty());
        open(REQUIREMENTS);

        click(23);
        assertEquals(1, asked.<Integer>getArgument(3));
        assertEquals(100, asked.<Integer>getArgument(4));
        answer(25);
        assertEquals(25, requirements.getSearchRadius());

        click(23);
        answer(null);
        assertEquals(25, requirements.getSearchRadius());
    }

    /* ---- Toggles ---- */

    private static Arguments toggle(ChallengeType type, int tab, int slot, String name, Function<Challenge, Boolean> getter) {
        return Arguments.of(type, tab, slot, name, getter);
    }

    static Stream<Arguments> toggles() {
        ChallengeType other = ChallengeType.OTHER_TYPE;
        ChallengeType island = ChallengeType.ISLAND_TYPE;
        return Stream.of(
            toggle(other, PROPERTIES, 13, "hide_reward_items", Challenge::isHideRewardItems),
            toggle(other, PROPERTIES, 16, "deployed", Challenge::isDeployed),
            toggle(other, PROPERTIES, 31, "remove_on_complete", Challenge::isRemoveWhenCompleted),
            toggle(other, PROPERTIES, 39, "aggregate_team", Challenge::isAggregateTeam),
            toggle(other, PROPERTIES, 41, "per_member", Challenge::isPerMember),
            toggle(other, PROPERTIES, 43, "hide_if_no_team", Challenge::isHideIfNoTeam),
            toggle(other, PROPERTIES, 34, "team_challenge", Challenge::isTeamChallenge),
            toggle(other, REQUIREMENTS, 19, "remove_experience",
                c -> c.<OtherRequirements>getRequirements().isTakeExperience()),
            toggle(other, REQUIREMENTS, 21, "remove_money",
                c -> c.<OtherRequirements>getRequirements().isTakeMoney()),
            toggle(ChallengeType.INVENTORY_TYPE, REQUIREMENTS, 19, "remove_items",
                c -> c.<InventoryRequirements>getRequirements().isTakeItems()),
            toggle(island, REQUIREMENTS, 28, "remove_entities",
                c -> c.<IslandRequirements>getRequirements().isRemoveEntities()),
            toggle(island, REQUIREMENTS, 30, "remove_blocks",
                c -> c.<IslandRequirements>getRequirements().isRemoveBlocks()),
            toggle(other, REWARDS, 22, "repeatable", Challenge::isRepeatable));
    }

    @ParameterizedTest(name = "{3}")
    @MethodSource("toggles")
    void testToggles(ChallengeType type, int tab, int slot, String name, Function<Challenge, Boolean> getter) {
        setRequirements(type, switch (type) {
            case INVENTORY_TYPE -> new InventoryRequirements();
            case ISLAND_TYPE -> new IslandRequirements();
            default -> new OtherRequirements();
        });
        challenge.setTeamChallenge(true);
        open(tab);
        boolean before = getter.apply(challenge);
        assertEquals(BUTTON + name + ".name", item(slot).getName());
        assertEquals(before, item(slot).isGlow());

        click(slot);
        assertEquals(!before, getter.apply(challenge));
        assertEquals(!before, item(slot).isGlow());

        click(slot);
        assertEquals(before, getter.apply(challenge));
    }

    @Test
    void testAggregateAndPerMemberExcludeEachOther() {
        challenge.setTeamChallenge(true);
        open(PROPERTIES);

        click(39);
        click(41);
        assertTrue(challenge.isPerMember());
        assertFalse(challenge.isAggregateTeam());

        click(39);
        assertTrue(challenge.isAggregateTeam());
        assertFalse(challenge.isPerMember());
    }

    @Test
    void testTeamButtonsNeedTeamChallenge() {
        open(PROPERTIES);

        for (int slot : new int[] {37, 39, 41, 43}) {
            assertFalse(hasButton(slot));
        }
    }

    /**
     * A challenge that misses something cannot be deployed.
     */
    @ParameterizedTest
    @CsvSource({"13", "16"})
    void testInvalidChallengeIsNotDeployed(int slot) {
        challenge.setRewardItems(Collections.singletonList(null));
        open(PROPERTIES);

        click(slot);

        assertFalse(challenge.isDeployed());
        assertFalse(challenge.isHideRewardItems());
        verify(user).getTranslation(eq(world), eq("challenges.conversations.invalid-challenge"),
            eq("[challenge]"), eq("Name of test"));
    }

    /* ---- Icon and environment ---- */

    @Test
    void testIcon() {
        open(PROPERTIES);
        clickOwnItem(new ItemStack(Material.DIAMOND));
        assertEquals(Material.EMERALD, challenge.getIcon().getType());

        click(19);
        assertTrue(item(19).isGlow());
        clickOwnItem(null);
        clickOwnItem(new ItemStack(Material.AIR));
        clickInventory(new ItemStack(Material.DIRT), 44);
        assertEquals(Material.EMERALD, challenge.getIcon().getType());

        clickOwnItem(new ItemStack(Material.DIAMOND));
        assertEquals(Material.DIAMOND, challenge.getIcon().getType());
        assertFalse(item(19).isGlow());
    }

    @Test
    void testEnvironment() {
        challenge.setEnvironment(EnumSet.of(Environment.NETHER));
        open(PROPERTIES);
        assertTrue(description(28).contains("environment.enabled"));
        assertTrue(description(28).contains("environment.disabled"));

        click(28);
        assertTitle("environment-selector");
        click(slotOf("the_end"));
        click(slotOf("accept_selected"));

        assertTitle("edit-challenge");
        assertEquals(Set.of(Environment.NETHER, Environment.THE_END), challenge.getEnvironment());

        click(28);
        click(slotOf("cancel"));
        assertEquals(Set.of(Environment.NETHER, Environment.THE_END), challenge.getEnvironment());
    }

    /* ---- Items ---- */

    @Test
    void testRequiredItems() {
        InventoryRequirements requirements = new InventoryRequirements();
        setRequirements(ChallengeType.INVENTORY_TYPE, requirements);
        open(REQUIREMENTS);
        assertTrue(description(10).contains("required_items.none"));
        assertFalse(hasButton(12));

        checkItems(10, requirements::getRequiredItems);

        // Now there are items whose data can be ignored
        assertTrue(hasButton(12));
        assertFalse(hasButton(21));
    }

    @Test
    void testRewardItems() {
        open(REWARDS);
        assertTrue(description(11).contains("reward_items.none"));
        assertFalse(hasButton(31));

        checkItems(11, challenge::getRewardItems);

        assertTrue(hasButton(31));
        assertFalse(hasButton(32));
    }

    @Test
    void testRepeatRewardItems() {
        challenge.setRepeatable(true);
        open(REWARDS);
        assertTrue(description(16).contains("repeat_reward_items.none"));

        checkItems(16, challenge::getRepeatItemReward);

        assertTrue(hasButton(31));
    }

    private void checkItems(int slot, Supplier<List<ItemStack>> getter) {
        click(slot);
        assertTitle("item-selector");
        openPanel().getInventory().setItem(9, new ItemStack(Material.STONE, 3));
        openPanel().getInventory().setItem(20, new ItemStack(Material.DIRT, 5));
        click(0);

        assertTitle("edit-challenge");
        List<ItemStack> expected = List.of(new ItemStack(Material.STONE, 3), new ItemStack(Material.DIRT, 5));
        assertEquals(expected, getter.get());
        assertTrue(description(slot).contains(".list 3 "));
        assertTrue(description(slot).contains(".list 5 "));

        // Cancel
        click(slot);
        openPanel().getInventory().setItem(9, null);
        click(8);
        assertEquals(expected, getter.get());
    }

    /**
     * Ignored meta data: only the types of the items can be picked, and those that are ignored can be removed.
     */
    private void checkIgnoredMeta(int add, int remove, Supplier<Set<Material>> getter) {
        click(add);
        assertTitle("block-selector");
        click(slotOf("diamond_sword"));
        click(slotOf("cancel"));
        assertEquals(Set.of(), getter.get());

        click(add);
        click(slotOf("diamond_sword"));
        click(slotOf("accept_selected"));
        assertEquals(Set.of(Material.DIAMOND_SWORD), getter.get());
        assertTrue(description(add).contains("add_ignored_meta.list"));

        // Only the other type is left
        click(add);
        click(slotOf("iron_sword"));
        click(slotOf("accept_selected"));
        assertEquals(Set.of(Material.DIAMOND_SWORD, Material.IRON_SWORD), getter.get());

        // Nothing is left to add, so no panel opens
        click(add);
        assertTitle("edit-challenge");

        click(remove);
        assertTitle("block-selector");
        click(slotOf("cancel"));
        assertEquals(2, getter.get().size());

        click(remove);
        click(slotOf("iron_sword"));
        click(slotOf("accept_selected"));
        assertEquals(Set.of(Material.DIAMOND_SWORD), getter.get());
    }

    @Test
    void testIgnoredMetaOfRequiredItems() {
        InventoryRequirements requirements = new InventoryRequirements();
        requirements.setRequiredItems(items(Material.DIAMOND_SWORD, Material.IRON_SWORD));
        setRequirements(ChallengeType.INVENTORY_TYPE, requirements);
        open(REQUIREMENTS);

        checkIgnoredMeta(12, 21, requirements::getIgnoreMetaData);

        // The values can be gone by the time that the button is clicked
        requirements.setRequiredItems(items());
        click(12);
        requirements.setIgnoreMetaData(new HashSet<>());
        click(21);
        assertTitle("edit-challenge");
    }

    @Test
    void testIgnoredMetaOfRewardItems() {
        challenge.setRewardItems(items(Material.DIAMOND_SWORD));
        challenge.setRepeatItemReward(items(Material.IRON_SWORD));
        open(REWARDS);

        checkIgnoredMeta(31, 32, challenge::getIgnoreRewardMetaData);

        challenge.setRewardItems(items());
        challenge.setRepeatItemReward(items());
        click(31);
        challenge.setIgnoreRewardMetaData(new HashSet<>());
        click(32);
        assertTitle("edit-challenge");
    }

    /* ---- Requirements with their own panel ---- */

    @ParameterizedTest(name = "{1}")
    @CsvSource({
        "19, required_entities, manage-entities",
        "20, required_entitytags, manage-entity-groups",
        "21, required_blocks, manage-blocks",
        "22, required_materialtags, manage-block-groups"})
    void testIslandRequirementPanels(int slot, String name, String title) {
        IslandRequirements requirements = new IslandRequirements();
        setRequirements(ChallengeType.ISLAND_TYPE, requirements);
        open(REQUIREMENTS);
        assertTrue(description(slot).contains(name + ".none"));

        requirements.setRequiredEntities(new EnumMap<>(Map.of(EntityType.COW, 2)));
        requirements.setRequiredBlocks(new EnumMap<>(Map.of(Material.STONE, 2)));
        requirements.setRequiredEntityTypeTags(new HashMap<>(Map.of(Tag.ENTITY_TYPES_SKELETONS, 2)));
        requirements.setRequiredMaterialTags(new HashMap<>(Map.of(Tag.LOGS, 2)));
        open(REQUIREMENTS);
        assertTrue(description(slot).contains(name + ".list"));

        click(slot);
        assertEquals(TITLE + title, openPanel().getName());
        // And back
        click(44);
        assertTitle("edit-challenge");
    }

    @Test
    void testBiomes() {
        IslandRequirements requirements = new IslandRequirements();
        setRequirements(ChallengeType.ISLAND_TYPE, requirements);
        open(REQUIREMENTS);
        assertTrue(description(24).contains("required_biomes.none"));

        click(24);
        assertTitle("biome-selector");
        click(10);
        click(slotOf("accept_selected"));
        assertEquals(1, requirements.getRequiredBiomes().size());
        assertTrue(description(24).contains("required_biomes.list"));

        click(24);
        click(slotOf("cancel"));
        assertEquals(1, requirements.getRequiredBiomes().size());

        click(24, ClickType.RIGHT);
        assertEquals(Set.of(), requirements.getRequiredBiomes());
    }

    @Test
    void testStatistics() {
        StatisticRequirements requirements = new StatisticRequirements();
        setRequirements(ChallengeType.STATISTIC_TYPE, requirements);
        open(REQUIREMENTS);
        assertTrue(description(10).contains("required_statistics.none"));

        requirements.setStatisticList(List.of(new StatisticRec(Statistic.JUMP, null, null, 5, false)));
        open(REQUIREMENTS);
        assertTrue(description(10).contains("required_statistics.list"));

        click(10);
        assertTitle("manage-statistics");
    }

    @Test
    void testAdvancements() {
        open(REQUIREMENTS);

        click(16);

        assertTitle("manage-advancements");
    }
}
