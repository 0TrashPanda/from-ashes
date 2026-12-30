package dev.trashpanda.fromashes.thirst;

import net.minecraft.ChatFormatting;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.SlotAccess;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.inventory.ClickAction;
import net.minecraft.world.inventory.Slot;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.TooltipFlag;
import net.minecraft.world.item.component.TooltipDisplay;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.BlockHitResult;

import java.util.function.Consumer;

/** A waterskin or a jug, to carry water for a day's walk. In the inventory, bowls can be emptied into it and filled from it. */
public final class WaterCarrierItem extends Item {
	private static final int BAR_COLOR = 0x4A7FB5;

	private final int room;

	public WaterCarrierItem(final Properties properties, final int bowls) {
		super(properties);
		this.room = bowls * Drinking.BOWL;
	}

	int room() {
		return this.room;
	}

	static int amount(final ItemStack skin) {
		return skin.getOrDefault(Drinking.AMOUNT, 0);
	}

	/** Adds water. One bad bowl spoils the lot. */
	void pour(final ItemStack skin, final WaterQuality quality, final int amount) {
		skin.set(Drinking.WATER, amount(skin) == 0 ? quality : quality.mixedWith(WaterItem.quality(skin)));
		skin.set(Drinking.AMOUNT, Math.min(this.room, amount(skin) + amount));
	}

	static void take(final ItemStack skin, final int amount) {
		int left = amount(skin) - amount;
		if (left > 0) {
			skin.set(Drinking.AMOUNT, left);
		} else {
			skin.remove(Drinking.AMOUNT);
			skin.remove(Drinking.WATER);
		}
	}

	@Override
	public InteractionResult use(final Level level, final Player player, final InteractionHand hand) {
		ItemStack skin = player.getItemInHand(hand);
		if (player.isSecondaryUseActive()) {
			if (amount(skin) == 0) {
				return InteractionResult.PASS;
			}

			take(skin, this.room);
			level.playSound(player, player.blockPosition(), SoundEvents.BOTTLE_EMPTY, SoundSource.PLAYERS, 0.8F, 0.7F);
			return InteractionResult.SUCCESS;
		}

		BlockHitResult water = amount(skin) < this.room ? Drinking.waterInSight(player) : null;
		if (water != null) {
			pour(skin, WaterQuality.at(level, water.getBlockPos(), level.getFluidState(water.getBlockPos())), this.room);
			level.playSound(player, player.blockPosition(), SoundEvents.BOTTLE_FILL, SoundSource.PLAYERS, 0.8F, 0.6F);
			return InteractionResult.SUCCESS;
		}

		if (amount(skin) < this.room && Rain.fallsOn(player)) {
			if (!Rain.gathers(player)) {
				return InteractionResult.FAIL;
			}

			pour(skin, WaterQuality.FRESH, 1);
			level.playSound(player, player.blockPosition(), SoundEvents.BOTTLE_FILL, SoundSource.PLAYERS, 0.3F, 1.1F);
			return InteractionResult.SUCCESS;
		}

		if (amount(skin) == 0) {
			if (!level.isClientSide()) {
				player.sendOverlayMessage(Component.translatable("message.from-ashes.thirst.empty_carrier"));
			}

			return InteractionResult.FAIL;
		}

		return super.use(level, player, hand);
	}

	@Override
	public ItemStack finishUsingItem(final ItemStack skin, final Level level, final LivingEntity user) {
		ItemStack kept = skin.copy();
		super.finishUsingItem(skin, level, user);
		int gulp = Math.min(Drinking.BOWL, amount(kept));
		if (user instanceof ServerPlayer player) {
			Thirst.drink(player, WaterItem.quality(kept), gulp);
		}

		take(kept, gulp);
		return kept;
	}

	@Override
	public boolean overrideOtherStackedOnMe(final ItemStack skin, final ItemStack carried, final Slot slot, final ClickAction action, final Player player, final SlotAccess cursor) {
		if (!slot.allowModification(player)) {
			return false;
		}

		if (action == ClickAction.PRIMARY && carried.is(Drinking.WATER_BOWL) && WaterItem.quality(carried).drinkable() && amount(skin) < this.room) {
			pour(skin, WaterItem.quality(carried), Drinking.BOWL);
			cursor.set(new ItemStack(Items.BOWL));
			player.playSound(SoundEvents.BOTTLE_EMPTY, 0.6F, 0.8F);
			return true;
		}

		if (action == ClickAction.SECONDARY && carried.is(Items.BOWL) && carried.getCount() == 1 && amount(skin) >= Drinking.BOWL) {
			cursor.set(Drinking.bowlOf(WaterItem.quality(skin)));
			take(skin, Drinking.BOWL);
			player.playSound(SoundEvents.BOTTLE_FILL, 0.6F, 0.8F);
			return true;
		}

		return false;
	}

	@Override
	public void appendHoverText(final ItemStack skin, final TooltipContext context, final TooltipDisplay display, final Consumer<Component> lines, final TooltipFlag flag) {
		if (amount(skin) > 0) {
			lines.accept(Component.translatable("tooltip.from-ashes.water." + WaterItem.quality(skin).getSerializedName()).withStyle(ChatFormatting.GRAY));
		}

		lines.accept(Component.translatable("tooltip.from-ashes.water_carrier").withStyle(ChatFormatting.DARK_GRAY));
	}

	@Override
	public boolean isBarVisible(final ItemStack skin) {
		return amount(skin) > 0;
	}

	@Override
	public int getBarWidth(final ItemStack skin) {
		return Math.max(1, MAX_BAR_WIDTH * amount(skin) / this.room);
	}

	@Override
	public int getBarColor(final ItemStack skin) {
		return BAR_COLOR;
	}
}
