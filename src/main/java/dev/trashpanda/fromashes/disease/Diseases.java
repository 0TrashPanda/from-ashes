package dev.trashpanda.fromashes.disease;

import dev.trashpanda.fromashes.core.Ashes;
import dev.trashpanda.fromashes.core.AshesConfig;
import dev.trashpanda.fromashes.core.AshesModule;
import dev.trashpanda.fromashes.core.Conditions;
import dev.trashpanda.fromashes.core.ConsumeEvents;
import dev.trashpanda.fromashes.food.Freshness;
import dev.trashpanda.fromashes.food.Spoiling;
import dev.trashpanda.fromashes.thirst.Thirst;
import dev.trashpanda.fromashes.thirst.WaterQuality;
import dev.trashpanda.fromashes.warmth.Warmth;
import dev.trashpanda.fromashes.wounds.Wounds;
import net.fabricmc.fabric.api.attachment.v1.AttachmentRegistry;
import net.fabricmc.fabric.api.attachment.v1.AttachmentType;
import net.fabricmc.fabric.api.event.lifecycle.v1.ServerTickEvents;
import net.minecraft.core.Holder;
import net.minecraft.core.component.DataComponents;
import net.minecraft.core.registries.Registries;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceKey;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.tags.TagKey;
import net.minecraft.world.damagesource.DamageType;
import net.minecraft.world.effect.MobEffect;
import net.minecraft.world.effect.MobEffectCategory;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.entity.ai.attributes.Attribute;
import net.minecraft.world.entity.ai.attributes.AttributeModifier;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.ItemUseAnimation;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.component.Consumable;

import java.util.List;

/** Four illnesses. None of them is bad luck alone: each comes from something you could have done differently. */
public final class Diseases implements AshesModule {
	public static final ResourceKey<DamageType> ILLNESS = Ashes.key(Registries.DAMAGE_TYPE, "illness");

	/** From pond water and bad or raw meat. Drains food and water; clean water and rest shorten it. */
	public static final Holder<MobEffect> STOMACH_SICKNESS = illness("stomach_sickness", 0x7C8A3C, new Weakens(Attributes.MOVEMENT_SPEED, -0.1), new Weakens(Attributes.BLOCK_BREAK_SPEED, -0.15));
	/** From wounds left open. Gets worse in three steps and kills in the last; herbs and honey take one step off. */
	public static final Holder<MobEffect> INFECTION = illness("infection", 0xB5562F, new Weakens(Attributes.MOVEMENT_SPEED, -0.05), new Weakens(Attributes.ATTACK_DAMAGE, -0.1));
	/** From shivering too long. Goes away with warmth and rest, and gets worse without. */
	public static final Holder<MobEffect> CHILL = illness("chill", 0x7FA3B5, new Weakens(Attributes.MOVEMENT_SPEED, -0.07), new Weakens(Attributes.BLOCK_BREAK_SPEED, -0.15));
	/** From a season without anything fresh. */
	public static final Holder<MobEffect> SCURVY = illness("scurvy", 0xA8903F, new Weakens(Attributes.MAX_HEALTH, -0.15), new Weakens(Attributes.BLOCK_BREAK_SPEED, -0.1));

	/** From willow bark or yarrow. A fever does no harm for a while, but the infection stays. */
	public static final Holder<MobEffect> FEVER_DOWN = Conditions.register("fever_down", new Conditions.Condition(MobEffectCategory.BENEFICIAL, 0xB9A06A));

	/** From poppies: a broken bone hurts less, but does not heal faster. */
	public static final Holder<MobEffect> PAIN_DULLED = Conditions.register("pain_dulled", new Conditions.Condition(MobEffectCategory.BENEFICIAL, 0xA8503C)
		.addAttributeModifier(Attributes.MOVEMENT_SPEED, Ashes.id("pain_dulled"), 0.2, AttributeModifier.Operation.ADD_MULTIPLIED_TOTAL));

	public static final Item NEEDLE_TEA = tea("needle_tea");
	public static final Item ROSE_HIP_TEA = tea("rose_hip_tea");
	public static final Item WILLOW_TEA = tea("willow_tea");
	public static final Item YARROW_TEA = tea("yarrow_tea");
	public static final Item MADDER_TEA = tea("madder_tea");
	public static final Item ICELAND_MOSS_TEA = tea("iceland_moss_tea");
	public static final Item POPPY_TEA = tea("poppy_tea");
	public static final Item PEONY_TEA = tea("peony_tea");
	/** What a cook gives to the sick. */
	public static final Item BARLEY_WATER = tea("barley_water");

	private static final TagKey<Item> SICKENS_OFTEN = Ashes.itemTag("sickens/often");
	private static final TagKey<Item> SICKENS_SOMETIMES = Ashes.itemTag("sickens/sometimes");
	private static final TagKey<Item> PREVENTS_SCURVY = Ashes.itemTag("prevents_scurvy");
	private static final TagKey<Item> CLEANS_WOUNDS = Ashes.itemTag("cleans_wounds");
	private static final TagKey<Item> HOT_DRINKS = Ashes.itemTag("hot_drinks");
	private static final TagKey<Item> EASES_FEVER = Ashes.itemTag("eases_fever");
	private static final TagKey<Item> EASES_PAIN = Ashes.itemTag("eases_pain");
	private static final TagKey<Item> EASES_CHILL = Ashes.itemTag("eases_chill");
	private static final TagKey<Item> CALMS_STOMACH = Ashes.itemTag("calms_stomach");

	private static final AttachmentType<Course> COURSE = AttachmentRegistry.createPersistent(Ashes.id("course_of_illness"), Course.CODEC);

	private static final int INTERVAL = 20;
	private static final int CARE_SECONDS = 10;
	private static final int STOMACH_TICKS = 12_000;
	private static final int CHILL_TICKS = 24_000;
	private static final int FEVER_DOWN_TICKS = 12_000;
	private static final int PAIN_DULLED_TICKS = 6_000;
	/** How long each step of an infection takes to get worse. The last one stays. */
	private static final int[] INFECTION_TICKS = {24_000, 16_000, MobEffectInstance.INFINITE_DURATION};
	/** Per handful of pond water: a whole day on it rarely ends well. */
	private static final float POND = 0.06F;
	private static final float OFTEN = 0.9F;
	private static final float SOMETIMES = 0.25F;
	private static final float LEFT_OPEN = 0.35F;
	/** Per second, so an open deep wound is infected after ten minutes on average. */
	private static final float STAYS_OPEN = 1.0F / 600.0F;
	/** Ticks that one drop of clean water takes off a stomach sickness. A bowl is worth more than two minutes. */
	private static final int WATER_HELPS = 450;
	/** Half of a whole sickness. */
	private static final int TEA_CALMS = STOMACH_TICKS / 2;
	/** The same for a chill. */
	private static final int TEA_SOOTHES = CHILL_TICKS / 2;
	private static final float TEA_WARMS = 0.15F;

	@Override
	public void initialize() {
		Thirst.DRANK.register(Diseases::drank);
		ConsumeEvents.CONSUMED.register(Diseases::ate);
		Wounds.LEFT_OPEN.register(player -> {
			if (affects(player) && player.getRandom().nextFloat() < LEFT_OPEN) {
				infect(player);
			}
		});
		ServerTickEvents.END_LEVEL_TICK.register(level -> level.players().forEach(player -> {
			if ((level.getGameTime() + player.getId()) % INTERVAL == 0 && affects(player)) {
				update(level, player);
			}
		}));
	}

	private static boolean affects(final ServerPlayer player) {
		return AshesConfig.get().diseases && player.isAlive() && !player.isCreative() && !player.isSpectator();
	}

	private static void drank(final ServerPlayer player, final WaterQuality quality, final float amount) {
		if (!affects(player)) {
			return;
		}

		if (quality == WaterQuality.STILL && player.getRandom().nextFloat() < POND * amount) {
			upsetStomach(player, "pond");
		} else if (quality == WaterQuality.CLEAN) {
			Conditions.shorten(player, STOMACH_SICKNESS, (int) (WATER_HELPS * amount));
		}
	}

	private static void ate(final ServerPlayer player, final ItemStack stack) {
		if (!affects(player)) {
			return;
		}

		if (stack.is(PREVENTS_SCURVY)) {
			player.setAttached(COURSE, course(player).ateFresh());
		}

		if (stack.is(CLEANS_WOUNDS)) {
			Conditions.ease(player, INFECTION);
		}

		if (stack.is(EASES_FEVER) && player.hasEffect(INFECTION)) {
			Conditions.replace(player, FEVER_DOWN, FEVER_DOWN_TICKS, 0);
		}

		if (stack.is(EASES_PAIN) && player.hasEffect(Wounds.FRACTURE)) {
			Conditions.replace(player, PAIN_DULLED, PAIN_DULLED_TICKS, 0);
		}

		if (stack.is(CALMS_STOMACH)) {
			Conditions.shorten(player, STOMACH_SICKNESS, TEA_CALMS);
		}

		if (stack.is(EASES_CHILL)) {
			Conditions.shorten(player, CHILL, TEA_SOOTHES);
		}

		if (stack.is(HOT_DRINKS) && AshesConfig.get().bodyWarmth && Warmth.of(player) < 0.0F) {
			Warmth.set(player, Math.min(0.0F, Warmth.of(player) + TEA_WARMS), Warmth.wetness(player));
		}

		float chance = stack.is(SICKENS_OFTEN) ? OFTEN : stack.is(SICKENS_SOMETIMES) || Spoiling.stage(stack) == Freshness.Stage.ALMOST_ROTTEN ? SOMETIMES : 0.0F;
		if (player.getRandom().nextFloat() < chance) {
			upsetStomach(player, stack.is(SICKENS_SOMETIMES) ? "raw" : "rotten");
		}
	}

	private static void update(final ServerLevel level, final ServerPlayer player) {
		Course before = course(player);
		Course course = before.after(level.getOverworldClockTime(), AshesConfig.get().bodyWarmth ? Warmth.of(player) : 0.0F, Warmth.wetness(player));
		int skipped = (int) Math.clamp(course.clock() - before.clock() - INTERVAL, 0L, Course.DAY);
		boolean resting = Wounds.isResting(player) || skipped > 0;

		if (!player.hasEffect(Wounds.FRACTURE)) {
			player.removeEffect(PAIN_DULLED);
		}

		stomach(player, skipped, resting);
		infection(level, player, skipped);
		if (course.exposure() >= Course.CATCHES_CHILL) {
			course = course.caughtChill();
			boolean worse = player.hasEffect(CHILL);
			Conditions.replace(player, CHILL, CHILL_TICKS, worse ? 1 : 0);
			tell(player, worse ? "chill.worse" : "chill");
		} else {
			chill(level, player, skipped, resting);
		}

		scurvy(player, before, course);
		player.setAttached(COURSE, course);
	}

	private static void stomach(final ServerPlayer player, final int skipped, final boolean resting) {
		if (!player.hasEffect(STOMACH_SICKNESS)) {
			return;
		}

		player.causeFoodExhaustion(0.05F);
		Thirst.add(player, -0.0125F);
		if (resting) {
			care(player, STOMACH_SICKNESS, skipped, 1);
		}
	}

	private static void infection(final ServerLevel level, final ServerPlayer player, final int skipped) {
		if (Wounds.hasOpenDeepWound(player) && player.getRandom().nextFloat() < STAYS_OPEN) {
			infect(player);
		}

		if (skipped > 0) {
			// Leaves a moment, so that the next step still comes after a long night.
			Conditions.shorten(player, INFECTION, Math.max(0, Math.min(skipped, remaining(player, INFECTION) - INTERVAL)));
		}

		MobEffectInstance infection = player.getEffect(INFECTION);
		if (infection == null) {
			return;
		}

		int step = infection.getAmplifier();
		if (!infection.isInfiniteDuration() && infection.getDuration() <= INTERVAL && step + 1 < INFECTION_TICKS.length) {
			Conditions.replace(player, INFECTION, INFECTION_TICKS[step + 1], step + 1);
			tell(player, step == 0 ? "infection.fever" : "infection.deadly");
		}

		int second = player.tickCount / INTERVAL;
		if (!player.hasEffect(FEVER_DOWN) && (step == 1 && second % 60 == 0 && player.getHealth() > 6.0F || step == 2 && second % 20 == 0)) {
			player.hurtServer(level, player.damageSources().source(ILLNESS), 1.0F);
		}
	}

	private static void chill(final ServerLevel level, final ServerPlayer player, final int skipped, final boolean resting) {
		if (!player.hasEffect(CHILL)) {
			return;
		}

		boolean warm = !AshesConfig.get().bodyWarmth || Warmth.of(player) > -0.2F;
		if (warm || skipped > 0) {
			care(player, CHILL, skipped, resting ? 3 : 1);
		}

		if (player.getRandom().nextInt(25) == 0) {
			level.playSound(null, player.blockPosition(), SoundEvents.PANDA_SNEEZE, SoundSource.PLAYERS, 0.4F, 0.6F);
		}
	}

	private static void scurvy(final ServerPlayer player, final Course before, final Course course) {
		if (before.stale() < Course.WARNING && course.stale() >= Course.WARNING) {
			tell(player, "scurvy.warning");
		}

		MobEffectInstance now = player.getEffect(SCURVY);
		int has = now == null ? -1 : now.getAmplifier();
		if (has != course.scurvy()) {
			Conditions.replace(player, SCURVY, MobEffectInstance.INFINITE_DURATION, course.scurvy());
			tell(player, course.scurvy() < 0 ? "scurvy.cured" : "scurvy");
		}
	}

	/** Makes an illness pass this many times faster on top of its own pace. Not every second, because each change is sent to the client. */
	private static void care(final ServerPlayer player, final Holder<MobEffect> illness, final int skipped, final int faster) {
		boolean now = player.tickCount / INTERVAL % CARE_SECONDS == 0;
		if (now || skipped > 0) {
			Conditions.shorten(player, illness, skipped + (now ? faster * CARE_SECONDS * INTERVAL : 0));
		}
	}

	private static void upsetStomach(final ServerPlayer player, final String cause) {
		player.addEffect(Conditions.quiet(STOMACH_SICKNESS, STOMACH_TICKS, 0));
		tell(player, "stomach." + cause);
	}

	private static void infect(final ServerPlayer player) {
		if (!player.hasEffect(INFECTION)) {
			player.addEffect(Conditions.quiet(INFECTION, INFECTION_TICKS[0], 0));
			tell(player, "infection");
		}
	}

	private static int remaining(final ServerPlayer player, final Holder<MobEffect> effect) {
		MobEffectInstance instance = player.getEffect(effect);
		return instance == null ? 0 : instance.getDuration();
	}

	private static Course course(final ServerPlayer player) {
		return player.getAttachedOrElse(COURSE, new Course(0, 0, player.level().getOverworldClockTime() - INTERVAL));
	}

	private static void tell(final ServerPlayer player, final String what) {
		player.sendOverlayMessage(Component.translatable("message.from-ashes.disease." + what));
	}

	private static Item tea(final String name) {
		return Ashes.item(name, Item::new, new Item.Properties().stacksTo(1).usingConvertsTo(Items.BOWL)
			.component(DataComponents.CONSUMABLE, Consumable.builder().animation(ItemUseAnimation.DRINK).sound(SoundEvents.GENERIC_DRINK).hasConsumeParticles(false).build()));
	}

	private static Holder<MobEffect> illness(final String name, final int color, final Weakens... weakens) {
		MobEffect effect = new Conditions.Condition(MobEffectCategory.HARMFUL, color);
		for (Weakens each : List.of(weakens)) {
			effect.addAttributeModifier(each.attribute(), Ashes.id(name), each.amount(), AttributeModifier.Operation.ADD_MULTIPLIED_TOTAL);
		}

		return Conditions.register(name, effect);
	}

	private record Weakens(Holder<Attribute> attribute, double amount) {
	}
}
