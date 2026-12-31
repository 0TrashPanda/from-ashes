package dev.trashpanda.fromashes.client.weather;

import dev.trashpanda.fromashes.weather.CloudHeight;
import it.unimi.dsi.fastutil.ints.IntArrayList;
import net.minecraft.util.ARGB;
import net.minecraft.util.Mth;
import net.minecraft.world.level.levelgen.LegacyRandomSource;
import net.minecraft.world.level.levelgen.synth.SimplexNoise;
import org.joml.Matrix4f;

import java.nio.ByteBuffer;
import java.nio.ByteOrder;

/**
 * The shape of all clouds, from a single white heap to a thunderstorm: boxes as wide as those of vanilla overhead, and wider ones far away,
 * about equally large to the eye. Where they are, how high and how thick, the map of the sky says; the shape comes from noise that the wind
 * carries. White clouds close up towards the rain and grow into it, so there is one sky and no border in it. Never changes, so it can be made
 * on another thread.
 */
final class CloudBody {
	/** Width of the boxes of each grid. Each fits into the hole of the next, which is twice as large. */
	private static final int[] WIDTHS = {12, 24, 48, 96};
	/** Boxes from the middle of a grid to a side. */
	private static final int HALF = 32;
	static final int REACH = HALF * WIDTHS[WIDTHS.length - 1];
	/** Heights go in steps. Vanilla's clouds are one of them high. */
	static final int STEP = 4;
	/** For each corner: x, y, z, the height above the underside, the thickness, and a colour that says something else, see the shader. */
	static final int CORNER_BYTES = 6 * Float.BYTES;
	static final int FACE_BYTES = 4 * CORNER_BYTES;
	/** A new body is made each second. Sides and tops that the camera cannot come to see in that time are left out. */
	private static final double MOVES = 80.0;

	static final int DOWN = 0;
	private static final int UP = 1;
	private static final int WEST = 2;
	private static final int EAST = 3;
	private static final int NORTH = 4;
	private static final int SOUTH = 5;
	static final int KINDS = 6;
	/** Out of a face, for each kind. */
	private static final int[][] OUTWARDS = {{0, -1, 0}, {0, 1, 0}, {-1, 0, 0}, {1, 0, 0}, {0, 0, -1}, {0, 0, 1}};
	/** Along a face, for each kind. */
	private static final int[][] ALONG = {{1, 0, 0}, {1, 0, 0}, {0, 0, 1}, {0, 0, -1}, {-1, 0, 0}, {1, 0, 0}};

	/** For a shader pack, each corner: x, y, z, the colour, and the light of the sky and of no torch. */
	static final int LIT_CORNER_BYTES = 5 * Float.BYTES;
	static final int LIT_FACE_BYTES = 4 * LIT_CORNER_BYTES;
	private static final int DAYLIGHT = 240 << 16;
	/** A pack lights white things brighter than white, and nothing would be left of the shape. */
	private static final float NOT_BLINDING = 0.8F;
	/** A pack gives each face one colour, so tall walls are cut into storeys. */
	private static final int STOREY = 20;
	/** The game draws nothing farther than this, and a pack does not let us move things closer. */
	private static final float LIT_REACH = 2_000.0F;
	/** How far the edge of a rain cloud and its dark parts are bent aside. */
	private static final double BENDS = 85.0;
	/** From how far around an underside takes its shade. */
	private static final double SOFT = 80.0;

	private static final SimplexNoise SHAPES = new SimplexNoise(new LegacyRandomSource(51));
	private static final SimplexNoise FRINGES = new SimplexNoise(new LegacyRandomSource(52));
	private static final SimplexNoise TOWERS = new SimplexNoise(new LegacyRandomSource(53));

	/** From here the corners are counted, in the air that drifts. */
	final double originX;
	final double originZ;
	/** One for each grid, so that they can go to the graphics card one by one. */
	final ByteBuffer[] faces = new ByteBuffer[WIDTHS.length];
	/** Whether a shader pack will light it. Then the faces of a grid come sorted by the side they look to, and turned so that this side is z. */
	final boolean lit;
	/** For a shader pack: how many faces of each grid look to each side. */
	final int[][] kinds = new int[WIDTHS.length][KINDS];

	/** One box. */
	static final class Box {
		int bottom;
		/** Not above the bottom where there is no cloud. */
		int top;
		/** How little one sees through it, from 0 to 1. */
		float dense;
		/** How bright its underside is. */
		float under;

		boolean isThere() {
			return this.top > this.bottom;
		}
	}

	/** One square of boxes, all as wide, and a row more on every side to know what they touch. */
	private static final class Grid {
		private static final int SIZE = HALF * 2 + 2;

		private final int width;
		private final int west;
		private final int north;
		private final Box[] boxes = new Box[SIZE * SIZE];
		private final float[] bases = new float[SIZE * SIZE];
		private final float[] thick = new float[SIZE * SIZE];
		private int count;

		private Grid(final int width, final double x, final double z) {
			this.width = width;
			// The next grid leaves out whole boxes, so the middle sits on one of its corners.
			int snap = width * 2;
			this.west = Mth.floor(x / snap) * snap - (HALF + 1) * width;
			this.north = Mth.floor(z / snap) * snap - (HALF + 1) * width;
		}

		private int from(final int corner) {
			return corner + this.width;
		}

		private boolean covers(final int x, final int z) {
			int size = HALF * 2 * this.width;
			return x >= this.from(this.west) && z >= this.from(this.north) && x < this.from(this.west) + size && z < this.from(this.north) + size;
		}
	}

	/** With a pack the clouds end sooner, and with them the rain below. From 1 to 0. */
	static float reachesForPack(final float away) {
		return 1.0F - FarSky.smooth((away / LIT_REACH - 0.6F) / 0.4F);
	}

	/** @param driftX how far the wind has carried the clouds */
	CloudBody(final SkyMap map, final double x, final double y, final double z, final double driftX, final double driftZ, final double time, final boolean lit) {
		this.lit = lit;
		double airX = x - driftX;
		double airZ = z - driftZ;
		this.originX = Math.floor(airX);
		this.originZ = Math.floor(airZ);
		SkyMap.Spot spot = new SkyMap.Spot();
		SkyMap.Spot beside = new SkyMap.Spot();
		SkyMap.Spot shade = new SkyMap.Spot();
		Grid finer = null;
		for (int k = 0; k < WIDTHS.length; k++) {
			Grid grid = new Grid(WIDTHS[k], airX, airZ);
			for (int j = 0; j < Grid.SIZE; j++) {
				for (int i = 0; i < Grid.SIZE; i++) {
					int cornerX = grid.west + i * grid.width;
					int cornerZ = grid.north + j * grid.width;
					double middleX = cornerX + grid.width * 0.5;
					double middleZ = cornerZ + grid.width * 0.5;
					map.at(middleX + driftX, middleZ + driftZ, spot);
					if (spot.cover <= 0.02F) {
						continue;
					}

					Box box = new Box();
					bent(map, middleX, middleZ, driftX, driftZ, beside);
					bentGently(map, middleX, middleZ, driftX, driftZ, shade);
					shape(spot, beside, shade, middleX, middleZ, grid.width, time, box);
					if (box.isThere()) {
						int at = j * Grid.SIZE + i;
						grid.boxes[at] = box;
						grid.bases[at] = spot.base;
						grid.thick[at] = Math.max(spot.top - spot.base, box.top - box.bottom);
						grid.count++;
					}
				}
			}

			this.faces[k] = this.build(grid, finer, airX, y, airZ, this.kinds[k]);
			finer = grid;
		}
	}

	/** The sky a bit to the side, by bends that the map is too coarse for. Rain clouds take their edge from there. */
	static void bent(final SkyMap map, final double x, final double z, final double driftX, final double driftZ, final SkyMap.Spot out) {
		map.at(x + driftX + BENDS * (TOWERS.get(x / 95.0, z / 95.0 + 200.0) + 0.8 * TOWERS.get(x / 300.0, z / 300.0 + 400.0)),
			z + driftZ + BENDS * (TOWERS.get(x / 95.0 + 200.0, z / 95.0) + 0.8 * TOWERS.get(x / 300.0 + 400.0, z / 300.0)), out);
	}

	/**
	 * The same for how dark the underside is. These bends are as wide but much longer, so that two boxes side by side never take their shade from
	 * places far apart: light and dark flow into each other.
	 */
	static void bentGently(final SkyMap map, final double x, final double z, final double driftX, final double driftZ, final SkyMap.Spot out) {
		double bentX = x + driftX + BENDS * TOWERS.get(x / 290.0, z / 290.0 + 60.0);
		double bentZ = z + driftZ + BENDS * TOWERS.get(x / 290.0 + 60.0, z / 290.0);
		// The mean of four places around, because a small shower begins within a few boxes.
		float cover = 0.0F;
		float rain = 0.0F;
		float thunder = 0.0F;
		for (int side = 0; side < 4; side++) {
			map.at(bentX + (side < 2 ? SOFT : -SOFT), bentZ + (side % 2 == 0 ? SOFT : -SOFT), out);
			cover += 0.25F * out.cover;
			rain += 0.25F * out.rain;
			thunder += 0.25F * out.thunder;
		}

		out.cover = cover;
		out.rain = rain;
		out.thunder = thunder;
	}

	/** How bright the underside is: dark where it rains, in large patches without a pattern. */
	static float under(final SkyMap.Spot shade, final double x, final double z, final double time, final float rags) {
		float patches = (float) (0.78 * TOWERS.get(x / 230.0 + 20.0, z / 230.0, time / 7_000.0) + 0.22 * TOWERS.get(x / 100.0, z / 120.0 + 20.0, time / 5_000.0));
		// What hangs down is a bit darker, or nobody would see it from below.
		return FarSky.shade(shade, 0.75F * patches) * (1.0F - 0.08F * rags - 0.08F * patches * FarSky.smooth(shade.rain / 0.3F));
	}

	/**
	 * The box over one place.
	 *
	 * @param beside what {@link #bent} found
	 * @param shade  what {@link #bentGently} found
	 * @param x     the middle of the box, in the air that drifts
	 * @param width the wider, the fewer details
	 */
	static void shape(final SkyMap.Spot spot, final SkyMap.Spot beside, final SkyMap.Spot shade, final double x, final double z, final int width, final double time, final Box out) {
		float detail = width <= 24 ? 1.0F : width <= 48 ? 0.7F : 0.35F;
		double fringe = FRINGES.get(x / 44.0, z / 38.0, time / 1_800.0);
		double noise = 0.62 * SHAPES.get(x / 132.0, z / 96.0, time / 4_000.0) + 0.38 * detail * fringe;
		// Most noise lies around the middle. This spreads it, so that a cover of a third fills a third.
		float rank = (float) (0.5 + 0.5 * Math.tanh(noise * 2.1));
		// Rain never falls out of a gap, so the bends only add to the cloud.
		float closed = Math.max(FarSky.closed(spot), FarSky.closed(beside));
		// Around it hang loose pieces, the fewer the farther, or a small shower would be one compact lump.
		float loose = 0.85F * FarSky.smooth((shade.rain - 0.01F) / 0.3F);
		float inside = Math.max(Math.max(spot.cover * 1.08F - 0.04F, loose), 1.1F * closed) - rank;
		out.bottom = out.top = 0;
		if (inside <= 0.0F) {
			return;
		}

		float thick = spot.top - spot.base;
		// White clouds are flat at the edge and heaped in the middle.
		float heap = 4.0F + 15.0F * FarSky.smooth(inside / 0.5F) + 3.0F * detail * (float) fringe;
		float heavy = FarSky.smooth((thick - 14.0F) / 45.0F);
		float bottom = spot.base;
		float high = heap;
		float rags = 0.0F;
		if (heavy > 0.0F) {
			// The map says that the heart is the highest. The noise only breaks it up into heaps, or it could make a hole there.
			float broad = 0.5F + 0.5F * (float) Math.tanh(1.8 * TOWERS.get(x / 170.0, z / 170.0, time / 7_000.0));
			float lumps = (float) (1.0 - Math.abs(TOWERS.get(x / 80.0 + 50.0, z / 80.0, time / 5_000.0)) * 1.4);
			float share = CloudHeight.LOWEST_TOP + (1.0F - CloudHeight.LOWEST_TOP) * ((0.45F + 0.55F * broad) * (0.55F + 0.45F * lumps * lumps) + 0.16F * detail * (float) fringe);
			high = Mth.lerp(heavy, heap, thick * Math.clamp(share, CloudHeight.LOWEST_TOP, 1.0F));
			// Flat, with rags here and there.
			rags = heavy * FarSky.smooth((float) (0.75 * TOWERS.get(x / 95.0, z / 95.0 + 80.0, time / 4_000.0) + 0.25 * fringe - 0.05) / 0.6F);
			bottom -= CloudHeight.RAGS * rags;
		}

		out.bottom = Math.round(bottom / STEP) * STEP;
		out.top = Math.max(out.bottom + STEP, Math.round((spot.base + high) / STEP) * STEP);
		out.dense = Math.max(closed, FarSky.smooth((spot.cover - 0.5F) / 0.5F));
		out.under = under(shade, x, z, time, rags);
	}

	private ByteBuffer build(final Grid grid, final Grid finer, final double x, final double y, final double z, final int[] kinds) {
		Faces out = this.lit ? new LitFaces(grid.count, x - this.originX, z - this.originZ, kinds) : new Faces(grid.count);
		for (int j = 1; j < Grid.SIZE - 1; j++) {
			for (int i = 1; i < Grid.SIZE - 1; i++) {
				int at = j * Grid.SIZE + i;
				Box box = grid.boxes[at];
				int west = grid.west + i * grid.width;
				int north = grid.north + j * grid.width;
				if (box == null || finer != null && finer.covers(west, north)) {
					continue;
				}

				out.of(box, grid.bases[at], grid.thick[at]);
				float x0 = (float) (west - this.originX);
				float z0 = (float) (north - this.originZ);
				float x1 = x0 + grid.width;
				float z1 = z0 + grid.width;
				if (y < box.bottom + MOVES) {
					out.face(DOWN, x1, box.bottom, z0, x1, box.bottom, z1, x0, box.bottom, z1, x0, box.bottom, z0);
				}

				if (y > box.top - MOVES) {
					out.face(UP, x0, box.top, z0, x0, box.top, z1, x1, box.top, z1, x1, box.top, z0);
				}

				// Where two grids meet, neither knows the boxes of the other.
				if (x < west + MOVES) {
					out.side(WEST, finer != null && finer.covers(west - grid.width, north) || i == 1 ? null : grid.boxes[at - 1], x0, z0, x0, z1);
				}

				if (x > west + grid.width - MOVES) {
					out.side(EAST, finer != null && finer.covers(west + grid.width, north) || i == Grid.SIZE - 2 ? null : grid.boxes[at + 1], x1, z1, x1, z0);
				}

				if (z < north + MOVES) {
					out.side(NORTH, finer != null && finer.covers(west, north - grid.width) || j == 1 ? null : grid.boxes[at - Grid.SIZE], x1, z0, x0, z0);
				}

				if (z > north + grid.width - MOVES) {
					out.side(SOUTH, finer != null && finer.covers(west, north + grid.width) || j == Grid.SIZE - 2 ? null : grid.boxes[at + Grid.SIZE], x0, z1, x1, z1);
				}
			}
		}

		return out.finish();
	}

	/** Turns what looks along z so that it looks to the side of this kind. */
	static Matrix4f turn(final int kind) {
		int[] x = ALONG[kind];
		int[] z = OUTWARDS[kind];
		int[] y = {z[1] * x[2] - z[2] * x[1], z[2] * x[0] - z[0] * x[2], z[0] * x[1] - z[1] * x[0]};
		return new Matrix4f(x[0], x[1], x[2], 0.0F, y[0], y[1], y[2], 0.0F, z[0], z[1], z[2], 0.0F, 0.0F, 0.0F, 0.0F, 1.0F);
	}

	/** Writes faces, their corners against the clock when seen from outside. */
	private static class Faces {
		private final ByteBuffer buffer;
		protected Box box;
		protected float base;
		protected float thick;

		private Faces(final int boxes) {
			// Two sides of a side are the most that is seen, above and below its neighbour.
			this(ByteBuffer.allocateDirect(boxes * 10 * FACE_BYTES).order(ByteOrder.nativeOrder()));
		}

		private Faces(final ByteBuffer buffer) {
			this.buffer = buffer;
		}

		protected ByteBuffer finish() {
			return this.buffer.flip();
		}

		private void of(final Box box, final float base, final float thick) {
			this.box = box;
			this.base = base;
			this.thick = thick;
		}

		/** Only what sticks out from the next box. */
		private void side(final int kind, final Box next, final float x0, final float z0, final float x1, final float z1) {
			if (next == null) {
				this.wall(kind, x0, z0, x1, z1, this.box.bottom, this.box.top);
			} else {
				this.wall(kind, x0, z0, x1, z1, this.box.bottom, Math.min(this.box.top, next.bottom));
				this.wall(kind, x0, z0, x1, z1, Math.max(this.box.bottom, next.top), this.box.top);
			}
		}

		protected void wall(final int kind, final float x0, final float z0, final float x1, final float z1, final int low, final int high) {
			if (low < high) {
				this.face(kind, x0, low, z0, x1, low, z1, x1, high, z1, x0, high, z0);
			}
		}

		protected void face(final int kind, final float... corners) {
			for (int corner = 0; corner < 12; corner += 3) {
				this.buffer.putFloat(corners[corner]).putFloat(corners[corner + 1]).putFloat(corners[corner + 2]);
				this.buffer.putFloat(corners[corner + 1] - this.base).putFloat(this.thick);
				this.buffer.put((byte) Math.round(255.0F * this.box.under)).put((byte) kind).put((byte) Math.round(255.0F * this.box.dense)).put((byte) 255);
			}
		}
	}

	/** Faces for a shader pack. It knows only places and colours, and which way z looks. So all tones are worked out here, and the light is left to the pack. */
	private static final class LitFaces extends Faces {
		private final double x;
		private final double z;
		/** The end of the clouds, and the share of the way to it where they begin to fade. */
		private final int[] counts;
		private final IntArrayList[] sides = new IntArrayList[KINDS];

		private LitFaces(final int boxes, final double x, final double z, final int[] counts) {
			super(ByteBuffer.allocate(0));
			this.x = x;
			this.z = z;
			this.counts = counts;
			for (int kind = 0; kind < KINDS; kind++) {
				this.sides[kind] = new IntArrayList(boxes * 20);
			}
		}

		@Override
		protected void wall(final int kind, final float x0, final float z0, final float x1, final float z1, final int low, final int high) {
			int bottom = low;
			while (bottom < high) {
				int storey = Mth.floor((bottom - this.base) / STOREY) + 1;
				int top = Math.min(high, Math.max(bottom + 1, Mth.floor(this.base) + storey * STOREY));
				super.wall(kind, x0, z0, x1, z1, bottom, top);
				bottom = top;
			}
		}

		@Override
		protected void face(final int kind, final float... corners) {
			float middleY = (corners[1] + corners[4] + corners[7] + corners[10]) / 4.0F - this.base;
			double away = Math.hypot((corners[0] + corners[6]) / 2.0 - this.x, (corners[2] + corners[8]) / 2.0 - this.z);
			float alpha = Mth.lerp(this.box.dense, 0.88F, 1.0F) * reachesForPack((float) away);
			if (alpha < 0.02F) {
				return;
			}

			// The pack takes faint black for the frame around a block, and leaves it out.
			if (alpha > 0.37F && alpha < 0.43F) {
				alpha = alpha < 0.4F ? 0.37F : 0.43F;
			}

			float tone = NOT_BLINDING * this.tone(kind, Math.clamp(middleY / this.thick, 0.0F, 1.0F));
			// The darker, the bluer. An underside gets blue light from the sky as it is.
			float blue = kind == DOWN ? 0.0F : 1.0F - FarSky.smooth((tone / NOT_BLINDING - 0.35F) / 0.6F);
			int color = ARGB.toABGR(ARGB.colorFromFloat(alpha, tone * (1.0F - 0.07F * blue), tone * (1.0F - 0.01F * blue), Math.min(1.0F, tone * (1.0F + 0.1F * blue))));
			int[] along = ALONG[kind];
			int[] out = OUTWARDS[kind];
			int upX = out[1] * along[2] - out[2] * along[1];
			int upY = out[2] * along[0] - out[0] * along[2];
			int upZ = out[0] * along[1] - out[1] * along[0];
			IntArrayList side = this.sides[kind];
			for (int corner = 0; corner < 12; corner += 3) {
				float cornerX = corners[corner];
				float cornerY = corners[corner + 1];
				float cornerZ = corners[corner + 2];
				side.add(Float.floatToRawIntBits(cornerX * along[0] + cornerY * along[1] + cornerZ * along[2]));
				side.add(Float.floatToRawIntBits(cornerX * upX + cornerY * upY + cornerZ * upZ));
				side.add(Float.floatToRawIntBits(cornerX * out[0] + cornerY * out[1] + cornerZ * out[2]));
				side.add(color);
				side.add(DAYLIGHT);
			}

			this.counts[kind]++;
		}

		private float tone(final int kind, final float up) {
			if (kind == DOWN) {
				// A pack takes most of the light from what looks down. White clouds let some through, rain clouds do not.
				return Math.clamp(this.box.under + 0.55F * (this.box.under - 0.4F), 0.3F, 1.0F) / NOT_BLINDING;
			}

			// Hollows between the towers get less light.
			return kind == UP ? Mth.lerp(this.box.dense, 1.0F, 0.8F + 0.2F * FarSky.smooth((up - 0.35F) / 0.6F)) : Mth.lerp(FarSky.smooth(up / 0.62F), this.box.under, 1.0F);
		}

		@Override
		protected ByteBuffer finish() {
			int faces = 0;
			for (int count : this.counts) {
				faces += count;
			}

			ByteBuffer all = ByteBuffer.allocateDirect(faces * LIT_FACE_BYTES).order(ByteOrder.nativeOrder());
			for (IntArrayList side : this.sides) {
				all.asIntBuffer().put(side.elements(), 0, side.size());
				all.position(all.position() + side.size() * Integer.BYTES);
			}

			return all.flip();
		}
	}
}
