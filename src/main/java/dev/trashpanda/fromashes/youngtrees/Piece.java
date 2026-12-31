package dev.trashpanda.fromashes.youngtrees;

import com.mojang.serialization.Codec;
import com.mojang.serialization.codecs.RecordCodecBuilder;
import net.minecraft.util.StringRepresentable;

import java.util.ArrayList;
import java.util.List;

/** One block of the length of a felled young tree. */
public record Piece(Part part, Trim trim) {
	public static final Codec<Piece> CODEC = RecordCodecBuilder.create(piece -> piece.group(
		StringRepresentable.fromEnum(Part::values).fieldOf("part").forGetter(Piece::part),
		StringRepresentable.fromEnum(Trim::values).fieldOf("trim").forGetter(Piece::trim)
	).apply(piece, Piece::new));

	/** A whole tree, as it was cut. */
	public static List<Piece> tree(final int length) {
		List<Piece> tree = new ArrayList<>();
		for (int i = 0; i < length; i++) {
			tree.add(new Piece(i == length - 1 ? Part.TOP : i == 0 ? Part.FOOT : Part.STEM, Trim.BRANCHES));
		}

		return tree;
	}

	/** In blocks. */
	public double radius() {
		return this.part.width() / 32.0;
	}

	/** Against the others of its kind. A crown weighs more than such a thin trunk. */
	double weight() {
		double pixels = this.part.width() / 2.0;
		return pixels * pixels / 4.0 + (this.trim == Trim.BRANCHES ? Labour.CROWN_WEIGHS : 0.0);
	}
}
