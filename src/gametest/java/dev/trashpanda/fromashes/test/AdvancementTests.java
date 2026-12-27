package dev.trashpanda.fromashes.test;

import com.google.gson.JsonParser;
import dev.trashpanda.fromashes.core.Ashes;
import dev.trashpanda.fromashes.harvest.Harvesting;
import dev.trashpanda.fromashes.material.Materials;
import dev.trashpanda.fromashes.tools.ToolItems;
import io.netty.channel.embedded.EmbeddedChannel;
import net.fabricmc.fabric.api.gametest.v1.GameTest;
import net.fabricmc.loader.api.FabricLoader;
import net.minecraft.core.BlockPos;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.network.Connection;
import net.minecraft.network.protocol.Packet;
import net.minecraft.network.protocol.PacketFlow;
import net.minecraft.network.protocol.game.ClientboundRecipeBookAddPacket;
import net.minecraft.resources.Identifier;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.server.network.CommonListenerCookie;
import net.minecraft.server.network.ServerGamePacketListenerImpl;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.crafting.ShapedRecipe;

import java.io.IOException;
import java.nio.file.Files;
import java.util.ArrayList;
import java.util.List;

public class AdvancementTests {
	private static final String GUIDE = "guide/";

	/** What has no display makes no pop-up and no message, and has no place on the screen. */
	@GameTest
	public void vanillaKeepsQuiet(final GameTestHelper helper) {
		var advancements = helper.getLevel().getServer().getAdvancements();
		for (var advancement : advancements.getAllAdvancements()) {
			boolean guide = advancement.id().getNamespace().equals(Ashes.MOD_ID) && advancement.id().getPath().startsWith(GUIDE);
			helper.assertTrue(guide || advancement.value().display().isEmpty(), "still shown: " + advancement.id());
		}

		helper.succeed();
	}

	/** One that names an item that is not there does not load, and takes everything after it along. */
	@GameTest
	public void everyStepOfTheGuideIsShown(final GameTestHelper helper) throws IOException {
		var file = FabricLoader.getInstance().getModContainer(Ashes.MOD_ID).orElseThrow().findPath("assets/from-ashes-guide/lang/en_us.json").orElseThrow();
		var advancements = helper.getLevel().getServer().getAdvancements();
		for (String key : JsonParser.parseString(Files.readString(file)).getAsJsonObject().keySet()) {
			if (key.endsWith(".text")) {
				continue;
			}

			Identifier id = Ashes.id(GUIDE + key.replace("guide.from-ashes.", "").replace('.', '/'));
			var step = advancements.get(id);
			helper.assertTrue(step != null && step.value().display().isPresent(), "not in the guide, see the log: " + id);
			helper.assertTrue(advancements.tree().get(id) != null, "has no place on the screen: " + id);
		}

		helper.succeed();
	}

	@GameTest
	public void aStepIsDoneByDoingIt(final GameTestHelper helper) {
		ServerPlayer player = TestPlayers.survival(helper, new BlockPos(1, 1, 1));
		helper.assertTrue(!isDone(player, "first_day/cord") && !isDone(player, "copper/copper_axe"), "done before anything was made");
		give(player, new ItemStack(Harvesting.CORD));
		helper.assertTrue(isDone(player, "first_day/cord"), "a cord is not enough for the step of the cord");
		var materials = helper.getLevel().registryAccess().lookupOrThrow(Materials.REGISTRY);
		ItemStack axe = new ItemStack(ToolItems.AXE);
		axe.set(Materials.MATERIAL, materials.getOrThrow(Materials.key("flint")));
		give(player, axe);
		helper.assertTrue(isDone(player, "first_day/axe") && !isDone(player, "copper/copper_axe"), "a flint axe is an axe, but not of copper");
		ItemStack copper = new ItemStack(ToolItems.AXE);
		copper.set(Materials.MATERIAL, materials.getOrThrow(Materials.key("copper")));
		give(player, copper);
		helper.assertTrue(isDone(player, "copper/copper_axe"), "a copper axe does not end the age");
		helper.succeed();
	}

	private static void give(final ServerPlayer player, final ItemStack stack) {
		player.getInventory().add(stack);
		player.containerMenu.broadcastChanges();
	}

	private static boolean isDone(final ServerPlayer player, final String step) {
		var advancement = player.level().getServer().getAdvancements().get(Ashes.id(GUIDE + step));
		return advancement != null && player.getAdvancements().getOrStartProgress(advancement).isDone();
	}

	/** The book gets the recipe, and vanilla makes no pop-up for it. */
	@GameTest
	public void newRecipesGoIntoTheBookQuietly(final GameTestHelper helper) {
		ServerPlayer player = TestPlayers.survival(helper, new BlockPos(1, 1, 1));
		List<ClientboundRecipeBookAddPacket.Entry> told = new ArrayList<>();
		Connection connection = new Connection(PacketFlow.SERVERBOUND);
		new EmbeddedChannel(connection);
		player.connection = new ServerGamePacketListenerImpl(helper.getLevel().getServer(), connection, player, CommonListenerCookie.createInitial(player.getGameProfile(), false)) {
			@Override
			public void send(final Packet<?> packet) {
				if (packet instanceof ClientboundRecipeBookAddPacket recipes) {
					told.addAll(recipes.entries());
				}
			}
		};
		var recipe = helper.getLevel().recipeAccess().getRecipes().stream()
			.filter(holder -> holder.value() instanceof ShapedRecipe && holder.value().showNotification() && !player.getRecipeBook().contains(holder.id())).findFirst().orElseThrow();
		player.getRecipeBook().addRecipes(List.of(recipe), player);
		helper.assertTrue(player.getRecipeBook().contains(recipe.id()) && !told.isEmpty(), "it is not in the book");
		helper.assertTrue(told.stream().noneMatch(ClientboundRecipeBookAddPacket.Entry::notification), "it makes a pop-up");
		helper.succeed();
	}

	@GameTest
	public void butItStillCounts(final GameTestHelper helper) {
		ServerPlayer player = TestPlayers.survival(helper, new BlockPos(1, 1, 1));
		var advancements = helper.getLevel().getServer().getAdvancements();
		var root = advancements.get(Identifier.withDefaultNamespace("story/root"));
		helper.assertTrue(root != null && !root.value().criteria().isEmpty(), "it is gone, and data packs may ask for it");
		root.value().criteria().keySet().forEach(criterion -> player.getAdvancements().award(root, criterion));
		helper.assertTrue(player.getAdvancements().getOrStartProgress(root).isDone(), "it cannot be reached");
		helper.assertTrue(advancements.getAllAdvancements().stream().anyMatch(holder -> holder.id().getPath().startsWith("recipes/")), "no recipe is unlocked any more");
		helper.succeed();
	}
}
