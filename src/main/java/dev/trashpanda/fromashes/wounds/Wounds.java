package dev.trashpanda.fromashes.wounds;

import dev.trashpanda.fromashes.core.Ashes;
import dev.trashpanda.fromashes.core.AshesConfig;
import dev.trashpanda.fromashes.core.AshesModule;
import dev.trashpanda.fromashes.core.Conditions;
import dev.trashpanda.fromashes.food.Diet;
import dev.trashpanda.fromashes.thirst.Thirst;
import dev.trashpanda.fromashes.warmth.Warmth;
import net.fabricmc.fabric.api.attachment.v1.AttachmentRegistry;
import net.fabricmc.fabric.api.attachment.v1.AttachmentType;
import net.fabricmc.fabric.api.entity.event.v1.EntitySleepEvents;
import net.fabricmc.fabric.api.entity.event.v1.ServerLivingEntityEvents;
import net.fabricmc.fabric.api.event.Event;
import net.fabricmc.fabric.api.event.EventFactory;
import net.fabricmc.fabric.api.event.lifecycle.v1.ServerTickEvents;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Holder;
import net.minecraft.core.registries.Registries;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceKey;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.tags.DamageTypeTags;
import net.minecraft.tags.TagKey;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.damagesource.DamageType;
import net.minecraft.world.damagesource.DamageTypes;
import net.minecraft.world.effect.MobEffect;
import net.minecraft.world.effect.MobEffectCategory;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.ai.attributes.AttributeModifier;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.gamerules.GameRules;
import org.jspecify.annotations.Nullable;

import java.util.List;
import java.util.Locale;

/** Blows leave wounds that need care, on players and animals, and bodies heal slowly. */
public final class Wounds implements AshesModule {
	public static final ResourceKey<DamageType> BLED_OUT = Ashes.key(Registries.DAMAGE_TYPE, "bleeding");

	public static final Holder<MobEffect> BLEEDING = Conditions.register("bleeding", new BleedingEffect(0x701A14));
	/** Strength 1 is untreated, 0 is splinted. */
	public static final Holder<MobEffect> FRACTURE = Conditions.register("fracture", new Conditions.Condition(MobEffectCategory.HARMFUL, 0xCFC6AE)
		.addAttributeModifier(Attributes.MOVEMENT_SPEED, Ashes.id("fracture"), -0.17, AttributeModifier.Operation.ADD_MULTIPLIED_TOTAL));
	/** Strength 1 is open, 0 is dressed. */
	public static final Holder<MobEffect> DEEP_WOUND = Conditions.register("deep_wound", new Conditions.Condition(MobEffectCategory.HARMFUL, 0x8C2A22)
		.addAttributeModifier(Attributes.MAX_HEALTH, Ashes.id("deep_wound"), -0.15, AttributeModifier.Operation.ADD_MULTIPLIED_TOTAL));
	public static final Holder<MobEffect> MENDING = Conditions.register("mending", new Conditions.Condition(MobEffectCategory.BENEFICIAL, 0x7F9A55));

	public static final RemedyItem BANDAGE = remedy("bandage", Remedy.BANDAGE);
	public static final RemedyItem POULTICE = remedy("poultice", Remedy.POULTICE);
	public static final RemedyItem SPLINT = remedy("splint", Remedy.SPLINT);

	/** Called when a cut stopped bleeding by itself, without a bandage. */
	public static final Event<LeftOpen> LEFT_OPEN = EventFactory.createArrayBacked(LeftOpen.class, listeners -> player -> {
		for (LeftOpen listener : listeners) {
			listener.onLeftOpen(player);
		}
	});

	private static final TagKey<EntityType<?>> BITES = TagKey.create(Registries.ENTITY_TYPE, Ashes.id("bites"));
	private static final TagKey<EntityType<?>> BLOODLESS = TagKey.create(Registries.ENTITY_TYPE, Ashes.id("bloodless"));
	private static final TagKey<DamageType> SHARP = TagKey.create(Registries.DAMAGE_TYPE, Ashes.id("sharp"));
	private static final TagKey<DamageType> BLUNT = TagKey.create(Registries.DAMAGE_TYPE, Ashes.id("blunt"));
	private static final TagKey<Item> SHARP_WEAPONS = Ashes.itemTag("sharp_weapons");
	private static final TagKey<Item> BLUNT_WEAPONS = Ashes.itemTag("blunt_weapons");

	private static final AttachmentType<Recovery> RECOVERY = AttachmentRegistry.create(Ashes.id("recovery"));
	private static final int INTERVAL = 20;
	private static final int TWO_DAYS = 48_000;
	private static final float LONGEST_STEP = 600.0F;
	private static final float NIGHT = 60.0F;
	private static final int STILL_SECONDS = 10;
	/** Vanilla takes four times as much. */
	private static final float EXHAUSTION = 1.5F;

	@Override
	public void initialize() {
		ServerLivingEntityEvents.AFTER_DAMAGE.register((entity, source, dealt, taken, blocked) -> {
			if (AshesConfig.get().wounds && !blocked && entity.isAlive()) {
				wound(entity, source, taken);
			}
		});
		EntitySleepEvents.ALLOW_SLEEPING.register((player, pos) -> player.hasEffect(BLEEDING)
			? new Player.BedSleepingProblem(Component.translatable("message.from-ashes.wounds.no_sleep")) : null);
		ServerTickEvents.END_LEVEL_TICK.register(level -> level.players().forEach(player -> {
			if (replacesHealing() && player.isAlive() && (level.getGameTime() + player.getId()) % INTERVAL == 0) {
				recover(level, player);
			}
		}));
	}

	/** Whether vanilla should leave healing to us. */
	public static boolean replacesHealing() {
		return AshesConfig.get().wounds;
	}

	/** Sitting or standing still for a while. */
	public static boolean isResting(final Player player) {
		Recovery recovery = player.getAttached(RECOVERY);
		return recovery != null && recovery.still() >= STILL_SECONDS;
	}

	public static boolean hasOpenDeepWound(final Player player) {
		MobEffectInstance deep = player.getEffect(DEEP_WOUND);
		return deep != null && deep.getAmplifier() > 0;
	}

	private static void wound(final LivingEntity entity, final DamageSource source, final float taken) {
		Injury.Kind kind = kind(source);
		if (kind == null || entity.is(BLOODLESS) || entity instanceof Player player && player.hasInfiniteMaterials()) {
			return;
		}

		Injury injury = Injury.of(kind, taken / (float) entity.getAttributeBaseValue(Attributes.MAX_HEALTH));
		if (injury == null) {
			return;
		}

		switch (injury) {
			case SCRATCH -> bleed(entity, 0);
			case CUT -> bleed(entity, 1);
			case DEEP_WOUND -> {
				bleed(entity, 2);
				entity.addEffect(Conditions.quiet(DEEP_WOUND, TWO_DAYS, 1));
			}
			case FRACTURE -> {
				entity.addEffect(Conditions.quiet(FRACTURE, TWO_DAYS, 1));
				entity.level().playSound(null, entity.blockPosition(), SoundEvents.TURTLE_EGG_CRACK, entity.getSoundSource(), 1.0F, 0.6F);
			}
		}

		if (entity instanceof ServerPlayer player) {
			player.sendOverlayMessage(Component.translatable("message.from-ashes.wounds." + injury.name().toLowerCase(Locale.ROOT)));
		}
	}

	private static void bleed(final LivingEntity entity, final int amplifier) {
		entity.addEffect(Conditions.quiet(BLEEDING, BleedingEffect.duration(amplifier), amplifier));
	}

	private static Injury.@Nullable Kind kind(final DamageSource source) {
		if (source.is(SHARP)) {
			return Injury.Kind.SHARP;
		}

		if (source.is(BLUNT) || source.is(DamageTypeTags.IS_FALL)) {
			return Injury.Kind.BLUNT;
		}

		if (source.getDirectEntity() instanceof LivingEntity attacker && attacker == source.getEntity()) {
			ItemStack weapon = attacker.getMainHandItem();
			if (weapon.is(SHARP_WEAPONS) || attacker.is(BITES)) {
				return Injury.Kind.SHARP;
			}

			return weapon.is(BLUNT_WEAPONS) || !(attacker instanceof Player) && !source.is(DamageTypes.THORNS) ? Injury.Kind.BLUNT : null;
		}

		return null;
	}

	private static void recover(final ServerLevel level, final ServerPlayer player) {
		long clock = level.getOverworldClockTime();
		Recovery before = player.getAttachedOrElse(RECOVERY, new Recovery(0.0F, clock - INTERVAL, player.blockPosition(), 0));
		float seconds = Math.clamp((clock - before.clock()) / 20.0F, 1.0F, LONGEST_STEP);
		boolean asleep = seconds > NIGHT || player.isSleeping();
		if (seconds > NIGHT) {
			// Effects do not notice that the night was skipped.
			for (Holder<MobEffect> wound : List.of(FRACTURE, DEEP_WOUND)) {
				Conditions.shorten(player, wound, (int) (clock - before.clock()));
			}
		}

		int still = player.blockPosition().equals(before.spot()) ? Math.min(STILL_SECONDS, before.still() + 1) : 0;
		float progress = 0.0F;
		if (level.getGameRules().get(GameRules.NATURAL_HEALTH_REGENERATION) && player.canHealNaturally() && !gapes(player) && !Conditions.has(player, Conditions.STOPS_HEALING)) {
			float perMinute = Healing.perMinute(player.getFoodData().getFoodLevel(), Thirst.affects(player) ? Thirst.of(player) : 20.0F,
				AshesConfig.get().bodyWarmth ? Warmth.of(player) : 0.0F, Diet.affects(player) ? Diet.variety(player) : 2,
				still >= STILL_SECONDS, asleep, player.hasEffect(MENDING));
			if (Conditions.has(player, Conditions.SLOWS_HEALING)) {
				perMinute *= 0.5F;
			}

			progress = before.progress() + perMinute * seconds / 60.0F * (float) AshesConfig.get().healingSpeed;
			int healed = (int) progress;
			if (healed > 0) {
				progress -= healed;
				player.healNaturally(healed);
				player.causeFoodExhaustion(EXHAUSTION * healed);
			}
		}

		player.setAttached(RECOVERY, new Recovery(progress, clock, player.blockPosition(), still));
	}

	/** Nothing heals while blood runs or a deep wound is open. */
	private static boolean gapes(final Player player) {
		return player.hasEffect(BLEEDING) || hasOpenDeepWound(player);
	}

	private static RemedyItem remedy(final String name, final Remedy remedy) {
		return Ashes.item(name, properties -> new RemedyItem(properties, remedy), new Item.Properties().stacksTo(16));
	}

	@FunctionalInterface
	public interface LeftOpen {
		void onLeftOpen(ServerPlayer player);
	}

	/**
	 * @param progress towards the next half heart
	 * @param clock    world time of the last look, to notice a slept night
	 * @param still    seconds at the same spot
	 */
	private record Recovery(float progress, long clock, BlockPos spot, int still) {
	}
}
