package dev.trashpanda.fromashes.whetstone;

import dev.trashpanda.fromashes.core.Ashes;
import dev.trashpanda.fromashes.material.Material;
import dev.trashpanda.fromashes.material.Materials;
import dev.trashpanda.fromashes.tools.ToolItems;
import dev.trashpanda.fromashes.tools.ToolParts;
import net.minecraft.core.component.DataComponents;
import net.minecraft.tags.TagKey;
import net.minecraft.world.item.ItemStack;

/** Stone chips and is done. Metal only gets blunt, so it can be ground again, until too little of it is left. */
final class Sharpening {
	private static final TagKey<Material> TAKES_A_NEW_EDGE = TagKey.create(Materials.REGISTRY, Ashes.id("takes_a_new_edge"));
	/** Uses that a stroke gives back, for one that is gone for good. */
	private static final int STROKE = 8;
	private static final int LEAST = 10;

	private Sharpening() {
	}

	static boolean isWorn(final ItemStack stack) {
		ToolParts parts = stack.get(ToolItems.PARTS);
		return parts != null && parts.head().is(TAKES_A_NEW_EDGE) && stack.getDamageValue() > 0 && stack.getMaxDamage() > LEAST;
	}

	static void stroke(final ItemStack tool) {
		int left = tool.getMaxDamage() - tool.getDamageValue();
		int most = tool.getMaxDamage() - 1;
		tool.set(DataComponents.MAX_DAMAGE, most);
		tool.setDamageValue(Math.max(0, most - left - STROKE));
	}
}
