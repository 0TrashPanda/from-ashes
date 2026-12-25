package dev.trashpanda.fromashes.woods;

import dev.trashpanda.fromashes.core.Ashes;
import net.fabricmc.fabric.api.registry.FlammableBlockRegistry;
import net.minecraft.core.Direction;
import net.minecraft.core.Registry;
import net.minecraft.core.dispenser.DispenseBehaviorIds;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.core.registries.Registries;
import net.minecraft.resources.ResourceKey;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.MobCategory;
import net.minecraft.world.entity.vehicle.boat.AbstractBoat;
import net.minecraft.world.entity.vehicle.boat.Boat;
import net.minecraft.world.entity.vehicle.boat.ChestBoat;
import net.minecraft.world.item.BlockItem;
import net.minecraft.world.item.BoatItem;
import net.minecraft.world.item.DoubleHighBlockItem;
import net.minecraft.world.item.HangingSignItem;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.StandingAndWallBlockItem;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.ButtonBlock;
import net.minecraft.world.level.block.CeilingHangingSignBlock;
import net.minecraft.world.level.block.WallHangingSignBlock;
import net.minecraft.world.level.block.DoorBlock;
import net.minecraft.world.level.block.FenceBlock;
import net.minecraft.world.level.block.FenceGateBlock;
import net.minecraft.world.level.block.PressurePlateBlock;
import net.minecraft.world.level.block.RotatedPillarBlock;
import net.minecraft.world.level.block.ShelfBlock;
import net.minecraft.world.level.block.SlabBlock;
import net.minecraft.world.level.block.StairBlock;
import net.minecraft.world.level.block.StandingSignBlock;
import net.minecraft.world.level.block.TrapDoorBlock;
import net.minecraft.world.level.block.WallSignBlock;
import net.minecraft.world.level.block.entity.BlockEntityTypes;
import net.minecraft.world.level.block.state.BlockBehaviour;
import net.minecraft.world.level.block.state.properties.BlockSetType;
import net.minecraft.world.level.block.state.properties.WoodType;
import net.minecraft.world.level.material.MapColor;
import net.minecraft.world.level.storage.loot.providers.number.ints.ContextIntProvider;
import net.minecraft.world.level.storage.loot.providers.number.ints.ContextIntProviders;

import java.util.function.Function;
import java.util.function.Supplier;

/** Everything that is made of the wood of one tree. It behaves like vanilla's birch in every way; datagen writes its files after birch too. */
public final class Wood {
	private final String name;
	private final MapColor color;
	private final boolean slim;
	private final Block log;
	private final Block planks;
	private final EntityType<Boat> boat;
	private final EntityType<ChestBoat> chestBoat;

	Wood(final String name, final MapColor color, final MapColor bark, final boolean slim) {
		this.name = name;
		this.slim = slim;
		this.color = color;
		// Only the sign's edit screen looks for a file with this name, always among vanilla's.
		WoodType type = new WoodType("from_ashes_" + name, BlockSetType.DEFAULT_WOOD);

		this.log = this.log(name + "_log", like(Blocks.BIRCH_LOG)
			.mapColor(state -> state.getValue(RotatedPillarBlock.AXIS) == Direction.Axis.Y ? color : bark));
		this.solid(name + "_wood", RotatedPillarBlock::new, like(Blocks.BIRCH_WOOD).mapColor(bark), 5, 5);
		this.log("stripped_" + name + "_log", this.colored(Blocks.STRIPPED_BIRCH_LOG));
		this.solid("stripped_" + name + "_wood", RotatedPillarBlock::new, this.colored(Blocks.STRIPPED_BIRCH_WOOD), 5, 5);
		this.planks = this.solid(name + "_planks", Block::new, this.colored(Blocks.BIRCH_PLANKS), 5, 20);
		this.solid(name + "_slab", SlabBlock::new, this.colored(Blocks.BIRCH_SLAB), 5, 20);
		this.solid(name + "_stairs", properties -> new StairBlock(this.planks.defaultBlockState(), properties), this.colored(Blocks.BIRCH_STAIRS), 5, 20);
		this.solid(name + "_fence", FenceBlock::new, this.colored(Blocks.BIRCH_FENCE), 5, 20);
		this.solid(name + "_fence_gate", properties -> new FenceGateBlock(type, properties), this.colored(Blocks.BIRCH_FENCE_GATE), 5, 20);
		this.solid(name + "_trapdoor", properties -> new TrapDoorBlock(type.setType(), properties), this.colored(Blocks.BIRCH_TRAPDOOR), 0, 0);
		this.solid(name + "_pressure_plate", properties -> new PressurePlateBlock(type.setType(), properties), this.colored(Blocks.BIRCH_PRESSURE_PLATE), 0, 0);
		this.solid(name + "_button", properties -> new ButtonBlock(type.setType(), 30, properties), like(Blocks.BIRCH_BUTTON), 0, 0);

		Block door = Ashes.block(name + "_door", properties -> new DoorBlock(type.setType(), properties), this.colored(Blocks.BIRCH_DOOR));
		item(name + "_door", properties -> new DoubleHighBlockItem(door, properties), ContextIntProviders.COOKING_TIME_WOOD_ITEMS_LARGE);

		Block shelf = this.solid(name + "_shelf", ShelfBlock::new, this.colored(Blocks.BIRCH_SHELF), 30, 20);
		BlockEntityTypes.SHELF.addValidBlock(shelf);

		Block sign = Ashes.block(name + "_sign", properties -> new StandingSignBlock(type, properties), this.colored(Blocks.BIRCH_SIGN));
		Block wallSign = Ashes.block(name + "_wall_sign", properties -> new WallSignBlock(type, properties),
			this.colored(Blocks.BIRCH_WALL_SIGN).overrideLootTable(sign.getLootTable()).overrideDescription(sign.getDescriptionId()));
		item(name + "_sign", properties -> new StandingAndWallBlockItem(sign, wallSign, Direction.DOWN, properties.stacksTo(16)), ContextIntProviders.COOKING_TIME_WOOD_ITEMS_LARGE);
		BlockEntityTypes.SIGN.addValidBlock(sign);
		BlockEntityTypes.SIGN.addValidBlock(wallSign);

		Block hangingSign = Ashes.block(name + "_hanging_sign", properties -> new CeilingHangingSignBlock(type, properties), this.colored(Blocks.BIRCH_HANGING_SIGN));
		Block wallHangingSign = Ashes.block(name + "_wall_hanging_sign", properties -> new WallHangingSignBlock(type, properties),
			this.colored(Blocks.BIRCH_WALL_HANGING_SIGN).overrideLootTable(hangingSign.getLootTable()).overrideDescription(hangingSign.getDescriptionId()));
		item(name + "_hanging_sign", properties -> new HangingSignItem(hangingSign, wallHangingSign, properties.stacksTo(16)), ContextIntProviders.COOKING_TIME_HANGING_SIGNS);
		BlockEntityTypes.HANGING_SIGN.addValidBlock(hangingSign);
		BlockEntityTypes.HANGING_SIGN.addValidBlock(wallHangingSign);

		this.boat = this.boat("_boat", Boat::new);
		this.chestBoat = this.boat("_chest_boat", ChestBoat::new);
	}

	public String name() {
		return this.name;
	}

	/** Whether its trunk is thinner than a block. */
	public boolean slim() {
		return this.slim;
	}

	public Block log() {
		return this.log;
	}

	public Block planks() {
		return this.planks;
	}

	public EntityType<Boat> boat() {
		return this.boat;
	}

	public EntityType<ChestBoat> chestBoat() {
		return this.chestBoat;
	}

	private Block log(final String name, final BlockBehaviour.Properties properties) {
		return this.slim ? this.solid(name, SlimLogBlock::new, properties.noOcclusion(), 5, 5) : this.solid(name, RotatedPillarBlock::new, properties, 5, 5);
	}

	/** A block with an item. The numbers are how easily it catches fire and burns away, as in vanilla. */
	private Block solid(final String name, final Function<BlockBehaviour.Properties, Block> factory, final BlockBehaviour.Properties properties, final int catches, final int burns) {
		Block block = Ashes.block(name, factory, properties);
		item(name, itemProperties -> new BlockItem(block, itemProperties), name.endsWith("_slab") ? ContextIntProviders.COOKING_TIME_WOOD_SLABS
			: name.endsWith("_button") ? ContextIntProviders.COOKING_TIME_WOOD_ITEMS_SMALL : ContextIntProviders.COOKING_TIME_WOOD_BLOCKS);
		if (catches > 0) {
			FlammableBlockRegistry.getDefaultInstance().add(block, catches, burns);
		}

		return block;
	}

	private BlockBehaviour.Properties colored(final Block vanilla) {
		return like(vanilla).mapColor(this.color);
	}

	private static BlockBehaviour.Properties like(final Block vanilla) {
		return BlockBehaviour.Properties.ofFullCopy(vanilla);
	}

	private static void item(final String name, final Function<Item.Properties, Item> factory, final ResourceKey<ContextIntProvider> fuel) {
		Ashes.item(name, factory, new Item.Properties().useBlockDescriptionPrefix().cookingFuel(fuel));
	}

	private <B extends AbstractBoat> EntityType<B> boat(final String suffix, final BoatFactory<B> factory) {
		ResourceKey<EntityType<?>> key = Ashes.key(Registries.ENTITY_TYPE, this.name + suffix);
		ResourceKey<Item> itemKey = Ashes.key(Registries.ITEM, this.name + suffix);
		EntityType<B> boat = Registry.register(BuiltInRegistries.ENTITY_TYPE, key,
			EntityType.Builder.<B>of((type, level) -> factory.create(type, level, () -> BuiltInRegistries.ITEM.getValueOrThrow(itemKey)), MobCategory.MISC)
				.noLootTable().sized(1.375F, 0.5625F).eyeHeight(0.5625F).clientTrackingRange(10).build(key));
		Ashes.item(this.name + suffix, BoatItem::new, new Item.Properties().cookingFuel(ContextIntProviders.COOKING_TIME_BOATS).stacksTo(1).spawns(boat).dispensed(DispenseBehaviorIds.BOAT));
		return boat;
	}

	@FunctionalInterface
	private interface BoatFactory<B extends AbstractBoat> {
		B create(EntityType<B> type, Level level, Supplier<Item> item);
	}
}
