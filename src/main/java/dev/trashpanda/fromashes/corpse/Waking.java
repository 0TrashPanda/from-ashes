package dev.trashpanda.fromashes.corpse;

import dev.trashpanda.fromashes.core.Ashes;
import dev.trashpanda.fromashes.core.AshesConfig;
import dev.trashpanda.fromashes.thirst.Thirst;
import dev.trashpanda.fromashes.warmth.Warmth;
import net.fabricmc.fabric.api.attachment.v1.AttachmentRegistry;
import net.fabricmc.fabric.api.attachment.v1.AttachmentType;
import net.fabricmc.fabric.api.entity.event.v1.ServerPlayerEvents;
import net.minecraft.ChatFormatting;
import net.minecraft.core.GlobalPos;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.MutableComponent;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.level.gamerules.GameRules;

/** Respawning: alive again, but weak, and with a hint where the old body is. */
final class Waking {
	private static final AttachmentType<GlobalPos> LAST_BODY = AttachmentRegistry.createPersistent(Ashes.id("last_corpse"), GlobalPos.CODEC);
	private static final AttachmentType<Weakness> WEAKNESS = AttachmentRegistry.createPersistent(Ashes.id("weakness"), Weakness.CODEC);
	private static final float CHILL = -0.2F;

	private Waking() {
	}

	static void initialize() {
		ServerPlayerEvents.AFTER_RESPAWN.register((old, player, alive) -> {
			if (!alive) {
				wake(old, player);
			}
		});
	}

	static void remember(final ServerPlayer player, final GlobalPos body) {
		player.setAttached(LAST_BODY, body);
	}

	private static void wake(final ServerPlayer old, final ServerPlayer player) {
		if (AshesConfig.get().wakeWeak && !player.isCreative() && !player.isSpectator() && !player.level().getGameRules().get(GameRules.KEEP_INVENTORY)) {
			Weakness weakness = old.getAttachedOrElse(WEAKNESS, Weakness.NONE).afterDeath(player.level().getOverworldClockTime());
			player.setAttached(WEAKNESS, weakness);
			player.setHealth(Math.min(player.getMaxHealth(), weakness.health()));
			player.getFoodData().setFoodLevel(weakness.reserves());
			player.getFoodData().setSaturation(0.0F);
			if (AshesConfig.get().thirst) {
				Thirst.set(player, weakness.reserves());
			}

			if (AshesConfig.get().bodyWarmth) {
				Warmth.set(player, CHILL, 0.0F);
			}

			player.sendSystemMessage(Component.translatable("message.from-ashes.corpse.weak" + (weakness.deaths() > 1 ? "er" : "")).withStyle(ChatFormatting.GRAY));
		}

		GlobalPos body = old.getAttached(LAST_BODY);
		if (body != null) {
			player.sendSystemMessage(whereIs(player, body).withStyle(ChatFormatting.GRAY));
		}
	}

	private static MutableComponent whereIs(final ServerPlayer player, final GlobalPos body) {
		if (!body.dimension().equals(player.level().dimension())) {
			return Component.translatable("message.from-ashes.corpse.elsewhere");
		}

		double dx = body.pos().getX() + 0.5 - player.getX();
		double dz = body.pos().getZ() + 0.5 - player.getZ();
		if (dx * dx + dz * dz < Bearing.CLOSE * Bearing.CLOSE) {
			return Component.translatable("message.from-ashes.corpse.close");
		}

		Bearing bearing = Bearing.of(dx, dz);
		return Component.translatable("message.from-ashes.corpse.far", Component.translatable("distance.from-ashes." + bearing.distance()), Component.translatable("direction.from-ashes." + bearing.direction()));
	}
}
