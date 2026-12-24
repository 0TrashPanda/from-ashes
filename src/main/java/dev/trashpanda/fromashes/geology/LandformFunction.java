package dev.trashpanda.fromashes.geology;

import com.mojang.serialization.MapCodec;
import dev.trashpanda.fromashes.core.AshesConfig;
import net.minecraft.util.Interval;
import net.minecraft.world.level.levelgen.densityfunction.DensityBuffer;
import net.minecraft.world.level.levelgen.densityfunction.DensityFunction;
import net.minecraft.world.level.levelgen.densityfunction.DensitySampler;
import net.minecraft.world.level.levelgen.densityfunction.DensityVolume;
import net.minecraft.world.level.levelgen.densityfunction.DfRewriteRule;
import net.minecraft.world.level.levelgen.densityfunction.SamplerContext;
import net.minecraft.world.level.levelgen.densityfunction.generator.ConstantFunction;

/**
 * How much {@link Landforms} raises or lowers the land, for the overworld's offset function.
 *
 * @param land vanilla's offset: the height of the land, where 0 is y 128 and 1 is 128 blocks higher
 */
public record LandformFunction(DensityFunction land) implements DensityFunction {
	public static final MapCodec<LandformFunction> CODEC = DensityFunction.CODEC.fieldOf("land").xmap(LandformFunction::new, LandformFunction::land);
	private static final float BLOCKS = 128.0F;

	@Override
	public DensitySampler compileSampler(final CompileContext context) {
		if (!AshesConfig.get().rockShapesLand) {
			return new ConstantFunction(0.0F).compileSampler(context);
		}

		Geology geology = WorldGeology.of(context.createRandom(WorldGeology.randomId()).forkPositional());
		return new Sampler(this.land.compileSampler(context), new Landforms(geology));
	}

	@Override
	public DensityFunction rewriteChildren(final DfRewriteRule rule) {
		DensityFunction rewritten = rule.rewrite(this.land);
		return rewritten == this.land ? this : new LandformFunction(rewritten);
	}

	@Override
	public Interval range() {
		return Interval.ofSymmetric(Landforms.MOST / BLOCKS);
	}

	@Override
	public int domainAxes() {
		return this.land.domainAxes() | AXIS_X | AXIS_Z;
	}

	@Override
	public MapCodec<LandformFunction> codec() {
		return CODEC;
	}

	private record Sampler(DensitySampler land, Landforms landforms) implements DensitySampler {
		@Override
		public float sampleValue(final SamplerContext context, final int x, final int y, final int z) {
			return this.shift(x, z, this.land.sampleValue(context, x, y, z));
		}

		@Override
		public void sampleVolume(final SamplerContext context, final DensityBuffer output, final DensityVolume volume) {
			this.land.sampleVolume(context, output, volume);
			for (int x = 0; x < volume.sizeX(); x++) {
				for (int z = 0; z < volume.sizeZ(); z++) {
					for (int y = 0; y < volume.sizeY(); y++) {
						int index = volume.indexUnchecked(x, y, z);
						output.set(index, this.shift(volume.blockX(x), volume.blockZ(z), output.get(index)));
					}
				}
			}
		}

		private float shift(final int x, final int z, final float offset) {
			float height = BLOCKS + BLOCKS * offset;
			return (this.landforms.shape(x, z, height) - height) / BLOCKS;
		}
	}
}
