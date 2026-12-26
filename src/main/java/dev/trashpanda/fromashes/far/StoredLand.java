package dev.trashpanda.fromashes.far;

import com.seibel.distanthorizons.api.DhApi;
import com.seibel.distanthorizons.api.interfaces.block.IDhApiBlockStateWrapper;
import com.seibel.distanthorizons.api.interfaces.world.IDhApiLevelWrapper;
import com.seibel.distanthorizons.api.methods.events.abstractEvents.DhApiChunkProcessingEvent;
import com.seibel.distanthorizons.api.methods.events.sharedParameterObjects.DhApiEventParam;
import dev.trashpanda.fromashes.climate.SnowAndIce;
import dev.trashpanda.fromashes.core.Ashes;
import net.minecraft.core.Holder;
import net.minecraft.tags.TagKey;
import net.minecraft.world.level.biome.Biome;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.SnowLayerBlock;
import net.minecraft.world.level.block.SnowyBlock;
import net.minecraft.world.level.block.state.BlockState;

import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;

/**
 * Keeps out of the stored far land what only belongs to one season, so the same data is good all year. The client paints it back by the date.
 * Runs on many threads at once, on servers too.
 */
final class StoredLand extends DhApiChunkProcessingEvent {
	/** Smaller than a block, but far land has only whole ones. */
	private static final TagKey<Block> TOO_SMALL = Ashes.blockTag("left_out_of_far_land");
	/** Deeper snow was piled up by someone. */
	private static final int THIN = 3;

	private final Map<BlockState, IDhApiBlockStateWrapper> wrappers = new ConcurrentHashMap<>();

	private StoredLand() {
	}

	static void register() {
		DhApi.events.bind(DhApiChunkProcessingEvent.class, new StoredLand());
	}

	@Override
	public void blockOrBiomeChangedDuringChunkProcessing(final DhApiEventParam<EventParam> event) {
		EventParam place = event.value;
		if (place.getBlockOverride() == null && place.currentBlock.getWrappedMcObject() instanceof BlockState state) {
			BlockState stored = allYear(state, place);
			if (stored != state) {
				place.setBlockOverride(this.wrapper(stored, place.levelWrapper));
			}
		}
	}

	private static BlockState allYear(final BlockState state, final EventParam place) {
		if (state.is(Blocks.SNOW)) {
			return state.getValue(SnowLayerBlock.LAYERS) <= THIN ? Blocks.AIR.defaultBlockState() : state;
		}

		if (state.is(Blocks.ICE)) {
			return place.currentBiome.getWrappedMcObject() instanceof Holder<?> biome && biome.value() instanceof Biome && SnowAndIce.isBuiltOfIce(biome) ? state : Blocks.WATER.defaultBlockState();
		}

		if (state.is(TOO_SMALL)) {
			return Blocks.AIR.defaultBlockState();
		}

		return state.getValueOrElse(SnowyBlock.SNOWY, false) ? state.setValue(SnowyBlock.SNOWY, false) : state;
	}

	private IDhApiBlockStateWrapper wrapper(final BlockState state, final IDhApiLevelWrapper level) {
		return state.isAir() ? DhApi.Delayed.wrapperFactory.getAirBlockStateWrapper()
			: this.wrappers.computeIfAbsent(state, key -> DhApi.Delayed.wrapperFactory.getBlockStateWrapper(new Object[]{key}, level));
	}
}
