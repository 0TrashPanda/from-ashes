package dev.trashpanda.fromashes.cooking;

import dev.trashpanda.fromashes.thirst.Drinking;
import net.minecraft.core.NonNullList;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.crafting.CraftingBookCategory;
import net.minecraft.world.item.crafting.CraftingInput;
import net.minecraft.world.item.crafting.CraftingRecipe;
import net.minecraft.world.item.crafting.PlacementInfo;
import net.minecraft.world.item.crafting.RecipeSerializer;
import net.minecraft.world.item.crafting.ShapelessRecipe;
import net.minecraft.world.item.crafting.display.RecipeDisplay;
import net.minecraft.world.level.Level;

import java.util.List;

/** Shapeless, with water out of a bowl. The bowl is left over, which an ordinary recipe cannot do because needle tea stays in it. */
public record MixingRecipe(ShapelessRecipe plain) implements CraftingRecipe {
	static final RecipeSerializer<MixingRecipe> SERIALIZER = new RecipeSerializer<>(
		ShapelessRecipe.MAP_CODEC.xmap(MixingRecipe::new, MixingRecipe::plain), ShapelessRecipe.STREAM_CODEC.map(MixingRecipe::new, MixingRecipe::plain));

	@Override
	public boolean matches(final CraftingInput input, final Level level) {
		return this.plain.matches(input, level);
	}

	@Override
	public ItemStack assemble(final CraftingInput input) {
		return this.plain.assemble(input);
	}

	@Override
	public NonNullList<ItemStack> getRemainingItems(final CraftingInput input) {
		NonNullList<ItemStack> left = CraftingRecipe.defaultCraftingReminder(input);
		for (int slot = 0; slot < input.size(); slot++) {
			if (input.getItem(slot).is(Drinking.WATER_BOWL)) {
				left.set(slot, new ItemStack(Items.BOWL));
			}
		}

		return left;
	}

	@Override
	public boolean showNotification() {
		return this.plain.showNotification();
	}

	@Override
	public String group() {
		return this.plain.group();
	}

	@Override
	public CraftingBookCategory category() {
		return this.plain.category();
	}

	@Override
	public PlacementInfo placementInfo() {
		return this.plain.placementInfo();
	}

	@Override
	public List<RecipeDisplay> display() {
		return this.plain.display();
	}

	@Override
	public RecipeSerializer<MixingRecipe> getSerializer() {
		return SERIALIZER;
	}
}
