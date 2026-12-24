package dev.trashpanda.fromashes.mixin;

import dev.trashpanda.fromashes.core.AshesConfig;
import net.minecraft.core.BlockPos;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.CarvedPumpkinBlock;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/** Nobody knows yet how to wake a golem of snow, copper or iron. They come back once there is a story behind them. */
@Mixin(CarvedPumpkinBlock.class)
public abstract class CarvedPumpkinBlockMixin {
	@Inject(method = "trySpawnGolem", at = @At("HEAD"), cancellable = true)
	private void fromAshes$staysAPumpkin(final Level level, final BlockPos pos, final CallbackInfo info) {
		if (!AshesConfig.get().golems) {
			info.cancel();
		}
	}
}
