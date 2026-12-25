package dev.trashpanda.fromashes.refining;

import dev.trashpanda.fromashes.core.Hints;
import net.minecraft.ChatFormatting;
import net.minecraft.core.BlockPos;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.tags.FluidTags;
import net.minecraft.util.Prediction;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.ItemUseAnimation;
import net.minecraft.world.item.TooltipFlag;
import net.minecraft.world.item.component.TooltipDisplay;
import net.minecraft.world.level.ClipContext;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.HitResult;
import org.jspecify.annotations.Nullable;

import java.util.function.Consumer;

/** Swirls crushed rock in water, so the light bits wash over the rim. Works at any water, from a stream to a puddle. */
public final class WashingPanItem extends Item {
	public static final int PIECES = 4;
	public static final int TICKS = 40;
	private static final int SWIRL = 8;

	public WashingPanItem(final Properties properties) {
		super(properties);
	}

	@Override
	public InteractionResult use(final Level level, final Player player, final InteractionHand hand) {
		if (water(level, player) == null) {
			Hints.say(player, "pan.needs_water");
			return InteractionResult.PASS;
		}

		if (crushed(player).isEmpty()) {
			if (!level.isClientSide()) {
				player.sendOverlayMessage(Component.translatable("message.from-ashes.pan.nothing"));
			}

			return InteractionResult.FAIL;
		}

		player.startUsingItem(hand);
		return InteractionResult.CONSUME;
	}

	@Override
	public void onUseTick(final Level level, final LivingEntity user, final ItemStack pan, final int ticksLeft) {
		if (level instanceof ServerLevel server && user instanceof Player player && ticksLeft % SWIRL == 0) {
			BlockHitResult water = water(level, player);
			if (water == null) {
				player.stopUsingItem();
				return;
			}

			var at = water.getLocation();
			server.sendParticles(ParticleTypes.SPLASH, at.x, at.y + 0.1, at.z, 5, 0.15, 0.0, 0.15, 0.0);
			server.playSound(null, BlockPos.containing(at), SoundEvents.PLAYER_SWIM, SoundSource.PLAYERS, 0.25F, 1.3F + 0.3F * server.getRandom().nextFloat());
		}
	}

	@Override
	public ItemStack finishUsingItem(final ItemStack pan, final Level level, final LivingEntity user) {
		if (level instanceof ServerLevel server && user instanceof Player player && water(level, player) != null) {
			ItemStack crushed = crushed(player);
			if (crushed.getItem() instanceof CrushedItem item) {
				int count = Math.min(PIECES, crushed.getCount());
				crushed.consume(count, player);
				for (int i = 0; i < count; i++) {
					player.getInventory().placeItemBackInInventory(Refining.sort(item.mineral(), Method.PAN, server.getRandom()), Prediction.SERVER_ONLY);
				}

				pan.hurtAndBreak(1, player, player.getUsedItemHand());
			}
		}

		return pan;
	}

	@Override
	public int getUseDuration(final ItemStack pan, final LivingEntity user) {
		return TICKS;
	}

	@Override
	public ItemUseAnimation getUseAnimation(final ItemStack pan) {
		return ItemUseAnimation.BRUSH;
	}

	/** The other hand decides which kind when you carry several. */
	private static ItemStack crushed(final Player player) {
		for (InteractionHand hand : InteractionHand.values()) {
			if (player.getItemInHand(hand).getItem() instanceof CrushedItem) {
				return player.getItemInHand(hand);
			}
		}

		for (ItemStack stack : player.getInventory()) {
			if (stack.getItem() instanceof CrushedItem) {
				return stack;
			}
		}

		return ItemStack.EMPTY;
	}

	private static @Nullable BlockHitResult water(final Level level, final Player player) {
		BlockHitResult hit = getPlayerPOVHitResult(level, player, ClipContext.Fluid.ANY);
		return hit.getType() == HitResult.Type.BLOCK && level.getFluidState(hit.getBlockPos()).is(FluidTags.WATER) ? hit : null;
	}

	@Override
	public void appendHoverText(final ItemStack stack, final TooltipContext context, final TooltipDisplay display, final Consumer<Component> lines, final TooltipFlag flag) {
		lines.accept(Component.translatable("tooltip.from-ashes.washing_pan").withStyle(ChatFormatting.GRAY));
	}
}
