package dev.trashpanda.fromashes.quarry;

import dev.trashpanda.fromashes.core.Ashes;
import dev.trashpanda.fromashes.core.AshesCreativeTab;
import dev.trashpanda.fromashes.core.AshesModule;
import dev.trashpanda.fromashes.material.MaterialItem;
import net.minecraft.world.item.Item;

/** Other ways into the rock than digging: slowly with hammer and chisel, or with fire and cold water. */
public final class Quarry implements AshesModule {
	/** Ground from a tough stone. Bone and shards do as well, but not for long. */
	public static final MaterialItem CHISEL = Ashes.item("chisel", MaterialItem::new, new Item.Properties().durability(48));

	@Override
	public void initialize() {
		AshesCreativeTab.variants(CHISEL, registries -> CHISEL.variants(registries, material -> material.toughness() >= 0.7F && material.hardness() >= 0.6F));
		Chiselling.register();
		FireSetting.register();
	}
}
