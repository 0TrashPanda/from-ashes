package dev.trashpanda.fromashes.geology;

import com.mojang.serialization.MapCodec;
import dev.trashpanda.fromashes.core.AshesConfig;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.levelgen.material.MaterialRuleContext;
import net.minecraft.world.level.levelgen.material.rule.MaterialRule;
import net.minecraft.world.level.levelgen.material.rule.RuleEvaluator;
import org.jspecify.annotations.Nullable;

import java.util.Set;

/**
 * Runs another rule and swaps generic stone, and vanilla's ore veins, for real rock, and dirt for the soil that rock turns into. Because it wraps the original rule, biome
 * surfaces and other mods' changes to them keep working.
 *
 * <p>The change from soil to rock is never one line: the top of the rock is crumbly, with stones in the soil and soil in the hollows of the rock.
 *
 * <p>Slopes are too steep for soil, and granite has little of it, so there the rock comes to the surface.
 */
public record GeologyMaterialRule(MaterialRule base) implements MaterialRule {
	public static final MapCodec<GeologyMaterialRule> CODEC = MaterialRule.CODEC.fieldOf("base").xmap(GeologyMaterialRule::new, GeologyMaterialRule::base);

	private static final Set<Block> GENERIC_STONE = Set.of(
		Blocks.STONE, Blocks.DEEPSLATE, Blocks.GRANITE, Blocks.DIORITE, Blocks.ANDESITE, Blocks.TUFF, Blocks.SANDSTONE, Blocks.RED_SANDSTONE,
		Blocks.COPPER_ORE, Blocks.RAW_COPPER_BLOCK, Blocks.DEEPSLATE_IRON_ORE, Blocks.RAW_IRON_BLOCK
	);
	private static final Set<Block> SOIL = Set.of(Blocks.DIRT, Blocks.GRASS_BLOCK, Blocks.COARSE_DIRT, Blocks.PODZOL, Blocks.GRAVEL);
	/** What has something growing or lying on it. Coarse dirt and gravel are bare, and so is everything under water. */
	private static final Set<Block> OVERGROWN = Set.of(Blocks.GRASS_BLOCK, Blocks.PODZOL);
	private static final Set<Block> SAND = Set.of(Blocks.SAND, Blocks.RED_SAND);
	/** Blocks up or down over a distance of two. */
	private static final int STEEP = 3;
	/** How far below the soil the rock can be crumbly. */
	private static final int WEATHERED = 3;
	/** The higher, the fewer. */
	private static final float STONES_IN_SOIL = 0.45F;
	/** Higher than any block. */
	private static final int NONE = 1 << 20;

	@Override
	public MapCodec<GeologyMaterialRule> codec() {
		return CODEC;
	}

	@Override
	public RuleEvaluator compile(final MaterialRuleContext context) {
		return new Evaluator(context, this.base.compile(context), WorldGeology.of(context.getOrCreateRandomFactory(WorldGeology.randomId())));
	}

	/** One per chunk being built, so remembering the current column is safe. */
	private static final class Evaluator implements RuleEvaluator {
		private final MaterialRuleContext context;
		private final RuleEvaluator base;
		private final Geology geology;
		private final @Nullable Landforms landforms;
		private Geology.@Nullable Column column;
		private int columnX;
		private int columnZ;
		/** The lowest soil in this column so far, and the last block looked at. Columns are filled from the top down. */
		private int soilY;
		private int lastY;

		private Evaluator(final MaterialRuleContext context, final RuleEvaluator base, final Geology geology) {
			this.context = context;
			this.base = base;
			this.geology = geology;
			this.landforms = AshesConfig.get().rockShapesLand ? new Landforms(geology) : null;
		}

		@Override
		public @Nullable BlockState tryApply(final int x, final int y, final int z) {
			BlockState state = this.base.tryApply(x, y, z);
			if (state == null) {
				return null;
			}

			Geology.Column column = this.column(x, z);
			boolean goesOn = this.lastY == y + 1;
			this.lastY = y;
			if (GENERIC_STONE.contains(state.getBlock()) || this.isWornOff(state.getBlock(), x, y, z)) {
				return goesOn && this.soilY - y <= WEATHERED ? this.weathered(column, x, y, z, this.soilY - y) : GeologyBlocks.ground(column, y);
			}

			if (SOIL.contains(state.getBlock())) {
				boolean covered = goesOn && this.soilY == y + 1;
				this.soilY = y;
				if (covered && state.is(Blocks.DIRT) && this.geology.weathering(x, y, z) > STONES_IN_SOIL) {
					return GeologyBlocks.rock(RockVariety.crumbly(column.variety(y).rock())).defaultBlockState();
				}

				Mineral stain = column.stain(y);
				if (stain != null) {
					return (stain == Mineral.MALACHITE ? GeologyBlocks.COPPER_STAINED_SOIL : GeologyBlocks.IRON_STAINED_SOIL).defaultBlockState()
						.setValue(StainedSoilBlock.GRASSY, OVERGROWN.contains(state.getBlock()));
				}

				if (state.is(Blocks.DIRT)) {
					return GeologyBlocks.soil(column.variety(y).rock()).defaultBlockState();
				}
			}

			return state;
		}

		/** Rock this far below the soil: soil in its hollows, then loose pieces, then the rock itself. */
		private BlockState weathered(final Geology.Column column, final int x, final int y, final int z, final int depth) {
			float weathering = this.geology.weathering(x, y, z);
			RockVariety variety = column.variety(y);
			if (depth == 1 && weathering < -0.35F) {
				return GeologyBlocks.soil(variety.rock()).defaultBlockState();
			}

			// All of the first layer but some hard spots, a good part of the second, and little of the third.
			return weathering < 0.95F - 0.45F * depth ? GeologyBlocks.rock(RockVariety.crumbly(variety.rock())).defaultBlockState() : GeologyBlocks.rock(variety).defaultBlockState();
		}

		/** Whether there should be soil, but it did not stay. */
		private boolean isWornOff(final Block block, final int x, final int y, final int z) {
			if (this.landforms == null || y <= Landforms.LOW_LAND) {
				return false;
			}

			boolean soil = SOIL.contains(block);
			if (!soil && !SAND.contains(block)) {
				return false;
			}

			return Math.max(Math.abs(this.context.surfaceGradientX()), Math.abs(this.context.surfaceGradientZ())) >= STEEP
				|| soil && this.landforms.isBare(this.column(x, z), x, y, z);
		}

		private Geology.Column column(final int x, final int z) {
			if (this.column == null || this.columnX != x || this.columnZ != z) {
				this.soilY = NONE;
				this.lastY = NONE;
				this.column = this.geology.column(x, z);
				this.columnX = x;
				this.columnZ = z;
			}

			return this.column;
		}
	}
}
