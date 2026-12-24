package dev.trashpanda.fromashes.corpse;

import net.minecraft.world.entity.decoration.Mannequin;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.inventory.ChestMenu;
import net.minecraft.world.inventory.MenuType;
import net.minecraft.world.inventory.Slot;
import net.minecraft.world.inventory.Slot.Section;
import net.minecraft.world.item.ItemStack;

/** Looks like a chest, but you can only take things out: a body is no storage. */
final class CorpseMenu extends ChestMenu {
	private static final double REACH = 4.0;
	private final Mannequin body;

	CorpseMenu(final int id, final Inventory inventory, final Mannequin body, final Belongings belongings) {
		super(MenuType.GENERIC_9x5, id, inventory, belongings, Belongings.ROWS);
		this.body = body;
		for (int i = 0; i < belongings.getContainerSize(); i++) {
			Slot old = this.slots.get(i);
			Slot takeOnly = new Slot(belongings, i, old.x, old.y, Section.CONTAINER) {
				@Override
				public boolean mayPlace(final ItemStack stack) {
					return false;
				}
			};
			takeOnly.index = i;
			this.slots.set(i, takeOnly);
		}
	}

	@Override
	public ItemStack quickMoveStack(final Player player, final int slot) {
		return slot < Belongings.ROWS * 9 ? super.quickMoveStack(player, slot) : ItemStack.EMPTY;
	}

	@Override
	public boolean stillValid(final Player player) {
		return this.body.isAlive() && player.isWithinEntityInteractionRange(this.body, REACH);
	}

	@Override
	public void removed(final Player player) {
		super.removed(player);
		Corpses.crumbleIfEmpty(this.body);
	}
}
