package dev.trashpanda.fromashes.traps;

import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.util.RandomSource;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.BlockGetter;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.LevelReader;
import net.minecraft.world.level.ScheduledTickAccess;
import net.minecraft.world.level.block.BaseEntityBlock;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.pathfinder.PathComputationType;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.Vec3;
import net.minecraft.world.phys.shapes.CollisionContext;
import net.minecraft.world.phys.shapes.VoxelShape;

/** Brushwood laid over a hole, level with the ground. Hares run over it, anything bigger falls through. */
public final class PitCoverBlock extends BaseEntityBlock {
	private static final VoxelShape SHAPE = Block.box(0.0, 14.0, 0.0, 16.0, 16.0, 16.0);
	private static final float HEAVY = 0.55F;
	/** The speed that carries a body one block along the ground before friction stops it. */
	private static final double SLIPS = 0.83;

	public PitCoverBlock(final Properties properties) {
		super(properties);
	}

	@Override
	public void stepOn(final Level level, final BlockPos pos, final BlockState state, final Entity entity) {
		if (level instanceof ServerLevel server && entity instanceof LivingEntity && entity.getBbWidth() > HEAVY && !entity.isSteppingCarefully() && isOverHole(level, pos)) {
			slip(entity, collapse(server, pos));
		}

		super.stepOn(level, pos, state, entity);
	}

	/** Takes the covers around it along, so that wide animals fall too. Returns the middle of the hole this opens. */
	private static Vec3 collapse(final ServerLevel level, final BlockPos pos) {
		Vec3 sum = Vec3.ZERO;
		int broken = 0;
		for (BlockPos each : BlockPos.betweenClosed(pos.offset(-1, 0, -1), pos.offset(1, 0, 1))) {
			if (level.getBlockState(each).is(Traps.PIT_COVER) && isOverHole(level, each)) {
				level.destroyBlock(each, false);
				sum = sum.add(Vec3.atBottomCenterOf(each));
				broken++;
				if (level.getRandom().nextBoolean()) {
					popResource(level, each, new ItemStack(Items.STICK));
				}
			}
		}

		level.playSound(null, pos, SoundEvents.ZOMBIE_BREAK_WOODEN_DOOR, SoundSource.BLOCKS, 0.3F, 1.6F);
		return sum.scale(1.0 / broken);
	}

	/** Whoever breaks a cover has their weight over the hole. Without this, one side of a wide body stays on the rim and holds it up. */
	private static void slip(final Entity entity, final Vec3 middle) {
		entity.setDeltaMovement((middle.x - entity.getX()) * SLIPS, entity.getDeltaMovement().y, (middle.z - entity.getZ()) * SLIPS);
		entity.syncVelocity = true;
	}

	private static boolean isOverHole(final Level level, final BlockPos pos) {
		return level.getBlockState(pos.below()).getCollisionShape(level, pos.below()).isEmpty();
	}

	/** The sticks reach from the edge of the hole to one block further, so a pit can be three wide. */
	@Override
	protected boolean canSurvive(final BlockState state, final LevelReader level, final BlockPos pos) {
		return liesOnEdge(level, pos) || Direction.Plane.HORIZONTAL.stream().map(pos::relative)
			.anyMatch(next -> level.getBlockState(next).is(this) && liesOnEdge(level, next));
	}

	private static boolean liesOnEdge(final LevelReader level, final BlockPos pos) {
		return Direction.Plane.HORIZONTAL.stream().anyMatch(side -> level.getBlockState(pos.relative(side)).isFaceSturdy(level, pos.relative(side), side.getOpposite()));
	}

	@Override
	protected BlockState updateShape(final BlockState state, final LevelReader level, final ScheduledTickAccess ticks, final BlockPos pos, final Direction direction,
		final BlockPos neighbourPos, final BlockState neighbour, final RandomSource random) {
		if (!state.canSurvive(level, pos)) {
			return Blocks.AIR.defaultBlockState();
		}

		if (!liesOnEdge(level, pos)) {
			// What leaned on this one may have lost its hold, and does not hear about it.
			Direction.Plane.HORIZONTAL.stream().map(pos::relative).filter(next -> level.getBlockState(next).is(this)).forEach(next -> ticks.scheduleTick(next.immutable(), this, 1));
		}

		return super.updateShape(state, level, ticks, pos, direction, neighbourPos, neighbour, random);
	}

	@Override
	protected void tick(final BlockState state, final ServerLevel level, final BlockPos pos, final RandomSource random) {
		if (!state.canSurvive(level, pos)) {
			level.destroyBlock(pos, true);
		}
	}

	/** Animals take it for solid ground. */
	@Override
	protected boolean isPathfindable(final BlockState state, final PathComputationType type) {
		return false;
	}

	@Override
	protected InteractionResult useItemOn(final ItemStack held, final BlockState state, final Level level, final BlockPos pos, final Player player, final InteractionHand hand, final BlockHitResult hit) {
		return !held.isEmpty() && level.getBlockEntity(pos) instanceof TrapBlockEntity trap && trap.use(player, held).consumesAction()
			? InteractionResult.SUCCESS : InteractionResult.TRY_WITH_EMPTY_HAND;
	}

	@Override
	protected InteractionResult useWithoutItem(final BlockState state, final Level level, final BlockPos pos, final Player player, final BlockHitResult hit) {
		return level.getBlockEntity(pos) instanceof TrapBlockEntity trap ? trap.use(player, player.getMainHandItem()) : InteractionResult.PASS;
	}

	@Override
	public BlockEntity newBlockEntity(final BlockPos pos, final BlockState state) {
		return new TrapBlockEntity(pos, state);
	}

	@Override
	protected VoxelShape getShape(final BlockState state, final BlockGetter level, final BlockPos pos, final CollisionContext context) {
		return SHAPE;
	}
}
