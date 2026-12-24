package dev.trashpanda.fromashes.pottery;

import dev.trashpanda.fromashes.core.BlockNoises;
import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.util.Prediction;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.BlockGetter;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.StateDefinition;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.shapes.CollisionContext;
import net.minecraft.world.phys.shapes.VoxelShape;

/** A finished pot in the ashes, waiting to be picked up. */
public final class FiredBlock extends Block {
	public FiredBlock(final Properties properties) {
		super(properties);
		this.registerDefaultState(this.stateDefinition.any().setValue(UnfiredBlock.SHAPE, Shape.BOWL));
	}

	static VoxelShape outline(final Shape shape) {
		return switch (shape) {
			case BOWL -> Block.box(4.0, 0.0, 4.0, 12.0, 5.0, 12.0);
			case JUG -> Block.box(4.0, 0.0, 4.0, 12.0, 11.0, 12.0);
			case POT -> Block.box(2.0, 0.0, 2.0, 14.0, 10.0, 14.0);
			case JAR -> Block.box(3.0, 0.0, 3.0, 13.0, 15.0, 13.0);
		};
	}

	@Override
	protected InteractionResult useWithoutItem(final BlockState state, final Level level, final BlockPos pos, final Player player, final BlockHitResult hit) {
		if (level instanceof ServerLevel server) {
			player.getInventory().placeItemBackInInventory(new ItemStack(Pottery.fired(state.getValue(UnfiredBlock.SHAPE))), Prediction.SERVER_ONLY);
			server.removeBlock(pos, false);
			BlockNoises.place(server, pos, Blocks.DECORATED_POT, 0.6F, 1.3F);
		}

		return InteractionResult.SUCCESS;
	}

	@Override
	protected VoxelShape getShape(final BlockState state, final BlockGetter level, final BlockPos pos, final CollisionContext context) {
		return outline(state.getValue(UnfiredBlock.SHAPE));
	}

	@Override
	protected void createBlockStateDefinition(final StateDefinition.Builder<Block, BlockState> builder) {
		builder.add(UnfiredBlock.SHAPE);
	}
}
