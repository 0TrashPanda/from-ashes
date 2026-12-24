package dev.trashpanda.fromashes.whetstone;

import dev.trashpanda.fromashes.core.Ashes;
import dev.trashpanda.fromashes.core.AshesModule;
import net.fabricmc.fabric.api.object.builder.v1.block.entity.FabricBlockEntityTypeBuilder;
import net.minecraft.core.Registry;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.crafting.RecipeHolder;
import net.minecraft.world.item.crafting.RecipeType;
import net.minecraft.world.item.crafting.SingleRecipeInput;
import net.minecraft.world.level.block.entity.BlockEntityType;
import net.minecraft.world.level.block.sounds.BlockSoundSets;
import net.minecraft.world.level.block.state.BlockBehaviour;

import java.util.Comparator;
import java.util.List;

/** Flat boulders, and the grinding you can do on them once they are wet. */
public final class Whetstones implements AshesModule {
	public static final FlatBoulderBlock FLAT_BOULDER = Ashes.block("flat_boulder", FlatBoulderBlock::new, boulder());
	public static final WhetstoneBlock WHETSTONE = Ashes.block("whet_stone", WhetstoneBlock::new, boulder());

	public static final BlockEntityType<WhetstoneBlockEntity> BLOCK_ENTITY = Registry.register(
		BuiltInRegistries.BLOCK_ENTITY_TYPE, Ashes.id("whet_stone"), FabricBlockEntityTypeBuilder.create(WhetstoneBlockEntity::new, WHETSTONE).build()
	);
	public static final RecipeType<WhetstoneShapingRecipe> SHAPING = Registry.register(
		BuiltInRegistries.RECIPE_TYPE, Ashes.id("whetstone_shaping"), new RecipeType<>() {
			@Override
			public String toString() {
				return "from-ashes:whetstone_shaping";
			}
		}
	);

	@Override
	public void initialize() {
		Registry.register(BuiltInRegistries.RECIPE_SERIALIZER, Ashes.id("whetstone_shaping"), WhetstoneShapingRecipe.SERIALIZER);
	}

	/** Everything this item can be ground into, in a stable order. */
	@SuppressWarnings("unchecked")
	static List<RecipeHolder<WhetstoneShapingRecipe>> recipesFor(final ServerLevel level, final ItemStack stack) {
		SingleRecipeInput input = new SingleRecipeInput(stack);
		return level.recipeAccess().getRecipes().stream()
			.filter(holder -> holder.value() instanceof WhetstoneShapingRecipe recipe && recipe.matches(input, level))
			.map(holder -> (RecipeHolder<WhetstoneShapingRecipe>) holder)
			.sorted(Comparator.comparing(holder -> holder.id().identifier().toString()))
			.toList();
	}

	private static BlockBehaviour.Properties boulder() {
		return BlockBehaviour.Properties.of().sound(BlockSoundSets.STONE).strength(4.0F).noOcclusion().noLootTable();
	}
}
