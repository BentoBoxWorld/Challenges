package world.bentobox.challenges.panel.admin;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyLong;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.times;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.Arrays;
import java.util.Locale;
import java.util.stream.IntStream;

import org.bukkit.Material;
import org.bukkit.event.inventory.ClickType;
import org.bukkit.scheduler.BukkitScheduler;
import org.bukkit.scheduler.BukkitTask;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;
import org.mockito.ArgumentCaptor;
import org.mockito.Mock;

import world.bentobox.challenges.managers.ChallengesImportManager;
import world.bentobox.challenges.panel.AbstractPanelTest;
import world.bentobox.challenges.panel.admin.LibraryPanel.Library;
import world.bentobox.challenges.web.WebManager;
import world.bentobox.challenges.web.object.LibraryEntry;

/**
 * Tests {@link LibraryPanel}.
 */
class LibraryPanelTest extends AbstractPanelTest {

    private static final int DOWNLOAD = 4;
    private static final int LANGUAGE = 5;

    @Mock
    private WebManager webManager;
    @Mock
    private ChallengesImportManager importManager;
    @Mock
    private BukkitScheduler scheduler;
    @Mock
    private BukkitTask task;
    @TempDir
    private Path folder;

    @Override
    @BeforeEach
    protected void setUp() throws Exception {
        super.setUp();
        when(addon.getWebManager()).thenReturn(webManager);
        when(addon.getImportManager()).thenReturn(importManager);
        when(addon.getDataFolder()).thenReturn(folder.toFile());
        when(plugin.getServer().getScheduler()).thenReturn(scheduler);
        when(scheduler.runTaskLater(eq(plugin), any(Runnable.class), anyLong())).thenReturn(task);
        when(user.getLocale()).thenReturn(Locale.US);
    }

    private void library(String... languages) {
        when(webManager.getLibraryEntries()).thenReturn(Arrays.stream(languages).
            map(lang -> new LibraryEntry("Pack " + lang, Material.BOOK, "A long text about what is in this pack",
                "repo-" + lang, lang, 0, "BSkyBlock", "author-" + lang, "1.0")).toList());
    }

    private ParentPanel open(Library mode) {
        ParentPanel parent = parent();
        LibraryPanel.open(parent, mode);
        return parent;
    }

    private void files(String... names) throws IOException {
        for (String name : names) {
            Files.createFile(folder.resolve(name));
        }
    }

    @ParameterizedTest
    @CsvSource({"DATABASE", "TEMPLATE", "WEB"})
    void testNothingToShow(Library mode) {
        open(mode);

        assertNothingOpened();
        verify(user).getTranslation(eq(world), eq("challenges.errors.no-library-entries"));
    }

    /**
     * With a single file there is nothing to choose.
     */
    @Test
    void testSingleTemplateIsImportedDirectly() throws IOException {
        files("config.yml", "template.yml", "default.json");
        open(Library.TEMPLATE);
        assertNothingOpened();

        answer(false);
        verify(importManager, never()).importFile(any(), any(), any());

        ParentPanel parent = open(Library.TEMPLATE);
        answer(true);
        verify(importManager).importFile(user, world, "template");
        assertEquals(1, parent.builds);
    }

    @Test
    void testChooseDatabaseFile() throws IOException {
        files("one.json", "two.json", "template.yml");
        open(Library.DATABASE);
        assertTitle("library");
        assertFalse(hasButton(12));
        assertFalse(hasButton(DOWNLOAD));

        click(slotOf("two"));
        answer(false);
        verify(importManager, never()).importDatabaseFile(any(), any(), any());

        click(slotOf("two"));
        answer(true);
        verify(importManager).importDatabaseFile(user, world, "two");
    }

    @Test
    void testWebDownload() {
        library("en-US");
        open(Library.WEB);
        assertTrue(description(10).contains("author-en-US"));
        // Long texts are wrapped
        assertTrue(description(10).contains("A long text about what\nis in this pack"));
        // There is only one language
        assertFalse(hasButton(LANGUAGE));

        click(10);
        answer(true);
        ArgumentCaptor<Runnable> download = ArgumentCaptor.forClass(Runnable.class);
        verify(scheduler).runTaskLaterAsynchronously(eq(plugin), download.capture(), eq(5L));
        download.getValue().run();
        verify(webManager).requestEntryGitHubData(eq(user), eq(world), any(LibraryEntry.class));

        // It cannot be started twice
        click(10);
        answer(true);
        verify(scheduler, times(1)).runTaskLaterAsynchronously(eq(plugin), any(Runnable.class), anyLong());
    }

    @Test
    void testRefreshCatalog() {
        library("en-US");
        open(Library.WEB);
        assertFalse(item(DOWNLOAD).isGlow());
        assertTrue(description(DOWNLOAD).contains("download.disabled"));

        click(DOWNLOAD);
        verify(webManager).requestCatalogGitHubData(false);
        verify(task, never()).cancel();

        click(DOWNLOAD, ClickType.RIGHT);
        click(DOWNLOAD);
        verify(webManager).requestCatalogGitHubData(true);
        // The first delayed update is not needed any more
        verify(task).cancel();

        ArgumentCaptor<Runnable> rebuild = ArgumentCaptor.forClass(Runnable.class);
        verify(scheduler, times(2)).runTaskLater(eq(plugin), rebuild.capture(), eq(100L));
        rebuild.getValue().run();
        assertTrue(item(DOWNLOAD).isGlow());
    }

    @Test
    void testLanguages() {
        library("de-DE", "en-US", "fr-FR", "");
        open(Library.WEB);
        assertEquals("Pack en-US", item(10).getName());
        assertFalse(hasButton(11));
        assertTrue(description(LANGUAGE).contains("language.current en-US"));

        click(LANGUAGE);
        assertEquals("Pack fr-FR", item(10).getName());

        // All of them
        click(LANGUAGE);
        assertTrue(hasButton(13));
        assertFalse(item(LANGUAGE).isGlow());
        assertTrue(description(LANGUAGE).contains("language.all"));

        click(LANGUAGE);
        assertEquals("Pack de-DE", item(10).getName());

        click(LANGUAGE, ClickType.RIGHT);
        assertEquals("Pack en-US", item(10).getName());
    }

    @ParameterizedTest
    @CsvSource({
        // The same, only the language, and another country
        "fr-FR, fr-FR", "de-AT, de", "pt-PT, pt-BR",
        // English for all others
        "ja-JP, en-US"})
    void testLanguageOfUser(String tag, String expected) {
        when(user.getLocale()).thenReturn(Locale.forLanguageTag(tag));
        library("de", "en-US", "fr-FR", "pt-BR");

        open(Library.WEB);

        assertEquals("Pack " + expected, item(10).getName());
    }

    @Test
    void testNoLanguageFits() {
        when(user.getLocale()).thenReturn(null);
        library("de", "fr-FR");

        open(Library.WEB);

        assertTrue(hasButton(11));
        click(LANGUAGE);
        assertEquals("Pack de", item(10).getName());
        assertFalse(hasButton(11));
    }

    @Test
    void testSearch() {
        String[] languages = IntStream.range(0, 25).mapToObj(i -> "l" + i).toArray(String[]::new);
        when(user.getLocale()).thenReturn(null);
        library(languages);
        open(Library.WEB);

        click(40);
        answer("AUTHOR-L24");

        assertEquals("Pack l24", item(10).getName());
        assertFalse(hasButton(11));
        assertNull(asked);
    }
}
