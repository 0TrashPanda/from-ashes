package dev.trashpanda.fromashes.client;

import com.mojang.math.Axis;
import dev.trashpanda.fromashes.regrowth.StumpBlock;
import dev.trashpanda.fromashes.trunks.Quarter;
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

/** A round stump, cut a little askew, in the bark and with the rings of its tree. No two are the same. */
final class StumpModel extends WrapperBlockStateModel {
	private static final int CORNERS = 8;
	private static final int RODS = 8;
	private static final float GREAT_HEIGHT = 0.32F;

	private final BlockState log;
	private final BlockState leaves;
	private final StumpBlock.Size size;
	private final int shoots;

	StumpModel(final BlockStateModel model, final BlockState stump) {
		super(model);
		YoungTree kind = stump.getValue(StumpBlock.KIND);
		this.log = kind.log().defaultBlockState();
		this.leaves = kind.leaves().defaultBlockState();
		this.size = stump.getValue(StumpBlock.SIZE);
		this.shoots = stump.getValue(StumpBlock.SHOOTS);
	}

	@Override
	public Material.Baked particleMaterial() {
		return Minecraft.getInstance().getModelManager().getBlockStateModelSet().get(this.log).particleMaterial();
	}

	@Override
	public void emitQuads(final QuadEmitter emitter, final BlockAndTintGetter level, final BlockPos pos, final BlockState state, final RandomSource random, final Predicate<@Nullable Direction> cull) {
		int hash = BushyLeaves.hash(pos);
		TextureAtlasSprite bark = this.particleMaterial().sprite();
		TextureAtlasSprite rings = Limbs.rings(this.log);
		float wide = this.size.radius();
		if (this.size.quarter() != Quarter.WHOLE) {
			// The four fit together, so they are cut straight.
			Limbs.quarter(emitter, bark, this.size.quarter(), wide * 1.15F, wide * 1.05F, GREAT_HEIGHT, rings, null);
			if (this.shoots > 0) {
				this.shoots(emitter, pos, hash, GREAT_HEIGHT, 0.4F, bark);
			}

			return;
		}

		float high = 0.3F + 0.16F * BushyLeaves.part(hash, 0);
		float slantX = 0.22F * BushyLeaves.part(hash, 8);
		float slantZ = 0.22F * BushyLeaves.part(hash, 16);
		Vector3f[] foot = new Vector3f[CORNERS];
		Vector3f[] edge = new Vector3f[CORNERS];
		for (int i = 0; i < CORNERS; i++) {
			float turn = Mth.TWO_PI * (i + 0.5F) / CORNERS;
			float bulge = 1.0F + 0.22F * BushyLeaves.part(hash * 31 + i * 40_503, 5);
			// Roots spread out at the ground.
			float root = wide * bulge * ((i + hash & 1) == 0 ? 1.3F : 1.08F);
			foot[i] = new Vector3f(0.5F + Mth.sin(turn) * root, 0.0F, 0.5F + Mth.cos(turn) * root);
			float x = Mth.sin(turn) * wide * bulge * 0.95F;
			float z = Mth.cos(turn) * wide * bulge * 0.95F;
			edge[i] = new Vector3f(0.5F + x, high + x * slantX + z * slantZ, 0.5F + z);
		}

		for (int i = 0; i < CORNERS; i++) {
			int next = (i + 1) % CORNERS;
			int light = BushyLeaves.grey(0.72F + 0.12F * Mth.cos(Mth.TWO_PI * (i + 1) / CORNERS * 2.0F));
			float across = Math.min(0.75F, foot[i].distance(foot[next]));
			float left = Limbs.barkFrom(i, across);
			corner(emitter, 0, edge[i], bark, left, 1.0F - high, light);
			corner(emitter, 1, foot[i], bark, left, 1.0F, light);
			corner(emitter, 2, foot[next], bark, left + across, 1.0F, light);
			corner(emitter, 3, edge[next], bark, left + across, 1.0F - high, light);
			BushyLeaves.finish(emitter, -1);
			emitter.emit();
		}

		for (int[] quad : new int[][]{{0, 1, 2, 3}, {0, 3, 4, 7}, {4, 5, 6, 7}}) {
			for (int i = 0; i < 4; i++) {
				Vector3f at = edge[quad[i]];
				// All the rings, however thin it is.
				float across = 0.42F / wide;
				corner(emitter, i, at, rings, 0.5F + (at.x - 0.5F) * across, 0.5F + (at.z - 0.5F) * across, BushyLeaves.grey(1.0F));
			}

			BushyLeaves.finish(emitter, -1);
			emitter.emit();
		}

		if (this.shoots > 0) {
			this.shoots(emitter, pos, hash, high, wide, bark);
		}
	}

	private void shoots(final QuadEmitter emitter, final BlockPos pos, final int hash, final float high, final float wide, final TextureAtlasSprite bark) {
		List<Vector3f> green = new ArrayList<>();
		for (int i = 0; i < RODS; i++) {
			int own = BushyLeaves.hash(pos.offset(i * 7, i, -i * 3));
			float turn = Mth.TWO_PI * (i + 0.8F * BushyLeaves.part(own, 0)) / RODS;
			float out = wide * (0.75F + 0.3F * BushyLeaves.part(own, 8));
			float tall = (this.shoots == 1 ? 0.35F : 1.05F) * (1.0F + 0.5F * BushyLeaves.part(own, 16));
			Vector3f root = new Vector3f(0.5F + Mth.sin(turn) * out, high * 0.6F, 0.5F + Mth.cos(turn) * out);
			Vector3f tip = new Vector3f(root).add(Mth.sin(turn) * 0.2F * tall, high * 0.4F + tall, Mth.cos(turn) * 0.2F * tall);
			for (int side = 0; side < 4; side++) {
				Vector3f across = Axis.YP.rotationDegrees(45.0F + 90.0F * side).transform(new Vector3f(0.028F, 0.0F, 0.0F));
				int light = BushyLeaves.grey(side % 2 == 0 ? 1.0F : 0.85F);
				corner(emitter, 0, new Vector3f(tip).sub(across.x * 0.5F, 0.0F, across.z * 0.5F), bark, 0.4F, 0.0F, light);
				corner(emitter, 1, new Vector3f(root).sub(across), bark, 0.4F, 1.0F, light);
				corner(emitter, 2, new Vector3f(root).add(across), bark, 0.5F, 1.0F, light);
				corner(emitter, 3, new Vector3f(tip).add(across.x * 0.5F, 0.0F, across.z * 0.5F), bark, 0.5F, 0.0F, light);
				BushyLeaves.finish(emitter, -1);
				emitter.emit();
			}

			if (i % 2 == 0 || this.shoots == 2) {
				green.add(new Vector3f(root).lerp(tip, 0.8F));
			}
		}

		BushyLeaves.sprigs(emitter, pos, this.leaves, green, this.shoots == 1 ? 0.2F : 0.3F);
	}

	private static void corner(final QuadEmitter emitter, final int corner, final Vector3f at, final TextureAtlasSprite sprite, final float u, final float v, final int color) {
		emitter.pos(corner, at.x, at.y, at.z);
		emitter.uv(corner, sprite.getU(Math.clamp(u, 0.0F, 1.0F)), sprite.getV(Math.clamp(v, 0.0F, 1.0F)));
		emitter.color(corner, color);
	}

	@Override
	public @Nullable Object createGeometryKey(final BlockAndTintGetter level, final BlockPos pos, final BlockState state, final RandomSource random) {
		return null;
	}
}
