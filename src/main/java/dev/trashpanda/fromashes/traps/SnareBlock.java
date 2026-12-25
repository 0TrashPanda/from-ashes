package dev.trashpanda.fromashes.traps;

import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.util.RandomSource;
import net.minecraft.util.StringRepresentable;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.InsideBlockEffectApplier;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.context.BlockPlaceContext;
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
import net.minecraft.world.level.block.state.properties.EnumProperty;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.Vec3;
import net.minecraft.world.phys.shapes.CollisionContext;
import net.minecraft.world.phys.shapes.VoxelShape;
import org.jspecify.annotations.Nullable;

import java.util.Locale;

/** A loop of cord between two sticks. Catches the first small animal that walks through it. */
public final class SnareBlock extends BaseEntityBlock {
	public enum Stage implements StringRepresentable {
		SET,
		HOLDING,
		SPRUNG;

		@Override
		public String getSerializedName() {
			return this.name().toLowerCase(Locale.ROOT);
		}
	}

	public static final EnumProperty<Direction> FACING = HorizontalDirectionalBlock.FACING;
	public static final EnumProperty<Stage> STAGE = EnumProperty.create("stage", Stage.class);
	private static final VoxelShape SHAPE = Block.box(2.0, 0.0, 5.0, 14.0, 11.0, 11.0);

	public SnareBlock(final Properties properties) {
		super(properties);
		this.registerDefaultState(this.stateDefinition.any().setValue(FACING, Direction.NORTH).setValue(STAGE, Stage.SET));
	}

	@Override
	protected void entityInside(final BlockState state, final Level level, final BlockPos pos, final Entity entity, final InsideBlockEffectApplier effects, final boolean precise) {
		if (!(level instanceof ServerLevel server) || !(entity instanceof LivingEntity animal) || !animal.isAlive() || !Traps.fitsSnare(animal)
			|| !(level.getBlockEntity(pos) instanceof TrapBlockEntity trap)) {
			return;
		}

		if (state.getValue(STAGE) == Stage.SET) {
			trap.hold(animal);
			server.setBlock(pos, state.setValue(STAGE, Stage.HOLDING), Block.UPDATE_ALL);
			animal.teleportTo(pos.getX() + 0.5, pos.getY(), pos.getZ() + 0.5);
			server.playSound(null, pos, SoundEvents.CROSSBOW_SHOOT, SoundSource.BLOCKS, 0.6F, 1.5F);
		}

		if (trap.holds(animal)) {
			animal.makeStuckInBlock(state, new Vec3(0.05, 0.2, 0.05));
		}
	}

	@Override
	protected InteractionResult useItemOn(final ItemStack held, final BlockState state, final Level level, final BlockPos pos, final Player player, final InteractionHand hand, final BlockHitResult hit) {
		return state.getValue(STAGE) == Stage.SET && !held.isEmpty() && level.getBlockEntity(pos) instanceof TrapBlockEntity trap
			&& trap.use(player, held).consumesAction() ? InteractionResult.SUCCESS : InteractionResult.TRY_WITH_EMPTY_HAND;
	}

	@Override
	protected InteractionResult useWithoutItem(final BlockState state, final Level level, final BlockPos pos, final Player player, final BlockHitResult hit) {
		if (!(level.getBlockEntity(pos) instanceof TrapBlockEntity trap)) {
			return InteractionResult.PASS;
		}

		if (state.getValue(STAGE) == Stage.SET) {
			return trap.use(player, player.getMainHandItem());
		}

		if (level instanceof ServerLevel server) {
			if (state.getValue(STAGE) == Stage.HOLDING) {
				trap.release(server);
				player.sendOverlayMessage(Component.translatable("message.from-ashes.traps.released"));
			} else {
				server.setBlock(pos, state.setValue(STAGE, Stage.SET), Block.UPDATE_ALL);
				server.playSound(null, pos, SoundEvents.LEAD_TIED, SoundSource.BLOCKS, 0.6F, 1.2F);
				player.sendOverlayMessage(Component.translatable("message.from-ashes.traps.set"));
			}
		}

		return InteractionResult.SUCCESS;
	}

	@Override
	public BlockState getStateForPlacement(final BlockPlaceContext context) {
		return this.defaultBlockState().setValue(FACING, context.getHorizontalDirection().getOpposite());
	}

	@Override
	protected boolean canSurvive(final BlockState state, final LevelReader level, final BlockPos pos) {
		return canSupportCenter(level, pos.below(), Direction.UP);
	}

	@Override
	protected BlockState updateShape(final BlockState state, final LevelReader level, final ScheduledTickAccess ticks, final BlockPos pos, final Direction direction,
		final BlockPos neighbourPos, final BlockState neighbour, final RandomSource random) {
		return direction == Direction.DOWN && !state.canSurvive(level, pos) ? Blocks.AIR.defaultBlockState()
			: super.updateShape(state, level, ticks, pos, direction, neighbourPos, neighbour, random);
	}

	@Override
	public BlockEntity newBlockEntity(final BlockPos pos, final BlockState state) {
		return new TrapBlockEntity(pos, state);
	}

	@Override
	public <T extends BlockEntity> @Nullable BlockEntityTicker<T> getTicker(final Level level, final BlockState state, final BlockEntityType<T> type) {
		return level.isClientSide() || state.getValue(STAGE) != Stage.HOLDING ? null : createTickerHelper(type, Traps.BLOCK_ENTITY, TrapBlockEntity::tick);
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
		builder.add(FACING, STAGE);
	}
}
