package dev.trashpanda.fromashes.geology;

import net.minecraft.world.level.block.state.BlockState;
import org.jspecify.annotations.Nullable;

import java.util.HashMap;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

/**
 * What a block of natural rock consists of: a share of each mineral in percent, and rock for the rest. A block is its composition. It never matters
 * where it lies, and only world generation asks {@link Geology} which block belongs where.
 *
 * <p>This is the only table. What comes out of a block also depends on how it is mined, see {@link Extraction}. A share is close to the average
 * concentration of the ground that gets the block, so a body as a whole gives as much as {@link Geology} put into it.
 */
public record Composition(Rock rock, Map<Mineral, Integer> percent) {
	/** For each amount you can see, from 1 to 4. */
	private static final Map<Mineral, List<Composition>> MINERAL_ROCKS = new HashMap<>();

	static {
		amounts(Mineral.FLINT, new Shares(Mineral.FLINT, 12, 30, 49, 64));
		amounts(Mineral.HEMATITE, new Shares(Mineral.HEMATITE, 12, 30, 50, 77));
		amounts(Mineral.PYRITE, new Shares(Mineral.PYRITE, 12, 30, 50, 69));
		// Air and water never reach all of the copper, and always some of it.
		amounts(Mineral.NATIVE_COPPER, new Shares(Mineral.NATIVE_COPPER, 12, 30, 50, 76), new Shares(Mineral.MALACHITE, 2, 3, 5, 7));
		amounts(Mineral.MALACHITE, new Shares(Mineral.MALACHITE, 12, 30, 50, 76), new Shares(Mineral.NATIVE_COPPER, 2, 3, 5, 8));
	}

	private static void amounts(final Mineral visible, final Shares... parts) {
		List<Composition> amounts = MineralRockBlock.AMOUNT.getPossibleValues().stream().map(amount -> {
			Map<Mineral, Integer> percent = new LinkedHashMap<>();
			for (Shares part : parts) {
				percent.put(part.mineral, part.percent[amount - 1]);
			}

			return new Composition(visible.host(), percent);
		}).toList();
		MINERAL_ROCKS.put(visible, amounts);
	}

	/** Nothing but rock. */
	public static Composition of(final Rock rock) {
		return new Composition(rock, Map.of());
	}

	/** By how much of the mineral you see. */
	public static Composition of(final Mineral visible, final int amount) {
		return MINERAL_ROCKS.get(visible).get(amount - 1);
	}

	/** Null for anything that is not natural rock. */
	public static @Nullable Composition of(final BlockState state) {
		for (Mineral mineral : Mineral.values()) {
			if (state.is(GeologyBlocks.rock(mineral))) {
				return of(mineral, state.getValue(MineralRockBlock.AMOUNT));
			}
		}

		for (Rock rock : Rock.values()) {
			if (state.is(GeologyBlocks.rock(rock))) {
				return of(rock);
			}
		}

		return null;
	}

	private record Shares(Mineral mineral, int... percent) {
	}
}
