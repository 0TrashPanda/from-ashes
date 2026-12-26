package dev.trashpanda.fromashes.land;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;
import java.util.Map;
import java.util.PriorityQueue;
import java.util.TreeMap;
import java.util.concurrent.ConcurrentHashMap;

/**
 * Where the rivers of a {@link Land} run. Rain falls on a net of points and runs from each to a neighbour until it reaches the sea; where
 * enough of it comes together there is a river. Hollows are drained through their lowest rim, so every river ends in the sea.
 *
 * <p>The net is worked out one square at a time. A square is only accepted when the whole way down and the whole catchment of its
 * rivers lie inside the part of the net that was looked at, or a larger part is taken. So neighbouring squares always agree, no matter
 * which is asked for first and by which thread. Does not touch Minecraft.
 */
public final class RiverMap {
	/** The highest block of the sea's water. */
	public static final int SEA_TOP = Land.SEA - 1;
	/** The picture of moving water starts anew after so many blocks. */
	public static final double PICTURE = 8.0;
	/** Further from the water than this, a river does not change the land. */
	static final double REACH = 150.0;
	private static final int TILE = 64;
	private static final int BORDER = 4;
	private static final int BUCKET = 64;
	private static final int[] MARGINS = {64, 96, 144, 256};
	private static final int KEPT = 256;
	private static final double KM2 = 1.0E6;
	/** So much land feeds a river. From there it is followed up to where it springs. */
	private static final double SPRING = 0.16 * KM2;
	/** A river comes from hills at least this high, unless the land it drains is very large. */
	private static final double HILLS = Land.SEA + 55.0;
	private static final double LARGE = 6.0 * KM2;
	/** A rill that can still be followed: narrower than this it would fall apart into puddles. */
	private static final double RILL = 0.8;
	private static final double WIDEST = 45.0;
	private static final int BENDS = 10;
	/** A river that comes from higher land falls into the valley of another one at least this far from its water. */
	private static final double GORGE = 8.0;
	/** Less than this is a rapid. */
	private static final int FALL = 4;
	/** Low land with fewer points than this is a hollow that a river runs through, and not the sea. */
	private static final int SMALLEST_SEA = 32;
	/** The small bumps of the ground lift much of the shallow sea out of the water, so a river still has to dig its way through it. */
	private static final double WET = Land.SEA - 7.0;
	/** How often the land is looked at between two points of the net. */
	private static final int LOOKS = 4;
	/** So far a stream leaves its way for lower ground, for the distance between two points. */
	private static final double ASIDE = 0.16;
	/** How much wider and narrower a river gets on its way. */
	private static final double UNEVEN = 0.28;
	/** So far from the water the land still says how high it can stand. */
	private static final double BESIDE = 10.0;

	/** The height of the land before the rivers. */
	@FunctionalInterface
	interface Ground {
		double height(int x, int z);
	}

	/** A bend of a river: from halfway the point above to halfway the point below. */
	private static final class Bend {
		private final double[] x = new double[BENDS + 1];
		private final double[] z = new double[BENDS + 1];
		private final double[] wide = new double[BENDS + 1];
		/** The water at each of these points. It never rises. */
		private final int[] level = new int[BENDS + 1];
		/** Which way it runs at each point, and how far down that is. Two bends that follow each other agree where they touch. */
		private final double[] wayX = new double[BENDS + 1];
		private final double[] wayZ = new double[BENDS + 1];
		private final double[] down = new double[BENDS + 1];
		private double steepFrom;
		private double steepTo;
		private double catchment;
		/** The part where all of it falls at once, or -1. */
		private int fall = -1;

		private double widest() {
			return Arrays.stream(this.wide).max().getAsDouble();
		}

		private double steep(final double along) {
			return this.steepFrom + (this.steepTo - this.steepFrom) * along;
		}

		/** Measures it, once its points stay where they are. */
		private void measure(final double fromX, final double fromZ, final double toX, final double toZ) {
			for (int i = 0; i <= BENDS; i++) {
				double dx = i == 0 ? fromX : i == BENDS ? toX : this.x[i + 1] - this.x[i - 1];
				double dz = i == 0 ? fromZ : i == BENDS ? toZ : this.z[i + 1] - this.z[i - 1];
				double length = Math.max(1.0E-9, Math.hypot(dx, dz));
				this.wayX[i] = dx / length;
				this.wayZ[i] = dz / length;
				this.down[i] = i == 0 ? 0.0 : this.down[i - 1] + Math.hypot(this.x[i] - this.x[i - 1], this.z[i] - this.z[i - 1]);
			}
		}

		/** Says where a place is in the picture of the water, which bends with the river. Whole pictures fit into each bend. */
		private void place(final Water water, final int part, final double atX, final double atZ) {
			double from = (atX - this.x[part]) * this.wayX[part] + (atZ - this.z[part]) * this.wayZ[part];
			double to = (this.x[part + 1] - atX) * this.wayX[part + 1] + (this.z[part + 1] - atZ) * this.wayZ[part + 1];
			double inPart = from + to > 1.0E-6 ? Math.clamp(from / (from + to), -1.0, 2.0) : 0.5;
			double pictures = Math.max(1.0, Math.rint(this.down[BENDS] / PICTURE));
			water.along = (this.down[part] + inPart * (this.down[part + 1] - this.down[part])) / Math.max(1.0E-9, this.down[BENDS]) * pictures * PICTURE;
			double dx = this.x[part + 1] - this.x[part];
			double dz = this.z[part + 1] - this.z[part];
			water.across = (dx * (atZ - this.z[part]) - dz * (atX - this.x[part])) / Math.max(1.0E-9, Math.hypot(dx, dz));
		}

		/** Blocks to its water, below 0 in it. */
		private double edge(final double atX, final double atZ) {
			double edge = Double.POSITIVE_INFINITY;
			for (int i = 0; i < BENDS; i++) {
				double along = this.along(i, atX, atZ);
				edge = Math.min(edge, this.edge(i, along, atX, atZ));
			}

			return edge;
		}

		/** How far down one part the closest point is, from 0 to 1. */
		private double along(final int part, final double atX, final double atZ) {
			double dx = this.x[part + 1] - this.x[part];
			double dz = this.z[part + 1] - this.z[part];
			return Math.clamp(((atX - this.x[part]) * dx + (atZ - this.z[part]) * dz) / Math.max(1.0E-9, dx * dx + dz * dz), 0.0, 1.0);
		}

		private double edge(final int part, final double along, final double atX, final double atZ) {
			double middleX = this.x[part] + along * (this.x[part + 1] - this.x[part]);
			double middleZ = this.z[part] + along * (this.z[part + 1] - this.z[part]);
			return Math.hypot(atX - middleX, atZ - middleZ) - this.wide(part, along);
		}

		private double wide(final int part, final double along) {
			return this.wide[part] + (this.wide[part + 1] - this.wide[part]) * along;
		}

		/** How high another river may be at a place, so that it does not stand over this one or over the floor of its valley. */
		private double most(final double atX, final double atZ, final double half) {
			double most = Double.POSITIVE_INFINITY;
			for (int i = 0; i < BENDS; i++) {
				double along = this.along(i, atX, atZ);
				double edge = this.edge(i, along, atX, atZ);
				most = Math.min(most, this.level[along > 0.5 ? i + 1 : i] + (edge <= half ? 0.0 : valley(edge, this.wide(i, along), this.steep((i + along) / BENDS))));
			}

			return most;
		}
	}

	/** What the closest river means for one place. */
	public static final class Water {
		/** Blocks to the edge of the water, below 0 in it. */
		public double edge = Double.POSITIVE_INFINITY;
		/** Half the width of the river. */
		public double half;
		/** The highest block of its water. */
		public int level;
		/** The height of the water, without its steps for places further away. */
		public double bank;
		/** Blocks of water. 0 beside the river. */
		public int depth;
		/** From 0 for slow water to 1 for a mountain stream. */
		public double steep;
		/** How much land the river drains, in square blocks. */
		public double catchment;
		/** From 1 at a waterfall to 0 where its water has come to rest. */
		public double rush;
		/** The highest the ground may be here, so that the river lies in a valley. */
		public double valley = Double.POSITIVE_INFINITY;
		/** Where the water goes, as a vector of length 1. */
		public double flowX;
		public double flowZ;
		/** Blocks down the river and to its right, for the picture of the water. Only good modulo {@link RiverMap#PICTURE}. */
		public double along;
		public double across;
	}

	private final Ground ground;
	private final long seed;
	private final double apart;
	private final SlopeNoise bendX;
	private final SlopeNoise bendZ;
	private final ConcurrentHashMap<Long, Tile> tiles = new ConcurrentHashMap<>();

	RiverMap(final long seed, final double size, final Ground ground) {
		this.ground = ground;
		this.seed = seed;
		this.apart = 128.0 * Math.sqrt(size);
		this.bendX = new SlopeNoise(seed, 121);
		this.bendZ = new SlopeNoise(seed, 122);
	}

	private double warpX(final double x, final double z) {
		return 60.0 * this.bendX.value(x / 900.0 - 17.0, z / 900.0) + 22.0 * this.bendX.value(x / 330.0, z / 330.0) + 7.0 * this.bendX.value(x / 130.0 + 31.0, z / 130.0);
	}

	private double warpZ(final double x, final double z) {
		return 60.0 * this.bendZ.value(x / 900.0 - 17.0, z / 900.0) + 22.0 * this.bendZ.value(x / 330.0, z / 330.0) + 7.0 * this.bendZ.value(x / 130.0 + 31.0, z / 130.0);
	}

	/** Null when no river is close enough to matter. */
	Water at(final int blockX, final int blockZ) {
		// The whole map is bent a little, which gives the rivers their turns and can never make two of them cross.
		double x = blockX + this.warpX(blockX, blockZ);
		double z = blockZ + this.warpZ(blockX, blockZ);
		int tileX = (int) Math.floor(x / (TILE * this.apart));
		int tileZ = (int) Math.floor(z / (TILE * this.apart));
		Bend[] bends = this.tile(tileX, tileZ).near(x, z);
		Water water = bends == null ? null : look(bends, x, z);
		if (water != null && water.depth > 0) {
			this.straighten(water, blockX, blockZ);
		}

		return water;
	}

	/** Turns the way of the water from the bent map back to the world. */
	private void straighten(final Water water, final double x, final double z) {
		double warpX = this.warpX(x, z);
		double warpZ = this.warpZ(x, z);
		double xx = 1.0 + this.warpX(x + 1.0, z) - warpX;
		double xz = this.warpX(x, z + 1.0) - warpX;
		double zx = this.warpZ(x + 1.0, z) - warpZ;
		double zz = 1.0 + this.warpZ(x, z + 1.0) - warpZ;
		double flowX = zz * water.flowX - xz * water.flowZ;
		double flowZ = xx * water.flowZ - zx * water.flowX;
		double length = Math.max(1.0E-9, Math.sqrt(flowX * flowX + flowZ * flowZ));
		water.flowX = flowX / length;
		water.flowZ = flowZ / length;
	}

	private Tile tile(final int x, final int z) {
		long key = (long) x << 32 | z & 0xFFFFFFFFL;
		Tile tile = this.tiles.get(key);
		if (tile == null) {
			if (this.tiles.size() > KEPT) {
				this.tiles.clear();
			}

			tile = this.tiles.computeIfAbsent(key, k -> this.plan(x, z));
		}

		return tile;
	}

	private static Water look(final Bend[] bends, final double x, final double z) {
		Water water = null;
		for (Bend bend : bends) {
			// To the nearest shore, not to the nearest middle, or it would jump on the inside of a turn.
			double edge = Double.POSITIVE_INFINITY;
			double half = 0.0;
			double inPart = 0.0;
			int part = 0;
			for (int i = 0; i < BENDS; i++) {
				double dx = bend.x[i + 1] - bend.x[i];
				double dz = bend.z[i + 1] - bend.z[i];
				double t = Math.clamp(((x - bend.x[i]) * dx + (z - bend.z[i]) * dz) / Math.max(1.0E-9, dx * dx + dz * dz), 0.0, 1.0);
				double ox = x - bend.x[i] - t * dx;
				double oz = z - bend.z[i] - t * dz;
				double wide = bend.wide[i] + (bend.wide[i + 1] - bend.wide[i]) * t;
				double away = Math.sqrt(ox * ox + oz * oz) - wide;
				if (away < edge) {
					edge = away;
					half = wide;
					inPart = t;
					part = i;
				}
			}

			if (edge > REACH) {
				continue;
			}

			water = water == null ? new Water() : water;
			double steep = bend.steep((part + inPart) / BENDS);
			// It comes down one block at a time.
			int drop = bend.level[part] - bend.level[part + 1];
			boolean falls = part == bend.fall;
			int level = bend.level[part] - (falls ? inPart < 0.5 ? 0 : drop : Math.clamp((int) Math.floor(inPart * drop + 0.5), 0, drop));
			// Only the bank itself follows the steps of the water. Further away the valley goes down evenly.
			double even = bend.level[part] - drop * inPart;
			double bank = level - 0.4 + (even - level + 0.4) * Land.smooth(Land.ramp(edge, 1.0, 14.0));
			water.valley = Math.min(water.valley, bank + 1.3 + valley(edge, half, steep));
			// Where rivers meet the lower one has the water, or it would run up into the other.
			boolean first = edge < 0.0 && water.edge < 0.0 ? level < water.level || level == water.level && edge < water.edge : edge < water.edge;
			if (first) {
				water.edge = edge;
				water.half = half;
				water.level = level;
				water.bank = bank;
				water.steep = steep;
				water.catchment = bend.catchment;
				double fromFall = bend.fall < 0 ? Double.POSITIVE_INFINITY : bend.down[part] + inPart * (bend.down[part + 1] - bend.down[part]) - 0.5 * (bend.down[bend.fall] + bend.down[bend.fall + 1]);
				water.rush = fromFall < 0.0 ? 1.0 - Land.ramp(-fromFall, 3.0, 14.0) : 1.0 - Land.ramp(fromFall, 5.0, 45.0);
				double dx = bend.x[part + 1] - bend.x[part];
				double dz = bend.z[part + 1] - bend.z[part];
				double length = Math.max(1.0E-9, Math.sqrt(dx * dx + dz * dz));
				water.flowX = dx / length;
				water.flowZ = dz / length;
				bend.place(water, part, x, z);
				double middle = Math.clamp(1.0 + edge / half, 0.0, 1.0);
				water.depth = edge < 0.0 ? (int) Math.round(1.0 + deepest(half) * (1.0 - middle * middle)) : 0;
				if (water.depth > 0 && falls && inPart >= 0.5) {
					// Under a waterfall there is a pool.
					water.depth += (int) Math.round(Math.min(4.0, drop / 4.0) * (1.0 - middle * middle));
				}
			}
		}

		return water;
	}

	private static double deepest(final double half) {
		return 0.6 + 0.32 * Math.min(half, 10.0) + 0.2 * Math.max(0.0, half - 10.0);
	}

	/** How far the ground beside a river may rise above its bank: a flat floor and gentle sides in the lowlands, steep ones in the mountains. */
	private static double valley(final double edge, final double half, final double steep) {
		if (edge <= 0.0) {
			return 0.0;
		}

		double floor = (1.0 - steep) * (4.0 + 3.0 * Math.min(half, 18.0));
		double beyond = Math.max(0.0, edge - floor);
		// A stream has not had the strength to open a wide valley, least of all in rock.
		double side = 0.22 + 0.55 * steep + 1.1 * (1.0 - Land.ramp(half, 1.0, 6.0));
		double far = edge / 60.0;
		return 0.05 * edge + side * beyond * beyond / (beyond + 12.0) + far * far * far * far;
	}

	/** The bends of one square, sorted into buckets by where they matter. */
	private static final class Tile {
		private final double x;
		private final double z;
		private final int side;
		private final Bend[][] buckets;

		private Tile(final double x, final double z, final double length, final List<Bend> bends) {
			this.x = x;
			this.z = z;
			this.side = (int) Math.ceil(length / BUCKET);
			List<List<Bend>> sorted = new ArrayList<>();
			for (int i = 0; i < this.side * this.side; i++) {
				sorted.add(null);
			}

			for (Bend bend : bends) {
				double reach = REACH + bend.widest();
				int fromX = this.bucket(Arrays.stream(bend.x).min().getAsDouble() - reach - x);
				int toX = this.bucket(Arrays.stream(bend.x).max().getAsDouble() + reach - x);
				int fromZ = this.bucket(Arrays.stream(bend.z).min().getAsDouble() - reach - z);
				int toZ = this.bucket(Arrays.stream(bend.z).max().getAsDouble() + reach - z);
				for (int j = Math.max(0, fromZ); j <= Math.min(this.side - 1, toZ); j++) {
					for (int i = Math.max(0, fromX); i <= Math.min(this.side - 1, toX); i++) {
						double away = away(bend, x + (i + 0.5) * BUCKET, z + (j + 0.5) * BUCKET);
						if (away < reach + BUCKET * 0.71) {
							int at = j * this.side + i;
							if (sorted.get(at) == null) {
								sorted.set(at, new ArrayList<>());
							}

							sorted.get(at).add(bend);
						}
					}
				}
			}

			this.buckets = new Bend[this.side * this.side][];
			for (int i = 0; i < this.buckets.length; i++) {
				this.buckets[i] = sorted.get(i) == null ? null : sorted.get(i).toArray(Bend[]::new);
			}
		}

		private int bucket(final double along) {
			return (int) Math.floor(along / BUCKET);
		}

		private Bend[] near(final double atX, final double atZ) {
			int i = Math.clamp(this.bucket(atX - this.x), 0, this.side - 1);
			int j = Math.clamp(this.bucket(atZ - this.z), 0, this.side - 1);
			return this.buckets[j * this.side + i];
		}

		private static double away(final Bend bend, final double x, final double z) {
			double best = Double.POSITIVE_INFINITY;
			for (int i = 0; i < BENDS; i++) {
				double dx = bend.x[i + 1] - bend.x[i];
				double dz = bend.z[i + 1] - bend.z[i];
				double t = Math.clamp(((x - bend.x[i]) * dx + (z - bend.z[i]) * dz) / Math.max(1.0E-9, dx * dx + dz * dz), 0.0, 1.0);
				best = Math.min(best, Math.hypot(x - bend.x[i] - t * dx, z - bend.z[i] - t * dz));
			}

			return best;
		}
	}

	private Tile plan(final int tileX, final int tileZ) {
		Net net = null;
		for (int margin : MARGINS) {
			net = new Net(tileX * TILE - margin, tileZ * TILE - margin, TILE + 2 * margin);
			if (net.isSure(margin - BORDER, margin + TILE + BORDER)) {
				break;
			}
		}

		return new Tile(tileX * TILE * this.apart, tileZ * TILE * this.apart, TILE * this.apart, net.bends((net.side - TILE) / 2 - BORDER));
	}

	/** A part of the net of points. */
	private final class Net {
		private final int fromI;
		private final int fromJ;
		private final int side;
		private final double[] x;
		private final double[] z;
		private final double[] height;
		private final boolean[] sea;
		/** The point the water goes to, or -1 in the sea. */
		private final int[] down;
		/** Whether the way to the sea is known. */
		private final boolean[] sure;
		private final boolean[] whole;
		private final double[] catchment;
		/** The highest land that drains through each point, and the point above it from where that comes, or -1. */
		private final double[] rise;
		private final int[] up;
		/** Where a river runs, from its spring on. */
		private final boolean[] river;
		private final int[] order;

		private Net(final int fromI, final int fromJ, final int side) {
			this.fromI = fromI;
			this.fromJ = fromJ;
			this.side = side;
			int points = side * side;
			this.x = new double[points];
			this.z = new double[points];
			this.height = new double[points];
			this.sea = new boolean[points];
			this.down = new int[points];
			this.sure = new boolean[points];
			this.whole = new boolean[points];
			this.catchment = new double[points];
			this.rise = new double[points];
			this.up = new int[points];
			this.river = new boolean[points];
			this.order = new int[points];
			for (int j = 0; j < side; j++) {
				for (int i = 0; i < side; i++) {
					int at = j * side + i;
					long random = this.random(i, j);
					this.x[at] = (fromI + i + 0.5 + 0.44 * ((random & 0xFFFF) / 65536.0 - 0.5)) * RiverMap.this.apart;
					this.z[at] = (fromJ + j + 0.5 + 0.44 * ((random >>> 16 & 0xFFFF) / 65536.0 - 0.5)) * RiverMap.this.apart;
					this.height[at] = RiverMap.this.under(this.x[at], this.z[at]);
				}
			}

			this.fill();
			this.run();
			this.gather();
			this.spring();
		}

		private long random(final int i, final int j) {
			long h = RiverMap.this.seed ^ (this.fromI + i) * 0x9E3779B97F4A7C15L ^ (this.fromJ + j) * 0xC2B2AE3D27D4EB4FL;
			h = (h ^ h >>> 30) * 0xBF58476D1CE4E5B9L;
			h = (h ^ h >>> 27) * 0x94D049BB133111EBL;
			return h ^ h >>> 31;
		}

		/** A square is cut into two triangles one way or the other, so that no two connections ever cross. */
		private boolean falling(final int i, final int j) {
			return (this.random(i, j) >>> 40 & 1) == 0;
		}

		private int neighbours(final int at, final int[] next) {
			int i = at % this.side;
			int j = at / this.side;
			int count = 0;
			for (int dj = -1; dj <= 1; dj++) {
				for (int di = -1; di <= 1; di++) {
					int ni = i + di;
					int nj = j + dj;
					if (di == 0 && dj == 0 || ni < 0 || nj < 0 || ni >= this.side || nj >= this.side) {
						continue;
					}

					if (di != 0 && dj != 0 && this.falling(Math.min(i, ni), Math.min(j, nj)) != (di == dj)) {
						continue;
					}

					next[count++] = nj * this.side + ni;
				}
			}

			return count;
		}

		private record Wet(double level, double height, long tie, int at) implements Comparable<Wet> {
			@Override
			public int compareTo(final Wet other) {
				int order = Double.compare(this.level, other.level);
				order = order != 0 ? order : Double.compare(this.height, other.height);
				return order != 0 ? order : Long.compare(this.tie, other.tie);
			}
		}

		/** Finds the sea: low land that hangs together over many points. What reaches the border may be larger than it looks, so it counts too, but is not sure. */
		private void fill() {
			boolean[] seen = new boolean[this.height.length];
			int[] found = new int[this.height.length];
			int[] next = new int[8];
			for (int start = 0; start < this.height.length; start++) {
				if (seen[start] || this.height[start] >= WET) {
					continue;
				}

				int count = 0;
				boolean border = false;
				found[count++] = start;
				seen[start] = true;
				for (int o = 0; o < count; o++) {
					int at = found[o];
					int i = at % this.side;
					int j = at / this.side;
					border |= i == 0 || j == 0 || i == this.side - 1 || j == this.side - 1;
					int beside = this.neighbours(at, next);
					for (int n = 0; n < beside; n++) {
						if (!seen[next[n]] && this.height[next[n]] < WET && this.isWetBetween(at, next[n])) {
							seen[next[n]] = true;
							found[count++] = next[n];
						}
					}
				}

				boolean large = count >= SMALLEST_SEA;
				for (int o = 0; o < count; o++) {
					this.sea[found[o]] = large || border;
					this.sure[found[o]] = large;
				}
			}
		}

		/** A pond behind a beach is not a part of the sea. */
		private boolean isWetBetween(final int at, final int other) {
			for (int i = 1; i < 6; i++) {
				double part = i / 6.0;
				if (RiverMap.this.under(this.x[at] + part * (this.x[other] - this.x[at]), this.z[at] + part * (this.z[other] - this.z[at])) >= WET) {
					return false;
				}
			}

			return true;
		}

		/** Lets the water rise from the sea. The first neighbour it comes from is where rain goes, over the lowest rim of every hollow. */
		private void run() {
			PriorityQueue<Wet> queue = new PriorityQueue<>();
			boolean[] seen = new boolean[this.height.length];
			for (int at = 0; at < this.height.length; at++) {
				int i = at % this.side;
				int j = at / this.side;
				boolean sea = this.sea[at];
				// Water could also leave where nobody looked. What drains there is not sure.
				if (sea || i == 0 || j == 0 || i == this.side - 1 || j == this.side - 1) {
					this.down[at] = -1;
					this.sure[at] &= sea;
					seen[at] = true;
					queue.add(new Wet(sea ? 0.0 : this.height[at], this.height[at], this.random(i, j), at));
				}
			}

			int[] next = new int[8];
			int count = 0;
			while (!queue.isEmpty()) {
				Wet wet = queue.poll();
				this.order[count++] = wet.at;
				int found = this.neighbours(wet.at, next);
				for (int n = 0; n < found; n++) {
					int other = next[n];
					if (!seen[other]) {
						seen[other] = true;
						this.down[other] = wet.at;
						this.sure[other] = this.sure[wet.at];
						queue.add(new Wet(Math.max(wet.level, this.height[other]), this.height[other], this.random(other % this.side, other / this.side), other));
					}
				}
			}
		}

		private void gather() {
			double rain = RiverMap.this.apart * RiverMap.this.apart;
			for (int at = 0; at < this.whole.length; at++) {
				int i = at % this.side;
				int j = at / this.side;
				this.whole[at] = i > 0 && j > 0 && i < this.side - 1 && j < this.side - 1;
			}

			Arrays.fill(this.up, -1);
			for (int o = this.order.length - 1; o >= 0; o--) {
				int at = this.order[o];
				this.catchment[at] += rain;
				this.rise[at] = Math.max(this.rise[at], this.height[at]);
				int below = this.down[at];
				if (below >= 0) {
					if (this.rise[at] > this.rise[below]) {
						this.rise[below] = this.rise[at];
						this.up[below] = at;
					}

					this.catchment[below] += this.catchment[at];
					this.whole[below] &= this.whole[at];
				}
			}
		}

		/** Every river starts as a rill high up, below the crest that its water comes from. */
		private void spring() {
			for (int at = 0; at < this.river.length; at++) {
				if (!this.isFed(at)) {
					continue;
				}

				this.river[at] = true;
				for (int above = this.up[at]; above >= 0 && !this.isFed(above) && this.up[above] >= 0; above = this.up[above]) {
					this.river[above] = true;
				}
			}
		}

		private boolean isFed(final int at) {
			return !this.isSea(at) && this.down[at] >= 0 && this.catchment[at] >= SPRING && (this.rise[at] >= HILLS || this.catchment[at] >= LARGE);
		}

		private boolean isSea(final int at) {
			return this.sea[at];
		}

		/** Whether nothing outside can change the rivers of these points. */
		private boolean isSure(final int from, final int to) {
			for (int j = from; j < to; j++) {
				for (int i = from; i < to; i++) {
					int at = j * this.side + i;
					if (!this.sure[at]) {
						return false;
					}

					if (this.isSea(at)) {
						continue;
					}

					// Whether a rill runs here is decided further down, where it is a river.
					for (int below = at; below >= 0 && !this.isSea(below); below = this.down[below]) {
						if (!this.whole[below]) {
							return false;
						}

						if (this.isFed(below)) {
							break;
						}
					}
				}
			}

			return true;
		}

		private boolean isRiver(final int at) {
			return this.river[at];
		}

		/** All bends of the rivers from a point of the net on, over a square with its border. */
		private List<Bend> bends(final int from) {
			int points = this.height.length;
			int[] level = new int[points];
			Arrays.fill(level, Integer.MAX_VALUE);
			boolean[] fed = new boolean[points];
			List<Bend> bends = new ArrayList<>();
			int to = this.side - from;
			for (int o = points - 1; o >= 0; o--) {
				int at = this.order[o];
				if (!this.isRiver(at)) {
					continue;
				}

				int below = this.down[at];
				double middleX = (this.x[at] + this.x[below]) / 2.0;
				double middleZ = (this.z[at] + this.z[below]) / 2.0;
				boolean mouth = this.isSea(below);
				// The water lies a little lower than the land all along, and never rises again.
				int under = under(this.catchment[at]);
				int own = Math.max(SEA_TOP, Math.min(level[at], (int) Math.floor(this.lowest(at, below, 0.0)) - under));
				own = mouth ? SEA_TOP : own;
				level[at] = own;
				// The next stretch starts halfway, so it has to fit the land from there on.
				level[below] = Math.min(level[below], Math.min(own, Math.max(SEA_TOP, (int) Math.floor(this.lowest(at, below, 0.5)) - under)));
				fed[below] = true;
				int i = at % this.side;
				int j = at / this.side;
				if (i < from || j < from || i >= to || j >= to) {
					continue;
				}

				double steep = this.steep(at);
				double half = half(this.catchment[at]);
				if (!fed[at]) {
					bends.add(this.bend(this.x[at], this.z[at], (this.x[at] + middleX) / 2.0, (this.z[at] + middleZ) / 2.0, middleX, middleZ, mouth ? SEA_TOP : Math.max(own, (int) Math.floor(this.height[at]) - under), own, RILL, half, steep, steep, this.catchment[at]));
				}

				if (mouth) {
					bends.add(this.bend(middleX, middleZ, (middleX + this.x[below]) / 2.0, (middleZ + this.z[below]) / 2.0, this.x[below], this.z[below], SEA_TOP, SEA_TOP, half, half * 1.7, steep, 0.0, this.catchment[at]));
				}
			}

			// Where rivers meet, only the greatest of them grows to the new width.
			int[] main = new int[points];
			Arrays.fill(main, -1);
			for (int at = 0; at < points; at++) {
				int next = this.down[at];
				if (this.isRiver(at) && next >= 0 && (main[next] < 0 || this.catchment[at] > this.catchment[main[next]])) {
					main[next] = at;
				}
			}

			Map<Integer, List<Bend>> meetings = new TreeMap<>();
			// The bends that come from the points above, now that all levels are known.
			for (int at = 0; at < points; at++) {
				int next = this.down[at];
				if (!this.isRiver(at) || !this.isRiver(next)) {
					continue;
				}

				int i = next % this.side;
				int j = next / this.side;
				if (i < from || j < from || i >= to || j >= to) {
					continue;
				}

				int below = this.down[next];
				double half = half(this.catchment[at]);
				double grown = half(this.catchment[next]);
				Bend bend = this.bend((this.x[at] + this.x[next]) / 2.0, (this.z[at] + this.z[next]) / 2.0, this.x[next], this.z[next],
					(this.x[next] + this.x[below]) / 2.0, (this.z[next] + this.z[below]) / 2.0, level[at], level[next],
					half, main[next] == at ? grown : Math.min(grown, 1.4 * half + 0.5), this.steep(at), this.steep(next), this.catchment[next]);
				bends.add(bend);
				meetings.computeIfAbsent(next, k -> new ArrayList<>()).add(bend);
			}

			for (List<Bend> meeting : meetings.values()) {
				// The second time for those that had to wait for another one to come down.
				for (int time = 0; time < 2 && meeting.size() > 1; time++) {
					for (Bend bend : meeting) {
						meet(bend, meeting);
					}
				}
			}

			return bends;
		}

		/** Rivers that meet have to be equally high before they touch, or the whole side of the higher one would be a wall of water. It comes down in one fall. */
		private static void meet(final Bend bend, final List<Bend> meeting) {
			int[] level = bend.level.clone();
			int first = BENDS + 1;
			int touch = BENDS;
			for (int i = 1; i <= BENDS; i++) {
				double most = level[i];
				for (Bend other : meeting) {
					if (other != bend) {
						double wide = bend.wide[i] + GORGE;
						most = Math.min(most, other.most(bend.x[i], bend.z[i], wide));
						touch = i < touch && other.edge(bend.x[i], bend.z[i]) <= wide ? i : touch;
					}
				}

				level[i] = Math.max(bend.level[BENDS], Math.min(level[i - 1], (int) Math.floor(most)));
				first = first > BENDS && bend.level[i] - level[i] >= 2 ? i : first;
			}

			// Where it would stand over the valley it is already as low as where they meet.
			for (int i = first; i < touch; i++) {
				level[i] = level[touch];
			}

			System.arraycopy(level, 0, bend.level, 0, level.length);
			if (first <= BENDS) {
				int part = Math.min(first, touch) - 1;
				bend.fall = level[part] - level[part + 1] >= FALL ? part : -1;
			}
		}

		/** How high the land is part of the way down. On a slope the lower side counts, or the water would stand over it behind a dam. */
		private double along(final int at, final int below, final double part) {
			double dx = this.x[below] - this.x[at];
			double dz = this.z[below] - this.z[at];
			double x = this.x[at] + part * dx;
			double z = this.z[at] + part * dz;
			double aside = (half(this.catchment[at]) + BESIDE) / Math.sqrt(dx * dx + dz * dz);
			double sides = Math.min(RiverMap.this.under(x - aside * dz, z + aside * dx), RiverMap.this.under(x + aside * dz, z - aside * dx));
			return Math.min(RiverMap.this.under(x, z), sides + 1.0);
		}

		/** The lowest of the land on one half of the way down. */
		private double lowest(final int at, final int below, final double from) {
			double lowest = Double.POSITIVE_INFINITY;
			for (int i = 0; i <= LOOKS; i++) {
				lowest = Math.min(lowest, this.along(at, below, from + 0.5 * i / LOOKS));
			}

			return lowest;
		}

		private double steep(final int at) {
			double slope = (this.height[at] - Math.max(Land.SEA, this.height[this.down[at]])) / RiverMap.this.apart;
			return Land.smooth(Land.ramp(slope, 0.03, 0.30));
		}

		/** A stream goes around what is in its way. The larger a river, the less it cares. */
		private void wind(final Bend bend, final double half) {
			double far = ASIDE * RiverMap.this.apart * (1.0 - Land.ramp(half, 3.0, 9.0));
			if (far <= 0.0) {
				return;
			}

			double[] aside = new double[BENDS + 1];
			double[] acrossX = new double[BENDS + 1];
			double[] acrossZ = new double[BENDS + 1];
			for (int i = 1; i < BENDS; i++) {
				double dx = bend.x[i + 1] - bend.x[i - 1];
				double dz = bend.z[i + 1] - bend.z[i - 1];
				double length = Math.max(1.0E-9, Math.hypot(dx, dz));
				acrossX[i] = -dz / length;
				acrossZ[i] = dx / length;
				double most = far * Math.sin(Math.PI * i / BENDS);
				double best = Double.POSITIVE_INFINITY;
				for (int step = -2; step <= 2; step++) {
					double out = most * step / 2.0;
					double cost = RiverMap.this.under(bend.x[i] + out * acrossX[i], bend.z[i] + out * acrossZ[i]) + 0.4 * Math.abs(step);
					if (cost < best) {
						best = cost;
						aside[i] = out;
					}
				}
			}

			for (int pass = 0; pass < 2; pass++) {
				double before = aside[0];
				for (int i = 1; i < BENDS; i++) {
					double now = aside[i];
					aside[i] = 0.25 * before + 0.5 * now + 0.25 * aside[i + 1];
					before = now;
				}
			}

			for (int i = 1; i < BENDS; i++) {
				bend.x[i] += aside[i] * acrossX[i];
				bend.z[i] += aside[i] * acrossZ[i];
			}
		}

		private Bend bend(final double x0, final double z0, final double x1, final double z1, final double x2, final double z2, final int from, final int to,
			final double wideFrom, final double wideTo, final double steepFrom, final double steepTo, final double catchment) {
			Bend bend = new Bend();
			for (int i = 0; i <= BENDS; i++) {
				double t = (double) i / BENDS;
				double a = (1.0 - t) * (1.0 - t);
				double b = 2.0 * t * (1.0 - t);
				bend.x[i] = a * x0 + b * x1 + t * t * x2;
				bend.z[i] = a * z0 + b * z1 + t * t * z2;
			}

			this.wind(bend, Math.max(wideFrom, wideTo));
			bend.measure(x1 - x0, z1 - z0, x2 - x1, z2 - z1);
			// The ends are the same for the next bend. Between them it follows the ground, as a stream has not dug deep.
			int under = under(catchment);
			bend.level[0] = Math.max(from, to);
			for (int i = 1; i <= BENDS; i++) {
				int ground = i == BENDS || bend.level[i - 1] == to ? to : (int) Math.floor(RiverMap.this.under(bend.x[i], bend.z[i])) - under;
				bend.level[i] = Math.clamp(ground, to, bend.level[i - 1]);
			}

			long random = Double.doubleToLongBits(x1 * 31.0 + z1) * 0x9E3779B97F4A7C15L;
			for (int i = 0; i <= BENDS; i++) {
				double t = (double) i / BENDS;
				double uneven = i == 0 || i == BENDS ? 0.0 : UNEVEN * Math.min(1.0, 7.0 / wideTo) * (2.0 * (random >>> 6 * i & 63) / 63.0 - 1.0);
				bend.wide[i] = Math.max(RILL, (wideFrom + (wideTo - wideFrom) * t) * (1.0 + uneven));
			}

			bend.steepFrom = steepFrom;
			bend.steepTo = steepTo;
			bend.catchment = catchment;
			return bend;
		}
	}

	/**
	 * Half the width of a river that drains so much land: 7 blocks wide after 1 square kilometre, 17 after 4, 40 after 12 and over 60 for the
	 * greatest, which drain nearly 20. No river gets to the limit, so all of them grow the whole way to the sea.
	 */
	private static double half(final double catchment) {
		double land = catchment / KM2;
		return Math.clamp(3.4 * Math.sqrt(land) * (1.0 + land / 16.0), RILL, WIDEST);
	}

	/** How far the water lies below the land beside it. */
	private static int under(final double catchment) {
		return catchment > 3.0 * KM2 ? 3 : catchment > SPRING ? 2 : 1;
	}

	/** The land at a place of the bent map. */
	private double under(final double x, final double z) {
		double blockX = x;
		double blockZ = z;
		for (int i = 0; i < 3; i++) {
			double nextX = x - this.warpX(blockX, blockZ);
			blockZ = z - this.warpZ(blockX, blockZ);
			blockX = nextX;
		}

		return this.ground.height((int) Math.round(blockX), (int) Math.round(blockZ));
	}
}
