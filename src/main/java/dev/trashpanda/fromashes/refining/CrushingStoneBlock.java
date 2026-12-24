package dev.trashpanda.fromashes.refining;

import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.BlockGetter;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.BaseEntityBlock;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.shapes.CollisionContext;
import net.minecraft.world.phys.shapes.Shapes;
import net.minecraft.world.phys.shapes.VoxelShape;

/** A hollowed stone. Lay chunks in it, strike them with a hammer, then pick the mineral out with an empty hand. Copper is beaten flat on it. */
public final class CrushingStoneBlock extends BaseEntityBlock {
	private static final VoxelShape SHAPE = Shapes.or(
		Block.box(1.0, 0.0, 1.0, 15.0, 4.0, 15.0),
		Block.box(1.0, 4.0, 1.0, 15.0, 6.0, 3.0), Block.box(1.0, 4.0, 13.0, 15.0, 6.0, 15.0),
		Block.box(1.0, 4.0, 3.0, 3.0, 6.0, 13.0), Block.box(13.0, 4.0, 3.0, 15.0, 6.0, 13.0));

	public CrushingStoneBlock(final Properties properties) {
		super(properties);
	}

	@Override
	protected InteractionResult useItemOn(final ItemStack held, final BlockState state, final Level level, final BlockPos pos, final Player player, final InteractionHand hand, final BlockHitResult hit) {
		if (!(level.getBlockEntity(pos) instanceof CrushingStoneBlockEntity stone)) {
			return InteractionResult.PASS;
		}

		if (held.isEmpty()) {
			return hand == InteractionHand.MAIN_HAND ? InteractionResult.TRY_WITH_EMPTY_HAND : InteractionResult.PASS;
		}

		if (!CrushingStoneBlockEntity.isHammer(held) && !CrushingStoneBlockEntity.belongsHere(held)) {
			return InteractionResult.PASS;
		}

		if (level instanceof ServerLevel server && player instanceof ServerPlayer serverPlayer) {
			if (CrushingStoneBlockEntity.isHammer(held)) {
				stone.strike(server, serverPlayer, held, hand);
			} else {
				stone.lay(server, serverPlayer, held);
			}
		}

		return InteractionResult.SUCCESS;
	}

	@Override
	protected InteractionResult useWithoutItem(final BlockState state, final Level level, final BlockPos pos, final Player player, final BlockHitResult hit) {
		if (!(level.getBlockEntity(pos) instanceof CrushingStoneBlockEntity stone) || stone.isEmpty()) {
			return InteractionResult.PASS;
		}

		if (level instanceof ServerLevel server && player instanceof ServerPlayer serverPlayer) {
			if (player.isSecondaryUseActive()) {
				stone.takeAll(server, serverPlayer);
			} else {
				stone.pick(server, serverPlayer);
			}
		}

		return InteractionResult.SUCCESS;
	}

	@Override
	public BlockEntity newBlockEntity(final BlockPos pos, final BlockState state) {
		return new CrushingStoneBlockEntity(pos, state);
	}

	@Override
	protected VoxelShape getShape(final BlockState state, final BlockGetter level, final BlockPos pos, final CollisionContext context) {
		return SHAPE;
	}
}
