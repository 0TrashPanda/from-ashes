package dev.trashpanda.fromashes.client;

import dev.trashpanda.fromashes.core.Ashes;
import net.fabricmc.fabric.api.client.model.loading.v1.wrapper.WrapperBlockStateModel;
import net.fabricmc.fabric.api.client.renderer.v1.mesh.QuadEmitter;
import net.minecraft.client.renderer.block.BlockAndTintGetter;
import net.minecraft.client.renderer.block.dispatch.BlockStateModel;
import net.minecraft.client.renderer.texture.TextureAtlasSprite;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.util.Mth;
import net.minecraft.util.RandomSource;
import net.minecraft.world.level.block.state.BlockState;
import org.joml.Vector3f;
import org.jspecify.annotations.Nullable;

import java.util.function.Predicate;

/**
 * The twigs of a willow: thin, with narrow leaves that point down, and bare in winter. Those that hang are one line from the crown to their tip.
 * On the crown itself they fall over its edge.
 */
final class WillowTwigs extends WrapperBlockStateModel {
	/** The picture has four twigs side by side. They repeat after two blocks, and below that are their tips. */
	private static final int KINDS = 4;
	private static final float ROWS = 3.0F;
	private static final int TIP = 2;
	/** Half as wide as one is drawn. */
	private static final float HALF = 0.25F;
	private static final int HANGING = 3;
	private static final int ON_CROWN = 5;
	/** How far they stand from the middle of their block. */
	private static final float APART = 0.3F;
	private static final float BENDS = 0.06F;
	/** How far down those on the crown reach, and how far out. */
	private static final float FALLS = 1.25F;
	private static final float OVER = 0.55F;

	WillowTwigs(final BlockStateModel model) {
		super(model);
	}

	private static TextureAtlasSprite sprite(final boolean bare) {
		return BushyLeaves.sprite(Ashes.id(bare ? "block/willow_strand_bare" : "block/willow_strand"));
	}

	@Override
	public void emitQuads(final QuadEmitter emitter, final BlockAndTintGetter level, final BlockPos pos, final BlockState state, final RandomSource random, final Predicate<@Nullable Direction> cull) {
		boolean bare = LeafSeasons.isBare(pos.atY(0));
		TextureAtlasSprite sprite = sprite(bare);
		int column = BushyLeaves.hash(pos.atY(0));
		boolean ends = !level.getBlockState(pos.below()).is(state.getBlock());
		boolean lastButOne = !ends && !level.getBlockState(pos.below(2)).is(state.getBlock());
		for (int twig = 0; twig < HANGING; twig++) {
			// Not all of them reach the end.
			boolean isShort = twig > 0 && (column >>> 20 + twig & 1) == 0;
			if (isShort && ends) {
				continue;
			}

			float angle = Mth.TWO_PI * (twig + BushyLeaves.part(column, twig * 5)) / HANGING;
			float out = APART * (0.75F + 0.5F * BushyLeaves.part(column, 3 + twig * 5));
			float x = 0.5F + Mth.cos(angle) * out;
			float z = 0.5F + Mth.sin(angle) * out;
			int row = ends || isShort && lastButOne ? TIP : Math.floorMod(pos.getY() + twig, TIP);
			Vector3f top = new Vector3f(x + bend(pos.getY() + 1, column + twig), 1.0F, z + bend(pos.getY() + 1, column + twig + 2));
			Vector3f bottom = new Vector3f(x + bend(pos.getY(), column + twig), 0.0F, z + bend(pos.getY(), column + twig + 2));
			// Seen from any side, two of three show their leaves.
			float turn = Mth.PI * (twig + 0.6F * BushyLeaves.part(column, 9)) / HANGING;
			emit(emitter, sprite, bare, top, bottom, new Vector3f(Mth.cos(turn), 0.0F, Mth.sin(turn)), column + twig, row, 1.0F, 1.0F);
		}
	}

	/** The same where one block ends and the next begins. */
	private static float bend(final int y, final int seed) {
		return BENDS * Mth.sin(0.9F * y + (seed & 7));
	}

	/** A leaf block of the crown: twigs that rise from its bough and fall over to the outside. */
	static void crown(final QuadEmitter emitter, final BlockPos pos, final Vector3f knot, final int open, final boolean bare) {
		TextureAtlasSprite sprite = sprite(bare);
		int hash = BushyLeaves.hash(pos);
		float outX = 0.0F;
		float outZ = 0.0F;
		for (Direction side : Direction.Plane.HORIZONTAL) {
			if ((open & 1 << side.ordinal()) != 0) {
				outX += side.getStepX();
				outZ += side.getStepZ();
			}
		}

		boolean sky = (open & 1 << Direction.UP.ordinal()) != 0;
		boolean edge = outX != 0.0F || outZ != 0.0F;
		float outside = (float) Mth.atan2(outZ, outX);
		for (int twig = 0; twig < ON_CROWN; twig++) {
			float around = Mth.TWO_PI * (twig + 0.7F * BushyLeaves.part(hash, twig * 4)) / ON_CROWN;
			// Most of them to where the air is.
			float angle = edge ? outside + 0.75F * (float) Math.IEEEremainder(around, Mth.TWO_PI) : around;
			float out = OVER * (0.8F + 0.6F * BushyLeaves.part(hash, 2 + twig * 5));
			Vector3f start = new Vector3f(knot.x + 0.25F * Mth.cos(around), (sky ? 0.95F : 0.7F) + 0.2F * BushyLeaves.part(hash, twig * 3), knot.z + 0.25F * Mth.sin(around));
			Vector3f over = new Vector3f(start).add(0.6F * out * Mth.cos(angle), -0.12F, 0.6F * out * Mth.sin(angle));
			Vector3f end = new Vector3f(start).add(out * Mth.cos(angle), -FALLS * (0.85F + 0.4F * BushyLeaves.part(hash, 7 + twig * 3)), out * Mth.sin(angle));
			Vector3f across = new Vector3f(-Mth.sin(angle), 0.0F, Mth.cos(angle)).rotateY(1.2F * BushyLeaves.part(hash, 11 + twig * 2));
			float light = 1.0F - (sky ? 0.0F : 0.12F);
			emit(emitter, sprite, bare, start, over, across, hash + twig, 0, light, light);
			emit(emitter, sprite, bare, over, end, across, hash + twig, TIP, light, light * 0.85F);
		}
	}

	private static void emit(final QuadEmitter emitter, final TextureAtlasSprite sprite, final boolean bare, final Vector3f top, final Vector3f bottom, final Vector3f across, final int seed, final int row, final float light, final float below) {
		float u = Math.floorMod(seed, KINDS) / (float) KINDS;
		// The leaves of a short piece are as long as those of a long one.
		float v = row / ROWS;
		float end = v + Math.min(1.0F, row == TIP ? 1.0F : top.distance(bottom)) / ROWS;
		for (int side = -1; side <= 1; side += 2) {
			float half = HALF * side;
			corner(emitter, 0, top, across, -half, sprite.getU(side < 0 ? u + 1.0F / KINDS : u), sprite.getV(v), light);
			corner(emitter, 1, bottom, across, -half, sprite.getU(side < 0 ? u + 1.0F / KINDS : u), sprite.getV(end), below);
			corner(emitter, 2, bottom, across, half, sprite.getU(side < 0 ? u : u + 1.0F / KINDS), sprite.getV(end), below);
			corner(emitter, 3, top, across, half, sprite.getU(side < 0 ? u : u + 1.0F / KINDS), sprite.getV(v), light);
			BushyLeaves.finish(emitter, bare ? -1 : 0);
			emitter.emit();
		}
	}

	private static void corner(final QuadEmitter emitter, final int corner, final Vector3f middle, final Vector3f across, final float away, final float u, final float v, final float light) {
		emitter.pos(corner, middle.x + across.x * away, middle.y + across.y * away, middle.z + across.z * away);
		emitter.uv(corner, u, v);
		emitter.color(corner, BushyLeaves.grey(light));
	}

	@Override
	public @Nullable Object createGeometryKey(final BlockAndTintGetter level, final BlockPos pos, final BlockState state, final RandomSource random) {
		return null;
	}
}
