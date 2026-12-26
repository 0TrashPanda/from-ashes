package dev.trashpanda.fromashes.plants;

import net.minecraft.world.level.ItemLike;
import net.minecraft.world.level.block.CropBlock;

/** A crop whose harvest is also its seed. */
public final class FieldCropBlock extends CropBlock {
	public FieldCropBlock(final Properties properties) {
		super(properties);
	}

	@Override
	protected ItemLike getBaseSeedId() {
		return this;
	}
}
