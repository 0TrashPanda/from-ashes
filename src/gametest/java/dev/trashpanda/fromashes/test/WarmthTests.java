package dev.trashpanda.fromashes.test;

import dev.trashpanda.fromashes.warmth.Feeling;
import dev.trashpanda.fromashes.warmth.Warmth;
import net.fabricmc.fabric.api.gametest.v1.GameTest;
import net.minecraft.core.BlockPos;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.CampfireBlock;

/** Test worlds sit at a random latitude, so these compare places instead of expecting a temperature. */
public class WarmthTests {
	private static final BlockPos FEET = new BlockPos(3, 1, 3);

	@GameTest
	public void onlyALitFireYouCanSeeWarms(final GameTestHelper helper) {
		ServerPlayer player = player(helper);
		Warmth.set(player, 0.0F, 1.0F);
		// Even soaked it can be hot outside; then a fire rightly changes nothing.
		float without = Warmth.feelsLike(player);
		if (without > 20.0F) {
			helper.succeed();
			return;
		}

		BlockPos fire = FEET.east(3);
		helper.setBlock(fire, Blocks.CAMPFIRE.defaultBlockState().setValue(CampfireBlock.LIT, false));
		helper.assertTrue(Warmth.feelsLike(player) <= without + 0.1F, "an unlit campfire warms");
		helper.setBlock(fire, Blocks.CAMPFIRE.defaultBlockState().setValue(CampfireBlock.LIT, true));
		float with = Warmth.feelsLike(player);
		helper.assertTrue(with > without + 3.0F, "a fire three blocks away gives " + (with - without) + " degrees");
		for (int z = 1; z <= 5; z++) {
			for (int y = 1; y <= 4; y++) {
				helper.setBlock(new BlockPos(5, y, z), Blocks.COBBLESTONE);
			}
		}

		helper.assertTrue(Warmth.feelsLike(player) < with - 2.0F, "the fire warms through a wall");
		helper.succeed();
	}

	@GameTest
	public void wallsAndARoofKeepWarmthIn(final GameTestHelper helper) {
		ServerPlayer player = player(helper);
		Warmth.set(player, 0.0F, 1.0F);
		// The test area sits in a box of barriers, which is quite a good house.
		for (BlockPos pos : BlockPos.betweenClosed(FEET.offset(-10, 0, -10), FEET.offset(10, 12, 10))) {
			if (helper.getBlockState(pos).is(Blocks.BARRIER)) {
				helper.setBlock(pos.immutable(), Blocks.AIR);
			}
		}

		float outside = Warmth.feelsLike(player);
		box(helper, Blocks.OAK_PLANKS);
		float inside = Warmth.feelsLike(player);
		helper.assertTrue(outside >= 14.0F || inside > Math.min(13.9F, outside + 4.0F), "outside " + outside + ", inside " + inside);
		helper.succeed();
	}

	@GameTest(maxTicks = 100)
	public void waterSoaksYou(final GameTestHelper helper) {
		ServerPlayer player = player(helper);
		box(helper, Blocks.STONE_BRICKS);
		helper.setBlock(FEET, Blocks.WATER);
		helper.setBlock(FEET.above(), Blocks.WATER);
		helper.succeedWhen(() -> {
			player.doTick();
			helper.assertTrue(Warmth.wetness(player) > 0.5F, "still dry: " + Warmth.wetness(player));
			helper.assertTrue(Warmth.feeling(player).wet(), "does not know about being wet");
		});
	}

	@GameTest(maxTicks = 200)
	public void freezingHurtsAndShowsFrost(final GameTestHelper helper) {
		ServerPlayer player = player(helper);
		helper.onEachTick(() -> {
			Warmth.set(player, -1.0F, 0.0F);
			player.doTick();
		});
		helper.succeedWhen(() -> {
			helper.assertTrue(player.getTicksFrozen() > 100 && !player.isFullyFrozen(), "frost " + player.getTicksFrozen());
			helper.assertTrue(player.getHealth() < player.getMaxHealth(), "freezing does not hurt");
			helper.assertTrue(Warmth.feeling(player).level() == Feeling.Level.FREEZING, "feels " + Warmth.feeling(player));
		});
	}

	private static void box(final GameTestHelper helper, final Block block) {
		for (BlockPos pos : BlockPos.betweenClosed(FEET.offset(-1, 0, -1), FEET.offset(1, 2, 1))) {
			if (pos.getX() != FEET.getX() || pos.getZ() != FEET.getZ() || pos.getY() == FEET.getY() + 2) {
				helper.setBlock(pos.immutable(), block);
			}
		}
	}

	private static ServerPlayer player(final GameTestHelper helper) {
		helper.setBlock(FEET.below(), Blocks.STONE);
		return TestPlayers.survival(helper, FEET);
	}
}
