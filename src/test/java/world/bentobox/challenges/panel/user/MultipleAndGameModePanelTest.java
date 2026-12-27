package world.bentobox.challenges.panel.user;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import java.util.ArrayList;
import java.util.List;
import java.util.Optional;

import org.bukkit.Material;
import org.bukkit.event.inventory.ClickType;
import org.junit.jupiter.api.Test;

import world.bentobox.bentobox.api.addons.AddonDescription;
import world.bentobox.bentobox.api.addons.GameModeAddon;
import world.bentobox.bentobox.api.commands.CompositeCommand;
import world.bentobox.challenges.panel.AbstractPanelTest;

/**
 * Tests {@link MultiplePanel} and {@link GameModePanel} with the layouts that are shipped with the addon.
 */
class MultipleAndGameModePanelTest extends AbstractPanelTest {

    private static final int VALUE = 2;

    private Integer accepted;

    @Test
    void testMultiplePanelCounts() {
        MultiplePanel.open(addon, user, value -> accepted = value);
        assertTitle("multiple-gui");
        assertTrue(description(VALUE).contains("accept.description 1"));

        // +5, +1, -1, -5
        click(4);
        click(3);
        assertTrue(description(VALUE).contains("accept.description 7"));
        assertEquals(7, item(VALUE).getItem().getAmount());
        click(1);
        assertTrue(description(VALUE).contains("accept.description 6"));
        click(0);
        assertTrue(description(VALUE).contains("accept.description 1"));
        // Never below one
        click(0);
        assertTrue(description(VALUE).contains("accept.description 1"));

        click(3);
        assertNull(accepted);
        click(VALUE);
        assertEquals(2, accepted);
    }

    @Test
    void testMultiplePanelInput() {
        MultiplePanel.open(addon, user, value -> accepted = value);

        click(VALUE, ClickType.RIGHT);
        answer(null);
        assertTrue(description(VALUE).contains("accept.description 1"));
        click(VALUE, ClickType.RIGHT);
        answer(12);
        assertTrue(description(VALUE).contains("accept.description 12"));

        // Clicks that the layout does not name do nothing
        click(VALUE, ClickType.MIDDLE);
        assertNull(accepted);
        click(VALUE);
        assertEquals(12, accepted);
    }

    private GameModeAddon gameMode(String name) {
        GameModeAddon gameMode = mock(GameModeAddon.class);
        when(gameMode.getDescription()).thenReturn(new AddonDescription.Builder("main", name, "1").
            description("About " + name).icon(Material.GRASS_BLOCK).build());
        CompositeCommand admin = mock(CompositeCommand.class);
        when(admin.getTopLabel()).thenReturn(name + "admin");
        when(gameMode.getAdminCommand()).thenReturn(Optional.of(admin));
        CompositeCommand command = mock(CompositeCommand.class);
        when(command.getTopLabel()).thenReturn(name);
        when(gameMode.getPlayerCommand()).thenReturn(Optional.of(command));
        return gameMode;
    }

    private void openGameModes(int count, boolean admin) {
        List<GameModeAddon> gameModes = new ArrayList<>();
        for (int i = 1; i <= count; i++) {
            gameModes.add(gameMode("mode" + i));
        }
        when(gameModes.getFirst().inWorld(world)).thenReturn(true);
        GameModePanel.open(addon, world, user, gameModes, admin);
        assertTitle("gamemode-gui");
    }

    @Test
    void testGameModeRunsCommand() {
        openGameModes(2, false);
        int first = slotOf("mode1");
        assertTrue(item(first).isGlow());
        assertFalse(item(slotOf("mode2")).isGlow());
        assertTrue(description(first).contains("About mode1"));

        click(first, ClickType.MIDDLE);
        verify(user, never()).performCommand(anyString());
        click(first);
        verify(user).performCommand("mode1 " + settings.getPlayerMainCommand().split(" ")[0]);
    }

    @Test
    void testGameModeRunsAdminCommand() {
        openGameModes(2, true);

        click(slotOf("mode2"));

        verify(user).performCommand("mode2admin " + settings.getAdminMainCommand().split(" ")[0]);
    }

    @Test
    void testGameModePages() {
        openGameModes(9, false);
        assertEquals("mode7", item(slotOf("mode7")).getName());
        String next = description(slotOf("next"));
        assertTrue(next.contains("next.description 2"));
        assertTrue(next.contains("click-to-next"));
        // The placeholder and its value are not lines of their own
        assertFalse(next.contains("[number]"));

        click(slotOf("next"));
        assertEquals("mode8", item(slotOf("mode8")).getName());
        assertEquals("mode9", item(slotOf("mode9")).getName());
        String previous = description(slotOf("previous"));
        assertTrue(previous.contains("previous.description 1"));
        assertTrue(previous.contains("click-to-previous"));
        assertFalse(previous.contains("[number]"));

        click(slotOf("previous"));
        assertEquals("mode1", item(slotOf("mode1")).getName());
    }
}
