package dev.trashpanda.fromashes.hides;

import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.util.RandomSource;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.context.BlockPlaceContext;
import net.minecraft.world.level.BlockGetter;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.LevelReader;
import net.minecraft.world.level.ScheduledTickAccess;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.HorizontalDirectionalBlock;
import net.minecraft.world.level.block.Mirror;
import net.minecraft.world.level.block.Rotation;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.StateDefinition;
import net.minecraft.world.level.block.state.properties.BlockStateProperties;
import net.minecraft.world.level.block.state.properties.BooleanProperty;
import net.minecraft.world.level.block.state.properties.DoubleBlockHalf;
import net.minecraft.world.level.block.state.properties.EnumProperty;
import net.minecraft.world.level.pathfinder.PathComputationType;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.shapes.CollisionContext;
import net.minecraft.world.phys.shapes.Shapes;
import net.minecraft.world.phys.shapes.VoxelShape;
import org.jspecify.annotations.Nullable;

import java.util.Map;

/**
 * Half of a large hide, hung from a beam or a ceiling: the door of a hut, or side by side the wall of a tent. You walk
 * through it, wind and animals do not. Use draws it aside.
 */
public final class HangingBlock extends Block {
	/** Where the hair is, or the good side of the leather. */
	public static final EnumProperty<Direction> FACING = HorizontalDirectionalBlock.FACING;
	public static final EnumProperty<DoubleBlockHalf> HALF = BlockStateProperties.DOUBLE_BLOCK_HALF;
	public static final BooleanProperty OPEN = BlockStateProperties.OPEN;
	private static final Map<Direction, VoxelShape> CLOSED = Shapes.rotateHorizontal(Block.box(0.0, 0.0, 7.0, 16.0, 16.0, 9.0));
	private static final Map<Direction, VoxelShape> ASIDE = Shapes.rotateHorizontal(Block.box(12.0, 0.0, 6.0, 16.0, 16.0, 10.0));

	public HangingBlock(final Properties properties) {
		super(properties);
		this.registerDefaultState(this.stateDefinition.any().setValue(FACING, Direction.NORTH).setValue(HALF, DoubleBlockHalf.UPPER).setValue(OPEN, false));
	}

	/** You can point at the beam, or at the floor below it. */
	@Override
	public @Nullable BlockState getStateForPlacement(final BlockPlaceContext context) {
		Level level = context.getLevel();
		BlockPos pos = context.getClickedPos();
		BlockState state = this.defaultBlockState().setValue(FACING, context.getHorizontalDirection().getOpposite());
		if (hangs(level, pos)) {
			return isFree(level, pos.below(), context) ? state : null;
		}

		return hangs(level, pos.above()) && isFree(level, pos.above(), context) ? state.setValue(HALF, DoubleBlockHalf.LOWER) : null;
	}

	private static boolean isFree(final Level level, final BlockPos pos, final BlockPlaceContext context) {
		return level.isInsideBuildHeight(pos.getY()) && level.getBlockState(pos).canBeReplaced(context);
	}

	private static boolean hangs(final LevelReader level, final BlockPos top) {
		return canSupportCenter(level, top.above(), Direction.DOWN);
	}

	@Override
	public void setPlacedBy(final Level level, final BlockPos pos, final BlockState state, final @Nullable LivingEntity by, final ItemStack stack) {
		level.setBlock(other(pos, state), state.cycle(HALF), Block.UPDATE_ALL);
	}

	private static BlockPos other(final BlockPos pos, final BlockState state) {
		return state.getValue(HALF) == DoubleBlockHalf.UPPER ? pos.below() : pos.above();
	}

	private static boolean belong(final BlockState one, final BlockState other) {
		return other.is(one.getBlock()) && other.getValue(HALF) != one.getValue(HALF) && other.getValue(FACING) == one.getValue(FACING);
	}

	@Override
	protected boolean canSurvive(final BlockState state, final LevelReader level, final BlockPos pos) {
		return state.getValue(HALF) == DoubleBlockHalf.LOWER || hangs(level, pos);
	}

	@Override
	protected BlockState updateShape(final BlockState state, final LevelReader level, final ScheduledTickAccess ticks, final BlockPos pos, final Direction direction,
		final BlockPos neighbourPos, final BlockState neighbour, final RandomSource random) {
		boolean upper = state.getValue(HALF) == DoubleBlockHalf.UPPER;
		boolean torn = direction == (upper ? Direction.DOWN : Direction.UP) && !belong(state, neighbour) || direction == Direction.UP && !state.canSurvive(level, pos);
		return torn ? Blocks.AIR.defaultBlockState() : super.updateShape(state, level, ticks, pos, direction, neighbourPos, neighbour, random);
	}

	/** Only the upper half drops anything, and in creative mode that must not happen either. */
	@Override
	public BlockState playerWillDestroy(final Level level, final BlockPos pos, final BlockState state, final Player player) {
		BlockPos other = other(pos, state);
		if (!level.isClientSide() && player.preventsBlockDrops() && belong(state, level.getBlockState(other))) {
			level.setBlock(other, Blocks.AIR.defaultBlockState(), Block.UPDATE_CLIENTS | Block.UPDATE_KNOWN_SHAPE | Block.UPDATE_SUPPRESS_DROPS);
		}

		return super.playerWillDestroy(level, pos, state, player);
	}

	@Override
	protected InteractionResult useWithoutItem(final BlockState state, final Level level, final BlockPos pos, final Player player, final BlockHitResult hit) {
		if (!level.isClientSide()) {
			BlockState drawn = state.cycle(OPEN);
			BlockPos other = other(pos, state);
			level.setBlock(pos, drawn, Block.UPDATE_ALL);
			if (belong(state, level.getBlockState(other))) {
				level.setBlock(other, drawn.cycle(HALF), Block.UPDATE_ALL);
			}

			level.playSound(null, pos, SoundEvents.ARMOR_EQUIP_LEATHER.value(), SoundSource.BLOCKS, 0.7F, drawn.getValue(OPEN) ? 0.9F : 0.7F);
		}

		return InteractionResult.SUCCESS;
	}

	@Override
	protected boolean isPathfindable(final BlockState state, final PathComputationType type) {
		return state.getValue(OPEN);
	}

	@Override
	protected VoxelShape getShape(final BlockState state, final BlockGetter level, final BlockPos pos, final CollisionContext context) {
		return (state.getValue(OPEN) ? ASIDE : CLOSED).get(state.getValue(FACING));
	}

	@Override
	protected BlockState rotate(final BlockState state, final Rotation rotation) {
		return state.setValue(FACING, rotation.rotate(state.getValue(FACING)));
	}

	@Override
	protected BlockState mirror(final BlockState state, final Mirror mirror) {
		return state.rotate(mirror.getRotation(state.getValue(FACING)));
	}

	@Override
	protected void createBlockStateDefinition(final StateDefinition.Builder<Block, BlockState> builder) {
		builder.add(FACING, HALF, OPEN);
	}
}
