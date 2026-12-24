package dev.trashpanda.fromashes.flax;

import net.minecraft.world.level.ItemLike;
import net.minecraft.world.level.block.CropBlock;

/** Blooms blue just before it is ripe. */
public final class FlaxBlock extends CropBlock {
	public FlaxBlock(final Properties properties) {
		super(properties);
	}

	@Override
	protected ItemLike getBaseSeedId() {
		return Flax.SEEDS;
	}
}
