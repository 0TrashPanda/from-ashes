package dev.trashpanda.fromashes.whetstone;

import dev.trashpanda.fromashes.core.Hints;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.util.RandomSource;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.BlockGetter;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.LevelReader;
import net.minecraft.world.level.ScheduledTickAccess;
import net.minecraft.world.level.block.BaseEntityBlock;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.HorizontalDirectionalBlock;
import net.minecraft.world.level.block.Mirror;
import net.minecraft.world.level.block.Rotation;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.StateDefinition;
import net.minecraft.world.level.block.state.properties.EnumProperty;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.shapes.CollisionContext;
import net.minecraft.world.phys.shapes.VoxelShape;

/**
 * A wet boulder. Use an item on it to choose a shape, hold use to grind, sneak with an empty hand to take the work back.
 * It dries out when the water is gone.
 */
public class WhetstoneBlock extends BaseEntityBlock {
	public static final EnumProperty<Direction> FACING = HorizontalDirectionalBlock.FACING;

	public WhetstoneBlock(final Properties properties) {
		super(properties);
		this.registerDefaultState(this.stateDefinition.any().setValue(FACING, Direction.NORTH));
	}

	@Override
	protected BlockState rotate(final BlockState state, final Rotation rotation) {
		return state.setValue(FACING, rotation.rotate(state.getValue(FACING)));
	}

	@Override
	protected BlockState mirror(final BlockState state, final Mirror mirror) {
		return state.rotate(mirror.getRotation(state.getValue(FACING)));
	}

	@Override
	protected void createBlockStateDefinition(final StateDefinition.Builder<Block, BlockState> builder) {
		builder.add(FACING);
	}

	@Override
	protected VoxelShape getShape(final BlockState state, final BlockGetter level, final BlockPos pos, final CollisionContext context) {
		return FlatBoulderBlock.SHAPE;
	}

	@Override
	public BlockEntity newBlockEntity(final BlockPos pos, final BlockState state) {
		return new WhetstoneBlockEntity(pos, state);
	}

	@Override
	protected BlockState updateShape(final BlockState state, final LevelReader level, final ScheduledTickAccess ticks, final BlockPos pos, final Direction direction, final BlockPos neighbourPos, final BlockState neighbour, final RandomSource random) {
		return FlatBoulderBlock.waterSide(level, pos) == null
			? Whetstones.FLAT_BOULDER.defaultBlockState().setValue(FACING, state.getValue(FACING))
			: super.updateShape(state, level, ticks, pos, direction, neighbourPos, neighbour, random);
	}

	@Override
	protected InteractionResult useItemOn(final ItemStack held, final BlockState state, final Level level, final BlockPos pos, final Player player, final InteractionHand hand, final BlockHitResult hit) {
		if (!(level instanceof ServerLevel serverLevel) || !(player instanceof ServerPlayer serverPlayer)) {
			return InteractionResult.SUCCESS;
		}

		if (!(level.getBlockEntity(pos) instanceof WhetstoneBlockEntity whetstone)) {
			return InteractionResult.PASS;
		}

		if (whetstone.isWorking()) {
			whetstone.stroke(serverLevel, serverPlayer);
			return InteractionResult.SUCCESS;
		}

		if (hand == InteractionHand.MAIN_HAND && Sharpening.isWorn(held)) {
			whetstone.sharpen(serverLevel, serverPlayer, held);
			return InteractionResult.SUCCESS;
		}

		var recipes = Whetstones.recipesFor(serverLevel, held);
		if (recipes.isEmpty() || hand != InteractionHand.MAIN_HAND) {
			if (hand == InteractionHand.MAIN_HAND) {
				Hints.sayUnfit(player, held, held.isEmpty() ? "whetstone.empty" : "whetstone.unfit");
			}

			return InteractionResult.PASS;
		}

		if (recipes.size() == 1) {
			whetstone.start(serverPlayer, recipes.getFirst());
		} else {
			serverPlayer.openDialog(WhetstoneDialog.create(pos, held, recipes));
		}

		return InteractionResult.SUCCESS;
	}

	@Override
	protected InteractionResult useWithoutItem(final BlockState state, final Level level, final BlockPos pos, final Player player, final BlockHitResult hit) {
		if (!(level.getBlockEntity(pos) instanceof WhetstoneBlockEntity whetstone)) {
			return InteractionResult.PASS;
		}

		if (level instanceof ServerLevel serverLevel && player instanceof ServerPlayer serverPlayer && whetstone.isWorking()) {
			if (player.isSecondaryUseActive()) {
				whetstone.takeBack(serverPlayer);
			} else {
				whetstone.stroke(serverLevel, serverPlayer);
			}
		}

		return InteractionResult.SUCCESS;
	}
}
