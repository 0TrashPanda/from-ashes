package dev.trashpanda.fromashes.test;

import dev.trashpanda.fromashes.core.FireStates;
import dev.trashpanda.fromashes.fire.Campfires;
import dev.trashpanda.fromashes.fire.Fires;
import dev.trashpanda.fromashes.fire.Look;
import dev.trashpanda.fromashes.fire.Pile;
import dev.trashpanda.fromashes.growing.Soil;
import dev.trashpanda.fromashes.harvest.Harvesting;
import dev.trashpanda.fromashes.hides.FrameBlock;
import dev.trashpanda.fromashes.hides.HideStage;
import dev.trashpanda.fromashes.hides.Hides;
import dev.trashpanda.fromashes.thirst.Drinking;
import dev.trashpanda.fromashes.warmth.Warmth;
import dev.trashpanda.fromashes.youngtrees.YoungTrees;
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
import net.minecraft.world.level.biome.Biomes;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.CampfireBlock;
import net.minecraft.world.level.block.entity.CampfireBlockEntity;
import net.minecraft.world.level.storage.TagValueInput;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.Vec3;
import net.minecraft.world.phys.shapes.CollisionContext;

import java.util.List;

/** Fires that are laid piece by piece. */
public class CampfireTests {
	private static final BlockPos FIRE = new BlockPos(3, 1, 3);
	private static final BlockPos GROUND = FIRE.below();

	@GameTest
	public void aFireIsLaidPieceByPiece(final GameTestHelper helper) {
		ServerPlayer player = player(helper);
		use(helper, player, Harvesting.PLANT_FIBRE, 1, GROUND);
		helper.assertBlockPresent(Blocks.CAMPFIRE, FIRE);
		helper.assertTrue(player.getMainHandItem().isEmpty(), "the tinder is still in the hand");
		helper.assertTrue(!lit(helper) && helper.getBlockState(FIRE).getLightEmission() == 0, "it burns at once");
		helper.assertTrue(collision(helper) == 0.0, "you trip over tinder");
		use(helper, player, Items.STICK, 3, FIRE);
		use(helper, player, Items.STICK, 2, FIRE);
		use(helper, player, Blocks.BIRCH_LOG.asItem(), 1, FIRE);
		use(helper, player, Blocks.OAK_LOG.asItem(), 1, FIRE);
		use(helper, player, YoungTrees.POLE.asItem(), 1, FIRE);
		List<String> seen = look(helper).pieces().stream().map(piece -> piece.kind() + " " + piece.item().getPath()).toList();
		helper.assertTrue(seen.equals(List.of("TINDER plant_fibre", "KINDLING stick", "KINDLING stick", "LOG birch_log", "LOG oak_log", "THIN pole")), "it shows " + seen);
		helper.assertTrue(collision(helper) > 0.3, "you walk through logs");
		helper.assertTrue(helper.getBlockState(FIRE.above()).isAir(), "a log was placed on top");
		helper.succeed();
	}

	@GameTest
	public void aFullPileTakesNoMore(final GameTestHelper helper) {
		ServerPlayer player = player(helper);
		use(helper, player, Harvesting.PLANT_FIBRE, 1, GROUND);
		hold(player, Blocks.OAK_LOG.asItem(), 10);
		for (int i = 0; i < 10; i++) {
			click(helper, player, FIRE);
		}

		helper.assertTrue(player.getMainHandItem().getCount() == 4, "it took " + (10 - player.getMainHandItem().getCount()) + " logs");
		helper.assertTrue(helper.getBlockState(FIRE.above()).isAir(), "a log was placed on top");
		helper.succeed();
	}

	@GameTest
	public void sticksAndLogsStillBuildAsBefore(final GameTestHelper helper) {
		ServerPlayer player = player(helper);
		use(helper, player, Items.STICK, 1, GROUND);
		helper.assertTrue(helper.getBlockState(FIRE).isAir(), "sticks begin a fire");
		use(helper, player, Blocks.LEAF_LITTER.asItem(), 1, GROUND);
		helper.assertBlockPresent(Blocks.LEAF_LITTER, FIRE);
		// Dry leaves that lie there are tinder already.
		use(helper, player, Items.STICK, 1, FIRE);
		helper.assertBlockPresent(Blocks.CAMPFIRE, FIRE);
		helper.assertTrue(look(helper).has(Pile.Kind.TINDER) && look(helper).has(Pile.Kind.KINDLING), "leaves or stick are missing");
		use(helper, player, Items.STICK, 1, FIRE);
		TestPlayers.sneak(player);
		use(helper, player, Blocks.OAK_LOG.asItem(), 1, FIRE);
		helper.assertBlockPresent(Blocks.OAK_LOG, FIRE.above());
		player.setShiftKeyDown(false);
		helper.setBlock(FIRE.above(), Blocks.AIR);
		helper.setBlock(FIRE, Blocks.AIR);
		use(helper, player, Blocks.OAK_LOG.asItem(), 1, GROUND);
		helper.assertBlockPresent(Blocks.OAK_LOG, FIRE);
		// Things that you can use come first.
		helper.setBlock(FIRE, Blocks.CRAFTING_TABLE);
		use(helper, player, Harvesting.PLANT_FIBRE, 1, FIRE);
		helper.assertTrue(helper.getBlockState(FIRE.above()).isAir(), "tinder on the crafting table");
		helper.succeed();
	}

	@GameTest
	public void whatDoesNotBurnComesBack(final GameTestHelper helper) {
		ServerPlayer player = player(helper);
		lay(helper, player, 1, 2, Blocks.OAK_LOG.asItem(), 2);
		player.setItemInHand(InteractionHand.MAIN_HAND, ItemStack.EMPTY);
		TestPlayers.sneak(player);
		for (int i = 0; i < 4; i++) {
			player.getInventory().setSelectedSlot(8 - i);
			click(helper, player, FIRE);
			helper.assertTrue(i > 1 || player.getInventory().countItem(Items.OAK_LOG) == i + 1, "the logs come first");
		}

		player.getInventory().setSelectedSlot(4);
		click(helper, player, FIRE);
		helper.assertTrue(player.getInventory().countItem(Items.OAK_LOG) == 2 && player.getInventory().countItem(Items.STICK) == 2
			&& player.getInventory().countItem(Harvesting.PLANT_FIBRE) == 1, "something is missing");
		helper.assertTrue(helper.getBlockState(FIRE).isAir(), "an empty place is left");

		player.setShiftKeyDown(false);
		lay(helper, player, 1, 2, Blocks.OAK_LOG.asItem(), 3);
		helper.getLevel().destroyBlock(helper.absolutePos(FIRE), true, player);
		helper.succeedWhen(() -> {
			helper.assertItemEntityCountIs(Items.OAK_LOG, FIRE, 2.0, 3);
			helper.assertItemEntityCountIs(Items.STICK, FIRE, 2.0, 2);
			helper.assertItemEntityCountIs(Harvesting.PLANT_FIBRE, FIRE, 2.0, 1);
			helper.assertItemEntityNotPresent(Fires.WOOD_ASH);
		});
	}

	@GameTest(maxTicks = 600)
	public void fireGrowsFromTinderToLogs(final GameTestHelper helper) {
		ServerPlayer player = player(helper);
		lay(helper, player, 1, 3, Blocks.SPRUCE_LOG.asItem(), 2);
		use(helper, player, Fires.LIT_TORCH, 1, FIRE);
		helper.assertTrue(lit(helper) && size(helper) == 1, "tinder should burn small");
		helper.assertTrue(helper.getBlockState(FIRE).getLightEmission() < 10, "a handful of tinder lights the whole camp");
		helper.assertTrue(alight(helper, Pile.Kind.TINDER) && !alight(helper, Pile.Kind.LOG), "the logs burn at once");
		helper.startSequence()
			.thenWaitUntil(() -> helper.assertTrue(alight(helper, Pile.Kind.KINDLING), "the sticks do not catch"))
			.thenExecute(() -> helper.assertTrue(!alight(helper, Pile.Kind.LOG), "the logs were first"))
			.thenWaitUntil(() -> helper.assertTrue(alight(helper, Pile.Kind.LOG) && size(helper) == 3, "the logs do not catch"))
			.thenExecute(() -> helper.assertTrue(helper.getBlockState(FIRE).getLightEmission() == 15, "a full fire is dim"))
			.thenSucceed();
	}

	@GameTest(maxTicks = 700)
	public void aFireWithoutSticksDies(final GameTestHelper helper) {
		ServerPlayer player = player(helper);
		lay(helper, player, 2, 0, Blocks.SPRUCE_LOG.asItem(), 2);
		use(helper, player, Fires.LIT_TORCH, 1, FIRE);
		helper.assertTrue(lit(helper), "the tinder does not flare up");
		helper.startSequence()
			.thenWaitUntil(() -> helper.assertTrue(!lit(helper), "it still burns"))
			.thenExecute(() -> {
				helper.assertTrue(Campfires.fuel(entity(helper)) == 12_000, "the logs burnt");
				click(helper, player, FIRE);
				helper.assertTrue(!lit(helper), "a torch lights logs");
				use(helper, player, Items.STICK, 1, FIRE);
				use(helper, player, Fires.LIT_TORCH, 1, FIRE);
				helper.assertTrue(lit(helper), "a torch does not light sticks");
			})
			.thenSucceed();
	}

	@GameTest(maxTicks = 500)
	public void tinderAloneLeavesNothing(final GameTestHelper helper) {
		ServerPlayer player = player(helper);
		lay(helper, player, 1, 0, Items.AIR, 0);
		use(helper, player, Fires.LIT_TORCH, 1, FIRE);
		helper.succeedWhen(() -> {
			helper.assertTrue(helper.getBlockState(FIRE).isAir(), "something is left");
			helper.assertItemEntityNotPresent(Harvesting.PLANT_FIBRE);
		});
	}

	@GameTest(maxTicks = 400)
	public void woodLaidOnAFireCatches(final GameTestHelper helper) {
		ServerPlayer player = player(helper);
		helper.setBlock(FIRE, Blocks.CAMPFIRE.defaultBlockState());
		Campfires.setFuel(entity(helper), 6_000);
		use(helper, player, Blocks.SPRUCE_LOG.asItem(), 1, FIRE);
		helper.assertTrue(Campfires.fuel(entity(helper)) > 11_900, "the log is not in the fire");
		helper.succeedWhen(() -> helper.assertTrue(look(helper).pieces().stream().allMatch(Look.Piece::alight), "it does not catch"));
	}

	@GameTest(maxTicks = 300)
	public void embersNeedTinderAndBreath(final GameTestHelper helper) {
		ServerPlayer player = player(helper);
		burntOut(helper, 6_000);
		helper.startSequence()
			.thenWaitUntil(() -> helper.assertTrue(!lit(helper) && FireStates.glows(helper.getBlockState(FIRE)), "no embers"))
			.thenExecute(() -> {
				helper.assertTrue(helper.getBlockState(FIRE).getLightEmission() > 0, "embers are dark");
				use(helper, player, Harvesting.PLANT_FIBRE, 1, FIRE);
				use(helper, player, Items.STICK, 1, FIRE);
				helper.assertTrue(!lit(helper), "it burns without breath");
				player.setItemInHand(InteractionHand.MAIN_HAND, ItemStack.EMPTY);
			})
			.thenExecuteFor(45, () -> click(helper, player, FIRE))
			.thenExecute(() -> helper.assertTrue(lit(helper), "breath does not help"))
			.thenSucceed();
	}

	@GameTest(maxTicks = 100)
	public void ashKeepsEmbersAndSmothersFlames(final GameTestHelper helper) {
		int[] embers = new int[1];
		ServerPlayer player = player(helper);
		burntOut(helper, 6_000);
		helper.startSequence()
			.thenWaitUntil(() -> helper.assertTrue(FireStates.glows(helper.getBlockState(FIRE)), "no embers"))
			.thenExecute(() -> {
				use(helper, player, Fires.WOOD_ASH, 1, FIRE);
				helper.assertTrue(player.getMainHandItem().isEmpty() && look(helper).banked() && !FireStates.glows(helper.getBlockState(FIRE)), "not covered");
				embers[0] = Campfires.pile(entity(helper)).embers();
			})
			.thenIdle(45)
			.thenExecute(() -> {
				helper.assertTrue(embers[0] > 0 && Campfires.pile(entity(helper)).embers() >= embers[0] - 15, "they cool as fast as before");
				click(helper, player, FIRE);
				helper.assertTrue(!look(helper).banked(), "breath does not uncover them");
				helper.setBlock(FIRE, Blocks.CAMPFIRE.defaultBlockState());
				Campfires.setFuel(entity(helper), 12_000);
				use(helper, player, Fires.WOOD_ASH, 1, FIRE);
				helper.assertTrue(!lit(helper) && Campfires.fuel(entity(helper)) > 11_900, "the wood should be saved");
			})
			.thenSucceed();
	}

	@GameTest(maxTicks = 100)
	public void earthOnEmbersSavesCharcoal(final GameTestHelper helper) {
		ServerPlayer player = player(helper);
		burntOut(helper, 6_000, 30_000);
		helper.startSequence()
			.thenWaitUntil(() -> helper.assertTrue(FireStates.glows(helper.getBlockState(FIRE)), "no embers"))
			.thenExecute(() -> {
				use(helper, player, Blocks.DIRT.asItem(), 1, FIRE);
				helper.assertTrue(player.getMainHandItem().isEmpty() && helper.getBlockState(FIRE.above()).isAir(), "the earth is not on the embers");
				helper.assertTrue(!FireStates.glows(helper.getBlockState(FIRE)) && look(helper).has(Pile.Kind.LUMP), "no charcoal lies there");
				digOut(helper, player);
			})
			.thenSucceed();
	}

	@GameTest(maxTicks = 100)
	public void waterOnEmbersSavesCharcoal(final GameTestHelper helper) {
		ServerPlayer player = player(helper);
		burntOut(helper, 6_000, 30_000);
		helper.startSequence()
			.thenWaitUntil(() -> helper.assertTrue(FireStates.glows(helper.getBlockState(FIRE)), "no embers"))
			.thenExecute(() -> {
				use(helper, player, Drinking.WATER_BOWL, 1, FIRE);
				helper.assertTrue(player.getMainHandItem().is(Items.BOWL) && !FireStates.glows(helper.getBlockState(FIRE)), "the water is not on the embers");
				helper.assertTrue(look(helper).damp(), "it is dry");
				digOut(helper, player);
			})
			.thenSucceed();
	}

	@GameTest(maxTicks = 100)
	public void aSmallFireLeavesNoCharcoal(final GameTestHelper helper) {
		ServerPlayer player = player(helper);
		burntOut(helper, 6_000);
		helper.startSequence()
			.thenWaitUntil(() -> helper.assertTrue(FireStates.glows(helper.getBlockState(FIRE)), "no embers"))
			.thenExecute(() -> {
				use(helper, player, Blocks.DIRT.asItem(), 1, FIRE);
				helper.assertTrue(player.getMainHandItem().getCount() == 1 && FireStates.glows(helper.getBlockState(FIRE)), "the earth is wasted");
			})
			.thenSucceed();
	}

	@GameTest(maxTicks = 600)
	public void onlyCharcoalBurnsClean(final GameTestHelper helper) {
		ServerPlayer player = player(helper);
		lay(helper, player, 1, 3, Items.CHARCOAL, 2);
		use(helper, player, Fires.LIT_TORCH, 1, FIRE);
		helper.assertTrue(lit(helper) && !FireStates.burnsClean(helper.getBlockState(FIRE)), "tinder and sticks smoke");
		helper.startSequence()
			.thenWaitUntil(() -> helper.assertTrue(alight(helper, Pile.Kind.LUMP), "the charcoal does not catch"))
			.thenExecute(() -> {
				CompoundTag saved = entity(helper).saveWithFullMetadata(helper.getLevel().registryAccess());
				CompoundTag pile = saved.getCompoundOrEmpty("fabric:attachments").getCompoundOrEmpty("from-ashes:fire_pile");
				// Long enough for the sticks, and not for the charcoal.
				pile.putLong("clock", helper.getLevel().getOverworldClockTime() - 2_000L);
				load(helper, saved);
			})
			.thenWaitUntil(() -> helper.assertTrue(lit(helper) && FireStates.burnsClean(helper.getBlockState(FIRE)) && size(helper) == 3, "it is not clean and hot"))
			.thenSucceed();
	}

	private static void digOut(final GameTestHelper helper, final ServerPlayer player) {
		player.setItemInHand(InteractionHand.MAIN_HAND, ItemStack.EMPTY);
		TestPlayers.sneak(player);
		click(helper, player, FIRE);
		helper.assertTrue(player.getInventory().countItem(Items.CHARCOAL) == 1, "no charcoal in the hand");
	}

	@GameTest(environment = "from-ashes-test:midsummer", maxTicks = 100)
	public void ashIsWorthPickingUp(final GameTestHelper helper) {
		ServerPlayer player = player(helper);
		burntOut(helper, 6_000);
		helper.startSequence()
			.thenWaitUntil(() -> helper.assertTrue(!lit(helper), "it still burns"))
			.thenExecute(() -> {
				helper.assertTrue(look(helper).ash() > 0, "no ash to see");
				helper.getLevel().destroyBlock(helper.absolutePos(FIRE), true, player);
			})
			.thenWaitUntil(() -> helper.assertItemEntityPresent(Fires.WOOD_ASH))
			.thenExecute(() -> {
				helper.setBlock(GROUND, Blocks.FARMLAND);
				use(helper, player, Fires.WOOD_ASH, 1, GROUND);
				helper.assertTrue(player.getMainHandItem().isEmpty() && Soil.isRich(helper.getLevel(), helper.absolutePos(GROUND), helper.getLevel().getOverworldClockTime()), "it does not feed the field");
				helper.setBlock(FIRE, Hides.FRAME.defaultBlockState().setValue(FrameBlock.STAGE, HideStage.FLESHED));
				use(helper, player, Fires.WOOD_ASH, 2, FIRE);
				click(helper, player, FIRE);
				helper.assertTrue(player.getMainHandItem().getCount() == 1, "it should take one piece");
			})
			.thenSucceed();
	}

	@GameTest(environment = "from-ashes-test:rainy_noon", skyAccess = true, maxTicks = 3_000)
	public void rainWetsTinderAndDrownsFires(final GameTestHelper helper) {
		helper.setBiome(Biomes.PLAINS);
		ServerPlayer player = player(helper);
		// One large fire can be lucky for a long time, six cannot.
		List<BlockPos> burning = List.of(new BlockPos(1, 1, 1), new BlockPos(3, 1, 1), new BlockPos(5, 1, 1), new BlockPos(1, 1, 5), new BlockPos(3, 1, 5), new BlockPos(5, 1, 5));
		burning.forEach(pos -> helper.setBlock(pos, Blocks.CAMPFIRE.defaultBlockState()));
		lay(helper, player, 1, 1, Blocks.OAK_LOG.asItem(), 1);
		helper.startSequence()
			.thenWaitUntil(() -> helper.assertTrue(look(helper).damp(), "it stays dry"))
			.thenExecute(() -> {
				use(helper, player, Fires.LIT_TORCH, 1, FIRE);
				helper.assertTrue(!lit(helper), "it burns in the rain");
			})
			.thenWaitUntil(() -> helper.assertTrue(burning.stream().anyMatch(pos -> !helper.getBlockState(pos).getValue(CampfireBlock.LIT)), "the rain does nothing to a fire"))
			.thenExecute(() -> {
				helper.getLevel().setRainLevel(0.0F);
			})
			.thenSucceed();
	}

	@GameTest
	public void aFireSurvivesSaving(final GameTestHelper helper) {
		ServerPlayer player = player(helper);
		lay(helper, player, 1, 2, Blocks.CHERRY_LOG.asItem(), 2);
		CompoundTag saved = entity(helper).saveWithFullMetadata(helper.getLevel().registryAccess());
		Pile before = Campfires.pile(entity(helper));
		Look look = look(helper);
		var state = helper.getBlockState(FIRE);
		helper.getLevel().removeBlockEntity(helper.absolutePos(FIRE));
		load(helper, saved);
		helper.assertTrue(helper.getBlockState(FIRE) == state && Campfires.pile(entity(helper)).equals(before), "it changed");
		helper.assertTrue(look(helper).equals(look), "it looks different");
		helper.succeed();
	}

	/** A burning arrow or a shovel changes the block, and the wood follows at once, not at the next look. */
	@GameTest
	public void othersMayLightItOrPutItOut(final GameTestHelper helper) {
		ServerPlayer player = player(helper);
		helper.setBlock(FIRE, Blocks.CAMPFIRE.defaultBlockState().setValue(CampfireBlock.LIT, false));
		Campfires.setFuel(entity(helper), 6_000);
		helper.setBlock(FIRE, helper.getBlockState(FIRE).setValue(CampfireBlock.LIT, true));
		use(helper, player, Items.OAK_LOG, 1, FIRE);
		helper.assertTrue(player.getMainHandItem().isEmpty() && lit(helper), "a log put it out");
		helper.setBlock(FIRE, helper.getBlockState(FIRE).setValue(CampfireBlock.LIT, false));
		use(helper, player, Items.OAK_LOG, 1, FIRE);
		helper.assertTrue(!lit(helper), "a log lit it");
		helper.succeed();
	}

	@GameTest(maxTicks = 100)
	public void aFewSticksCookFood(final GameTestHelper helper) {
		ServerPlayer player = player(helper);
		lay(helper, player, 1, 0, Items.AIR, 0);
		use(helper, player, Items.BEEF, 1, FIRE);
		helper.assertTrue(player.getMainHandItem().getCount() == 1, "meat lies on dry grass");
		for (int i = 0; i < 4; i++) {
			use(helper, player, Items.STICK, 1, FIRE);
		}

		use(helper, player, Items.BEEF, 1, FIRE);
		helper.assertTrue(player.getMainHandItem().isEmpty(), "it takes no meat");
		helper.succeed();
	}

	@GameTest
	public void aSmallFireWarmsLess(final GameTestHelper helper) {
		ServerPlayer player = player(helper);
		float without = Warmth.feelsLike(player);
		helper.setBlock(FIRE, Blocks.CAMPFIRE.defaultBlockState());
		float full = Warmth.feelsLike(player);
		helper.setBlock(FIRE, Blocks.CAMPFIRE.defaultBlockState().setValue(FireStates.SIZE, 1));
		float small = Warmth.feelsLike(player);
		helper.setBlock(FIRE, Blocks.CAMPFIRE.defaultBlockState().setValue(CampfireBlock.LIT, false).setValue(FireStates.EMBERS, true));
		float embers = Warmth.feelsLike(player);
		helper.assertTrue(full > small + 2.0F && small > embers + 1.0F && embers > without + 1.0F, full + " " + small + " " + embers + " " + without);
		helper.succeed();
	}

	@GameTest
	public void nobodyCraftsACampfire(final GameTestHelper helper) {
		ItemStack stick = new ItemStack(Items.STICK);
		CraftingInput input = CraftingInput.of(2, 2, List.of(stick, stick, stick, new ItemStack(Harvesting.PLANT_FIBRE)));
		helper.assertTrue(helper.getLevel().recipeAccess().getRecipeFor(RecipeType.CRAFTING, input, helper.getLevel()).isEmpty(), "it can still be crafted");
		helper.succeed();
	}

	/** Lets a fire of this much wood burn down at once. */
	private static void burntOut(final GameTestHelper helper, final int fuel) {
		burntOut(helper, fuel, 0);
	}

	/** @param ash of the wood that burnt here before */
	private static void burntOut(final GameTestHelper helper, final int fuel, final int ash) {
		helper.setBlock(FIRE, Blocks.CAMPFIRE.defaultBlockState());
		Campfires.setFuel(entity(helper), fuel);
		CompoundTag saved = entity(helper).saveWithFullMetadata(helper.getLevel().registryAccess());
		CompoundTag pile = saved.getCompoundOrEmpty("fabric:attachments").getCompoundOrEmpty("from-ashes:fire_pile");
		helper.assertTrue(!pile.isEmpty(), "the pile is not saved");
		pile.putLong("clock", helper.getLevel().getOverworldClockTime() - Campfires.pile(entity(helper)).pieces().size() * 40L - fuel);
		pile.putInt("ash", ash);
		load(helper, saved);
	}

	private static void load(final GameTestHelper helper, final CompoundTag saved) {
		entity(helper).loadWithComponents(TagValueInput.create(ProblemReporter.DISCARDING, helper.getLevel().registryAccess(), saved));
	}

	private static void lay(final GameTestHelper helper, final ServerPlayer player, final int tinder, final int sticks, final Item wood, final int pieces) {
		for (int i = 0; i < tinder; i++) {
			use(helper, player, Harvesting.PLANT_FIBRE, 1, i == 0 ? GROUND : FIRE);
		}

		for (int i = 0; i < sticks; i++) {
			use(helper, player, Items.STICK, 1, FIRE);
		}

		for (int i = 0; i < pieces; i++) {
			use(helper, player, wood, 1, FIRE);
		}
	}

	private static double collision(final GameTestHelper helper) {
		var shape = helper.getBlockState(FIRE).getCollisionShape(helper.getLevel(), helper.absolutePos(FIRE), CollisionContext.empty());
		return shape.isEmpty() ? 0.0 : shape.max(Direction.Axis.Y);
	}

	private static boolean alight(final GameTestHelper helper, final Pile.Kind kind) {
		return look(helper).pieces().stream().anyMatch(piece -> piece.kind() == kind && piece.alight());
	}

	private static Look look(final GameTestHelper helper) {
		return Campfires.look(entity(helper));
	}

	private static CampfireBlockEntity entity(final GameTestHelper helper) {
		return helper.getBlockEntity(FIRE, CampfireBlockEntity.class);
	}

	private static boolean lit(final GameTestHelper helper) {
		return helper.getBlockState(FIRE).getValue(CampfireBlock.LIT);
	}

	private static int size(final GameTestHelper helper) {
		return helper.getBlockState(FIRE).getValue(FireStates.SIZE);
	}

	private static void use(final GameTestHelper helper, final ServerPlayer player, final Item item, final int count, final BlockPos pos) {
		hold(player, item, count);
		click(helper, player, pos);
	}

	private static void hold(final ServerPlayer player, final Item item, final int count) {
		player.setItemInHand(InteractionHand.MAIN_HAND, new ItemStack(item, count));
	}

	private static void click(final GameTestHelper helper, final ServerPlayer player, final BlockPos pos) {
		BlockPos target = helper.absolutePos(pos);
		player.gameMode.useItemOn(player, helper.getLevel(), player.getMainHandItem(), InteractionHand.MAIN_HAND,
			new BlockHitResult(Vec3.atCenterOf(target).add(0.0, 0.5, 0.0), Direction.UP, target, false));
	}

	private static ServerPlayer player(final GameTestHelper helper) {
		helper.setBlock(new BlockPos(1, 0, 3), Blocks.STONE);
		helper.setBlock(GROUND, Blocks.STONE);
		return TestPlayers.survival(helper, new BlockPos(1, 1, 3));
	}
}
