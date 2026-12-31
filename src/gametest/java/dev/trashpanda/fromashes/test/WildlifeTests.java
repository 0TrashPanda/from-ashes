package dev.trashpanda.fromashes.test;

import dev.trashpanda.fromashes.animals.Animals;
import dev.trashpanda.fromashes.butchering.Butchering;
import dev.trashpanda.fromashes.flax.Flax;
import dev.trashpanda.fromashes.geology.GeologyBlocks;
import dev.trashpanda.fromashes.knapping.Knapping;
import dev.trashpanda.fromashes.tools.ToolItems;
import dev.trashpanda.fromashes.traps.SnareBlock;
import dev.trashpanda.fromashes.traps.Traps;
import dev.trashpanda.fromashes.wildlife.Antlers;
import dev.trashpanda.fromashes.wildlife.Posture;
import dev.trashpanda.fromashes.wildlife.WildAnimal;
import dev.trashpanda.fromashes.wildlife.Wildlife;
import net.fabricmc.fabric.api.event.player.UseEntityCallback;
import net.fabricmc.fabric.api.gametest.v1.GameTest;
import net.minecraft.core.BlockPos;
import net.minecraft.core.registries.Registries;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.resources.Identifier;
import net.minecraft.resources.ResourceKey;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.util.ProblemReporter;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.attribute.EnvironmentAttributes;
import net.minecraft.world.entity.EntitySpawnReason;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.EntityTypes;
import net.minecraft.world.entity.MobCategory;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.biome.Biome;
import net.minecraft.world.level.biome.Biomes;
import net.minecraft.world.level.biome.MobSpawnSettings;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.storage.TagValueInput;
import net.minecraft.world.level.storage.TagValueOutput;
import net.minecraft.world.phys.Vec3;

import java.util.List;
import java.util.UUID;

/** Red deer and wild boar. The world of the tests is at the start of spring. */
public class WildlifeTests {
	@GameTest(maxTicks = 120)
	public void deerRunTogether(final GameTestHelper helper) {
		ServerPlayer player = field(helper, new BlockPos(1, 1, 1));
		WildAnimal near = helper.spawn(Wildlife.RED_DEER, new BlockPos(4, 1, 4));
		WildAnimal far = helper.spawn(Wildlife.RED_DEER, new BlockPos(6, 1, 6));
		Vec3 start = near.position();
		Vec3 farStart = far.position();
		helper.assertTrue(near.getMaxHealth() == 18.0F, "not as tough as it should be");
		helper.succeedWhen(() -> {
			helper.assertTrue(near.distanceTo(player) > start.distanceTo(player.position()) + 1.0, "the near one stays");
			helper.assertTrue(far.position().distanceTo(farStart) > 1.0, "the far one stays");
		});
	}

	@GameTest(maxTicks = 200)
	public void aSowStandsUpForHerYoung(final GameTestHelper helper) {
		ServerPlayer player = field(helper, new BlockPos(3, 1, 3));
		WildAnimal sow = helper.spawn(Wildlife.WILD_BOAR, new BlockPos(5, 1, 5));
		WildAnimal young = helper.spawnWithNoFreeWill(Wildlife.WILD_BOAR, new BlockPos(6, 1, 6));
		young.setBaby(true);
		helper.succeedWhen(() -> helper.assertTrue(player.getHealth() < 20.0F, "nobody hurt it, and it does nothing: " + sow.posture()));
	}

	@GameTest(maxTicks = 200)
	public void aWoundedBoarTurnsOnWhoeverFollowsIt(final GameTestHelper helper) {
		ServerPlayer player = field(helper, new BlockPos(3, 1, 3));
		WildAnimal boar = helper.spawn(Wildlife.WILD_BOAR, new BlockPos(5, 1, 5));
		boar.setHealth(0.5F * boar.getMaxHealth());
		helper.succeedWhen(() -> helper.assertTrue(player.getHealth() < 20.0F, "it does nothing"));
	}

	@GameTest(maxTicks = 100)
	public void aBoarThatTrustsYouStaysCalm(final GameTestHelper helper) {
		ServerPlayer player = field(helper, new BlockPos(3, 1, 3));
		WildAnimal sow = helper.spawn(Wildlife.WILD_BOAR, new BlockPos(5, 1, 5));
		player.setItemInHand(InteractionHand.MAIN_HAND, new ItemStack(Items.CARROT, 2));
		sow.mobInteract(player, InteractionHand.MAIN_HAND);
		helper.assertTrue(Animals.trusts(sow), "it does not trust the one who feeds it");
		player.setItemInHand(InteractionHand.MAIN_HAND, ItemStack.EMPTY);
		WildAnimal young = helper.spawnWithNoFreeWill(Wildlife.WILD_BOAR, new BlockPos(5, 1, 3));
		young.setBaby(true);
		Animals.befriend(young);
		helper.startSequence().thenIdle(80).thenExecute(() -> helper.assertTrue(player.getHealth() == 20.0F && sow.posture() != Posture.CHARGE, "it attacks")).thenSucceed();
	}

	@GameTest
	public void oneCarrotDoesNotTameABoar(final GameTestHelper helper) {
		ServerPlayer player = field(helper, new BlockPos(3, 1, 3));
		WildAnimal boar = helper.spawnWithNoFreeWill(Wildlife.WILD_BOAR, new BlockPos(5, 1, 5));
		player.setItemInHand(InteractionHand.MAIN_HAND, new ItemStack(Items.CARROT, 9));
		boar.mobInteract(player, InteractionHand.MAIN_HAND);
		boar.mobInteract(player, InteractionHand.MAIN_HAND);
		helper.assertTrue(player.getMainHandItem().getCount() == 8, "it eats twice a day");
		helper.assertTrue(boar.likesPeople() && !boar.isFamiliar() && !boar.isInLove(), "tame after one meal");
		for (int day = 0; day < 7; day++) {
			boar.eatFromHand(helper.getLevel());
		}

		helper.assertTrue(boar.isFamiliar(), "it never gets used to people");
		boar.loseTrust();
		helper.assertTrue(!Animals.trusts(boar), "it forgives everything");
		helper.succeed();
	}

	@GameTest
	public void boarsBecomePigsInThreeGenerations(final GameTestHelper helper) {
		field(helper, new BlockPos(1, 1, 1));
		WildAnimal mother = helper.spawnWithNoFreeWill(Wildlife.WILD_BOAR, new BlockPos(3, 1, 3));
		WildAnimal father = helper.spawnWithNoFreeWill(Wildlife.WILD_BOAR, new BlockPos(5, 1, 5));
		helper.assertTrue(mother.getBreedOffspring(helper.getLevel(), father) instanceof WildAnimal wild && wild.tameness() == 0, "wild ones have tame children");
		mother.befriend();
		for (int generation = 1; generation < 3; generation++) {
			helper.assertTrue(mother.getBreedOffspring(helper.getLevel(), father) instanceof WildAnimal young && young.tameness() == generation, "nothing changes in generation " + generation);
			mother.setTameness(generation);
			helper.assertTrue(((WildAnimal) mother.getBreedOffspring(helper.getLevel(), father)).tameness() == generation, "a wild father changes nothing");
			father.setTameness(generation);
		}

		helper.assertTrue(mother.getBreedOffspring(helper.getLevel(), father).getType() == EntityTypes.PIG, "still no pig");
		helper.succeed();
	}

	@GameTest
	public void aPigletIsLedHomeOnARope(final GameTestHelper helper) {
		ServerPlayer player = field(helper, new BlockPos(3, 1, 3));
		WildAnimal piglet = helper.spawnWithNoFreeWill(Wildlife.WILD_BOAR, new BlockPos(5, 1, 5));
		piglet.setBaby(true);
		player.setItemInHand(InteractionHand.MAIN_HAND, new ItemStack(Flax.ROPE, 2));
		UseEntityCallback.EVENT.invoker().interact(player, player.level(), InteractionHand.MAIN_HAND, piglet, null);
		helper.assertTrue(piglet.getLeashHolder() == player && player.getMainHandItem().getCount() == 1, "the rope does nothing");
		helper.succeed();
	}

	@GameTest(maxTicks = 60)
	public void aSnareHoldsAPigletButNotItsMother(final GameTestHelper helper) {
		field(helper, new BlockPos(1, 1, 1));
		helper.setBlock(new BlockPos(3, 1, 3), Traps.SNARE);
		helper.setBlock(new BlockPos(6, 1, 6), Traps.SNARE);
		helper.spawnWithNoFreeWill(Wildlife.WILD_BOAR, new BlockPos(3, 1, 3)).setBaby(true);
		helper.spawnWithNoFreeWill(Wildlife.WILD_BOAR, new BlockPos(6, 1, 6)).setBaby(false);
		helper.succeedWhen(() -> {
			helper.assertBlockProperty(new BlockPos(3, 1, 3), SnareBlock.STAGE, SnareBlock.Stage.HOLDING);
			helper.assertBlockProperty(new BlockPos(6, 1, 6), SnareBlock.STAGE, SnareBlock.Stage.SET);
		});
	}

	@GameTest
	public void aStagLosesItsAntlers(final GameTestHelper helper) {
		field(helper, new BlockPos(1, 1, 1));
		WildAnimal stag = stag(helper, new BlockPos(4, 1, 4));
		newYear(helper, stag);
		helper.assertTrue(stag.antlers() == Antlers.NONE, "still there: " + stag.antlers());
		long lying = BlockPos.betweenClosedStream(0, 1, 0, 7, 1, 7).filter(pos -> helper.getBlockState(pos).is(Wildlife.ANTLER_BLOCK)).count();
		helper.assertTrue(lying == 2, "there are " + lying + " on the ground");
		newYear(helper, stag);
		helper.assertTrue(BlockPos.betweenClosedStream(0, 1, 0, 7, 1, 7).filter(pos -> helper.getBlockState(pos).is(Wildlife.ANTLER_BLOCK)).count() == 2, "it loses more than it had");
		helper.succeed();
	}

	private static void newYear(final GameTestHelper helper, final WildAnimal animal) {
		TestWorld.at(helper.getLevel(), 0L, () -> {
			animal.liveByCalendar(helper.getLevel());
			return animal;
		});
	}

	@GameTest
	public void youngAreBornInSpring(final GameTestHelper helper) {
		field(helper, new BlockPos(1, 1, 1));
		stag(helper, new BlockPos(2, 1, 2));
		WildAnimal hind = Wildlife.RED_DEER.create(helper.getLevel(), EntitySpawnReason.LOAD);
		// The first of the herd.
		hind.setUUID(new UUID(0L, 0x100L));
		hind.setNoAi(true);
		hind.snapTo(Vec3.atBottomCenterOf(helper.absolutePos(new BlockPos(5, 1, 5))));
		TagValueOutput saved = save(helper, hind);
		saved.putLong("Seen", 0L);
		load(helper, hind, saved);
		helper.getLevel().addFreshEntity(hind);
		Animals.befriend(hind);
		hind.liveByCalendar(helper.getLevel());
		List<WildAnimal> young = helper.getLevel().getEntitiesOfClass(WildAnimal.class, helper.getBounds(), WildAnimal::isBaby);
		helper.assertTrue(young.size() == 1 && young.getFirst().getType() == Wildlife.RED_DEER, young.size() + " young");
		helper.assertTrue(Animals.trusts(young.getFirst()), "it does not learn from its mother");
		hind.liveByCalendar(helper.getLevel());
		helper.assertTrue(helper.getLevel().getEntitiesOfClass(WildAnimal.class, helper.getBounds(), WildAnimal::isBaby).size() == 1, "twice a year");
		helper.succeed();
	}

	@GameTest(maxTicks = 500)
	public void aStagIsCutUpAndItsAntlersComeLast(final GameTestHelper helper) {
		ServerPlayer player = field(helper, new BlockPos(1, 1, 1));
		WildAnimal stag = stag(helper, new BlockPos(3, 1, 3));
		stag.kill(helper.getLevel());
		helper.assertTrue(Butchering.isCarcass(stag), "it just dies");
		helper.assertTrue(stag.getBbHeight() < 0.8F && stag.getBbWidth() > 1.0F, "it does not lie down");
		player.setItemInHand(InteractionHand.MAIN_HAND, new ItemStack(ToolItems.KNIFE));
		helper.startSequence()
			.thenExecuteFor(360, () -> {
				if (!stag.isRemoved()) {
					UseEntityCallback.EVENT.invoker().interact(player, player.level(), InteractionHand.MAIN_HAND, stag, null);
				}
			})
			.thenExecute(() -> {
				var inventory = player.getInventory();
				helper.assertTrue(stag.isRemoved(), "something is left");
				helper.assertTrue(inventory.countItem(Butchering.LARGE_RAW_HIDE) == 1 && inventory.countItem(Wildlife.VENISON) == 6 && inventory.countItem(Butchering.TENDON) == 4
					&& inventory.countItem(Butchering.FAT) == 1 && inventory.countItem(Items.BONE) == 4 && inventory.countItem(Wildlife.ANTLER) == 2, "parts are missing");
			})
			.thenSucceed();
	}

	@GameTest
	public void aStagIsStillOneAfterLoading(final GameTestHelper helper) {
		field(helper, new BlockPos(1, 1, 1));
		WildAnimal stag = stag(helper, new BlockPos(3, 1, 3));
		stag.setAntlers(Antlers.ONE);
		stag.kill(helper.getLevel());
		WildAnimal loaded = Wildlife.RED_DEER.create(helper.getLevel(), EntitySpawnReason.LOAD);
		load(helper, loaded, save(helper, stag));
		helper.assertTrue(loaded.isMale() && loaded.antlers() == Antlers.ONE && Butchering.isCarcass(loaded), "it is something else now");
		loaded.tick();
		helper.assertTrue(loaded.getBbHeight() < 0.8F, "it stands up again");
		helper.succeed();
	}

	@GameTest
	public void boarsLiveWherePigsDid(final GameTestHelper helper) {
		helper.assertTrue(lives(helper, Biomes.FOREST, Wildlife.RED_DEER) && lives(helper, Biomes.FOREST, Wildlife.WILD_BOAR), "the forest is empty");
		helper.assertTrue(lives(helper, Biomes.PLAINS, Wildlife.RED_DEER) && !lives(helper, Biomes.PLAINS, Wildlife.WILD_BOAR), "wrong in the plains");
		helper.assertTrue(!lives(helper, Biomes.DESERT, Wildlife.RED_DEER), "deer in the desert");
		for (ResourceKey<Biome> biome : List.of(Biomes.FOREST, Biomes.PLAINS, Biomes.SAVANNA, Biomes.TAIGA)) {
			helper.assertTrue(!lives(helper, biome, EntityTypes.PIG) && lives(helper, biome, EntityTypes.COW) == (biome != Biomes.TAIGA), "pigs, or no cattle, in " + biome.identifier());
		}

		helper.assertTrue(lives(helper, Biomes.MEADOW, EntityTypes.SHEEP) && !lives(helper, Biomes.FOREST, EntityTypes.SHEEP), "sheep belong on open hills");
		helper.assertTrue(lives(helper, Biomes.JUNGLE, EntityTypes.CHICKEN) && !lives(helper, Biomes.PLAINS, EntityTypes.CHICKEN), "fowl belong in warm forests");

		helper.succeed();
	}

	@GameTest
	public void vanillasAnimalsLiveWhereTheyFit(final GameTestHelper helper) {
		for (ResourceKey<Biome> biome : List.of(Biomes.PLAINS, Biomes.FLOWER_FOREST, Biomes.CHERRY_GROVE, Biomes.TAIGA)) {
			helper.assertTrue(lives(helper, biome, EntityTypes.FOX), "no foxes in " + biome.identifier());
		}

		helper.assertTrue(lives(helper, biome("stony_peaks"), EntityTypes.GOAT) && lives(helper, Biomes.SNOWY_SLOPES, EntityTypes.GOAT), "no goats in the mountains");
		helper.assertTrue(!lives(helper, biome("windswept_hills"), EntityTypes.LLAMA) && !lives(helper, biome("windswept_gravelly_hills"), EntityTypes.LLAMA), "llamas beside wolverines");
		helper.assertTrue(lives(helper, Biomes.SAVANNA_PLATEAU, EntityTypes.LLAMA), "no llamas anywhere");
		helper.succeed();
	}

	private static ResourceKey<Biome> biome(final String name) {
		return ResourceKey.create(Registries.BIOME, Identifier.withDefaultNamespace(name));
	}

	@GameTest
	public void antlerTakesFinerFlakes(final GameTestHelper helper) {
		ServerPlayer player = field(helper, new BlockPos(1, 1, 1));
		int blows = 100;
		int fine = shards(helper, player, "flint", blows);
		int coarse = shards(helper, player, "granite", blows);
		helper.assertTrue(fine > 1.6 * blows, "only " + fine + " from flint");
		helper.assertTrue(coarse < 0.3 * blows, coarse + " from granite");
		helper.succeed();
	}

	private static int shards(final GameTestHelper helper, final ServerPlayer player, final String rock, final int blows) {
		BlockPos at = helper.absolutePos(new BlockPos(3, 1, 3));
		BlockState state = GeologyBlocks.looseRocks().get(rock).defaultBlockState();
		for (int blow = 0; blow < blows; blow++) {
			player.setItemInHand(InteractionHand.MAIN_HAND, new ItemStack(Wildlife.ANTLER_HAMMER));
			helper.getLevel().setBlockAndUpdate(at, state);
			Knapping.strike(helper.getLevel(), player, at, state);
		}

		List<ItemEntity> items = helper.getLevel().getEntitiesOfClass(ItemEntity.class, helper.getBounds().inflate(1.0), item -> item.getItem().is(ToolItems.SHARD));
		int count = items.stream().mapToInt(item -> item.getItem().getCount()).sum();
		items.forEach(ItemEntity::discard);
		return count;
	}

	static boolean lives(final GameTestHelper helper, final ResourceKey<Biome> biome, final EntityType<?> type) {
		return helper.getLevel().registryAccess().lookupOrThrow(Registries.BIOME).getOrThrow(biome).value().getAttributes()
			.applyModifier(EnvironmentAttributes.NATURAL_MOB_SPAWNS, MobSpawnSettings.EMPTY).getMobsToSpawn(MobCategory.CREATURE).unwrap().stream()
			.anyMatch(entry -> entry.value().type() == type);
	}

	private static WildAnimal stag(final GameTestHelper helper, final BlockPos pos) {
		WildAnimal stag = helper.spawnWithNoFreeWill(Wildlife.RED_DEER, pos);
		stag.setBaby(false);
		stag.setMale(true);
		stag.setAntlers(Antlers.HARD);
		return stag;
	}

	private static TagValueOutput save(final GameTestHelper helper, final WildAnimal animal) {
		TagValueOutput saved = TagValueOutput.createWithContext(ProblemReporter.DISCARDING, helper.getLevel().registryAccess());
		animal.saveWithoutId(saved);
		return saved;
	}

	private static void load(final GameTestHelper helper, final WildAnimal animal, final TagValueOutput saved) {
		animal.load(TagValueInput.create(ProblemReporter.DISCARDING, helper.getLevel().registryAccess(), saved.buildResult()));
	}

	private static ServerPlayer field(final GameTestHelper helper, final BlockPos feet) {
		BlockPos.betweenClosed(0, 0, 0, 7, 0, 7).forEach(pos -> helper.setBlock(pos, Blocks.GRASS_BLOCK));
		return TestPlayers.survival(helper, feet);
	}
}
