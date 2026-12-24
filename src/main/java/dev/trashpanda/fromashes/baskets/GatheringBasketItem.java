package dev.trashpanda.fromashes.baskets;

import dev.trashpanda.fromashes.food.Spoiling;
import net.minecraft.ChatFormatting;
import net.minecraft.core.component.DataComponents;
import net.minecraft.network.chat.Component;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.entity.SlotAccess;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.inventory.ClickAction;
import net.minecraft.world.inventory.Slot;
import net.minecraft.world.item.BundleItem;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.TooltipFlag;
import net.minecraft.world.item.component.BundleContents;
import net.minecraft.world.item.component.TooltipDisplay;

import java.util.function.Consumer;

/** A bundle for what grows. In the hand, it takes what you pick up. */
public final class GatheringBasketItem extends BundleItem {
	public GatheringBasketItem(final Properties properties) {
		super(properties);
	}

	/** Moves as much of a stack from the ground as fits into the basket the player holds. */
	public static void collect(final Player player, final ItemStack found) {
		if (!found.is(Baskets.GATHERED)) {
			return;
		}

		for (InteractionHand hand : InteractionHand.values()) {
			ItemStack basket = player.getItemInHand(hand);
			if (basket.getItem() instanceof GatheringBasketItem) {
				BundleContents.Mutable contents = basket.getOrDefault(DataComponents.BUNDLE_CONTENTS, BundleContents.EMPTY).asMutable();
				if (!found.has(Spoiling.FRESHNESS)) {
					// Nobody looks inside, so it has to know from when it is.
					Spoiling.dateFrom(found, player.level().getOverworldClockTime());
				}

				if (contents.tryInsert(found) > 0) {
					basket.set(DataComponents.BUNDLE_CONTENTS, contents.toImmutable());
				}

				if (found.isEmpty()) {
					return;
				}
			}
		}
	}

	@Override
	public boolean overrideStackedOnOther(final ItemStack self, final Slot slot, final ClickAction action, final Player player) {
		return (slot.getItem().isEmpty() || slot.getItem().is(Baskets.GATHERED)) && super.overrideStackedOnOther(self, slot, action, player);
	}

	@Override
	public boolean overrideOtherStackedOnMe(final ItemStack self, final ItemStack other, final Slot slot, final ClickAction action, final Player player, final SlotAccess carried) {
		return (other.isEmpty() || other.is(Baskets.GATHERED)) && super.overrideOtherStackedOnMe(self, other, slot, action, player, carried);
	}

	@Override
	public void appendHoverText(final ItemStack stack, final Item.TooltipContext context, final TooltipDisplay display, final Consumer<Component> lines, final TooltipFlag flag) {
		lines.accept(Component.translatable("tooltip.from-ashes.gathering_basket").withStyle(ChatFormatting.GRAY));
	}
}
