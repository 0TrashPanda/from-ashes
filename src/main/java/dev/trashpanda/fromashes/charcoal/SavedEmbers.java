package dev.trashpanda.fromashes.charcoal;

import dev.trashpanda.fromashes.fire.Campfires;
import dev.trashpanda.fromashes.thirst.Drinking;
import net.fabricmc.fabric.api.event.player.UseBlockCallback;
import net.minecraft.core.BlockPos;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.BlockItem;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.entity.CampfireBlockEntity;
import net.minecraft.world.phys.BlockHitResult;

/** Earth or water on the embers of a campfire saves some charcoal. Ash does the opposite: under it they live on until the morning. */
final class SavedEmbers {
	private SavedEmbers() {
	}

	static void register() {
		UseBlockCallback.EVENT.register(SavedEmbers::use);
	}

	private static InteractionResult use(final Player player, final Level level, final InteractionHand hand, final BlockHitResult hit) {
		BlockPos pos = hit.getBlockPos();
		ItemStack held = player.getItemInHand(hand);
		// Sneaking still places the earth.
		if (player.isSpectator() || player.isSecondaryUseActive() || !player.mayBuild() || !level.mayInteract(player, pos)
			|| !(level.getBlockEntity(pos) instanceof CampfireBlockEntity campfire) || !Campfires.endsEmbers(level.getBlockState(pos), campfire, held)) {
			return InteractionResult.PASS;
		}

		boolean wet = Drinking.holdsWater(held);
		if (!wet && !(held.getItem() instanceof BlockItem)) {
			return InteractionResult.PASS;
		}

		if (level instanceof ServerLevel server) {
			if (!Campfires.hasCoals(campfire)) {
				player.sendOverlayMessage(Component.translatable("message.from-ashes.embers.too_few"));
				return InteractionResult.SUCCESS;
			}

			if (wet) {
				Drinking.pourOut(player, hand);
				server.playSound(null, pos, SoundEvents.BOTTLE_EMPTY, SoundSource.PLAYERS, 0.8F, 0.7F);
			} else {
				held.consume(1, player);
			}

			Campfires.saveCoals(server, pos, campfire, wet);
			player.sendOverlayMessage(Component.translatable("message.from-ashes.embers.saved"));
		}

		return InteractionResult.SUCCESS;
	}
}
