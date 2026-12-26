package world.bentobox.challenges;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.times;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import java.io.BufferedReader;
import java.io.BufferedWriter;
import java.io.File;
import java.io.FileReader;
import java.io.FileWriter;
import java.io.IOException;
import java.lang.reflect.Field;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.Collections;
import java.util.Comparator;
import java.util.List;
import java.util.Optional;
import java.util.Set;
import java.util.UUID;
import java.util.concurrent.CompletableFuture;
import java.util.concurrent.CompletionException;
import java.util.concurrent.TimeUnit;
import java.util.concurrent.locks.LockSupport;
import java.util.stream.Collectors;

import org.bukkit.Bukkit;
import org.bukkit.Material;
import org.bukkit.Server;
import org.bukkit.Statistic;
import org.bukkit.UnsafeValues;
import org.bukkit.World;
import org.bukkit.entity.EntityType;
import org.bukkit.entity.Player;
import org.bukkit.inventory.ItemFactory;
import org.bukkit.plugin.PluginManager;
import org.bukkit.scheduler.BukkitScheduler;
import org.eclipse.jdt.annotation.NonNull;
import org.eclipse.jdt.annotation.Nullable;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Disabled;
import org.junit.jupiter.api.Test;
import org.mockbukkit.mockbukkit.MockBukkit;
import org.mockbukkit.mockbukkit.ServerMock;
import org.mockito.ArgumentCaptor;
import org.mockito.Mock;
import org.mockito.MockedStatic;
import org.mockito.Mockito;
import org.mockito.MockitoAnnotations;
import org.mockito.stubbing.Answer;

import com.google.common.collect.ImmutableSet;

import world.bentobox.bentobox.BentoBox;
import world.bentobox.bentobox.api.addons.AddonDescription;
import world.bentobox.bentobox.api.addons.GameModeAddon;
import world.bentobox.bentobox.api.user.User;
import world.bentobox.bentobox.database.Database;
import world.bentobox.bentobox.database.DatabaseSetup.DatabaseType;
import world.bentobox.bentobox.database.objects.Island;
import world.bentobox.bentobox.managers.IslandWorldManager;
import world.bentobox.bentobox.managers.IslandsManager;
import world.bentobox.bentobox.managers.PlaceholdersManager;
import world.bentobox.bentobox.util.Util;
import world.bentobox.challenges.config.Settings;
import world.bentobox.challenges.database.object.Challenge;
import world.bentobox.challenges.database.object.Challenge.ChallengeType;
import world.bentobox.challenges.database.object.ChallengeLevel;
import world.bentobox.challenges.database.object.ChallengesPlayerData;
import world.bentobox.challenges.database.object.requirements.IslandRequirements;
import world.bentobox.challenges.events.ChallengeCompletedEvent;
import world.bentobox.challenges.events.ChallengeResetAllEvent;
import world.bentobox.challenges.events.ChallengeResetEvent;
import world.bentobox.challenges.events.LevelCompletedEvent;
import world.bentobox.challenges.managers.ChallengesManager;
import world.bentobox.challenges.utils.LevelStatus;

/**
 * @author tastybento
 *
 */
@SuppressWarnings("deprecation")
class ChallengesManagerTest {

    // Constants
    private static final String GAME_MODE_NAME = "BSkyBlock";

    // Mocks
    @Mock
    private ChallengesAddon addon;

    private Settings settings;
    @Mock
    private IslandWorldManager iwm;
    @Mock
    private Server server;
    @Mock
    private PluginManager pim;
    @Mock
    private ItemFactory itemFactory;
    @Mock
    private User user;
    @Mock
    private World world;
    @Mock
    private GameModeAddon gameModeAddon;
    @Mock
    private PlaceholdersManager plhm;

    // Variable fields
    private ChallengesManager cm;
    private File database;
    private Challenge challenge;
    private @NonNull ChallengeLevel level;
    private final UUID playerID = UUID.randomUUID();
    private String cName;
    private String levelName;

    private AutoCloseable closeable;
    private MockedStatic<Bukkit> mockedBukkit;
    private MockedStatic<Util> mockedUtil;

    @BeforeEach
    void setUp() throws Exception {
        closeable = MockitoAnnotations.openMocks(this);
        ServerMock mbServer = MockBukkit.mock();
        @SuppressWarnings("unused")
        var unusedTagRef = org.bukkit.Tag.LEAVES;
        // Database folder must exist before any DatabaseType class init,
        // because YamlDatabaseConnector resolves it from BentoBox.getInstance().getDataFolder().
        database = new File("database");
        cleanupFiles();

        // Set up plugin
        BentoBox plugin = mock(BentoBox.class);
        when(plugin.getDataFolder()).thenReturn(new File("."));
        WhiteBox.setInternalState(BentoBox.class, "instance", plugin);
        when(addon.getPlugin()).thenReturn(plugin);
        User.setPlugin(plugin);

        // IWM
        when(plugin.getIWM()).thenReturn(iwm);
        when(iwm.inWorld(any(World.class))).thenReturn(true);

        // Placeholders
        when(plugin.getPlaceholdersManager()).thenReturn(plhm);

        // Force DatabaseType enum class init now, before any in-progress
        // Mockito stubbing — its <clinit> calls plugin.getDataFolder() (a mock
        // invocation), which would otherwise trip UnfinishedStubbingException.
        DatabaseType jsonType = DatabaseType.JSON;

        // Settings for Database
        world.bentobox.bentobox.Settings s = mock(world.bentobox.bentobox.Settings.class);
        when(plugin.getSettings()).thenReturn(s);
        when(s.getDatabaseType()).thenReturn(jsonType);

        // Addon Settings
        settings = new Settings();
        when(addon.getChallengesSettings()).thenReturn(settings);
        settings.setStoreAsIslandData(false);
        settings.setStoreHistory(true);
        settings.setLifeSpan(10);

        // Bukkit — delegate to MockBukkit's real ItemFactory.
        mockedBukkit = Mockito.mockStatic(Bukkit.class, Mockito.RETURNS_DEEP_STUBS);
        mockedBukkit.when(Bukkit::getServer).thenReturn(server);
        mockedBukkit.when(Bukkit::getPluginManager).thenReturn(pim);
        mockedBukkit.when(() -> Bukkit.getWorld(anyString())).thenReturn(world);
        mockedBukkit.when(Bukkit::getItemFactory).thenReturn(mbServer.getItemFactory());
        UnsafeValues unsafe = mock(UnsafeValues.class);
        when(unsafe.getDataVersion()).thenReturn(777);
        mockedBukkit.when(Bukkit::getUnsafe).thenReturn(unsafe);

        // Challenge
        challenge = new Challenge();
        String uuid = UUID.randomUUID().toString();
        challenge.setUniqueId(GAME_MODE_NAME + "_" + uuid);
        challenge.setFriendlyName("name");
        challenge.setLevel(GAME_MODE_NAME + "_novice");
        challenge.setDescription(Collections.singletonList("A description"));
        challenge.setRequirements(new IslandRequirements());

        // Challenge Level
        level = new ChallengeLevel();
        levelName = GAME_MODE_NAME + "_novice";
        level.setUniqueId(levelName);
        level.setFriendlyName("Novice");

        // User
        when(user.getUniqueId()).thenReturn(playerID);

        // Util
        mockedUtil = Mockito.mockStatic(Util.class, Mockito.CALLS_REAL_METHODS);
        mockedUtil.when(() -> Util.getWorld(any())).thenReturn(world);

        // Addon
        AddonDescription desc = new AddonDescription.Builder("main", GAME_MODE_NAME, "1.0").build();
        when(gameModeAddon.getDescription()).thenReturn(desc);
        Optional<GameModeAddon> opAddon = Optional.of(gameModeAddon);
        when(iwm.getAddon(any())).thenReturn(opAddon);

        // Challenge name
        cName = GAME_MODE_NAME + "_" + uuid;

        // Class under test
        cm = new ChallengesManager(addon);
    }

    @AfterEach
    void tearDown() throws Exception {
        if (mockedBukkit != null) mockedBukkit.closeOnDemand();
        if (mockedUtil != null) mockedUtil.closeOnDemand();
        if (closeable != null) closeable.close();
        MockBukkit.unmock();
        Mockito.framework().clearInlineMocks();
        cleanupFiles();
    }

    private void cleanupFiles() throws IOException {
        new File("addon.jar").delete();
        new File("config.yml").delete();
        deleteAll(new File("addons"));
        deleteAll(new File("database"));
        deleteAll(new File("database_backup"));
    }

    private void deleteAll(File file) throws IOException {
        if (file.exists()) {
            Files.walk(file.toPath())
            .sorted(Comparator.reverseOrder())
            .map(Path::toFile)
            .forEach(File::delete);
        }
    }

    @Test
    void testLoad() throws InterruptedException {
        verify(addon).log("Loading challenges...");
        verify(addon, never()).logError(anyString());
        this.testSaveLevel();
        this.testSaveChallenge();
        cm.load();
        verify(addon, times(2)).log("Loading challenges...");
        verify(addon, never()).logError(anyString());
        assertTrue(cm.containsChallenge(cName));
    }

    @Test
    void testReload() throws InterruptedException {
        cm.reload();
        verify(addon).log("Reloading challenges...");
        this.testSaveLevel();
        this.testSaveChallenge();
        cm.reload();
        verify(addon, times(2)).log("Reloading challenges...");
        verify(addon, never()).logError(anyString());
        assertTrue(cm.containsChallenge(cName));
    }

    @Test
    void testLoadChallengeNoOverwriteSilent() {
        assertTrue(cm.loadChallenge(challenge, world, false, user, true));
        assertFalse(cm.loadChallenge(challenge, world, false, user, true));
    }

    @Test
    void testLoadChallengeNoOverwriteNotSilent() {
        assertTrue(cm.loadChallenge(challenge, world, false, user, true));
        assertFalse(cm.loadChallenge(challenge, world, false, user, false));
        verify(user).getTranslation(world, "challenges.messages.load-skipping", "[value]", "name");
    }

    @Test
    void testLoadChallengeOverwriteSilent() {
        assertTrue(cm.loadChallenge(challenge, world, false, user, true));
        assertTrue(cm.loadChallenge(challenge, world, true, user, true));
        verify(user, never()).getTranslation(any(World.class), anyString(), anyString(), anyString());
    }

    @Test
    void testLoadChallengeOverwriteNotSilent() {
        assertTrue(cm.loadChallenge(challenge, world, false, user, true));
        assertTrue(cm.loadChallenge(challenge, world, true, user, false));
        verify(user).getTranslation(world, "challenges.messages.load-overwriting", "[value]", "name");
    }

    @Test
    void testLoadLevelNoOverwriteSilent() {
        assertTrue(cm.loadLevel(level, world, false, user, true));
        assertFalse(cm.loadLevel(level, world, false, user, true));
    }

    @Test
    void testLoadLevelNoOverwriteNotSilent() {
        assertTrue(cm.loadLevel(level, world, false, user, true));
        assertFalse(cm.loadLevel(level, world, false, user, false));
        verify(user).getTranslation(world, "challenges.messages.load-skipping", "[value]", "Novice");
    }

    @Test
    void testLoadLevelOverwriteSilent() {
        assertTrue(cm.loadLevel(level, world, false, user, true));
        assertTrue(cm.loadLevel(level, world, true, user, true));
        verify(user, never()).getTranslation(any(World.class), anyString(), anyString(), anyString());
    }

    @Test
    void testLoadLevelOverwriteNotSilent() {
        assertTrue(cm.loadLevel(level, world, false, user, true));
        assertTrue(cm.loadLevel(level, world, true, user, false));
        verify(user).getTranslation(world, "challenges.messages.load-overwriting", "[value]", "Novice");
    }

    @Disabled("This method does not do anything so there is no need to test right now.")
    @Test
    void testRemoveFromCache() {
        cm.removeFromCache(playerID);
        verify(settings).isStoreAsIslandData();
    }

    @Test
    void testWipeDatabase() throws InterruptedException {
        this.testLoad();

        File chDir = new File(database, "Challenge");
        File check = new File(chDir, cName + ".json");
        assertTrue(check.exists());

        File lvDir = new File(database, "ChallengeLevel");
        File checkLv = new File(lvDir, levelName + ".json");
        assertTrue(checkLv.exists());

        cm.setChallengeComplete(user, world, challenge, 20);
        File plData = new File(database, "ChallengesPlayerData");
        File checkPd = new File(plData, playerID + ".json");
        assertTrue(checkPd.exists());

        cm.wipeDatabase(false, "");

        assertFalse(check.exists());
        assertFalse(checkLv.exists());
        assertTrue(checkPd.exists());

        cm.wipeDatabase(true, "");
    }

    @Test
    void testWipePlayers() throws InterruptedException {
        this.testLoad();
        cm.setChallengeComplete(user, world, challenge, 20);
        cm.save();
        File plData = new File(database, "ChallengesPlayerData");
        File checkLv = new File(plData, playerID + ".json");
        assertTrue(checkLv.exists());
        cm.wipePlayers("");
    }

    @Test
    void testMigrateDatabase() {
        cm.migrateDatabase(user, world);
        verify(addon, never()).logError(anyString());
    }

    @Test
    void testSave() {
        cm.save();
        verify(addon, never()).logError(anyString());
    }

    @Test
    void testSaveChallenge() {
        cm.saveChallenge(challenge);
        File chDir = new File(database, "Challenge");
        File check = new File(chDir, cName + ".json");
        assertTrue(waitForFile(check));
        removeLine(check);
    }

    /**
     * Objects are saved asynchronously, so wait for the file to show up.
     */
    private boolean waitForFile(File file) {
        long deadline = System.nanoTime() + TimeUnit.SECONDS.toNanos(10);
        while (file.length() == 0 && System.nanoTime() < deadline) {
            LockSupport.parkNanos(TimeUnit.MILLISECONDS.toNanos(10));
        }
        return file.length() > 0;
    }

    private void removeLine(File inputFile) {
        File tempFile = new File("myTempFile.json");

        try (BufferedReader reader = new BufferedReader(new FileReader(inputFile))) {
            try (BufferedWriter writer = new BufferedWriter(new FileWriter(tempFile))) {
                String lineToRemove = "\"icon";
                String currentLine;

                while ((currentLine = reader.readLine()) != null) {
                    String trimmedLine = currentLine.trim();
                    if (trimmedLine.startsWith(lineToRemove)) continue;
                    writer.write(currentLine + System.lineSeparator());
                }
            }
        } catch (IOException e) {
            e.printStackTrace();
        }

        tempFile.renameTo(inputFile);
    }

    @Test
    void testSaveLevel() {
        cm.saveLevel(level);
        File chDir = new File(database, "ChallengeLevel");
        File check = new File(chDir, GAME_MODE_NAME + "_novice.json");
        assertTrue(waitForFile(check));
        removeLine(check);
    }

    @Test
    void testIsChallengeCompleteUserWorldChallenge() {
        assertFalse(cm.isChallengeComplete(user, world, challenge));
    }

    @Test
    void testIsChallengeCompleteUUIDWorldChallenge() {
        assertFalse(cm.isChallengeComplete(playerID, world, challenge));
    }

    @Test
    void testIsChallengeCompleteUUIDWorldString() {
        assertFalse(cm.isChallengeComplete(playerID, world, "Novice"));
    }

    @Test
    void testSetChallengeCompleteUserWorldChallengeInt() {
        cm.setChallengeComplete(user, world, challenge, 3);
        assertTrue(cm.isChallengeComplete(user, world, challenge));
        verify(pim).callEvent(any(ChallengeCompletedEvent.class));
    }

    @Test
    void testSetChallengeCompleteUUIDWorldChallengeInt() {
        cm.setChallengeComplete(playerID, world, challenge, 3);
        assertTrue(cm.isChallengeComplete(playerID, world, challenge));
        verify(pim).callEvent(any(ChallengeCompletedEvent.class));
    }

    @Test
    void testSetChallengeCompleteUUIDWorldChallengeUUID() {
        UUID adminID = UUID.randomUUID();
        cm.setChallengeComplete(playerID, world, challenge, adminID);
        assertTrue(cm.isChallengeComplete(playerID, world, challenge));
        verify(pim).callEvent(any(ChallengeCompletedEvent.class));
    }

    @Test
    void testResetChallenge() {
        cm.setChallengeComplete(user, world, challenge, 3);
        assertTrue(cm.isChallengeComplete(user, world, challenge));
        cm.resetChallenge(playerID, world, challenge, playerID);
        assertFalse(cm.isChallengeComplete(user, world, challenge));
        verify(pim).callEvent(any(ChallengeResetEvent.class));
    }

    /**
     * A player whose challenge was reset does not have to wait for the cooldown.
     */
    @Test
    void testResetChallengeClearsCooldown() {
        challenge.setTimeout(86_400_000L);
        cm.setChallengeComplete(user, world, challenge, 1);
        assertTrue(cm.isBreachingTimeOut(user, world, challenge));

        cm.resetChallenge(playerID, world, challenge, playerID);

        assertFalse(cm.isBreachingTimeOut(user, world, challenge));
        assertEquals(0L, cm.getLastCompletionDate(user, world, challenge));
    }

    /**
     * Runs scheduled tasks straight away.
     */
    private void runTasksNow() {
        BukkitScheduler scheduler = mock(BukkitScheduler.class);
        mockedBukkit.when(Bukkit::getScheduler).thenReturn(scheduler);
        Answer<Object> runNow = inv -> {
            inv.getArgument(1, Runnable.class).run();
            return null;
        };
        when(scheduler.runTaskAsynchronously(any(), any(Runnable.class))).thenAnswer(runNow);
        when(scheduler.runTask(any(), any(Runnable.class))).thenAnswer(runNow);
    }

    @SuppressWarnings("unchecked")
    private Database<ChallengesPlayerData> mockPlayersDatabase() throws ReflectiveOperationException {
        Database<ChallengesPlayerData> db = mock(Database.class);
        Field field = ChallengesManager.class.getDeclaredField("playersDatabase");
        field.setAccessible(true);
        field.set(cm, db);
        return db;
    }

    /**
     * If the stored data cannot be read the caller is told, and nothing is reset.
     */
    @Test
    void testResetChallengeForEveryoneDatabaseFailure() throws Exception {
        this.runTasksNow();
        this.testSaveChallenge();
        cm.setChallengeComplete(user, world, challenge, 1);
        when(this.mockPlayersDatabase().loadObjects()).thenThrow(new IllegalStateException("no database"));

        CompletableFuture<Integer> result = cm.resetChallengeForEveryone(challenge, playerID);

        CompletionException e = assertThrows(CompletionException.class, result::join);
        assertEquals("no database", e.getCause().getMessage());
        assertTrue(cm.isChallengeComplete(user, world, challenge));
        verify(pim, never()).callEvent(any(ChallengeResetEvent.class));
    }

    /**
     * Records of islands that have no owner or are gone are still reset, but there is nobody to report.
     */
    @Test
    void testResetChallengeForEveryoneWithoutOwner() throws Exception {
        this.runTasksNow();
        IslandsManager islands = mock(IslandsManager.class);
        when(addon.getIslands()).thenReturn(islands);
        ChallengesPlayerData unowned = new ChallengesPlayerData(GAME_MODE_NAME + "-unowned");
        unowned.addChallengeDone(cName, 1);
        when(islands.isIslandId(unowned.getUniqueId())).thenReturn(true);
        when(islands.getIslandById(unowned.getUniqueId(), false)).thenReturn(Optional.of(mock(Island.class)));
        ChallengesPlayerData gone = new ChallengesPlayerData(GAME_MODE_NAME + "-gone");
        gone.addChallengeDone(cName, 1);
        when(this.mockPlayersDatabase().loadObjects()).thenReturn(List.of(unowned, gone));

        assertEquals(2, cm.resetChallengeForEveryone(challenge, playerID).join());

        assertFalse(unowned.isChallengeDone(cName));
        assertFalse(gone.isChallengeDone(cName));
        assertEquals(playerID.toString(), gone.getHistory().getFirst().getData().get("admin-id"));
        verify(pim, never()).callEvent(any(ChallengeResetEvent.class));
    }

    @Test
    void testResetChallengeForEveryoneWithoutHistory() throws Exception {
        this.runTasksNow();
        settings.setStoreHistory(false);
        IslandsManager islandsManager = mock(IslandsManager.class);
        when(addon.getIslands()).thenReturn(islandsManager);
        ChallengesPlayerData offline = new ChallengesPlayerData(UUID.randomUUID().toString());
        offline.addChallengeDone(cName, 1);
        when(this.mockPlayersDatabase().loadObjects()).thenReturn(List.of(offline));

        assertEquals(1, cm.resetChallengeForEveryone(challenge, null).join());

        assertFalse(offline.isChallengeDone(cName));
        assertTrue(offline.getHistory().isEmpty());
    }

    /**
     * One player is in memory, one is only in the database, and one has completed something else.
     */
    @Test
    void testResetChallengeForEveryone() throws Exception {
        this.runTasksNow();

        this.testSaveChallenge();
        cm.setChallengeComplete(user, world, challenge, 2);
        assertTrue(cm.isChallengeComplete(user, world, challenge));

        IslandsManager islands = mock(IslandsManager.class);
        when(addon.getIslands()).thenReturn(islands);
        String islandID = GAME_MODE_NAME + UUID.randomUUID();
        Island island = mock(Island.class);
        UUID ownerID = UUID.randomUUID();
        when(island.getOwner()).thenReturn(ownerID);
        when(islands.isIslandId(islandID)).thenReturn(true);
        when(islands.getIslandById(islandID, false)).thenReturn(Optional.of(island));
        ChallengesPlayerData islandData = new ChallengesPlayerData(islandID);
        islandData.addChallengeDone(cName, 1);

        UUID offlineID = UUID.randomUUID();
        ChallengesPlayerData offline = new ChallengesPlayerData(offlineID.toString());
        offline.addChallengeDone(cName, 1);
        offline.addChallengeDone(GAME_MODE_NAME + "_other", 1);
        ChallengesPlayerData unaffected = new ChallengesPlayerData(UUID.randomUUID().toString());
        unaffected.addChallengeDone(GAME_MODE_NAME + "_other", 1);
        // Out of date copy of the player in memory. It must not win.
        ChallengesPlayerData stale = new ChallengesPlayerData(playerID.toString());

        Database<ChallengesPlayerData> db = this.mockPlayersDatabase();
        when(db.loadObjects()).thenReturn(List.of(offline, unaffected, stale, islandData));

        assertEquals(3, cm.resetChallengeForEveryone(challenge, null).join());

        assertFalse(cm.isChallengeComplete(user, world, challenge));
        // Nobody is left waiting for the timeout
        assertEquals(0L, cm.getLastCompletionDate(user, world, challenge));
        assertFalse(offline.isChallengeDone(cName));
        assertTrue(offline.isChallengeDone(GAME_MODE_NAME + "_other"));
        assertEquals(1, offline.getHistory().size());
        verify(db).saveObjectAsync(offline);
        verify(db, never()).saveObjectAsync(unaffected);
        assertFalse(islandData.isChallengeDone(cName));
        // Islands are reported under their owner
        ArgumentCaptor<ChallengeResetEvent> events = ArgumentCaptor.forClass(ChallengeResetEvent.class);
        verify(pim, times(3)).callEvent(events.capture());
        assertEquals(Set.of(playerID, offlineID, ownerID),
            events.getAllValues().stream().map(ChallengeResetEvent::getPlayerUUID).collect(Collectors.toSet()));
    }

    @Test
    void testResetAllChallengesUserWorld() {
        cm.setChallengeComplete(user, world, challenge, 3);
        assertTrue(cm.isChallengeComplete(user, world, challenge));
        cm.resetAllChallenges(user, world);
        assertFalse(cm.isChallengeComplete(user, world, challenge));
        verify(pim).callEvent(any(ChallengeResetAllEvent.class));
    }

    @Test
    void testResetAllChallengesUUIDWorldUUID() {
        cm.setChallengeComplete(user, world, challenge, 3);
        assertTrue(cm.isChallengeComplete(user, world, challenge));
        cm.resetAllChallenges(playerID, world, playerID);
        assertFalse(cm.isChallengeComplete(user, world, challenge));
        verify(pim).callEvent(any(ChallengeResetAllEvent.class));
    }

    @Test
    void testGetChallengeTimesUserWorldChallenge() {
        assertEquals(0L, cm.getChallengeTimes(user, world, challenge));
        cm.setChallengeComplete(user, world, challenge, 6);
        assertEquals(6L, cm.getChallengeTimes(user, world, challenge));
    }

    @Test
    void testGetChallengeTimesUserWorldString() {
        assertEquals(0L, cm.getChallengeTimes(user, world, cName));
        cm.setChallengeComplete(user, world, challenge, 6);
        assertEquals(6L, cm.getChallengeTimes(user, world, cName));
    }

    @Test
    void testIsLevelCompleted() {
        assertFalse(cm.isLevelCompleted(user, world, level));
    }

    @Test
    void testIsLevelUnlocked() {
        assertFalse(cm.isLevelUnlocked(user, world, level));
        this.testLoadLevelNoOverwriteSilent();
        assertTrue(cm.isLevelUnlocked(user, world, level));
    }

    @Test
    void testSetLevelComplete() {
        assertFalse(cm.isLevelCompleted(user, world, level));
        cm.setLevelComplete(user, world, level);
        assertTrue(cm.isLevelCompleted(user, world, level));
        verify(pim).callEvent(any(LevelCompletedEvent.class));
    }

    @Test
    void testValidateLevelCompletion() {
        assertTrue(cm.validateLevelCompletion(user, world, level));
    }

    @Test
    void testGetChallengeLevelStatus() {
        this.testLoadLevelNoOverwriteSilent();
        LevelStatus cls = cm.getChallengeLevelStatus(playerID, world, level);
        assertEquals(0, cls.getNumberOfChallengesStillToDo());
        assertEquals(level, cls.getLevel());
        assertTrue(cls.isComplete());
        assertTrue(cls.isUnlocked());
        assertEquals("BSkyBlock_novice", cls.getLevel().getUniqueId());
    }

    @Test
    void testGetAllChallengeLevelStatus() {
        this.testLoadLevelNoOverwriteSilent();
        List<LevelStatus> list = cm.getAllChallengeLevelStatus(user, world);
        assertEquals(1, list.size());
        LevelStatus cls = list.getFirst();
        assertEquals(0, cls.getNumberOfChallengesStillToDo());
        assertEquals(level, cls.getLevel());
        assertTrue(cls.isComplete());
        assertTrue(cls.isUnlocked());
        assertEquals("BSkyBlock_novice", cls.getLevel().getUniqueId());
    }

    @Test
    void testGetAllChallengesNames() {
        assertTrue(cm.getAllChallengesNames(world).isEmpty());
        cm.saveChallenge(challenge);
        cm.loadChallenge(challenge, world, false, user, true);
        List<String> list = cm.getAllChallengesNames(world);
        assertFalse(list.isEmpty());
        assertEquals(cName, list.getFirst());
    }

    @Test
    void testGetAllChallenges() {
        assertTrue(cm.getAllChallenges(world).isEmpty());
        cm.saveChallenge(challenge);
        cm.loadChallenge(challenge, world, false, user, true);
        List<Challenge> list = cm.getAllChallenges(world);
        assertFalse(list.isEmpty());
        assertEquals(challenge, list.getFirst());
    }

    @Test
    void testGetFreeChallenges() {
        assertTrue(cm.getFreeChallenges(world).isEmpty());
        cm.saveChallenge(challenge);
        cm.loadChallenge(challenge, world, false, user, true);
        assertTrue(cm.getFreeChallenges(world).isEmpty());
        challenge.setLevel("");
        cm.saveChallenge(challenge);
        cm.loadChallenge(challenge, world, false, user, true);
        List<Challenge> list = cm.getFreeChallenges(world);
        assertFalse(list.isEmpty());
        assertEquals(challenge, list.getFirst());
    }

    @Test
    void testGetLevelChallenges() throws InterruptedException {
        assertTrue(cm.getLevelChallenges(level).isEmpty());
        this.testSaveLevel();
        this.testSaveChallenge();
        level.setChallenges(Collections.singleton(challenge.getUniqueId()));
        List<Challenge> list = cm.getLevelChallenges(level);
        assertFalse(list.isEmpty());
        assertEquals(challenge, list.getFirst());
    }

    @Test
    void testGetChallenge() throws InterruptedException {
        assertNull(cm.getChallenge(cName));
        this.testSaveLevel();
        this.testSaveChallenge();
        Challenge ch = cm.getChallenge(cName);
        assertNotNull(ch);
        assertEquals(cName, ch.getUniqueId());
    }

    @Test
    void testContainsChallenge() {
        assertFalse(cm.containsChallenge("no-such-challenge"));
    }

    @Test
    void testCreateChallenge() {
        @Nullable
        Challenge ch = cm.createChallenge("newChal", "newChal", ChallengeType.ISLAND_TYPE, new IslandRequirements());
        assertEquals(ChallengeType.ISLAND_TYPE, ch.getChallengeType());
        assertEquals("newChal", ch.getUniqueId());
    }

    @Test
    void testDeleteChallenge() throws InterruptedException {
        this.testSaveLevel();
        this.testSaveChallenge();
        Challenge ch = cm.getChallenge(cName);
        assertNotNull(ch);
        assertEquals(cName, ch.getUniqueId());
        cm.deleteChallenge(challenge);
        ch = cm.getChallenge(cName);
        assertNull(ch);
    }

    @Test
    void testGetLevels() {
        this.testGetLevelString();
        List<ChallengeLevel> lvs = cm.getLevels(world);
        assertFalse(lvs.isEmpty());
        assertEquals(level, lvs.getFirst());
    }

    @Test
    void testGetLevelChallenge() {
        this.testGetLevelString();
        assertEquals(level, cm.getLevel(challenge));
    }

    @Test
    void testGetLevelString() {
        assertNull(cm.getLevel("dss"));
        cm.saveLevel(level);
        cm.loadLevel(level, world, false, user, true);
        assertEquals(level, cm.getLevel(levelName));
    }

    @Test
    void testContainsLevel() {
        this.testGetLevelString();
        assertFalse(cm.containsLevel("sdsd"));
        assertTrue(cm.containsLevel(levelName));
    }

    @Test
    void testAddChallengeToLevel() throws InterruptedException {
        this.testLoad();
        cm.deleteChallenge(challenge);
        assertFalse(cm.containsChallenge(cName));
        cm.addChallengeToLevel(challenge, level);
        assertEquals(level, cm.getLevel(challenge));
    }

    @Test
    void testRemoveChallengeFromLevel() throws InterruptedException {
        this.testAddChallengeToLevel();
        cm.removeChallengeFromLevel(challenge, level);
        assertFalse(cm.containsChallenge(cName));
    }

    @Test
    void testCreateLevel() {
        @Nullable
        ChallengeLevel cl = cm.createLevel("Expert", "Expert", world);
        assertEquals("Expert", cl.getUniqueId());
        assertEquals(world.getName(), cl.getWorld());
    }

    @Test
    void testDeleteChallengeLevel() throws InterruptedException {
        this.testAddChallengeToLevel();
        assertTrue(cm.containsLevel(levelName));
        cm.deleteChallengeLevel(level);
        assertFalse(cm.containsLevel(levelName));
    }

    @Test
    void testHasAnyChallengeDataWorld() throws InterruptedException {
        assertFalse(cm.hasAnyChallengeData(world));
        this.testLoad();
        assertTrue(cm.hasAnyChallengeData(world));
    }

    @Test
    void testHasAnyChallengeDataString() throws InterruptedException {
        assertFalse(cm.hasAnyChallengeData("BSkyBlock"));
        this.testLoad();
        assertTrue(cm.hasAnyChallengeData("BSkyBlock"));
    }

    // -------------------------------------------------------------------------
    // Section: getStatisticData tests
    // -------------------------------------------------------------------------

    @Test
    void testGetStatisticDataPlayerOnly() {
        Player mockPlayer = mock(Player.class);
        when(mockPlayer.getStatistic(Statistic.JUMP)).thenReturn(42);
        when(user.getPlayer()).thenReturn(mockPlayer);

        assertEquals(42, cm.getStatisticData(user, world, Statistic.JUMP));
    }

    @Test
    void testGetStatisticDataIslandAggregation() {
        settings.setStoreAsIslandData(true);

        IslandsManager islandsManager = mock(IslandsManager.class);
        when(addon.getIslands()).thenReturn(islandsManager);
        Island island = mock(Island.class);
        when(islandsManager.getIsland(any(World.class), any(User.class))).thenReturn(island);

        UUID member1 = UUID.randomUUID();
        UUID member2 = UUID.randomUUID();
        when(island.getMemberSet()).thenReturn(ImmutableSet.of(member1, member2));

        Player p1 = mock(Player.class);
        Player p2 = mock(Player.class);
        when(p1.getStatistic(Statistic.JUMP)).thenReturn(10);
        when(p2.getStatistic(Statistic.JUMP)).thenReturn(15);

        mockedBukkit.when(() -> Bukkit.getPlayer(member1)).thenReturn(p1);
        mockedBukkit.when(() -> Bukkit.getPlayer(member2)).thenReturn(p2);

        assertEquals(25, cm.getStatisticData(user, world, Statistic.JUMP));
    }

    @Test
    void testGetStatisticDataIslandNoIsland() {
        settings.setStoreAsIslandData(true);

        IslandsManager islandsManager = mock(IslandsManager.class);
        when(addon.getIslands()).thenReturn(islandsManager);
        when(islandsManager.getIsland(any(World.class), any(User.class))).thenReturn(null);

        assertEquals(0, cm.getStatisticData(user, world, Statistic.JUMP));
    }

    @Test
    void testGetStatisticDataMaterialPlayerOnly() {
        Player mockPlayer = mock(Player.class);
        when(mockPlayer.getStatistic(Statistic.MINE_BLOCK, Material.DIAMOND_ORE)).thenReturn(100);
        when(user.getPlayer()).thenReturn(mockPlayer);

        assertEquals(100, cm.getStatisticData(user, world, Statistic.MINE_BLOCK, Material.DIAMOND_ORE));
    }

    @Test
    void testGetStatisticDataMaterialIslandAggregation() {
        settings.setStoreAsIslandData(true);

        IslandsManager islandsManager = mock(IslandsManager.class);
        when(addon.getIslands()).thenReturn(islandsManager);
        Island island = mock(Island.class);
        when(islandsManager.getIsland(any(World.class), any(User.class))).thenReturn(island);

        UUID member1 = UUID.randomUUID();
        when(island.getMemberSet()).thenReturn(ImmutableSet.of(member1));

        Player p1 = mock(Player.class);
        when(p1.getStatistic(Statistic.MINE_BLOCK, Material.DIAMOND_ORE)).thenReturn(50);
        mockedBukkit.when(() -> Bukkit.getPlayer(member1)).thenReturn(p1);

        assertEquals(50, cm.getStatisticData(user, world, Statistic.MINE_BLOCK, Material.DIAMOND_ORE));
    }

    @Test
    void testGetStatisticDataEntityPlayerOnly() {
        Player mockPlayer = mock(Player.class);
        when(mockPlayer.getStatistic(Statistic.KILL_ENTITY, EntityType.ZOMBIE)).thenReturn(77);
        when(user.getPlayer()).thenReturn(mockPlayer);

        assertEquals(77, cm.getStatisticData(user, world, Statistic.KILL_ENTITY, EntityType.ZOMBIE));
    }

    @Test
    void testGetStatisticDataEntityIslandAggregation() {
        settings.setStoreAsIslandData(true);

        IslandsManager islandsManager = mock(IslandsManager.class);
        when(addon.getIslands()).thenReturn(islandsManager);
        Island island = mock(Island.class);
        when(islandsManager.getIsland(any(World.class), any(User.class))).thenReturn(island);

        UUID member1 = UUID.randomUUID();
        UUID member2 = UUID.randomUUID();
        when(island.getMemberSet()).thenReturn(ImmutableSet.of(member1, member2));

        Player p1 = mock(Player.class);
        Player p2 = mock(Player.class);
        when(p1.getStatistic(Statistic.KILL_ENTITY, EntityType.ZOMBIE)).thenReturn(20);
        when(p2.getStatistic(Statistic.KILL_ENTITY, EntityType.ZOMBIE)).thenReturn(30);
        mockedBukkit.when(() -> Bukkit.getPlayer(member1)).thenReturn(p1);
        mockedBukkit.when(() -> Bukkit.getPlayer(member2)).thenReturn(p2);

        assertEquals(50, cm.getStatisticData(user, world, Statistic.KILL_ENTITY, EntityType.ZOMBIE));
    }

    @Test
    void testGetStatisticDataIslandOfflineMemberFiltered() {
        settings.setStoreAsIslandData(true);

        IslandsManager islandsManager = mock(IslandsManager.class);
        when(addon.getIslands()).thenReturn(islandsManager);
        Island island = mock(Island.class);
        when(islandsManager.getIsland(any(World.class), any(User.class))).thenReturn(island);

        UUID onlineMember = UUID.randomUUID();
        UUID offlineMember = UUID.randomUUID();
        when(island.getMemberSet()).thenReturn(ImmutableSet.of(onlineMember, offlineMember));

        Player p1 = mock(Player.class);
        when(p1.getStatistic(Statistic.JUMP)).thenReturn(10);
        mockedBukkit.when(() -> Bukkit.getPlayer(onlineMember)).thenReturn(p1);
        // offlineMember returns null from Bukkit.getPlayer()
        mockedBukkit.when(() -> Bukkit.getPlayer(offlineMember)).thenReturn(null);

        // Only the online member's stat should count
        assertEquals(10, cm.getStatisticData(user, world, Statistic.JUMP));
    }

    // -------------------------------------------------------------------------
    // Section: isBreachingTimeOut / getLastCompletionDate tests
    // -------------------------------------------------------------------------

    @Test
    void testIsBreachingTimeOutNoTimeout() {
        challenge.setTimeout(0);
        assertFalse(cm.isBreachingTimeOut(user, world, challenge));
    }

    @Test
    void testIsBreachingTimeOutNeverCompleted() {
        challenge.setTimeout(60000);
        // Never completed => lastCompletionDate=0 => 0+60000 < currentTimeMillis => false
        assertFalse(cm.isBreachingTimeOut(user, world, challenge));
    }

    @Test
    void testIsBreachingTimeOutRecentCompletion() {
        challenge.setTimeout(600000); // 10 minutes
        cm.loadChallenge(challenge, world, false, user, true);
        cm.setChallengeComplete(user, world, challenge, 1);

        // Just completed => lastCompletionDate ~ now => now < now + 600000 => true
        assertTrue(cm.isBreachingTimeOut(user, world, challenge));
    }

    @Test
    void testGetLastCompletionDateNeverCompleted() {
        assertEquals(0L, cm.getLastCompletionDate(user, world, challenge));
    }

    @Test
    void testGetLastCompletionDateAfterCompletion() {
        cm.loadChallenge(challenge, world, false, user, true);
        long before = System.currentTimeMillis();
        cm.setChallengeComplete(user, world, challenge, 1);
        long after = System.currentTimeMillis();

        long lastDate = cm.getLastCompletionDate(user, world, challenge);
        assertTrue(lastDate >= before && lastDate <= after,
                "Last completion date should be between before and after timestamps");
    }

    // -------------------------------------------------------------------------
    // Section: Level query tests
    // -------------------------------------------------------------------------

    @Test
    void testGetLevelNamesEmpty() {
        assertTrue(cm.getLevelNames(world).isEmpty());
    }

    @Test
    void testGetLevelNamesWithLevel() {
        cm.loadLevel(level, world, false, user, true);
        List<String> names = cm.getLevelNames(world);
        assertEquals(1, names.size());
        assertEquals(levelName, names.getFirst());
    }

    @Test
    void testGetLevelCount() {
        assertEquals(0, cm.getLevelCount(world));
        cm.loadLevel(level, world, false, user, true);
        assertEquals(1, cm.getLevelCount(world));
    }

    @Test
    void testIsLastLevelSingleLevel() {
        cm.loadLevel(level, world, false, user, true);
        assertTrue(cm.isLastLevel(level, world));
    }

    @Test
    void testIsLastLevelMultipleLevels() {
        cm.loadLevel(level, world, false, user, true);

        ChallengeLevel level2 = new ChallengeLevel();
        level2.setUniqueId(GAME_MODE_NAME + "_expert");
        level2.setFriendlyName("Expert");
        level2.setOrder(10);
        cm.loadLevel(level2, world, false, user, true);

        assertFalse(cm.isLastLevel(level, world));
        assertTrue(cm.isLastLevel(level2, world));
    }

    @Test
    void testGetLatestUnlockedLevelNoLevels() {
        assertNull(cm.getLatestUnlockedLevel(user, world));
    }

    @Test
    void testGetLatestUnlockedLevelSingleLevel() {
        cm.loadLevel(level, world, false, user, true);
        // With a single unlocked level, previousLevel is null for the first status
        ChallengeLevel result = cm.getLatestUnlockedLevel(user, world);
        assertNull(result);
    }

    // -------------------------------------------------------------------------
    // Section: Challenge/Level count tests
    // -------------------------------------------------------------------------

    @Test
    void testGetChallengeCountEmpty() {
        assertEquals(0, cm.getChallengeCount(world));
    }

    @Test
    void testGetChallengeCountWithChallenge() {
        challenge.setDeployed(true);
        cm.loadChallenge(challenge, world, false, user, true);
        assertEquals(1, cm.getChallengeCount(world));
    }

    @Test
    void testGetChallengeCountUndeployedExcluded() {
        challenge.setDeployed(false);
        settings.setIncludeUndeployed(false);
        cm.loadChallenge(challenge, world, false, user, true);
        assertEquals(0, cm.getChallengeCount(world));
    }

    @Test
    void testGetChallengeCountUndeployedIncluded() {
        challenge.setDeployed(false);
        settings.setIncludeUndeployed(true);
        cm.loadChallenge(challenge, world, false, user, true);
        assertEquals(1, cm.getChallengeCount(world));
    }

    @Test
    void testGetCompletedChallengeCountNone() {
        cm.loadChallenge(challenge, world, false, user, true);
        assertEquals(0L, cm.getCompletedChallengeCount(user, world));
    }

    @Test
    void testGetCompletedChallengeCountOne() {
        cm.loadChallenge(challenge, world, false, user, true);
        cm.setChallengeComplete(user, world, challenge, 1);
        assertEquals(1L, cm.getCompletedChallengeCount(user, world));
    }

    @Test
    void testGetTotalChallengeCompletionCountZero() {
        cm.loadChallenge(challenge, world, false, user, true);
        assertEquals(0L, cm.getTotalChallengeCompletionCount(user, world));
    }

    @Test
    void testGetTotalChallengeCompletionCountMultiple() {
        cm.loadChallenge(challenge, world, false, user, true);
        cm.setChallengeComplete(user, world, challenge, 5);
        assertEquals(5L, cm.getTotalChallengeCompletionCount(user, world));
    }

    @Test
    void testGetLevelCompletedChallengeCountNone() {
        cm.loadLevel(level, world, false, user, true);
        cm.loadChallenge(challenge, world, false, user, true);
        level.setChallenges(Collections.singleton(challenge.getUniqueId()));
        assertEquals(0L, cm.getLevelCompletedChallengeCount(user, world, level));
    }

    @Test
    void testGetLevelCompletedChallengeCountOne() {
        cm.loadLevel(level, world, false, user, true);
        cm.loadChallenge(challenge, world, false, user, true);
        level.setChallenges(Collections.singleton(challenge.getUniqueId()));
        cm.setChallengeComplete(user, world, challenge, 1);
        assertEquals(1L, cm.getLevelCompletedChallengeCount(user, world, level));
    }

    @Test
    void testGetCompletedLevelCountNone() {
        // A level with no challenges is considered complete, so with one empty level
        // the completed count is 1
        cm.loadLevel(level, world, false, user, true);
        assertEquals(1L, cm.getCompletedLevelCount(user, world));
    }

    @Test
    void testGetCompletedLevelCountOne() {
        cm.loadLevel(level, world, false, user, true);
        cm.setLevelComplete(user, world, level);
        assertEquals(1L, cm.getCompletedLevelCount(user, world));
    }

    @Test
    void testGetUnlockedLevelCountEmpty() {
        assertEquals(0L, cm.getUnlockedLevelCount(user, world));
    }

    @Test
    void testGetUnlockedLevelCountWithLevel() {
        cm.loadLevel(level, world, false, user, true);
        // First level is always unlocked
        assertEquals(1L, cm.getUnlockedLevelCount(user, world));
    }

}
