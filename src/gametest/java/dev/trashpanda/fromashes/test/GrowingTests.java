package dev.trashpanda.fromashes.test;

import dev.trashpanda.fromashes.climate.SeasonEvents;
import dev.trashpanda.fromashes.core.AshesConfig;
import dev.trashpanda.fromashes.flax.Flax;
import dev.trashpanda.fromashes.growing.Growing;
import dev.trashpanda.fromashes.growing.Soil;
import net.fabricmc.fabric.api.gametest.v1.GameTest;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.biome.Biome;
import net.minecraft.world.level.biome.Biomes;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.ComposterBlock;
import net.minecraft.world.level.block.CropBlock;
import net.minecraft.world.level.block.DispenserBlock;
import net.minecraft.world.level.block.SaplingBlock;
import net.minecraft.world.level.block.entity.DispenserBlockEntity;
import net.minecraft.util.RandomSource;
import net.minecraft.world.level.block.FarmlandBlock;
import net.minecraft.world.level.block.LeavesBlock;
import net.minecraft.world.level.block.SweetBerryBushBlock;
import net.minecraft.world.level.block.state.BlockState;

public class GrowingTests {
	private static final String SPRING = "from-ashes-test:mid_spring";
	private static final String SUMMER = "from-ashes-test:midsummer";
	private static final String AUTUMN = "from-ashes-test:late_autumn";
	private static final String WINTER = "from-ashes-test:midwinter";
	private static final BlockPos PLACE = new BlockPos(3, 1, 3);

	private static void plant(final GameTestHelper helper, final BlockPos pos, final BlockState crop) {
		helper.setBlock(pos.below(), Blocks.FARMLAND.defaultBlockState().setValue(FarmlandBlock.MOISTURE, 7));
		helper.setBlock(pos, crop);
	}

	private static void letGrow(final GameTestHelper helper, final BlockPos pos, final int ticks) {
		ServerLevel level = helper.getLevel();
		BlockPos at = helper.absolutePos(pos);
		for (int i = 0; i < ticks; i++) {
			level.getBlockState(at).randomTick(level, at, level.getRandom());
		}
	}

	private static int age(final GameTestHelper helper, final BlockPos pos) {
		return helper.getBlockState(pos).getValue(CropBlock.AGE);
	}

	@GameTest(environment = SUMMER)
	public void cropsRipenInSummer(final GameTestHelper helper) {
		plant(helper, PLACE, Blocks.WHEAT.defaultBlockState());
		letGrow(helper, PLACE, 1000);
		helper.assertTrue(age(helper, PLACE) == 7, "age " + age(helper, PLACE));
		helper.succeed();
	}

	@GameTest(environment = WINTER)
	public void cropsWaitForWinterToPass(final GameTestHelper helper) {
		plant(helper, PLACE, Blocks.WHEAT.defaultBlockState());
		plant(helper, PLACE.east(2), Flax.CROP.defaultBlockState());
		letGrow(helper, PLACE, 1000);
		letGrow(helper, PLACE.east(2), 1000);
		helper.assertTrue(age(helper, PLACE) == 0 && age(helper, PLACE.east(2)) == 0, "something grows in winter");
		ServerPlayer player = TestPlayers.survival(helper, new BlockPos(1, 1, 1));
		player.setItemInHand(InteractionHand.MAIN_HAND, new ItemStack(Items.BONE_MEAL, 3));
		helper.useBlock(PLACE, player);
		helper.assertTrue(age(helper, PLACE) == 0 && player.getMainHandItem().getCount() == 3, "bone meal works in winter");
		helper.succeed();
	}

	private static void feed(final GameTestHelper helper, final ServerPlayer player, final BlockPos pos, final ItemStack food) {
		player.setItemInHand(InteractionHand.MAIN_HAND, food);
		helper.useBlock(pos, player);
	}

	@GameTest(environment = SUMMER)
	public void boneMealMakesAFieldRichForASeason(final GameTestHelper helper) {
		plant(helper, PLACE, Blocks.WHEAT.defaultBlockState());
		ServerPlayer player = TestPlayers.survival(helper, new BlockPos(1, 1, 1));
		ItemStack meal = new ItemStack(Items.BONE_MEAL, 3);
		feed(helper, player, PLACE, meal);
		ServerLevel level = helper.getLevel();
		BlockPos soil = helper.absolutePos(PLACE.below());
		long now = level.getOverworldClockTime();
		long season = AshesConfig.get().daysPerSeason * 24_000L;
		helper.assertTrue(age(helper, PLACE) == 0, "it jumped ahead");
		helper.assertTrue(meal.getCount() == 2 && Soil.isRich(level, soil, now), "the soil was not fed");
		helper.assertTrue(Soil.isRich(level, soil, now + season - 1) && !Soil.isRich(level, soil, now + season), "not for a season");
		feed(helper, player, PLACE.below(), meal);
		helper.assertTrue(meal.getCount() == 2, "it takes a second helping");
		player.gameMode.destroyBlock(soil);
		helper.setBlock(PLACE.below(), Blocks.FARMLAND);
		helper.assertTrue(!Soil.isRich(level, soil, now), "still rich after it was dug up");
		helper.succeed();
	}

	@GameTest(environment = SUMMER)
	public void compostFeedsBareFieldsToo(final GameTestHelper helper) {
		helper.setBlock(PLACE.below(), Blocks.FARMLAND);
		ServerPlayer player = TestPlayers.survival(helper, new BlockPos(1, 1, 1));
		feed(helper, player, PLACE.below(), new ItemStack(Growing.COMPOST));
		ServerLevel level = helper.getLevel();
		helper.assertTrue(player.getMainHandItem().isEmpty() && Soil.isRich(level, helper.absolutePos(PLACE.below()), level.getOverworldClockTime()), "the soil was not fed");
		helper.succeed();
	}

	@GameTest(environment = SUMMER)
	public void boneMealDoesNothingInTheWild(final GameTestHelper helper) {
		helper.setBlock(PLACE.below(), Blocks.GRASS_BLOCK);
		helper.setBlock(PLACE.east(2).below(), Blocks.GRASS_BLOCK);
		helper.setBlock(PLACE.east(2), Blocks.OAK_SAPLING);
		ServerPlayer player = TestPlayers.survival(helper, new BlockPos(1, 1, 1));
		ItemStack meal = new ItemStack(Items.BONE_MEAL, 30);
		for (int i = 0; i < 15; i++) {
			feed(helper, player, PLACE.below(), meal);
			feed(helper, player, PLACE.east(2), meal);
		}

		helper.assertTrue(meal.getCount() == 30, "bone meal was used up");
		helper.assertBlockPresent(Blocks.AIR, PLACE);
		helper.assertBlockProperty(PLACE.east(2), SaplingBlock.STAGE, 0);
		helper.succeed();
	}

	@GameTest(environment = SUMMER)
	public void cropsOnRichSoilGrowHalfAsFastAgain(final GameTestHelper helper) {
		BlockPos rich = PLACE.east(2);
		plant(helper, PLACE, Blocks.WHEAT.defaultBlockState());
		plant(helper, rich, Blocks.WHEAT.defaultBlockState());
		ServerLevel level = helper.getLevel();
		Soil.feed(level, helper.absolutePos(rich), new ItemStack(Items.BONE_MEAL));
		RandomSource random = RandomSource.create(1);
		int[] grown = new int[2];
		for (int i = 0; i < 20_000; i++) {
			grown[0] += Growing.mayGrow(helper.getBlockState(PLACE), level, helper.absolutePos(PLACE), random) ? 1 : 0;
			grown[1] += Growing.mayGrow(helper.getBlockState(rich), level, helper.absolutePos(rich), random) ? 1 : 0;
		}

		float faster = grown[1] / (float) grown[0];
		helper.assertTrue(faster > 1.4F && faster < 1.6F, faster + " times as fast");
		helper.succeed();
	}

	@GameTest(environment = SUMMER)
	public void aRichFieldIsAheadWhenYouComeBack(final GameTestHelper helper) {
		ServerLevel level = helper.getLevel();
		long now = level.getOverworldClockTime();
		int[] ages = new int[2];
		for (int round = 0; round < 40; round++) {
			for (int x = 1; x <= 5; x += 2) {
				for (int z = 0; z < 2; z++) {
					BlockPos pos = new BlockPos(x, 1, 1 + 4 * z);
					plant(helper, pos, Blocks.WHEAT.defaultBlockState());
					if (z == 1) {
						Soil.feed(level, helper.absolutePos(pos), new ItemStack(Items.BONE_MEAL));
					}
				}
			}

			BlockPos.betweenClosedStream(1, 1, 1, 5, 1, 5).map(pos -> level.getChunkAt(helper.absolutePos(pos))).distinct()
				.forEach(chunk -> TestWorld.catchUp(level, chunk, now - 2 * 24_000L));
			for (int x = 1; x <= 5; x += 2) {
				ages[0] += age(helper, new BlockPos(x, 1, 1));
				ages[1] += age(helper, new BlockPos(x, 1, 5));
			}
		}

		helper.assertTrue(ages[1] > ages[0] * 1.15F, ages[1] + " against " + ages[0]);
		helper.succeed();
	}

	@GameTest(environment = SUMMER)
	public void aDispenserFeedsAField(final GameTestHelper helper) {
		plant(helper, PLACE, Blocks.WHEAT.defaultBlockState());
		helper.setBlock(PLACE.west(), Blocks.DISPENSER.defaultBlockState().setValue(DispenserBlock.FACING, Direction.EAST));
		DispenserBlockEntity dispenser = helper.getBlockEntity(PLACE.west(), DispenserBlockEntity.class);
		dispenser.setItem(0, new ItemStack(Growing.COMPOST, 2));
		// All in one tick, without redstone: a test next to this one may let the whole chunk catch up at any moment, and this plant with it.
		ServerLevel level = helper.getLevel();
		helper.getBlockState(PLACE.west()).tick(level, helper.absolutePos(PLACE.west()), level.getRandom());
		helper.assertTrue(Soil.isRich(level, helper.absolutePos(PLACE.below()), level.getOverworldClockTime()), "the soil was not fed");
		helper.assertTrue(dispenser.getItem(0).getCount() == 1 && age(helper, PLACE) == 0,
			"compost left " + dispenser.getItem(0).getCount() + ", age " + age(helper, PLACE));
		helper.succeed();
	}

	@GameTest(maxTicks = 60)
	public void aComposterMakesCompost(final GameTestHelper helper) {
		BlockState full = Blocks.COMPOSTER.defaultBlockState().setValue(ComposterBlock.LEVEL, ComposterBlock.READY);
		helper.setBlock(PLACE, full);
		helper.useBlock(PLACE, TestPlayers.survival(helper, new BlockPos(1, 1, 1)));
		helper.assertBlockProperty(PLACE, ComposterBlock.LEVEL, 0);
		helper.assertItemEntityPresent(Growing.COMPOST, PLACE, 2.0);
		helper.setBlock(PLACE.east(3), Blocks.HOPPER);
		helper.setBlock(PLACE.east(3).above(), full);
		helper.succeedWhen(() -> helper.assertContainerContains(PLACE.east(3), Growing.COMPOST));
	}

	@GameTest(environment = WINTER)
	public void frostKillsTenderCrops(final GameTestHelper helper) {
		plant(helper, PLACE, Blocks.POTATOES.defaultBlockState().setValue(CropBlock.AGE, 7));
		letGrow(helper, PLACE, 1);
		helper.assertBlockPresent(Growing.WITHERED, PLACE);
		helper.assertBlockPresent(Blocks.FARMLAND, PLACE.below());
		helper.succeed();
	}

	@GameTest(environment = WINTER)
	public void aFireKeepsAPlantGoing(final GameTestHelper helper) {
		plant(helper, PLACE, Blocks.POTATOES.defaultBlockState());
		helper.setBlock(PLACE.west(2), Blocks.CAMPFIRE);
		letGrow(helper, PLACE, 1500);
		helper.assertBlockPresent(Blocks.POTATOES, PLACE);
		helper.assertTrue(age(helper, PLACE) > 0, "nothing grows next to the fire");
		helper.succeed();
	}

	@GameTest(environment = SUMMER)
	public void berriesRipenInSummer(final GameTestHelper helper) {
		helper.setBlock(PLACE.below(), Blocks.GRASS_BLOCK);
		helper.setBlock(PLACE, Blocks.SWEET_BERRY_BUSH.defaultBlockState().setValue(SweetBerryBushBlock.AGE, 1));
		letGrow(helper, PLACE, 200);
		helper.assertBlockProperty(PLACE, SweetBerryBushBlock.AGE, 3);
		helper.succeed();
	}

	@GameTest(environment = SPRING)
	public void springHasNoBerriesYet(final GameTestHelper helper) {
		helper.setBlock(PLACE.below(), Blocks.GRASS_BLOCK);
		helper.setBlock(PLACE, Blocks.SWEET_BERRY_BUSH);
		letGrow(helper, PLACE, 500);
		helper.assertBlockProperty(PLACE, SweetBerryBushBlock.AGE, 1);
		helper.succeed();
	}

	@GameTest(environment = WINTER)
	public void berriesAreGoneInWinter(final GameTestHelper helper) {
		helper.setBlock(PLACE.below(), Blocks.GRASS_BLOCK);
		helper.setBlock(PLACE, Blocks.SWEET_BERRY_BUSH.defaultBlockState().setValue(SweetBerryBushBlock.AGE, 3));
		letGrow(helper, PLACE, 5);
		helper.assertBlockProperty(PLACE, SweetBerryBushBlock.AGE, 1);
		helper.succeed();
	}

	@GameTest(environment = SUMMER)
	public void aFieldGrowsWhileYouAreAway(final GameTestHelper helper) {
		ServerLevel level = helper.getLevel();
		long now = level.getOverworldClockTime();
		// Now and then a single plant has bad luck.
		int ages = 0;
		for (int round = 0; round < 20; round++) {
			plant(helper, PLACE, Blocks.WHEAT.defaultBlockState());
			TestWorld.catchUp(level, level.getChunkAt(helper.absolutePos(PLACE)), now - 10 * 24_000L);
			ages += age(helper, PLACE);
		}

		helper.assertTrue(ages >= 20 * 3, "ages " + ages);
		helper.succeed();
	}

	@GameTest(environment = SPRING, skyAccess = true)
	public void wildPlantsComeBackInSpring(final GameTestHelper helper) {
		for (BlockPos pos : BlockPos.betweenClosed(0, 0, 0, 7, 0, 7)) {
			helper.setBlock(pos, Blocks.GRASS_BLOCK);
		}

		helper.setBlock(PLACE, Flax.WILD);
		int flax = 0;
		// Once in a few hundred times nothing comes up in a round.
		for (int round = 0; round < 4 && flax < 2; round++) {
			visitAll(helper, 60);
			flax = 0;
			for (BlockPos pos : BlockPos.betweenClosed(0, 1, 0, 7, 1, 7)) {
				flax += helper.getBlockState(pos).is(Flax.WILD) ? 1 : 0;
			}
		}

		helper.assertTrue(flax >= 2 && flax <= 12, flax + " wild flax");
		helper.succeed();
	}

	@GameTest(environment = AUTUMN, skyAccess = true)
	public void leavesFallInAutumn(final GameTestHelper helper) {
		helper.setBlock(PLACE.below(), Blocks.GRASS_BLOCK);
		helper.setBlock(PLACE.above(4), Blocks.OAK_LEAVES);
		visitAll(helper, 100);
		helper.assertBlockPresent(Blocks.LEAF_LITTER, PLACE);
		helper.succeed();
	}

	private static void visitAll(final GameTestHelper helper, final int times) {
		for (int i = 0; i < times; i++) {
			for (BlockPos pos : BlockPos.betweenClosed(0, 0, 0, 7, 0, 7)) {
				SeasonEvents.COLUMN.invoker().tick(helper.getLevel(), helper.absolutePos(pos));
			}
		}
	}

	@GameTest(environment = SUMMER)
	public void snowAndIceMeltInSummer(final GameTestHelper helper) {
		helper.setBlock(PLACE.below(), Blocks.STONE);
		helper.setBlock(PLACE, Blocks.SNOW);
		helper.setBlock(PLACE.east(2).below(), Blocks.ICE);
		letGrow(helper, PLACE, 20);
		letGrow(helper, PLACE.east(2).below(), 20);
		helper.assertBlockPresent(Blocks.AIR, PLACE);
		helper.assertBlockPresent(Blocks.WATER, PLACE.east(2).below());
		helper.assertTrue(precipitation(helper) == Biome.Precipitation.RAIN, "snow in summer");
		helper.succeed();
	}

	/** Ice on a slope is part of the mountain. Ice on a pond is winter's work, on the mountain too. */
	@GameTest(environment = SUMMER, skyAccess = true)
	public void peaksOutlastTheSummer(final GameTestHelper helper) {
		helper.setBiome(Biomes.FROZEN_PEAKS);
		BlockPos slope = PLACE;
		helper.setBlock(slope.below(), Blocks.PACKED_ICE);
		helper.setBlock(slope, Blocks.ICE);
		BlockPos pond = pond(helper, Blocks.ICE);
		letGrow(helper, slope, 20);
		letGrow(helper, pond, 20);
		helper.assertBlockPresent(Blocks.ICE, slope);
		helper.assertBlockPresent(Blocks.WATER, pond);
		helper.setBlock(pond, Blocks.ICE);
		comeBack(helper, slope, pond);
		helper.assertBlockPresent(Blocks.ICE, slope);
		helper.assertBlockPresent(Blocks.WATER, pond);
		helper.succeed();
	}

	/** Worlds from before {@link #peaksOutlastTheSummer} have water where the ice was. */
	@GameTest(environment = SUMMER, skyAccess = true)
	public void meltedPeaksFreezeAgain(final GameTestHelper helper) {
		helper.setBiome(Biomes.FROZEN_PEAKS);
		BlockPos slope = PLACE;
		helper.setBlock(slope.below(), Blocks.PACKED_ICE);
		helper.setBlock(slope, Blocks.WATER);
		BlockPos pond = pond(helper, Blocks.WATER);
		comeBack(helper, slope, pond);
		helper.assertBlockPresent(Blocks.ICE, slope);
		helper.assertBlockPresent(Blocks.WATER, pond);
		helper.succeed();
	}

	/** Two blocks deep between walls. Returns its surface. */
	private static BlockPos pond(final GameTestHelper helper, final Block surface) {
		BlockPos top = PLACE.offset(3, 0, 3);
		for (int down = 0; down <= 2; down++) {
			for (BlockPos pos : BlockPos.betweenClosed(top.offset(-1, -down, -1), top.offset(1, -down, 1))) {
				helper.setBlock(pos, Blocks.PACKED_ICE);
			}
		}

		helper.setBlock(top.below(), Blocks.WATER);
		helper.setBlock(top, surface);
		return top;
	}

	private static void comeBack(final GameTestHelper helper, final BlockPos... places) {
		ServerLevel level = helper.getLevel();
		for (BlockPos pos : places) {
			SeasonEvents.RETURN.invoker().catchUp(level, level.getChunkAt(helper.absolutePos(pos)), level.getOverworldClockTime() - 48_000L);
		}
	}

	@GameTest(environment = WINTER, skyAccess = true)
	public void winterBringsSnowAndIce(final GameTestHelper helper) {
		helper.setBiome(Biomes.PLAINS);
		helper.setBlock(PLACE.below(), Blocks.STONE);
		helper.setBlock(PLACE.east(2).below(), Blocks.WATER);
		helper.assertTrue(precipitation(helper) == Biome.Precipitation.SNOW, "rain in winter");
		helper.setBlock(PLACE.south(2).below(), Blocks.STONE);
		helper.setBlock(PLACE.south(2), Blocks.SNOW);
		letGrow(helper, PLACE.south(2), 50);
		helper.assertBlockPresent(Blocks.SNOW, PLACE.south(2));
		ServerLevel level = helper.getLevel();
		TestWorld.catchUp(level, level.getChunkAt(helper.absolutePos(PLACE)), level.getOverworldClockTime() - 48_000L);
		helper.assertBlockPresent(Blocks.SNOW, PLACE);
		TestWorld.catchUp(level, level.getChunkAt(helper.absolutePos(PLACE.east(2))), level.getOverworldClockTime() - 48_000L);
		helper.assertBlockPresent(Blocks.ICE, PLACE.east(2).below());
		helper.succeed();
	}

	@GameTest(environment = WINTER, skyAccess = true)
	public void snowFallsThroughBareTrees(final GameTestHelper helper) {
		helper.setBiome(Biomes.PLAINS);
		BlockPos spruce = PLACE.east(2);
		for (BlockPos pos : new BlockPos[]{PLACE, spruce}) {
			helper.setBlock(pos.below(), Blocks.STONE);
		}

		helper.setBlock(PLACE.above(2), Blocks.OAK_LEAVES.defaultBlockState().setValue(LeavesBlock.PERSISTENT, true));
		helper.setBlock(PLACE.above(3), Blocks.SNOW);
		helper.setBlock(spruce.above(2), Blocks.SPRUCE_LEAVES.defaultBlockState().setValue(LeavesBlock.PERSISTENT, true));
		ServerLevel level = helper.getLevel();
		for (BlockPos pos : new BlockPos[]{PLACE, spruce}) {
			TestWorld.catchUp(level, level.getChunkAt(helper.absolutePos(pos)), level.getOverworldClockTime() - 48_000L);
		}

		helper.assertBlockPresent(Blocks.AIR, PLACE.above(3));
		helper.assertBlockPresent(Blocks.SNOW, PLACE);
		helper.assertBlockPresent(Blocks.SNOW, spruce.above(3));
		helper.succeed();
	}

	private static Biome.Precipitation precipitation(final GameTestHelper helper) {
		ServerLevel level = helper.getLevel();
		BlockPos pos = helper.absolutePos(PLACE);
		return level.getBiome(pos).value().shouldSnow(level, pos) ? Biome.Precipitation.SNOW : Biome.Precipitation.RAIN;
	}
}
