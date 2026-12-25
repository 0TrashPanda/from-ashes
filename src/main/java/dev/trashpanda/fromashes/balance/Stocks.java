package dev.trashpanda.fromashes.balance;

import com.mojang.serialization.Codec;
import com.mojang.serialization.codecs.RecordCodecBuilder;
import dev.trashpanda.fromashes.core.Ashes;
import net.minecraft.core.BlockPos;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.util.datafix.DataFixTypes;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.level.ChunkPos;
import net.minecraft.world.level.saveddata.SavedData;
import net.minecraft.world.level.saveddata.SavedDataType;

import java.util.HashMap;
import java.util.List;
import java.util.Map;

/** How many animals of each kind live in every area, compared with what nature has there. Areas where all is normal are not kept. */
final class Stocks extends SavedData {
	/** Blocks along one side of an area, as a power of two: 128. */
	static final int SIZE = 7;
	/** Less than this from normal is normal. */
	private static final double NORMAL = 0.02;

	private record Kept(long area, long time, Map<EntityType<?>, Double> stock) {
		private static final Codec<Kept> CODEC = RecordCodecBuilder.create(all -> all.group(
			Codec.LONG.fieldOf("area").forGetter(Kept::area),
			Codec.LONG.fieldOf("time").forGetter(Kept::time),
			Codec.unboundedMap(BuiltInRegistries.ENTITY_TYPE.byNameCodec(), Codec.DOUBLE).fieldOf("stock").forGetter(Kept::stock)
		).apply(all, Kept::new));
	}

	private static final Codec<Stocks> CODEC = Kept.CODEC.listOf().xmap(Stocks::new, stocks -> List.copyOf(stocks.areas.values()));
	private static final SavedDataType<Stocks> TYPE = new SavedDataType<>(Ashes.id("animal_stocks"), () -> new Stocks(List.of()), CODEC, DataFixTypes.LEVEL);

	private final Map<Long, Kept> areas = new HashMap<>();

	private Stocks(final List<Kept> kept) {
		kept.forEach(area -> this.areas.put(area.area, area));
	}

	static Stocks of(final ServerLevel level) {
		return level.getDataStorage().computeIfAbsent(TYPE);
	}

	static long area(final BlockPos pos) {
		return ChunkPos.pack(pos.getX() >> SIZE, pos.getZ() >> SIZE);
	}

	static long next(final long area, final int x, final int z) {
		return ChunkPos.pack(ChunkPos.getX(area) + x, ChunkPos.getZ(area) + z);
	}

	/** As it was when somebody last looked. */
	double last(final long area, final EntityType<?> kind) {
		Kept kept = this.areas.get(area);
		return kept == null ? 1.0 : kept.stock.getOrDefault(kind, 1.0);
	}

	private double around(final long area, final EntityType<?> kind) {
		double sum = 0.0;
		for (int x = -1; x <= 1; x++) {
			for (int z = -1; z <= 1; z++) {
				sum += x == 0 && z == 0 ? 0.0 : this.last(next(area, x, z), kind);
			}
		}

		return sum / 8.0;
	}

	/** Works out what happened there since the last look. */
	Map<EntityType<?>, Double> now(final ServerLevel level, final long area) {
		long time = level.getOverworldClockTime();
		Kept kept = this.areas.get(area);
		Map<EntityType<?>, Double> before = kept == null ? Map.of() : kept.stock;
		Map<EntityType<?>, Double> now = FoodWeb.after(before, Nature.of(level, area).kinds().keySet(), Nature::eats, kind -> this.around(area, kind),
			kept == null ? 0.0 : Math.max(0.0, (time - kept.time) / 24_000.0));
		this.keep(area, time, now);
		return now;
	}

	private void keep(final long area, final long time, final Map<EntityType<?>, Double> stock) {
		Map<EntityType<?>, Double> unusual = new HashMap<>(stock);
		unusual.values().removeIf(each -> Math.abs(each - 1.0) < NORMAL);
		if (!unusual.isEmpty()) {
			this.areas.put(area, new Kept(area, time, unusual));
			this.setDirty();
		} else if (this.areas.remove(area) != null) {
			this.setDirty();
		}
	}

	/** One more or less, as a part of what lives there. */
	void change(final ServerLevel level, final long area, final EntityType<?> kind, final double by) {
		Map<EntityType<?>, Double> now = new HashMap<>(this.now(level, area));
		if (now.containsKey(kind)) {
			now.put(kind, FoodWeb.clamp(now.get(kind) + by));
			this.keep(area, level.getOverworldClockTime(), now);
		}
	}

	/** Lets time pass there, for tests. */
	void age(final long area, final double days) {
		Kept kept = this.areas.get(area);
		if (kept != null) {
			this.areas.put(area, new Kept(area, kept.time - (long) (days * 24_000), kept.stock));
		}
	}
}
