package dev.trashpanda.fromashes.refining;

import dev.trashpanda.fromashes.core.Hints;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.tags.FluidTags;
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
import net.minecraft.world.level.block.BaseEntityBlock;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.HorizontalDirectionalBlock;
import net.minecraft.world.level.block.Mirror;
import net.minecraft.world.level.block.Rotation;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.entity.BlockEntityTicker;
import net.minecraft.world.level.block.entity.BlockEntityType;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.StateDefinition;
import net.minecraft.world.level.block.state.properties.BooleanProperty;
import net.minecraft.world.level.block.state.properties.EnumProperty;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.shapes.CollisionContext;
import net.minecraft.world.phys.shapes.VoxelShape;
import org.jspecify.annotations.Nullable;

/** A sloping trough with bars across the bottom. Water at its high end carries the grit away and leaves what is heavy. */
public final class SluiceBlock extends BaseEntityBlock {
	/** The low end, where the water runs out. */
	public static final EnumProperty<Direction> FACING = HorizontalDirectionalBlock.FACING;
	public static final BooleanProperty RUNNING = BooleanProperty.create("running");
	private static final VoxelShape SHAPE = Block.box(0.0, 0.0, 0.0, 16.0, 13.0, 16.0);

	public SluiceBlock(final Properties properties) {
		super(properties);
		this.registerDefaultState(this.stateDefinition.any().setValue(FACING, Direction.NORTH).setValue(RUNNING, false));
	}

	/** Water right behind the high end, or one higher. Ice does not run. */
	static boolean isFed(final LevelReader level, final BlockPos pos, final BlockState state) {
		BlockPos behind = pos.relative(state.getValue(FACING).getOpposite());
		return level.getFluidState(behind).is(FluidTags.WATER) || level.getFluidState(behind.above()).is(FluidTags.WATER);
	}

	@Override
	protected InteractionResult useItemOn(final ItemStack held, final BlockState state, final Level level, final BlockPos pos, final Player player, final InteractionHand hand, final BlockHitResult hit) {
		if (held.isEmpty()) {
			return hand == InteractionHand.MAIN_HAND ? InteractionResult.TRY_WITH_EMPTY_HAND : InteractionResult.PASS;
		}

		if (!(level.getBlockEntity(pos) instanceof SluiceBlockEntity sluice)) {
			return InteractionResult.PASS;
		}

		if (!(held.getItem() instanceof CrushedItem)) {
			if (hand == InteractionHand.MAIN_HAND) {
				Hints.say(player, "sluice.unfit");
			}

			return InteractionResult.PASS;
		}

		if (level instanceof ServerLevel server && player instanceof ServerPlayer serverPlayer) {
			sluice.load(server, serverPlayer, held);
		}

		return InteractionResult.SUCCESS;
	}

	@Override
	protected InteractionResult useWithoutItem(final BlockState state, final Level level, final BlockPos pos, final Player player, final BlockHitResult hit) {
		if (!(level.getBlockEntity(pos) instanceof SluiceBlockEntity sluice)) {
			return InteractionResult.PASS;
		}

		if (level instanceof ServerLevel server && player instanceof ServerPlayer serverPlayer) {
			sluice.take(server, serverPlayer);
		}

		return InteractionResult.SUCCESS;
	}

	/** Runs away from the water when it is put down next to some, and otherwise away from the player. */
	@Override
	public BlockState getStateForPlacement(final BlockPlaceContext context) {
		BlockState state = this.defaultBlockState().setValue(FACING, context.getHorizontalDirection());
		if (!isFed(context.getLevel(), context.getClickedPos(), state)) {
			for (Direction direction : Direction.Plane.HORIZONTAL) {
				BlockState turned = state.setValue(FACING, direction);
				if (isFed(context.getLevel(), context.getClickedPos(), turned)) {
					return turned.setValue(RUNNING, true);
				}
			}

			return state;
		}

		return state.setValue(RUNNING, true);
	}

	@Override
	protected BlockState updateShape(final BlockState state, final LevelReader level, final ScheduledTickAccess ticks, final BlockPos pos, final Direction direction,
		final BlockPos neighbourPos, final BlockState neighbour, final RandomSource random) {
		return state.setValue(RUNNING, isFed(level, pos, state));
	}

	@Override
	public void animateTick(final BlockState state, final Level level, final BlockPos pos, final RandomSource random) {
		if (state.getValue(RUNNING) && random.nextInt(24) == 0) {
			level.playLocalSound(pos, SoundEvents.WATER_AMBIENT, SoundSource.BLOCKS, 0.25F, 1.2F + 0.4F * random.nextFloat(), false);
		}
	}

	@Override
	public BlockEntity newBlockEntity(final BlockPos pos, final BlockState state) {
		return new SluiceBlockEntity(pos, state);
	}

	@Override
	public <T extends BlockEntity> @Nullable BlockEntityTicker<T> getTicker(final Level level, final BlockState state, final BlockEntityType<T> type) {
		return level.isClientSide() ? null : createTickerHelper(type, Refining.SLUICE_ENTITY, SluiceBlockEntity::tick);
	}

	@Override
	protected VoxelShape getShape(final BlockState state, final BlockGetter level, final BlockPos pos, final CollisionContext context) {
		return SHAPE;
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
		builder.add(FACING, RUNNING);
	}
}
