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
import net.minecraft.advancements.triggers.Criterion;
import net.minecraft.advancements.triggers.EffectsChangedTrigger;
import net.minecraft.advancements.triggers.InventoryChangeTrigger;
import net.minecraft.advancements.triggers.PlayerTrigger;
import net.minecraft.core.GlobalPos;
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
import net.minecraft.world.entity.LivingEntity;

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
 * already. One whose name starts with {@code urgent} does not wait for its turn. The text is {@code thought.<namespace>.<name>}.
 */
public final class Thoughts implements AshesModule {
	/** Someone with one of these only thinks of what is urgent. */
	public static final TagKey<MobEffect> NO_TIME_TO_THINK = TagKey.create(Registries.MOB_EFFECT, Ashes.id("no_time_to_think"));
	private static final String FOLDER = "thought/";
	private static final String KNOWN = "known";
	private static final String URGENT = "urgent";
	private static final int STEP = 10;
	private static final int SENSES = 20;
	private static final int AFTER_BLOW = 160;
	/** How far you can walk from what you saw or did, and still have it in mind. */
	private static final int NEAR = 16;
	/** Vanilla looks at where a player is, and at what, once a second. */
	private static final int JUST_NOW = 60;

	private static final NoticeTrigger NOTICE = Registry.register(BuiltInRegistries.TRIGGER_TYPES, Ashes.id("notice"), new NoticeTrigger());
	private static final Map<UUID, Mind<Moment, GlobalPos>> MINDS = new HashMap<>();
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
			mind(player).notice(new Moment(advancement.id(), criterion), GlobalPos.of(player.level().dimension(), player.blockPosition()), criterion.startsWith(URGENT));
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
		if (time % STEP != 0 || player.isCreative() || player.isSpectator()) {
			return;
		}

		// The guide asks for it as well, also without thoughts.
		if (time % SENSES == 0 && player.isAlive()) {
			NOTICE.trigger(player);
		}

		if (!AshesConfig.get().thoughts) {
			return;
		}

		Mind<Moment, GlobalPos> mind = mind(player);
		Mind.Mood mood = mind.isEmpty() ? Mind.Mood.CALM : mood(player);
		mind.pass(STEP, mood);
		if (mood != Mind.Mood.BUSY) {
			Moment moment = mind.next((next, where, ago) -> fits(player, next, where, ago));
			if (moment != null && think(player, moment)) {
				mind.thought();
			}
		}
	}

	/** A thought about an axe is no use once the axe is gone. */
	private static boolean fits(final ServerPlayer player, final Moment moment, final GlobalPos where, final int ago) {
		AdvancementHolder advancement = player.level().getServer().getAdvancements().get(moment.thought);
		Criterion<?> criterion = advancement == null ? null : advancement.value().criteria().get(moment.criterion);
		if (criterion == null) {
			return false;
		}

		return switch (criterion.triggerInstance()) {
			case InventoryChangeTrigger.TriggerInstance items -> items.items().stream().allMatch(item -> player.getInventory().contains(stack -> item.test(stack)));
			case EffectsChangedTrigger.TriggerInstance effects -> effects.effects().isEmpty() || effects.effects().get().matches((LivingEntity) player);
			case NoticeTrigger.Instance noticed -> noticed.lasts(player) && (noticed.asleep().isPresent() || isNear(player, where));
			case PlayerTrigger.TriggerInstance _ -> ago <= JUST_NOW;
			default -> isNear(player, where);
		};
	}

	private static boolean isNear(final ServerPlayer player, final GlobalPos where) {
		return where.isCloseEnough(player.level().dimension(), player.blockPosition(), NEAR);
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
			ServerPlayNetworking.send(player, new Thought(moment.thought, moment.criterion.startsWith(URGENT)));
		}

		return true;
	}

	/** No thoughts while you fight, burn, drown, fall or sleep, and only urgent ones while you bleed or freeze. */
	private static Mind.Mood mood(final ServerPlayer player) {
		if (!player.isAlive() || player.isSleeping() || player.isOnFire() || player.isUnderWater() || player.fallDistance >= 3.0
			|| player.getLastHurtByMob() != null && player.tickCount - player.getLastHurtByMobTimestamp() <= AFTER_BLOW
			|| player.getLastHurtMob() != null && player.tickCount - player.getLastHurtMobTimestamp() <= AFTER_BLOW) {
			return Mind.Mood.BUSY;
		}

		Feeling.Level feeling = Warmth.feeling(player).level();
		boolean worried = feeling == Feeling.Level.FREEZING || feeling == Feeling.Level.OVERHEATED || player.getLastDamageSource() != null
			|| player.getActiveEffects().stream().anyMatch(effect -> effect.getEffect().is(NO_TIME_TO_THINK));
		return worried ? Mind.Mood.WORRIED : Mind.Mood.CALM;
	}

	private static Mind<Moment, GlobalPos> mind(final ServerPlayer player) {
		return MINDS.computeIfAbsent(player.getUUID(), id -> new Mind<>());
	}

	private static AdvancementProgress progress(final ServerPlayer player, final AdvancementHolder advancement) {
		return player.getAdvancements().getOrStartProgress(advancement);
	}

	/** Which thought came up, and because of what. */
	private record Moment(Identifier thought, String criterion) {
	}

	/**
	 * Think this now.
	 *
	 * @param urgent does not wait until the last one has faded
	 */
	public record Thought(Identifier id, boolean urgent) implements CustomPacketPayload {
		public static final Type<Thought> TYPE = new Type<>(Ashes.id("thought"));
		static final StreamCodec<RegistryFriendlyByteBuf, Thought> CODEC = StreamCodec.composite(Identifier.STREAM_CODEC, Thought::id, ByteBufCodecs.BOOL, Thought::urgent, Thought::new);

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
