package dev.trashpanda.fromashes.far;

import com.seibel.distanthorizons.api.DhApi;
import com.seibel.distanthorizons.api.interfaces.block.IDhApiBiomeWrapper;
import com.seibel.distanthorizons.api.interfaces.block.IDhApiBlockStateWrapper;
import com.seibel.distanthorizons.api.interfaces.world.IDhApiLevelWrapper;
import com.seibel.distanthorizons.api.objects.data.DhApiTerrainDataPoint;
import dev.trashpanda.fromashes.land.Land;
import dev.trashpanda.fromashes.land.LandGeneration;
import dev.trashpanda.fromashes.land.RiverMap;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.levelgen.NoiseBasedChunkGenerator;
import org.jspecify.annotations.Nullable;

import java.util.ArrayList;
import java.util.List;

/**
 * Before Distant Horizons makes the far chunks it sketches the whole land from its heights, and there it only knows water at the height of the sea.
 * This fills the rivers in, or they would be dry valleys until their chunks are made. Runs on many threads at once.
 */
public final class FarRivers {
	/** From so far away a stream is as wide as a column, although it does not fill it. */
	private static final double SEEN = 0.35;

	private final Land land;
	private final int lowest;
	private final IDhApiBlockStateWrapper water;

	private FarRivers(final Land land, final IDhApiLevelWrapper level) {
		this.land = land;
		this.lowest = level.getMinHeight();
		this.water = DhApi.Delayed.wrapperFactory.getBlockStateWrapper(new Object[]{Blocks.WATER.defaultBlockState()}, level);
	}

	/** Null for a level without our rivers. */
	public static @Nullable FarRivers of(final IDhApiLevelWrapper wrapper) {
		return wrapper.getWrappedMcObject() instanceof ServerLevel level && level.getChunkSource().getGenerator() instanceof NoiseBasedChunkGenerator noise
			&& noise.generatorSettings().is(LandGeneration.SETTINGS) ? new FarRivers(LandGeneration.of(level.getChunkSource().randomState()), wrapper) : null;
	}

	/** @param column what is there from the bottom to the top, with heights that count from the bottom of the world
	 * @param wide   how many blocks one column stands for */
	public List<DhApiTerrainDataPoint> fill(final List<DhApiTerrainDataPoint> column, final int x, final int z, final int wide) {
		RiverMap.Water river = this.land.water(x + wide / 2, z + wide / 2);
		if (river == null || river.edge >= SEEN * (wide - 1) && river.depth <= 0 || column.isEmpty()) {
			return column;
		}

		int top = river.level + 1 - this.lowest;
		int bed = top - Math.max(1, river.depth);
		DhApiTerrainDataPoint ground = column.getFirst();
		IDhApiBiomeWrapper biome = ground.biomeWrapper;
		int sky = column.getLast().topYBlockPos;
		boolean outAtSea = river.level <= RiverMap.SEA_TOP && ground.topYBlockPos <= bed;
		if (outAtSea || bed <= 0 || sky <= top) {
			return column;
		}

		// No tree stands in a river, so what was on the ground here is gone.
		List<DhApiTerrainDataPoint> filled = new ArrayList<>(3);
		filled.add(DhApiTerrainDataPoint.create(ground.detailLevel, 0, Math.max(0, 15 - (top - bed)), 0, bed, ground.blockStateWrapper, biome));
		filled.add(DhApiTerrainDataPoint.create(ground.detailLevel, 0, 15, bed, top, this.water, biome));
		filled.add(DhApiTerrainDataPoint.create(ground.detailLevel, 0, 15, top, sky, DhApi.Delayed.wrapperFactory.getAirBlockStateWrapper(), biome));
		return filled;
	}
}
