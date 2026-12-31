package dev.trashpanda.fromashes.client;

import dev.trashpanda.fromashes.core.Ashes;
import net.fabricmc.fabric.api.client.renderer.v1.mesh.QuadEmitter;
import net.minecraft.client.renderer.block.BlockAndTintGetter;
import net.minecraft.client.renderer.texture.TextureAtlasSprite;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.tags.BlockTags;
import net.minecraft.util.Mth;
import net.minecraft.world.level.block.LeavesBlock;
import net.minecraft.world.level.block.state.BlockState;
import org.joml.Vector3f;

/** The crown of a palm. Each of its outer leaf blocks is one long frond from the top of the trunk, that rises, bends over and hangs. */
final class PalmFronds {
	private static final Direction[] SIDES = Direction.values();
	private static final int PIECES = 4;
	private static final float HALF_WIDTH = 0.8F;
	/** How far the leaflets hang down on both sides of the rib. */
	private static final float FOLD = 0.45F;
	private static final int YOUNG = 5;

	private PalmFronds() {
	}

	/** @return false where there is no trunk, such as in a hedge */
	static boolean emit(final QuadEmitter emitter, final BlockAndTintGetter level, final BlockPos pos) {
		BlockPos trunk = trunk(level, pos);
		if (trunk == null) {
			return false;
		}

		int hash = BushyLeaves.hash(pos);
		TextureAtlasSprite sprite = BushyLeaves.sprite(Ashes.id("block/palm_frond"));
		float x = pos.getX() - trunk.getX();
		float z = pos.getZ() - trunk.getZ();
		float away = Mth.sqrt(x * x + z * z);
		Vector3f root = new Vector3f(trunk.getX() - pos.getX() + 0.5F, trunk.getY() - pos.getY() + 1.0F, trunk.getZ() - pos.getZ() + 0.5F);
		if (away >= 1.9F) {
			Vector3f tip = new Vector3f(0.5F + BushyLeaves.part(hash, 0) * 0.6F + 0.4F * x / away, 0.2F + BushyLeaves.part(hash, 8) * 0.5F, 0.5F + BushyLeaves.part(hash, 16) * 0.6F + 0.4F * z / away);
			frond(emitter, sprite, root, tip, 1.2F + BushyLeaves.part(hash, 4) * 0.7F, BushyLeaves.grey(0.94F + BushyLeaves.part(hash, 12) * 0.12F));
		} else if (away == 0.0F && pos.getY() == trunk.getY() + 1) {
			// The youngest still stand upright.
			for (int i = 0; i < YOUNG; i++) {
				float angle = (i + BushyLeaves.part(hash, i * 3)) * Mth.TWO_PI / YOUNG;
				Vector3f tip = new Vector3f(root).add(Mth.cos(angle) * 1.5F, 1.7F, Mth.sin(angle) * 1.5F);
				frond(emitter, sprite, root, tip, 0.5F, -1);
			}
		}

		return true;
	}

	/** The crown of a young one that lies on the ground, spread out from the end of its trunk. */
	static void lying(final QuadEmitter emitter, final Vector3f end, final Vector3f ahead, final int hash) {
		TextureAtlasSprite sprite = BushyLeaves.sprite(Ashes.id("block/palm_frond"));
		for (int i = 0; i < YOUNG; i++) {
			float turn = (i - (YOUNG - 1) / 2.0F) * 0.62F + BushyLeaves.part(hash, i * 3) * 0.3F;
			Vector3f tip = new Vector3f(ahead).rotateY(turn).mul(1.25F).add(end).add(0.0F, 0.15F, 0.0F);
			frond(emitter, sprite, end, tip, 0.35F + 0.3F * BushyLeaves.part(hash, 8 + i), -1);
		}
	}

	/** Leaves count their steps to the wood, so it is found by walking down. */
	private static BlockPos trunk(final BlockAndTintGetter level, final BlockPos from) {
		BlockPos at = from;
		BlockState here = level.getBlockState(from);
		for (int step = 0; step < LeavesBlock.DECAY_DISTANCE; step++) {
			BlockPos on = null;
			for (Direction side : SIDES) {
				BlockPos next = at.relative(side);
				BlockState neighbour = level.getBlockState(next);
				if (neighbour.is(BlockTags.PREVENTS_NEARBY_LEAF_DECAY)) {
					return next;
				}

				if (neighbour.getBlock() instanceof LeavesBlock && neighbour.getValue(LeavesBlock.DISTANCE) < here.getValue(LeavesBlock.DISTANCE)) {
					on = next;
				}
			}

			if (on == null) {
				return null;
			}

			at = on;
			here = level.getBlockState(on);
		}

		return null;
	}

	private static Vector3f bend(final Vector3f root, final Vector3f tip, final float rise, final float along) {
		// Up first, and then out and down.
		float x = Mth.lerp(0.35F, root.x, tip.x);
		float z = Mth.lerp(0.35F, root.z, tip.z);
		float y = Math.max(root.y, tip.y) + rise;
		float back = 1.0F - along;
		return new Vector3f(
			back * back * root.x + 2.0F * back * along * x + along * along * tip.x,
			back * back * root.y + 2.0F * back * along * y + along * along * tip.y,
			back * back * root.z + 2.0F * back * along * z + along * along * tip.z);
	}

	private static void frond(final QuadEmitter emitter, final TextureAtlasSprite sprite, final Vector3f root, final Vector3f tip, final float rise, final int color) {
		Vector3f across = new Vector3f(tip.z - root.z, 0.0F, root.x - tip.x).normalize(HALF_WIDTH);
		Vector3f from = root;
		for (int piece = 0; piece < PIECES; piece++) {
			Vector3f to = bend(root, tip, rise, (piece + 1.0F) / PIECES);
			float v0 = sprite.getV(1.0F - (float) piece / PIECES);
			float v1 = sprite.getV(1.0F - (piece + 1.0F) / PIECES);
			for (int side = -1; side <= 1; side += 2) {
				for (int face = 0; face < 2; face++) {
					for (int corner = 0; corner < 4; corner++) {
						int at = face == 0 ? corner : 3 - corner;
						Vector3f rib = at < 2 ? from : to;
						boolean edge = at == 1 || at == 2;
						emitter.pos(corner, rib.x + (edge ? side * across.x : 0.0F), rib.y - (edge ? FOLD : 0.0F), rib.z + (edge ? side * across.z : 0.0F));
						emitter.uv(corner, sprite.getU(edge ? (side + 1) / 2.0F : 0.5F), at < 2 ? v0 : v1);
						emitter.color(corner, color);
					}

					BushyLeaves.finish(emitter, -1);
					emitter.emit();
				}
			}

			from = to;
		}
	}
}
