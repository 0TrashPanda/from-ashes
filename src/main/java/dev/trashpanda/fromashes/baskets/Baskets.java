package dev.trashpanda.fromashes.baskets;

import dev.trashpanda.fromashes.core.Ashes;
import dev.trashpanda.fromashes.core.AshesModule;
import dev.trashpanda.fromashes.core.PickyBlockItem;
import net.fabricmc.fabric.api.biome.v1.BiomeModifications;
import net.fabricmc.fabric.api.biome.v1.BiomeSelectors;
import net.fabricmc.fabric.api.object.builder.v1.block.entity.FabricBlockEntityTypeBuilder;
import net.minecraft.core.Registry;
import net.minecraft.core.component.DataComponents;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.core.registries.Registries;
import net.minecraft.tags.TagKey;
import net.minecraft.world.item.BlockItem;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.component.BundleContents;
import net.minecraft.world.level.block.entity.BlockEntityType;
import net.minecraft.world.level.block.sounds.BlockSoundSets;
import net.minecraft.world.level.block.state.BlockBehaviour;
import net.minecraft.world.level.levelgen.GenerationStep;
import net.minecraft.world.level.material.PushReaction;

/** Willow that grows back, and what is woven from its shoots or from reeds. */
public final class Baskets implements AshesModule {
	public static final WillowBlock WILLOW = Ashes.block("willow", WillowBlock::new,
		BlockBehaviour.Properties.of().noCollision().noOcclusion().randomTicks().instabreak().sound(BlockSoundSets.SWEET_BERRY_BUSH).pushReaction(PushReaction.POPPED));
	public static final BasketBlock BASKET = Ashes.block("basket", BasketBlock::new,
		BlockBehaviour.Properties.of().noOcclusion().strength(0.6F).sound(BlockSoundSets.SCAFFOLDING).pushReaction(PushReaction.IMMOVEABLE));
	public static final FishTrapBlock FISH_TRAP = Ashes.block("fish_trap", FishTrapBlock::new,
		BlockBehaviour.Properties.of().noOcclusion().strength(0.4F).sound(BlockSoundSets.SCAFFOLDING).pushReaction(PushReaction.IMMOVEABLE));

	public static final BlockEntityType<BasketBlockEntity> BASKET_ENTITY = Registry.register(
		BuiltInRegistries.BLOCK_ENTITY_TYPE, Ashes.id("basket"), FabricBlockEntityTypeBuilder.create(BasketBlockEntity::new, BASKET).build()
	);
	public static final BlockEntityType<FishTrapBlockEntity> FISH_TRAP_ENTITY = Registry.register(
		BuiltInRegistries.BLOCK_ENTITY_TYPE, Ashes.id("fish_trap"), FabricBlockEntityTypeBuilder.create(FishTrapBlockEntity::new, FISH_TRAP).build()
	);

	/** Stuck in wet ground they take root. */
	public static final Item WILLOW_SHOOTS = Ashes.item("willow_shoots", properties -> new BlockItem(WILLOW, properties), new Item.Properties());
	public static final Item BASKET_ITEM = Ashes.item("basket", properties -> new BlockItem(BASKET, properties), new Item.Properties().useBlockDescriptionPrefix().stacksTo(16));
	public static final GatheringBasketItem GATHERING_BASKET = Ashes.item("gathering_basket", GatheringBasketItem::new,
		new Item.Properties().stacksTo(1).component(DataComponents.BUNDLE_CONTENTS, BundleContents.EMPTY));
	public static final Item FISH_TRAP_ITEM = Ashes.item("fish_trap", properties -> new PickyBlockItem(FISH_TRAP, properties, "fish_trap.needs_water"), new Item.Properties().useBlockDescriptionPrefix().stacksTo(16));

	/** What goes into a gathering basket. */
	static final TagKey<Item> GATHERED = Ashes.itemTag("gathered");

	@Override
	public void initialize() {
		BiomeModifications.addFeature(BiomeSelectors.tag(TagKey.create(Registries.BIOME, Ashes.id("willows"))), GenerationStep.Decoration.VEGETAL_DECORATION,
			Ashes.key(Registries.PLACED_FEATURE, "willows"));
	}
}
