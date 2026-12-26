package dev.trashpanda.fromashes.client;

import net.fabricmc.fabric.api.client.model.loading.v1.wrapper.WrapperBlockStateModel;
import net.fabricmc.fabric.api.client.renderer.v1.mesh.QuadEmitter;
import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.block.BlockAndTintGetter;
import net.minecraft.client.renderer.block.dispatch.BlockStateModel;
import net.minecraft.client.renderer.texture.TextureAtlasSprite;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.util.RandomSource;
import net.minecraft.world.level.block.BeehiveBlock;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.BlockState;
import org.joml.Vector3f;
import org.jspecify.annotations.Nullable;

import java.util.function.Predicate;

/** A wild nest: it hangs from the tree like a pear, with one small hole. With honey in it there are drops below. */
final class NestModel extends WrapperBlockStateModel {
	private static final int SIDES = 8;
	/** How high, and how wide there, from the top down. */
	private static final float[][] RINGS = {{1.0F, 0.12F}, {0.9F, 0.27F}, {0.72F, 0.38F}, {0.45F, 0.41F}, {0.22F, 0.33F}, {0.08F, 0.18F}, {0.03F, 0.02F}};
	private static final float HOLE = 0.3F;

	private final BlockState nest;

	NestModel(final BlockStateModel model, final BlockState nest) {
		super(model);
		this.nest = nest;
	}

	@Override
	public void emitQuads(final QuadEmitter emitter, final BlockAndTintGetter level, final BlockPos pos, final BlockState state, final RandomSource random, final Predicate<@Nullable Direction> cull) {
		TextureAtlasSprite paper = this.particleMaterial().sprite();
		for (int i = 1; i < RINGS.length; i++) {
			Limbs.limb(emitter, paper, middle(RINGS[i][0]), middle(RINGS[i - 1][0]), RINGS[i][1], RINGS[i - 1][1], SIDES);
		}

		Direction front = this.nest.getValue(BeehiveBlock.FACING);
		TextureAtlasSprite dark = sprite(Blocks.COAL_BLOCK.defaultBlockState());
		Limbs.limb(emitter, dark, before(front, 0.38F), before(front, 0.4F), 0.08F, 0.0F, 6);
		if (this.nest.getValue(BeehiveBlock.HONEY_LEVEL) == BeehiveBlock.MAX_HONEY_LEVELS) {
			TextureAtlasSprite honey = sprite(Blocks.HONEYCOMB_BLOCK.defaultBlockState());
			Limbs.limb(emitter, honey, new Vector3f(0.5F, -0.12F, 0.5F), new Vector3f(0.5F, 0.06F, 0.5F), 0.015F, 0.05F, 5);
			Limbs.limb(emitter, honey, new Vector3f(0.5F + 0.42F * front.getStepX(), 0.1F, 0.5F + 0.42F * front.getStepZ()), new Vector3f(0.5F + 0.4F * front.getStepX(), HOLE - 0.05F, 0.5F + 0.4F * front.getStepZ()), 0.015F, 0.05F, 5);
		}
	}

	private static Vector3f before(final Direction front, final float far) {
		return new Vector3f(0.5F + far * front.getStepX(), HOLE, 0.5F + far * front.getStepZ());
	}

	private static Vector3f middle(final float high) {
		return new Vector3f(0.5F, high, 0.5F);
	}

	private static TextureAtlasSprite sprite(final BlockState state) {
		return Minecraft.getInstance().getModelManager().getBlockStateModelSet().get(state).particleMaterial().sprite();
	}
}
