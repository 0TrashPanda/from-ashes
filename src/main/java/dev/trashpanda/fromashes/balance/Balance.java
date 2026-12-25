package dev.trashpanda.fromashes.balance;

import dev.trashpanda.fromashes.animals.Animals;
import dev.trashpanda.fromashes.core.AshesConfig;
import dev.trashpanda.fromashes.core.AshesModule;
import dev.trashpanda.fromashes.wildlife.Wildlife;
import net.fabricmc.fabric.api.entity.event.v1.ServerLivingEntityEvents;
import net.fabricmc.fabric.api.event.lifecycle.v1.ServerEntityEvents;
import net.fabricmc.fabric.api.event.lifecycle.v1.ServerLifecycleEvents;
import net.fabricmc.fabric.api.event.lifecycle.v1.ServerTickEvents;
import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.util.RandomSource;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntitySpawnReason;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.MobCategory;
import net.minecraft.world.entity.SpawnGroupData;
import net.minecraft.world.entity.SpawnPlacements;
import net.minecraft.world.entity.TamableAnimal;
import net.minecraft.world.level.ChunkPos;
import net.minecraft.world.level.ClipContext;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.LightLayer;
import net.minecraft.world.level.levelgen.Heightmap;
import net.minecraft.world.phys.HitResult;
import net.minecraft.world.phys.Vec3;

import java.util.ArrayList;
import java.util.Collections;
import java.util.Comparator;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Set;
import java.util.TreeMap;

/**
 * Keeps wild animals in balance. Every area remembers how many of each kind it has, compared with what nature has there. Killing makes them
 * fewer, time brings them back, and hunters go where their prey is. Nothing is counted while nobody is there: it is worked out later.
 * New animals walk in from where nobody is looking.
 */
public final class Balance implements AshesModule {
	/** Ticks between two looks at some area near a player, and before the same area is looked at again. */
	private static final int LOOK = 40;
	private static final int AGAIN = 1_200;
	/** Chance per look that a herd walks in where one is missing: it takes a day or two. */
	private static final float WALKS_IN = 0.04F;
	private static final float WALKS_OFF = 0.1F;
	/** Hunters go away when there is less prey than this. */
	private static final double HUNGRY_LAND = 0.4;
	/** With fewer prey than this, hunters leave them alone. */
	private static final double TOO_RARE = 0.3;
	/** Nobody sees animals appear or vanish closer than this. */
	private static final double UNSEEN = 56.0;
	private static final int TRIES = 12;
	/** Along each side of an area, to see whom the ground suits. */
	private static final int SPOTS = 4;
	/** Farther than this, somebody may see it when looking there. */
	private static final double FAR = 176.0;
	private static final double IN_VIEW = 0.4;
	/** A herd often stands on the land next to its home, so a kill counts there too, for this much. */
	private static final double FROM_NEXT = 1.0 / 6.0;
	/** Areas to each side where nobody may be too many: birds fly far. */
	private static final int AROUND = 2;
	/** With so many times the natural number of all kinds together, nobody comes. */
	private static final double CROWDED = 1.1;
	/** Nothing wild appears this close to where somebody sleeps. */
	private static final double HOME = 40.0;
	private static final int REACH = 10;
	private static final int CHUNKS = 8;

	private static final Set<Mob> LOADED = new HashSet<>();
	private static final Map<Long, Long> SEEN = new HashMap<>();
	/** Herds that have their home in each area. */
	private static final Map<Long, Map<EntityType<?>, Integer>> HERDS = new HashMap<>();

	@Override
	public void initialize() {
		ServerEntityEvents.ENTITY_LOAD.register((entity, level) -> {
			if (entity instanceof Mob mob && isWildlife(mob.getType())) {
				LOADED.add(mob);
			}
		});
		ServerEntityEvents.ENTITY_UNLOAD.register((entity, level) -> LOADED.remove(entity));
		ServerLifecycleEvents.SERVER_STOPPED.register(server -> {
			LOADED.clear();
			SEEN.clear();
			HERDS.clear();
			Nature.forget();
		});
		ServerLifecycleEvents.END_DATA_PACK_RELOAD.register((server, resources, success) -> {
			HERDS.clear();
			Nature.forget();
		});
		ServerLivingEntityEvents.AFTER_DEATH.register((entity, source) -> {
			// What hunters take is part of the balance already.
			if (entity instanceof Mob mob && entity.level() instanceof ServerLevel level && isWildlife(mob.getType()) && isWild(mob)
				&& !(source.getEntity() instanceof Mob hunter && isWildlife(hunter.getType()))) {
				taken(level, mob.blockPosition(), mob.getType());
			}
		});
		Wildlife.MAY_HUNT.register((hunter, prey) -> !(hunter.level() instanceof ServerLevel level) || !isOn(level)
			|| stock(level, prey.blockPosition(), prey.getType()) >= TOO_RARE);
		ServerTickEvents.END_LEVEL_TICK.register(level -> {
			if (level.getGameTime() % LOOK == 0 && isOn(level) && !level.players().isEmpty()) {
				RandomSource random = level.getRandom();
				ServerPlayer player = level.players().get(random.nextInt(level.players().size()));
				int reach = REACH << 4;
				BlockPos pos = player.blockPosition().offset(random.nextInt(2 * reach) - reach, 0, random.nextInt(2 * reach) - reach);
				long area = Stocks.area(pos);
				if (level.getGameTime() - SEEN.getOrDefault(area, -(long) AGAIN) >= AGAIN) {
					SEEN.put(area, level.getGameTime());
					look(level, area);
				}
			}
		});
	}

	private static boolean isOn(final ServerLevel level) {
		return AshesConfig.get().animalsInBalance && level.dimension() == Level.OVERWORLD;
	}

	private static boolean isWildlife(final EntityType<?> type) {
		return type.getCategory() != MobCategory.MONSTER && type.getCategory() != MobCategory.MISC;
	}

	/** Belongs to nobody. */
	private static boolean isWild(final Mob mob) {
		return !Animals.trusts(mob) && !mob.hasCustomName() && !mob.isLeashed() && !(mob instanceof TamableAnimal pet && pet.isTame());
	}

	/** One less of this kind lives here. */
	public static void taken(final ServerLevel level, final BlockPos pos, final EntityType<?> kind) {
		if (isOn(level)) {
			for (int x = -1; x <= 1; x++) {
				for (int z = -1; z <= 1; z++) {
					long area = Stocks.next(Stocks.area(pos), x, z);
					Nature.Count count = Nature.of(level, area).kinds().get(kind);
					if (count != null) {
						Stocks.of(level).change(level, area, kind, -count.share() * (x == 0 && z == 0 ? 1.0 : FROM_NEXT));
					}
				}
			}
		}
	}

	/** 1 where all is as usual, less where they got rare. */
	public static double stock(final ServerLevel level, final BlockPos pos, final EntityType<?> kind) {
		return Stocks.of(level).last(Stocks.area(pos), kind);
	}

	/** Whether vanilla may let one appear. Those that walk on land only come by {@link #look}, fish and bats come less often where they are rare. */
	public static boolean allows(final ServerLevel level, final EntityType<?> kind, final BlockPos pos) {
		return !isOn(level) || !isWildlife(kind) || kind.getCategory() != MobCategory.CREATURE && level.getRandom().nextDouble() < stock(level, pos, kind);
	}

	/** Lets days pass in one area. For the tests. */
	public static void age(final ServerLevel level, final BlockPos pos, final double days) {
		Stocks stocks = Stocks.of(level);
		stocks.age(Stocks.area(pos), days);
		stocks.now(level, Stocks.area(pos));
	}

	/** What the numbers are, for whoever tunes the world. */
	public static String describe(final ServerLevel level, final BlockPos pos) {
		long area = Stocks.area(pos);
		Map<EntityType<?>, Double> now = Stocks.of(level).now(level, area);
		StringBuilder text = new StringBuilder("Animals of this area: how common, herds, alive; and in all the loaded land around: usual, alive");
		Map<EntityType<?>, Double> usual = new TreeMap<>(Comparator.comparing(EntityType::getKey));
		for (int x = -4; x <= 4; x++) {
			for (int z = -4; z <= 4; z++) {
				long next = Stocks.next(area, x, z);
				if (isLoaded(level, next)) {
					Nature.of(level, next).kinds().forEach((kind, count) -> usual.merge(kind, expected(level, next, kind, count), Double::sum));
				}
			}
		}

		usual.forEach((kind, there) -> text.append(String.format(Locale.ROOT, "%n%s: %.2f, %d, %d; %.0f, %d", EntityType.getKey(kind).getPath(), now.getOrDefault(kind, 1.0),
			isLoaded(level, area) ? herds(level, area).getOrDefault(kind, 0) : 0, alive(level, area, kind, 0).size(), there, alive(level, area, kind, 4).size())));
		return text.toString();
	}

	private static List<Mob> alive(final ServerLevel level, final long area, final EntityType<?> kind, final int around) {
		return LOADED.stream().filter(mob -> mob.getType() == kind && isNear(level, mob, area, around)).toList();
	}

	private static boolean isLoaded(final ServerLevel level, final long area) {
		int x = ChunkPos.getX(area) * CHUNKS;
		int z = ChunkPos.getZ(area) * CHUNKS;
		for (int chunk = 0; chunk < CHUNKS * CHUNKS; chunk++) {
			if (!level.getChunkSource().hasChunk(x + chunk % CHUNKS, z + chunk / CHUNKS)) {
				return false;
			}
		}

		return true;
	}

	/** Ducks need water and nobody lives in the sea, so it depends on the ground. Only for areas that are loaded. */
	private static Map<EntityType<?>, Integer> herds(final ServerLevel level, final long area) {
		return HERDS.computeIfAbsent(area, key -> {
			Map<EntityType<?>, Integer> herds = new HashMap<>();
			Nature.of(level, area).kinds().forEach((kind, count) -> {
				int suits = 0;
				for (int spot = 0; count.walks() && spot < SPOTS * SPOTS; spot++) {
					int step = (1 << Stocks.SIZE) / SPOTS;
					suits += fits(level, kind, level.getHeightmapPos(Heightmap.Types.MOTION_BLOCKING_NO_LEAVES,
						new BlockPos((ChunkPos.getX(area) << Stocks.SIZE) + step * (spot % SPOTS) + step / 2, 0, (ChunkPos.getZ(area) << Stocks.SIZE) + step * (spot / SPOTS) + step / 2))) ? 1 : 0;
				}

				// A herd that finds no room in one place looks once more.
				double misses = 1.0 - (double) suits / (SPOTS * SPOTS);
				herds.put(kind, count.herds(area, kind, 1.0 - misses * misses));
			});
			return herds;
		});
	}

	private static double expected(final ServerLevel level, final long area, final EntityType<?> kind, final Nature.Count count) {
		return herds(level, area).getOrDefault(kind, 0) * count.group() * Stocks.of(level).last(area, kind);
	}

	/** Compares who is there with who should be, and lets some come or go. */
	private static void look(final ServerLevel level, final long area) {
		if (!isLoaded(level, area)) {
			return;
		}

		Stocks stocks = Stocks.of(level);
		Map<EntityType<?>, Double> now = stocks.now(level, area);
		Nature nature = Nature.of(level, area);
		List<EntityType<?>> kinds = new ArrayList<>(nature.kinds().keySet());
		Collections.shuffle(kinds, new java.util.Random(level.getRandom().nextLong()));
		for (EntityType<?> kind : kinds) {
			Nature.Count count = nature.kinds().get(kind);
			if (!count.walks()) {
				continue;
			}

			double stock = now.get(kind);
			if (Nature.hunts(kind, nature) && stock < HUNGRY_LAND && level.getRandom().nextFloat() < WALKS_OFF) {
				walkOff(level, area, kind, count);
			} else if (herds(level, area).getOrDefault(kind, 0) > 0 && level.getRandom().nextFloat() < WALKS_IN && isMissing(level, area, kind, count)) {
				walkIn(level, area, kind, (int) Math.max(1, Math.round(count.group() * Math.min(1.0, stock))));
				return;
			}
		}
	}

	/** Herds wander over the borders, so the land around has to have room for them too. */
	private static boolean isMissing(final ServerLevel level, final long area, final EntityType<?> kind, final Nature.Count count) {
		if (alive(level, area, kind, 0).size() > expected(level, area, kind, count) - 0.5 * count.group()) {
			return false;
		}

		double room = 0.0;
		double wide = 0.0;
		double all = 0.0;
		for (int x = -AROUND; x <= AROUND; x++) {
			for (int z = -AROUND; z <= AROUND; z++) {
				long next = Stocks.next(area, x, z);
				Map<EntityType<?>, Nature.Count> kinds = isLoaded(level, next) ? Nature.of(level, next).kinds() : Map.of();
				if (kinds.containsKey(kind)) {
					double there = expected(level, next, kind, kinds.get(kind));
					wide += there;
					room += Math.max(Math.abs(x), Math.abs(z)) <= 1 ? there : 0.0;
				}

				if (Math.max(Math.abs(x), Math.abs(z)) <= 1) {
					all += kinds.entrySet().stream().mapToDouble(each -> expected(level, next, each.getKey(), each.getValue())).sum();
				}
			}
		}

		return alive(level, area, kind, 1).size() <= room - 0.5 * count.group() && alive(level, area, kind, AROUND).size() <= CROWDED * wide
			&& LOADED.stream().filter(mob -> mob.getType().getCategory() == MobCategory.CREATURE && isNear(level, mob, area, 1)).count() < CROWDED * all;
	}

	private static boolean isNear(final ServerLevel level, final Mob mob, final long area, final int around) {
		return mob.level() == level && mob.isAlive() && isWild(mob)
			&& Math.abs((mob.getBlockX() >> Stocks.SIZE) - ChunkPos.getX(area)) <= around && Math.abs((mob.getBlockZ() >> Stocks.SIZE) - ChunkPos.getZ(area)) <= around;
	}

	/** A herd comes to an area. Returns how many. Public for the tests. */
	public static int walkIn(final ServerLevel level, final BlockPos pos, final EntityType<?> kind, final int size) {
		return walkIn(level, Stocks.area(pos), kind, size);
	}

	private static int walkIn(final ServerLevel level, final long area, final EntityType<?> kind, final int size) {
		RandomSource random = level.getRandom();
		for (int tried = 0; tried < TRIES; tried++) {
			BlockPos pos = level.getHeightmapPos(Heightmap.Types.MOTION_BLOCKING_NO_LEAVES,
				new BlockPos((ChunkPos.getX(area) << Stocks.SIZE) + random.nextInt(1 << Stocks.SIZE), 0, (ChunkPos.getZ(area) << Stocks.SIZE) + random.nextInt(1 << Stocks.SIZE)));
			if (Wildlife.isAwayForWinter(level, pos, kind)) {
				return 0;
			}

			if (!fits(level, kind, pos) || isLivedIn(level, pos) || isSeen(level, Vec3.atBottomCenterOf(pos))) {
				continue;
			}

			SpawnGroupData group = null;
			int came = 0;
			for (int each = 0; each < size; each++) {
				BlockPos beside = level.getHeightmapPos(Heightmap.Types.MOTION_BLOCKING_NO_LEAVES, pos.offset(random.nextInt(7) - 3, 0, random.nextInt(7) - 3));
				BlockPos spot = each > 0 && fits(level, kind, beside) ? beside : pos;
				if (kind.create(level, EntitySpawnReason.NATURAL) instanceof Mob mob) {
					mob.snapTo(spot.getX() + 0.5, spot.getY(), spot.getZ() + 0.5, 360.0F * random.nextFloat(), 0.0F);
					group = mob.finalizeSpawn(level, level.getCurrentDifficultyAt(spot), EntitySpawnReason.NATURAL, group);
					level.addFreshEntity(mob);
					came++;
				}
			}

			return came;
		}

		return 0;
	}

	/** Wild sheep leave the grass around a home alone. */
	public static boolean mayGraze(final Mob mob) {
		return !(mob.level() instanceof ServerLevel level) || !isWild(mob) || !isLivedIn(level, mob.blockPosition());
	}

	/** By the light of a fire, or close to a bed. */
	private static boolean isLivedIn(final ServerLevel level, final BlockPos pos) {
		return level.getBrightness(LightLayer.BLOCK, pos) > 0 || level.players().stream().map(ServerPlayer::getRespawnConfig)
			.anyMatch(home -> home != null && home.respawnData().dimension() == level.dimension() && home.respawnData().pos().closerThan(pos, HOME));
	}

	private static boolean isSeen(final ServerLevel level, final Vec3 at) {
		Vec3 body = at.add(0.0, 1.0, 0.0);
		return level.players().stream().anyMatch(player -> {
			Vec3 way = body.subtract(player.getEyePosition());
			return way.length() < UNSEEN || way.length() < FAR && way.normalize().dot(player.getLookAngle()) > IN_VIEW
				&& level.clip(new ClipContext(player.getEyePosition(), body, ClipContext.Block.VISUAL, ClipContext.Fluid.NONE, player)).getType() == HitResult.Type.MISS;
		});
	}

	private static boolean fits(final ServerLevel level, final EntityType<?> kind, final BlockPos pos) {
		return SpawnPlacements.isSpawnPositionOk(kind, level, pos) && SpawnPlacements.checkSpawnRules(kind, level, EntitySpawnReason.NATURAL, pos, level.getRandom())
			&& level.noCollision(kind.getSpawnAABB(pos.getX() + 0.5, pos.getY(), pos.getZ() + 0.5));
	}

	/** Hunters without prey move to the neighbour that has the most. */
	private static void walkOff(final ServerLevel level, final long area, final EntityType<?> kind, final Nature.Count count) {
		List<Mob> here = alive(level, area, kind, 0);
		if (here.isEmpty() || here.stream().anyMatch(mob -> isSeen(level, mob.position()))) {
			return;
		}

		Stocks stocks = Stocks.of(level);
		long best = area;
		double most = 0.0;
		for (int x = -1; x <= 1; x++) {
			for (int z = -1; z <= 1; z++) {
				long next = Stocks.next(area, x, z);
				double prey = Nature.of(level, next).kinds().keySet().stream().filter(other -> Nature.eats(kind, other)).mapToDouble(other -> stocks.last(next, other)).sum();
				if (prey > most) {
					most = prey;
					best = next;
				}
			}
		}

		here.forEach(Entity::discard);
		if (best != area) {
			stocks.change(level, best, kind, here.size() * count.share());
		}
	}
}
