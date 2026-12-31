package dev.trashpanda.fromashes.tools;

import dev.trashpanda.fromashes.core.CuttingTools;
import dev.trashpanda.fromashes.material.MaterialItem;
import net.minecraft.util.Mth;
import net.minecraft.world.item.ItemStack;

/** A sharp chip of stone. Its bar shows how much of the edge is left, for the one on top of the stack. */
public final class ShardItem extends MaterialItem {
	public ShardItem(final Properties properties) {
		super(properties);
	}

	@Override
	public boolean isBarVisible(final ItemStack shard) {
		return CuttingTools.blunted(shard) > 0.0F;
	}

	@Override
	public int getBarWidth(final ItemStack shard) {
		return Math.max(1, Math.round(MAX_BAR_WIDTH * (1.0F - CuttingTools.blunted(shard))));
	}

	/** From green to red, as for every tool. */
	@Override
	public int getBarColor(final ItemStack shard) {
		return Mth.hsvToRgb((1.0F - CuttingTools.blunted(shard)) / 3.0F, 1.0F, 1.0F);
	}
}
