package dev.trashpanda.fromashes.land;

import com.mojang.serialization.Codec;
import com.mojang.serialization.MapCodec;
import dev.trashpanda.fromashes.core.Ashes;
import net.minecraft.resources.Identifier;
import net.minecraft.util.Interval;
import net.minecraft.util.StringRepresentable;
import net.minecraft.world.level.levelgen.densityfunction.DensityBuffer;
import net.minecraft.world.level.levelgen.densityfunction.DensityFunction;
import net.minecraft.world.level.levelgen.densityfunction.DensitySampler;
import net.minecraft.world.level.levelgen.densityfunction.DensityVolume;
import net.minecraft.world.level.levelgen.densityfunction.DfRewriteRule;
import net.minecraft.world.level.levelgen.densityfunction.SamplerContext;

/** Gives world generation one number about the {@link Land}. All of them describe the same land, so biomes fit the mountains they are on. */
public record LandFunction(Field field) implements DensityFunction {
	public static final MapCodec<LandFunction> CODEC = Field.CODEC.fieldOf("field").xmap(LandFunction::new, LandFunction::field);
	static final Identifier RANDOM = Ashes.id("land");

	@Override
	public DensitySampler compileSampler(final CompileContext context) {
		return new Sampler(LandGeneration.land(context.createRandom(RANDOM).forkPositional()), this.field);
	}

	@Override
	public DensityFunction rewriteChildren(final DfRewriteRule rule) {
		return this;
	}

	@Override
	public Interval range() {
		return Interval.of(this.field.least, this.field.most);
	}

	@Override
	public int domainAxes() {
		return AXIS_X | AXIS_Z;
	}

	@Override
	public MapCodec<LandFunction> codec() {
		return CODEC;
	}

	private record Sampler(NearbyLand land, Field field) implements DensitySampler {
		@Override
		public float sampleValue(final SamplerContext context, final int x, final int y, final int z) {
			return (float) Math.clamp(this.field.from(this.land.at(x, z)), this.field.least, this.field.most);
		}

		@Override
		public void sampleVolume(final SamplerContext context, final DensityBuffer output, final DensityVolume volume) {
			DensitySampler.sampleVolumeNaive(context, output, volume, this);
		}
	}

	public enum Field implements StringRepresentable {
		/** The height of the land, where 0 is y 128 and 1 is 128 blocks higher. */
		OFFSET("offset", -2.0F, 3.0F) {
			@Override
			double from(final Land.Place place) {
				return (place.height - 128.0) / 128.0;
			}
		},
		/** How much of the small shapes in the ground is flattened out. Young crests keep some overhangs, river banks fit the water. */
		FACTOR("factor", 1.0F, 16.0F) {
			@Override
			double from(final Land.Place place) {
				double river = place.water == null ? 0.0 : 1.0 - Land.ramp(place.water.edge, 4.0, 40.0);
				return 8.0 - 4.0 * place.uplift * place.young * place.crest * (1.0 - river) + 8.0 * river;
			}
		},
		/** How much of the steps and plateaus of the rock below shows. On the crests of great ranges ice and frost have the last word. */
		STEPS("steps", 0.0F, 1.0F) {
			@Override
			double from(final Land.Place place) {
				double river = place.water == null ? 1.0 : Land.ramp(place.water.edge, 8.0, 90.0);
				return river * (1.0 - 0.75 * Land.ramp(place.height, 150.0, 300.0));
			}
		},
		/** 1 where the ground must have no caverns that open beside the water, -1 where the river does not matter. */
		RIVER_GROUND("river_ground", -1.0F, 1.0F) {
			@Override
			double from(final Land.Place place) {
				return place.water == null ? -1.0 : 1.0 - 2.0 * Land.ramp(place.water.edge, 16.0, 64.0);
			}
		},
		CONTINENTS("continents", -1.2F, 1.0F) {
			@Override
			double from(final Land.Place place) {
				return LandClimate.continents(place);
			}
		},
		EROSION("erosion", -1.0F, 1.0F) {
			@Override
			double from(final Land.Place place) {
				return LandClimate.erosion(place);
			}
		},
		RIDGES("ridges", -1.0F, 1.0F) {
			@Override
			double from(final Land.Place place) {
				return LandClimate.ridges(place);
			}
		},
		/** How much colder than at the sea it is up there, in the units of the temperature function. */
		COOLING("cooling", 0.0F, 2.0F) {
			@Override
			double from(final Land.Place place) {
				return LandClimate.cooling(place);
			}
		};

		static final Codec<Field> CODEC = StringRepresentable.fromEnum(Field::values);

		private final String name;
		private final float least;
		private final float most;

		Field(final String name, final float least, final float most) {
			this.name = name;
			this.least = least;
			this.most = most;
		}

		abstract double from(Land.Place place);

		@Override
		public String getSerializedName() {
			return this.name;
		}
	}
}
