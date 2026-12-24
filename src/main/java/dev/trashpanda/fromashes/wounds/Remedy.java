package dev.trashpanda.fromashes.wounds;

import dev.trashpanda.fromashes.core.Conditions;
import net.minecraft.core.Holder;
import net.minecraft.world.effect.MobEffect;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.entity.LivingEntity;

import java.util.List;

/** What helps against which wound. */
enum Remedy {
	BANDAGE,
	/** A bandage with herbs in it. */
	POULTICE,
	SPLINT;

	private static final int MENDING_TICKS = 2_400;

	/** The client only knows the wounds of its own player. */
	boolean helps(final LivingEntity patient) {
		return switch (this) {
			case BANDAGE -> bleedsOrGapes(patient);
			case POULTICE -> bleedsOrGapes(patient) || Conditions.has(patient, Conditions.HERBS_HELP) || patient.getHealth() < patient.getMaxHealth() && !patient.hasEffect(Wounds.MENDING);
			case SPLINT -> untreated(patient, Wounds.FRACTURE);
		};
	}

	void treat(final LivingEntity patient) {
		if (this == SPLINT) {
			settle(patient, Wounds.FRACTURE);
			return;
		}

		patient.removeEffect(Wounds.BLEEDING);
		settle(patient, Wounds.DEEP_WOUND);
		if (this == POULTICE) {
			patient.addEffect(Conditions.quiet(Wounds.MENDING, MENDING_TICKS, 0));
			List.copyOf(patient.getActiveEffects()).stream().map(MobEffectInstance::getEffect).filter(effect -> effect.is(Conditions.HERBS_HELP))
				.forEach(effect -> Conditions.ease(patient, effect));
		}
	}

	private static boolean bleedsOrGapes(final LivingEntity patient) {
		return patient.hasEffect(Wounds.BLEEDING) || untreated(patient, Wounds.DEEP_WOUND);
	}

	private static boolean untreated(final LivingEntity patient, final Holder<MobEffect> wound) {
		MobEffectInstance instance = patient.getEffect(wound);
		return instance != null && instance.getAmplifier() > 0;
	}

	/** Treated wounds are half as bad and gone twice as soon. */
	private static void settle(final LivingEntity patient, final Holder<MobEffect> wound) {
		if (untreated(patient, wound)) {
			Conditions.replace(patient, wound, Math.max(1, patient.getEffect(wound).getDuration() / 2), 0);
		}
	}
}
