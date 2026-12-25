package dev.trashpanda.fromashes.test;

import dev.trashpanda.fromashes.climate.SeasonTime;
import dev.trashpanda.fromashes.climate.Sun;
import dev.trashpanda.fromashes.core.AshesConfig;
import dev.trashpanda.fromashes.geology.GeologyBlocks;
import dev.trashpanda.fromashes.geology.Rock;
import dev.trashpanda.fromashes.shadows.ShadowMarkBlockEntity;
import dev.trashpanda.fromashes.shadows.Shadows;
import net.fabricmc.fabric.api.gametest.v1.GameTest;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.resources.Identifier;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.attribute.EnvironmentAttributes;
import net.minecraft.world.clock.WorldClocks;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.block.BedBlock;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.properties.BedPart;
import net.minecraft.world.level.gamerules.GameRules;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.Vec3;

import java.util.function.Supplier;

public class ShadowTests {
	private static final String SUMMER_NOON = "from-ashes-test:midsummer";
	private static final int MIDSUMMER = 18 * SeasonTime.TICKS_PER_DAY;
	private static final int MIDWINTER = 42 * SeasonTime.TICKS_PER_DAY;
	private static final BlockPos POST = new BlockPos(4, 1, 6);

	/** The tests of one environment share a clock, so this looks at one moment and puts it back within the tick. */
	private static <T> T at(final ServerLevel level, final long time, final Supplier<T> look) {
		var clocks = level.getServer().clockManager();
		var clock = level.registryAccess().getOrThrow(WorldClocks.OVERWORLD);
		long before = clocks.getInstance(clock).totalTicks();
		clocks.setTotalTicks(clock, time);
		level.environmentAttributes().invalidateTickCache();
		try {
			return look.get();
		} finally {
			clocks.setTotalTicks(clock, before);
			level.environmentAttributes().invalidateTickCache();
		}
	}

	private static float light(final ServerLevel level, final long time) {
		return at(level, time, () -> level.environmentAttributes().getDimensionValue(EnvironmentAttributes.SKY_LIGHT_LEVEL));
	}

	private static void ground(final GameTestHelper helper) {
		for (BlockPos pos : BlockPos.betweenClosed(0, 0, 0, 7, 0, 7)) {
			helper.setBlock(pos, Blocks.GRASS_BLOCK);
		}

		helper.setBlock(POST, Shadows.POST);
	}

	private static InteractionResult lay(final GameTestHelper helper, final ServerPlayer player, final BlockPos ground, final int x, final int z) {
		BlockPos pos = helper.absolutePos(ground);
		Vec3 at = new Vec3(pos.getX() + (x + 0.5) / 16.0, pos.getY() + 1.0, pos.getZ() + (z + 0.5) / 16.0);
		return player.gameMode.useItemOn(player, player.level(), player.getMainHandItem(), InteractionHand.MAIN_HAND, new BlockHitResult(at, Direction.UP, pos, false));
	}

	@GameTest
	public void aPostNeedsGround(final GameTestHelper helper) {
		ground(helper);
		helper.setBlock(POST.below(), Blocks.AIR);
		helper.assertBlockPresent(Blocks.AIR, POST);
		helper.assertItemEntityPresent(Shadows.POST.asItem(), POST, 2.0);
		helper.succeed();
	}

	@GameTest
	public void aMarkKeepsItsSpotAndItsRock(final GameTestHelper helper) {
		ground(helper);
		Item chunk = GeologyBlocks.chunk(Rock.BASALT);
		ServerPlayer player = TestPlayers.survival(helper, new BlockPos(2, 1, 4));
		player.setItemInHand(InteractionHand.MAIN_HAND, new ItemStack(chunk, 2));
		BlockPos ground = new BlockPos(4, 0, 4);
		lay(helper, player, ground, 7, 13);
		helper.assertBlockPresent(Shadows.MARK, ground.above());
		ShadowMarkBlockEntity mark = helper.getBlockEntity(ground.above(), ShadowMarkBlockEntity.class);
		helper.assertTrue(mark.x() == 7 && mark.z() == 13, "it lies at " + mark.x() + ", " + mark.z());
		helper.assertTrue(mark.rock().is(chunk) && player.getMainHandItem().getCount() == 1, "the rock was not used");
		helper.useBlock(ground.above(), player);
		helper.assertBlockPresent(Blocks.AIR, ground.above());
		helper.assertTrue(player.getInventory().countItem(chunk) == 2, "the rock did not come back");
		helper.assertItemEntityNotPresent(chunk);
		player.discard();
		helper.succeed();
	}

	@GameTest
	public void aBrokenMarkGivesItsRockBack(final GameTestHelper helper) {
		ground(helper);
		Item chunk = GeologyBlocks.chunk(Rock.GRANITE);
		ServerPlayer player = TestPlayers.survival(helper, new BlockPos(2, 1, 4));
		player.setItemInHand(InteractionHand.MAIN_HAND, new ItemStack(chunk));
		BlockPos ground = new BlockPos(4, 0, 4);
		helper.setBlock(ground.above(), Blocks.SNOW);
		BlockPos snow = helper.absolutePos(ground.above());
		player.gameMode.useItemOn(player, player.level(), player.getMainHandItem(), InteractionHand.MAIN_HAND,
			new BlockHitResult(Vec3.atBottomCenterOf(snow).add(0.0, 0.125, 0.0), Direction.UP, snow, false));
		helper.assertBlockPresent(Shadows.MARK, ground.above());
		helper.setBlock(ground, Blocks.AIR);
		helper.assertBlockPresent(Blocks.AIR, ground.above());
		helper.assertItemEntityCountIs(chunk, ground.above(), 2.0, 1);
		player.discard();
		helper.succeed();
	}

	@GameTest
	public void withoutAPostARockIsJustARock(final GameTestHelper helper) {
		ground(helper);
		helper.setBlock(POST, Blocks.AIR);
		ServerPlayer player = TestPlayers.survival(helper, new BlockPos(2, 1, 4));
		player.setItemInHand(InteractionHand.MAIN_HAND, new ItemStack(GeologyBlocks.chunk(Rock.BASALT)));
		lay(helper, player, new BlockPos(4, 0, 4), 7, 13);
		helper.assertBlockPresent(GeologyBlocks.loose(Rock.BASALT), new BlockPos(4, 1, 4));
		player.discard();
		helper.succeed();
	}

	@GameTest(environment = SUMMER_NOON, skyAccess = true, maxTicks = 2000)
	public void theShadowIsLongInWinter(final GameTestHelper helper) {
		ground(helper);
		ServerLevel level = helper.getLevel();
		BlockPos post = helper.absolutePos(POST);
		// Light has a thread of its own and takes longer on a busy computer, so wait for it and do not count ticks.
		helper.startSequence().thenWaitUntil(() -> helper.assertTrue(level.canSeeSky(post.above()), "no open sky")).thenExecute(() -> {
			Vec3 summer = at(level, MIDSUMMER + 6_000, () -> Shadows.shadow(level, post));
			Vec3 winter = at(level, MIDWINTER + 6_000, () -> Shadows.shadow(level, post));
			Vec3 morning = at(level, MIDWINTER + 4_000, () -> Shadows.shadow(level, post));
			helper.assertTrue(summer != null && winter != null && morning != null, "no shadow by day");
			helper.assertTrue(Math.abs(summer.x) < 0.05 && Math.abs(summer.z + 0.546) < 0.02, "summer " + summer);
			helper.assertTrue(Math.abs(winter.x) < 0.05 && Math.abs(winter.z + 2.598) < 0.02, "winter " + winter);
			helper.assertTrue(morning.x < -0.5 && Math.abs(morning.z - winter.z) < 0.02, "morning " + morning);
			helper.assertTrue(at(level, MIDWINTER + 18_000, () -> Shadows.shadow(level, post)) == null, "a shadow at night");
			helper.setBlock(POST.above(4), Blocks.STONE);
		}).thenWaitUntil(() ->
			helper.assertTrue(at(level, MIDSUMMER + 6_000, () -> Shadows.shadow(level, post)) == null, "a shadow under a roof")
		).thenSucceed();
	}

	@GameTest(environment = "from-ashes-test:rainy_noon", skyAccess = true, maxTicks = 200)
	public void rainTakesTheShadowAway(final GameTestHelper helper) {
		ground(helper);
		ServerLevel level = helper.getLevel();
		helper.succeedWhen(() -> {
			helper.assertTrue(level.isRaining(), "it does not rain yet");
			helper.assertTrue(level.canSeeSky(helper.absolutePos(POST.above())), "no open sky");
			helper.assertTrue(Shadows.shadow(level, helper.absolutePos(POST)) == null, "a shadow in the rain");
		});
	}

	@GameTest(environment = SUMMER_NOON)
	public void winterEveningsAreDark(final GameTestHelper helper) {
		ServerLevel level = helper.getLevel();
		float winter = light(level, MIDWINTER + 11_500);
		float summer = light(level, MIDSUMMER + 11_500);
		helper.assertTrue(winter < 9.0F && summer > 14.9F, "winter " + winter + ", summer " + summer);
		helper.assertTrue(light(level, MIDWINTER + 6_000) > 14.9F, "dark at noon");
		helper.assertTrue(light(level, MIDWINTER + 100) < 6.0F, "light before the winter sun is up");
		helper.succeed();
	}

	@GameTest(environment = SUMMER_NOON)
	public void sleepersWakeInTheLightOfTheNextMorning(final GameTestHelper helper) {
		ServerLevel level = helper.getLevel();
		long nextDay = MIDWINTER + SeasonTime.TICKS_PER_DAY;
		long wake = Sun.wakeTime(level, MIDWINTER + 11_000);
		helper.assertTrue(wake > nextDay + 1_000 && wake < nextDay + 2_000, "woke at " + (wake - nextDay));
		helper.assertTrue(light(level, wake) > 13.0F, "still dark");
		helper.assertTrue(Sun.wakeTime(level, nextDay + 100) == wake, "slept through a whole day");
		helper.assertTrue(Sun.wakeTime(level, MIDSUMMER + 15_000) == MIDSUMMER + SeasonTime.TICKS_PER_DAY, "summer changed");
		helper.succeed();
	}

	@GameTest(environment = SUMMER_NOON)
	public void aNewWorldStartsInTheLight(final GameTestHelper helper) {
		ServerLevel level = helper.getLevel();
		helper.assertTrue(light(level, 0) < 13.0F, "no need to move the start");
		long start = at(level, 0, () -> {
			Sun.startInTheLight(level.getServer());
			return level.getOverworldClockTime();
		});
		helper.assertTrue(start > 0 && start < 2_000, "starts at " + start);
		helper.assertTrue(light(level, start) > 13.0F, "still dark");
		long later = at(level, 500, () -> {
			Sun.startInTheLight(level.getServer());
			return level.getOverworldClockTime();
		});
		helper.assertTrue(later == 500, "moved the clock of an old world");
		helper.succeed();
	}

	/** Really sleeps, because waking up is where a winter night could go wrong. In its own round, because it moves the clock. */
	@GameTest(environment = "from-ashes-test:winter_bed", maxTicks = 300)
	public void aWinterNightInBedEndsInTheMorning(final GameTestHelper helper) {
		ServerLevel level = helper.getLevel();
		ground(helper);
		long wake = Sun.wakeTime(level, level.getOverworldClockTime());
		// One sleeper is enough, whoever other tests left behind.
		int share = level.getGameRules().get(GameRules.PLAYERS_SLEEPING_PERCENTAGE);
		boolean advances = level.getGameRules().get(GameRules.ADVANCE_TIME);
		level.getGameRules().set(GameRules.PLAYERS_SLEEPING_PERCENTAGE, 0, level.getServer());
		level.getGameRules().set(GameRules.ADVANCE_TIME, true, level.getServer());
		BlockPos head = new BlockPos(2, 1, 2);
		BlockState bed = BuiltInRegistries.BLOCK.getValue(Identifier.withDefaultNamespace("white_bed")).defaultBlockState().setValue(BedBlock.FACING, Direction.NORTH);
		helper.setBlock(head.south(), bed.setValue(BedBlock.PART, BedPart.FOOT));
		helper.setBlock(head, bed.setValue(BedBlock.PART, BedPart.HEAD));
		ServerPlayer player = TestPlayers.survival(helper, new BlockPos(3, 1, 2));
		helper.useBlock(head, player);
		helper.assertTrue(player.isSleeping(), "cannot sleep");
		helper.onEachTick(player::doTick);
		helper.succeedWhen(() -> {
			helper.assertFalse(player.isSleeping(), "still asleep");
			long late = level.getOverworldClockTime() - wake;
			helper.assertTrue(late >= 0 && late < 20, "woke " + late + " ticks after dawn");
			helper.assertTrue(level.isBrightOutside(), "still dark");
			level.getGameRules().set(GameRules.PLAYERS_SLEEPING_PERCENTAGE, share, level.getServer());
			level.getGameRules().set(GameRules.ADVANCE_TIME, advances, level.getServer());
			player.discard();
		});
	}

	@GameTest(environment = SUMMER_NOON)
	public void bothCanBeSwitchedOff(final GameTestHelper helper) {
		ServerLevel level = helper.getLevel();
		AshesConfig config = AshesConfig.get();
		config.seasonalSun = false;
		config.seasonalDayLength = false;
		try {
			helper.assertTrue(Sun.tilt(level) == 0.0F, "the sun still leans");
			float winter = light(level, MIDWINTER + 11_500);
			helper.assertTrue(winter > 14.9F, "winter evenings are still dark: " + winter);
		} finally {
			config.seasonalSun = true;
			config.seasonalDayLength = true;
		}

		helper.succeed();
	}
}
