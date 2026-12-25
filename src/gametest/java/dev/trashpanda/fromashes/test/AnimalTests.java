package dev.trashpanda.fromashes.test;

import dev.trashpanda.fromashes.animals.Animals;
import dev.trashpanda.fromashes.corpse.Corpses;
import dev.trashpanda.fromashes.material.Materials;
import dev.trashpanda.fromashes.tools.ToolItems;
import net.fabricmc.fabric.api.event.player.UseEntityCallback;
import net.fabricmc.fabric.api.gametest.v1.GameTest;
import net.minecraft.core.BlockPos;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.EntityTypes;
import net.minecraft.world.entity.animal.Animal;
import net.minecraft.world.entity.animal.sheep.Sheep;
import net.minecraft.world.entity.decoration.Mannequin;
import net.minecraft.world.item.DyeColor;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.phys.Vec3;

public class AnimalTests {
	@GameTest(maxTicks = 100)
	public void sheepRunFromPeopleAndWarnEachOther(final GameTestHelper helper) {
		ServerPlayer player = field(helper, new BlockPos(1, 1, 1));
		Animal sheep = spawn(helper, EntityTypes.SHEEP, new BlockPos(3, 1, 3));
		Vec3 start = sheep.position();
		helper.assertTrue(sheep.getMaxHealth() == 14.0F && sheep.getHealth() == 14.0F, "it is not tougher");
		helper.succeedWhen(() -> {
			helper.assertTrue(sheep.position().distanceTo(start) > 1.5, "it stays");
			helper.assertTrue(sheep.distanceTo(player) > start.distanceTo(player.position()), "it runs the wrong way");
		});
	}

	@GameTest(maxTicks = 120)
	public void fedAnimalsStay(final GameTestHelper helper) {
		ServerPlayer player = field(helper, new BlockPos(1, 1, 1));
		Animal cow = spawn(helper, EntityTypes.COW, new BlockPos(3, 1, 3));
		player.setItemInHand(InteractionHand.MAIN_HAND, new ItemStack(Items.WHEAT, 2));
		cow.mobInteract(player, InteractionHand.MAIN_HAND);
		player.setItemInHand(InteractionHand.MAIN_HAND, ItemStack.EMPTY);
		helper.assertTrue(Animals.trusts(cow), "it does not trust anyone");
		helper.startSequence().thenIdle(80).thenExecute(() -> {
			helper.assertTrue(cow.getNavigation().isDone() || cow.getDeltaMovement().horizontalDistance() < 0.12, "it runs");
			cow.hurtServer(helper.getLevel(), cow.damageSources().playerAttack(player), 1.0F);
			helper.assertTrue(!Animals.trusts(cow), "it forgives everything");
		}).thenSucceed();
	}

	@GameTest
	public void woolIsCutOffASheepThatTrustsYou(final GameTestHelper helper) {
		ServerPlayer player = field(helper, new BlockPos(1, 1, 1));
		Sheep sheep = helper.spawnWithNoFreeWill(EntityTypes.SHEEP, new BlockPos(2, 1, 2));
		sheep.setColor(DyeColor.BROWN);
		ItemStack knife = new ItemStack(ToolItems.KNIFE);
		player.setItemInHand(InteractionHand.MAIN_HAND, knife);
		cut(player, sheep);
		helper.assertTrue(!sheep.isSheared() && knife.getDamageValue() == 0, "a wild sheep holds still");
		Animals.befriend(sheep);
		cut(player, sheep);
		helper.assertTrue(sheep.isSheared() && knife.getDamageValue() == 1, "the wool stays on");
		helper.assertItemEntityPresent(Items.WOOL.brown());
		cut(player, sheep);
		helper.assertTrue(knife.getDamageValue() == 1, "it is cut twice");
		sheep.ate();
		player.setItemInHand(InteractionHand.MAIN_HAND, ToolItems.SHARD.of(helper.getLevel().registryAccess().lookupOrThrow(Materials.REGISTRY).getOrThrow(Materials.key("flint")), 1));
		cut(player, sheep);
		helper.assertTrue(sheep.isSheared(), "it does not grow back, or a shard is not sharp");
		helper.succeed();
	}

	@GameTest
	public void aLivingSheepIsNotDyed(final GameTestHelper helper) {
		ServerPlayer player = field(helper, new BlockPos(1, 1, 1));
		Sheep sheep = helper.spawnWithNoFreeWill(EntityTypes.SHEEP, new BlockPos(2, 1, 2));
		sheep.setColor(DyeColor.BROWN);
		Animals.befriend(sheep);
		for (DyeColor color : DyeColor.values()) {
			ItemStack dye = new ItemStack(Items.DYE.pick(color), 2);
			player.setItemInHand(InteractionHand.MAIN_HAND, dye);
			sheep.mobInteract(player, InteractionHand.MAIN_HAND);
			helper.assertTrue(sheep.getColor() == DyeColor.BROWN && dye.getCount() == 2, "it became " + sheep.getColor());
		}

		Sheep lamb = (Sheep)sheep.getBreedOffspring(helper.getLevel(), sheep);
		helper.assertTrue(lamb != null && lamb.getColor() == DyeColor.BROWN, "a lamb does not take after its parents");
		helper.succeed();
	}

	@GameTest(maxTicks = 300)
	public void aHurtBoarCharges(final GameTestHelper helper) {
		ServerPlayer player = field(helper, new BlockPos(2, 1, 2));
		Animal pig = spawn(helper, EntityTypes.PIG, new BlockPos(5, 1, 5));
		helper.succeedWhen(() -> {
			// It does not get angry every time.
			if (player.getHealth() == 20.0F && helper.getTick() % 25 == 1) {
				pig.setHealth(20.0F);
				pig.hurtServer(helper.getLevel(), pig.damageSources().playerAttack(player), 1.0F);
			}

			helper.assertTrue(player.getHealth() < 20.0F, "it does not fight back");
		});
	}

	@GameTest(maxTicks = 500)
	public void foxesEatFromBodies(final GameTestHelper helper) {
		ServerPlayer player = field(helper, new BlockPos(3, 1, 3));
		player.getInventory().setItem(0, new ItemStack(Items.COOKED_BEEF, 1));
		player.getInventory().setItem(1, new ItemStack(Items.STICK, 3));
		player.kill(helper.getLevel());
		Mannequin body = helper.getLevel().getEntities(EntityTypes.MANNEQUIN, helper.getBounds().inflate(1.0), Corpses::isBody).getFirst();
		spawn(helper, EntityTypes.FOX, new BlockPos(5, 1, 5));
		helper.succeedWhen(() -> {
			helper.assertTrue(!Corpses.hasFood(body), "the meat is still there");
			helper.assertTrue(Corpses.belongings(body).countItem(Items.STICK) == 3, "it took the sticks");
			body.discard();
		});
	}

	private static void cut(final ServerPlayer player, final Animal animal) {
		UseEntityCallback.EVENT.invoker().interact(player, player.level(), InteractionHand.MAIN_HAND, animal, null);
	}

	private static <T extends Animal> T spawn(final GameTestHelper helper, final EntityType<T> type, final BlockPos pos) {
		return helper.spawn(type, pos);
	}

	private static ServerPlayer field(final GameTestHelper helper, final BlockPos feet) {
		BlockPos.betweenClosed(0, 0, 0, 7, 0, 7).forEach(pos -> helper.setBlock(pos, Blocks.GRASS_BLOCK));
		return TestPlayers.survival(helper, feet);
	}
}
