package dev.trashpanda.fromashes.thirst;

import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.ItemUtils;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.Level;

/** A bowl with water of some quality, or snow. */
public final class WaterItem extends Item {
	public WaterItem(final Properties properties) {
		super(properties);
	}

	static WaterQuality quality(final ItemStack stack) {
		return stack.getOrDefault(Drinking.WATER, WaterQuality.FRESH);
	}

	@Override
	public Component getName(final ItemStack stack) {
		return Component.translatable("item.from-ashes.water_bowl." + quality(stack).getSerializedName());
	}

	@Override
	public InteractionResult use(final Level level, final Player player, final InteractionHand hand) {
		ItemStack stack = player.getItemInHand(hand);
		if (player.isSecondaryUseActive()) {
			level.playSound(player, player.blockPosition(), SoundEvents.BOTTLE_EMPTY, SoundSource.PLAYERS, 0.8F, 0.8F);
			player.setItemInHand(hand, new ItemStack(Items.BOWL));
			return InteractionResult.SUCCESS;
		}

		if (!quality(stack).drinkable()) {
			if (!level.isClientSide()) {
				player.sendOverlayMessage(Component.translatable("message.from-ashes.thirst.snow"));
			}

			return InteractionResult.FAIL;
		}

		return super.use(level, player, hand);
	}

	@Override
	public ItemStack finishUsingItem(final ItemStack stack, final Level level, final LivingEntity user) {
		WaterQuality quality = quality(stack);
		super.finishUsingItem(stack, level, user);
		if (user instanceof ServerPlayer player) {
			Thirst.drink(player, quality, Drinking.BOWL);
		}

		return user instanceof Player player ? ItemUtils.createFilledResult(stack, player, new ItemStack(Items.BOWL)) : new ItemStack(Items.BOWL);
	}
}
