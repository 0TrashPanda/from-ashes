package dev.trashpanda.fromashes.kiln;

import dev.trashpanda.fromashes.core.Ashes;
import dev.trashpanda.fromashes.core.AshesModule;
import dev.trashpanda.fromashes.geology.GeologyBlocks;
import dev.trashpanda.fromashes.geology.Rock;
import dev.trashpanda.fromashes.pottery.Pottery;
import dev.trashpanda.fromashes.pottery.Shape;
import dev.trashpanda.fromashes.refining.Refining;
import net.fabricmc.fabric.api.object.builder.v1.block.entity.FabricBlockEntityTypeBuilder;
import net.minecraft.core.Registry;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.tags.ItemTags;
import net.minecraft.tags.TagKey;
import net.minecraft.world.item.BlockItem;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.block.entity.BlockEntityType;
import net.minecraft.world.level.block.sounds.BlockSoundSets;
import net.minecraft.world.level.block.state.BlockBehaviour;
import net.minecraft.world.level.material.PushReaction;
import org.jspecify.annotations.Nullable;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;

/** A fire with walls around it. It fires pots faster than a pit, and with charcoal and air it melts copper. */
public final class Kilns implements AshesModule {
	static final TagKey<Item> WOOD = ItemTags.LOGS_THAT_BURN;
	static final TagKey<Item> CHARCOAL = ItemTags.COALS;

	public static final KilnBlock KILN = Ashes.block("kiln", KilnBlock::new,
		BlockBehaviour.Properties.of().noOcclusion().strength(2.0F, 4.0F).sound(BlockSoundSets.PACKED_MUD).pushReaction(PushReaction.IMMOVEABLE)
			.lightLevel(state -> state.getValue(KilnBlock.LIT) ? 13 : 0));
	public static final BlockEntityType<KilnBlockEntity> KILN_ENTITY = Registry.register(
		BuiltInRegistries.BLOCK_ENTITY_TYPE, Ashes.id("kiln"), FabricBlockEntityTypeBuilder.create(KilnBlockEntity::new, KILN).build()
	);

	public static final Item KILN_ITEM = Ashes.item("kiln", properties -> new BlockItem(KILN, properties), new Item.Properties().useBlockDescriptionPrefix().stacksTo(16));
	public static final BlowpipeItem BLOWPIPE = Ashes.item("blowpipe", BlowpipeItem::new, new Item.Properties().stacksTo(1));

	private static final List<Firing> FIRINGS = new ArrayList<>();

	@Override
	public void initialize() {
		for (Shape shape : Shape.values()) {
			fires(new Firing(Pottery.unfired(shape), 1, KilnFire.CLAY_HARDENS, 3_000, Pottery.fired(shape), 1));
		}

		fires(new Firing(Items.CLAY_BALL, 8, KilnFire.CLAY_HARDENS, 3_000, Items.BRICK, 8));
		fires(new Firing(Items.CLAY, 4, KilnFire.CLAY_HARDENS, 3_000, Items.TERRACOTTA, 4));
		// Two bits or two pieces of dust are as much as a chunk.
		fires(new Firing(GeologyBlocks.chunk(Rock.LIMESTONE), 4, KilnFire.LIME_BURNS, 3_000, Refining.LIME, 4));
		fires(new Firing(Refining.dust(Rock.LIMESTONE), 8, KilnFire.LIME_BURNS, 3_000, Refining.LIME, 4));
		fires(new Firing(Refining.CALCITE, 8, KilnFire.LIME_BURNS, 3_000, Refining.LIME, 4));
		// The sulphur goes up in smoke and leaves the iron, as red as ochre.
		fires(new Firing(Refining.PYRITE_CRYSTALS, 8, KilnFire.CLAY_HARDENS, 3_000, Refining.RED_OCHRE, 4));
		fires(new Firing(Items.COPPER_NUGGET, 9, KilnFire.COPPER_MELTS, 800, Items.COPPER_INGOT, 1));
		fires(new Firing(Refining.MALACHITE, 9, KilnFire.COPPER_MELTS, 800, Items.COPPER_INGOT, 1));
	}

	/** For later ages and other modules. */
	public static void fires(final Firing firing) {
		FIRINGS.add(firing);
	}

	/** Pots stand upright. Only a fired bowl is vanilla's flat picture. */
	public static boolean stands(final ItemStack stack) {
		return Arrays.stream(Shape.values()).anyMatch(shape -> stack.is(Pottery.unfired(shape)) || shape != Shape.BOWL && stack.is(Pottery.fired(shape)));
	}

	public static @Nullable Firing firing(final ItemStack stack) {
		return FIRINGS.stream().filter(firing -> stack.is(firing.from())).findFirst().orElse(null);
	}
}
