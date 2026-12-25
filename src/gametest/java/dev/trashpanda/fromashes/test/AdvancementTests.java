package dev.trashpanda.fromashes.test;

import net.fabricmc.fabric.api.gametest.v1.GameTest;
import net.minecraft.core.BlockPos;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.resources.Identifier;
import net.minecraft.server.level.ServerPlayer;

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
