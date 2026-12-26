package dev.trashpanda.fromashes.test;

import dev.trashpanda.fromashes.fire.Campfires;
import dev.trashpanda.fromashes.geology.GeologyBlocks;
import dev.trashpanda.fromashes.geology.Mineral;
import dev.trashpanda.fromashes.geology.PlainRockBlock;
import dev.trashpanda.fromashes.geology.Rock;
import dev.trashpanda.fromashes.geology.RockVariety;
import dev.trashpanda.fromashes.masonry.Form;
import dev.trashpanda.fromashes.masonry.Masonry;
import dev.trashpanda.fromashes.material.Materials;
import dev.trashpanda.fromashes.quarry.Chiselling;
import dev.trashpanda.fromashes.quarry.FireSetting;
import dev.trashpanda.fromashes.quarry.Quarry;
import dev.trashpanda.fromashes.refining.Extraction;
import dev.trashpanda.fromashes.refining.Refining;
import dev.trashpanda.fromashes.thirst.Drinking;
import net.fabricmc.fabric.api.gametest.v1.GameTest;
import net.minecraft.core.BlockPos;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.entity.EntityTypes;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.CampfireBlock;
import net.minecraft.world.level.block.entity.CampfireBlockEntity;
import net.minecraft.world.level.block.state.BlockState;

import java.util.List;

/** Hammer and chisel, and fire and water. */
public class QuarryTests {
	private static final BlockPos ROCK = new BlockPos(4, 1, 4);
	private static final BlockPos FIRE = new BlockPos(3, 1, 3);

	/** The slower and more careful, the more of the mineral you get, and the more of it in one piece. */
	@GameTest
	public void eachWayHasItsPrice(final GameTestHelper helper) {
		for (RockVariety variety : RockVariety.values()) {
			for (Mineral mineral : variety.percent().keySet()) {
				Item chunk = GeologyBlocks.chunk(mineral);
				float digging = share(Extraction.DIGGING, variety, mineral);
				float chiselling = share(Extraction.CHISELLING, variety, mineral);
				float cracking = share(Extraction.CRACKING, variety, mineral);
				if (chiselling == 0.0F) {
					continue;
				}

				helper.assertTrue(Math.abs(digging / chiselling - 0.9F) < 0.01F, variety + " " + mineral + " digging " + digging + ", chiselling " + chiselling);
				helper.assertTrue(Math.abs(cracking / chiselling - (mineral == Mineral.FLINT ? 0.0F : 0.75F)) < 0.01F, variety + " " + mineral + " cracking " + cracking);
				if (chunk != null && variety.percent(mineral) >= 20) {
					helper.assertTrue(share(Extraction.CHISELLING, variety, chunk) > share(Extraction.DIGGING, variety, chunk)
						&& share(Extraction.DIGGING, variety, chunk) > 2.0F * share(Extraction.CRACKING, variety, chunk), "the chunks of " + mineral);
				}
			}
		}

		helper.succeed();
	}

	private static float share(final Extraction way, final RockVariety variety, final Mineral mineral) {
		Item chunk = GeologyBlocks.chunk(mineral);
		return share(way, variety, Refining.bits(mineral)) + (chunk == null ? 0.0F : share(way, variety, chunk));
	}

	private static float share(final Extraction way, final RockVariety variety, final Item item) {
		double all = way.of(variety).stream().mapToDouble(Extraction.Piece::chance).sum();
		return (float) (way.of(variety).stream().filter(piece -> piece.item() == item).mapToDouble(Extraction.Piece::chance).sum() / all);
	}

	@GameTest(maxTicks = 400)
	public void aChiselLoosensRockSlowly(final GameTestHelper helper) {
		ServerPlayer player = mason(helper, chisel(helper));
		BlockState rock = GeologyBlocks.rock(RockVariety.COPPER_LODE).defaultBlockState();
		helper.setBlock(ROCK, rock);
		ItemStack hammer = player.getMainHandItem();
		int blows = Chiselling.blows(helper.getLevel(), helper.absolutePos(ROCK), rock, hammer);
		float dug = 30.0F * rock.getDestroySpeed(helper.getLevel(), helper.absolutePos(ROCK)) / hammer.getDestroySpeed(rock);
		helper.assertTrue(Math.abs(4.0F * blows / dug - 3.0F) < 0.2F, blows + " blows instead of " + dug + " ticks");
		long start = helper.getTick();
		helper.onEachTick(() -> {
			if (helper.getBlockState(ROCK).is(rock.getBlock())) {
				PotteryTests.click(helper, player, ROCK);
			}
		});
		helper.succeedWhen(() -> {
			helper.assertBlockPresent(Blocks.AIR, ROCK);
			long took = helper.getTick() - start;
			helper.assertTrue(took > 2.0F * dug, "it only takes " + took + " ticks, digging " + dug);
			helper.assertTrue(player.getMainHandItem().getDamageValue() == 1 && player.getOffhandItem().getDamageValue() == 1, "nothing wears");
			helper.assertTrue(dropped(helper) >= Extraction.CHISELLING.pieces(), "it gives " + dropped(helper));
		});
	}

	@GameTest
	public void whateverIsHardAndPointedIsAChisel(final GameTestHelper helper) {
		BlockState rock = GeologyBlocks.rock(RockVariety.CHALK).defaultBlockState();
		for (ItemStack chisel : List.of(chisel(helper), new ItemStack(Items.BONE), new ItemStack(Items.FLINT), new ItemStack(Refining.QUARTZ))) {
			helper.assertTrue(starts(helper, mason(helper, chisel), rock), chisel + " does nothing");
		}

		helper.assertTrue(!starts(helper, mason(helper, new ItemStack(Items.STICK)), rock), "a stick is no chisel");
		helper.assertTrue(!starts(helper, mason(helper, chisel(helper)), Blocks.OAK_LOG.defaultBlockState()), "wood is no rock");
		ServerPlayer other = mason(helper, RefiningTests.hammer(helper));
		other.setItemInHand(InteractionHand.MAIN_HAND, chisel(helper));
		helper.assertTrue(starts(helper, other, rock), "it does not work with the hands swapped");
		helper.succeed();
	}

	/** Whether a blow does anything, which the game knows from what the event returns. */
	private static boolean starts(final GameTestHelper helper, final ServerPlayer player, final BlockState state) {
		helper.setBlock(ROCK, state);
		BlockPos at = helper.absolutePos(ROCK);
		return net.fabricmc.fabric.api.event.player.UseBlockCallback.EVENT.invoker().interact(player, helper.getLevel(), InteractionHand.MAIN_HAND,
			new net.minecraft.world.phys.BlockHitResult(net.minecraft.world.phys.Vec3.atCenterOf(at), net.minecraft.core.Direction.UP, at, false)).consumesAction();
	}

	@GameTest(maxTicks = 100)
	public void aChiselCarvesPolishedStone(final GameTestHelper helper) {
		ServerPlayer player = mason(helper, chisel(helper));
		helper.setBlock(ROCK, Masonry.block(Rock.GRANITE, Form.POLISHED));
		helper.onEachTick(() -> PotteryTests.click(helper, player, ROCK));
		helper.succeedWhen(() -> {
			helper.assertBlockPresent(Masonry.block(Rock.GRANITE, Form.CHISELED), ROCK);
			helper.assertTrue(dropped(helper) == 0, "it falls apart");
		});
	}

	@GameTest
	public void onlyRockThatWasLaidRemembersIt(final GameTestHelper helper) {
		ServerPlayer player = TestPlayers.survival(helper, new BlockPos(1, 1, 1));
		player.setItemInHand(InteractionHand.MAIN_HAND, new ItemStack(GeologyBlocks.rock(Rock.LIMESTONE)));
		helper.setBlock(ROCK.below(), Blocks.STONE);
		FireTests.click(helper, player, ROCK.below());
		helper.assertBlockProperty(ROCK, PlainRockBlock.LAID, true);
		helper.assertTrue(GeologyBlocks.variety(helper.getBlockState(ROCK)) == RockVariety.LIMESTONE && GeologyBlocks.untouched(helper.getBlockState(ROCK)) == null, "it is not laid");
		helper.assertTrue(GeologyBlocks.untouched(GeologyBlocks.rock(Rock.LIMESTONE).defaultBlockState()) == RockVariety.LIMESTONE, "the ground is laid");
		helper.succeed();
	}

	/** Rock to the east, a wall to the west, and the fire in between. */
	private static CampfireBlockEntity face(final GameTestHelper helper, final int heat) {
		for (int y = 0; y <= 4; y++) {
			for (int z = 0; z <= 6; z++) {
				for (int x = 4; x <= 6; x++) {
					helper.setBlock(new BlockPos(x, y, z), GeologyBlocks.rock(RockVariety.PYRITE_VEIN));
				}

				helper.setBlock(new BlockPos(2, y, z), y < 2 ? Masonry.block(Rock.GRANITE, Form.COBBLE).defaultBlockState()
					: y == 2 ? Masonry.block(Rock.GRANITE, Form.BRICKS).defaultBlockState() : GeologyBlocks.rock(Rock.GRANITE).defaultBlockState().setValue(PlainRockBlock.LAID, true));
			}
		}

		helper.setBlock(FIRE.below(), Blocks.STONE);
		helper.setBlock(FIRE, Blocks.CAMPFIRE.defaultBlockState().setValue(CampfireBlock.LIT, true));
		CampfireBlockEntity campfire = helper.getBlockEntity(FIRE, CampfireBlockEntity.class);
		Campfires.setFuel(campfire, 6_000);
		FireSetting.heat(campfire, heat);
		return campfire;
	}

	private static int count(final GameTestHelper helper, final Block block) {
		int found = 0;
		for (BlockPos pos : BlockPos.betweenClosed(0, 0, 0, 7, 5, 7)) {
			if (helper.getBlockState(pos).is(block)) {
				found++;
			}
		}

		return found;
	}

	private static ServerPlayer withWater(final GameTestHelper helper) {
		ServerPlayer player = TestPlayers.survival(helper, new BlockPos(3, 1, 1));
		player.setItemInHand(InteractionHand.MAIN_HAND, new ItemStack(Drinking.WATER_BOWL));
		return player;
	}

	@GameTest
	public void coldWaterCracksHotRock(final GameTestHelper helper) {
		CampfireBlockEntity campfire = face(helper, FireSetting.HOT);
		Block vein = GeologyBlocks.rock(RockVariety.PYRITE_VEIN);
		int before = count(helper, vein);
		helper.assertTrue(FireSetting.stage(campfire) == FireSetting.GLOWS, "it does not glow");
		ServerPlayer player = withWater(helper);
		PotteryTests.click(helper, player, ROCK.north());
		int gone = before - count(helper, vein);
		helper.assertTrue(gone >= 10 && gone <= 20, gone + " blocks cracked");
		helper.assertTrue(player.getMainHandItem().is(Items.BOWL), "the bowl is still full");
		helper.assertTrue(count(helper, Masonry.block(Rock.GRANITE, Form.COBBLE)) == 14 && count(helper, Masonry.block(Rock.GRANITE, Form.BRICKS)) == 7
			&& count(helper, GeologyBlocks.rock(Rock.GRANITE)) == 14, "it breaks what people built");
		helper.assertBlockPresent(vein, ROCK.below());
		helper.assertTrue(!helper.getBlockState(FIRE).getValue(CampfireBlock.LIT) && FireSetting.stage(campfire) == 0, "the fire burns on");
		helper.succeed();
	}

	@GameTest
	public void waterOnWarmRockOnlyHisses(final GameTestHelper helper) {
		CampfireBlockEntity campfire = face(helper, FireSetting.HOT - 1_500);
		int before = count(helper, GeologyBlocks.rock(RockVariety.PYRITE_VEIN));
		int stage = FireSetting.stage(campfire);
		ServerPlayer player = withWater(helper);
		PotteryTests.click(helper, player, ROCK.north());
		helper.assertTrue(count(helper, GeologyBlocks.rock(RockVariety.PYRITE_VEIN)) == before, "it cracks too early");
		helper.assertTrue(player.getMainHandItem().is(Items.BOWL) && FireSetting.stage(campfire) < stage, "the water does nothing");
		helper.succeed();
	}

	/** A bucket, a dug ditch or anything else that brings water to it. */
	@GameTest(maxTicks = 60)
	public void waterThatRunsAgainstItCracksIt(final GameTestHelper helper) {
		face(helper, FireSetting.HOT + 500);
		Block vein = GeologyBlocks.rock(RockVariety.PYRITE_VEIN);
		int before = count(helper, vein);
		helper.setBlock(new BlockPos(3, 2, 3), Blocks.WATER);
		helper.succeedWhen(() -> helper.assertTrue(before - count(helper, vein) >= 10, "nothing cracks"));
	}

	@GameTest(maxTicks = 100)
	public void fireHeatsAndTimeCools(final GameTestHelper helper) {
		CampfireBlockEntity campfire = face(helper, FireSetting.HOT - 30);
		helper.assertTrue(FireSetting.stage(campfire) == 2, "it is hot at once");
		helper.startSequence()
			.thenWaitUntil(() -> helper.assertTrue(FireSetting.stage(campfire) == FireSetting.GLOWS, "the fire does not heat it"))
			.thenExecute(() -> {
				Campfires.putOut(helper.getLevel(), helper.absolutePos(FIRE), helper.getBlockState(FIRE), false);
				FireSetting.heat(campfire, FireSetting.HOT + 10);
			})
			.thenWaitUntil(() -> helper.assertTrue(FireSetting.stage(campfire) == 2, "it does not cool"))
			.thenExecute(() -> helper.assertTrue(count(helper, GeologyBlocks.rock(RockVariety.PYRITE_VEIN)) == 105, "it breaks by itself"))
			.thenSucceed();
	}

	@GameTest(maxTicks = 80)
	public void aFireOnBuiltStoneHeatsNothing(final GameTestHelper helper) {
		for (BlockPos pos : BlockPos.betweenClosed(0, 0, 0, 6, 3, 6)) {
			helper.setBlock(pos, pos.getX() == 0 || pos.getX() == 6 ? GeologyBlocks.rock(Rock.BASALT) : Masonry.block(Rock.BASALT, Form.COBBLE));
		}

		helper.setBlock(FIRE, Blocks.CAMPFIRE.defaultBlockState().setValue(CampfireBlock.LIT, true));
		CampfireBlockEntity campfire = helper.getBlockEntity(FIRE, CampfireBlockEntity.class);
		FireSetting.heat(campfire, FireSetting.HOT);
		helper.succeedWhen(() -> helper.assertTrue(FireSetting.stage(campfire) == 0, "a hearth of cobble gets hot"));
	}

	private static ServerPlayer mason(final GameTestHelper helper, final ItemStack chisel) {
		ServerPlayer player = TestPlayers.survival(helper, new BlockPos(1, 1, 1));
		player.setItemInHand(InteractionHand.MAIN_HAND, RefiningTests.hammer(helper));
		player.setItemInHand(InteractionHand.OFF_HAND, chisel);
		return player;
	}

	private static ItemStack chisel(final GameTestHelper helper) {
		return Quarry.CHISEL.of(helper.getLevel().registryAccess().lookupOrThrow(Materials.REGISTRY).getOrThrow(Materials.key("granite")), 1);
	}

	private static int dropped(final GameTestHelper helper) {
		return helper.getEntities(EntityTypes.ITEM).stream().map(ItemEntity::getItem).mapToInt(ItemStack::getCount).sum();
	}
}
