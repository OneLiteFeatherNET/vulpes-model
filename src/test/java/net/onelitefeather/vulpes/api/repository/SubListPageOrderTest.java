package net.onelitefeather.vulpes.api.repository;

import io.micronaut.data.model.Pageable;
import io.micronaut.test.extensions.junit5.annotation.MicronautTest;
import jakarta.inject.Inject;
import jakarta.persistence.EntityManager;
import net.onelitefeather.vulpes.api.model.IdentifiableEntity;
import net.onelitefeather.vulpes.api.model.ItemEntity;
import net.onelitefeather.vulpes.api.model.dimension.AttributeOperator;
import net.onelitefeather.vulpes.api.model.dimension.CardinalLight;
import net.onelitefeather.vulpes.api.model.dimension.DimensionAttributeEntity;
import net.onelitefeather.vulpes.api.model.dimension.DimensionTimelineEntity;
import net.onelitefeather.vulpes.api.model.dimension.DimensionTypeEntity;
import net.onelitefeather.vulpes.api.model.dimension.EnvironmentAttributeKey;
import net.onelitefeather.vulpes.api.model.dimension.Skybox;
import net.onelitefeather.vulpes.api.model.item.ItemComponentEntity;
import net.onelitefeather.vulpes.api.model.item.ItemEnchantmentEntity;
import net.onelitefeather.vulpes.api.model.project.ProjectEntity;
import net.onelitefeather.vulpes.api.model.sound.SoundEventEntity;
import net.onelitefeather.vulpes.api.model.sound.SoundFileSource;
import net.onelitefeather.vulpes.api.repository.dimension.DimensionAttributeRepository;
import net.onelitefeather.vulpes.api.repository.dimension.DimensionTimelineRepository;
import net.onelitefeather.vulpes.api.repository.item.ItemComponentRepository;
import net.onelitefeather.vulpes.api.repository.item.ItemEnchantmentRepository;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

import java.sql.Timestamp;
import java.time.Instant;
import java.util.ArrayList;
import java.util.List;
import java.util.UUID;

import static org.junit.jupiter.api.Assertions.assertEquals;

/**
 * The pages of a list are separate queries, so they only fit together when every query returns the
 * rows in the same order. Each test stores two rows and then dates the second one back: it is then
 * stored behind the first one but was created before it
 */
@MicronautTest(environments = "test")
@DisplayName("The pages of the lists inside a model come in the order of creation")
class SubListPageOrderTest {

    @Inject
    EntityManager entityManager;

    @Inject
    ItemEnchantmentRepository enchantmentRepository;

    @Inject
    SoundFileSourceRepository soundFileSourceRepository;

    @Inject
    ItemComponentRepository componentRepository;

    @Inject
    DimensionAttributeRepository dimensionAttributeRepository;

    @Inject
    DimensionTimelineRepository dimensionTimelineRepository;

    private ProjectEntity persistProject() {
        var project = new ProjectEntity(null, "Project", "project-" + UUID.randomUUID(), null, null, null, false);
        entityManager.persist(project);
        return project;
    }

    private ItemEntity persistItem() {
        var item = new ItemEntity(null, "Item", "item", null, null, new ArrayList<>(), new ArrayList<>(), persistProject());
        entityManager.persist(item);
        return item;
    }

    private DimensionTypeEntity persistDimensionType() {
        var type = new DimensionTypeEntity();
        type.setProject(persistProject());
        type.setKey("dimension");
        type.setUiName("Dimension");
        type.setInfiniburn("#minecraft:infiniburn_overworld");
        type.setMonsterSpawnLightLevel("0");
        type.setSkybox(Skybox.values()[0]);
        type.setCardinalLight(CardinalLight.values()[0]);
        type.setCoordinateScale(1);
        type.setHeight(384);
        entityManager.persist(type);
        return type;
    }

    /** Sets the creation date of [entity] in its [table] to a day ago, past the entity mapping */
    private void dateBack(String table, IdentifiableEntity entity) {
        entityManager.flush();
        entityManager.createNativeQuery("UPDATE " + table + " SET creation_date = :date WHERE id = :id")
                .setParameter("date", Timestamp.from(Instant.now().minusSeconds(86_400)))
                .setParameter("id", entity.getId())
                .executeUpdate();
        entityManager.clear();
    }

    private static List<UUID> ids(List<? extends IdentifiableEntity> entities) {
        return entities.stream().map(IdentifiableEntity::getId).toList();
    }

    @Test
    @DisplayName("enchantments")
    void enchantments_comeInOrderOfCreation() {
        var item = persistItem();
        var later = new ItemEnchantmentEntity(null, "sharpness", (short) 1, false);
        var earlier = new ItemEnchantmentEntity(null, "unbreaking", (short) 1, false);
        later.setItem(item);
        earlier.setItem(item);
        entityManager.persist(later);
        entityManager.persist(earlier);
        dateBack("item_enchantments", earlier);

        var page = enchantmentRepository.findEnchantmentsById(item.getId(), Pageable.from(0, 10));

        assertEquals(List.of(earlier.getId(), later.getId()), ids(page.getContent()));
    }

    @Test
    @DisplayName("sound files")
    void soundFiles_comeInOrderOfCreation() {
        var event = new SoundEventEntity(null, "Sound", "sound", "sound", false, null, new ArrayList<>(), persistProject());
        entityManager.persist(event);
        var later = new SoundFileSource(null, "later", 1, 1, 1, false, 16, false, "file");
        var earlier = new SoundFileSource(null, "earlier", 1, 1, 1, false, 16, false, "file");
        later.setSoundEvent(event);
        earlier.setSoundEvent(event);
        entityManager.persist(later);
        entityManager.persist(earlier);
        dateBack("sound_data", earlier);

        var page = soundFileSourceRepository.findSoundFileSourcesBySoundEvent(event.getId(), Pageable.from(0, 10));

        assertEquals(List.of(earlier.getId(), later.getId()), ids(page.getContent()));
    }

    @Test
    @DisplayName("item components")
    void components_comeInOrderOfCreation() {
        var item = persistItem();
        var later = new ItemComponentEntity(null, "minecraft:max_stack_size", "1");
        var earlier = new ItemComponentEntity(null, "minecraft:rarity", "\"rare\"");
        later.setItem(item);
        earlier.setItem(item);
        entityManager.persist(later);
        entityManager.persist(earlier);
        dateBack("item_components", earlier);

        var page = componentRepository.findComponentsById(item.getId(), Pageable.from(0, 10));

        assertEquals(List.of(earlier.getId(), later.getId()), ids(page.getContent()));
    }

    @Test
    @DisplayName("dimension attributes")
    void dimensionAttributes_comeInOrderOfCreation() {
        var type = persistDimensionType();
        var later = new DimensionAttributeEntity(null, EnvironmentAttributeKey.FOG_COLOR, AttributeOperator.OVERRIDE, "1");
        var earlier = new DimensionAttributeEntity(null, EnvironmentAttributeKey.FOG_START_DISTANCE, AttributeOperator.OVERRIDE, "2");
        later.setDimensionType(type);
        earlier.setDimensionType(type);
        entityManager.persist(later);
        entityManager.persist(earlier);
        dateBack("dimension_attributes", earlier);

        var page = dimensionAttributeRepository.findAttributesByDimensionTypeId(type.getId(), Pageable.from(0, 10));

        assertEquals(List.of(earlier.getId(), later.getId()), ids(page.getContent()));
    }

    @Test
    @DisplayName("dimension timelines")
    void dimensionTimelines_comeInOrderOfCreation() {
        var type = persistDimensionType();
        var later = new DimensionTimelineEntity(null, "minecraft:day");
        var earlier = new DimensionTimelineEntity(null, "minecraft:night");
        later.setDimensionType(type);
        earlier.setDimensionType(type);
        entityManager.persist(later);
        entityManager.persist(earlier);
        dateBack("dimension_timelines", earlier);

        var page = dimensionTimelineRepository.findTimelinesByDimensionTypeId(type.getId(), Pageable.from(0, 10));

        assertEquals(List.of(earlier.getId(), later.getId()), ids(page.getContent()));
    }
}
