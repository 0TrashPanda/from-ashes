package dev.trashpanda.fromashes.test;

import dev.trashpanda.fromashes.material.Materials;
import dev.trashpanda.fromashes.tools.ToolItems;
import dev.trashpanda.fromashes.tools.ToolParts;
import net.fabricmc.fabric.api.gametest.v1.GameTest;
import net.minecraft.core.BlockPos;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.entity.EntityTypes;
import net.minecraft.world.entity.animal.bee.Bee;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.block.BeehiveBlock;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.CampfireBlock;
import net.minecraft.world.level.block.entity.BeehiveBlockEntity;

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

	@GameTest
	public void smokeKeepsTheBeesCalm(final GameTestHelper helper) {
		ServerPlayer player = start(helper, true);
		use(helper, player, ToolItems.SHARD.of(helper.getLevel().registryAccess().lookupOrThrow(Materials.REGISTRY).getOrThrow(Materials.key("flint")), 4));
		helper.assertItemEntityCountIs(Items.HONEYCOMB, HIVE, 3.0, 3);
		helper.assertTrue(player.getMainHandItem().getCount() >= 3, "more than one shard is gone");
		helper.assertTrue(bee(helper) == null, "the bees came out");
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
