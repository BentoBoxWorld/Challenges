package world.bentobox.challenges.commands.admin;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyLong;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.ArgumentMatchers.contains;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import java.util.Arrays;
import java.util.Collections;
import java.util.List;
import java.util.Optional;
import java.util.UUID;
import java.util.concurrent.CompletableFuture;

import org.bukkit.Bukkit;
import org.bukkit.World;
import org.bukkit.scheduler.BukkitScheduler;
import org.bukkit.scheduler.BukkitTask;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.mockito.ArgumentCaptor;
import org.mockito.stubbing.Answer;

import world.bentobox.bentobox.api.user.User;
import world.bentobox.bentobox.util.Util;
import world.bentobox.challenges.database.object.Challenge;
import world.bentobox.challenges.utils.Constants;
import world.bentobox.challenges.utils.Utils;

class ResetCommandTest extends AdminCommandTestBase {

    private ResetCommand rc;
    private Challenge challenge;

    @BeforeEach
    void setUp() {
        challenge = mock(Challenge.class);
        when(challenge.getFriendlyName()).thenReturn("Test Challenge");
        when(chm.getChallenge(anyString())).thenReturn(challenge);

        rc = new ResetCommand(addon, parentCmd);
    }

    @Test
    void testSetup() {
        assertEquals("bskyblock.reset", rc.getPermission());
        assertEquals("challenges.commands.admin.reset.parameters", rc.getParameters());
        assertEquals("challenges.commands.admin.reset.description", rc.getDescription());
    }

    // --- execute: no args ---

    @Test
    void testExecuteNoArgsPlayer() {
        assertFalse(rc.execute(user, "reset", Collections.emptyList()));
        mockedUtils.verify(() ->
                Utils.sendMessage(eq(user), any(World.class),
                        eq(Constants.ERRORS + "no-name")));
    }

    @Test
    void testExecuteNoArgsConsole() {
        when(user.isPlayer()).thenReturn(false);
        assertFalse(rc.execute(user, "reset", Collections.emptyList()));
        verify(addon).logError("Missing parameters");
    }

    // --- execute: one arg (missing challenge/all) ---

    @Test
    void testExecuteOneArgPlayer() {
        assertFalse(rc.execute(user, "reset", List.of("someplayer")));
        mockedUtils.verify(() ->
                Utils.sendMessage(eq(user), any(World.class),
                        eq(Constants.ERRORS + "missing-arguments")));
    }

    // --- execute: unknown player ---

    @Test
    void testExecuteUnknownPlayer() {
        when(pm.getUUID(anyString())).thenReturn(null);
        assertFalse(rc.execute(user, "reset", Arrays.asList("unknown", "mychal")));
    }

    @Test
    void testExecuteUnknownPlayerConsole() {
        when(user.isPlayer()).thenReturn(false);
        when(pm.getUUID(anyString())).thenReturn(null);
        assertFalse(rc.execute(user, "reset", Arrays.asList("unknown", "mychal")));
        verify(addon).logError("Unknown player name unknown");
    }

    // --- execute: reset all ---

    @Test
    void testExecuteResetAll() {
        UUID targetUUID = UUID.randomUUID();
        when(pm.getUUID("tastybento")).thenReturn(targetUUID);

        assertTrue(rc.execute(user, "reset", Arrays.asList("tastybento", "all")));
        verify(chm).resetAllChallenges(eq(targetUUID), any(World.class), eq(userUUID));
    }

    @Test
    void testExecuteResetAllConsole() {
        when(user.isPlayer()).thenReturn(false);
        UUID targetUUID = UUID.randomUUID();
        when(pm.getUUID("tastybento")).thenReturn(targetUUID);

        assertTrue(rc.execute(user, "reset", Arrays.asList("tastybento", "all")));
        verify(chm).resetAllChallenges(eq(targetUUID), any(World.class), eq(userUUID));
    }

    // --- execute: unknown challenge ---

    @Test
    void testExecuteUnknownChallenge() {
        UUID targetUUID = UUID.randomUUID();
        when(pm.getUUID("tastybento")).thenReturn(targetUUID);
        when(chm.getChallenge(anyString())).thenReturn(null);

        assertFalse(rc.execute(user, "reset", Arrays.asList("tastybento", "badchal")));
        mockedUtils.verify(() ->
                Utils.sendMessage(eq(user), any(World.class),
                        eq(Constants.ERRORS + "unknown-challenge")));
    }

    @Test
    void testExecuteUnknownChallengeConsole() {
        when(user.isPlayer()).thenReturn(false);
        UUID targetUUID = UUID.randomUUID();
        when(pm.getUUID("tastybento")).thenReturn(targetUUID);
        when(chm.getChallenge(anyString())).thenReturn(null);

        assertFalse(rc.execute(user, "reset", Arrays.asList("tastybento", "badchal")));
        verify(addon).logError("Unknown challenge badchal");
    }

    // --- execute: challenge completed -> reset ---

    @Test
    void testExecuteResetCompletedChallenge() {
        UUID targetUUID = UUID.randomUUID();
        when(pm.getUUID("tastybento")).thenReturn(targetUUID);
        when(chm.isChallengeComplete(any(UUID.class), any(World.class), any(Challenge.class))).thenReturn(true);

        assertTrue(rc.execute(user, "reset", Arrays.asList("tastybento", "mychal")));
        verify(chm).resetChallenge(eq(targetUUID), any(World.class), eq(challenge), eq(userUUID));
    }

    @Test
    void testExecuteResetCompletedChallengeConsole() {
        when(user.isPlayer()).thenReturn(false);
        UUID targetUUID = UUID.randomUUID();
        when(pm.getUUID("tastybento")).thenReturn(targetUUID);
        when(chm.isChallengeComplete(any(UUID.class), any(World.class), any(Challenge.class))).thenReturn(true);

        assertTrue(rc.execute(user, "reset", Arrays.asList("tastybento", "mychal")));
        verify(chm).resetChallenge(eq(targetUUID), any(World.class), eq(challenge), eq(userUUID));
    }

    // --- execute: challenge not completed ---

    @Test
    void testExecuteResetNotCompletedChallenge() {
        UUID targetUUID = UUID.randomUUID();
        when(pm.getUUID("tastybento")).thenReturn(targetUUID);
        when(chm.isChallengeComplete(any(UUID.class), any(World.class), any(Challenge.class))).thenReturn(false);

        assertTrue(rc.execute(user, "reset", Arrays.asList("tastybento", "mychal")));
        verify(chm, never()).resetChallenge(any(), any(), any(), any());
        mockedUtils.verify(() ->
                Utils.sendMessage(eq(user), any(World.class),
                        eq(Constants.MESSAGES + "not-completed")));
    }

    @Test
    void testExecuteResetNotCompletedConsole() {
        when(user.isPlayer()).thenReturn(false);
        UUID targetUUID = UUID.randomUUID();
        when(pm.getUUID("tastybento")).thenReturn(targetUUID);
        when(chm.isChallengeComplete(any(UUID.class), any(World.class), any(Challenge.class))).thenReturn(false);

        assertTrue(rc.execute(user, "reset", Arrays.asList("tastybento", "mychal")));
        verify(addon).log("Challenge is not completed yet");
    }

    // --- tabComplete ---

    @Test
    void testTabCompletePlayerNames() {
        mockedUtil.when(() -> Util.getOnlinePlayerList(any(User.class))).thenReturn(List.of("alice", "bob"));
        Optional<List<String>> result = rc.tabComplete(user, "reset", Arrays.asList("reset", "x", "a"));
        assertTrue(result.isPresent());
        assertTrue(result.get().contains("alice"));
    }

    @Test
    void testTabCompleteChallengeNamesAndAll() {
        when(chm.getAllChallengesNames(any())).thenReturn(List.of("BSkyBlock_mychal"));
        mockedUtil.when(() -> Util.tabLimit(any(), any()))
                .thenAnswer((Answer<List<String>>) inv -> inv.getArgument(0, List.class));
        Optional<List<String>> result = rc.tabComplete(user, "reset", Arrays.asList("reset", "x", "alice", "m"));
        assertTrue(result.isPresent());
        assertTrue(result.get().contains("mychal"));
        assertTrue(result.get().contains("all"));
    }

    @Test
    void testTabCompleteDefault() {
        mockedUtil.when(() -> Util.tabLimit(any(), any()))
                .thenAnswer((Answer<List<String>>) inv -> inv.getArgument(0, List.class));
        Optional<List<String>> result = rc.tabComplete(user, "reset",
                Arrays.asList("reset", "x", "alice", "chal", "extra"));
        assertTrue(result.isPresent());
        assertEquals("help", result.get().getFirst());
    }

    // --- execute: everyone ---

    @Test
    void testExecuteEveryoneConsole() {
        when(user.isPlayer()).thenReturn(false);
        when(chm.resetChallengeForEveryone(any(), any())).thenReturn(CompletableFuture.completedFuture(3));

        assertTrue(rc.execute(user, "reset", List.of("*", "mychal")));
        verify(chm).getChallenge("BSkyBlock_mychal");
        verify(chm).resetChallengeForEveryone(challenge, userUUID);
        verify(addon).log("Challenge Test Challenge was reset for everyone who completed it: 3");
    }

    @Test
    void testExecuteEveryoneFailureIsLogged() {
        when(user.isPlayer()).thenReturn(false);
        when(chm.resetChallengeForEveryone(any(), any()))
                .thenReturn(CompletableFuture.failedFuture(new IllegalStateException("no database")));

        assertTrue(rc.execute(user, "reset", List.of("*", "mychal")));
        verify(addon).logError(contains("no database"));
        verify(addon, never()).log(anyString());
    }

    /** A player has to confirm, so nothing may be reset straight away */
    @Test
    void testExecuteEveryonePlayerIsAskedFirst() {
        world.bentobox.bentobox.Settings bbSettings = new world.bentobox.bentobox.Settings();
        bbSettings.setDialogConfirmations(false);
        when(plugin.getSettings()).thenReturn(bbSettings);
        when(user.getTranslation(any(World.class), anyString(), any(String[].class))).thenReturn("Are you sure?");

        assertTrue(rc.execute(user, "reset", List.of("*", "mychal")));
        verify(user).sendRawMessage("Are you sure?");
        verify(user).sendMessage(eq("commands.confirmation.confirm"), any(String[].class));
        verify(chm, never()).resetChallengeForEveryone(any(), any());
    }

    /** Runs the command twice as a player, which confirms it when dialogs are off, and runs the result */
    private void resetEveryoneAsPlayer() {
        world.bentobox.bentobox.Settings bbSettings = new world.bentobox.bentobox.Settings();
        bbSettings.setDialogConfirmations(false);
        when(plugin.getSettings()).thenReturn(bbSettings);
        when(user.getTranslation(any(World.class), anyString(), any(String[].class))).thenReturn("Are you sure?");
        BukkitScheduler scheduler = mock(BukkitScheduler.class);
        mockedBukkit.when(Bukkit::getScheduler).thenReturn(scheduler);
        BukkitTask task = mock(BukkitTask.class);
        when(scheduler.runTaskLater(any(), any(Runnable.class), anyLong())).thenReturn(task);

        assertTrue(rc.execute(user, "reset", List.of("*", "mychal")));
        verify(chm, never()).resetChallengeForEveryone(any(), any());
        assertTrue(rc.execute(user, "reset", List.of("*", "mychal")));

        ArgumentCaptor<Runnable> confirmed = ArgumentCaptor.forClass(Runnable.class);
        verify(scheduler).runTask(any(), confirmed.capture());
        confirmed.getValue().run();
        verify(chm).resetChallengeForEveryone(challenge, userUUID);
    }

    @Test
    void testExecuteEveryonePlayerConfirms() {
        when(chm.resetChallengeForEveryone(any(), any())).thenReturn(CompletableFuture.completedFuture(3));

        resetEveryoneAsPlayer();

        mockedUtils.verify(() -> Utils.sendMessage(user, world, Constants.MESSAGES + "reset-everyone",
                Constants.PARAMETER_NAME, "Test Challenge", Constants.PARAMETER_NUMBER, "3"));
    }

    @Test
    void testExecuteEveryonePlayerIsToldOfFailure() {
        when(chm.resetChallengeForEveryone(any(), any()))
                .thenReturn(CompletableFuture.failedFuture(new IllegalStateException("no database")));

        resetEveryoneAsPlayer();

        verify(addon).logError(contains("no database"));
        verify(user).sendMessage("general.errors.general");
    }

    @Test
    void testExecuteEveryoneUnknownChallengeConsole() {
        when(user.isPlayer()).thenReturn(false);
        when(chm.getChallenge(anyString())).thenReturn(null);

        assertFalse(rc.execute(user, "reset", List.of("*", "badchal")));
        verify(addon).logError("Unknown challenge badchal");
        verify(chm, never()).resetChallengeForEveryone(any(), any());
    }

    @Test
    void testExecuteEveryoneUnknownChallenge() {
        when(chm.getChallenge(anyString())).thenReturn(null);

        assertFalse(rc.execute(user, "reset", List.of("*", "all")));
        mockedUtils.verify(() ->
                Utils.sendMessage(eq(user), any(World.class),
                        eq(Constants.ERRORS + "unknown-challenge")));
        verify(chm, never()).resetChallengeForEveryone(any(), any());
    }

    @Test
    void testExecuteAllMeansEveryoneWhenNoSuchPlayer() {
        when(user.isPlayer()).thenReturn(false);
        when(pm.getUUID("all")).thenReturn(null);
        when(chm.resetChallengeForEveryone(any(), any())).thenReturn(CompletableFuture.completedFuture(0));

        assertTrue(rc.execute(user, "reset", List.of("all", "mychal")));
        verify(chm).resetChallengeForEveryone(challenge, userUUID);
    }

    @Test
    void testExecutePlayerNamedAll() {
        UUID targetUUID = UUID.randomUUID();
        when(pm.getUUID("all")).thenReturn(targetUUID);
        when(chm.isChallengeComplete(any(UUID.class), any(World.class), any(Challenge.class))).thenReturn(true);

        assertTrue(rc.execute(user, "reset", List.of("all", "mychal")));
        verify(chm).resetChallenge(eq(targetUUID), any(World.class), eq(challenge), eq(userUUID));
        verify(chm, never()).resetChallengeForEveryone(any(), any());
    }

    @Test
    void testTabCompleteEveryone() {
        when(chm.getAllChallengesNames(any())).thenReturn(List.of("BSkyBlock_mychal"));
        mockedUtil.when(() -> Util.getOnlinePlayerList(any(User.class))).thenReturn(List.of("alice"));
        mockedUtil.when(() -> Util.tabLimit(any(), any()))
                .thenAnswer((Answer<List<String>>) inv -> inv.getArgument(0, List.class));

        assertEquals(List.of("alice", "*"),
                rc.tabComplete(user, "reset", List.of("reset", "x", "")).orElseThrow());
        assertEquals(List.of("mychal"),
                rc.tabComplete(user, "reset", List.of("reset", "x", "*", "")).orElseThrow());
    }
}
