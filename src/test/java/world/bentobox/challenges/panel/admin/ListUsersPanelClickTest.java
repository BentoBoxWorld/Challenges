package world.bentobox.challenges.panel.admin;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import java.util.ArrayList;
import java.util.List;
import java.util.UUID;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.mockito.Mock;

import com.google.common.collect.ImmutableSet;

import world.bentobox.bentobox.api.user.User;
import world.bentobox.bentobox.database.objects.Island;
import world.bentobox.bentobox.managers.PlayersManager;
import world.bentobox.challenges.database.object.Challenge;
import world.bentobox.challenges.panel.AbstractPanelTest;

/**
 * Tests picking challenges for a player in {@link ListUsersPanel}.
 */
class ListUsersPanelClickTest extends AbstractPanelTest {

    @Mock
    private PlayersManager players;
    private Challenge done;
    private Challenge open;
    private UUID anna;

    @Override
    @BeforeEach
    protected void setUp() throws Exception {
        super.setUp();
        User.setPlugin(plugin);
        when(addon.getPlayers()).thenReturn(players);
        anna = server.addPlayer("anna").getUniqueId();
        UUID bob = UUID.randomUUID();
        when(players.getName(anna)).thenReturn("anna");
        when(players.getName(bob)).thenReturn("bob");
        Island island = mock(Island.class);
        when(island.getOwner()).thenReturn(anna);
        when(island.getMemberSet()).thenReturn(ImmutableSet.of(anna, bob));
        when(islands.getIsland(world, anna)).thenReturn(island);

        done = challenge("done");
        open = challenge("open");
        when(manager.getAllChallenges(world)).thenReturn(new ArrayList<>(List.of(done, open)));
        when(manager.isChallengeComplete(anna, world, done)).thenReturn(true);
    }

    private int openAndFindAnna(ListUsersPanel.Mode mode) {
        ListUsersPanel.open(addon, world, user, "island", "bskyblock.", mode);
        assertTitle("choose-player");
        return slotOf("anna");
    }

    @Test
    void testPlayerWithIsland() {
        int slot = openAndFindAnna(ListUsersPanel.Mode.COMPLETE);

        assertTrue(description(slot).contains("player.description anna"));
        assertTrue(description(slot).contains("player.member bob"));
        // The admin has no island, so there is nothing to click
        assertTrue(openPanel().getItems().values().stream().noneMatch(item ->
            item.getName().contains("tastybento") && item.getClickHandler().isPresent()));
    }

    @Test
    void testComplete() {
        int slot = openAndFindAnna(ListUsersPanel.Mode.COMPLETE);

        click(slot);
        assertTitle("challenge-selector");
        // Only what is not completed yet
        assertEquals("Name of open", item(10).getName());
        assertFalse(hasButton(11));
        click(10);
        click(5);
        verify(manager, never()).setChallengeComplete(any(UUID.class), any(), any(), any());
        assertTitle("choose-player");

        click(slot);
        click(10);
        click(3);
        verify(manager).setChallengeComplete(anna, world, open, player.getUniqueId());
        verify(manager).tryCompleteLevelAdmin(any(User.class), eq(world), eq(open));
    }

    @Test
    void testReset() {
        ListUsersPanel.open(parent(), ListUsersPanel.Mode.RESET);

        click(slotOf("anna"));
        assertEquals("Name of done", item(10).getName());
        assertFalse(hasButton(11));
        click(10);
        click(3);

        verify(manager).resetChallenge(anna, world, done, player.getUniqueId());
        verify(manager, never()).setChallengeComplete(any(UUID.class), any(), any(), any());
    }

    @Test
    void testSearch() {
        for (int i = 0; i < 25; i++) {
            server.addPlayer("player" + i);
        }
        openAndFindAnna(ListUsersPanel.Mode.COMPLETE);

        click(40);
        answer("ANN");

        assertTrue(item(10).getName().contains("anna"));
        assertTrue(openPanel().getItems().values().stream().noneMatch(item -> item.getName().contains("player1")));
    }
}
