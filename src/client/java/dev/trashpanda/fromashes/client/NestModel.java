package dev.trashpanda.fromashes.client;

import dev.trashpanda.fromashes.core.Ashes;
import net.fabricmc.fabric.api.client.model.loading.v1.wrapper.WrapperBlockStateModel;
import net.fabricmc.fabric.api.client.renderer.v1.mesh.QuadEmitter;
import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.block.BlockAndTintGetter;
import net.minecraft.client.renderer.block.dispatch.BlockStateModel;
import net.minecraft.client.renderer.texture.TextureAtlasSprite;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.util.Mth;
import net.minecraft.util.RandomSource;
import net.minecraft.world.level.block.BeehiveBlock;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.BlockState;
import org.joml.Vector3f;
import org.jspecify.annotations.Nullable;

import java.util.function.Predicate;

/** A wild nest: lumpy shells, each hanging a little over the next, with one small hole. No two are the same. Honey drips out when it is full. */
final class NestModel extends WrapperBlockStateModel {
	private static final int SIDES = 9;
	/** The shells from the top down: how high each begins and ends, and how wide it is there. */
	private static final float[][] SHELLS = {
		{1.02F, 0.80F, 0.06F, 0.22F}, {0.86F, 0.62F, 0.17F, 0.32F}, {0.69F, 0.43F, 0.27F, 0.36F}, {0.50F, 0.25F, 0.31F, 0.33F}, {0.32F, 0.10F, 0.28F, 0.23F}, {0.16F, 0.0F, 0.19F, 0.07F}
	};
	private static final int HOLE_IN = 3;
	private static final float HOLE = 0.33F;

	private final BlockState nest;

	NestModel(final BlockStateModel model, final BlockState nest) {
		super(model);
		this.nest = nest;
	}

	@Override
	public void emitQuads(final QuadEmitter emitter, final BlockAndTintGetter level, final BlockPos pos, final BlockState state, final RandomSource random, final Predicate<@Nullable Direction> cull) {
		TextureAtlasSprite paper = BushyLeaves.sprite(Ashes.id("block/nest_paper"));
		int hash = BushyLeaves.hash(pos);
		for (int shell = 0; shell < SHELLS.length; shell++) {
			float[] is = SHELLS[shell];
			ring(emitter, paper, hash, shell, is[0], is[1], is[2], is[3], 0.62F + 0.38F * (1.0F - (float) shell / SHELLS.length));
		}

		Direction front = this.nest.getValue(BeehiveBlock.FACING);
		TextureAtlasSprite dark = sprite(Blocks.COAL_BLOCK.defaultBlockState());
		float out = SHELLS[HOLE_IN][3] + 0.04F;
		Limbs.limb(emitter, dark, before(front, out - 0.015F, HOLE), before(front, out, HOLE), 0.07F, 0.0F, 7);
		// A lip around it.
		Limbs.limb(emitter, paper, before(front, out - 0.12F, HOLE), before(front, out + 0.02F, HOLE), 0.12F, 0.075F, 7);
		if (this.nest.getValue(BeehiveBlock.HONEY_LEVEL) == BeehiveBlock.MAX_HONEY_LEVELS) {
			TextureAtlasSprite honey = sprite(Blocks.HONEYCOMB_BLOCK.defaultBlockState());
			Limbs.limb(emitter, honey, before(front, out - 0.06F, 0.1F), before(front, out + 0.01F, HOLE - 0.05F), 0.012F, 0.045F, 5);
			Limbs.limb(emitter, honey, new Vector3f(0.5F, -0.1F, 0.5F), new Vector3f(0.5F, 0.04F, 0.5F), 0.012F, 0.045F, 5);
		}
	}

	/** One shell, open below. Its lower edge is not straight and it is not quite round. */
	private static void ring(final QuadEmitter emitter, final TextureAtlasSprite sprite, final int hash, final int shell, final float top, final float low, final float narrow, final float wide, final float light) {
		Vector3f[] above = new Vector3f[SIDES];
		Vector3f[] below = new Vector3f[SIDES];
		for (int i = 0; i < SIDES; i++) {
			float turn = Mth.TWO_PI * (i + 0.37F * shell) / SIDES;
			float lump = 1.0F + 0.16F * BushyLeaves.part(hash * 31 + i * 7919, 6) + 0.12F * BushyLeaves.part(hash + (i + shell * SIDES) * 40_503, 5);
			float edge = low + 0.07F * BushyLeaves.part(hash * 17 + (i * 5 + shell) * 104_729, 7);
			above[i] = new Vector3f(0.5F + Mth.sin(turn) * narrow * lump, top, 0.5F + Mth.cos(turn) * narrow * lump);
			below[i] = new Vector3f(0.5F + Mth.sin(turn) * wide * lump, edge, 0.5F + Mth.cos(turn) * wide * lump);
		}

		for (int i = 0; i < SIDES; i++) {
			int next = (i + 1) % SIDES;
			float turn = Mth.TWO_PI * (i + 0.5F + 0.37F * shell) / SIDES;
			float shade = light * (0.84F + 0.12F * Math.abs(Mth.cos(turn)));
			float u = (i * 2 + shell) % 8 / 8.0F;
			float v = shell * 0.19F % 0.75F;
			Vector3f[] corners = {above[i], below[i], below[next], above[next]};
			for (int corner = 0; corner < 4; corner++) {
				Vector3f at = corners[corner];
				boolean down = corner == 1 || corner == 2;
				emitter.pos(corner, at.x, at.y, at.z);
				emitter.uv(corner, sprite.getU(u + (corner > 1 ? 0.125F : 0.0F)), sprite.getV(v + (down ? 0.25F : 0.0F)));
				emitter.color(corner, BushyLeaves.grey(down ? shade : shade * 0.88F));
			}

			BushyLeaves.finish(emitter, -1);
			emitter.emit();
		}
	}

	private static Vector3f before(final Direction front, final float far, final float high) {
		return new Vector3f(0.5F + far * front.getStepX(), high, 0.5F + far * front.getStepZ());
	}

	private static TextureAtlasSprite sprite(final BlockState state) {
		return Minecraft.getInstance().getModelManager().getBlockStateModelSet().get(state).particleMaterial().sprite();
	}
}
