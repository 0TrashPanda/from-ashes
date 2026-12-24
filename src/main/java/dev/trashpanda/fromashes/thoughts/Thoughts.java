package dev.trashpanda.fromashes.thoughts;

import dev.trashpanda.fromashes.core.Ashes;
import dev.trashpanda.fromashes.core.AshesConfig;
import dev.trashpanda.fromashes.core.AshesModule;
import dev.trashpanda.fromashes.warmth.Feeling;
import dev.trashpanda.fromashes.warmth.Warmth;
import net.fabricmc.fabric.api.event.lifecycle.v1.ServerLifecycleEvents;
import net.fabricmc.fabric.api.event.lifecycle.v1.ServerTickEvents;
import net.fabricmc.fabric.api.networking.v1.PayloadTypeRegistry;
import net.fabricmc.fabric.api.networking.v1.ServerPlayConnectionEvents;
import net.fabricmc.fabric.api.networking.v1.ServerPlayNetworking;
import net.minecraft.advancements.AdvancementHolder;
import net.minecraft.advancements.AdvancementProgress;
import net.minecraft.core.Registry;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.core.registries.Registries;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.chat.Component;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.resources.Identifier;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.tags.TagKey;
import net.minecraft.world.effect.MobEffect;

import java.util.Comparator;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.UUID;
import java.util.stream.Collectors;
import java.util.stream.StreamSupport;

/**
 * Your character has one short thought the first time something matters. It gives a direction, never a recipe.
 *
 * <p>A thought is an advancement without a display, in the folder {@code advancement/thought}, so vanilla watches for the moment and remembers per player what
 * was thought. Any criterion brings the thought up, except those whose name starts with {@code known}: they settle it in silence, because the player found out
 * already. The text is {@code thought.<namespace>.<name>}.
 */
public final class Thoughts implements AshesModule {
	/** Someone with one of these has other worries. */
	public static final TagKey<MobEffect> NO_TIME_TO_THINK = TagKey.create(Registries.MOB_EFFECT, Ashes.id("no_time_to_think"));
	private static final String FOLDER = "thought/";
	private static final String KNOWN = "known";
	private static final int STEP = 10;
	private static final int SENSES = 20;
	private static final int AFTER_BLOW = 160;

	private static final NoticeTrigger NOTICE = Registry.register(BuiltInRegistries.TRIGGER_TYPES, Ashes.id("notice"), new NoticeTrigger());
	private static final Map<UUID, Mind<Moment>> MINDS = new HashMap<>();
	/** Set while a thought is really being thought, so that it is not queued again. */
	private static boolean thinking;

	@Override
	public void initialize() {
		PayloadTypeRegistry.clientboundPlay().register(Thought.TYPE, Thought.CODEC);
		PayloadTypeRegistry.clientboundPlay().register(Memories.TYPE, Memories.CODEC);
		ServerTickEvents.END_LEVEL_TICK.register(level -> level.players().forEach(player -> tick(player, level.getGameTime() + player.getId())));
		ServerPlayConnectionEvents.JOIN.register((handler, sender, server) -> {
			if (ServerPlayNetworking.canSend(handler, Memories.TYPE)) {
				sender.sendPacket(new Memories(memories(handler.getPlayer())));
			}
		});
		ServerPlayConnectionEvents.DISCONNECT.register((handler, server) -> MINDS.remove(handler.getPlayer().getUUID()));
		ServerLifecycleEvents.SERVER_STOPPED.register(server -> MINDS.clear());
	}

	public static boolean isThought(final Identifier advancement) {
		return advancement.getPath().startsWith(FOLDER);
	}

	/** What the player thinks, for example {@code thought.from-ashes.first_night}. */
	public static Component text(final Identifier thought) {
		return Component.translatable("thought." + thought.getNamespace() + "." + thought.getPath().substring(FOLDER.length()).replace('/', '.'));
	}

	/** Called before vanilla awards a criterion. True keeps it open, because the thought waits for a good moment. */
	public static boolean waits(final ServerPlayer player, final AdvancementHolder advancement, final String criterion) {
		if (thinking || !isThought(advancement.id()) || criterion.startsWith(KNOWN)) {
			return false;
		}

		if (AshesConfig.get().thoughts && !player.isCreative() && !player.isSpectator()) {
			mind(player).notice(new Moment(advancement.id(), criterion));
		}

		return true;
	}

	/** Every thought this player has had, the oldest first. What they found out without one is not among them. */
	public static List<Identifier> memories(final ServerPlayer player) {
		return player.level().getServer().getAdvancements().getAllAdvancements().stream()
			.filter(advancement -> isThought(advancement.id()))
			.filter(advancement -> StreamSupport.stream(progress(player, advancement).getCompletedCriteria().spliterator(), false).anyMatch(name -> !name.startsWith(KNOWN)))
			.sorted(Comparator.comparing(advancement -> progress(player, advancement).getFirstProgressDate()))
			.map(AdvancementHolder::id)
			.toList();
	}

	/** Whether this is settled: thought of, or found out. */
	public static boolean isSettled(final ServerPlayer player, final Identifier thought) {
		AdvancementHolder advancement = player.level().getServer().getAdvancements().get(thought);
		return advancement != null && progress(player, advancement).isDone();
	}

	/** What is on the tip of their tongue. */
	public static Set<Identifier> waiting(final ServerPlayer player) {
		return mind(player).waiting().stream().map(Moment::thought).collect(Collectors.toUnmodifiableSet());
	}

	private static void tick(final ServerPlayer player, final long time) {
		if (!AshesConfig.get().thoughts || time % STEP != 0 || player.isCreative() || player.isSpectator()) {
			return;
		}

		if (time % SENSES == 0 && player.isAlive()) {
			NOTICE.trigger(player);
		}

		Mind<Moment> mind = mind(player);
		mind.pass(STEP, mind.isEmpty() || isCalm(player));
		if (!mind.isEmpty() && isCalm(player)) {
			for (Moment moment = mind.next(); moment != null; moment = mind.next()) {
				if (think(player, moment)) {
					mind.thought();
				}
			}
		}
	}

	private static boolean think(final ServerPlayer player, final Moment moment) {
		AdvancementHolder advancement = player.level().getServer().getAdvancements().get(moment.thought);
		if (advancement == null || progress(player, advancement).isDone()) {
			return false;
		}

		thinking = true;
		try {
			player.getAdvancements().award(advancement, moment.criterion);
		} finally {
			thinking = false;
		}

		if (!progress(player, advancement).isDone()) {
			return false;
		}

		if (ServerPlayNetworking.canSend(player, Thought.TYPE)) {
			ServerPlayNetworking.send(player, new Thought(moment.thought));
		}

		return true;
	}

	/** No thoughts while you fight, bleed, freeze, burn, drown, fall or sleep. */
	private static boolean isCalm(final ServerPlayer player) {
		Feeling.Level feeling = Warmth.feeling(player).level();
		return player.isAlive() && !player.isSleeping() && !player.isOnFire() && !player.isUnderWater() && player.fallDistance < 3.0
			&& feeling != Feeling.Level.FREEZING && feeling != Feeling.Level.OVERHEATED
			&& player.getActiveEffects().stream().noneMatch(effect -> effect.getEffect().is(NO_TIME_TO_THINK))
			&& player.getLastDamageSource() == null
			&& (player.getLastHurtByMob() == null || player.tickCount - player.getLastHurtByMobTimestamp() > AFTER_BLOW)
			&& (player.getLastHurtMob() == null || player.tickCount - player.getLastHurtMobTimestamp() > AFTER_BLOW);
	}

	private static Mind<Moment> mind(final ServerPlayer player) {
		return MINDS.computeIfAbsent(player.getUUID(), id -> new Mind<>());
	}

	private static AdvancementProgress progress(final ServerPlayer player, final AdvancementHolder advancement) {
		return player.getAdvancements().getOrStartProgress(advancement);
	}

	/** Which thought came up, and because of what. */
	private record Moment(Identifier thought, String criterion) {
	}

	/** Think this now. */
	public record Thought(Identifier id) implements CustomPacketPayload {
		public static final Type<Thought> TYPE = new Type<>(Ashes.id("thought"));
		static final StreamCodec<RegistryFriendlyByteBuf, Thought> CODEC = StreamCodec.composite(Identifier.STREAM_CODEC, Thought::id, Thought::new);

		@Override
		public Type<Thought> type() {
			return TYPE;
		}
	}

	/** Everything you thought before, sent once when you join. */
	public record Memories(List<Identifier> ids) implements CustomPacketPayload {
		public static final Type<Memories> TYPE = new Type<>(Ashes.id("memories"));
		static final StreamCodec<RegistryFriendlyByteBuf, Memories> CODEC =
			StreamCodec.composite(Identifier.STREAM_CODEC.apply(ByteBufCodecs.list()), Memories::ids, Memories::new);

		@Override
		public Type<Memories> type() {
			return TYPE;
		}
	}
}
