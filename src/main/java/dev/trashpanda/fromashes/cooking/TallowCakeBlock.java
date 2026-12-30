package dev.trashpanda.fromashes.cooking;

import dev.trashpanda.fromashes.core.CuttingTools;
import dev.trashpanda.fromashes.core.Hints;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.util.Prediction;
import net.minecraft.util.RandomSource;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.BlockGetter;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.LevelReader;
import net.minecraft.world.level.ScheduledTickAccess;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.StateDefinition;
import net.minecraft.world.level.block.state.properties.IntegerProperty;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.shapes.CollisionContext;
import net.minecraft.world.phys.shapes.Shapes;
import net.minecraft.world.phys.shapes.VoxelShape;

/** Tallow in the shape of the pot it set in. Pieces are cut off it, so you see how much is left. */
public final class TallowCakeBlock extends Block {
	static final int WHOLE = 8;
	public static final IntegerProperty PIECES = IntegerProperty.create("pieces", 1, WHOLE);
	/** Where the knife goes: four strips from the west, each in two halves, the southern one first. */
	private static final double[] CUTS = {3.0, 6.0, 8.0, 10.0, 13.0};
	private static final VoxelShape[] SHAPES = Block.boxes(WHOLE, pieces -> {
		int gone = WHOLE - pieces;
		return pieces == 0 ? Shapes.empty() : Shapes.or(Block.box(CUTS[gone / 2], 0.0, 3.0, 13.0, 5.0, 8.0),
			pieces == 1 ? Shapes.empty() : Block.box(CUTS[(gone + 1) / 2], 0.0, 8.0, 13.0, 5.0, 13.0));
	});

	public TallowCakeBlock(final Properties properties) {
		super(properties);
		this.registerDefaultState(this.stateDefinition.any().setValue(PIECES, WHOLE));
	}

	@Override
	protected InteractionResult useItemOn(final ItemStack held, final BlockState state, final Level level, final BlockPos pos, final Player player, final InteractionHand hand, final BlockHitResult hit) {
		if (hand != InteractionHand.MAIN_HAND) {
			return InteractionResult.PASS;
		}

		if (!held.is(CuttingTools.TAG)) {
			Hints.sayUnfit(player, held, "cooking.cut_tallow");
			return InteractionResult.PASS;
		}

		if (level instanceof ServerLevel server) {
			int left = state.getValue(PIECES) - 1;
			if (left > 0) {
				server.setBlock(pos, state.setValue(PIECES, left), Block.UPDATE_ALL);
			} else {
				server.removeBlock(pos, false);
			}

			player.getInventory().placeItemBackInInventory(new ItemStack(Cooking.TALLOW), Prediction.SERVER_ONLY);
			CuttingTools.wear(held, player);
			server.playSound(null, pos, SoundEvents.HONEY_BLOCK_SLIDE, SoundSource.BLOCKS, 0.6F, 0.8F);
		}

		return InteractionResult.SUCCESS;
	}

	@Override
	protected boolean canSurvive(final BlockState state, final LevelReader level, final BlockPos pos) {
		return canSupportCenter(level, pos.below(), Direction.UP);
	}

	@Override
	protected BlockState updateShape(final BlockState state, final LevelReader level, final ScheduledTickAccess ticks, final BlockPos pos, final Direction direction,
		final BlockPos neighbourPos, final BlockState neighbour, final RandomSource random) {
		return direction == Direction.DOWN && !state.canSurvive(level, pos) ? Blocks.AIR.defaultBlockState()
			: super.updateShape(state, level, ticks, pos, direction, neighbourPos, neighbour, random);
	}

	@Override
	protected VoxelShape getShape(final BlockState state, final BlockGetter level, final BlockPos pos, final CollisionContext context) {
		return SHAPES[state.getValue(PIECES)];
	}

	@Override
	protected void createBlockStateDefinition(final StateDefinition.Builder<Block, BlockState> builder) {
		builder.add(PIECES);
	}
}
