package dev.trashpanda.fromashes.mixin;

import dev.trashpanda.fromashes.core.AshesConfig;
import net.minecraft.core.BlockPos;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.item.BucketItem;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.LevelAccessor;
import net.minecraft.world.level.material.Fluid;
import net.minecraft.world.level.material.Fluids;
import net.minecraft.world.phys.BlockHitResult;
import org.jspecify.annotations.Nullable;
import org.spongepowered.asm.mixin.Final;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

/** Pouring empties the bucket, but a bucket of liquid is not a spring. */
@Mixin(BucketItem.class)
public abstract class BucketItemMixin {
	@Shadow
	@Final
	protected Fluid content;

	@Shadow
	protected abstract void playEmptySound(@Nullable LivingEntity user, LevelAccessor level, BlockPos pos);

	@Inject(method = "emptyContents", at = @At("HEAD"), cancellable = true)
	private void fromAshes$pour(final @Nullable LivingEntity user, final Level level, final BlockPos pos, final @Nullable BlockHitResult hit, final CallbackInfoReturnable<Boolean> result) {
		if (this.content == Fluids.EMPTY || AshesConfig.get().bucketsMoveSources || user != null && user.hasInfiniteMaterials()) {
			return;
		}

		this.playEmptySound(user, level, pos);
		result.setReturnValue(true);
	}
}
