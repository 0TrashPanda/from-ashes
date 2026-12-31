package dev.trashpanda.fromashes.tools;

import dev.trashpanda.fromashes.core.Ashes;
import dev.trashpanda.fromashes.core.AshesCreativeTab;
import dev.trashpanda.fromashes.core.AshesModule;
import dev.trashpanda.fromashes.core.CuttingTools;
import dev.trashpanda.fromashes.material.Material;
import dev.trashpanda.fromashes.material.MaterialItem;
import dev.trashpanda.fromashes.material.Materials;
import net.minecraft.core.Registry;
import net.minecraft.core.component.DataComponentType;
import net.minecraft.core.component.DataComponents;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.core.registries.Registries;
import net.minecraft.tags.BlockTags;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.MobCategory;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.component.BlockTransformers;
import net.minecraft.world.item.ToolMaterial;
import net.minecraft.world.item.component.Tool;

import java.util.List;
import java.util.function.Predicate;

public final class ToolItems implements AshesModule {
	/** Below this a rock crumbles instead of giving usable edges. */
	public static final float MIN_USEFUL_SHARPNESS = 0.2F;

	private static final float MIN_EDGE_HARDNESS = 0.3F;

	public static final DataComponentType<ToolParts> PARTS = Registry.register(
		BuiltInRegistries.DATA_COMPONENT_TYPE,
		Ashes.id("tool_parts"),
		new DataComponentType.Builder<ToolParts>().persistent(ToolParts.CODEC).networkSynchronized(ToolParts.STREAM_CODEC).cacheEncoding().build()
	);

	public static final MaterialItem SHARD = Ashes.item("rock_shard", ShardItem::new, new Item.Properties().stacksTo(32));
	public static final MaterialItem KNIFE_BLADE = Ashes.item("knife_blade", MaterialItem::new, new Item.Properties().stacksTo(16));
	public static final MaterialItem CELT_HEAD = Ashes.item("celt_head", MaterialItem::new, new Item.Properties().stacksTo(16));
	public static final MaterialItem HAMMER_HEAD = Ashes.item("hammer_head", MaterialItem::new, new Item.Properties().stacksTo(16));
	public static final MaterialItem SPEAR_HEAD = Ashes.item("spear_head", MaterialItem::new, new Item.Properties().stacksTo(16));
	public static final AssembledToolItem KNIFE = tool(ToolKind.KNIFE);
	public static final AssembledToolItem AXE = Ashes.item(ToolKind.AXE.id(), properties -> new AssembledToolItem(properties, ToolKind.AXE),
		new Item.Properties().durability(20).delayedHolderComponent(DataComponents.BLOCK_TRANSFORMER, Ashes.key(Registries.BLOCK_TRANSFORMER, "strip_bark")));
	public static final AssembledToolItem HAMMER = tool(ToolKind.HAMMER);
	/** The way vanilla's stone spear handles. What it does to whoever it hits depends on the head. */
	public static final AssembledToolItem SPEAR = Ashes.item(ToolKind.SPEAR.id(), properties -> new AssembledToolItem(properties, ToolKind.SPEAR),
		new Item.Properties().spear(ToolMaterial.STONE, 0.75F, 0.82F, 0.7F, 4.5F, 13.0F, 9.0F, 5.1F, 13.75F, 4.6F).durability(20));
	public static final Item BONE_NEEDLE = Ashes.item("bone_needle", Item::new, new Item.Properties().durability(24));
	public static final Item BONE_AWL = Ashes.item("bone_awl", Item::new, new Item.Properties().durability(32));
	public static final AtlatlItem ATLATL = Ashes.item("atlatl", AtlatlItem::new, new Item.Properties().durability(96));
	public static final EntityType<ThrownSpear> THROWN_SPEAR = Registry.register(BuiltInRegistries.ENTITY_TYPE, Ashes.id("thrown_spear"),
		EntityType.Builder.<ThrownSpear>of(ThrownSpear::new, MobCategory.MISC).noLootTable().sized(0.5F, 0.5F).eyeHeight(0.13F).clientTrackingRange(6).updateInterval(20)
			.build(Ashes.key(Registries.ENTITY_TYPE, "thrown_spear")));
	/** A pointed stick: the first way to dig soil, and to open it for seeds. */
	public static final Item DIGGING_STICK = Ashes.item("digging_stick", Item::new, new Item.Properties().durability(48)
		.delayedComponent(DataComponents.TOOL, context ->
			new Tool(List.of(Tool.Rule.minesAndDrops(context.getOrThrow(BlockTags.MINEABLE_WITH_SHOVEL), 1.6F)), 1.0F, 1, true))
		.delayedHolderComponent(DataComponents.BLOCK_TRANSFORMER, BlockTransformers.HOE));

	@Override
	public void initialize() {
		CuttingTools.register();
		Registry.register(BuiltInRegistries.RECIPE_SERIALIZER, Ashes.id("tool_assembly"), AssemblyRecipe.SERIALIZER);
		Registry.register(BuiltInRegistries.RECIPE_SERIALIZER, Ashes.id("tool_crafting"), ToolCraftingRecipe.SERIALIZER);
		Registry.register(BuiltInRegistries.RECIPE_SERIALIZER, Ashes.id("mending"), MendingRecipe.SERIALIZER);

		Predicate<Material> edged = material -> material.sharpness() >= MIN_USEFUL_SHARPNESS;
		// Antler and the like can be ground to a point, but not to an edge.
		Predicate<Material> stone = edged.and(material -> material.hardness() >= MIN_EDGE_HARDNESS);
		Predicate<Material> tough = material -> material.toughness() >= 0.7F && material.hardness() >= 0.6F;
		AshesCreativeTab.variants(SHARD, registries -> SHARD.variants(registries, stone));
		AshesCreativeTab.variants(KNIFE_BLADE, registries -> KNIFE_BLADE.variants(registries, stone));
		AshesCreativeTab.variants(CELT_HEAD, registries -> CELT_HEAD.variants(registries, stone));
		AshesCreativeTab.variants(HAMMER_HEAD, registries -> HAMMER_HEAD.variants(registries, tough));
		AshesCreativeTab.variants(SPEAR_HEAD, registries -> SPEAR_HEAD.variants(registries, edged));
		variants(KNIFE, stone);
		variants(AXE, stone);
		variants(HAMMER, tough);
		variants(SPEAR, edged);
	}

	private static AssembledToolItem tool(final ToolKind kind) {
		return Ashes.item(kind.id(), properties -> new AssembledToolItem(properties, kind), new Item.Properties().durability(20));
	}

	private static void variants(final AssembledToolItem tool, final Predicate<Material> filter) {
		AshesCreativeTab.variants(tool, registries -> {
			var materials = registries.lookupOrThrow(Materials.REGISTRY);
			var wood = materials.getOrThrow(Materials.key("wood"));
			var cord = materials.getOrThrow(Materials.key("plant_fibre"));
			return materials.listElements()
				.filter(material -> filter.test(material.value()))
				.map(material -> tool.assemble(new ToolParts(material, wood, cord)))
				.toList();
		});
	}
}
