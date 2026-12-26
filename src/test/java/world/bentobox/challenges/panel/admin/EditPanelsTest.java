package world.bentobox.challenges.panel.admin;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.spy;
import static org.mockito.Mockito.times;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import java.util.Collection;
import java.util.List;
import java.util.Set;
import java.util.function.Consumer;
import java.util.function.Function;
import java.util.function.Supplier;
import java.util.stream.Stream;

import org.bukkit.Bukkit;
import org.bukkit.World;
import org.bukkit.event.inventory.ClickType;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DynamicTest;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.TestFactory;
import org.mockbukkit.mockbukkit.MockBukkit;
import org.mockbukkit.mockbukkit.ServerMock;
import org.mockito.Mock;
import org.mockito.MockedStatic;
import org.mockito.Mockito;
import org.mockito.MockitoAnnotations;
import org.mockito.invocation.InvocationOnMock;

import world.bentobox.bentobox.BentoBox;
import world.bentobox.bentobox.api.panels.PanelItem;
import world.bentobox.bentobox.api.user.User;
import world.bentobox.challenges.ChallengesAddon;
import world.bentobox.challenges.database.object.Challenge;
import world.bentobox.challenges.database.object.ChallengeLevel;
import world.bentobox.challenges.database.object.requirements.OtherRequirements;
import world.bentobox.challenges.managers.ChallengesManager;
import world.bentobox.challenges.panel.CommonPanel;
import world.bentobox.challenges.panel.ConversationUtils;
import world.bentobox.challenges.panel.PanelTestHelper;

/**
 * Tests that the text buttons of {@link EditChallengePanel} and {@link EditLevelPanel} open their dialog with
 * the current value, and store the answer in the field they belong to.
 */
class EditPanelsTest {

    @Mock
    private ChallengesAddon addon;
    @Mock
    private User user;
    @Mock
    private World world;
    @Mock
    private ChallengesManager manager;

    private Challenge challenge;
    private ChallengeLevel level;
    private OtherRequirements requirements;
    private AutoCloseable closeable;
    private MockedStatic<Bukkit> mockedBukkit;
    private MockedStatic<ConversationUtils> mockedConversations;
    /** The last question asked, or null if none was */
    private InvocationOnMock asked;

    @BeforeEach
    void setUp() {
        closeable = MockitoAnnotations.openMocks(this);
        ServerMock mbServer = MockBukkit.mock();
        PanelTestHelper.primeBukkitRegistry();

        BentoBox plugin = mock(BentoBox.class, Mockito.RETURNS_DEEP_STUBS);
        when(addon.getPlugin()).thenReturn(plugin);
        when(addon.getChallengesManager()).thenReturn(manager);
        PanelTestHelper.setupUserTranslations(user);

        mockedBukkit = Mockito.mockStatic(Bukkit.class, Mockito.RETURNS_DEEP_STUBS);
        mockedBukkit.when(Bukkit::getServer).thenReturn(mbServer);
        mockedBukkit.when(Bukkit::getItemFactory).thenReturn(mbServer.getItemFactory());
        mockedBukkit.when(Bukkit::getUnsafe).thenReturn(mbServer.getUnsafe());

        mockedConversations = Mockito.mockStatic(ConversationUtils.class, inv -> {
            asked = inv;
            return null;
        });

        requirements = new OtherRequirements();
        requirements.setRequiredPermissions(Set.of("perm.b", "perm.a"));
        requirements.setPapiString("%level% > 5");
        challenge = new Challenge();
        challenge.setUniqueId("bskyblock_test");
        challenge.setFriendlyName("Challenge name");
        challenge.setDescription(List.of("Line 1", "Line 2"));
        challenge.setRequirements(requirements);
        challenge.setRewardText("Reward 1\nReward 2");
        challenge.setRewardCommands(List.of("say one", "say two"));
        challenge.setRepeatRewardText("Repeat 1\nRepeat 2");
        challenge.setRepeatRewardCommands(List.of("say again"));

        level = new ChallengeLevel();
        level.setUniqueId("bskyblock_level");
        level.setFriendlyName("Level name");
        level.setUnlockMessage("Unlock 1\nUnlock 2");
        level.setRewardText("Level 1\nLevel 2");
        level.setRewardCommands(List.of("say level"));
    }

    @AfterEach
    void tearDown() throws Exception {
        mockedConversations.closeOnDemand();
        mockedBukkit.closeOnDemand();
        closeable.close();
        MockBukkit.unmock();
        Mockito.framework().clearInlineMocks();
    }

    /**
     * A text button.
     *
     * @param panel the panel class
     * @param method the method that creates the button
     * @param button the button's enum constant
     * @param before what the dialog must start with
     * @param stored reads the field the button edits
     * @param after what the field must hold once {@link #ANSWER} is given
     */
    private record TextButton(Class<? extends CommonPanel> panel, String method, String button, Object before,
            Function<EditPanelsTest, Object> stored, Object after) {
        @Override
        public String toString() {
            return panel.getSimpleName() + " " + button;
        }
    }

    private static final List<String> ANSWER = List.of("new 1", "new 2");
    private static final String JOINED = "new 1\nnew 2";

    static Stream<TextButton> listButtons() {
        Class<EditChallengePanel> c = EditChallengePanel.class;
        Class<EditLevelPanel> l = EditLevelPanel.class;
        return Stream.of(
            new TextButton(c, "createButton", "DESCRIPTION", List.of("Line 1", "Line 2"),
                t -> t.challenge.getDescription(), ANSWER),
            // Permissions are a set, so they are sorted to keep the text the same each time
            new TextButton(c, "createRequirementButton", "REQUIRED_PERMISSIONS", List.of("perm.a", "perm.b"),
                t -> t.requirements.getRequiredPermissions(), Set.copyOf(ANSWER)),
            new TextButton(c, "createRewardButton", "REWARD_TEXT", List.of("Reward 1", "Reward 2"),
                t -> t.challenge.getRewardText(), JOINED),
            new TextButton(c, "createRewardButton", "REWARD_COMMANDS", List.of("say one", "say two"),
                t -> t.challenge.getRewardCommands(), ANSWER),
            new TextButton(c, "createRewardButton", "REPEAT_REWARD_TEXT", List.of("Repeat 1", "Repeat 2"),
                t -> t.challenge.getRepeatRewardText(), JOINED),
            new TextButton(c, "createRewardButton", "REPEAT_REWARD_COMMANDS", List.of("say again"),
                t -> t.challenge.getRepeatRewardCommands(), ANSWER),
            new TextButton(l, "createButton", "DESCRIPTION", List.of("Unlock 1", "Unlock 2"),
                t -> t.level.getUnlockMessage(), JOINED),
            new TextButton(l, "createButton", "REWARD_TEXT", List.of("Level 1", "Level 2"),
                t -> t.level.getRewardText(), JOINED),
            new TextButton(l, "createButton", "REWARD_COMMANDS", List.of("say level"),
                t -> t.level.getRewardCommands(), ANSWER));
    }

    static Stream<TextButton> stringButtons() {
        return Stream.of(
            new TextButton(EditChallengePanel.class, "createButton", "NAME", "Challenge name",
                t -> t.challenge.getFriendlyName(), "new"),
            new TextButton(EditChallengePanel.class, "createOtherRequirementButton", "REQUIRED_PAPI", "%level% > 5",
                t -> t.requirements.getPapiString(), "new"),
            new TextButton(EditLevelPanel.class, "createButton", "NAME", "Level name",
                t -> t.level.getFriendlyName(), "new"));
    }

    /**
     * A panel that does not open an inventory when it is built.
     */
    private CommonPanel panel(Class<? extends CommonPanel> type) throws Exception {
        // Dynamic tests share one set up
        asked = null;
        Object edited = type == EditLevelPanel.class ? level : challenge;
        var ctor = type.getDeclaredConstructor(ChallengesAddon.class, User.class, World.class, String.class,
            String.class, edited.getClass());
        ctor.setAccessible(true);
        CommonPanel panel = spy(ctor.newInstance(addon, user, world, "island", "bskyblock.", edited));
        var build = CommonPanel.class.getDeclaredMethod("build");
        build.setAccessible(true);
        build.invoke(Mockito.doNothing().when(panel));
        return panel;
    }

    private void verifyRebuilt(CommonPanel panel, int count) throws Exception {
        var build = CommonPanel.class.getDeclaredMethod("build");
        build.setAccessible(true);
        build.invoke(verify(panel, times(count)));
    }

    private void click(CommonPanel panel, TextButton button, ClickType clickType) throws Exception {
        for (var method : button.panel().getDeclaredMethods()) {
            if (method.getName().equals(button.method()) && method.getParameterCount() == 1) {
                method.setAccessible(true);
                Object constant = Stream.of(method.getParameterTypes()[0].getEnumConstants())
                    .filter(e -> ((Enum<?>) e).name().equals(button.button())).findFirst().orElseThrow();
                PanelItem item = (PanelItem) method.invoke(panel, constant);
                item.getClickHandler().orElseThrow().onClick(null, user, clickType, 0);
                return;
            }
        }
        throw new IllegalArgumentException("No method " + button.method());
    }

    private void check(TextButton button, String question, Supplier<Object> answer) throws Exception {
        CommonPanel panel = panel(button.panel());

        click(panel, button, ClickType.LEFT);

        assertNotNull(asked);
        assertEquals(question, asked.getMethod().getName());
        assertEquals(5, asked.getArguments().length);
        assertEquals(button.before(), asked.getArgument(4));

        // Cancelling changes nothing and goes back to the panel
        Object original = button.stored().apply(this);
        Consumer<Object> consumer = asked.getArgument(0);
        consumer.accept(null);
        assertEquals(original, button.stored().apply(this));
        verifyRebuilt(panel, 1);

        consumer.accept(answer.get());
        assertEquals(button.after(), button.stored().apply(this));
        verifyRebuilt(panel, 2);
    }

    @TestFactory
    Stream<DynamicTest> testLinesStartWithCurrentValue() {
        return DynamicTest.stream(listButtons(), TextButton::toString, button -> check(button, "createStringListInput", () -> ANSWER));
    }

    @TestFactory
    Stream<DynamicTest> testTextStartsWithCurrentValue() {
        return DynamicTest.stream(stringButtons(), TextButton::toString, button -> check(button, "createStringInput", () -> "new"));
    }

    /**
     * Shift-click clears the value without asking anything.
     */
    @TestFactory
    Stream<DynamicTest> testShiftClickClears() {
        return DynamicTest.stream(listButtons(), TextButton::toString, this::checkShiftClick);
    }

    private void checkShiftClick(TextButton button) throws Exception {
        CommonPanel panel = panel(button.panel());

        click(panel, button, ClickType.SHIFT_LEFT);

        assertNull(asked);
        Object now = button.stored().apply(this);
        assertEquals(0, now instanceof String text ? text.length() : ((Collection<?>) now).size());
        verifyRebuilt(panel, 1);
    }

    /**
     * With no text stored yet the dialog starts empty.
     */
    @Test
    void testEmptyTextStartsEmpty() throws Exception {
        challenge.setRewardText("");

        click(panel(EditChallengePanel.class), listButtons().filter(b -> b.button().equals("REWARD_TEXT"))
            .findFirst().orElseThrow(), ClickType.LEFT);

        assertEquals(List.of(), asked.getArgument(4));
    }

    /**
     * The button glows for its own setting, whether or not the challenge is deployed.
     */
    @Test
    void testHideRewardItemsGlow() throws Exception {
        CommonPanel panel = panel(EditChallengePanel.class);
        for (boolean deployed : new boolean[] {true, false}) {
            for (boolean hide : new boolean[] {true, false}) {
                challenge.setDeployed(deployed);
                challenge.setHideRewardItems(hide);
                assertEquals(hide, hideRewardItemsButton(panel).isGlow());
            }
        }
    }

    private PanelItem hideRewardItemsButton(CommonPanel panel) throws Exception {
        for (var method : EditChallengePanel.class.getDeclaredMethods()) {
            if (method.getName().equals("createButton") && method.getParameterCount() == 1) {
                method.setAccessible(true);
                Object constant = Stream.of(method.getParameterTypes()[0].getEnumConstants())
                    .filter(e -> ((Enum<?>) e).name().equals("HIDE_REWARD_ITEMS")).findFirst().orElseThrow();
                return (PanelItem) method.invoke(panel, constant);
            }
        }
        throw new IllegalArgumentException("No method createButton");
    }
}
