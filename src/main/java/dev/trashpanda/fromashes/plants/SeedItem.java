package dev.trashpanda.fromashes.plants;

import dev.trashpanda.fromashes.growing.Stage;
import dev.trashpanda.fromashes.growing.YearlyPlant;
import net.minecraft.world.item.BlockItem;
import net.minecraft.world.item.context.BlockPlaceContext;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.FarmlandBlock;
import net.minecraft.world.level.block.state.BlockState;
import org.jspecify.annotations.Nullable;

/** Sows a plant that lives by the year. What comes up too late for this harvest waits for the next. */
public final class SeedItem extends BlockItem {
	public SeedItem(final Block plant, final Properties properties) {
		super(plant, properties);
	}

	@Override
	protected @Nullable BlockState getPlacementState(final BlockPlaceContext context) {
		BlockState plant = super.getPlacementState(context);
		boolean field = context.getLevel().getBlockState(context.getClickedPos().below()).getBlock() instanceof FarmlandBlock;
		return plant == null || !field ? null : plant.setValue(YearlyPlant.STAGE, Stage.PICKED);
	}
}
