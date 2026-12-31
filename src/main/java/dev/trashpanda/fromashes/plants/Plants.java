package dev.trashpanda.fromashes.plants;

import dev.trashpanda.fromashes.cooking.Cooking;
import dev.trashpanda.fromashes.core.Ashes;
import dev.trashpanda.fromashes.core.AshesModule;
import dev.trashpanda.fromashes.growing.Rhythm;
import dev.trashpanda.fromashes.growing.Stage;
import dev.trashpanda.fromashes.growing.YearlyPlantBlock;
import dev.trashpanda.fromashes.preserving.Preserving;
import dev.trashpanda.fromashes.refining.Refining;
import dev.trashpanda.fromashes.refining.Strike;
import net.fabricmc.fabric.api.biome.v1.BiomeModifications;
import net.fabricmc.fabric.api.biome.v1.BiomeSelectors;
import net.fabricmc.fabric.api.biome.v1.ModificationPhase;
import net.fabricmc.fabric.api.registry.FlammableBlockRegistry;
import net.minecraft.core.Registry;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.core.registries.Registries;
import net.minecraft.resources.Identifier;
import net.minecraft.resources.ResourceKey;
import net.minecraft.tags.BlockTags;
import net.minecraft.tags.TagKey;
import net.minecraft.world.food.FoodProperties;
import net.minecraft.world.item.BlockItem;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.SlabBlock;
import net.minecraft.world.level.block.StairBlock;
import net.minecraft.world.level.block.sounds.BlockSoundSets;
import net.minecraft.world.level.block.state.BlockBehaviour;
import net.minecraft.world.level.levelgen.GenerationStep;
import net.minecraft.world.level.material.MapColor;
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
	/** Sand, gravel, bare rock and snow as well as earth. */
	private static final TagKey<Block> POOR_GROUND = Ashes.blockTag("poor_ground");
	private static final List<String> OUT_OF_PLACE = List.of("patch_pumpkin", "patch_melon", "patch_melon_sparse",
		"patch_sugar_cane", "patch_sugar_cane_swamp", "patch_sugar_cane_desert", "patch_sugar_cane_badlands");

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
	public static final YearlyPlantBlock WOAD = sown("woad", 15.0,
		Rhythm.of(from(0.3, Stage.GREEN), from(1.0, Stage.RIPE), from(2.0, Stage.RESTING)).between(3.0F, 20.0F));
	public static final YearlyPlantBlock WELD = sown("weld", 15.0,
		Rhythm.of(from(0.4, Stage.GREEN), from(1.2, Stage.RIPE), from(2.2, Stage.RESTING)).between(5.0F, 24.0F));
	/** The red is in its roots, once the summer is over. */
	public static final YearlyPlantBlock MADDER = sown("madder", 8.0,
		Rhythm.of(from(0.3, Stage.GREEN), from(2.0, Stage.RIPE), from(3.0, Stage.RESTING)).between(11.0F, 32.0F));

	public static final Item WOAD_LEAVES = gathered("woad_leaves");
	public static final Item WELD_STALKS = gathered("weld_stalks");
	public static final Item MADDER_ROOTS = gathered("madder_roots");

	/** Grows on cliffs and dunes, and is picked in the snow. */
	public static final YearlyPlantBlock KALE = sown("kale", 12.0, POOR_GROUND,
		Rhythm.of(from(0.0, Stage.RESTING), from(0.5, Stage.GREEN), from(2.3, Stage.RIPE)).between(-10.0F, 16.0F));

	// The cold land. Two of these are green all winter, and the moss is there when nothing else is.
	public static final YearlyPlantBlock BILBERRY = yearly("bilberry", 9.0,
		Rhythm.of(from(0.2, Stage.GREEN), from(0.5, Stage.BLOOM), from(0.9, Stage.GREEN), from(1.5, Stage.RIPE), from(2.3, Stage.RESTING)).between(-20.0F, 14.0F));
	public static final YearlyPlantBlock LINGONBERRY = yearly("lingonberry", 6.0,
		Rhythm.of(from(0.0, Stage.GREEN), from(2.0, Stage.RIPE)).between(-20.0F, 13.0F));
	/** Can be cut all through the year, and is purple at the end of summer. */
	public static final YearlyPlantBlock HEATHER = yearly("heather", 11.0, POOR_GROUND,
		Rhythm.of(from(0.0, Stage.GREEN), from(0.2, Stage.YOUNG), from(1.4, Stage.RIPE), from(2.3, Stage.YOUNG)).between(-20.0F, 13.0F));
	public static final YearlyPlantBlock ICELAND_MOSS = yearly("iceland_moss", 5.0, POOR_GROUND,
		Rhythm.of(from(0.0, Stage.GREEN), from(0.3, Stage.RIPE)).between(-30.0F, 11.0F));

	// What blooms when nothing else does. Each can be picked for its colour or planted elsewhere.
	/** Up before the snow is gone, and gone itself when spring has come. */
	public static final YearlyPlantBlock SNOWDROP = yearly("snowdrop", 12.0,
		Rhythm.of(from(0.35, Stage.RESTING), from(3.0, Stage.GREEN), from(3.4, Stage.RIPE)).between(-2.0F, 14.0F));
	public static final YearlyPlantBlock WINTER_ACONITE = yearly("winter_aconite", 8.0,
		Rhythm.of(from(0.4, Stage.RESTING), from(3.2, Stage.GREEN), from(3.6, Stage.RIPE)).between(3.0F, 16.0F));
	/** Green all year, and in bloom from the first frost to the thaw. */
	public static final YearlyPlantBlock CHRISTMAS_ROSE = yearly("christmas_rose", 10.0,
		Rhythm.of(from(0.3, Stage.GREEN), from(2.9, Stage.RIPE)).between(1.0F, 15.0F));

	// The hot land. The prickly pear is vanilla's cactus flower in summer.
	public static final YearlyPlantBlock ALOE = yearly("aloe", 12.0, BlockTags.SUPPORTS_DRY_VEGETATION,
		Rhythm.of(from(0.0, Stage.GREEN), from(0.2, Stage.RIPE)).between(10.0F, 100.0F));

	/** At the water. The strength is in the roots once the leaves are dry. */
	public static final YearlyPlantBlock CATTAIL = yearly("cattail", 16.0,
		Rhythm.of(from(0.0, Stage.RESTING), from(0.3, Stage.GREEN), from(1.1, Stage.BLOOM), from(2.0, Stage.RIPE)).between(-5.0F, 100.0F));

	/** Where it is too cold for sugar cane. It is cut when it is dry, in autumn and winter, and comes up again from its roots. */
	public static final ReedBlock COMMON_REED = grown("common_reed", properties -> new ReedBlock(properties,
		Rhythm.of(from(0.0, Stage.RIPE), from(0.35, Stage.GREEN), from(1.6, Stage.BLOOM), from(2.2, Stage.RIPE)).between(-12.0F, 17.0F)), plant().randomTicks());
	public static final Item REEDS = gathered("reeds");
	public static final Block THATCH = thatch("thatch", Block::new);
	public static final Block THATCH_STAIRS = thatch("thatch_stairs", properties -> new StairBlock(THATCH.defaultBlockState(), properties));
	public static final Block THATCH_SLAB = thatch("thatch_slab", SlabBlock::new);

	// The jungle, where nothing ever rests.
	/** Several bunches a year. Its leaves are as long as a man. */
	public static final YearlyPlantBlock BANANA_PLANT = yearly("banana_plant", 30.0,
		Rhythm.of(from(0.0, Stage.RIPE), from(0.6, Stage.GREEN), from(1.1, Stage.BLOOM), from(1.6, Stage.RIPE), from(2.4, Stage.GREEN), from(3.1, Stage.BLOOM), from(3.6, Stage.RIPE)).between(17.0F, 100.0F));
	/** At the water. Its root burns the mouth until it is baked. */
	public static final YearlyPlantBlock TARO = yearly("taro", 14.0,
		Rhythm.of(from(0.0, Stage.GREEN), from(0.4, Stage.RIPE), from(1.9, Stage.GREEN), from(2.4, Stage.RIPE)).between(16.0F, 100.0F));
	public static final RattanBlock RATTAN = grown("rattan", RattanBlock::new, plant().randomTicks().strength(0.4F));
	public static final Item BANANAS = food("bananas", 4);
	public static final Item BANANA_LEAVES = gathered("banana_leaves");
	public static final Item TARO_ROOT = gathered("taro_root");
	public static final Item TARO_LEAVES = gathered("taro_leaves");
	public static final Item BAKED_TARO = Ashes.item("baked_taro", Item::new, new Item.Properties().food(new FoodProperties.Builder().nutrition(5).saturationModifier(0.6F).build()));

	public static final Item BILBERRIES = food("bilberries", 2);
	public static final Item LINGONBERRIES = food("lingonberries", 1);
	public static final Item HEATHER_TWIGS = gathered("heather_twigs");
	public static final Item MOSS = gathered("moss_handful");
	public static final Item PRICKLY_PEAR = food("prickly_pear", 3);
	public static final Item ALOE_LEAF = food("aloe_leaf", 1);
	public static final Item CATTAIL_ROOTS = food("cattail_roots", 2);
	/** Cut from any tulip. Nobody eats it who has something better. */
	public static final Item TULIP_BULB = food("tulip_bulb", 1);
	public static final Item CATTAIL_FLUFF = gathered("cattail_fluff");
	/** Dried meat, fat and berries. The food for a long way. */
	public static final Item PEMMICAN = Ashes.item("pemmican", Item::new, new Item.Properties().food(new FoodProperties.Builder().nutrition(9).saturationModifier(0.9F).build()));

	// On a field these are crops like wheat. The wild ones are thin, and only give a farmer the first seeds.
	public static final Item BARLEY = crop("barley", new Item.Properties());
	public static final Item MILLET = crop("millet", new Item.Properties());
	public static final Item PEAS = crop("peas", new Item.Properties().food(raw(1)));
	public static final Item LENTILS = crop("lentils", new Item.Properties());
	/** Poisonous until it is baked. */
	public static final Item YAM = crop("yam", new Item.Properties());
	public static final YearlyPlantBlock WILD_BARLEY = yearly("wild_barley", 12.0,
		Rhythm.of(from(0.2, Stage.GREEN), from(1.1, Stage.RIPE), from(2.3, Stage.RESTING)).between(-2.0F, 13.0F));
	public static final YearlyPlantBlock WILD_MILLET = yearly("wild_millet", 15.0,
		Rhythm.of(from(0.4, Stage.GREEN), from(1.2, Stage.RIPE), from(2.4, Stage.RESTING)).between(10.0F, 100.0F));
	public static final YearlyPlantBlock WILD_PEAS = yearly("wild_peas", 14.0,
		Rhythm.of(from(0.1, Stage.GREEN), from(0.6, Stage.BLOOM), from(1.0, Stage.RIPE), from(1.7, Stage.RESTING)).between(3.0F, 18.0F));
	public static final YearlyPlantBlock WILD_LENTILS = yearly("wild_lentils", 8.0, POOR_GROUND,
		Rhythm.of(from(0.1, Stage.GREEN), from(0.6, Stage.BLOOM), from(1.0, Stage.RIPE), from(1.8, Stage.RESTING)).between(10.0F, 100.0F));
	/** Dug up, like the other wild roots. It has no season. */
	public static final WildPlantBlock WILD_YAM = wild("wild_yam");

	public static final Item KALE_LEAVES = food("kale", 2);
	/** Hard as stone, and good for the stew in winter. */
	public static final Item DRIED_PEAS = gathered("dried_peas");
	public static final Item BAKED_YAM = Ashes.item("baked_yam", Item::new, new Item.Properties().food(new FoodProperties.Builder().nutrition(6).saturationModifier(0.6F).build()));

	public static final FruitTree APPLE = FruitTree.create("apple", 3, FruitTree.year(0.3, 0.8, 2.0, 3.0).between(3.0F, 18.0F));
	public static final FruitTree HAZEL = FruitTree.create("hazel", 3, FruitTree.year(0.1, 0.5, 2.0, 3.0).between(1.0F, 17.0F));

	/** Stands tall and narrow. */
	public static final FruitTree PEAR = FruitTree.create("pear", 3, FruitTree.year(0.25, 0.7, 1.8, 2.8).between(4.0F, 19.0F));
	/** The first fruit of the year, and soon gone. */
	public static final FruitTree CHERRY = FruitTree.create("cherry", 3, FruitTree.year(0.2, 0.6, 1.0, 1.7).between(4.0F, 18.0F));
	public static final FruitTree PLUM = FruitTree.create("plum", 3, FruitTree.year(0.2, 0.6, 1.6, 2.2).between(4.0F, 20.0F));
	public static final FruitTree WALNUT = FruitTree.create("walnut", 4, FruitTree.year(0.4, 0.8, 2.1, 3.0).between(8.0F, 24.0F));
	// The warm land.
	public static final FruitTree FIG = FruitTree.create("fig", 3, FruitTree.year(0.2, 0.6, 1.5, 2.3).between(12.0F, 32.0F));
	/** Picked when the other trees are bare. */
	public static final FruitTree OLIVE = FruitTree.evergreen("olive", 3, FruitTree.year(0.7, 1.2, 2.6, 3.7).between(13.0F, 32.0F), BlockTags.SUPPORTS_VEGETATION);
	public static final FruitTree DATE = FruitTree.evergreen("date", 3, FruitTree.year(0.3, 0.9, 2.0, 2.9).between(17.0F, 100.0F), BlockTags.SUPPORTS_DRY_VEGETATION);

	/** The oak of warm land. Its acorns are sweet, and need no water to draw the bitterness out. */
	public static final FruitTree HOLM_OAK = FruitTree.evergreen("holm_oak", 5, FruitTree.year(0.5, 1.0, 2.1, 3.1).between(11.0F, 28.0F), BlockTags.SUPPORTS_VEGETATION);
	/** Its leaves smell so strongly that moths and beetles keep away. */
	public static final FruitTree LAUREL = FruitTree.evergreen("laurel", 3, FruitTree.year(0.2, 0.7, 2.0, 3.3).between(12.0F, 28.0F), BlockTags.SUPPORTS_VEGETATION);

	// The trees of the forest. They bear nothing worth picking, but each has its own wood.
	/** Where nothing else will grow: on sand and gravel, and far in the north. */
	public static final ForestTree PINE = ForestTree.evergreen("pine", 0xFF7FA56E, POOR_GROUND);
	public static final ForestTree BEECH = ForestTree.create("beech", 0xFF6BA645, 0xFFD08443);
	public static final ForestTree ASH = ForestTree.create("ash", 0xFF92BC5C, 0xFFE8DA66);
	public static final ForestTree WILLOW = ForestTree.create("willow", 0xFFAFD46A, 0xFFE4D25C);
	/** What makes it a weeping willow. */
	public static final WeepingTwigsBlock WEEPING_TWIGS = Ashes.block("weeping_twigs", properties -> new WeepingTwigsBlock(properties, WILLOW::leaves), plant().randomTicks());
	/** The linden, not the fruit. */
	public static final ForestTree LIME = ForestTree.create("lime", 0xFF86C250, 0xFFF0D44E);
	public static final ForestTree MAPLE = ForestTree.create("maple", 0xFF62A548, 0xFFE0602F);
	/** Drops its leaves while they are still almost green. */
	public static final ForestTree ALDER = ForestTree.create("alder", 0xFF52894A, 0xFF87904C);
	public static final ForestTree YEW = ForestTree.evergreen("yew", 0xFF4A7546, BlockTags.SUPPORTS_VEGETATION);
	/** Black at its heart. Rare, and alone between the giants of the jungle. */
	public static final ForestTree EBONY = ForestTree.evergreen("ebony", 0xFF3F7A35, BlockTags.SUPPORTS_VEGETATION);

	public static final Item HAZELNUTS = food("hazelnuts", 2);
	public static final Item PEARS = food("pear", 4);
	public static final Item CHERRIES = food("cherries", 2);
	public static final Item PLUMS = food("plum", 3);
	public static final Item WALNUTS = food("walnuts", 3);
	/** They stain hands and cloth brown. */
	public static final Item WALNUT_HULLS = gathered("walnut_hulls");
	public static final Item FIGS = food("fig", 3);
	/** Bitter until salt has drawn that out. */
	public static final Item OLIVES = gathered("olives");
	public static final Item SALTED_OLIVES = food("salted_olives", 3);
	/** Beaten out of olives, nuts or seeds. For a lamp. */
	public static final Item OIL = Ashes.item("oil", Item::new, new Item.Properties().craftRemainder(Items.BOWL).stacksTo(16));
	public static final Item DATES = food("dates", 4);
	public static final Item SWEET_ACORNS = food("sweet_acorns", 2);
	public static final Item LAUREL_SPRIG = gathered("laurel_sprig");
	/** Bitter, but full of oil. */
	public static final Item LAUREL_BERRIES = gathered("laurel_berries");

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
		growsWild("shore_pines");
		growsWild("ebony_trees");
		// Vanilla's are in every climate. Ours stand where they could live.
		List.of("pumpkins", "melons", "sugar_canes").forEach(Plants::growsWild);
		BiomeModifications.create(Ashes.id("plants_where_they_belong")).add(ModificationPhase.REMOVALS, BiomeSelectors.all(), context ->
			OUT_OF_PLACE.forEach(name -> context.getGenerationSettings().removeFeature(ResourceKey.create(Registries.PLACED_FEATURE, Identifier.withDefaultNamespace(name)))));
		List.of(THATCH, THATCH_STAIRS, THATCH_SLAB).forEach(thatch -> FlammableBlockRegistry.getDefaultInstance().add(thatch, 60, 60));
		FlammableBlockRegistry.getDefaultInstance().add(WEEPING_TWIGS, 60, 100);
		for (String name : WILD) {
			BiomeModifications.addFeature(BiomeSelectors.tag(TagKey.create(Registries.BIOME, Ashes.id(name))), GenerationStep.Decoration.VEGETAL_DECORATION,
				Ashes.key(Registries.PLACED_FEATURE, name));
		}

		Registry.register(BuiltInRegistries.FOLIAGE_PLACER_TYPE, Ashes.id("round_crown"), RoundCrown.TYPE);
		Registry.register(BuiltInRegistries.FOLIAGE_PLACER_TYPE, Ashes.id("palm_crown"), PalmCrown.TYPE);
		Registry.register(BuiltInRegistries.TREE_DECORATOR_TYPE, Ashes.id("hanging_twigs"), HangingTwigs.TYPE);
		Registry.register(BuiltInRegistries.TREE_DECORATOR_TYPE, Ashes.id("weeping_twigs"), WeepingTwigs.TYPE);
		Registry.register(BuiltInRegistries.FEATURE_TYPE, Ashes.id("mixed_trees"), MixedTrees.CODEC);
		Registry.register(BuiltInRegistries.TRUNK_PLACER_TYPE, Ashes.id("limbed_trunk"), LimbedTrunk.TYPE);
		Registry.register(BuiltInRegistries.FOLIAGE_PLACER_TYPE, Ashes.id("tiered_crown"), TieredCrown.TYPE);
		Refining.crushes(BARLEY, new Strike(3, 2, Cooking.FLOUR, 3));
		Refining.crushes(MILLET, new Strike(3, 2, Cooking.FLOUR, 3));
		Refining.crushes(SWEET_ACORNS, new Strike(3, 2, Cooking.FLOUR, 3));
		Refining.crushes(TARO_ROOT, new Strike(3, 2, Cooking.FLOUR, 2));
		Refining.crushes(CATTAIL_ROOTS, new Strike(3, 2, Cooking.FLOUR, 2));
		Preserving.dries("dries/peas", DRIED_PEAS, DRIED_PEAS);
		CutFlowers.initialize();
		Planting.initialize();
		Planting.grows(ACORN, Blocks.OAK_SAPLING);
		Planting.grows(Items.APPLE, APPLE.sapling());
		Planting.grows(HAZELNUTS, HAZEL.sapling());
		Planting.grows(PEARS, PEAR.sapling());
		Planting.grows(CHERRIES, CHERRY.sapling());
		Planting.grows(PLUMS, PLUM.sapling());
		Planting.grows(WALNUTS, WALNUT.sapling());
		Planting.grows(FIGS, FIG.sapling());
		Planting.grows(OLIVES, OLIVE.sapling());
		Planting.grows(DATES, DATE.sapling());
		Planting.grows(SWEET_ACORNS, HOLM_OAK.sapling());
		Planting.grows(BANANAS, BANANA_PLANT);
		Planting.grows(TARO_ROOT, TARO);
		Planting.grows(LAUREL_BERRIES, LAUREL.sapling());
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

	private static YearlyPlantBlock sown(final String name, final double height, final Rhythm rhythm) {
		return sown(name, height, BlockTags.SUPPORTS_VEGETATION, rhythm);
	}

	/** The same plant in the wild and on a field. Its seeds are its item, as with vanilla's crops. */
	private static YearlyPlantBlock sown(final String name, final double height, final TagKey<Block> soil, final Rhythm rhythm) {
		YearlyPlantBlock block = Ashes.block(name, properties -> new YearlyPlantBlock(properties, rhythm, soil, height), plant().randomTicks());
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

	/** What it bears is sown again, as with potatoes. Its climate is in the tags {@code grows_in_cold} and {@code grows_in_heat}. */
	private static Item crop(final String name, final Item.Properties item) {
		FieldCropBlock crop = Ashes.block(name + "_crop", FieldCropBlock::new, plant().randomTicks().sound(BlockSoundSets.CROP));
		return Ashes.item(name, properties -> new BlockItem(crop, properties), item.compostable(ContextIntProviders.COMPOSTABLE_LOW));
	}

	/** Reeds in bundles, on a roof. */
	private static Block thatch(final String name, final Function<BlockBehaviour.Properties, Block> factory) {
		Block block = Ashes.block(name, factory, BlockBehaviour.Properties.of().mapColor(MapColor.COLOR_YELLOW).strength(0.6F).sound(BlockSoundSets.GRASS).ignitedByLava());
		Ashes.item(name, item -> new BlockItem(block, item), new Item.Properties().useBlockDescriptionPrefix());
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
			.food(raw(nutrition)));
	}

	private static FoodProperties raw(final int nutrition) {
		return new FoodProperties.Builder().nutrition(nutrition).saturationModifier(0.3F).build();
	}
}
