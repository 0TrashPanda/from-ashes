package dev.trashpanda.fromashes.test;

import dev.trashpanda.fromashes.climate.Drifts;
import dev.trashpanda.fromashes.climate.SeasonEvents;
import dev.trashpanda.fromashes.climate.SnowAndIce;
import dev.trashpanda.fromashes.climate.SnowCover;
import dev.trashpanda.fromashes.core.Ashes;
import dev.trashpanda.fromashes.core.AshesConfig;
import net.fabricmc.fabric.api.gametest.v1.GameTest;
import net.minecraft.commands.arguments.EntityAnchorArgument;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.nbt.NbtOps;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.biome.Biomes;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.SnowLayerBlock;
import net.minecraft.world.level.block.SnowyBlock;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.Vec3;
import net.minecraft.world.phys.shapes.CollisionContext;

import java.util.ArrayList;
import java.util.List;

/** Snow that lies around things instead of leaving a hole there. */
public class SnowTests {
	private static final String SUMMER = "from-ashes-test:midsummer";
	private static final String WINTER = "from-ashes-test:midwinter";
	private static final BlockPos PLACE = new BlockPos(3, 1, 3);

	public SnowTests() {
		AshesConfig.get().blocksFromHotToCold = Integer.MAX_VALUE;
	}

	private static Block ours(final String name) {
		return BuiltInRegistries.BLOCK.getValue(Ashes.id(name));
	}

	private static int layers(final GameTestHelper helper, final BlockPos pos) {
		return SnowCover.layers(helper.getLevel(), helper.absolutePos(pos));
	}

	private static void put(final GameTestHelper helper, final BlockPos pos, final Block thing, final int layers) {
		helper.setBlock(pos.below(), Blocks.GRASS_BLOCK);
		helper.setBlock(pos, thing);
		SnowCover.lay(helper.getLevel(), helper.absolutePos(pos), layers);
	}

	private static void comeBack(final GameTestHelper helper, final BlockPos pos) {
		ServerLevel level = helper.getLevel();
		SeasonEvents.RETURN.invoker().catchUp(level, level.getChunkAt(helper.absolutePos(pos)), level.getOverworldClockTime() - 48_000L);
	}

	private static ServerPlayer digger(final GameTestHelper helper, final Vec3 look) {
		ServerPlayer player = TestPlayers.survival(helper, PLACE.south(2));
		player.setItemInHand(InteractionHand.MAIN_HAND, new ItemStack(Items.IRON_SHOVEL));
		player.lookAt(EntityAnchorArgument.Anchor.EYES, helper.absoluteVec(look));
		return player;
	}

	@GameTest(environment = WINTER, skyAccess = true)
	public void snowLiesAroundThings(final GameTestHelper helper) {
		helper.setBiome(Biomes.PLAINS);
		List<Block> things = List.of(Blocks.SHORT_GRASS, Blocks.POPPY, Blocks.DEAD_BUSH, Blocks.OAK_SAPLING, Blocks.LEAF_LITTER, Blocks.OAK_FENCE, ours("loose_granite"), ours("wild_carrots"));
		for (int i = 0; i < things.size(); i++) {
			BlockPos pos = new BlockPos(i % 4 * 2, 1, i / 4 * 2);
			helper.setBlock(pos.below(), Blocks.GRASS_BLOCK);
			helper.setBlock(pos, things.get(i));
		}

		BlockPos fire = new BlockPos(6, 1, 6);
		helper.setBlock(fire.below(), Blocks.GRASS_BLOCK);
		helper.setBlock(fire, Blocks.CAMPFIRE);
		for (int i = 0; i < things.size(); i++) {
			BlockPos pos = new BlockPos(i % 4 * 2, 1, i / 4 * 2);
			comeBack(helper, pos);
			helper.assertBlockPresent(things.get(i), pos);
			helper.assertTrue(layers(helper, pos) == 1, "no snow around " + things.get(i));
			helper.assertTrue(helper.getBlockState(pos.below()).getValue(SnowyBlock.SNOWY), "green grass under the snow around " + things.get(i));
		}

		comeBack(helper, fire);
		helper.assertTrue(layers(helper, fire) == 0, "snow around a fire");
		helper.succeed();
	}

	/** Many winters, one after the other, and the flowers are still there. */
	@GameTest(environment = SUMMER, skyAccess = true)
	public void thawFreesThings(final GameTestHelper helper) {
		helper.setBiome(Biomes.PLAINS);
		put(helper, PLACE, Blocks.POPPY, 8);
		put(helper, PLACE.east(2), Blocks.OAK_FENCE, 3);
		for (int i = 0; i < 40; i++) {
			SnowAndIce.visit(helper.getLevel(), helper.absolutePos(PLACE));
		}

		comeBack(helper, PLACE.east(2));
		for (BlockPos pos : new BlockPos[]{PLACE, PLACE.east(2)}) {
			helper.assertTrue(layers(helper, pos) == 0, "snow in summer");
			helper.assertTrue(!helper.getBlockState(pos.below()).getValue(SnowyBlock.SNOWY), "white grass in summer");
		}

		helper.assertBlockPresent(Blocks.POPPY, PLACE);
		helper.assertBlockPresent(Blocks.OAK_FENCE, PLACE.east(2));
		helper.succeed();
	}

	/** Half a thaw leaves the snow where it keeps best. That those places form patches is in DriftsTest. */
	@GameTest(environment = SUMMER, skyAccess = true)
	public void thawLeavesTheBestPlaces(final GameTestHelper helper) {
		helper.setBiome(Biomes.PLAINS);
		ServerLevel level = helper.getLevel();
		int size = 8;
		for (int i = 0; i < size * size; i++) {
			put(helper, new BlockPos(i % size, 1, i / size), Blocks.AIR, 2);
		}

		int left = 2 * size * size;
		for (int i = 0; i < 20_000 && left > size * size / 2; i++) {
			BlockPos pos = new BlockPos(level.getRandom().nextInt(size), 1, level.getRandom().nextInt(size));
			if (helper.getBlockState(pos).is(Blocks.SNOW)) {
				SnowAndIce.thaw(level, helper.absolutePos(pos), level.getRandom());
			}

			left = 0;
			for (int j = 0; j < size * size; j++) {
				left += layers(helper, new BlockPos(j % size, 1, j / size));
			}
		}

		List<Float> white = new ArrayList<>();
		List<Float> bare = new ArrayList<>();
		for (int i = 0; i < size * size; i++) {
			BlockPos pos = new BlockPos(i % size, 1, i / size);
			(layers(helper, pos) > 0 ? white : bare).add(Drifts.keeps(level, helper.absolutePos(pos)));
		}

		int inOrder = 0;
		for (float kept : white) {
			for (float lost : bare) {
				inOrder += kept > lost ? 1 : 0;
			}
		}

		int pairs = white.size() * bare.size();
		helper.assertTrue(left > 0 && left <= size * size / 2, "the snow did not melt: " + left);
		// Squares at random would have about half.
		helper.assertTrue(inOrder > 0.8F * pairs, "snow left where it keeps worse: only " + inOrder + " of " + pairs + " pairs in order");
		helper.succeed();
	}

	@GameTest
	public void pickedThingsLeaveTheSnow(final GameTestHelper helper) {
		put(helper, PLACE, Blocks.SHORT_GRASS, 3);
		helper.getLevel().destroyBlock(helper.absolutePos(PLACE), false);
		helper.assertBlockPresent(Blocks.SNOW, PLACE);
		helper.assertTrue(helper.getBlockState(PLACE).getValue(SnowLayerBlock.LAYERS) == 3, "the snow changed its height");
		// And the other way around: something put into thin snow stands in it.
		helper.setBlock(PLACE, ours("loose_granite"));
		helper.assertTrue(layers(helper, PLACE) == 3, "the rock pushed the snow away");
		helper.setBlock(PLACE, Blocks.STONE);
		helper.setBlock(PLACE, Blocks.POPPY);
		helper.assertTrue(layers(helper, PLACE) == 0, "snow from before came back");
		helper.succeed();
	}

	@GameTest
	public void diggingTakesTheSnowFirst(final GameTestHelper helper) {
		put(helper, PLACE, ours("loose_granite"), 6);
		BlockPos pos = helper.absolutePos(PLACE);
		ServerPlayer player = digger(helper, Vec3.atBottomCenterOf(PLACE).add(0.0, 0.75, 0.0));
		helper.assertTrue(SnowCover.isBuried(player, helper.getLevel(), pos, helper.getBlockState(PLACE)), "the rock sticks out of deep snow");
		player.gameMode.destroyBlock(pos);
		helper.assertBlockPresent(ours("loose_granite"), PLACE);
		helper.assertTrue(layers(helper, PLACE) == 0, "the snow is still there");
		helper.assertItemEntityPresent(Items.SNOWBALL, PLACE, 2.0);
		player.gameMode.destroyBlock(pos);
		helper.assertBlockPresent(Blocks.AIR, PLACE);
		helper.succeed();
	}

	@GameTest
	public void aimDecidesBetweenPlantAndSnow(final GameTestHelper helper) {
		put(helper, PLACE, Blocks.SHORT_GRASS, 1);
		BlockPos pos = helper.absolutePos(PLACE);
		ServerPlayer high = digger(helper, Vec3.atBottomCenterOf(PLACE).add(0.0, 0.6, 0.0));
		helper.assertTrue(!SnowCover.aimsAtSnow(high, helper.getLevel(), pos, helper.getBlockState(PLACE)), "digs snow when looking at the grass");
		ServerPlayer low = digger(helper, Vec3.atBottomCenterOf(PLACE).add(0.0, 0.1, 0.48));
		helper.assertTrue(SnowCover.aimsAtSnow(low, helper.getLevel(), pos, helper.getBlockState(PLACE)), "picks the grass when looking at the snow");
		high.gameMode.destroyBlock(pos);
		helper.assertBlockPresent(Blocks.SNOW, PLACE);
		helper.succeed();
	}

	@GameTest
	public void snowIsPiledAroundThings(final GameTestHelper helper) {
		put(helper, PLACE, Blocks.POPPY, 1);
		ServerPlayer player = digger(helper, Vec3.atCenterOf(PLACE));
		player.setItemInHand(InteractionHand.MAIN_HAND, new ItemStack(Items.SNOW, 2));
		BlockPos pos = helper.absolutePos(PLACE);
		player.gameMode.useItemOn(player, helper.getLevel(), player.getMainHandItem(), InteractionHand.MAIN_HAND, new BlockHitResult(Vec3.atCenterOf(pos), Direction.UP, pos, false));
		helper.assertBlockPresent(Blocks.POPPY, PLACE);
		helper.assertTrue(layers(helper, PLACE) == 2, "no more snow around the flower");
		helper.assertTrue(player.getMainHandItem().getCount() == 1, "the snow was free");
		helper.succeed();
	}

	/** Like a block of snow: as high to look at, and one layer lower to walk on. */
	@GameTest
	public void snowAroundThingsHasAShape(final GameTestHelper helper) {
		put(helper, PLACE, Blocks.SHORT_GRASS, 5);
		BlockState state = helper.getBlockState(PLACE);
		BlockPos pos = helper.absolutePos(PLACE);
		helper.assertTrue(state.getCollisionShape(helper.getLevel(), pos, CollisionContext.empty()).max(Direction.Axis.Y) == 0.5, "wrong height to walk on");
		helper.assertTrue(state.getShape(helper.getLevel(), pos).bounds().getXsize() == 1.0, "the outline leaves the snow out");
		helper.succeed();
	}

	@GameTest
	public void snowAroundThingsIsSaved(final GameTestHelper helper) {
		put(helper, PLACE, Blocks.POPPY, 4);
		put(helper, PLACE.offset(1, 0, 1), Blocks.OAK_FENCE, 7);
		ServerLevel level = helper.getLevel();
		BlockPos pos = helper.absolutePos(PLACE);
		var codec = SnowCover.COVERS.persistenceCodec();
		var saved = codec.encodeStart(NbtOps.INSTANCE, level.getChunkAt(pos).getAttached(SnowCover.COVERS)).getOrThrow();
		helper.assertTrue(codec.parse(NbtOps.INSTANCE, saved).getOrThrow().at(pos) == 4, "the snow is lost");
		helper.succeed();
	}
}
