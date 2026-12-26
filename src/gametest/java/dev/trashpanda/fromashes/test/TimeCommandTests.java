package dev.trashpanda.fromashes.test;

import dev.trashpanda.fromashes.climate.Season;
import dev.trashpanda.fromashes.climate.SeasonTime;
import dev.trashpanda.fromashes.climate.Seasons;
import net.fabricmc.fabric.api.gametest.v1.GameTest;
import net.minecraft.core.BlockPos;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.server.network.ServerCommandSuggestionsProvider;
import net.minecraft.server.permissions.LevelBasedPermissionSet;

import java.util.List;
import java.util.Optional;

/** Seasons and years in vanilla's time command. */
public class TimeCommandTests {
	@GameTest
	public void timeKnowsSeasonsAndYears(final GameTestHelper helper) {
		ServerLevel level = helper.getLevel();
		TestWorld.at(level, 30L * SeasonTime.TICKS_PER_DAY + 500L, () -> {
			expect(helper, "time set date ~ winter", Season.WINTER, 7, 1);
			expect(helper, "time set date 3 winter", Season.WINTER, 3, 2);
			expect(helper, "time set date ~1", Season.WINTER, 4, 2);
			expect(helper, "time set date ~ ~1", Season.SPRING, 4, 3);
			expect(helper, "time set date ~ ~ 7", Season.SPRING, 4, 7);
			expect(helper, "time set date 3 autumn 2", Season.SPRING, 4, 7);
			expect(helper, "time set date 13 autumn", Season.SPRING, 4, 7);
			expect(helper, "time set date ~ soon", Season.SPRING, 4, 7);
			expect(helper, "time set date ~ ~ ~", Season.SPRING, 4, 7);
			expect(helper, "time add season 1", Season.SUMMER, 4, 7);
			expect(helper, "time add year 2", Season.SUMMER, 4, 9);
			// Vanilla's own still work.
			expect(helper, "time add 1d", Season.SUMMER, 5, 9);
			expect(helper, "time set 500", Season.SPRING, 1, 1);
			return null;
		});
		helper.succeed();
	}

	@GameTest
	public void timeOffersTheSeasons(final GameTestHelper helper) {
		ServerPlayer player = TestPlayers.survival(helper, new BlockPos(1, 1, 1));
		var players = helper.getLevel().getServer().getPlayerList();
		players.op(player.nameAndId(), Optional.of(LevelBasedPermissionSet.OWNER), Optional.empty());
		String typed = "/time set date 3 w";
		var provider = new ServerCommandSuggestionsProvider(player);
		var offered = provider.request(typed);
		helper.succeedWhen(() -> {
			provider.tick();
			helper.assertTrue(offered.isDone(), Component.literal("nothing offered yet"));
			players.deop(player.nameAndId());
			helper.assertTrue(offered.join().getList().stream().map(offer -> offer.apply(typed)).toList().equals(List.of("/time set date 3 winter")), Component.literal("offered " + offered.join().getList()));
		});
	}

	private static void expect(final GameTestHelper helper, final String command, final Season season, final int day, final int year) {
		ServerLevel level = helper.getLevel();
		level.getServer().getCommands().performPrefixedCommand(level.getServer().createCommandSourceStack().withSuppressedOutput(), command);
		SeasonTime now = Seasons.now(level);
		helper.assertTrue(now.season() == season && now.day() == day && now.year() == year, Component.literal(command + " led to " + now));
	}
}
