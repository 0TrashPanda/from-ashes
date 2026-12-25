package dev.trashpanda.fromashes.hides;

import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.util.RandomSource;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.BlockGetter;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.LevelReader;
import net.minecraft.world.level.ScheduledTickAccess;
import net.minecraft.world.level.block.BaseEntityBlock;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.HorizontalDirectionalBlock;
import net.minecraft.world.level.block.Mirror;
import net.minecraft.world.level.block.Rotation;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.entity.BlockEntityTicker;
import net.minecraft.world.level.block.entity.BlockEntityType;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.StateDefinition;
import net.minecraft.world.level.block.state.properties.BlockStateProperties;
import net.minecraft.world.level.block.state.properties.BooleanProperty;
import net.minecraft.world.level.block.state.properties.DoubleBlockHalf;
import net.minecraft.world.level.block.state.properties.EnumProperty;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.shapes.CollisionContext;
import net.minecraft.world.phys.shapes.VoxelShape;
import org.jspecify.annotations.Nullable;

/**
 * Four poles lashed together, two blocks wide and two high, for the hide of a large animal. Every block is a quarter
 * with one corner of the frame, and knows how far its own piece of the hide is.
 */
public final class LargeFrameBlock extends BaseEntityBlock {
	/** Where the flesh side is. */
	public static final EnumProperty<Direction> FACING = HorizontalDirectionalBlock.FACING;
	public static final EnumProperty<DoubleBlockHalf> HALF = BlockStateProperties.DOUBLE_BLOCK_HALF;
	/** For who looks at the flesh side. */
	public static final BooleanProperty RIGHT = BooleanProperty.create("right");
	/** Whether there is cord around its corner. Without all four the frame gives way. */
	public static final BooleanProperty LASHED = BooleanProperty.create("lashed");
	public static final EnumProperty<HideStage> STAGE = FrameBlock.STAGE;
	/** Changes several quarters before any of them looks at the others. */
	private static final int QUIETLY = Block.UPDATE_CLIENTS | Block.UPDATE_KNOWN_SHAPE;

	public LargeFrameBlock(final Properties properties) {
		super(properties);
		this.registerDefaultState(this.stateDefinition.any().setValue(FACING, Direction.NORTH).setValue(HALF, DoubleBlockHalf.LOWER)
			.setValue(RIGHT, false).setValue(LASHED, false).setValue(STAGE, HideStage.EMPTY));
	}

	/** Puts up all four quarters without any cord, in place of what is there. */
	static void put(final Level level, final BlockPos lowerLeft, final Direction facing) {
		for (int quarter = 0; quarter < Quarters.COUNT; quarter++) {
			level.setBlock(at(lowerLeft, facing, quarter), Hides.LARGE_FRAME.defaultBlockState().setValue(FACING, facing).setValue(RIGHT, Quarters.isRight(quarter))
				.setValue(HALF, Quarters.isUpper(quarter) ? DoubleBlockHalf.UPPER : DoubleBlockHalf.LOWER), QUIETLY);
		}
	}

	static BlockPos at(final BlockPos lowerLeft, final Direction facing, final int quarter) {
		return lowerLeft.relative(facing.getCounterClockWise(), Quarters.isRight(quarter) ? 1 : 0).above(Quarters.isUpper(quarter) ? 1 : 0);
	}

	static int quarter(final BlockState state) {
		return Quarters.of(state.getValue(RIGHT), state.getValue(HALF) == DoubleBlockHalf.UPPER);
	}

	private static BlockPos lowerLeft(final BlockPos pos, final BlockState state) {
		return pos.relative(state.getValue(FACING).getClockWise(), state.getValue(RIGHT) ? 1 : 0).below(state.getValue(HALF) == DoubleBlockHalf.UPPER ? 1 : 0);
	}

	/** Whether that quarter of the same frame is there. */
	static boolean isPart(final BlockState there, final BlockState state, final int quarter) {
		return there.is(state.getBlock()) && there.getValue(FACING) == state.getValue(FACING) && quarter(there) == quarter;
	}

	@Override
	protected BlockState updateShape(final BlockState state, final LevelReader level, final ScheduledTickAccess ticks, final BlockPos pos, final Direction direction,
		final BlockPos neighbourPos, final BlockState neighbour, final RandomSource random) {
		int quarter = quarter(state);
		Direction across = state.getValue(RIGHT) ? state.getValue(FACING).getClockWise() : state.getValue(FACING).getCounterClockWise();
		Direction along = state.getValue(HALF) == DoubleBlockHalf.UPPER ? Direction.DOWN : Direction.UP;
		boolean broken = direction == across && !isPart(neighbour, state, quarter ^ 1) || direction == along && !isPart(neighbour, state, quarter ^ 2);
		return broken ? Blocks.AIR.defaultBlockState() : super.updateShape(state, level, ticks, pos, direction, neighbourPos, neighbour, random);
	}

	/** In creative mode the poles do not drop, so the other quarters have to go before they notice. */
	@Override
	public BlockState playerWillDestroy(final Level level, final BlockPos pos, final BlockState state, final Player player) {
		if (!level.isClientSide() && player.preventsBlockDrops()) {
			BlockPos lowerLeft = lowerLeft(pos, state);
			for (int quarter = 0; quarter < Quarters.COUNT; quarter++) {
				BlockPos other = at(lowerLeft, state.getValue(FACING), quarter);
				if (!other.equals(pos) && isPart(level.getBlockState(other), state, quarter)) {
					level.setBlock(other, Blocks.AIR.defaultBlockState(), QUIETLY | Block.UPDATE_SUPPRESS_DROPS);
				}
			}
		}

		return super.playerWillDestroy(level, pos, state, player);
	}

	@Override
	protected InteractionResult useItemOn(final ItemStack held, final BlockState state, final Level level, final BlockPos pos, final Player player, final InteractionHand hand, final BlockHitResult hit) {
		if (hand != InteractionHand.MAIN_HAND) {
			return InteractionResult.PASS;
		}

		if (level instanceof ServerLevel server) {
			return level.getBlockEntity(lowerLeft(pos, state)) instanceof LargeHideBlockEntity hide && hide.use(server, player, held, quarter(state))
				? InteractionResult.SUCCESS : InteractionResult.PASS;
		}

		return state.getValue(STAGE) == HideStage.EMPTY && !Hides.belongsInLargeFrame(held) ? InteractionResult.PASS : InteractionResult.SUCCESS;
	}

	/** The lower left quarter keeps count for all of them. */
	@Override
	public @Nullable BlockEntity newBlockEntity(final BlockPos pos, final BlockState state) {
		return quarter(state) == 0 ? new LargeHideBlockEntity(pos, state) : null;
	}

	@Override
	public <T extends BlockEntity> @Nullable BlockEntityTicker<T> getTicker(final Level level, final BlockState state, final BlockEntityType<T> type) {
		return level.isClientSide() || quarter(state) != 0 || state.getValue(STAGE).dried() == null ? null
			: createTickerHelper(type, Hides.LARGE_BLOCK_ENTITY, LargeHideBlockEntity::tick);
	}

	@Override
	protected VoxelShape getShape(final BlockState state, final BlockGetter level, final BlockPos pos, final CollisionContext context) {
		return FrameBlock.shape(state.getValue(FACING));
	}

	@Override
	protected BlockState rotate(final BlockState state, final Rotation rotation) {
		return state.setValue(FACING, rotation.rotate(state.getValue(FACING)));
	}

	/** In a mirror, left is right. */
	@Override
	protected BlockState mirror(final BlockState state, final Mirror mirror) {
		return mirror == Mirror.NONE ? state : state.rotate(mirror.getRotation(state.getValue(FACING))).cycle(RIGHT);
	}

	@Override
	protected void createBlockStateDefinition(final StateDefinition.Builder<Block, BlockState> builder) {
		builder.add(FACING, HALF, RIGHT, LASHED, STAGE);
	}
}
