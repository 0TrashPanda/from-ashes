package dev.trashpanda.fromashes.knapping;

import dev.trashpanda.fromashes.core.Ashes;
import net.minecraft.tags.TagKey;
import net.minecraft.util.RandomSource;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import org.jspecify.annotations.Nullable;

import java.util.List;

/** What you knock flakes off a shard with. */
public enum Flaker {
	/** Unwieldy: it lands somewhere near, takes off more or less than you want, and slides off easily. */
	STICK(5.2, 5.2, 1.6F, 4.0, 0.35, 1.5),
	/** Small flakes, just where you want them. */
	BONE(3.1, 3.1, 0.4F, 0.0, 0.0, 0.0),
	/** The longer you press, the bigger the flake. */
	ANTLER(2.6, 5.8, 0.6F, 1.0, 0.1, 0.0);

	private final TagKey<Item> tag = Ashes.itemTag("knapping/" + this.name().toLowerCase(java.util.Locale.ROOT));
	private final double smallest;
	private final double biggest;
	private final float slips;
	private final double strays;
	private final double uneven;
	private final double gouges;

	Flaker(final double smallest, final double biggest, final float slips, final double strays, final double uneven, final double gouges) {
		this.smallest = smallest;
		this.biggest = biggest;
		this.slips = slips;
		this.strays = strays;
		this.uneven = uneven;
		this.gouges = gouges;
	}

	public static @Nullable Flaker of(final ItemStack held) {
		for (Flaker flaker : values()) {
			if (held.is(flaker.tag)) {
				return flaker;
			}
		}

		return null;
	}

	/** How often it slips on this stone. Brittle stone does what it wants. */
	float slips(final float toughness) {
		return Math.clamp(0.28F - 0.46F * toughness, 0.03F, 0.25F) * this.slips;
	}

	/** Hits the edge at this spot, or as close to it as this thing lets you. */
	KnappedShape.Struck strike(final KnappedShape shape, final int x, final int y, final float pressure, final float sharpness, final boolean slipped, final RandomSource random) {
		List<int[]> spots = shape.edgeNear(x, y, this.strays);
		int[] spot = spots.get(random.nextInt(spots.size()));
		double size = this.size(pressure) * (0.55 + 0.5 * sharpness) * (1.0 + this.uneven * (2.0 * random.nextDouble() - 1.0));
		return shape.strike(spot[0], spot[1], size, this.gouges * random.nextDouble(), slipped, random.nextInt(KnappedShape.SHADES));
	}

	/** Whether it matters how long you press. */
	public boolean feelsPressure() {
		return this.biggest > this.smallest;
	}

	private double size(final float pressure) {
		return this.smallest + (this.biggest - this.smallest) * pressure;
	}
}
