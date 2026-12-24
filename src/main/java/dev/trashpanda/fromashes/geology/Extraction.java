package dev.trashpanda.fromashes.geology;

import net.minecraft.world.item.Item;

import java.util.LinkedHashMap;
import java.util.Map;

/**
 * A way to get natural rock out of the ground. What comes out follows from two things only: what the block consists of, and how it was mined. This is
 * the one place where they meet, and datagen writes the loot tables from it.
 */
public enum Extraction {
	/** With a tool in the hand. The block falls into pieces, and each is one of its parts by chance. */
	DIGGING(3);

	private final int pieces;

	Extraction(final int pieces) {
		this.pieces = pieces;
	}

	/** How many pieces a block breaks into. */
	public int pieces() {
		return this.pieces;
	}

	/** What a piece of such a block can be, each with its chance in percent. Together they make 100. */
	public Map<Item, Integer> chunks(final Composition composition) {
		Map<Item, Integer> chunks = new LinkedHashMap<>();
		int rest = 100;
		for (Map.Entry<Mineral, Integer> part : composition.percent().entrySet()) {
			chunks.put(GeologyBlocks.chunk(part.getKey()), part.getValue());
			rest -= part.getValue();
		}

		chunks.put(GeologyBlocks.chunk(composition.rock()), rest);
		return chunks;
	}
}
