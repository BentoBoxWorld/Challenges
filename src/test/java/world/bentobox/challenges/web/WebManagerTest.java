package world.bentobox.challenges.web;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyLong;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.ArgumentMatchers.contains;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.doThrow;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import java.nio.charset.StandardCharsets;
import java.util.Base64;
import java.util.Optional;

import org.bukkit.scheduler.BukkitScheduler;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.mockito.ArgumentCaptor;
import org.mockito.Mockito;

import com.google.gson.JsonParser;

import world.bentobox.bentobox.api.github.GitHubWebAPI;
import world.bentobox.bentobox.BentoBox;
import world.bentobox.bentobox.Settings;
import world.bentobox.challenges.ChallengesAddon;
import world.bentobox.challenges.managers.ChallengesImportManager;
import world.bentobox.challenges.web.WebManager.CatalogState;
import world.bentobox.challenges.web.object.LibraryEntry;

/**
 * Tests {@link WebManager}.
 */
class WebManagerTest {

    private ChallengesAddon addon;
    private BentoBox plugin;
    private Settings settings;
    private BukkitScheduler scheduler;
    private GitHubWebAPI gitHub;

    @BeforeEach
    void setUp() {
        addon = mock(ChallengesAddon.class);
        plugin = mock(BentoBox.class, Mockito.RETURNS_DEEP_STUBS);
        settings = mock(Settings.class);
        scheduler = mock(BukkitScheduler.class);
        gitHub = mock(GitHubWebAPI.class, Mockito.RETURNS_DEEP_STUBS);
        when(addon.getPlugin()).thenReturn(plugin);
        when(plugin.getSettings()).thenReturn(settings);
        when(plugin.getServer().getScheduler()).thenReturn(scheduler);
        when(plugin.getWebManager().getGitHub()).thenReturn(Optional.of(gitHub));
    }

    private static String entry(String name, String repository) {
        return """
            {"name": "%s", "icon": "BOOK", "description": "Text", "repository": "%s", "language": "en-US",
             "slot": 1, "for": "BSkyBlock", "author": "Me", "version": "1"}""".formatted(name, repository);
    }

    private void content(String path, String content) throws Exception {
        // GitHub sends Base64 in several lines
        String encoded = Base64.getMimeEncoder(20, new byte[] {'\n'}).
            encodeToString(content.getBytes(StandardCharsets.UTF_8));
        when(gitHub.getRepository("BentoBoxWorld", "weblink").getContent(path).getContent()).thenReturn(encoded);
    }

    @Test
    void testDownloadsAreOff() {
        WebManager webManager = new WebManager(addon);

        assertEquals(CatalogState.IDLE, webManager.getCatalogState());
        Mockito.verifyNoInteractions(scheduler);
    }

    @Test
    void testDownloadOnce() throws Exception {
        when(settings.isGithubDownloadData()).thenReturn(true);
        content("challenges/catalog.json", "{\"challenges\": [" + entry("One", "one") + "]}");
        WebManager webManager = new WebManager(addon);

        ArgumentCaptor<Runnable> download = ArgumentCaptor.forClass(Runnable.class);
        verify(scheduler).runTaskLaterAsynchronously(eq(plugin), download.capture(), eq(600L));
        verify(scheduler, never()).runTaskTimerAsynchronously(any(), any(Runnable.class), anyLong(), anyLong());
        download.getValue().run();
        assertEquals(1, webManager.getLibraryEntries().size());
    }

    /**
     * GitHub is asked once an hour at most.
     */
    @Test
    void testDownloadInterval() throws Exception {
        when(settings.isGithubDownloadData()).thenReturn(true);
        content("challenges/catalog.json", "{\"challenges\": [" + entry("One", "one") + "]}");
        when(settings.getGithubConnectionInterval()).thenReturn(5);
        WebManager webManager = new WebManager(addon);

        ArgumentCaptor<Runnable> download = ArgumentCaptor.forClass(Runnable.class);
        verify(scheduler).runTaskTimerAsynchronously(eq(plugin), download.capture(), eq(600L), eq(60 * 60 * 20L));
        download.getValue().run();
        assertEquals(1, webManager.getLibraryEntries().size());

        when(settings.getGithubConnectionInterval()).thenReturn(120);
        new WebManager(addon);
        verify(scheduler).runTaskTimerAsynchronously(eq(plugin), any(Runnable.class), eq(600L), eq(120 * 60 * 20L));
    }

    @Test
    void testBadEntriesAreSkipped() throws Exception {
        when(settings.isLogGithubDownloadData()).thenReturn(true);
        content("challenges/catalog.json", "{\"challenges\": [" + entry("One", "one") + "," + entry("No repository", "")
            + ", {\"name\": \"Broken\"}]}");
        WebManager webManager = new WebManager(addon);

        webManager.requestCatalogGitHubData(false);

        assertEquals(CatalogState.READY, webManager.getCatalogState());
        assertEquals("One", webManager.getLibraryEntries().stream().map(LibraryEntry::name).reduce("", String::concat));
        verify(addon).logWarning(contains("missing 'repository'"));
        verify(addon).logWarning(contains("malformed"));

        webManager.requestCatalogGitHubData(false);
        assertEquals(2, webManager.getLibraryEntries().size());
        webManager.requestCatalogGitHubData(true);
        assertEquals(1, webManager.getLibraryEntries().size());
    }

    @Test
    void testFailedDownload() throws Exception {
        WebManager webManager = new WebManager(addon);
        doThrow(new IllegalStateException("No connection")).when(gitHub).getRepository(anyString(), anyString());

        webManager.requestCatalogGitHubData(true);

        assertEquals(CatalogState.READY, webManager.getCatalogState());
        assertEquals(0, webManager.getLibraryEntries().size());
        verify(plugin).logStacktrace(any(IllegalStateException.class));
    }

    @Test
    void testDownloadEntry() throws Exception {
        ChallengesImportManager importManager = mock(ChallengesImportManager.class);
        when(addon.getImportManager()).thenReturn(importManager);
        content("challenges/library/one.json", "{\"challenges\": []}");
        LibraryEntry entry = LibraryEntry.fromJson(JsonParser.parseString(entry("One", "one")).getAsJsonObject());

        new WebManager(addon).requestEntryGitHubData(null, null, entry);

        verify(importManager).loadDownloadedChallenges(null, null, "{\"challenges\": []}");
    }
}
