package world.bentobox.challenges.panel;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;

import java.io.File;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;
import java.util.Map;
import java.util.function.Consumer;

import org.bukkit.Material;
import org.bukkit.World;
import org.bukkit.event.inventory.ClickType;
import org.bukkit.event.inventory.InventoryClickEvent;
import org.bukkit.inventory.ItemStack;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.mockbukkit.mockbukkit.MockBukkit;
import org.mockbukkit.mockbukkit.ServerMock;
import org.mockbukkit.mockbukkit.entity.PlayerMock;
import org.mockito.Mock;
import org.mockito.MockedStatic;
import org.mockito.Mockito;
import org.mockito.MockitoAnnotations;
import org.mockito.invocation.InvocationOnMock;
import org.mockito.stubbing.Answer;

import world.bentobox.bentobox.BentoBox;
import world.bentobox.bentobox.api.panels.Panel;
import world.bentobox.bentobox.api.panels.PanelItem;
import world.bentobox.bentobox.api.panels.reader.TemplateReader;
import world.bentobox.bentobox.api.user.User;
import world.bentobox.bentobox.listeners.PanelListenerManager;
import world.bentobox.bentobox.managers.IslandsManager;
import world.bentobox.bentobox.util.ItemParser;
import world.bentobox.challenges.ChallengesAddon;
import world.bentobox.challenges.WhiteBox;
import world.bentobox.challenges.config.Settings;
import world.bentobox.challenges.database.object.Challenge;
import world.bentobox.challenges.database.object.requirements.InventoryRequirements;
import world.bentobox.challenges.managers.ChallengesManager;

/**
 * Base for tests that open the real panels and click on them like a player does.
 * <p>
 * Translations are the key, followed by the values that are filled in, if there are any.
 */
public abstract class AbstractPanelTest {

    protected static final String BUTTON = "challenges.gui.buttons.";
    protected static final String TITLE = "challenges.gui.titles.";

    @Mock
    protected ChallengesAddon addon;
    @Mock
    protected User user;
    @Mock
    protected World world;
    @Mock
    protected ChallengesManager manager;
    @Mock
    protected IslandsManager islands;

    protected BentoBox plugin;
    protected Settings settings;
    protected ServerMock server;
    protected PlayerMock player;
    protected MockedStatic<ConversationUtils> mockedConversations;
    /** The last question asked in chat or in a dialog, or null if none was */
    protected InvocationOnMock asked;
    private MockedStatic<ItemParser> mockedItemParser;
    private AutoCloseable closeable;

    @BeforeEach
    protected void setUp() throws Exception {
        closeable = MockitoAnnotations.openMocks(this);
        server = MockBukkit.mock();
        PanelTestHelper.primeBukkitRegistry();
        player = server.addPlayer("tastybento");

        plugin = mock(BentoBox.class, Mockito.RETURNS_DEEP_STUBS);
        WhiteBox.setInternalState(BentoBox.class, "instance", plugin);
        settings = new Settings();
        when(addon.getPlugin()).thenReturn(plugin);
        when(addon.getChallengesManager()).thenReturn(manager);
        when(addon.getChallengesSettings()).thenReturn(settings);
        when(addon.getIslands()).thenReturn(islands);
        // The panel layouts that are shipped with the addon
        when(addon.getDataFolder()).thenReturn(new File("src/main/resources"));
        TemplateReader.clearPanels();

        when(user.getPlayer()).thenReturn(player);
        when(user.getUniqueId()).thenReturn(player.getUniqueId());
        when(user.getName()).thenReturn(player.getName());
        when(user.getWorld()).thenReturn(world);
        when(world.getName()).thenReturn("bskyblock_world");
        translate();

        // MockBukkit cannot read item texts, and skips tests that need it. The layouts only need the material
        mockedItemParser = Mockito.mockStatic(ItemParser.class);
        mockedItemParser.when(() -> ItemParser.parse(any())).thenAnswer(inv -> {
            String text = inv.getArgument(0);
            return text == null ? null : new ItemStack(Material.matchMaterial(text.split("\\[")[0]));
        });

        mockedConversations = Mockito.mockStatic(ConversationUtils.class, inv -> {
            asked = inv;
            return null;
        });
    }

    private void translate() {
        Answer<String> translation = inv -> translation(inv, 0);
        when(user.getTranslation(anyString())).thenAnswer(translation);
        when(user.getTranslation(anyString(), any(String[].class))).thenAnswer(translation);
        when(user.getTranslation(any(World.class), anyString(), any(String[].class)))
            .thenAnswer(inv -> translation(inv, 1));
        // Nobody has translated the texts of single challenges and levels
        Answer<String> orNothing = inv -> inv.getArgument(0, String.class).matches("challenges\\.(challenges|levels)\\..*")
            ? "" : translation(inv, 0);
        when(user.getTranslationOrNothing(anyString())).thenAnswer(orNothing);
        when(user.getTranslationOrNothing(anyString(), any(String[].class))).thenAnswer(orNothing);
    }

    private static String translation(InvocationOnMock inv, int key) {
        Object[] args = inv.getArguments();
        StringBuilder result = new StringBuilder(String.valueOf(args[key]));
        // Names and values take turns, only the values end up in the text
        for (int i = key + 2; i < args.length; i += 2) {
            result.append(' ').append(args[i]);
        }
        // The description of a challenge is put in later, so that its own placeholders stay as they are
        return args[key].equals("challenges.gui.descriptions.challenge.lore") ? "[description]\n" + result : result.toString();
    }

    @AfterEach
    protected void tearDown() throws Exception {
        PanelListenerManager.getOpenPanels().clear();
        TemplateReader.clearPanels();
        mockedConversations.closeOnDemand();
        mockedItemParser.closeOnDemand();
        closeable.close();
        MockBukkit.unmock();
        User.clearUsers();
        Mockito.framework().clearInlineMocks();
    }

    /**
     * @return the panel that the player looks at
     */
    protected Panel openPanel() {
        Panel panel = PanelListenerManager.getOpenPanels().get(player.getUniqueId());
        assertNotNull(panel, "No panel is open");
        return panel;
    }

    protected void assertTitle(String title) {
        assertEquals(TITLE + title, openPanel().getName().split(" ")[0]);
    }

    protected void assertNothingOpened() {
        assertNull(PanelListenerManager.getOpenPanels().get(player.getUniqueId()));
    }

    /**
     * @return the button in the slot of the open panel
     */
    protected PanelItem item(int slot) {
        PanelItem item = openPanel().getItems().get(slot);
        assertNotNull(item, "Nothing in slot " + slot);
        return item;
    }

    /**
     * @return true, if there is a button with a click handler in the slot, and not just the border or nothing
     */
    protected boolean hasButton(int slot) {
        PanelItem item = openPanel().getItems().get(slot);
        return item != null && item.getClickHandler().isPresent();
    }

    /**
     * @return true, if there is a button whose name contains the text
     */
    protected boolean hasButton(String name) {
        return openPanel().getItems().values().stream()
            .anyMatch(item -> item.getClickHandler().isPresent() && item.getName().contains(name));
    }

    /**
     * @return the whole description of the button in the slot
     */
    protected String description(int slot) {
        return String.join("\n", item(slot).getDescription());
    }

    protected void click(int slot, ClickType type) {
        item(slot).getClickHandler().orElseThrow(() -> new AssertionError("Slot " + slot + " is not a button"))
            .onClick(openPanel(), user, type, slot);
    }

    protected void click(int slot) {
        click(slot, ClickType.LEFT);
    }

    /**
     * Clicks on an item in the player's own inventory, while the panel is open.
     */
    protected void clickOwnItem(ItemStack itemStack) {
        clickInventory(itemStack, 50);
    }

    protected void clickInventory(ItemStack itemStack, int rawSlot) {
        InventoryClickEvent event = mock(InventoryClickEvent.class);
        when(event.getCurrentItem()).thenReturn(itemStack);
        when(event.getRawSlot()).thenReturn(rawSlot);
        openPanel().getListener().orElseThrow().onInventoryClick(user, event);
    }

    /**
     * Answers the last question.
     * @param answer the answer, or null to cancel
     */
    protected void answer(Object answer) {
        assertNotNull(asked, "Nothing was asked");
        Consumer<Object> consumer = asked.getArgument(0);
        asked = null;
        consumer.accept(answer);
    }

    /**
     * Finds the slot of the button whose name contains the text.
     */
    protected int slotOf(String name) {
        return openPanel().getItems().entrySet().stream()
            .filter(entry -> entry.getValue().getClickHandler().isPresent())
            .filter(entry -> entry.getValue().getName().contains(name))
            .map(Map.Entry::getKey).findFirst()
            .orElseThrow(() -> new AssertionError("No button " + name));
    }

    protected Challenge challenge(String id) {
        Challenge challenge = new Challenge();
        challenge.setUniqueId("bskyblock_" + id);
        challenge.setFriendlyName("Name of " + id);
        challenge.setDescription(new ArrayList<>(List.of("About " + id)));
        challenge.setIcon(new ItemStack(Material.EMERALD));
        challenge.setDeployed(true);
        challenge.setChallengeType(Challenge.ChallengeType.INVENTORY_TYPE);
        challenge.setRequirements(new InventoryRequirements());
        return challenge;
    }

    protected static List<ItemStack> items(Material... materials) {
        return new ArrayList<>(Arrays.stream(materials).map(ItemStack::new).toList());
    }

    /**
     * A panel that does nothing, to open other panels from.
     */
    protected static class ParentPanel extends CommonPanel {
        public int builds = 0;

        public ParentPanel(ChallengesAddon addon, User user, World world) {
            super(addon, user, world, "island", "bskyblock.");
        }

        @Override
        protected void build() {
            builds++;
        }
    }

    protected ParentPanel parent() {
        return new ParentPanel(addon, user, world);
    }
}
