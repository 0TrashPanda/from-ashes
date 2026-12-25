package dev.trashpanda.fromashes.quarry;

import dev.trashpanda.fromashes.geology.GeologyBlocks;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.tags.FluidTags;
import net.minecraft.world.level.BlockGetter;
import net.minecraft.world.level.block.state.BlockState;

import java.util.ArrayDeque;
import java.util.HashMap;
import java.util.HashSet;
import java.util.Map;
import java.util.Queue;
import java.util.Set;

/**
 * The natural rock that a campfire heats. The heat goes three blocks far, through air and through natural rock, but never below the fire. Anything that
 * people built stops it, so a hearth of cobble keeps the rock behind it cold.
 *
 * @param rocks where it is
 * @param wet   whether water touches any of it, which takes the heat away
 */
public record HotRock(Set<BlockPos> rocks, boolean wet) {
	public static final int REACH = 3;

	public static HotRock around(final BlockGetter level, final BlockPos fire, final int reach) {
		Set<BlockPos> rocks = new HashSet<>();
		Map<BlockPos, Integer> steps = new HashMap<>(Map.of(fire, 0));
		Queue<BlockPos> next = new ArrayDeque<>(Set.of(fire));
		boolean wet = false;
		while (!next.isEmpty()) {
			BlockPos at = next.remove();
			boolean rock = rocks.contains(at);
			int step = steps.get(at);
			for (Direction way : Direction.values()) {
				BlockPos pos = at.relative(way);
				BlockState state = level.getBlockState(pos);
				if (rock && state.getFluidState().is(FluidTags.WATER)) {
					wet = true;
				}

				if (step == reach || pos.getY() < fire.getY() || steps.containsKey(pos)) {
					continue;
				}

				boolean natural = GeologyBlocks.untouched(state) != null;
				if (natural || state.getFluidState().isEmpty() && state.getCollisionShape(level, pos).isEmpty()) {
					steps.put(pos, step + 1);
					next.add(pos);
					if (natural) {
						rocks.add(pos);
					}
				}
			}
		}

		return new HotRock(rocks, wet);
	}
}
