package dev.trashpanda.fromashes.corpse;

import com.mojang.serialization.Codec;
import com.mojang.serialization.codecs.RecordCodecBuilder;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.ItemStackWithSlot;
import net.minecraft.world.SimpleContainer;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.inventory.AbstractContainerMenu;
import net.minecraft.world.inventory.CraftingContainer;
import net.minecraft.world.inventory.Slot;
import net.minecraft.world.item.ItemStack;

import java.util.ArrayList;
import java.util.List;

/** What a body still carries. Slots have the same numbers as in the inventory, so everything can go back to where it was. */
public final class Belongings extends SimpleContainer {
	static final int ROWS = 5;
	static final Codec<Belongings> CODEC = RecordCodecBuilder.create(instance -> instance.group(
		ItemStackWithSlot.CODEC.listOf().fieldOf("items").forGetter(Belongings::stacks),
		Codec.INT.optionalFieldOf("experience", 0).forGetter(belongings -> belongings.experience)
	).apply(instance, Belongings::new));

	private int experience;

	private Belongings(final List<ItemStackWithSlot> stacks, final int experience) {
		super(ROWS * 9);
		this.experience = experience;
		for (ItemStackWithSlot stack : stacks) {
			if (stack.isValidInContainer(this.getContainerSize())) {
				this.setItem(stack.slot(), stack.stack());
			}
		}
	}

	/** Empties the player's pockets, hands and crafting grid. */
	static Belongings takeFrom(final ServerPlayer player, final int experience) {
		Belongings belongings = new Belongings(List.of(), experience);
		Inventory inventory = player.getInventory();
		for (int slot = 0; slot < Math.min(inventory.getContainerSize(), belongings.getContainerSize()); slot++) {
			belongings.setItem(slot, inventory.removeItemNoUpdate(slot));
		}

		for (AbstractContainerMenu menu : player.containerMenu == player.inventoryMenu ? List.of(player.inventoryMenu) : List.of(player.containerMenu, player.inventoryMenu)) {
			menu.setCarried(belongings.addItem(menu.getCarried()));
			for (Slot slot : menu.slots) {
				if (slot.container instanceof CraftingContainer && slot.hasItem()) {
					slot.set(belongings.addItem(slot.getItem()));
				}
			}
		}

		return belongings;
	}

	/** Everything goes back to its old slot, or to a free one. What does not fit stays. */
	void giveTo(final ServerPlayer player) {
		Inventory inventory = player.getInventory();
		for (int slot = 0; slot < Math.min(inventory.getContainerSize(), this.getContainerSize()); slot++) {
			if (inventory.getItem(slot).isEmpty()) {
				inventory.setItem(slot, this.removeItemNoUpdate(slot));
			}
		}

		for (int slot = 0; slot < this.getContainerSize(); slot++) {
			ItemStack left = this.getItem(slot);
			if (!left.isEmpty()) {
				inventory.add(left);
				this.setItem(slot, left.isEmpty() ? ItemStack.EMPTY : left);
			}
		}
	}

	/** Only the first one to look gets it. */
	int takeExperience() {
		int taken = this.experience;
		this.experience = 0;
		return taken;
	}

	private List<ItemStackWithSlot> stacks() {
		List<ItemStackWithSlot> stacks = new ArrayList<>();
		for (int slot = 0; slot < this.getContainerSize(); slot++) {
			if (!this.getItem(slot).isEmpty()) {
				stacks.add(new ItemStackWithSlot(slot, this.getItem(slot)));
			}
		}

		return stacks;
	}
}
