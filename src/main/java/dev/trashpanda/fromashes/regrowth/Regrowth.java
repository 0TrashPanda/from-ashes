package dev.trashpanda.fromashes.regrowth;

import dev.trashpanda.fromashes.climate.SeasonEvents;
import dev.trashpanda.fromashes.core.Ashes;
import dev.trashpanda.fromashes.core.AshesConfig;
import dev.trashpanda.fromashes.core.AshesModule;
import dev.trashpanda.fromashes.growing.Growing;
import dev.trashpanda.fromashes.regrowth.Grove.Tree;
import dev.trashpanda.fromashes.trunks.LivingWood;
import dev.trashpanda.fromashes.trunks.Trunks;
import dev.trashpanda.fromashes.youngtrees.Part;
import dev.trashpanda.fromashes.youngtrees.YoungTree;
import dev.trashpanda.fromashes.youngtrees.YoungTrees;
import dev.trashpanda.fromashes.youngtrees.YoungTrunkBlock;
import net.fabricmc.fabric.api.event.lifecycle.v1.ServerLifecycleEvents;
import net.fabricmc.fabric.api.event.lifecycle.v1.ServerTickEvents;
import net.fabricmc.fabric.api.event.player.PlayerBlockBreakEvents;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.core.Registry;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.tags.BlockTags;
import net.minecraft.util.RandomSource;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.sounds.BlockSoundSets;
import net.minecraft.world.level.block.state.BlockBehaviour;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.chunk.LevelChunk;
import net.minecraft.world.level.levelgen.Heightmap;
import org.jspecify.annotations.Nullable;

import java.util.ArrayList;
import java.util.Collections;
import java.util.List;

/**
 * A trial: forests grow back to what they were, and never further. Each chunk knows the trees it had when the world was new. Where one of
 * them is gone and a grown tree of its kind stands near, a new one comes up in its place. Land that never had a tree never gets one.
 * To take it out again: this package, its line in FromAshes, its call in BlockMixin, and its settings.
 */
public final class Regrowth implements AshesModule {
	public static final StumpBlock STUMP = Ashes.block("stump", StumpBlock::new,
		BlockBehaviour.Properties.of().strength(2.0F).sound(BlockSoundSets.WOOD).noOcclusion().randomTicks().ignitedByLava());

	private static final long DAY = 24_000L;
	/** Until two of three gaps are closed: two years. */
	private static final double DAYS_TO_CLOSE = 96.0;
	/** A tree that came up longer ago than this is tall by now. */
	private static final long GROWS_UP_IN = 12L * DAY;
	/** A long time goes by in this many steps, so that new trees have young ones too. */
	private static final int STEPS = 40;
	/** How far from its parent a tree comes up. */
	private static final int SEEDS_FALL = 24;
	private static final int STRAYS = 2;
	private static final int TRIES = 5;
	private static final int SLOPE = 3;
	/** Planting is most of the work. What does not fit in is done the next time, about a second later. */
	private static final int TREES_PER_VISIT = 2;
	private static final int TREES_PER_TICK = 4;
	private static final int STEP_EVERY = 5;

	/** Only used on the server thread. */
	private static long tick;
	private static int grownThisTick;

	@Override
	public void initialize() {
		Registry.register(BuiltInRegistries.FEATURE_TYPE, Ashes.id("fallen_tree"), FallenTree.CODEC);
		Grove.register();
		Pasture.register();
		Traces.register();
		SeasonEvents.COLUMN.register(Regrowth::visit);
		SeasonEvents.COLUMN.register(Pasture::visit);
		YoungTrees.SPROUTED.register(Regrowth::planted);
		PlayerBlockBreakEvents.AFTER.register((level, player, pos, state, entity) -> {
			if (level instanceof ServerLevel server) {
				Traces.gone(server, pos);
				if (state.is(STUMP) || state.is(YoungTrees.TRUNK) && state.getValue(YoungTrunkBlock.PART) == Part.STUMP) {
					Grove.dugOut(server, pos);
				} else if (Trunks.is(state) && !player.isCreative()) {
					leaveStump(server, pos, state);
				}
			}
		});
		ServerTickEvents.END_LEVEL_TICK.register(level -> {
			if (level.getGameTime() % STEP_EVERY == 0 && isOn(level)) {
				level.players().forEach(player -> Traces.walks(level, player));
			}
		});
		ServerLifecycleEvents.SERVER_STOPPED.register(server -> Traces.forgetPlayers());
	}

	private static boolean isOn(final ServerLevel level) {
		return AshesConfig.get().forestsGrowBack && level.dimension() == Level.OVERWORLD;
	}

	private static void visit(final ServerLevel level, final BlockPos column) {
		if (!isOn(level)) {
			return;
		}

		LevelChunk chunk = level.getChunkAt(column);
		Grove grove = Grove.of(level, chunk);
		long clock = level.getOverworldClockTime();
		if (clock < grove.seen()) {
			Grove.keep(chunk, grove.seenAt(clock));
		} else if (clock - grove.seen() >= DAY && !grove.wild().isEmpty()) {
			if (level.getGameTime() != tick) {
				tick = level.getGameTime();
				grownThisTick = 0;
			}

			if (grownThisTick < TREES_PER_TICK) {
				grownThisTick += catchUp(level, chunk, TREES_PER_VISIT);
			}
		}
	}

	/**
	 * Works out what grew since somebody was here.
	 *
	 * @param most stops after so many new trees. The rest of the time is left for the next call
	 * @return how many trees came up
	 */
	static int catchUp(final ServerLevel level, final LevelChunk chunk, final int most) {
		Grove grove = Grove.of(level, chunk);
		long clock = level.getOverworldClockTime();
		List<Tree> gone = new ArrayList<>(grove.wild().stream().filter(tree -> !tree.stands(level)).toList());
		long passed = clock - grove.seen();
		int room = gone.size() - (int) grove.planted().stream().filter(tree -> tree.stands(level)).count();
		if (passed <= 0 || room <= 0) {
			Grove.keep(chunk, grove.seenAt(clock));
			return 0;
		}

		RandomSource random = level.getRandom();
		List<Tree> parents = parents(level, chunk);
		int steps = (int) Math.clamp(passed / DAY, 1, STEPS);
		double chance = -Math.expm1(-(double) passed / DAY / steps / DAYS_TO_CLOSE);
		int grown = 0;
		for (int step = 0; step < steps && !gone.isEmpty() && room > 0; step++) {
			long age = passed - passed * step / steps;
			Collections.shuffle(gone, new java.util.Random(random.nextLong()));
			for (Tree tree : List.copyOf(gone)) {
				if (room <= 0 || random.nextDouble() >= chance || !hasParent(parents, tree)) {
					continue;
				}

				Tree now = grow(level, tree, age, random);
				if (now != null) {
					grove = grove.replace(tree, now);
					gone.remove(tree);
					room--;
					if (now.isTall(level)) {
						parents.add(now);
					}

					if (++grown >= most) {
						Grove.keep(chunk, grove.seenAt(clock - age + passed / steps));
						return grown;
					}
				}
			}
		}

		Grove.keep(chunk, grove.seenAt(clock));
		return grown;
	}

	/** Every tall tree around. */
	private static List<Tree> parents(final ServerLevel level, final LevelChunk middle) {
		List<Tree> parents = new ArrayList<>();
		int reach = (SEEDS_FALL + 15) / 16;
		for (int x = -reach; x <= reach; x++) {
			for (int z = -reach; z <= reach; z++) {
				LevelChunk chunk = level.getChunkSource().getChunkNow(middle.getPos().x() + x, middle.getPos().z() + z);
				if (chunk != null) {
					Grove grove = Grove.of(level, chunk);
					grove.wild().stream().filter(tree -> tree.isTall(level)).forEach(parents::add);
					grove.planted().stream().filter(tree -> tree.isTall(level)).forEach(parents::add);
				}
			}
		}

		return parents;
	}

	private static boolean hasParent(final List<Tree> parents, final Tree child) {
		for (Tree parent : parents) {
			// Poplars of every colour are one kind.
			if (parent.kind().sapling() == child.kind().sapling() && Math.hypot(parent.foot().getX() - child.foot().getX(), parent.foot().getZ() - child.foot().getZ()) <= SEEDS_FALL) {
				return true;
			}
		}

		return false;
	}

	/** Close to where the old one stood, or out of its stump. */
	private static @Nullable Tree grow(final ServerLevel level, final Tree tree, final long age, final RandomSource random) {
		boolean tall = age >= GROWS_UP_IN;
		if (!tall && Growing.isTooCold(level, tree.foot())) {
			return null;
		}

		BlockState stump = level.getBlockState(tree.foot());
		boolean fromStump = stump.is(STUMP) && stump.getValue(StumpBlock.SHOOTS) > 0;
		for (int go = 0; go < TRIES; go++) {
			boolean here = tree.great() || fromStump || go == TRIES - 1;
			BlockPos foot = here ? tree.foot() : beside(level, tree.foot(), random);
			if (foot == null || !here && isCrowded(level, foot) || Traces.near(level, foot)) {
				continue;
			}

			List<BlockPos> feet = new Tree(foot, tree.kind(), tree.great()).feet();
			List<BlockState> before = feet.stream().map(level::getBlockState).toList();
			if (!feet.stream().allMatch(pos -> isClear(level, pos, tree.kind()))) {
				continue;
			}

			for (BlockPos pos : feet) {
				if (!YoungTrees.place(level, pos, tree.kind(), random, true)) {
					for (int i = 0; i < feet.size(); i++) {
						if (!level.getBlockState(feet.get(i)).is(YoungTrees.TRUNK)) {
							level.setBlock(feet.get(i), before.get(i), Block.UPDATE_ALL);
						}
					}

					return null;
				}
			}

			if (tall) {
				YoungTrees.growUp(level, foot, random);
			}

			// By now the old one has rotted away.
			for (BlockPos pos : tree.feet()) {
				if (isStump(level.getBlockState(pos))) {
					level.setBlockAndUpdate(pos, Blocks.AIR.defaultBlockState());
				}
			}

			return tree.movedTo(foot);
		}

		return null;
	}

	/** In the same chunk, on the ground, and not on another level. */
	private static @Nullable BlockPos beside(final ServerLevel level, final BlockPos foot, final RandomSource random) {
		BlockPos pos = foot.offset(random.nextIntBetweenInclusive(-STRAYS, STRAYS), 0, random.nextIntBetweenInclusive(-STRAYS, STRAYS));
		if (pos.getX() >> 4 != foot.getX() >> 4 || pos.getZ() >> 4 != foot.getZ() >> 4) {
			return null;
		}

		BlockPos ground = level.getHeightmapPos(Heightmap.Types.MOTION_BLOCKING_NO_LEAVES, pos);
		return Math.abs(ground.getY() - foot.getY()) > SLOPE ? null : ground;
	}

	private static boolean isCrowded(final ServerLevel level, final BlockPos foot) {
		for (BlockPos pos : BlockPos.betweenClosed(foot.offset(-STRAYS, 0, -STRAYS), foot.offset(STRAYS, 1, STRAYS))) {
			BlockState state = level.getBlockState(pos);
			if (state.is(BlockTags.PREVENTS_NEARBY_LEAF_DECAY) && !isStump(state)) {
				return true;
			}
		}

		return false;
	}

	/** Of a tall tree, or of a young one that does not sprout by itself. Another tree may take its place. */
	private static boolean isStump(final BlockState state) {
		return state.is(STUMP) || state.is(YoungTrees.TRUNK) && !YoungTrunkBlock.lives(state);
	}

	private static boolean isClear(final ServerLevel level, final BlockPos pos, final YoungTree kind) {
		BlockState state = level.getBlockState(pos);
		return (isStump(state) || state.canBeReplaced() && state.getFluidState().isEmpty()) && kind.sapling().defaultBlockState().canSurvive(level, pos);
	}

	/** Somebody's sapling grew. It counts, but it is no part of what nature has here. */
	private static void planted(final ServerLevel level, final BlockPos foot, final YoungTree kind) {
		if (isOn(level)) {
			LevelChunk chunk = level.getChunkAt(foot);
			Grove grove = Grove.of(level, chunk);
			if (grove.wild().stream().noneMatch(tree -> tree.feet().contains(foot))) {
				Grove.keep(chunk, grove.plant(new Tree(foot, kind, false)));
			}
		}
	}

	/** Only the foot of a tree leaves one. */
	private static void leaveStump(final ServerLevel level, final BlockPos pos, final BlockState wood) {
		BlockState ground = level.getBlockState(pos.below());
		if (isOn(level) && level.getBlockState(pos).isAir() && !Trunks.is(ground) && ground.isFaceSturdy(level, pos.below(), Direction.UP)) {
			level.setBlockAndUpdate(pos, STUMP.defaultBlockState().setValue(StumpBlock.KIND, wood.getValue(LivingWood.KIND)).setValue(StumpBlock.SIZE, StumpBlock.Size.of(wood)));
		}
	}

	/** Takes what stands there now for what nature has there. Everything below is for the tests. */
	public static void survey(final ServerLevel level, final LevelChunk chunk) {
		Grove.forget(chunk);
		Grove.of(level, chunk);
	}

	/** What stands there now, young and tall. */
	public static int count(final ServerLevel level, final LevelChunk chunk) {
		return Grove.survey(level, chunk).size();
	}

	public static void forget(final LevelChunk chunk) {
		Grove.forget(chunk);
	}

	/** As if nobody had been there for so many days. */
	public static void leave(final ServerLevel level, final LevelChunk chunk, final double days) {
		Grove.keep(chunk, Grove.of(level, chunk).seenAt(level.getOverworldClockTime() - (long) (days * DAY)));
	}

	/** @return whether there is more to work out */
	public static boolean comeBack(final ServerLevel level, final LevelChunk chunk) {
		catchUp(level, chunk, TREES_PER_VISIT);
		return Grove.of(level, chunk).seen() < level.getOverworldClockTime();
	}

	public static void age(final ServerLevel level, final LevelChunk chunk, final double days) {
		Pasture.age(level, chunk, days);
		leave(level, chunk, days);
		while (comeBack(level, chunk)) {
		}
	}
}
