package dev.trashpanda.fromashes.weather;

import dev.trashpanda.fromashes.climate.Drying;
import dev.trashpanda.fromashes.core.Ashes;
import dev.trashpanda.fromashes.hides.Hides;
import dev.trashpanda.fromashes.test.TestPlayers;
import io.netty.buffer.Unpooled;
import net.fabricmc.fabric.api.gametest.v1.GameTest;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.level.biome.Biomes;
import net.minecraft.world.level.block.AbstractBedBlock;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.properties.BedPart;
import net.minecraft.world.level.gamerules.GameRules;
import net.minecraft.world.phys.Vec3;

import java.util.ArrayList;
import java.util.List;
import java.util.function.Consumer;
import java.util.function.Predicate;

/** Local weather in a real world. Every test lets the weather go within a single tick and puts it back, so that no other test gets wet. */
public class WeatherTests {
	private static final String SUMMER = "from-ashes-test:midsummer";
	private static final BlockPos PLACE = new BlockPos(3, 1, 3);
	private static final int HOUR = 1_000;

	private static void naturally(final GameTestHelper helper, final Consumer<ServerLevel> test) {
		ServerLevel level = helper.getLevel();
		helper.setBiome(Biomes.PLAINS);
		level.setRainLevel(0.0F);
		level.setThunderLevel(0.0F);
		level.getServer().setWeatherParameters(0, 0, false, false);
		// A test before this one may have ordered rain, which takes a while to fade.
		LocalWeather.forget(level);
		advances(level, true);
		try {
			LocalWeather.advance(level);
			test.accept(level);
		} finally {
			advances(level, false);
			level.getServer().setWeatherParameters(0, 0, false, false);
			level.setRainLevel(0.0F);
			level.setThunderLevel(0.0F);
			LocalWeather.forget(level);
			LocalWeather.advance(level);
		}

		helper.succeed();
	}

	private static void advances(final ServerLevel level, final boolean advances) {
		level.getGameRules().set(GameRules.ADVANCE_WEATHER, advances, level.getServer());
	}

	/** Turns the weather on until the sky over the place is as wanted. */
	private static void until(final GameTestHelper helper, final BlockPos pos, final Predicate<Sky> wanted) {
		ServerLevel level = helper.getLevel();
		for (long now = 1_000_000; now < 40_000_000; now += HOUR / 2) {
			LocalWeather.jump(level, now);
			if (wanted.test(LocalWeather.sky(level, (pos.getX() >> 4 << 4) + 8.0, (pos.getZ() >> 4 << 4) + 8.0))) {
				return;
			}
		}

		throw helper.assertionException("the wanted sky never comes");
	}

	@GameTest(environment = SUMMER, skyAccess = true)
	public void rainComesAndGoesAtAPlace(final GameTestHelper helper) {
		naturally(helper, level -> {
			BlockPos pos = helper.absolutePos(PLACE);
			until(helper, pos, sky -> sky.rain > 0.5F);
			helper.assertTrue(level.isRainingAt(pos), "no rain in the rain");
			helper.setBlock(PLACE.above(2), Blocks.STONE);
			helper.assertFalse(level.isRainingAt(pos), "a roof leaks");
			helper.setBlock(PLACE.above(2), Blocks.AIR);
			until(helper, pos, sky -> sky.rain == 0.0F);
			helper.assertFalse(level.isRainingAt(pos), "rain from a dry sky");
		});
	}

	@GameTest(environment = SUMMER)
	public void rainHereIsDryThere(final GameTestHelper helper) {
		naturally(helper, level -> {
			BlockPos pos = helper.absolutePos(PLACE);
			until(helper, pos, sky -> sky.rain > 0.5F);
			int dry = 0;
			for (int far = 0; far < 12_000 && dry == 0; far += 100) {
				dry = LocalWeather.isRaining(level, pos.east(far)) ? 0 : far;
			}

			helper.assertTrue(dry > 0, "it rains everywhere at once");
			helper.assertTrue(LocalWeather.isRaining(level, pos), "the rain stopped");
		});
	}

	@GameTest(environment = SUMMER)
	public void theCommandRulesTheWholeWorld(final GameTestHelper helper) {
		naturally(helper, level -> {
			BlockPos pos = helper.absolutePos(PLACE);
			until(helper, pos, sky -> sky.rain > 0.5F);
			level.getServer().setWeatherParameters(6_000, 0, false, false);
			advance(level, 110);
			helper.assertFalse(LocalWeather.isRaining(level, pos), "it still rains after /weather clear");
			level.getServer().setWeatherParameters(0, 0, false, false);
			advance(level, 110);
			helper.assertTrue(LocalWeather.isRaining(level, pos), "/weather natural did not bring the rain back");
			until(helper, pos, sky -> sky.rain == 0.0F);
			// What other tests do too.
			level.setRainLevel(1.0F);
			LocalWeather.advance(level);
			helper.assertTrue(LocalWeather.isRaining(level, pos) && LocalWeather.isRaining(level, pos.east(9_000)), "ordered rain has to fall everywhere");
		});
	}

	@GameTest(environment = SUMMER)
	public void withoutTheRuleTheSkyStandsStill(final GameTestHelper helper) {
		naturally(helper, level -> {
			BlockPos pos = helper.absolutePos(PLACE);
			until(helper, pos, sky -> sky.rain > 0.5F);
			float before = LocalWeather.sky(level, pos.getX(), pos.getZ()).rain;
			advances(level, false);
			LocalWeather.advance(level);
			helper.assertTrue(LocalWeather.sky(level, pos.getX(), pos.getZ()).rain == before, "the sky jumped when it was stopped");
			advances(level, true);
			LocalWeather.advance(level);
			helper.assertTrue(LocalWeather.sky(level, pos.getX(), pos.getZ()).rain == before, "the sky jumped when it went on");
		});
	}

	@GameTest(environment = SUMMER)
	public void aWorldWithoutWeatherStaysClear(final GameTestHelper helper) {
		naturally(helper, level -> {
			advances(level, false);
			LocalWeather.forget(level);
			LocalWeather.advance(level);
			BlockPos pos = helper.absolutePos(PLACE);
			for (int far = 0; far < 30_000; far += 200) {
				helper.assertTrue(LocalWeather.sky(level, pos.getX() + far, pos.getZ()).cover == 0.0F, "a cloud");
			}
		});
	}

	@GameTest(environment = SUMMER, skyAccess = true)
	public void rainWhileNobodyLookedCounts(final GameTestHelper helper) {
		naturally(helper, level -> {
			BlockPos pos = helper.absolutePos(PLACE);
			until(helper, pos, sky -> sky.rain == 0.0F && LocalWeather.rainedShare(level, pos, 8_000) > 0.2F);
			float wet = LocalWeather.rainedShare(level, pos, 8_000);
			helper.assertTrue(wet < 1.0F, "it is dry now");
			long since = level.getOverworldClockTime() - 8_000;
			float dried = Drying.since(level, pos, since, 40);
			until(helper, pos, sky -> LocalWeather.rainedShare(level, pos, 8_000) == 0.0F);
			float dry = Drying.since(level, pos, since, 40);
			helper.assertTrue(Math.abs(dried / dry - (1.0F - wet)) < 0.05F, "dried " + dried + " of " + dry + " with rain for " + wet);
		});
	}

	/** Every player is sent the land in pieces and has to see what the server knows. */
	@GameTest(environment = SUMMER)
	public void playersWorkOutTheSameSky(final GameTestHelper helper) {
		naturally(helper, level -> {
			ServerRainLand land = new ServerRainLand(level);
			SentRainLand sent = new SentRainLand();
			for (int x = -2; x <= 2; x++) {
				for (int z = -2; z <= 2; z++) {
					RegistryFriendlyByteBuf buffer = new RegistryFriendlyByteBuf(Unpooled.buffer(), level.registryAccess());
					SentRainLand.Tile.CODEC.encode(buffer, new SentRainLand.Tile(x, z, land.tile(x, z)));
					helper.assertTrue(buffer.readableBytes() < 1_000, "too much to send");
					sent.learn(SentRainLand.Tile.CODEC.decode(buffer));
				}
			}

			WeatherClock clock = new WeatherClock(77, 20_000, WeatherClock.Pace.WITH_THE_SUN, 0);
			LevelWeather server = new LevelWeather(clock, land);
			LevelWeather player = new LevelWeather(clock, sent);
			Sky one = new Sky();
			Sky other = new Sky();
			for (int i = -20; i < 20; i++) {
				server.at(level, i * 100, i * 63, one);
				player.at(level, i * 100, i * 63, other);
				helper.assertTrue(one.rain == other.rain && one.cover == other.cover && one.windX == other.windX, "two different skies at " + i);
			}
		});
	}

	/** One stands in the rain and the other far away in the dry, in the same tick. Twenty more only cost a little. */
	@GameTest(environment = SUMMER)
	public void everyPlayerHasAnOwnSky(final GameTestHelper helper) {
		List<ServerPlayer> players = new ArrayList<>();
		for (int i = 0; i < 22; i++) {
			players.add(TestPlayers.survival(helper, PLACE));
		}

		try {
			naturally(helper, level -> {
				BlockPos pos = helper.absolutePos(PLACE);
				until(helper, pos, sky -> sky.rain > 0.5F);
				int far = 0;
				while (LocalWeather.sky(level, pos.getX() + far, pos.getZ()).rain > 0.0F) {
					far += 100;
				}

				ServerPlayer wet = players.get(0);
				ServerPlayer dry = players.get(1);
				dry.snapTo(Vec3.atBottomCenterOf(pos.east(far)));
				helper.assertTrue(LocalWeather.isRaining(level, wet.blockPosition()), "dry in the rain");
				helper.assertFalse(LocalWeather.isRaining(level, dry.blockPosition()), "wet in the sun");

				for (int i = 2; i < players.size(); i++) {
					players.get(i).snapTo(Vec3.atBottomCenterOf(pos.offset(i * 700, 0, i * -300)));
				}

				long before = System.nanoTime();
				int ticks = 2_000;
				for (int tick = 0; tick < ticks; tick++) {
					LocalWeather.advance(level);
					for (ServerPlayer player : players) {
						LocalWeather.isRaining(level, player.blockPosition());
					}
				}

				double micros = (System.nanoTime() - before) / 1_000.0 / ticks;
				Ashes.LOGGER.info("Weather for {} players: {} microseconds a tick", players.size(), micros);
				helper.assertTrue(micros < 1_000.0, "the weather of many players takes " + micros + " microseconds a tick");
			});
		} finally {
			players.forEach(player -> player.level().getServer().getPlayerList().remove(player));
		}
	}

	/** By day, which only works in a thunderstorm. */
	@GameTest(environment = SUMMER, skyAccess = true)
	public void aStormOverheadIsDarkEnoughToSleep(final GameTestHelper helper) {
		ServerPlayer player = TestPlayers.survival(helper, PLACE.east());
		helper.setBlock(PLACE.east().below(), Blocks.STONE);
		BlockState bed = Hides.PELT_BED.defaultBlockState().setValue(AbstractBedBlock.FACING, Direction.SOUTH);
		for (int part = 0; part < 2; part++) {
			helper.setBlock(PLACE.south(part).below(), Blocks.STONE);
			helper.getLevel().setBlock(helper.absolutePos(PLACE.south(part)), bed.setValue(AbstractBedBlock.PART, part == 0 ? BedPart.FOOT : BedPart.HEAD), Block.UPDATE_CLIENTS | Block.UPDATE_KNOWN_SHAPE);
		}

		naturally(helper, level -> {
			until(helper, helper.absolutePos(PLACE), sky -> sky.rain == 0.0F);
			helper.useBlock(PLACE, player);
			helper.assertFalse(player.isSleeping(), "asleep on a dry day");
			until(helper, helper.absolutePos(PLACE), sky -> sky.thunder > 0.6F && sky.rain > 0.5F);
			helper.useBlock(PLACE, player);
			helper.assertTrue(player.isSleeping(), "awake in a storm");
			player.stopSleepInBed(true, true);
		});
	}

	private static void advance(final ServerLevel level, final int ticks) {
		for (int tick = 0; tick < ticks; tick++) {
			LocalWeather.advance(level);
		}
	}
}
