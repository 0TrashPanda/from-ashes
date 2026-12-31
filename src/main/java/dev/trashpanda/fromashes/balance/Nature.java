package dev.trashpanda.fromashes.balance;

import dev.trashpanda.fromashes.core.Ashes;
import dev.trashpanda.fromashes.wildlife.Wildlife;
import net.minecraft.core.BlockPos;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.core.registries.Registries;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.tags.TagKey;
import net.minecraft.world.attribute.EnvironmentAttributes;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.MobCategory;
import net.minecraft.world.level.ChunkPos;
import net.minecraft.world.level.biome.MobSpawnSettings;

import java.util.HashMap;
import java.util.List;
import java.util.Map;

/**
 * What lives in an area when nobody disturbs it. It follows from the biomes there and what they say about animals, so it holds for every
 * biome and every animal, also those of other mods.
 */
record Nature(Map<EntityType<?>, Count> kinds) {
	/**
	 * @param most   average number in an area where all the ground suits them
	 * @param group  average size of a herd
	 * @param walks  on land, and stays. Others come and go by vanilla's own rules
	 */
	record Count(double most, double group, boolean walks) {
		/** How much one of them matters. */
		double share() {
			return 1.0 / Math.max(FEW, Math.max(this.most, HERDS * this.group));
		}

		/** How many herds have their home in this very area, when this part of all places suits them. */
		int herds(final long area, final EntityType<?> type, final double suits) {
			return this.walks ? Nature.herds(area, EntityType.getKey(type).hashCode(), suits * this.most / this.group) : 0;
		}
	}

	private static final double FEW = 4.0;
	private static final double HERDS = 1.5;
	/** Fish and bats. */
	private static final double SWARM = 14.0;
	/** Where to look for them: caves have biomes of their own. */
	private static final int[] DEPTHS = {0, 45, 90};
	private static final int CHUNKS = 64;
	private static final List<MobCategory> OTHERS = List.of(MobCategory.AMBIENT, MobCategory.AXOLOTLS, MobCategory.WATER_CREATURE, MobCategory.WATER_AMBIENT, MobCategory.UNDERGROUND_WATER_CREATURE);

	private static final Map<Long, Nature> KNOWN = new HashMap<>();
	private static final Map<EntityType<?>, List<TagKey<EntityType<?>>>> PREY = new HashMap<>();

	static void forget() {
		KNOWN.clear();
	}

	static Nature of(final ServerLevel level, final long area) {
		return KNOWN.computeIfAbsent(area, key -> look(level, key));
	}

	private static Nature look(final ServerLevel level, final long area) {
		Map<EntityType<?>, double[]> sums = new HashMap<>();
		int[][] spots = {{64, 64}, {24, 24}, {104, 24}, {24, 104}, {104, 104}};
		for (int[] spot : spots) {
			BlockPos pos = new BlockPos((ChunkPos.getX(area) << Stocks.SIZE) + spot[0], level.getSeaLevel() + 1, (ChunkPos.getZ(area) << Stocks.SIZE) + spot[1]);
			MobSpawnSettings settings = level.environmentAttributes().getValue(EnvironmentAttributes.NATURAL_MOB_SPAWNS, pos);
			float chance = level.environmentAttributes().getValue(EnvironmentAttributes.CREATURE_WORLD_GEN_SPAWN_PROBABILITY, pos);
			double herds = CHUNKS * chance / (1.0 - Math.min(0.9, chance));
			var walkers = settings.getMobsToSpawn(MobCategory.CREATURE).unwrap();
			double all = walkers.stream().mapToInt(each -> each.weight()).sum();
			walkers.stream().filter(each -> Wildlife.isCoolEnough(each.value().type(), pos)).forEach(each -> {
				double group = 0.5 * (each.value().count().minInclusive() + each.value().count().maxInclusive());
				add(sums, each.value().type(), herds * each.weight() / all * group / spots.length, group);
			});
			for (int depth : DEPTHS) {
				MobSpawnSettings there = level.environmentAttributes().getValue(EnvironmentAttributes.NATURAL_MOB_SPAWNS, pos.below(depth));
				for (MobCategory other : OTHERS) {
					there.getMobsToSpawn(other).unwrap().forEach(each -> sums.put(each.value().type(), new double[] {SWARM, 0.0}));
				}
			}
		}

		Map<EntityType<?>, Count> kinds = new HashMap<>();
		sums.forEach((type, sum) -> kinds.put(type, new Count(sum[0], sum[1], sum[1] > 0.0)));
		return new Nature(Map.copyOf(kinds));
	}

	private static void add(final Map<EntityType<?>, double[]> sums, final EntityType<?> type, final double most, final double group) {
		double[] sum = sums.computeIfAbsent(type, key -> new double[2]);
		sum[0] += most;
		sum[1] = Math.max(sum[1], group);
	}

	/**
	 * Most kinds have less than one herd per area. The same areas always have it, spread evenly: these two steps never fall into a pattern,
	 * and so every kind of the land lives within a few areas from anywhere.
	 */
	static int herds(final long area, final int kind, final double average) {
		double luck = (kind & 0xFFFF) / 65_536.0 + 0.7548776662 * ChunkPos.getX(area) + 0.5698402910 * ChunkPos.getZ(area);
		return (int) Math.floor(average + luck - Math.floor(luck));
	}

	/** By the entity tag {@code prey/<name>}, and {@code prey/<name>_weak} for those that are only caught when young or hurt. */
	static boolean eats(final EntityType<?> hunter, final EntityType<?> other) {
		return PREY.computeIfAbsent(hunter, type -> {
			String name = EntityType.getKey(type).getPath();
			return List.of(TagKey.create(Registries.ENTITY_TYPE, Ashes.id("prey/" + name)), TagKey.create(Registries.ENTITY_TYPE, Ashes.id("prey/" + name + "_weak")));
		}).stream().anyMatch(tag -> BuiltInRegistries.ENTITY_TYPE.wrapAsHolder(other).is(tag));
	}

	static boolean hunts(final EntityType<?> kind, final Nature nature) {
		return nature.kinds.keySet().stream().anyMatch(other -> eats(kind, other));
	}
}
