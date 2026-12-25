package dev.trashpanda.fromashes.refining;

import net.minecraft.util.RandomSource;
import net.minecraft.world.item.ItemStack;

/** Something small enough for water to part the mineral from the rock. */
public interface Washable {
	/** What one of it turns out to be: a clean mineral or grit. */
	ItemStack sort(Method method, RandomSource random);

	/** How many of it wash in the time of one crushed piece. */
	default int atOnce() {
		return 1;
	}
}
