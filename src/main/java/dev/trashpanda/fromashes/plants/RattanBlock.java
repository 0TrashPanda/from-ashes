package dev.trashpanda.fromashes.plants;

import dev.trashpanda.fromashes.core.Ashes;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.tags.BlockTags;
import net.minecraft.tags.TagKey;
import net.minecraft.util.RandomSource;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.InsideBlockEffectApplier;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.item.context.BlockPlaceContext;
import net.minecraft.world.level.BlockGetter;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.LevelReader;
import net.minecraft.world.level.ScheduledTickAccess;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.VegetationBlock;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.StateDefinition;
import net.minecraft.world.level.block.state.properties.BlockStateProperties;
import net.minecraft.world.level.block.state.properties.BooleanProperty;
import net.minecraft.world.phys.Vec3;
import net.minecraft.world.phys.shapes.CollisionContext;
import net.minecraft.world.phys.shapes.VoxelShape;

/** A palm that cannot stand by itself. It climbs into the trees with its thorns, and is long and tough because of it. */
public final class RattanBlock extends VegetationBlock {
	private static final BooleanProperty TOP = BlockStateProperties.UP;
	/** What it can hold on to: wood and leaves. */
	private static final TagKey<Block> HOLDS_RATTAN = Ashes.blockTag("holds_rattan");
	private static final VoxelShape SHAPE = Block.column(10.0, 0.0, 16.0);
	private static final int TALLEST = 12;
	/** In random ticks, so about a third of a day for each block. */
	private static final int GROWS_ONE_IN = 6;
	private static final Vec3 HOLDS_BACK = new Vec3(0.8, 0.75, 0.8);
	private static final double MOVES = 0.003;

	RattanBlock(final Properties properties) {
		super(properties);
		this.registerDefaultState(this.stateDefinition.any().setValue(TOP, true));
	}

	@Override
	protected boolean mayPlaceOn(final BlockState state, final BlockGetter level, final BlockPos pos) {
		return state.is(this) || state.is(BlockTags.SUPPORTS_VEGETATION);
	}

	@Override
	public BlockState getStateForPlacement(final BlockPlaceContext context) {
		return this.defaultBlockState();
	}

	@Override
	protected BlockState updateShape(final BlockState state, final LevelReader level, final ScheduledTickAccess ticks, final BlockPos pos, final Direction side, final BlockPos neighbourPos, final BlockState neighbour, final RandomSource random) {
		BlockState next = super.updateShape(state, level, ticks, pos, side, neighbourPos, neighbour, random);
		return side == Direction.UP && next.is(this) ? next.setValue(TOP, !neighbour.is(this)) : next;
	}

	@Override
	protected void randomTick(final BlockState state, final ServerLevel level, final BlockPos pos, final RandomSource random) {
		if (state.getValue(TOP) && random.nextInt(GROWS_ONE_IN) == 0 && level.isEmptyBlock(pos.above()) && canClimb(level, pos.above()) && this.height(level, pos) < TALLEST) {
			level.setBlockAndUpdate(pos.above(), this.defaultBlockState());
		}
	}

	private static boolean canClimb(final LevelReader level, final BlockPos pos) {
		return Direction.Plane.HORIZONTAL.stream().anyMatch(side -> level.getBlockState(pos.relative(side)).is(HOLDS_RATTAN));
	}

	private int height(final LevelReader level, final BlockPos top) {
		int height = 1;
		while (height < TALLEST && level.getBlockState(top.below(height)).is(this)) {
			height++;
		}

		return height;
	}

	/** Who pushes through is held by its hooks. */
	@Override
	protected void entityInside(final BlockState state, final Level level, final BlockPos pos, final Entity entity, final InsideBlockEffectApplier effects, final boolean precise) {
		if (!(entity instanceof LivingEntity)) {
			return;
		}

		entity.makeStuckInBlock(state, HOLDS_BACK);
		Vec3 way = entity.isClientAuthoritative() ? entity.getKnownMovement() : entity.oldPosition().subtract(entity.position());
		if (level instanceof ServerLevel server && way.horizontalDistanceSqr() > MOVES * MOVES) {
			entity.hurtServer(server, level.damageSources().sweetBerryBush(), 0.5F);
		}
	}

	@Override
	protected VoxelShape getShape(final BlockState state, final BlockGetter level, final BlockPos pos, final CollisionContext context) {
		return SHAPE;
	}

	@Override
	protected void createBlockStateDefinition(final StateDefinition.Builder<Block, BlockState> builder) {
		builder.add(TOP);
	}
}
