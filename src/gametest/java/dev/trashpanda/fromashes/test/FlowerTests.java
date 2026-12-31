package dev.trashpanda.fromashes.test;

import dev.trashpanda.fromashes.climate.Season;
import dev.trashpanda.fromashes.climate.SeasonTime;
import dev.trashpanda.fromashes.cooking.DyeBath;
import dev.trashpanda.fromashes.core.AshesConfig;
import dev.trashpanda.fromashes.food.Freshness;
import dev.trashpanda.fromashes.food.Spoiling;
import dev.trashpanda.fromashes.growing.Flowers;
import dev.trashpanda.fromashes.growing.Stage;
import dev.trashpanda.fromashes.growing.YearlyPlant;
import dev.trashpanda.fromashes.plants.CutFlowers;
import dev.trashpanda.fromashes.plants.Plants;
import dev.trashpanda.fromashes.preserving.Preserving;
import dev.trashpanda.fromashes.preserving.RackBlockEntity;
import net.fabricmc.fabric.api.gametest.v1.GameTest;
import net.minecraft.core.BlockPos;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.util.ProblemReporter;
import net.minecraft.world.attribute.EnvironmentAttributes;
import net.minecraft.world.entity.EntityTypes;
import net.minecraft.world.entity.animal.bee.Bee;
import net.minecraft.world.item.DyeColor;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.DoublePlantBlock;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.properties.DoubleBlockHalf;
import net.minecraft.world.level.storage.TagValueInput;
import net.minecraft.world.phys.Vec3;

import java.util.List;

public class FlowerTests {
	private static final String SUMMER = "from-ashes-test:midsummer";
	private static final String WINTER = "from-ashes-test:midwinter";
	private static final String END_OF_WINTER = "from-ashes-test:end_of_winter";
	private static final long DAY = SeasonTime.TICKS_PER_DAY;
	private static final BlockPos PLACE = new BlockPos(3, 1, 3);

	/** Tests run anywhere in the world. This puts them all in the middle, between hot and cold. */
	public FlowerTests() {
		AshesConfig.get().blocksFromHotToCold = Integer.MAX_VALUE;
	}

	private static ServerPlayer visitor(final GameTestHelper helper) {
		ServerPlayer player = TestPlayers.survival(helper, new BlockPos(1, 1, 1));
		player.setItemInHand(InteractionHand.MAIN_HAND, ItemStack.EMPTY);
		helper.setBlock(PLACE.below(), Blocks.GRASS_BLOCK);
		helper.setBlock(PLACE, Blocks.POPPY);
		return player;
	}

	@GameTest(environment = SUMMER)
	public void aFlowerIsPickedInSummer(final GameTestHelper helper) {
		visitor(helper).gameMode.destroyBlock(helper.absolutePos(PLACE));
		helper.assertItemEntityPresent(Items.POPPY, PLACE, 2.0);
		helper.succeed();
	}

	/** The flower is still there, so that it can bloom again. */
	@GameTest(environment = WINTER)
	public void aWitheredFlowerIsOnlyDryStalks(final GameTestHelper helper) {
		ServerPlayer player = visitor(helper);
		helper.useBlock(PLACE, player);
		helper.assertBlockPresent(Blocks.POPPY, PLACE);
		player.gameMode.destroyBlock(helper.absolutePos(PLACE));
		helper.assertBlockPresent(Blocks.AIR, PLACE);
		helper.assertItemEntityCountIs(Items.POPPY, PLACE, 2.0, 0);
		helper.assertItemEntityCountIs(CutFlowers.DRY_STALKS, PLACE, 2.0, 1);
		helper.succeed();
	}

	/** No meadow changes in one step, and nothing that has gone comes back before spring. */
	@GameTest
	public void aMeadowWithersOneByOne(final GameTestHelper helper) {
		BlockState poppy = Blocks.POPPY.defaultBlockState();
		int all = 48 * 48;
		int before = 0;
		int steps = 0;
		// From the start of autumn to the start of winter, and then to the middle of spring.
		for (long clock = 24 * DAY; clock <= 54 * DAY; clock += Flowers.STEP) {
			SeasonTime time = SeasonTime.at(clock, 12, Season.SPRING);
			int withered = 0;
			for (BlockPos pos : BlockPos.betweenClosed(0, 64, 0, 47, 64, 47)) {
				withered += Flowers.at(time, poppy, pos) == Flowers.Bloom.WITHERED ? 1 : 0;
			}

			helper.assertTrue(Math.abs(withered - before) < 0.3F * all, Math.abs(withered - before) + " of " + all + " change on day " + clock / (double) DAY);
			helper.assertTrue(clock > 40 * DAY || withered >= before, "some bloom again on day " + clock / (double) DAY);
			helper.assertTrue(clock != 42 * DAY || withered == all, "some bloom in midwinter");
			steps += withered == before ? 0 : 1;
			before = withered;
		}

		helper.assertTrue(before == 0, before + " are still withered in spring");
		helper.assertTrue(steps >= 12, "all in " + steps + " steps");
		SeasonTime winter = SeasonTime.at(42 * DAY, 12, Season.SPRING);
		helper.assertTrue(Flowers.at(winter, Blocks.SUNFLOWER.defaultBlockState(), PLACE)
			== Flowers.at(winter, Blocks.SUNFLOWER.defaultBlockState().setValue(DoublePlantBlock.HALF, DoubleBlockHalf.UPPER), PLACE.above()), "half a sunflower");
		helper.succeed();
	}

	/** Bees pass by a withered flower, and find the one that blooms. */
	@GameTest(environment = END_OF_WINTER, maxTicks = 400)
	public void beesFindTheFirstFlower(final GameTestHelper helper) {
		visitor(helper);
		BlockPos early = new BlockPos(6, 1, 6);
		helper.setBlock(early.below(), Blocks.GRASS_BLOCK);
		helper.setBlock(early, Plants.SNOWDROP.defaultBlockState().setValue(YearlyPlant.STAGE, Stage.RIPE));
		Bee bee = helper.spawn(EntityTypes.BEE, PLACE.above());
		helper.succeedWhen(() -> helper.assertTrue(helper.absolutePos(early).equals(bee.getSavedFlowerPos()), "it goes to " + bee.getSavedFlowerPos()));
	}

	@GameTest(environment = WINTER)
	public void beesStayHomeInTheCold(final GameTestHelper helper) {
		var bees = helper.getLevel().environmentAttributes();
		helper.assertTrue(bees.getValue(EnvironmentAttributes.BEES_STAY_IN_HIVE, helper.absoluteVec(Vec3.atCenterOf(PLACE))), "bees fly in midwinter");
		helper.assertTrue(!Bee.attractsBees(Plants.CHRISTMAS_ROSE.defaultBlockState()), "leaves alone draw bees");
		helper.succeed();
	}

	/** From the meadow to the rack to the pot, for every flower that gives a colour. */
	@GameTest(environment = SUMMER, maxTicks = 100)
	public void flowersDryAndKeepTheirColour(final GameTestHelper helper) {
		ServerPlayer player = TestPlayers.survival(helper, new BlockPos(1, 1, 1));
		helper.assertTrue(DyeBath.color(new ItemStack(Items.BLUE_ORCHID)) == null, "a blue orchid is just a flower");
		CutFlowers.DRIED.forEach((color, dried) -> helper.assertTrue(DyeBath.color(new ItemStack(dried)) == color, "no " + color + " in " + dried));
		helper.setBlock(PLACE.below(), Blocks.STONE);
		helper.setBlock(PLACE, Preserving.RACK);
		for (var flower : List.of(Items.POPPY, Items.CORNFLOWER, Items.SUNFLOWER, Plants.SNOWDROP.asItem())) {
			player.setItemInHand(InteractionHand.MAIN_HAND, new ItemStack(flower));
			helper.useBlock(PLACE, player);
			helper.assertTrue(player.getMainHandItem().isEmpty(), "cannot hang " + flower);
		}

		RackBlockEntity rack = helper.getBlockEntity(PLACE, RackBlockEntity.class);
		var registries = helper.getLevel().registryAccess();
		CompoundTag tag = rack.saveCustomOnly(registries);
		tag.putIntArray("progress", new int[]{11_999, 11_999, 11_999, 11_999});
		rack.loadCustomOnly(TagValueInput.create(ProblemReporter.DISCARDING, registries, tag));
		helper.runAfterDelay(45, () -> {
			helper.useBlock(PLACE, player);
			for (DyeColor color : List.of(DyeColor.RED, DyeColor.BLUE, DyeColor.YELLOW, DyeColor.WHITE)) {
				helper.assertTrue(player.getInventory().countItem(CutFlowers.DRIED.get(color)) == 1, "no dried flower for " + color);
				helper.assertTrue(Spoiling.life(new ItemStack(CutFlowers.DRIED.get(color))) == 0, "a dried flower does not keep");
			}

			helper.succeed();
		});
	}

	@GameTest(environment = SUMMER, maxTicks = 60)
	public void aCutFlowerWilts(final GameTestHelper helper) {
		ServerPlayer player = TestPlayers.survival(helper, new BlockPos(1, 1, 1));
		ItemStack old = new ItemStack(Items.POPPY, 5);
		old.set(Spoiling.FRESHNESS, new Freshness(Spoiling.life(old), 0));
		player.getInventory().setItem(12, old);
		helper.succeedWhen(() -> helper.assertTrue(player.getInventory().getItem(12).is(CutFlowers.DRY_STALKS) && player.getInventory().getItem(12).getCount() == 5, "still " + player.getInventory().getItem(12)));
	}

	@GameTest(environment = WINTER)
	public void aChristmasRoseIsPickedInTheSnow(final GameTestHelper helper) {
		ServerPlayer player = visitor(helper);
		helper.setBlock(PLACE, Plants.CHRISTMAS_ROSE);
		BlockPos pos = helper.absolutePos(PLACE);
		helper.getLevel().getBlockState(pos).randomTick(helper.getLevel(), pos, helper.getLevel().getRandom());
		helper.assertBlockProperty(PLACE, YearlyPlant.STAGE, Stage.RIPE);
		helper.useBlock(PLACE, player);
		helper.assertItemEntityPresent(Plants.CHRISTMAS_ROSE.asItem(), PLACE, 2.0);
		helper.assertBlockProperty(PLACE, YearlyPlant.STAGE, Stage.PICKED);
		helper.succeed();
	}
}
