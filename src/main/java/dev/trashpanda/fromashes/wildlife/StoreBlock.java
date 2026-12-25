package dev.trashpanda.fromashes.wildlife;

import dev.trashpanda.fromashes.climate.Season;
import dev.trashpanda.fromashes.climate.Seasons;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.util.RandomSource;
import net.minecraft.world.level.BlockGetter;
import net.minecraft.world.level.LevelReader;
import net.minecraft.world.level.ScheduledTickAccess;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.shapes.CollisionContext;
import net.minecraft.world.phys.shapes.VoxelShape;

/** Freshly scratched earth, where a squirrel hid something for the winter. By summer it has eaten or forgotten it. */
public final class StoreBlock extends Block {
	private static final VoxelShape SHAPE = Block.box(3, 0, 3, 13, 2, 13);
	private static final int FORGETS = 6;

	public StoreBlock(final Properties properties) {
		super(properties);
	}

	@Override
	protected void randomTick(final BlockState state, final ServerLevel level, final BlockPos pos, final RandomSource random) {
		Season season = Seasons.now(level).season();
		if ((season == Season.SPRING || season == Season.SUMMER) && random.nextInt(FORGETS) == 0) {
			level.removeBlock(pos, false);
		}
	}

	@Override
	protected VoxelShape getShape(final BlockState state, final BlockGetter level, final BlockPos pos, final CollisionContext context) {
		return SHAPE;
	}

	@Override
	protected BlockState updateShape(final BlockState state, final LevelReader level, final ScheduledTickAccess ticks, final BlockPos pos, final Direction direction,
		final BlockPos neighbourPos, final BlockState neighbour, final RandomSource random) {
		return state.canSurvive(level, pos) ? super.updateShape(state, level, ticks, pos, direction, neighbourPos, neighbour, random) : Blocks.AIR.defaultBlockState();
	}

	@Override
	protected boolean canSurvive(final BlockState state, final LevelReader level, final BlockPos pos) {
		return level.getBlockState(pos.below()).isFaceSturdy(level, pos.below(), Direction.UP);
	}
}
