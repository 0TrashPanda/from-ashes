package dev.trashpanda.fromashes.plants;

import dev.trashpanda.fromashes.core.Ashes;
import dev.trashpanda.fromashes.growing.Rhythm;
import dev.trashpanda.fromashes.growing.Stage;
import dev.trashpanda.fromashes.growing.YearlyPlant;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.tags.BlockTags;
import net.minecraft.tags.FluidTags;
import net.minecraft.tags.TagKey;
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
import net.minecraft.world.level.block.SimpleWaterloggedBlock;
import net.minecraft.world.level.block.VegetationBlock;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.StateDefinition;
import net.minecraft.world.level.block.state.properties.BlockStateProperties;
import net.minecraft.world.level.block.state.properties.BooleanProperty;
import net.minecraft.world.level.material.FluidState;
import net.minecraft.world.level.material.Fluids;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.shapes.CollisionContext;
import net.minecraft.world.phys.shapes.VoxelShape;

/** Stands in shallow water and at its edge, taller than whoever cuts it. One block, but it is drawn two high. */
public final class ReedBlock extends VegetationBlock implements YearlyPlant, SimpleWaterloggedBlock {
	private static final BooleanProperty WATERLOGGED = BlockStateProperties.WATERLOGGED;
	private static final TagKey<Block> GROUND = Ashes.blockTag("reed_ground");
	private static final VoxelShape STUBBLE = Block.column(12.0, 0.0, 6.0);
	private static final VoxelShape GROWN = Block.column(12.0, 0.0, 30.0);
	/** For each moment that vanilla lets a block do something for the eye or the ear. */
	private static final int RUSTLES_ONE_IN = 250;

	private final Rhythm rhythm;

	ReedBlock(final Properties properties, final Rhythm rhythm) {
		super(properties);
		this.rhythm = rhythm;
		this.registerDefaultState(this.stateDefinition.any().setValue(STAGE, Stage.RESTING).setValue(WATERLOGGED, false));
	}

	@Override
	public Rhythm rhythm() {
		return this.rhythm;
	}

	@Override
	protected boolean mayPlaceOn(final BlockState state, final BlockGetter level, final BlockPos pos) {
		return state.is(GROUND);
	}

	@Override
	protected boolean canSurvive(final BlockState state, final LevelReader level, final BlockPos pos) {
		return super.canSurvive(state, level, pos) && (state.getValue(WATERLOGGED) || isAtTheEdge(level, pos));
	}

	/** Ice counts, or it would die every winter. */
	private static boolean isAtTheEdge(final LevelReader level, final BlockPos pos) {
		for (Direction side : Direction.Plane.HORIZONTAL) {
			BlockPos beside = pos.below().relative(side);
			if (level.getFluidState(beside).is(FluidTags.WATER) || level.getBlockState(beside).is(BlockTags.ICE)) {
				return true;
			}
		}

		return false;
	}

	@Override
	public BlockState getStateForPlacement(final BlockPlaceContext context) {
		return this.defaultBlockState().setValue(WATERLOGGED, context.getLevel().getFluidState(context.getClickedPos()).is(Fluids.WATER));
	}

	@Override
	protected FluidState getFluidState(final BlockState state) {
		return state.getValue(WATERLOGGED) ? Fluids.WATER.defaultFluidState() : super.getFluidState(state);
	}

	@Override
	protected BlockState updateShape(final BlockState state, final LevelReader level, final ScheduledTickAccess ticks, final BlockPos pos, final Direction side, final BlockPos neighbourPos, final BlockState neighbour, final RandomSource random) {
		if (state.getValue(WATERLOGGED)) {
			ticks.scheduleTick(pos, Fluids.WATER, Fluids.WATER.getTickDelay(level));
		}

		BlockState next = super.updateShape(state, level, ticks, pos, side, neighbourPos, neighbour, random);
		return next.isAir() && state.getValue(WATERLOGGED) ? Fluids.WATER.defaultFluidState().createLegacyBlock() : next;
	}

	@Override
	protected boolean isRandomlyTicking(final BlockState state) {
		return true;
	}

	@Override
	protected void randomTick(final BlockState state, final ServerLevel level, final BlockPos pos, final RandomSource random) {
		this.turn(state, level, pos);
	}

	@Override
	protected InteractionResult useItemOn(final ItemStack held, final BlockState state, final Level level, final BlockPos pos, final Player player, final InteractionHand hand, final BlockHitResult hit) {
		return hand == InteractionHand.MAIN_HAND ? this.pick(state, level, pos, player, hit) : InteractionResult.PASS;
	}

	/** Dry reed is never quite still. */
	@Override
	public void animateTick(final BlockState state, final Level level, final BlockPos pos, final RandomSource random) {
		if (state.getValue(STAGE) == Stage.RIPE && random.nextInt(RUSTLES_ONE_IN) == 0) {
			level.playLocalSound(pos, SoundEvents.DRY_GRASS, SoundSource.AMBIENT, 1.0F, 0.8F + 0.3F * random.nextFloat(), false);
		}
	}

	@Override
	protected VoxelShape getShape(final BlockState state, final BlockGetter level, final BlockPos pos, final CollisionContext context) {
		Stage stage = state.getValue(STAGE);
		return stage == Stage.RESTING || stage == Stage.PICKED ? STUBBLE : GROWN;
	}

	@Override
	protected void createBlockStateDefinition(final StateDefinition.Builder<Block, BlockState> builder) {
		builder.add(STAGE, WATERLOGGED);
	}
}
