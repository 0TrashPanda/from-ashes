package dev.trashpanda.fromashes.carts;

import net.minecraft.world.Container;
import net.minecraft.world.item.ItemStack;

/**
 * Counts like a bundle: what matters is how much of a stack something is, not how many kinds there are.
 * Everything is counted in 64ths of a stack.
 */
public final class Load {
	/** As much as a player carries in every slot together. */
	public static final int MOST = 36 * 64;

	private Load() {
	}

	/** Bulky things that stack to 8 take eight times the room of small ones. */
	public static int of(final int maxStackSize) {
		return Math.ceilDiv(64, Math.max(1, maxStackSize));
	}

	public static int of(final Container container) {
		int load = 0;
		for (int slot = 0; slot < container.getContainerSize(); slot++) {
			ItemStack stack = container.getItem(slot);
			load += stack.isEmpty() ? 0 : of(stack.getMaxStackSize()) * stack.getCount();
		}

		return load;
	}

	/** How many more of an item fit. */
	public static int room(final Container container, final ItemStack stack) {
		return Math.max(0, MOST - of(container)) / of(stack.getMaxStackSize());
	}

	/** 0 to 1. */
	public static float share(final Container container) {
		return Math.min(1.0F, of(container) / (float) MOST);
	}
}
