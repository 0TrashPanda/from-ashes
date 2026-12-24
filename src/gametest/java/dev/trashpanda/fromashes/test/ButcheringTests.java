package dev.trashpanda.fromashes.test;

import dev.trashpanda.fromashes.butchering.Butchering;
import dev.trashpanda.fromashes.food.Spoiling;
import dev.trashpanda.fromashes.tools.ToolItems;
import net.fabricmc.fabric.api.event.player.UseEntityCallback;
import net.fabricmc.fabric.api.gametest.v1.GameTest;
import net.minecraft.core.BlockPos;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.util.ProblemReporter;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.entity.EntitySpawnReason;
import net.minecraft.world.entity.EntityTypes;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.entity.animal.sheep.Sheep;
import net.minecraft.world.item.DyeColor;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.storage.TagValueInput;
import net.minecraft.world.level.storage.TagValueOutput;
import net.minecraft.world.phys.Vec3;

public class ButcheringTests {
	@GameTest(maxTicks = 500)
	public void aCowIsCutUpWithAKnife(final GameTestHelper helper) {
		ServerPlayer player = field(helper, new BlockPos(1, 1, 1));
		Mob cow = helper.spawnWithNoFreeWill(EntityTypes.COW, new BlockPos(3, 1, 3));
		cow.kill(helper.getLevel());
		helper.assertTrue(Butchering.isCarcass(cow), "it just dies");
		helper.startSequence()
			.thenIdle(40)
			.thenExecute(() -> {
				helper.assertTrue(!cow.isRemoved(), "it vanished");
				helper.assertItemEntityNotPresent(Items.BEEF);
				use(player, cow);
				player.setItemInHand(InteractionHand.MAIN_HAND, new ItemStack(ToolItems.KNIFE));
			})
			.thenExecuteFor(320, () -> {
				if (!cow.isRemoved()) {
					use(player, cow);
				}
			})
			.thenExecute(() -> {
				helper.assertTrue(cow.isRemoved(), "something is left");
				var inventory = player.getInventory();
				helper.assertTrue(inventory.countItem(Butchering.RAW_HIDE) == 3 && inventory.countItem(Items.BEEF) == 6 && inventory.countItem(Butchering.TENDON) == 3
					&& inventory.countItem(Butchering.FAT) == 3 && inventory.countItem(Items.BONE) == 5, "parts are missing");
				helper.assertTrue(player.getMainHandItem().getDamageValue() > 0, "the knife does not wear");
			})
			.thenSucceed();
	}

	@GameTest(maxTicks = 100)
	public void aCarcassIsDraggedAlong(final GameTestHelper helper) {
		ServerPlayer player = field(helper, new BlockPos(2, 1, 1));
		Mob pig = helper.spawnWithNoFreeWill(EntityTypes.PIG, new BlockPos(1, 1, 1));
		pig.kill(helper.getLevel());
		double speed = player.getAttributeValue(Attributes.MOVEMENT_SPEED);
		player.setShiftKeyDown(true);
		use(player, pig);
		helper.assertTrue(player.getAttributeValue(Attributes.MOVEMENT_SPEED) < 0.7 * speed, "it weighs nothing");
		player.snapTo(helper.absoluteVec(new Vec3(5.5, 1.0, 1.5)));
		helper.startSequence().thenIdle(30).thenExecute(() -> {
			helper.assertTrue(pig.distanceTo(player) < 2.0, "it stays behind at " + pig.distanceTo(player));
			use(player, pig);
			helper.assertTrue(player.getAttributeValue(Attributes.MOVEMENT_SPEED) == speed, "still slow");
		}).thenSucceed();
	}

	@GameTest
	public void aCarcassSurvivesSavingAndLoading(final GameTestHelper helper) {
		field(helper, new BlockPos(1, 1, 1));
		Mob sheep = helper.spawnWithNoFreeWill(EntityTypes.SHEEP, new BlockPos(3, 1, 3));
		sheep.kill(helper.getLevel());
		Butchering.eatFrom(sheep);
		TagValueOutput saved = TagValueOutput.createWithContext(ProblemReporter.DISCARDING, helper.getLevel().registryAccess());
		sheep.saveWithoutId(saved);
		Mob loaded = EntityTypes.SHEEP.create(helper.getLevel(), EntitySpawnReason.LOAD);
		loaded.load(TagValueInput.create(ProblemReporter.DISCARDING, helper.getLevel().registryAccess(), saved.buildResult()));
		helper.assertTrue(Butchering.isCarcass(loaded) && loaded.isDeadOrDying(), "it came back to life");
		ItemStack second = Butchering.eatFrom(loaded);
		helper.assertTrue(second.is(Items.MUTTON) && second.getCount() == 1 && second.has(Spoiling.FRESHNESS), "eaten meat is back, or has no date");
		sheep.discard();
		helper.succeed();
	}

	@GameTest(maxTicks = 200)
	public void aDeadSheepGivesItsWoolOnce(final GameTestHelper helper) {
		ServerPlayer player = field(helper, new BlockPos(1, 1, 1));
		player.setItemInHand(InteractionHand.MAIN_HAND, new ItemStack(ToolItems.KNIFE));
		Sheep woolly = sheep(helper, new BlockPos(3, 1, 3), false);
		Sheep shorn = sheep(helper, new BlockPos(1, 1, 3), true);
		helper.startSequence()
			.thenExecuteFor(36, () -> use(player, woolly))
			.thenExecute(() -> helper.assertTrue(player.getInventory().countItem(Items.WOOL.black()) == 2 && !woolly.isRemoved(), "no black wool"))
			.thenExecuteFor(36, () -> use(player, shorn))
			.thenExecute(() -> helper.assertTrue(player.getInventory().countItem(Items.WOOL.black()) == 2 && player.getInventory().countItem(Butchering.RAW_HIDE) == 1,
				"a shorn sheep still has wool"))
			.thenSucceed();
	}

	private static Sheep sheep(final GameTestHelper helper, final BlockPos pos, final boolean shorn) {
		Sheep sheep = helper.spawnWithNoFreeWill(EntityTypes.SHEEP, pos);
		sheep.setColor(DyeColor.BLACK);
		sheep.setSheared(shorn);
		sheep.kill(helper.getLevel());
		return sheep;
	}

	private static void use(final ServerPlayer player, final Mob mob) {
		UseEntityCallback.EVENT.invoker().interact(player, player.level(), InteractionHand.MAIN_HAND, mob, null);
	}

	private static ServerPlayer field(final GameTestHelper helper, final BlockPos feet) {
		BlockPos.betweenClosed(0, 0, 0, 7, 0, 7).forEach(pos -> helper.setBlock(pos, Blocks.GRASS_BLOCK));
		return TestPlayers.survival(helper, feet);
	}
}
