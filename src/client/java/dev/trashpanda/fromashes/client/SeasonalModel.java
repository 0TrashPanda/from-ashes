package dev.trashpanda.fromashes.client;

import net.fabricmc.fabric.api.client.model.loading.v1.wrapper.WrapperBlockStateModel;
import net.fabricmc.fabric.api.client.renderer.v1.mesh.QuadEmitter;
import net.minecraft.client.renderer.block.BlockAndTintGetter;
import net.minecraft.client.renderer.block.dispatch.BlockStateModel;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.util.RandomSource;
import net.minecraft.world.level.block.state.BlockState;
import org.jspecify.annotations.Nullable;

import java.util.function.Predicate;

/** The model of a block that looks different at another time of the year. */
abstract class SeasonalModel extends WrapperBlockStateModel {
	SeasonalModel(final BlockStateModel usual) {
		super(usual);
	}

	/** What to show here today. */
	abstract BlockStateModel now(BlockState state, BlockPos pos);

	@Override
	public void emitQuads(final QuadEmitter emitter, final BlockAndTintGetter level, final BlockPos pos, final BlockState state, final RandomSource random, final Predicate<@Nullable Direction> cull) {
		this.now(state, pos).emitQuads(emitter, level, pos, state, random, cull);
	}

	@Override
	public @Nullable Object createGeometryKey(final BlockAndTintGetter level, final BlockPos pos, final BlockState state, final RandomSource random) {
		return this.now(state, pos).createGeometryKey(level, pos, state, random);
	}

	@Override
	public int materialFlags(final BlockAndTintGetter level, final BlockPos pos, final BlockState state, final RandomSource random) {
		return this.now(state, pos).materialFlags(level, pos, state, random);
	}

	@Override
	public boolean hasMaterialFlag(final BlockAndTintGetter level, final BlockPos pos, final BlockState state, final RandomSource random, final int flag) {
		return this.now(state, pos).hasMaterialFlag(level, pos, state, random, flag);
	}
}
