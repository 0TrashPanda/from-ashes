package dev.trashpanda.fromashes.knapping;

import com.mojang.serialization.Codec;
import com.mojang.serialization.DataResult;
import io.netty.buffer.ByteBuf;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.network.codec.StreamCodec;
import org.jspecify.annotations.Nullable;

import java.nio.ByteBuffer;
import java.util.ArrayDeque;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.Comparator;
import java.util.List;

/**
 * The outline of a shard that somebody works on, seen from above with its tip up. Nobody chooses what it becomes: it is
 * whatever it looks like. It never changes, every blow gives a new one.
 */
public final class KnappedShape {
	public static final int WIDTH = 28;
	public static final int HEIGHT = 40;
	/** Scars of flakes come in this many shades, so that you can tell them apart. */
	public static final int SHADES = 4;

	private static final byte GONE = 0;
	private static final byte RAW = 1;
	private static final byte FLAKED = 2;

	private static final int TOP = 2;
	private static final int TIP_ENDS = 11;
	/** Below this it is bound to a handle, so nobody looks at the edge there. */
	private static final int BASE_STARTS = 34;
	private static final int CRUMB = 45;
	private static final int SMALL = 235;
	private static final int SHORT = 23;
	private static final double SIDE_DONE = 0.75;
	private static final double TIP_DONE = 0.65;
	private static final double SMALL_DONE = 0.4;
	/** Shorter than this it is no arrow tip either. */
	private static final int TINY = 8;
	/** Rows that have to be narrow. */
	private static final int POINT = 4;
	private static final double ALIKE = 0.75;
	/** There is less of a small thing, so a lump on it shows more. */
	private static final double SMALL_ALIKE = 0.83;

	public static final Codec<KnappedShape> CODEC = Codec.BYTE_BUFFER.comapFlatMap(buffer -> {
		byte[] cells = new byte[buffer.remaining()];
		buffer.duplicate().get(cells);
		return isValid(cells) ? DataResult.success(new KnappedShape(cells)) : DataResult.error(() -> "Not a knapped shape");
	}, shape -> ByteBuffer.wrap(shape.cells.clone()));
	public static final StreamCodec<ByteBuf, KnappedShape> STREAM_CODEC = ByteBufCodecs.byteArray(WIDTH * HEIGHT).map(cells -> {
		if (!isValid(cells)) {
			throw new IllegalArgumentException("Not a knapped shape");
		}

		return new KnappedShape(cells);
	}, shape -> shape.cells);

	private final byte[] cells;

	private KnappedShape(final byte[] cells) {
		this.cells = cells;
	}

	private static boolean isValid(final byte[] cells) {
		if (cells.length != WIDTH * HEIGHT) {
			return false;
		}

		for (byte cell : cells) {
			if (cell < GONE || cell >= FLAKED + SHADES) {
				return false;
			}
		}

		return true;
	}

	/** As it came off the rock. No two are the same. */
	public static KnappedShape raw(final long seed) {
		byte[] cells = new byte[WIDTH * HEIGHT];
		double wave = Math.floorMod(seed, 628) / 100.0;
		double left = 9.6 + Math.floorMod(seed / 628, 10) / 10.0;
		double right = 9.2 + Math.floorMod(seed / 6_280, 10) / 10.0;
		for (int y = TOP; y < HEIGHT - 1; y++) {
			double along = (y - TOP) / (HEIGHT - 4.0);
			double swell = Math.pow(Math.max(0.0, Math.sin(Math.PI * (0.16 + 0.72 * along))), 0.55);
			for (int x = 0; x < WIDTH; x++) {
				double across = x - WIDTH / 2 + 0.5;
				double half = across < 0.0 ? left * swell + 0.7 * Math.sin(y * 0.9 + wave) : right * swell + 0.7 * Math.sin(y * 0.8 + 2.0 * wave);
				if (Math.abs(across) <= half) {
					cells[y * WIDTH + x] = RAW;
				}
			}
		}

		return new KnappedShape(cells);
	}

	/** A knife blade that somebody takes up again: one side is sharp already. */
	public static KnappedShape blade(final long seed) {
		KnappedShape shape = raw(seed);
		for (int y = TIP_ENDS; y < BASE_STARTS; y++) {
			for (int x = WIDTH - 1; x >= WIDTH / 2; x--) {
				if (shape.isEdge(x, y)) {
					shape = shape.strike(x, y, 5.0, false, y / 5).shape();
					break;
				}
			}
		}

		return shape;
	}

	private int top() {
		int first = 0;
		while (first < this.cells.length && this.cells[first] == GONE) {
			first++;
		}

		return first / WIDTH;
	}

	private int bottom() {
		int last = this.cells.length - 1;
		while (last > 0 && this.cells[last] == GONE) {
			last--;
		}

		return last / WIDTH;
	}

	/**
	 * How far good work leaves the stone on both sides of the middle: a long leaf, or a small triangle if the piece is too short for that.
	 * It starts where the stone does, so a point that broke off can be made again further down.
	 */
	private static double keeps(final int y, final int top, final int bottom) {
		double along = (y - top) / (double) Math.max(1, bottom - top);
		if (along < 0.0 || along > 1.0) {
			return -1.0;
		}

		double half = bottom - top < SHORT ? 0.32 * (bottom - top) * Math.min(1.0, along / 0.85)
			: along < 0.62 ? 7.8 * Math.pow(along / 0.62, 0.72) : 7.8 - 9.5 * (along - 0.62);
		return Math.max(1.0, half);
	}

	/** How much of it lies within a good shape and fills it, from 0 to 1. */
	double likeness() {
		int top = this.top();
		int bottom = this.bottom();
		int both = 0;
		int either = 0;
		for (int y = 0; y < HEIGHT; y++) {
			for (int x = 0; x < WIDTH; x++) {
				boolean good = Math.abs(x - WIDTH / 2 + 0.5) <= keeps(y, top, bottom);
				boolean here = this.has(x, y);
				both += good && here ? 1 : 0;
				either += good || here ? 1 : 0;
			}
		}

		return either == 0 ? 0.0 : both / (double) either;
	}

	/** Whether a lump still sticks out of a good shape. */
	private boolean hasLump() {
		int top = this.top();
		int bottom = this.bottom();
		for (int y = top; y <= bottom; y++) {
			for (int x = 0; x < WIDTH; x++) {
				if (this.has(x, y) && Math.abs(x - WIDTH / 2 + 0.5) > keeps(y, top, bottom) + 1.5) {
					return true;
				}
			}
		}

		return false;
	}

	/** Whether the upper end is narrow. */
	private boolean isPointed() {
		int top = this.top();
		int point = 0;
		int widest = 0;
		for (int y = top; y < HEIGHT; y++) {
			int width = 0;
			for (int x = 0; x < WIDTH; x++) {
				width += this.has(x, y) ? 1 : 0;
			}

			widest = Math.max(widest, width);
			point += y < top + POINT ? width : 0;
		}

		return point <= widest * POINT * 0.5;
	}

	/** Long, but worn too thin for a blade. Broken shorter, it can still become something. */
	public boolean isThin() {
		return this.area() < SMALL && this.bottom() - this.top() >= SHORT;
	}

	private int area() {
		int area = 0;
		for (byte cell : this.cells) {
			area += cell == GONE ? 0 : 1;
		}

		return area;
	}

	public boolean has(final int x, final int y) {
		return x >= 0 && y >= 0 && x < WIDTH && y < HEIGHT && this.cells[y * WIDTH + x] != GONE;
	}

	/** From 0 to {@link #SHADES}, or -1 where the old skin of the stone still is. */
	public int shade(final int x, final int y) {
		return this.has(x, y) && this.cells[y * WIDTH + x] >= FLAKED ? this.cells[y * WIDTH + x] - FLAKED : -1;
	}

	public boolean isEdge(final int x, final int y) {
		return this.has(x, y) && !(this.has(x - 1, y) && this.has(x + 1, y) && this.has(x, y - 1) && this.has(x, y + 1));
	}

	/** The spots of the edge no further away than this. The spot itself is always one of them. */
	List<int[]> edgeNear(final int atX, final int atY, final double distance) {
		List<int[]> spots = new ArrayList<>();
		spots.add(new int[]{atX, atY});
		for (int y = 0; y < HEIGHT; y++) {
			for (int x = 0; x < WIDTH; x++) {
				if ((x != atX || y != atY) && Math.hypot(x - atX, y - atY) <= distance && this.isEdge(x, y)) {
					spots.add(new int[]{x, y});
				}
			}
		}

		return spots;
	}

	public static boolean isTip(final int y) {
		return y < TIP_ENDS;
	}

	public boolean isUntouched() {
		for (byte cell : this.cells) {
			if (cell >= FLAKED) {
				return false;
			}
		}

		return true;
	}

	/**
	 * Knocks a flake off the edge. It runs towards a good shape by itself. Hit where that is already reached, and the piece gets smaller.
	 *
	 * @param size    how far the flake reaches
	 * @param slipped takes off too much
	 */
	public Struck strike(final int atX, final int atY, final double size, final boolean slipped, final int shade) {
		return this.strike(atX, atY, size, 0.0, slipped, shade);
	}

	/** @param gouge how deep it bites into the good part as well */
	Struck strike(final int atX, final int atY, final double size, final double gouge, final boolean slipped, final int shade) {
		byte[] after = this.cells.clone();
		int top = this.top();
		int bottom = this.bottom();
		byte scar = (byte) (FLAKED + Math.floorMod(shade, SHADES));
		boolean flew = false;
		for (int y = 0; y < HEIGHT; y++) {
			for (int x = 0; x < WIDTH; x++) {
				double distance = Math.hypot(x - atX, y - atY);
				if (after[y * WIDTH + x] == GONE || distance > size + 1.0) {
					continue;
				}

				if (Math.abs(x - WIDTH / 2 + 0.5) > keeps(y, top, bottom)) {
					after[y * WIDTH + x] = GONE;
					flew = true;
				} else if (distance <= size) {
					after[y * WIDTH + x] = scar;
				}
			}
		}

		double bite = Math.max(gouge, slipped ? size * 0.6 : flew ? 0.0 : size * 0.42);
		if (bite > 0.0) {
			for (int y = 0; y < HEIGHT; y++) {
				for (int x = 0; x < WIDTH; x++) {
					double distance = Math.hypot(x - atX, y - atY);
					if (distance <= bite) {
						after[y * WIDTH + x] = GONE;
					} else if (distance <= bite + 2.0 && after[y * WIDTH + x] != GONE) {
						after[y * WIDTH + x] = scar;
					}
				}
			}
		}

		snapSplinters(after);
		if (bottom - top < SHORT) {
			flattenBase(after);
		}

		if (new KnappedShape(after).isUntouched()) {
			scarNearest(after, atX, atY, scar);
		}

		return fallApart(after);
	}

	/** A flake that took only the old skin still leaves its mark where the stone now ends, or the piece would count as untouched. */
	private static void scarNearest(final byte[] cells, final int atX, final int atY, final byte scar) {
		int nearest = -1;
		double least = Double.MAX_VALUE;
		for (int cell = 0; cell < cells.length; cell++) {
			double distance = Math.hypot(cell % WIDTH - atX, cell / WIDTH - atY);
			if (cells[cell] != GONE && distance < least) {
				nearest = cell;
				least = distance;
			}
		}

		if (nearest >= 0) {
			cells[nearest] = scar;
		}
	}

	/** A stub under a small piece comes off with the next flake, so that it stands on a flat base. */
	private static void flattenBase(final byte[] cells) {
		int[] widths = new int[HEIGHT];
		for (int cell = 0; cell < cells.length; cell++) {
			widths[cell / WIDTH] += cells[cell] == GONE ? 0 : 1;
		}

		int widest = Arrays.stream(widths).max().orElse(0);
		for (int y = HEIGHT - 1; y >= 0 && widths[y] < widest * 0.5; y--) {
			Arrays.fill(cells, y * WIDTH, (y + 1) * WIDTH, GONE);
		}
	}

	/** Whatever sticks out only one cell thick does not hold. */
	private static void snapSplinters(final byte[] cells) {
		for (int round = 0; round < 3; round++) {
			KnappedShape before = new KnappedShape(cells.clone());
			for (int y = 0; y < HEIGHT; y++) {
				for (int x = 0; x < WIDTH; x++) {
					if (!before.has(x, y - 1) && !before.has(x, y + 1) || !before.has(x - 1, y) && !before.has(x + 1, y)) {
						cells[y * WIDTH + x] = GONE;
					}
				}
			}
		}
	}

	/** Only what hangs together stays one piece. */
	private static Struck fallApart(final byte[] cells) {
		List<List<Integer>> pieces = new ArrayList<>();
		boolean[] seen = new boolean[cells.length];
		for (int start = 0; start < cells.length; start++) {
			if (cells[start] == GONE || seen[start]) {
				continue;
			}

			List<Integer> piece = new ArrayList<>();
			ArrayDeque<Integer> next = new ArrayDeque<>(List.of(start));
			seen[start] = true;
			while (!next.isEmpty()) {
				int cell = next.pop();
				piece.add(cell);
				int x = cell % WIDTH;
				for (int beside : new int[]{x > 0 ? cell - 1 : -1, x < WIDTH - 1 ? cell + 1 : -1, cell - WIDTH, cell + WIDTH}) {
					if (beside >= 0 && beside < cells.length && cells[beside] != GONE && !seen[beside]) {
						seen[beside] = true;
						next.push(beside);
					}
				}
			}

			pieces.add(piece);
		}

		if (pieces.isEmpty()) {
			return new Struck(new KnappedShape(cells), null);
		}

		pieces.sort(Comparator.<List<Integer>>comparingInt(List::size).reversed());
		if (pieces.size() == 1) {
			return new Struck(new KnappedShape(cells), null);
		}

		if (pieces.get(1).size() < CRUMB) {
			// Only crumbs came loose, so the rest stays where it is in the hand.
			byte[] rest = new byte[cells.length];
			pieces.getFirst().forEach(cell -> rest[cell] = cells[cell]);
			return new Struck(new KnappedShape(rest), null);
		}

		return new Struck(alone(cells, pieces.get(0)), alone(cells, pieces.get(1)));
	}

	/** One piece by itself, laid in the middle with its upper end where a tip belongs. */
	private static KnappedShape alone(final byte[] cells, final List<Integer> piece) {
		int left = WIDTH;
		int right = 0;
		int top = HEIGHT;
		for (int cell : piece) {
			left = Math.min(left, cell % WIDTH);
			right = Math.max(right, cell % WIDTH);
			top = Math.min(top, cell / WIDTH);
		}

		int across = Math.floorDiv(WIDTH - 1 - left - right, 2);
		int up = TOP - top;
		byte[] moved = new byte[cells.length];
		for (int cell : piece) {
			int x = cell % WIDTH + across;
			int y = cell / WIDTH + up;
			if (x >= 0 && x < WIDTH && y >= 0 && y < HEIGHT) {
				moved[y * WIDTH + x] = cells[cell];
			}
		}

		return new KnappedShape(moved);
	}

	/** What anybody would call it by now. Small or thin is not enough: it has to look like the thing. */
	public Made made() {
		int area = this.area();
		int flaked = 0;
		int length = this.bottom() - this.top();
		int[] sharp = new int[3];
		int[] edge = new int[3];
		for (int y = 0; y < HEIGHT; y++) {
			for (int x = 0; x < WIDTH; x++) {
				if (!this.has(x, y)) {
					continue;
				}

				boolean scar = this.shade(x, y) >= 0;
				flaked += scar ? 1 : 0;
				if (y < BASE_STARTS && this.isEdge(x, y)) {
					int part = isTip(y) ? 2 : x < WIDTH / 2 ? 0 : 1;
					edge[part]++;
					sharp[part] += scar ? 1 : 0;
				}
			}
		}

		if (area < CRUMB) {
			return Made.CRUMBS;
		}

		boolean looksRight = this.likeness() >= (length < SHORT ? SMALL_ALIKE : ALIKE) && this.isPointed();
		if (length < SHORT) {
			return length >= TINY && looksRight && !this.hasLump() && flaked >= area * SMALL_DONE ? Made.ARROW_TIP : Made.NOTHING;
		}

		if (area < SMALL) {
			return Made.NOTHING;
		}

		boolean left = sharp[0] > SIDE_DONE * edge[0];
		boolean right = sharp[1] > SIDE_DONE * edge[1];
		return left && right && sharp[2] > TIP_DONE * edge[2] && looksRight ? Made.SPEAR_HEAD : left || right ? Made.KNIFE_BLADE : Made.NOTHING;
	}

	@Override
	public boolean equals(final Object other) {
		return other instanceof KnappedShape shape && Arrays.equals(this.cells, shape.cells);
	}

	@Override
	public int hashCode() {
		return Arrays.hashCode(this.cells);
	}

	public enum Made {
		/** Not yet anything. */
		NOTHING,
		KNIFE_BLADE,
		SPEAR_HEAD,
		ARROW_TIP,
		/** Too small for anything. */
		CRUMBS
	}

	/** @param other the smaller half, if it broke in two */
	public record Struck(KnappedShape shape, @Nullable KnappedShape other) {
	}
}
