package dev.trashpanda.fromashes.youngtrees;

import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.world.item.context.BlockPlaceContext;
import net.minecraft.world.level.BlockGetter;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.StateDefinition;
import net.minecraft.world.level.block.state.properties.BlockStateProperties;
import net.minecraft.world.level.block.state.properties.BooleanProperty;
import net.minecraft.world.level.block.state.properties.EnumProperty;
import net.minecraft.world.phys.shapes.CollisionContext;
import net.minecraft.world.phys.shapes.Shapes;
import net.minecraft.world.phys.shapes.VoxelShape;

/** One pole is a post, a rail or a rafter. A second one next to it closes the gap: that is a wall or a roof. */
public final class PoleBlock extends Block {
	public static final EnumProperty<Direction.Axis> AXIS = BlockStateProperties.AXIS;
	public static final BooleanProperty TWO = BooleanProperty.create("two");
	/** Whether standing poles are next to each other from west to east, rather than from north to south. */
	public static final BooleanProperty EAST = BlockStateProperties.EAST;

	private static final VoxelShape POST = Block.column(8.0, 0.0, 16.0);
	private static final VoxelShape WALL_EAST = Block.column(16.0, 8.0, 0.0, 16.0);
	private static final VoxelShape WALL_SOUTH = Block.column(8.0, 16.0, 0.0, 16.0);
	private static final VoxelShape BEAM_EAST = Shapes.box(0.0, 0.0, 0.25, 1.0, 0.5, 0.75);
	private static final VoxelShape BEAM_SOUTH = Shapes.box(0.25, 0.0, 0.0, 0.75, 0.5, 1.0);
	private static final VoxelShape ROOF = Shapes.box(0.0, 0.0, 0.0, 1.0, 0.5, 1.0);

	PoleBlock(final Properties properties) {
		super(properties);
		this.registerDefaultState(this.defaultBlockState().setValue(AXIS, Direction.Axis.Y).setValue(TWO, false).setValue(EAST, true));
	}

	@Override
	public BlockState getStateForPlacement(final BlockPlaceContext context) {
		BlockState there = context.getLevel().getBlockState(context.getClickedPos());
		if (there.is(this)) {
			return there.setValue(TWO, true);
		}

		return this.defaultBlockState().setValue(AXIS, context.getClickedFace().getAxis()).setValue(EAST, context.getHorizontalDirection().getAxis() == Direction.Axis.Z);
	}

	/** Used on the side of a pole, another joins it. On its end, or while sneaking, it goes on from there. */
	@Override
	protected boolean canBeReplaced(final BlockState state, final BlockPlaceContext context) {
		boolean joins = !state.getValue(TWO) && !context.isSecondaryUseActive() && context.getItemInHand().is(this.asItem());
		return joins && context.replacingClickedOnBlock() && context.getClickedFace().getAxis() != state.getValue(AXIS) || super.canBeReplaced(state, context);
	}

	@Override
	protected VoxelShape getShape(final BlockState state, final BlockGetter level, final BlockPos pos, final CollisionContext context) {
		boolean two = state.getValue(TWO);
		return switch (state.getValue(AXIS)) {
			case X -> two ? ROOF : BEAM_EAST;
			case Z -> two ? ROOF : BEAM_SOUTH;
			case Y -> !two ? POST : state.getValue(EAST) ? WALL_EAST : WALL_SOUTH;
		};
	}

	@Override
	protected void createBlockStateDefinition(final StateDefinition.Builder<Block, BlockState> builder) {
		builder.add(AXIS, TWO, EAST);
	}
}
