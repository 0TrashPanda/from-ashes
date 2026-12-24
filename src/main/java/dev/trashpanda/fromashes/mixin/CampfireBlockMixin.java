package dev.trashpanda.fromashes.mixin;

import com.llamalad7.mixinextras.injector.ModifyReturnValue;
import net.minecraft.world.level.block.CampfireBlock;
import net.minecraft.world.level.block.state.BlockState;
import org.jspecify.annotations.Nullable;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;

/** Building a campfire does not light it. */
@Mixin(CampfireBlock.class)
public abstract class CampfireBlockMixin {
	@ModifyReturnValue(method = "getStateForPlacement", at = @At("RETURN"))
	private @Nullable BlockState fromAshes$unlit(final @Nullable BlockState state) {
		return state == null ? null : state.setValue(CampfireBlock.LIT, false);
	}
}
