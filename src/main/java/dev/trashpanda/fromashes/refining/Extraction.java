package dev.trashpanda.fromashes.refining;

import dev.trashpanda.fromashes.geology.GeologyBlocks;
import dev.trashpanda.fromashes.geology.Mineral;
import dev.trashpanda.fromashes.geology.Rock;
import dev.trashpanda.fromashes.geology.RockVariety;
import net.minecraft.util.RandomSource;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import org.jspecify.annotations.Nullable;

import java.util.ArrayList;
import java.util.List;

/**
 * A way to get natural rock out of the ground. What comes out follows from two things only: what the block consists of, and how it was mined. This is
 * the one place where they meet, and datagen writes the loot tables for digging from it.
 *
 * <p>A chunk of rock is not pure: it holds the same traces as the plain block of that rock, and so does its dust. So a plain block breaks into nothing
 * but chunks and dust, and three chunks make that block again without anything gained. A richer block breaks into these as well, and into what it holds
 * on top of their traces.
 *
 * <p>Every piece is as heavy as one chunk. If it comes out smaller, it is as many bits or as much dust as a hammer makes of a chunk.
 */
public enum Extraction {
	/** With a tool in the hand. Mostly chunks, but a careless blow shatters a mineral now and then. */
	DIGGING(3, 0.12F, 0.25F, 0.1F),
	/** With hammer and chisel. Slow, and nothing is lost. */
	CHISELLING(3, 0.02F, 0.02F, 0.0F),
	/** Heated and cracked with cold water. Little is left whole. */
	CRACKING(3, 0.7F, 0.7F, 0.25F);

	/** From this share on, in percent, a mineral comes in chunks. Less of it only sits in the rock as small bits. */
	private static final float COMES_IN_CHUNKS = 10.0F;
	/** The share that is dust in rock that has already fallen apart. */
	private static final float CRUMBLED = 0.5F;
	/** Less than this, in percent, is not worth telling from the rock. */
	private static final float NOTHING = 1.0F;

	private final int pieces;
	private final float dust;
	private final float bits;
	private final float lost;

	/**
	 * @param dust the share of the rock that falls to dust
	 * @param bits the share of a mineral that breaks small, if it comes in chunks at all
	 * @param lost the share of a mineral that shatters, and is only dust among the dust of the rock
	 */
	Extraction(final int pieces, final float dust, final float bits, final float lost) {
		this.pieces = pieces;
		this.dust = dust;
		this.bits = bits;
		this.lost = lost;
	}

	/** How many pieces a block breaks into. */
	public int pieces() {
		return this.pieces;
	}

	/** The share of this mineral that shatters. Flint does not survive a fire at all. */
	public float lost(final Mineral mineral) {
		return this == CRACKING && mineral == Mineral.FLINT ? 1.0F : this.lost;
	}

	/** What each piece of such a block can be. */
	public List<Piece> of(final RockVariety variety) {
		List<Piece> found = new ArrayList<>();
		float dust = variety.isCrumbly() ? Math.max(CRUMBLED, this.dust) : this.dust;
		for (Rock rock : variety.rocks().keySet()) {
			float share = rock(variety, rock);
			found.add(new Piece(GeologyBlocks.chunk(rock), 1, share * (1.0F - dust), null));
			found.add(new Piece(Refining.dust(rock), Refining.PIECES, share * dust, null));
		}

		for (Mineral mineral : variety.percent().keySet()) {
			float share = extra(variety, mineral);
			if (share < NOTHING) {
				continue;
			}

			float lost = this.lost(mineral);
			if (lost > 0.0F) {
				found.add(new Piece(Refining.dust(variety.rock()), Refining.PIECES, share * lost, mineral));
			}

			if (lost == 1.0F) {
				continue;
			}

			float left = share * (1.0F - lost);
			Item chunk = GeologyBlocks.chunk(mineral);
			float bits = chunk == null || share < COMES_IN_CHUNKS ? 1.0F : this.bits;
			if (bits < 1.0F) {
				found.add(new Piece(chunk, 1, left * (1.0F - bits), null));
			}

			found.add(new Piece(Refining.bits(mineral), Refining.PIECES, left * bits, null));
		}

		return found;
	}

	/** Takes one block apart. Digging does this with a loot table instead. */
	public List<Piece> roll(final RockVariety variety, final RandomSource random) {
		List<Piece> all = this.of(variety);
		float sum = 0.0F;
		for (Piece piece : all) {
			sum += piece.chance();
		}

		List<Piece> rolled = new ArrayList<>();
		for (int i = 0; i < this.pieces; i++) {
			float at = random.nextFloat() * sum;
			Piece found = all.getLast();
			for (Piece piece : all) {
				at -= piece.chance();
				if (at < 0.0F) {
					found = piece;
					break;
				}
			}

			rolled.add(found);
		}

		return rolled;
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

	/**
	 * @param chance    compared to the others
	 * @param shattered the mineral that this dust was, or null
	 */
	public record Piece(Item item, int count, float chance, @Nullable Mineral shattered) {
		public ItemStack stack() {
			return new ItemStack(this.item, this.count);
		}
	}
}
