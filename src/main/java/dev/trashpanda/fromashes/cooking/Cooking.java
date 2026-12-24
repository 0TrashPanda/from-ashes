package dev.trashpanda.fromashes.cooking;

import dev.trashpanda.fromashes.core.Ashes;
import dev.trashpanda.fromashes.core.AshesModule;
import dev.trashpanda.fromashes.pottery.Pottery;
import dev.trashpanda.fromashes.pottery.Shape;
import net.fabricmc.fabric.api.object.builder.v1.block.entity.FabricBlockEntityTypeBuilder;
import net.minecraft.core.Registry;
import net.minecraft.core.component.DataComponentType;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.tags.TagKey;
import net.minecraft.util.StringRepresentable;
import net.minecraft.world.food.FoodProperties;
import net.minecraft.world.item.BlockItem;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.block.entity.BlockEntityType;
import net.minecraft.world.level.block.sounds.BlockSoundSets;
import net.minecraft.world.level.block.state.BlockBehaviour;
import net.minecraft.world.level.material.PushReaction;

/** A pot over the fire: stews, clean water by the jug, and salt from the sea. */
public final class Cooking implements AshesModule {
	/** Things you would not eat as they are, but that belong in a stew. */
	static final TagKey<Item> INGREDIENTS = Ashes.itemTag("stew_ingredients");
	static final TagKey<Item> NOT_IN_STEW = Ashes.itemTag("not_in_stew");

	static final DataComponentType<Stew> KIND = Registry.register(BuiltInRegistries.DATA_COMPONENT_TYPE, Ashes.id("stew"),
		new DataComponentType.Builder<Stew>().persistent(StringRepresentable.fromEnum(Stew::values))
			.networkSynchronized(ByteBufCodecs.VAR_INT.map(id -> Stew.values()[Math.floorMod(id, Stew.values().length)], Stew::ordinal)).build());

	public static final CookingPotBlock POT = Ashes.block("cooking_pot", CookingPotBlock::new,
		BlockBehaviour.Properties.of().noOcclusion().strength(0.6F).sound(BlockSoundSets.DECORATED_POT).pushReaction(PushReaction.IMMOVEABLE));
	public static final BlockEntityType<CookingPotBlockEntity> POT_ENTITY = Registry.register(
		BuiltInRegistries.BLOCK_ENTITY_TYPE, Ashes.id("cooking_pot"), FabricBlockEntityTypeBuilder.create(CookingPotBlockEntity::new, POT).build()
	);
	public static final BlockItem POT_ITEM = Ashes.item("cooking_pot", properties -> new BlockItem(POT, properties), new Item.Properties().useBlockDescriptionPrefix().stacksTo(16));
	public static final Item STEW = Ashes.item("stew", StewItem::new, new Item.Properties().stacksTo(1)
		.food(new FoodProperties.Builder().nutrition(6).saturationModifier(0.6F).build()).usingConvertsTo(Items.BOWL));
	public static final Item SALT = Ashes.item("salt", Item::new, new Item.Properties());

	@Override
	public void initialize() {
		Pottery.becomes(Shape.POT, POT_ITEM);
	}
}
