package dev.trashpanda.fromashes.youngtrees;

import com.mojang.serialization.Codec;
import com.mojang.serialization.codecs.RecordCodecBuilder;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.util.Mth;
import net.minecraft.util.StringRepresentable;
import net.minecraft.world.level.block.state.BlockState;

import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

/**
 * A felled young tree that does not lie flat, or a part of one. All of it is known to every block that it passes through.
 *
 * @param foot  the block of its stump, or where that was
 * @param first how many pieces were cut off before the lowest one that is left
 */
public record LeaningTree(YoungTree kind, Direction to, BlockPos foot, int first, List<Piece> pieces, Pose pose) {
	public static final Codec<LeaningTree> CODEC = RecordCodecBuilder.create(tree -> tree.group(
		StringRepresentable.fromEnum(YoungTree::values).fieldOf("kind").forGetter(LeaningTree::kind),
		Direction.CODEC.fieldOf("to").forGetter(LeaningTree::to),
		BlockPos.CODEC.fieldOf("foot").forGetter(LeaningTree::foot),
		Codec.INT.fieldOf("first").forGetter(LeaningTree::first),
		Piece.CODEC.listOf(1, 16).fieldOf("pieces").forGetter(LeaningTree::pieces),
		Pose.CODEC.fieldOf("pose").forGetter(LeaningTree::pose)
	).apply(tree, LeaningTree::new));
	private static final double SAMPLE = 1.0 / 16.0;

	/** The same piece if it lay flat, with everything that is known about it. */
	public BlockState flat(final int piece) {
		return YoungTrees.FELLED.defaultBlockState().setValue(FelledTrunkBlock.KIND, this.kind).setValue(FelledTrunkBlock.FACING, this.to)
			.setValue(FelledTrunkBlock.PART, this.pieces.get(piece).part()).setValue(FelledTrunkBlock.TRIM, this.pieces.get(piece).trim());
	}

	/** Where that piece would lie on flat ground. Its twigs grow by this place, so they stay the same when it moves. */
	public BlockPos row(final int piece) {
		return this.foot.relative(this.to, this.first + piece + 1);
	}

	public LeaningTree posed(final Pose pose) {
		return new LeaningTree(this.kind, this.to, this.foot, this.first, this.pieces, pose);
	}

	LeaningTree with(final int piece, final Trim trim) {
		List<Piece> pieces = new ArrayList<>(this.pieces);
		pieces.set(piece, new Piece(pieces.get(piece).part(), trim));
		return new LeaningTree(this.kind, this.to, this.foot, this.first, List.copyOf(pieces), this.pose);
	}

	/** What is left of it without some pieces, one bit for each. */
	List<LeaningTree> without(final int gone) {
		List<LeaningTree> left = new ArrayList<>();
		int from = 0;
		for (int i = 0; i <= this.pieces.size(); i++) {
			if (i == this.pieces.size() || (gone & 1 << i) != 0) {
				if (i > from) {
					left.add(new LeaningTree(this.kind, this.to, this.foot, this.first + from, List.copyOf(this.pieces.subList(from, i)), this.pose.part(from, i)));
				}

				from = i + 1;
			}
		}

		return left;
	}

	/** Where its trunk really begins. */
	double begins() {
		return this.pieces.getFirst().part() == Part.FOOT ? Fall.BEGINS : 0.0;
	}

	/** Every block that its trunk goes through, with how much of each piece is in it. */
	Map<BlockPos, int[]> cells() {
		Map<BlockPos, int[]> cells = new LinkedHashMap<>();
		for (double along = this.begins() + SAMPLE / 2.0; along < this.pieces.size(); along += SAMPLE) {
			int piece = (int) along;
			double middle = this.pieces.get(piece).radius();
			cells.computeIfAbsent(this.at(this.pose.x(along, middle), this.pose.y(along, middle)), pos -> new int[this.pieces.size()])[piece]++;
		}

		return cells;
	}

	private BlockPos at(final double x, final double y) {
		return this.foot.relative(this.to, Mth.floor(x)).above(Mth.floor(y));
	}
}
