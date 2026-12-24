package dev.trashpanda.fromashes.mixin;

import com.llamalad7.mixinextras.injector.ModifyExpressionValue;
import dev.trashpanda.fromashes.geology.GeologyBlocks;
import dev.trashpanda.fromashes.geology.Rock;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.material.LavaFluid;
import org.objectweb.asm.Opcodes;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;

@Mixin(LavaFluid.class)
public abstract class LavaFluidMixin {
	/** Lava that cools is basalt. */
	@ModifyExpressionValue(method = "spreadTo", at = @At(value = "FIELD", target = "Lnet/minecraft/world/level/block/Blocks;STONE:Lnet/minecraft/world/level/block/Block;", opcode = Opcodes.GETSTATIC))
	private Block fromAshes$basalt(final Block stone) {
		return GeologyBlocks.rock(Rock.BASALT);
	}
}
