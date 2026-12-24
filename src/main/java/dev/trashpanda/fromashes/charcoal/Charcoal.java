package dev.trashpanda.fromashes.charcoal;

import dev.trashpanda.fromashes.core.Ashes;
import dev.trashpanda.fromashes.core.AshesModule;
import net.fabricmc.fabric.api.object.builder.v1.block.entity.FabricBlockEntityTypeBuilder;
import net.minecraft.core.Registry;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.world.item.BlockItem;
import net.minecraft.world.item.Item;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.entity.BlockEntityType;
import net.minecraft.world.level.block.sounds.BlockSoundSets;
import net.minecraft.world.level.block.state.BlockBehaviour;
import net.minecraft.world.level.material.PushReaction;

/** Wood that glows for hours without enough air to burn. */
public final class Charcoal implements AshesModule {
	public static final WoodpileBlock WOODPILE = Ashes.block("woodpile", WoodpileBlock::new,
		BlockBehaviour.Properties.of().strength(1.5F).sound(BlockSoundSets.WOOD).ignitedByLava().pushReaction(PushReaction.IMMOVEABLE));
	/** What a woodpile leaves behind. */
	public static final Block CHARCOAL_HEAP = Ashes.block("charcoal_heap", Block::new, BlockBehaviour.Properties.of().strength(0.6F).sound(BlockSoundSets.GRAVEL));

	public static final BlockEntityType<WoodpileBlockEntity> WOODPILE_ENTITY = Registry.register(
		BuiltInRegistries.BLOCK_ENTITY_TYPE, Ashes.id("woodpile"), FabricBlockEntityTypeBuilder.create(WoodpileBlockEntity::new, WOODPILE).build()
	);

	public static final Item WOODPILE_ITEM = Ashes.item("woodpile", properties -> new WoodpileItem(WOODPILE, properties), new Item.Properties().useBlockDescriptionPrefix().stacksTo(16));
	public static final Item CHARCOAL_HEAP_ITEM = Ashes.item("charcoal_heap", properties -> new BlockItem(CHARCOAL_HEAP, properties), new Item.Properties().useBlockDescriptionPrefix());

	@Override
	public void initialize() {
	}
}
