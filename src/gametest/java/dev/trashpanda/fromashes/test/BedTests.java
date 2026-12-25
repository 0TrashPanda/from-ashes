package dev.trashpanda.fromashes.test;

import dev.trashpanda.fromashes.core.Ashes;
import dev.trashpanda.fromashes.harvest.Harvesting;
import dev.trashpanda.fromashes.hides.Hides;
import dev.trashpanda.fromashes.thoughts.Thoughts;
import dev.trashpanda.fromashes.warmth.Warmth;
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

	@GameTest(environment = "from-ashes-test:night")
	public void aLeafBedLastsOneNightAndDoesNotRememberYou(final GameTestHelper helper) {
		ServerPlayer player = bed(helper, Hides.LEAF_BED);
		helper.useBlock(FOOT, player);
		helper.assertTrue(player.isSleeping(), "nobody can sleep on it");
		helper.assertTrue(player.getRespawnConfig() == null, "it became the place to wake up after dying");
		player.stopSleepInBed(true, true);
		helper.startSequence().thenIdle(2).thenExecute(() -> {
			helper.assertBlockPresent(Blocks.AIR, FOOT);
			helper.assertBlockPresent(Blocks.AIR, HEAD);
			helper.assertItemEntityNotPresent(Hides.LEAF_BED_ITEM, FOOT, 3.0);
		}).thenSucceed();
	}

	/** Vanilla only tells of beds that become the place to wake up after dying. */
	@GameTest(environment = "from-ashes-test:night", maxTicks = 100)
	public void aNightOnLeavesCountsToo(final GameTestHelper helper) {
		ServerPlayer player = bed(helper, Hides.LEAF_BED);
		helper.useBlock(FOOT, player);
		helper.runAfterDelay(45, () -> {
			helper.assertTrue(Thoughts.waiting(player).contains(Ashes.id("thought/slept")), "nothing about sleeping");
			helper.succeed();
		});
	}

	@GameTest
	public void aLeafBedNeedsNoTableAndBecomesAPeltBed(final GameTestHelper helper) {
		ItemStack litter = new ItemStack(Items.LEAF_LITTER);
		ItemStack fibre = new ItemStack(Harvesting.PLANT_FIBRE);
		ItemStack pelt = new ItemStack(Hides.PELT);
		helper.assertTrue(craft(helper, List.of(litter, fibre, fibre, litter)).is(Hides.LEAF_BED_ITEM), "no bed of leaves and grass");
		helper.assertTrue(craft(helper, List.of(pelt, pelt, new ItemStack(Hides.LEAF_BED_ITEM), pelt)).is(Hides.PELT_BED_ITEM), "no pelts over the leaves");
		helper.succeed();
	}

	/** Asleep in the same cold for the same time: the pelts keep more of it out, and even leaves are better than nothing. */
	@GameTest(environment = "from-ashes-test:night")
	public void peltsAreWarmerThanLeaves(final GameTestHelper helper) {
		ServerPlayer player = bed(helper, Hides.LEAF_BED);
		// Soaked, because the air of the test world is mild.
		Warmth.set(player, 0.0F, 1.0F);
		float awake = Warmth.feelsLike(player);
		helper.useBlock(FOOT, player);
		helper.startSequence().thenIdle(2).thenExecute(() -> {
			float leaves = Warmth.feelsLike(player);
			player.stopSleepInBed(true, true);
			bed(helper, Hides.PELT_BED);
			helper.useBlock(FOOT, player);
			helper.assertTrue(player.isSleeping(), "not in the second bed");
			helper.assertTrue(leaves > awake + 0.8F, "leaves do not help: " + awake + " to " + leaves);
			helper.runAfterDelay(2, () -> {
				float pelts = Warmth.feelsLike(player);
				helper.assertTrue(pelts > leaves + 0.8F, "leaves " + leaves + ", pelts " + pelts);
				helper.succeed();
			});
		});
	}

	private static ItemStack craft(final GameTestHelper helper, final List<ItemStack> items) {
		var input = CraftingInput.of(2, 2, items);
		var level = helper.getLevel();
		return level.recipeAccess().getRecipeFor(RecipeType.CRAFTING, input, level).map(recipe -> recipe.value().assemble(input)).orElse(ItemStack.EMPTY);
	}

	private static ServerPlayer bed(final GameTestHelper helper) {
		return bed(helper, Hides.PELT_BED);
	}

	private static ServerPlayer bed(final GameTestHelper helper, final AbstractBedBlock bed) {
		BlockPos.betweenClosed(0, 0, 0, 5, 0, 5).forEach(pos -> helper.setBlock(pos, Blocks.GRASS_BLOCK));
		var foot = bed.defaultBlockState().setValue(AbstractBedBlock.FACING, Direction.SOUTH);
		helper.setBlock(FOOT, foot);
		helper.setBlock(HEAD, foot.setValue(AbstractBedBlock.PART, BedPart.HEAD));
		return TestPlayers.survival(helper, new BlockPos(3, 1, 2));
	}
}
