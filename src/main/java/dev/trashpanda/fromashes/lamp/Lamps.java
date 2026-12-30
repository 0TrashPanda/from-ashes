package dev.trashpanda.fromashes.lamp;

import com.mojang.serialization.Codec;
import dev.trashpanda.fromashes.core.Ashes;
import dev.trashpanda.fromashes.core.AshesModule;
import net.fabricmc.fabric.api.object.builder.v1.block.entity.FabricBlockEntityTypeBuilder;
import net.minecraft.core.Registry;
import net.minecraft.core.component.DataComponentType;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.tags.TagKey;
import net.minecraft.util.ExtraCodecs;
import net.minecraft.world.item.Item;
import net.minecraft.world.level.block.entity.BlockEntityType;
import net.minecraft.world.level.block.sounds.BlockSoundSets;
import net.minecraft.world.level.block.state.BlockBehaviour;
import net.minecraft.world.level.material.PushReaction;

/** Light for the home: a bowl of fat with a wick. Dimmer than a torch, but it stays where it is and only wants fat now and then. */
public final class Lamps implements AshesModule {
	/** What burns on a wick, and keeps water out of leather. */
	static final TagKey<Item> FUEL = Ashes.itemTag("fat_or_wax");
	/** Burns shorter than the rest, and smokes. */
	static final TagKey<Item> SMOKY_FUEL = Ashes.itemTag("smoky_lamp_fuel");
	/** Ticks that the lamp can still burn, kept when you pick it up. An empty lamp has none. */
	public static final DataComponentType<Integer> LEFT = Registry.register(BuiltInRegistries.DATA_COMPONENT_TYPE, Ashes.id("lamp_fuel"),
		new DataComponentType.Builder<Integer>().persistent(ExtraCodecs.POSITIVE_INT).networkSynchronized(ByteBufCodecs.VAR_INT).build());
	/** How many of those ticks it will smoke, because raw fat is in it. */
	public static final DataComponentType<Integer> SMOKES = Registry.register(BuiltInRegistries.DATA_COMPONENT_TYPE, Ashes.id("lamp_smoke"),
		new DataComponentType.Builder<Integer>().persistent(ExtraCodecs.POSITIVE_INT).networkSynchronized(ByteBufCodecs.VAR_INT).build());
	/** Panes of mica around the flame, which keep the rain off it. */
	public static final DataComponentType<Boolean> SHADE = Registry.register(BuiltInRegistries.DATA_COMPONENT_TYPE, Ashes.id("lamp_shade"),
		new DataComponentType.Builder<Boolean>().persistent(Codec.BOOL).networkSynchronized(ByteBufCodecs.BOOL).build());
	static final TagKey<Item> PANES = Ashes.itemTag("lamp_panes");
	/** One for each side. */
	static final int SIDES = 4;
	/** A torch gives 14. */
	private static final int LIGHT = 11;

	public static final LampBlock LAMP = Ashes.block("fat_lamp", LampBlock::new,
		BlockBehaviour.Properties.of().noOcclusion().strength(0.3F).sound(BlockSoundSets.DECORATED_POT).pushReaction(PushReaction.POPPED)
			.lightLevel(state -> state.getValue(LampBlock.LIT) ? LIGHT : 0));

	public static final BlockEntityType<LampBlockEntity> LAMP_ENTITY = Registry.register(
		BuiltInRegistries.BLOCK_ENTITY_TYPE, Ashes.id("fat_lamp"), FabricBlockEntityTypeBuilder.create(LampBlockEntity::new, LAMP).build()
	);

	public static final LampItem LAMP_ITEM = Ashes.item("fat_lamp", properties -> new LampItem(LAMP, properties), new Item.Properties().useBlockDescriptionPrefix().stacksTo(16));

	@Override
	public void initialize() {
	}
}
