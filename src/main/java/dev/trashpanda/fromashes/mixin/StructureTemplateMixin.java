package dev.trashpanda.fromashes.mixin;

import com.llamalad7.mixinextras.injector.ModifyExpressionValue;
import com.llamalad7.mixinextras.sugar.Local;
import dev.trashpanda.fromashes.ruins.Ruins;
import net.minecraft.server.level.WorldGenRegion;
import net.minecraft.world.level.ServerLevelAccessor;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.levelgen.structure.templatesystem.StructureTemplate;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;

@Mixin(StructureTemplate.class)
public abstract class StructureTemplateMixin {
	/** Only in new terrain: a structure block still places exactly what was saved. */
	@ModifyExpressionValue(method = "placeInWorld", at = @At(value = "INVOKE",
		target = "Lnet/minecraft/world/level/block/state/BlockState;rotate(Lnet/minecraft/world/level/block/Rotation;)Lnet/minecraft/world/level/block/state/BlockState;"))
	private BlockState fromAshes$age(final BlockState state, @Local(argsOnly = true) final ServerLevelAccessor level) {
		return level instanceof WorldGenRegion ? Ruins.aged(state) : state;
	}
}
