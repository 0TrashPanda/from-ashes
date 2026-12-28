package dev.trashpanda.fromashes.test;

import dev.trashpanda.fromashes.butchering.Butchering;
import dev.trashpanda.fromashes.traps.SnareBlock;
import dev.trashpanda.fromashes.traps.Traps;
import dev.trashpanda.fromashes.wildlife.Kind;
import dev.trashpanda.fromashes.wildlife.NestBlock;
import dev.trashpanda.fromashes.wildlife.NestBlockEntity;
import dev.trashpanda.fromashes.wildlife.Posture;
import dev.trashpanda.fromashes.wildlife.WildAnimal;
import dev.trashpanda.fromashes.wildlife.WildBird;
import dev.trashpanda.fromashes.wildlife.Wildlife;
import dev.trashpanda.fromashes.tools.ToolItems;
import net.fabricmc.fabric.api.event.player.UseEntityCallback;
import net.fabricmc.fabric.api.gametest.v1.GameTest;
import net.minecraft.core.BlockPos;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.level.levelgen.Heightmap;
import net.minecraft.world.entity.EntitySpawnReason;
import net.minecraft.world.entity.animal.turtle.Turtle;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.entity.EntityTypes;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.BlockState;

import java.util.ArrayList;
import java.util.List;

/** Hares, squirrels and birds. The world of the tests is at the start of spring. */
public class SmallGameTests {
	private static final BlockPos NEST = new BlockPos(4, 1, 4);

	@GameTest
	public void allVoicesExist(final GameTestHelper helper) {
		helper.assertTrue(Kind.unknownSounds().isEmpty(), "no such sound: " + Kind.unknownSounds());
		helper.succeed();
	}

	@GameTest(maxTicks = 100)
	public void aPartridgeBurstsUpAtYourFeet(final GameTestHelper helper) {
		field(helper, new BlockPos(2, 1, 2));
		WildBird bird = (WildBird) helper.spawn(Wildlife.PARTRIDGE, new BlockPos(4, 1, 4));
		double ground = bird.getY();
		helper.succeedWhen(() -> {
			helper.assertTrue(bird.isFlying() && bird.getY() > ground + 1.0, "it stays on the ground");
			bird.discard();
		});
	}

	@GameTest
	public void turtlesOnlyComeOutOfTheWater(final GameTestHelper helper) {
		BlockPos.betweenClosed(0, 0, 0, 7, 0, 7).forEach(pos -> helper.setBlock(pos, Blocks.SAND));
		var level = helper.getLevel();
		// Only some columns of each chunk are looked at. One of them is always in here, with room beside it in the same chunk.
		BlockPos sea = BlockPos.betweenClosedStream(0, 0, 0, 6, 0, 6).map(helper::absolutePos)
			.filter(pos -> (pos.getX() & 15) % Wildlife.WATER_STEP == 1 && (pos.getZ() & 15) % Wildlife.WATER_STEP == 1 && (pos.getX() & 15) < 15).findFirst().orElseThrow();
		BlockPos beach = sea.offset(1, 1, 0);
		boolean dry = !Wildlife.isNearWater(level, beach);
		boolean onDrySand = Turtle.checkTurtleSpawnRules(EntityTypes.TURTLE, level, EntitySpawnReason.NATURAL, beach, level.getRandom());
		// The highest block counts, and that is the roof over the test.
		BlockPos top = level.getHeightmapPos(Heightmap.Types.MOTION_BLOCKING_NO_LEAVES, sea).below();
		BlockState roof = level.getBlockState(top);
		level.setBlockAndUpdate(top, Blocks.WATER.defaultBlockState());
		boolean wet = Wildlife.isNearWater(level, beach);
		level.setBlockAndUpdate(top, roof);
		// Another test may have water in the same chunk.
		helper.assertFalse(dry && onDrySand, "a turtle on dry sand");
		helper.assertTrue(wet, "no water found");
		helper.succeed();
	}

	@GameTest(maxTicks = 100)
	public void aChickCannotFly(final GameTestHelper helper) {
		field(helper, new BlockPos(2, 1, 2));
		WildBird bird = (WildBird) helper.spawn(Wildlife.PARTRIDGE, new BlockPos(4, 1, 4));
		bird.setBaby(true);
		helper.startSequence().thenExecuteFor(60, () -> helper.assertTrue(!bird.isFlying(), "it flies")).thenSucceed();
	}

	@GameTest(maxTicks = 100)
	public void aDuckSwimsOnTheWater(final GameTestHelper helper) {
		BlockPos.betweenClosed(0, 0, 0, 7, 3, 7).forEach(pos -> helper.setBlock(pos, Blocks.DIRT));
		BlockPos.betweenClosed(2, 1, 2, 5, 3, 5).forEach(pos -> helper.setBlock(pos, Blocks.WATER));
		WildBird duck = (WildBird) helper.spawnWithNoFreeWill(Wildlife.DUCK, new BlockPos(3, 1, 3));
		duck.settle();
		helper.startSequence().thenIdle(70).thenExecuteFor(20, () -> {
			double depth = helper.absolutePos(new BlockPos(3, 3, 3)).getY() + 0.89 - duck.getY();
			helper.assertTrue(duck.isInWater() && depth > 0.1 && depth < 0.4, "it floats " + depth + " deep");
		}).thenSucceed();
	}

	@GameTest(maxTicks = 300)
	public void aSquirrelFleesUpATree(final GameTestHelper helper) {
		field(helper, new BlockPos(1, 1, 1));
		for (int y = 1; y < 7; y++) {
			helper.setBlock(new BlockPos(5, y, 5), Blocks.OAK_LOG);
		}

		WildAnimal squirrel = helper.spawn(Wildlife.SQUIRREL, new BlockPos(4, 1, 3));
		double ground = squirrel.getY();
		helper.succeedWhen(() -> helper.assertTrue(squirrel.posture() == Posture.CLIMB && squirrel.getY() > ground + 3.0, "it is " + (squirrel.getY() - ground) + " up"));
	}

	/** Two, spawned together, because the game asks each of them on another tick whether it goes on. */
	@GameTest(maxTicks = 400)
	public void squirrelsComeDownWhenTheirTreesAreFelled(final GameTestHelper helper) {
		field(helper, new BlockPos(1, 1, 1));
		List<BlockPos> logs = new ArrayList<>();
		for (int y = 1; y < 7; y++) {
			logs.add(new BlockPos(6, y, 2));
			logs.add(new BlockPos(2, y, 6));
		}

		logs.forEach(pos -> helper.setBlock(pos, Blocks.OAK_LOG));
		List<WildAnimal> squirrels = List.of(helper.spawn(Wildlife.SQUIRREL, new BlockPos(5, 1, 3)), helper.spawn(Wildlife.SQUIRREL, new BlockPos(3, 1, 5)));
		double ground = squirrels.getFirst().getY();
		helper.startSequence()
			.thenWaitUntil(() -> helper.assertTrue(squirrels.stream().allMatch(one -> one.posture() == Posture.CLIMB && one.getY() > ground + 3.0), "they are not both up"))
			.thenExecute(() -> logs.forEach(pos -> helper.setBlock(pos, Blocks.AIR)))
			.thenWaitUntil(() -> helper.assertTrue(squirrels.stream().allMatch(one -> one.posture() != Posture.CLIMB && one.getY() < ground + 0.5), "they still climb"))
			.thenSucceed();
	}

	@GameTest
	public void eggsUnderAMotherHatch(final GameTestHelper helper) {
		field(helper, new BlockPos(1, 1, 1));
		WildBird hen = (WildBird) helper.spawnWithNoFreeWill(Wildlife.PARTRIDGE, new BlockPos(2, 1, 5));
		hen.setMale(false);
		hen.layIn(helper.getLevel(), helper.absolutePos(NEST));
		int eggs = helper.getBlockState(NEST).getValue(NestBlock.EGGS);
		helper.assertTrue(eggs >= 2, "only " + eggs + " eggs");
		tick(helper);
		helper.assertTrue(chicks(helper).isEmpty(), "they hatch at once");
		hurry(helper);
		tick(helper);
		helper.assertTrue(chicks(helper).size() == eggs && chicks(helper).stream().noneMatch(WildAnimal::isFamiliar), chicks(helper).size() + " chicks from " + eggs + " eggs");
		helper.succeed();
	}

	@GameTest
	public void eggsByAFireHatchAndFollowYou(final GameTestHelper helper) {
		field(helper, new BlockPos(1, 1, 1));
		helper.setBlock(NEST, Wildlife.NEST);
		ServerPlayer player = TestPlayers.survival(helper, new BlockPos(3, 1, 4));
		ItemStack egg = new ItemStack(Wildlife.WILD_EGG, 2);
		egg.set(Wildlife.LAID_BY, Wildlife.GOOSE);
		player.setItemInHand(InteractionHand.MAIN_HAND, egg);
		helper.useBlock(NEST, player);
		helper.useBlock(NEST, player);
		helper.assertTrue(player.getMainHandItem().isEmpty(), "it does not take the eggs");
		helper.assertBlockProperty(NEST, NestBlock.EGGS, 2);
		hurry(helper);
		helper.setBlock(NEST.east(), Blocks.CAMPFIRE.defaultBlockState());
		tick(helper);
		helper.assertTrue(chicks(helper).size() == 2 && chicks(helper).stream().allMatch(chick -> chick.getType() == Wildlife.GOOSE && chick.isFamiliar()), "no tame geese");
		helper.succeed();
	}

	@GameTest
	public void coldEggsDie(final GameTestHelper helper) {
		field(helper, new BlockPos(1, 1, 1));
		helper.setBlock(NEST, Wildlife.NEST.defaultBlockState().setValue(NestBlock.EGGS, 3));
		hurry(helper);
		for (int time = 0; time < 200 && helper.getBlockState(NEST).is(Wildlife.NEST) && helper.getBlockState(NEST).getValue(NestBlock.EGGS) > 0; time++) {
			tick(helper);
		}

		helper.assertTrue(chicks(helper).isEmpty() && !(helper.getBlockState(NEST).is(Wildlife.NEST) && helper.getBlockState(NEST).getValue(NestBlock.EGGS) > 0), "they live without warmth");
		helper.succeed();
	}

	@GameTest(maxTicks = 200)
	public void aGooseDefendsItsEggs(final GameTestHelper helper) {
		ServerPlayer player = field(helper, new BlockPos(3, 1, 4));
		WildBird goose = (WildBird) helper.spawn(Wildlife.GOOSE, new BlockPos(6, 1, 6));
		goose.setMale(false);
		goose.settle();
		goose.layIn(helper.getLevel(), helper.absolutePos(NEST));
		helper.useBlock(NEST, player);
		List<ItemEntity> eggs = helper.getLevel().getEntitiesOfClass(ItemEntity.class, helper.getBounds(), item -> item.getItem().is(Wildlife.WILD_EGG));
		helper.assertTrue(eggs.size() == 1 && eggs.getFirst().getItem().get(Wildlife.LAID_BY) == Wildlife.GOOSE, "no goose egg");
		helper.succeedWhen(() -> helper.assertTrue(player.getHealth() < 20.0F, "it lets you: " + goose.posture()));
	}

	@GameTest(maxTicks = 200)
	public void aTameGooseWarns(final GameTestHelper helper) {
		field(helper, new BlockPos(1, 1, 1));
		WildBird goose = (WildBird) helper.spawn(Wildlife.GOOSE, new BlockPos(3, 1, 3));
		goose.befriend();
		helper.spawnWithNoFreeWill(EntityTypes.WOLF, new BlockPos(6, 1, 6));
		helper.succeedWhen(() -> helper.assertTrue(goose.posture() == Posture.ALERT, "it does not mind the wolf"));
	}

	@GameTest(maxTicks = 60)
	public void aSnareHoldsAHareAndAPigeon(final GameTestHelper helper) {
		field(helper, new BlockPos(1, 1, 1));
		helper.setBlock(new BlockPos(3, 1, 3), Traps.SNARE);
		helper.setBlock(new BlockPos(6, 1, 6), Traps.SNARE);
		helper.spawnWithNoFreeWill(Wildlife.HARE, new BlockPos(3, 1, 3));
		WildBird pigeon = (WildBird) helper.spawn(Wildlife.WOOD_PIGEON, new BlockPos(6, 1, 6));
		helper.startSequence().thenIdle(40).thenExecute(() -> {
			helper.assertBlockProperty(new BlockPos(3, 1, 3), SnareBlock.STAGE, SnareBlock.Stage.HOLDING);
			helper.assertBlockProperty(new BlockPos(6, 1, 6), SnareBlock.STAGE, SnareBlock.Stage.HOLDING);
			helper.assertTrue(!pigeon.isFlying(), "it flies off with the snare");
		}).thenSucceed();
	}

	@GameTest(maxTicks = 500)
	public void aGooseGivesFeathersAndFat(final GameTestHelper helper) {
		cutUp(helper, helper.spawnWithNoFreeWill(Wildlife.GOOSE, new BlockPos(3, 1, 3)), new ItemStack(Items.FEATHER, 6), new ItemStack(Wildlife.FOWL, 3), new ItemStack(Butchering.FAT, 2));
	}

	@GameTest(maxTicks = 500)
	public void aBoarGivesItsTusksLast(final GameTestHelper helper) {
		WildAnimal boar = helper.spawnWithNoFreeWill(Wildlife.WILD_BOAR, new BlockPos(3, 1, 3));
		boar.setMale(true);
		cutUp(helper, boar, new ItemStack(Items.PORKCHOP, 5), new ItemStack(Wildlife.BOAR_TUSK, 2));
	}

	static void cutUp(final GameTestHelper helper, final WildAnimal animal, final ItemStack... parts) {
		ServerPlayer player = field(helper, new BlockPos(1, 1, 1));
		animal.kill(helper.getLevel());
		player.setItemInHand(InteractionHand.MAIN_HAND, new ItemStack(ToolItems.KNIFE));
		helper.startSequence()
			.thenExecuteFor(400, () -> {
				if (!animal.isRemoved()) {
					UseEntityCallback.EVENT.invoker().interact(player, player.level(), InteractionHand.MAIN_HAND, animal, null);
				}
			})
			.thenExecute(() -> {
				helper.assertTrue(animal.isRemoved(), "something is left");
				for (ItemStack part : parts) {
					helper.assertTrue(player.getInventory().countItem(part.getItem()) == part.getCount(), player.getInventory().countItem(part.getItem()) + " of " + part);
				}
			})
			.thenSucceed();
	}

	private static List<WildAnimal> chicks(final GameTestHelper helper) {
		return helper.getLevel().getEntitiesOfClass(WildAnimal.class, helper.getBounds(), WildAnimal::isBaby);
	}

	private static void hurry(final GameTestHelper helper) {
		helper.getBlockEntity(NEST, NestBlockEntity.class).hurry();
	}

	private static void tick(final GameTestHelper helper) {
		BlockPos pos = helper.absolutePos(NEST);
		BlockState state = helper.getLevel().getBlockState(pos);
		if (state.is(Wildlife.NEST)) {
			state.randomTick(helper.getLevel(), pos, helper.getLevel().getRandom());
		}
	}

	static ServerPlayer field(final GameTestHelper helper, final BlockPos feet) {
		BlockPos.betweenClosed(0, 0, 0, 7, 0, 7).forEach(pos -> helper.setBlock(pos, Blocks.GRASS_BLOCK));
		return TestPlayers.survival(helper, feet);
	}
}
