package dev.trashpanda.fromashes.thirst;

import com.mojang.serialization.MapCodec;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.ItemStackTemplate;
import net.minecraft.world.item.crafting.CampfireCookingRecipe;
import net.minecraft.world.item.crafting.Ingredient;
import net.minecraft.world.item.crafting.RecipeSerializer;
import net.minecraft.world.item.crafting.SingleRecipeInput;
import net.minecraft.world.level.Level;

/** Makes the water in a container safe over a campfire. The container stays what it is. */
public final class BoilingRecipe extends CampfireCookingRecipe {
	@SuppressWarnings({"unchecked", "rawtypes"})
	static final RecipeSerializer<CampfireCookingRecipe> SERIALIZER =
		new RecipeSerializer<>((MapCodec) cookingMapCodec(BoilingRecipe::new), (StreamCodec) cookingStreamCodec(BoilingRecipe::new));

	private BoilingRecipe(final CommonInfo common, final CookingBookInfo book, final Ingredient ingredient, final ItemStackTemplate result,
		final float experience, final int cookingTime) {
		super(common, book, ingredient, result, experience, cookingTime);
	}

	@Override
	public boolean matches(final SingleRecipeInput input, final Level level) {
		WaterQuality quality = input.item().get(Drinking.WATER);
		return quality != null && quality.improvesByBoiling() && super.matches(input, level);
	}

	@Override
	public ItemStack assemble(final SingleRecipeInput input) {
		ItemStack boiled = input.item().copyWithCount(1);
		boiled.set(Drinking.WATER, WaterQuality.CLEAN);
		return boiled;
	}

	@Override
	public RecipeSerializer<CampfireCookingRecipe> getSerializer() {
		return SERIALIZER;
	}
}
