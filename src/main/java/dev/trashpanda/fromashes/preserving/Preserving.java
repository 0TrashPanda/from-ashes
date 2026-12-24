package dev.trashpanda.fromashes.preserving;

import dev.trashpanda.fromashes.core.Ashes;
import dev.trashpanda.fromashes.core.AshesModule;
import dev.trashpanda.fromashes.core.ConsumeEvents;
import dev.trashpanda.fromashes.food.Spoiling;
import dev.trashpanda.fromashes.thirst.Thirst;
import net.fabricmc.fabric.api.object.builder.v1.block.entity.FabricBlockEntityTypeBuilder;
import net.minecraft.core.Registry;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.tags.TagKey;
import net.minecraft.world.food.FoodProperties;
import net.minecraft.world.item.BlockItem;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.block.entity.BlockEntityType;
import net.minecraft.world.level.block.sounds.BlockSoundSets;
import net.minecraft.world.level.block.state.BlockBehaviour;
import net.minecraft.world.level.material.PushReaction;

import java.util.ArrayList;
import java.util.List;

/** Food for the winter: dried, smoked or salted. */
public final class Preserving implements AshesModule {
	public static final RackBlock RACK = Ashes.block("drying_rack", RackBlock::new,
		BlockBehaviour.Properties.of().noOcclusion().strength(0.6F).sound(BlockSoundSets.WOOD).pushReaction(PushReaction.IMMOVEABLE));
	public static final BlockEntityType<RackBlockEntity> RACK_ENTITY = Registry.register(
		BuiltInRegistries.BLOCK_ENTITY_TYPE, Ashes.id("drying_rack"), FabricBlockEntityTypeBuilder.create(RackBlockEntity::new, RACK).build()
	);
	public static final BlockItem RACK_ITEM = Ashes.item("drying_rack", properties -> new BlockItem(RACK, properties), new Item.Properties().useBlockDescriptionPrefix());

	public static final Item DRIED_MEAT = food("dried_meat", 5);
	public static final Item SMOKED_MEAT = food("smoked_meat", 7);
	public static final Item DRIED_FISH = food("dried_fish", 4);
	public static final Item SMOKED_FISH = food("smoked_fish", 5);
	public static final Item DRIED_FRUIT = food("dried_fruit", 3);
	/** Safe to eat at once, but you pay for it in water. */
	public static final Item SALTED_MEAT = food("salted_meat", 5);
	public static final Item SALTED_FISH = food("salted_fish", 4);

	private static final float SALT_DRIES = -2.0F;
	private static final List<Change> CHANGES = new ArrayList<>();

	@Override
	public void initialize() {
		Registry.register(BuiltInRegistries.RECIPE_SERIALIZER, Ashes.id("salting"), SaltingRecipe.SERIALIZER);
		dries("dries/meat", DRIED_MEAT, SMOKED_MEAT);
		dries("dries/fish", DRIED_FISH, SMOKED_FISH);
		dries("dries/fruit", DRIED_FRUIT, DRIED_FRUIT);
		dries("dries/kelp", Items.DRIED_KELP, Items.DRIED_KELP);
		ConsumeEvents.CONSUMED.register((player, stack) -> {
			if (stack.is(SALTED_MEAT) || stack.is(SALTED_FISH)) {
				Thirst.add(player, SALT_DRIES);
			}
		});
	}

	/** Lets something hang on a rack. The tag says what, the items what becomes of it in the air and in smoke. */
	public static void dries(final String tag, final Item dried, final Item smoked) {
		CHANGES.add(new Change(Ashes.itemTag(tag), dried, smoked));
	}

	static boolean canHang(final ItemStack stack) {
		return CHANGES.stream().anyMatch(change -> stack.is(change.from()));
	}

	static ItemStack result(final ItemStack hung, final boolean smoked) {
		return CHANGES.stream().filter(change -> hung.is(change.from())).findFirst()
			.map(change -> Spoiling.keepAge(hung, new ItemStack(smoked ? change.smoked() : change.dried()))).orElse(hung);
	}

	private static Item food(final String name, final int nutrition) {
		return Ashes.item(name, Item::new, new Item.Properties().food(new FoodProperties.Builder().nutrition(nutrition).saturationModifier(0.7F).build()));
	}

	private record Change(TagKey<Item> from, Item dried, Item smoked) {
	}
}
