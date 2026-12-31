package dev.trashpanda.fromashes.youngtrees;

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
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.StateDefinition;
import net.minecraft.world.level.block.state.properties.EnumProperty;
import net.minecraft.world.level.storage.loot.LootParams;
import net.minecraft.world.level.storage.loot.parameters.LootContextParams;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.shapes.CollisionContext;
import net.minecraft.world.phys.shapes.Shapes;
import net.minecraft.world.phys.shapes.VoxelShape;
import org.jspecify.annotations.Nullable;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;

/** Where a felled young tree goes through the air, because it leans on something or hangs over it. The work on it is the same as on flat ground. */
public final class LeaningTreeBlock extends BaseEntityBlock {
	public static final EnumProperty<YoungTree> KIND = YoungTrunkBlock.KIND;
	/** It may settle by so much without anybody seeing it. */
	private static final float STILL = 4.0F;
	private static final float STILL_BLOCKS = 0.15F;

	LeaningTreeBlock(final Properties properties) {
		super(properties);
		this.registerDefaultState(this.defaultBlockState().setValue(KIND, YoungTree.OAK));
	}

	@Override
	public BlockEntity newBlockEntity(final BlockPos pos, final BlockState state) {
		return new LeaningTreeBlockEntity(pos, state);
	}

	static @Nullable LeaningTreeBlockEntity at(final BlockGetter level, final BlockPos pos) {
		return level.getBlockEntity(pos) instanceof LeaningTreeBlockEntity block && block.tree() != null ? block : null;
	}

	/** Puts it into the world. Every piece belongs to the block that has most of it. */
	static void place(final ServerLevel level, final LeaningTree tree) {
		Map<BlockPos, int[]> cells = tree.cells();
		cells.keySet().removeIf(pos -> !YoungTrees.isFreeFor(level, pos));
		if (cells.isEmpty()) {
			for (int i = 0; i < tree.pieces().size(); i++) {
				FelledTrunkBlock.gives(tree.flat(i), level.getRandom()).forEach(stack -> Block.popResource(level, tree.row(0), stack));
			}

			return;
		}

		Map<BlockPos, Integer> own = new HashMap<>();
		for (int i = 0; i < tree.pieces().size(); i++) {
			int piece = i;
			BlockPos most = null;
			for (Map.Entry<BlockPos, int[]> cell : cells.entrySet()) {
				// What has no block of its own goes to the last one before it.
				if (most == null || cell.getValue()[piece] > cells.get(most)[piece]) {
					most = cell.getKey();
				}
			}

			own.merge(most, 1 << piece, (one, other) -> one | other);
		}

		for (BlockPos pos : cells.keySet()) {
			YoungTrees.clear(level, pos);
			level.setBlock(pos, YoungTrees.LEANING.defaultBlockState().setValue(KIND, tree.kind()), Block.UPDATE_ALL);
			if (level.getBlockEntity(pos) instanceof LeaningTreeBlockEntity block) {
				block.set(tree, own.getOrDefault(pos, 0));
			}
		}
	}

	private static List<LeaningTreeBlockEntity> blocks(final ServerLevel level, final LeaningTree tree) {
		List<LeaningTreeBlockEntity> blocks = new ArrayList<>();
		for (BlockPos pos : tree.cells().keySet()) {
			LeaningTreeBlockEntity block = at(level, pos);
			if (block != null && tree.equals(block.tree())) {
				blocks.add(block);
			}
		}

		return blocks;
	}

	/** Takes it out of the world, all of it. */
	private static void lift(final ServerLevel level, final LeaningTree tree) {
		List<LeaningTreeBlockEntity> blocks = blocks(level, tree);
		blocks.forEach(block -> block.set(null, 0));
		blocks.forEach(block -> level.setBlock(block.getBlockPos(), Blocks.AIR.defaultBlockState(), Block.UPDATE_ALL));
	}

	/** Some pieces are gone, one bit for each. What is left comes to rest anew. */
	static void lose(final ServerLevel level, final LeaningTree tree, final int gone) {
		lift(level, tree);
		tree.without(gone).forEach(left -> YoungTrees.settle(level, left));
	}

	static void dress(final ServerLevel level, final LeaningTree tree, final int piece, final Trim trim) {
		LeaningTree next = tree.with(piece, trim);
		blocks(level, tree).forEach(block -> block.set(next, block.own()));
	}

	@Override
	protected BlockState updateShape(final BlockState state, final LevelReader level, final ScheduledTickAccess ticks, final BlockPos pos, final Direction side, final BlockPos neighbourPos, final BlockState neighbour, final RandomSource random) {
		if (!neighbour.is(this)) {
			ticks.scheduleTick(pos, this, 2);
		}

		return super.updateShape(state, level, ticks, pos, side, neighbourPos, neighbour, random);
	}

	/** Something beside it changed. Perhaps that was what held it. */
	@Override
	protected void tick(final BlockState state, final ServerLevel level, final BlockPos pos, final RandomSource random) {
		LeaningTreeBlockEntity block = at(level, pos);
		if (block == null) {
			return;
		}

		LeaningTree tree = block.tree();
		Fall fall = Fall.along(tree.to(), tree.pieces(), tree.pose(), 0, YoungTrees.around(level, tree.foot(), new HashSet<>(tree.cells().keySet())));
		if (fall == null || moves(tree.pose(), fall.rests(), tree.pieces().size())) {
			lift(level, tree);
			YoungTrees.settle(level, tree);
		}
	}

	private static boolean moves(final Pose from, final Pose to, final int length) {
		return Math.abs(from.y() - to.y()) > STILL_BLOCKS || Math.abs(from.angle() - to.angle()) > STILL || Math.abs(from.angle(length) - to.angle(length)) > STILL;
	}

	@Override
	protected List<ItemStack> getDrops(final BlockState state, final LootParams.Builder params) {
		List<ItemStack> all = new ArrayList<>();
		if (params.getOptionalParameter(LootContextParams.BLOCK_ENTITY) instanceof LeaningTreeBlockEntity block && block.tree() != null) {
			for (int i = 0; i < block.tree().pieces().size(); i++) {
				if ((block.own() & 1 << i) != 0) {
					all.addAll(FelledTrunkBlock.gives(block.tree().flat(i), params.getLevel().getRandom()));
				}
			}
		}

		return all;
	}

	@Override
	protected InteractionResult useItemOn(final ItemStack held, final BlockState state, final Level level, final BlockPos pos, final Player player, final InteractionHand hand, final BlockHitResult hit) {
		if (hand != InteractionHand.MAIN_HAND || !held.isEmpty() && !Chopping.isSharp(held)) {
			return super.useItemOn(held, state, level, pos, player, hand, hit);
		}

		if (player instanceof ServerPlayer worker) {
			Chopping.work(worker, pos);
		}

		return InteractionResult.SUCCESS;
	}

	/** Never at once. See {@link Chopping}. */
	@Override
	protected float getDestroyProgress(final BlockState state, final Player player, final BlockGetter level, final BlockPos pos) {
		return 0.0F;
	}

	@Override
	protected ItemStack getCloneItemStack(final LevelReader level, final BlockPos pos, final BlockState state, final boolean withData) {
		return new ItemStack(YoungTrees.POLE);
	}

	@Override
	protected VoxelShape getShape(final BlockState state, final BlockGetter level, final BlockPos pos, final CollisionContext context) {
		return shape(level, pos, true);
	}

	/** Its branches give way to feet, the trunk does not. */
	@Override
	protected VoxelShape getCollisionShape(final BlockState state, final BlockGetter level, final BlockPos pos, final CollisionContext context) {
		return shape(level, pos, false);
	}

	private static VoxelShape shape(final BlockGetter level, final BlockPos pos, final boolean withBranches) {
		return level.getBlockEntity(pos) instanceof LeaningTreeBlockEntity block ? block.shape(withBranches) : Shapes.empty();
	}

	@Override
	protected void createBlockStateDefinition(final StateDefinition.Builder<Block, BlockState> builder) {
		builder.add(KIND);
	}
}
