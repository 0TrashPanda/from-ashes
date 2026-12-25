package dev.trashpanda.fromashes.test;

import dev.trashpanda.fromashes.core.Ashes;
import dev.trashpanda.fromashes.geology.GeologyBlocks;
import dev.trashpanda.fromashes.geology.LooseRocksFeature;
import dev.trashpanda.fromashes.geology.Rock;
import dev.trashpanda.fromashes.geology.WorldGeology;
import dev.trashpanda.fromashes.material.Materials;
import dev.trashpanda.fromashes.thirst.Drinking;
import dev.trashpanda.fromashes.thirst.WaterQuality;
import dev.trashpanda.fromashes.tools.ToolItems;
import dev.trashpanda.fromashes.whetstone.WhetstoneBlock;
import dev.trashpanda.fromashes.whetstone.WhetstoneBlockEntity;
import dev.trashpanda.fromashes.whetstone.WhetstoneDialog;
import dev.trashpanda.fromashes.whetstone.Whetstones;
import net.fabricmc.fabric.api.gametest.v1.GameTest;
import net.minecraft.core.BlockPos;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.resources.ResourceKey;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.biome.Biome;
import net.minecraft.world.level.block.Blocks;

import java.util.Optional;

/** A flat boulder grinds as long as it is wet, wherever it lies. */
public class BoulderTests {
	private static final BlockPos POS = new BlockPos(3, 1, 3);
	private static final int DRY = WhetstoneBlock.STAYS_WET + 20;

	@GameTest(maxTicks = DRY + 40)
	public void aBowlOfWaterWetsItForAWhile(final GameTestHelper helper) {
		ServerPlayer player = boulder(helper);
		helper.useBlock(POS, player);
		helper.assertBlockPresent(Whetstones.FLAT_BOULDER, POS);
		player.setItemInHand(InteractionHand.MAIN_HAND, Drinking.bowlOf(WaterQuality.STILL));
		helper.useBlock(POS, player);
		helper.assertBlockPresent(Whetstones.WHETSTONE, POS);
		helper.assertTrue(player.getMainHandItem().is(Items.BOWL), "the bowl is not empty");
		helper.runAfterDelay(WhetstoneBlock.STAYS_WET - 40, () -> helper.assertBlockPresent(Whetstones.WHETSTONE, POS));
		helper.runAfterDelay(DRY, () -> {
			helper.assertBlockPresent(Whetstones.FLAT_BOULDER, POS);
			helper.succeed();
		});
	}

	@GameTest(maxTicks = DRY + 40)
	public void unfinishedWorkWaitsForMoreWater(final GameTestHelper helper) {
		ServerPlayer player = boulder(helper);
		player.setItemInHand(InteractionHand.MAIN_HAND, Drinking.bowlOf(WaterQuality.FRESH));
		helper.useBlock(POS, player);
		var flint = helper.getLevel().registryAccess().getOrThrow(ResourceKey.create(Materials.REGISTRY, Ashes.id("flint")));
		player.setItemInHand(InteractionHand.MAIN_HAND, ToolItems.SHARD.of(flint, 1));
		CompoundTag choice = new CompoundTag();
		choice.putLong("pos", helper.absolutePos(POS).asLong());
		choice.putString("recipe", "from-ashes:whetstone/knife_blade");
		WhetstoneDialog.handle(player, Ashes.id("whetstone_select"), Optional.of(choice));
		helper.runAfterDelay(DRY, () -> {
			helper.assertBlockProperty(POS, WhetstoneBlock.WET, false);
			var whetstone = helper.getBlockEntity(POS, WhetstoneBlockEntity.class);
			helper.assertTrue(whetstone.isWorking(), "the work was lost");
			player.setItemInHand(InteractionHand.MAIN_HAND, Drinking.bowlOf(WaterQuality.FRESH));
			helper.useBlock(POS, player);
			helper.assertBlockProperty(POS, WhetstoneBlock.WET, true);
			helper.assertTrue(whetstone.isWorking(), "pouring washed the work away");
			helper.succeed();
		});
	}

	@GameTest(maxTicks = DRY + 40)
	public void besideWaterItStaysWet(final GameTestHelper helper) {
		ServerPlayer player = boulder(helper);
		pond(helper, POS.below().east());
		helper.useBlock(POS, player);
		helper.runAfterDelay(DRY, () -> {
			helper.assertBlockPresent(Whetstones.WHETSTONE, POS);
			helper.succeed();
		});
	}

	@GameTest
	public void aFewStepsFromWaterHandsAreEnough(final GameTestHelper helper) {
		ServerPlayer player = boulder(helper);
		pond(helper, POS.below().east(3));
		helper.useBlock(POS, player);
		helper.assertBlockPresent(Whetstones.WHETSTONE, POS);
		helper.succeed();
	}

	@GameTest
	public void rainWetsIt(final GameTestHelper helper) {
		boulder(helper);
		BlockPos pos = helper.absolutePos(POS);
		Whetstones.FLAT_BOULDER.handlePrecipitation(helper.getBlockState(POS), helper.getLevel(), pos, Biome.Precipitation.SNOW);
		helper.assertBlockPresent(Whetstones.FLAT_BOULDER, POS);
		Whetstones.FLAT_BOULDER.handlePrecipitation(helper.getBlockState(POS), helper.getLevel(), pos, Biome.Precipitation.RAIN);
		helper.assertBlockPresent(Whetstones.WHETSTONE, POS);
		helper.succeed();
	}

	@GameTest(maxTicks = DRY + 40)
	public void waterDoesNotMakeAnotherRockOfIt(final GameTestHelper helper) {
		boulder(helper);
		helper.setBlock(POS, Whetstones.FLAT_BOULDER.defaultBlockState().setValue(LooseRocksFeature.ROCK, Rock.BASALT));
		Whetstones.FLAT_BOULDER.handlePrecipitation(helper.getBlockState(POS), helper.getLevel(), helper.absolutePos(POS), Biome.Precipitation.RAIN);
		helper.assertBlockPresent(Whetstones.WHETSTONE, POS);
		helper.assertBlockProperty(POS, LooseRocksFeature.ROCK, Rock.BASALT);
		helper.runAfterDelay(DRY, () -> {
			helper.assertBlockPresent(Whetstones.FLAT_BOULDER, POS);
			helper.assertBlockProperty(POS, LooseRocksFeature.ROCK, Rock.BASALT);
			helper.succeed();
		});
	}

	/** At the foot of a slope with rock below it, of that rock, and nowhere else. */
	@GameTest(skyAccess = true)
	public void awayFromWaterItLiesWhereRockIsNear(final GameTestHelper helper) {
		ServerLevel level = helper.getLevel();
		BlockPos foot = POS.above();
		BlockPos pos = helper.absolutePos(foot);
		LooseRocksFeature feature = new LooseRocksFeature(1, 1, 0, 1, 0, 3, 1.0F, Whetstones.FLAT_BOULDER);
		BlockPos.betweenClosed(0, 0, 0, 7, 1, 7).forEach(at -> helper.setBlock(at, Blocks.DIRT));
		helper.setBlock(foot.east(), Blocks.DIRT);
		helper.assertFalse(feature.place(level, level.getChunkSource().getGenerator(), level.getRandom(), pos), "there is no rock here");
		helper.setBlock(foot.below(2), GeologyBlocks.rock(Rock.GRANITE));
		helper.setBlock(foot.east(), Blocks.AIR);
		helper.assertFalse(feature.place(level, level.getChunkSource().getGenerator(), level.getRandom(), pos), "there is no slope here");
		helper.setBlock(foot.east(), Blocks.DIRT);
		Rock below = WorldGeology.of(level).column(pos.getX(), pos.getZ()).rock(pos.getY() - 1);
		boolean placed = feature.place(level, level.getChunkSource().getGenerator(), level.getRandom(), pos);
		helper.assertTrue(placed == (below != Rock.LIMESTONE), "on " + below + ": " + placed);
		if (placed) {
			helper.assertBlockProperty(foot, LooseRocksFeature.ROCK, below);
		}

		helper.succeed();
	}

	private static ServerPlayer boulder(final GameTestHelper helper) {
		BlockPos.betweenClosed(0, 0, 0, 7, 0, 7).forEach(pos -> helper.setBlock(pos, Blocks.CLAY));
		helper.setBlock(POS, Whetstones.FLAT_BOULDER);
		return TestPlayers.survival(helper, POS.west());
	}

	private static void pond(final GameTestHelper helper, final BlockPos pos) {
		helper.setBlock(pos.below(), Blocks.CLAY);
		helper.setBlock(pos, Blocks.WATER);
	}
}
