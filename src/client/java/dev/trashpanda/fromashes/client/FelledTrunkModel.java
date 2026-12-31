package dev.trashpanda.fromashes.client;

import dev.trashpanda.fromashes.core.Ashes;
import dev.trashpanda.fromashes.youngtrees.FelledTrunkBlock;
import dev.trashpanda.fromashes.youngtrees.Part;
import dev.trashpanda.fromashes.youngtrees.Trim;
import dev.trashpanda.fromashes.youngtrees.YoungTree;
import net.fabricmc.fabric.api.client.model.loading.v1.wrapper.WrapperBlockStateModel;
import net.fabricmc.fabric.api.client.renderer.v1.mesh.QuadEmitter;
import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.block.BlockAndTintGetter;
import net.minecraft.client.renderer.block.dispatch.BlockStateModel;
import net.minecraft.client.renderer.texture.TextureAtlasSprite;
import net.minecraft.client.resources.model.sprite.Material;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.util.Mth;
import net.minecraft.util.RandomSource;
import net.minecraft.world.level.block.state.BlockState;
import org.joml.Vector3f;
import org.jspecify.annotations.Nullable;

import java.util.ArrayList;
import java.util.List;
import java.util.function.Predicate;

/** A young tree on the ground: held up a little by its branches while it has them, then a bare trunk, then poles. */
final class FelledTrunkModel extends WrapperBlockStateModel {
	private static final int SIDES = 6;
	private static final float PIXEL = 1.0F / 16.0F;
	/** Where its broken foot begins. */
	private static final float BROKEN = 0.2F;
	private static final float HALF_CUT = 0.45F;

	private final BlockState wood;
	private final BlockState leaves;
	private final YoungTree kind;
	private final Part part;
	private final Trim trim;
	private final Direction facing;

	FelledTrunkModel(final BlockStateModel model, final BlockState trunk) {
		super(model);
		this.kind = trunk.getValue(FelledTrunkBlock.KIND);
		this.part = trunk.getValue(FelledTrunkBlock.PART);
		this.trim = trunk.getValue(FelledTrunkBlock.TRIM);
		this.facing = trunk.getValue(FelledTrunkBlock.FACING);
		this.wood = (this.trim.isPeeled() ? Limbs.stripped(this.kind.log()) : this.kind.log()).defaultBlockState();
		this.leaves = this.kind.leaves().defaultBlockState();
	}

	@Override
	public Material.Baked particleMaterial() {
		return Minecraft.getInstance().getModelManager().getBlockStateModelSet().get(this.wood).particleMaterial();
	}

	private static float radius(final Part part) {
		return (float) part.width() / 32.0F;
	}

	/** How far its branches keep it off the ground. */
	private static float lift(final BlockState trunk) {
		return trunk.getValue(FelledTrunkBlock.TRIM) != Trim.BRANCHES ? 0.0F : switch (trunk.getValue(FelledTrunkBlock.PART)) {
			case TOP -> 3.0F * PIXEL;
			case STEM -> 1.5F * PIXEL;
			default -> 0.0F;
		};
	}

	@Override
	public void emitQuads(final QuadEmitter emitter, final BlockAndTintGetter level, final BlockPos pos, final BlockState state, final RandomSource random, final Predicate<@Nullable Direction> cull) {
		int hash = BushyLeaves.hash(pos);
		Vector3f ahead = new Vector3f(this.facing.getStepX(), 0.0F, this.facing.getStepZ());
		boolean toFoot = FelledTrunkBlock.goesOn(level, pos, state, false);
		boolean toTop = FelledTrunkBlock.goesOn(level, pos, state, true);
		BlockState before = toFoot ? level.getBlockState(pos.relative(this.facing.getOpposite())) : state;
		BlockState after = toTop ? level.getBlockState(pos.relative(this.facing)) : state;
		boolean branches = this.trim == Trim.BRANCHES;
		boolean isTop = this.part == Part.TOP;
		boolean isFoot = this.part == Part.FOOT;
		float thick = radius(this.part);
		float thin = toTop ? radius(after.getValue(FelledTrunkBlock.PART)) : isTop ? branches ? Limbs.TIP : 0.7F * thick : 0.9F * thick;
		float start = isFoot ? BROKEN : 0.0F;
		// It lies on its lower side, so its middle is as high as it is thick.
		Vector3f from = new Vector3f(ahead).mul(start - 0.5F).add(0.5F, thick + (lift(before) + lift(state)) / 2.0F, 0.5F);
		Vector3f to = new Vector3f(ahead).mul(0.5F).add(0.5F, thin + (isTop && branches ? 4.0F * PIXEL : (lift(after) + lift(state)) / 2.0F), 0.5F);
		TextureAtlasSprite bark = this.particleMaterial().sprite();
		Vector3f along = new Vector3f(to).sub(from).normalize();
		Vector3f back = new Vector3f(along).negate();
		if (this.trim.isCut() && (toTop || toFoot)) {
			TornWood.notched(emitter, bark, from, to, thick, thin, HALF_CUT, toTop ? 0.86F : 0.14F, hash, SIDES);
			TornWood.chips(emitter, level, pos, hash, false);
		} else {
			Limbs.limb(emitter, bark, from, to, thick, thin, SIDES);
		}

		if (isFoot) {
			Vector3f broken = new Vector3f(back).mul(1.6F * PIXEL).add(from);
			Limbs.limb(emitter, BushyLeaves.sprite(Ashes.id("block/torn_wood")), broken, from, 0.55F * thick, thick, SIDES);
			TornWood.end(emitter, broken, back, 0.55F * thick, SIDES);
			TornWood.fringe(emitter, from, back, 0.97F * thick, 2.0F * PIXEL, -0.4F * PIXEL, hash, SIDES);
		} else if (!toFoot) {
			TornWood.end(emitter, from, back, thick, SIDES);
		}

		if (!toTop && !(isTop && branches)) {
			TornWood.end(emitter, to, along, thin, SIDES);
		}

		if (branches) {
			this.branches(emitter, pos, bark, from, to, hash);
		}
	}

	private void branches(final QuadEmitter emitter, final BlockPos pos, final TextureAtlasSprite bark, final Vector3f from, final Vector3f to, final int hash) {
		Vector3f ahead = new Vector3f(to).sub(from).normalize();
		if (!this.kind.hasTwigs()) {
			if (this.part == Part.TOP) {
				PalmFronds.lying(emitter, to, ahead, hash);
			}

			return;
		}

		String bare = LeafSeasons.bareWood(this.leaves, pos);
		Vector3f right = new Vector3f(-ahead.z, 0.0F, ahead.x).normalize();
		// The crown of most is widest at the top, and that of a spruce at the ground.
		boolean cone = this.kind.isGreenToTheGround();
		int count = switch (this.part) {
			case TOP -> 6;
			case STEM -> cone ? 6 : 5;
			default -> cone ? 6 : 3;
		};
		float size = switch (this.part) {
			case TOP -> cone ? 0.5F : 0.6F;
			case STEM -> cone ? 0.6F : 0.48F;
			default -> cone ? 0.6F : 0.26F;
		};
		List<Vector3f> tufts = new ArrayList<>();
		for (int i = 0; i < count; i++) {
			int own = BushyLeaves.hash(pos.offset(i * 5, -i, i * 3));
			Vector3f root = new Vector3f(from).lerp(to, (i + 0.5F + BushyLeaves.part(own, 0)) / count);
			// To the left, to the right and up in turn. Those below are broken or bent aside.
			float side = i % 3 == 2 ? BushyLeaves.part(own, 8) * 0.8F : (i % 3 == 0 ? 1.0F : -1.0F) * (0.85F + 0.3F * BushyLeaves.part(own, 8));
			float up = i % 3 == 2 ? 1.0F : 0.35F + 0.7F * BushyLeaves.part(own, 16);
			Vector3f way = new Vector3f(right).mul(side).add(new Vector3f(ahead).mul(0.55F)).add(0.0F, Math.max(0.12F, up), 0.0F).normalize();
			float length = size * (1.25F + 0.4F * BushyLeaves.part(own, 12));
			Vector3f tip = new Vector3f(way).mul(length).add(root);
			Limbs.limb(emitter, bark, root, tip, 0.036F, 0.014F, 3);
			if (bare != null) {
				BushyLeaves.twig(emitter, new Vector3f(root).lerp(tip, 0.25F), new Vector3f(way).mul(0.55F * length).add(tip), bare, own);
			} else {
				tufts.add(new Vector3f(tip).add(0.0F, 0.1F, 0.0F));
			}
		}

		if (this.part == Part.TOP) {
			Vector3f tip = new Vector3f(ahead).mul(0.45F).add(to).add(0.0F, 0.12F, 0.0F);
			Limbs.limb(emitter, bark, to, tip, Limbs.TIP, 0.012F, 3);
			if (bare != null) {
				BushyLeaves.twig(emitter, to, new Vector3f(ahead).mul(0.5F).add(tip), bare, hash);
			} else {
				tufts.add(tip);
			}
		}

		BushyLeaves.sprigs(emitter, pos, this.leaves, tufts, size);
	}

	/** Depends on what lies beside it. */
	@Override
	public @Nullable Object createGeometryKey(final BlockAndTintGetter level, final BlockPos pos, final BlockState state, final RandomSource random) {
		return null;
	}
}
