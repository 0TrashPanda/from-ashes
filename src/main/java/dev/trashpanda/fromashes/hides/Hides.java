package dev.trashpanda.fromashes.hides;

import dev.trashpanda.fromashes.core.Ashes;
import dev.trashpanda.fromashes.core.AshesModule;
import net.fabricmc.fabric.api.object.builder.v1.block.entity.FabricBlockEntityTypeBuilder;
import net.minecraft.core.Registry;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.resources.ResourceKey;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.tags.TagKey;
import net.minecraft.world.item.BlockItem;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.equipment.ArmorMaterial;
import net.minecraft.world.item.equipment.ArmorType;
import net.minecraft.world.item.equipment.EquipmentAssets;
import net.minecraft.world.level.block.entity.BlockEntityType;
import net.minecraft.world.level.block.sounds.BlockSoundSets;
import net.minecraft.world.level.block.state.BlockBehaviour;
import net.minecraft.world.level.material.PushReaction;

import java.util.Map;

/** Turns raw hides into pelts or leather, and those into clothes and a bed. Before the first pelt there is a heap of leaves. */
public final class Hides implements AshesModule {
	public static final FrameBlock FRAME = Ashes.block("hide_frame", FrameBlock::new,
		BlockBehaviour.Properties.of().noOcclusion().strength(0.6F).sound(BlockSoundSets.WOOD).pushReaction(PushReaction.IMMOVEABLE));
	public static final BlockEntityType<HideBlockEntity> BLOCK_ENTITY = Registry.register(
		BuiltInRegistries.BLOCK_ENTITY_TYPE, Ashes.id("hide_frame"), FabricBlockEntityTypeBuilder.create(HideBlockEntity::new, FRAME).build()
	);
	public static final PeltBedBlock PELT_BED = Ashes.block("pelt_bed", PeltBedBlock::new,
		BlockBehaviour.Properties.of().noOcclusion().strength(0.2F).sound(BlockSoundSets.WOOL).ignitedByLava().pushReaction(PushReaction.POPPED));
	public static final LeafBedBlock LEAF_BED = Ashes.block("leaf_bed", LeafBedBlock::new,
		BlockBehaviour.Properties.of().noOcclusion().strength(0.1F).sound(BlockSoundSets.GRASS).ignitedByLava().pushReaction(PushReaction.POPPED));
	/** What goes into an empty frame. */
	static final TagKey<Item> STRETCHABLE = Ashes.itemTag("stretchable");
	/** Turns a bare hide into leather without any fat. */
	private static final TagKey<Item> TANNIN = Ashes.itemTag("tannin");
	private static final int TANNIN_NEEDED = 3;

	static final TagKey<Item> LOOSENS_HAIR = Ashes.itemTag("loosens_hair");
	static final TagKey<Item> CURES = Ashes.itemTag("cures_hides");

	/** Little protection: it is worn for the winter. */
	private static final ArmorMaterial FUR = new ArmorMaterial(6,
		Map.of(ArmorType.HELMET, 1, ArmorType.CHESTPLATE, 2, ArmorType.LEGGINGS, 1, ArmorType.BOOTS, 1),
		10, SoundEvents.ARMOR_EQUIP_LEATHER, 0.0F, 0.0F, Ashes.itemTag("repairs_fur"), ResourceKey.create(EquipmentAssets.ROOT_ID, Ashes.id("fur")));

	public static final BlockItem FRAME_ITEM = Ashes.item("hide_frame", properties -> new BlockItem(FRAME, properties), new Item.Properties().useBlockDescriptionPrefix());
	public static final Item PELT = Ashes.item("pelt", Item::new, new Item.Properties());
	public static final Item FUR_HAT = clothes("fur_hat", ArmorType.HELMET);
	public static final Item FUR_COAT = clothes("fur_coat", ArmorType.CHESTPLATE);
	public static final Item FUR_TROUSERS = clothes("fur_trousers", ArmorType.LEGGINGS);
	public static final Item FUR_BOOTS = clothes("fur_boots", ArmorType.BOOTS);

	public static final BlockItem PELT_BED_ITEM = Ashes.item("pelt_bed", properties -> new BlockItem(PELT_BED, properties),
		new Item.Properties().stacksTo(1).useBlockDescriptionPrefix());
	public static final BlockItem LEAF_BED_ITEM = Ashes.item("leaf_bed", properties -> new BlockItem(LEAF_BED, properties),
		new Item.Properties().stacksTo(1).useBlockDescriptionPrefix());

	@Override
	public void initialize() {
	}

	static boolean isTannin(final ItemStack stack) {
		return stack.is(TANNIN);
	}

	/** How many of what is rubbed in a hide takes. */
	static int needed(final ItemStack rubbed) {
		return isTannin(rubbed) ? TANNIN_NEEDED : 1;
	}

	private static Item clothes(final String name, final ArmorType type) {
		return Ashes.item(name, Item::new, new Item.Properties().humanoidArmor(FUR, type));
	}
}
