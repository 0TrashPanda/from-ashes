package dev.trashpanda.fromashes.test;

import dev.trashpanda.fromashes.harvest.Harvesting;
import dev.trashpanda.fromashes.hides.Hides;
import dev.trashpanda.fromashes.wounds.Wounds;
import net.fabricmc.fabric.api.gametest.v1.GameTest;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.crafting.CraftingInput;
import net.minecraft.world.item.crafting.RecipeType;
import net.minecraft.world.level.block.AbstractBedBlock;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.properties.BedPart;

import java.util.List;

public class BedTests {
	private static final BlockPos FOOT = new BlockPos(2, 1, 2);
	private static final BlockPos HEAD = FOOT.south();

	@GameTest(environment = "from-ashes-test:night")
	public void youSleepOnPeltsAndWakeUpThere(final GameTestHelper helper) {
		ServerPlayer player = bed(helper);
		helper.useBlock(FOOT, player);
		helper.assertTrue(player.isSleeping() && helper.getBlockState(HEAD).getValue(AbstractBedBlock.OCCUPIED), "it does not work as a bed");
		helper.assertTrue(player.getRespawnConfig() != null && player.getRespawnConfig().respawnData().pos().equals(helper.absolutePos(HEAD)), "you do not wake up here");
		helper.assertTrue(player.findRespawnPositionAndUseSpawnBlock(false, entity -> { }).position().distanceTo(player.position()) < 4.0, "the way back is lost");
		player.stopSleepInBed(true, true);
		helper.assertTrue(helper.getBlockState(HEAD).is(Hides.PELT_BED), "it lasts one night only");
		helper.succeed();
	}

	@GameTest(environment = "from-ashes-test:night")
	public void nobodySleepsWhileBleeding(final GameTestHelper helper) {
		ServerPlayer player = bed(helper);
		player.addEffect(new MobEffectInstance(Wounds.BLEEDING, 200));
		helper.useBlock(FOOT, player);
		helper.assertTrue(!player.isSleeping(), "asleep with an open cut");
		helper.succeed();
	}

	@GameTest
	public void itIsMadeOfPeltsAndComesApartAsOne(final GameTestHelper helper) {
		ItemStack pelt = new ItemStack(Hides.PELT);
		ItemStack litter = new ItemStack(Items.LEAF_LITTER);
		ItemStack fibre = new ItemStack(Harvesting.PLANT_FIBRE);
		var input = CraftingInput.of(3, 3, List.of(pelt, pelt, pelt, litter, fibre, litter, new ItemStack(Blocks.SHORT_DRY_GRASS.asItem()), fibre, litter));
		var level = helper.getLevel();
		helper.assertTrue(level.recipeAccess().getRecipeFor(RecipeType.CRAFTING, input, level).orElseThrow().value().assemble(input).is(Hides.PELT_BED_ITEM), "no bed");

		bed(helper);
		level.destroyBlock(helper.absolutePos(FOOT), true);
		helper.startSequence().thenIdle(2).thenExecute(() -> {
			helper.assertBlockPresent(Blocks.AIR, HEAD);
			helper.assertItemEntityCountIs(Hides.PELT_BED_ITEM, FOOT, 3.0, 1);
		}).thenSucceed();
	}

	private static ServerPlayer bed(final GameTestHelper helper) {
		BlockPos.betweenClosed(0, 0, 0, 5, 0, 5).forEach(pos -> helper.setBlock(pos, Blocks.GRASS_BLOCK));
		var foot = Hides.PELT_BED.defaultBlockState().setValue(AbstractBedBlock.FACING, Direction.SOUTH);
		helper.setBlock(FOOT, foot);
		helper.setBlock(HEAD, foot.setValue(AbstractBedBlock.PART, BedPart.HEAD));
		return TestPlayers.survival(helper, new BlockPos(3, 1, 2));
	}
}
