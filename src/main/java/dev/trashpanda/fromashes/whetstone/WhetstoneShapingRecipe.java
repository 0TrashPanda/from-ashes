package dev.trashpanda.fromashes.whetstone;

import com.mojang.serialization.Codec;
import com.mojang.serialization.MapCodec;
import com.mojang.serialization.codecs.RecordCodecBuilder;
import dev.trashpanda.fromashes.core.AshesConfig;
import dev.trashpanda.fromashes.material.Material;
import dev.trashpanda.fromashes.material.Materials;
import net.minecraft.core.Holder;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.ComponentSerialization;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.ItemStackTemplate;
import net.minecraft.world.item.crafting.Ingredient;
import net.minecraft.world.item.crafting.Recipe;
import net.minecraft.world.item.crafting.RecipeBookCategories;
import net.minecraft.world.item.crafting.RecipeBookCategory;
import net.minecraft.world.item.crafting.RecipeSerializer;
import net.minecraft.world.item.crafting.RecipeType;
import net.minecraft.world.item.crafting.SingleItemRecipe;
import net.minecraft.world.item.crafting.SingleRecipeInput;
import net.minecraft.world.item.crafting.display.RecipeDisplay;
import net.minecraft.world.item.crafting.display.SlotDisplay;
import net.minecraft.world.item.crafting.display.StonecutterRecipeDisplay;

import java.util.List;

/** Grinds one item into another. The result keeps the material, so one recipe covers every stone, and later every metal. */
public class WhetstoneShapingRecipe extends SingleItemRecipe {
	public static final MapCodec<WhetstoneShapingRecipe> MAP_CODEC = RecordCodecBuilder.mapCodec(instance -> instance.group(
		Recipe.CommonInfo.MAP_CODEC.forGetter(recipe -> recipe.commonInfo),
		Ingredient.CODEC.fieldOf("ingredient").forGetter(WhetstoneShapingRecipe::input),
		ItemStackTemplate.CODEC.fieldOf("result").forGetter(WhetstoneShapingRecipe::resultTemplate),
		Codec.intRange(1, 10_000).fieldOf("strokes").forGetter(recipe -> recipe.strokes),
		ComponentSerialization.CODEC.fieldOf("display_name").forGetter(WhetstoneShapingRecipe::displayName),
		ComponentSerialization.CODEC.optionalFieldOf("description", Component.empty()).forGetter(WhetstoneShapingRecipe::description)
	).apply(instance, WhetstoneShapingRecipe::new));
	public static final StreamCodec<RegistryFriendlyByteBuf, WhetstoneShapingRecipe> STREAM_CODEC = StreamCodec.composite(
		Recipe.CommonInfo.STREAM_CODEC, recipe -> recipe.commonInfo,
		Ingredient.CONTENTS_STREAM_CODEC, WhetstoneShapingRecipe::input,
		ItemStackTemplate.STREAM_CODEC, WhetstoneShapingRecipe::resultTemplate,
		ByteBufCodecs.VAR_INT, recipe -> recipe.strokes,
		ComponentSerialization.STREAM_CODEC, WhetstoneShapingRecipe::displayName,
		ComponentSerialization.STREAM_CODEC, WhetstoneShapingRecipe::description,
		WhetstoneShapingRecipe::new
	);
	public static final RecipeSerializer<WhetstoneShapingRecipe> SERIALIZER = new RecipeSerializer<>(MAP_CODEC, STREAM_CODEC);

	private final int strokes;
	private final Component displayName;
	private final Component description;

	public WhetstoneShapingRecipe(final Recipe.CommonInfo commonInfo, final Ingredient ingredient, final ItemStackTemplate result, final int strokes, final Component displayName, final Component description) {
		super(commonInfo, ingredient, result);
		this.strokes = strokes;
		this.displayName = displayName;
		this.description = description;
	}

	/** Strokes needed for this workpiece. Hard stone takes longer; {@code strokes} is for something of hardness 0.5. */
	public int strokesFor(final ItemStack workpiece) {
		Holder<Material> material = workpiece.get(Materials.MATERIAL);
		double hardness = material == null ? 1.0 : 0.5 + material.value().hardness();
		return Math.max(1, (int) Math.round(this.strokes * hardness * AshesConfig.get().grindingEffort));
	}

	@Override
	public ItemStack assemble(final SingleRecipeInput input) {
		ItemStack result = super.assemble(input);
		Holder<Material> material = input.item().get(Materials.MATERIAL);
		if (material != null) {
			result.set(Materials.MATERIAL, material);
		}

		return result;
	}

	@Override
	public RecipeSerializer<? extends SingleItemRecipe> getSerializer() {
		return SERIALIZER;
	}

	@Override
	public RecipeType<? extends SingleItemRecipe> getType() {
		return Whetstones.SHAPING;
	}

	@Override
	public String group() {
		return "whetstone_shaping";
	}

	@Override
	public RecipeBookCategory recipeBookCategory() {
		return RecipeBookCategories.STONECUTTER;
	}

	@Override
	public boolean showNotification() {
		return false;
	}

	@Override
	public List<RecipeDisplay> display() {
		return List.of(new StonecutterRecipeDisplay(this.input().display(), new SlotDisplay.ItemStackSlotDisplay(this.resultTemplate()), SlotDisplay.Empty.INSTANCE));
	}

	public ItemStackTemplate resultTemplate() {
		return this.result();
	}

	public Component displayName() {
		return this.displayName;
	}

	public Component description() {
		return this.description;
	}
}
