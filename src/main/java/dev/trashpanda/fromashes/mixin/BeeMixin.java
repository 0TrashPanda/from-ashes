package dev.trashpanda.fromashes.mixin;

import com.llamalad7.mixinextras.injector.ModifyReturnValue;
import dev.trashpanda.fromashes.growing.Flowers;
import net.minecraft.world.entity.animal.bee.Bee;
import net.minecraft.world.level.block.state.BlockState;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;

/** A plant with its own year only draws bees while it is in flower. */
@Mixin(Bee.class)
public abstract class BeeMixin {
	@ModifyReturnValue(method = "attractsBees", at = @At("RETURN"))
	private static boolean fromAshes$inFlower(final boolean attracts, final BlockState state) {
		return attracts && Flowers.isOpen(state);
	}
}
