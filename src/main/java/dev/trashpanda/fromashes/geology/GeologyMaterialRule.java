package dev.trashpanda.fromashes.geology;

import com.mojang.serialization.MapCodec;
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
 */
public record GeologyMaterialRule(MaterialRule base) implements MaterialRule {
	public static final MapCodec<GeologyMaterialRule> CODEC = MaterialRule.CODEC.fieldOf("base").xmap(GeologyMaterialRule::new, GeologyMaterialRule::base);

	private static final Set<Block> GENERIC_STONE = Set.of(
		Blocks.STONE, Blocks.DEEPSLATE, Blocks.GRANITE, Blocks.DIORITE, Blocks.ANDESITE, Blocks.TUFF, Blocks.SANDSTONE, Blocks.RED_SANDSTONE,
		Blocks.COPPER_ORE, Blocks.RAW_COPPER_BLOCK, Blocks.DEEPSLATE_IRON_ORE, Blocks.RAW_IRON_BLOCK
	);
	private static final Set<Block> SOIL = Set.of(Blocks.DIRT, Blocks.GRASS_BLOCK, Blocks.COARSE_DIRT, Blocks.PODZOL, Blocks.GRAVEL);

	@Override
	public MapCodec<GeologyMaterialRule> codec() {
		return CODEC;
	}

	@Override
	public RuleEvaluator compile(final MaterialRuleContext context) {
		return new Evaluator(this.base.compile(context), WorldGeology.of(context.getOrCreateRandomFactory(WorldGeology.randomId())));
	}

	/** One per chunk being built, so remembering the current column is safe. */
	private static final class Evaluator implements RuleEvaluator {
		private final RuleEvaluator base;
		private final Geology geology;
		private Geology.@Nullable Column column;
		private int columnX;
		private int columnZ;

		private Evaluator(final RuleEvaluator base, final Geology geology) {
			this.base = base;
			this.geology = geology;
		}

		@Override
		public @Nullable BlockState tryApply(final int x, final int y, final int z) {
			BlockState state = this.base.tryApply(x, y, z);
			if (state == null) {
				return null;
			}

			if (GENERIC_STONE.contains(state.getBlock())) {
				return GeologyBlocks.ground(this.column(x, z), y);
			}

			if (SOIL.contains(state.getBlock())) {
				Mineral stain = this.column(x, z).stain(y);
				if (stain != null) {
					return (stain == Mineral.MALACHITE ? GeologyBlocks.COPPER_STAINED_SOIL : GeologyBlocks.IRON_STAINED_SOIL).defaultBlockState();
				}

				if (state.is(Blocks.DIRT)) {
					return GeologyBlocks.soil(this.column(x, z).rock(y)).defaultBlockState();
				}
			}

			return state;
		}

		private Geology.Column column(final int x, final int z) {
			if (this.column == null || this.columnX != x || this.columnZ != z) {
				this.column = this.geology.column(x, z);
				this.columnX = x;
				this.columnZ = z;
			}

			return this.column;
		}
	}
}
