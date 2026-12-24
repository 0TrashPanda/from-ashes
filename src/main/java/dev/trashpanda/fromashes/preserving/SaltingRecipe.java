package dev.trashpanda.fromashes.preserving;

import com.mojang.serialization.codecs.RecordCodecBuilder;
import dev.trashpanda.fromashes.food.Spoiling;
import net.minecraft.core.registries.Registries;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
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

import java.util.List;

/** One piece of food and one salt. Unlike an ordinary recipe it does not make old food fresh again. */
public final class SaltingRecipe extends CustomRecipe {
	public static final RecipeSerializer<SaltingRecipe> SERIALIZER = new RecipeSerializer<>(
		RecordCodecBuilder.mapCodec(instance -> instance.group(
			Ingredient.CODEC.fieldOf("food").forGetter(recipe -> recipe.food),
			Ingredient.CODEC.fieldOf("salt").forGetter(recipe -> recipe.salt),
			BuiltInRegistries.ITEM.byNameCodec().fieldOf("result").forGetter(recipe -> recipe.result)
		).apply(instance, SaltingRecipe::new)),
		StreamCodec.composite(
			Ingredient.CONTENTS_STREAM_CODEC, recipe -> recipe.food,
			Ingredient.CONTENTS_STREAM_CODEC, recipe -> recipe.salt,
			ByteBufCodecs.registry(Registries.ITEM), recipe -> recipe.result,
			SaltingRecipe::new
		)
	);

	private final Ingredient food;
	private final Ingredient salt;
	private final Item result;
	private @Nullable PlacementInfo placement;

	private SaltingRecipe(final Ingredient food, final Ingredient salt, final Item result) {
		this.food = food;
		this.salt = salt;
		this.result = result;
	}

	@Override
	public boolean matches(final CraftingInput input, final Level level) {
		return input.ingredientCount() == 2 && input.items().stream().anyMatch(this.food::test) && input.items().stream().anyMatch(this.salt::test);
	}

	@Override
	public ItemStack assemble(final CraftingInput input) {
		return input.items().stream().filter(this.food::test).findFirst()
			.map(raw -> Spoiling.keepAge(raw, new ItemStack(this.result))).orElse(ItemStack.EMPTY);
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
	public PlacementInfo placementInfo() {
		if (this.placement == null) {
			this.placement = PlacementInfo.create(List.of(this.food, this.salt));
		}

		return this.placement;
	}

	@Override
	public List<RecipeDisplay> display() {
		return List.of(new ShapelessCraftingRecipeDisplay(List.of(this.food.display(), this.salt.display()),
			new SlotDisplay.ItemSlotDisplay(this.result), new SlotDisplay.ItemSlotDisplay(Items.CRAFTING_TABLE)));
	}

	@Override
	public RecipeSerializer<SaltingRecipe> getSerializer() {
		return SERIALIZER;
	}
}
