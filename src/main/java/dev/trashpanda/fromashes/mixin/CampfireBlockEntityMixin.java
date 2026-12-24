package dev.trashpanda.fromashes.mixin;

import dev.trashpanda.fromashes.fire.Campfires;
import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.item.crafting.CampfireCookingRecipe;
import net.minecraft.world.item.crafting.RecipeManager;
import net.minecraft.world.item.crafting.SingleRecipeInput;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.entity.CampfireBlockEntity;
import net.minecraft.world.level.block.state.BlockState;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/** Campfires use up their fuel, and their embers cool. */
@Mixin(CampfireBlockEntity.class)
public abstract class CampfireBlockEntityMixin {
	@Inject(method = "cookTick", at = @At("HEAD"), cancellable = true)
	private static void fromAshes$burn(final ServerLevel level, final BlockPos pos, final BlockState state, final CampfireBlockEntity entity,
		final RecipeManager.CachedCheck<SingleRecipeInput, CampfireCookingRecipe> recipes, final CallbackInfo info) {
		if (!Campfires.tick(level, pos, state, entity)) {
			info.cancel();
		}
	}

	@Inject(method = "cooldownTick", at = @At("HEAD"))
	private static void fromAshes$coolDown(final Level level, final BlockPos pos, final BlockState state, final CampfireBlockEntity entity, final CallbackInfo info) {
		if (level instanceof ServerLevel server) {
			Campfires.tick(server, pos, state, entity);
		}
	}
}
