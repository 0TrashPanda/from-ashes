package dev.trashpanda.fromashes.cooking;

import dev.trashpanda.fromashes.food.Diet;
import net.minecraft.core.component.DataComponents;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.util.StringRepresentable;
import net.minecraft.world.food.FoodProperties;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.crafting.RecipeType;
import net.minecraft.world.item.crafting.SingleRecipeInput;

import java.util.Arrays;
import java.util.List;
import java.util.Locale;

/** What a stew is called and looks like. The rest follows from what went into it. */
public enum Stew implements StringRepresentable {
	MEAT,
	VEGETABLE,
	HEARTY;

	private static final int PLAIN_INGREDIENT = 2;

	/** One bowl of everything in the pot. */
	static ItemStack cook(final ServerLevel level, final List<ItemStack> ingredients, final int bowls) {
		List<Diet.Group> groups = Arrays.stream(Diet.Group.values())
			.filter(group -> ingredients.stream().anyMatch(ingredient -> Diet.groupsOf(ingredient).contains(group))).toList();
		int nutrition = StewMath.nutrition(ingredients.stream().map(ingredient -> value(level, ingredient)).toList(), bowls);
		ItemStack stew = new ItemStack(Cooking.STEW);
		stew.set(DataComponents.FOOD, new FoodProperties(nutrition, 1.2F * nutrition, false));
		stew.set(Diet.GROUPS, groups);
		stew.set(Cooking.KIND, !groups.contains(Diet.Group.MEAT) ? VEGETABLE : groups.size() == 1 ? MEAT : HEARTY);
		return stew;
	}

	static boolean isIngredient(final ItemStack stack) {
		return stack.is(Cooking.INGREDIENTS)
			|| stack.has(DataComponents.FOOD) && !stack.is(Cooking.NOT_IN_STEW) && !stack.has(DataComponents.USE_REMAINDER);
	}

	/** Raw meat counts as cooked, because it will be. */
	private static int value(final ServerLevel level, final ItemStack ingredient) {
		SingleRecipeInput input = new SingleRecipeInput(ingredient);
		ItemStack cooked = level.recipeAccess().getRecipeFor(RecipeType.CAMPFIRE_COOKING, input, level).map(recipe -> recipe.value().assemble(input)).orElse(ingredient);
		FoodProperties food = cooked.get(DataComponents.FOOD);
		return food == null ? PLAIN_INGREDIENT : food.nutrition();
	}

	@Override
	public String getSerializedName() {
		return this.name().toLowerCase(Locale.ROOT);
	}
}
