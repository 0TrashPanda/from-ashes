package dev.trashpanda.fromashes.mixin;

import dev.trashpanda.fromashes.climate.SnowCover;
import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.server.level.ServerPlayerGameMode;
import net.minecraft.world.level.GameType;
import org.spongepowered.asm.mixin.Final;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

@Mixin(ServerPlayerGameMode.class)
public abstract class ServerPlayerGameModeMixin {
	@Shadow
	protected ServerLevel level;

	@Shadow
	@Final
	protected ServerPlayer player;

	@Shadow
	private GameType gameModeForPlayer;

	/** Digging in the snow around something takes the snow and not the thing. */
	@Inject(method = "destroyBlock", at = @At("HEAD"), cancellable = true)
	private void fromAshes$digSnow(final BlockPos pos, final CallbackInfoReturnable<Boolean> info) {
		if (SnowCover.aimsAtSnow(this.player, this.level, pos, this.level.getBlockState(pos)) && !this.player.blockActionRestricted(this.level, pos, this.gameModeForPlayer)) {
			SnowCover.dig(this.player, this.level, pos);
			info.setReturnValue(true);
		}
	}
}
