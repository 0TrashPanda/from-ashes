package dev.trashpanda.fromashes.hides;

import net.minecraft.core.BlockPos;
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
import net.minecraft.world.phys.shapes.CollisionContext;
import net.minecraft.world.phys.shapes.VoxelShape;

import java.util.OptionalDouble;

/** Leaves, grass or needles in a heap, for the first night. By morning it is flat and scattered, and nobody wakes up here after dying. */
public final class LeafBedBlock extends AbstractBedBlock {
	private static final double HEIGHT = 3.0;
	private static final VoxelShape SHAPE = Block.column(16.0, 0.0, HEIGHT);

	public LeafBedBlock(final Properties properties) {
		super(properties);
	}

	@Override
	protected VoxelShape getShape(final BlockState state, final BlockGetter level, final BlockPos pos, final CollisionContext context) {
		return SHAPE;
	}

	@Override
	public OptionalDouble getSleepHeight(final BlockState state, final Level level, final BlockPos pos) {
		return state.is(this) ? OptionalDouble.of(HEIGHT / 16.0) : OptionalDouble.empty();
	}

	/** The rule of vanilla's straw bed: one night, and it never becomes the place where you wake up. */
	@Override
	protected EnvironmentAttribute<BedRule> getBedEnvironmentAttribute() {
		return EnvironmentAttributes.STRAW_BED_RULE;
	}

	@Override
	protected InteractionResult destroyOnUse(final BlockState state, final Level level, final BlockPos pos, final Player player) {
		level.destroyBlock(pos, true, player);
		return InteractionResult.SUCCESS_SERVER;
	}

	@Override
	protected void destroyOnLeave(final Level level, final BlockPos pos) {
		level.destroyBlock(pos, false);
	}
}
