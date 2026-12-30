package dev.trashpanda.fromashes.thirst;

import dev.trashpanda.fromashes.core.Ashes;
import dev.trashpanda.fromashes.weather.LocalWeather;
import net.fabricmc.fabric.api.attachment.v1.AttachmentRegistry;
import net.fabricmc.fabric.api.attachment.v1.AttachmentType;
import net.minecraft.core.BlockPos;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.ClipContext;
import net.minecraft.world.phys.HitResult;
import net.minecraft.world.phys.Vec3;

/** Water that falls from the sky, for whoever looks up and holds something out. */
final class Rain {
	/** Ticks for one sip in a cloudburst. A drizzle takes three times as long. */
	private static final float SIP = 15.0F;
	private static final float THINNEST = 0.3F;
	/** How far up you have to look: a third of the way. */
	private static final double UP = 0.5;
	/** Ticks after which a bowl that nobody held up is empty again. */
	private static final int SPILLS = 100;

	private static final AttachmentType<Long> NEXT = AttachmentRegistry.create(Ashes.id("next_rain"));
	private static final AttachmentType<Caught> CAUGHT = AttachmentRegistry.create(Ashes.id("caught_rain"));

	private record Caught(int sips, long at) {
	}

	private Rain() {
	}

	/** Whether this player holds their face or their hands up into the rain. Snow does not count. */
	static boolean fallsOn(final Player player) {
		if (player.isUnderWater() || player.getLookAngle().y < UP) {
			return false;
		}

		Vec3 eyes = player.getEyePosition();
		if (!player.level().isRainingAt(BlockPos.containing(eyes).above())) {
			return false;
		}

		Vec3 end = eyes.add(player.getLookAngle().scale(player.blockInteractionRange()));
		return player.level().clip(new ClipContext(eyes, end, ClipContext.Block.OUTLINE, ClipContext.Fluid.NONE, player)).getType() == HitResult.Type.MISS;
	}

	/** Ticks until the next sip has come together. */
	static int takes(final Player player) {
		return Math.round(SIP / Math.max(THINNEST, LocalWeather.rain(player.level(), player.blockPosition())));
	}

	/** Whether there is another sip in what the player holds up. Both sides keep their own time, and the server is a little early. */
	static boolean gathers(final Player player) {
		long now = player.level().getGameTime();
		if (now < player.getAttachedOrElse(NEXT, 0L)) {
			return false;
		}

		int takes = takes(player);
		player.setAttached(NEXT, now + (player.level().isClientSide() ? takes : Drinking.early(takes)));
		return true;
	}

	/** One more sip in the bowl. Returns true when it is full. */
	static boolean fillsBowl(final Player player) {
		long now = player.level().getGameTime();
		Caught before = player.getAttachedOrElse(CAUGHT, new Caught(0, now));
		int sips = now - before.at > SPILLS ? 1 : before.sips + 1;
		if (sips >= Drinking.BOWL) {
			player.removeAttached(CAUGHT);
			return true;
		}

		player.setAttached(CAUGHT, new Caught(sips, now));
		return false;
	}
}
