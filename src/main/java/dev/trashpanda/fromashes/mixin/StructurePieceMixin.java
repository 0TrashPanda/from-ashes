package dev.trashpanda.fromashes.mixin;

import dev.trashpanda.fromashes.ruins.Ruins;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.levelgen.structure.StructurePiece;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.ModifyVariable;

@Mixin(StructurePiece.class)
public abstract class StructurePieceMixin {
	@ModifyVariable(method = "placeBlock", at = @At("HEAD"), argsOnly = true)
	private BlockState fromAshes$age(final BlockState state) {
		return Ruins.aged(state);
	}
}
