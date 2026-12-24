package dev.trashpanda.fromashes.geology;

import net.minecraft.core.BlockPos;
import net.minecraft.util.RandomSource;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.storage.loot.LootParams;
import net.minecraft.world.level.storage.loot.parameters.LootContextParams;

import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

/**
 * Rock as it lies in the ground. It breaks into a few pieces, and each is either plain rock or one of the minerals in it: the
 * higher the concentration at that exact spot, the more pieces are mineral. Even rock that looks empty can hold a little.
 */
public class GroundRockBlock extends Block {
	private static final int PIECES = 3;

	private final Rock rock;

	public GroundRockBlock(final Properties properties, final Rock rock) {
		super(properties);
		this.rock = rock;
	}

	@Override
	protected List<ItemStack> getDrops(final BlockState state, final LootParams.Builder params) {
		RandomSource random = params.getLevel().getRandom();
		BlockPos pos = BlockPos.containing(params.getParameter(LootContextParams.ORIGIN));
		Geology.Column column = WorldGeology.of(params.getLevel()).column(pos.getX(), pos.getZ());
		Map<Item, Integer> pieces = new LinkedHashMap<>();
		for (int i = 0; i < PIECES; i++) {
			pieces.merge(this.piece(state, column, pos.getY(), random.nextFloat()), 1, Integer::sum);
		}

		return pieces.entrySet().stream().map(piece -> new ItemStack(piece.getKey(), piece.getValue())).toList();
	}

	private Item piece(final BlockState state, final Geology.Column column, final int y, final float roll) {
		float left = roll;
		for (Mineral mineral : Mineral.values()) {
			if (mineral.host() == this.rock) {
				left -= this.concentration(state, column, mineral, y);
				if (left < 0.0F) {
					return GeologyBlocks.chunk(mineral);
				}
			}
		}

		return GeologyBlocks.chunk(this.rock);
	}

	protected float concentration(final BlockState state, final Geology.Column column, final Mineral mineral, final int y) {
		return column.concentration(mineral, y);
	}
}
