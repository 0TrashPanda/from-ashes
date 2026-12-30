package dev.trashpanda.fromashes.mixin;

import com.llamalad7.mixinextras.sugar.Local;
import dev.trashpanda.fromashes.climate.SnowCover;
import dev.trashpanda.fromashes.core.HandPicked;
import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.server.level.ServerPlayerGameMode;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.level.GameType;
import net.minecraft.world.phys.BlockHitResult;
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

	/** Honeycomb, bark and what else vanilla lets fall. */
	@Inject(method = "useItemOn", at = @At("RETURN"))
	private void fromAshes$comesToHand(final CallbackInfoReturnable<InteractionResult> info, @Local(argsOnly = true) final BlockHitResult hit) {
		HandPicked.used(this.level, hit.getBlockPos(), this.player, hit.getLocation());
	}
}
