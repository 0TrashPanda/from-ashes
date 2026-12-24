package dev.trashpanda.fromashes.core;

import net.minecraft.core.Holder;
import net.minecraft.core.Registry;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.core.registries.Registries;
import net.minecraft.tags.TagKey;
import net.minecraft.world.effect.MobEffect;
import net.minecraft.world.effect.MobEffectCategory;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.entity.LivingEntity;

/** Wounds and illnesses are effects that last for days, unlike potions. */
public final class Conditions {
	/** The body has better things to do than mend. */
	public static final TagKey<MobEffect> STOPS_HEALING = TagKey.create(Registries.MOB_EFFECT, Ashes.id("stops_healing"));
	public static final TagKey<MobEffect> SLOWS_HEALING = TagKey.create(Registries.MOB_EFFECT, Ashes.id("slows_healing"));
	/** Gets one step better with a poultice. */
	public static final TagKey<MobEffect> HERBS_HELP = TagKey.create(Registries.MOB_EFFECT, Ashes.id("herbs_help"));
	/** An eased illness gives you this long before it gets worse again. */
	private static final int EASED_TICKS = 12_000;

	private Conditions() {
	}

	public static Holder<MobEffect> register(final String name, final MobEffect effect) {
		return Registry.registerForHolder(BuiltInRegistries.MOB_EFFECT, Ashes.id(name), effect);
	}

	/** Without the swirling dots of potions. */
	public static MobEffectInstance quiet(final Holder<MobEffect> effect, final int ticks, final int amplifier) {
		return new MobEffectInstance(effect, ticks, amplifier, false, false, true);
	}

	/** Vanilla only lets effects get stronger or longer; this sets them. */
	public static void replace(final LivingEntity entity, final Holder<MobEffect> effect, final int ticks, final int amplifier) {
		entity.removeEffect(effect);
		if (ticks != 0 && amplifier >= 0) {
			entity.addEffect(quiet(effect, ticks, amplifier));
		}
	}

	/** Takes time off, for skipped nights and good care. */
	public static void shorten(final LivingEntity entity, final Holder<MobEffect> effect, final int ticks) {
		MobEffectInstance instance = entity.getEffect(effect);
		if (instance != null && !instance.isInfiniteDuration()) {
			replace(entity, effect, Math.max(0, instance.getDuration() - ticks), instance.getAmplifier());
		}
	}

	/** One step better, or cured. */
	public static void ease(final LivingEntity entity, final Holder<MobEffect> effect) {
		MobEffectInstance instance = entity.getEffect(effect);
		if (instance != null) {
			replace(entity, effect, EASED_TICKS, instance.getAmplifier() - 1);
		}
	}

	public static boolean has(final LivingEntity entity, final TagKey<MobEffect> kind) {
		return entity.getActiveEffects().stream().anyMatch(instance -> instance.getEffect().is(kind));
	}

	/** Only here because vanilla keeps the constructor to itself. */
	public static class Condition extends MobEffect {
		public Condition(final MobEffectCategory category, final int color) {
			super(category, color);
		}
	}
}
