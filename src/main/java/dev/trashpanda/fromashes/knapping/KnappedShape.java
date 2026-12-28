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
	private static final double SMALL_DONE = 0.12;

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

	/** How far good work leaves the stone on both sides of the middle. */
	private static double keeps(final int y) {
		double along = (y - TOP) / (HEIGHT - 4.0);
		if (along < 0.0 || along > 1.0) {
			return -1.0;
		}

		return along < 0.62 ? 7.8 * Math.pow(along / 0.62, 0.72) : 7.8 - 9.5 * (along - 0.62);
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
		byte[] after = this.cells.clone();
		byte scar = (byte) (FLAKED + Math.floorMod(shade, SHADES));
		boolean flew = false;
		for (int y = 0; y < HEIGHT; y++) {
			for (int x = 0; x < WIDTH; x++) {
				double distance = Math.hypot(x - atX, y - atY);
				if (after[y * WIDTH + x] == GONE || distance > size + 1.0) {
					continue;
				}

				if (Math.abs(x - WIDTH / 2 + 0.5) > keeps(y)) {
					after[y * WIDTH + x] = GONE;
					flew = true;
				} else if (distance <= size) {
					after[y * WIDTH + x] = scar;
				}
			}
		}

		if (!flew || slipped) {
			double bite = size * (slipped ? 0.6 : 0.42);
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

		return fallApart(after);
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

	/** What anybody would call it by now. */
	public Made made() {
		int area = 0;
		int flaked = 0;
		int top = HEIGHT;
		int bottom = 0;
		int[] sharp = new int[3];
		int[] edge = new int[3];
		for (int y = 0; y < HEIGHT; y++) {
			for (int x = 0; x < WIDTH; x++) {
				if (!this.has(x, y)) {
					continue;
				}

				area++;
				top = Math.min(top, y);
				bottom = Math.max(bottom, y);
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

		if (area < SMALL || bottom - top < SHORT) {
			return flaked >= area * SMALL_DONE ? Made.ARROW_TIP : Made.NOTHING;
		}

		boolean left = sharp[0] > SIDE_DONE * edge[0];
		boolean right = sharp[1] > SIDE_DONE * edge[1];
		return left && right && sharp[2] > TIP_DONE * edge[2] ? Made.SPEAR_HEAD : left || right ? Made.KNIFE_BLADE : Made.NOTHING;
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
