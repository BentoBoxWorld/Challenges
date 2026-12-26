package world.bentobox.challenges.panel.admin;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.times;
import static org.mockito.Mockito.verify;

import java.util.function.Function;
import java.util.stream.Stream;

import org.bukkit.Material;
import org.bukkit.event.inventory.ClickType;
import org.bukkit.inventory.ItemStack;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.Arguments;
import org.junit.jupiter.params.provider.MethodSource;

import world.bentobox.challenges.config.Settings;
import world.bentobox.challenges.config.SettingsUtils.GuiMode;
import world.bentobox.challenges.config.SettingsUtils.VisibilityMode;
import world.bentobox.challenges.panel.AbstractPanelTest;

/**
 * Tests that the buttons of {@link EditSettingsPanel} change and save the setting they belong to.
 */
class EditSettingsPanelTest extends AbstractPanelTest {

    @Override
    @BeforeEach
    protected void setUp() throws Exception {
        super.setUp();
        settings.setShowCompletionTitle(true);
        settings.setStoreHistory(true);
        settings.setUseCommonGUI(true);
        EditSettingsPanel.open(addon, world, user, "island", "bskyblock.");
        assertTitle("settings");
    }

    private static Arguments toggle(int slot, String name, Function<Settings, Boolean> getter) {
        return Arguments.of(slot, name, getter);
    }

    static Stream<Arguments> toggles() {
        return Stream.of(
            toggle(10, "show_title", Settings::isShowCompletionTitle),
            toggle(28, "broadcast", Settings::isBroadcastMessages),
            toggle(11, "glow_completed", Settings::isAddCompletedGlow),
            toggle(12, "glow_completed_levels", Settings::isAddCompletedLevelGlow),
            toggle(20, "remove_completed", Settings::isRemoveCompleteOneTimeChallenges),
            toggle(30, "include_undeployed", Settings::isIncludeUndeployed),
            toggle(32, "open_anywhere", Settings::isOpenAnywhere),
            toggle(24, "store_history", Settings::isStoreHistory),
            toggle(25, "reset_on_new", Settings::isResetChallenges),
            toggle(34, "data_per_island", Settings::isStoreAsIslandData));
    }

    @ParameterizedTest(name = "{1}")
    @MethodSource("toggles")
    void testToggles(int slot, String name, Function<Settings, Boolean> getter) {
        boolean before = getter.apply(settings);
        ItemStack icon = openPanel().getInventory().getItem(slot);
        assertEquals(BUTTON + name + ".name", item(slot).getName());
        assertEquals(before, item(slot).isGlow());

        click(slot);

        assertEquals(!before, getter.apply(settings));
        // The icon shows the new value
        assertNotEquals(icon, openPanel().getInventory().getItem(slot));

        click(slot);

        assertEquals(before, getter.apply(settings));
        verify(addon, times(2)).saveSettings();
    }

    @Test
    void testButtonsThatDependOnOthers() {
        assertTrue(hasButton(19));
        assertTrue(hasButton(31));
        assertTrue(hasButton(33));

        settings.setShowCompletionTitle(false);
        settings.setStoreHistory(false);
        settings.setUseCommonGUI(false);
        EditSettingsPanel.open(parent());

        assertFalse(hasButton(19));
        assertFalse(hasButton(31));
        assertFalse(hasButton(33));
    }

    @Test
    void testGamemodeGuiRebuildsPanel() {
        click(22);

        assertFalse(settings.isUseCommonGUI());
        assertFalse(hasButton(31));
        verify(addon).saveSettings();
    }

    @Test
    void testActiveWorldList() {
        settings.setUserGuiMode(GuiMode.CURRENT_WORLD);

        click(31);
        assertEquals(GuiMode.GAMEMODE_LIST, settings.getUserGuiMode());

        click(31);
        assertEquals(GuiMode.CURRENT_WORLD, settings.getUserGuiMode());
    }

    @Test
    void testPurgeHistory() {
        settings.setLifeSpan(14);

        click(33);
        answer(null);
        assertEquals(14, settings.getLifeSpan());
        verify(addon, never()).saveSettings();

        click(33);
        answer(30);
        assertEquals(30, settings.getLifeSpan());
        assertTrue(description(33).contains("30"));
        verify(addon).saveSettings();
    }

    @Test
    void testTitleShowtime() {
        settings.setTitleShowtime(70);

        click(19);
        answer(null);
        assertEquals(70, settings.getTitleShowtime());

        click(19);
        answer(20);
        assertEquals(20, settings.getTitleShowtime());
        assertTrue(description(19).contains("20"));
    }

    @Test
    void testVisibilityModeCycles() {
        settings.setVisibilityMode(VisibilityMode.VISIBLE);

        click(29);
        assertEquals(VisibilityMode.HIDDEN, settings.getVisibilityMode());
        assertEquals(Material.OAK_SLAB, openPanel().getInventory().getItem(29).getType());

        click(29);
        assertEquals(VisibilityMode.TOGGLEABLE, settings.getVisibilityMode());
        assertEquals(Material.OAK_BUTTON, openPanel().getInventory().getItem(29).getType());

        click(29, ClickType.RIGHT);
        click(29, ClickType.RIGHT);
        assertEquals(VisibilityMode.VISIBLE, settings.getVisibilityMode());
        assertEquals(Material.OAK_PLANKS, openPanel().getInventory().getItem(29).getType());
    }

    @Test
    void testLockedLevelIcon() {
        // Nothing happens until the button is picked
        clickOwnItem(new ItemStack(Material.DIAMOND));
        assertNotEquals(Material.DIAMOND, settings.getLockedLevelIcon().getType());

        click(21);
        // Only items in the player's inventory count
        clickInventory(new ItemStack(Material.DIRT), 3);
        clickOwnItem(new ItemStack(Material.AIR));
        clickOwnItem(null);
        verify(addon, never()).saveSettings();

        clickOwnItem(new ItemStack(Material.DIAMOND));
        assertEquals(Material.DIAMOND, settings.getLockedLevelIcon().getType());
        assertEquals(Material.DIAMOND, item(21).getItem().getType());
        verify(addon).saveSettings();

        // Clicking the button twice cancels the choice
        click(21);
        click(21);
        clickOwnItem(new ItemStack(Material.DIRT));
        assertEquals(Material.DIAMOND, settings.getLockedLevelIcon().getType());
    }
}
