package dev.trashpanda.fromashes.fire;

import com.mojang.serialization.Codec;
import com.mojang.serialization.codecs.RecordCodecBuilder;
import net.minecraft.resources.Identifier;
import net.minecraft.util.StringRepresentable;
import org.jspecify.annotations.Nullable;

import java.util.ArrayList;
import java.util.List;
import java.util.Locale;

/**
 * Everything that lies in a fireplace and how far it has burnt, without the game. Tinder lights sticks, sticks light wood, and wood lights more wood.
 *
 * @param pieces in the order in which they were laid
 * @param embers ticks the bed of embers glows once the flames are gone. It grows while wood burns
 * @param banked the embers lie under ash, which keeps the air out: they hardly burn, and light nothing
 * @param ash    ticks of fuel that turned into ash
 * @param damp   from 0 to {@link #SOAKED}
 * @param clock  the world's clock when this was right. The clock jumps when a night is slept through, and runs on while nobody is near
 */
public record Pile(List<Piece> pieces, int embers, boolean banked, int ash, int damp, long clock) {
	public static final Codec<Pile> CODEC = RecordCodecBuilder.create(instance -> instance.group(
		Piece.CODEC.listOf().fieldOf("pieces").forGetter(Pile::pieces),
		Codec.INT.optionalFieldOf("embers", 0).forGetter(Pile::embers),
		Codec.BOOL.optionalFieldOf("banked", false).forGetter(Pile::banked),
		Codec.INT.optionalFieldOf("ash", 0).forGetter(Pile::ash),
		Codec.INT.optionalFieldOf("damp", 0).forGetter(Pile::damp),
		Codec.LONG.optionalFieldOf("clock", 0L).forGetter(Pile::clock)
	).apply(instance, Pile::new));

	/** So wet that a spark hardly has a chance. Half a minute of rain does it, and two minutes of dry air undo it. */
	static final int SOAKED = 2_400;
	private static final int RAIN_WETS = 4;
	private static final int FIRE_DRIES = 4;
	/** Soaked wood needs this many times as much warmth, on top of the usual. */
	private static final int DAMP_COSTS = 4;
	private static final int RAIN_BURNS = 3;

	/** Embers of light wood, and of oak or charcoal. Sticks only leave a few sparks. */
	static final int EMBERS_GLOW = 3_600;
	static final int LONG_EMBERS_GLOW = 7_200;
	private static final int STICKS_GLOW = 600;
	private static final int UNDER_ASH = 5;
	/** Ticks of burnt fuel in one piece of charcoal: more than a piece burns itself, and far more wood than a woodpile takes. */
	static final int COAL_TAKES = 14_000;
	/** Embers glow away to ash, so each piece also needs this many ticks of glow that are left. */
	static final int COAL_GLOWS = 1_200;
	private static final int RAIN_COOLS = 10;

	/** Heavy wood catches late and burns long. */
	static final int HARD = 9_000;
	/** One breath is worth this much warmth. */
	static final int BREATH = 60;
	private static final int MOST_ASH = 32_000;
	private static final int ASH_PER_ITEM = 8_000;
	/** Less than this is a black spot that the wind blows away. */
	static final int TRACE = 1_200;
	/** All that can lie on one place. */
	private static final int ROOM = 12;
	private static final int SLICE = 20;
	private static final int STICK = 500;
	private static final int OAK = 9_600;
	/** Nobody notices what happened longer ago. */
	private static final int LONGEST = 96_000;

	private static final float EASIER_EACH_TIME = 0.35F;

	/** The parts of a fire, from the ground up. */
	public enum Kind implements StringRepresentable {
		TINDER(3, 0, 0),
		KINDLING(8, 0, 0),
		/** A round log. */
		LOG(6, 2, 4),
		/** Poles, planks and everything that is split or sawn. */
		THIN(8, 1, 2),
		/** Charcoal, fat and other lumps. */
		LUMP(5, 1, 2);

		static final Codec<Kind> CODEC = StringRepresentable.fromEnum(Kind::values);
		/** How many places there are for it. */
		public final int places;
		private final int bulk;
		private final int flames;

		Kind(final int places, final int bulk, final int flames) {
			this.places = places;
			this.bulk = bulk;
			this.flames = flames;
		}

		boolean isWood() {
			return this.bulk > 0;
		}

		@Override
		public String getSerializedName() {
			return this.name().toLowerCase(Locale.ROOT);
		}
	}

	/**
	 * @param place which of the places for its kind it lies in
	 * @param full  ticks it burns by itself when it is new
	 * @param left  ticks of that which are left
	 * @param warm  how much warmth it has taken up on its way to catching fire
	 */
	public record Piece(Identifier item, Kind kind, int place, int full, int left, int warm, boolean alight) {
		static final Codec<Piece> CODEC = RecordCodecBuilder.create(instance -> instance.group(
			Identifier.CODEC.fieldOf("item").forGetter(Piece::item),
			Kind.CODEC.fieldOf("kind").forGetter(Piece::kind),
			Codec.INT.optionalFieldOf("place", 0).forGetter(Piece::place),
			Codec.INT.fieldOf("full").forGetter(Piece::full),
			Codec.INT.fieldOf("left").forGetter(Piece::left),
			Codec.INT.optionalFieldOf("warm", 0).forGetter(Piece::warm),
			Codec.BOOL.optionalFieldOf("alight", false).forGetter(Piece::alight)
		).apply(instance, Piece::new));

		/** The warmth it takes to catch fire. */
		int needs() {
			int needs = switch (this.kind) {
				case TINDER -> this.full > Tinder.PLAIN ? 100 : 180;
				case KINDLING -> 60;
				case THIN -> 150;
				case LOG -> this.full >= HARD ? 600 : 300;
				case LUMP -> this.full >= HARD ? 500 : 100;
			};
			// Charred wood catches sooner.
			return this.isWhole() ? needs : needs / 2;
		}

		/** Charcoal is as hot as a whole log. */
		private int flames() {
			return this.kind == Kind.LUMP && this.full >= HARD ? Kind.LOG.flames : this.kind.flames;
		}

		/** Nobody can tell that it was near a fire. */
		boolean isWhole() {
			return this.left * 10L >= this.full * 9L;
		}

		/** From 0, whole, to 3, nearly gone. */
		public int stage() {
			return this.isWhole() ? 0 : this.left * 2L > this.full ? 1 : this.left * 4L > this.full ? 2 : 3;
		}

		/** What has burnt down lies between the embers and leaves its place to the next one. */
		public boolean hasSlumped() {
			return this.stage() >= 2;
		}

		Piece with(final int left, final int warm, final boolean alight) {
			return new Piece(this.item, this.kind, this.place, this.full, left, warm, alight);
		}
	}

	/** How long tinder flares up. */
	static final class Tinder {
		static final int PLAIN = 200;
		static final int QUICK = 320;

		private Tinder() {
		}
	}

	/** The chance that this attempt works, after some that failed. */
	static float chanceToLight(final float first, final int failures) {
		return Math.min(1.0F, first * (1.0F + EASIER_EACH_TIME * failures));
	}

	static Pile empty(final long clock) {
		return new Pile(List.of(), 0, false, 0, 0, clock);
	}

	/**
	 * A fire that nobody laid, from a command for example: tinder, three sticks and as many logs as it takes.
	 *
	 * @param fuel what all of it burns, one after the other
	 */
	static Pile ofItself(final Identifier tinder, final int fuel, final boolean lit, final long clock) {
		List<Piece> pieces = new ArrayList<>();
		if (!lit && fuel > 0) {
			pieces.add(new Piece(tinder, Kind.TINDER, 0, Tinder.PLAIN, Tinder.PLAIN, 0, false));
		}

		int sticks = Math.min(fuel, 3 * STICK);
		for (int i = 0; i < 3 && sticks > 0; i++) {
			pieces.add(new Piece(Identifier.withDefaultNamespace("stick"), Kind.KINDLING, i, STICK, Math.max(1, sticks / 3), 0, lit));
		}

		int logs = Math.min(Kind.LOG.places, Math.ceilDiv(fuel - sticks, OAK));
		for (int i = 0; i < logs; i++) {
			pieces.add(new Piece(Identifier.withDefaultNamespace("oak_log"), Kind.LOG, i, OAK, Math.clamp((fuel - sticks) / logs, 1, OAK), 0, lit));
		}

		return new Pile(List.copyOf(pieces), 0, false, 0, 0, clock);
	}

	public boolean isLit() {
		return this.pieces.stream().anyMatch(Piece::alight);
	}

	public boolean has(final Kind kind) {
		return this.pieces.stream().anyMatch(piece -> piece.kind == kind);
	}

	boolean hasWood() {
		return this.pieces.stream().anyMatch(piece -> piece.kind.isWood());
	}

	/** Something lies in it that the flames have not reached yet. */
	boolean hasUncaught() {
		return this.pieces.stream().anyMatch(piece -> !piece.alight);
	}

	/** Nothing is left that is worth a place in the world. */
	boolean isGone() {
		return this.pieces.isEmpty() && this.embers == 0 && this.ash < TRACE;
	}

	/** Ticks of fuel in it. */
	int fuel() {
		return this.pieces.stream().filter(piece -> piece.kind != Kind.TINDER).mapToInt(Piece::left).sum();
	}

	int ashItems() {
		return this.ash < TRACE ? 0 : Math.min(4, 1 + this.ash / ASH_PER_ITEM);
	}

	/** From 1 to 3, how large the flames are. */
	int size() {
		int flames = 0;
		int sticks = 0;
		for (Piece piece : this.pieces) {
			if (piece.alight) {
				flames += piece.left * 12L < piece.full ? 0 : piece.left * 4L < piece.full ? piece.flames() / 2 : piece.flames();
				sticks += piece.kind == Kind.KINDLING ? 1 : 0;
			}
		}

		return flames >= 8 ? 3 : flames >= 4 || flames + sticks >= 5 ? 2 : 1;
	}

	/** How large they are while something falls on them. Rain keeps them down. */
	int size(final boolean rain) {
		return rain ? Math.max(1, this.size() - 1) : this.size();
	}

	/** Lays one more piece on it, or returns null when there is no place left. */
	@Nullable Pile with(final Identifier item, final Kind kind, final int full) {
		List<Integer> taken = this.pieces.stream().filter(piece -> piece.kind == kind && !piece.hasSlumped()).map(Piece::place).toList();
		int bulk = this.pieces.stream().filter(piece -> !piece.hasSlumped()).mapToInt(piece -> piece.kind.bulk).sum();
		long same = this.pieces.stream().filter(piece -> piece.kind == kind).count();
		if (taken.size() >= kind.places || bulk + kind.bulk > ROOM || same >= 2L * kind.places) {
			return null;
		}

		int place = 0;
		while (taken.contains(place)) {
			place++;
		}

		List<Piece> more = new ArrayList<>(this.pieces);
		more.add(new Piece(item, kind, place, full, full, 0, false));
		return new Pile(List.copyOf(more), this.embers, this.banked && kind != Kind.TINDER, this.ash, this.damp, this.clock);
	}

	Pile without(final Piece piece) {
		List<Piece> fewer = new ArrayList<>(this.pieces);
		fewer.remove(piece);
		return this.with(fewer);
	}

	Pile withoutAsh() {
		return new Pile(this.pieces, this.embers, this.banked, 0, this.damp, this.clock);
	}

	/** Counts from now on. Nothing happened to it before. */
	Pile at(final long clock) {
		return new Pile(this.pieces, this.embers, this.banked, this.ash, this.damp, clock);
	}

	/** Neither fire nor weather is at work on it. */
	boolean rests() {
		return !this.isLit() && this.embers == 0 && this.damp == 0;
	}

	Pile withDamp(final int damp) {
		return new Pile(this.pieces, this.embers, this.banked, this.ash, damp, this.clock);
	}

	private Pile with(final List<Piece> pieces) {
		return new Pile(List.copyOf(pieces), this.embers, this.banked, this.ash, this.damp, this.clock);
	}

	/** A spark falls into the tinder. */
	Pile sparked() {
		return this.kindled(Kind.TINDER);
	}

	/** A flame is held under it. Sticks are thin enough for that, logs are not. Returns null when nothing here catches. */
	@Nullable Pile touched() {
		return this.has(Kind.TINDER) ? this.kindled(Kind.TINDER) : this.has(Kind.KINDLING) ? this.kindled(Kind.KINDLING) : null;
	}

	/** Something that asks no questions set fire to it, such as a burning arrow. */
	Pile ablaze() {
		Pile lit = this.touched();
		return lit != null ? lit : this.with(this.pieces.stream().map(piece -> piece.with(piece.left, 0, true)).toList());
	}

	private Pile kindled(final Kind kind) {
		return new Pile(this.pieces.stream().map(piece -> piece.kind == kind ? piece.with(piece.left, 0, true) : piece).toList(),
			this.embers, false, this.ash, this.damp, this.clock);
	}

	/** The flames are gone. */
	Pile doused(final int embers, final boolean banked) {
		return new Pile(this.pieces.stream().map(piece -> piece.with(piece.left, 0, false)).toList(), embers, banked && embers > 0, this.ash, this.damp, this.clock);
	}

	/** Ash over it: no flames any more, and embers that last until the morning. */
	Pile covered() {
		return this.doused(this.embers, true);
	}

	/** Pieces of charcoal that are still in the embers. */
	int coals() {
		return this.isLit() ? 0 : Math.min(this.ash / COAL_TAKES, this.embers / COAL_GLOWS);
	}

	/**
	 * Earth or water on the embers, before they burn to ash: the charcoal in them stays, and lies there to be dug out.
	 *
	 * @param burns how long one piece of charcoal burns
	 */
	Pile saved(final Identifier charcoal, final int burns) {
		int coals = this.coals();
		Pile pile = this.doused(0, false);
		int saved = 0;
		for (Pile more = pile.with(charcoal, Kind.LUMP, burns); saved < coals && more != null; more = pile.with(charcoal, Kind.LUMP, burns)) {
			pile = more;
			saved++;
		}

		return new Pile(pile.pieces, 0, false, this.ash - saved * COAL_TAKES, this.damp, this.clock);
	}

	/** A breath of air makes embers bright, and what lies on them warm. */
	Pile blown() {
		boolean lit = this.isLit();
		if (!lit && this.embers == 0) {
			return this;
		}

		List<Piece> after = new ArrayList<>();
		boolean tinder = this.has(Kind.TINDER);
		for (Piece piece : this.pieces) {
			// Embers alone reach tinder well, sticks hardly and wood not at all.
			int breath = lit ? piece.kind == Kind.TINDER || piece.kind == Kind.KINDLING ? BREATH : BREATH / 2 + 10
				: piece.kind == Kind.TINDER ? BREATH + 10 : piece.kind == Kind.KINDLING && !tinder ? BREATH / 4 : 0;
			after.add(piece.alight ? piece : this.warmed(piece, breath));
		}

		return new Pile(List.copyOf(after), this.embers, false, this.ash, this.damp, this.clock);
	}

	private Piece warmed(final Piece piece, final int warmth) {
		int warm = piece.warm + warmth * SOAKED / (SOAKED + DAMP_COSTS * this.damp);
		return warm >= piece.needs() ? piece.with(piece.left, 0, true) : piece.with(piece.left, warm, false);
	}

	/**
	 * Time passes. A clock that was set back counts as one step.
	 *
	 * @param burns whether fuel is used up at all
	 */
	Pile after(final long now, final int step, final boolean rain, final boolean burns) {
		int passed = (int) Math.clamp(now - this.clock, step, LONGEST);
		Pile pile = new Pile(this.pieces, this.embers, this.banked, this.ash, this.damp, now - passed);
		while (passed > 0) {
			int slice = Math.min(passed, SLICE);
			pile = pile.slice(slice, rain, burns);
			passed -= slice;
			if (!burns || !pile.isLit() && pile.embers == 0) {
				// Only the damp still changes, and that is a straight line.
				int damp = pile.isLit() ? pile.damp : Math.clamp(pile.damp + (rain ? (long) RAIN_WETS * passed : -passed), 0, SOAKED);
				return new Pile(pile.pieces, pile.embers, pile.banked, pile.ash, damp, now);
			}
		}

		return pile;
	}

	private int alight(final Kind... kinds) {
		int alight = 0;
		for (Piece piece : this.pieces) {
			for (Kind kind : kinds) {
				alight += piece.alight && piece.kind == kind ? 1 : 0;
			}
		}

		return alight;
	}

	private Pile slice(final int ticks, final boolean rain, final boolean burns) {
		long then = this.clock + ticks;
		if (!this.isLit()) {
			int damp = Math.clamp(rain ? this.damp + ticks * RAIN_WETS : this.damp - ticks, 0, SOAKED);
			int cools = Math.max(1, (this.banked ? ticks / UNDER_ASH : ticks) * (rain ? RAIN_COOLS : 1));
			List<Piece> after = this.pieces;
			if (this.embers > 0 && !this.banked && !rain && this.has(Kind.TINDER)) {
				after = this.pieces.stream().map(piece -> piece.kind == Kind.TINDER ? this.warmed(piece, ticks / 2) : piece).toList();
			}

			int embers = Math.max(0, this.embers - cools);
			return new Pile(after, embers, this.banked && embers > 0, this.ash, damp, then);
		}

		int tinder = this.alight(Kind.TINDER);
		int sticks = this.alight(Kind.KINDLING);
		int wood = this.alight(Kind.LOG, Kind.THIN, Kind.LUMP);
		int toSticks = ticks * (tinder + 2 * sticks + 4 * wood) / (rain ? 2 : 1);
		int toWood = ticks * (sticks + 4 * wood) / (rain ? 2 : 1);
		int embers = this.embers;
		int ash = this.ash;
		List<Piece> after = new ArrayList<>();
		for (Piece piece : this.pieces) {
			if (!piece.alight) {
				after.add(this.warmed(piece, piece.kind.isWood() ? toWood : toSticks));
				continue;
			}

			int used = !burns ? 0 : piece.kind == Kind.TINDER ? ticks : this.share(ticks, piece.kind.isWood() ? wood : sticks) * (rain ? RAIN_BURNS : 1);
			int left = Math.max(0, piece.left - used);
			int most = piece.kind.isWood() ? piece.full >= HARD ? LONG_EMBERS_GLOW : EMBERS_GLOW : piece.kind == Kind.KINDLING ? STICKS_GLOW : 0;
			embers = Math.max(embers, Math.min(most, this.embers + ticks));
			ash = Math.min(MOST_ASH, ash + piece.left - left);
			if (left > 0) {
				after.add(piece.with(left, 0, true));
			}
		}

		return new Pile(List.copyOf(after), embers, false, ash, Math.max(0, this.damp - (rain ? 0 : ticks * FIRE_DRIES)), then);
	}

	/** Pieces that burn together share the air: two last nearly twice as long as one, and a full fire is hungrier. */
	private int share(final int ticks, final int together) {
		long numerator = 4L + together;
		long denominator = 5L * together;
		return (int) (Math.floorDiv((this.clock + ticks) * numerator, denominator) - Math.floorDiv(this.clock * numerator, denominator));
	}

	/** Ticks until the last flame dies, when nobody adds anything and it stays dry. */
	int lasts() {
		Pile pile = new Pile(this.pieces.stream().filter(piece -> piece.kind != Kind.TINDER).map(piece -> piece.with(piece.left, 0, true)).toList(), 0, false, 0, 0, 0L);
		while (pile.isLit() && pile.clock < LONGEST) {
			pile = pile.slice(100, false, true);
		}

		return (int) pile.clock;
	}
}
