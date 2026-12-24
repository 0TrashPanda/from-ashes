package dev.trashpanda.fromashes.carts;

import net.minecraft.world.Container;
import net.minecraft.world.SimpleContainer;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.inventory.AbstractContainerMenu;
import net.minecraft.world.inventory.Slot;
import net.minecraft.world.item.ItemStack;

/** Many slots, but only so much fits in all of them together. */
public final class CartMenu extends AbstractContainerMenu {
	public static final int ROWS = 6;
	private final Container cart;

	/** For the client, which only knows what is in the slots. */
	public CartMenu(final int id, final Inventory inventory) {
		this(id, inventory, new SimpleContainer(MineCart.SLOTS));
	}

	public CartMenu(final int id, final Inventory inventory, final Container cart) {
		super(Carts.MENU, id);
		checkContainerSize(cart, MineCart.SLOTS);
		this.cart = cart;
		cart.startOpen(inventory.player);
		for (int slot = 0; slot < MineCart.SLOTS; slot++) {
			this.addSlot(new CartSlot(cart, slot, 8 + slot % 9 * 18, 18 + slot / 9 * 18));
		}

		this.addStandardInventorySlots(inventory, 8, 31 + ROWS * 18);
	}

	/** 0 to 1. */
	public float share() {
		return Load.share(this.cart);
	}

	@Override
	public boolean stillValid(final Player player) {
		return this.cart.stillValid(player);
	}

	@Override
	public ItemStack quickMoveStack(final Player player, final int index) {
		Slot slot = this.slots.get(index);
		if (!slot.hasItem()) {
			return ItemStack.EMPTY;
		}

		ItemStack stack = slot.getItem();
		ItemStack before = stack.copy();
		boolean moved = index < MineCart.SLOTS
			? this.moveItemStackTo(stack, MineCart.SLOTS, this.slots.size(), true)
			: this.moveItemStackTo(stack, 0, MineCart.SLOTS, false);
		if (!moved) {
			return ItemStack.EMPTY;
		}

		if (stack.isEmpty()) {
			slot.setByPlayer(ItemStack.EMPTY);
		} else {
			slot.setChanged();
		}

		return before;
	}

	@Override
	public void removed(final Player player) {
		super.removed(player);
		this.cart.stopOpen(player);
	}

	private static final class CartSlot extends Slot {
		private CartSlot(final Container cart, final int slot, final int x, final int y) {
			super(cart, slot, x, y, Section.CONTAINER);
		}

		@Override
		public boolean mayPlace(final ItemStack stack) {
			return this.getMaxStackSize(stack) > 0;
		}

		@Override
		public int getMaxStackSize(final ItemStack stack) {
			ItemStack here = this.getItem();
			int unit = Load.of(stack.getMaxStackSize());
			// Whatever lies here makes room: it is either added to or swapped.
			int freed = here.isEmpty() ? 0 : Load.of(here.getMaxStackSize()) * here.getCount();
			int fits = Math.max(0, Load.MOST - Load.of(this.container) + freed) / unit;
			return Math.min(super.getMaxStackSize(stack), fits);
		}
	}
}
