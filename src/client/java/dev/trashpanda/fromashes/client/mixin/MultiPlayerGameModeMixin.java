package dev.trashpanda.fromashes.client.mixin;

import dev.trashpanda.fromashes.climate.SnowCover;
import net.minecraft.client.Minecraft;
import net.minecraft.client.multiplayer.MultiPlayerGameMode;
import net.minecraft.core.BlockPos;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import org.spongepowered.asm.mixin.Final;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

@Mixin(MultiPlayerGameMode.class)
public abstract class MultiPlayerGameModeMixin {
	@Shadow
	@Final
	private Minecraft minecraft;

	/** The plant stays. The server takes the snow away from around it. */
	@Inject(method = "destroyBlock", at = @At("HEAD"), cancellable = true)
	private void fromAshes$digSnow(final BlockPos pos, final CallbackInfoReturnable<Boolean> info) {
		if (SnowCover.aimsAtSnow(this.minecraft.player, this.minecraft.level, pos, this.minecraft.level.getBlockState(pos))) {
			this.minecraft.level.levelEvent(this.minecraft.player, 2001, pos, Block.getId(Blocks.SNOW.defaultBlockState()));
			info.setReturnValue(true);
		}
	}
}
