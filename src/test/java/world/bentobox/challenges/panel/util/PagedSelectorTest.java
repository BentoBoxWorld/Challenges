package world.bentobox.challenges.panel.util;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;

import org.bukkit.Material;
import org.bukkit.event.inventory.ClickType;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

import world.bentobox.challenges.database.object.Challenge;
import world.bentobox.challenges.panel.AbstractPanelTest;

/**
 * Tests the pages and the search of {@link PagedSelector} with the {@link ChallengeSelector}.
 */
class PagedSelectorTest extends AbstractPanelTest {

    private static final int NEXT = 26;
    private static final int PREVIOUS = 18;
    private static final int SEARCH = 40;

    private Boolean status;
    private Set<Challenge> selected;

    @Override
    @BeforeEach
    protected void setUp() throws Exception {
        super.setUp();
        // Two full pages and one with three
        open(45);
    }

    private void open(int count) {
        Map<Challenge, List<String>> challenges = new LinkedHashMap<>();
        for (int i = 1; i <= count; i++) {
            challenges.put(challenge("c" + i), List.of("Description " + i));
        }
        ChallengeSelector.open(user, Material.BLUE_STAINED_GLASS_PANE, challenges, (s, value) -> {
            status = s;
            selected = value;
        });
    }

    @Test
    void testPages() {
        assertEquals("Name of c1", item(10).getName());
        assertEquals("Name of c21", item(34).getName());
        assertFalse(hasButton(PREVIOUS));
        assertTrue(description(NEXT).contains("description 2"));

        click(NEXT);
        assertEquals("Name of c22", item(10).getName());
        assertTrue(hasButton(PREVIOUS));

        click(NEXT);
        assertEquals("Name of c43", item(10).getName());
        assertEquals("Name of c45", item(12).getName());
        assertFalse(hasButton(13));
        assertFalse(hasButton(NEXT));
        assertTrue(description(PREVIOUS).contains("description 2"));

        click(PREVIOUS);
        click(PREVIOUS);
        assertEquals("Name of c1", item(10).getName());
    }

    @Test
    void testOnePageNeedsNoNavigation() {
        open(21);

        assertEquals("Name of c21", item(34).getName());
        assertFalse(hasButton(NEXT));
        assertFalse(hasButton(PREVIOUS));
        assertFalse(hasButton(SEARCH));
    }

    @Test
    void testSearchGoesBackToFirstPage() {
        click(NEXT);
        click(NEXT);

        click(SEARCH);
        answer("C4");

        // c4 and c40 to c45
        assertEquals("Name of c4", item(10).getName());
        assertEquals("Name of c45", item(16).getName());
        assertFalse(hasButton(19));
        assertTrue(description(SEARCH).contains("search C4"));

        // Cancelling keeps the filter
        click(SEARCH);
        answer(null);
        assertEquals("Name of c4", item(10).getName());

        click(SEARCH, ClickType.RIGHT);
        assertEquals("Name of c1", item(10).getName());
        assertTrue(hasButton(NEXT));
    }

    @Test
    void testSelection() {
        click(10);
        click(11);
        assertTrue(item(10).isGlow());
        click(10);
        assertFalse(item(10).isGlow());
        assertTrue(description(3).contains("element Name of c2"));

        click(3);
        assertTrue(status);
        assertEquals(List.of("bskyblock_c2"), selected.stream().map(Challenge::getUniqueId).toList());

        click(5);
        assertFalse(status);
        assertNull(selected);
    }
}
