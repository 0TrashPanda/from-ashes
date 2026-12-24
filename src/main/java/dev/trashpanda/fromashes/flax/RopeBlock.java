package dev.trashpanda.fromashes.flax;

import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.util.Prediction;
import net.minecraft.util.RandomSource;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.context.BlockPlaceContext;
import net.minecraft.world.level.BlockGetter;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.LevelReader;
import net.minecraft.world.level.ScheduledTickAccess;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.HorizontalDirectionalBlock;
import net.minecraft.world.level.block.Mirror;
import net.minecraft.world.level.block.Rotation;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.StateDefinition;
import net.minecraft.world.level.block.state.properties.BooleanProperty;
import net.minecraft.world.level.block.state.properties.EnumProperty;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.shapes.CollisionContext;
import net.minecraft.world.phys.shapes.Shapes;
import net.minecraft.world.phys.shapes.VoxelShape;
import org.jspecify.annotations.Nullable;

import java.util.Map;

/** Tied to a wall at the top, hanging free below. Let out from the top, and pulled up again when you leave. */
public final class RopeBlock extends Block {
	public static final EnumProperty<Direction> FACING = HorizontalDirectionalBlock.FACING;
	/** The piece that is tied to the wall. */
	public static final BooleanProperty TIED = BooleanProperty.create("tied");
	private static final Map<Direction, VoxelShape> SHAPES = Shapes.rotateHorizontal(Block.box(5.0, 0.0, 11.0, 11.0, 16.0, 16.0));

	public RopeBlock(final Properties properties) {
		super(properties);
		this.registerDefaultState(this.stateDefinition.any().setValue(FACING, Direction.NORTH).setValue(TIED, true));
	}

	@Override
	protected InteractionResult useItemOn(final ItemStack held, final BlockState state, final Level level, final BlockPos pos, final Player player, final InteractionHand hand, final BlockHitResult hit) {
		if (!held.is(Flax.ROPE_ITEM)) {
			return InteractionResult.TRY_WITH_EMPTY_HAND;
		}

		BlockPos next = bottom(level, pos, state).below();
		if (!level.getBlockState(next).isAir() || level.isOutsideBuildHeight(next)) {
			if (!level.isClientSide()) {
				player.sendOverlayMessage(Component.translatable("message.from-ashes.rope.no_room"));
			}

			// Not a failure, or the game would go on and place the rope beside it.
			return InteractionResult.CONSUME;
		}

		if (level instanceof ServerLevel server) {
			server.setBlock(next, state.setValue(TIED, false), Block.UPDATE_ALL);
			server.playSound(null, pos, SoundEvents.LEAD_UNTIED, SoundSource.BLOCKS, 0.7F, 0.9F);
			held.consume(1, player);
		}

		return InteractionResult.SUCCESS;
	}

	@Override
	protected InteractionResult useWithoutItem(final BlockState state, final Level level, final BlockPos pos, final Player player, final BlockHitResult hit) {
		if (!player.isSecondaryUseActive() || !player.getMainHandItem().isEmpty()) {
			return InteractionResult.PASS;
		}

		if (level instanceof ServerLevel server) {
			int pieces = 0;
			for (BlockPos piece = bottom(level, pos, state); piece.getY() <= pos.getY(); piece = piece.above()) {
				server.removeBlock(piece, false);
				pieces++;
			}

			for (; pieces > 0; pieces -= 64) {
				player.getInventory().placeItemBackInInventory(new ItemStack(Flax.ROPE_ITEM, Math.min(64, pieces)), Prediction.SERVER_ONLY);
			}

			server.playSound(null, pos, SoundEvents.LEAD_TIED, SoundSource.BLOCKS, 0.8F, 1.1F);
		}

		return InteractionResult.SUCCESS;
	}

	private static BlockPos bottom(final BlockGetter level, final BlockPos from, final BlockState state) {
		BlockPos bottom = from;
		while (hangsOn(level.getBlockState(bottom.below()), state)) {
			bottom = bottom.below();
		}

		return bottom;
	}

	private static boolean hangsOn(final BlockState below, final BlockState above) {
		return below.is(Flax.ROPE) && above.is(Flax.ROPE) && !below.getValue(TIED) && below.getValue(FACING) == above.getValue(FACING);
	}

	@Override
	public @Nullable BlockState getStateForPlacement(final BlockPlaceContext context) {
		for (Direction direction : context.getNearestLookingDirections()) {
			if (direction.getAxis().isHorizontal()) {
				BlockState state = this.defaultBlockState().setValue(FACING, direction.getOpposite());
				if (state.canSurvive(context.getLevel(), context.getClickedPos())) {
					return state;
				}
			}
		}

		return null;
	}

	@Override
	protected boolean canSurvive(final BlockState state, final LevelReader level, final BlockPos pos) {
		if (!state.getValue(TIED)) {
			return hangsOn(state, level.getBlockState(pos.above()));
		}

		Direction facing = state.getValue(FACING);
		BlockPos wall = pos.relative(facing.getOpposite());
		return level.getBlockState(wall).isFaceSturdy(level, wall, facing);
	}

	@Override
	protected BlockState updateShape(final BlockState state, final LevelReader level, final ScheduledTickAccess ticks, final BlockPos pos, final Direction direction,
		final BlockPos neighbourPos, final BlockState neighbour, final RandomSource random) {
		if (!state.canSurvive(level, pos)) {
			ticks.scheduleTick(pos, this, 1);
		}

		return super.updateShape(state, level, ticks, pos, direction, neighbourPos, neighbour, random);
	}

	@Override
	protected void tick(final BlockState state, final ServerLevel level, final BlockPos pos, final RandomSource random) {
		if (!state.canSurvive(level, pos)) {
			level.destroyBlock(pos, true);
		}
	}

	@Override
	protected VoxelShape getShape(final BlockState state, final BlockGetter level, final BlockPos pos, final CollisionContext context) {
		return SHAPES.get(state.getValue(FACING));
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
		builder.add(FACING, TIED);
	}
}
