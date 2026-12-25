package dev.trashpanda.fromashes.geology;

import dev.trashpanda.fromashes.core.Ashes;
import dev.trashpanda.fromashes.core.AshesModule;
import dev.trashpanda.fromashes.material.Materials;
import net.fabricmc.fabric.api.biome.v1.BiomeModifications;
import net.fabricmc.fabric.api.biome.v1.BiomeSelectors;
import net.fabricmc.fabric.api.event.lifecycle.v1.ServerChunkEvents;
import net.minecraft.core.Registry;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.core.registries.Registries;
import net.minecraft.resources.ResourceKey;
import net.minecraft.tags.BiomeTags;
import net.minecraft.tags.TagKey;
import net.minecraft.world.item.BlockItem;
import net.minecraft.world.item.Item;
import net.minecraft.world.level.biome.Biome;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.sounds.BlockSoundSets;
import net.minecraft.world.level.block.state.BlockBehaviour;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.chunk.status.ChunkStatus;
import net.minecraft.world.level.levelgen.GenerationStep;
import net.minecraft.world.level.levelgen.Heightmap;
import net.minecraft.world.level.levelgen.placement.PlacedFeature;
import org.jspecify.annotations.Nullable;

import java.util.Collection;
import java.util.Collections;
import java.util.EnumMap;
import java.util.LinkedHashMap;
import java.util.Locale;
import java.util.Map;
import java.util.function.Function;

/** Rocks, minerals and soils, and everything that puts them in the world. */
public final class GeologyBlocks implements AshesModule {
	/** Chunks are heavy: a few of them fill a slot. */
	public static final int CHUNKS_PER_SLOT = 8;
	/** What the ground is made of, below the soil. */
	public static final TagKey<Block> NATURAL_ROCK = Ashes.blockTag("natural_rock");
	/** Natural ground that loose rocks can lie on. */
	public static final TagKey<Block> ROCKS_LIE_ON = Ashes.blockTag("rocks_lie_on");

	private static final Map<RockVariety, Block> ROCKS = new EnumMap<>(RockVariety.class);
	/** From older worlds. */
	private static final Map<Mineral, MineralRockBlock> MINERAL_ROCKS = new EnumMap<>(Mineral.class);
	/** What the topsoil lies on. Each rock weathers into its own. */
	private static final Map<Rock, Block> SOILS = new EnumMap<>(Rock.class);
	/** By material name. The item form of a loose rock is its chunk. */
	private static final Map<String, LooseRockBlock> LOOSE = new LinkedHashMap<>();
	private static final Map<String, Item> CHUNKS = new LinkedHashMap<>();

	public static final LooseRockBlock LOOSE_OBSIDIAN = loose("obsidian");
	public static final Block IRON_STAINED_SOIL = soil("iron_stained_soil", StainedSoilBlock::new);
	public static final Block COPPER_STAINED_SOIL = soil("copper_stained_soil", StainedSoilBlock::new);

	static {
		for (RockVariety variety : RockVariety.values()) {
			Block block = Ashes.block(name(variety), variety == RockVariety.plain(variety.rock()) ? PlainRockBlock::new : Block::new, ground(variety));
			ROCKS.put(variety, block);
			blockItem(name(variety), block);
		}

		for (Rock rock : Rock.values()) {
			SOILS.put(rock, soil(name(rock) + "_soil", Block::new));
			loose(name(rock));
		}

		for (Mineral mineral : Mineral.WITH_BODIES) {
			MINERAL_ROCKS.put(mineral, Ashes.block(name(mineral) + "_" + name(mineral.host()), properties -> new MineralRockBlock(properties, mineral),
				ground(RockVariety.plain(mineral.host()))));
			loose(name(mineral));
		}

		loose(name(Mineral.QUARTZ));
	}

	@Override
	public void initialize() {
		Registry.register(BuiltInRegistries.MATERIAL_RULE_TYPE, Ashes.id("geology"), GeologyMaterialRule.CODEC);
		Registry.register(BuiltInRegistries.DENSITY_FUNCTION_TYPE, Ashes.id("landforms"), LandformFunction.CODEC);
		Registry.register(BuiltInRegistries.FEATURE_TYPE, Ashes.id("loose_rocks"), LooseRocksFeature.CODEC);

		// A saved chunk keeps the heights of its ground. Those from before the game knew our rocks as ground are far too low.
		ServerChunkEvents.CHUNK_LOAD.register((level, chunk, generated) -> {
			if (!generated) {
				Heightmap.primeHeightmaps(chunk, ChunkStatus.FULL.heightmapsAfter());
			}
		});

		scatter(BiomeTags.IS_RIVER, "loose_rocks/riverbank");
		scatter(BiomeTags.IS_OVERWORLD, "loose_rocks/ground");
		scatter(BiomeTags.IS_OVERWORLD, "loose_rocks/slope");
		scatter(BiomeTags.IS_OVERWORLD, "loose_rocks/boulder");
	}

	/** The ordinary form of a rock, which you can also build with. */
	public static Block rock(final Rock rock) {
		return rock(RockVariety.plain(rock));
	}

	public static Block rock(final RockVariety variety) {
		return ROCKS.get(variety);
	}

	/** What older worlds have instead of a variety. */
	public static Collection<MineralRockBlock> oldRocks() {
		return Collections.unmodifiableCollection(MINERAL_ROCKS.values());
	}

	/** Null for anything that is not natural rock. */
	public static @Nullable RockVariety variety(final BlockState state) {
		if (state.getBlock() instanceof MineralRockBlock old) {
			return old.variety(state.getValue(MineralRockBlock.AMOUNT));
		}

		return ROCKS.entrySet().stream().filter(rock -> state.is(rock.getValue())).map(Map.Entry::getKey).findFirst().orElse(null);
	}

	/** The same, but null as well for rock that somebody built with. */
	public static @Nullable RockVariety untouched(final BlockState state) {
		return state.getValueOrElse(PlainRockBlock.LAID, false) ? null : variety(state);
	}

	/** The block the ground is made of at a height. Only for generating the world. */
	public static BlockState ground(final Geology.Column column, final int y) {
		return rock(column.variety(y)).defaultBlockState();
	}

	public static Block soil(final Rock rock) {
		return SOILS.get(rock);
	}

	public static Item chunk(final Rock rock) {
		return CHUNKS.get(name(rock));
	}

	/** Null for a mineral that only comes in small bits. */
	public static @Nullable Item chunk(final Mineral mineral) {
		return CHUNKS.get(name(mineral));
	}

	public static LooseRockBlock loose(final Rock rock) {
		return LOOSE.get(name(rock));
	}

	public static LooseRockBlock loose(final Mineral mineral) {
		return LOOSE.get(name(mineral));
	}

	public static Map<String, LooseRockBlock> looseRocks() {
		return Collections.unmodifiableMap(LOOSE);
	}

	private static String name(final Enum<?> value) {
		return value.name().toLowerCase(Locale.ROOT);
	}

	private static BlockBehaviour.Properties ground(final RockVariety variety) {
		float hardness = switch (variety) {
			case CRUMBLY_LIMESTONE, CRUMBLY_SANDSTONE -> 1.5F;
			case CRUMBLY_GRANITE, CRUMBLY_BASALT -> 2.0F;
			case CHALK -> 2.5F;
			case SANDSTONE, RUSTY_SANDSTONE, LIMY_SANDSTONE -> 3.0F;
			case LIMESTONE, FLINTY_LIMESTONE, SANDY_LIMESTONE -> 3.5F;
			case BROKEN_ROCK -> 4.0F;
			case WEATHERED_BASALT, GREEN_COPPER_ROCK, BANDED_IRONSTONE -> 5.0F;
			case BASALT, BUBBLY_BASALT, COPPER_LODE, CHERT, BASALT_WITH_GRANITE -> 6.0F;
			case GRANITE, PYRITE_VEIN, GNEISS, BAKED_GRANITE -> 7.0F;
		};
		return BlockBehaviour.Properties.of().sound(BlockSoundSets.STONE).strength(hardness, 6.0F).requiresCorrectToolForDrops();
	}

	private static LooseRockBlock loose(final String material) {
		return LOOSE.computeIfAbsent(material, name -> {
			LooseRockBlock block = Ashes.block("loose_" + name, LooseRockBlock::new,
				BlockBehaviour.Properties.of().sound(BlockSoundSets.STONE).strength(0.8F).noOcclusion());
			CHUNKS.put(name, Ashes.item(name + "_chunk", properties -> new BlockItem(block, properties),
				new Item.Properties().stacksTo(CHUNKS_PER_SLOT).delayedHolderComponent(Materials.MATERIAL, Materials.key(name))));
			return block;
		});
	}

	private static Block soil(final String name, final Function<BlockBehaviour.Properties, Block> factory) {
		Block block = Ashes.block(name, factory, BlockBehaviour.Properties.of().sound(BlockSoundSets.GRAVEL).strength(0.6F));
		blockItem(name, block);
		return block;
	}

	private static void blockItem(final String name, final Block block) {
		Ashes.item(name, properties -> new BlockItem(block, properties), new Item.Properties().useBlockDescriptionPrefix());
	}

	private static void scatter(final TagKey<Biome> biomes, final String feature) {
		ResourceKey<PlacedFeature> key = Ashes.key(Registries.PLACED_FEATURE, feature);
		BiomeModifications.addFeature(BiomeSelectors.tag(biomes), GenerationStep.Decoration.VEGETAL_DECORATION, key);
	}
}
