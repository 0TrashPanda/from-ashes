package dev.trashpanda.fromashes.test;

import dev.trashpanda.fromashes.core.Ashes;
import dev.trashpanda.fromashes.core.AshesConfig;
import dev.trashpanda.fromashes.growing.YearlyPlant;
import net.fabricmc.fabric.api.client.gametest.v1.FabricClientGameTest;
import net.fabricmc.fabric.api.client.gametest.v1.context.ClientGameTestContext;
import net.minecraft.core.BlockPos;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.core.registries.Registries;
import net.minecraft.resources.Identifier;
import net.minecraft.resources.ResourceKey;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.tags.BlockTags;
import net.minecraft.tags.TagKey;
import net.minecraft.world.level.biome.Biome;
import net.minecraft.world.level.biome.NoiseBiomeResolver;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.LeavesBlock;
import net.minecraft.world.level.block.RotatedPillarBlock;
import net.minecraft.world.level.block.VegetationBlock;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.chunk.LevelChunk;
import net.minecraft.world.level.chunk.LevelChunkSection;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.Comparator;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.Set;
import java.util.TreeMap;
import java.util.function.Predicate;
import java.util.stream.Collectors;

/**
 * Counts what new land has in each biome, and how far a player walks to the nearest of a few things. Only runs when ASHES_SCREENSHOTS
 * names it. ASHES_BIOMES names the biomes, or all of them are done.
 */
public class PlantCounts implements FabricClientGameTest {
	private static final int SITES = 4;
	/** In chunks. */
	private static final int REACH = 3;
	private static final int FURTHEST = 9_000;
	private static final int STEP = 96;
	private static final List<String> BIOMES = List.of("plains", "sunflower_plains", "forest", "flower_forest", "birch_forest", "old_growth_birch_forest", "dappled_forest", "dark_forest",
		"cherry_grove", "meadow", "taiga", "old_growth_pine_taiga", "old_growth_spruce_taiga", "snowy_taiga", "snowy_plains", "grove", "windswept_hills", "windswept_forest", "stony_peaks",
		"swamp", "mangrove_swamp", "river", "frozen_river", "beach", "savanna", "savanna_plateau", "windswept_savanna", "desert", "badlands", "wooded_badlands", "jungle", "bamboo_jungle", "sparse_jungle");
	private static final Set<Block> ALSO = Set.of(Blocks.PUMPKIN, Blocks.MELON, Blocks.SUGAR_CANE, Blocks.CACTUS, Blocks.BAMBOO);
	/** What nobody counts. */
	private static final Set<Block> EVERYWHERE = Set.of(Blocks.SHORT_GRASS, Blocks.TALL_GRASS, Blocks.LEAF_LITTER, Blocks.SEAGRASS, Blocks.TALL_SEAGRASS);

	private record Site(BlockPos middle, float yearAverage) {
	}

	@Override
	public void runTest(final ClientGameTestContext context) {
		if (!getClass().getSimpleName().equals(System.getenv("ASHES_SCREENSHOTS"))) {
			return;
		}

		AshesConfig.get().blocksFromHotToCold = new AshesConfig().blocksFromHotToCold;
		List<String> biomes = Arrays.stream(Objects.requireNonNullElse(System.getenv("ASHES_BIOMES"), "").split(",")).filter(name -> !name.isBlank()).toList();
		try (var world = context.worldBuilder().setUseConsistentSettings(false).adjustSettings(settings -> settings.setSeed("42")).create()) {
			world.getServer().runOnServer(server -> {
				ServerLevel level = server.overworld();
				for (String biome : biomes.isEmpty() ? BIOMES : biomes) {
					count(level, biome);
				}

				walk(level);
			});
		}
	}

	private static ResourceKey<Biome> biome(final String name) {
		return ResourceKey.create(Registries.BIOME, Identifier.withDefaultNamespace(name));
	}

	/** Without making any land. */
	private static boolean is(final NoiseBiomeResolver biomes, final int x, final int z, final Predicate<ResourceKey<Biome>> wanted) {
		return biomes.getNoiseBiome(x >> 2, 64 >> 2, z >> 2).unwrapKey().filter(wanted).isPresent();
	}

	/** From the cold to the hot, because what grows also depends on that. */
	private static List<Site> sites(final NoiseBiomeResolver biomes, final ResourceKey<Biome> biome) {
		List<Site> found = new ArrayList<>();
		for (int x = -FURTHEST; x <= FURTHEST; x += STEP) {
			for (int z = -FURTHEST; z <= FURTHEST; z += STEP) {
				BlockPos pos = new BlockPos(x, 64, z);
				if (is(biomes, x, z, biome::equals) && is(biomes, x + 24, z + 24, biome::equals)) {
					found.add(new Site(pos, YearlyPlant.yearAverage(pos)));
				}
			}
		}

		found.sort(Comparator.comparingDouble(Site::yearAverage).thenComparingInt(site -> Math.abs(site.middle().getX())));
		List<Site> sites = new ArrayList<>();
		for (int i = 0; i < SITES && !found.isEmpty(); i++) {
			// One from the middle of each quarter.
			Site site = found.get((2 * i + 1) * found.size() / (2 * SITES));
			if (sites.stream().noneMatch(other -> other.middle().distManhattan(site.middle()) < 2 * 16 * REACH + 32)) {
				sites.add(site);
			}
		}

		return sites;
	}

	private static void count(final ServerLevel level, final String name) {
		ResourceKey<Biome> biome = biome(name);
		for (Site site : sites(resolver(level), biome)) {
			Map<String, Integer> trees = new TreeMap<>();
			Map<String, Integer> plants = new TreeMap<>();
			int columns = 0;
			long start = System.nanoTime();
			for (int x = -REACH; x <= REACH; x++) {
				for (int z = -REACH; z <= REACH; z++) {
					level.getChunk((site.middle().getX() >> 4) + x, (site.middle().getZ() >> 4) + z);
				}
			}

			long spent = System.nanoTime() - start;
			for (int x = -REACH; x <= REACH; x++) {
				for (int z = -REACH; z <= REACH; z++) {
					columns += count(level, level.getChunk((site.middle().getX() >> 4) + x, (site.middle().getZ() >> 4) + z), biome, trees, plants);
				}
			}

			float chunks = columns / 256.0F;
			Ashes.LOGGER.info("COUNT {} at {} {}, {} degrees, {} chunks, {} ms each | {} | {}", name, site.middle().getX(), site.middle().getZ(), Math.round(site.yearAverage()), Math.round(chunks),
				spent / 1_000_000 / ((2 * REACH + 1) * (2 * REACH + 1)), per(trees, chunks), per(plants, chunks));
		}
	}

	/** For each hundred chunks of the biome. */
	private static String per(final Map<String, Integer> counts, final float chunks) {
		return counts.entrySet().stream().sorted(Map.Entry.<String, Integer>comparingByValue().reversed()).map(entry -> entry.getKey() + " " + Math.round(100.0F * entry.getValue() / chunks)).collect(Collectors.joining(", "));
	}

	/** @return how many columns are of the biome */
	private static int count(final ServerLevel level, final LevelChunk chunk, final ResourceKey<Biome> biome, final Map<String, Integer> trees, final Map<String, Integer> plants) {
		boolean[] here = new boolean[256];
		int columns = 0;
		for (int i = 0; i < 256; i++) {
			here[i] = level.getBiome(new BlockPos(chunk.getPos().getMinBlockX() + (i & 15), 64, chunk.getPos().getMinBlockZ() + (i >> 4))).is(biome);
			columns += here[i] ? 1 : 0;
		}

		for (int index = 0; index < chunk.getSectionsCount(); index++) {
			LevelChunkSection section = chunk.getSection(index);
			if (level.getSectionYFromSectionIndex(index) < 3 || !section.maybeHas(state -> isTree(state) || isPlant(state))) {
				continue;
			}

			for (int i = 0; i < 4096; i++) {
				BlockState state = section.getBlockState(i & 15, i >> 8, i >> 4 & 15);
				if (!here[(i >> 4 & 15) * 16 + (i & 15)] || !isTree(state) && !isPlant(state)) {
					continue;
				}

				BlockPos pos = chunk.getPos().getBlockAt(i & 15, level.getMinY() + index * 16 + (i >> 8), i >> 4 & 15);
				BlockState below = chunk.getBlockState(pos.below());
				if (isTree(state) ? below.is(BlockTags.DIRT) || below.is(BlockTags.SAND) || below.is(Blocks.GRASS_BLOCK) || below.is(Blocks.PODZOL) : !below.is(state.getBlock())) {
					(isTree(state) ? trees : plants).merge(BuiltInRegistries.BLOCK.getKey(state.getBlock()).getPath().replace("_log", ""), 1, Integer::sum);
				}
			}
		}

		return columns;
	}

	private static boolean isTree(final BlockState state) {
		return state.is(BlockTags.LOGS) && state.getOptionalValue(RotatedPillarBlock.AXIS).filter(axis -> axis.isVertical()).isPresent();
	}

	private static boolean isPlant(final BlockState state) {
		return ALSO.contains(state.getBlock()) || state.getBlock() instanceof VegetationBlock && !(state.getBlock() instanceof LeavesBlock) && !EVERYWHERE.contains(state.getBlock());
	}

	private static NoiseBiomeResolver resolver(final ServerLevel level) {
		return level.getChunkSource().getGenerator().getBiomeSource().createUncachedResolver(level.getChunkSource().randomState());
	}

	/** From places near the start of the world to the nearest land where a thing grows, as the crow flies. */
	private static void walk(final ServerLevel level) {
		NoiseBiomeResolver biomes = resolver(level);
		Map<String, Predicate<BlockPos>> things = Map.of(
			"pumpkin", pos -> tagged(biomes, pos, "pumpkins") && YearlyPlant.yearAverage(pos) >= 12.0F,
			"melon", pos -> tagged(biomes, pos, "melons") && YearlyPlant.yearAverage(pos) >= 16.0F,
			"sugar_cane", pos -> tagged(biomes, pos, "sugar_canes") && YearlyPlant.yearAverage(pos) >= 16.0F
		);
		things.forEach((name, grows) -> {
			List<Integer> far = new ArrayList<>();
			for (int x = -4_000; x <= 4_000; x += 1_000) {
				for (int z = -1_500; z <= 1_500; z += 1_000) {
					far.add(nearest(new BlockPos(x, 64, z), grows));
				}
			}

			far.sort(null);
			Ashes.LOGGER.info("WALK {}: half of the time within {}, nearly always within {}, at most {}", name, far.get(far.size() / 2), far.get(far.size() * 9 / 10), far.getLast());
		});
	}

	private static boolean tagged(final NoiseBiomeResolver biomes, final BlockPos pos, final String tag) {
		return biomes.getNoiseBiome(pos.getX() >> 2, 16, pos.getZ() >> 2).is(TagKey.create(Registries.BIOME, Ashes.id(tag)));
	}

	private static int nearest(final BlockPos from, final Predicate<BlockPos> grows) {
		for (int ring = 0; ring < FURTHEST; ring += 64) {
			for (int along = -ring; along <= ring; along += 64) {
				if (grows.test(from.offset(along, 0, -ring)) || grows.test(from.offset(along, 0, ring)) || grows.test(from.offset(-ring, 0, along)) || grows.test(from.offset(ring, 0, along))) {
					return ring;
				}
			}
		}

		return FURTHEST;
	}
}
