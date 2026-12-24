package dev.trashpanda.fromashes.climate;

import com.mojang.serialization.MapCodec;
import dev.trashpanda.fromashes.core.AshesConfig;
import net.minecraft.util.Interval;
import net.minecraft.world.level.levelgen.densityfunction.DensityBuffer;
import net.minecraft.world.level.levelgen.densityfunction.DensityFunction;
import net.minecraft.world.level.levelgen.densityfunction.DensitySampler;
import net.minecraft.world.level.levelgen.densityfunction.DensityVolume;
import net.minecraft.world.level.levelgen.densityfunction.DfRewriteRule;
import net.minecraft.world.level.levelgen.densityfunction.SamplerContext;

/** Lets world generation place biomes by latitude: used in the overworld's temperature function. */
public final class LatitudeFunction implements DensityFunction {
	public static final LatitudeFunction INSTANCE = new LatitudeFunction();
	public static final MapCodec<LatitudeFunction> CODEC = MapCodec.unit(INSTANCE);

	private LatitudeFunction() {
	}

	@Override
	public DensitySampler compileSampler(final CompileContext context) {
		return new Sampler(AshesConfig.get().blocksFromHotToCold);
	}

	@Override
	public DensityFunction rewriteChildren(final DfRewriteRule rule) {
		return this;
	}

	@Override
	public Interval range() {
		return Interval.ofSymmetric(1.0F);
	}

	@Override
	public int domainAxes() {
		return AXIS_Z;
	}

	@Override
	public MapCodec<LatitudeFunction> codec() {
		return CODEC;
	}

	private record Sampler(int blocksFromHotToCold) implements DensitySampler {
		@Override
		public float sampleValue(final SamplerContext context, final int x, final int y, final int z) {
			return ClimateMath.latitude(z, this.blocksFromHotToCold);
		}

		@Override
		public void sampleVolume(final SamplerContext context, final DensityBuffer output, final DensityVolume volume) {
			DensitySampler.sampleVolumeNaive(context, output, volume, this);
		}
	}
}
