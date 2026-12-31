package dev.trashpanda.fromashes.weather;

import dev.trashpanda.fromashes.climate.Drying;
import dev.trashpanda.fromashes.core.Ashes;
import dev.trashpanda.fromashes.core.AshesConfig;
import dev.trashpanda.fromashes.fire.Fires;
import dev.trashpanda.fromashes.hides.Hides;
import dev.trashpanda.fromashes.test.TestPlayers;
import dev.trashpanda.fromashes.thirst.Drinking;
import dev.trashpanda.fromashes.thirst.Vessels;
import dev.trashpanda.fromashes.thirst.WaterQuality;
import dev.trashpanda.fromashes.warmth.Warmth;
import dev.trashpanda.fromashes.youngtrees.PoleBlock;
import dev.trashpanda.fromashes.youngtrees.YoungTrees;
import io.netty.buffer.Unpooled;
import net.fabricmc.fabric.api.gametest.v1.GameTest;
import net.minecraft.commands.arguments.EntityAnchorArgument;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.server.commands.FillBiomeCommand;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.biome.Biome;
import net.minecraft.world.level.biome.Biomes;
import net.minecraft.world.level.block.AbstractBedBlock;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.properties.BedPart;
import net.minecraft.world.level.block.state.properties.BlockStateProperties;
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

	/** Green lowland on the mild line. The tests stand somewhere else in every run, also in deserts and ice where hardly anything falls. */
	private static void naturally(final GameTestHelper helper, final Consumer<ServerLevel> test) {
		ServerLevel level = helper.getLevel();
		helper.setBiome(Biomes.PLAINS);
		level.setRainLevel(0.0F);
		level.setThunderLevel(0.0F);
		level.getServer().setWeatherParameters(0, 0, false, false);
		// A test before this one may have ordered rain, which takes a while to fade.
		LocalWeather.forget(level);
		advances(level, true);
		int hotToCold = AshesConfig.get().blocksFromHotToCold;
		AshesConfig.get().blocksFromHotToCold = Integer.MAX_VALUE;
		try {
			LocalWeather.advance(level);
			LocalWeather.over(level, (x, z) -> RainLand.UNKNOWN);
			test.accept(level);
		} finally {
			AshesConfig.get().blocksFromHotToCold = hotToCold;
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
				helper.assertTrue(one.rain == other.rain && one.cover == other.cover && one.windX == other.windX && one.cloudBase() == other.cloudBase() && one.cloudTop() == other.cloudTop(), "two different skies at " + i);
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

	/** One wall of poles on every side, and the wind no longer matters. A single pole does nothing. */
	@GameTest(environment = "from-ashes-test:midwinter", skyAccess = true)
	public void windChillsUntilPolesKeepItOut(final GameTestHelper helper) {
		ServerPlayer player = TestPlayers.survival(helper, PLACE);
		helper.setBlock(PLACE.below(), Blocks.STONE);
		BlockPos head = PLACE.above();
		// The test area sits in a box of barriers, which is a good windbreak.
		for (BlockPos pos : BlockPos.betweenClosed(head.offset(-8, 0, -8), head.offset(8, 0, 8))) {
			if (helper.getBlockState(pos).is(Blocks.BARRIER)) {
				helper.setBlock(pos.immutable(), Blocks.AIR);
			}
		}

		naturally(helper, level -> {
			BlockPos pos = helper.absolutePos(head);
			BlockState[] sides = {Blocks.AIR.defaultBlockState(), YoungTrees.POLES.defaultBlockState(), YoungTrees.POLES.defaultBlockState().setValue(PoleBlock.TWO, true)};
			float[] chills = new float[sides.length];
			for (int i = 0; i < sides.length; i++) {
				for (Direction side : Direction.Plane.HORIZONTAL) {
					helper.setBlock(head.relative(side), sides[i].is(Blocks.AIR) ? sides[i] : sides[i].setValue(PoleBlock.EAST, side.getAxis() == Direction.Axis.Z));
				}

				until(helper, pos, sky -> sky.wind() < 0.25F);
				float calm = Warmth.feelsLike(player);
				until(helper, pos, sky -> sky.wind() > 0.6F);
				chills[i] = calm - Warmth.feelsLike(player);
			}

			helper.assertTrue(chills[0] > 1.0F, "the wind takes only " + chills[0] + " degrees");
			helper.assertTrue(chills[1] > 1.0F, "single poles keep the wind out");
			helper.assertTrue(Math.abs(chills[2]) < 0.1F, "through walls of poles the wind takes " + chills[2] + " degrees");
		});
	}

	@GameTest(environment = SUMMER, skyAccess = true)
	public void rainIsCaughtSipBySip(final GameTestHelper helper) {
		ServerPlayer player = TestPlayers.survival(helper, PLACE);
		helper.setBlock(PLACE.below(), Blocks.STONE);
		player.setItemInHand(InteractionHand.MAIN_HAND, new ItemStack(Drinking.WATERSKIN));
		player.lookAt(EntityAnchorArgument.Anchor.EYES, player.getEyePosition().add(0.0, 10.0, 0.0));
		naturally(helper, level -> {
			until(helper, helper.absolutePos(PLACE), sky -> sky.rain > 0.5F);
			helper.setBlock(PLACE.above(4), Blocks.STONE);
			player.gameMode.useItem(player, level, player.getMainHandItem(), InteractionHand.MAIN_HAND);
			helper.assertTrue(Vessels.amount(player.getMainHandItem()) == 0, "rain through a roof");
			helper.setBlock(PLACE.above(4), Blocks.AIR);
			for (int i = 0; i < 3; i++) {
				player.gameMode.useItem(player, level, player.getMainHandItem(), InteractionHand.MAIN_HAND);
			}

			helper.assertTrue(Vessels.amount(player.getMainHandItem()) == 1, "sips in one tick: " + Vessels.amount(player.getMainHandItem()));
			helper.assertTrue(Vessels.quality(player.getMainHandItem()) == WaterQuality.FRESH, "rain is not fresh");
		});
	}

	/** Not every dark sky keeps its word, because showers die on the way. */
	@GameTest(environment = SUMMER)
	public void aDarkSkyBringsRain(final GameTestHelper helper) {
		naturally(helper, level -> {
			BlockPos pos = helper.absolutePos(PLACE);
			int dark = 0;
			int kept = 0;
			for (long now = 1_000_000; now < 40_000_000 && dark < 20; now += HOUR / 2) {
				LocalWeather.jump(level, now);
				if (!LocalWeather.isDarkening(level, pos)) {
					continue;
				}

				helper.assertFalse(LocalWeather.isRaining(level, pos), "it rains already");
				dark++;
				for (int later = 200; later <= 6_000; later += 200) {
					LocalWeather.jump(level, now + later);
					if (LocalWeather.isRaining(level, pos)) {
						kept++;
						break;
					}
				}

				now += 10 * HOUR;
			}

			helper.assertTrue(dark == 20 && kept * 2 >= dark, "rain after " + kept + " of " + dark + " dark skies");
		});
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

	/** One place under the rain cloud and one above its towers, over the same land. The towers of a storm end above the world. */
	private static void belowAndAbove(final GameTestHelper helper, final boolean storm, final Both test) {
		naturally(helper, level -> {
			BlockPos pos = helper.absolutePos(PLACE);
			until(helper, pos, sky -> sky.rain > (storm ? 0.5F : 0.3F) && (storm ? sky.thunder > Sky.THUNDERS : sky.thunder < 0.05F && sky.falls(level.getMaxY() - 3) == 0.0F));
			// The middle of the four blocks that share one look at the sky.
			Sky sky = LocalWeather.sky(level, (pos.getX() >> 4 << 4) + 8.0, (pos.getZ() >> 4 << 4) + 8.0);
			BlockPos below = pos.atY((int) sky.cloudBase() - 20);
			int top = (int) sky.cloudTop() + 20;
			// Between the towers it is dry as well.
			BlockPos above = pos.atY(storm ? top : Math.min(top, level.getMaxY() - 3));
			try {
				test.look(level, below, above);
			} finally {
				for (BlockPos used : List.of(below, above)) {
					clear(level, used);
				}
			}
		});
	}

	private static void clear(final ServerLevel level, final BlockPos middle) {
		BlockPos.betweenClosed(middle.offset(-3, -1, -3), middle.offset(3, 1, 3)).forEach(pos -> level.setBlock(pos, Blocks.AIR.defaultBlockState(), Block.UPDATE_CLIENTS | Block.UPDATE_KNOWN_SHAPE));
	}

	@FunctionalInterface
	private interface Both {
		void look(ServerLevel level, BlockPos below, BlockPos above);
	}

	@GameTest(environment = SUMMER, skyAccess = true)
	public void aboveTheCloudTheSunShines(final GameTestHelper helper) {
		belowAndAbove(helper, true, (level, below, above) -> {
			helper.assertTrue(level.isRainingAt(below), "no rain below the cloud");
			helper.assertTrue(level.precipitationAt(below) == Biome.Precipitation.RAIN, "nothing falls below the cloud");
			helper.assertTrue(LocalWeather.isThundering(level, below) && LocalWeather.isOvercast(level, below), "no storm below the cloud");
			helper.assertTrue(LocalWeather.rainedShare(level, below, 2_000) > 0.0F, "it has not rained below the cloud");
			helper.assertFalse(level.isRainingAt(above), "rain above the cloud");
			helper.assertTrue(level.precipitationAt(above) == Biome.Precipitation.NONE, "something falls above the cloud");
			helper.assertTrue(LocalWeather.rain(level, above) == 0.0F && LocalWeather.thunder(level, above) == 0.0F, "a storm above the cloud");
			helper.assertFalse(LocalWeather.isOvercast(level, above), "no sun above the cloud");
			helper.assertTrue(LocalWeather.rainedShare(level, above, 2_000) == 0.0F, "it has rained above the cloud");
		});
	}

	@GameTest(environment = "from-ashes-test:midwinter", skyAccess = true)
	public void snowOnlyFallsBelowTheCloud(final GameTestHelper helper) {
		belowAndAbove(helper, false, (level, below, above) -> {
			helper.assertTrue(level.precipitationAt(below) == Biome.Precipitation.SNOW, "no snow below the cloud");
			helper.assertTrue(level.precipitationAt(above) == Biome.Precipitation.NONE, "snow above the cloud");
			for (BlockPos pos : List.of(below, above)) {
				// The land of the tests is too dry for snow to lie.
				FillBiomeCommand.fill(level, pos.offset(-8, -8, -8), pos.offset(8, 8, 8), level.registryAccess().getOrThrow(Biomes.PLAINS));
				// Wide enough that the snow does not all drift off the edge.
				BlockPos.betweenClosed(pos.offset(-3, -1, -3), pos.offset(3, -1, 3)).forEach(ground -> level.setBlock(ground, Blocks.STONE.defaultBlockState(), Block.UPDATE_ALL));
				for (int i = 0; i < 20; i++) {
					level.tickPrecipitation(pos);
				}

				boolean lies = BlockPos.betweenClosedStream(pos.offset(-3, 0, -3), pos.offset(3, 0, 3)).anyMatch(place -> level.getBlockState(place).is(Blocks.SNOW));
				helper.assertTrue(lies == (pos == below), "snow in the wrong place, at " + pos.getY());
				// The sky has to be open again for the other one.
				clear(level, pos);
			}
		});
	}

	@GameTest(environment = SUMMER, skyAccess = true)
	public void fireAndClothesStayDryAboveTheCloud(final GameTestHelper helper) {
		ServerPlayer player = TestPlayers.survival(helper, PLACE);
		belowAndAbove(helper, false, (level, below, above) -> {
			for (BlockPos pos : List.of(below, above)) {
				player.snapTo(Vec3.atBottomCenterOf(pos));
				helper.assertTrue(player.isInWaterOrRain() == (pos == below), "wet in the wrong place, at " + pos.getY());
				level.setBlock(pos.below(), Blocks.STONE.defaultBlockState(), Block.UPDATE_ALL);
				level.setBlock(pos, Fires.STANDING_TORCH.defaultBlockState().setValue(BlockStateProperties.LIT, true), Block.UPDATE_CLIENTS | Block.UPDATE_KNOWN_SHAPE);
				level.getBlockState(pos).randomTick(level, pos, level.getRandom());
				helper.assertTrue(level.getBlockState(pos).getValue(BlockStateProperties.LIT) == (pos == above), "the torch at " + pos.getY());
				level.setBlock(pos, Blocks.AIR.defaultBlockState(), Block.UPDATE_ALL);
				level.setBlock(pos.below(), Blocks.AIR.defaultBlockState(), Block.UPDATE_ALL);
			}
		});
	}

	private static void advance(final ServerLevel level, final int ticks) {
		for (int tick = 0; tick < ticks; tick++) {
			LocalWeather.advance(level);
		}
	}
}
