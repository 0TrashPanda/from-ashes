package dev.trashpanda.fromashes.flax;

import dev.trashpanda.fromashes.core.Rough;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.tags.FluidTags;
import net.minecraft.util.Prediction;
import net.minecraft.util.RandomSource;
import net.minecraft.network.chat.Component;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.context.BlockPlaceContext;
import net.minecraft.world.level.BlockGetter;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.LevelAccessor;
import net.minecraft.world.level.LevelReader;
import net.minecraft.world.level.ScheduledTickAccess;
import net.minecraft.world.level.block.BaseEntityBlock;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.LiquidBlockContainer;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.entity.BlockEntityTicker;
import net.minecraft.world.level.block.entity.BlockEntityType;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.StateDefinition;
import net.minecraft.world.level.block.state.properties.BooleanProperty;
import net.minecraft.world.level.block.state.properties.IntegerProperty;
import net.minecraft.world.level.material.FluidState;
import net.minecraft.world.level.material.Fluids;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.shapes.CollisionContext;
import net.minecraft.world.phys.shapes.VoxelShape;
import org.jspecify.annotations.Nullable;

/** Retting: up to four sheaves lie in water until the glue that holds the fibres has rotted away. Always under water. */
public final class SoakingFlaxBlock extends BaseEntityBlock implements LiquidBlockContainer {
	public static final int MOST = 4;
	public static final IntegerProperty SHEAVES = IntegerProperty.create("sheaves", 1, MOST);
	public static final BooleanProperty RETTED = BooleanProperty.create("retted");

	public SoakingFlaxBlock(final Properties properties) {
		super(properties);
		this.registerDefaultState(this.stateDefinition.any().setValue(SHEAVES, 1).setValue(RETTED, false));
	}

	@Override
	protected InteractionResult useItemOn(final ItemStack held, final BlockState state, final Level level, final BlockPos pos, final Player player, final InteractionHand hand, final BlockHitResult hit) {
		boolean adding = held.is(Flax.STALKS) && !state.getValue(RETTED) && state.getValue(SHEAVES) < MOST;
		return adding ? InteractionResult.PASS : InteractionResult.TRY_WITH_EMPTY_HAND;
	}

	@Override
	protected InteractionResult useWithoutItem(final BlockState state, final Level level, final BlockPos pos, final Player player, final BlockHitResult hit) {
		if (!(level instanceof ServerLevel server) || !(level.getBlockEntity(pos) instanceof SoakingFlaxBlockEntity flax)) {
			return InteractionResult.SUCCESS;
		}

		if (state.getValue(RETTED)) {
			player.getInventory().placeItemBackInInventory(new ItemStack(Flax.RETTED, state.getValue(SHEAVES)), Prediction.SERVER_ONLY);
			server.playSound(null, pos, SoundEvents.BUCKET_EMPTY, SoundSource.BLOCKS, 0.4F, 1.4F);
			server.setBlock(pos, Blocks.WATER.defaultBlockState(), Block.UPDATE_ALL);
		} else {
			player.sendOverlayMessage(Component.translatable("message.from-ashes.flax.soaking", Rough.progress(flax.part())));
		}

		return InteractionResult.SUCCESS;
	}

	@Override
	protected boolean canBeReplaced(final BlockState state, final BlockPlaceContext context) {
		return !context.isSecondaryUseActive() && context.getItemInHand().is(Flax.STALKS) && !state.getValue(RETTED) && state.getValue(SHEAVES) < MOST;
	}

	@Override
	public @Nullable BlockState getStateForPlacement(final BlockPlaceContext context) {
		BlockState there = context.getLevel().getBlockState(context.getClickedPos());
		if (there.is(this)) {
			return there.setValue(SHEAVES, Math.min(MOST, there.getValue(SHEAVES) + 1));
		}

		FluidState fluid = context.getLevel().getFluidState(context.getClickedPos());
		return fluid.is(FluidTags.WATER) && fluid.isSource() ? this.defaultBlockState() : null;
	}

	@Override
	protected FluidState getFluidState(final BlockState state) {
		return Fluids.WATER.getSource();
	}

	@Override
	protected BlockState updateShape(final BlockState state, final LevelReader level, final ScheduledTickAccess ticks, final BlockPos pos, final Direction direction,
		final BlockPos neighbourPos, final BlockState neighbour, final RandomSource random) {
		ticks.scheduleTick(pos, Fluids.WATER, Fluids.WATER.getTickDelay(level));
		return super.updateShape(state, level, ticks, pos, direction, neighbourPos, neighbour, random);
	}

	@Override
	public boolean canPlaceLiquid(final @Nullable LivingEntity user, final BlockGetter level, final BlockPos pos, final BlockState state, final FluidState fluid) {
		return false;
	}

	@Override
	public boolean placeLiquid(final LevelAccessor level, final BlockPos pos, final BlockState state, final FluidState fluid) {
		return false;
	}

	@Override
	public BlockEntity newBlockEntity(final BlockPos pos, final BlockState state) {
		return new SoakingFlaxBlockEntity(pos, state);
	}

	@Override
	public <T extends BlockEntity> @Nullable BlockEntityTicker<T> getTicker(final Level level, final BlockState state, final BlockEntityType<T> type) {
		return level.isClientSide() || state.getValue(RETTED) ? null : createTickerHelper(type, Flax.SOAKING_ENTITY, SoakingFlaxBlockEntity::tick);
	}

	@Override
	protected VoxelShape getShape(final BlockState state, final BlockGetter level, final BlockPos pos, final CollisionContext context) {
		return Block.box(1.0, 0.0, 1.0, 15.0, state.getValue(SHEAVES) > 2 ? 8.0 : 4.0, 15.0);
	}

	@Override
	protected void createBlockStateDefinition(final StateDefinition.Builder<Block, BlockState> builder) {
		builder.add(SHEAVES, RETTED);
	}
}
