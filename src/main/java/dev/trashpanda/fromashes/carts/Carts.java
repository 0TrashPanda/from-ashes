package dev.trashpanda.fromashes.carts;

import dev.trashpanda.fromashes.core.Ashes;
import dev.trashpanda.fromashes.core.AshesModule;
import net.fabricmc.fabric.api.event.lifecycle.v1.ServerEntityEvents;
import net.fabricmc.fabric.api.event.player.PlayerBlockBreakEvents;
import net.fabricmc.fabric.api.event.player.UseBlockCallback;
import net.minecraft.core.Registry;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.core.registries.Registries;
import net.minecraft.tags.TagKey;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.MobCategory;
import net.minecraft.world.flag.FeatureFlags;
import net.minecraft.world.inventory.MenuType;
import net.minecraft.world.item.Item;
import net.minecraft.world.level.block.RailBlock;
import net.minecraft.world.level.block.sounds.BlockSoundSets;
import net.minecraft.world.level.block.state.BlockBehaviour;
import net.minecraft.world.level.material.PushReaction;

/** Hauling: wooden carts and the rails they run on. */
public final class Carts implements AshesModule {
	/** What two carts can be tied together with. */
	public static final TagKey<Item> ROPES = Ashes.itemTag("ties_carts");

	public static final EntityType<MineCart> CART = Registry.register(BuiltInRegistries.ENTITY_TYPE, Ashes.id("mine_cart"),
		EntityType.Builder.<MineCart>of(MineCart::new, MobCategory.MISC).noLootTable().sized(0.98F, 0.8F).clientTrackingRange(8)
			.build(Ashes.key(Registries.ENTITY_TYPE, "mine_cart")));
	public static final MenuType<CartMenu> MENU = Registry.register(BuiltInRegistries.MENU, Ashes.id("mine_cart"), new MenuType<>(CartMenu::new, FeatureFlags.VANILLA_SET));
	public static final Item CART_ITEM = Ashes.item("mine_cart", MineCartItem::new, new Item.Properties().stacksTo(1));

	/** Two beams of split wood on sleepers. Carts are slow on them and do not roll far. Iron rails come much later. */
	public static final RailBlock WOODEN_RAIL = Ashes.block("wooden_rail", RailBlock::new,
		BlockBehaviour.Properties.of().noCollision().strength(0.3F).sound(BlockSoundSets.WOOD).pushReaction(PushReaction.PUSH));
	public static final Item WOODEN_RAIL_ITEM = Ashes.item("wooden_rail", properties -> new RailItem(WOODEN_RAIL, properties), new Item.Properties().useBlockDescriptionPrefix());

	@Override
	public void initialize() {
		UseBlockCallback.EVENT.register(RailLaying::extend);
		PlayerBlockBreakEvents.BEFORE.register(RailLaying::lift);
		ServerEntityEvents.ENTITY_LOAD.register((entity, level) -> {
			if (entity instanceof MineCart cart) {
				// The other half of a train may load a little later, and then it draws the ropes.
				cart.loaded(level);
				level.getEntitiesOfClass(MineCart.class, cart.getBoundingBox().inflate(4.0)).forEach(near -> near.loaded(level));
			}
		});
	}
}
