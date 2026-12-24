package dev.trashpanda.fromashes.wildlife;

import dev.trashpanda.fromashes.climate.Season;
import dev.trashpanda.fromashes.core.Ashes;
import dev.trashpanda.fromashes.core.AshesConfig;
import dev.trashpanda.fromashes.core.AshesModule;
import net.fabricmc.fabric.api.biome.v1.BiomeModifications;
import net.fabricmc.fabric.api.biome.v1.BiomeSelectors;
import net.fabricmc.fabric.api.biome.v1.ModificationPhase;
import net.fabricmc.fabric.api.event.Event;
import net.fabricmc.fabric.api.event.EventFactory;
import net.fabricmc.fabric.api.object.builder.v1.entity.FabricEntityType;
import net.minecraft.core.Registry;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.core.registries.Registries;
import net.minecraft.core.dispenser.DispenseBehaviorIds;
import net.minecraft.tags.TagKey;
import net.minecraft.world.entity.EntityDimensions;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.EntityTypes;
import net.minecraft.world.entity.MobCategory;
import net.minecraft.world.entity.SpawnPlacementTypes;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.entity.animal.Animal;
import net.minecraft.world.food.FoodProperties;
import net.minecraft.world.item.BlockItem;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.SpawnEggItem;
import net.minecraft.world.level.block.sounds.BlockSoundSets;
import net.minecraft.world.level.block.state.BlockBehaviour;
import net.minecraft.world.level.levelgen.Heightmap;
import net.minecraft.world.level.material.MapColor;
import net.minecraft.world.level.material.PushReaction;

import java.util.ArrayList;
import java.util.List;

/** Animals of our own: what they are, where they live, and what only they give. */
public final class Wildlife implements AshesModule {
	/** A mother had young without anybody's help. The young one is not in the world yet. */
	public static final Event<Born> BORN = EventFactory.createArrayBacked(Born.class, listeners -> (mother, young) -> {
		for (Born listener : listeners) {
			listener.onBorn(mother, young);
		}
	});

	private static final List<Spawn> SPAWNS = new ArrayList<>();

	public static final EntityType<WildAnimal> RED_DEER = animal("red_deer", 11, 4, 6, new Kind(
		"red_deer", size(0.9F, 1.5F, 1.45F), size(0.5F, 0.9F, 0.8F), size(1.3F, 0.55F, 0.3F)).speed(0.23).family(9).shy(6).calls(Season.AUTUMN).habits(Habit.ANTLERS).voices(
		new Kind.Voice(null, "entity.goat.hurt", "entity.goat.death", null, "entity.cow.ambient", "entity.goat.step", 0.62F),
		new Kind.Voice("entity.goat.ambient", "entity.goat.hurt", "entity.goat.death", null, null, "entity.goat.step", 1.5F)));
	/** What pigs came from. */
	public static final EntityType<WildAnimal> WILD_BOAR = animal("wild_boar", 10, 2, 4, new Kind(
		"wild_boar", size(0.95F, 1.05F, 0.8F), size(0.45F, 0.45F, 0.35F), size(1.2F, 0.6F, 0.3F)).speed(0.23).family(7).shy(8).tames(3, () -> EntityTypes.PIG).habits(Habit.ROOTS).voices(
		new Kind.Voice("entity.pig.ambient", "entity.pig.hurt", "entity.pig.death", "entity.hoglin.angry", null, "entity.pig.step", 0.75F),
		new Kind.Voice("entity.baby_pig.ambient", "entity.baby_pig.hurt", "entity.baby_pig.death", null, null, "entity.baby_pig.step", 1.0F)));

	/** Lies where a stag dropped it, and can be put down again. */
	public static final AntlerBlock ANTLER_BLOCK = Ashes.block("antler", AntlerBlock::new, BlockBehaviour.Properties.of().mapColor(MapColor.SAND)
		.noCollision().noOcclusion().instabreak().sound(BlockSoundSets.BONE_BLOCK).pushReaction(PushReaction.POPPED));
	public static final Item ANTLER = Ashes.item("antler", properties -> new BlockItem(ANTLER_BLOCK, properties), new Item.Properties().stacksTo(16));
	/** Softer than stone. What that is good for is up to the tag soft_hammers. */
	public static final Item ANTLER_HAMMER = Ashes.item("antler_hammer", Item::new, new Item.Properties().durability(60));
	public static final Item VENISON = Ashes.item("venison", Item::new,
		new Item.Properties().food(new FoodProperties.Builder().nutrition(3).saturationModifier(0.3F).build()));
	public static final Item COOKED_VENISON = Ashes.item("cooked_venison", Item::new,
		new Item.Properties().food(new FoodProperties.Builder().nutrition(8).saturationModifier(0.8F).build()));

	static {
		SPAWNS.forEach(spawn -> Ashes.item(spawn.name + "_spawn_egg", SpawnEggItem::new, new Item.Properties().spawns(spawn.type).dispensed(DispenseBehaviorIds.SPAWN_EGG)));
	}

	@FunctionalInterface
	public interface Born {
		void onBorn(WildAnimal mother, Animal young);
	}

	/** Lives in the biomes of the tag with its name, in herds of this size. The weight is compared with vanilla's, sheep have 12. */
	private record Spawn(EntityType<WildAnimal> type, String name, int weight, int fewest, int most) {
	}

	@Override
	public void initialize() {
		for (Spawn spawn : SPAWNS) {
			BiomeModifications.addSpawn(BiomeSelectors.tag(TagKey.create(Registries.BIOME, Ashes.id(spawn.name))), MobCategory.CREATURE, spawn.type, spawn.weight, spawn.fewest, spawn.most);
		}

		if (AshesConfig.get().boarsReplacePigs) {
			BiomeModifications.create(Ashes.id("boars_replace_pigs")).add(ModificationPhase.REMOVALS, BiomeSelectors.all(),
				context -> context.getMobSpawnSettings().removeSpawnsOfEntityType(EntityTypes.PIG));
		}
	}

	private static EntityDimensions size(final float width, final float height, final float eyes) {
		return EntityDimensions.scalable(width, height).withEyeHeight(eyes);
	}

	private static EntityType<WildAnimal> animal(final String name, final int weight, final int fewest, final int most, final Kind kind) {
		EntityType<WildAnimal> type = Registry.register(BuiltInRegistries.ENTITY_TYPE, Ashes.id(name), FabricEntityType.Builder.<WildAnimal>createMob(WildAnimal::new, MobCategory.CREATURE,
			mob -> mob.spawnPlacement(SpawnPlacementTypes.ON_GROUND, Heightmap.Types.MOTION_BLOCKING_NO_LEAVES, Animal::checkAnimalSpawnRules)
				.defaultAttributes(() -> Animal.createAnimalAttributes().add(Attributes.MAX_HEALTH, 10.0).add(Attributes.MOVEMENT_SPEED, kind.speed())))
			.sized(kind.adult().width(), kind.adult().height()).eyeHeight(kind.adult().eyeHeight()).clientTrackingRange(10)
			.build(Ashes.key(Registries.ENTITY_TYPE, name)));
		Kind.put(type, kind);
		SPAWNS.add(new Spawn(type, name, weight, fewest, most));
		return type;
	}
}
