package dev.trashpanda.fromashes.butchering;

import dev.trashpanda.fromashes.core.Ashes;
import net.fabricmc.fabric.api.attachment.v1.AttachmentRegistry;
import net.fabricmc.fabric.api.attachment.v1.AttachmentType;
import net.fabricmc.fabric.api.event.lifecycle.v1.ServerTickEvents;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.MoverType;
import net.minecraft.world.entity.ai.attributes.AttributeInstance;
import net.minecraft.world.entity.ai.attributes.AttributeModifier;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.phys.Vec3;

/** Pulls a dead animal along behind you. The heavier it is, the slower you are. */
final class Dragging {
	private static final AttachmentType<Integer> DRAGS = AttachmentRegistry.create(Ashes.id("drags"));
	private static final double BEHIND = 1.6;
	private static final double LETS_GO = 5.0;
	private static final double FASTEST = 0.45;
	/** High enough to get it up a block. */
	private static final double LIFT = 1.05;
	private static final int SCRAPE = 12;

	private Dragging() {
	}

	static void initialize() {
		ServerTickEvents.END_LEVEL_TICK.register(level -> level.players().forEach(player -> {
			Integer id = player.getAttached(DRAGS);
			if (id != null) {
				pull(level, player, id);
			}
		}));
	}

	static void toggle(final ServerPlayer player, final Mob carcass, final double weight) {
		if (player.hasAttached(DRAGS)) {
			letGo(player);
			return;
		}

		player.setAttached(DRAGS, carcass.getId());
		slow(player, weight);
		player.sendOverlayMessage(Component.translatable("message.from-ashes.butchering.drag"));
	}

	private static void pull(final ServerLevel level, final ServerPlayer player, final int id) {
		if (!(level.getEntity(id) instanceof Mob carcass) || !Butchering.isCarcass(carcass) || !player.isAlive() || player.isSpectator()
			|| player.isPassenger() || player.distanceTo(carcass) > LETS_GO) {
			letGo(player);
			return;
		}

		Vec3 rope = player.position().subtract(carcass.position());
		double slack = rope.horizontalDistance() - BEHIND;
		if (slack <= 0.05) {
			return;
		}

		Vec3 step = rope.multiply(1.0, 0.0, 1.0).normalize().scale(Math.min(FASTEST, slack));
		if (rope.y > 0.3 && !level.noCollision(carcass, carcass.getBoundingBox().move(step))) {
			carcass.move(MoverType.SELF, new Vec3(0.0, LIFT, 0.0));
		}

		carcass.move(MoverType.SELF, step);
		carcass.setYRot((float) Math.toDegrees(Math.atan2(-rope.x, rope.z)) + 90.0F);
		carcass.setYBodyRot(carcass.getYRot());
		if (level.getGameTime() % SCRAPE == 0) {
			level.playSound(null, carcass.blockPosition(), SoundEvents.BRUSH_GENERIC, SoundSource.PLAYERS, 0.35F, 0.6F);
		}
	}

	private static void letGo(final ServerPlayer player) {
		player.removeAttached(DRAGS);
		slow(player, 0.0);
	}

	private static void slow(final ServerPlayer player, final double weight) {
		AttributeInstance speed = player.getAttribute(Attributes.MOVEMENT_SPEED);
		speed.removeModifier(Ashes.id("dragging"));
		if (weight > 0.0) {
			speed.addTransientModifier(new AttributeModifier(Ashes.id("dragging"), -weight, AttributeModifier.Operation.ADD_MULTIPLIED_TOTAL));
		}
	}
}
