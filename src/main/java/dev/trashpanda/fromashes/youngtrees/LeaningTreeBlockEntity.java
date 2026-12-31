package dev.trashpanda.fromashes.youngtrees;

import net.fabricmc.fabric.api.blockgetter.v2.RenderDataBlockEntity;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.HolderGetter;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.protocol.game.ClientboundBlockEntityDataPacket;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.storage.ValueInput;
import net.minecraft.world.level.storage.ValueOutput;
import net.minecraft.world.phys.shapes.BooleanOp;
import net.minecraft.world.phys.shapes.Shapes;
import net.minecraft.world.phys.shapes.VoxelShape;
import org.jspecify.annotations.Nullable;

/** One block that a leaning tree goes through. It never ticks. */
public final class LeaningTreeBlockEntity extends BlockEntity implements RenderDataBlockEntity {
	/** How long the steps are of which its box is made. */
	private static final double STEP = 1.0 / 8.0;

	private @Nullable LeaningTree tree;
	/** The pieces that belong to this block, one bit for each. Every piece belongs to exactly one. */
	private int own;
	private @Nullable VoxelShape wood;
	private @Nullable VoxelShape twigs;

	public LeaningTreeBlockEntity(final BlockPos pos, final BlockState state) {
		super(YoungTrees.LEANING_ENTITY, pos, state);
	}

	/** For whoever draws it. */
	public record Shown(LeaningTree tree, int pieces) {
	}

	public @Nullable LeaningTree tree() {
		return this.tree;
	}

	int own() {
		return this.own;
	}

	void set(final @Nullable LeaningTree tree, final int own) {
		this.know(tree, own);
		this.setChanged();
		if (tree != null && this.level != null) {
			this.level.sendBlockUpdated(this.worldPosition, this.getBlockState(), this.getBlockState(), Block.UPDATE_CLIENTS);
		}
	}

	private void know(final @Nullable LeaningTree tree, final int own) {
		this.tree = tree;
		this.own = own;
		this.wood = null;
		this.twigs = null;
	}

	/** The piece that somebody works on who hits this block: first those that still have branches. */
	int piece() {
		if (this.tree == null) {
			return -1;
		}

		int[] here = this.tree.cells().getOrDefault(this.worldPosition, new int[this.tree.pieces().size()]);
		int best = -1;
		for (int i = 0; i < here.length; i++) {
			if ((this.own == 0 ? here[i] > 0 : (this.own & 1 << i) != 0) && (best < 0 || this.rank(i, here[i]) > this.rank(best, here[best]))) {
				best = i;
			}
		}

		return best;
	}

	private int rank(final int piece, final int here) {
		return here + (this.tree != null && this.tree.pieces().get(piece).trim() == Trim.BRANCHES ? 1000 : 0);
	}

	VoxelShape shape(final boolean withBranches) {
		VoxelShape known = withBranches ? this.twigs : this.wood;
		if (known == null) {
			known = this.box(withBranches);
			if (withBranches) {
				this.twigs = known;
			} else {
				this.wood = known;
			}
		}

		return known;
	}

	private VoxelShape box(final boolean withBranches) {
		LeaningTree tree = this.tree;
		if (tree == null) {
			return Shapes.empty();
		}

		BlockPos from = this.worldPosition.subtract(tree.foot());
		Direction to = tree.to();
		VoxelShape shape = Shapes.empty();
		for (double along = tree.begins(); along < tree.pieces().size(); along += STEP) {
			Piece piece = tree.pieces().get((int) along);
			double radius = piece.radius();
			double middle = along + STEP / 2.0;
			double wide = radius;
			double high = radius;
			double sin = Math.abs(Math.sin(Math.toRadians(tree.pose().angle(middle))));
			double cos = Math.abs(Math.cos(Math.toRadians(tree.pose().angle(middle))));
			if (withBranches && piece.trim() == Trim.BRANCHES) {
				wide = (piece.part() == Part.TOP ? 7.0 : piece.part() == Part.STEM ? 5.5 : 3.5) / 16.0;
				high = 0.8 * wide;
			}

			double halfOut = STEP / 2.0 * cos + high * sin;
			double halfUp = STEP / 2.0 * sin + high * cos;
			double out = tree.pose().x(middle, radius) - 0.5;
			double x = 0.5 + out * to.getStepX() - from.getX();
			double y = tree.pose().y(middle, radius) - from.getY();
			double z = 0.5 + out * to.getStepZ() - from.getZ();
			double halfX = to.getAxis() == Direction.Axis.X ? halfOut : wide;
			double halfZ = to.getAxis() == Direction.Axis.Z ? halfOut : wide;
			double[] low = {snap(x - halfX), snap(y - halfUp), snap(z - halfZ)};
			double[] top = {snap(x + halfX), snap(y + halfUp), snap(z + halfZ)};
			if (low[0] < top[0] && low[1] < top[1] && low[2] < top[2]) {
				shape = Shapes.joinUnoptimized(shape, Shapes.box(low[0], low[1], low[2], top[0], top[1], top[2]), BooleanOp.OR);
			}
		}

		return shape.optimize();
	}

	/** To whole pixels in this block. */
	private static double snap(final double at) {
		return Math.clamp(Math.round(at * 16.0) / 16.0, 0.0, 1.0);
	}

	/** Something else than work took this block away. What is left of the tree comes down. */
	@Override
	public void preRemoveSideEffects(final BlockPos pos, final BlockState state) {
		super.preRemoveSideEffects(pos, state);
		LeaningTree tree = this.tree;
		if (tree != null && this.level instanceof ServerLevel server) {
			this.tree = null;
			LeaningTreeBlock.lose(server, tree, this.own);
		}
	}

	@Override
	public @Nullable Object getRenderData() {
		return this.tree == null ? null : new Shown(this.tree, this.own);
	}

	@Override
	public ClientboundBlockEntityDataPacket getUpdatePacket() {
		return ClientboundBlockEntityDataPacket.create(this);
	}

	@Override
	public CompoundTag getUpdateTag(final HolderGetter.Provider registries) {
		return this.saveCustomOnly(registries);
	}

	@Override
	protected void saveAdditional(final ValueOutput output) {
		super.saveAdditional(output);
		output.storeNullable("tree", LeaningTree.CODEC, this.tree);
		output.putInt("own", this.own);
	}

	@Override
	protected void loadAdditional(final ValueInput input) {
		super.loadAdditional(input);
		this.know(input.read("tree", LeaningTree.CODEC).orElse(null), input.getIntOr("own", 0));
		if (this.level != null && this.level.isClientSide()) {
			// It is part of the terrain, which is only drawn again when somebody asks for it.
			this.level.sendBlockUpdated(this.worldPosition, this.getBlockState(), this.getBlockState(), Block.UPDATE_ALL_IMMEDIATE);
		}
	}
}
