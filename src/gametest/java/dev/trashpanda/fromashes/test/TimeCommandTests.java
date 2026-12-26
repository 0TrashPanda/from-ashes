package dev.trashpanda.fromashes.test;

import dev.trashpanda.fromashes.climate.Season;
import dev.trashpanda.fromashes.climate.SeasonTime;
import dev.trashpanda.fromashes.climate.Seasons;
import net.fabricmc.fabric.api.gametest.v1.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;

/** Seasons and years in vanilla's time command. */
public class TimeCommandTests {
	@GameTest
	public void timeKnowsSeasonsAndYears(final GameTestHelper helper) {
		ServerLevel level = helper.getLevel();
		TestWorld.at(level, 30L * SeasonTime.TICKS_PER_DAY + 500L, () -> {
			expect(helper, "time set winter", Season.WINTER, 7, 1);
			expect(helper, "time set winter 3", Season.WINTER, 3, 2);
			expect(helper, "time add 1 season", Season.SPRING, 3, 3);
			expect(helper, "time add 2 years", Season.SPRING, 3, 5);
			expect(helper, "time set year 7", Season.SPRING, 3, 7);
			expect(helper, "time set year 2", Season.SPRING, 3, 7);
			// Vanilla's own still work.
			expect(helper, "time add 1d", Season.SPRING, 4, 7);
			expect(helper, "time set 500", Season.SPRING, 1, 1);
			return null;
		});
		helper.succeed();
	}

	private static void expect(final GameTestHelper helper, final String command, final Season season, final int day, final int year) {
		ServerLevel level = helper.getLevel();
		level.getServer().getCommands().performPrefixedCommand(level.getServer().createCommandSourceStack().withSuppressedOutput(), command);
		SeasonTime now = Seasons.now(level);
		helper.assertTrue(now.season() == season && now.day() == day && now.year() == year, Component.literal(command + " led to " + now));
	}
}
