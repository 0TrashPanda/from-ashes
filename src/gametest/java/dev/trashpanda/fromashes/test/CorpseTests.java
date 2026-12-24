package dev.trashpanda.fromashes.test;

import dev.trashpanda.fromashes.corpse.Corpses;
import dev.trashpanda.fromashes.thirst.Thirst;
import net.fabricmc.fabric.api.event.player.UseEntityCallback;
import net.fabricmc.fabric.api.gametest.v1.GameTest;
import net.minecraft.core.BlockPos;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.util.ProblemReporter;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntitySpawnReason;
import net.minecraft.world.entity.EntityTypes;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.entity.decoration.Mannequin;
import net.minecraft.world.inventory.ContainerInput;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.storage.TagValueInput;
import net.minecraft.world.level.storage.TagValueOutput;

import java.util.List;

public class CorpseTests {
	private static final BlockPos SPOT = new BlockPos(4, 1, 4);

	@GameTest(maxTicks = 60)
	public void aBodyKeepsEverythingAndGivesItBack(final GameTestHelper helper) {
		ServerPlayer player = equipped(helper);
		player.giveExperienceLevels(5);
		player.inventoryMenu.setCarried(new ItemStack(Items.CLAY_BALL, 3));
		player.inventoryMenu.getSlot(1).set(new ItemStack(Items.FLINT, 2));
		player.kill(helper.getLevel());

		Mannequin body = body(helper);
		helper.assertTrue(player.getInventory().isEmpty(), "the dead still carry things");
		helper.assertTrue(dropped(helper) == 0, "things fell on the ground");
		helper.assertTrue(Corpses.belongings(body).countItem(Items.CLAY_BALL) == 3 && Corpses.belongings(body).countItem(Items.FLINT) == 2, "hand or grid is lost");
		helper.assertTrue(body.getItemBySlot(EquipmentSlot.CHEST).is(Items.LEATHER_CHESTPLATE), "the body is undressed");

		ServerPlayer friend = TestPlayers.survival(helper, SPOT.east());
		friend.getInventory().setItem(3, new ItemStack(Items.DIRT));
		friend.setShiftKeyDown(true);
		use(friend, body);
		helper.assertTrue(friend.getInventory().getItem(7).is(Items.BREAD) && friend.getInventory().getItem(7).getCount() == 5, "bread is not in its old slot");
		helper.assertTrue(friend.getItemBySlot(EquipmentSlot.CHEST).is(Items.LEATHER_CHESTPLATE), "clothes are not put on");
		helper.assertTrue(friend.getInventory().getItem(3).is(Items.DIRT) && friend.getInventory().countItem(Items.STICK) == 12, "sticks are lost");
		helper.assertTrue(friend.totalExperience > 0, "no experience");
		helper.assertTrue(body.isRemoved(), "the empty body stays");
		helper.succeed();
	}

	@GameTest(maxTicks = 60)
	public void aBodyCanBeSearchedButNotFilled(final GameTestHelper helper) {
		equipped(helper).kill(helper.getLevel());
		Mannequin body = body(helper);
		ServerPlayer friend = TestPlayers.survival(helper, SPOT.east());
		friend.getInventory().setItem(0, new ItemStack(Items.DIRT, 9));
		use(friend, body);
		var menu = friend.containerMenu;
		helper.assertTrue(menu != friend.inventoryMenu, "nothing opens");
		// The first slot of the hotbar comes after the 45 of the body and the 27 of the pack.
		menu.clicked(72, 0, ContainerInput.QUICK_MOVE, friend);
		menu.clicked(72, 0, ContainerInput.PICKUP, friend);
		menu.clicked(20, 0, ContainerInput.PICKUP, friend);
		helper.assertTrue(Corpses.belongings(body).countItem(Items.DIRT) == 0, "dirt went into the body");
		menu.clicked(72, 0, ContainerInput.PICKUP, friend);
		menu.clicked(7, 0, ContainerInput.QUICK_MOVE, friend);
		helper.assertTrue(friend.getInventory().countItem(Items.BREAD) == 5, "the bread stays");
		friend.closeContainer();
		helper.assertTrue(!body.isRemoved(), "a body with things in it is gone");
		helper.assertTrue(!body.hurtServer(helper.getLevel(), body.damageSources().lava(), 100.0F), "lava hurts it");
		body.discard();
		helper.succeed();
	}

	@GameTest(maxTicks = 100)
	public void aBodyFallsButFloatsOnWater(final GameTestHelper helper) {
		for (BlockPos pos : BlockPos.betweenClosed(1, 1, 1, 6, 2, 6)) {
			boolean edge = pos.getX() == 1 || pos.getX() == 6 || pos.getZ() == 1 || pos.getZ() == 6;
			helper.setBlock(pos, edge ? Blocks.STONE : Blocks.WATER);
		}

		ServerPlayer player = equipped(helper);
		player.snapTo(helper.absoluteVec(new net.minecraft.world.phys.Vec3(3.5, 5.0, 3.5)));
		player.kill(helper.getLevel());
		Mannequin body = body(helper);
		double top = helper.absolutePos(new BlockPos(0, 3, 0)).getY();
		helper.startSequence()
			.thenIdle(60)
			.thenExecute(() -> {
				helper.assertTrue(body.getY() < top && body.getY() > top - 0.7, "it is " + (body.getY() - top) + " from the surface");
				body.discard();
			})
			.thenSucceed();
	}

	@GameTest(maxTicks = 60)
	public void youWakeUpWeak(final GameTestHelper helper) {
		ServerPlayer player = equipped(helper);
		player.kill(helper.getLevel());
		body(helper).discard();
		var players = helper.getLevel().getServer().getPlayerList();
		ServerPlayer first = players.respawn(player, false, Entity.RemovalReason.KILLED);
		helper.assertTrue(first.getHealth() == 12.0F && first.getFoodData().getFoodLevel() == 10 && Thirst.of(first) == 10.0F, "first time: " + first.getHealth() + ", " + first.getFoodData().getFoodLevel() + ", " + Thirst.of(first));
		TestPlayers.loaded(first);
		first.kill(first.level());
		ServerPlayer second = players.respawn(first, false, Entity.RemovalReason.KILLED);
		helper.assertTrue(second.getHealth() == 9.0F && second.getFoodData().getFoodLevel() == 8, "second time: " + second.getHealth());
		helper.succeed();
	}

	@GameTest
	public void aBodySurvivesSavingAndLoading(final GameTestHelper helper) {
		equipped(helper).kill(helper.getLevel());
		Mannequin body = body(helper);
		TagValueOutput saved = TagValueOutput.createWithContext(ProblemReporter.DISCARDING, helper.getLevel().registryAccess());
		body.saveWithoutId(saved);
		Mannequin loaded = EntityTypes.MANNEQUIN.create(helper.getLevel(), EntitySpawnReason.LOAD);
		loaded.load(TagValueInput.create(ProblemReporter.DISCARDING, helper.getLevel().registryAccess(), saved.buildResult()));
		helper.assertTrue(Corpses.isBody(loaded) && loaded.isInvulnerable(), "it is an ordinary mannequin now");
		helper.assertTrue(Corpses.belongings(loaded).getItem(7).getCount() == 5 && Corpses.belongings(loaded).countItem(Items.LEATHER_CHESTPLATE) == 1, "things are lost");
		helper.assertTrue(loaded.getBoundingBox().getCenter().distanceTo(body.getBoundingBox().getCenter()) < 0.01, "it lies differently");
		body.discard();
		helper.succeed();
	}

	private static ServerPlayer equipped(final GameTestHelper helper) {
		helper.setBlock(SPOT.below(), Blocks.STONE);
		ServerPlayer player = TestPlayers.survival(helper, SPOT);
		player.getInventory().setItem(3, new ItemStack(Items.STICK, 12));
		player.getInventory().setItem(7, new ItemStack(Items.BREAD, 5));
		player.setItemSlot(EquipmentSlot.CHEST, new ItemStack(Items.LEATHER_CHESTPLATE));
		return player;
	}

	private static Mannequin body(final GameTestHelper helper) {
		List<Mannequin> bodies = helper.getLevel().getEntities(EntityTypes.MANNEQUIN, helper.getBounds().inflate(1.0), Corpses::isBody);
		helper.assertTrue(bodies.size() == 1, bodies.size() + " bodies");
		return bodies.getFirst();
	}

	private static int dropped(final GameTestHelper helper) {
		return helper.getLevel().getEntities(EntityTypes.ITEM, helper.getBounds().inflate(1.0), item -> true).size();
	}

	private static void use(final ServerPlayer player, final Mannequin body) {
		UseEntityCallback.EVENT.invoker().interact(player, player.level(), InteractionHand.MAIN_HAND, body, null);
	}
}
