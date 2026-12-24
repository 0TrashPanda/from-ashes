package dev.trashpanda.fromashes.core;

import net.minecraft.core.component.DataComponents;
import net.minecraft.tags.TagKey;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;

/** Knives, and the sharp chips of stone that do the same for a while. */
public final class CuttingTools {
	public static final TagKey<Item> TAG = Ashes.itemTag("cutting_tools");
	private static final float SHARD_DULLS_CHANCE = 0.08F;

	private CuttingTools() {
	}

	/** One piece of work done with the tool in the main hand. */
	public static void wear(final ItemStack tool, final Player player) {
		if (tool.has(DataComponents.MAX_DAMAGE)) {
			tool.hurtAndBreak(1, player, EquipmentSlot.MAINHAND);
		} else if (player.getRandom().nextFloat() < SHARD_DULLS_CHANCE) {
			tool.consume(1, player);
		}
	}
}
