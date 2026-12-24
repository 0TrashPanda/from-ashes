package dev.trashpanda.fromashes.butchering;

import com.mojang.serialization.Codec;
import com.mojang.serialization.codecs.RecordCodecBuilder;

import java.util.ArrayList;
import java.util.List;

/**
 * How far a dead animal has been taken apart.
 *
 * @param died world time, to know how old the meat is
 * @param gone numbers of the parts that are gone, whoever took them
 * @param work strokes on the part that is next
 */
record Carcass(long died, List<Integer> gone, int work) {
	static final Codec<Carcass> CODEC = RecordCodecBuilder.create(instance -> instance.group(
		Codec.LONG.fieldOf("died").forGetter(Carcass::died),
		Codec.INT.listOf().optionalFieldOf("gone", List.of()).forGetter(Carcass::gone),
		Codec.INT.optionalFieldOf("work", 0).forGetter(Carcass::work)
	).apply(instance, Carcass::new));
	static final int STROKES = 8;
	/** After this many ticks only bones are left. */
	static final long FALLS_APART = 6 * 24_000L;

	Carcass stroke() {
		return new Carcass(this.died, this.gone, this.work + 1);
	}

	Carcass without(final int part) {
		List<Integer> gone = new ArrayList<>(this.gone);
		gone.add(part);
		return new Carcass(this.died, List.copyOf(gone), 0);
	}

	/** The next part to cut, or -1 when nothing is left. */
	int next(final int parts) {
		for (int part = 0; part < parts; part++) {
			if (!this.gone.contains(part)) {
				return part;
			}
		}

		return -1;
	}

	boolean fallenApart(final long now) {
		return now - this.died > FALLS_APART;
	}
}
