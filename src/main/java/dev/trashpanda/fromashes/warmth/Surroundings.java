package dev.trashpanda.fromashes.warmth;

import dev.trashpanda.fromashes.core.Ashes;
import dev.trashpanda.fromashes.core.FireStates;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.tags.TagKey;
import net.minecraft.world.level.ClipContext;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.properties.BlockStateProperties;
import net.minecraft.world.level.levelgen.Heightmap;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.HitResult;
import net.minecraft.world.phys.Vec3;

/** Looks around a player for walls and fires. */
final class Surroundings {
	/** Open fires: sitting next to one is enough on a winter night. */
	static final TagKey<Block> STRONG_HEAT = Ashes.blockTag("strong_heat");
	/** Things that mostly keep their heat to themselves. */
	static final TagKey<Block> WEAK_HEAT = Ashes.blockTag("weak_heat");
	/** Too soft for a wall, but the wind does not get past while it hangs shut. */
	private static final TagKey<Block> KEEPS_WIND_OUT = Ashes.blockTag("keeps_wind_out");
	private static final float STRONG = 26.0F;
	private static final float WEAK = 9.0F;
	private static final float MOST_HEAT = 34.0F;
	/** Every extra fire helps less than the first. */
	private static final float EXTRA_FIRES = 0.25F;
	private static final int REACH = (int) WarmthMath.HEAT_REACH;
	private static final int WALL_DISTANCE = 7;

	private Surroundings() {
	}

	/** The share of directions, the sky included, that something solid closes off. */
	static float shelter(final ServerLevel level, final BlockPos pos) {
		// The same test as rain uses, so glass keeps the cold out as well.
		boolean roofed = level.getHeight(Heightmap.Types.MOTION_BLOCKING, pos.getX(), pos.getZ()) > pos.getY();
		float closed = roofed ? 2.0F : 0.0F;
		BlockPos.MutableBlockPos cursor = new BlockPos.MutableBlockPos();
		for (Direction direction : Direction.Plane.HORIZONTAL) {
			for (int distance = 1; distance <= WALL_DISTANCE; distance++) {
				cursor.setWithOffset(pos, direction.getStepX() * distance, 0, direction.getStepZ() * distance);
				BlockState state = level.getBlockState(cursor);
				if (state.isFaceSturdy(level, cursor, direction.getOpposite()) || state.is(KEEPS_WIND_OUT) && !state.getValueOrElse(BlockStateProperties.OPEN, false)) {
					closed++;
					break;
				}
			}
		}

		return closed / 6.0F;
	}

	static float heat(final ServerLevel level, final ServerPlayer player) {
		Vec3 body = player.position().add(0.0, player.getBbHeight() * 0.5, 0.0);
		BlockPos center = BlockPos.containing(body);
		float best = 0.0F;
		float total = 0.0F;
		for (BlockPos pos : BlockPos.betweenClosed(center.offset(-REACH, -3, -REACH), center.offset(REACH, 3, REACH))) {
			float strength = strength(level, pos, level.getBlockState(pos));
			if (strength == 0.0F) {
				continue;
			}

			float heat = WarmthMath.heatAt(strength, Vec3.atCenterOf(pos).distanceTo(body));
			if (heat > 0.0F && reaches(level, player, pos, body)) {
				best = Math.max(best, heat);
				total += heat;
			}
		}

		return Math.min(MOST_HEAT, best + (total - best) * EXTRA_FIRES);
	}

	private static float strength(final ServerLevel level, final BlockPos pos, final BlockState state) {
		if (state.isAir()) {
			return 0.0F;
		}

		if (FireStates.glows(state)) {
			return WEAK;
		}

		if (!state.getValueOrElse(BlockStateProperties.LIT, true)) {
			return Warmth.staysWarm(level, pos, state) ? WEAK : 0.0F;
		}

		return state.is(STRONG_HEAT) ? STRONG * FireStates.heat(state) : state.is(WEAK_HEAT) ? WEAK : 0.0F;
	}

	/** Heat does not go through walls. */
	private static boolean reaches(final ServerLevel level, final ServerPlayer player, final BlockPos source, final Vec3 body) {
		BlockHitResult hit = level.clip(new ClipContext(body, Vec3.atCenterOf(source), ClipContext.Block.COLLIDER, ClipContext.Fluid.NONE, player));
		return hit.getType() == HitResult.Type.MISS || hit.getBlockPos().equals(source);
	}
}
