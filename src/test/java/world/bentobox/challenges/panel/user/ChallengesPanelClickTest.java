package world.bentobox.challenges.panel.user;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyInt;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.times;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import java.util.ArrayList;
import java.util.List;
import java.util.UUID;
import java.util.stream.IntStream;

import org.bukkit.Material;
import org.bukkit.event.inventory.ClickType;
import org.bukkit.inventory.ItemStack;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.mockito.MockedStatic;
import org.mockito.Mockito;

import com.google.common.collect.ImmutableSet;

import world.bentobox.bentobox.database.objects.Island;
import world.bentobox.challenges.config.SettingsUtils.VisibilityMode;
import world.bentobox.challenges.database.object.Challenge;
import world.bentobox.challenges.database.object.ChallengeLevel;
import world.bentobox.challenges.panel.AbstractPanelTest;
import world.bentobox.challenges.tasks.TryToComplete;
import world.bentobox.challenges.utils.LevelStatus;

/**
 * Tests what players see and click in the {@link ChallengesPanel}, with the layout that is shipped with the addon.
 */
class ChallengesPanelClickTest extends AbstractPanelTest {

    private static final int FIRST_CHALLENGE = 10;
    private static final int PREVIOUS_CHALLENGES = 18;
    private static final int NEXT_CHALLENGES = 26;
    // The rows below move up if there are few challenges, so these buttons are found by their name
    private static final String TOGGLE_UNDEPLOYED = "toggle-undeployed";
    private static final String FREE_CHALLENGES = "free-challenges";

    private MockedStatic<TryToComplete> completions;
    private List<Challenge> free;
    private List<LevelStatus> levels;
    private Challenge challenge;

    @Override
    @BeforeEach
    protected void setUp() {
        super.setUp();
        completions = Mockito.mockStatic(TryToComplete.class);
        challenge = challenge("free");
        challenge.setRepeatable(true);
        free = new ArrayList<>(List.of(challenge));
        levels = new ArrayList<>();
        when(manager.hasAnyChallengeData(world)).thenReturn(true);
        when(manager.getFreeChallenges(world)).thenAnswer(inv -> new ArrayList<>(free));
        when(manager.getAllChallengeLevelStatus(user, world)).thenAnswer(inv -> new ArrayList<>(levels));
        settings.setSelectedLevelIcon(null);
        settings.setCompletedLevelIcon(null);
    }

    @Override
    @AfterEach
    protected void tearDown() throws Exception {
        completions.closeOnDemand();
        super.tearDown();
    }

    private void open() {
        ChallengesPanel.open(addon, world, user, "island", "bskyblock.");
        assertTitle("player-gui");
    }

    private LevelStatus level(String id, boolean unlocked, Challenge... challenges) {
        ChallengeLevel level = new ChallengeLevel();
        level.setUniqueId("bskyblock_" + id);
        level.setFriendlyName("Level " + id);
        level.setIcon(new ItemStack(Material.BOOK));
        level.setLockedIcon(new ItemStack(Material.IRON_BARS));
        when(manager.getLevelChallenges(level, true)).thenAnswer(inv -> new ArrayList<>(List.of(challenges)));
        when(manager.getLevelChallenges(level)).thenReturn(List.of(challenges));
        return new LevelStatus(level, null, 2, false, unlocked);
    }

    private void completes(int times, boolean result) {
        completions.when(() -> TryToComplete.complete(addon, user, challenge, world, "island", "bskyblock.", times))
            .thenReturn(result);
    }

    private void verifyCompleted(int times, int calls) {
        completions.verify(() -> TryToComplete.complete(addon, user, challenge, world, "island", "bskyblock.", times),
            times(calls));
    }

    private void verifyNothingCompleted() {
        completions.verify(() -> TryToComplete.complete(any(), any(), any(), any(), anyString(), anyString(), anyInt()),
            never());
    }

    private void complete(Challenge done, long times) {
        when(manager.isChallengeComplete(user, world, done)).thenReturn(true);
        when(manager.isChallengeComplete(player.getUniqueId(), world, done)).thenReturn(true);
        when(manager.getChallengeTimes(user, world, done)).thenReturn(times);
    }

    private void team(int size) {
        Island island = mock(Island.class);
        ImmutableSet.Builder<UUID> members = ImmutableSet.builder();
        members.add(player.getUniqueId());
        IntStream.range(1, size).forEach(i -> members.add(UUID.randomUUID()));
        when(island.getMemberSet()).thenReturn(members.build());
        when(islands.getIsland(world, user)).thenReturn(island);
    }

    @Test
    void testNoChallenges() {
        when(manager.hasAnyChallengeData(world)).thenReturn(false);

        ChallengesPanel.open(addon, world, user, "island", "bskyblock.");

        assertNothingOpened();
        verify(addon).logError("There are no challenges set up!");
        verify(user).getTranslation(world, "challenges.errors.no-challenges");
    }

    @Test
    void testLeftClickCompletes() {
        completes(1, true);
        open();
        assertEquals("Name of free", item(FIRST_CHALLENGE).getName());
        assertTrue(description(FIRST_CHALLENGE).contains("tips.click-to-complete"));
        assertTrue(description(FIRST_CHALLENGE).contains("tips.right-click-multiple-open"));

        challenge.setFriendlyName("New name");
        click(FIRST_CHALLENGE);

        verifyCompleted(1, 1);
        // Only the button is refreshed
        assertTrue(openPanel().getInventory().getItem(FIRST_CHALLENGE).getItemMeta().getDisplayName().contains("New name"));
        assertEquals("Name of free", item(FIRST_CHALLENGE).getName());
    }

    @Test
    void testShiftClickCompletesAll() {
        open();

        click(FIRST_CHALLENGE, ClickType.SHIFT_LEFT);

        verifyCompleted(Integer.MAX_VALUE, 1);
        click(FIRST_CHALLENGE, ClickType.MIDDLE);
        verifyCompleted(1, 0);
    }

    @Test
    void testRightClickAsksHowOften() {
        open();

        click(FIRST_CHALLENGE, ClickType.RIGHT);
        assertTitle("multiple-gui");
        click(4);
        click(2);

        verifyCompleted(6, 1);
        assertTitle("player-gui");
    }

    @Test
    void testNotRepeatableOnlyOffersComplete() {
        challenge.setRepeatable(false);
        open();
        assertTrue(description(FIRST_CHALLENGE).contains("tips.click-to-complete"));
        assertFalse(description(FIRST_CHALLENGE).contains("tips.right-click-multiple-open"));

        click(FIRST_CHALLENGE, ClickType.RIGHT);
        click(FIRST_CHALLENGE, ClickType.SHIFT_LEFT);
        assertTitle("player-gui");
        verifyNothingCompleted();
    }

    /**
     * The challenge can be changed by an admin while a player looks at it.
     */
    @Test
    void testChallengeBecomesNotRepeatable() {
        open();
        challenge.setRepeatable(false);

        click(FIRST_CHALLENGE, ClickType.RIGHT);
        click(FIRST_CHALLENGE, ClickType.SHIFT_LEFT);

        assertTitle("player-gui");
        verifyNothingCompleted();
    }

    @Test
    void testFailedChallengeWithTimeoutIsRefreshed() {
        challenge.setTimeout(5000);
        open();

        challenge.setFriendlyName("New name");
        click(FIRST_CHALLENGE);

        assertTrue(openPanel().getInventory().getItem(FIRST_CHALLENGE).getItemMeta().getDisplayName().contains("New name"));
    }

    @Test
    void testCompletedChallengesCannotBeClicked() {
        settings.setAddCompletedGlow(true);
        Challenge done = challenge("done");
        Challenge maxed = challenge("maxed");
        maxed.setRepeatable(true);
        maxed.setMaxTimes(3);
        Challenge twoOfThree = challenge("two");
        twoOfThree.setRepeatable(true);
        twoOfThree.setMaxTimes(3);
        Challenge unlimited = challenge("unlimited");
        unlimited.setRepeatable(true);
        unlimited.setMaxTimes(0);
        done.setRemoveWhenCompleted(false);
        settings.setRemoveCompleteOneTimeChallenges(false);
        complete(done, 1);
        complete(maxed, 3);
        complete(twoOfThree, 2);
        complete(unlimited, 20);
        free = List.of(done, maxed, twoOfThree, unlimited);
        open();

        String tip = "tips.click-to-complete";
        assertFalse(description(10).contains(tip));
        assertFalse(description(11).contains(tip));
        assertTrue(description(12).contains(tip));
        assertTrue(description(13).contains(tip));
        assertTrue(item(10).isGlow());

        click(10);
        click(11);
        verifyNothingCompleted();

        settings.setAddCompletedGlow(false);
        open();
        assertFalse(item(10).isGlow());
    }

    @Test
    void testTeamChallenge() {
        challenge.setTeamChallenge(true);
        open();
        assertTrue(description(FIRST_CHALLENGE).contains("challenge.team-required"));
        click(FIRST_CHALLENGE);
        verifyNothingCompleted();

        team(1);
        open();
        click(FIRST_CHALLENGE);
        verifyNothingCompleted();

        team(3);
        open();
        click(FIRST_CHALLENGE);
        verifyCompleted(1, 1);
    }

    @Test
    void testTeamChallengesCanBeHidden() {
        Challenge team = challenge("team");
        team.setTeamChallenge(true);
        team.setHideIfNoTeam(true);
        levels.add(level("one", true, team));
        free = List.of(team, challenge);
        open();
        // The level is open
        assertFalse(hasButton(FIRST_CHALLENGE));
        click(slotOf(FREE_CHALLENGES));
        assertEquals("Name of free", item(FIRST_CHALLENGE).getName());

        team(2);
        open();
        assertEquals("Name of team", item(FIRST_CHALLENGE).getName());
        click(slotOf(FREE_CHALLENGES));
        assertEquals("Name of team", item(FIRST_CHALLENGE).getName());

        when(addon.getIslands()).thenReturn(null);
        open();
        assertFalse(hasButton(FIRST_CHALLENGE));
    }

    @Test
    void testCompletedChallengesAreRemovedFromLevel() {
        Challenge done = challenge("done");
        Challenge kept = challenge("kept");
        kept.setRemoveWhenCompleted(false);
        done.setRemoveWhenCompleted(true);
        complete(done, 1);
        complete(kept, 1);
        settings.setRemoveCompleteOneTimeChallenges(false);
        levels.add(level("one", true, done, kept, challenge));
        open();
        assertEquals("Name of kept", item(10).getName());
        assertEquals("Name of free", item(11).getName());

        settings.setRemoveCompleteOneTimeChallenges(true);
        open();
        assertEquals("Name of free", item(10).getName());
        assertFalse(hasButton(11));
    }

    @Test
    void testUndeployedChallenges() {
        Challenge draft = challenge("draft");
        draft.setDeployed(false);
        levels.add(level("one", true, draft, challenge));
        free = List.of(draft, challenge);
        settings.setVisibilityMode(VisibilityMode.VISIBLE);
        open();
        assertEquals("Name of draft", item(FIRST_CHALLENGE).getName());
        assertFalse(hasButton(TOGGLE_UNDEPLOYED));

        settings.setVisibilityMode(VisibilityMode.HIDDEN);
        open();
        assertEquals("Name of free", item(FIRST_CHALLENGE).getName());
        assertFalse(hasButton(TOGGLE_UNDEPLOYED));

        settings.setVisibilityMode(VisibilityMode.TOGGLEABLE);
        open();
        assertEquals("Name of draft", item(FIRST_CHALLENGE).getName());
        assertTrue(description(slotOf(TOGGLE_UNDEPLOYED)).contains("toggle-undeployed.shown"));
        assertTrue(description(slotOf(TOGGLE_UNDEPLOYED)).contains("click-to-toggle"));
        click(slotOf(TOGGLE_UNDEPLOYED));
        assertEquals("Name of free", item(FIRST_CHALLENGE).getName());
        assertTrue(description(slotOf(TOGGLE_UNDEPLOYED)).contains("toggle-undeployed.hidden"));
        click(slotOf(FREE_CHALLENGES));
        assertEquals("Name of free", item(FIRST_CHALLENGE).getName());
        click(slotOf(TOGGLE_UNDEPLOYED));
        assertEquals("Name of draft", item(FIRST_CHALLENGE).getName());
    }

    @Test
    void testChallengePages() {
        free = IntStream.rangeClosed(1, 30).mapToObj(i -> challenge("c" + i)).toList();
        open();
        assertFalse(hasButton(PREVIOUS_CHALLENGES));
        assertEquals("Name of c14", item(25).getName());
        assertEquals(2, item(NEXT_CHALLENGES).getItem().getAmount());
        assertTrue(description(NEXT_CHALLENGES).contains("click-to-next"));

        click(NEXT_CHALLENGES);
        assertEquals("Name of c15", item(FIRST_CHALLENGE).getName());
        click(NEXT_CHALLENGES);
        assertEquals("Name of c29", item(FIRST_CHALLENGE).getName());
        assertEquals("Name of c30", item(11).getName());
        assertFalse(hasButton(12));
        assertFalse(hasButton(NEXT_CHALLENGES));
        assertTrue(description(PREVIOUS_CHALLENGES).contains("previous.description 2"));
        assertTrue(description(PREVIOUS_CHALLENGES).contains("click-to-previous"));

        click(PREVIOUS_CHALLENGES);
        assertEquals("Name of c15", item(FIRST_CHALLENGE).getName());
    }

    @Test
    void testLevelPages() {
        for (int i = 1; i <= 8; i++) {
            levels.add(level("l" + i, true));
        }
        open();
        assertTrue(hasButton("Level l7"));
        assertFalse(hasButton("Level l8"));
        assertFalse(hasButton("previous"));

        click(slotOf("next"));
        assertTrue(hasButton("Level l8"));
        assertFalse(hasButton("Level l7"));
        assertFalse(hasButton("next"));

        click(slotOf("previous"));
        assertTrue(hasButton("Level l1"));
        assertFalse(hasButton("Level l8"));
    }

    @Test
    void testSelectLevel() {
        levels.add(level("one", true, challenge("in_one")));
        levels.add(level("two", true, challenge("in_two")));
        levels.add(level("three", false, challenge("in_three")));
        open();
        // The last level that is unlocked is selected
        assertEquals("Name of in_two", item(FIRST_CHALLENGE).getName());
        assertTrue(item(slotOf("Level two")).isGlow());
        assertFalse(item(slotOf("Level one")).isGlow());
        assertTrue(description(slotOf("Level one")).contains("tips.click-to-select"));
        assertFalse(description(slotOf("Level two")).contains("tips.click-to-select"));
        assertFalse(description(slotOf("Level three")).contains("tips.click-to-select"));
        assertEquals(Material.BOOK, item(slotOf("Level one")).getItem().getType());
        assertEquals(Material.IRON_BARS, item(slotOf("Level three")).getItem().getType());

        click(slotOf("Level one"));
        assertEquals("Name of in_one", item(FIRST_CHALLENGE).getName());

        click(slotOf("Level three"));
        assertEquals("Name of in_one", item(FIRST_CHALLENGE).getName());

        assertTrue(description(slotOf(FREE_CHALLENGES)).contains("tips.click-to-select"));
        click(slotOf(FREE_CHALLENGES));
        assertEquals("Name of free", item(FIRST_CHALLENGE).getName());
        assertFalse(description(slotOf(FREE_CHALLENGES)).contains("tips.click-to-select"));
        click(slotOf(FREE_CHALLENGES));
        assertEquals("Name of free", item(FIRST_CHALLENGE).getName());
    }

    @Test
    void testNothingFreeHidesButton() {
        free = List.of();
        levels.add(level("one", true));
        open();

        assertFalse(hasButton(FREE_CHALLENGES));
        assertFalse(hasButton(FIRST_CHALLENGE));
    }

    @Test
    void testLevelIcons() {
        LevelStatus done = level("done", true);
        LevelStatus selected = level("selected", true);
        LevelStatus locked = level("locked", false);
        locked.getLevel().setLockedIcon(null);
        levels.addAll(List.of(done, selected, locked));
        when(manager.isLevelCompleted(user, world, done.getLevel())).thenReturn(true);
        settings.setLockedLevelIcon(new ItemStack(Material.BEDROCK));
        settings.setAddCompletedLevelGlow(true);
        open();
        assertTrue(item(slotOf("Level done")).isGlow());
        assertEquals(Material.BOOK, item(slotOf("Level done")).getItem().getType());
        assertEquals(Material.BEDROCK, item(slotOf("Level locked")).getItem().getType());

        settings.setAddCompletedLevelGlow(false);
        settings.setCompletedLevelIcon(new ItemStack(Material.EMERALD_BLOCK));
        settings.setSelectedLevelIcon(new ItemStack(Material.LIME_DYE));
        open();
        assertFalse(item(slotOf("Level done")).isGlow());
        assertEquals(Material.EMERALD_BLOCK, item(slotOf("Level done")).getItem().getType());
        assertEquals(Material.LIME_DYE, item(slotOf("Level selected")).getItem().getType());
    }

    /**
     * Completing the last challenge of a level shows the next one right away, see issue #187.
     */
    @Test
    void testCompletingUnlocksLevel() {
        completes(1, true);
        LevelStatus one = level("one", true, challenge);
        LevelStatus two = level("two", false);
        levels.addAll(List.of(one, two));
        open();
        assertEquals(Material.IRON_BARS, item(slotOf("Level two")).getItem().getType());

        // Nothing was unlocked yet
        click(FIRST_CHALLENGE);
        assertEquals(Material.IRON_BARS, item(slotOf("Level two")).getItem().getType());

        levels.set(1, new LevelStatus(two.getLevel(), null, 0, false, true));
        click(FIRST_CHALLENGE);
        assertEquals(Material.BOOK, item(slotOf("Level two")).getItem().getType());
    }
}
