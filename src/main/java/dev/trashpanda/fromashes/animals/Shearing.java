package dev.trashpanda.fromashes.animals;

import dev.trashpanda.fromashes.core.AshesConfig;
import dev.trashpanda.fromashes.core.CuttingTools;
import net.fabricmc.fabric.api.event.player.UseEntityCallback;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.Shearable;
import net.minecraft.world.entity.animal.Animal;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.gameevent.GameEvent;

/** A sharp edge cuts wool as well as shears do, but the sheep has to let you. */
final class Shearing {
	private Shearing() {
	}

	static void initialize() {
		UseEntityCallback.EVENT.register((player, level, hand, entity, hit) -> use(player, hand, entity));
	}

	private static InteractionResult use(final Player player, final InteractionHand hand, final Entity entity) {
		ItemStack tool = player.getItemInHand(hand);
		if (hand != InteractionHand.MAIN_HAND || player.isSpectator() || !tool.is(CuttingTools.TAG)
			|| !(entity instanceof Animal animal && animal instanceof Shearable fleece) || !animal.isAlive() || !fleece.readyForShearing()) {
			return InteractionResult.PASS;
		}

		if (!(player.level() instanceof ServerLevel level)) {
			return InteractionResult.SUCCESS;
		}

		if (AshesConfig.get().wildAnimals && !Animals.trusts(animal)) {
			player.sendOverlayMessage(Component.translatable("message.from-ashes.animals.no_shearing"));
			return InteractionResult.SUCCESS;
		}

		fleece.shear(level, SoundSource.PLAYERS, tool);
		animal.gameEvent(GameEvent.SHEAR, player);
		CuttingTools.wear(tool, player);
		return InteractionResult.SUCCESS;
	}
}
