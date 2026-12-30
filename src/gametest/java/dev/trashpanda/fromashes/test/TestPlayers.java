package dev.trashpanda.fromashes.test;

import com.mojang.authlib.GameProfile;
import io.netty.channel.embedded.EmbeddedChannel;
import net.minecraft.core.BlockPos;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.network.Connection;
import net.minecraft.network.protocol.PacketFlow;
import net.minecraft.network.protocol.game.ServerboundPlayerLoadedPacket;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.server.network.CommonListenerCookie;
import net.minecraft.world.entity.player.Input;
import net.minecraft.world.level.GameType;
import net.minecraft.world.phys.Vec3;

import java.util.UUID;

/** Vanilla's mock player says it is in creative whatever you do. These really play survival. */
public final class TestPlayers {
	private TestPlayers() {
	}

	/** They have no client, so call {@code player.doTick()} for things that a player ticks itself. */
	public static ServerPlayer survival(final GameTestHelper helper, final BlockPos feet) {
		ServerPlayer player = join(helper.getLevel(), "test-player");
		player.snapTo(Vec3.atBottomCenterOf(helper.absolutePos(feet)));
		return player;
	}

	static ServerPlayer join(final ServerLevel level, final String name) {
		return join(level, name, UUID.randomUUID());
	}

	/** @param id also decides which of the game's skins they get */
	static ServerPlayer join(final ServerLevel level, final String name, final UUID id) {
		var server = level.getServer();
		CommonListenerCookie cookie = CommonListenerCookie.createInitial(new GameProfile(id, name), false);
		ServerPlayer player = new ServerPlayer(server, level, cookie.gameProfile(), cookie.clientInformation());
		Connection connection = new Connection(PacketFlow.SERVERBOUND);
		new EmbeddedChannel(connection);
		server.getPlayerList().placeNewPlayer(connection, player, cookie);
		loaded(player);
		player.setGameMode(GameType.SURVIVAL);
		return player;
	}

	/** Nothing hurts players whose client has not said it is ready, which is also the case after a respawn. */
	static void loaded(final ServerPlayer player) {
		player.connection.handleAcceptPlayerLoad(new ServerboundPlayerLoadedPacket());
	}

	/** For what looks at the key rather than at the pose. */
	static void sneak(final ServerPlayer player) {
		player.setShiftKeyDown(true);
		player.setLastClientInput(new Input(false, false, false, false, false, true, false));
	}
}
