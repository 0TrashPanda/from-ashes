package dev.trashpanda.fromashes.land;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;
import java.util.PriorityQueue;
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
	private static final int BENDS = 10;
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
		private double wideFrom;
		private double wideTo;
		private double steepFrom;
		private double steepTo;
		private int from;
		private int to;
		private double catchment;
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
		/** The highest the ground may be here, so that the river lies in a valley. */
		public double valley = Double.POSITIVE_INFINITY;
		/** Where the water goes, as a vector of length 1. */
		public double flowX;
		public double flowZ;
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
			double best = Double.POSITIVE_INFINITY;
			double along = 0.0;
			int part = 0;
			for (int i = 0; i < BENDS; i++) {
				double dx = bend.x[i + 1] - bend.x[i];
				double dz = bend.z[i + 1] - bend.z[i];
				double t = Math.clamp(((x - bend.x[i]) * dx + (z - bend.z[i]) * dz) / Math.max(1.0E-9, dx * dx + dz * dz), 0.0, 1.0);
				double ox = x - bend.x[i] - t * dx;
				double oz = z - bend.z[i] - t * dz;
				double square = ox * ox + oz * oz;
				if (square < best) {
					best = square;
					along = (i + t) / BENDS;
					part = i;
				}
			}

			double half = bend.wideFrom + (bend.wideTo - bend.wideFrom) * along;
			double edge = Math.sqrt(best) - half;
			if (edge > REACH) {
				continue;
			}

			water = water == null ? new Water() : water;
			double steep = bend.steepFrom + (bend.steepTo - bend.steepFrom) * along;
			int level = level(bend, along);
			// Only the bank itself follows the steps of the water. Further away the valley goes down evenly.
			double even = bend.from + (bend.to - bend.from) * Land.smooth(along);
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
				double dx = bend.x[part + 1] - bend.x[part];
				double dz = bend.z[part + 1] - bend.z[part];
				double length = Math.max(1.0E-9, Math.sqrt(dx * dx + dz * dz));
				water.flowX = dx / length;
				water.flowZ = dz / length;
				double middle = Math.clamp(1.0 + edge / half, 0.0, 1.0);
				water.depth = edge < 0.0 ? (int) Math.round(1.0 + deepest(half) * (1.0 - middle * middle)) : 0;
			}
		}

		return water;
	}

	private static double deepest(final double half) {
		return Math.min(5.0, 0.6 + 0.32 * half);
	}

	/** Water stands level and falls in steps, more of them where it is steep. The last part is level, because there the other rivers join. */
	private static int level(final Bend bend, final double along) {
		int drop = bend.from - bend.to;
		if (drop <= 0) {
			return bend.to;
		}

		int falls = Math.min(drop, 9);
		int passed = Math.clamp((int) Math.floor((along - 0.06) / 0.62 * falls + 0.5), 0, falls);
		return bend.from - (int) Math.round((double) drop * passed / falls);
	}

	/** How far the ground beside a river may rise above its bank: a flat floor and gentle sides in the lowlands, steep ones in the mountains. */
	private static double valley(final double edge, final double half, final double steep) {
		if (edge <= 0.0) {
			return 0.0;
		}

		double floor = (1.0 - steep) * (4.0 + 3.0 * half);
		double beyond = Math.max(0.0, edge - floor);
		double side = 0.22 + 0.55 * steep;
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
				double reach = REACH + Math.max(bend.wideFrom, bend.wideTo);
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

		/** Lets the water rise from the sea. The first neighbour it comes from is where rain goes, over the lowest rim of every hollow. */
		private void run() {
			PriorityQueue<Wet> queue = new PriorityQueue<>();
			boolean[] seen = new boolean[this.height.length];
			for (int at = 0; at < this.height.length; at++) {
				int i = at % this.side;
				int j = at / this.side;
				boolean sea = this.height[at] < Land.SEA;
				// Water could also leave where nobody looked. What drains there is not sure.
				if (sea || i == 0 || j == 0 || i == this.side - 1 || j == this.side - 1) {
					this.down[at] = -1;
					this.sure[at] = sea;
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
			return this.height[at] < Land.SEA;
		}

		/** Whether nothing outside can change the rivers of these points. */
		private boolean isSure(final int from, final int to) {
			for (int j = from; j < to; j++) {
				for (int i = from; i < to; i++) {
					int at = j * this.side + i;
					if (this.isSea(at)) {
						continue;
					}

					if (!this.sure[at]) {
						return false;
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
				int under = this.catchment[at] > 3.0 * KM2 ? 3 : 2;
				double low = Math.min(this.along(at, below, 0.0), Math.min(this.along(at, below, 0.25), this.along(at, below, 0.5)));
				int own = Math.max(SEA_TOP, Math.min(level[at], (int) Math.floor(low) - under));
				own = mouth ? SEA_TOP : own;
				level[at] = own;
				// The next stretch starts halfway, so it has to fit the land from there on.
				level[below] = Math.min(level[below], Math.min(own, Math.max(SEA_TOP, (int) Math.floor(this.along(at, below, 0.75)) - under)));
				fed[below] = true;
				int i = at % this.side;
				int j = at / this.side;
				if (i < from || j < from || i >= to || j >= to) {
					continue;
				}

				double steep = this.steep(at);
				double half = half(this.catchment[at]);
				if (!fed[at]) {
					bends.add(this.bend(this.x[at], this.z[at], (this.x[at] + middleX) / 2.0, (this.z[at] + middleZ) / 2.0, middleX, middleZ, own, own, RILL, half, steep, steep, this.catchment[at]));
				}

				if (mouth) {
					bends.add(this.bend(middleX, middleZ, (middleX + this.x[below]) / 2.0, (middleZ + this.z[below]) / 2.0, this.x[below], this.z[below], SEA_TOP, SEA_TOP, half, half * 1.7, steep, 0.0, this.catchment[at]));
				}
			}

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
				bends.add(this.bend((this.x[at] + this.x[next]) / 2.0, (this.z[at] + this.z[next]) / 2.0, this.x[next], this.z[next],
					(this.x[next] + this.x[below]) / 2.0, (this.z[next] + this.z[below]) / 2.0, level[at], level[next],
					half(this.catchment[at]), half(this.catchment[next]), this.steep(at), this.steep(next), this.catchment[next]));
			}

			return bends;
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

		private double steep(final int at) {
			double slope = (this.height[at] - Math.max(Land.SEA, this.height[this.down[at]])) / RiverMap.this.apart;
			return Land.smooth(Land.ramp(slope, 0.03, 0.30));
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

			bend.from = from;
			bend.to = to;
			bend.wideFrom = wideFrom;
			bend.wideTo = wideTo;
			bend.steepFrom = steepFrom;
			bend.steepTo = steepTo;
			bend.catchment = catchment;
			return bend;
		}
	}

	/** Half the width of a river that drains so much land: 3 blocks wide for a stream, over 30 for a great river. */
	private static double half(final double catchment) {
		return Math.clamp(3.4 * Math.sqrt(catchment / KM2), RILL, 18.0);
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
