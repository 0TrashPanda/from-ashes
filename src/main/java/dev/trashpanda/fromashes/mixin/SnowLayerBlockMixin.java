package dev.trashpanda.fromashes.mixin;

import dev.trashpanda.fromashes.climate.SnowAndIce;
import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.util.RandomSource;
import net.minecraft.world.level.block.SnowLayerBlock;
import net.minecraft.world.level.block.state.BlockState;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin(SnowLayerBlock.class)
public abstract class SnowLayerBlockMixin {
	@Inject(method = "randomTick", at = @At("HEAD"), cancellable = true)
	private void fromAshes$melt(final BlockState state, final ServerLevel level, final BlockPos pos, final RandomSource random, final CallbackInfo info) {
		if (SnowAndIce.melts(level, pos, random)) {
			int layers = state.getValue(SnowLayerBlock.LAYERS);
			if (layers > 1) {
				level.setBlockAndUpdate(pos, state.setValue(SnowLayerBlock.LAYERS, layers - 1));
			} else {
				level.removeBlock(pos, false);
			}

			info.cancel();
		}
	}
}
