package dev.trashpanda.fromashes.whetstone;

import dev.trashpanda.fromashes.core.Hints;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.tags.FluidTags;
import net.minecraft.util.RandomSource;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.context.BlockPlaceContext;
import net.minecraft.world.level.BlockGetter;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.LevelReader;
import net.minecraft.world.level.ScheduledTickAccess;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.HorizontalDirectionalBlock;
import net.minecraft.world.level.block.SupportType;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.StateDefinition;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.shapes.CollisionContext;
import net.minecraft.world.phys.shapes.VoxelShape;
import org.jspecify.annotations.Nullable;

/** Too heavy to carry. Next to water you can wet it and use it as a whetstone. */
public class FlatBoulderBlock extends HorizontalDirectionalBlock {
	static final VoxelShape SHAPE = Block.box(1, 0, 1, 15, 8, 15);

	public FlatBoulderBlock(final Properties properties) {
		super(properties);
		this.registerDefaultState(this.stateDefinition.any().setValue(FACING, Direction.NORTH));
	}

	/** The side water is on, at the boulder's height or one below. */
	static @Nullable Direction waterSide(final LevelReader level, final BlockPos pos) {
		for (BlockPos center : new BlockPos[]{pos, pos.below()}) {
			for (Direction direction : Direction.Plane.HORIZONTAL) {
				if (level.getFluidState(center.relative(direction)).is(FluidTags.WATER)) {
					return direction;
				}
			}
		}

		return null;
	}

	@Override
	protected void createBlockStateDefinition(final StateDefinition.Builder<Block, BlockState> builder) {
		builder.add(FACING);
	}

	@Override
	public BlockState getStateForPlacement(final BlockPlaceContext context) {
		return this.defaultBlockState().setValue(FACING, context.getHorizontalDirection().getOpposite());
	}

	@Override
	protected VoxelShape getShape(final BlockState state, final BlockGetter level, final BlockPos pos, final CollisionContext context) {
		return SHAPE;
	}

	@Override
	protected BlockState updateShape(final BlockState state, final LevelReader level, final ScheduledTickAccess ticks, final BlockPos pos, final Direction direction, final BlockPos neighbourPos, final BlockState neighbour, final RandomSource random) {
		return state.canSurvive(level, pos)
			? super.updateShape(state, level, ticks, pos, direction, neighbourPos, neighbour, random)
			: Blocks.AIR.defaultBlockState();
	}

	@Override
	protected boolean canSurvive(final BlockState state, final LevelReader level, final BlockPos pos) {
		return level.getBlockState(pos.below()).isFaceSturdy(level, pos.below(), Direction.UP, SupportType.RIGID);
	}

	@Override
	protected InteractionResult useWithoutItem(final BlockState state, final Level level, final BlockPos pos, final Player player, final BlockHitResult hit) {
		Direction water = waterSide(level, pos);
		if (water == null) {
			Hints.sayUnfit(player, player.getMainHandItem(), "whetstone.dry");
			return InteractionResult.PASS;
		}

		if (!player.getAbilities().mayBuild) {
			return InteractionResult.PASS;
		}

		if (!level.isClientSide()) {
			level.setBlock(pos, Whetstones.WHETSTONE.defaultBlockState().setValue(FACING, water), Block.UPDATE_ALL);
			level.playSound(null, pos, SoundEvents.BUCKET_EMPTY, SoundSource.BLOCKS, 0.6F, 1.4F);
		}

		return InteractionResult.SUCCESS;
	}
}
