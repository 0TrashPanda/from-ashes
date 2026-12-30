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
	/** For each number of quarters, going round from the south by way of the west. */
	private static final VoxelShape[] SHAPES = Block.boxes(WHOLE / 2, quarters -> Shapes.or(Block.box(3.5, 0.0, 8.0, 8.0, 4.75, 12.5),
		quarters > 1 ? Block.box(3.5, 0.0, 3.5, 8.0, 4.75, 8.0) : Shapes.empty(),
		quarters > 2 ? Block.box(8.0, 0.0, 3.5, 12.5, 4.75, 8.0) : Shapes.empty(),
		quarters > 3 ? Block.box(8.0, 0.0, 8.0, 12.5, 4.75, 12.5) : Shapes.empty()));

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
		return SHAPES[Math.ceilDiv(state.getValue(PIECES), 2)];
	}

	@Override
	protected void createBlockStateDefinition(final StateDefinition.Builder<Block, BlockState> builder) {
		builder.add(PIECES);
	}
}
