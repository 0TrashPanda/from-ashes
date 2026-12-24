package dev.trashpanda.fromashes.wounds;

import dev.trashpanda.fromashes.core.Conditions;
import net.minecraft.core.particles.DustParticleOptions;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.effect.MobEffectCategory;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.ai.attributes.Attributes;

/** Takes a twentieth of the full health at a time and leaves drops on the ground. */
final class BleedingEffect extends Conditions.Condition {
	/** A scratch, a cut and a deep wound: ticks between two losses, and how many there are. The last one kills if nobody helps. */
	private static final int[] INTERVALS = {300, 160, 100};
	private static final int[] LOSSES = {3, 9, 20};
	private static final int DRIP = 10;
	private static final float LOSS = 0.05F;
	private static final DustParticleOptions BLOOD = new DustParticleOptions(0x701A14, 0.7F);

	BleedingEffect(final int color) {
		super(MobEffectCategory.HARMFUL, color);
	}

	static int duration(final int amplifier) {
		int level = level(amplifier);
		// One tick short, so the first loss is not part of the blow itself.
		return INTERVALS[level] * (LOSSES[level] + 1) - 1;
	}

	private static int level(final int amplifier) {
		return Math.clamp(amplifier, 0, INTERVALS.length - 1);
	}

	@Override
	public boolean shouldApplyEffectTickThisTick(final int ticksLeft, final int amplifier) {
		return ticksLeft % DRIP == 0;
	}

	@Override
	public boolean applyEffectTick(final ServerLevel level, final LivingEntity entity, final int amplifier) {
		if (entity.getRandom().nextInt(3 - level(amplifier)) == 0) {
			level.sendParticles(BLOOD, entity.getX(), entity.getY() + 0.35 * entity.getBbHeight(), entity.getZ(), 1 + level(amplifier),
				entity.getBbWidth() / 5.0, 0.1, entity.getBbWidth() / 5.0, 0.0);
		}

		var instance = entity.getEffect(Wounds.BLEEDING);
		if (instance != null && instance.getDuration() % INTERVALS[level(amplifier)] == 0) {
			entity.hurtServer(level, entity.damageSources().source(Wounds.BLED_OUT), LOSS * (float) entity.getAttributeBaseValue(Attributes.MAX_HEALTH));
		}

		if (instance != null && instance.getDuration() <= DRIP && level(amplifier) > 0 && entity instanceof ServerPlayer player) {
			Wounds.LEFT_OPEN.invoker().onLeftOpen(player);
		}

		return true;
	}
}
