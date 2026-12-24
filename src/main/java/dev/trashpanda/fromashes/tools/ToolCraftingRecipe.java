package dev.trashpanda.fromashes.tools;

import com.mojang.serialization.Codec;
import com.mojang.serialization.codecs.RecordCodecBuilder;
import net.minecraft.core.NonNullList;
import net.minecraft.core.component.DataComponents;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.ItemStackTemplate;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.crafting.CraftingBookCategory;
import net.minecraft.world.item.crafting.CraftingInput;
import net.minecraft.world.item.crafting.CustomRecipe;
import net.minecraft.world.item.crafting.Ingredient;
import net.minecraft.world.item.crafting.PlacementInfo;
import net.minecraft.world.item.crafting.RecipeSerializer;
import net.minecraft.world.item.crafting.display.RecipeDisplay;
import net.minecraft.world.item.crafting.display.ShapelessCraftingRecipeDisplay;
import net.minecraft.world.item.crafting.display.SlotDisplay;
import net.minecraft.world.level.Level;
import org.jspecify.annotations.Nullable;

import java.util.ArrayList;
import java.util.List;

/** Shapeless, with one tool that wears instead of being used up: an axe for planks, a needle for clothes. */
public final class ToolCraftingRecipe extends CustomRecipe {
	public static final RecipeSerializer<ToolCraftingRecipe> SERIALIZER = new RecipeSerializer<>(
		RecordCodecBuilder.mapCodec(instance -> instance.group(
			Ingredient.CODEC.fieldOf("tool").forGetter(recipe -> recipe.tool),
			Ingredient.CODEC.listOf(1, 8).fieldOf("ingredients").forGetter(recipe -> recipe.ingredients),
			ItemStackTemplate.CODEC.fieldOf("result").forGetter(recipe -> recipe.result),
			Codec.STRING.optionalFieldOf("group", "").forGetter(recipe -> recipe.group),
			CraftingBookCategory.CODEC.optionalFieldOf("category", CraftingBookCategory.MISC).forGetter(recipe -> recipe.category)
		).apply(instance, ToolCraftingRecipe::new)),
		StreamCodec.composite(
			Ingredient.CONTENTS_STREAM_CODEC, recipe -> recipe.tool,
			Ingredient.CONTENTS_STREAM_CODEC.apply(ByteBufCodecs.list(8)), recipe -> recipe.ingredients,
			ItemStackTemplate.STREAM_CODEC, recipe -> recipe.result,
			ByteBufCodecs.STRING_UTF8, recipe -> recipe.group,
			CraftingBookCategory.STREAM_CODEC, recipe -> recipe.category,
			ToolCraftingRecipe::new
		)
	);

	private final Ingredient tool;
	private final List<Ingredient> ingredients;
	private final ItemStackTemplate result;
	private final String group;
	private final CraftingBookCategory category;
	private @Nullable PlacementInfo placement;

	private ToolCraftingRecipe(final Ingredient tool, final List<Ingredient> ingredients, final ItemStackTemplate result, final String group, final CraftingBookCategory category) {
		this.tool = tool;
		this.ingredients = ingredients;
		this.result = result;
		this.group = group;
		this.category = category;
	}

	private List<Ingredient> everything() {
		List<Ingredient> all = new ArrayList<>(this.ingredients);
		all.add(this.tool);
		return all;
	}

	@Override
	public boolean matches(final CraftingInput input, final Level level) {
		return input.ingredientCount() == this.ingredients.size() + 1 && input.stackedContents().canCraft(this, null);
	}

	@Override
	public ItemStack assemble(final CraftingInput input) {
		return this.result.create();
	}

	@Override
	public NonNullList<ItemStack> getRemainingItems(final CraftingInput input) {
		return wear(this.tool, input, super.getRemainingItems(input));
	}

	/** Puts the tool back in its slot, one use older. */
	static NonNullList<ItemStack> wear(final Ingredient tool, final CraftingInput input, final NonNullList<ItemStack> left) {
		for (int slot = 0; slot < input.size(); slot++) {
			ItemStack used = input.getItem(slot);
			if (tool.test(used) && used.has(DataComponents.MAX_DAMAGE)) {
				ItemStack worn = used.copyWithCount(1);
				worn.setDamageValue(worn.getDamageValue() + 1);
				left.set(slot, worn.getDamageValue() >= worn.getMaxDamage() ? ItemStack.EMPTY : worn);
				break;
			}
		}

		return left;
	}

	// The rest makes it an ordinary recipe in the recipe book.

	@Override
	public boolean isSpecial() {
		return false;
	}

	@Override
	public boolean showNotification() {
		return true;
	}

	@Override
	public String group() {
		return this.group;
	}

	@Override
	public CraftingBookCategory category() {
		return this.category;
	}

	@Override
	public PlacementInfo placementInfo() {
		if (this.placement == null) {
			this.placement = PlacementInfo.create(this.everything());
		}

		return this.placement;
	}

	@Override
	public List<RecipeDisplay> display() {
		return List.of(new ShapelessCraftingRecipeDisplay(this.everything().stream().map(Ingredient::display).toList(),
			new SlotDisplay.ItemStackSlotDisplay(this.result), new SlotDisplay.ItemSlotDisplay(Items.CRAFTING_TABLE)));
	}

	@Override
	public RecipeSerializer<ToolCraftingRecipe> getSerializer() {
		return SERIALIZER;
	}
}
