package dev.trashpanda.fromashes.plants;

import dev.trashpanda.fromashes.core.Ashes;
import dev.trashpanda.fromashes.core.AshesModule;
import dev.trashpanda.fromashes.growing.Rhythm;
import dev.trashpanda.fromashes.growing.Stage;
import dev.trashpanda.fromashes.growing.YearlyPlantBlock;
import net.fabricmc.fabric.api.biome.v1.BiomeModifications;
import net.fabricmc.fabric.api.biome.v1.BiomeSelectors;
import net.minecraft.core.Registry;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.core.registries.Registries;
import net.minecraft.tags.BlockTags;
import net.minecraft.tags.TagKey;
import net.minecraft.world.food.FoodProperties;
import net.minecraft.world.item.BlockItem;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.sounds.BlockSoundSets;
import net.minecraft.world.level.block.state.BlockBehaviour;
import net.minecraft.world.level.levelgen.GenerationStep;
import net.minecraft.world.level.material.PushReaction;
import net.minecraft.world.level.storage.loot.providers.number.ints.ContextIntProviders;

import java.util.ArrayList;
import java.util.List;
import java.util.function.Function;

import static dev.trashpanda.fromashes.growing.Rhythm.from;

/** What grows wild and is good for something. Where, how rare and what it gives is all data; here is only when. */
public final class Plants implements AshesModule {
	/** Each has a biome tag and a placed feature with its own name. */
	private static final List<String> WILD = new ArrayList<>();

	// The wild forms of crops, which give a farmer the first ones to plant.
	public static final WildPlantBlock WILD_CARROTS = wild("wild_carrots");
	public static final WildPlantBlock WILD_POTATOES = wild("wild_potatoes");
	public static final WildPlantBlock WILD_BEETROOT = wild("wild_beetroot");

	/** Where the first grain comes from. A few seeds and hardly any bread, but enough to begin a field. */
	public static final YearlyPlantBlock WILD_WHEAT = yearly("wild_wheat", 15.0,
		Rhythm.of(from(0.3, Stage.GREEN), from(1.2, Stage.RIPE), from(2.4, Stage.RESTING)).between(3.0F, 26.0F));

	/** Tender in spring, and full of fibre at the end of summer. */
	public static final YearlyPlantBlock NETTLES = yearly("nettles", 14.0,
		Rhythm.of(from(0.1, Stage.YOUNG), from(1.0, Stage.GREEN), from(1.5, Stage.RIPE), from(3.0, Stage.RESTING)));
	/** The first fresh food of the year, and gone before summer. */
	public static final YearlyPlantBlock WILD_GARLIC = yearly("wild_garlic", 12.0,
		Rhythm.of(from(0.05, Stage.RIPE), from(0.8, Stage.RESTING)));
	public static final YearlyPlantBlock YARROW = yearly("yarrow", 14.0,
		Rhythm.of(from(0.3, Stage.GREEN), from(1.0, Stage.RIPE), from(3.0, Stage.RESTING)));
	/** Its hips stay on through the winter. */
	public static final YearlyPlantBlock WILD_ROSE = yearly("wild_rose", 14.0,
		Rhythm.of(from(0.3, Stage.GREEN), from(0.8, Stage.BLOOM), from(1.4, Stage.GREEN), from(2.2, Stage.RIPE), from(3.8, Stage.RESTING)));

	// Dye plants. In the wild and on a field they are the same, so nobody has to find them twice.
	public static final YearlyPlantBlock WOAD = dyePlant("woad", 15.0,
		Rhythm.of(from(0.3, Stage.GREEN), from(1.0, Stage.RIPE), from(2.0, Stage.RESTING)).between(3.0F, 20.0F));
	public static final YearlyPlantBlock WELD = dyePlant("weld", 15.0,
		Rhythm.of(from(0.4, Stage.GREEN), from(1.2, Stage.RIPE), from(2.2, Stage.RESTING)).between(5.0F, 24.0F));
	/** The red is in its roots, once the summer is over. */
	public static final YearlyPlantBlock MADDER = dyePlant("madder", 8.0,
		Rhythm.of(from(0.3, Stage.GREEN), from(2.0, Stage.RIPE), from(3.0, Stage.RESTING)).between(11.0F, 32.0F));

	public static final Item WOAD_LEAVES = gathered("woad_leaves");
	public static final Item WELD_STALKS = gathered("weld_stalks");
	public static final Item MADDER_ROOTS = gathered("madder_roots");

	public static final FruitTree APPLE = FruitTree.create("apple", 3, FruitTree.year(0.3, 0.8, 2.0, 3.0).between(3.0F, 18.0F));
	public static final FruitTree HAZEL = FruitTree.create("hazel", 3, FruitTree.year(0.1, 0.5, 2.0, 3.0).between(1.0F, 17.0F));

	public static final Item HAZELNUTS = food("hazelnuts", 2);

	/** They sting until they are cooked. */
	public static final Item NETTLE_TOPS = gathered("nettle_tops");
	public static final Item GARLIC_LEAVES = food("garlic_leaves", 1);
	public static final Item YARROW_FLOWERS = gathered("yarrow_flowers");
	public static final Item ROSE_HIPS = food("rose_hips", 1);
	/** Too bitter to eat before the water has drawn that out. */
	public static final Item ACORN = gathered("acorn");
	public static final Item WILLOW_BARK = gathered("willow_bark");

	@Override
	public void initialize() {
		for (String name : WILD) {
			BiomeModifications.addFeature(BiomeSelectors.tag(TagKey.create(Registries.BIOME, Ashes.id(name))), GenerationStep.Decoration.VEGETAL_DECORATION,
				Ashes.key(Registries.PLACED_FEATURE, name));
		}

		Registry.register(BuiltInRegistries.FOLIAGE_PLACER_TYPE, Ashes.id("round_crown"), RoundCrown.TYPE);
		Planting.initialize();
		Planting.grows(ACORN, Blocks.OAK_SAPLING);
		Planting.grows(Items.APPLE, APPLE.sapling());
		Planting.grows(HAZELNUTS, HAZEL.sapling());
	}

	/** @param name of its biome tag and its placed feature */
	static void growsWild(final String name) {
		WILD.add(name);
	}

	private static WildPlantBlock wild(final String name) {
		return grown(name, WildPlantBlock::new, plant());
	}

	private static YearlyPlantBlock yearly(final String name, final double height, final Rhythm rhythm) {
		return yearly(name, height, BlockTags.SUPPORTS_VEGETATION, rhythm);
	}

	private static YearlyPlantBlock yearly(final String name, final double height, final TagKey<Block> soil, final Rhythm rhythm) {
		return grown(name, properties -> new YearlyPlantBlock(properties, rhythm, soil, height), plant().randomTicks());
	}

	/** Its seeds are its item, as with vanilla's crops. */
	private static YearlyPlantBlock dyePlant(final String name, final double height, final Rhythm rhythm) {
		YearlyPlantBlock block = Ashes.block(name, properties -> new YearlyPlantBlock(properties, rhythm, BlockTags.SUPPORTS_VEGETATION, height), plant().randomTicks());
		Ashes.item(name + "_seeds", item -> new SeedItem(block, item), new Item.Properties().compostable(ContextIntProviders.COMPOSTABLE_LOW));
		growsWild(name);
		return block;
	}

	private static <B extends Block> B grown(final String name, final Function<BlockBehaviour.Properties, B> factory, final BlockBehaviour.Properties properties) {
		B block = Ashes.block(name, factory, properties);
		Ashes.item(name, item -> new BlockItem(block, item), new Item.Properties().useBlockDescriptionPrefix());
		growsWild(name);
		return block;
	}

	private static BlockBehaviour.Properties plant() {
		return BlockBehaviour.Properties.of().noCollision().instabreak().sound(BlockSoundSets.GRASS).pushReaction(PushReaction.POPPED);
	}

	private static Item gathered(final String name) {
		return Ashes.item(name, Item::new, new Item.Properties().compostable(ContextIntProviders.COMPOSTABLE_LOW));
	}

	private static Item food(final String name, final int nutrition) {
		return Ashes.item(name, Item::new, new Item.Properties().compostable(ContextIntProviders.COMPOSTABLE_LOW)
			.food(new FoodProperties.Builder().nutrition(nutrition).saturationModifier(0.3F).build()));
	}
}
