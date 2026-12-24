package dev.trashpanda.fromashes.food;

import com.mojang.serialization.Codec;
import com.mojang.serialization.codecs.RecordCodecBuilder;
import dev.trashpanda.fromashes.core.Ashes;
import dev.trashpanda.fromashes.core.AshesConfig;
import dev.trashpanda.fromashes.core.ConsumeEvents;
import io.netty.buffer.ByteBuf;
import net.fabricmc.fabric.api.attachment.v1.AttachmentRegistry;
import net.fabricmc.fabric.api.attachment.v1.AttachmentSyncPredicate;
import net.fabricmc.fabric.api.attachment.v1.AttachmentType;
import net.fabricmc.fabric.api.event.lifecycle.v1.ServerTickEvents;
import net.minecraft.core.Registry;
import net.minecraft.core.component.DataComponentType;
import net.minecraft.core.component.DataComponents;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.network.chat.Component;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.resources.Identifier;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.tags.TagKey;
import net.minecraft.world.entity.ai.attributes.AttributeInstance;
import net.minecraft.world.entity.ai.attributes.AttributeModifier;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.food.FoodProperties;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;
import java.util.Locale;

/** Remembers what kinds of food a player ate lately. Eating from more of them makes you stronger. */
public final class Diet {
	public enum Group {
		MEAT,
		FRUIT,
		VEGETABLES,
		GRAIN;

		public final TagKey<Item> tag = Ashes.itemTag("diet/" + this.id());

		public String id() {
			return this.name().toLowerCase(Locale.ROOT);
		}
	}

	/** For dishes that depend on what went into them. Everything else has tags. */
	public static final DataComponentType<List<Group>> GROUPS = Registry.register(BuiltInRegistries.DATA_COMPONENT_TYPE, Ashes.id("diet_groups"),
		new DataComponentType.Builder<List<Group>>()
			.persistent(Codec.STRING.xmap(name -> Group.valueOf(name.toUpperCase(Locale.ROOT)), Group::id).listOf())
			.networkSynchronized(ByteBufCodecs.VAR_INT.map(id -> Group.values()[Math.floorMod(id, Group.values().length)], Group::ordinal).apply(ByteBufCodecs.list()))
			.build());

	/** One full level carries you this many days. */
	private static final int DAYS = 8;
	private static final int SHOWN_STEPS = 8;
	/** Nutrition that fills a group up. */
	private static final float FULL_MEAL = 12.0F;
	private static final int INTERVAL = 100;
	private static final Identifier MODIFIER = Ashes.id("diet");
	private static final float LONGEST_STEP = Freshness.DAY / 2.0F;

	private static final Codec<Store> CODEC = RecordCodecBuilder.create(instance -> instance.group(
		Codec.FLOAT.listOf(Group.values().length, Group.values().length).fieldOf("levels").forGetter(Store::levels),
		Codec.LONG.fieldOf("clock").forGetter(Store::clock)
	).apply(instance, Store::new));
	private static final StreamCodec<ByteBuf, List<Integer>> SHOWN_CODEC = ByteBufCodecs.VAR_INT.apply(ByteBufCodecs.list(Group.values().length));
	private static final AttachmentType<Store> STORE = AttachmentRegistry.createPersistent(Ashes.id("diet"), CODEC);
	private static final AttachmentType<List<Integer>> SHOWN = AttachmentRegistry.create(Ashes.id("diet_shown"),
		builder -> builder.syncWith(SHOWN_CODEC, AttachmentSyncPredicate.targetOnly()));

	private Diet() {
	}

	static void initialize() {
		ConsumeEvents.CONSUMED.register((player, stack) -> {
			if (affects(player)) {
				eat(player, stack);
			}
		});
		ServerTickEvents.END_LEVEL_TICK.register(level -> level.players().forEach(player -> {
			if ((level.getGameTime() + player.getId()) % INTERVAL == 0 || !player.hasAttached(SHOWN) && !player.isCreative()) {
				update(level, player);
			}
		}));
	}

	public static List<Group> groupsOf(final ItemStack stack) {
		List<Group> groups = stack.get(GROUPS);
		return groups != null ? groups : Arrays.stream(Group.values()).filter(group -> stack.is(group.tag)).toList();
	}

	/** Known on both sides; the server's settings decide. */
	public static boolean affects(final Player player) {
		return player.hasAttached(SHOWN);
	}

	/** 0 when it is long ago, 1 after a few good meals. */
	public static float level(final Player player, final Group group) {
		Store store = player.getAttached(STORE);
		return store == null ? 0.0F : store.levels().get(group.ordinal());
	}

	/** The same in steps, for the screen. */
	public static float shown(final Player player, final Group group) {
		List<Integer> shown = player.getAttached(SHOWN);
		return shown == null ? 0.0F : shown.get(group.ordinal()) / (float) SHOWN_STEPS;
	}

	/** How many kinds of food the body still profits from. */
	public static int variety(final Player player) {
		return (int) Arrays.stream(Group.values()).filter(group -> level(player, group) > 0.0F).count();
	}

	public static void set(final ServerPlayer player, final Group group, final float level) {
		List<Float> levels = new ArrayList<>(Arrays.stream(Group.values()).map(each -> level(player, each)).toList());
		levels.set(group.ordinal(), Math.clamp(level, 0.0F, 1.0F));
		store(player, levels);
	}

	private static void eat(final ServerPlayer player, final ItemStack stack) {
		FoodProperties food = stack.get(DataComponents.FOOD);
		if (food == null) {
			return;
		}

		int before = variety(player);
		for (Group group : Group.values()) {
			if (groupsOf(stack).contains(group)) {
				set(player, group, level(player, group) + Math.max(1, food.nutrition()) / FULL_MEAL);
			}
		}

		if (variety(player) > before && variety(player) >= 3) {
			player.sendOverlayMessage(Component.translatable("message.from-ashes.food.varied"));
		}
	}

	private static void update(final ServerLevel level, final ServerPlayer player) {
		if (!AshesConfig.get().diet || player.isCreative() || player.isSpectator()) {
			player.removeAttached(SHOWN);
			strengthen(player, 0);
			return;
		}

		Store store = player.getAttached(STORE);
		float passed = store == null ? 0.0F : Math.clamp(level.getOverworldClockTime() - store.clock(), 0.0F, LONGEST_STEP);
		int before = variety(player);
		store(player, Arrays.stream(Group.values()).map(group -> Math.max(0.0F, level(player, group) - passed / (DAYS * Freshness.DAY))).toList());
		if (variety(player) < before && variety(player) < 3) {
			player.sendOverlayMessage(Component.translatable("message.from-ashes.food.monotonous"));
		}
	}

	private static void store(final ServerPlayer player, final List<Float> levels) {
		player.setAttached(STORE, new Store(List.copyOf(levels), player.level().getOverworldClockTime()));
		List<Integer> shown = levels.stream().map(level -> (int) Math.ceil(level * SHOWN_STEPS)).toList();
		if (!shown.equals(player.getAttached(SHOWN))) {
			player.setAttached(SHOWN, shown);
		}

		strengthen(player, variety(player));
	}

	private static void strengthen(final ServerPlayer player, final int variety) {
		int bonus = Math.max(0, variety - 2);
		modify(player.getAttribute(Attributes.MAX_HEALTH), 2.0 * bonus, AttributeModifier.Operation.ADD_VALUE);
		modify(player.getAttribute(Attributes.BLOCK_BREAK_SPEED), 0.05 * bonus, AttributeModifier.Operation.ADD_MULTIPLIED_TOTAL);
		if (player.getHealth() > player.getMaxHealth()) {
			player.setHealth(player.getMaxHealth());
		}
	}

	private static void modify(final AttributeInstance attribute, final double amount, final AttributeModifier.Operation operation) {
		AttributeModifier current = attribute.getModifier(MODIFIER);
		if (current != null && current.amount() == amount) {
			return;
		}

		attribute.removeModifier(MODIFIER);
		if (amount > 0.0) {
			// Kept in the save, or the extra health would be gone after loading.
			attribute.addPermanentModifier(new AttributeModifier(MODIFIER, amount, operation));
		}
	}

	private record Store(List<Float> levels, long clock) {
	}
}
