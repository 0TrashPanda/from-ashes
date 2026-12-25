package dev.trashpanda.fromashes.core;

import io.netty.buffer.ByteBuf;
import net.fabricmc.fabric.api.networking.v1.PayloadTypeRegistry;
import net.fabricmc.fabric.api.networking.v1.ServerConfigurationConnectionEvents;
import net.fabricmc.fabric.api.networking.v1.ServerConfigurationNetworking;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;

/** Players are told the settings of the server before they see its world, so that sky, sun, leaves and seasons are the same for everybody. */
public final class ServerSettings implements AshesModule {
	/** @param settings the config as text */
	public record Told(String settings) implements CustomPacketPayload {
		public static final Type<Told> TYPE = new Type<>(Ashes.id("settings"));
		static final StreamCodec<ByteBuf, Told> CODEC = ByteBufCodecs.STRING_UTF8.map(Told::new, Told::settings);

		@Override
		public Type<Told> type() {
			return TYPE;
		}
	}

	@Override
	public void initialize() {
		PayloadTypeRegistry.clientboundConfiguration().register(Told.TYPE, Told.CODEC);
		ServerConfigurationConnectionEvents.CONFIGURE.register((handler, server) -> {
			if (ServerConfigurationNetworking.canSend(handler, Told.TYPE)) {
				ServerConfigurationNetworking.send(handler, new Told(AshesConfig.get().write()));
			}
		});
	}
}
