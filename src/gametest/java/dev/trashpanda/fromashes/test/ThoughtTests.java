package dev.trashpanda.fromashes.test;

import com.google.gson.JsonParser;
import dev.trashpanda.fromashes.core.Ashes;
import dev.trashpanda.fromashes.core.AshesConfig;
import dev.trashpanda.fromashes.core.Conditions;
import dev.trashpanda.fromashes.harvest.Harvesting;
import dev.trashpanda.fromashes.butchering.Butchering;
import dev.trashpanda.fromashes.fire.Campfires;
import dev.trashpanda.fromashes.thirst.Thirst;
import dev.trashpanda.fromashes.thoughts.Thoughts;
import dev.trashpanda.fromashes.wounds.Wounds;
import net.fabricmc.fabric.api.gametest.v1.GameTest;
import net.fabricmc.loader.api.FabricLoader;
import net.minecraft.advancements.AdvancementHolder;
import net.minecraft.core.BlockPos;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.resources.Identifier;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.CampfireBlock;
import net.minecraft.world.level.block.entity.CampfireBlockEntity;

import java.io.IOException;
import java.nio.file.Files;
import java.util.List;

public class ThoughtTests {
	/** Long enough to settle in and think of something. */
	private static final int A_WHILE = 170;
	private static final Identifier FIBRE = Ashes.id("thought/fibre");
	private static final Identifier THIRSTY = Ashes.id("thought/thirsty");
	private static final Identifier BLEEDING = Ashes.id("thought/bleeding");
	private static final Identifier FIRE = Ashes.id("thought/dying_fire");
	private static final Identifier HIDE = Ashes.id("thought/raw_hide");
	private static final List<Identifier> TESTED = List.of(FIBRE, HIDE, THIRSTY, BLEEDING, FIRE);

	@GameTest
	public void everyThoughtIsLoaded(final GameTestHelper helper) throws IOException {
		var file = FabricLoader.getInstance().getModContainer(Ashes.MOD_ID).orElseThrow().findPath("assets/from-ashes-thoughts/lang/en_us.json").orElseThrow();
		var advancements = helper.getLevel().getServer().getAdvancements();
		for (String key : JsonParser.parseString(Files.readString(file)).getAsJsonObject().keySet()) {
			Identifier id = Ashes.id(key.replace("thought.from-ashes.", "thought/"));
			helper.assertTrue(advancements.get(id) != null, "cannot be thought, see the log: " + id);
		}

		helper.succeed();
	}

	@GameTest(maxTicks = 800)
	public void aThoughtComesOnce(final GameTestHelper helper) {
		ServerPlayer player = thinker(helper);
		give(player, Harvesting.PLANT_FIBRE);
		helper.assertTrue(Thoughts.waiting(player).contains(FIBRE) && !Thoughts.isSettled(player, FIBRE), "it should wait a moment");
		helper.runAfterDelay(A_WHILE, () -> {
			helper.assertTrue(memories(player).equals(List.of(FIBRE)), "thought of " + memories(player));
			give(player, Harvesting.PLANT_FIBRE);
			helper.assertTrue(!Thoughts.waiting(player).contains(FIBRE), "the same thought again");
			helper.succeed();
		});
	}

	@GameTest(maxTicks = 400)
	public void nothingIsToldThatYouFoundOut(final GameTestHelper helper) {
		ServerPlayer player = thinker(helper);
		give(player, Harvesting.CORD);
		helper.assertTrue(Thoughts.isSettled(player, FIBRE), "cord should settle the thought about fibre");
		give(player, Harvesting.PLANT_FIBRE);
		helper.runAfterDelay(A_WHILE, () -> {
			helper.assertTrue(!memories(player).contains(FIBRE), "told to make cord after making cord");
			helper.succeed();
		});
	}

	@GameTest(maxTicks = 400)
	public void findingItOutWhileItWaitsIsInTime(final GameTestHelper helper) {
		ServerPlayer player = thinker(helper);
		give(player, Harvesting.PLANT_FIBRE);
		helper.runAfterDelay(10, () -> give(player, Harvesting.CORD));
		helper.runAfterDelay(A_WHILE, () -> {
			helper.assertTrue(!memories(player).contains(FIBRE), "it came although the cord was made in time");
			helper.succeed();
		});
	}

	@GameTest(maxTicks = 1200)
	public void thoughtsComeOneByOne(final GameTestHelper helper) {
		ServerPlayer player = thinker(helper);
		give(player, Harvesting.PLANT_FIBRE);
		helper.runAfterDelay(5, () -> give(player, Butchering.RAW_HIDE));
		helper.runAfterDelay(A_WHILE, () -> {
			helper.assertTrue(memories(player).equals(List.of(HIDE)), "the newest first, and only one: " + memories(player));
			helper.assertTrue(Thoughts.waiting(player).contains(FIBRE), "the other should wait");
		});
		helper.runAfterDelay(A_WHILE + 260, () -> {
			helper.assertTrue(memories(player).equals(List.of(HIDE, FIBRE)), "then the other: " + memories(player));
			helper.succeed();
		});
	}

	@GameTest(maxTicks = 700)
	public void aBleedingPlayerHasOtherWorries(final GameTestHelper helper) {
		ServerPlayer player = thinker(helper);
		player.addEffect(Conditions.quiet(Wounds.BLEEDING, 10_000, 0));
		give(player, Harvesting.PLANT_FIBRE);
		helper.runAfterDelay(A_WHILE, () -> {
			helper.assertTrue(memories(player).equals(List.of(BLEEDING)), "only the blood should come to mind: " + memories(player));
			player.removeEffect(Wounds.BLEEDING);
		});
		helper.runAfterDelay(2 * A_WHILE + 200, () -> {
			helper.assertTrue(memories(player).contains(FIBRE), "it should come back when the bleeding stops");
			helper.succeed();
		});
	}

	@GameTest(maxTicks = 700)
	public void deathDoesNotMakeYouForget(final GameTestHelper helper) {
		ServerPlayer player = thinker(helper);
		give(player, Harvesting.PLANT_FIBRE);
		helper.runAfterDelay(A_WHILE, () -> {
			helper.assertTrue(Thoughts.isSettled(player, FIBRE), "no thought");
			player.kill(player.level());
			ServerPlayer again = helper.getLevel().getServer().getPlayerList().respawn(player, false, Entity.RemovalReason.KILLED);
			TestPlayers.loaded(again);
			give(again, Harvesting.PLANT_FIBRE);
			helper.assertTrue(memories(again).contains(FIBRE), "forgotten by dying");
			helper.assertTrue(!Thoughts.waiting(again).contains(FIBRE), "thought of again after dying");
			helper.succeed();
		});
	}

	@GameTest
	public void theyCanBeSwitchedOff(final GameTestHelper helper) {
		ServerPlayer player = thinker(helper);
		// Within one tick, so that no other test notices.
		AshesConfig.get().thoughts = false;
		try {
			give(player, Harvesting.PLANT_FIBRE);
			helper.assertTrue(Thoughts.waiting(player).isEmpty() && !Thoughts.isSettled(player, FIBRE), "it is off, and still thinks");
		} finally {
			AshesConfig.get().thoughts = true;
		}

		give(player, Harvesting.PLANT_FIBRE);
		helper.assertTrue(Thoughts.waiting(player).contains(FIBRE), "nothing comes after switching it on again");
		helper.succeed();
	}

	@GameTest(maxTicks = 600)
	public void whatIsUrgentDoesNotWaitForItsTurn(final GameTestHelper helper) {
		ServerPlayer player = thinker(helper);
		give(player, Harvesting.PLANT_FIBRE);
		helper.runAfterDelay(5, () -> give(player, Butchering.RAW_HIDE));
		helper.runAfterDelay(A_WHILE, () -> {
			helper.assertTrue(memories(player).equals(List.of(HIDE)), "first the hide: " + memories(player));
			Thirst.set(player, 6.0F);
		});
		helper.runAfterDelay(A_WHILE + 80, () -> {
			helper.assertTrue(memories(player).equals(List.of(HIDE, THIRSTY)), "thirst should not wait for the fibre: " + memories(player));
			helper.succeed();
		});
	}

	@GameTest(maxTicks = 800)
	public void whatIsPastIsNotSaidAndCanComeBack(final GameTestHelper helper) {
		ServerPlayer player = thinker(helper);
		give(player, Harvesting.PLANT_FIBRE);
		helper.runAfterDelay(20, () -> {
			helper.assertTrue(Thoughts.waiting(player).contains(FIBRE), "it does not wait");
			player.getInventory().clearContent();
			player.containerMenu.broadcastChanges();
		});
		helper.runAfterDelay(A_WHILE, () -> {
			helper.assertTrue(!Thoughts.isSettled(player, FIBRE) && !Thoughts.waiting(player).contains(FIBRE), "thinks of fibre that is gone");
			give(player, Harvesting.PLANT_FIBRE);
		});
		helper.runAfterDelay(2 * A_WHILE, () -> {
			helper.assertTrue(memories(player).equals(List.of(FIBRE)), "it should come the next time: " + memories(player));
			helper.succeed();
		});
	}

	@GameTest(maxTicks = 400)
	public void thirstThatWasQuenchedIsNotSaid(final GameTestHelper helper) {
		ServerPlayer player = thinker(helper);
		Thirst.set(player, 6.0F);
		helper.runAfterDelay(30, () -> {
			helper.assertTrue(Thoughts.waiting(player).contains(THIRSTY), "thirst is not noticed");
			Thirst.set(player, 20.0F);
		});
		helper.runAfterDelay(A_WHILE, () -> {
			helper.assertTrue(!Thoughts.isSettled(player, THIRSTY), "thirsty after drinking");
			helper.succeed();
		});
	}

	@GameTest(maxTicks = 400)
	public void aFireThatDiesDownIsNoticed(final GameTestHelper helper) {
		ServerPlayer player = thinker(helper);
		BlockPos fire = new BlockPos(3, 1, 3);
		helper.setBlock(fire.below(), Blocks.STONE);
		helper.setBlock(fire, Blocks.CAMPFIRE.defaultBlockState().setValue(CampfireBlock.LIT, true));
		CampfireBlockEntity campfire = helper.getBlockEntity(fire, CampfireBlockEntity.class);
		Campfires.setFuel(campfire, 6_000);
		helper.runAfterDelay(40, () -> {
			helper.assertTrue(!Thoughts.waiting(player).contains(FIRE), "this fire has enough wood");
			Campfires.setFuel(campfire, 600);
		});
		helper.runAfterDelay(40 + A_WHILE, () -> {
			helper.assertTrue(memories(player).contains(FIRE), "nobody sees that the fire dies down");
			helper.succeed();
		});
	}

	/** Someone who has had every other thought, so that only those of these tests can come up. */
	private static ServerPlayer thinker(final GameTestHelper helper) {
		ServerPlayer player = TestPlayers.survival(helper, new BlockPos(1, 1, 1));
		for (AdvancementHolder advancement : helper.getLevel().getServer().getAdvancements().getAllAdvancements()) {
			if (Thoughts.isThought(advancement.id()) && !TESTED.contains(advancement.id())) {
				advancement.value().criteria().keySet().forEach(player.getAdvancements().getOrStartProgress(advancement)::grantProgress);
			}
		}

		return player;
	}

	private static List<Identifier> memories(final ServerPlayer player) {
		return Thoughts.memories(player).stream().filter(TESTED::contains).toList();
	}

	/** What the server does when the contents of a slot changed. */
	private static void give(final ServerPlayer player, final Item item) {
		player.getInventory().add(new ItemStack(item));
		player.containerMenu.broadcastChanges();
	}
}
