package dev.trashpanda.fromashes.warmth;

import dev.trashpanda.fromashes.climate.Climate;
import dev.trashpanda.fromashes.core.Ashes;
import dev.trashpanda.fromashes.core.AshesConfig;
import dev.trashpanda.fromashes.core.AshesModule;
import dev.trashpanda.fromashes.core.Effort;
import net.fabricmc.fabric.api.attachment.v1.AttachmentRegistry;
import net.fabricmc.fabric.api.attachment.v1.AttachmentSyncPredicate;
import net.fabricmc.fabric.api.attachment.v1.AttachmentType;
import net.fabricmc.fabric.api.event.lifecycle.v1.ServerTickEvents;
import net.fabricmc.fabric.api.particle.v1.FabricParticleTypes;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Registry;
import net.minecraft.core.particles.SimpleParticleType;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.tags.TagKey;
import net.minecraft.world.level.block.AbstractBedBlock;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.Item;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.Vec3;

import java.util.ArrayList;
import java.util.List;

/** Keeps players warm, or not: weather, walls, fires, water and clothes together decide how their body does. */
public final class Warmth implements AshesModule {
	/** Clothes that keep you warm, per piece. */
	public static final TagKey<Item> WARM_CLOTHES = Ashes.itemTag("warm_clothes");
	public static final TagKey<Item> LIGHT_CLOTHES = Ashes.itemTag("light_clothes");

	/** What you see of breath in cold air. */
	public static final SimpleParticleType BREATH = Registry.register(BuiltInRegistries.PARTICLE_TYPE, Ashes.id("breath"), FabricParticleTypes.simple());

	private static final AttachmentType<Body> BODY = AttachmentRegistry.createPersistent(Ashes.id("body"), Body.CODEC);
	private static final AttachmentType<Feeling> FEELING = AttachmentRegistry.create(Ashes.id("feeling"),
		builder -> builder.syncWith(Feeling.STREAM_CODEC, AttachmentSyncPredicate.targetOnly()));

	/** What the bed kept in while somebody slept. They only feel the night when it is over, and then they have already got up. */
	private static final AttachmentType<Float> BED = AttachmentRegistry.create(Ashes.id("bed"));
	/** Beds of pelts or wool. Any other is a heap that only keeps the cold ground away. */
	private static final TagKey<Block> WARM_BEDS = Ashes.blockTag("warm_beds");

	private static final List<EquipmentSlot> CLOTHES = List.of(EquipmentSlot.HEAD, EquipmentSlot.CHEST, EquipmentSlot.LEGS, EquipmentSlot.FEET);
	private static final float WARM_PIECE = 5.0F;
	private static final float LIGHT_PIECE = 2.5F;
	private static final float WARM_BED = 10.0F;
	private static final float COLD_BED = 4.0F;
	private static final int INTERVAL = 20;
	private static final List<Afterglow> AFTERGLOWS = new ArrayList<>();
	/** A night in bed counts, but nobody freezes to death between two blinks. */
	private static final float LONGEST_STEP = 600.0F;
	private static final float FROST_SHOWS = -0.45F;
	private static final float COLD_HURTS = -0.85F;
	private static final float HEAT_TIRES = 0.4F;
	private static final float HEAT_HURTS = 0.85F;
	private static final float BREATH_VISIBLE = 4.0F;

	/** Lets another module say that a fire which is out still gives some heat. */
	public static void afterglow(final Afterglow afterglow) {
		AFTERGLOWS.add(afterglow);
	}

	static boolean staysWarm(final ServerLevel level, final BlockPos pos, final BlockState state) {
		return AFTERGLOWS.stream().anyMatch(afterglow -> afterglow.isWarm(level, pos, state));
	}

	@Override
	public void initialize() {
		ServerTickEvents.END_LEVEL_TICK.register(level -> {
			if (AshesConfig.get().bodyWarmth) {
				level.players().forEach(player -> tick(level, player));
			}
		});
	}

	/** -1 freezing, 0 comfortable, 1 overheated. */
	public static float of(final Player player) {
		Body body = player.getAttached(BODY);
		return body == null ? 0.0F : body.warmth();
	}

	/** 0 dry, 1 soaked. */
	public static float wetness(final Player player) {
		Body body = player.getAttached(BODY);
		return body == null ? 0.0F : body.wetness();
	}

	public static Feeling feeling(final Player player) {
		return player.getAttachedOrElse(FEELING, Feeling.FINE);
	}

	public static void set(final ServerPlayer player, final float warmth, final float wetness) {
		player.setAttached(BODY, new Body(Math.clamp(warmth, -1.0F, 1.0F), Math.clamp(wetness, 0.0F, 1.0F), player.level().getOverworldClockTime()));
	}

	/** What the player's spot feels like right now, in degrees Celsius. */
	public static float feelsLike(final ServerPlayer player) {
		ServerLevel level = player.level();
		BlockPos head = BlockPos.containing(player.getEyePosition());
		return feelsLike(level, player, head, Climate.temperature(level, head), Surroundings.heat(level, player), wetness(player));
	}

	private static float feelsLike(final ServerLevel level, final ServerPlayer player, final BlockPos head, final float air, final float heat, final float wetness) {
		float insulation = insulation(player);
		float inWind = WarmthMath.inWind(air, Surroundings.wind(level, head), wetness, insulation);
		return WarmthMath.feelsLike(inWind, Surroundings.shelter(level, head), heat, wetness, insulation, Effort.of(player));
	}

	private static void tick(final ServerLevel level, final ServerPlayer player) {
		if (player.isCreative() || player.isSpectator() || !player.isAlive()) {
			if (player.hasAttached(FEELING)) {
				player.removeAttached(BODY);
				player.removeAttached(FEELING);
			}

			return;
		}

		if (player.isSleeping()) {
			player.setAttached(BED, bedWarmth(level, player));
		}

		// Spread players over the ticks. Everyone gets their frost every tick, because vanilla thaws it every tick.
		if ((level.getGameTime() + player.getId()) % INTERVAL == 0) {
			update(level, player);
		}

		showFrost(player);
	}

	private static void update(final ServerLevel level, final ServerPlayer player) {
		long clock = level.getOverworldClockTime();
		Body before = player.getAttachedOrElse(BODY, new Body(0.0F, 0.0F, clock - INTERVAL));
		// Longer than a second after a slept night. A clock that was set back counts as one second.
		float seconds = Math.clamp((clock - before.clock()) / 20.0F, 1.0F, LONGEST_STEP);

		BlockPos head = BlockPos.containing(player.getEyePosition());
		float air = Climate.temperature(level, head);
		float heat = Surroundings.heat(level, player);
		float wetness = WarmthMath.wetnessAfter(before.wetness(), player.isInWater(), player.isInWaterOrRain(), air, heat, seconds);
		float felt = feelsLike(level, player, head, air, heat, wetness);
		float settlesAt = WarmthMath.settlesAt(felt);
		Body body = new Body(WarmthMath.warmthAfter(before.warmth(), settlesAt, seconds), wetness, clock);
		player.setAttached(BODY, body);

		Feeling feeling = Feeling.of(body, settlesAt);
		Feeling old = feeling(player);
		if (!feeling.equals(old)) {
			player.setAttached(FEELING, feeling);
			if (feeling.level() != old.level()) {
				player.sendOverlayMessage(Component.translatable("message.from-ashes.feeling." + feeling.level().id()));
			}
		}

		if (!player.isSleeping()) {
			player.removeAttached(BED);
		}

		suffer(level, player, body.warmth());
		if (air < BREATH_VISIBLE && !player.isUnderWater() && level.getRandom().nextInt(3) == 0) {
			Vec3 mouth = player.getEyePosition().add(player.getLookAngle().scale(0.9)).add(0.0, -0.25, 0.0);
			level.sendParticles(BREATH, mouth.x, mouth.y, mouth.z, 1, 0.03, 0.02, 0.03, 0.004);
		}
	}

	private static void suffer(final ServerLevel level, final ServerPlayer player, final float warmth) {
		boolean painful = player.tickCount / INTERVAL % 5 == 0;
		if (warmth < COLD_HURTS && painful) {
			player.hurtServer(level, player.damageSources().freeze(), 1.0F);
		} else if (warmth > HEAT_HURTS && painful) {
			player.hurtServer(level, player.damageSources().dryOut(), 1.0F);
		}

		// Shivering and sweating both cost energy.
		if (warmth < FROST_SHOWS || warmth > HEAT_TIRES) {
			player.causeFoodExhaustion(0.03F * Math.abs(warmth));
		}
	}

	/** Vanilla's own frost: ice around the screen and slower steps. One short of complete, which would bring vanilla's damage. */
	private static void showFrost(final ServerPlayer player) {
		float frost = Math.clamp((FROST_SHOWS - of(player)) / (1.0F + FROST_SHOWS), 0.0F, 1.0F);
		int ticks = (int) (frost * (player.getTicksRequiredToFreeze() - 1));
		if (ticks > player.getTicksFrozen()) {
			player.setTicksFrozen(ticks);
		}
	}

	private static float bedWarmth(final ServerLevel level, final ServerPlayer player) {
		BlockState bed = player.getSleepingPos().map(level::getBlockState).orElse(level.getBlockState(player.blockPosition()));
		return bed.is(WARM_BEDS) ? WARM_BED : bed.getBlock() instanceof AbstractBedBlock ? COLD_BED : 0.0F;
	}

	private static float insulation(final ServerPlayer player) {
		float insulation = player.getAttachedOrElse(BED, 0.0F);
		for (EquipmentSlot slot : CLOTHES) {
			var piece = player.getItemBySlot(slot);
			insulation += piece.is(WARM_CLOTHES) ? WARM_PIECE : piece.is(LIGHT_CLOTHES) ? LIGHT_PIECE : 0.0F;
		}

		return insulation;
	}

	/** Asked for everything near a player that could burn but does not. */
	@FunctionalInterface
	public interface Afterglow {
		boolean isWarm(ServerLevel level, BlockPos pos, BlockState state);
	}
}
