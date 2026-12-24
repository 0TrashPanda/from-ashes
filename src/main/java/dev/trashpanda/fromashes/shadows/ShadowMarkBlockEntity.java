package dev.trashpanda.fromashes.shadows;

import net.minecraft.core.BlockPos;
import net.minecraft.core.HolderGetter;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.protocol.game.ClientboundBlockEntityDataPacket;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.storage.ValueInput;
import net.minecraft.world.level.storage.ValueOutput;

/** Which rock it is, and on which pixel of the ground it lies. */
public final class ShadowMarkBlockEntity extends BlockEntity {
	private ItemStack rock = ItemStack.EMPTY;
	private int x = 8;
	private int z = 8;

	public ShadowMarkBlockEntity(final BlockPos pos, final BlockState state) {
		super(Shadows.MARK_ENTITY, pos, state);
	}

	public ItemStack rock() {
		return this.rock;
	}

	public int x() {
		return this.x;
	}

	public int z() {
		return this.z;
	}

	void lay(final ItemStack laid, final int atX, final int atZ) {
		this.rock = laid;
		this.x = atX;
		this.z = atZ;
		this.setChanged();
		if (this.level != null) {
			this.level.sendBlockUpdated(this.worldPosition, this.getBlockState(), this.getBlockState(), Block.UPDATE_ALL);
		}
	}

	ItemStack take() {
		ItemStack taken = this.rock;
		this.rock = ItemStack.EMPTY;
		return taken;
	}

	@Override
	public void preRemoveSideEffects(final BlockPos pos, final BlockState state) {
		if (this.level != null && !this.rock.isEmpty()) {
			Block.popResource(this.level, pos, this.take());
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
		output.store("rock", ItemStack.OPTIONAL_CODEC, this.rock);
		output.putInt("spot_x", this.x);
		output.putInt("spot_z", this.z);
	}

	@Override
	protected void loadAdditional(final ValueInput input) {
		super.loadAdditional(input);
		this.rock = input.read("rock", ItemStack.OPTIONAL_CODEC).orElse(ItemStack.EMPTY);
		this.x = Math.clamp(input.getIntOr("spot_x", 8), 0, 15);
		this.z = Math.clamp(input.getIntOr("spot_z", 8), 0, 15);
	}
}
