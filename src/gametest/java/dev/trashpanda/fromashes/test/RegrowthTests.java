package dev.trashpanda.fromashes.test;

import dev.trashpanda.fromashes.climate.SeasonEvents;
import dev.trashpanda.fromashes.core.Ashes;
import dev.trashpanda.fromashes.material.Materials;
import dev.trashpanda.fromashes.regrowth.Regrowth;
import dev.trashpanda.fromashes.regrowth.StumpBlock;
import dev.trashpanda.fromashes.regrowth.Traces;
import dev.trashpanda.fromashes.tools.ToolItems;
import dev.trashpanda.fromashes.youngtrees.YoungTree;
import dev.trashpanda.fromashes.youngtrees.YoungTrees;
import net.fabricmc.fabric.api.gametest.v1.GameTest;
import net.minecraft.core.BlockPos;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.tags.BlockTags;
import net.minecraft.util.RandomSource;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.entity.EntitySpawnReason;
import net.minecraft.world.entity.EntityTypes;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.chunk.LevelChunk;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;

import java.util.ArrayList;
import java.util.List;

/** The world must never fill up with trees. */
public class RegrowthTests {
	private static final int YEAR = 48;
	private static final int GROUND = 150;
	private static final int FAR = 6_000;
	private static final int QUIETLY = Block.UPDATE_CLIENTS | Block.UPDATE_KNOWN_SHAPE | Block.UPDATE_SUPPRESS_DROPS;

	/** Some chunks of grass, far from everything and where it is neither hot nor cold. The western half has a forest. */
	private record Land(ServerLevel level, int chunkX, int chunkZ, int size, List<BlockPos> feet) {
		static Land make(final GameTestHelper helper, final int number, final int size, final YoungTree kind) {
			ServerLevel level = helper.getLevel();
			Land land = new Land(level, FAR / 16 + number * 24, 2, size, new ArrayList<>());
			for (LevelChunk chunk : land.chunks(1)) {
				for (BlockPos pos : BlockPos.betweenClosed(chunk.getPos().getBlockAt(0, GROUND - 2, 0), chunk.getPos().getBlockAt(15, GROUND - 1, 15))) {
					level.setBlock(pos, (pos.getY() == GROUND - 1 ? Blocks.GRASS_BLOCK : Blocks.DIRT).defaultBlockState(), QUIETLY);
				}
			}

			RandomSource random = RandomSource.create(7L);
			for (int x = 0; x < size * 8; x += 7) {
				for (int z = 0; z < size * 16; z += 7) {
					BlockPos foot = land.corner().offset(x + random.nextInt(3), 0, z + random.nextInt(3));
					if (foot.getX() < land.border() && plant(level, foot, kind, random)) {
						land.feet.add(foot);
					}
				}
			}

			land.chunks(0).forEach(chunk -> Regrowth.survey(level, chunk));
			return land;
		}

		private static boolean plant(final ServerLevel level, final BlockPos foot, final YoungTree kind, final RandomSource random) {
			if (!YoungTrees.place(level, foot, kind, random, true)) {
				return false;
			}

			for (int go = 0; go < 20 && !level.getBlockState(foot).is(BlockTags.LOGS); go++) {
				YoungTrees.growUp(level, foot, random);
			}

			return true;
		}

		BlockPos corner() {
			return new BlockPos(this.chunkX << 4, GROUND, this.chunkZ << 4);
		}

		int border() {
			return (this.chunkX << 4) + this.size * 8;
		}

		List<LevelChunk> chunks(final int more) {
			List<LevelChunk> chunks = new ArrayList<>();
			for (int x = -more; x < this.size + more; x++) {
				for (int z = -more; z < this.size + more; z++) {
					this.level.setChunkForced(this.chunkX + x, this.chunkZ + z, true);
					chunks.add(this.level.getChunk(this.chunkX + x, this.chunkZ + z));
				}
			}

			return chunks;
		}

		void age(final double days) {
			this.chunks(0).forEach(chunk -> Regrowth.age(this.level, chunk, days));
		}

		/** Everything that stands on the ground and is wood. */
		List<BlockPos> trees() {
			List<BlockPos> trees = new ArrayList<>();
			for (LevelChunk chunk : this.chunks(1)) {
				for (BlockPos pos : BlockPos.betweenClosed(chunk.getPos().getBlockAt(0, GROUND, 0), chunk.getPos().getBlockAt(15, GROUND, 15))) {
					BlockState state = chunk.getBlockState(pos);
					if (state.is(BlockTags.LOGS) || state.is(YoungTrees.TRUNK)) {
						trees.add(pos.immutable());
					}
				}
			}

			return trees;
		}

		/** As a fire would: nothing is left of the trees that stand in there. */
		void cut(final int fromX, final int toX) {
			for (int x = fromX; x < toX; x++) {
				for (int z = -4; z < this.size * 16 + 4; z++) {
					for (int y = 0; y < 40; y++) {
						BlockPos pos = this.corner().offset(x, y, z);
						if (!this.level.getBlockState(pos).isAir()) {
							this.level.setBlock(pos, Blocks.AIR.defaultBlockState(), QUIETLY);
						}
					}
				}
			}
		}

		void done() {
			this.cut(-16, this.size * 16 + 16);
			for (int x = -1; x <= this.size; x++) {
				for (int z = -1; z <= this.size; z++) {
					Regrowth.forget(this.level.getChunk(this.chunkX + x, this.chunkZ + z));
					this.level.setChunkForced(this.chunkX + x, this.chunkZ + z, false);
				}
			}
		}
	}

	@GameTest(maxTicks = 400)
	public void untouchedLandStaysAsItIs(final GameTestHelper helper) {
		Land land = Land.make(helper, 0, 6, YoungTree.OAK);
		List<BlockPos> start = land.trees();
		helper.assertTrue(start.size() >= 40, "only " + start.size() + " trees");
		for (int years : new int[]{1, 10, 100}) {
			land.age(years * YEAR);
			List<BlockPos> now = land.trees();
			helper.assertTrue(now.size() == start.size(), start.size() + " trees became " + now.size() + " after " + years + " years");
			helper.assertTrue(now.stream().allMatch(tree -> tree.getX() < land.border()), "The forest crept into the open land after " + years + " years");
		}

		land.done();
		helper.succeed();
	}

	@GameTest(maxTicks = 400)
	public void aThinnedWoodFillsUpAndStops(final GameTestHelper helper) {
		Land land = Land.make(helper, 1, 6, YoungTree.BIRCH);
		int start = land.trees().size();
		land.cut(6, 40);
		int left = land.trees().size();
		helper.assertTrue(left > 0 && left < start / 2, left + " of " + start + " trees are left");
		List<Integer> counts = new ArrayList<>(List.of(start, left));
		for (int years : new int[]{1, 9, 90, 100}) {
			land.age(years * YEAR);
			int now = land.trees().size();
			helper.assertTrue(now <= start && now >= counts.getLast(), "The wood went on: " + counts + " and now " + now);
			helper.assertTrue(land.trees().stream().allMatch(tree -> tree.getX() < land.border()), "The wood crept into the open land");
			counts.add(now);
		}

		Ashes.LOGGER.info("trees of a wood: at the start, thinned, after 1, 10, 100 and 200 years: {}", counts);
		helper.assertTrue(counts.get(3) >= start * 0.75, "After ten years it is still thin: " + counts);
		helper.assertTrue(counts.getLast() >= start * 0.9, "It never filled up: " + counts);
		land.done();
		helper.succeed();
	}

	@GameTest(maxTicks = 400)
	public void bareLandStaysBareUntilSomebodyPlants(final GameTestHelper helper) {
		Land land = Land.make(helper, 2, 4, YoungTree.OAK);
		int start = land.trees().size();
		land.cut(-16, 80);
		land.age(100 * YEAR);
		helper.assertTrue(land.trees().isEmpty(), land.trees().size() + " trees came from nowhere");

		BlockPos planted = land.corner().offset(12, 0, 30);
		helper.assertTrue(YoungTrees.sprout(land.level, planted, Blocks.OAK_SAPLING.defaultBlockState(), land.level.getRandom()), "No room for a sapling");
		for (int go = 0; go < 20 && !land.level.getBlockState(planted).is(BlockTags.LOGS); go++) {
			YoungTrees.growUp(land.level, planted, land.level.getRandom());
		}

		land.age(100 * YEAR);
		int now = land.trees().size();
		helper.assertTrue(now > 1 && now <= start, "One planted tree and " + start + " before gave " + now);
		helper.assertTrue(land.trees().stream().allMatch(tree -> tree.getX() < land.border()), "The planted wood crept into the open land");
		land.done();
		helper.succeed();
	}

	@GameTest(maxTicks = 400)
	public void nothingGrowsWherePeopleLive(final GameTestHelper helper) {
		Land land = Land.make(helper, 3, 6, YoungTree.OAK);
		ServerLevel level = land.level;
		land.cut(6, 40);
		// A house of stone, a field and a path that somebody goes often.
		BlockPos house = land.corner().offset(14, 0, 14);
		for (BlockPos pos : BlockPos.betweenClosed(house, house.offset(5, 2, 5))) {
			level.setBlock(pos, Blocks.STONE.defaultBlockState(), QUIETLY);
			Traces.placed(level, pos, Blocks.STONE.defaultBlockState());
		}

		BlockPos field = land.corner().offset(14, -1, 40);
		BlockPos.betweenClosed(field, field.offset(7, 0, 7)).forEach(pos -> level.setBlock(pos, Blocks.FARMLAND.defaultBlockState(), QUIETLY));
		for (int time = 0; time < 8; time++) {
			for (int z = 0; z < 96; z++) {
				Traces.step(level, land.corner().offset(30, 0, z));
			}
		}

		land.age(100 * YEAR);

		int came = 0;
		for (BlockPos tree : land.trees()) {
			boolean byHouse = new AABB(house).minmax(new AABB(house.offset(5, 2, 5))).inflate(4.0).contains(Vec3.atCenterOf(tree));
			boolean byField = new AABB(field).minmax(new AABB(field.offset(7, 3, 7))).inflate(4.0).contains(Vec3.atCenterOf(tree));
			helper.assertFalse(byHouse || byField, "A tree by the " + (byHouse ? "house" : "field"));
			helper.assertFalse(Math.abs(tree.getX() - land.corner().getX() - 30) <= 2, "A tree on the path");
			came += tree.getX() - land.corner().getX() >= 6 && tree.getX() - land.corner().getX() < 40 ? 1 : 0;
		}

		helper.assertTrue(came > 5, "Only " + came + " trees came back beside them");
		land.done();
		helper.succeed();
	}

	/** Prints what a chunk costs after a long time away. */
	@GameTest(maxTicks = 400)
	public void aHundredYearsAreWorkedOutFast(final GameTestHelper helper) {
		Land land = Land.make(helper, 4, 8, YoungTree.OAK);
		land.cut(6, 60);
		List<LevelChunk> chunks = land.chunks(0);
		chunks.forEach(chunk -> Regrowth.survey(land.level, chunk));
		long survey = System.nanoTime();
		chunks.forEach(chunk -> Regrowth.survey(land.level, chunk));
		survey = (System.nanoTime() - survey) / chunks.size();
		long idle = System.nanoTime();
		chunks.forEach(chunk -> SeasonEvents.COLUMN.invoker().tick(land.level, chunk.getPos().getBlockAt(3, GROUND, 3)));
		idle = (System.nanoTime() - idle) / chunks.size();
		land.done();

		Land old = Land.make(helper, 4, 8, YoungTree.OAK);
		old.cut(6, 60);
		int before = old.trees().size();
		long worst = 0;
		long all = 0;
		int visits = 0;
		for (LevelChunk chunk : old.chunks(0)) {
			Regrowth.leave(old.level, chunk, 100 * YEAR);
			boolean more = true;
			while (more) {
				long start = System.nanoTime();
				more = Regrowth.comeBack(old.level, chunk);
				long took = System.nanoTime() - start;
				worst = Math.max(worst, took);
				all += took;
				visits++;
			}
		}

		int grown = old.trees().size() - before;
		Ashes.LOGGER.info("regrowth after 100 years: {} trees in {} chunks and {} visits, {} us a chunk, {} us a visit, worst {} us; a first survey {} us, an ordinary visit {} us",
			grown, 64, visits, all / 64_000, all / visits / 1000, worst / 1000, survey / 1000, idle / 1000);
		helper.assertTrue(grown > 10, "Only " + grown + " trees grew");
		helper.assertTrue(all / visits < 20_000_000L, "A visit takes " + all / visits / 1000 + " us");
		old.done();
		helper.succeed();
	}

	@GameTest(environment = "from-ashes-test:midsummer", maxTicks = 200)
	public void aStumpSproutsAndDiggingItOutClearsTheGround(final GameTestHelper helper) {
		Land land = Land.make(helper, 5, 4, YoungTree.OAK);
		// New land needs a moment before anything can lie there.
		helper.runAfterDelay(20, () -> this.cutAndDig(helper, land));
	}

	private void cutAndDig(final GameTestHelper helper, final Land land) {
		ServerLevel level = land.level;
		int start = land.trees().size();
		BlockPos foot = land.feet.get(land.feet.size() / 2);
		ServerPlayer player = TestPlayers.survival(helper, new BlockPos(2, 1, 1));
		player.setPos(foot.getX() + 1.5, foot.getY(), foot.getZ() + 0.5);
		for (BlockPos pos = foot.above(12); pos.getY() >= foot.getY(); pos = pos.below()) {
			if (level.getBlockState(pos).is(BlockTags.LOGS)) {
				player.gameMode.destroyBlock(pos);
			}
		}

		BlockState stump = level.getBlockState(foot);
		helper.assertTrue(stump.is(Regrowth.STUMP) && stump.getValue(StumpBlock.KIND) == YoungTree.OAK, "The oak left " + stump);
		for (int tick = 0; tick < 3000 && level.getBlockState(foot).getValue(StumpBlock.SHOOTS) < 2; tick++) {
			level.getBlockState(foot).randomTick(level, foot, level.getRandom());
		}

		helper.assertTrue(level.getBlockState(foot).getValue(StumpBlock.SHOOTS) == 2, "An oak does not sprout again");
		player.setItemInHand(InteractionHand.MAIN_HAND, ToolItems.SHARD.of(level.registryAccess().lookupOrThrow(Materials.REGISTRY).getOrThrow(Materials.key("flint")), 1));
		level.getBlockState(foot).attack(level, foot, player);
		int rods = level.getEntitiesOfClass(ItemEntity.class, new AABB(foot).inflate(3.0), entity -> entity.getItem().is(YoungTrees.HAZEL_RODS)).stream().mapToInt(entity -> entity.getItem().getCount()).sum();
		helper.assertTrue(rods == 3 && level.getBlockState(foot).getValue(StumpBlock.SHOOTS) == 0, "Cutting the shoots gave " + rods);

		// Around it stands a whole forest. With its stump the oak would come back.
		player.gameMode.destroyBlock(foot);
		helper.assertTrue(level.getBlockState(foot).isAir(), "The stump is still there");
		land.age(100 * YEAR);
		helper.assertTrue(land.trees().size() == start - 1, "Where the stump was dug out something grew: " + start + " became " + land.trees().size());

		// A spruce does not sprout, it rots.
		level.setBlock(foot, Regrowth.STUMP.defaultBlockState().setValue(StumpBlock.KIND, YoungTree.SPRUCE), QUIETLY);
		for (int tick = 0; tick < 12_000 && level.getBlockState(foot).is(Regrowth.STUMP); tick++) {
			helper.assertTrue(level.getBlockState(foot).getValue(StumpBlock.SHOOTS) == 0, "A spruce sprouts");
			level.getBlockState(foot).randomTick(level, foot, level.getRandom());
		}

		helper.assertTrue(level.getBlockState(foot).isAir(), "The spruce stump never rots");
		level.getEntitiesOfClass(ItemEntity.class, new AABB(foot).inflate(20.0)).forEach(ItemEntity::discard);
		land.done();
		helper.succeed();
	}

	@GameTest(maxTicks = 200)
	public void aLogThatSomebodyPutUpLeavesNoStump(final GameTestHelper helper) {
		BlockPos ground = new BlockPos(1, 1, 1);
		helper.setBlock(ground, Blocks.DIRT);
		helper.setBlock(ground.above(), Blocks.OAK_LOG);
		ServerPlayer player = TestPlayers.survival(helper, new BlockPos(2, 1, 1));
		player.gameMode.destroyBlock(helper.absolutePos(ground.above()));
		helper.assertTrue(helper.getBlockState(ground.above()).isAir(), "A post left " + helper.getBlockState(ground.above()));
		helper.succeed();
	}

	@GameTest(maxTicks = 200)
	public void tooManyAnimalsEatTheirPastureBare(final GameTestHelper helper) {
		Land land = Land.make(helper, 6, 2, YoungTree.OAK);
		ServerLevel level = land.level;
		land.cut(-16, 48);
		BlockPos middle = land.corner().offset(24, 0, 8);
		BlockPos laid = middle.offset(1, -1, 1);
		Traces.placed(level, laid, Blocks.GRASS_BLOCK.defaultBlockState());
		level.setBlock(middle, Blocks.SHORT_GRASS.defaultBlockState(), QUIETLY);
		// New land needs a moment before animals can be there.
		helper.runAfterDelay(20, () -> this.eatBare(helper, land, middle, laid));
	}

	private void eatBare(final GameTestHelper helper, final Land land, final BlockPos middle, final BlockPos laid) {
		ServerLevel level = land.level;
		List<Mob> cows = new ArrayList<>();
		for (int i = 0; i < 2; i++) {
			cows.add(cow(level, middle, i));
		}

		graze(level, middle, 30);
		helper.assertTrue(bare(level, middle) == 0 && level.getBlockState(middle).is(Blocks.SHORT_GRASS), "Two cows ate it all");
		for (int i = 2; i < 8; i++) {
			cows.add(cow(level, middle, i));
		}

		graze(level, middle, 30);
		int bare = bare(level, middle);
		helper.assertTrue(bare > 20 && level.getBlockState(middle).isAir(), "Eight cows left only " + bare + " bare blocks");
		helper.assertTrue(level.getBlockState(laid).is(Blocks.GRASS_BLOCK), "They ate the turf that somebody laid");

		cows.forEach(Mob::discard);
		Regrowth.age(level, level.getChunkAt(middle), 30.0);
		helper.assertTrue(bare(level, middle) < bare / 8, "After a month without cows " + bare(level, middle) + " of " + bare + " are still bare");
		land.done();
		helper.succeed();
	}

	private static Mob cow(final ServerLevel level, final BlockPos middle, final int number) {
		Mob cow = EntityTypes.COW.create(level, EntitySpawnReason.COMMAND);
		cow.setNoAi(true);
		cow.setPos(middle.getX() + number % 3 - 0.5, middle.getY(), middle.getZ() + number / 3 - 0.5);
		level.addFreshEntity(cow);
		return cow;
	}

	private static void graze(final ServerLevel level, final BlockPos middle, final int times) {
		for (int time = 0; time < times; time++) {
			for (BlockPos pos : BlockPos.betweenClosed(middle.offset(-3, 0, -3), middle.offset(3, 0, 3))) {
				SeasonEvents.COLUMN.invoker().tick(level, pos.immutable());
			}
		}
	}

	private static int bare(final ServerLevel level, final BlockPos middle) {
		int bare = 0;
		for (BlockPos pos : BlockPos.betweenClosed(middle.offset(-3, -1, -3), middle.offset(3, -1, 3))) {
			bare += level.getBlockState(pos).is(Blocks.COARSE_DIRT) ? 1 : 0;
		}

		return bare;
	}
}
