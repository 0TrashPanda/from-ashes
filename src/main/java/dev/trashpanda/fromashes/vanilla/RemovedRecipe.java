package dev.trashpanda.fromashes.vanilla;

import com.mojang.serialization.MapCodec;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.crafting.CraftingInput;
import net.minecraft.world.item.crafting.CustomRecipe;
import net.minecraft.world.item.crafting.RecipeSerializer;
import net.minecraft.world.level.Level;

/** Takes the place of a recipe that should not exist. Advancements refer to vanilla recipes, so deleting one breaks loading. */
public final class RemovedRecipe extends CustomRecipe {
	public static final RecipeSerializer<RemovedRecipe> SERIALIZER = new RecipeSerializer<>(
		// A new one every time: a registry refuses the same object twice.
		MapCodec.unit(RemovedRecipe::new),
		StreamCodec.of((buffer, recipe) -> { }, buffer -> new RemovedRecipe())
	);

	private RemovedRecipe() {
	}

	@Override
	public boolean matches(final CraftingInput input, final Level level) {
		return false;
	}

	@Override
	public ItemStack assemble(final CraftingInput input) {
		return ItemStack.EMPTY;
	}

	@Override
	public RecipeSerializer<RemovedRecipe> getSerializer() {
		return SERIALIZER;
	}
}
