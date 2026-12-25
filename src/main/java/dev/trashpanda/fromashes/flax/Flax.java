package dev.trashpanda.fromashes.flax;

import dev.trashpanda.fromashes.core.Ashes;
import dev.trashpanda.fromashes.core.AshesModule;
import dev.trashpanda.fromashes.core.PickyBlockItem;
import dev.trashpanda.fromashes.harvest.Harvesting;
import dev.trashpanda.fromashes.preserving.Preserving;
import net.fabricmc.fabric.api.biome.v1.BiomeModifications;
import net.fabricmc.fabric.api.biome.v1.BiomeSelectors;
import net.fabricmc.fabric.api.object.builder.v1.block.entity.FabricBlockEntityTypeBuilder;
import net.minecraft.core.Registry;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.core.registries.Registries;
import net.minecraft.tags.ItemTags;
import net.minecraft.tags.TagKey;
import net.minecraft.world.item.BlockItem;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.block.entity.BlockEntityType;
import net.minecraft.world.level.block.sounds.BlockSoundSets;
import net.minecraft.world.level.block.state.BlockBehaviour;
import net.minecraft.world.level.levelgen.GenerationStep;
import net.minecraft.world.level.material.PushReaction;
import net.minecraft.world.level.storage.loot.providers.number.ints.ContextIntProviders;

import java.util.List;

/** From a blue flower to cloth: grown, soaked, dried, combed, spun and woven. The thread is vanilla's string, which has no other source without spiders. */
public final class Flax implements AshesModule {
	public static final FlaxBlock CROP = Ashes.block("flax_crop", FlaxBlock::new,
		BlockBehaviour.Properties.of().noCollision().randomTicks().instabreak().sound(BlockSoundSets.CROP).pushReaction(PushReaction.POPPED));
	public static final WildFlaxBlock WILD = Ashes.block("wild_flax", WildFlaxBlock::new,
		BlockBehaviour.Properties.of().noCollision().instabreak().sound(BlockSoundSets.GRASS).pushReaction(PushReaction.POPPED));
	public static final SoakingFlaxBlock SOAKING = Ashes.block("soaking_flax", SoakingFlaxBlock::new,
		BlockBehaviour.Properties.of().noOcclusion().noCollision().strength(0.2F).sound(BlockSoundSets.WET_GRASS).pushReaction(PushReaction.IMMOVEABLE));
	public static final RopeBlock ROPE = Ashes.block("rope", RopeBlock::new,
		BlockBehaviour.Properties.of().noOcclusion().noCollision().strength(0.2F).sound(BlockSoundSets.WOOL).pushReaction(PushReaction.POPPED));
	public static final BlockEntityType<SoakingFlaxBlockEntity> SOAKING_ENTITY = Registry.register(
		BuiltInRegistries.BLOCK_ENTITY_TYPE, Ashes.id("soaking_flax"), FabricBlockEntityTypeBuilder.create(SoakingFlaxBlockEntity::new, SOAKING).build()
	);

	public static final Item SEEDS = Ashes.item("flax_seeds", properties -> new BlockItem(CROP, properties), new Item.Properties().compostable(ContextIntProviders.COMPOSTABLE_LOW));
	public static final Item WILD_ITEM = Ashes.item("wild_flax", properties -> new BlockItem(WILD, properties), new Item.Properties().useBlockDescriptionPrefix());
	/** The stalks. Lay them in water. */
	public static final Item STALKS = Ashes.item("flax", properties -> new PickyBlockItem(SOAKING, properties, "flax.needs_water"), new Item.Properties());
	public static final Item RETTED = Ashes.item("retted_flax", Item::new, new Item.Properties());
	public static final Item DRIED = Ashes.item("dried_flax", Item::new, new Item.Properties());
	public static final Item FIBRE = Ashes.item("flax_fibre", Item::new, new Item.Properties());
	public static final Item LINEN = Ashes.item("linen", Item::new, new Item.Properties());
	/** The short, broken fibres that stay behind in the comb are tow: good for cord and tinder. */
	public static final Item COMB = Ashes.item("flax_comb", properties -> new HandworkItem(properties, 30, stack -> stack.is(DRIED),
		piece -> List.of(new ItemStack(FIBRE), new ItemStack(Harvesting.PLANT_FIBRE)), "comb"), new Item.Properties().durability(96));
	/** A fleece has more thread in it than a bundle of stalks. */
	public static final Item SPINDLE = Ashes.item("spindle", properties -> new HandworkItem(properties, 40, stack -> stack.is(FIBRE) || stack.is(ItemTags.WOOL),
		piece -> List.of(new ItemStack(Items.STRING, piece.is(ItemTags.WOOL) ? 2 : 1)), "spindle"), new Item.Properties().durability(192));
	public static final Item ROPE_ITEM = Ashes.item("rope", properties -> new PickyBlockItem(ROPE, properties, "rope.no_wall"), new Item.Properties().useBlockDescriptionPrefix());

	@Override
	public void initialize() {
		Preserving.dries("dries/flax", DRIED, DRIED);
		BiomeModifications.addFeature(BiomeSelectors.tag(TagKey.create(Registries.BIOME, Ashes.id("wild_flax"))), GenerationStep.Decoration.VEGETAL_DECORATION,
			Ashes.key(Registries.PLACED_FEATURE, "wild_flax"));
	}
}
