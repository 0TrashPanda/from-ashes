package dev.trashpanda.fromashes.weather;

import com.mojang.brigadier.Command;
import dev.trashpanda.fromashes.climate.Drying;
import dev.trashpanda.fromashes.climate.SnowAndIce;
import dev.trashpanda.fromashes.core.Ashes;
import dev.trashpanda.fromashes.core.AshesConfig;
import dev.trashpanda.fromashes.core.AshesModule;
import net.fabricmc.fabric.api.attachment.v1.AttachmentRegistry;
import net.fabricmc.fabric.api.attachment.v1.AttachmentSyncPredicate;
import net.fabricmc.fabric.api.attachment.v1.AttachmentType;
import net.fabricmc.fabric.api.command.v2.CommandRegistrationCallback;
import net.fabricmc.fabric.api.event.lifecycle.v1.ServerTickEvents;
import net.fabricmc.fabric.api.networking.v1.PayloadTypeRegistry;
import net.fabricmc.fabric.api.networking.v1.ServerPlayNetworking;
import net.minecraft.commands.Commands;
import net.minecraft.core.BlockPos;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.commands.CommandPermissionLevels;
import net.minecraft.util.Util;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.biome.Biome;
import net.minecraft.world.level.biome.BiomeManager;
import net.minecraft.world.level.gamerules.GameRules;
import net.minecraft.world.level.saveddata.WeatherData;
import org.jspecify.annotations.Nullable;

import java.util.HashSet;
import java.util.Set;

/** Weather that belongs to a place and moves over the land. Whoever wants to know whether it rains, asks here or {@link Level#isRainingAt}. */
public final class LocalWeather implements AshesModule {
	/** Players only have weather of this mod where the server says so. */
	private static final AttachmentType<WeatherClock> CLOCK = AttachmentRegistry.create(Ashes.id("weather_clock"),
		builder -> builder.persistent(WeatherClock.CODEC).syncWith(WeatherClock.STREAM_CODEC, AttachmentSyncPredicate.all()));
	private static final AttachmentType<HeldWeather> HELD = AttachmentRegistry.create(Ashes.id("held_weather"),
		builder -> builder.syncWith(HeldWeather.STREAM_CODEC, AttachmentSyncPredicate.all()));
	private static final AttachmentType<LevelWeather> WEATHER = AttachmentRegistry.create(Ashes.id("weather"));
	private static final AttachmentType<Sent> SENT = AttachmentRegistry.create(Ashes.id("sent_rain_land"));

	/** How far a player's game looks for weather, with some room for the wind that brings it. */
	private static final int KNOWS_AROUND = 5_200;
	private static final int TILE_BLOCKS = ServerRainLand.TILE * RainLand.CELL;
	/** Vanilla's speed: five seconds from clear to rain. */
	private static final float FADE = 0.01F;
	/** Ticks between two looks at what has already fallen. */
	private static final int HISTORY_STEP = 400;
	private static final int LONGEST_HISTORY = 3 * 24_000;
	/** Closed clouds with heavy rain this many blocks against the wind turn dark. It is here a minute or three later. */
	private static final int[] RAIN_COMES_FROM = {120, 220, 320};
	private static final float DARK_CLOUDS = 0.7F;
	/** Stands in where only {@code /weather} makes the sky. Never changes. */
	private static final Sky EMPTY = new Sky();

	/** @param asked what is being worked out for this player at the moment */
	private record Sent(ServerLevel level, Set<Long> tiles, Set<Long> asked) {
	}

	@Override
	public void initialize() {
		PayloadTypeRegistry.clientboundPlay().register(SentRainLand.Tile.TYPE, SentRainLand.Tile.CODEC);
		ServerTickEvents.END_LEVEL_TICK.register(LocalWeather::tellPlayers);
		Drying.afterRain((level, pos, ticks) -> 1.0F - rainedShare(level, pos, ticks));
		// Joins vanilla's /weather, which has no way to say: as it comes.
		CommandRegistrationCallback.EVENT.register((dispatcher, context, environment) -> dispatcher.register(Commands.literal("weather")
			.requires(Commands.hasPermission(CommandPermissionLevels.LEVEL_GAMEMASTERS))
			.then(Commands.literal("natural").executes(command -> {
				command.getSource().getServer().setWeatherParameters(0, 0, false, false);
				command.getSource().sendSuccess(() -> Component.translatable("commands.from-ashes.weather.natural"), true);
				return Command.SINGLE_SUCCESS;
			}))));
	}

	// Questions

	/** Whether the weather of this world is ours at all. */
	public static boolean isLocal(final Level level) {
		return level.dimension() == Level.OVERWORLD && level.hasAttached(CLOCK);
	}

	/** The sky over a place, a look at which costs almost nothing. Empty where only {@code /weather} counts. Do not change it. */
	private static Sky natural(final Level level, final BlockPos pos) {
		LevelWeather weather = weather(level);
		return weather == null || !weather.clock.runs() ? EMPTY : weather.near(level, pos.getX(), pos.getZ());
	}

	/** From 0 for dry to 1 for a cloudburst, whether or not there is a roof. Above the clouds it is dry. */
	public static float rain(final Level level, final BlockPos pos) {
		if (!isLocal(level)) {
			return level.getRainLevel(1.0F);
		}

		HeldWeather held = held(level);
		Sky sky = natural(level, pos);
		return held.rain(sky) * held.falls(sky, pos.getY());
	}

	public static float thunder(final Level level, final BlockPos pos) {
		if (!isLocal(level)) {
			return level.getThunderLevel(1.0F);
		}

		HeldWeather held = held(level);
		Sky sky = natural(level, pos);
		return held.thunder(sky) * held.falls(sky, pos.getY());
	}

	/** Rain or snow comes down over this place. Like vanilla's question without a place. */
	public static boolean isRaining(final Level level, final BlockPos pos) {
		return level.canHaveWeather() && rain(level, pos) > Sky.RAINS;
	}

	public static boolean isThundering(final Level level, final BlockPos pos) {
		return level.canHaveWeather() && (isLocal(level) ? thunder(level, pos) > Sky.THUNDERS && isRaining(level, pos) : level.isThundering());
	}

	/** Clouds hide the sun, so nothing throws a shadow. Above them it shines. */
	public static boolean isOvercast(final Level level, final BlockPos pos) {
		if (isRaining(level, pos)) {
			return true;
		}

		if (!isLocal(level)) {
			return false;
		}

		HeldWeather held = held(level);
		Sky sky = natural(level, pos);
		return sky.cover * held.natural() > 0.75F && pos.getY() < held.cloudTop(sky);
	}

	/** It is still dry, but the clouds have closed and the wind brings heavy rain. */
	public static boolean isDarkening(final Level level, final BlockPos pos) {
		Sky sky = isLocal(level) && held(level).natural() > 0.5F && !isRaining(level, pos) ? natural(level, pos) : null;
		if (sky == null || sky.cover < DARK_CLOUDS) {
			return false;
		}

		float wind = sky.wind();
		for (int far : RAIN_COMES_FROM) {
			if (rain(level, pos.offset(Math.round(-far * sky.windX / wind), 0, Math.round(-far * sky.windZ / wind))) > Sky.POURS) {
				return true;
			}
		}

		return false;
	}

	/** Whether what falls here does not come from {@code /weather}. Then it also falls where vanilla knows no rain. */
	public static boolean isNatural(final Level level, final BlockPos pos) {
		return isLocal(level) && natural(level, pos).rain * held(level).natural() > 0.02F;
	}

	/** Rain or snow, by the temperature. Vanilla's deserts and savannas never see either; here they do when a storm makes it that far. */
	public static Biome.Precipitation precipitation(final Level level, final BlockPos pos, final Biome.Precipitation vanilla) {
		if (isLocal(level) && held(level).falls(natural(level, pos), pos.getY()) <= 0.0F) {
			return Biome.Precipitation.NONE;
		}

		return SnowAndIce.precipitation(level, pos, vanilla == Biome.Precipitation.NONE && isNatural(level, pos) ? Biome.Precipitation.RAIN : vanilla);
	}

	/** Everything about the sky at exactly this spot. */
	public static Sky sky(final Level level, final double x, final double z) {
		Sky sky = new Sky();
		sky(level, x, z, sky);
		return sky;
	}

	public static void sky(final Level level, final double x, final double z, final Sky out) {
		LevelWeather weather = weather(level);
		if (weather != null && weather.clock.runs()) {
			weather.at(level, x, z, out);
		} else {
			out.clear();
		}

		(isLocal(level) ? held(level) : new HeldWeather(level.getRainLevel(1.0F), level.getThunderLevel(1.0F), 0.0F)).over(out);
	}

	/** The sky of this moment, for whoever looks at a lot of it on another thread. Take it on the thread of the game. */
	public static View view(final Level level) {
		LevelWeather weather = weather(level);
		boolean runs = weather != null && weather.clock.runs();
		return new View(runs ? weather : null, held(level), runs ? weather.clock.now(level) : 0L,
			runs ? weather.moment(level, level.getOverworldClockTime()) : new YearDay(0.0F, 0.0F, 0));
	}

	/** One moment of the weather. Safe on any thread. */
	public static final class View {
		private final @Nullable LevelWeather weather;
		private final HeldWeather held;
		private final long now;
		private final YearDay moment;

		private View(final @Nullable LevelWeather weather, final HeldWeather held, final long now, final YearDay moment) {
			this.weather = weather;
			this.held = held;
			this.now = now;
			this.moment = moment;
		}

		public void at(final double x, final double z, final Sky out) {
			if (this.weather != null) {
				this.weather.at(x, z, this.now, this.moment, out);
			} else {
				out.clear();
			}

			this.held.over(out);
		}

		/** About how high the land is there. */
		public float ground(final double x, final double z) {
			if (this.weather == null) {
				return RainLand.SEA;
			}

			RainLand.Spot spot = new RainLand.Spot();
			this.weather.land.at(x, z, spot);
			return (float) spot.height;
		}
	}

	/** Mist hides from far away. From 0 to 1. */
	public static float mist(final Level level, final BlockPos pos) {
		return isLocal(level) ? natural(level, pos).mist * held(level).natural() : 0.0F;
	}

	/** Which part of the last ticks it rained there, from 0 to 1, also when nobody was near. What was ordered with {@code /weather} only counts now. */
	public static float rainedShare(final Level level, final BlockPos pos, final long ticks) {
		LevelWeather weather = weather(level);
		boolean now = isRaining(level, pos);
		if (ticks <= HISTORY_STEP || weather == null || !weather.clock.runs() || held(level).natural() < 0.5F) {
			return now ? 1.0F : 0.0F;
		}

		long until = Math.min(ticks, LONGEST_HISTORY);
		int looks = (int) (until / HISTORY_STEP);
		int wet = now ? 1 : 0;
		Sky sky = new Sky();
		for (int look = 1; look <= looks; look++) {
			weather.before(level, pos.getX(), pos.getZ(), (long) look * HISTORY_STEP, sky);
			wet += sky.rain * sky.falls(pos.getY()) > Sky.RAINS ? 1 : 0;
		}

		return (float) wet / (looks + 1);
	}

	/** For questions without a place, which other mods may ask: whether it rains on any player. */
	public static boolean rainsSomewhere(final Level level) {
		LevelWeather weather = level instanceof ServerLevel && isLocal(level) ? level.getAttached(WEATHER) : null;
		return weather != null && weather.rainsSomewhere;
	}

	public static boolean thundersSomewhere(final Level level) {
		LevelWeather weather = level instanceof ServerLevel && isLocal(level) ? level.getAttached(WEATHER) : null;
		return weather != null && weather.thundersSomewhere;
	}

	// The time of the weather

	private static HeldWeather held(final Level level) {
		return level.getAttachedOrElse(HELD, HeldWeather.NONE);
	}

	private static @Nullable LevelWeather weather(final Level level) {
		WeatherClock clock = isLocal(level) ? level.getAttached(CLOCK) : null;
		if (clock == null) {
			return null;
		}

		LevelWeather weather = level.getAttached(WEATHER);
		if (weather == null || weather.clock != clock) {
			RainLand land = weather != null ? weather.land : level instanceof ServerLevel server ? new ServerRainLand(server) : new SentRainLand();
			LevelWeather before = weather;
			weather = new LevelWeather(clock, land);
			if (before != null) {
				weather.rainsSomewhere = before.rainsSomewhere;
				weather.thundersSomewhere = before.thundersSomewhere;
			}

			level.setAttached(WEATHER, weather);
		}

		return weather;
	}

	/** Takes the place of the dice that vanilla throws for the whole world. Called before vanilla lets its rain level rise or fall. */
	public static void advance(final ServerLevel level) {
		if (level.dimension() != Level.OVERWORLD) {
			return;
		}

		if (!AshesConfig.get().localWeather) {
			level.removeAttached(CLOCK);
			return;
		}

		WeatherData data = level.getWeatherData();
		boolean advances = level.getGameRules().get(GameRules.ADVANCE_WEATHER);
		if (advances) {
			countDown(data);
		}

		keepTime(level, advances);
		boolean held = data.getClearWeatherTime() > 0 || data.isRaining();
		HeldWeather before = held(level);
		// Vanilla multiplies the two again when it is asked, so they are kept as they are shown.
		HeldWeather after = new HeldWeather(level.getRainLevel(1.0F), level.getThunderLevel(1.0F), Math.clamp(before.natural() + (held ? -FADE : FADE), 0.0F, 1.0F));
		if (!after.equals(before)) {
			level.setAttached(HELD, after);
		}

		if (level.getGameTime() % 20 == 0) {
			lookAround(level);
		}
	}

	private static void countDown(final WeatherData data) {
		if (data.getClearWeatherTime() > 0) {
			data.setClearWeatherTime(data.getClearWeatherTime() - 1);
		}

		if (data.isRaining()) {
			data.setRainTime(data.getRainTime() - 1);
			if (data.getRainTime() <= 0) {
				data.setRaining(false);
				data.setThundering(false);
			}
		}

		if (data.isThundering()) {
			data.setThunderTime(data.getThunderTime() - 1);
			if (data.getThunderTime() <= 0) {
				data.setThundering(false);
			}
		}
	}

	private static void keepTime(final ServerLevel level, final boolean advances) {
		WeatherClock clock = level.getAttached(CLOCK);
		int blocks = AshesConfig.get().blocksFromHotToCold;
		if (clock == null || clock.blocksFromHotToCold() != blocks) {
			WeatherClock.Pace pace = clock == null ? WeatherClock.Pace.NEVER_STARTED : clock.pace();
			clock = new WeatherClock(BiomeManager.obfuscateSeed(level.getSeed()), blocks, pace, clock == null ? 0L : clock.offset());
			level.setAttached(CLOCK, clock);
		}

		if (!advances && !clock.runs()) {
			return;
		}

		WeatherClock.Pace pace = !advances ? WeatherClock.Pace.STILL
			: level.getGameRules().get(GameRules.ADVANCE_TIME) ? WeatherClock.Pace.WITH_THE_SUN : WeatherClock.Pace.ON_ITS_OWN;
		if (pace != clock.pace()) {
			level.setAttached(CLOCK, clock.at(level, pace, clock.runs() ? clock.now(level) : level.getOverworldClockTime()));
		}
	}

	/** For tests: another moment of the weather, without touching the sun. */
	static void jump(final ServerLevel level, final long now) {
		WeatherClock clock = level.getAttachedOrThrow(CLOCK);
		level.setAttached(CLOCK, clock.at(level, clock.pace(), now));
	}

	/** For tests: the weather of a wanted land. */
	static void over(final ServerLevel level, final RainLand land) {
		level.setAttached(WEATHER, new LevelWeather(level.getAttachedOrThrow(CLOCK), land));
	}

	/** For tests: a world whose weather has not started. */
	static void forget(final ServerLevel level) {
		level.removeAttached(CLOCK);
		level.removeAttached(HELD);
		level.removeAttached(WEATHER);
	}

	private static void lookAround(final ServerLevel level) {
		LevelWeather weather = weather(level);
		if (weather == null) {
			return;
		}

		boolean rains = false;
		boolean thunders = false;
		for (ServerPlayer player : level.players()) {
			BlockPos pos = player.blockPosition();
			rains |= isRaining(level, pos);
			for (int side = 0; side < 5 && !thunders; side++) {
				// Who stands above a storm still sees its bolts below.
				thunders = isThundering(level, pos.offset(side == 1 ? 110 : side == 2 ? -110 : 0, 0, side == 3 ? 110 : side == 4 ? -110 : 0).atY(RainLand.SEA));
			}
		}

		weather.rainsSomewhere = rains;
		weather.thundersSomewhere = thunders;
	}

	// The land, for the sky that players see

	/** Works out new land beside the game, and sends it when it is ready. */
	private static void tellPlayers(final ServerLevel level) {
		LevelWeather weather = level.getGameTime() % 10 == 0 ? weather(level) : null;
		if (weather == null || !weather.clock.runs() || !(weather.land instanceof ServerRainLand land)) {
			return;
		}

		for (ServerPlayer player : level.players()) {
			Sent sent = player.getAttached(SENT);
			if (sent == null || sent.level != level) {
				sent = new Sent(level, new HashSet<>(), new HashSet<>());
				player.setAttached(SENT, sent);
			}

			int west = Math.floorDiv(player.getBlockX() - KNOWS_AROUND, TILE_BLOCKS);
			int east = Math.floorDiv(player.getBlockX() + KNOWS_AROUND, TILE_BLOCKS);
			int north = Math.floorDiv(player.getBlockZ() - KNOWS_AROUND, TILE_BLOCKS);
			int south = Math.floorDiv(player.getBlockZ() + KNOWS_AROUND, TILE_BLOCKS);
			for (int x = west; x <= east; x++) {
				for (int z = north; z <= south; z++) {
					if (sent.tiles.contains(ServerRainLand.key(x, z))) {
						continue;
					}

					if (land.knows(x, z)) {
						if (ServerPlayNetworking.canSend(player, SentRainLand.Tile.TYPE)) {
							ServerPlayNetworking.send(player, new SentRainLand.Tile(x, z, land.tile(x, z)));
						}

						sent.tiles.add(ServerRainLand.key(x, z));
					} else if (sent.asked.add(ServerRainLand.key(x, z))) {
						int tileX = x;
						int tileZ = z;
						Util.backgroundExecutor().execute(() -> land.tile(tileX, tileZ));
					}
				}
			}
		}
	}

	/** For a player's game. */
	public static void learn(final Level level, final SentRainLand.Tile tile) {
		LevelWeather weather = weather(level);
		if (weather != null && weather.land instanceof SentRainLand land) {
			land.learn(tile);
		}
	}
}
