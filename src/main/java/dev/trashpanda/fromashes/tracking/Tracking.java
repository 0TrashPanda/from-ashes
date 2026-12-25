package dev.trashpanda.fromashes.tracking;

import dev.trashpanda.fromashes.butchering.Butchering;
import dev.trashpanda.fromashes.climate.SnowCover;
import dev.trashpanda.fromashes.core.Ashes;
import dev.trashpanda.fromashes.core.AshesConfig;
import dev.trashpanda.fromashes.core.AshesModule;
import dev.trashpanda.fromashes.wounds.Wounds;
import net.fabricmc.fabric.api.event.lifecycle.v1.ServerEntityEvents;
import net.fabricmc.fabric.api.event.lifecycle.v1.ServerLifecycleEvents;
import net.fabricmc.fabric.api.event.lifecycle.v1.ServerTickEvents;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.tags.TagKey;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.BlockBehaviour;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.material.PushReaction;
import net.minecraft.world.phys.Vec3;

import java.util.HashMap;
import java.util.Iterator;
import java.util.Map;

/** Animals leave footprints on soft ground, and blood when they are hurt. */
public final class Tracking implements AshesModule {
	public static final MarkBlock MARK = Ashes.block("tracks", MarkBlock::new,
		BlockBehaviour.Properties.of().replaceable().noCollision().noOcclusion().instabreak().noLootTable().noTerrainParticles().noSound().pushReaction(PushReaction.POPPED));

	/** Always shows prints. */
	private static final TagKey<Block> SOFT = Ashes.blockTag("tracks/soft");
	/** Only shows prints of animals in a hurry. */
	private static final TagKey<Block> FIRM = Ashes.blockTag("tracks/firm");

	private static final int INTERVAL = 5;
	private static final double STEP = 1.6;
	/** Blocks per tick. */
	private static final double HURRY = 0.16;
	private static final int MINUTE = 1_200;
	/** Every animal leaves droppings about four times a day. They lie there for longer than a day, so they tell who lives here. */
	private static final int DROPPINGS = 6_000;
	private static final int DROPPINGS_LAST = 30 * MINUTE;

	private static final TagKey<Block> NATURAL = Ashes.blockTag("droppings_on");

	/** Where each animal left its last mark. */
	private final Map<LivingEntity, Step> walkers = new HashMap<>();

	@Override
	public void initialize() {
		ServerEntityEvents.ENTITY_LOAD.register((entity, level) -> {
			if (entity instanceof LivingEntity animal && MarkBlock.Kind.of(entity) != null) {
				this.walkers.put(animal, new Step(entity.position(), level.getGameTime()));
			}
		});
		ServerEntityEvents.ENTITY_UNLOAD.register((entity, level) -> this.walkers.remove(entity));
		ServerLifecycleEvents.SERVER_STOPPED.register(server -> this.walkers.clear());
		ServerTickEvents.END_LEVEL_TICK.register(level -> {
			if (AshesConfig.get().tracks && level.getGameTime() % INTERVAL == 0) {
				for (Iterator<Map.Entry<LivingEntity, Step>> all = this.walkers.entrySet().iterator(); all.hasNext(); ) {
					Map.Entry<LivingEntity, Step> walker = all.next();
					if (walker.getKey().level() == level) {
						if (level.getRandom().nextInt(DROPPINGS / INTERVAL) == 0) {
							drop(level, walker.getKey());
						}

						walker.setValue(walk(level, walker.getKey(), walker.getValue()));
					}
				}
			}
		});
	}

	/** Ticks until a mark is gone. */
	static int life(final MarkBlock.Kind kind, final BlockState ground, final boolean snow) {
		if (!kind.isPrint() && kind != MarkBlock.Kind.BLOOD) {
			return DROPPINGS_LAST;
		}

		return MINUTE * (kind == MarkBlock.Kind.BLOOD ? 8 : snow || ground.is(Blocks.SNOW_BLOCK) ? 15 : ground.is(SOFT) ? 6 : 3);
	}

	/** Public for the tests. */
	public static void drop(final ServerLevel level, final LivingEntity animal) {
		MarkBlock.Kind kind = MarkBlock.Kind.droppingsOf(animal);
		// Not on floors somebody made.
		if (kind != null && level.getBlockState(animal.getOnPos()).is(NATURAL) && animal.isAlive() && animal.onGround() && !animal.isBaby()) {
			MarkBlock.leave(level, BlockPos.containing(animal.position().add(0.0, 0.2, 0.0)), kind, Direction.Plane.HORIZONTAL.getRandomDirection(level.getRandom()), DROPPINGS_LAST);
		}
	}

	private static Step walk(final ServerLevel level, final LivingEntity animal, final Step last) {
		Vec3 way = animal.position().subtract(last.at());
		double distance = way.horizontalDistance();
		long now = level.getGameTime();
		if (distance < STEP) {
			// Standing around does not count as walking slowly.
			return distance < 0.1 ? new Step(last.at(), now) : last;
		}

		if (animal.onGround() && !animal.isBaby()) {
			BlockPos feet = BlockPos.containing(animal.position().add(0.0, 0.2, 0.0));
			boolean bleeds = animal.hasEffect(Wounds.BLEEDING) || Butchering.isCarcass(animal);
			BlockState at = level.getBlockState(feet);
			boolean snow = SnowCover.layers(level, feet, at) > 0;
			BlockState ground = level.getBlockState(feet.below());
			Direction ahead = Direction.getApproximateNearest(way.x, 0.0, way.z);
			boolean hurries = distance / Math.max(1L, now - last.time()) > HURRY;
			if (bleeds) {
				MarkBlock.leave(level, feet, MarkBlock.Kind.BLOOD, ahead, life(MarkBlock.Kind.BLOOD, ground, snow));
			} else if (snow || ground.is(SOFT) || hurries && ground.is(FIRM)) {
				MarkBlock.Kind kind = MarkBlock.Kind.of(animal);
				MarkBlock.leave(level, feet, kind, ahead, life(kind, ground, snow));
			}
		}

		return new Step(animal.position(), now);
	}

	private record Step(Vec3 at, long time) {
	}
}
