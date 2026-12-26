package dev.trashpanda.fromashes.test;

import dev.trashpanda.fromashes.food.Diet;
import dev.trashpanda.fromashes.food.Foods;
import dev.trashpanda.fromashes.food.Freshness;
import dev.trashpanda.fromashes.food.Spoiling;
import dev.trashpanda.fromashes.plants.Plants;
import net.fabricmc.fabric.api.gametest.v1.GameTest;
import net.minecraft.core.BlockPos;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.entity.ChestBlockEntity;

public class FoodTests {
	private static final BlockPos CHEST = new BlockPos(3, 1, 3);

	@GameTest(maxTicks = 60)
	public void carriedFoodGetsADateAndRots(final GameTestHelper helper) {
		ServerPlayer player = player(helper);
		int now = (int) Math.floorDiv(helper.getLevel().getOverworldClockTime(), 6_000L);
		player.getInventory().setItem(10, new ItemStack(Items.BEEF, 3));
		player.getInventory().setItem(11, new ItemStack(Items.STICK, 3));
		ItemStack old = new ItemStack(Items.BEEF, 5);
		// Older than any temperature could keep it.
		old.set(Spoiling.FRESHNESS, new Freshness(47_000, now - 400));
		player.getInventory().setItem(12, old);
		ItemStack kelp = new ItemStack(Items.DRIED_KELP);
		player.getInventory().setItem(13, kelp);
		helper.succeedWhen(() -> {
			helper.assertTrue(player.getInventory().getItem(10).has(Spoiling.FRESHNESS), "no date on the meat");
			helper.assertTrue(!player.getInventory().getItem(11).has(Spoiling.FRESHNESS), "sticks rot");
			helper.assertTrue(player.getInventory().getItem(12).is(Foods.ROTTEN_FOOD) && player.getInventory().getItem(12).getCount() == 5, "old meat is still fine");
			helper.assertTrue(!kelp.has(Spoiling.FRESHNESS), "dried kelp rots");
		});
	}

	@GameTest(maxTicks = 60)
	public void newBerriesJoinTheOldOnes(final GameTestHelper helper) {
		ServerPlayer player = player(helper);
		int now = (int) Math.floorDiv(helper.getLevel().getOverworldClockTime(), 6_000L);
		ItemStack old = new ItemStack(Items.SWEET_BERRIES, 10);
		old.set(Spoiling.FRESHNESS, new Freshness(6_000, now));
		player.getInventory().setItem(10, old);
		player.getInventory().setItem(20, new ItemStack(Items.SWEET_BERRIES, 60));
		helper.succeedWhen(() -> {
			ItemStack left = player.getInventory().getItem(20);
			helper.assertTrue(player.getInventory().getItem(10).getCount() == 64 && left.getCount() == 6, "they stay apart");
			helper.assertTrue(left.has(Spoiling.FRESHNESS), "the rest has no date");
		});
	}

	@GameTest(maxTicks = 60)
	public void aChestIsBroughtUpToDateWhenOpened(final GameTestHelper helper) {
		ServerPlayer player = player(helper);
		helper.setBlock(CHEST, Blocks.CHEST);
		ChestBlockEntity chest = helper.getBlockEntity(CHEST, ChestBlockEntity.class);
		int now = (int) Math.floorDiv(helper.getLevel().getOverworldClockTime(), 6_000L);
		ItemStack apples = new ItemStack(Items.APPLE, 7);
		apples.set(Spoiling.FRESHNESS, new Freshness(0, now - 8));
		chest.setItem(0, apples);
		chest.setItem(1, new ItemStack(Items.BREAD));
		helper.startSequence()
			.thenIdle(25)
			.thenExecute(() -> {
				helper.assertTrue(chest.getItem(0).get(Spoiling.FRESHNESS).period() == now - 8, "a closed chest was looked into");
				player.openMenu(chest);
			})
			.thenIdle(3)
			.thenExecute(() -> {
				Freshness freshness = chest.getItem(0).get(Spoiling.FRESHNESS);
				helper.assertTrue(freshness.spent() >= 6_000 && freshness.spent() <= 72_000, "two days cost " + freshness.spent());
				helper.assertTrue(chest.getItem(1).has(Spoiling.FRESHNESS), "the bread has no date");
			})
			.thenSucceed();
	}

	/** Moths and beetles do not like the smell. */
	@GameTest(maxTicks = 60)
	public void laurelKeepsFoodLonger(final GameTestHelper helper) {
		ServerPlayer player = player(helper);
		int now = (int) Math.floorDiv(helper.getLevel().getOverworldClockTime(), 6_000L);
		int[] spent = new int[2];
		var sequence = helper.startSequence();
		for (int laurel = 0; laurel < 2; laurel++) {
			int with = laurel;
			sequence = sequence.thenExecute(() -> {
				helper.setBlock(CHEST, Blocks.AIR);
				helper.setBlock(CHEST, Blocks.CHEST);
				ChestBlockEntity chest = helper.getBlockEntity(CHEST, ChestBlockEntity.class);
				ItemStack apples = new ItemStack(Items.APPLE, 7);
				apples.set(Spoiling.FRESHNESS, new Freshness(0, now - 8));
				chest.setItem(0, apples);
				chest.setItem(1, new ItemStack(with == 1 ? Plants.LAUREL_SPRIG : Items.STICK));
				player.openMenu(chest);
			}).thenIdle(3).thenExecute(() -> {
				spent[with] = helper.getBlockEntity(CHEST, ChestBlockEntity.class).getItem(0).get(Spoiling.FRESHNESS).spent();
				player.closeContainer();
			}).thenIdle(2);
		}

		sequence.thenExecute(() -> helper.assertTrue(spent[1] > 0.5 * spent[0] && spent[1] < 0.8 * spent[0], "without " + spent[0] + ", with laurel " + spent[1])).thenSucceed();
	}

	@GameTest(maxTicks = 200)
	public void eatingDifferentThingsMakesYouStronger(final GameTestHelper helper) {
		ServerPlayer player = player(helper);
		helper.startSequence()
			.thenWaitUntil(() -> helper.assertTrue(Diet.affects(player), "no diet yet"))
			.thenExecute(() -> {
				eat(helper, player, new ItemStack(Items.COOKED_BEEF));
				eat(helper, player, new ItemStack(Items.APPLE));
				helper.assertTrue(player.getMaxHealth() == 20.0F, "two kinds already help");
				eat(helper, player, new ItemStack(Items.CARROT));
				helper.assertTrue(player.getMaxHealth() == 22.0F, "three kinds give " + player.getMaxHealth());
				eat(helper, player, new ItemStack(Items.BREAD));
				helper.assertTrue(player.getMaxHealth() == 24.0F, "four kinds give " + player.getMaxHealth());
				Diet.set(player, Diet.Group.MEAT, 0.0F);
				Diet.set(player, Diet.Group.FRUIT, 0.0F);
				helper.assertTrue(player.getMaxHealth() == 20.0F, "the strength stays");
			})
			.thenSucceed();
	}

	private static void eat(final GameTestHelper helper, final ServerPlayer player, final ItemStack food) {
		food.finishUsingItem(helper.getLevel(), player);
	}

	private static ServerPlayer player(final GameTestHelper helper) {
		helper.setBlock(new BlockPos(1, 0, 3), Blocks.STONE);
		return TestPlayers.survival(helper, new BlockPos(1, 1, 3));
	}
}
