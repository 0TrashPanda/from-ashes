package dev.trashpanda.fromashes.wildlife;

import dev.trashpanda.fromashes.climate.ClimateMath;
import dev.trashpanda.fromashes.climate.Season;
import dev.trashpanda.fromashes.core.Ashes;
import dev.trashpanda.fromashes.core.AshesConfig;
import dev.trashpanda.fromashes.core.AshesModule;
import net.fabricmc.fabric.api.biome.v1.BiomeModifications;
import net.fabricmc.fabric.api.biome.v1.BiomeSelectors;
import net.fabricmc.fabric.api.biome.v1.ModificationPhase;
import net.fabricmc.fabric.api.event.Event;
import net.fabricmc.fabric.api.event.EventFactory;
import net.fabricmc.fabric.api.event.lifecycle.v1.ServerTickEvents;
import net.fabricmc.fabric.api.object.builder.v1.block.entity.FabricBlockEntityTypeBuilder;
import net.fabricmc.fabric.api.object.builder.v1.entity.FabricEntityType;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Registry;
import net.minecraft.core.component.DataComponentType;
import net.minecraft.core.component.DataComponents;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.core.registries.Registries;
import net.minecraft.core.dispenser.DispenseBehaviorIds;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.tags.BlockTags;
import net.minecraft.tags.FluidTags;
import net.minecraft.tags.ItemTags;
import net.minecraft.tags.TagKey;
import net.minecraft.util.RandomSource;
import net.minecraft.util.valueproviders.UniformInt;
import net.minecraft.world.entity.EntityDimensions;
import net.minecraft.world.entity.EntitySpawnReason;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.EntityTypes;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.MobCategory;
import net.minecraft.world.entity.SpawnPlacementTypes;
import net.minecraft.world.entity.ai.attributes.AttributeSupplier;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.entity.animal.Animal;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.food.FoodProperties;
import net.minecraft.world.item.BlockItem;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.SpawnEggItem;
import net.minecraft.world.item.component.BlockTransformers;
import net.minecraft.world.item.component.Tool;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.LevelAccessor;
import net.minecraft.world.level.ServerLevelAccessor;
import net.minecraft.world.level.block.entity.BlockEntityType;
import net.minecraft.world.level.block.sounds.BlockSoundSets;
import net.minecraft.world.level.block.state.BlockBehaviour;
import net.minecraft.world.level.biome.Biome;
import net.minecraft.world.level.biome.MobSpawnSettings;
import net.minecraft.world.level.chunk.ChunkAccess;
import net.minecraft.world.level.levelgen.Heightmap;
import net.minecraft.world.level.material.MapColor;
import net.minecraft.world.level.material.PushReaction;

import org.jspecify.annotations.Nullable;

import java.util.ArrayList;
import java.util.List;
import java.util.Map;

/** Animals of our own: what they are, where they live, and what only they give. */
public final class Wildlife implements AshesModule {
	/** A mother had young without anybody's help. The young one is not in the world yet. */
	public static final Event<Born> BORN = EventFactory.createArrayBacked(Born.class, listeners -> (mother, young) -> {
		for (Born listener : listeners) {
			listener.onBorn(mother, young);
		}
	});

	/** Somebody took an egg out of a nest. */
	public static final Event<Robbed> ROBBED = EventFactory.createArrayBacked(Robbed.class, listeners -> (level, nest, bird, player) -> {
		for (Robbed listener : listeners) {
			listener.onRobbed(level, nest, bird, player);
		}
	});

	/** Whether a hunter may go for this one. Any listener can say no. */
	public static final Event<MayHunt> MAY_HUNT = EventFactory.createArrayBacked(MayHunt.class, listeners -> (hunter, prey) -> {
		for (MayHunt listener : listeners) {
			if (!listener.mayHunt(hunter, prey)) {
				return false;
			}
		}

		return true;
	});

	/** Ticks between two looks at who may come back from the south. */
	private static final int COMES_BACK = 100;
	public static final int WATER_STEP = 3;
	/** Average of a year up to which land is cool enough for the animals of the north. The start of the world has 10. */
	private static final float COOL_LAND = 12.0F;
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

	private static final String RABBIT = "entity.rabbit.";
	private static final String HEN = "entity.chicken.";
	private static final String CHICK = "entity.baby_chicken.";

	public static final EntityType<WildAnimal> HARE = animal("hare", 5, 1, 2, new Kind(
		"hare", size(0.45F, 0.6F, 0.45F), size(0.3F, 0.35F, 0.28F), size(0.6F, 0.25F, 0.15F)).speed(0.3).family(5).shy(6).habits(Habit.WINTER_COAT).voices(
		new Kind.Voice(null, RABBIT + "hurt", RABBIT + "death", null, null, RABBIT + "jump", 0.8F),
		new Kind.Voice(null, RABBIT + "hurt", RABBIT + "death", null, null, RABBIT + "jump", 1.3F)));
	public static final EntityType<WildAnimal> SQUIRREL = animal("squirrel", 8, 1, 2, new Kind(
		"squirrel", size(0.35F, 0.4F, 0.3F), size(0.25F, 0.3F, 0.2F), size(0.45F, 0.2F, 0.1F)).speed(0.28).family(5).shy(4).habits(Habit.CLIMBS, Habit.HOARDS, Habit.WINTER_COAT).voices(
		new Kind.Voice("entity.fox.sniff", RABBIT + "hurt", RABBIT + "death", null, null, null, 1.7F),
		new Kind.Voice(null, RABBIT + "hurt", RABBIT + "death", null, null, null, 2.0F)));
	public static final EntityType<WildAnimal> PARTRIDGE = animal("partridge", 6, 4, 6, new Kind(
		"partridge", size(0.4F, 0.5F, 0.42F), size(0.25F, 0.3F, 0.25F), size(0.5F, 0.25F, 0.15F)).speed(0.24).family(10).shy(4)
		.flies(0.5, 34, 3, 2, 1.3F).habits(Habit.SITS_TIGHT).voices(
		new Kind.Voice(HEN + "ambient", HEN + "hurt", HEN + "death", null, null, HEN + "step", 1.5F),
		new Kind.Voice(CHICK + "ambient", CHICK + "hurt", CHICK + "death", null, null, CHICK + "step", 1.2F)));
	public static final EntityType<WildAnimal> WOOD_PIGEON = animal("wood_pigeon", 7, 2, 5, new Kind(
		"wood_pigeon", size(0.35F, 0.45F, 0.38F), size(0.25F, 0.3F, 0.25F), size(0.5F, 0.25F, 0.15F)).speed(0.2).family(10).shy(5)
		.flies(0.55, 52, 6, 6, 1.1F).habits(Habit.PERCHES).voices(
		new Kind.Voice("entity.parrot.ambient", "entity.parrot.hurt", "entity.parrot.death", null, null, HEN + "step", 0.55F),
		new Kind.Voice(CHICK + "ambient", CHICK + "hurt", CHICK + "death", null, null, CHICK + "step", 1.1F)));
	public static final EntityType<WildAnimal> DUCK = animal("duck", 12, 2, 5, new Kind(
		"duck", size(0.45F, 0.6F, 0.5F), size(0.28F, 0.32F, 0.27F), size(0.6F, 0.3F, 0.15F)).speed(0.18).family(9).shy(4)
		.flies(0.55, 62, 8, 6, 1.0F).habits(Habit.SWIMS, Habit.MIGRATES).voices(
		new Kind.Voice(HEN + "ambient", HEN + "hurt", HEN + "death", null, null, HEN + "step", 0.75F),
		new Kind.Voice(CHICK + "ambient", CHICK + "hurt", CHICK + "death", null, null, CHICK + "step", 1.0F)));
	/** Loud, brave, and as good as a watchdog. */
	public static final EntityType<WildAnimal> GOOSE = animal("goose", 9, 4, 7, new Kind(
		"goose", size(0.6F, 0.95F, 0.85F), size(0.35F, 0.42F, 0.36F), size(0.85F, 0.4F, 0.2F)).speed(0.19).family(12).shy(5)
		.flies(0.5, 75, 12, 10, 0.7F).habits(Habit.SWIMS, Habit.MIGRATES, Habit.GUARDS).voices(
		new Kind.Voice(HEN + "ambient", HEN + "hurt", HEN + "death", "entity.cat.hiss", HEN + "hurt", HEN + "step", 0.5F),
		new Kind.Voice(CHICK + "ambient", CHICK + "hurt", CHICK + "death", null, null, CHICK + "step", 0.9F)));

	private static final String BEAR = "entity.polar_bear.";

	/** Keeps away from people, unless they come too close to its young or its food. */
	public static final EntityType<WildAnimal> BROWN_BEAR = animal("brown_bear", 2, 1, 3, new Kind(
		"brown_bear", size(1.3F, 1.45F, 1.2F), size(0.6F, 0.65F, 0.5F), size(1.7F, 0.8F, 0.4F)).speed(0.24).family(4).shy(14)
		.habits(Habit.HUNTS, Habit.SCAVENGES, Habit.PICKS_BERRIES, Habit.LONER, Habit.WINTER_SLEEP).voices(
		new Kind.Voice(BEAR + "ambient", BEAR + "hurt", BEAR + "death", BEAR + "warning", null, BEAR + "step", 0.8F),
		new Kind.Voice(BEAR + "ambient_baby", BEAR + "hurt", BEAR + "death", null, null, BEAR + "step", 1.2F)));
	public static final EntityType<WildAnimal> LYNX = animal("lynx", 3, 1, 2, new Kind(
		"lynx", size(0.6F, 0.85F, 0.72F), size(0.35F, 0.45F, 0.38F), size(1.0F, 0.4F, 0.2F)).speed(0.27).family(4).shy(12).calls(Season.WINTER)
		.habits(Habit.HUNTS, Habit.STALKS, Habit.CLIMBS, Habit.WINTER_COAT, Habit.LONER).voices(
		new Kind.Voice(null, "entity.ocelot.hurt", "entity.ocelot.death", "entity.cat.hiss", "entity.fox.screech", null, 0.65F),
		new Kind.Voice("entity.ocelot.ambient", "entity.ocelot.hurt", "entity.ocelot.death", null, null, null, 1.4F)));
	/** Small, afraid of nothing, and always at the dead animals first. */
	public static final EntityType<WildAnimal> WOLVERINE = animal("wolverine", 1, 1, 2, new Kind(
		"wolverine", size(0.7F, 0.65F, 0.5F), size(0.4F, 0.35F, 0.28F), size(1.0F, 0.4F, 0.2F)).speed(0.26).family(4).shy(12)
		.habits(Habit.HUNTS, Habit.SCAVENGES, Habit.LONER).voices(
		new Kind.Voice("entity.fox.sniff", BEAR + "hurt", BEAR + "death", BEAR + "warning", null, null, 1.6F),
		new Kind.Voice(null, BEAR + "hurt", BEAR + "death", null, null, null, 2.0F)));

	/** The largest animal of the cold woods. Calm, until somebody comes too close to its calf, or to a bull in autumn. */
	public static final EntityType<WildAnimal> MOOSE = animal("moose", 3, 1, 2, new Kind(
		"moose", size(1.4F, 2.5F, 2.25F), size(0.6F, 1.15F, 1.0F), size(1.9F, 0.75F, 0.4F)).speed(0.24).family(4).fertile(0.6F).shy(18).calls(Season.AUTUMN).females(0.9F).upTo(COOL_LAND)
		.habits(Habit.ANTLERS, Habit.LONER, Habit.WADES, Habit.BROWSES, Habit.KICKS).voices(
		new Kind.Voice(null, "entity.cow.hurt", "entity.cow.death", "entity.hoglin.angry", "entity.hoglin.ambient", "entity.cow.step", 0.55F),
		new Kind.Voice("entity.goat.ambient", "entity.goat.hurt", "entity.goat.death", null, null, "entity.goat.step", 0.9F)));

	public static final NestBlock NEST = Ashes.block("nest", NestBlock::new, BlockBehaviour.Properties.of().mapColor(MapColor.WOOD)
		.noCollision().noOcclusion().randomTicks().strength(0.2F).sound(BlockSoundSets.GRASS).pushReaction(PushReaction.POPPED));
	public static final BlockEntityType<NestBlockEntity> NEST_ENTITY = Registry.register(
		BuiltInRegistries.BLOCK_ENTITY_TYPE, Ashes.id("nest"), FabricBlockEntityTypeBuilder.create(NestBlockEntity::new, NEST).build());
	public static final StoreBlock STORE_BLOCK = Ashes.block("squirrel_store", StoreBlock::new, BlockBehaviour.Properties.of().mapColor(MapColor.DIRT)
		.noCollision().noOcclusion().randomTicks().strength(0.2F).sound(BlockSoundSets.ROOTED_DIRT).pushReaction(PushReaction.POPPED));

	/** Lies where a stag dropped it, and can be put down again. */
	public static final AntlerBlock ANTLER_BLOCK = Ashes.block("antler", AntlerBlock::new, BlockBehaviour.Properties.of().mapColor(MapColor.SAND)
		.noCollision().noOcclusion().instabreak().sound(BlockSoundSets.BONE_BLOCK).pushReaction(PushReaction.POPPED));
	public static final Item ANTLER = Ashes.item("antler", properties -> new BlockItem(ANTLER_BLOCK, properties), new Item.Properties().stacksTo(16));
	/** Of a moose: a blade as broad as a shovel. */
	public static final AntlerBlock MOOSE_ANTLER_BLOCK = Ashes.block("moose_antler", AntlerBlock::new, BlockBehaviour.Properties.of().mapColor(MapColor.SAND)
		.noCollision().noOcclusion().instabreak().sound(BlockSoundSets.BONE_BLOCK).pushReaction(PushReaction.POPPED));
	public static final Item MOOSE_ANTLER = Ashes.item("moose_antler", properties -> new BlockItem(MOOSE_ANTLER_BLOCK, properties), new Item.Properties().stacksTo(4));
	/** The best way to move soil and snow before there is metal. */
	public static final Item ANTLER_SPADE = Ashes.item("antler_spade", Item::new, new Item.Properties().durability(180)
		.delayedComponent(DataComponents.TOOL, context -> new Tool(List.of(Tool.Rule.minesAndDrops(context.getOrThrow(BlockTags.MINEABLE_WITH_SHOVEL), 3.2F)), 1.0F, 1, true))
		.delayedHolderComponent(DataComponents.BLOCK_TRANSFORMER, BlockTransformers.SHOVEL));
	/** Softer than stone. What that is good for is up to the tag soft_hammers. */
	public static final Item ANTLER_HAMMER = Ashes.item("antler_hammer", Item::new, new Item.Properties().durability(60));
	public static final Item VENISON = Ashes.item("venison", Item::new,
		new Item.Properties().food(new FoodProperties.Builder().nutrition(3).saturationModifier(0.3F).build()));
	public static final Item COOKED_VENISON = Ashes.item("cooked_venison", Item::new,
		new Item.Properties().food(new FoodProperties.Builder().nutrition(8).saturationModifier(0.8F).build()));

	/** From a boar. Harder than bone, and pointed by itself. */
	public static final Item BOAR_TUSK = Ashes.item("boar_tusk", Item::new, new Item.Properties());
	/** From a bear, a lynx or a wolverine. Curved and sharp. */
	public static final Item CLAW = Ashes.item("claw", Item::new, new Item.Properties());
	/** Never eat it raw: it is full of worms. */
	public static final Item BEAR_MEAT = food("bear_meat", 3, 0.3F);
	public static final Item COOKED_BEAR_MEAT = food("cooked_bear_meat", 8, 0.9F);
	/** All birds that fly. */
	public static final Item FOWL = food("fowl", 2, 0.3F);
	public static final Item COOKED_FOWL = food("cooked_fowl", 6, 0.6F);
	/** Hares and squirrels. */
	public static final Item SMALL_GAME = food("small_game", 2, 0.3F);
	public static final Item COOKED_SMALL_GAME = food("cooked_small_game", 5, 0.6F);
	/** Whose egg it is. */
	public static final DataComponentType<EntityType<?>> LAID_BY = Registry.register(BuiltInRegistries.DATA_COMPONENT_TYPE, Ashes.id("laid_by"),
		DataComponentType.<EntityType<?>>builder().persistent(BuiltInRegistries.ENTITY_TYPE.byNameCodec()).networkSynchronized(ByteBufCodecs.registry(Registries.ENTITY_TYPE)).build());
	public static final Item WILD_EGG = Ashes.item("wild_egg", WildEggItem::new,
		new Item.Properties().stacksTo(16).food(new FoodProperties.Builder().nutrition(1).saturationModifier(0.2F).build()));
	public static final Item ROASTED_EGG = food("roasted_egg", 4, 0.5F);
	public static final Item NEST_ITEM = Ashes.item("nest", properties -> new BlockItem(NEST, properties), new Item.Properties().useBlockDescriptionPrefix().stacksTo(16));

	static {
		SPAWNS.forEach(spawn -> Ashes.item(spawn.name + "_spawn_egg", SpawnEggItem::new, new Item.Properties().spawns(spawn.type).dispensed(DispenseBehaviorIds.SPAWN_EGG)));
	}

	@FunctionalInterface
	public interface Born {
		void onBorn(WildAnimal mother, Animal young);
	}

	@FunctionalInterface
	public interface Robbed {
		void onRobbed(ServerLevel level, BlockPos nest, EntityType<?> bird, Player player);
	}

	@FunctionalInterface
	public interface MayHunt {
		boolean mayHunt(Mob hunter, LivingEntity prey);
	}

	/** Whether this kind is in the south at this time of the year. */
	public static boolean isAwayForWinter(final ServerLevel level, final BlockPos pos, final EntityType<?> type) {
		Kind kind = Kind.of(type);
		return kind != null && kind.has(Habit.MIGRATES) && WildBird.isAway(level, pos, 0.0F);
	}

	/** What this kind carries on its head. */
	public static Item antlerOf(final EntityType<?> type) {
		return type == MOOSE ? MOOSE_ANTLER : ANTLER;
	}

	private static Item food(final String name, final int nutrition, final float saturation) {
		return Ashes.item(name, Item::new, new Item.Properties().food(new FoodProperties.Builder().nutrition(nutrition).saturationModifier(saturation).build()));
	}

	/** What hatches from it, null when it is no egg. */
	static @Nullable EntityType<?> birdOf(final ItemStack egg) {
		return egg.is(WILD_EGG) ? egg.getOrDefault(LAID_BY, PARTRIDGE) : egg.is(ItemTags.EGGS) ? EntityTypes.CHICKEN : null;
	}

	static ItemStack eggOf(final EntityType<?> bird) {
		if (bird == EntityTypes.CHICKEN) {
			return new ItemStack(Items.EGG);
		}

		ItemStack egg = new ItemStack(WILD_EGG);
		egg.set(LAID_BY, bird);
		return egg;
	}

	/** Birds that swim are only found next to water, and some kinds only in cool land, whatever the biome. */
	private static boolean canSpawn(final EntityType<WildAnimal> type, final Kind kind, final ServerLevelAccessor level, final EntitySpawnReason reason, final BlockPos pos, final RandomSource random) {
		return Animal.checkAnimalSpawnRules(type, level, reason, pos, random) && (!kind.has(Habit.SWIMS) || isNearWater(level, pos))
			&& isCoolEnough(type, pos);
	}

	/** Whether the year is cool enough for them here. Kinds that are not ours live wherever their biomes are. */
	public static boolean isCoolEnough(final EntityType<?> type, final BlockPos pos) {
		Kind kind = Kind.of(type);
		return kind == null || ClimateMath.yearAverage(ClimateMath.latitude(pos.getZ(), AshesConfig.get().blocksFromHotToCold), pos.getY()) <= kind.hottest();
	}

	/** Looks only at its own chunk: while land is made, the ones around it belong to others. */
	public static boolean isNearWater(final LevelAccessor level, final BlockPos pos) {
		ChunkAccess chunk = level.getChunk(pos);
		for (int x = 1; x < 16; x += WATER_STEP) {
			for (int z = 1; z < 16; z += WATER_STEP) {
				int y = chunk.getHeight(Heightmap.Types.MOTION_BLOCKING_NO_LEAVES, x, z);
				if (chunk.getFluidState(chunk.getPos().getBlockAt(x, y, z)).is(FluidTags.WATER)) {
					return true;
				}
			}
		}

		return false;
	}

	/** Lives in the biomes of the tag with its name, in herds of this size. The weight is compared with vanilla's, sheep have 12. */
	private record Spawn(EntityType<WildAnimal> type, String name, int weight, int fewest, int most) {
	}

	@Override
	public void initialize() {
		for (Spawn spawn : SPAWNS) {
			BiomeModifications.addSpawn(BiomeSelectors.tag(TagKey.create(Registries.BIOME, Ashes.id(spawn.name))), MobCategory.CREATURE, spawn.type, spawn.weight, spawn.fewest, spawn.most);
		}

		ServerTickEvents.END_LEVEL_TICK.register(level -> {
			if (level.dimension() == Level.OVERWORLD && level.getGameTime() % COMES_BACK == 0) {
				AwayBirds.of(level).comeBack(level);
			}
		});

		if (AshesConfig.get().fewerFarmAnimals) {
			FARM_ANIMALS.forEach((type, herd) -> {
				BiomeModifications.create(Ashes.id("fewer_" + EntityType.getKey(type).getPath())).add(ModificationPhase.REPLACEMENTS, BiomeSelectors.all(), (biome, context) -> {
					boolean lived = context.getMobSpawnSettings().removeSpawnsOfEntityType(type);
					if (lived && biome.hasTag(TagKey.create(Registries.BIOME, Ashes.id(EntityType.getKey(type).getPath())))) {
						context.getMobSpawnSettings().addSpawn(MobCategory.CREATURE, new MobSpawnSettings.SpawnerData(type, new UniformInt(herd.fewest, herd.most)), herd.weight);
					}
				});
			});
		}

		NEWCOMERS.forEach((type, herd) ->
			BiomeModifications.addSpawn(BiomeSelectors.tag(biomes("also/", type)), MobCategory.CREATURE, type, herd.weight, herd.fewest, herd.most));
		for (EntityType<?> type : MISPLACED) {
			BiomeModifications.create(Ashes.id("misplaced_" + EntityType.getKey(type).getPath())).add(ModificationPhase.REMOVALS, BiomeSelectors.tag(biomes("without/", type)),
				context -> context.getMobSpawnSettings().removeSpawnsOfEntityType(type));
		}

		if (AshesConfig.get().boarsReplacePigs) {
			BiomeModifications.create(Ashes.id("boars_replace_pigs")).add(ModificationPhase.REMOVALS, BiomeSelectors.all(),
				context -> context.getMobSpawnSettings().removeSpawnsOfEntityType(EntityTypes.PIG));
		}
	}

	private record Herd(int weight, int fewest, int most) {
	}

	/** Vanilla's animals of the farm and the open land, which are rare. Each lives in the biomes of the tag with its name, in place of vanilla's numbers. */
	private static final Map<EntityType<?>, Herd> FARM_ANIMALS = Map.of(
		EntityTypes.SHEEP, new Herd(2, 3, 5),
		EntityTypes.COW, new Herd(2, 2, 4),
		EntityTypes.CHICKEN, new Herd(3, 2, 4),
		EntityTypes.HORSE, new Herd(1, 3, 5),
		EntityTypes.DONKEY, new Herd(1, 1, 2),
		EntityTypes.RABBIT, new Herd(2, 1, 2)
	);

	/** Vanilla's animals that also live where vanilla has none, in the biomes of the tag {@code also/<name>}. */
	private static final Map<EntityType<?>, Herd> NEWCOMERS = Map.of(
		EntityTypes.FOX, new Herd(2, 1, 2),
		EntityTypes.GOAT, new Herd(5, 1, 3)
	);
	/** Vanilla's animals that do not belong in the biomes of the tag {@code without/<name>}. */
	private static final List<EntityType<?>> MISPLACED = List.of(EntityTypes.LLAMA);

	private static TagKey<Biome> biomes(final String folder, final EntityType<?> type) {
		return TagKey.create(Registries.BIOME, Ashes.id(folder + EntityType.getKey(type).getPath()));
	}

	private static EntityDimensions size(final float width, final float height, final float eyes) {
		return EntityDimensions.scalable(width, height).withEyeHeight(eyes);
	}

	private static AttributeSupplier.Builder attributes(final Kind kind) {
		AttributeSupplier.Builder attributes = Animal.createAnimalAttributes().add(Attributes.MAX_HEALTH, 10.0).add(Attributes.MOVEMENT_SPEED, kind.speed());
		return kind.has(Habit.WADES) ? attributes.add(Attributes.STEP_HEIGHT, 1.1).add(Attributes.WATER_MOVEMENT_EFFICIENCY, 0.7) : attributes;
	}

	private static EntityType<WildAnimal> animal(final String name, final int weight, final int fewest, final int most, final Kind kind) {
		EntityType<WildAnimal> type = Registry.register(BuiltInRegistries.ENTITY_TYPE, Ashes.id(name), FabricEntityType.Builder.<WildAnimal>createMob(kind.flies() ? WildBird::new : WildAnimal::new, MobCategory.CREATURE,
			mob -> mob.spawnPlacement(SpawnPlacementTypes.ON_GROUND, Heightmap.Types.MOTION_BLOCKING_NO_LEAVES, (each, level, reason, pos, random) -> canSpawn(each, kind, level, reason, pos, random))
				.defaultAttributes(() -> attributes(kind)))
			.sized(kind.adult().width(), kind.adult().height()).eyeHeight(kind.adult().eyeHeight()).clientTrackingRange(10)
			.build(Ashes.key(Registries.ENTITY_TYPE, name)));
		Kind.put(type, kind);
		SPAWNS.add(new Spawn(type, name, weight, fewest, most));
		return type;
	}
}
