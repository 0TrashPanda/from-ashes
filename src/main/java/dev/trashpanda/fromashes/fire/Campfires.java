package dev.trashpanda.fromashes.fire;

import com.mojang.serialization.Codec;
import dev.trashpanda.fromashes.core.Ashes;
import dev.trashpanda.fromashes.core.AshesConfig;
import dev.trashpanda.fromashes.core.Rough;
import net.fabricmc.fabric.api.attachment.v1.AttachmentRegistry;
import net.fabricmc.fabric.api.attachment.v1.AttachmentSyncPredicate;
import net.fabricmc.fabric.api.attachment.v1.AttachmentType;
import net.minecraft.core.BlockPos;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.network.chat.Component;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.tags.TagKey;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.ChunkPos;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.CampfireBlock;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.entity.CampfireBlockEntity;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.gameevent.GameEvent;
import org.jspecify.annotations.Nullable;

import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Objects;

/** Vanilla's campfire, but it is placed unlit, burns what you put on it, and goes out. */
public final class Campfires {
	public static final TagKey<Item> TINDER = Ashes.itemTag("tinder");
	/** The first spark is as good as the third in ordinary tinder. */
	static final TagKey<Item> QUICK_TINDER = Ashes.itemTag("quick_tinder");

	/** How long things burn, in ticks. The first match counts. */
	private static final Map<TagKey<Item>, Integer> FUEL = new LinkedHashMap<>();
	private static final AttachmentType<Hearth> HEARTH = AttachmentRegistry.createPersistent(Ashes.id("hearth"), Hearth.CODEC);
	/** Players see this one, so their game knows that lighting will not work. */
	private static final AttachmentType<Boolean> EMPTY = AttachmentRegistry.create(Ashes.id("campfire_empty"), builder -> builder
		.persistent(Codec.BOOL)
		.syncWith(ByteBufCodecs.BOOL.cast(), AttachmentSyncPredicate.all()));
	/** Ticks between two looks at a fire. */
	public static final int STEP = 20;
	/** Less than a log or a few sticks: time to add wood. */
	private static final int ALMOST_OUT = 900;
	/** Half a minute, just enough to fetch some wood. A new fire has more. */
	private static final int DIES_DOWN = 600;
	/** Steps in the rain before a fire drowns, on average. */
	private static final int RAIN_DROWNS = 45;

	private static final List<Watcher> WATCHERS = new ArrayList<>();

	static {
		FUEL.put(Ashes.itemTag("fuel/minutes_10"), 12_000);
		// Heavy wood burns longer than light wood.
		FUEL.put(Ashes.itemTag("fuel/minutes_8"), 9_600);
		FUEL.put(Ashes.itemTag("fuel/minutes_5"), 6_000);
		FUEL.put(Ashes.itemTag("fuel/minutes_1"), 1_500);
		FUEL.put(Ashes.itemTag("fuel/seconds_25"), 500);
	}

	private Campfires() {
	}

	public static int fuelOf(final ItemStack stack) {
		return FUEL.entrySet().stream().filter(entry -> stack.is(entry.getKey())).findFirst().map(Map.Entry::getValue).orElse(0);
	}

	/** Ticks it can still burn. */
	public static int fuel(final CampfireBlockEntity campfire) {
		return hearth(campfire).fuel();
	}

	/** Whether a fire this close is about to go out. */
	public static boolean diesDownNear(final ServerLevel level, final BlockPos pos, final int distance) {
		return ChunkPos.rangeClosed(ChunkPos.containing(pos.offset(-distance, 0, -distance)), ChunkPos.containing(pos.offset(distance, 0, distance)))
			.map(chunk -> level.getChunkSource().getChunkNow(chunk.x(), chunk.z()))
			.filter(Objects::nonNull)
			.flatMap(chunk -> chunk.getBlockEntities().values().stream())
			.anyMatch(entity -> entity instanceof CampfireBlockEntity campfire && campfire.getBlockPos().closerThan(pos, distance)
				&& campfire.getBlockState().getValue(CampfireBlock.LIT) && AshesConfig.get().firesBurnOut && fuel(campfire) < DIES_DOWN);
	}

	public static void setFuel(final CampfireBlockEntity campfire, final int fuel) {
		store(campfire, new Hearth(Math.clamp(fuel, 0, Hearth.MOST_FUEL), 0, clock(campfire)));
	}

	/** Lets another module follow what every campfire does to the things around it. */
	public static void watch(final Watcher watcher) {
		WATCHERS.add(watcher);
	}

	/** Called every tick on the server, lit or not. Returns false when the fire just went out. */
	public static boolean tick(final ServerLevel level, final BlockPos pos, final BlockState state, final CampfireBlockEntity campfire) {
		if ((level.getGameTime() + pos.asLong()) % STEP != 0) {
			return true;
		}

		WATCHERS.forEach(watcher -> watcher.look(level, pos, state, campfire));
		if (level.getBlockState(pos) != state) {
			return false;
		}

		if (!AshesConfig.get().firesBurnOut) {
			return true;
		}

		boolean lit = state.getValue(CampfireBlock.LIT);
		Hearth before = hearth(campfire);
		if (!lit && before.embers() == 0) {
			return true;
		}

		boolean rain = level.isRainingAt(pos.above());
		Hearth after = before.after(level.getOverworldClockTime(), STEP, lit, rain);
		boolean drowned = lit && rain && level.getRandom().nextInt(RAIN_DROWNS) == 0;
		store(campfire, after);
		if (!lit) {
			if (after.embers() > 0) {
				level.sendParticles(ParticleTypes.SMOKE, pos.getX() + 0.5, pos.getY() + 0.45, pos.getZ() + 0.5, 1, 0.15, 0.02, 0.15, 0.0);
			}

			return true;
		}

		if (after.fuel() > 0 && !drowned) {
			return true;
		}

		putOut(level, pos, state, drowned);
		return false;
	}

	/** @param drowned by water, which is louder than a fire that dies by itself */
	public static void putOut(final ServerLevel level, final BlockPos pos, final BlockState state, final boolean drowned) {
		level.setBlockAndUpdate(pos, state.setValue(CampfireBlock.LIT, false));
		level.gameEvent(null, GameEvent.BLOCK_CHANGE, pos);
		level.playSound(null, pos, SoundEvents.FIRE_EXTINGUISH, SoundSource.BLOCKS, drowned ? 0.6F : 0.25F, drowned ? 1.2F : 0.8F);
		level.sendParticles(ParticleTypes.LARGE_SMOKE, pos.getX() + 0.5, pos.getY() + 0.5, pos.getZ() + 0.5, 8, 0.2, 0.1, 0.2, 0.01);
	}

	/** Why this campfire cannot be lit now, or null when it can. Works on both sides. */
	static @Nullable Component problem(final Level level, final BlockPos pos) {
		if (level.isRainingAt(pos.above())) {
			return message("wet");
		}

		return level.getBlockEntity(pos) instanceof CampfireBlockEntity campfire && campfire.getAttachedOrElse(EMPTY, false) ? message("no_fuel") : null;
	}

	static void light(final Level level, final BlockPos pos, final BlockState state, final @Nullable Player player) {
		level.setBlock(pos, state.setValue(CampfireBlock.LIT, true), Block.UPDATE_ALL_IMMEDIATE);
		level.gameEvent(player, GameEvent.BLOCK_CHANGE, pos);
		if (level.getBlockEntity(pos) instanceof CampfireBlockEntity campfire) {
			Hearth hearth = hearth(campfire);
			store(campfire, new Hearth(hearth.fuel(), 0, level.getOverworldClockTime()));
		}
	}

	/** Puts one piece on the fire. Returns false when it does not fit. */
	static boolean feed(final ServerLevel level, final BlockPos pos, final CampfireBlockEntity campfire, final Player player, final ItemStack stack) {
		int fuel = fuelOf(stack);
		Hearth hearth = hearth(campfire);
		if (!hearth.hasRoomFor(fuel)) {
			player.sendOverlayMessage(message("full"));
			return false;
		}

		store(campfire, hearth.fed(fuel));
		stack.consume(1, player);
		boolean lit = campfire.getBlockState().getValue(CampfireBlock.LIT);
		float pitch = 0.9F + 0.2F * level.getRandom().nextFloat();
		campfire.getBlockState().getSounds(level).placeSound().ifPresent(sound -> level.playSound(null, pos, sound.value(), SoundSource.BLOCKS, 0.6F, pitch));
		if (lit) {
			level.playSound(null, pos, SoundEvents.FIRE_AMBIENT, SoundSource.BLOCKS, 0.8F, pitch);
			level.sendParticles(ParticleTypes.LAVA, pos.getX() + 0.5, pos.getY() + 0.5, pos.getZ() + 0.5, 2, 0.1, 0.0, 0.1, 0.0);
		}

		player.sendOverlayMessage(describe(campfire));
		return true;
	}

	/** Blows embers back to life. Returns false when they are cold. */
	static boolean relight(final ServerLevel level, final BlockPos pos, final BlockState state, final CampfireBlockEntity campfire, final Player player, final ItemStack tinder) {
		if (hearth(campfire).embers() == 0) {
			return false;
		}

		Component problem = problem(level, pos);
		if (problem != null) {
			player.sendOverlayMessage(problem);
			return true;
		}

		tinder.consume(1, player);
		light(level, pos, state, player);
		level.playSound(null, pos, SoundEvents.FIRECHARGE_USE, SoundSource.BLOCKS, 0.4F, 1.3F);
		return true;
	}

	static Component describe(final CampfireBlockEntity campfire) {
		Hearth hearth = hearth(campfire);
		if (campfire.getBlockState().getValue(CampfireBlock.LIT)) {
			return hearth.fuel() < ALMOST_OUT ? message("almost_out") : message("burns", Rough.lasting(hearth.fuel()));
		}

		if (hearth.fuel() == 0) {
			return message(hearth.embers() > 0 ? "embers_no_fuel" : "no_fuel");
		}

		return hearth.embers() > 0 ? message("embers") : message("fuel", Rough.lasting(hearth.fuel()));
	}

	static Component message(final String name, final Object... values) {
		return Component.translatable("message.from-ashes.fire." + name, values);
	}

	private static Hearth hearth(final CampfireBlockEntity campfire) {
		Hearth hearth = campfire.getAttached(HEARTH);
		return hearth != null ? hearth : Hearth.fresh(clock(campfire));
	}

	private static void store(final CampfireBlockEntity campfire, final Hearth hearth) {
		campfire.setAttached(HEARTH, hearth);
		boolean empty = hearth.fuel() == 0;
		if (campfire.getAttachedOrElse(EMPTY, false) != empty) {
			campfire.setAttached(EMPTY, empty);
		}
	}

	/** Called once in {@link #STEP} ticks for every campfire, lit or not. */
	@FunctionalInterface
	public interface Watcher {
		void look(ServerLevel level, BlockPos pos, BlockState state, CampfireBlockEntity campfire);
	}

	private static long clock(final BlockEntity campfire) {
		return campfire.getLevel() == null ? 0 : campfire.getLevel().getOverworldClockTime();
	}
}
