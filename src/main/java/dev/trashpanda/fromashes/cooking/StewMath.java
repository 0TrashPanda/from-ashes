package dev.trashpanda.fromashes.cooking;

import java.util.List;

/** How filling a stew is, without the game. */
final class StewMath {
	/** Nothing drips into the fire, so a stew feeds a little better than the same food roasted. */
	private static final float BROTH = 1.2F;
	/** A pot takes two pieces per bowl of water, so nothing good is ever lost to this. */
	private static final int MOST = 20;

	private StewMath() {
	}

	/** Half drumsticks per bowl, when everything in the pot is divided over the bowls. */
	static int nutrition(final List<Integer> ingredients, final int bowls) {
		int total = ingredients.stream().mapToInt(Integer::intValue).sum();
		return Math.clamp(Math.round(total * BROTH / bowls), 1, MOST);
	}
}
