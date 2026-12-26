package dev.trashpanda.fromashes.fire;

import com.mojang.serialization.Codec;
import com.mojang.serialization.codecs.RecordCodecBuilder;
import net.minecraft.resources.Identifier;
import org.jspecify.annotations.Nullable;

import java.util.List;

/**
 * What can be seen of a pile. Players get this instead of the pile, so that a fire only sends something, and is only drawn anew, when it looks different.
 *
 * @param ash from 0 to 3
 */
public record Look(List<Piece> pieces, int ash, boolean embers, boolean banked, boolean damp) {
	public static final Codec<Look> CODEC = RecordCodecBuilder.create(instance -> instance.group(
		Piece.CODEC.listOf().fieldOf("pieces").forGetter(Look::pieces),
		Codec.INT.optionalFieldOf("ash", 0).forGetter(Look::ash),
		Codec.BOOL.optionalFieldOf("embers", false).forGetter(Look::embers),
		Codec.BOOL.optionalFieldOf("banked", false).forGetter(Look::banked),
		Codec.BOOL.optionalFieldOf("damp", false).forGetter(Look::damp)
	).apply(instance, Look::new));

	/** @param stage from 0, whole, to 3, nearly gone */
	public record Piece(Identifier item, Pile.Kind kind, int place, int stage, boolean alight) {
		static final Codec<Piece> CODEC = RecordCodecBuilder.create(instance -> instance.group(
			Identifier.CODEC.fieldOf("item").forGetter(Piece::item),
			Pile.Kind.CODEC.fieldOf("kind").forGetter(Piece::kind),
			Codec.INT.fieldOf("place").forGetter(Piece::place),
			Codec.INT.fieldOf("stage").forGetter(Piece::stage),
			Codec.BOOL.fieldOf("alight").forGetter(Piece::alight)
		).apply(instance, Piece::new));
	}

	static Look of(final Pile pile) {
		return new Look(pile.pieces().stream().map(piece -> new Piece(piece.item(), piece.kind(), piece.place(), piece.stage(), piece.alight())).toList(),
			pile.ash() == 0 ? 0 : pile.ash() < 4_000 ? 1 : pile.ash() < 14_000 ? 2 : 3, pile.embers() > 0, pile.banked(), pile.damp() > Pile.SOAKED / 4);
	}

	/** Whether there is enough of it to lay something to cook on. */
	public boolean carriesFood() {
		return this.pieces.stream().anyMatch(piece -> piece.kind != Pile.Kind.TINDER);
	}

	public boolean has(final Pile.Kind kind) {
		return this.pieces.stream().anyMatch(piece -> piece.kind == kind);
	}

	/** How high it reaches, in sixteenths of a block. What is lower than a stick is no obstacle. */
	double height() {
		double height = this.ash > 0 || this.embers ? 1.0 : 0.0;
		for (Piece piece : this.pieces) {
			boolean low = piece.stage >= 2;
			height = Math.max(height, switch (piece.kind) {
				case TINDER -> 2.0;
				case KINDLING -> low ? 2.0 : 6.0;
				case LOG -> low ? 3.0 : piece.place < 2 ? 4.0 : piece.place < 4 ? 7.0 : 10.0;
				case THIN -> low ? 2.0 : 9.0;
				case LUMP -> 3.0;
			});
		}

		return height;
	}

	/** You walk through tinder and sticks, and around logs. */
	public boolean isObstacle() {
		return this.pieces.stream().anyMatch(piece -> piece.kind.isWood() && piece.stage < 2);
	}

	/** @param food a bit for each of the four places where something cooks */
	public record Shown(Look look, int food) {
	}

	/** A campfire block that remembers how it looks. */
	public interface Holder {
		@Nullable Look fromAshes$look();

		void fromAshes$look(@Nullable Look look);
	}
}
