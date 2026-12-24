package dev.trashpanda.fromashes.refining;

import dev.trashpanda.fromashes.geology.GeologyBlocks;
import dev.trashpanda.fromashes.geology.Mineral;
import dev.trashpanda.fromashes.geology.RockVariety;
import net.minecraft.world.item.Item;

import java.util.ArrayList;
import java.util.List;

/**
 * A way to get natural rock out of the ground. What comes out follows from two things only: what the block consists of, and how it was mined. This is
 * the one place where they meet, and datagen writes the loot tables from it.
 *
 * <p>A chunk of rock is not pure: it holds the same traces as the plain block of that rock. So a plain block breaks into nothing but chunks, and three
 * chunks make that block again without anything gained. A richer block breaks into such chunks as well, and into what it holds on top of their traces.
 */
public enum Extraction {
	/** With a tool in the hand. */
	DIGGING(3);

	/** From this share on, in percent, a mineral comes in chunks. Less of it only sits in the rock as small bits. */
	private static final float COMES_IN_CHUNKS = 10.0F;
	/** Less than this, in percent, is not worth telling from the rock. */
	private static final float NOTHING = 1.0F;

	private final int pieces;

	Extraction(final int pieces) {
		this.pieces = pieces;
	}

	/** How many pieces a block breaks into. */
	public int pieces() {
		return this.pieces;
	}

	/** What each piece of such a block can be. */
	public List<Piece> of(final RockVariety variety) {
		List<Piece> found = new ArrayList<>();
		float rock = rock(variety);
		found.add(new Piece(GeologyBlocks.chunk(variety.rock()), 1, rock));
		for (Mineral mineral : variety.percent().keySet()) {
			float share = extra(variety, mineral);
			if (share < NOTHING) {
				continue;
			}

			Item chunk = GeologyBlocks.chunk(mineral);
			found.add(chunk != null && share >= COMES_IN_CHUNKS ? new Piece(chunk, 1, share) : new Piece(Refining.bits(mineral), Refining.PIECES, share));
		}

		return found;
	}

	/** How much of the block is like the plain rock, traces and all, in percent. */
	static float rock(final RockVariety variety) {
		return 100.0F * variety.rockPercent() / RockVariety.plain(variety.rock()).rockPercent();
	}

	/** How much of a mineral there is on top of the traces in that, in percent. */
	static float extra(final RockVariety variety, final Mineral mineral) {
		return variety.percent(mineral) - rock(variety) / 100.0F * RockVariety.plain(variety.rock()).percent(mineral);
	}

	/** @param chance compared to the others */
	public record Piece(Item item, int count, float chance) {
	}
}
