package dev.trashpanda.fromashes.flax;

import net.minecraft.ChatFormatting;
import net.minecraft.core.particles.ItemParticleOption;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.util.Prediction;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.ItemStackTemplate;
import net.minecraft.world.item.ItemUseAnimation;
import net.minecraft.world.item.TooltipFlag;
import net.minecraft.world.item.component.TooltipDisplay;
import net.minecraft.world.level.Level;

import java.util.List;
import java.util.function.Consumer;
import java.util.function.Function;
import java.util.function.Predicate;

/** Hold it to work through what you carry, piece by piece. Something for long evenings by the fire. */
public final class HandworkItem extends Item {
	private static final int STROKE = 8;

	private final int ticks;
	private final Predicate<ItemStack> input;
	private final Function<ItemStack, List<ItemStack>> results;
	private final String name;

	/**
	 * @param ticks   for one piece
	 * @param input   what it works on
	 * @param results of one piece
	 * @param name    for its messages
	 */
	public HandworkItem(final Properties properties, final int ticks, final Predicate<ItemStack> input, final Function<ItemStack, List<ItemStack>> results, final String name) {
		super(properties);
		this.ticks = ticks;
		this.input = input;
		this.results = results;
		this.name = name;
	}

	private ItemStack find(final Player player) {
		for (int slot = 0; slot < player.getInventory().getContainerSize(); slot++) {
			if (this.input.test(player.getInventory().getItem(slot))) {
				return player.getInventory().getItem(slot);
			}
		}

		return ItemStack.EMPTY;
	}

	@Override
	public InteractionResult use(final Level level, final Player player, final InteractionHand hand) {
		if (this.find(player).isEmpty()) {
			if (!level.isClientSide()) {
				player.sendOverlayMessage(Component.translatable("message.from-ashes." + this.name + ".nothing"));
			}

			return InteractionResult.FAIL;
		}

		player.startUsingItem(hand);
		return InteractionResult.CONSUME;
	}

	@Override
	public void onUseTick(final Level level, final LivingEntity user, final ItemStack stack, final int ticksRemaining) {
		ItemStack piece = user instanceof Player player ? this.find(player) : ItemStack.EMPTY;
		if (!(level instanceof ServerLevel server) || ticksRemaining % STROKE != 0 || piece.isEmpty()) {
			return;
		}

		float progress = 1.0F - ticksRemaining / (float) this.ticks;
		server.playSound(null, user.blockPosition(), SoundEvents.BRUSH_GENERIC, SoundSource.PLAYERS, 0.5F, 1.1F + 0.4F * progress);
		var hand = user.getEyePosition().add(user.getLookAngle().scale(0.6)).add(0.0, -0.3, 0.0);
		server.sendParticles(new ItemParticleOption(ParticleTypes.ITEM, ItemStackTemplate.fromNonEmptyStack(piece)), hand.x, hand.y, hand.z, 2, 0.05, 0.05, 0.05, 0.02);
	}

	@Override
	public ItemStack finishUsingItem(final ItemStack stack, final Level level, final LivingEntity user) {
		if (!(level instanceof ServerLevel) || !(user instanceof Player player)) {
			return stack;
		}

		ItemStack piece = this.find(player);
		if (!piece.isEmpty()) {
			List<ItemStack> results = this.results.apply(piece);
			piece.shrink(1);
			for (ItemStack result : results) {
				player.getInventory().placeItemBackInInventory(result, Prediction.SERVER_ONLY);
			}

			stack.hurtAndBreak(1, player, user.getUsedItemHand().asEquipmentSlot());
		}

		return stack;
	}

	@Override
	public int getUseDuration(final ItemStack stack, final LivingEntity user) {
		return this.ticks;
	}

	@Override
	public ItemUseAnimation getUseAnimation(final ItemStack stack) {
		return ItemUseAnimation.BRUSH;
	}

	@Override
	public void appendHoverText(final ItemStack stack, final Item.TooltipContext context, final TooltipDisplay display, final Consumer<Component> lines, final TooltipFlag flag) {
		lines.accept(Component.translatable("tooltip.from-ashes." + this.name).withStyle(ChatFormatting.GRAY));
	}
}
