package dev.trashpanda.fromashes.food;

import dev.trashpanda.fromashes.core.Ashes;
import dev.trashpanda.fromashes.core.AshesModule;
import net.minecraft.world.food.FoodProperties;
import net.minecraft.world.item.Item;
import net.minecraft.world.level.storage.loot.providers.number.ints.ContextIntProviders;

/** Food that goes off, and what a varied diet is good for. */
public final class Foods implements AshesModule {
	/** What every food turns into. A last resort, or compost. */
	public static final Item ROTTEN_FOOD = Ashes.item("rotten_food", Item::new, new Item.Properties()
		.food(new FoodProperties.Builder().nutrition(1).saturationModifier(0.0F).build())
		.compostable(ContextIntProviders.COMPOSTABLE_MEDIUM_HIGH));

	@Override
	public void initialize() {
		Spoiling.initialize();
		Diet.initialize();
	}
}
