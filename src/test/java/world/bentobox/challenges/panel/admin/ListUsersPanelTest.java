package world.bentobox.challenges.panel.admin;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.spy;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import java.util.List;
import java.util.UUID;

import org.bukkit.Bukkit;
import org.bukkit.OfflinePlayer;
import org.bukkit.World;
import org.bukkit.entity.Player;
import org.bukkit.event.inventory.ClickType;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.mockbukkit.mockbukkit.MockBukkit;
import org.mockbukkit.mockbukkit.ServerMock;
import org.mockito.Mock;
import org.mockito.MockedStatic;
import org.mockito.Mockito;
import org.mockito.MockitoAnnotations;

import com.google.common.collect.ImmutableSet;

import world.bentobox.bentobox.api.panels.PanelItem;
import world.bentobox.bentobox.api.user.User;
import world.bentobox.bentobox.database.objects.Island;
import world.bentobox.bentobox.database.objects.Players;
import world.bentobox.bentobox.managers.IslandsManager;
import world.bentobox.bentobox.managers.PlayersManager;
import world.bentobox.challenges.ChallengesAddon;
import world.bentobox.challenges.managers.ChallengesManager;
import world.bentobox.challenges.panel.PanelTestHelper;

/**
 * Tests for {@link ListUsersPanel}.
 */
class ListUsersPanelTest {

    @Mock
    private ChallengesAddon addon;
    @Mock
    private User user;
    @Mock
    private World world;
    @Mock
    private ChallengesManager manager;
    @Mock
    private IslandsManager islands;
    @Mock
    private PlayersManager players;
    @Mock
    private Island island;

    private final UUID admin = UUID.randomUUID();
    private Player anna;
    private Player bob;
    private AutoCloseable closeable;
    private MockedStatic<Bukkit> mockedBukkit;

    @BeforeEach
    void setUp() {
        closeable = MockitoAnnotations.openMocks(this);
        ServerMock mbServer = MockBukkit.mock();
        PanelTestHelper.primeBukkitRegistry();

        when(addon.getChallengesManager()).thenReturn(manager);
        when(addon.getIslands()).thenReturn(islands);
        when(addon.getPlayers()).thenReturn(players);
        PanelTestHelper.setupUserTranslations(user);
        when(user.getUniqueId()).thenReturn(admin);

        anna = player("anna");
        bob = player("bob");
        when(islands.getIsland(any(World.class), any(UUID.class))).thenReturn(island);
        when(island.getMemberSet()).thenReturn(ImmutableSet.of(admin));
        // Only Anna is in the game mode's world
        when(world.getPlayers()).thenReturn(List.of(anna));

        mockedBukkit = Mockito.mockStatic(Bukkit.class, Mockito.RETURNS_DEEP_STUBS);
        mockedBukkit.when(Bukkit::getServer).thenReturn(mbServer);
        mockedBukkit.when(Bukkit::getItemFactory).thenReturn(mbServer.getItemFactory());
        mockedBukkit.when(Bukkit::getUnsafe).thenReturn(mbServer.getUnsafe());
        mockedBukkit.when(Bukkit::getOnlinePlayers).thenReturn(List.of(anna, bob));
    }

    @AfterEach
    void tearDown() throws Exception {
        mockedBukkit.closeOnDemand();
        closeable.close();
        MockBukkit.unmock();
        Mockito.framework().clearInlineMocks();
    }

    private static Player player(String name) {
        Player player = mock(Player.class);
        when(player.getUniqueId()).thenReturn(UUID.randomUUID());
        when(player.getName()).thenReturn(name);
        return player;
    }

    /**
     * A panel that does not open an inventory when it is built.
     */
    private ListUsersPanel panel(ListUsersPanel.Mode mode) throws Exception {
        var ctor = ListUsersPanel.class.getDeclaredConstructor(ChallengesAddon.class, User.class, World.class,
                String.class, String.class, ListUsersPanel.Mode.class);
        ctor.setAccessible(true);
        ListUsersPanel panel = spy(ctor.newInstance(addon, user, world, "island", "bskyblock.", mode));
        Mockito.doNothing().when(panel).build();
        return panel;
    }

    private void click(PanelItem item) {
        item.getClickHandler().orElseThrow().onClick(null, user, ClickType.LEFT, 0);
    }

    private PanelItem toggleButton(ListUsersPanel panel) throws Exception {
        var method = ListUsersPanel.class.getDeclaredMethod("createToggleButton");
        method.setAccessible(true);
        return (PanelItem) method.invoke(panel);
    }

    private static List<?> listed(ListUsersPanel panel) throws Exception {
        var field = ListUsersPanel.class.getDeclaredField("filterElements");
        field.setAccessible(true);
        return (List<?>) field.get(panel);
    }

    /**
     * The button says online players are listed, so they are, wherever they are.
     */
    @Test
    void testStartsWithOnlinePlayers() throws Exception {
        assertEquals(List.of(anna, bob), listed(panel(ListUsersPanel.Mode.COMPLETE)));
    }

    /**
     * Players with islands includes those who are offline.
     */
    @Test
    void testPlayersWithIslandsIncludesOfflinePlayers() throws Exception {
        UUID uuid = UUID.randomUUID();
        Players storedPlayer = mock(Players.class);
        when(storedPlayer.getPlayerUUID()).thenReturn(uuid);
        when(players.getPlayers()).thenReturn(List.of(storedPlayer));
        OfflinePlayer offline = mock(OfflinePlayer.class);
        when(offline.getUniqueId()).thenReturn(uuid);
        when(players.getName(uuid)).thenReturn("carla");
        mockedBukkit.when(() -> Bukkit.getOfflinePlayer(uuid)).thenReturn(offline);

        ListUsersPanel panel = panel(ListUsersPanel.Mode.COMPLETE);
        click(toggleButton(panel));

        assertEquals(List.of(offline), listed(panel));
        assertEquals("carla", panel.createElementButton(offline).getPlayerHeadName());
    }

    /**
     * Resetting everything takes two clicks on the same player.
     */
    @Test
    void testResetAllNeedsTwoClicksOnTheSamePlayer() throws Exception {
        ListUsersPanel panel = panel(ListUsersPanel.Mode.RESET_ALL);

        click(panel.createElementButton(anna));
        assertTrue(panel.createElementButton(anna).isGlow());
        assertFalse(panel.createElementButton(bob).isGlow());

        click(panel.createElementButton(bob));
        verify(manager, never()).resetAllChallenges(any(UUID.class), any(), any());

        click(panel.createElementButton(bob));
        verify(manager).resetAllChallenges(bob.getUniqueId(), world, admin);
        verify(manager, never()).resetAllChallenges(eq(anna.getUniqueId()), any(), any());
    }

    /**
     * Going to another list forgets who was clicked.
     */
    @Test
    void testChangingTheListForgetsThePlayerClicked() throws Exception {
        ListUsersPanel panel = panel(ListUsersPanel.Mode.RESET_ALL);
        click(panel.createElementButton(anna));
        click(toggleButton(panel));
        click(panel.createElementButton(anna));
        verify(manager, never()).resetAllChallenges(any(UUID.class), any(), any());
    }
}
