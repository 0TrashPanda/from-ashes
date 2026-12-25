package dev.trashpanda.fromashes.hides;

import dev.trashpanda.fromashes.youngtrees.PoleBlock;
import dev.trashpanda.fromashes.youngtrees.YoungTrees;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.BlockGetter;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.Vec3;
import org.jspecify.annotations.Nullable;

/**
 * How the large frame is made: stand up four poles, two next to each other and two high, and lash them with cord. Only
 * four that stand by themselves count, so nobody turns the wall of a hut into a frame.
 */
final class Lashing {
	private Lashing() {
	}

	/** Where the lower left quarter goes, and where the flesh side will be: towards who ties the first knot. */
	private record Place(BlockPos lowerLeft, Direction facing) {
	}

	static InteractionResult use(final Player player, final Level level, final InteractionHand hand, final BlockHitResult hit) {
		ItemStack held = player.getItemInHand(hand);
		BlockPos pos = hit.getBlockPos();
		boolean cord = held.is(Hides.LASHES);
		if (hand != InteractionHand.MAIN_HAND || player.isSpectator() || !player.mayBuild() || !cord && !Hides.isLargeHide(held) || !isPost(level, pos)) {
			return InteractionResult.PASS;
		}

		if (level instanceof ServerLevel server) {
			Place place = find(level, pos, player);
			if (place == null) {
				HideBlockEntity.say(player, "four_poles");
			} else if (!cord) {
				HideBlockEntity.say(player, "loose_corners");
			} else {
				LargeFrameBlock.put(level, place.lowerLeft, place.facing);
				if (level.getBlockEntity(place.lowerLeft) instanceof LargeHideBlockEntity hide) {
					hide.lash(server, player, held, LargeFrameBlock.quarter(level.getBlockState(pos)));
				}
			}
		}

		return InteractionResult.SUCCESS;
	}

	/** One pole, standing up. */
	private static boolean isPost(final BlockGetter level, final BlockPos pos) {
		BlockState state = level.getBlockState(pos);
		return state.is(YoungTrees.POLES) && state.getValue(PoleBlock.AXIS) == Direction.Axis.Y && !state.getValue(PoleBlock.TWO);
	}

	private static @Nullable Place find(final Level level, final BlockPos pos, final Player player) {
		Direction looking = player.getDirection();
		for (Direction through : new Direction[]{looking, looking.getClockWise()}) {
			Vec3 from = player.position().subtract(Vec3.atCenterOf(pos));
			boolean before = from.x * through.getStepX() + from.z * through.getStepZ() <= 0.0;
			Direction facing = before ? through.getOpposite() : through;
			for (int quarter = 0; quarter < Quarters.COUNT; quarter++) {
				BlockPos lowerLeft = pos.relative(facing.getClockWise(), Quarters.isRight(quarter) ? 1 : 0).below(Quarters.isUpper(quarter) ? 1 : 0);
				if (standAlone(level, lowerLeft, facing)) {
					return new Place(lowerLeft, facing);
				}
			}
		}

		return null;
	}

	/** Whether four posts stand here and no more next to them, above or below. */
	private static boolean standAlone(final BlockGetter level, final BlockPos lowerLeft, final Direction facing) {
		for (int right = -1; right <= 2; right++) {
			for (int up = -1; up <= 2; up++) {
				boolean outsideAcross = right < 0 || right > 1;
				boolean outsideUp = up < 0 || up > 1;
				BlockPos pos = lowerLeft.relative(facing.getCounterClockWise(), right).above(up);
				if (!outsideAcross && !outsideUp ? !isPost(level, pos) : outsideAcross != outsideUp && level.getBlockState(pos).is(YoungTrees.POLES)) {
					return false;
				}
			}
		}

		return true;
	}
}
