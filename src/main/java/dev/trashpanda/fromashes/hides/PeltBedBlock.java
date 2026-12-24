package dev.trashpanda.fromashes.hides;

import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.attribute.BedRule;
import net.minecraft.world.attribute.EnvironmentAttribute;
import net.minecraft.world.attribute.EnvironmentAttributes;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.BlockGetter;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.AbstractBedBlock;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.properties.BedPart;
import net.minecraft.world.phys.shapes.CollisionContext;
import net.minecraft.world.phys.shapes.Shapes;
import net.minecraft.world.phys.shapes.VoxelShape;

import java.util.Map;
import java.util.OptionalDouble;

/** Pelts on a heap of dry grass and leaves. You sleep and wake up here as in vanilla's beds of wool. */
public final class PeltBedBlock extends AbstractBedBlock {
	private static final double HEIGHT = 5.0;
	private static final VoxelShape FOOT = Block.column(16.0, 0.0, HEIGHT);
	private static final Map<Direction, VoxelShape> HEAD = Shapes.rotateHorizontal(Shapes.or(FOOT, Block.box(2.0, HEIGHT, 1.0, 14.0, 7.0, 6.0)));

	public PeltBedBlock(final Properties properties) {
		super(properties);
	}

	@Override
	protected VoxelShape getShape(final BlockState state, final BlockGetter level, final BlockPos pos, final CollisionContext context) {
		return state.getValue(PART) == BedPart.HEAD ? HEAD.get(state.getValue(FACING)) : FOOT;
	}

	/** You lie on the pelts, not on top of the rolled up one under your head. */
	@Override
	public OptionalDouble getSleepHeight(final BlockState state, final Level level, final BlockPos pos) {
		return state.is(this) ? OptionalDouble.of(HEIGHT / 16.0) : OptionalDouble.empty();
	}

	@Override
	protected EnvironmentAttribute<BedRule> getBedEnvironmentAttribute() {
		return EnvironmentAttributes.BED_RULE;
	}

	/** Where vanilla's beds explode, this one only falls apart. */
	@Override
	protected InteractionResult destroyOnUse(final BlockState state, final Level level, final BlockPos pos, final Player player) {
		level.destroyBlock(pos, true, player);
		return InteractionResult.SUCCESS_SERVER;
	}

	@Override
	protected void destroyOnLeave(final Level level, final BlockPos pos) {
	}
}
