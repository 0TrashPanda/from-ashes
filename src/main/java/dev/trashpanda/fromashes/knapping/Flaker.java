package dev.trashpanda.fromashes.knapping;

import dev.trashpanda.fromashes.core.Ashes;
import net.minecraft.tags.TagKey;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import org.jspecify.annotations.Nullable;

/** What you knock flakes off a shard with. */
public enum Flaker {
	/** Wide flakes along the sides. Too thick for the tip. */
	STICK(5.2, 5.2),
	/** Small flakes, just where you want them. */
	BONE(3.1, 3.1),
	/** The longer you press, the bigger the flake. */
	ANTLER(2.6, 5.8);

	private final TagKey<Item> tag = Ashes.itemTag("knapping/" + this.name().toLowerCase(java.util.Locale.ROOT));
	private final double smallest;
	private final double biggest;

	Flaker(final double smallest, final double biggest) {
		this.smallest = smallest;
		this.biggest = biggest;
	}

	public static @Nullable Flaker of(final ItemStack held) {
		for (Flaker flaker : values()) {
			if (held.is(flaker.tag)) {
				return flaker;
			}
		}

		return null;
	}

	public boolean reaches(final int y) {
		return this != STICK || !KnappedShape.isTip(y);
	}

	/** Whether it matters how long you press. */
	public boolean feelsPressure() {
		return this.biggest > this.smallest;
	}

	double size(final float pressure) {
		return this.smallest + (this.biggest - this.smallest) * pressure;
	}
}
