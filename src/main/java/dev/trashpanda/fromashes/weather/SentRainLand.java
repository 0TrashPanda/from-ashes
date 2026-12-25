package dev.trashpanda.fromashes.weather;

import dev.trashpanda.fromashes.core.Ashes;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;

import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;

/** What a player's game was told about the land around. A tile is some hundred bytes and covers four thousand blocks. */
public final class SentRainLand implements RainLand {
	private final Map<Long, int[]> tiles = new ConcurrentHashMap<>();

	@Override
	public int cell(final int x, final int z) {
		int[] tile = this.tiles.get(ServerRainLand.key(Math.floorDiv(x, ServerRainLand.TILE), Math.floorDiv(z, ServerRainLand.TILE)));
		return tile == null ? UNKNOWN : tile[Math.floorMod(z, ServerRainLand.TILE) * ServerRainLand.TILE + Math.floorMod(x, ServerRainLand.TILE)];
	}

	void learn(final Tile tile) {
		if (tile.cells.length == ServerRainLand.TILE * ServerRainLand.TILE) {
			this.tiles.put(ServerRainLand.key(tile.x, tile.z), tile.cells);
		}
	}

	public record Tile(int x, int z, int[] cells) implements CustomPacketPayload {
		public static final Type<Tile> TYPE = new Type<>(Ashes.id("rain_land"));
		static final StreamCodec<RegistryFriendlyByteBuf, Tile> CODEC = StreamCodec.of((buffer, tile) -> {
			buffer.writeInt(tile.x);
			buffer.writeInt(tile.z);
			ByteBufCodecs.VAR_INT.encode(buffer, tile.cells.length);
			for (int cell : tile.cells) {
				buffer.writeMedium(cell);
			}
		}, buffer -> {
			int x = buffer.readInt();
			int z = buffer.readInt();
			int[] cells = new int[Math.min(ByteBufCodecs.VAR_INT.decode(buffer), ServerRainLand.TILE * ServerRainLand.TILE)];
			for (int i = 0; i < cells.length; i++) {
				cells[i] = buffer.readUnsignedMedium();
			}

			return new Tile(x, z, cells);
		});

		@Override
		public Type<Tile> type() {
			return TYPE;
		}
	}
}
