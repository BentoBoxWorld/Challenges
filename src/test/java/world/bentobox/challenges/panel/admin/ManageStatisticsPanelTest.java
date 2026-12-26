package world.bentobox.challenges.panel.admin;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyBoolean;
import static org.mockito.Mockito.doReturn;
import static org.mockito.Mockito.spy;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;

import org.bukkit.Bukkit;
import org.bukkit.Material;
import org.bukkit.Statistic;
import org.bukkit.UnsafeValues;
import org.bukkit.entity.EntityType;
import org.bukkit.event.inventory.ClickType;
import org.bukkit.material.MaterialData;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.EnumSource;
import org.mockito.MockedStatic;
import org.mockito.Mockito;

import world.bentobox.challenges.database.object.requirements.StatisticRequirements.StatisticRec;
import world.bentobox.challenges.panel.AbstractPanelTest;

/**
 * Tests {@link ManageStatisticsPanel}.
 */
class ManageStatisticsPanelTest extends AbstractPanelTest {

    private final List<StatisticRec> statistics = new ArrayList<>();
    private MockedStatic<Bukkit> mockedBukkit;

    @Override
    @BeforeEach
    @SuppressWarnings("deprecation")
    protected void setUp() throws Exception {
        super.setUp();
        // MockBukkit does not know the legacy materials, and skips tests that need them
        UnsafeValues unsafe = spy(server.getUnsafe());
        doReturn(Material.AIR).when(unsafe).fromLegacy(any(Material.class));
        doReturn(Material.AIR).when(unsafe).fromLegacy(any(MaterialData.class));
        doReturn(Material.AIR).when(unsafe).fromLegacy(any(MaterialData.class), anyBoolean());
        mockedBukkit = Mockito.mockStatic(Bukkit.class, Mockito.CALLS_REAL_METHODS);
        mockedBukkit.when(Bukkit::getUnsafe).thenReturn(unsafe);
    }

    @Override
    @AfterEach
    protected void tearDown() throws Exception {
        mockedBukkit.closeOnDemand();
        super.tearDown();
    }

    private void open(StatisticRec... recs) {
        statistics.addAll(Arrays.asList(recs));
        ManageStatisticsPanel.open(parent(), statistics);
        assertTitle("manage-statistics");
    }

    private static StatisticRec rec(Statistic statistic, EntityType entity, Material material) {
        return new StatisticRec(statistic, entity, material, 5, false);
    }

    /**
     * Picks an element of the open selector by searching for it.
     */
    private void pick(String name) {
        click(40);
        answer(name);
        click(slotOf(name.toLowerCase()));
    }

    @Test
    void testAddStatistic() {
        open();
        click(3);
        assertTitle("statistic-selector");
        click(4);
        assertEquals(List.of(), statistics);

        click(3);
        pick("JUMP");

        assertEquals(List.of(new StatisticRec(Statistic.JUMP, null, null, 0, false)), statistics);
        assertTitle("manage-statistics");
    }

    @Test
    void testRemoveStatistics() {
        StatisticRec jump = rec(Statistic.JUMP, null, null);
        StatisticRec deaths = rec(Statistic.DEATHS, null, null);
        open(jump, deaths);
        // Nothing is selected
        click(5);
        assertEquals(2, statistics.size());

        // They are sorted, so deaths comes first
        click(10, ClickType.RIGHT);
        assertTrue(item(10).isGlow());
        assertTrue(item(5).isGlow());
        assertTrue(description(10).contains("statistic_element.selected"));
        click(10, ClickType.RIGHT);
        assertFalse(item(10).isGlow());

        click(10, ClickType.RIGHT);
        click(5);
        assertEquals(List.of(jump), statistics);
        assertFalse(item(5).isGlow());
    }

    @Test
    void testSearch() {
        Statistic[] untyped = Arrays.stream(Statistic.values())
            .filter(s -> s.getType() == Statistic.Type.UNTYPED).toArray(Statistic[]::new);
        open(Arrays.stream(untyped).map(s -> rec(s, null, null)).toArray(StatisticRec[]::new));

        click(40);
        answer("DEATH");

        assertTrue(description(40).contains("search DEATH"));
        assertTrue(hasButton(10));
        // Deaths and time since death
        assertTrue(hasButton(11));
        assertFalse(hasButton(12));

        click(40, ClickType.RIGHT);
        assertTrue(hasButton(30));
    }

    @Test
    void testAmountAndReduce() {
        open(rec(Statistic.JUMP, null, null));
        click(10);
        assertTitle("statistic-selector");
        // There is no target to pick
        assertFalse(hasButton(13));

        click(11);
        answer(null);
        assertEquals(5, statistics.getFirst().amount());
        click(10);
        click(11);
        answer(12);
        assertEquals(12, statistics.getFirst().amount());
        assertTrue(description(10).contains("statistic_element.amount 12"));

        click(10);
        assertFalse(item(19).isGlow());
        click(19);
        assertEquals(new StatisticRec(Statistic.JUMP, null, null, 12, true), statistics.getFirst());
        assertTrue(description(10).contains("remove.value.enabled"));

        click(10);
        assertTrue(item(19).isGlow());
        click(19);
        assertFalse(statistics.getFirst().reduceStatistic());
        assertEquals(1, statistics.size());
    }

    /**
     * A new statistic starts from scratch, as the target of the old one does not have to fit.
     */
    @Test
    void testChangeStatistic() {
        open(rec(Statistic.MINE_BLOCK, null, Material.STONE));
        click(10);
        click(10);
        click(4);
        assertEquals(List.of(rec(Statistic.MINE_BLOCK, null, Material.STONE)), statistics);

        click(10);
        click(10);
        pick("JUMP");
        assertEquals(List.of(new StatisticRec(Statistic.JUMP, null, null, 0, false)), statistics);
    }

    @Test
    void testBlock() {
        open(rec(Statistic.MINE_BLOCK, null, null));
        click(10);
        assertEquals(Material.BARRIER, item(13).getItem().getType());

        click(13);
        assertTitle("block-selector");
        click(4);
        assertNull(statistics.getFirst().material());

        click(10);
        click(13);
        pick("DIAMOND_BLOCK");
        assertEquals(List.of(rec(Statistic.MINE_BLOCK, null, Material.DIAMOND_BLOCK)), statistics);
        assertTrue(description(10).contains("statistic_element.block"));

        click(10);
        assertEquals(Material.DIAMOND_BLOCK, item(13).getItem().getType());
    }

    @Test
    void testItem() {
        open(rec(Statistic.CRAFT_ITEM, null, null));
        click(10);
        assertEquals(Material.BARRIER, item(13).getItem().getType());

        click(13);
        click(4);
        assertNull(statistics.getFirst().material());

        click(10);
        click(13);
        pick("DIAMOND_SWORD");
        assertEquals(List.of(rec(Statistic.CRAFT_ITEM, null, Material.DIAMOND_SWORD)), statistics);
        assertTrue(description(10).contains("statistic_element.item"));

        click(10);
        assertEquals(Material.DIAMOND_SWORD, item(13).getItem().getType());
    }

    @Test
    void testEntity() {
        open(rec(Statistic.KILL_ENTITY, null, null));
        click(10);
        assertEquals(Material.BARRIER, item(13).getItem().getType());

        click(13);
        assertTitle("entity-selector");
        click(4);
        assertNull(statistics.getFirst().entity());

        click(10);
        click(13);
        pick("CREEPER");
        assertEquals(List.of(rec(Statistic.KILL_ENTITY, EntityType.CREEPER, null)), statistics);
        assertTrue(description(10).contains("statistic_element.entity"));

        click(10);
        assertEquals(Material.CREEPER_SPAWN_EGG, item(13).getItem().getType());
    }

    @ParameterizedTest
    @EnumSource(Statistic.class)
    void testEveryStatisticHasAnIcon(Statistic statistic) {
        assertNotNull(ManageStatisticsPanel.getStatisticIcon(statistic));
    }
}
