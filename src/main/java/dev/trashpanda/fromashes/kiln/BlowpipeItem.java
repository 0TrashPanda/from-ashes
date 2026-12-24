package dev.trashpanda.fromashes.kiln;

import net.minecraft.ChatFormatting;
import net.minecraft.core.BlockPos;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.ItemUseAnimation;
import net.minecraft.world.item.TooltipFlag;
import net.minecraft.world.item.component.TooltipDisplay;
import net.minecraft.world.item.context.UseOnContext;
import net.minecraft.world.level.ClipContext;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.HitResult;

import java.util.function.Consumer;

/** A reed with a clay tip. Hold use on a burning kiln to blow air into the coals. */
public final class BlowpipeItem extends Item {
	private static final int PUFF = 10;
	private static final int LONGEST = 72_000;
	private static final float EXHAUSTION = 0.03F;

	public BlowpipeItem(final Properties properties) {
		super(properties);
	}

	@Override
	public InteractionResult useOn(final UseOnContext context) {
		Player player = context.getPlayer();
		if (player == null || !(context.getLevel().getBlockState(context.getClickedPos()).getBlock() instanceof KilnBlock)) {
			return InteractionResult.PASS;
		}

		if (!context.getLevel().getBlockState(context.getClickedPos()).getValue(KilnBlock.LIT)) {
			if (!context.getLevel().isClientSide()) {
				player.sendOverlayMessage(Component.translatable("message.from-ashes.kiln.not_lit"));
			}

			return InteractionResult.FAIL;
		}

		player.startUsingItem(context.getHand());
		return InteractionResult.CONSUME;
	}

	@Override
	public void onUseTick(final Level level, final LivingEntity user, final ItemStack stack, final int ticksLeft) {
		if (!(level instanceof ServerLevel server) || !(user instanceof Player player) || (LONGEST - ticksLeft) % PUFF != 0) {
			return;
		}

		BlockHitResult hit = getPlayerPOVHitResult(level, player, ClipContext.Fluid.NONE);
		BlockPos pos = hit.getBlockPos();
		if (hit.getType() == HitResult.Type.BLOCK && level.getBlockEntity(pos) instanceof KilnBlockEntity kiln && kiln.getBlockState().getValue(KilnBlock.LIT)) {
			kiln.blow(server);
			player.sendOverlayMessage(kiln.describe());
			player.causeFoodExhaustion(EXHAUSTION);
		} else {
			player.stopUsingItem();
		}
	}

	@Override
	public int getUseDuration(final ItemStack stack, final LivingEntity user) {
		return LONGEST;
	}

	@Override
	public ItemUseAnimation getUseAnimation(final ItemStack stack) {
		return ItemUseAnimation.TOOT_HORN;
	}

	@Override
	public void appendHoverText(final ItemStack stack, final TooltipContext context, final TooltipDisplay display, final Consumer<Component> lines, final TooltipFlag flag) {
		lines.accept(Component.translatable("tooltip.from-ashes.blowpipe").withStyle(ChatFormatting.GRAY));
	}
}
