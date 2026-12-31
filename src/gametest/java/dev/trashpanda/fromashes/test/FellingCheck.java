package dev.trashpanda.fromashes.test;

import dev.trashpanda.fromashes.youngtrees.FallingTree;
import dev.trashpanda.fromashes.youngtrees.FelledTrunkBlock;
import dev.trashpanda.fromashes.youngtrees.LeaningTree;
import dev.trashpanda.fromashes.youngtrees.LeaningTreeBlockEntity;
import dev.trashpanda.fromashes.youngtrees.Part;
import dev.trashpanda.fromashes.youngtrees.Piece;
import dev.trashpanda.fromashes.youngtrees.Pose;
import dev.trashpanda.fromashes.youngtrees.YoungTree;
import dev.trashpanda.fromashes.youngtrees.YoungTrees;
import dev.trashpanda.fromashes.youngtrees.YoungTrunkBlock;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.tags.BlockTags;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.LeavesBlock;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.shapes.VoxelShape;
import org.jspecify.annotations.Nullable;

import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Set;

/** Fells young trees at once, on any land, and says what is wrong with how they lie. */
final class FellingCheck {
	private static final int ALONG = 9;
	/** A few cliffs in natural land are much higher than those of the tests. */
	static int deep = 24;
	/** Steeper than this an end hangs from its bark, and needs nothing under it. */
	private static final double HANGS = -61.0;

	private FellingCheck() {
	}

	/** A trunk of this height, with a small crown. */
	static void stand(final ServerLevel level, final BlockPos foot, final YoungTree kind, final int height) {
		for (int y = 0; y < height; y++) {
			Part part = y == 0 ? Part.FOOT : y == height - 1 ? Part.TOP : Part.STEM;
			level.setBlock(foot.above(y), YoungTrees.TRUNK.defaultBlockState().setValue(YoungTrunkBlock.KIND, kind).setValue(YoungTrunkBlock.PART, part), Block.UPDATE_CLIENTS | Block.UPDATE_KNOWN_SHAPE);
		}

		level.setBlock(foot.above(height), kind.leaves().defaultBlockState().setValue(LeavesBlock.DISTANCE, 1), Block.UPDATE_CLIENTS | Block.UPDATE_KNOWN_SHAPE);
	}

	/** Cuts it, and does not wait. */
	static @Nullable String fell(final ServerLevel level, final BlockPos foot, final Direction away) {
		int length = 0;
		while (level.getBlockState(foot.above(length)).is(YoungTrees.TRUNK)) {
			length++;
		}

		around(level, foot, ItemEntity.class).forEach(ItemEntity::discard);
		YoungTrees.topple(level, foot, away);
		return settled(level, foot, length);
	}

	private static @Nullable String settled(final ServerLevel level, final BlockPos foot, final int length) {
		finish(level, foot);
		return odd(level, foot, length);
	}

	/** What held it is gone. */
	static @Nullable String look(final ServerLevel level, final BlockPos foot) {
		int length = 0;
		for (BlockPos pos : area(foot)) {
			BlockState state = level.getBlockState(pos);
			if ((state.is(YoungTrees.LEANING) || state.is(YoungTrees.FELLED)) && isOf(level, foot, pos)) {
				length = Math.max(length, level.getBlockEntity(pos) instanceof LeaningTreeBlockEntity block && block.tree() != null ? block.tree().pieces().size() : 0);
				length = state.is(YoungTrees.FELLED) && length == 0 ? row(level, foot).size() : length;
				state.tick(level, pos, level.getRandom());
			}
		}

		return settled(level, foot, length);
	}

	private static List<BlockPos> area(final BlockPos foot) {
		return BlockPos.betweenClosedStream(foot.offset(-ALONG, -deep, -ALONG), foot.offset(ALONG, ALONG, ALONG)).map(BlockPos::immutable).toList();
	}

	private static <T extends Entity> List<T> around(final ServerLevel level, final BlockPos foot, final Class<T> type) {
		return level.getEntitiesOfClass(type, new AABB(foot).inflate(ALONG, deep, ALONG));
	}

	private static void finish(final ServerLevel level, final BlockPos foot) {
		for (int i = 0; i < 300; i++) {
			List<FallingTree> falling = around(level, foot, FallingTree.class);
			if (falling.isEmpty()) {
				return;
			}

			falling.forEach(FallingTree::tick);
		}
	}

	private static List<BlockPos> row(final ServerLevel level, final BlockPos foot) {
		return area(foot).stream().filter(pos -> level.getBlockState(pos).is(YoungTrees.FELLED) && isOf(level, foot, pos)).toList();
	}

	/** Other trees may lie near it. */
	private static boolean isOf(final ServerLevel level, final BlockPos foot, final BlockPos pos) {
		if (level.getBlockEntity(pos) instanceof LeaningTreeBlockEntity block) {
			return block.tree() != null && block.tree().foot().atY(0).equals(foot.atY(0));
		}

		BlockState state = level.getBlockState(pos);
		Direction to = state.is(YoungTrees.FELLED) ? state.getValue(FelledTrunkBlock.FACING) : Direction.UP;
		int out = (pos.getX() - foot.getX()) * to.getStepX() + (pos.getZ() - foot.getZ()) * to.getStepZ();
		return out > 0 && out < 7 && foot.relative(to, out).atY(0).equals(pos.atY(0));
	}

	static @Nullable LeaningTree leaning(final ServerLevel level, final BlockPos foot) {
		for (BlockPos pos : area(foot)) {
			if (level.getBlockEntity(pos) instanceof LeaningTreeBlockEntity block && isOf(level, foot, pos)) {
				return block.tree();
			}
		}

		return null;
	}

	/** What is wrong, or null. */
	private static @Nullable String odd(final ServerLevel level, final BlockPos foot, final int length) {
		if (!around(level, foot, FallingTree.class).isEmpty()) {
			return "it falls for ever";
		}

		Set<LeaningTree> trees = new HashSet<>();
		List<ItemStack> gives = new ArrayList<>();
		List<BlockPos> flat = row(level, foot);
		for (BlockPos pos : area(foot)) {
			BlockState state = level.getBlockState(pos);
			if ((state.is(YoungTrees.LEANING) || state.is(YoungTrees.FELLED)) && isOf(level, foot, pos)) {
				gives.addAll(Block.getDrops(state, level, pos, level.getBlockEntity(pos), null, ItemStack.EMPTY));
				if (level.getBlockEntity(pos) instanceof LeaningTreeBlockEntity block) {
					trees.add(block.tree());
				}
			}
		}

		int poles = gives.stream().filter(stack -> stack.is(YoungTrees.POLE)).mapToInt(ItemStack::getCount).sum();
		if (trees.size() + (flat.isEmpty() ? 0 : 1) != 1) {
			return "it is " + trees.size() + " leaning trees and " + flat.size() + " flat pieces, with " + around(level, foot, ItemEntity.class).stream().map(item -> item.getItem().toString()).toList()
				+ " in " + area(foot).stream().filter(pos -> pos.distManhattan(foot) < 7 && level.getBlockState(pos).is(YoungTrees.LEANING)).map(pos -> pos.subtract(foot).toShortString()).toList();
		}

		if (poles != length || around(level, foot, ItemEntity.class).stream().anyMatch(item -> item.getItem().is(YoungTrees.POLE))) {
			return "it gives " + poles + " poles of " + length;
		}

		if (trees.isEmpty()) {
			Direction to = level.getBlockState(flat.getFirst()).getValue(FelledTrunkBlock.FACING);
			long carried = flat.stream().filter(pos -> holds(level, pos.below())).count();
			return flat.size() != length || flat.stream().anyMatch(pos -> pos.getY() != flat.getFirst().getY()) ? "its flat pieces are not in one row" : 2 * carried < length ? "it lies on air to " + to : null;
		}

		LeaningTree tree = trees.iterator().next();
		String wrong = odd(level, tree);
		return wrong == null ? null : wrong + " as " + tree.to() + " " + tree.pose();
	}

	private static boolean holds(final ServerLevel level, final BlockPos pos) {
		BlockState state = level.getBlockState(pos);
		return !state.getFluidState().isEmpty() || !state.getCollisionShape(level, pos).isEmpty();
	}

	private static @Nullable String odd(final ServerLevel level, final LeaningTree tree) {
		Pose pose = tree.pose();
		int length = tree.pieces().size();
		double first = -1.0;
		double last = -1.0;
		for (double along = 0.2; along <= length - 0.05; along += 0.03) {
			double middle = tree.pieces().get(Math.min(length - 1, (int) along)).radius();
			for (double up : new double[]{0.1, middle, 2.0 * middle - 0.07}) {
				double x = pose.x(along, up);
				double y = pose.y(along, up);
				if (x >= 1.0 && isIn(level, tree, x, y, false)) {
					return "goes into " + level.getBlockState(at(tree, x, y)) + " at " + x + " " + y;
				}
			}

			boolean end = along + 0.09 > length;
			if (isIn(level, tree, pose.x(along, -0.08), pose.y(along, -0.08), true) || end && (isIn(level, tree, pose.x(length + 0.08, -0.1), pose.y(length + 0.08, -0.1), true)
				|| isIn(level, tree, pose.x(length + 0.08, middle), pose.y(length + 0.08, middle), true) || isIn(level, tree, pose.x(length + 0.08, 2.0 * middle - 0.1), pose.y(length + 0.08, 2.0 * middle - 0.1), true))) {
				first = first < 0.0 ? along : first;
				last = along;
			}
		}

		if (first < 0.0) {
			return "hangs in the air";
		}

		double weight = 0.0;
		double pull = 0.0;
		for (double along = pose.isCracked() ? pose.crack() : 0.0; along < length; along += 0.01) {
			Piece piece = tree.pieces().get((int) along);
			// As thick as it is, and a crown on every piece.
			double heavy = 64.0 * piece.radius() * piece.radius() + 2.0;
			weight += heavy;
			pull += along * heavy;
		}

		double steep = pose.angle(length);
		boolean wide = pose.isCracked() && (last - pose.crack()) * Math.cos(Math.toRadians(steep)) > 0.5;
		return last < pull / weight - 0.12 && steep > HANGS && !wide ? "sticks out" : null;
	}

	private static BlockPos at(final LeaningTree tree, final double x, final double y) {
		return tree.foot().relative(tree.to(), (int) Math.floor(x)).above((int) Math.floor(y));
	}

	/** Whether something solid is there, right in the middle. Water holds a tree up as well. */
	private static boolean isIn(final ServerLevel level, final LeaningTree tree, final double x, final double y, final boolean holds) {
		BlockPos pos = at(tree, x, y);
		BlockState state = level.getBlockState(pos);
		if (state.is(YoungTrees.LEANING) || state.is(YoungTrees.FELLED) || state.is(BlockTags.LEAVES)) {
			return false;
		}

		if (!state.getFluidState().isEmpty()) {
			return holds;
		}

		VoxelShape shape = state.getCollisionShape(level, pos);
		double out = x - Math.floor(x);
		out = tree.to().getAxisDirection() == Direction.AxisDirection.POSITIVE ? out : 1.0 - out;
		double up = y - Math.floor(y);
		boolean alongX = tree.to().getAxis() == Direction.Axis.X;
		for (AABB box : shape.toAabbs()) {
			// As wide as the trunk, less a pixel.
			if (out > (alongX ? box.minX : box.minZ) && out < (alongX ? box.maxX : box.maxZ) && up > box.minY && up < box.maxY && (alongX ? box.minZ : box.minX) < 0.56 && (alongX ? box.maxZ : box.maxX) > 0.44) {
				return true;
			}
		}

		return false;
	}
}
