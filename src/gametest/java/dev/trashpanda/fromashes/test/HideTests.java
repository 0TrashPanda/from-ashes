package dev.trashpanda.fromashes.test;

import dev.trashpanda.fromashes.butchering.Butchering;
import dev.trashpanda.fromashes.fire.Fires;
import dev.trashpanda.fromashes.hides.FrameBlock;
import dev.trashpanda.fromashes.hides.HideBlockEntity;
import dev.trashpanda.fromashes.harvest.Harvesting;
import dev.trashpanda.fromashes.hides.HideStage;
import dev.trashpanda.fromashes.hides.Hides;
import dev.trashpanda.fromashes.thirst.Drinking;
import dev.trashpanda.fromashes.thirst.Thirst;
import dev.trashpanda.fromashes.thirst.WaterQuality;
import dev.trashpanda.fromashes.tools.ToolItems;
import net.fabricmc.fabric.api.gametest.v1.GameTest;
import net.minecraft.core.BlockPos;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.gametest.framework.GameTestSequence;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.util.ProblemReporter;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.SimpleContainer;
import net.minecraft.world.entity.SlotAccess;
import net.minecraft.world.inventory.ClickAction;
import net.minecraft.world.inventory.Slot;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.storage.TagValueInput;

public class HideTests {
	private static final BlockPos FRAME = new BlockPos(2, 1, 2);

	@GameTest(maxTicks = 400)
	public void aHideBecomesAPelt(final GameTestHelper helper) {
		ServerPlayer player = start(helper);
		scrape(helper, player, helper.startSequence())
			.thenExecute(() -> {
				stage(helper, HideStage.FLESHED);
				use(helper, player, Butchering.FAT);
				stage(helper, HideStage.DRYING_FUR);
				helper.assertTrue(player.getMainHandItem().isEmpty(), "the fat is still there");
				almostDry(helper);
			})
			.thenIdle(45)
			.thenExecute(() -> takeDown(helper, player, HideStage.PELT, Hides.PELT))
			.thenSucceed();
	}

	@GameTest(maxTicks = 500)
	public void scrapedTwiceItBecomesLeather(final GameTestHelper helper) {
		ServerPlayer player = start(helper);
		scrape(helper, player, scrape(helper, player, helper.startSequence()).thenIdle(30))
			.thenExecute(() -> {
				stage(helper, HideStage.BARE);
				use(helper, player, Butchering.FAT);
				almostDry(helper);
			})
			.thenIdle(45)
			.thenExecute(() -> takeDown(helper, player, HideStage.LEATHER, Items.LEATHER))
			.thenSucceed();
	}

	@GameTest(maxTicks = 100)
	public void ashLoosensTheHair(final GameTestHelper helper) {
		ServerPlayer player = start(helper);
		helper.setBlock(FRAME, Hides.FRAME.defaultBlockState().setValue(FrameBlock.STAGE, HideStage.FLESHED));
		helper.startSequence()
			.thenExecute(() -> {
				use(helper, player, Fires.WOOD_ASH);
				helper.assertTrue(player.getMainHandItem().isEmpty(), "the ash was not used");
				stage(helper, HideStage.LOOSENED);
				player.setItemInHand(InteractionHand.MAIN_HAND, new ItemStack(ToolItems.KNIFE));
			})
			// Far less than scraping takes without it.
			.thenExecuteFor(45, () -> helper.useBlock(FRAME, player))
			.thenExecute(() -> stage(helper, HideStage.BARE))
			.thenSucceed();
	}

	/** Bark, acorns and hulls do what fat does, but only for leather. */
	@GameTest
	public void tanninMakesLeather(final GameTestHelper helper) {
		ServerPlayer player = start(helper);
		helper.setBlock(FRAME, Hides.FRAME.defaultBlockState().setValue(FrameBlock.STAGE, HideStage.FLESHED));
		player.setItemInHand(InteractionHand.MAIN_HAND, new ItemStack(Harvesting.BARK, 5));
		helper.useBlock(FRAME, player);
		stage(helper, HideStage.FLESHED);
		helper.setBlock(FRAME, Hides.FRAME.defaultBlockState().setValue(FrameBlock.STAGE, HideStage.BARE));
		helper.useBlock(FRAME, player);
		stage(helper, HideStage.DRYING_BARE);
		helper.assertTrue(player.getMainHandItem().getCount() == 2, "it takes three pieces");
		helper.setBlock(FRAME, Hides.FRAME.defaultBlockState().setValue(FrameBlock.STAGE, HideStage.BARE));
		helper.useBlock(FRAME, player);
		stage(helper, HideStage.BARE);
		helper.succeed();
	}

	@GameTest
	public void aBrokenFrameGivesTheHideBack(final GameTestHelper helper) {
		start(helper);
		helper.getLevel().destroyBlock(helper.absolutePos(FRAME), true);
		helper.succeedWhen(() -> {
			helper.assertItemEntityPresent(Butchering.RAW_HIDE);
			helper.assertItemEntityPresent(Hides.FRAME_ITEM);
		});
	}

	@GameTest
	public void aWaterskinHoldsFourBowls(final GameTestHelper helper) {
		ServerPlayer player = TestPlayers.survival(helper, new BlockPos(1, 1, 1));
		ItemStack skin = new ItemStack(Drinking.WATERSKIN);
		Slot slot = new Slot(new SimpleContainer(1), 0, 0, 0, Slot.Section.CONTAINER);
		ItemStack[] cursor = new ItemStack[1];
		SlotAccess access = SlotAccess.of(() -> cursor[0], stack -> cursor[0] = stack);
		for (WaterQuality quality : new WaterQuality[]{WaterQuality.CLEAN, WaterQuality.STILL, WaterQuality.CLEAN, WaterQuality.CLEAN}) {
			cursor[0] = Drinking.bowlOf(quality);
			helper.assertTrue(skin.overrideOtherStackedOnMe(cursor[0], slot, ClickAction.PRIMARY, player, access) && cursor[0].is(Items.BOWL), "not poured");
		}

		helper.assertTrue(skin.get(Drinking.WATER) == WaterQuality.STILL, "one bad bowl should spoil it");
		cursor[0] = Drinking.bowlOf(WaterQuality.CLEAN);
		helper.assertTrue(!skin.overrideOtherStackedOnMe(cursor[0], slot, ClickAction.PRIMARY, player, access), "a fifth bowl fits");
		cursor[0] = new ItemStack(Items.BOWL);
		helper.assertTrue(skin.overrideOtherStackedOnMe(cursor[0], slot, ClickAction.SECONDARY, player, access) && cursor[0].is(Drinking.WATER_BOWL), "nothing drawn");
		player.doTick();
		Thirst.set(player, 5.0F);
		for (int left = 3; left > 0; left--) {
			helper.assertTrue(skin.has(Drinking.WATER), "empty too early");
			skin = skin.finishUsingItem(helper.getLevel(), player);
		}

		helper.assertTrue(skin.is(Drinking.WATERSKIN) && !skin.has(Drinking.WATER), "should be empty now");
		helper.assertTrue(Thirst.of(player) > 19.0F, "still thirsty");
		helper.succeed();
	}

	private static ServerPlayer start(final GameTestHelper helper) {
		helper.setBlock(FRAME, Hides.FRAME);
		ServerPlayer player = TestPlayers.survival(helper, new BlockPos(1, 1, 1));
		use(helper, player, Butchering.RAW_HIDE);
		stage(helper, HideStage.RAW);
		return player;
	}

	private static GameTestSequence scrape(final GameTestHelper helper, final ServerPlayer player, final GameTestSequence sequence) {
		return sequence.thenExecute(() -> player.setItemInHand(InteractionHand.MAIN_HAND, new ItemStack(ToolItems.KNIFE)))
			// Holding on a little too long must not start the next step.
			.thenExecuteFor(118, () -> helper.useBlock(FRAME, player))
			.thenExecute(() -> helper.assertTrue(player.getMainHandItem().getDamageValue() == 1, "the knife does not wear"));
	}

	private static void takeDown(final GameTestHelper helper, final ServerPlayer player, final HideStage stage, final Item result) {
		stage(helper, stage);
		helper.useBlock(FRAME, player);
		helper.assertTrue(player.getInventory().countItem(result) == 1, "nothing in hand");
		stage(helper, HideStage.EMPTY);
	}

	private static void use(final GameTestHelper helper, final ServerPlayer player, final Item item) {
		player.setItemInHand(InteractionHand.MAIN_HAND, new ItemStack(item));
		helper.useBlock(FRAME, player);
	}

	private static void almostDry(final GameTestHelper helper) {
		HideBlockEntity hide = helper.getBlockEntity(FRAME, HideBlockEntity.class);
		var registries = helper.getLevel().registryAccess();
		CompoundTag tag = hide.saveCustomOnly(registries);
		tag.putFloat("dried", 9_599.0F);
		hide.loadCustomOnly(TagValueInput.create(ProblemReporter.DISCARDING, registries, tag));
	}

	private static void stage(final GameTestHelper helper, final HideStage stage) {
		helper.assertBlockProperty(FRAME, FrameBlock.STAGE, stage);
	}
}
