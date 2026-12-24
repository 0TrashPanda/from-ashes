package dev.trashpanda.fromashes.thirst;

import com.mojang.serialization.Codec;
import com.mojang.serialization.codecs.RecordCodecBuilder;
import dev.trashpanda.fromashes.core.Ashes;
import dev.trashpanda.fromashes.core.AshesConfig;
import dev.trashpanda.fromashes.core.AshesModule;
import dev.trashpanda.fromashes.core.ConsumeEvents;
import dev.trashpanda.fromashes.core.Effort;
import dev.trashpanda.fromashes.warmth.Warmth;
import net.fabricmc.fabric.api.attachment.v1.AttachmentRegistry;
import net.fabricmc.fabric.api.attachment.v1.AttachmentSyncPredicate;
import net.fabricmc.fabric.api.attachment.v1.AttachmentType;
import net.fabricmc.fabric.api.event.Event;
import net.fabricmc.fabric.api.event.EventFactory;
import net.fabricmc.fabric.api.event.lifecycle.v1.ServerTickEvents;
import net.minecraft.network.chat.Component;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.tags.TagKey;
import net.minecraft.world.entity.ai.attributes.AttributeInstance;
import net.minecraft.world.entity.ai.attributes.AttributeModifier;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;

import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

/** Players need water, about once a day. */
public final class Thirst implements AshesModule {
	/** Called after a player drank water, from a container or a river. */
	public static final Event<Drank> DRANK = EventFactory.createArrayBacked(Drank.class, listeners -> (player, quality, amount) -> {
		for (Drank listener : listeners) {
			listener.onDrank(player, quality, amount);
		}
	});

	private static final AttachmentType<Store> STORE = AttachmentRegistry.createPersistent(Ashes.id("water"), Store.CODEC);
	/** Half drops, for the bar on the screen. */
	private static final AttachmentType<Integer> SHOWN = AttachmentRegistry.create(Ashes.id("water_shown"),
		builder -> builder.syncWith(ByteBufCodecs.VAR_INT.cast(), AttachmentSyncPredicate.targetOnly()));

	/** Food and drinks with water in them. The first match counts. */
	private static final Map<TagKey<Item>, Integer> WET_FOOD = new LinkedHashMap<>();
	private static final int INTERVAL = 20;
	private static final float LONGEST_STEP = 600.0F;
	/** A step longer than this was a night in bed. */
	private static final float NIGHT = 60.0F;
	private static final int SECONDS_PER_DAMAGE = 4;
	private static final AttributeModifier SLOW = new AttributeModifier(Ashes.id("thirst"), -0.15, AttributeModifier.Operation.ADD_MULTIPLIED_TOTAL);

	static {
		WET_FOOD.put(Ashes.itemTag("water/plenty"), 6);
		WET_FOOD.put(Ashes.itemTag("water/some"), 3);
		WET_FOOD.put(Ashes.itemTag("water/little"), 1);
	}

	@Override
	public void initialize() {
		Drinking.initialize();
		ServerTickEvents.END_LEVEL_TICK.register(level -> level.players().forEach(player -> {
			if ((level.getGameTime() + player.getId()) % INTERVAL == 0) {
				update(level, player);
			}
		}));
		ConsumeEvents.CONSUMED.register((player, stack) -> {
			int water = waterIn(stack);
			if (water > 0) {
				add(player, water);
			}
		});
	}

	/** 0 to 20. */
	public static float of(final Player player) {
		Store store = player.getAttached(STORE);
		return store == null ? ThirstMath.FULL : store.water();
	}

	/** What the bar shows: 20 half drops at most. Known on both sides. */
	public static int shown(final Player player) {
		return player.getAttachedOrElse(SHOWN, ThirstMath.FULL);
	}

	/** Whether this player needs water at all. Known on both sides; the server's settings decide. */
	public static boolean affects(final Player player) {
		return player.hasAttached(SHOWN);
	}

	public static void set(final ServerPlayer player, final float water) {
		float kept = Math.clamp(water, 0.0F, ThirstMath.FULL);
		player.setAttached(STORE, new Store(kept, player.level().getOverworldClockTime()));
		int shown = (int) Math.ceil(kept);
		if (!affects(player) || shown(player) != shown) {
			int before = shown(player);
			player.setAttached(SHOWN, shown);
			if (shown < before && (shown == ThirstMath.WEAK || shown == 0)) {
				player.sendOverlayMessage(Component.translatable("message.from-ashes.thirst." + (shown == 0 ? "dry" : "thirsty")));
			}
		}

		weaken(player, shown < ThirstMath.WEAK);
	}

	public static void add(final ServerPlayer player, final float water) {
		if (affects(player)) {
			set(player, of(player) + water);
		}
	}

	/** Drinks water and tells everyone who cares about where it came from. */
	public static void drink(final ServerPlayer player, final WaterQuality quality, final float amount) {
		add(player, quality == WaterQuality.SALT ? -0.5F * amount : amount);
		if (quality == WaterQuality.SALT) {
			player.sendOverlayMessage(Component.translatable("message.from-ashes.thirst.salt"));
		}

		DRANK.invoker().onDrank(player, quality, amount);
	}

	static int waterIn(final ItemStack stack) {
		return WET_FOOD.entrySet().stream().filter(entry -> stack.is(entry.getKey())).findFirst().map(Map.Entry::getValue).orElse(0);
	}

	private static void update(final ServerLevel level, final ServerPlayer player) {
		if (!AshesConfig.get().thirst || player.isCreative() || player.isSpectator() || !player.isAlive()) {
			player.removeAttached(SHOWN);
			weaken(player, false);
			return;
		}

		Store store = player.getAttached(STORE);
		long clock = level.getOverworldClockTime();
		float seconds = store == null ? 1.0F : Math.clamp((clock - store.clock()) / 20.0F, 1.0F, LONGEST_STEP);
		boolean slept = seconds > NIGHT || player.isSleeping();
		set(player, of(player) - ThirstMath.loss(seconds, Warmth.of(player), Effort.of(player), slept) * (float) AshesConfig.get().thirstSpeed);
		if (of(player) == 0.0F && player.tickCount / INTERVAL % SECONDS_PER_DAMAGE == 0) {
			player.hurtServer(level, player.damageSources().dryOut(), 1.0F);
		}
	}

	private static void weaken(final ServerPlayer player, final boolean weak) {
		for (var attribute : List.of(Attributes.MOVEMENT_SPEED, Attributes.BLOCK_BREAK_SPEED)) {
			AttributeInstance instance = player.getAttribute(attribute);
			if (instance != null && weak != instance.hasModifier(SLOW.id())) {
				if (weak) {
					instance.addTransientModifier(SLOW);
				} else {
					instance.removeModifier(SLOW.id());
				}
			}
		}
	}

	@FunctionalInterface
	public interface Drank {
		void onDrank(ServerPlayer player, WaterQuality quality, float amount);
	}

	private record Store(float water, long clock) {
		static final Codec<Store> CODEC = RecordCodecBuilder.create(instance -> instance.group(
			Codec.FLOAT.fieldOf("water").forGetter(Store::water),
			Codec.LONG.fieldOf("clock").forGetter(Store::clock)
		).apply(instance, Store::new));
	}
}
