package dev.trashpanda.fromashes.mixin;

import dev.trashpanda.fromashes.climate.Seasons;
import dev.trashpanda.fromashes.growing.Foliage;
import net.minecraft.core.BlockPos;
import net.minecraft.util.RandomSource;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.FallingParticlesLeavesBlock;
import net.minecraft.world.level.block.state.BlockState;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/** Many leaves fall in autumn, none from a bare tree. */
@Mixin(FallingParticlesLeavesBlock.class)
public abstract class FallingParticlesLeavesBlockMixin {
	@Shadow
	protected abstract void spawnFallingLeavesParticle(Level level, BlockPos pos, RandomSource random);

	@Inject(method = "makeFallingLeavesParticles", at = @At("HEAD"), cancellable = true)
	private void fromAshes$fall(final Level level, final BlockPos pos, final RandomSource random, final CallbackInfo info) {
		if (level.dimension() != Level.OVERWORLD || !level.getBlockState(pos).is(Foliage.SHEDS)) {
			return;
		}

		Foliage foliage = Foliage.at(Seasons.now(level), pos);
		if (foliage.bare()) {
			info.cancel();
		} else if (foliage.turned() > 0.5F && random.nextInt(25) == 0 && level.getBlockState(pos.below()).isAir()) {
			this.spawnFallingLeavesParticle(level, pos, random);
		}
	}
}
