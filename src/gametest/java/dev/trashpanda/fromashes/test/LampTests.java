package dev.trashpanda.fromashes.test;

import dev.trashpanda.fromashes.butchering.Butchering;
import dev.trashpanda.fromashes.core.AshesConfig;
import dev.trashpanda.fromashes.fire.Fires;
import dev.trashpanda.fromashes.harvest.Harvesting;
import dev.trashpanda.fromashes.lamp.LampBlock;
import dev.trashpanda.fromashes.lamp.LampBlockEntity;
import dev.trashpanda.fromashes.lamp.Lamps;
import dev.trashpanda.fromashes.plants.Plants;
import dev.trashpanda.fromashes.thirst.Drinking;
import dev.trashpanda.fromashes.tools.ToolItems;
import net.fabricmc.fabric.api.gametest.v1.GameTest;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.util.ProblemReporter;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.crafting.CraftingInput;
import net.minecraft.world.item.crafting.RecipeType;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.storage.TagValueInput;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.Vec3;

import java.util.List;

public class LampTests {
	private static final BlockPos LAMP = new BlockPos(3, 1, 3);

	@GameTest
	public void aLampTakesFatAndFire(final GameTestHelper helper) {
		ServerPlayer player = player(helper);
		place(helper, player, new ItemStack(Lamps.LAMP_ITEM));
		use(helper, player, new ItemStack(Fires.LIT_TORCH));
		state(helper, false, 0);
		use(helper, player, new ItemStack(Butchering.FAT, 3));
		helper.assertTrue(player.getMainHandItem().getCount() == 2, "the fat was not used");
		use(helper, player, new ItemStack(Items.HONEYCOMB, 2));
		use(helper, player, player.getMainHandItem());
		use(helper, player, new ItemStack(Butchering.FAT));
		state(helper, false, 3);
		helper.assertTrue(player.getMainHandItem().is(Butchering.FAT), "a full lamp takes more");
		use(helper, player, new ItemStack(Fires.LIT_TORCH));
		state(helper, true, 3);
		int light = helper.getBlockState(LAMP).getLightEmission();
		int torch = Fires.STANDING_TORCH.defaultBlockState().setValue(LampBlock.LIT, true).getLightEmission();
		helper.assertTrue(light > 0 && light < torch, "it gives " + light + ", a torch " + torch);
		use(helper, player, new ItemStack(Fires.TORCH));
		helper.assertTrue(player.getMainHandItem().is(Fires.LIT_TORCH), "a torch does not catch fire from it");
		helper.succeed();
	}

	@GameTest
	public void oilLeavesItsBowl(final GameTestHelper helper) {
		ServerPlayer player = player(helper);
		place(helper, player, new ItemStack(Lamps.LAMP_ITEM));
		use(helper, player, new ItemStack(Plants.OLIVE_OIL));
		state(helper, false, 1);
		helper.assertTrue(player.getInventory().contains(new ItemStack(Items.BOWL)), "the bowl is gone");
		helper.succeed();
	}

	@GameTest
	public void fireToolsWorkOnALamp(final GameTestHelper helper) {
		ServerPlayer player = player(helper);
		player.getInventory().setItem(20, new ItemStack(Harvesting.PLANT_FIBRE));
		place(helper, player, new ItemStack(Lamps.LAMP_ITEM));
		use(helper, player, new ItemStack(Fires.HAND_DRILL));
		helper.assertTrue(!player.isUsingItem(), "drilling at an empty lamp");
		use(helper, player, new ItemStack(Butchering.FAT));
		use(helper, player, new ItemStack(Fires.HAND_DRILL));
		helper.assertTrue(player.isUsingItem(), "the drill does nothing");
		helper.succeed();
	}

	@GameTest(maxTicks = 100)
	public void anEmptyLampIsFilledAgain(final GameTestHelper helper) {
		ServerPlayer player = player(helper);
		place(helper, player, holding(30));
		use(helper, player, new ItemStack(Fires.LIT_TORCH));
		state(helper, true, 1);
		helper.startSequence()
			.thenWaitUntil(() -> state(helper, false, 0))
			.thenExecute(() -> {
				use(helper, player, new ItemStack(Butchering.FAT));
				use(helper, player, new ItemStack(Fires.LIT_TORCH));
				state(helper, true, 1);
			})
			.thenSucceed();
	}

	/** A night that is slept through, or a day away from home. */
	@GameTest(maxTicks = 60)
	public void aLampBurnsByTheClock(final GameTestHelper helper) {
		ServerPlayer player = player(helper);
		place(helper, player, holding(2 * LampBlockEntity.LUMP));
		use(helper, player, new ItemStack(Fires.LIT_TORCH));
		var registries = helper.getLevel().registryAccess();
		CompoundTag tag = lamp(helper).saveCustomOnly(registries);
		tag.putLong("clock", helper.getLevel().getOverworldClockTime() - LampBlockEntity.LUMP - 6_000);
		lamp(helper).loadCustomOnly(TagValueInput.create(ProblemReporter.DISCARDING, registries, tag));
		helper.runAfterDelay(25, () -> {
			state(helper, true, 1);
			int left = left(helper);
			helper.assertTrue(left > LampBlockEntity.LUMP - 6_100 && left <= LampBlockEntity.LUMP - 6_000, "left: " + left);
			helper.succeed();
		});
	}

	@GameTest(maxTicks = 60)
	public void firesThatDoNotBurnOutNeedNoMoreFat(final GameTestHelper helper) {
		ServerPlayer player = player(helper);
		place(helper, player, holding(10));
		helper.onEachTick(() -> {
			if ((helper.getLevel().getGameTime() + helper.absolutePos(LAMP).asLong()) % 20 != 0) {
				return;
			}

			boolean burnOut = AshesConfig.get().firesBurnOut;
			try {
				AshesConfig.get().firesBurnOut = false;
				tick(helper);
				state(helper, true, 1);
				helper.assertTrue(left(helper) == 10, "it burnt " + (10 - left(helper)));
				AshesConfig.get().firesBurnOut = true;
				tick(helper);
				state(helper, false, 0);
			} finally {
				AshesConfig.get().firesBurnOut = burnOut;
			}

			helper.succeed();
		});
	}

	@GameTest
	public void aLampKeepsItsFatWhenItIsMoved(final GameTestHelper helper) {
		ServerPlayer player = player(helper);
		place(helper, player, holding(30_000));
		state(helper, false, 2);
		use(helper, player, new ItemStack(Fires.LIT_TORCH));
		use(helper, player, ItemStack.EMPTY);
		state(helper, true, 2);
		TestPlayers.sneak(player);
		use(helper, player, ItemStack.EMPTY);
		state(helper, false, 2);
		List<ItemStack> drops = Block.getDrops(helper.getBlockState(LAMP), helper.getLevel(), helper.absolutePos(LAMP), lamp(helper), null, ItemStack.EMPTY);
		helper.assertTrue(drops.size() == 1 && drops.getFirst().getOrDefault(Lamps.LEFT, 0) == 30_000, "drops " + drops);
		helper.succeed();
	}

	@GameTest
	public void waxHasAPlaceAndCandlesDoNot(final GameTestHelper helper) {
		helper.assertTrue(craft(helper, 1, 2, new ItemStack(Items.STRING), new ItemStack(Items.HONEYCOMB)).isEmpty(), "a candle");
		helper.assertTrue(craft(helper, 2, 1, new ItemStack(Items.BOWL), new ItemStack(Harvesting.PLANT_FIBRE)).is(Lamps.LAMP_ITEM), "no lamp");
		ItemStack awl = new ItemStack(ToolItems.BONE_AWL);
		for (Item grease : List.of(Butchering.FAT, Items.HONEYCOMB)) {
			ItemStack skin = craft(helper, 5, 1, new ItemStack(Items.LEATHER), new ItemStack(Items.LEATHER), new ItemStack(Items.STRING), new ItemStack(grease), awl);
			helper.assertTrue(skin.is(Drinking.WATERSKIN), "no waterskin with " + grease);
		}

		helper.succeed();
	}

	private static ItemStack craft(final GameTestHelper helper, final int width, final int height, final ItemStack... parts) {
		CraftingInput input = CraftingInput.of(width, height, List.of(parts));
		return helper.getLevel().recipeAccess().getRecipeFor(RecipeType.CRAFTING, input, helper.getLevel()).map(recipe -> recipe.value().assemble(input)).orElse(ItemStack.EMPTY);
	}

	private static ItemStack holding(final int left) {
		ItemStack lamp = new ItemStack(Lamps.LAMP_ITEM);
		lamp.set(Lamps.LEFT, left);
		return lamp;
	}

	private static LampBlockEntity lamp(final GameTestHelper helper) {
		return helper.getBlockEntity(LAMP, LampBlockEntity.class);
	}

	private static int left(final GameTestHelper helper) {
		return lamp(helper).collectComponents().getOrDefault(Lamps.LEFT, 0);
	}

	/** One round of a burning lamp, whether it is lit or not. */
	private static void tick(final GameTestHelper helper) {
		BlockState lit = helper.getBlockState(LAMP).setValue(LampBlock.LIT, true);
		Lamps.LAMP.getTicker(helper.getLevel(), lit, Lamps.LAMP_ENTITY).tick(helper.getLevel(), helper.absolutePos(LAMP), lit, lamp(helper));
	}

	private static void state(final GameTestHelper helper, final boolean lit, final int fat) {
		helper.assertBlockProperty(LAMP, LampBlock.LIT, lit);
		helper.assertBlockProperty(LAMP, LampBlock.FAT, fat);
	}

	private static void place(final GameTestHelper helper, final ServerPlayer player, final ItemStack lamp) {
		helper.setBlock(LAMP.below(), Blocks.STONE);
		player.setItemInHand(InteractionHand.MAIN_HAND, lamp);
		click(helper, player, LAMP.below());
		helper.assertBlockPresent(Lamps.LAMP, LAMP);
	}

	private static void use(final GameTestHelper helper, final ServerPlayer player, final ItemStack held) {
		player.setItemInHand(InteractionHand.MAIN_HAND, held);
		click(helper, player, LAMP);
	}

	private static void click(final GameTestHelper helper, final ServerPlayer player, final BlockPos pos) {
		BlockPos target = helper.absolutePos(pos);
		player.gameMode.useItemOn(player, helper.getLevel(), player.getMainHandItem(), InteractionHand.MAIN_HAND,
			new BlockHitResult(Vec3.atCenterOf(target).add(0.0, 0.5, 0.0), Direction.UP, target, false));
	}

	private static ServerPlayer player(final GameTestHelper helper) {
		helper.setBlock(new BlockPos(1, 0, 3), Blocks.STONE);
		return TestPlayers.survival(helper, new BlockPos(1, 1, 3));
	}
}
