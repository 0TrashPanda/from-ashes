package dev.trashpanda.fromashes.client;

import dev.trashpanda.fromashes.core.Ashes;
import dev.trashpanda.fromashes.land.RiverMap;
import dev.trashpanda.fromashes.rivers.Currents;
import net.minecraft.client.renderer.block.BlockAndTintGetter;
import net.minecraft.client.renderer.texture.TextureAtlasSprite;
import net.minecraft.client.resources.model.sprite.Material;
import net.minecraft.client.resources.model.sprite.MaterialBaker;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.tags.FluidTags;
import net.minecraft.util.Mth;
import net.minecraft.world.level.material.FluidState;
import org.joml.Vector3f;
import org.joml.Vector3fc;
import org.jspecify.annotations.Nullable;

import java.util.Arrays;

/**
 * Draws the water of rivers: calm water, and over it ripples, foam and the white of waterfalls that move with the current.
 *
 * <p>The foam lies on the river like a cloth. Where it is in its picture and how thick it is are worked out for the corners of the blocks,
 * which neighbours share, so there is no border between two blocks. Each picture of foam has all of the foam of the thinner ones, so
 * it only grows from one to the next.
 */
public final class RiverWater {
	/** Pictures are 4 blocks wide and 8 long, with one more block all around. */
	private static final float WIDE = 64.0F;
	private static final float LONG = 128.0F;
	private static final float RIM = 16.0F;
	/** Over the water, or the two would flicker. */
	private static final float OVER = 0.012F;
	/** Slower than this there is no foam, and at the other everything is white. */
	private static final double FOAMS = 40.0;
	private static final double WILD = 210.0;
	/** Water foams for so many blocks below a step. */
	private static final int AFTER_STEP = 4;
	/** Rivers that meet do not agree where they are in the picture. */
	private static final double TORN = 1.2;
	/** Only the water around the foot of a waterfall is faster than this. It is heaped up there, so far and so high. */
	private static final int LANDS = 130;
	private static final double HEAP = 2.3;
	private static final double HEAP_HIGH = 0.85;
	private static final int DEEP_FALL = 9;

	private static volatile @Nullable Pictures pictures;

	private record Pictures(Material.Baked[] calm, Material.Baked[] ripples, Material.Baked[] foam, Material.Baked[] falls) {
	}

	/** Takes one face: four corners with their places in the picture. */
	@FunctionalInterface
	public interface Face {
		void add(Vector3fc[] corners, float[] u, float[] v, int color, boolean back);
	}

	/** What a corner of a block is like. */
	private record Corner(double along, double across, double foam, double ripple) {
	}

	private RiverWater() {
	}

	/** Whenever the models of fluids are made. */
	public static void bake(final MaterialBaker materials) {
		pictures = new Pictures(new Material.Baked[]{bake(materials, "calm")}, bake(materials, "ripple", 3), bake(materials, "foam", 6), bake(materials, "fall", 8));
	}

	private static Material.Baked[] bake(final MaterialBaker materials, final String name, final int count) {
		Material.Baked[] baked = new Material.Baked[count];
		for (int i = 0; i < count; i++) {
			baked[i] = bake(materials, name + "_" + i);
		}

		return baked;
	}

	private static Material.Baked bake(final MaterialBaker materials, final String name) {
		return materials.get(new Material(Ashes.id("block/river/" + name)), () -> "River water");
	}

	/** Draws the top of the water. False if it is not in a river. The corners are north-west, south-west, south-east and north-east. */
	public static boolean top(final BlockAndTintGetter level, final BlockPos pos, final FluidState water, final Vector3fc[] corners, final int tint, final boolean back, final Face face) {
		Pictures drawn = pictures;
		Currents.Here here = drawn == null || !water.is(FluidTags.WATER) ? null : Currents.here(level, pos);
		if (here == null || water.isSource() && pos.getY() > here.top()) {
			return false;
		}

		Corner[] around = {corner(level, pos, here, 0, 0), corner(level, pos, here, 0, 1), corner(level, pos, here, 1, 1), corner(level, pos, here, 1, 0)};
		boolean foams = Arrays.stream(around).anyMatch(corner -> corner.foam > 0.0);
		Heap heap = heap(level, pos, here);
		int parts = heap != null ? 4 : foams ? 2 : 1;
		for (int i = 0; i < parts; i++) {
			for (int j = 0; j < parts; j++) {
				float[] s = {(float) i / parts, (float) i / parts, (i + 1.0F) / parts, (i + 1.0F) / parts};
				float[] t = {(float) j / parts, (j + 1.0F) / parts, (j + 1.0F) / parts, (float) j / parts};
				Vector3fc[] part = new Vector3fc[4];
				Vector3fc[] over = new Vector3fc[4];
				double[] along = new double[4];
				double[] across = new double[4];
				double foam = 0.0;
				double ripple = 0.0;
				for (int k = 0; k < 4; k++) {
					Vector3f at = between(corners, s[k], t[k]);
					double heaped = heap == null ? 0.0 : heap.high(pos.getX() + s[k], pos.getZ() + t[k]);
					at.y += (float) (HEAP_HIGH * heaped);
					foam += 0.25 * heaped;
					part[k] = at;
					over[k] = new Vector3f(at.x, at.y + OVER, at.z);
					along[k] = mix(around[0].along, around[1].along, around[2].along, around[3].along, s[k], t[k]);
					across[k] = mix(around[0].across, around[1].across, around[2].across, around[3].across, s[k], t[k]);
					foam += 0.25 * mix(around[0].foam, around[1].foam, around[2].foam, around[3].foam, s[k], t[k]);
					ripple += 0.25 * mix(around[0].ripple, around[1].ripple, around[2].ripple, around[3].ripple, s[k], t[k]);
				}

				lay(drawn.calm, 1.0, part, across, along, tint, back, face);
				lay(drawn.ripples, ripple, over, across, along, -1, false, face);
				lay(drawn.foam, foam, over, across, along, -1, false, face);
			}
		}

		return true;
	}

	/** Draws a side of water that comes down. False if it is not in a river. The corners are the two at the top, then the two below them. */
	public static boolean side(final BlockAndTintGetter level, final BlockPos pos, final FluidState water, final Vector3fc[] corners, final Direction side, final int tint, final boolean back, final Face face) {
		Pictures drawn = pictures;
		Currents.Here here = drawn == null || water.isSource() || !water.is(FluidTags.WATER) ? null : Currents.here(level, pos);
		if (here == null) {
			return false;
		}

		// A step is so low that the foam of the river just goes over it.
		boolean falls = water.isFalling() || pos.getY() > here.top() + 1;
		Corner[] lip = falls ? null : new Corner[]{corner(level, pos, here, Math.round(corners[0].x()), Math.round(corners[0].z())), corner(level, pos, here, Math.round(corners[1].x()), Math.round(corners[1].z()))};
		for (int i = 0; i < 2; i++) {
			for (int j = 0; j < 2; j++) {
				float[] s = {i / 2.0F, (i + 1) / 2.0F, (i + 1) / 2.0F, i / 2.0F};
				float[] t = {j / 2.0F, j / 2.0F, (j + 1) / 2.0F, (j + 1) / 2.0F};
				Vector3fc[] part = new Vector3fc[4];
				Vector3fc[] over = new Vector3fc[4];
				double[] along = new double[4];
				double[] across = new double[4];
				double white = 0.0;
				for (int k = 0; k < 4; k++) {
					Vector3f top = new Vector3f(corners[0]).lerp(corners[1], s[k]);
					Vector3f at = top.lerp(new Vector3f(corners[3]).lerp(corners[2], s[k]), t[k]);
					part[k] = at;
					over[k] = new Vector3f(at.x + side.getStepX() * OVER, at.y, at.z + side.getStepZ() * OVER);
					if (lip != null) {
						along[k] = Mth.lerp(s[k], lip[0].along, lip[1].along) + Mth.lerp(s[k], corners[0].y(), corners[1].y()) - at.y;
						across[k] = Mth.lerp(s[k], lip[0].across, lip[1].across);
						white += 0.25 * Math.max(0.5, Mth.lerp(s[k], lip[0].foam, lip[1].foam));
						continue;
					}

					double aside = side.getAxis() == Direction.Axis.Z ? pos.getX() + at.x : pos.getZ() + at.z;
					double height = pos.getY() + at.y;
					along[k] = -height;
					across[k] = aside;
					// Thicker where it lands.
					white += 0.25 * (0.6 + 0.3 * uneven(aside * 2.6, height * 0.12) + 0.35 * Math.max(0.0, 1.0 - (height - here.top() - 1.0) / 5.0));
				}

				lay(drawn.calm, 1.0, part, across, along, tint, back, face);
				lay(falls ? drawn.falls : drawn.foam, Math.max(0.3, white), over, across, along, -1, back, face);
			}
		}

		return true;
	}

	/** Puts one of the pictures over a face, the later ones for more. */
	private static void lay(final Material.Baked[] pictures, final double much, final Vector3fc[] corners, final double[] across, final double[] along, final int color, final boolean back, final Face face) {
		int which = Math.min(pictures.length, (int) Math.round(much * pictures.length)) - 1;
		if (which < 0) {
			return;
		}

		TextureAtlasSprite sprite = pictures[which].sprite();
		float[] x = place(across, WIDE);
		float[] y = place(along, LONG);
		float[] u = new float[4];
		float[] v = new float[4];
		for (int k = 0; k < 4; k++) {
			u[k] = sprite.getU(x[k]);
			v[k] = sprite.getV(y[k]);
		}

		face.add(corners, u, v, color, back);
	}

	/** From blocks to parts of the picture. The middle of the face lies inside, and its corners at most in the rim. */
	private static float[] place(final double[] blocks, final float size) {
		double middle = 4.0 * (blocks[0] + blocks[1] + blocks[2] + blocks[3]);
		double start = size * Math.floor(middle / size);
		float[] parts = new float[4];
		for (int k = 0; k < 4; k++) {
			parts[k] = Math.clamp((float) (16.0 * blocks[k] - start + RIM) / (size + 2.0F * RIM), 0.002F, 0.998F);
		}

		return parts;
	}

	/** Where water lands it boils up, highest right at the fall, and goes down to the river in a round heap. */
	private record Heap(int west, int north, float[] falls, boolean[] land) {
		private static final int SIDE = 7;

		/** From 0 to about 1. The same for a place no matter which block asks. */
		private double high(final double x, final double z) {
			double high = 0.0;
			double free = 1.0;
			for (int i = 0; i < SIDE * SIDE; i++) {
				if (this.falls[i] == 0.0F && !this.land[i]) {
					continue;
				}

				double fromX = this.west + i % SIDE - x;
				double fromZ = this.north + i / SIDE - z;
				double away = Math.hypot(Math.max(0.0, Math.max(fromX, -fromX - 1.0)), Math.max(0.0, Math.max(fromZ, -fromZ - 1.0)));
				if (this.land[i]) {
					free = Math.min(free, 0.25 + 0.75 * away);
				} else if (away < HEAP) {
					double near = 1.0 - away / HEAP;
					high = Math.max(high, this.falls[i] * near * near * (3.0 - 2.0 * near));
				}
			}

			return high * free * (0.85 + 0.35 * uneven(x * 2.3, z * 2.3));
		}
	}

	/** Null where no water lands close by. */
	private static @Nullable Heap heap(final BlockAndTintGetter level, final BlockPos pos, final Currents.Here here) {
		if (here.speed() < LANDS || pos.getY() != here.top()) {
			return null;
		}

		int half = Heap.SIDE / 2;
		float[] falls = new float[Heap.SIDE * Heap.SIDE];
		boolean[] land = new boolean[Heap.SIDE * Heap.SIDE];
		boolean any = false;
		BlockPos.MutableBlockPos at = new BlockPos.MutableBlockPos();
		for (int i = 0; i < falls.length; i++) {
			at.set(pos.getX() + i % Heap.SIDE - half, pos.getY() + 1, pos.getZ() + i / Heap.SIDE - half);
			int height = 0;
			while (height < DEEP_FALL && level.getFluidState(at).isFalling()) {
				at.move(Direction.UP);
				height++;
			}

			falls[i] = height < 2 ? 0.0F : (float) height / DEEP_FALL;
			land[i] = height == 0 && Currents.here(level, at) == null;
			any |= height >= 2;
		}

		return any ? new Heap(pos.getX() - half, pos.getZ() - half, falls, land) : null;
	}

	private static Corner corner(final BlockAndTintGetter level, final BlockPos pos, final Currents.Here here, final int x, final int z) {
		int cornerX = pos.getX() + x;
		int cornerZ = pos.getZ() + z;
		double ownAlong = along(here, x - 0.5, z - 0.5);
		double ownAcross = across(here, x - 0.5, z - 0.5);
		double along = 0.0;
		double across = 0.0;
		double speed = 0.0;
		double step = 0.0;
		int count = 0;
		boolean torn = false;
		BlockPos.MutableBlockPos at = new BlockPos.MutableBlockPos();
		for (int i = -1; i <= 0; i++) {
			for (int j = -1; j <= 0; j++) {
				Currents.Here near = Currents.here(level, at.set(cornerX + i, pos.getY(), cornerZ + j));
				if (near == null) {
					continue;
				}

				double awayAlong = around(along(near, -i - 0.5, -j - 0.5) - ownAlong);
				double awayAcross = around(across(near, -i - 0.5, -j - 0.5) - ownAcross);
				torn |= Math.abs(awayAlong) > TORN || Math.abs(awayAcross) > TORN;
				along += awayAlong;
				across += awayAcross;
				speed += near.speed();
				step = Math.max(step, afterStep(level, at, near));
				count++;
			}
		}

		// The block itself is one of them.
		speed /= count;
		double wild = (speed - FOAMS) / (WILD - FOAMS);
		double patches = uneven(cornerX * 0.55, cornerZ * 0.55);
		double foam = Math.max(0.0, wild + 0.35 * patches * Math.clamp(4.0 * wild, 0.0, 1.0)) + (0.15 + 0.6 * Math.clamp(wild + 0.3, 0.0, 1.0)) * step;
		if (count < 4) {
			// Thin along the banks, so that they do not cut through thick foam.
			foam *= 0.4;
		}

		double ripple = 0.55 + 0.6 * uneven(cornerX * 0.3 + 40.0, cornerZ * 0.3);
		return new Corner(torn ? ownAlong : ownAlong + along / count, torn ? ownAcross : ownAcross + across / count, torn ? 0.5 * foam : foam, torn ? 0.0 : ripple);
	}

	/** From 1 right below a step of the river to 0 where its foam is gone. */
	private static double afterStep(final BlockAndTintGetter level, final BlockPos pos, final Currents.Here here) {
		for (int back = 1; back <= AFTER_STEP; back++) {
			Currents.Here above = Currents.here(level, BlockPos.containing(pos.getX() + 0.5 - back * here.flowX(), pos.getY(), pos.getZ() + 0.5 - back * here.flowZ()));
			if (above != null && above.top() > here.top()) {
				return 1.0 - (back - 1.0) / AFTER_STEP;
			}
		}

		return 0.0;
	}

	private static double along(final Currents.Here here, final double x, final double z) {
		return here.along() + x * here.flowX() + z * here.flowZ();
	}

	private static double across(final Currents.Here here, final double x, final double z) {
		return here.across() + z * here.flowX() - x * here.flowZ();
	}

	/** The short way around the picture. */
	private static double around(final double blocks) {
		return blocks - RiverMap.PICTURE * Math.rint(blocks / RiverMap.PICTURE);
	}

	/** Patches between -1 and 1, some blocks large. */
	private static double uneven(final double x, final double z) {
		return 0.5 * Math.sin(x + 1.7 * Math.sin(0.61 * z + 1.0)) + 0.5 * Math.sin(1.13 * z + 1.9 * Math.sin(0.47 * x));
	}

	private static Vector3f between(final Vector3fc[] corners, final float s, final float t) {
		return new Vector3f((float) mix(corners[0].x(), corners[1].x(), corners[2].x(), corners[3].x(), s, t),
			(float) mix(corners[0].y(), corners[1].y(), corners[2].y(), corners[3].y(), s, t),
			(float) mix(corners[0].z(), corners[1].z(), corners[2].z(), corners[3].z(), s, t));
	}

	private static double mix(final double northWest, final double southWest, final double southEast, final double northEast, final double s, final double t) {
		return (1.0 - s) * ((1.0 - t) * northWest + t * southWest) + s * ((1.0 - t) * northEast + t * southEast);
	}
}
