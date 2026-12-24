package dev.trashpanda.fromashes.baskets;

import dev.trashpanda.fromashes.core.BlockNoises;
import net.minecraft.core.BlockPos;
import net.minecraft.core.NonNullList;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.ContainerHelper;
import net.minecraft.world.entity.ContainerUser;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.inventory.AbstractContainerMenu;
import net.minecraft.world.inventory.ChestMenu;
import net.minecraft.world.inventory.MenuType;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.entity.BaseContainerBlockEntity;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.storage.ValueInput;
import net.minecraft.world.level.storage.ValueOutput;

public final class BasketBlockEntity extends BaseContainerBlockEntity {
	private static final int ROOM = 18;

	private NonNullList<ItemStack> items = NonNullList.withSize(ROOM, ItemStack.EMPTY);

	public BasketBlockEntity(final BlockPos pos, final BlockState state) {
		super(Baskets.BASKET_ENTITY, pos, state);
	}

	@Override
	protected Component getDefaultName() {
		return Component.translatable("block.from-ashes.basket");
	}

	@Override
	protected NonNullList<ItemStack> getItems() {
		return this.items;
	}

	@Override
	protected void setItems(final NonNullList<ItemStack> items) {
		this.items = items;
	}

	@Override
	public int getContainerSize() {
		return ROOM;
	}

	@Override
	public void startOpen(final ContainerUser user) {
		if (this.level instanceof ServerLevel server) {
			BlockNoises.place(server, this.worldPosition, Blocks.SCAFFOLDING, 0.5F, 0.8F);
		}
	}

	@Override
	protected AbstractContainerMenu createMenu(final int id, final Inventory inventory) {
		return new ChestMenu(MenuType.GENERIC_9x2, id, inventory, this, 2);
	}

	@Override
	protected void saveAdditional(final ValueOutput output) {
		super.saveAdditional(output);
		ContainerHelper.saveAllItems(output, this.items);
	}

	@Override
	protected void loadAdditional(final ValueInput input) {
		super.loadAdditional(input);
		this.items = NonNullList.withSize(ROOM, ItemStack.EMPTY);
		ContainerHelper.loadAllItems(input, this.items);
	}
}
