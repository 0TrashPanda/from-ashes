package dev.trashpanda.fromashes.refining;

import dev.trashpanda.fromashes.core.Ashes;
import dev.trashpanda.fromashes.core.AshesModule;
import dev.trashpanda.fromashes.geology.GeologyBlocks;
import dev.trashpanda.fromashes.geology.Mineral;
import dev.trashpanda.fromashes.geology.Rock;
import dev.trashpanda.fromashes.material.Materials;
import net.fabricmc.fabric.api.object.builder.v1.block.entity.FabricBlockEntityTypeBuilder;
import net.minecraft.core.Registry;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.world.item.BlockItem;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.block.entity.BlockEntityType;
import net.minecraft.world.level.block.sounds.BlockSoundSets;
import net.minecraft.world.level.block.state.BlockBehaviour;
import net.minecraft.world.level.material.PushReaction;
import org.jspecify.annotations.Nullable;

import java.util.EnumMap;
import java.util.HashMap;
import java.util.Locale;
import java.util.Map;

/** Crushing chunks and sorting the mineral from the rock. Every step takes less room, so doing it at the mine saves hauling. */
public final class Refining implements AshesModule {
	/** What one chunk falls apart into. */
	public static final int PIECES = 2;

	public static final CrushingStoneBlock CRUSHING_STONE = Ashes.block("crushing_stone", CrushingStoneBlock::new,
		BlockBehaviour.Properties.of().noOcclusion().strength(3.0F, 6.0F).sound(BlockSoundSets.STONE).pushReaction(PushReaction.IMMOVEABLE));
	public static final SluiceBlock SLUICE = Ashes.block("sluice", SluiceBlock::new,
		BlockBehaviour.Properties.of().noOcclusion().strength(1.5F).sound(BlockSoundSets.WOOD).pushReaction(PushReaction.IMMOVEABLE));

	public static final BlockEntityType<CrushingStoneBlockEntity> CRUSHING_STONE_ENTITY = Registry.register(
		BuiltInRegistries.BLOCK_ENTITY_TYPE, Ashes.id("crushing_stone"), FabricBlockEntityTypeBuilder.create(CrushingStoneBlockEntity::new, CRUSHING_STONE).build()
	);
	public static final BlockEntityType<SluiceBlockEntity> SLUICE_ENTITY = Registry.register(
		BuiltInRegistries.BLOCK_ENTITY_TYPE, Ashes.id("sluice"), FabricBlockEntityTypeBuilder.create(SluiceBlockEntity::new, SLUICE).build()
	);

	public static final Item CRUSHING_STONE_ITEM = Ashes.item("crushing_stone", properties -> new BlockItem(CRUSHING_STONE, properties),
		new Item.Properties().useBlockDescriptionPrefix().stacksTo(4));
	public static final WashingPanItem WASHING_PAN = Ashes.item("washing_pan", WashingPanItem::new, new Item.Properties().durability(160));
	public static final Item SLUICE_ITEM = Ashes.item("sluice", properties -> new BlockItem(SLUICE, properties),
		new Item.Properties().useBlockDescriptionPrefix().stacksTo(16));

	private static final Map<Refinable, CrushedItem> CRUSHED = new EnumMap<>(Refinable.class);
	private static final Map<Rock, DustItem> DUST = new EnumMap<>(Rock.class);

	static {
		for (Refinable mineral : Refinable.values()) {
			if (mineral.isMixed()) {
				CRUSHED.put(mineral, Ashes.item("crushed_" + mineral.name().toLowerCase(Locale.ROOT), properties -> new CrushedItem(properties, mineral),
					new Item.Properties().stacksTo(32)));
			}
		}

		for (Rock rock : Rock.values()) {
			DUST.put(rock, Ashes.item(rock.name().toLowerCase(Locale.ROOT) + "_dust", properties -> new DustItem(properties, rock), new Item.Properties()));
		}
	}

	public static final Item MALACHITE = Ashes.item("malachite", Item::new, new Item.Properties());
	public static final Item RED_OCHRE = Ashes.item("red_ochre", Item::new, new Item.Properties());
	public static final Item PYRITE_CRYSTALS = Ashes.item("pyrite_crystals", Item::new, new Item.Properties());
	public static final Item QUARTZ = Ashes.item("quartz", Item::new, new Item.Properties());
	public static final Item CALCITE = Ashes.item("calcite", Item::new, new Item.Properties());
	public static final Item MICA = Ashes.item("mica", Item::new, new Item.Properties());
	public static final Item MAGNETITE = Ashes.item("magnetite", Item::new, new Item.Properties());
	/** Limestone or calcite that has been through a hot fire. */
	public static final Item LIME = Ashes.item("lime", Item::new, new Item.Properties());
	/** Rock without anything in it. */
	public static final Item GRIT = Ashes.item("grit", Item::new, new Item.Properties());

	/** Copper beaten flat, ready to get an edge on a whetstone. */
	public static final Item HAMMERED_COPPER = Ashes.item("hammered_copper", Item::new,
		new Item.Properties().delayedHolderComponent(Materials.MATERIAL, Materials.key("copper")));
	/** What is neither rock nor mineral. */
	private static final Map<Item, Strike> OTHERS = new HashMap<>(Map.of(
		Items.COPPER_NUGGET, new Strike(3, 6, HAMMERED_COPPER, 1),
		Items.COPPER_INGOT, new Strike(1, 8, HAMMERED_COPPER, 3)
	));

	@Override
	public void initialize() {
		Registry.register(BuiltInRegistries.LOOT_FUNCTION_TYPE, Ashes.id("shattered"), Shattered.CODEC);
	}

	/** Lets a hammer do something to one more thing on the stone. */
	public static void crushes(final Item item, final Strike strike) {
		OTHERS.put(item, strike);
	}

	public static CrushedItem crushed(final Refinable mineral) {
		return CRUSHED.get(mineral);
	}

	/** What is left once the rock is gone. */
	public static Item clean(final Mineral mineral) {
		return switch (mineral) {
			case FLINT -> Items.FLINT;
			case NATIVE_COPPER -> Items.COPPER_NUGGET;
			case MALACHITE -> MALACHITE;
			case HEMATITE -> RED_OCHRE;
			case PYRITE -> PYRITE_CRYSTALS;
			case QUARTZ -> QUARTZ;
			case CALCITE -> CALCITE;
			case MICA -> MICA;
			case MAGNETITE -> MAGNETITE;
		};
	}

	/** A mineral in small bits. Some still have to be sorted from the rock, the others are easy to tell. */
	public static Item bits(final Mineral mineral) {
		Refinable refinable = Refinable.of(mineral);
		return refinable.isMixed() ? crushed(refinable) : clean(mineral);
	}

	/** Rock that fell to dust, with its traces. */
	public static DustItem dust(final Rock rock) {
		return DUST.get(rock);
	}

	/** Null for what is not worth striking: flint and obsidian are for knapping. */
	public static @Nullable Strike strike(final ItemStack stack) {
		for (Refinable mineral : Refinable.values()) {
			if (mineral.blows() > 0 && stack.is(GeologyBlocks.chunk(mineral.mineral()))) {
				return new Strike(1, mineral.blows(), bits(mineral.mineral()), PIECES);
			}
		}

		for (Rock rock : Rock.values()) {
			if (stack.is(GeologyBlocks.chunk(rock))) {
				return new Strike(1, Refinable.ROCK_BLOWS, dust(rock), PIECES);
			}
		}

		return OTHERS.get(stack.getItem());
	}
}
