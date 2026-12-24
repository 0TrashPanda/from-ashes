package dev.trashpanda.fromashes.mixin;

import com.llamalad7.mixinextras.injector.ModifyExpressionValue;
import dev.trashpanda.fromashes.core.AshesConfig;
import dev.trashpanda.fromashes.geology.GeologyBlocks;
import dev.trashpanda.fromashes.geology.Rock;
import net.minecraft.core.BlockPos;
import net.minecraft.tags.FluidTags;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.LevelAccessor;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.LiquidBlock;
import net.minecraft.world.level.block.state.BlockState;
import org.jspecify.annotations.Nullable;
import org.objectweb.asm.Opcodes;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

/** Scooping fills the bucket without moving the source. Lava is too hot to scoop. */
@Mixin(LiquidBlock.class)
public class LiquidBlockMixin {
	/** Lava that cools is basalt. */
	@ModifyExpressionValue(method = "shouldSpreadLiquid", at = @At(value = "FIELD", target = "Lnet/minecraft/world/level/block/Blocks;COBBLESTONE:Lnet/minecraft/world/level/block/Block;", opcode = Opcodes.GETSTATIC))
	private Block fromAshes$basalt(final Block cobblestone) {
		return GeologyBlocks.rock(Rock.BASALT);
	}

	@Inject(method = "pickupBlock", at = @At("HEAD"), cancellable = true)
	private void fromAshes$scoop(final @Nullable LivingEntity user, final LevelAccessor level, final BlockPos pos, final BlockState state, final CallbackInfoReturnable<ItemStack> result) {
		if (AshesConfig.get().bucketsMoveSources || user != null && user.hasInfiniteMaterials()) {
			return;
		}

		boolean water = state.getFluidState().isSource() && state.getFluidState().is(FluidTags.WATER);
		result.setReturnValue(water ? new ItemStack(Items.WATER_BUCKET) : ItemStack.EMPTY);
	}
}
