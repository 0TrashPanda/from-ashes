package dev.trashpanda.fromashes.hauling;

import dev.trashpanda.fromashes.core.Ashes;
import dev.trashpanda.fromashes.core.AshesModule;
import dev.trashpanda.fromashes.core.Effort;
import net.fabricmc.fabric.api.attachment.v1.AttachmentRegistry;
import net.fabricmc.fabric.api.attachment.v1.AttachmentSyncPredicate;
import net.fabricmc.fabric.api.attachment.v1.AttachmentType;
import net.fabricmc.fabric.api.event.lifecycle.v1.ServerTickEvents;
import net.fabricmc.fabric.api.networking.v1.PayloadTypeRegistry;
import net.fabricmc.fabric.api.networking.v1.ServerPlayNetworking;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.ai.attributes.AttributeInstance;
import net.minecraft.world.entity.ai.attributes.AttributeModifier;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.entity.player.Player;
import org.jspecify.annotations.Nullable;

/**
 * Taking hold of something heavy with both hands and walking it along. The server moves the load, from the keys the player presses. The
 * player's own client keeps them at their place beside it, as if they rode it. So nobody has to guess where the load will be, and several
 * players can hold the same one.
 */
public final class Hauling implements AshesModule {
	private static final AttachmentType<Hold> HOLD = AttachmentRegistry.create(Ashes.id("holds"),
		builder -> builder.syncWith(Hold.CODEC, AttachmentSyncPredicate.all()));
	private static final double LETS_GO = 3.5;
	/** Blocks per tick for each point of the walking speed attribute. Tired and hurt players push slower by themselves. */
	private static final double PACE = 2.158;
	/** Whoever walks a load up a step does not have to jump. */
	private static final AttributeModifier STEPS = new AttributeModifier(Ashes.id("hauling"), 0.5, AttributeModifier.Operation.ADD_VALUE);

	@Override
	public void initialize() {
		PayloadTypeRegistry.serverboundPlay().register(Hands.TYPE, Hands.CODEC);
		ServerPlayNetworking.registerGlobalReceiver(Hands.TYPE, (hands, context) -> {
			ServerPlayer player = context.player();
			Entity entity = player.level().getEntity(hands.entity());
			if (entity == null) {
				letGo(player);
			} else if (player.isWithinEntityInteractionRange(entity, 3.0)) {
				takeHold(player, entity);
			}
		});
		// Before the entities tick, so that the load moves in the same tick.
		ServerTickEvents.START_LEVEL_TICK.register(level -> level.players().forEach(player -> {
			if (player.hasAttached(HOLD)) {
				haul(level, player);
			}
		}));
	}

	/** Whether this player could take hold of it now. Known on both sides. */
	public static boolean canHold(final Player player, final Entity entity) {
		return entity instanceof Hauled && !entity.isRemoved() && player.isAlive() && !player.isSpectator() && !player.isPassenger() && !player.isSleeping()
			&& player.getMainHandItem().isEmpty();
	}

	public static void takeHold(final ServerPlayer player, final Entity entity) {
		if (canHold(player, entity)) {
			player.setAttached(HOLD, new Hold(entity.getId(), ((Hauled) entity).isHeldAtTheSide(player.position())));
			AttributeInstance step = player.getAttribute(Attributes.STEP_HEIGHT);
			if (step != null) {
				step.addOrUpdateTransientModifier(STEPS);
			}
		}
	}

	public static void letGo(final ServerPlayer player) {
		player.removeAttached(HOLD);
		AttributeInstance step = player.getAttribute(Attributes.STEP_HEIGHT);
		if (step != null) {
			step.removeModifier(STEPS.id());
		}
	}

	/** What a player holds. Known to everybody who sees them. */
	public static @Nullable Entity heldBy(final Player player) {
		Hold hold = player.getAttached(HOLD);
		Entity entity = hold == null ? null : player.level().getEntity(hold.entity());
		return entity instanceof Hauled ? entity : null;
	}

	/** Where a player who holds something should be. */
	public static Hauled.@Nullable Stand stand(final Player player) {
		return heldBy(player) instanceof Hauled load ? load.stand(player.position(), player.getAttached(HOLD).side()) : null;
	}

	private static void haul(final ServerLevel level, final ServerPlayer player) {
		Entity entity = heldBy(player);
		if (entity == null || !canHold(player, entity) || player.containerMenu != player.inventoryMenu || player.distanceTo(entity) > LETS_GO) {
			letGo(player);
			return;
		}

		Hauled load = (Hauled) entity;
		int hands = (int) level.players().stream().filter(other -> heldBy(other) instanceof Entity theirs && load.isOneLoadWith(theirs)).count();
		double pace = PACE * player.getAttributeValue(Attributes.MOVEMENT_SPEED);
		Effort.work(player, load.haul(player, player.getAttached(HOLD).side(), player.getLastClientMoveIntent(), pace, hands));
	}

	private record Hold(int entity, boolean side) {
		static final StreamCodec<RegistryFriendlyByteBuf, Hold> CODEC = StreamCodec.composite(ByteBufCodecs.VAR_INT, Hold::entity, ByteBufCodecs.BOOL, Hold::side, Hold::new);
	}

	/** The client says what the player takes hold of. {@link #NOTHING} to let go. */
	public record Hands(int entity) implements CustomPacketPayload {
		public static final int NOTHING = -1;
		public static final Type<Hands> TYPE = new Type<>(Ashes.id("hands"));
		static final StreamCodec<RegistryFriendlyByteBuf, Hands> CODEC = StreamCodec.composite(ByteBufCodecs.VAR_INT, Hands::entity, Hands::new);

		@Override
		public Type<Hands> type() {
			return TYPE;
		}
	}
}
