package dev.trashpanda.fromashes.core;

import net.minecraft.core.BlockPos;
import net.minecraft.core.HolderGetter;
import net.minecraft.core.NonNullList;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.protocol.game.ClientboundBlockEntityDataPacket;
import net.minecraft.util.Prediction;
import net.minecraft.world.ContainerHelper;
import net.minecraft.world.Containers;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.entity.BlockEntityType;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.storage.ValueInput;
import net.minecraft.world.level.storage.ValueOutput;

/** A place to work with a few heaps lying on it, which everybody can see. */
public abstract class WorkBlockEntity extends BlockEntity {
	private final NonNullList<ItemStack> heaps;

	protected WorkBlockEntity(final BlockEntityType<?> type, final BlockPos pos, final BlockState state, final int heaps) {
		super(type, pos, state);
		this.heaps = NonNullList.withSize(heaps, ItemStack.EMPTY);
	}

	public final ItemStack heap(final int index) {
		return this.heaps.get(index);
	}

	public final int heaps() {
		return this.heaps.size();
	}

	public final boolean isEmpty() {
		return this.heaps.stream().allMatch(ItemStack::isEmpty);
	}

	/** Moves as much as fits from a stack to a heap, which has to be empty or hold the same. */
	protected final int fill(final int index, final ItemStack from, final int most, final Player player) {
		ItemStack heap = this.heap(index);
		int count = Math.min(from.getCount(), Math.min(most, from.getMaxStackSize()) - heap.getCount());
		if (count <= 0 || !heap.isEmpty() && !ItemStack.isSameItemSameComponents(heap, from)) {
			return 0;
		}

		ItemStack moved = from.copyWithCount(count);
		from.consume(count, player);
		this.add(index, moved);
		return count;
	}

	protected final void add(final int index, final ItemStack more) {
		ItemStack heap = this.heap(index);
		if (heap.isEmpty()) {
			this.heaps.set(index, more);
		} else {
			heap.grow(more.getCount());
		}
	}

	protected final void set(final int index, final ItemStack stack) {
		this.heaps.set(index, stack);
	}

	protected final void give(final Player player, final int index) {
		ItemStack heap = this.heap(index);
		this.heaps.set(index, ItemStack.EMPTY);
		give(player, heap);
	}

	protected static void give(final Player player, final ItemStack stack) {
		if (!stack.isEmpty()) {
			player.getInventory().placeItemBackInInventory(stack, Prediction.SERVER_ONLY);
		}
	}

	protected final void show() {
		this.setChanged();
		if (this.level != null) {
			this.level.sendBlockUpdated(this.worldPosition, this.getBlockState(), this.getBlockState(), Block.UPDATE_ALL);
		}
	}

	@Override
	public void preRemoveSideEffects(final BlockPos pos, final BlockState state) {
		if (this.level != null) {
			Containers.dropContents(this.level, pos, this.heaps);
		}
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
		ContainerHelper.saveAllItems(output, this.heaps, true);
	}

	@Override
	protected void loadAdditional(final ValueInput input) {
		super.loadAdditional(input);
		this.heaps.clear();
		ContainerHelper.loadAllItems(input, this.heaps);
	}
}
