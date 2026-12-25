package dev.trashpanda.fromashes.whetstone;

import dev.trashpanda.fromashes.core.Hints;
import dev.trashpanda.fromashes.geology.LooseRocksFeature;
import dev.trashpanda.fromashes.geology.Rock;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.server.level.ServerLevel;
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
import net.minecraft.world.level.biome.Biome;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.HorizontalDirectionalBlock;
import net.minecraft.world.level.block.SupportType;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.StateDefinition;
import net.minecraft.world.level.block.state.properties.EnumProperty;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.shapes.CollisionContext;
import net.minecraft.world.phys.shapes.VoxelShape;
import org.jspecify.annotations.Nullable;

/** Too heavy to carry. Wet, it is a whetstone: splash it when water is near, pour water on it, or wait for rain. */
public class FlatBoulderBlock extends HorizontalDirectionalBlock {
	static final EnumProperty<Rock> ROCK = LooseRocksFeature.ROCK;
	/** How far you carry water in your hands before it has run out between your fingers. */
	private static final int SPLASH = 3;
	static final VoxelShape SHAPE = Block.box(1, 0, 1, 15, 8, 15);

	public FlatBoulderBlock(final Properties properties) {
		super(properties);
		this.registerDefaultState(this.stateDefinition.any().setValue(FACING, Direction.NORTH).setValue(ROCK, Rock.SANDSTONE));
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

	/** Whether you can splash water on it with your hands. */
	static boolean canSplash(final LevelReader level, final BlockPos pos) {
		for (BlockPos near : BlockPos.betweenClosed(pos.offset(-SPLASH, -1, -SPLASH), pos.offset(SPLASH, 0, SPLASH))) {
			if (level.getFluidState(near).is(FluidTags.WATER)) {
				return true;
			}
		}

		return false;
	}

	@Override
	protected void createBlockStateDefinition(final StateDefinition.Builder<Block, BlockState> builder) {
		builder.add(FACING, ROCK);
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
		if (!canSplash(level, pos)) {
			Hints.sayUnfit(player, player.getMainHandItem(), "whetstone.dry");
			return InteractionResult.PASS;
		}

		if (!player.getAbilities().mayBuild) {
			return InteractionResult.PASS;
		}

		if (level instanceof ServerLevel server) {
			WhetstoneBlock.splash(server, pos, player);
		}

		return InteractionResult.SUCCESS;
	}

	@Override
	protected InteractionResult useItemOn(final ItemStack held, final BlockState state, final Level level, final BlockPos pos, final Player player, final InteractionHand hand, final BlockHitResult hit) {
		return WhetstoneBlock.pour(level, pos, player, hand) ? InteractionResult.SUCCESS : InteractionResult.TRY_WITH_EMPTY_HAND;
	}

	@Override
	public void handlePrecipitation(final BlockState state, final Level level, final BlockPos pos, final Biome.Precipitation precipitation) {
		if (precipitation == Biome.Precipitation.RAIN && level instanceof ServerLevel server) {
			WhetstoneBlock.wet(server, pos);
		}
	}
}
