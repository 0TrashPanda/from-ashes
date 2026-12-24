package dev.trashpanda.fromashes.traps;

import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.util.RandomSource;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.level.BlockGetter;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.LevelReader;
import net.minecraft.world.level.ScheduledTickAccess;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.shapes.CollisionContext;
import net.minecraft.world.phys.shapes.VoxelShape;

/** Sharpened sticks for the bottom of a pit. */
public final class StakesBlock extends Block {
	private static final VoxelShape SHAPE = Block.box(1.0, 0.0, 1.0, 15.0, 9.0, 15.0);
	/** Stepping down onto them is no fall. */
	private static final double HARMLESS = 0.9;
	private static final float BREAKS = 0.3F;

	public StakesBlock(final Properties properties) {
		super(properties);
	}

	static float damage(final double fall) {
		return fall < HARMLESS ? 0.0F : (float) (4.0 + 5.0 * fall);
	}

	@Override
	public void fallOn(final Level level, final BlockState state, final BlockPos pos, final Entity entity, final double fallDistance) {
		super.fallOn(level, state, pos, entity, fallDistance);
		float damage = damage(fallDistance);
		if (damage > 0.0F && entity instanceof LivingEntity && level instanceof ServerLevel server
			&& entity.hurtServer(server, server.damageSources().source(Traps.STAKES_DAMAGE), damage) && server.getRandom().nextFloat() < BREAKS) {
			server.destroyBlock(pos, false);
		}
	}

	@Override
	protected boolean canSurvive(final BlockState state, final LevelReader level, final BlockPos pos) {
		return level.getBlockState(pos.below()).isFaceSturdy(level, pos.below(), Direction.UP);
	}

	@Override
	protected BlockState updateShape(final BlockState state, final LevelReader level, final ScheduledTickAccess ticks, final BlockPos pos, final Direction direction,
		final BlockPos neighbourPos, final BlockState neighbour, final RandomSource random) {
		return direction == Direction.DOWN && !state.canSurvive(level, pos) ? Blocks.AIR.defaultBlockState()
			: super.updateShape(state, level, ticks, pos, direction, neighbourPos, neighbour, random);
	}

	@Override
	protected VoxelShape getShape(final BlockState state, final BlockGetter level, final BlockPos pos, final CollisionContext context) {
		return SHAPE;
	}
}
