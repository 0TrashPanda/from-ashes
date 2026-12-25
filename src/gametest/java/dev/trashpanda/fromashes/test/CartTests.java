package dev.trashpanda.fromashes.test;

import dev.trashpanda.fromashes.carts.CartMenu;
import dev.trashpanda.fromashes.carts.Carts;
import dev.trashpanda.fromashes.carts.Load;
import dev.trashpanda.fromashes.carts.MineCart;
import dev.trashpanda.fromashes.core.Effort;
import dev.trashpanda.fromashes.flax.Flax;
import dev.trashpanda.fromashes.geology.GeologyBlocks;
import dev.trashpanda.fromashes.geology.Rock;
import dev.trashpanda.fromashes.hauling.Hauled;
import dev.trashpanda.fromashes.hauling.Hauling;
import dev.trashpanda.fromashes.refining.Refining;
import net.fabricmc.fabric.api.event.player.PlayerBlockBreakEvents;
import net.fabricmc.fabric.api.event.player.UseBlockCallback;
import net.fabricmc.fabric.api.gametest.v1.GameTest;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.player.Input;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.crafting.CraftingInput;
import net.minecraft.world.item.crafting.RecipeType;
import net.minecraft.world.level.block.BaseRailBlock;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.RailBlock;
import net.minecraft.world.level.block.state.properties.RailShape;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.Vec3;

import java.util.ArrayList;
import java.util.List;

public class CartTests {
	private static final Item GRANITE = GeologyBlocks.chunk(Rock.GRANITE);

	private static void rail(final GameTestHelper helper, final BlockPos pos, final RailShape shape) {
		helper.setBlock(pos.below(), Blocks.STONE);
		helper.setBlock(pos, Carts.WOODEN_RAIL.defaultBlockState().setValue(RailBlock.SHAPE, shape));
	}

	private static MineCart cart(final GameTestHelper helper, final BlockPos pos) {
		return helper.spawn(Carts.CART, new Vec3(pos.getX() + 0.5, pos.getY() + 0.0625, pos.getZ() + 0.5));
	}

	private static void tie(final GameTestHelper helper, final ServerPlayer player, final MineCart cart) {
		player.setItemInHand(InteractionHand.MAIN_HAND, new ItemStack(Flax.ROPE_ITEM, 4));
		cart.interact(player, InteractionHand.MAIN_HAND, Vec3.ZERO);
	}

	@GameTest
	public void aCartHoldsWhatAPlayerCarries(final GameTestHelper helper) {
		MineCart cart = cart(helper, new BlockPos(2, 1, 2));
		for (int stack = 0; stack < 36; stack++) {
			helper.assertTrue(cart.insert(new ItemStack(stack % 2 == 0 ? GRANITE : GeologyBlocks.chunk(Rock.BASALT), 8)), "stack " + stack + " does not fit");
		}

		ItemStack more = new ItemStack(Items.STICK);
		helper.assertTrue(!cart.insert(more) && more.getCount() == 1 && Load.share(cart) == 1.0F, "a full cart takes more");
		helper.succeed();
	}

	@GameTest
	public void theMenuCountsWeightAndNotSlots(final GameTestHelper helper) {
		MineCart cart = cart(helper, new BlockPos(2, 1, 2));
		for (int stack = 0; stack < 35; stack++) {
			cart.insert(new ItemStack(GRANITE, 8));
		}

		cart.insert(new ItemStack(GRANITE, 5));
		ServerPlayer player = TestPlayers.survival(helper, new BlockPos(1, 1, 1));
		player.getInventory().setItem(0, new ItemStack(GeologyBlocks.chunk(Rock.BASALT), 8));
		CartMenu menu = new CartMenu(1, player.getInventory(), cart);
		int hotbar = MineCart.SLOTS + 27;
		menu.quickMoveStack(player, hotbar);
		helper.assertTrue(player.getInventory().getItem(0).getCount() == 5, "left " + player.getInventory().getItem(0).getCount());
		helper.assertTrue(menu.share() == 1.0F, "not full");
		menu.quickMoveStack(player, 0);
		helper.assertTrue(player.getInventory().countItem(GRANITE) == 8, "nothing comes out");
		helper.succeed();
	}

	@GameTest
	public void sneakingLoadsEverythingOfAKind(final GameTestHelper helper) {
		MineCart cart = cart(helper, new BlockPos(2, 1, 2));
		ServerPlayer player = TestPlayers.survival(helper, new BlockPos(1, 1, 1));
		player.setItemInHand(InteractionHand.MAIN_HAND, new ItemStack(GRANITE, 8));
		player.getInventory().setItem(12, new ItemStack(GRANITE, 8));
		player.getInventory().setItem(13, new ItemStack(Items.STICK, 8));
		TestPlayers.sneak(player);
		cart.interact(player, InteractionHand.MAIN_HAND, Vec3.ZERO);
		helper.assertTrue(player.getInventory().countItem(GRANITE) == 0 && player.getInventory().countItem(Items.STICK) == 8, "wrong things moved");
		helper.assertTrue(cart.countItem(GRANITE) == 16, "the cart has " + cart.countItem(GRANITE));
		helper.succeed();
	}

	@GameTest(maxTicks = 40)
	public void whatIsThrownInStaysIn(final GameTestHelper helper) {
		BlockPos pos = new BlockPos(2, 1, 2);
		rail(helper, pos, RailShape.NORTH_SOUTH);
		MineCart cart = cart(helper, pos);
		helper.spawnItem(GRANITE, 2.5F, 2.2F, 2.5F);
		helper.succeedWhen(() -> helper.assertTrue(cart.countItem(GRANITE) == 1, "not caught"));
	}

	private static final Input FORWARD = new Input(true, false, false, false, false, false, false);
	private static final Input BACKWARD = new Input(false, true, false, false, false, false, false);

	/** Takes hold and, like the client would, stays beside the cart. */
	private static ServerPlayer holder(final GameTestHelper helper, final MineCart cart, final BlockPos feet) {
		ServerPlayer player = TestPlayers.survival(helper, feet);
		player.setYRot(helper.getTestRotation().rotate(Direction.SOUTH).toYRot());
		Hauling.takeHold(player, cart);
		helper.onEachTick(() -> {
			Hauled.Stand stand = Hauling.stand(player);
			if (stand != null) {
				player.setPos(stand.feet());
			}
		});
		return player;
	}

	private static MineCart full(final MineCart cart) {
		for (int stack = 0; stack < MineCart.SLOTS; stack++) {
			cart.insert(new ItemStack(GRANITE, 8));
		}

		return cart;
	}

	private static double z(final GameTestHelper helper, final Entity entity) {
		return helper.relativeVec(entity.position()).z;
	}

	@GameTest(maxTicks = 120)
	public void handsPushAndPullACart(final GameTestHelper helper) {
		for (int z = 0; z < 8; z++) {
			rail(helper, new BlockPos(2, 1, z), RailShape.NORTH_SOUTH);
		}

		MineCart cart = cart(helper, new BlockPos(2, 1, 2));
		ServerPlayer player = TestPlayers.survival(helper, new BlockPos(2, 1, 1));
		player.setYRot(helper.getTestRotation().rotate(Direction.SOUTH).toYRot());
		player.setLastClientInput(FORWARD);
		for (int i = 0; i < 20; i++) {
			cart.push(player);
		}

		helper.assertTrue(cart.getDeltaMovement().horizontalDistance() == 0.0, "walking into it moves it");
		player.discard();
		ServerPlayer holder = holder(helper, cart, new BlockPos(2, 1, 1));
		helper.runAfterDelay(10, () -> {
			helper.assertTrue(Math.abs(z(helper, cart) - 2.5) < 0.01, "holding it moves it");
			holder.setLastClientInput(FORWARD);
		});
		helper.runAfterDelay(34, () -> {
			helper.assertTrue(z(helper, cart) > 5.5 && z(helper, holder) < z(helper, cart) - 1.0, "cart " + z(helper, cart) + ", player " + z(helper, holder));
			holder.setLastClientInput(BACKWARD);
		});
		helper.runAfterDelay(60, () -> {
			helper.assertTrue(z(helper, cart) < 4.0, "not pulled back: " + z(helper, cart));
			holder.setItemInHand(InteractionHand.MAIN_HAND, new ItemStack(Items.STICK));
		});
		helper.runAfterDelay(65, () -> {
			helper.assertTrue(Hauling.heldBy(holder) == null, "it holds a cart with a stick in the hand");
			helper.succeed();
		});
	}

	@GameTest
	public void aClickStillOpensACart(final GameTestHelper helper) {
		MineCart cart = cart(helper, new BlockPos(2, 1, 2));
		ServerPlayer player = TestPlayers.survival(helper, new BlockPos(1, 1, 1));
		cart.interact(player, InteractionHand.MAIN_HAND, Vec3.ZERO);
		helper.assertTrue(player.containerMenu instanceof CartMenu, "no menu");
		helper.succeed();
	}

	@GameTest(maxTicks = 60)
	public void aFullCartStartsSlowlyAndStaysSlower(final GameTestHelper helper) {
		for (int x = 1; x < 6; x += 4) {
			for (int z = 0; z < 8; z++) {
				rail(helper, new BlockPos(x, 1, z), RailShape.NORTH_SOUTH);
			}
		}

		List<MineCart> carts = List.of(cart(helper, new BlockPos(1, 1, 1)), full(cart(helper, new BlockPos(5, 1, 1))));
		carts.forEach(cart -> holder(helper, cart, new BlockPos(cart == carts.get(0) ? 1 : 5, 1, 0)).setLastClientInput(FORWARD));
		double[] start = new double[2];
		double[] later = new double[2];
		helper.runAfterDelay(6, () -> {
			for (int i = 0; i < 2; i++) {
				start[i] = z(helper, carts.get(i)) - 1.5;
			}
		});
		helper.runAfterDelay(20, () -> later[1] = z(helper, carts.get(1)));
		helper.runAfterDelay(15, () -> later[0] = z(helper, carts.get(0)));
		helper.runAfterDelay(25, () -> {
			double empty = (z(helper, carts.get(0)) - later[0]) / 10.0;
			double full = (z(helper, carts.get(1)) - later[1]) / 5.0;
			String all = "start " + start[0] + " and " + start[1] + ", then " + empty + " and " + full;
			helper.assertTrue(start[0] > 2.0 * start[1] && start[1] > 0.05, all);
			helper.assertTrue(empty > 0.18 && empty < 0.21 && full > 0.11 && full < 0.15, all);
			helper.succeed();
		});
	}

	/** Four steps up to the south. */
	private static void slope(final GameTestHelper helper, final int x) {
		rail(helper, new BlockPos(x, 1, 0), RailShape.NORTH_SOUTH);
		rail(helper, new BlockPos(x, 1, 1), RailShape.NORTH_SOUTH);
		for (int z = 2; z < 8; z++) {
			for (int y = 1; y < z - 1; y++) {
				helper.setBlock(new BlockPos(x, y, z), Blocks.STONE);
			}

			rail(helper, new BlockPos(x, z - 1, z), z == 7 ? RailShape.NORTH_SOUTH : RailShape.ASCENDING_SOUTH);
		}
	}

	@GameTest(maxTicks = 120)
	public void aFullCartHasToBeHeldOnASlope(final GameTestHelper helper) {
		slope(helper, 2);
		MineCart cart = full(cart(helper, new BlockPos(2, 1, 1)));
		ServerPlayer player = holder(helper, cart, new BlockPos(2, 1, 0));
		player.setLastClientInput(FORWARD);
		double[] stopped = new double[1];
		helper.runAfterDelay(35, () -> {
			helper.assertTrue(z(helper, cart) > 3.0 && z(helper, cart) < 6.0, "it got to " + z(helper, cart));
			helper.assertTrue(helper.relativeVec(player.position()).y > 1.3, "the player walks through the slope");
			helper.assertTrue(helper.getLevel().noCollision(player), "the player is stuck in the slope");
			helper.assertTrue(Effort.of(player) > 0.6F, "that was easy: " + Effort.of(player));
			player.setLastClientInput(Input.EMPTY);
		});
		helper.runAfterDelay(50, () -> stopped[0] = z(helper, cart));
		helper.runAfterDelay(65, () -> {
			helper.assertTrue(Math.abs(z(helper, cart) - stopped[0]) < 0.05, "it slips");
			Hauling.letGo(player);
		});
		helper.runAfterDelay(95, () -> {
			helper.assertTrue(z(helper, cart) < stopped[0] - 0.7, "it stays there by itself");
			helper.assertTrue(Effort.of(player) == 0.0F, "still working");
			helper.succeed();
		});
	}

	@GameTest(maxTicks = 100)
	public void twoPlayersGetTwoFullCartsUphill(final GameTestHelper helper) {
		slope(helper, 1);
		slope(helper, 5);
		List<ServerPlayer> players = new ArrayList<>();
		List<MineCart> last = new ArrayList<>();
		for (int x = 1; x < 6; x += 4) {
			MineCart back = full(cart(helper, new BlockPos(x, 2, 3)));
			MineCart front = full(cart(helper, new BlockPos(x, 3, 4)));
			ServerPlayer binder = TestPlayers.survival(helper, new BlockPos(x + 1, 1, 0));
			tie(helper, binder, back);
			binder.discard();
			players.add(holder(helper, back, new BlockPos(x, 1, 1)));
			last.add(back);
			if (x == 5) {
				ServerPlayer second = holder(helper, front, new BlockPos(x + 1, 3, 4));
				helper.assertTrue(Math.abs(helper.relativeVec(Hauling.stand(second).feet()).x - 6.45) < 0.01, "not at the side");
				players.add(second);
			}
		}

		players.forEach(player -> player.setLastClientInput(FORWARD));
		helper.runAfterDelay(50, () -> {
			String all = "one got to " + z(helper, last.get(0)) + ", two to " + z(helper, last.get(1));
			helper.assertTrue(z(helper, last.get(0)) < 3.4 && z(helper, last.get(1)) > 4.0, all);
			helper.succeed();
		});
	}

	@GameTest
	public void whoPushesStaysOnTheTrack(final GameTestHelper helper) {
		rail(helper, new BlockPos(1, 1, 1), RailShape.NORTH_SOUTH);
		rail(helper, new BlockPos(1, 1, 2), RailShape.NORTH_EAST);
		rail(helper, new BlockPos(2, 1, 2), RailShape.EAST_WEST);
		MineCart cart = cart(helper, new BlockPos(2, 1, 2));
		ServerPlayer player = holder(helper, cart, new BlockPos(1, 1, 2));
		for (double x = 2.5; x > 1.8; x -= 0.1) {
			cart.setPos(helper.absoluteVec(new Vec3(x, 1.0625, 2.5)));
			player.setPos(Hauling.stand(player).feet());
			Vec3 feet = helper.relativeVec(player.position());
			helper.assertTrue(Math.abs(feet.z - Math.clamp(feet.x + 0.5, 0.0, 2.5)) < 0.02 || Math.abs(feet.x - 1.5) < 0.02 && feet.z < 2.0, "at " + feet);
		}

		helper.succeed();
	}

	/** From slow to fast. The last one is what iron will be. */
	private static final List<Block> RAILS = List.of(Carts.WOODEN_RAIL, Carts.COPPER_TOPPED_RAIL, Blocks.RAIL);

	/** A straight track of each kind next to each other, with a cart at the start. */
	private static List<MineCart> race(final GameTestHelper helper, final double push) {
		List<MineCart> carts = new ArrayList<>();
		for (int kind = 0; kind < 3; kind++) {
			for (int z = 0; z < 8; z++) {
				BlockPos pos = new BlockPos(1 + 2 * kind, 1, z);
				helper.setBlock(pos.below(), Blocks.STONE);
				helper.setBlock(pos, RAILS.get(kind).defaultBlockState().setValue(RailBlock.SHAPE, RailShape.NORTH_SOUTH));
			}

			MineCart cart = cart(helper, new BlockPos(1 + 2 * kind, 1, 0));
			cart.push(0.0, 0.0, push);
			carts.add(cart);
		}

		return carts;
	}

	@GameTest(maxTicks = 120)
	public void cartsRollFurtherOnCopperAndFurthestOnIron(final GameTestHelper helper) {
		List<MineCart> carts = race(helper, 0.1);
		helper.runAfterDelay(100, () -> {
			double[] rolled = carts.stream().mapToDouble(cart -> helper.relativeVec(cart.position()).z - 0.5).toArray();
			String all = "wood " + rolled[0] + ", copper " + rolled[1] + ", iron " + rolled[2];
			helper.assertTrue(rolled[0] > 1.5 && rolled[0] < 3.0, all);
			helper.assertTrue(rolled[1] > rolled[0] + 1.0 && rolled[2] > rolled[1] + 1.0, all);
			helper.succeed();
		});
	}

	@GameTest(maxTicks = 20)
	public void cartsGoFasterOnCopperAndFastestOnIron(final GameTestHelper helper) {
		List<MineCart> carts = race(helper, 0.6);
		double[] fastest = new double[3];
		double[] last = carts.stream().mapToDouble(cart -> cart.position().z).toArray();
		helper.onEachTick(() -> {
			for (int kind = 0; kind < 3; kind++) {
				double now = carts.get(kind).position().z;
				fastest[kind] = Math.max(fastest[kind], Math.abs(now - last[kind]));
				last[kind] = now;
			}
		});
		helper.runAfterDelay(10, () -> {
			String all = "wood " + fastest[0] + ", copper " + fastest[1] + ", iron " + fastest[2];
			helper.assertTrue(Math.abs(fastest[0] - 0.2) < 0.01 && Math.abs(fastest[1] - 0.3) < 0.01 && Math.abs(fastest[2] - 0.4) < 0.01, all);
			helper.succeed();
		});
	}

	/** A straight piece, a corner and a slope, laid rail by rail. Every kind gets every place once. */
	@GameTest(maxTicks = 200)
	public void allRailsConnect(final GameTestHelper helper) {
		List<BlockPos> track = List.of(new BlockPos(1, 1, 0), new BlockPos(1, 1, 1), new BlockPos(1, 1, 2), new BlockPos(1, 1, 3), new BlockPos(2, 1, 3),
			new BlockPos(3, 1, 3), new BlockPos(4, 2, 3), new BlockPos(5, 2, 3), new BlockPos(6, 2, 3));
		List<RailShape> shapes = List.of(RailShape.NORTH_SOUTH, RailShape.NORTH_SOUTH, RailShape.NORTH_SOUTH, RailShape.NORTH_EAST, RailShape.EAST_WEST,
			RailShape.ASCENDING_EAST, RailShape.EAST_WEST, RailShape.EAST_WEST, RailShape.EAST_WEST);
		track.forEach(pos -> helper.setBlock(pos.below(), Blocks.STONE));
		for (int first = 0; first < 3; first++) {
			track.forEach(pos -> helper.setBlock(pos, Blocks.AIR));
			for (int i = 0; i < track.size(); i++) {
				helper.setBlock(track.get(i), RAILS.get((first + i) % 3));
			}

			for (int i = 0; i < track.size(); i++) {
				helper.assertBlockProperty(track.get(i), RailBlock.SHAPE, shapes.get(i));
			}
		}

		MineCart cart = cart(helper, track.getFirst());
		helper.onEachTick(() -> {
			if (helper.relativeVec(cart.position()).x < 2.0) {
				cart.push(0.0, 0.0, 0.03);
			} else {
				cart.push(0.03, 0.0, 0.0);
			}
		});
		helper.succeedWhen(() -> {
			Vec3 at = helper.relativeVec(cart.position());
			helper.assertTrue(at.x > 6.0 && at.y > 2.0, "it got to " + at);
		});
	}

	private static void nailCopper(final GameTestHelper helper, final ServerPlayer player, final BlockPos pos) {
		BlockPos at = helper.absolutePos(pos);
		UseBlockCallback.EVENT.invoker().interact(player, helper.getLevel(), InteractionHand.MAIN_HAND, new BlockHitResult(Vec3.atCenterOf(at), Direction.UP, at, false));
	}

	@GameTest
	public void aSheetOfCopperCoversTwoRailsThatLieThere(final GameTestHelper helper) {
		BlockPos corner = new BlockPos(1, 1, 1);
		BlockPos slope = new BlockPos(2, 1, 1);
		BlockPos start = corner.south();
		BlockPos top = slope.east().above();
		rail(helper, start, RailShape.NORTH_SOUTH);
		rail(helper, corner, RailShape.SOUTH_EAST);
		rail(helper, slope, RailShape.EAST_WEST);
		rail(helper, top, RailShape.EAST_WEST);
		rail(helper, top.east(), RailShape.EAST_WEST);
		ServerPlayer player = TestPlayers.survival(helper, new BlockPos(1, 1, 4));
		player.setYRot(helper.getTestRotation().rotate(Direction.EAST).toYRot());
		player.setItemInHand(InteractionHand.MAIN_HAND, new ItemStack(Refining.HAMMERED_COPPER, 4));

		// The way you look, over a slope.
		nailCopper(helper, player, corner);
		helper.assertBlockPresent(Carts.WOODEN_RAIL, start);
		helper.assertBlockProperty(corner, RailBlock.SHAPE, RailShape.SOUTH_EAST);
		helper.assertBlockProperty(slope, RailBlock.SHAPE, RailShape.ASCENDING_EAST);
		helper.assertBlockPresent(Carts.COPPER_TOPPED_RAIL, slope);
		// At the end of the track, the one behind.
		nailCopper(helper, player, top.east());
		helper.assertBlockPresent(Carts.COPPER_TOPPED_RAIL, top);
		helper.assertTrue(player.getMainHandItem().getCount() == 2, "left " + player.getMainHandItem().getCount());
		// One that is left over takes a whole sheet, and one with copper takes none.
		nailCopper(helper, player, start);
		nailCopper(helper, player, start);
		helper.assertTrue(player.getMainHandItem().getCount() == 1, "left " + player.getMainHandItem().getCount());

		// Lifting gives back what lies there, and no copper.
		TestPlayers.sneak(player);
		BlockPos at = helper.absolutePos(corner);
		PlayerBlockBreakEvents.BEFORE.invoker().beforeBlockBreak(helper.getLevel(), player, at, helper.getLevel().getBlockState(at), null);
		helper.assertTrue(player.getInventory().countItem(Carts.COPPER_TOPPED_RAIL_ITEM) == 5, "has " + player.getInventory().countItem(Carts.COPPER_TOPPED_RAIL_ITEM));
		helper.assertTrue(player.getInventory().countItem(Refining.HAMMERED_COPPER) == 1, "copper came off");
		helper.succeed();
	}

	private static ItemStack craft(final GameTestHelper helper, final ItemStack... items) {
		CraftingInput input = CraftingInput.of(items.length, 1, List.of(items));
		return helper.getLevel().recipeAccess().getRecipeFor(RecipeType.CRAFTING, input, helper.getLevel()).map(recipe -> recipe.value().assemble(input)).orElse(ItemStack.EMPTY);
	}

	@GameTest
	public void aSheetOfCopperMakesTwoRailsAndNeverComesBack(final GameTestHelper helper) {
		ItemStack wood = new ItemStack(Carts.WOODEN_RAIL_ITEM);
		ItemStack copper = new ItemStack(Carts.COPPER_TOPPED_RAIL_ITEM);
		ItemStack made = craft(helper, new ItemStack(Refining.HAMMERED_COPPER), wood, wood);
		helper.assertTrue(made.is(Carts.COPPER_TOPPED_RAIL_ITEM) && made.getCount() == 2, "crafted " + made);
		helper.assertTrue(craft(helper, new ItemStack(Refining.HAMMERED_COPPER), wood).isEmpty(), "a single rail");
		helper.assertTrue(craft(helper, copper).isEmpty() && craft(helper, copper, copper).isEmpty(), "rails turn back into something");
		helper.succeed();
	}

	@GameTest(maxTicks = 100)
	public void aCartGoesDownhillOnWoodAtWalkingSpeed(final GameTestHelper helper) {
		for (int z = 0; z < 5; z++) {
			for (int y = 1; y < 5 - z; y++) {
				helper.setBlock(new BlockPos(2, y, z), Blocks.STONE);
			}

			rail(helper, new BlockPos(2, 5 - z, z), z == 0 ? RailShape.NORTH_SOUTH : RailShape.ASCENDING_NORTH);
		}

		for (int z = 5; z < 8; z++) {
			rail(helper, new BlockPos(2, 1, z), RailShape.NORTH_SOUTH);
		}

		MineCart cart = cart(helper, new BlockPos(2, 4, 1));
		double[] fastest = {0.0};
		Vec3[] last = {cart.position()};
		helper.onEachTick(() -> {
			fastest[0] = Math.max(fastest[0], cart.position().subtract(last[0]).horizontalDistance());
			last[0] = cart.position();
		});
		helper.runAfterDelay(90, () -> {
			helper.assertTrue(helper.relativeVec(cart.position()).z > 5.0, "it stayed at " + helper.relativeVec(cart.position()));
			helper.assertTrue(fastest[0] > 0.1 && fastest[0] < 0.21, "it went " + fastest[0]);
			helper.succeed();
		});
	}

	/** Around a corner, up a step and to a wall. */
	private static List<MineCart> threeCartsBeforeASlope(final GameTestHelper helper) {
		for (int z = 0; z < 6; z++) {
			rail(helper, new BlockPos(1, 1, z), RailShape.NORTH_SOUTH);
		}

		rail(helper, new BlockPos(1, 1, 6), RailShape.NORTH_EAST);
		rail(helper, new BlockPos(2, 1, 6), RailShape.EAST_WEST);
		rail(helper, new BlockPos(3, 1, 6), RailShape.ASCENDING_EAST);
		for (int x = 4; x < 8; x++) {
			helper.setBlock(new BlockPos(x, 1, 6), Blocks.STONE);
			rail(helper, new BlockPos(x, 2, 6), RailShape.EAST_WEST);
		}

		helper.setBlock(new BlockPos(7, 3, 6), Blocks.STONE);
		helper.setBlock(new BlockPos(7, 2, 6), Blocks.STONE);
		List<MineCart> carts = List.of(cart(helper, new BlockPos(1, 1, 3)), cart(helper, new BlockPos(1, 1, 2)), cart(helper, new BlockPos(1, 1, 0)));
		ServerPlayer player = TestPlayers.survival(helper, new BlockPos(5, 1, 1));
		tie(helper, player, carts.get(0));
		tie(helper, player, carts.get(1));
		helper.assertTrue(carts.get(1).roped() == 2 && player.getMainHandItem().getCount() == 3, "not tied: " + carts.get(1).roped());
		return carts;
	}

	@GameTest(maxTicks = 200)
	public void aTrainStaysTogether(final GameTestHelper helper) {
		List<MineCart> carts = threeCartsBeforeASlope(helper);
		helper.onEachTick(() -> {
			carts.get(2).push(0.0, 0.0, 0.02);

			for (int i = 1; i < 3; i++) {
				double gap = carts.get(i).distanceTo(carts.get(i - 1));
				helper.assertTrue(gap > 0.7 && gap < 2.2, "gap " + gap + " at " + helper.relativeVec(carts.get(i).position()));
			}
		});
		helper.runAfterDelay(150, () -> {
			for (MineCart cart : carts) {
				Vec3 at = helper.relativeVec(cart.position());
				helper.assertTrue(BaseRailBlock.isRail(helper.getLevel(), cart.getCurrentBlockPosOrRailBelow()), "off the rails at " + at);
			}

			Vec3 first = helper.relativeVec(carts.get(0).position());
			helper.assertTrue(first.x > 5.0 && first.y > 2.0, "the first got to " + first);
			double gap = carts.get(0).distanceTo(carts.get(1));
			helper.assertTrue(gap > 1.35 && gap < 1.75, "the rope is " + gap);
			helper.succeed();
		});
	}

	/** On wood a train does not stay on a slope by itself, and it has to come down on the rails. */
	@GameTest(maxTicks = 220)
	public void aTrainRollsBackDownASlope(final GameTestHelper helper) {
		List<MineCart> carts = threeCartsBeforeASlope(helper);
		boolean[] up = {false};
		helper.onEachTick(() -> {
			double first = helper.relativeVec(carts.get(0).position()).x;
			up[0] |= first > 5.0;
			if (!up[0]) {
				carts.get(2).push(0.0, 0.0, 0.02);
			}

			for (MineCart cart : carts) {
				helper.assertTrue(BaseRailBlock.isRail(helper.getLevel(), cart.getCurrentBlockPosOrRailBelow()), "off the rails at " + helper.relativeVec(cart.position()));
			}
		});
		helper.runAfterDelay(200, () -> {
			double first = helper.relativeVec(carts.get(0).position()).x;
			helper.assertTrue(up[0] && first < 4.5, "up: " + up[0] + ", now at " + first);
			helper.succeed();
		});
	}

	@GameTest(maxTicks = 120)
	public void aTrainCanGoBack(final GameTestHelper helper) {
		for (int z = 0; z < 8; z++) {
			rail(helper, new BlockPos(1, 1, z), RailShape.NORTH_SOUTH);
		}

		MineCart front = cart(helper, new BlockPos(1, 1, 6));
		MineCart back = cart(helper, new BlockPos(1, 1, 5));
		tie(helper, TestPlayers.survival(helper, new BlockPos(5, 1, 1)), front);
		helper.runAfterDelay(5, () -> front.push(0.0, 0.0, -0.4));
		helper.runAfterDelay(60, () -> {
			Vec3 a = helper.relativeVec(front.position());
			Vec3 b = helper.relativeVec(back.position());
			helper.assertTrue(b.z < 3.5 && a.z > b.z, "front " + a + " back " + b);
			helper.assertTrue(a.z - b.z > 1.35 && a.z - b.z < 1.75, "gap " + (a.z - b.z));
			helper.succeed();
		});
	}

	@GameTest
	public void aBrokenCartGivesEverythingBack(final GameTestHelper helper) {
		BlockPos pos = new BlockPos(3, 1, 3);
		MineCart one = cart(helper, pos);
		MineCart two = cart(helper, pos.south());
		tie(helper, TestPlayers.survival(helper, new BlockPos(1, 1, 1)), one);
		one.insert(new ItemStack(GRANITE, 8));
		one.hurtServer(helper.getLevel(), helper.getLevel().damageSources().generic(), 10.0F);
		helper.assertTrue(two.roped() == 0, "the rope still hangs on");
		helper.assertItemEntityPresent(Carts.CART_ITEM, pos, 2.0);
		helper.assertItemEntityPresent(Flax.ROPE_ITEM, pos, 2.0);
		helper.assertItemEntityCountIs(GRANITE, pos, 2.0, 8);
		helper.succeed();
	}

	@GameTest
	public void railsAreLaidAtTheEndAndLiftedTogether(final GameTestHelper helper) {
		for (BlockPos pos : BlockPos.betweenClosed(0, 0, 0, 7, 0, 7)) {
			helper.setBlock(pos, Blocks.STONE);
		}

		helper.setBlock(new BlockPos(1, 1, 5), Blocks.STONE);
		BlockPos start = new BlockPos(1, 1, 1);
		rail(helper, start, RailShape.NORTH_SOUTH);
		ServerPlayer player = TestPlayers.survival(helper, new BlockPos(1, 1, 0));
		player.setYRot(helper.getTestRotation().rotate(Direction.SOUTH).toYRot());
		player.setItemInHand(InteractionHand.MAIN_HAND, new ItemStack(Carts.WOODEN_RAIL_ITEM, 10));
		BlockPos at = helper.absolutePos(start);
		for (int i = 0; i < 6; i++) {
			InteractionResult result = UseBlockCallback.EVENT.invoker().interact(player, helper.getLevel(), InteractionHand.MAIN_HAND, new BlockHitResult(Vec3.atCenterOf(at), Direction.UP, at, false));
			helper.assertTrue(result.consumesAction(), "rail " + i + " was not laid");
		}

		helper.assertBlockProperty(new BlockPos(1, 1, 4), RailBlock.SHAPE, RailShape.ASCENDING_SOUTH);
		helper.assertBlockPresent(Carts.WOODEN_RAIL, new BlockPos(1, 2, 5));
		helper.assertBlockPresent(Carts.WOODEN_RAIL, new BlockPos(1, 1, 7));
		helper.assertTrue(player.getMainHandItem().getCount() == 4, "left " + player.getMainHandItem().getCount());

		TestPlayers.sneak(player);
		boolean normal = PlayerBlockBreakEvents.BEFORE.invoker().beforeBlockBreak(helper.getLevel(), player, at, helper.getLevel().getBlockState(at), null);
		helper.assertTrue(!normal && player.getInventory().countItem(Carts.WOODEN_RAIL_ITEM) == 11, "has " + player.getInventory().countItem(Carts.WOODEN_RAIL_ITEM));
		helper.assertBlockPresent(Blocks.AIR, new BlockPos(1, 1, 7));
		helper.succeed();
	}
}
