package dev.trashpanda.fromashes.cooking;

import dev.trashpanda.fromashes.core.Ashes;
import dev.trashpanda.fromashes.core.AshesModule;
import dev.trashpanda.fromashes.pottery.Pottery;
import dev.trashpanda.fromashes.pottery.Shape;
import dev.trashpanda.fromashes.refining.Refining;
import dev.trashpanda.fromashes.refining.Strike;
import net.fabricmc.fabric.api.particle.v1.FabricParticleTypes;
import net.fabricmc.fabric.api.object.builder.v1.block.entity.FabricBlockEntityTypeBuilder;
import net.minecraft.core.Registry;
import net.minecraft.core.component.DataComponentType;
import net.minecraft.core.particles.SimpleParticleType;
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

/** A pot over the fire: stews, clean water by the jug, tallow from fat, and salt from the sea. And bread, from grain that is ground and baked. */
public final class Cooking implements AshesModule {
	/** Things you would not eat as they are, but that belong in a stew. */
	static final TagKey<Item> INGREDIENTS = Ashes.itemTag("stew_ingredients");
	static final TagKey<Item> NOT_IN_STEW = Ashes.itemTag("not_in_stew");

	/** Melts out in the pot when nothing else is in it. */
	static final TagKey<Item> RENDERS = Ashes.itemTag("renders");
	/** Takes things out of hot liquid. */
	static final TagKey<Item> SCOOPS = Ashes.itemTag("scoops");

	static final DataComponentType<Stew> KIND = Registry.register(BuiltInRegistries.DATA_COMPONENT_TYPE, Ashes.id("stew"),
		new DataComponentType.Builder<Stew>().persistent(StringRepresentable.fromEnum(Stew::values))
			.networkSynchronized(ByteBufCodecs.VAR_INT.map(id -> Stew.values()[Math.floorMod(id, Stew.values().length)], Stew::ordinal)).build());

	/** Swells on hot liquid and bursts. Its speed is its colour. */
	public static final SimpleParticleType BUBBLE = Registry.register(BuiltInRegistries.PARTICLE_TYPE, Ashes.id("pot_bubble"), FabricParticleTypes.simple());
	public static final SimpleParticleType STEAM = Registry.register(BuiltInRegistries.PARTICLE_TYPE, Ashes.id("steam"), FabricParticleTypes.simple());

	public static final CookingPotBlock POT = Ashes.block("cooking_pot", CookingPotBlock::new,
		BlockBehaviour.Properties.of().noOcclusion().strength(0.6F).sound(BlockSoundSets.DECORATED_POT).pushReaction(PushReaction.IMMOVEABLE));
	public static final BlockEntityType<CookingPotBlockEntity> POT_ENTITY = Registry.register(
		BuiltInRegistries.BLOCK_ENTITY_TYPE, Ashes.id("cooking_pot"), FabricBlockEntityTypeBuilder.create(CookingPotBlockEntity::new, POT).build()
	);
	public static final BlockItem POT_ITEM = Ashes.item("cooking_pot", properties -> new BlockItem(POT, properties), new Item.Properties().useBlockDescriptionPrefix().stacksTo(16));
	public static final Item STEW = Ashes.item("stew", StewItem::new, new Item.Properties().stacksTo(1)
		.food(new FoodProperties.Builder().nutrition(6).saturationModifier(0.6F).build()).usingConvertsTo(Items.BOWL));
	public static final Item SALT = Ashes.item("salt", Item::new, new Item.Properties());

	/** A piece of melted fat that has set. Works wherever fat does, and never goes bad. */
	public static final Item TALLOW = Ashes.item("tallow", Item::new, new Item.Properties());
	public static final TallowCakeBlock TALLOW_CAKE = Ashes.block("tallow_cake", TallowCakeBlock::new,
		BlockBehaviour.Properties.of().noOcclusion().strength(0.3F).sound(BlockSoundSets.MUD).pushReaction(PushReaction.POPPED));
	public static final BlockItem TALLOW_CAKE_ITEM = Ashes.item("tallow_cake", properties -> new BlockItem(TALLOW_CAKE, properties), new Item.Properties().useBlockDescriptionPrefix().stacksTo(16));
	/** What does not melt. A campfire makes it crisp. */
	public static final Item FAT_SCRAPS = Ashes.item("fat_scraps", Item::new, new Item.Properties());
	public static final Item CRACKLINGS = Ashes.item("cracklings", Item::new, new Item.Properties()
		.food(new FoodProperties.Builder().nutrition(2).saturationModifier(0.6F).build()));
	/** Has holes in it, so what is solid stays on it. */
	public static final Item WOODEN_SPOON = Ashes.item("wooden_spoon", Item::new, new Item.Properties().stacksTo(1));

	/** Grain ground on a crushing stone. Dry, so it keeps like the grain does. */
	public static final Item FLOUR = Ashes.item("flour", Item::new, new Item.Properties());
	/** A campfire bakes it. */
	public static final Item DOUGH = Ashes.item("dough", Item::new, new Item.Properties());

	@Override
	public void initialize() {
		Registry.register(BuiltInRegistries.RECIPE_SERIALIZER, Ashes.id("mixing"), MixingRecipe.SERIALIZER);
		// As much as one bread takes.
		Refining.crushes(Items.WHEAT, new Strike(3, 2, FLOUR, 3));
		Pottery.becomes(Shape.POT, POT_ITEM);
	}
}
