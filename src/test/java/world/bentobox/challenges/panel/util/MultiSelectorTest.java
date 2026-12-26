package world.bentobox.challenges.panel.util;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.Mockito.mock;

import java.util.HashSet;
import java.util.List;
import java.util.Set;
import java.util.function.BiConsumer;

import org.bukkit.Material;
import org.bukkit.Tag;
import org.bukkit.block.Biome;
import org.bukkit.entity.EntityType;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.mockbukkit.mockbukkit.MockBukkit;
import org.mockito.Mockito;

import world.bentobox.bentobox.api.user.User;
import world.bentobox.challenges.panel.util.UnifiedMultiSelector.Mode;

/**
 * Tests which elements the multi-selectors offer.
 */
class MultiSelectorTest {

    private User user;

    @BeforeEach
    void setUp() {
        MockBukkit.mock();
        user = mock(User.class);
    }

    @AfterEach
    void tearDown() {
        MockBukkit.unmock();
        Mockito.framework().clearInlineMocks();
    }

    /**
     * Creates a selector without opening it and returns the elements that it offers.
     */
    private <T> List<T> offered(Class<? extends UnifiedMultiSelector<T>> type, Mode mode, Set<T> excluded)
            throws ReflectiveOperationException {
        BiConsumer<Boolean, ?> consumer = (status, elements) -> { };
        var constructor = type.getDeclaredConstructor(User.class, Mode.class, Set.class, BiConsumer.class);
        constructor.setAccessible(true);
        return constructor.newInstance(user, mode, excluded, consumer).elements;
    }

    @Test
    void testBlockExclusions() throws ReflectiveOperationException {
        Set<Material> excluded = new HashSet<>(Set.of(Material.STONE));
        List<Material> offered = offered(MultiBlockSelector.class, Mode.ANY, excluded);

        assertFalse(offered.contains(Material.STONE));
        assertFalse(offered.contains(Material.AIR));
        assertFalse(offered.contains(Material.BARRIER));
        assertTrue(offered.contains(Material.DIRT));
        // The set of the caller is left alone
        assertEquals(Set.of(Material.STONE), excluded);
    }

    @Test
    void testEntityExclusions() throws ReflectiveOperationException {
        List<EntityType> offered = offered(MultiEntitySelector.class, Mode.ANY, Set.of(EntityType.COW));

        assertFalse(offered.contains(EntityType.COW));
        assertTrue(offered.contains(EntityType.PIG));
        // Entities that are not alive can be required too
        assertTrue(offered.contains(EntityType.MINECART));
    }

    @Test
    void testMaterialTagExclusions() throws ReflectiveOperationException {
        assertTrue(offered(MultiMaterialTagsSelector.class, Mode.BLOCKS, Set.of()).contains(Tag.LOGS));
        assertFalse(offered(MultiMaterialTagsSelector.class, Mode.BLOCKS, Set.of(Tag.LOGS)).contains(Tag.LOGS));
    }

    @Test
    void testEntityTypeTagExclusions() throws ReflectiveOperationException {
        Tag<EntityType> tag = offered(MultiEntityTypeTagsSelector.class, Mode.ENTITY_TYPE, Set.of()).getFirst();
        assertFalse(offered(MultiEntityTypeTagsSelector.class, Mode.ENTITY_TYPE, Set.of(tag)).contains(tag));
    }

    @Test
    void testBiomeExclusions() throws ReflectiveOperationException {
        BiConsumer<Boolean, ?> consumer = (status, elements) -> { };
        var constructor = MultiBiomeSelector.class.getDeclaredConstructor(User.class, Set.class, BiConsumer.class);
        constructor.setAccessible(true);
        List<Biome> offered = constructor.newInstance(user, Set.of(Biome.PLAINS), consumer).elements;

        assertFalse(offered.contains(Biome.PLAINS));
        assertTrue(offered.contains(Biome.DESERT));
    }
}
