package dev.trashpanda.fromashes.test;

import com.mojang.serialization.JsonOps;
import dev.trashpanda.fromashes.baskets.Baskets;
import dev.trashpanda.fromashes.butchering.Butchering;
import dev.trashpanda.fromashes.climate.SeasonTime;
import dev.trashpanda.fromashes.core.Ashes;
import dev.trashpanda.fromashes.core.AshesConfig;
import dev.trashpanda.fromashes.cooking.Cooking;
import dev.trashpanda.fromashes.cooking.DyeBath;
import dev.trashpanda.fromashes.growing.Foliage;
import dev.trashpanda.fromashes.fire.Campfires;
import dev.trashpanda.fromashes.flax.Flax;
import dev.trashpanda.fromashes.growing.Growing;
import dev.trashpanda.fromashes.growing.Soil;
import dev.trashpanda.fromashes.growing.Stage;
import dev.trashpanda.fromashes.growing.YearlyPlant;
import dev.trashpanda.fromashes.kiln.Kilns;
import dev.trashpanda.fromashes.harvest.Harvesting;
import dev.trashpanda.fromashes.plants.FieldCropBlock;
import dev.trashpanda.fromashes.plants.FruitTree;
import dev.trashpanda.fromashes.plants.Planting;
import dev.trashpanda.fromashes.plants.Plants;
import dev.trashpanda.fromashes.preserving.Preserving;
import dev.trashpanda.fromashes.refining.Refining;
import dev.trashpanda.fromashes.tools.ToolItems;
import dev.trashpanda.fromashes.wounds.Wounds;
import net.fabricmc.fabric.api.event.player.UseBlockCallback;
import dev.trashpanda.fromashes.youngtrees.YoungTrees;
import net.fabricmc.fabric.api.gametest.v1.GameTest;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.Holder;
import net.minecraft.core.component.DataComponents;
import net.minecraft.core.registries.Registries;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.resources.ResourceKey;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.tags.BlockTags;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.item.DyeColor;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.crafting.CraftingInput;
import net.minecraft.world.item.crafting.RecipeType;
import net.minecraft.world.level.biome.Biome;
import net.minecraft.world.level.biome.Biomes;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.DoublePlantBlock;
import net.minecraft.world.level.block.LeavesBlock;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.properties.BlockStateProperties;
import net.minecraft.world.level.block.state.properties.DoubleBlockHalf;
import net.minecraft.world.level.levelgen.blockpredicates.BlockPredicate;
import net.minecraft.world.level.levelgen.placement.BlockPredicateFilter;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.Vec3;

import java.util.List;
import java.util.Map;
import java.util.stream.IntStream;

public class PlantTests {
	private static final String SPRING = "from-ashes-test:mid_spring";
	private static final String SUMMER = "from-ashes-test:midsummer";
	private static final String AUTUMN = "from-ashes-test:late_autumn";
	private static final String WINTER = "from-ashes-test:midwinter";
	private static final BlockPos PLACE = new BlockPos(3, 1, 3);

	/** Tests run anywhere in the world. This puts them all in the middle, between hot and cold. */
	public PlantTests() {
		AshesConfig.get().blocksFromHotToCold = Integer.MAX_VALUE;
	}

	/** From a plant in the wild to a field: dug up by hand, and planted again. */
	private static void startsAField(final GameTestHelper helper, final Block wild, final Item planted, final Block crop) {
		helper.setBlock(PLACE.below(), Blocks.GRASS_BLOCK);
		helper.setBlock(PLACE, wild);
		ServerPlayer player = TestPlayers.survival(helper, new BlockPos(1, 1, 1));
		player.gameMode.destroyBlock(helper.absolutePos(PLACE));
		helper.assertBlockPresent(Blocks.AIR, PLACE);
		helper.assertItemEntityPresent(planted, PLACE, 2.0);

		helper.setBlock(PLACE.below(), Blocks.FARMLAND);
		player.setItemInHand(InteractionHand.MAIN_HAND, new ItemStack(planted));
		BlockPos soil = helper.absolutePos(PLACE.below());
		helper.useBlock(PLACE.below(), player, new BlockHitResult(Vec3.atCenterOf(soil), Direction.UP, soil, false));
		helper.assertBlockPresent(crop, PLACE);
		helper.succeed();
	}

	@GameTest
	public void wildCarrotsStartAField(final GameTestHelper helper) {
		startsAField(helper, Plants.WILD_CARROTS, Items.CARROT, Blocks.CARROTS);
	}

	@GameTest
	public void wildPotatoesStartAField(final GameTestHelper helper) {
		startsAField(helper, Plants.WILD_POTATOES, Items.POTATO, Blocks.POTATOES);
	}

	@GameTest
	public void wildBeetrootStartsAField(final GameTestHelper helper) {
		startsAField(helper, Plants.WILD_BEETROOT, Items.BEETROOT_SEEDS, Blocks.BEETROOTS);
	}

	@GameTest
	public void wildCropsGrowWhereTheClimateSuitsThem(final GameTestHelper helper) {
		helper.assertTrue(grows(helper, "wild_carrots", Biomes.PLAINS) && !grows(helper, "wild_carrots", Biomes.DESERT), "carrots");
		helper.assertTrue(grows(helper, "wild_potatoes", Biomes.MEADOW) && !grows(helper, "wild_potatoes", Biomes.JUNGLE), "potatoes");
		helper.assertTrue(grows(helper, "wild_beetroot", Biomes.SAVANNA) && !grows(helper, "wild_beetroot", Biomes.SNOWY_PLAINS), "beetroot");
		helper.succeed();
	}

	@GameTest
	public void plantsOfVanillaKeepToTheirClimate(final GameTestHelper helper) {
		for (Holder<Biome> biome : helper.getLevel().registryAccess().lookupOrThrow(Registries.BIOME).listElements().toList()) {
			ResourceKey<Biome> key = biome.unwrapKey().orElseThrow();
			for (String patch : List.of("patch_pumpkin", "patch_melon", "patch_melon_sparse", "patch_sugar_cane", "patch_sugar_cane_swamp", "patch_sugar_cane_desert", "patch_sugar_cane_badlands")) {
				helper.assertTrue(!grows(helper, patch, key), patch + " in " + key);
			}
		}

		helper.assertTrue(grows(helper, "pumpkins", Biomes.SAVANNA) && !grows(helper, "pumpkins", Biomes.DESERT) && !grows(helper, "pumpkins", Biomes.SNOWY_SLOPES), "pumpkins");
		helper.assertTrue(grows(helper, "melons", Biomes.SAVANNA) && !grows(helper, "melons", Biomes.JUNGLE), "melons");
		helper.assertTrue(grows(helper, "sugar_canes", Biomes.RIVER) && !grows(helper, "sugar_canes", Biomes.FROZEN_RIVER) && grows(helper, "common_reed", Biomes.FROZEN_RIVER), "sugar cane and reed");
		// Rivers run through every climate. The test world is as warm as the middle.
		BlockPos bank = helper.absolutePos(PLACE);
		helper.setBlock(PLACE.below(), Blocks.GRASS_BLOCK);
		for (Direction side : Direction.Plane.HORIZONTAL) {
			helper.setBlock(PLACE.below().relative(side), Blocks.WATER);
		}

		var placed = helper.getLevel().registryAccess().lookupOrThrow(Registries.PLACED_FEATURE);
		for (String name : List.of("sugar_canes", "common_reed")) {
			BlockPredicate here = placed.getValueOrThrow(Ashes.key(Registries.PLACED_FEATURE, name)).placement().stream().filter(BlockPredicateFilter.class::isInstance)
				.map(filter -> BlockPredicateFilter.CODEC.codec().encodeStart(helper.getLevel().registryAccess().createSerializationContext(JsonOps.INSTANCE), (BlockPredicateFilter) filter).getOrThrow().getAsJsonObject().get("predicate"))
				.map(json -> BlockPredicate.CODEC.parse(helper.getLevel().registryAccess().createSerializationContext(JsonOps.INSTANCE), json).getOrThrow()).findFirst().orElseThrow();
			helper.assertTrue(here.test(helper.getLevel(), bank) == name.equals("common_reed"), name + " at ten degrees");
		}

		helper.succeed();
	}

	/** It stands in the water, is cut when it is dry, and comes again. */
	@GameTest(environment = WINTER)
	public void reedIsCutInWinter(final GameTestHelper helper) {
		helper.setBlock(PLACE.below(), Blocks.CLAY);
		helper.setBlock(PLACE, Plants.COMMON_REED.defaultBlockState().setValue(BlockStateProperties.WATERLOGGED, true));
		ServerPlayer player = TestPlayers.survival(helper, new BlockPos(1, 1, 1));
		letTimePass(helper);
		helper.assertBlockProperty(PLACE, YearlyPlant.STAGE, Stage.RIPE);
		helper.useBlock(PLACE, player);
		helper.assertItemEntityPresent(Plants.REEDS, PLACE, 2.0);
		letTimePass(helper);
		helper.assertBlockProperty(PLACE, YearlyPlant.STAGE, Stage.PICKED);
		helper.assertTrue(helper.getLevel().getFluidState(helper.absolutePos(PLACE)).isSource(), "the water is gone");
		BlockState reed = Plants.COMMON_REED.defaultBlockState();
		helper.setBlock(PLACE, Blocks.AIR);
		helper.assertTrue(!reed.canSurvive(helper.getLevel(), helper.absolutePos(PLACE)), "reed on dry land");
		helper.setBlock(PLACE.below().north(), Blocks.ICE);
		helper.assertTrue(reed.canSurvive(helper.getLevel(), helper.absolutePos(PLACE)), "no reed at a frozen river");
		craft(helper, Plants.THATCH.asItem(), Plants.REEDS, Plants.REEDS, Items.AIR, Plants.REEDS, Plants.REEDS);
		craft(helper, Items.ARROW, Items.FLINT, Items.AIR, Items.AIR, Plants.REEDS, Items.AIR, Items.AIR, Items.FEATHER);
		craft(helper, Kilns.BLOWPIPE, Plants.REEDS, Items.AIR, Items.AIR, Plants.REEDS, Items.AIR, Items.AIR, Items.CLAY_BALL);
		Item reeds = Plants.REEDS;
		craft(helper, Baskets.BASKET_ITEM, reeds, Items.AIR, reeds, reeds, Items.AIR, reeds, reeds, reeds, reeds);
		helper.succeed();
	}

	/** It holds on to a tree and goes up along it, but never into the open air. */
	@GameTest(maxTicks = 200)
	public void rattanClimbsTrees(final GameTestHelper helper) {
		helper.setBlock(PLACE.below(), Blocks.GRASS_BLOCK);
		helper.setBlock(PLACE, Plants.RATTAN);
		for (int y = 0; y < 3; y++) {
			helper.setBlock(PLACE.above(y).east(), Blocks.JUNGLE_LOG);
		}

		ServerLevel level = helper.getLevel();
		for (int tick = 0; tick < 400; tick++) {
			for (int y = 0; y < 6; y++) {
				BlockPos pos = helper.absolutePos(PLACE.above(y));
				level.getBlockState(pos).randomTick(level, pos, level.getRandom());
			}
		}

		helper.assertBlockPresent(Plants.RATTAN, PLACE.above(2));
		helper.assertBlockNotPresent(Plants.RATTAN, PLACE.above(3));
		craft(helper, Baskets.BASKET_ITEM, Plants.RATTAN.asItem(), Items.AIR, Plants.RATTAN.asItem(), Plants.RATTAN.asItem(), Items.AIR, Plants.RATTAN.asItem(), Plants.RATTAN.asItem(), Plants.RATTAN.asItem(), Plants.RATTAN.asItem());
		level.destroyBlock(helper.absolutePos(PLACE), true);
		helper.succeedWhen(() -> helper.assertBlockNotPresent(Plants.RATTAN, PLACE.above(2)));
	}

	/** A bunch of bananas, and leaves that make a roof. */
	@GameTest
	public void bananasRipenMoreThanOnceAYear(final GameTestHelper helper) {
		int ripe = 0;
		Stage last = Plants.BANANA_PLANT.rhythm().at(3.99F, 26.0F);
		for (float moment = 0.0F; moment < 4.0F; moment += 0.05F) {
			Stage now = Plants.BANANA_PLANT.rhythm().at(moment, 26.0F);
			ripe += now == Stage.RIPE && last != Stage.RIPE ? 1 : 0;
			last = now;
		}

		helper.assertTrue(ripe == 2, "ripe " + ripe + " times");
		craft(helper, Plants.THATCH.asItem(), Plants.BANANA_LEAVES, Plants.BANANA_LEAVES, Items.AIR, Plants.BANANA_LEAVES, Plants.BANANA_LEAVES);
		helper.assertTrue(Planting.sapling(new ItemStack(Plants.TARO_ROOT)) == Plants.TARO, "a taro root does not grow");
		helper.succeed();
	}

	private static ServerPlayer visitor(final GameTestHelper helper, final Block plant) {
		helper.setBlock(PLACE.below(), Blocks.GRASS_BLOCK);
		helper.setBlock(PLACE, plant);
		return TestPlayers.survival(helper, new BlockPos(1, 1, 1));
	}

	private static void letTimePass(final GameTestHelper helper) {
		ServerLevel level = helper.getLevel();
		BlockPos at = helper.absolutePos(PLACE);
		level.getBlockState(at).randomTick(level, at, level.getRandom());
	}

	@GameTest(environment = SPRING)
	public void nettlesArePickedYoungAndStayGone(final GameTestHelper helper) {
		ServerPlayer player = visitor(helper, Plants.NETTLES);
		helper.assertBlockProperty(PLACE, YearlyPlant.STAGE, Stage.RESTING);
		letTimePass(helper);
		helper.assertBlockProperty(PLACE, YearlyPlant.STAGE, Stage.YOUNG);
		helper.useBlock(PLACE, player);
		helper.assertItemEntityPresent(Plants.NETTLE_TOPS, PLACE, 2.0);
		letTimePass(helper);
		helper.assertBlockProperty(PLACE, YearlyPlant.STAGE, Stage.PICKED);
		helper.succeed();
	}

	@GameTest(environment = AUTUMN)
	public void nettleStalksGiveFibreInAutumn(final GameTestHelper helper) {
		ServerPlayer player = visitor(helper, Plants.NETTLES);
		letTimePass(helper);
		helper.useBlock(PLACE, player);
		helper.assertItemEntityPresent(Harvesting.PLANT_FIBRE, PLACE, 2.0);
		helper.assertItemEntityNotPresent(Plants.NETTLE_TOPS, PLACE, 2.0);
		helper.succeed();
	}

	@GameTest(environment = WINTER)
	public void roseHipsLastIntoWinter(final GameTestHelper helper) {
		ServerPlayer player = visitor(helper, Plants.WILD_ROSE);
		letTimePass(helper);
		helper.useBlock(PLACE, player);
		helper.assertItemEntityPresent(Plants.ROSE_HIPS, PLACE, 2.0);
		helper.succeed();
	}

	/** Picked last summer. Since then its season ended and another one began. */
	@GameTest(environment = SUMMER)
	public void aPickedPlantComesBackWhileNobodyLooks(final GameTestHelper helper) {
		visitor(helper, Plants.YARROW);
		helper.setBlock(PLACE, Plants.YARROW.defaultBlockState().setValue(YearlyPlant.STAGE, Stage.PICKED));
		ServerLevel level = helper.getLevel();
		long year = 4L * AshesConfig.get().daysPerSeason * SeasonTime.TICKS_PER_DAY;
		TestWorld.catchUp(level, level.getChunkAt(helper.absolutePos(PLACE)), level.getOverworldClockTime() - year);
		helper.assertBlockProperty(PLACE, YearlyPlant.STAGE, Stage.RIPE);
		helper.succeed();
	}

	/** Sown before its season, picked in it, and the field stays. */
	@GameTest(environment = SPRING)
	public void woadIsSownAndPickedInTheSameYear(final GameTestHelper helper) {
		sow(helper, Plants.WOAD.asItem(), Blocks.GRASS_BLOCK);
		helper.assertBlockPresent(Blocks.AIR, PLACE);
		ServerPlayer player = sow(helper, Plants.WOAD.asItem(), Blocks.FARMLAND);
		helper.assertBlockProperty(PLACE, YearlyPlant.STAGE, Stage.PICKED);
		letTimePass(helper);
		helper.assertBlockProperty(PLACE, YearlyPlant.STAGE, Stage.GREEN);
		player.setItemInHand(InteractionHand.MAIN_HAND, ItemStack.EMPTY);
		helper.setBlock(PLACE, Plants.WOAD.defaultBlockState().setValue(YearlyPlant.STAGE, Stage.RIPE));
		helper.useBlock(PLACE, player);
		helper.assertItemEntityPresent(Plants.WOAD_LEAVES, PLACE, 2.0);
		helper.assertBlockPresent(Plants.WOAD, PLACE);
		helper.succeed();
	}

	/** The test world is mild, and madder needs the south. */
	@GameTest(environment = AUTUMN)
	public void madderBearsNothingWhereItIsTooCold(final GameTestHelper helper) {
		visitor(helper, Plants.MADDER);
		letTimePass(helper);
		helper.assertBlockProperty(PLACE, YearlyPlant.STAGE, Stage.RESTING);
		helper.succeed();
	}

	@GameTest
	public void dyePlantsGiveTheirColours(final GameTestHelper helper) {
		helper.assertTrue(DyeBath.color(new ItemStack(Plants.WOAD_LEAVES)) == DyeColor.BLUE, "woad");
		helper.assertTrue(DyeBath.color(new ItemStack(Plants.WELD_STALKS)) == DyeColor.YELLOW, "weld");
		helper.assertTrue(DyeBath.color(new ItemStack(Plants.MADDER_ROOTS)) == DyeColor.RED, "madder");
		helper.succeed();
	}

	private static ServerPlayer sow(final GameTestHelper helper, final Item seeds, final Block ground) {
		helper.setBlock(PLACE.below(), ground);
		ServerPlayer player = TestPlayers.survival(helper, new BlockPos(1, 1, 1));
		player.setItemInHand(InteractionHand.MAIN_HAND, new ItemStack(seeds));
		BlockPos soil = helper.absolutePos(PLACE.below());
		helper.useBlock(PLACE.below(), player, new BlockHitResult(Vec3.atCenterOf(soil).add(0.0, 0.5, 0.0), Direction.UP, soil, false));
		return player;
	}

	/** Leaves next to a log, at a spot that bears. */
	private static BlockPos crown(final GameTestHelper helper, final FruitTree tree, final Stage stage) {
		for (BlockPos pos : BlockPos.betweenClosed(new BlockPos(1, 2, 1), new BlockPos(6, 5, 6))) {
			BlockState leaves = tree.leaves().defaultBlockState().setValue(LeavesBlock.DISTANCE, 1).setValue(YearlyPlant.STAGE, stage);
			if (tree.leaves().bears(leaves, helper.absolutePos(pos))) {
				helper.setBlock(pos.below(), Blocks.OAK_LOG);
				helper.setBlock(pos, leaves);
				return pos.immutable();
			}
		}

		throw helper.assertionException("nothing bears here");
	}

	private static void letTimePass(final GameTestHelper helper, final BlockPos pos) {
		ServerLevel level = helper.getLevel();
		BlockPos at = helper.absolutePos(pos);
		level.getBlockState(at).randomTick(level, at, level.getRandom());
	}

	@GameTest(environment = AUTUMN)
	public void applesArePickedFromTheTree(final GameTestHelper helper) {
		BlockPos leaves = crown(helper, Plants.APPLE, Stage.GREEN);
		letTimePass(helper, leaves);
		helper.assertBlockProperty(leaves, YearlyPlant.STAGE, Stage.RIPE);
		helper.useBlock(leaves, TestPlayers.survival(helper, new BlockPos(1, 1, 1)));
		helper.assertItemEntityPresent(Items.APPLE, leaves, 2.0);
		letTimePass(helper, leaves);
		helper.assertBlockProperty(leaves, YearlyPlant.STAGE, Stage.PICKED);
		helper.succeed();
	}

	/** With leaves on every side but the one it is picked from. */
	@GameTest(environment = AUTUMN)
	public void aPickedAppleComesToYou(final GameTestHelper helper) {
		BlockState ripe = Plants.APPLE.leaves().defaultBlockState().setValue(LeavesBlock.DISTANCE, 1).setValue(YearlyPlant.STAGE, Stage.RIPE);
		BlockPos fruit = BlockPos.betweenClosedStream(new BlockPos(2, 4, 2), new BlockPos(5, 5, 5)).filter(pos -> Plants.APPLE.leaves().bears(ripe, helper.absolutePos(pos))).map(BlockPos::immutable)
			.findFirst().orElseThrow(() -> helper.assertionException("nothing bears here"));
		for (Direction side : Direction.values()) {
			if (side != Direction.DOWN) {
				helper.setBlock(fruit.relative(side), Blocks.OAK_LEAVES);
			}
		}

		BlockPos feet = new BlockPos(fruit.getX() - 1, 1, fruit.getZ() - 1);
		BlockPos.betweenClosed(feet.offset(-1, -1, -1), feet.offset(1, -1, 1)).forEach(pos -> helper.setBlock(pos, Blocks.STONE));
		helper.setBlock(fruit, ripe);
		ServerPlayer player = TestPlayers.survival(helper, feet);
		BlockPos at = helper.absolutePos(fruit);
		helper.useBlock(fruit, player, new BlockHitResult(Vec3.atCenterOf(at).add(0.0, -0.4, 0.0), Direction.DOWN, at, false));
		ItemEntity apple = helper.getLevel().getEntitiesOfClass(ItemEntity.class, helper.getBounds(), item -> item.getItem().is(Items.APPLE)).stream()
			.findFirst().orElseThrow(() -> helper.assertionException("no apple"));
		helper.assertTrue(apple.getY() < at.getY(), "it is in the leaves");
		helper.runAfterDelay(20, () -> {
			helper.assertTrue(apple.position().distanceTo(player.position()) < 2.0, "it lies at " + apple.position() + " and not at " + player.position());
			helper.succeed();
		});
	}

	/** Vanilla lets it fall, and it hangs as high as fruit does. */
	@GameTest
	public void brokenCocoaComesToYou(final GameTestHelper helper) {
		BlockPos pod = new BlockPos(4, 4, 4);
		helper.setBlock(pod.north(), Blocks.JUNGLE_LOG);
		helper.setBlock(pod, Blocks.COCOA);
		ServerPlayer player = TestPlayers.survival(helper, new BlockPos(2, 1, 4));
		player.gameMode.destroyBlock(helper.absolutePos(pod));
		ItemEntity beans = helper.getLevel().getEntitiesOfClass(ItemEntity.class, helper.getBounds(), item -> item.getItem().is(Items.COCOA_BEANS)).stream()
			.findFirst().orElseThrow(() -> helper.assertionException("no beans"));
		helper.assertTrue(beans.getDeltaMovement().x < -0.1, "it moves by " + beans.getDeltaMovement());
		helper.succeed();
	}

	@GameTest(environment = AUTUMN)
	public void aTreeWithoutBlossomBearsNothing(final GameTestHelper helper) {
		BlockPos leaves = crown(helper, Plants.HAZEL, Stage.RESTING);
		letTimePass(helper, leaves);
		helper.assertBlockProperty(leaves, YearlyPlant.STAGE, Stage.RESTING);
		helper.succeed();
	}

	/** Nobody was there for a year: it blossomed and bore, and there is fruit again. */
	@GameTest(environment = AUTUMN)
	public void anAppleTreeKeepsItsYearWhileNobodyLooks(final GameTestHelper helper) {
		BlockPos leaves = crown(helper, Plants.APPLE, Stage.PICKED);
		ServerLevel level = helper.getLevel();
		long year = 4L * AshesConfig.get().daysPerSeason * SeasonTime.TICKS_PER_DAY;
		TestWorld.catchUp(level, level.getChunkAt(helper.absolutePos(leaves)), level.getOverworldClockTime() - year);
		helper.assertBlockProperty(leaves, YearlyPlant.STAGE, Stage.RIPE);
		helper.succeed();
	}

	@GameTest(environment = AUTUMN)
	public void fruitAndNutsGrowIntoTheirTrees(final GameTestHelper helper) {
		plants(helper, Items.APPLE, Plants.APPLE.sapling());
		plants(helper, Plants.HAZELNUTS, Plants.HAZEL.sapling());
		plants(helper, Plants.PEARS, Plants.PEAR.sapling());
		plants(helper, Plants.CHERRIES, Plants.CHERRY.sapling());
		plants(helper, Plants.PLUMS, Plants.PLUM.sapling());
		plants(helper, Plants.WALNUTS, Plants.WALNUT.sapling());
		plants(helper, Plants.FIGS, Plants.FIG.sapling());
		plants(helper, Plants.OLIVES, Plants.OLIVE.sapling());
		plants(helper, Plants.DATES, Plants.DATE.sapling());
		helper.succeed();
	}

	@GameTest
	public void onlyAPalmGrowsInSand(final GameTestHelper helper) {
		helper.setBlock(PLACE.below(), Blocks.SAND);
		for (FruitTree tree : FruitTree.all()) {
			helper.assertTrue(tree.sapling().defaultBlockState().canSurvive(helper.getLevel(), helper.absolutePos(PLACE)) == (tree == Plants.DATE), tree.name());
		}

		helper.succeed();
	}

	/** Cherries are over long before the pears are ripe. */
	@GameTest(environment = SUMMER)
	public void cherriesComeFirst(final GameTestHelper helper) {
		BlockPos leaves = crown(helper, Plants.CHERRY, Stage.GREEN);
		letTimePass(helper, leaves);
		helper.assertBlockProperty(leaves, YearlyPlant.STAGE, Stage.RIPE);
		leaves = crown(helper, Plants.PEAR, Stage.GREEN);
		letTimePass(helper, leaves);
		helper.assertBlockProperty(leaves, YearlyPlant.STAGE, Stage.GREEN);
		helper.succeed();
	}

	@GameTest(environment = AUTUMN)
	public void walnutsComeWithHullsThatDyeBrown(final GameTestHelper helper) {
		BlockPos leaves = crown(helper, Plants.WALNUT, Stage.RIPE);
		helper.useBlock(leaves, TestPlayers.survival(helper, new BlockPos(1, 1, 1)));
		helper.assertItemEntityPresent(Plants.WALNUTS, leaves, 2.0);
		helper.assertItemEntityPresent(Plants.WALNUT_HULLS, leaves, 2.0);
		helper.assertTrue(DyeBath.color(new ItemStack(Plants.WALNUT_HULLS)) == DyeColor.BROWN, "hulls");
		helper.assertTrue(DyeBath.color(new ItemStack(Plants.WALNUTS)) == null, "the nut itself is food");
		helper.succeed();
	}

	/** The test world has a year of 10 degrees. */
	@GameTest(environment = AUTUMN)
	public void southernTreesBearNothingWhereItIsTooCold(final GameTestHelper helper) {
		for (FruitTree tree : List.of(Plants.FIG, Plants.OLIVE, Plants.DATE)) {
			BlockPos leaves = crown(helper, tree, Stage.GREEN);
			letTimePass(helper, leaves);
			helper.assertBlockProperty(leaves, YearlyPlant.STAGE, Stage.RESTING);
		}

		helper.succeed();
	}

	@GameTest
	public void olivesNeedSaltOrAHammer(final GameTestHelper helper) {
		helper.assertTrue(!new ItemStack(Plants.OLIVES).has(DataComponents.FOOD), "raw olives are bitter");
		craft(helper, Plants.SALTED_OLIVES, Plants.OLIVES, Cooking.SALT);
		craft(helper, Plants.OIL, Items.BOWL, Plants.OLIVES, Plants.OLIVES, Plants.OLIVES, Plants.OLIVES, ToolItems.HAMMER);
		helper.succeed();
	}

	private static void craft(final GameTestHelper helper, final Item result, final Item... items) {
		ServerLevel level = helper.getLevel();
		CraftingInput input = CraftingInput.of(3, 3, IntStream.range(0, 9).mapToObj(slot -> slot < items.length ? new ItemStack(items[slot]) : ItemStack.EMPTY).toList());
		ItemStack made = level.recipeAccess().getRecipeFor(RecipeType.CRAFTING, input, level).orElseThrow(() -> helper.assertionException("no recipe for " + result)).value().assemble(input);
		helper.assertTrue(made.is(result), "made " + made);
	}

	@GameTest(environment = WINTER)
	public void olivesAndPalmsStayGreen(final GameTestHelper helper) {
		for (FruitTree tree : FruitTree.all()) {
			helper.assertTrue(tree.leaves().defaultBlockState().is(Foliage.SHEDS) != tree.evergreen(), tree.name());
		}

		helper.succeed();
	}

	@GameTest(environment = AUTUMN)
	public void everyFruitTreeGrowsUp(final GameTestHelper helper) {
		ServerLevel level = helper.getLevel();
		BlockPos at = helper.absolutePos(PLACE);
		for (FruitTree tree : FruitTree.all()) {
			BlockPos.betweenClosed(new BlockPos(0, 1, 0), new BlockPos(7, 14, 7)).forEach(pos -> level.setBlock(helper.absolutePos(pos), Blocks.AIR.defaultBlockState(), Block.UPDATE_CLIENTS | Block.UPDATE_KNOWN_SHAPE));
			helper.setBlock(PLACE.below(), Blocks.GRASS_BLOCK);
			helper.setBlock(PLACE, tree.sapling());
			for (int step = 0; step < 40 && level.getBlockState(at).is(tree.sapling()); step++) {
				tree.sapling().advanceTree(level, at, level.getBlockState(at), level.getRandom());
			}

			for (int step = 0; step < 20 && level.getBlockState(at).is(YoungTrees.TRUNK); step++) {
				YoungTrees.growUp(level, at, level.getRandom());
			}

			helper.assertTrue(level.getBlockState(at).is(BlockTags.LOGS), tree.name() + " did not grow");
			int leaves = 0;
			// The plot has walls, and a branch beyond them hangs on nothing.
			for (BlockPos pos : BlockPos.betweenClosed(at.offset(-3, 0, -3), at.offset(4, 14, 4))) {
				BlockState state = level.getBlockState(pos);
				if (state.is(tree.leaves())) {
					leaves++;
					helper.assertTrue(state.getValue(YearlyPlant.STAGE) == Stage.RESTING, tree.name() + " bears in its first autumn");
					helper.assertTrue(state.getValue(LeavesBlock.DISTANCE) < LeavesBlock.DECAY_DISTANCE, tree.name() + " loses its leaves");
				}
			}

			helper.assertTrue(leaves > 10, tree.name() + " has " + leaves + " leaves");
		}

		helper.succeed();
	}

	@GameTest(environment = AUTUMN)
	public void applesNoLongerGrowOnOaks(final GameTestHelper helper) {
		ServerLevel level = helper.getLevel();
		for (int i = 0; i < 1000; i++) {
			helper.assertTrue(Block.getDrops(Blocks.OAK_LEAVES.defaultBlockState(), level, helper.absolutePos(PLACE), null, null, ItemStack.EMPTY).stream().noneMatch(drop -> drop.is(Items.APPLE)), "an apple from an oak");
		}

		helper.succeed();
	}

	@GameTest
	public void grassHidesNoSeeds(final GameTestHelper helper) {
		ServerLevel level = helper.getLevel();
		for (Block grass : List.of(Blocks.SHORT_GRASS, Blocks.FERN, Blocks.TALL_GRASS, Blocks.LARGE_FERN)) {
			helper.setBlock(PLACE.below(), Blocks.GRASS_BLOCK);
			helper.setBlock(PLACE, grass);
			if (grass instanceof DoublePlantBlock) {
				helper.setBlock(PLACE.above(), grass.defaultBlockState().setValue(DoublePlantBlock.HALF, DoubleBlockHalf.UPPER));
			}

			for (int i = 0; i < 200; i++) {
				helper.assertTrue(Block.getDrops(helper.getBlockState(PLACE), level, helper.absolutePos(PLACE), null, null, ItemStack.EMPTY).isEmpty(), "something in " + grass);
			}
		}

		helper.succeed();
	}

	@GameTest(environment = SUMMER)
	public void wildWheatStartsAField(final GameTestHelper helper) {
		ServerPlayer player = visitor(helper, Plants.WILD_WHEAT);
		helper.setBlock(PLACE, Plants.WILD_WHEAT.defaultBlockState().setValue(YearlyPlant.STAGE, Stage.GREEN));
		helper.useBlock(PLACE, player);
		helper.assertItemEntityNotPresent(Items.WHEAT_SEEDS, PLACE, 2.0);
		letTimePass(helper);
		helper.assertBlockProperty(PLACE, YearlyPlant.STAGE, Stage.RIPE);
		helper.useBlock(PLACE, player);
		helper.assertItemEntityPresent(Items.WHEAT_SEEDS, PLACE, 2.0);
		helper.assertBlockPresent(Plants.WILD_WHEAT, PLACE);
		helper.setBlock(PLACE, Blocks.AIR);
		sow(helper, Items.WHEAT_SEEDS, Blocks.FARMLAND);
		helper.assertBlockPresent(Blocks.WHEAT, PLACE);
		helper.succeed();
	}

	/** The wild plant gives a little, and that is sown and gives more. */
	@GameTest(environment = SUMMER)
	public void wildCropsBecomeFields(final GameTestHelper helper) {
		ServerLevel level = helper.getLevel();
		Map<Block, Item> crops = Map.of(Plants.WILD_BARLEY, Plants.BARLEY, Plants.WILD_MILLET, Plants.MILLET, Plants.WILD_PEAS, Plants.PEAS, Plants.WILD_LENTILS, Plants.LENTILS, Plants.WILD_YAM, Plants.YAM);
		crops.forEach((wild, item) -> {
			BlockState ripe = wild instanceof YearlyPlant ? wild.defaultBlockState().setValue(YearlyPlant.STAGE, Stage.RIPE) : wild.defaultBlockState();
			helper.assertTrue(count(level, ripe, item) >= 1, "nothing on wild " + item);
			helper.setBlock(PLACE, Blocks.AIR);
			sow(helper, item, Blocks.GRASS_BLOCK);
			helper.assertBlockPresent(Blocks.AIR, PLACE);
			sow(helper, item, Blocks.FARMLAND);
			BlockState sown = helper.getBlockState(PLACE);
			helper.assertTrue(sown.getBlock() instanceof FieldCropBlock crop && sown.is(Growing.SEASONAL) && crop.asItem() == item, item + " was not sown");
			helper.assertTrue(count(level, sown, item) == 1, item + " is lost when it is pulled out early");
			helper.assertTrue(count(level, ((FieldCropBlock) sown.getBlock()).getStateForAge(7), item) >= 2, "too little " + item);
		});
		helper.succeed();
	}

	private static int count(final ServerLevel level, final BlockState state, final Item item) {
		return Block.getDrops(state, level, BlockPos.ZERO, null, null, ItemStack.EMPTY).stream().filter(drop -> drop.is(item)).mapToInt(ItemStack::getCount).sum();
	}

	@GameTest(environment = WINTER)
	public void kaleIsPickedInTheSnow(final GameTestHelper helper) {
		ServerPlayer player = visitor(helper, Plants.KALE);
		letTimePass(helper);
		helper.useBlock(PLACE, player);
		helper.assertItemEntityPresent(Plants.KALE_LEAVES, PLACE, 2.0);
		helper.assertItemEntityPresent(Plants.KALE.asItem(), PLACE, 2.0);
		helper.succeed();
	}

	@GameTest(environment = WINTER)
	public void frostKillsMilletButNotBarley(final GameTestHelper helper) {
		ServerLevel level = helper.getLevel();
		for (Item item : List.of(Plants.MILLET, Plants.BARLEY)) {
			helper.setBlock(PLACE, Blocks.AIR);
			sow(helper, item, Blocks.FARMLAND);
			Growing.mayGrow(helper.getBlockState(PLACE), level, helper.absolutePos(PLACE), level.getRandom());
			helper.assertTrue(helper.getBlockState(PLACE).is(Growing.WITHERED) == (item == Plants.MILLET), item.toString());
		}

		helper.succeed();
	}

	@GameTest
	public void barleyAndMilletAreGroundToFlour(final GameTestHelper helper) {
		for (Item grain : List.of(Plants.BARLEY, Plants.MILLET)) {
			helper.assertTrue(Refining.strike(new ItemStack(grain)).result() == Cooking.FLOUR, grain.toString());
		}

		helper.succeed();
	}

	/** One field of peas, and the next crop there grows faster. */
	@GameTest(environment = SUMMER)
	public void peasFeedTheSoil(final GameTestHelper helper) {
		ServerLevel level = helper.getLevel();
		BlockPos soil = helper.absolutePos(PLACE.below());
		for (Item item : List.of(Plants.BARLEY, Plants.PEAS)) {
			helper.setBlock(PLACE, Blocks.AIR);
			ServerPlayer player = sow(helper, item, Blocks.FARMLAND);
			helper.setBlock(PLACE, ((FieldCropBlock) helper.getBlockState(PLACE).getBlock()).getStateForAge(7));
			player.gameMode.destroyBlock(helper.absolutePos(PLACE));
			helper.assertTrue(Soil.isRich(level, soil, level.getOverworldClockTime()) == (item == Plants.PEAS), item.toString());
		}

		helper.succeed();
	}

	@GameTest
	public void seedsAndNutsGiveOil(final GameTestHelper helper) {
		craft(helper, Plants.OIL, Items.BOWL, Plants.WALNUTS, Plants.HAZELNUTS, Plants.WALNUTS, Plants.OLIVES, ToolItems.HAMMER);
		Item seeds = Plants.WELD.asItem();
		craft(helper, Plants.OIL, Items.BOWL, seeds, seeds, Flax.SEEDS, seeds, seeds, seeds, ToolItems.HAMMER);
		helper.succeed();
	}

	/** What the frost leaves over. */
	@GameTest(environment = WINTER)
	public void theColdLandFeedsYouInWinter(final GameTestHelper helper) {
		Map<Block, Item> winter = Map.of(Plants.LINGONBERRY, Plants.LINGONBERRIES, Plants.ICELAND_MOSS, Plants.MOSS, Plants.CATTAIL, Plants.CATTAIL_ROOTS, Plants.HEATHER, Plants.HEATHER_TWIGS);
		winter.forEach((plant, item) -> {
			ServerPlayer player = visitor(helper, plant);
			letTimePass(helper);
			helper.useBlock(PLACE, player);
			helper.assertItemEntityPresent(item, PLACE, 2.0);
			helper.assertBlockProperty(PLACE, YearlyPlant.STAGE, Stage.PICKED);
		});
		visitor(helper, Plants.BILBERRY);
		letTimePass(helper);
		helper.assertBlockProperty(PLACE, YearlyPlant.STAGE, Stage.RESTING);
		helper.succeed();
	}

	@GameTest(environment = SUMMER)
	public void aCactusBearsInSummer(final GameTestHelper helper) {
		helper.assertTrue(count(helper.getLevel(), Blocks.CACTUS_FLOWER.defaultBlockState(), Plants.PRICKLY_PEAR) > 0, "no fruit");
		helper.succeed();
	}

	@GameTest(environment = SPRING)
	public void aCactusOnlyFlowersInSpring(final GameTestHelper helper) {
		helper.assertTrue(count(helper.getLevel(), Blocks.CACTUS_FLOWER.defaultBlockState(), Items.CACTUS_FLOWER) == 1, "no flower");
		helper.succeed();
	}

	@GameTest
	public void theNewPlantsAreGoodForSomething(final GameTestHelper helper) {
		craft(helper, Plants.PEMMICAN, Preserving.DRIED_MEAT, Butchering.FAT, Plants.LINGONBERRIES);
		craft(helper, Items.DYE.pick(DyeColor.PURPLE), Plants.BILBERRIES, Plants.BILBERRIES);
		craft(helper, Items.DYE.pick(DyeColor.MAGENTA), Plants.PRICKLY_PEAR, Plants.PRICKLY_PEAR);
		craft(helper, Wounds.POULTICE, Wounds.BANDAGE, Plants.ALOE_LEAF);
		helper.assertTrue(DyeBath.color(new ItemStack(Plants.HEATHER_TWIGS)) == DyeColor.ORANGE, "heather");
		helper.assertTrue(new ItemStack(Plants.CATTAIL_FLUFF).is(Campfires.TINDER), "fluff");
		helper.assertTrue(Refining.strike(new ItemStack(Plants.CATTAIL_ROOTS)).result() == Cooking.FLOUR, "roots");
		helper.succeed();
	}

	@GameTest
	public void flowersOfVanillaAreGoodForSomething(final GameTestHelper helper) {
		craft(helper, Plants.OIL, ToolItems.HAMMER, Items.BOWL, Items.SUNFLOWER, Items.SUNFLOWER, Items.SUNFLOWER, Items.SUNFLOWER);
		craft(helper, Plants.OIL, ToolItems.HAMMER, Items.BOWL, Items.POPPY, Items.POPPY, Items.POPPY, Items.POPPY, Items.POPPY, Items.POPPY);
		craft(helper, Plants.TULIP_BULB, ToolItems.KNIFE, Items.PINK_TULIP);
		craft(helper, Items.TIPPED_ARROW, Items.LILY_OF_THE_VALLEY, Items.ARROW, Items.ARROW, Items.ARROW, Items.ARROW);
		helper.succeed();
	}

	private static int acorns(final GameTestHelper helper) {
		ServerLevel level = helper.getLevel();
		int acorns = 0;
		for (int i = 0; i < 200; i++) {
			acorns += (int) Block.getDrops(Blocks.OAK_LEAVES.defaultBlockState(), level, helper.absolutePos(PLACE), null, null, ItemStack.EMPTY).stream().filter(drop -> drop.is(Plants.ACORN)).count();
		}

		return acorns;
	}

	@GameTest(environment = AUTUMN)
	public void oaksHaveAcornsInAutumn(final GameTestHelper helper) {
		int acorns = acorns(helper);
		helper.assertTrue(acorns > 10 && acorns < 60, acorns + " acorns from 200 leaves");
		helper.succeed();
	}

	@GameTest(environment = SPRING)
	public void oaksHaveNoAcornsInSpring(final GameTestHelper helper) {
		helper.assertTrue(acorns(helper) == 0, "acorns in spring");
		helper.succeed();
	}

	@GameTest
	public void anAcornGrowsIntoAnOak(final GameTestHelper helper) {
		plants(helper, Plants.ACORN, Blocks.OAK_SAPLING);
		helper.succeed();
	}

	private static void plants(final GameTestHelper helper, final Item fruit, final Block sapling) {
		helper.setBlock(PLACE, Blocks.AIR);
		helper.setBlock(PLACE.below(), Blocks.GRASS_BLOCK);
		ServerPlayer player = TestPlayers.survival(helper, new BlockPos(1, 1, 1));
		player.setItemInHand(InteractionHand.MAIN_HAND, new ItemStack(fruit));
		BlockPos soil = helper.absolutePos(PLACE.below());
		BlockHitResult top = new BlockHitResult(Vec3.atCenterOf(soil).add(0.0, 0.5, 0.0), Direction.UP, soil, false);
		if (new ItemStack(fruit).has(DataComponents.FOOD)) {
			UseBlockCallback.EVENT.invoker().interact(player, helper.getLevel(), InteractionHand.MAIN_HAND, top);
			helper.assertBlockPresent(Blocks.AIR, PLACE);
			TestPlayers.sneak(player);
		}

		UseBlockCallback.EVENT.invoker().interact(player, helper.getLevel(), InteractionHand.MAIN_HAND, top);
		helper.assertBlockPresent(sapling, PLACE);
		helper.assertTrue(player.getMainHandItem().isEmpty(), "planting costs nothing");
	}

	private static boolean grows(final GameTestHelper helper, final String feature, final ResourceKey<Biome> biome) {
		return helper.getLevel().registryAccess().lookupOrThrow(Registries.BIOME).getOrThrow(biome).value().getGenerationSettings().features().stream()
			.flatMap(step -> step.stream()).anyMatch(placed -> placed.unwrapKey().orElseThrow().identifier().getPath().equals(feature));
	}
}
