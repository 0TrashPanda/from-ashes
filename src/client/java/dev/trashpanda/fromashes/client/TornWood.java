package dev.trashpanda.fromashes.client;

import dev.trashpanda.fromashes.core.Ashes;
import net.fabricmc.fabric.api.client.renderer.v1.mesh.QuadEmitter;
import net.minecraft.client.renderer.block.BlockAndTintGetter;
import net.minecraft.client.renderer.texture.TextureAtlasSprite;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.util.Mth;
import net.minecraft.world.level.block.LeavesBlock;
import net.minecraft.world.level.block.SnowLayerBlock;
import net.minecraft.world.level.block.state.BlockState;
import org.joml.Vector3f;

/** Fresh wood where a thin trunk was hacked or broke: pale, frayed, and never cut clean. */
final class TornWood {
	private static final float PIXEL = 1.0F / 16.0F;
	/** Pictures that lie on the ground, just above it. */
	private static final float LIES = 0.02F;

	private TornWood() {
	}

	private static TextureAtlasSprite sprite(final String name) {
		return BushyLeaves.sprite(Ashes.id("block/" + name));
	}

	private static Vector3f[] around(final Vector3f along) {
		Vector3f right = new Vector3f(along).cross(Math.abs(along.y) > 0.9F ? new Vector3f(0.0F, 0.0F, 1.0F) : new Vector3f(0.0F, 1.0F, 0.0F)).normalize();
		return new Vector3f[]{right, new Vector3f(right).cross(along).normalize()};
	}

	private static Vector3f rim(final Vector3f middle, final Vector3f[] around, final float turn, final float radius) {
		return new Vector3f(middle).add(new Vector3f(around[0]).mul(Mth.sin(turn) * radius)).add(new Vector3f(around[1]).mul(Mth.cos(turn) * radius));
	}

	/**
	 * A trunk that somebody hacks at, from all sides.
	 *
	 * @param left which part of its thickness still holds
	 * @param at   where, from 0 to 1 of the way from one end to the other
	 */
	static void notched(final QuadEmitter emitter, final TextureAtlasSprite bark, final Vector3f from, final Vector3f to, final float thick, final float thin, final float left, final float at,
		final int hash, final int sides) {
		Vector3f along = new Vector3f(to).sub(from);
		float length = along.length();
		along.normalize();
		float middle = at * length;
		// The deeper, the wider it gapes.
		float half = 0.045F + 0.16F * (1.0F - left);
		float radius = Mth.lerp(at, thick, thin);
		Vector3f low = new Vector3f(along).mul(middle - half).add(from);
		Vector3f high = new Vector3f(along).mul(middle + half).add(from);
		Vector3f[] around = around(along);
		// Nobody hits all sides alike.
		Vector3f waist = rim(new Vector3f(low).lerp(high, 0.5F), around, BushyLeaves.part(hash, 3) * Mth.TWO_PI, radius * (1.0F - left) * 0.35F);
		Vector3f below = new Vector3f(along).mul(-0.3F * half).add(waist);
		Vector3f above = new Vector3f(along).mul(0.3F * half).add(waist);
		TextureAtlasSprite torn = sprite("torn_wood");
		Limbs.limb(emitter, bark, from, low, thick, radius, sides);
		Limbs.limb(emitter, torn, low, below, radius, radius * left, sides);
		Limbs.limb(emitter, torn, below, above, radius * left, radius * left, sides);
		Limbs.limb(emitter, torn, above, high, radius * left, radius, sides);
		Limbs.limb(emitter, bark, high, to, radius, thin, sides);
		// They follow the cut inwards. What stands off it hides how deep it is.
		float fibres = 0.75F * half;
		float inwards = -0.6F * radius * (1.0F - left);
		fringe(emitter, low, along, radius, fibres, inwards, hash, sides);
		fringe(emitter, high, new Vector3f(along).negate(), radius, fibres, inwards, hash >>> 5, sides);
	}

	/** Splinters all around an edge, bent outwards or, below zero, inwards. */
	static void fringe(final QuadEmitter emitter, final Vector3f middle, final Vector3f along, final float radius, final float length, final float out, final int hash, final int sides) {
		TextureAtlasSprite sprite = sprite("splinters");
		Vector3f[] around = around(along);
		Vector3f end = new Vector3f(along).mul(length).add(middle);
		// Round wood is as thick as this in the middle of its sides, not at their edges.
		float edge = 1.0F / Mth.cos(Mth.PI / sides);
		float wide = 2.0F * radius * edge * Mth.sin(Mth.PI / sides);
		for (int side = 0; side < sides; side++) {
			float a = Mth.TWO_PI * (side - 0.5F) / sides;
			float b = Mth.TWO_PI * (side + 0.5F) / sides;
			// Whole pixels, and other ones for each side.
			float u = Math.floorMod((hash >>> 2 * side & 15) + 5 * side, 16 - Mth.ceil(wide / PIXEL)) * PIXEL;
			sheet(emitter, sprite, rim(middle, around, a, radius * edge), rim(middle, around, b, radius * edge), rim(end, around, b, (radius + out) * edge), rim(end, around, a, (radius + out) * edge),
				u, u + wide, 1.0F, 1.0F - Math.min(1.0F, length), BushyLeaves.grey(0.86F + 0.12F * Mth.cos(a * 2.0F)));
		}
	}

	/** The long last splinters in the middle, where it broke at the end. */
	static void hinge(final QuadEmitter emitter, final Vector3f middle, final Vector3f along, final float radius, final float length, final int hash) {
		TextureAtlasSprite sprite = sprite("splinters");
		Vector3f[] around = around(along);
		float turn = BushyLeaves.part(hash, 9) * Mth.TWO_PI;
		for (int i = 0; i < 2; i++) {
			float to = turn + i * 1.3F;
			Vector3f a = rim(middle, around, to, radius);
			Vector3f b = rim(middle, around, to + Mth.PI, radius);
			Vector3f up = new Vector3f(along).mul(length);
			float u = (3 + 4 * i) * PIXEL;
			sheet(emitter, sprite, a, b, new Vector3f(b).add(up), new Vector3f(a).add(up), u, u + 2.0F * radius, 1.0F, 1.0F - length, BushyLeaves.grey(1.0F - 0.08F * i));
		}
	}

	/** The end of a piece: rough and pale. */
	static void end(final QuadEmitter emitter, final Vector3f middle, final Vector3f along, final float radius, final int sides) {
		TextureAtlasSprite sprite = sprite("torn_end");
		Vector3f[] around = around(along);
		float edge = radius / Mth.cos(Mth.PI / sides);
		int color = Limbs.shade(along.x, along.y, along.z);
		for (int second = 1; second < sides - 1; second += 2) {
			int[] quad = {0, second, second + 1, second + 2};
			for (int face = 0; face < 2; face++) {
				for (int i = 0; i < 4; i++) {
					float turn = Mth.TWO_PI * (quad[face == 0 ? i : 3 - i] + 0.5F) / sides;
					Vector3f at = rim(middle, around, turn, edge);
					Limbs.corner(emitter, i, at.x, at.y, at.z, sprite, 0.5F + 0.48F * Mth.sin(turn), 0.5F + 0.48F * Mth.cos(turn), color);
				}

				Limbs.done(emitter);
			}
		}
	}

	/** Chips on the ground or the snow around it, as far as there is any. */
	static void chips(final QuadEmitter emitter, final BlockAndTintGetter level, final BlockPos pos, final int hash, final boolean many) {
		TextureAtlasSprite sprite = sprite("wood_chips");
		float ground = LIES + SnowAround.height(level, pos) / (float) SnowLayerBlock.MAX_HEIGHT;
		for (int i = 0; i < (many ? 2 : 1); i++) {
			float size = 0.5F;
			float x = 0.5F + BushyLeaves.part(hash, 2 + 8 * i) * 0.5F;
			float z = 0.5F + BushyLeaves.part(hash, 6 + 8 * i) * 0.5F;
			float turn = BushyLeaves.part(hash, 11 + i) * Mth.TWO_PI;
			Vector3f right = new Vector3f(size, 0.0F, 0.0F).rotateY(turn);
			Vector3f back = new Vector3f(0.0F, 0.0F, size).rotateY(turn);
			// Every quarter lies on its own block, or it is not there.
			for (int part = 0; part < 4; part++) {
				float u = part % 2 * 0.5F;
				float v = part / 2 * 0.5F;
				Vector3f[] corners = new Vector3f[4];
				boolean lies = true;
				for (int corner = 0; corner < 4; corner++) {
					float cu = u + (corner == 2 || corner == 3 ? 0.5F : 0.0F);
					float cv = v + (corner == 1 || corner == 2 ? 0.5F : 0.0F);
					corners[corner] = new Vector3f(x, ground + 0.004F * i, z).add(new Vector3f(right).mul(2.0F * cu - 1.0F)).add(new Vector3f(back).mul(2.0F * cv - 1.0F));
					lies &= isGround(level, pos.offset(Mth.floor(corners[corner].x), 0, Mth.floor(corners[corner].z)));
				}

				if (!lies) {
					continue;
				}

				for (int corner = 0; corner < 4; corner++) {
					Limbs.corner(emitter, corner, corners[corner].x, corners[corner].y, corners[corner].z, sprite, u + (corner == 2 || corner == 3 ? 0.5F : 0.0F), v + (corner == 1 || corner == 2 ? 0.5F : 0.0F), -1);
				}

				Limbs.done(emitter);
			}
		}
	}

	private static boolean isGround(final BlockAndTintGetter level, final BlockPos pos) {
		BlockState ground = level.getBlockState(pos.below());
		return ground.isFaceSturdy(level, pos.below(), Direction.UP) && !(ground.getBlock() instanceof LeavesBlock) && !level.getBlockState(pos).isSolidRender();
	}

	/** Seen from both sides. */
	private static void sheet(final QuadEmitter emitter, final TextureAtlasSprite sprite, final Vector3f a, final Vector3f b, final Vector3f c, final Vector3f d,
		final float u0, final float u1, final float v0, final float v1, final int color) {
		Vector3f[] corners = {a, b, c, d};
		for (int face = 0; face < 2; face++) {
			for (int i = 0; i < 4; i++) {
				int at = face == 0 ? i : 3 - i;
				Limbs.corner(emitter, i, corners[at].x, corners[at].y, corners[at].z, sprite, at == 0 || at == 3 ? u0 : u1, at < 2 ? v0 : v1, color);
			}

			Limbs.done(emitter);
		}
	}
}
