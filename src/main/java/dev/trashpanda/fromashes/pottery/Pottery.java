package dev.trashpanda.fromashes.pottery;

import dev.trashpanda.fromashes.core.Ashes;
import dev.trashpanda.fromashes.core.AshesModule;
import dev.trashpanda.fromashes.thirst.Drinking;
import net.fabricmc.fabric.api.event.player.UseBlockCallback;
import net.fabricmc.fabric.api.object.builder.v1.block.entity.FabricBlockEntityTypeBuilder;
import net.minecraft.core.Registry;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.tags.TagKey;
import net.minecraft.world.item.BlockItem;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.block.entity.BlockEntityType;
import net.minecraft.world.level.block.sounds.BlockSoundSets;
import net.minecraft.world.level.block.state.BlockBehaviour;
import net.minecraft.world.level.material.PushReaction;

import java.util.EnumMap;
import java.util.Map;

/** Pots from clay: build them up on the ground, let them dry, and fire them in a pit. */
public final class Pottery implements AshesModule {
	/** Wood that burns long enough. */
	static final TagKey<Item> FIRING_WOOD = Ashes.itemTag("firing_wood");

	/** Hard grains that keep clay open, so it dries fast and does not crack. */
	static final TagKey<Item> TEMPER = Ashes.itemTag("temper");

	public static final ClayWorkBlock CLAY_WORK = Ashes.block("clay_work", ClayWorkBlock::new,
		BlockBehaviour.Properties.of().noOcclusion().strength(0.3F).sound(BlockSoundSets.MUD).pushReaction(PushReaction.POPPED));
	public static final UnfiredBlock UNFIRED = Ashes.block("unfired_pottery", UnfiredBlock::new,
		BlockBehaviour.Properties.of().noOcclusion().strength(0.4F).sound(BlockSoundSets.PACKED_MUD).pushReaction(PushReaction.IMMOVEABLE)
			.lightLevel(state -> state.getValue(UnfiredBlock.LIT) ? 14 : 0));
	public static final FiredBlock FIRED = Ashes.block("fired_pottery", FiredBlock::new,
		BlockBehaviour.Properties.of().noOcclusion().strength(0.3F).sound(BlockSoundSets.DECORATED_POT).pushReaction(PushReaction.POPPED));
	public static final JarBlock JAR = Ashes.block("jar", JarBlock::new,
		BlockBehaviour.Properties.of().noOcclusion().strength(0.8F).sound(BlockSoundSets.DECORATED_POT).pushReaction(PushReaction.IMMOVEABLE));

	public static final BlockEntityType<UnfiredBlockEntity> UNFIRED_ENTITY = Registry.register(
		BuiltInRegistries.BLOCK_ENTITY_TYPE, Ashes.id("unfired_pottery"), FabricBlockEntityTypeBuilder.create(UnfiredBlockEntity::new, UNFIRED).build()
	);
	public static final BlockEntityType<JarBlockEntity> JAR_ENTITY = Registry.register(
		BuiltInRegistries.BLOCK_ENTITY_TYPE, Ashes.id("jar"), FabricBlockEntityTypeBuilder.create(JarBlockEntity::new, JAR).build()
	);

	private static final Map<Shape, Item> UNFIRED_ITEMS = new EnumMap<>(Shape.class);
	private static final Map<Shape, Item> RESULTS = new EnumMap<>(Shape.class);

	static {
		for (Shape shape : Shape.values()) {
			UNFIRED_ITEMS.put(shape, Ashes.item("unfired_" + shape.getSerializedName(), properties -> new UnfiredItem(shape, properties), new Item.Properties().stacksTo(16)));
		}

		becomes(Shape.BOWL, Items.BOWL);
		becomes(Shape.JUG, Drinking.JUG);
		becomes(Shape.JAR, Ashes.item("jar", properties -> new BlockItem(JAR, properties), new Item.Properties().useBlockDescriptionPrefix().stacksTo(16)));
	}

	@Override
	public void initialize() {
		UseBlockCallback.EVENT.register(ClayWorkBlock::begin);
	}

	/** Says what comes out of the fire. */
	public static void becomes(final Shape shape, final Item fired) {
		RESULTS.put(shape, fired);
	}

	public static Item unfired(final Shape shape) {
		return UNFIRED_ITEMS.get(shape);
	}

	public static Item fired(final Shape shape) {
		return RESULTS.get(shape);
	}
}
