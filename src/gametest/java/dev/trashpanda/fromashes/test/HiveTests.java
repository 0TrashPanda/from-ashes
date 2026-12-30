package dev.trashpanda.fromashes.test;

import dev.trashpanda.fromashes.core.Conditions;
import dev.trashpanda.fromashes.disease.Diseases;
import dev.trashpanda.fromashes.harvest.Harvesting;
import dev.trashpanda.fromashes.material.Materials;
import dev.trashpanda.fromashes.tools.ToolItems;
import dev.trashpanda.fromashes.tools.ToolParts;
import net.fabricmc.fabric.api.gametest.v1.GameTest;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.entity.EntityTypes;
import net.minecraft.world.entity.animal.bee.Bee;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.block.BeehiveBlock;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.CampfireBlock;
import net.minecraft.world.level.block.entity.BeehiveBlockEntity;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.Vec3;

import java.util.List;

public class HiveTests {
	private static final BlockPos HIVE = new BlockPos(3, 2, 3);

	@GameTest
	public void aKnifeCutsHoneycombAndAngersTheBees(final GameTestHelper helper) {
		ServerPlayer player = start(helper, false);
		ItemStack knife = knife(helper);
		use(helper, player, knife);
		helper.assertItemEntityCountIs(Items.HONEYCOMB, HIVE, 3.0, 3);
		helper.assertBlockProperty(HIVE, BeehiveBlock.HONEY_LEVEL, 0);
		helper.assertTrue(knife.getDamageValue() == 1, "the knife wore by " + knife.getDamageValue());
		helper.assertTrue(bee(helper) != null && bee(helper).getTarget() == player, "the bees do not mind");
		use(helper, player, knife);
		helper.assertTrue(knife.getDamageValue() == 1, "an empty hive wears the knife");
		helper.succeed();
	}

	/** As a click does it, which goes past more than the hive alone. */
	@GameTest
	public void honeycombComesToYou(final GameTestHelper helper) {
		ServerPlayer player = start(helper, true);
		player.setItemInHand(InteractionHand.MAIN_HAND, knife(helper));
		BlockPos at = helper.absolutePos(HIVE);
		player.gameMode.useItemOn(player, helper.getLevel(), player.getMainHandItem(), InteractionHand.MAIN_HAND,
			new BlockHitResult(Vec3.atCenterOf(at).add(-0.375, 0.0, 0.0), Direction.WEST, at, false));
		List<ItemEntity> comb = helper.getLevel().getEntitiesOfClass(ItemEntity.class, helper.getBounds(), item -> item.getItem().is(Items.HONEYCOMB));
		helper.assertTrue(!comb.isEmpty(), "no honeycomb");
		for (ItemEntity piece : comb) {
			helper.assertTrue(piece.getX() < at.getX() + 0.125 && piece.getDeltaMovement().x < -0.05, "at " + piece.position() + ", moving by " + piece.getDeltaMovement());
		}

		helper.succeed();
	}

	@GameTest
	public void smokeKeepsTheBeesCalm(final GameTestHelper helper) {
		ServerPlayer player = start(helper, true);
		use(helper, player, ToolItems.SHARD.of(helper.getLevel().registryAccess().lookupOrThrow(Materials.REGISTRY).getOrThrow(Materials.key("flint")), 4));
		helper.assertItemEntityCountIs(Items.HONEYCOMB, HIVE, 3.0, 3);
		helper.assertTrue(player.getMainHandItem().getCount() >= 3, "more than one shard is gone");
		helper.assertTrue(bee(helper) == null, "the bees came out");
		helper.succeed();
	}

	@GameTest
	public void honeyGoesIntoABowl(final GameTestHelper helper) {
		ServerPlayer player = start(helper, false);
		use(helper, player, new ItemStack(Items.BOWL, 2));
		helper.assertTrue(player.getMainHandItem().is(Items.BOWL) && player.getMainHandItem().getCount() == 1, "the bowl was not used");
		helper.assertTrue(player.getInventory().countItem(Harvesting.HONEY_BOWL) == 1, "no honey");
		helper.assertBlockProperty(HIVE, BeehiveBlock.HONEY_LEVEL, 0);
		helper.assertTrue(bee(helper) != null && bee(helper).getTarget() == player, "the bees do not mind");
		use(helper, player, player.getMainHandItem());
		helper.assertTrue(player.getInventory().countItem(Harvesting.HONEY_BOWL) == 1, "honey from an empty hive");
		helper.succeed();
	}

	@GameTest
	public void honeyWithSmokeAndInABottle(final GameTestHelper helper) {
		ServerPlayer player = start(helper, true);
		// The last one of the stack goes another way than the rest.
		use(helper, player, new ItemStack(Items.BOWL));
		helper.assertTrue(player.getMainHandItem().is(Harvesting.HONEY_BOWL), "holds " + player.getMainHandItem());
		helper.assertTrue(bee(helper) == null, "the bees came out");
		helper.setBlock(HIVE, helper.getBlockState(HIVE).setValue(BeehiveBlock.HONEY_LEVEL, BeehiveBlock.MAX_HONEY_LEVELS));
		use(helper, player, new ItemStack(Items.GLASS_BOTTLE));
		helper.assertTrue(player.getMainHandItem().is(Items.HONEY_BOTTLE), "holds " + player.getMainHandItem());
		helper.succeed();
	}

	@GameTest
	public void honeyCleansAWoundAndLeavesTheBowl(final GameTestHelper helper) {
		ServerPlayer player = start(helper, true);
		Conditions.replace(player, Diseases.INFECTION, 10_000, 1);
		ItemStack left = new ItemStack(Harvesting.HONEY_BOWL).finishUsingItem(helper.getLevel(), player);
		helper.assertTrue(left.is(Items.BOWL), "left " + left);
		helper.assertTrue(player.getEffect(Diseases.INFECTION).getAmplifier() == 0, "the infection is no better");
		helper.succeed();
	}

	private static Bee bee(final GameTestHelper helper) {
		return helper.getEntities(EntityTypes.BEE).stream().findFirst().orElse(null);
	}

	private static ItemStack knife(final GameTestHelper helper) {
		var materials = helper.getLevel().registryAccess().lookupOrThrow(Materials.REGISTRY);
		return ToolItems.KNIFE.assemble(new ToolParts(materials.getOrThrow(Materials.key("flint")), materials.getOrThrow(Materials.key("wood")), materials.getOrThrow(Materials.key("plant_fibre"))));
	}

	private static void use(final GameTestHelper helper, final ServerPlayer player, final ItemStack held) {
		player.setItemInHand(InteractionHand.MAIN_HAND, held);
		helper.useBlock(HIVE, player);
	}

	/** A full hive with one bee at home. */
	private static ServerPlayer start(final GameTestHelper helper, final boolean smoke) {
		helper.setBlock(HIVE.below(), smoke ? Blocks.CAMPFIRE.defaultBlockState().setValue(CampfireBlock.LIT, true) : Blocks.STONE.defaultBlockState());
		helper.setBlock(HIVE, Blocks.BEE_NEST.defaultBlockState().setValue(BeehiveBlock.HONEY_LEVEL, BeehiveBlock.MAX_HONEY_LEVELS));
		helper.getBlockEntity(HIVE, BeehiveBlockEntity.class).storeBee(BeehiveBlockEntity.Occupant.create(0));
		helper.setBlock(new BlockPos(1, 0, 3), Blocks.STONE);
		return TestPlayers.survival(helper, new BlockPos(1, 1, 3));
	}
}
