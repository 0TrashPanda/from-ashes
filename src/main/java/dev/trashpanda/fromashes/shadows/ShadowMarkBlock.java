package dev.trashpanda.fromashes.shadows;

import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.util.Prediction;
import net.minecraft.util.RandomSource;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.BlockGetter;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.LevelReader;
import net.minecraft.world.level.ScheduledTickAccess;
import net.minecraft.world.level.block.BaseEntityBlock;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.RenderShape;
import net.minecraft.world.level.block.SupportType;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.shapes.CollisionContext;
import net.minecraft.world.phys.shapes.VoxelShape;

/** A loose rock that somebody laid down with care, to remember a spot. */
public final class ShadowMarkBlock extends BaseEntityBlock {
	public ShadowMarkBlock(final Properties properties) {
		super(properties);
	}

	@Override
	public BlockEntity newBlockEntity(final BlockPos pos, final BlockState state) {
		return new ShadowMarkBlockEntity(pos, state);
	}

	@Override
	protected InteractionResult useWithoutItem(final BlockState state, final Level level, final BlockPos pos, final Player player, final BlockHitResult hit) {
		if (!player.mayBuild() || !(level.getBlockEntity(pos) instanceof ShadowMarkBlockEntity mark)) {
			return InteractionResult.PASS;
		}

		if (!level.isClientSide()) {
			player.getInventory().placeItemBackInInventory(mark.take(), Prediction.SERVER_ONLY);
			level.removeBlock(pos, false);
			level.playSound(null, pos, SoundEvents.ITEM_PICKUP, SoundSource.PLAYERS, 0.2F, 1.6F);
		}

		return InteractionResult.SUCCESS;
	}

	@Override
	protected boolean canSurvive(final BlockState state, final LevelReader level, final BlockPos pos) {
		return level.getBlockState(pos.below()).isFaceSturdy(level, pos.below(), Direction.UP, SupportType.RIGID);
	}

	@Override
	protected BlockState updateShape(final BlockState state, final LevelReader level, final ScheduledTickAccess ticks, final BlockPos pos, final Direction direction,
		final BlockPos neighbourPos, final BlockState neighbour, final RandomSource random) {
		return direction == Direction.DOWN && !state.canSurvive(level, pos) ? Blocks.AIR.defaultBlockState()
			: super.updateShape(state, level, ticks, pos, direction, neighbourPos, neighbour, random);
	}

	@Override
	protected VoxelShape getShape(final BlockState state, final BlockGetter level, final BlockPos pos, final CollisionContext context) {
		int x = 8;
		int z = 8;
		if (level.getBlockEntity(pos) instanceof ShadowMarkBlockEntity mark) {
			x = mark.x();
			z = mark.z();
		}

		return Block.box(Math.max(0, x - 2), 0.0, Math.max(0, z - 2), Math.min(16, x + 3), 2.0, Math.min(16, z + 3));
	}

	/** The renderer draws the rock, because only that knows the spot. */
	@Override
	protected RenderShape getRenderShape(final BlockState state) {
		return RenderShape.INVISIBLE;
	}
}
