package dev.trashpanda.fromashes.baskets;

import dev.trashpanda.fromashes.core.BlockNoises;
import dev.trashpanda.fromashes.core.CuttingTools;
import net.minecraft.core.BlockPos;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.tags.FluidTags;
import net.minecraft.util.RandomSource;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.BlockGetter;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.LevelReader;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.VegetationBlock;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.StateDefinition;
import net.minecraft.world.level.block.state.properties.BlockStateProperties;
import net.minecraft.world.level.block.state.properties.IntegerProperty;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.shapes.CollisionContext;
import net.minecraft.world.phys.shapes.VoxelShape;

/** A willow kept low. Cut to the ground, it sends up new shoots, year after year. */
public final class WillowBlock extends VegetationBlock {
	public static final IntegerProperty AGE = BlockStateProperties.AGE_3;
	public static final int GROWN = 3;
	private static final int SHOOTS = 3;
	private static final int GROWS_ONE_IN = 8;
	private static final int WATER_REACH = 3;

	public WillowBlock(final Properties properties) {
		super(properties);
		this.registerDefaultState(this.stateDefinition.any().setValue(AGE, 0));
	}

	@Override
	protected InteractionResult useItemOn(final ItemStack held, final BlockState state, final Level level, final BlockPos pos, final Player player, final InteractionHand hand, final BlockHitResult hit) {
		if (hand != InteractionHand.MAIN_HAND || state.getValue(AGE) < GROWN) {
			return InteractionResult.PASS;
		}

		boolean sharp = held.is(CuttingTools.TAG);
		if (!sharp && !held.isEmpty()) {
			return InteractionResult.PASS;
		}

		if (level instanceof ServerLevel server) {
			if (sharp) {
				popResource(server, pos, new ItemStack(Baskets.WILLOW_SHOOTS, SHOOTS));
				server.setBlock(pos, state.setValue(AGE, 0), Block.UPDATE_ALL);
				BlockNoises.place(server, pos, this, 0.8F, 1.3F);
				CuttingTools.wear(held, player);
			} else {
				player.sendOverlayMessage(Component.translatable("message.from-ashes.willow.needs_knife"));
			}
		}

		return InteractionResult.SUCCESS;
	}

	@Override
	protected boolean isRandomlyTicking(final BlockState state) {
		return state.getValue(AGE) < GROWN;
	}

	@Override
	protected void randomTick(final BlockState state, final ServerLevel level, final BlockPos pos, final RandomSource random) {
		if (random.nextInt(GROWS_ONE_IN) == 0 && isWet(level, pos)) {
			level.setBlock(pos, state.setValue(AGE, state.getValue(AGE) + 1), Block.UPDATE_CLIENTS);
		}
	}

	private static boolean isWet(final LevelReader level, final BlockPos pos) {
		for (BlockPos near : BlockPos.betweenClosed(pos.offset(-WATER_REACH, -2, -WATER_REACH), pos.offset(WATER_REACH, 0, WATER_REACH))) {
			if (level.getFluidState(near).is(FluidTags.WATER)) {
				return true;
			}
		}

		return false;
	}

	@Override
	protected VoxelShape getShape(final BlockState state, final BlockGetter level, final BlockPos pos, final CollisionContext context) {
		return Block.column(12.0, 0.0, 6.0 + 3.0 * state.getValue(AGE));
	}

	@Override
	protected void createBlockStateDefinition(final StateDefinition.Builder<Block, BlockState> builder) {
		builder.add(AGE);
	}
}
