package dev.trashpanda.fromashes.tools;

import com.mojang.serialization.Codec;
import com.mojang.serialization.codecs.RecordCodecBuilder;
import net.minecraft.core.NonNullList;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.core.registries.Registries;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.util.Mth;
import net.minecraft.world.item.Item;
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

/** Takes wear off one item and leaves everything else about it as it was: its colour, its name. The tool wears as in any other recipe. */
public final class MendingRecipe extends CustomRecipe {
	public static final RecipeSerializer<MendingRecipe> SERIALIZER = new RecipeSerializer<>(
		RecordCodecBuilder.mapCodec(instance -> instance.group(
			Ingredient.CODEC.fieldOf("tool").forGetter(recipe -> recipe.tool),
			BuiltInRegistries.ITEM.byNameCodec().fieldOf("target").forGetter(recipe -> recipe.target),
			Ingredient.CODEC.listOf(1, 7).fieldOf("ingredients").forGetter(recipe -> recipe.ingredients),
			Codec.floatRange(0.0F, 1.0F).fieldOf("mends").forGetter(recipe -> recipe.mends)
		).apply(instance, MendingRecipe::new)),
		StreamCodec.composite(
			Ingredient.CONTENTS_STREAM_CODEC, recipe -> recipe.tool,
			ByteBufCodecs.registry(Registries.ITEM), recipe -> recipe.target,
			Ingredient.CONTENTS_STREAM_CODEC.apply(ByteBufCodecs.list(7)), recipe -> recipe.ingredients,
			ByteBufCodecs.FLOAT, recipe -> recipe.mends,
			MendingRecipe::new
		)
	);

	private final Ingredient tool;
	private final Item target;
	private final List<Ingredient> ingredients;
	/** The share of the item's whole life that comes back. */
	private final float mends;
	private @Nullable PlacementInfo placement;

	private MendingRecipe(final Ingredient tool, final Item target, final List<Ingredient> ingredients, final float mends) {
		this.tool = tool;
		this.target = target;
		this.ingredients = ingredients;
		this.mends = mends;
	}

	private List<Ingredient> everything() {
		List<Ingredient> all = new ArrayList<>(this.ingredients);
		all.addFirst(Ingredient.of(this.target));
		all.add(this.tool);
		return all;
	}

	@Override
	public boolean matches(final CraftingInput input, final Level level) {
		return input.ingredientCount() == this.ingredients.size() + 2 && this.worn(input).isDamaged() && input.stackedContents().canCraft(this, null);
	}

	private ItemStack worn(final CraftingInput input) {
		return input.items().stream().filter(stack -> stack.is(this.target)).findFirst().orElse(ItemStack.EMPTY);
	}

	@Override
	public ItemStack assemble(final CraftingInput input) {
		ItemStack mended = this.worn(input).copyWithCount(1);
		mended.setDamageValue(Math.max(0, mended.getDamageValue() - Mth.ceil(mended.getMaxDamage() * this.mends)));
		return mended;
	}

	@Override
	public NonNullList<ItemStack> getRemainingItems(final CraftingInput input) {
		return ToolCraftingRecipe.wear(this.tool, input, super.getRemainingItems(input));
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
		return "mending";
	}

	@Override
	public CraftingBookCategory category() {
		return CraftingBookCategory.EQUIPMENT;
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
			new SlotDisplay.ItemStackSlotDisplay(new ItemStackTemplate(this.target)), new SlotDisplay.ItemSlotDisplay(Items.CRAFTING_TABLE)));
	}

	@Override
	public RecipeSerializer<MendingRecipe> getSerializer() {
		return SERIALIZER;
	}
}
