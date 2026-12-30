package dev.trashpanda.fromashes.test;

import dev.trashpanda.fromashes.charcoal.Charcoal;
import dev.trashpanda.fromashes.charcoal.WoodpileBlock;
import dev.trashpanda.fromashes.charcoal.WoodpileBlockEntity;
import dev.trashpanda.fromashes.core.Ashes;
import dev.trashpanda.fromashes.fire.Fires;
import dev.trashpanda.fromashes.kiln.KilnBlock;
import dev.trashpanda.fromashes.kiln.KilnBlockEntity;
import dev.trashpanda.fromashes.kiln.Kilns;
import dev.trashpanda.fromashes.material.Materials;
import dev.trashpanda.fromashes.pottery.Pottery;
import dev.trashpanda.fromashes.pottery.Shape;
import dev.trashpanda.fromashes.refining.CrushingStoneBlockEntity;
import dev.trashpanda.fromashes.refining.Refining;
import dev.trashpanda.fromashes.tools.ToolItems;
import dev.trashpanda.fromashes.tools.ToolParts;
import dev.trashpanda.fromashes.whetstone.WhetstoneShapingRecipe;
import dev.trashpanda.fromashes.whetstone.Whetstones;
import net.fabricmc.fabric.api.event.player.UseBlockCallback;
import net.fabricmc.fabric.api.gametest.v1.GameTest;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.registries.Registries;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.resources.ResourceKey;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.util.ProblemReporter;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.crafting.SingleRecipeInput;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.storage.TagValueInput;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.Vec3;

import java.util.function.Consumer;

public class CopperTests {
	private static final BlockPos AT = new BlockPos(2, 1, 2);

	private static void hold(final ServerPlayer player, final Item item, final int count) {
		player.setItemInHand(InteractionHand.MAIN_HAND, new ItemStack(item, count));
	}

	private static void light(final GameTestHelper helper, final ServerPlayer player, final BlockPos pos) {
		hold(player, Fires.LIT_TORCH, 1);
		BlockPos real = helper.absolutePos(pos);
		UseBlockCallback.EVENT.invoker().interact(player, helper.getLevel(), InteractionHand.MAIN_HAND, new BlockHitResult(Vec3.atCenterOf(real), Direction.UP, real, false));
	}

	private static void change(final GameTestHelper helper, final BlockEntity entity, final Consumer<CompoundTag> change) {
		var registries = helper.getLevel().registryAccess();
		CompoundTag tag = entity.saveCustomOnly(registries);
		change.accept(tag);
		entity.loadCustomOnly(TagValueInput.create(ProblemReporter.DISCARDING, registries, tag));
	}

	/** Two piles in the ground, with only the top of the first one open. */
	private static ServerPlayer mound(final GameTestHelper helper) {
		BlockPos.betweenClosed(0, 0, 0, 5, 2, 4).forEach(pos -> helper.setBlock(pos, Blocks.DIRT));
		helper.setBlock(AT, Charcoal.WOODPILE);
		helper.setBlock(AT.east(), Charcoal.WOODPILE);
		helper.setBlock(AT.above(), Blocks.AIR);
		return TestPlayers.survival(helper, new BlockPos(1, 3, 2));
	}

	@GameTest(maxTicks = 100)
	public void aCoveredWoodpileTurnsIntoCharcoal(final GameTestHelper helper) {
		ServerPlayer player = mound(helper);
		helper.setBlock(AT.east().above(), Blocks.AIR);
		light(helper, player, AT);
		helper.assertBlockProperty(AT, WoodpileBlock.LIT, false);
		helper.setBlock(AT.east().above(), Blocks.OAK_PLANKS);
		light(helper, player, AT);
		helper.assertBlockProperty(AT, WoodpileBlock.LIT, false);
		helper.setBlock(AT.east().above(), Blocks.DIRT);
		light(helper, player, AT);
		helper.assertBlockProperty(AT, WoodpileBlock.LIT, true);
		helper.assertBlockProperty(AT.east(), WoodpileBlock.LIT, true);
		helper.setBlock(AT.above(), Blocks.DIRT);
		for (BlockPos pos : new BlockPos[]{AT, AT.east()}) {
			change(helper, helper.getBlockEntity(pos, WoodpileBlockEntity.class), tag -> tag.putInt("glowed", WoodpileBlockEntity.NEEDED - 30));
		}

		helper.succeedWhen(() -> {
			helper.assertBlockPresent(Charcoal.CHARCOAL_HEAP, AT);
			helper.assertBlockPresent(Charcoal.CHARCOAL_HEAP, AT.east());
		});
	}

	@GameTest(maxTicks = 100)
	public void anOpenWoodpileBurnsUp(final GameTestHelper helper) {
		ServerPlayer player = mound(helper);
		light(helper, player, AT);
		change(helper, helper.getBlockEntity(AT, WoodpileBlockEntity.class), tag -> tag.putInt("in_the_open", WoodpileBlockEntity.BURNS_UP - 25));
		helper.startSequence()
			.thenIdle(45)
			.thenExecute(() -> {
				helper.assertBlockPresent(Blocks.AIR, AT);
				helper.assertBlockProperty(AT.east(), WoodpileBlock.LIT, true);
			})
			.thenSucceed();
	}

	@GameTest(maxTicks = 100)
	public void aWoodpileOpenedTooEarlyIsCharred(final GameTestHelper helper) {
		ServerPlayer player = mound(helper);
		light(helper, player, AT);
		helper.setBlock(AT.above(), Blocks.DIRT);
		change(helper, helper.getBlockEntity(AT, WoodpileBlockEntity.class), tag -> tag.putInt("glowed", WoodpileBlockEntity.CHARS));
		helper.startSequence()
			.thenWaitUntil(() -> helper.assertBlockProperty(AT, WoodpileBlock.CHARRED, true))
			.thenExecute(() -> {
				helper.assertBlockProperty(AT.east(), WoodpileBlock.CHARRED, false);
				helper.getLevel().destroyBlock(helper.absolutePos(AT), true, player);
			})
			.thenWaitUntil(() -> helper.assertItemEntityPresent(Charcoal.CHARRED_WOOD))
			.thenSucceed();
	}

	@GameTest(maxTicks = 200)
	public void copperIsBeatenFlat(final GameTestHelper helper) {
		helper.setBlock(AT, Refining.CRUSHING_STONE);
		CrushingStoneBlockEntity stone = helper.getBlockEntity(AT, CrushingStoneBlockEntity.class);
		ServerPlayer player = TestPlayers.survival(helper, new BlockPos(1, 1, 2));
		hold(player, Items.COPPER_NUGGET, 4);
		helper.useBlock(AT, player);
		player.setItemInHand(InteractionHand.MAIN_HAND, RefiningTests.hammer(helper));
		helper.onEachTick(() -> helper.useBlock(AT, player));
		helper.runAfterDelay(100, () -> {
			ItemStack flat = stone.heap(CrushingStoneBlockEntity.CRUSHED);
			helper.assertTrue(flat.is(Refining.HAMMERED_COPPER) && flat.getCount() == 1, "got " + flat);
			helper.assertTrue(stone.heap(CrushingStoneBlockEntity.WHOLE).getCount() == 1, "the last nugget is gone");
			helper.assertTrue(player.getMainHandItem().getDamageValue() == 6, "wear " + player.getMainHandItem().getDamageValue());
			helper.succeed();
		});
	}

	private static ItemStack ground(final GameTestHelper helper, final String recipe, final Item from) {
		var holder = helper.getLevel().recipeAccess().byKey(ResourceKey.create(Registries.RECIPE, Ashes.id("whetstone/" + recipe))).orElseThrow();
		SingleRecipeInput input = new SingleRecipeInput(new ItemStack(from));
		WhetstoneShapingRecipe shaping = (WhetstoneShapingRecipe) holder.value();
		helper.assertTrue(shaping.matches(input, helper.getLevel()), recipe + " does not take " + from);
		return shaping.assemble(input);
	}

	@GameTest
	public void copperTakesAnEdge(final GameTestHelper helper) {
		for (ItemStack head : new ItemStack[]{ground(helper, "knife_blade", Refining.HAMMERED_COPPER), ground(helper, "spear_head", Refining.HAMMERED_COPPER),
			ground(helper, "copper_celt_head", Items.COPPER_INGOT)}) {
			var material = head.get(Materials.MATERIAL);
			helper.assertTrue(material != null && material.is(Materials.key("copper")), head + " is not of copper");
		}

		helper.succeed();
	}

	private static ItemStack knife(final GameTestHelper helper, final String head) {
		var materials = helper.getLevel().registryAccess().lookupOrThrow(Materials.REGISTRY);
		return ToolItems.KNIFE.assemble(new ToolParts(materials.getOrThrow(Materials.key(head)), materials.getOrThrow(Materials.key("wood")), materials.getOrThrow(Materials.key("tendon"))));
	}

	@GameTest(maxTicks = 100)
	public void onlyMetalIsSharpenedAgain(final GameTestHelper helper) {
		helper.setBlock(AT.south(), Blocks.WATER);
		helper.setBlock(AT, Whetstones.WHETSTONE);
		ServerPlayer player = TestPlayers.survival(helper, new BlockPos(1, 1, 2));
		ItemStack flint = knife(helper, "flint");
		flint.setDamageValue(10);
		player.setItemInHand(InteractionHand.MAIN_HAND, flint);
		helper.useBlock(AT, player);
		helper.assertTrue(player.getMainHandItem().getDamageValue() == 10, "flint gets sharp again");
		ItemStack copper = knife(helper, "copper");
		int before = copper.getMaxDamage();
		helper.assertTrue(before > 2 * flint.getMaxDamage(), "copper lasts " + before + ", flint " + flint.getMaxDamage());
		copper.setDamageValue(20);
		player.setItemInHand(InteractionHand.MAIN_HAND, copper);
		helper.onEachTick(() -> helper.useBlock(AT, player));
		helper.runAfterDelay(60, () -> {
			ItemStack tool = player.getMainHandItem();
			helper.assertTrue(tool.getDamageValue() == 0 && tool.getMaxDamage() == before - 3, tool.getDamageValue() + " worn of " + tool.getMaxDamage() + ", was " + before);
			helper.succeed();
		});
	}

	private static KilnBlockEntity kiln(final GameTestHelper helper, final ServerPlayer player, final Item fuel) {
		helper.setBlock(AT, Kilns.KILN);
		light(helper, player, AT);
		helper.assertBlockProperty(AT, KilnBlock.LIT, false);
		hold(player, fuel, 2);
		helper.useBlock(AT, player);
		helper.useBlock(AT, player);
		helper.assertTrue(player.getMainHandItem().isEmpty(), "takes no fuel");
		return helper.getBlockEntity(AT, KilnBlockEntity.class);
	}

	@GameTest(maxTicks = 100)
	public void aKilnFiresPots(final GameTestHelper helper) {
		ServerPlayer player = TestPlayers.survival(helper, new BlockPos(1, 1, 2));
		KilnBlockEntity kiln = kiln(helper, player, Items.OAK_LOG);
		for (Shape shape : Shape.values()) {
			hold(player, Pottery.unfired(shape), 1);
			helper.useBlock(AT, player);
			helper.assertTrue(player.getMainHandItem().isEmpty(), shape + " does not fit");
		}

		light(helper, player, AT);
		helper.assertBlockProperty(AT, KilnBlock.LIT, true);
		change(helper, kiln, tag -> {
			tag.putFloat("heat", 800.0F);
			tag.putIntArray("progress", new int[]{2_990, 2_990, 2_990, 2_990});
		});
		helper.runAfterDelay(45, () -> {
			player.setItemInHand(InteractionHand.MAIN_HAND, ItemStack.EMPTY);
			helper.useBlock(AT, player);
			for (Shape shape : Shape.values()) {
				helper.assertTrue(player.getInventory().countItem(Pottery.fired(shape)) == 1, "no " + shape);
			}

			helper.succeed();
		});
	}

	@GameTest(maxTicks = 100)
	public void aKilnMeltsMalachite(final GameTestHelper helper) {
		ServerPlayer player = TestPlayers.survival(helper, new BlockPos(1, 1, 2));
		KilnBlockEntity kiln = kiln(helper, player, Items.CHARCOAL);
		hold(player, Refining.MALACHITE, 8);
		helper.useBlock(AT, player);
		helper.assertTrue(player.getMainHandItem().getCount() == 8, "takes too few");
		hold(player, Refining.MALACHITE, 20);
		helper.useBlock(AT, player);
		helper.useBlock(AT, player);
		helper.useBlock(AT, player);
		helper.assertTrue(player.getMainHandItem().getCount() == 2, "left " + player.getMainHandItem().getCount());
		light(helper, player, AT);
		change(helper, kiln, tag -> {
			tag.putFloat("heat", 1_050.0F);
			tag.putIntArray("progress", new int[]{790, 790, 0, 0});
		});
		helper.startSequence()
			.thenIdle(45)
			.thenExecute(() -> {
				helper.assertTrue(kiln.heap(0).is(Refining.MALACHITE), "melts without air");
				change(helper, kiln, tag -> {
					tag.putFloat("heat", 1_150.0F);
					tag.putFloat("air", 1.0F);
				});
			})
			.thenIdle(45)
			.thenExecute(() -> {
				player.setItemInHand(InteractionHand.MAIN_HAND, ItemStack.EMPTY);
				helper.useBlock(AT, player);
				helper.assertTrue(player.getInventory().countItem(Items.COPPER_INGOT) == 2, "no copper");
			})
			.thenSucceed();
	}

	@GameTest(maxTicks = 100)
	public void blowingMakesAKilnHotter(final GameTestHelper helper) {
		helper.setBlock(new BlockPos(2, 0, 0), Blocks.STONE);
		ServerPlayer player = TestPlayers.survival(helper, new BlockPos(2, 1, 0));
		KilnBlockEntity kiln = kiln(helper, player, Items.CHARCOAL);
		light(helper, player, AT);
		change(helper, kiln, tag -> tag.putFloat("heat", 1_000.0F));
		player.setYRot(helper.getTestRotation().rotate(Direction.SOUTH).toYRot());
		player.setXRot(30.0F);
		hold(player, Kilns.BLOWPIPE, 1);
		helper.useBlock(AT, player);
		helper.assertTrue(player.isUsingItem(), "does not blow");
		helper.onEachTick(player::doTick);
		helper.runAfterDelay(80, () -> {
			helper.assertTrue(player.isUsingItem(), "stopped");
			helper.assertTrue(kiln.heat() > 1_005.0F, "only " + kiln.heat());
			helper.succeed();
		});
	}
}
