package dev.trashpanda.fromashes.test;

import dev.trashpanda.fromashes.geology.GeologyBlocks;
import dev.trashpanda.fromashes.geology.Mineral;
import dev.trashpanda.fromashes.geology.Rock;
import dev.trashpanda.fromashes.geology.RockVariety;
import dev.trashpanda.fromashes.material.Materials;
import dev.trashpanda.fromashes.refining.CrushingStoneBlockEntity;
import dev.trashpanda.fromashes.refining.Method;
import dev.trashpanda.fromashes.refining.Refinable;
import dev.trashpanda.fromashes.refining.Refining;
import dev.trashpanda.fromashes.refining.SluiceBlock;
import dev.trashpanda.fromashes.refining.SluiceBlockEntity;
import dev.trashpanda.fromashes.refining.WashingPanItem;
import dev.trashpanda.fromashes.tools.ToolItems;
import dev.trashpanda.fromashes.tools.ToolParts;
import net.fabricmc.fabric.api.gametest.v1.GameTest;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.crafting.CraftingInput;
import net.minecraft.world.item.crafting.RecipeType;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.LiquidBlock;

import java.util.HashMap;
import java.util.List;
import java.util.Map;

public class RefiningTests {
	private static final BlockPos AT = new BlockPos(2, 1, 2);
	private static final Item HEMATITE = GeologyBlocks.chunk(Mineral.HEMATITE);

	static ItemStack hammer(final GameTestHelper helper) {
		var materials = helper.getLevel().registryAccess().lookupOrThrow(Materials.REGISTRY);
		return ToolItems.HAMMER.assemble(new ToolParts(materials.getOrThrow(Materials.key("granite")), materials.getOrThrow(Materials.key("wood")),
			materials.getOrThrow(Materials.key("plant_fibre"))));
	}

	private static void hold(final ServerPlayer player, final ItemStack stack) {
		player.setItemInHand(InteractionHand.MAIN_HAND, stack);
	}

	private static CrushingStoneBlockEntity stone(final GameTestHelper helper) {
		helper.setBlock(AT, Refining.CRUSHING_STONE);
		return helper.getBlockEntity(AT, CrushingStoneBlockEntity.class);
	}

	private static int count(final ServerPlayer player, final Item item) {
		return player.getInventory().countItem(item);
	}

	private static void tick(final ServerLevel level, final SluiceBlockEntity sluice) {
		sluice.getBlockState().getTicker(level, Refining.SLUICE_ENTITY).tick(level, sluice.getBlockPos(), sluice.getBlockState(), sluice);
	}

	@GameTest(maxTicks = 100)
	public void aHammerCrushesChunks(final GameTestHelper helper) {
		CrushingStoneBlockEntity stone = stone(helper);
		ServerPlayer player = TestPlayers.survival(helper, new BlockPos(1, 1, 2));
		hold(player, new ItemStack(HEMATITE, 3));
		helper.useBlock(AT, player);
		helper.assertTrue(player.getMainHandItem().isEmpty() && stone.heap(CrushingStoneBlockEntity.WHOLE).getCount() == 3, "chunks are not on the stone");
		hold(player, hammer(helper));
		helper.onEachTick(() -> helper.useBlock(AT, player));
		int blows = 3 * Refinable.HEMATITE.blows();
		helper.runAfterDelay((long) (blows - 1) * CrushingStoneBlockEntity.TICKS_PER_BLOW - 4, () ->
			helper.assertTrue(!stone.heap(CrushingStoneBlockEntity.WHOLE).isEmpty(), "clicking faster helps"));
		helper.runAfterDelay((long) blows * CrushingStoneBlockEntity.TICKS_PER_BLOW + 4, () -> {
			helper.assertTrue(stone.heap(CrushingStoneBlockEntity.WHOLE).isEmpty(), "still whole");
			ItemStack crushed = stone.heap(CrushingStoneBlockEntity.CRUSHED);
			helper.assertTrue(crushed.is(Refining.crushed(Refinable.HEMATITE)) && crushed.getCount() == 6, "got " + crushed);
			helper.assertTrue(player.getMainHandItem().getDamageValue() == blows, "wear " + player.getMainHandItem().getDamageValue());
			helper.succeed();
		});
	}

	@GameTest
	public void onlyOneKindLiesOnTheStone(final GameTestHelper helper) {
		CrushingStoneBlockEntity stone = stone(helper);
		ServerPlayer player = TestPlayers.survival(helper, new BlockPos(1, 1, 2));
		hold(player, new ItemStack(HEMATITE, 3));
		helper.useBlock(AT, player);
		hold(player, new ItemStack(GeologyBlocks.chunk(Rock.GRANITE), 2));
		helper.useBlock(AT, player);
		helper.assertTrue(player.getMainHandItem().getCount() == 2, "granite was mixed in");
		hold(player, new ItemStack(Refining.crushed(Refinable.HEMATITE), 5));
		helper.useBlock(AT, player);
		helper.assertTrue(stone.heap(CrushingStoneBlockEntity.CRUSHED).getCount() == 5, "crushed hematite does not go with whole");
		hold(player, new ItemStack(GeologyBlocks.chunk(Mineral.FLINT), 2));
		helper.useBlock(AT, player);
		helper.assertTrue(stone.heap(CrushingStoneBlockEntity.WHOLE).is(HEMATITE), "flint lies on it");
		hold(player, ItemStack.EMPTY);
		TestPlayers.sneak(player);
		helper.useBlock(AT, player);
		helper.assertTrue(stone.isEmpty() && count(player, HEMATITE) == 3 && count(player, Refining.crushed(Refinable.HEMATITE)) == 5, "not everything came back");
		helper.succeed();
	}

	@GameTest
	public void rockFallsToDust(final GameTestHelper helper) {
		helper.assertTrue(Refining.strike(new ItemStack(GeologyBlocks.chunk(Rock.BASALT))).result() == Refining.dust(Rock.BASALT), "basalt");
		helper.assertTrue(Refining.strike(new ItemStack(GeologyBlocks.chunk(Mineral.QUARTZ))).result() == Refining.QUARTZ, "quartz");
		helper.assertTrue(Refining.strike(new ItemStack(GeologyBlocks.chunk(Mineral.FLINT))) == null, "flint can be crushed");
		helper.assertTrue(Refining.strike(new ItemStack(Items.STICK)) == null && Refining.strike(ItemStack.EMPTY) == null, "a stick can be crushed");
		helper.succeed();
	}

	@GameTest(maxTicks = 260)
	public void pickingByHandLosesNothingButMineral(final GameTestHelper helper) {
		CrushingStoneBlockEntity stone = stone(helper);
		ServerPlayer player = TestPlayers.survival(helper, new BlockPos(1, 1, 2));
		hold(player, new ItemStack(Refining.crushed(Refinable.MALACHITE), 32));
		helper.useBlock(AT, player);
		helper.onEachTick(() -> {
			// What was found lands in the hand, so keep that empty as a real player would by using another slot.
			player.getInventory().setSelectedSlot(8);
			helper.useBlock(AT, player);
		});
		helper.succeedWhen(() -> {
			helper.assertTrue(stone.isEmpty(), "not done");
			int found = count(player, Refining.MALACHITE);
			helper.assertTrue(found + count(player, Refining.GRIT) == 32, "pieces went missing");
			helper.assertTrue(found >= 15, "found " + found);
		});
	}

	@GameTest
	public void breakingTheStoneDropsWhatLiesOnIt(final GameTestHelper helper) {
		stone(helper);
		ServerPlayer player = TestPlayers.survival(helper, new BlockPos(1, 1, 2));
		hold(player, new ItemStack(HEMATITE, 3));
		helper.useBlock(AT, player);
		helper.getLevel().destroyBlock(helper.absolutePos(AT), true);
		helper.succeedWhen(() -> {
			helper.assertItemEntityCountIs(HEMATITE, AT, 3.0, 3);
			helper.assertItemEntityCountIs(Refining.CRUSHING_STONE_ITEM, AT, 3.0, 1);
		});
	}

	@GameTest(maxTicks = 80)
	public void aPanWashesAtTheWater(final GameTestHelper helper) {
		helper.setBlock(new BlockPos(2, 0, 2), Blocks.STONE);
		helper.setBlock(AT, Blocks.WATER);
		for (Direction side : Direction.Plane.HORIZONTAL) {
			helper.setBlock(AT.relative(side), Blocks.STONE);
		}

		ServerPlayer player = TestPlayers.survival(helper, new BlockPos(2, 2, 1));
		player.setXRot(65.0F);
		player.setYRot(helper.getTestRotation().rotate(Direction.SOUTH).toYRot());
		hold(player, new ItemStack(Refining.WASHING_PAN));
		player.setItemInHand(InteractionHand.OFF_HAND, new ItemStack(Refining.crushed(Refinable.HEMATITE), 6));
		player.gameMode.useItem(player, helper.getLevel(), player.getMainHandItem(), InteractionHand.MAIN_HAND);
		helper.assertTrue(player.isUsingItem(), "cannot wash here");
		player.getMainHandItem().finishUsingItem(helper.getLevel(), player);
		int left = player.getOffhandItem().getCount();
		int sorted = count(player, Refining.RED_OCHRE) + count(player, Refining.GRIT);
		helper.assertTrue(left == 6 - WashingPanItem.PIECES && sorted == WashingPanItem.PIECES, left + " left, " + sorted + " sorted");
		helper.assertTrue(player.getMainHandItem().getDamageValue() == 1, "the pan does not wear");
		player.stopUsingItem();
		player.setXRot(-60.0F);
		player.gameMode.useItem(player, helper.getLevel(), player.getMainHandItem(), InteractionHand.MAIN_HAND);
		helper.assertTrue(!player.isUsingItem(), "washes in the air");
		helper.succeed();
	}

	/** The traces that plain rock holds come out of its dust, less what the water takes. */
	@GameTest
	public void washingDustFindsTheTraces(final GameTestHelper helper) {
		int washed = 40_000;
		for (Rock rock : Rock.values()) {
			Map<Item, Integer> found = new HashMap<>();
			for (int i = 0; i < washed; i++) {
				found.merge(Refining.dust(rock).sort(Method.SLUICE, helper.getLevel().getRandom()).getItem(), 1, Integer::sum);
			}

			RockVariety.plain(rock).percent().forEach((mineral, percent) -> {
				double share = 100.0 * found.getOrDefault(Refining.clean(mineral), 0) / washed;
				double wanted = percent * Refinable.of(mineral).yield(Method.SLUICE) / 100.0;
				helper.assertTrue(Math.abs(share - wanted) < 0.5, rock + " dust gives " + share + "% " + mineral + " instead of " + wanted);
			});
			helper.assertTrue(found.keySet().size() <= RockVariety.plain(rock).percent().size() + 1, rock + " dust gives " + found);
		}

		helper.succeed();
	}

	/** Dust goes faster, and everything in it gets a heap of its own. */
	@GameTest(maxTicks = 400)
	public void aSluiceSortsDust(final GameTestHelper helper) {
		SluiceBlockEntity sluice = sluice(helper, AT);
		helper.setBlock(AT.south().below(), Blocks.STONE);
		helper.setBlock(AT.south(), Blocks.WATER);
		ServerPlayer player = TestPlayers.survival(helper, new BlockPos(3, 1, 1));
		hold(player, new ItemStack(Refining.dust(Rock.GRANITE), 12));
		helper.useBlock(AT, player);
		helper.assertTrue(player.getMainHandItem().isEmpty(), "the sluice does not take dust");
		helper.runAfterDelay(20, () -> helper.assertTrue(!sluice.heap(SluiceBlockEntity.CRUSHED).isEmpty(), "done at once"));
		ServerLevel level = helper.getLevel();
		long later = level.getOverworldClockTime() + 400;
		helper.onEachTick(() -> TestWorld.at(level, helper.getTick() > 21 ? later : later - 400, () -> {
			tick(level, sluice);
			return null;
		}));
		helper.succeedWhen(() -> {
			helper.assertTrue(sluice.heap(SluiceBlockEntity.CRUSHED).isEmpty(), "still washing");
			hold(player, ItemStack.EMPTY);
			helper.useBlock(AT, player);
			int sorted = player.getInventory().getNonEquipmentItems().stream().mapToInt(ItemStack::getCount).sum();
			helper.assertTrue(sluice.isEmpty() && sorted == 12, "sorted " + sorted);
		});
	}

	private static SluiceBlockEntity sluice(final GameTestHelper helper, final BlockPos pos) {
		helper.setBlock(pos.below(), Blocks.STONE);
		helper.setBlock(pos, Refining.SLUICE.defaultBlockState().setValue(SluiceBlock.FACING, Direction.NORTH));
		return helper.getBlockEntity(pos, SluiceBlockEntity.class);
	}

	@GameTest(maxTicks = 100)
	public void aSluiceWorksByItselfInRunningWater(final GameTestHelper helper) {
		SluiceBlockEntity wet = sluice(helper, AT);
		SluiceBlockEntity dry = sluice(helper, new BlockPos(5, 1, 2));
		// Flowing water does, it does not have to be a source.
		helper.setBlock(AT.south().below(), Blocks.STONE);
		helper.setBlock(AT.south(), Blocks.WATER.defaultBlockState().setValue(LiquidBlock.LEVEL, 0));
		ServerPlayer player = TestPlayers.survival(helper, new BlockPos(3, 1, 1));
		for (BlockPos pos : List.of(AT, new BlockPos(5, 1, 2))) {
			hold(player, new ItemStack(Refining.crushed(Refinable.HEMATITE), 3));
			helper.useBlock(pos, player);
			helper.assertTrue(player.getMainHandItem().isEmpty(), "the sluice does not take it");
		}

		ServerLevel level = helper.getLevel();
		long later = level.getOverworldClockTime() + 400;
		helper.succeedWhen(() -> {
			TestWorld.at(level, later, () -> {
				tick(level, wet);
				tick(level, dry);
				return null;
			});
			helper.assertBlockProperty(AT, SluiceBlock.RUNNING, true);
			helper.assertTrue(wet.heap(SluiceBlockEntity.CRUSHED).isEmpty(), "still washing");
			int sorted = wet.heap(SluiceBlockEntity.CLEAN).getCount() + wet.heap(SluiceBlockEntity.GRIT).getCount();
			helper.assertTrue(sorted == 3, "sorted " + sorted);
			helper.assertTrue(dry.heap(SluiceBlockEntity.CRUSHED).getCount() == 3, "washes without water");
			hold(player, ItemStack.EMPTY);
			helper.useBlock(AT, player);
			helper.assertTrue(count(player, Refining.RED_OCHRE) + count(player, Refining.GRIT) == 3 && wet.isEmpty(), "nothing comes out");
		});
	}

	@GameTest(maxTicks = 80)
	public void iceStopsASluice(final GameTestHelper helper) {
		sluice(helper, AT);
		helper.setBlock(AT.south(), Blocks.WATER);
		helper.runAfterDelay(5, () -> {
			helper.assertBlockProperty(AT, SluiceBlock.RUNNING, true);
			helper.setBlock(AT.south(), Blocks.ICE);
			// At once, because in the warm world of the tests ice sometimes melts within a second.
			helper.assertBlockProperty(AT, SluiceBlock.RUNNING, false);
			helper.succeed();
		});
	}

	private static Item crafted(final GameTestHelper helper, final int width, final ItemStack... items) {
		CraftingInput input = CraftingInput.of(width, items.length / width, List.of(items));
		List<Item> results = helper.getLevel().recipeAccess().getRecipes().stream()
			.filter(recipe -> recipe.value().getType() == RecipeType.CRAFTING)
			.map(recipe -> (net.minecraft.world.item.crafting.CraftingRecipe) recipe.value())
			.filter(recipe -> recipe.matches(input, helper.getLevel()))
			.map(recipe -> recipe.assemble(input).getItem()).toList();
		helper.assertTrue(results.size() == 1, "crafts " + results);
		return results.getFirst();
	}

	@GameTest
	public void theRecipesDoNotGetInEachOthersWay(final GameTestHelper helper) {
		ItemStack rock = new ItemStack(GeologyBlocks.chunk(Rock.GRANITE));
		ItemStack plank = new ItemStack(Items.SPRUCE_PLANKS);
		ItemStack stick = new ItemStack(Items.STICK);
		ItemStack grit = new ItemStack(Refining.GRIT);
		ItemStack none = ItemStack.EMPTY;
		var materials = helper.getLevel().registryAccess().lookupOrThrow(Materials.REGISTRY);
		ItemStack knife = ToolItems.KNIFE.assemble(new ToolParts(materials.getOrThrow(Materials.key("flint")), materials.getOrThrow(Materials.key("wood")),
			materials.getOrThrow(Materials.key("plant_fibre"))));
		helper.assertTrue(crafted(helper, 3, rock, none, rock, rock, rock, rock) == Refining.CRUSHING_STONE_ITEM, "crushing stone");
		helper.assertTrue(crafted(helper, 3, plank, none, plank, plank, plank, plank, stick, none, stick) == Refining.SLUICE_ITEM, "sluice");
		helper.assertTrue(crafted(helper, 3, knife, plank, plank) == Refining.WASHING_PAN, "pan");
		helper.assertTrue(crafted(helper, 2, grit, grit, grit, grit) == Items.GRAVEL, "gravel");
		helper.assertTrue(crafted(helper, 1, new ItemStack(Refining.RED_OCHRE)) == Items.DYE.red(), "dye");
		helper.succeed();
	}
}
