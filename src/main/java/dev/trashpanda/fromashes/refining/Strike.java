package dev.trashpanda.fromashes.refining;

import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;

/**
 * What a hammer does to something on a crushing stone.
 *
 * @param uses  how many it takes at once
 * @param blows how many blows that needs
 */
public record Strike(int uses, int blows, Item result, int count) {
	ItemStack results() {
		return new ItemStack(this.result, this.count);
	}
}
