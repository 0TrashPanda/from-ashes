package dev.trashpanda.fromashes.core;

import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.properties.BlockStateProperties;
import net.minecraft.world.level.block.state.properties.BooleanProperty;
import net.minecraft.world.level.block.state.properties.IntegerProperty;

/** What the state of a campfire tells everybody who feels or sees it: how large the flames are, and whether something still glows without them. */
public final class FireStates {
	/** From a handful of burning sticks to a full fire. A fire that nobody built, such as one from a command, is a full one. */
	public static final IntegerProperty SIZE = IntegerProperty.create("size", 1, 3);
	/** No flames, but warm. */
	public static final BooleanProperty EMBERS = BooleanProperty.create("embers");
	public static final int FULL = 3;
	private static final int EMBERS_LIGHT = 3;

	private FireStates() {
	}

	/** @param full what a full fire of this kind gives */
	public static int light(final BlockState state, final int full) {
		if (full == 0) {
			return state.getValue(EMBERS) ? EMBERS_LIGHT : 0;
		}

		return switch (state.getValue(SIZE)) {
			case 1 -> full * 3 / 5;
			case 2 -> full * 4 / 5;
			default -> full;
		};
	}

	/** The share of a full fire's heat that these flames give. */
	public static float heat(final BlockState state) {
		return switch (state.getValueOrElse(SIZE, FULL)) {
			case 1 -> 0.55F;
			case 2 -> 0.8F;
			default -> 1.0F;
		};
	}

	public static boolean glows(final BlockState state) {
		return state.getValueOrElse(EMBERS, false) && !state.getValueOrElse(BlockStateProperties.LIT, false);
	}
}
