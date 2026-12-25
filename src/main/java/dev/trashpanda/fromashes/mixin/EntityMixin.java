package dev.trashpanda.fromashes.mixin;

import dev.trashpanda.fromashes.climate.SnowCover;
import net.minecraft.core.BlockPos;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.BlockState;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin(Entity.class)
public abstract class EntityMixin {
	@Shadow
	public abstract Level level();

	@Shadow
	protected abstract void playStepSound(BlockPos pos, BlockState state);

	/** Steps crunch in the snow around the grass too. */
	@Inject(method = "walkingStepSound", at = @At("HEAD"), cancellable = true)
	private void fromAshes$crunch(final BlockPos pos, final BlockState state, final CallbackInfo info) {
		BlockPos above = pos.above();
		if (SnowCover.around(this.level(), pos, state) > 0 || SnowCover.around(this.level(), above, this.level().getBlockState(above)) > 0) {
			this.playStepSound(pos, Blocks.SNOW.defaultBlockState());
			info.cancel();
		}
	}
}
