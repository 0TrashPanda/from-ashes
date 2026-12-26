package dev.trashpanda.fromashes.test;

import io.netty.channel.embedded.EmbeddedChannel;
import net.fabricmc.fabric.api.gametest.v1.GameTest;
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
import net.minecraft.world.item.crafting.ShapedRecipe;

import java.util.ArrayList;
import java.util.List;

public class AdvancementTests {
	/** What has no display makes no pop-up and no message, and has no place on the screen. */
	@GameTest
	public void vanillaKeepsQuiet(final GameTestHelper helper) {
		var advancements = helper.getLevel().getServer().getAdvancements();
		for (var advancement : advancements.getAllAdvancements()) {
			helper.assertTrue(advancement.value().display().isEmpty(), "still shown: " + advancement.id());
		}

		helper.succeed();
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
