package dev.trashpanda.fromashes.cooking;

/** Melting fat out of raw fat, in numbers, without the game. */
final class Rendering {
	/** Ticks over a fire. */
	static final int TAKES = 2_400;
	/** From here on the lumps are soft and shiny. */
	private static final int SOFTENS = 900;
	/** Pieces of fat for one scrap. */
	private static final int FAT_PER_SCRAP = 2;

	private Rendering() {
	}

	static boolean isSoft(final int progress) {
		return progress >= SOFTENS;
	}

	/** Even one piece leaves something behind. */
	static int scraps(final int fat) {
		return Math.ceilDiv(fat, FAT_PER_SCRAP);
	}

	/** How far the pot is after one more piece, which still has everything ahead of it, when the whole then takes another time. */
	static int progressWithOneMore(final int progress, final int pieces, final int took, final int takes) {
		return (int) ((long) progress * pieces / (pieces + 1) * takes / took);
	}
}
