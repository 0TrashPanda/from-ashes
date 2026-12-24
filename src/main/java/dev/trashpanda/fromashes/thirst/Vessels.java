package dev.trashpanda.fromashes.thirst;

import net.minecraft.world.InteractionHand;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.ItemUtils;
import net.minecraft.world.item.Items;

/** Moves water between what a player holds and something bigger. Amounts are in sips, six to a bowl. */
public final class Vessels {
	public static final int BOWL = Drinking.BOWL;

	private Vessels() {
	}

	public static int amount(final ItemStack vessel) {
		return vessel.is(Drinking.WATER_BOWL) ? BOWL : vessel.getItem() instanceof WaterCarrierItem ? WaterCarrierItem.amount(vessel) : 0;
	}

	public static int room(final ItemStack vessel) {
		return vessel.is(Items.BOWL) ? BOWL : vessel.getItem() instanceof WaterCarrierItem carrier ? carrier.room() - WaterCarrierItem.amount(vessel) : 0;
	}

	public static WaterQuality quality(final ItemStack vessel) {
		return WaterItem.quality(vessel);
	}

	/** Empties the held vessel as far as there is room. Bowls go all at once. Returns the sips that came out. */
	public static int pourOut(final Player player, final InteractionHand hand, final int room) {
		ItemStack held = player.getItemInHand(hand);
		int poured = Math.min(room, amount(held));
		if (held.is(Drinking.WATER_BOWL)) {
			if (poured < BOWL) {
				return 0;
			}

			player.setItemInHand(hand, ItemUtils.createFilledResult(held, player, new ItemStack(Items.BOWL)));
		} else if (poured > 0) {
			WaterCarrierItem.take(held, poured);
		}

		return poured;
	}

	/** Fills the held vessel from what there is. Returns the sips that went in. */
	public static int fill(final Player player, final InteractionHand hand, final WaterQuality quality, final int available) {
		ItemStack held = player.getItemInHand(hand);
		int filled = Math.min(available, room(held));
		if (held.is(Items.BOWL)) {
			if (filled < BOWL) {
				return 0;
			}

			player.setItemInHand(hand, ItemUtils.createFilledResult(held, player, Drinking.bowlOf(quality)));
		} else if (filled > 0) {
			((WaterCarrierItem) held.getItem()).pour(held, quality, filled);
		}

		return filled;
	}
}
