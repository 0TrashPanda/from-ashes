package dev.trashpanda.fromashes.wounds;

import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.animal.Animal;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.ItemUseAnimation;
import net.minecraft.world.level.Level;

import java.util.Locale;

/** Hold use to treat yourself, or use it on somebody else, who holds still for you. */
public final class RemedyItem extends Item {
	private static final int TICKS = 40;
	private static final int WRAP = 10;
	private final Remedy remedy;

	RemedyItem(final Properties properties, final Remedy remedy) {
		super(properties);
		this.remedy = remedy;
	}

	@Override
	public InteractionResult use(final Level level, final Player player, final InteractionHand hand) {
		if (!this.remedy.helps(player)) {
			if (player instanceof ServerPlayer) {
				player.sendOverlayMessage(Component.translatable("message.from-ashes.wounds.nothing_to_treat"));
			}

			return InteractionResult.FAIL;
		}

		player.startUsingItem(hand);
		return InteractionResult.CONSUME;
	}

	@Override
	public InteractionResult interactLivingEntity(final ItemStack stack, final Player player, final LivingEntity patient, final InteractionHand hand) {
		if (!(patient instanceof Player || patient instanceof Animal)) {
			return InteractionResult.PASS;
		}

		if (player instanceof ServerPlayer helper) {
			if (!this.remedy.helps(patient)) {
				helper.sendOverlayMessage(Component.translatable("message.from-ashes.wounds.fine", patient.getDisplayName()));
				return InteractionResult.FAIL;
			}

			this.treat(patient);
			stack.consume(1, player);
		}

		return InteractionResult.SUCCESS;
	}

	@Override
	public void onUseTick(final Level level, final LivingEntity user, final ItemStack stack, final int ticksRemaining) {
		if (!level.isClientSide() && ticksRemaining % WRAP == 0) {
			level.playSound(null, user.blockPosition(), SoundEvents.ARMOR_EQUIP_LEATHER.value(), SoundSource.PLAYERS, 0.4F, 1.3F);
		}
	}

	@Override
	public ItemStack finishUsingItem(final ItemStack stack, final Level level, final LivingEntity user) {
		if (!level.isClientSide() && this.remedy.helps(user)) {
			this.treat(user);
			if (user instanceof Player player) {
				// So that still holding use does not ask for the next one right away.
				player.getCooldowns().addCooldown(stack, TICKS);
			}

			stack.consume(1, user);
		}

		return stack;
	}

	private void treat(final LivingEntity patient) {
		this.remedy.treat(patient);
		patient.level().playSound(null, patient.blockPosition(), SoundEvents.ARMOR_EQUIP_LEATHER.value(), SoundSource.PLAYERS, 0.8F, 1.0F);
		if (patient instanceof ServerPlayer player) {
			player.sendOverlayMessage(Component.translatable("message.from-ashes.wounds.treated." + this.remedy.name().toLowerCase(Locale.ROOT)));
		}
	}

	@Override
	public int getUseDuration(final ItemStack stack, final LivingEntity user) {
		return TICKS;
	}

	@Override
	public ItemUseAnimation getUseAnimation(final ItemStack stack) {
		return ItemUseAnimation.BRUSH;
	}
}
