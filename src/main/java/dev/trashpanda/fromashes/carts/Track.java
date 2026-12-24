package dev.trashpanda.fromashes.carts;

import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.Vec3i;
import net.minecraft.world.entity.vehicle.minecart.AbstractMinecart;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.BaseRailBlock;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.properties.RailShape;
import org.jspecify.annotations.Nullable;

import java.util.ArrayList;
import java.util.List;

/** Finds the way along rails, around corners and over slopes. */
final class Track {
	/** The last rail of a piece of track and the way it leads on. */
	record End(BlockPos pos, Direction onward) {
	}

	private Track() {
	}

	static RailShape shape(final BlockState rail) {
		return rail.getValue(((BaseRailBlock) rail.getBlock()).getShapeProperty());
	}

	/** Both ways a rail leads, without up and down. */
	static List<Direction> exits(final BlockState rail) {
		var exits = AbstractMinecart.exits(shape(rail));
		return List.of(horizontal(exits.getFirst()), horizontal(exits.getSecond()));
	}

	private static Direction horizontal(final Vec3i exit) {
		return exit.getX() != 0 ? exit.getX() > 0 ? Direction.EAST : Direction.WEST : exit.getZ() > 0 ? Direction.SOUTH : Direction.NORTH;
	}

	/** The rail that follows in a direction, if it leads back here. */
	static @Nullable BlockPos next(final Level level, final BlockPos pos, final Direction way) {
		for (int up : new int[]{0, 1, -1}) {
			BlockPos next = pos.relative(way).above(up);
			BlockState state = level.getBlockState(next);
			if (BaseRailBlock.isRail(state) && exits(state).contains(way.getOpposite())) {
				return next;
			}
		}

		return null;
	}

	/** Follows the track that starts with an exit of this rail. */
	static End follow(final Level level, final BlockPos start, final Direction first, final int most, final List<BlockPos> passed) {
		BlockPos pos = start;
		Direction way = first;
		for (int i = 0; i < most; i++) {
			BlockPos next = next(level, pos, way);
			if (next == null || next.equals(start)) {
				break;
			}

			passed.add(next);
			Direction back = way.getOpposite();
			List<Direction> exits = exits(level.getBlockState(next));
			way = exits.getFirst() == back ? exits.getLast() : exits.getFirst();
			pos = next;
		}

		return new End(pos, way);
	}

	/** A rail and what is connected to it, the nearest first. */
	static List<BlockPos> connected(final Level level, final BlockPos start, final int most) {
		List<BlockPos> one = new ArrayList<>();
		List<BlockPos> other = new ArrayList<>();
		List<Direction> exits = exits(level.getBlockState(start));
		follow(level, start, exits.getFirst(), most, one);
		follow(level, start, exits.getLast(), most, other);
		List<BlockPos> all = new ArrayList<>(List.of(start));
		for (int i = 0; i < Math.max(one.size(), other.size()); i++) {
			for (List<BlockPos> side : List.of(one, other)) {
				if (i < side.size() && !all.contains(side.get(i)) && all.size() < most) {
					all.add(side.get(i));
				}
			}
		}

		return all;
	}
}
