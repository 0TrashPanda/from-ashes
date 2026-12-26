package dev.trashpanda.fromashes.tools;

import com.mojang.serialization.Codec;
import com.mojang.serialization.DataResult;
import com.mojang.serialization.codecs.RecordCodecBuilder;
import dev.trashpanda.fromashes.material.Material;
import dev.trashpanda.fromashes.material.Materials;
import net.minecraft.core.Holder;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.core.registries.Registries;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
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
import java.util.Collections;
import java.util.Comparator;
import java.util.List;

/** Crafts a tool from a head of any material, a handle and a binding, in any arrangement. */
public final class AssemblyRecipe extends CustomRecipe {
	private static final Codec<AssembledToolItem> TOOL_CODEC = BuiltInRegistries.ITEM.byNameCodec().comapFlatMap(
		item -> item instanceof AssembledToolItem tool ? DataResult.success(tool) : DataResult.error(() -> item + " is not a tool made of parts"),
		tool -> tool
	);
	public static final RecipeSerializer<AssemblyRecipe> SERIALIZER = new RecipeSerializer<>(
		RecordCodecBuilder.mapCodec(instance -> instance.group(
			TOOL_CODEC.fieldOf("tool").forGetter(recipe -> recipe.tool),
			Ingredient.CODEC.fieldOf("head").forGetter(recipe -> recipe.head),
			Part.CODEC.fieldOf("handle").forGetter(recipe -> recipe.handle),
			Part.CODEC.fieldOf("binding").forGetter(recipe -> recipe.binding),
			Codec.intRange(1, 4).optionalFieldOf("handles", 1).forGetter(recipe -> recipe.handles)
		).apply(instance, AssemblyRecipe::new)),
		StreamCodec.composite(
			ByteBufCodecs.registry(Registries.ITEM).map(item -> (AssembledToolItem) item, tool -> (Item) tool), recipe -> recipe.tool,
			Ingredient.CONTENTS_STREAM_CODEC, recipe -> recipe.head,
			Part.STREAM_CODEC, recipe -> recipe.handle,
			Part.STREAM_CODEC, recipe -> recipe.binding,
			ByteBufCodecs.VAR_INT, recipe -> recipe.handles,
			AssemblyRecipe::new
		)
	);

	private final AssembledToolItem tool;
	private final Ingredient head;
	private final Part handle;
	private final Part binding;
	/** How many sticks it takes, for a tool with a long handle. */
	private final int handles;
	private @Nullable PlacementInfo placement;

	private AssemblyRecipe(final AssembledToolItem tool, final Ingredient head, final Part handle, final Part binding, final int handles) {
		this.tool = tool;
		this.head = head;
		this.handle = handle;
		this.binding = binding;
		this.handles = handles;
	}

	@Override
	public boolean matches(final CraftingInput input, final Level level) {
		return this.findHead(input) != null;
	}

	@Override
	public ItemStack assemble(final CraftingInput input) {
		Holder<Material> material = this.findHead(input);
		return material == null ? ItemStack.EMPTY : this.tool.assemble(new ToolParts(material, this.weakestHandle(input), this.binding.material()));
	}

	/** What is said to be made of something counts as that, and anything else as a common stick. */
	private Holder<Material> weakestHandle(final CraftingInput input) {
		return input.items().stream().filter(this.handle.ingredient()).map(stack -> stack.getOrDefault(Materials.MATERIAL, this.handle.material()))
			.min(Comparator.comparingDouble(material -> material.value().toughness())).orElse(this.handle.material());
	}

	/** The head's material, or null when the grid holds anything but exactly what it takes. */
	private @Nullable Holder<Material> findHead(final CraftingInput input) {
		if (input.ingredientCount() != 2 + this.handles) {
			return null;
		}

		Holder<Material> material = null;
		int handles = 0;
		boolean hasBinding = false;
		for (ItemStack stack : input.items()) {
			if (stack.isEmpty()) {
				continue;
			}

			if (material == null && this.head.test(stack)) {
				material = stack.get(Materials.MATERIAL);
			} else if (handles < this.handles && this.handle.ingredient().test(stack)) {
				handles++;
			} else if (!hasBinding && this.binding.ingredient().test(stack)) {
				hasBinding = true;
			}
		}

		return handles == this.handles && hasBinding ? material : null;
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
	public CraftingBookCategory category() {
		return CraftingBookCategory.EQUIPMENT;
	}

	private List<Ingredient> everything() {
		List<Ingredient> all = new ArrayList<>();
		all.add(this.head);
		all.addAll(Collections.nCopies(this.handles, this.handle.ingredient()));
		all.add(this.binding.ingredient());
		return all;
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
		return List.of(new ShapelessCraftingRecipeDisplay(
			this.everything().stream().map(Ingredient::display).toList(),
			new SlotDisplay.ItemSlotDisplay(this.tool), new SlotDisplay.ItemSlotDisplay(Items.CRAFTING_TABLE)
		));
	}

	@Override
	public RecipeSerializer<AssemblyRecipe> getSerializer() {
		return SERIALIZER;
	}

	/** An ingredient and what it counts as, because vanilla items such as sticks carry no material. */
	public record Part(Ingredient ingredient, Holder<Material> material) {
		static final Codec<Part> CODEC = RecordCodecBuilder.create(instance -> instance.group(
			Ingredient.CODEC.fieldOf("ingredient").forGetter(Part::ingredient),
			Materials.HOLDER_CODEC.fieldOf("material").forGetter(Part::material)
		).apply(instance, Part::new));
		static final StreamCodec<RegistryFriendlyByteBuf, Part> STREAM_CODEC = StreamCodec.composite(
			Ingredient.CONTENTS_STREAM_CODEC, Part::ingredient,
			Materials.HOLDER_STREAM_CODEC, Part::material,
			Part::new
		);
	}
}
