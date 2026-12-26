package world.bentobox.challenges.panel.admin;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.atLeastOnce;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Set;
import java.util.function.Function;
import java.util.stream.Stream;

import org.bukkit.Material;
import org.bukkit.inventory.ItemStack;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.Arguments;
import org.junit.jupiter.params.provider.CsvSource;
import org.junit.jupiter.params.provider.MethodSource;

import world.bentobox.challenges.database.object.Challenge;
import world.bentobox.challenges.database.object.ChallengeLevel;
import world.bentobox.challenges.panel.AbstractPanelTest;

/**
 * Tests that the buttons of {@link EditLevelPanel} change the value they belong to. The text buttons are
 * tested in {@link EditPanelsTest}.
 */
class EditLevelPanelTest extends AbstractPanelTest {

    /** The tabs */
    private static final int PROPERTIES = 2;
    private static final int REWARDS = 4;
    private static final int CHALLENGES = 6;

    private ChallengeLevel level;

    @Override
    @BeforeEach
    protected void setUp() throws Exception {
        super.setUp();
        level = new ChallengeLevel();
        level.setUniqueId("bskyblock_level");
        level.setFriendlyName("Level name");
    }

    private void open(int tab) {
        EditLevelPanel.open(addon, user, world, "island", "bskyblock.", level);
        assertTitle("edit-level");
        click(tab);
        assertTrue(item(tab).isGlow());
    }

    private static Arguments number(int tab, int slot, String name, Function<ChallengeLevel, Object> getter, Object expected) {
        return Arguments.of(tab, slot, name, getter, expected);
    }

    static Stream<Arguments> numbers() {
        return Stream.of(
            number(PROPERTIES, 25, "order", ChallengeLevel::getOrder, 7),
            number(PROPERTIES, 31, "waiver_amount", ChallengeLevel::getWaiverAmount, 7),
            number(REWARDS, 22, "reward_experience", ChallengeLevel::getRewardExperience, 7),
            number(REWARDS, 31, "reward_money", ChallengeLevel::getRewardMoney, 7.0),
            number(REWARDS, 40, "reward_island_level", ChallengeLevel::getRewardIslandLevel, 7L));
    }

    @ParameterizedTest(name = "{2}")
    @MethodSource("numbers")
    void testNumbers(int tab, int slot, String name, Function<ChallengeLevel, Object> getter, Object expected) {
        open(tab);
        assertEquals(BUTTON + name + ".name", item(slot).getName());
        Object before = getter.apply(level);
        assertNotEquals(expected, before);

        click(slot);
        answer(null);
        assertEquals(before, getter.apply(level));

        click(slot);
        answer(7);
        assertEquals(expected, getter.apply(level));
        assertTrue(description(slot).contains("7"));
        verify(manager, atLeastOnce()).saveLevel(level);
    }

    @ParameterizedTest
    @CsvSource({"19, false", "28, true"})
    void testIcons(int slot, boolean locked) {
        level.setIcon(new ItemStack(Material.BOOK));
        level.setLockedIcon(new ItemStack(Material.BOOK));
        open(PROPERTIES);
        clickOwnItem(new ItemStack(Material.DIAMOND));
        click(slot);
        assertTrue(item(slot).isGlow());
        clickOwnItem(null);
        clickOwnItem(new ItemStack(Material.AIR));
        clickInventory(new ItemStack(Material.DIRT), 44);
        assertEquals(Material.BOOK, level.getIcon().getType());
        assertEquals(Material.BOOK, level.getLockedIcon().getType());

        clickOwnItem(new ItemStack(Material.DIAMOND));

        assertEquals(locked ? Material.BOOK : Material.DIAMOND, level.getIcon().getType());
        assertEquals(locked ? Material.DIAMOND : Material.BOOK, level.getLockedIcon().getType());
        assertFalse(item(slot).isGlow());
    }

    @Test
    void testRewardItems() {
        open(REWARDS);
        assertTrue(description(13).contains("reward_items.none"));
        assertFalse(hasButton(33));

        click(13);
        assertTitle("item-selector");
        openPanel().getInventory().setItem(9, new ItemStack(Material.STONE, 3));
        click(0);

        assertEquals(List.of(new ItemStack(Material.STONE, 3)), level.getRewardItems());
        assertTrue(description(13).contains("reward_items.list 3"));
        assertTrue(hasButton(33));

        click(13);
        openPanel().getInventory().setItem(9, null);
        click(8);
        assertEquals(1, level.getRewardItems().size());
    }

    @Test
    void testIgnoredMeta() {
        level.setRewardItems(items(Material.DIAMOND_SWORD));
        open(REWARDS);
        assertFalse(hasButton(34));
        click(33);
        assertTitle("block-selector");
        click(slotOf("cancel"));
        assertEquals(Set.of(), level.getIgnoreRewardMetaData());

        click(33);
        click(slotOf("diamond_sword"));
        click(slotOf("accept_selected"));
        assertEquals(Set.of(Material.DIAMOND_SWORD), level.getIgnoreRewardMetaData());

        // Nothing is left to add, so no panel opens
        click(33);
        assertTitle("edit-level");

        click(34);
        click(slotOf("cancel"));
        assertEquals(1, level.getIgnoreRewardMetaData().size());

        click(34);
        click(slotOf("diamond_sword"));
        click(slotOf("accept_selected"));
        assertEquals(Set.of(), level.getIgnoreRewardMetaData());

        // The items can be gone by the time that the button is clicked
        level.setRewardItems(new ArrayList<>());
        click(33);
        assertTitle("edit-level");
        level.setIgnoreRewardMetaData(new HashSet<>());
    }

    @Test
    void testAddAndRemoveChallenges() {
        Challenge inLevel = challenge("in_level");
        Challenge other = challenge("other");
        when(manager.getLevelChallenges(level, true)).thenAnswer(inv -> new ArrayList<>(List.of(inLevel)));
        when(manager.getAllChallenges(world)).thenAnswer(inv -> new ArrayList<>(List.of(inLevel, other)));
        open(CHALLENGES);
        assertEquals("Name of in_level", item(10).getName());

        // Only challenges that are not in the level can be added
        click(39);
        assertTitle("challenge-selector");
        assertEquals("Name of other", item(10).getName());
        assertFalse(hasButton(11));
        click(10);
        click(5);
        verify(manager, never()).addChallengeToLevel(any(), any());

        click(39);
        click(10);
        click(3);
        verify(manager).addChallengeToLevel(other, level);
        assertTitle("edit-level");

        click(41);
        assertEquals("Name of in_level", item(10).getName());
        assertFalse(hasButton(11));
        click(5);
        verify(manager, never()).removeChallengeFromLevel(any(), any());

        click(41);
        click(10);
        click(3);
        verify(manager).removeChallengeFromLevel(inLevel, level);
    }

    @Test
    void testOpenChallenge() {
        when(manager.getLevelChallenges(level, true)).thenReturn(List.of(challenge("in_level")));
        EditLevelPanel.open(parent(), level);
        click(CHALLENGES);

        click(10);
        assertTitle("edit-challenge");

        click(44);
        assertTitle("edit-level");
        click(PROPERTIES);
        assertTrue(item(PROPERTIES).isGlow());
    }
}
