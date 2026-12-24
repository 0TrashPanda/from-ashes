package dev.trashpanda.fromashes.geology;

import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.util.RandomSource;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.SnowyBlock;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.StateDefinition;
import net.minecraft.world.level.block.state.properties.BooleanProperty;
import net.minecraft.world.level.lighting.LightEngine;

/**
 * Soil with rust or a green crust in it. In a meadow the grass grows over most of it, and you see the crust where the grass is thin. Dug up or in
 * the dark it is bare, and like the other soils it does not grow over again.
 */
public class StainedSoilBlock extends SnowyBlock {
	public static final BooleanProperty GRASSY = BooleanProperty.create("grassy");

	public StainedSoilBlock(final Properties properties) {
		super(properties);
		this.registerDefaultState(this.defaultBlockState().setValue(GRASSY, false));
	}

	@Override
	protected void createBlockStateDefinition(final StateDefinition.Builder<Block, BlockState> builder) {
		super.createBlockStateDefinition(builder);
		builder.add(GRASSY);
	}

	@Override
	protected boolean isRandomlyTicking(final BlockState state) {
		return state.getValue(GRASSY);
	}

	/** Dies under the same things as vanilla's grass. */
	@Override
	protected void randomTick(final BlockState state, final ServerLevel level, final BlockPos pos, final RandomSource random) {
		BlockState above = level.getBlockState(pos.above());
		if (!state.getValue(SNOWY) && (above.getFluidState().isFull() || LightEngine.getLightDampeningInto(state, above, Direction.UP, above.getLightDampening()) >= 15)) {
			level.setBlockAndUpdate(pos, state.setValue(GRASSY, false));
		}
	}
}
