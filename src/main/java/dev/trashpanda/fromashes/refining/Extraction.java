package dev.trashpanda.fromashes.refining;

import dev.trashpanda.fromashes.geology.GeologyBlocks;
import dev.trashpanda.fromashes.geology.Mineral;
import dev.trashpanda.fromashes.geology.Rock;
import dev.trashpanda.fromashes.geology.RockVariety;
import net.minecraft.world.item.Item;

import java.util.ArrayList;
import java.util.List;

/**
 * A way to get natural rock out of the ground. What comes out follows from two things only: what the block consists of, and how it was mined. This is
 * the one place where they meet, and datagen writes the loot tables from it.
 *
 * <p>A chunk of rock is not pure: it holds the same traces as the plain block of that rock, and so does its dust. So a plain block breaks into nothing
 * but chunks and dust, and three chunks make that block again without anything gained. A richer block breaks into these as well, and into what it holds
 * on top of their traces.
 *
 * <p>Every piece is as heavy as one chunk. If it comes out smaller, it is as many bits or as much dust as a hammer makes of a chunk.
 */
public enum Extraction {
	/** With a tool in the hand. Mostly chunks. */
	DIGGING(3, 0.12F, 0.25F);

	/** From this share on, in percent, a mineral comes in chunks. Less of it only sits in the rock as small bits. */
	private static final float COMES_IN_CHUNKS = 10.0F;
	/** The share that is dust in rock that has already fallen apart. */
	private static final float CRUMBLED = 0.5F;
	/** Less than this, in percent, is not worth telling from the rock. */
	private static final float NOTHING = 1.0F;

	private final int pieces;
	private final float dust;
	private final float bits;

	/**
	 * @param dust the share of the rock that falls to dust
	 * @param bits the share of a mineral that breaks small, if it comes in chunks at all
	 */
	Extraction(final int pieces, final float dust, final float bits) {
		this.pieces = pieces;
		this.dust = dust;
		this.bits = bits;
	}

	/** How many pieces a block breaks into. */
	public int pieces() {
		return this.pieces;
	}

	/** What each piece of such a block can be. */
	public List<Piece> of(final RockVariety variety) {
		List<Piece> found = new ArrayList<>();
		float dust = variety.isCrumbly() ? CRUMBLED : this.dust;
		// What nobody can sort out stays in the dust.
		float hidden = 0.0F;
		for (Mineral mineral : variety.percent().keySet()) {
			float share = extra(variety, mineral);
			if (share >= NOTHING && !Refinable.of(mineral).comesOut()) {
				hidden += share;
			}
		}

		for (Rock rock : variety.rocks().keySet()) {
			float share = rock(variety, rock);
			found.add(new Piece(GeologyBlocks.chunk(rock), 1, share * (1.0F - dust)));
			found.add(new Piece(Refining.dust(rock), Refining.PIECES, share * dust + (rock == variety.rock() ? hidden : 0.0F)));
		}

		for (Mineral mineral : variety.percent().keySet()) {
			float share = extra(variety, mineral);
			if (share < NOTHING || !Refinable.of(mineral).comesOut()) {
				continue;
			}

			Item chunk = GeologyBlocks.chunk(mineral);
			float bits = chunk == null || share < COMES_IN_CHUNKS ? 1.0F : this.bits;
			if (bits < 1.0F) {
				found.add(new Piece(chunk, 1, share * (1.0F - bits)));
			}

			found.add(new Piece(Refining.bits(mineral), Refining.PIECES, share * bits));
		}

		return found;
	}

	/** How much of the block is like the plain form of one of its rocks, traces and all, in percent. */
	static float rock(final RockVariety variety, final Rock rock) {
		return 100.0F * variety.rocks().get(rock) / RockVariety.plain(rock).rocks().get(rock);
	}

	/** How much of a mineral there is on top of the traces in that, in percent. */
	static float extra(final RockVariety variety, final Mineral mineral) {
		float extra = variety.percent(mineral);
		for (Rock rock : variety.rocks().keySet()) {
			extra -= rock(variety, rock) / 100.0F * RockVariety.plain(rock).percent(mineral);
		}

		return extra;
	}

	/** @param chance compared to the others */
	public record Piece(Item item, int count, float chance) {
	}
}
