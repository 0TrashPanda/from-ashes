package dev.trashpanda.fromashes.animals;

import com.mojang.serialization.Codec;
import dev.trashpanda.fromashes.butchering.Butchering;
import dev.trashpanda.fromashes.core.Ashes;
import dev.trashpanda.fromashes.core.AshesConfig;
import dev.trashpanda.fromashes.core.AshesModule;
import dev.trashpanda.fromashes.wildlife.Habit;
import dev.trashpanda.fromashes.wildlife.WildAnimal;
import dev.trashpanda.fromashes.wildlife.Wildlife;
import dev.trashpanda.fromashes.wounds.Wounds;
import net.fabricmc.fabric.api.attachment.v1.AttachmentRegistry;
import net.fabricmc.fabric.api.attachment.v1.AttachmentType;
import net.fabricmc.fabric.api.entity.event.v1.ServerLivingEntityEvents;
import net.fabricmc.fabric.api.event.lifecycle.v1.ServerEntityEvents;
import net.minecraft.core.registries.Registries;
import net.minecraft.tags.TagKey;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.PathfinderMob;
import net.minecraft.world.entity.TamableAnimal;
import net.minecraft.world.entity.ai.attributes.AttributeInstance;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.entity.ai.goal.WrappedGoal;
import net.minecraft.world.entity.ai.goal.target.NearestAttackableTargetGoal;
import net.minecraft.world.entity.animal.Animal;
import net.minecraft.world.entity.animal.equine.AbstractHorse;
import net.minecraft.world.entity.animal.fish.AbstractFish;
import net.minecraft.world.entity.animal.fox.Fox;
import net.minecraft.world.entity.animal.wolf.Wolf;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;
import org.jspecify.annotations.Nullable;

/** Wild animals notice you, run, and sometimes turn around. Feeding one by hand wins its trust. */
public final class Animals implements AshesModule {
	private static final AttachmentType<Boolean> TRUSTS = AttachmentRegistry.createPersistent(Ashes.id("trusts_players"), Codec.BOOL);
	private static final AttachmentType<Alarm> FRIGHT = AttachmentRegistry.create(Ashes.id("fright"));
	private static final AttachmentType<Alarm> ANGER = AttachmentRegistry.create(Ashes.id("anger"));

	/** Game time until which a hunter of vanilla has eaten enough. */
	private static final AttachmentType<Long> FULL = AttachmentRegistry.createPersistent(Ashes.id("full"), Codec.LONG);
	private static final int FULL_TICKS = 24_000;

	private static final int FRIGHT_TICKS = 100;
	/** Ticks after which it warns the others again. */
	private static final int REMINDS = 20;
	private static final int HURT_TICKS = 600;
	private static final int ANGER_TICKS = 300;
	/** Too weak to fight. */
	private static final float GIVES_UP = 0.3F;
	/** Less health than this and it feels cornered. */
	private static final float WOUNDED = 0.7F;
	/** Blocks between a mother and her young at which she still stands up for it. */
	private static final double WITH_YOUNG = 10.0;
	/** Blocks from which birds see that somebody takes their eggs. */
	private static final double EGGS_MATTER = 12.0;
	/** How much more room a bull wants in the rut. */
	private static final double RUT = 1.5;
	private static final double WOLF_NOSE = 24.0;
	/** Blocks around a dead animal within which a hunter calls it its own. */
	private static final double ITS_MEAL = 6.0;
	private static final TagKey<EntityType<?>> WOLF_PREY = TagKey.create(Registries.ENTITY_TYPE, Ashes.id("prey/wolf"));
	private static final TagKey<EntityType<?>> FOX_PREY = TagKey.create(Registries.ENTITY_TYPE, Ashes.id("prey/fox"));
	/** Wolves only try these when they are young or wounded. */
	private static final TagKey<EntityType<?>> WOLF_WEAK_PREY = TagKey.create(Registries.ENTITY_TYPE, Ashes.id("prey/wolf_weak"));

	@Override
	public void initialize() {
		Shearing.initialize();
		Roping.initialize();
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
		ServerLivingEntityEvents.AFTER_DEATH.register((entity, source) -> {
			if (source.getEntity() instanceof Mob hunter && isGame(entity)) {
				hunter.setAttached(FULL, hunter.level().getGameTime() + FULL_TICKS);
			}
		});
		Wildlife.ROBBED.register((level, nest, bird, player) -> {
			for (PathfinderMob mob : level.getEntitiesOfClass(PathfinderMob.class, new AABB(nest).inflate(EGGS_MATTER), each -> each.getType() == bird && !each.isBaby() && !trusts(each))) {
				if (Species.of(bird).defends() > 0.0F) {
					provoke(mob, player);
				} else {
					frighten(mob, player);
				}
			}
		});
		Wildlife.BORN.register((mother, young) -> {
			if (trusts(mother)) {
				befriend(young);
			}
		});
	}

	private static boolean isGame(final LivingEntity entity) {
		return entity instanceof Animal || entity instanceof AbstractFish;
	}

	/** A hunter that is not hungry, or a kind that has become rare. Pets do what they are told, and everybody may defend itself. */
	public static boolean leavesAlone(final Mob hunter, final LivingEntity prey) {
		if (hunter.level().isClientSide() || !AshesConfig.get().wildAnimals || !isGame(prey) || !(hunter instanceof Animal) || hunter instanceof TamableAnimal pet && pet.isTame()
			|| hunter.getLastHurtByMob() == prey) {
			return false;
		}

		return hunter.level().getGameTime() < hunter.getAttachedOrElse(FULL, 0L) || !Wildlife.MAY_HUNT.invoker().mayHunt(hunter, prey);
	}

	/** From now on it trusts people. For vanilla's animals one meal is enough, ours decide for themselves. */
	public static void befriend(final Animal animal) {
		if (animal instanceof WildAnimal wild) {
			wild.befriend();
		} else {
			animal.setAttached(TRUSTS, true);
		}

		animal.removeAttached(FRIGHT);
		animal.removeAttached(ANGER);
	}

	public static boolean trusts(final LivingEntity animal) {
		return animal.hasAttached(TRUSTS) || animal instanceof WildAnimal wild && wild.likesPeople() || animal instanceof AbstractHorse horse && horse.isTamed();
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
			mob.getGoalSelector().addGoal(5, new NearestAttackableTargetGoal<>(wolf, WildAnimal.class, 10, false, false,
				(other, level) -> !wolf.isTame() && isWolfPrey(other)));
		}

		if (mob instanceof Fox fox) {
			mob.getGoalSelector().addGoal(5, new NearestAttackableTargetGoal<>(fox, WildAnimal.class, 10, false, false, (other, level) -> other.is(FOX_PREY)));
		}

		if (mob instanceof Wolf || mob instanceof Fox || mob instanceof WildAnimal hunter && hunter.kind().has(Habit.HUNTS)) {
			mob.getGoalSelector().addGoal(4, new ScavengeGoal(mob));
		}
	}

	private static boolean isWolfPrey(final LivingEntity other) {
		return other.is(WOLF_PREY) || other.is(WOLF_WEAK_PREY) && (other.isBaby() || other.getHealth() < WOUNDED * other.getMaxHealth());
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
		if (mob instanceof WildAnimal wild) {
			wild.loseTrust();
		}

		if (!AshesConfig.get().wildAnimals) {
			return;
		}

		boolean strong = mob.getHealth() > GIVES_UP * mob.getMaxHealth() && !mob.isBaby();
		if (strong && (isAngry(mob) || mob.getRandom().nextFloat() < Species.of(mob.getType()).anger() * wildness(mob))) {
			provoke(mob, player);
		} else {
			mob.removeAttached(ANGER);
			mob.setAttached(FRIGHT, Alarm.about(mob, player, HURT_TICKS));
		}

		warnHerd(mob, player);
	}

	/** 1 for all animals but those of which the parents already lived with people. */
	static float wildness(final PathfinderMob mob) {
		return mob instanceof WildAnimal animal ? animal.wildness() : 1.0F;
	}

	/** Whether this is a moment in which it rather fights than runs from somebody who comes close. */
	static boolean standsItsGround(final PathfinderMob mob) {
		return !mob.isBaby() && (mob.getHealth() < WOUNDED * mob.getMaxHealth() || hasYoung(mob) || guards(mob) || isInRut(mob));
	}

	private static boolean hasYoung(final PathfinderMob mob) {
		return !mob.level().getEntitiesOfClass(PathfinderMob.class, mob.getBoundingBox().inflate(WITH_YOUNG, 4.0, WITH_YOUNG),
			each -> each.getType() == mob.getType() && each.isBaby() && each.isAlive()).isEmpty();
	}

	/** A hunter with young or a meal, or a moose with a calf or in the rut, stays where it is, and lets you see what it thinks of you. */
	static boolean guards(final PathfinderMob mob) {
		return !mob.isBaby() && (isHunter(mob) && (hasYoung(mob) || Butchering.nearestWithMeat(mob, ITS_MEAL) != null) || kicks(mob) && (hasYoung(mob) || isInRut(mob)));
	}

	/** Those that threaten before they attack. */
	static boolean warns(final PathfinderMob mob) {
		return isHunter(mob) || kicks(mob);
	}

	static boolean kicks(final PathfinderMob mob) {
		return mob instanceof WildAnimal animal && animal.kind().has(Habit.KICKS);
	}

	/** Bulls have the worst temper in the season in which they fight each other. */
	static boolean isInRut(final PathfinderMob mob) {
		return kicks(mob) && ((WildAnimal) mob).isInRut();
	}

	/** Blocks around it in which it does not want you. */
	static double room(final PathfinderMob mob, final Species species) {
		return species.defends() * wildness(mob) * (isInRut(mob) ? RUT : 1.0);
	}

	static boolean isHunter(final PathfinderMob mob) {
		return mob instanceof WildAnimal animal && animal.kind().has(Habit.HUNTS);
	}

	static void provoke(final PathfinderMob mob, final Player player) {
		mob.removeAttached(FRIGHT);
		mob.setAttached(ANGER, Alarm.about(mob, player, ANGER_TICKS));
	}

	/** One that saw you is enough. As long as one of them sees you, all keep running, and they run the same way. */
	static void frighten(final PathfinderMob mob, final Player player) {
		Alarm old = mob.getAttached(FRIGHT);
		long now = mob.level().getGameTime();
		if (old == null || old.until() < now + FRIGHT_TICKS - REMINDS) {
			mob.setAttached(FRIGHT, new Alarm(player.getId(), now + FRIGHT_TICKS, old == null ? away(mob, player) : old.way()));
			warnHerd(mob, player);
		}
	}

	private static Vec3 away(final PathfinderMob mob, final Player player) {
		return mob.position().subtract(player.position()).multiply(1.0, 0.0, 1.0).normalize();
	}

	/** Those that run aim for a place ahead of this, so that they end up together. */
	static Vec3 middleOfHerd(final PathfinderMob mob) {
		double herd = Species.of(mob.getType()).herd();
		Vec3 sum = mob.position();
		int count = 1;
		for (PathfinderMob other : mob.level().getEntitiesOfClass(PathfinderMob.class, mob.getBoundingBox().inflate(herd, 0.4 * herd, herd),
			each -> each != mob && each.getType() == mob.getType() && each.hasAttached(FRIGHT))) {
			sum = sum.add(other.position());
			count++;
		}

		return sum.scale(1.0 / count);
	}

	/** Where to run: the way the herd goes, unless that leads back to the danger by now. */
	static Vec3 wayOut(final PathfinderMob mob, final Player player) {
		Alarm alarm = mob.getAttached(FRIGHT);
		Vec3 away = away(mob, player);
		return alarm == null || alarm.way().dot(away) < 0.0 ? away : alarm.way();
	}

	private static void warnHerd(final PathfinderMob mob, final Player player) {
		Species species = Species.of(mob.getType());
		double herd = species.herd();
		Alarm alarm = new Alarm(player.getId(), mob.level().getGameTime() + FRIGHT_TICKS, wayOut(mob, player));
		for (PathfinderMob other : mob.level().getEntitiesOfClass(PathfinderMob.class, mob.getBoundingBox().inflate(herd, 0.4 * herd, herd),
			each -> each != mob && each.getType() == mob.getType() && !trusts(each) && !each.hasAttached(ANGER) && !(each instanceof WildAnimal wild && wild.isAsleep()))) {
			if (mob.isBaby() && mob.getLastHurtByMob() == player && species.defends() > 0.0F && !other.isBaby()) {
				provoke(other, player);
			} else if (!guards(other)) {
				Alarm known = other.getAttached(FRIGHT);
				if (known == null || known.until() < alarm.until()) {
					other.setAttached(FRIGHT, alarm);
				}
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

	/** Whom it is about, until which game time it lasts, and which way the herd runs. */
	private record Alarm(int player, long until, Vec3 way) {
		static Alarm about(final PathfinderMob mob, final Player player, final int ticks) {
			return new Alarm(player.getId(), player.level().getGameTime() + ticks, away(mob, player));
		}
	}
}
