package dev.trashpanda.fromashes.animals;

import com.mojang.serialization.Codec;
import dev.trashpanda.fromashes.core.Ashes;
import dev.trashpanda.fromashes.core.AshesConfig;
import dev.trashpanda.fromashes.core.AshesModule;
import dev.trashpanda.fromashes.wildlife.WildAnimal;
import dev.trashpanda.fromashes.wildlife.Wildlife;
import dev.trashpanda.fromashes.wounds.Wounds;
import net.fabricmc.fabric.api.attachment.v1.AttachmentRegistry;
import net.fabricmc.fabric.api.attachment.v1.AttachmentType;
import net.fabricmc.fabric.api.entity.event.v1.ServerLivingEntityEvents;
import net.fabricmc.fabric.api.event.lifecycle.v1.ServerEntityEvents;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.PathfinderMob;
import net.minecraft.world.entity.ai.attributes.AttributeInstance;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.entity.ai.goal.WrappedGoal;
import net.minecraft.world.entity.ai.goal.target.NearestAttackableTargetGoal;
import net.minecraft.world.entity.animal.Animal;
import net.minecraft.world.entity.animal.equine.AbstractHorse;
import net.minecraft.world.entity.animal.fox.Fox;
import net.minecraft.world.entity.animal.wolf.Wolf;
import net.minecraft.world.entity.player.Player;
import org.jspecify.annotations.Nullable;

import java.util.Comparator;

/** Wild animals notice you, run, and sometimes turn around. Feeding one by hand wins its trust. */
public final class Animals implements AshesModule {
	private static final AttachmentType<Boolean> TRUSTS = AttachmentRegistry.createPersistent(Ashes.id("trusts_players"), Codec.BOOL);
	private static final AttachmentType<Alarm> FRIGHT = AttachmentRegistry.create(Ashes.id("fright"));
	private static final AttachmentType<Alarm> ANGER = AttachmentRegistry.create(Ashes.id("anger"));

	private static final int FRIGHT_TICKS = 100;
	private static final int HURT_TICKS = 600;
	private static final int ANGER_TICKS = 300;
	/** Too weak to fight. */
	private static final float GIVES_UP = 0.3F;
	/** Less health than this and it feels cornered. */
	private static final float WOUNDED = 0.7F;
	/** Blocks between a mother and her young at which she still stands up for it. */
	private static final double WITH_YOUNG = 10.0;
	private static final double WOLF_NOSE = 24.0;

	@Override
	public void initialize() {
		Shearing.initialize();
		ServerEntityEvents.ENTITY_LOAD.register((entity, level) -> {
			if (AshesConfig.get().wildAnimals && entity instanceof PathfinderMob mob) {
				makeWild(mob);
			}
		});
		ServerLivingEntityEvents.AFTER_DAMAGE.register((entity, source, dealt, taken, blocked) -> {
			if (entity instanceof PathfinderMob mob && Species.of(mob.getType()) != null && source.getEntity() instanceof Player player && !player.isCreative()) {
				hurtBy(mob, player);
			}
		});
		Wildlife.BORN.register((mother, young) -> {
			if (trusts(mother)) {
				feed(young);
			}
		});
	}

	/** Called when a player fed an animal. */
	public static void feed(final Animal animal) {
		animal.setAttached(TRUSTS, true);
		animal.removeAttached(FRIGHT);
		animal.removeAttached(ANGER);
	}

	public static boolean trusts(final LivingEntity animal) {
		return animal.hasAttached(TRUSTS) || animal instanceof AbstractHorse horse && horse.isTamed();
	}

	private static void makeWild(final PathfinderMob mob) {
		if (mob.getGoalSelector().getAvailableGoals().stream().map(WrappedGoal::getGoal).anyMatch(goal -> goal instanceof FleeGoal || goal instanceof ScavengeGoal)) {
			// The same animal comes by again when its chunk was only half unloaded.
			return;
		}

		toughen(mob, Species.healthOf(mob.getType()));
		Species species = Species.of(mob.getType());
		if (species != null) {
			mob.getGoalSelector().addGoal(0, new ChargeGoal(mob, species));
			mob.getGoalSelector().addGoal(0, new FleeGoal(mob, species));
		}

		if (species != null && mob instanceof WildAnimal animal) {
			mob.getGoalSelector().addGoal(2, new WatchGoal(animal, species));
		}

		if (mob instanceof Wolf wolf) {
			mob.getAttribute(Attributes.FOLLOW_RANGE).setBaseValue(WOLF_NOSE);
			mob.getGoalSelector().addGoal(4, new NearestAttackableTargetGoal<>(wolf, Player.class, 10, false, false,
				(player, level) -> !wolf.isTame() && player.hasEffect(Wounds.BLEEDING)));
		}

		if (mob instanceof Wolf || mob instanceof Fox) {
			mob.getGoalSelector().addGoal(4, new ScavengeGoal(mob));
		}
	}

	/** Changes the animal itself, not a bonus on top, because wounds are measured against it. */
	private static void toughen(final Mob mob, final float health) {
		AttributeInstance attribute = mob.getAttribute(Attributes.MAX_HEALTH);
		if (health > 0.0F && attribute != null && attribute.getBaseValue() < health) {
			boolean unhurt = mob.getHealth() >= mob.getMaxHealth();
			attribute.setBaseValue(health);
			if (unhurt) {
				mob.setHealth(mob.getMaxHealth());
			}
		}
	}

	private static void hurtBy(final PathfinderMob mob, final Player player) {
		mob.removeAttached(TRUSTS);
		if (!AshesConfig.get().wildAnimals) {
			return;
		}

		boolean strong = mob.getHealth() > GIVES_UP * mob.getMaxHealth() && !mob.isBaby();
		if (strong && (isAngry(mob) || mob.getRandom().nextFloat() < Species.of(mob.getType()).anger())) {
			provoke(mob, player);
		} else {
			mob.removeAttached(ANGER);
			mob.setAttached(FRIGHT, Alarm.about(player, HURT_TICKS));
		}

		warnHerd(mob, player);
	}

	/** Whether this is a moment in which it rather fights than runs from somebody who comes close. */
	static boolean standsItsGround(final PathfinderMob mob) {
		return !mob.isBaby() && (mob.getHealth() < WOUNDED * mob.getMaxHealth() || !mob.level().getEntitiesOfClass(PathfinderMob.class, mob.getBoundingBox().inflate(WITH_YOUNG, 4.0, WITH_YOUNG),
			each -> each.getType() == mob.getType() && each.isBaby() && each.isAlive()).isEmpty());
	}

	static void provoke(final PathfinderMob mob, final Player player) {
		mob.removeAttached(FRIGHT);
		mob.setAttached(ANGER, Alarm.about(player, ANGER_TICKS));
	}

	/** One that saw you is enough. */
	static void frighten(final PathfinderMob mob, final Player player) {
		boolean news = !mob.hasAttached(FRIGHT);
		Alarm old = mob.getAttached(FRIGHT);
		Alarm alarm = Alarm.about(player, FRIGHT_TICKS);
		if (old == null || old.until() < alarm.until()) {
			mob.setAttached(FRIGHT, alarm);
		}

		if (news) {
			warnHerd(mob, player);
		}
	}

	private static void warnHerd(final PathfinderMob mob, final Player player) {
		Species species = Species.of(mob.getType());
		double herd = species.herd();
		for (PathfinderMob other : mob.level().getEntitiesOfClass(PathfinderMob.class, mob.getBoundingBox().inflate(herd, 0.4 * herd, herd),
			each -> each != mob && each.getType() == mob.getType() && !trusts(each) && !each.hasAttached(FRIGHT) && !each.hasAttached(ANGER))) {
			if (mob.isBaby() && mob.getLastHurtByMob() == player && species.defends() > 0.0F && !other.isBaby()) {
				provoke(other, player);
			} else {
				other.setAttached(FRIGHT, Alarm.about(player, FRIGHT_TICKS));
			}
		}
	}

	static @Nullable Player fears(final PathfinderMob mob) {
		return threat(mob, FRIGHT);
	}

	static @Nullable Player hates(final PathfinderMob mob) {
		return threat(mob, ANGER);
	}

	static void calmDown(final PathfinderMob mob) {
		mob.removeAttached(ANGER);
	}

	/** One of its kind that already runs from the same danger, to run after. */
	static @Nullable PathfinderMob runningAhead(final PathfinderMob mob, final Player from) {
		double herd = Species.of(mob.getType()).herd();
		return mob.level().getEntitiesOfClass(PathfinderMob.class, mob.getBoundingBox().inflate(herd, 0.4 * herd, herd),
			each -> each != mob && each.getType() == mob.getType() && each.hasAttached(FRIGHT) && each.getNavigation().getTargetPos() != null && !each.getNavigation().isDone()
				&& each.distanceToSqr(from) > mob.distanceToSqr(from)).stream().min(Comparator.comparingDouble(mob::distanceToSqr)).orElse(null);
	}

	private static boolean isAngry(final PathfinderMob mob) {
		return hates(mob) != null;
	}

	private static @Nullable Player threat(final PathfinderMob mob, final AttachmentType<Alarm> type) {
		Alarm alarm = mob.getAttached(type);
		if (alarm == null) {
			return null;
		}

		if (mob.level().getGameTime() < alarm.until() && mob.level().getEntity(alarm.player()) instanceof Player player && player.isAlive()
			&& !player.isSpectator() && !player.isCreative()) {
			return player;
		}

		mob.removeAttached(type);
		return null;
	}

	/** Whom it is about, and until which game time it lasts. */
	private record Alarm(int player, long until) {
		static Alarm about(final Player player, final int ticks) {
			return new Alarm(player.getId(), player.level().getGameTime() + ticks);
		}
	}
}
