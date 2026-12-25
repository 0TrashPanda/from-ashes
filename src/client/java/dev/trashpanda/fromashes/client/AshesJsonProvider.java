package dev.trashpanda.fromashes.client;

import com.google.gson.JsonArray;
import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import dev.trashpanda.fromashes.core.Ashes;
import dev.trashpanda.fromashes.geology.GeologyBlocks;
import dev.trashpanda.fromashes.geology.MineralRockBlock;
import dev.trashpanda.fromashes.geology.Rock;
import dev.trashpanda.fromashes.geology.RockVariety;
import dev.trashpanda.fromashes.refining.Extraction;
import net.fabricmc.fabric.api.datagen.v1.FabricPackOutput;
import net.fabricmc.loader.api.FabricLoader;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.data.CachedOutput;
import net.minecraft.data.DataProvider;
import net.minecraft.world.level.block.Block;

import java.io.IOException;
import java.io.UncheckedIOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Set;
import java.util.TreeMap;
import java.util.TreeSet;
import java.util.concurrent.CompletableFuture;
import java.util.stream.Collectors;
import java.util.stream.Stream;

/**
 * Writes the files that are the same for every rock: models, loot tables, tags, and what unlocks each recipe. Adding a rock or mineral only needs its enum
 * constant, a material, a texture and a name. Anything with its own character is written by hand in src/main/resources.
 */
public class AshesJsonProvider implements DataProvider {
	private final FabricPackOutput output;
	private final Map<String, JsonElement> files = new TreeMap<>();

	public AshesJsonProvider(final FabricPackOutput output) {
		this.output = output;
	}

	@Override
	public CompletableFuture<?> run(final CachedOutput cache) {
		this.files.clear();
		List<String> ground = new ArrayList<>();
		for (RockVariety variety : RockVariety.values()) {
			ground.add(name(GeologyBlocks.rock(variety)));
		}

		GeologyBlocks.oldRocks().forEach(old -> ground.add(name(old)));

		List<String> soils = new ArrayList<>(List.of(name(GeologyBlocks.IRON_STAINED_SOIL), name(GeologyBlocks.COPPER_STAINED_SOIL)));
		for (Rock rock : Rock.values()) {
			soils.add(name(GeologyBlocks.soil(rock)));
		}

		for (RockVariety variety : RockVariety.values()) {
			String block = name(GeologyBlocks.rock(variety));
			this.item(block, block);
			this.asset("blockstates/" + block, "{'variants':{'':%s}}", this.ground(block));
			this.json("data/from-ashes/loot_table/blocks/" + block, "{'type':'minecraft:block','pools':[%s]}", pieces(Extraction.DIGGING, variety, ""));
		}

		// Each amount of an old rock looks and breaks like the rock that lies there in a new world.
		for (MineralRockBlock old : GeologyBlocks.oldRocks()) {
			String block = name(old);
			this.asset("blockstates/" + block, "{'variants':{%s}}", MineralRockBlock.AMOUNT.getPossibleValues().stream()
				.map(amount -> "'amount=" + amount + "':" + this.ground(name(GeologyBlocks.rock(old.variety(amount)))))
				.collect(Collectors.joining(",")));
			this.json("data/from-ashes/loot_table/blocks/" + block, "{'type':'minecraft:block','pools':[%s]}", MineralRockBlock.AMOUNT.getPossibleValues().stream()
				.map(amount -> pieces(Extraction.DIGGING, old.variety(amount), ",'condition':{'type':'minecraft:match_block','blocks':'from-ashes:" + block
					+ "','state':{'amount':'" + amount + "'}}"))
				.collect(Collectors.joining(",")));
		}

		for (Rock rock : Rock.values()) {
			String block = name(GeologyBlocks.soil(rock));
			this.item(block, block);
			this.asset("blockstates/" + block, "{'variants':{'':%s}}", this.ground(block));
		}

		this.stainedSoil(name(GeologyBlocks.IRON_STAINED_SOIL), "iron_stained_grass");
		this.stainedSoil(name(GeologyBlocks.COPPER_STAINED_SOIL), "copper_stained_grass");
		soils.forEach(soil -> this.dropsItself(soil, soil));
		GeologyBlocks.looseRocks().forEach(this::looseRock);

		this.blockTag("natural_rock", ground);
		this.blockTag("soil", soils);
		this.blockTag("loose_rocks", GeologyBlocks.looseRocks().values().stream().map(AshesJsonProvider::name).toList());

		this.unlockRecipes();
		new MasonryFiles(this).write();

		return CompletableFuture.allOf(this.files.entrySet().stream()
			.map(file -> DataProvider.saveStable(cache, file.getValue(), this.output.getOutputFolder().resolve(file.getKey())))
			.toArray(CompletableFuture[]::new));
	}

	/** The block shows a part of a large picture, see GroundTextures. As an item, and in the bits that fly off, it has a texture of its own. */
	private String ground(final String texture) {
		this.cube(texture);
		this.asset("models/block/ground/" + texture, "{'parent':'minecraft:block/cube_all','textures':{'all':'from-ashes:block/ground/%1$s','particle':'from-ashes:block/%1$s'}}", texture);
		return "{'model':'from-ashes:block/ground/" + texture + "'}";
	}

	/** Bare, or under a layer of grass with holes in it. All layers are large pictures. */
	private void stainedSoil(final String block, final String grass) {
		this.item(block, block);
		this.asset("blockstates/" + block, "{'variants':{'grassy=false':%1$s,'grassy=true,snowy=false':{'model':'from-ashes:block/ground/%2$s'},"
			+ "'grassy=true,snowy=true':{'model':'from-ashes:block/ground/%2$s_snow'}}}", this.ground(block), grass);
		String top = "'up':{'texture':'#grass','cullface':'up','tintindex':0}";
		for (boolean snow : new boolean[]{false, true}) {
			String sides = Stream.of("north", "south", "west", "east")
				.map(side -> ",'" + side + "':{'texture':'#side','cullface':'" + side + "'" + (snow ? "" : ",'tintindex':0") + "}").collect(Collectors.joining());
			String soil = Stream.of("down", "up", "north", "south", "west", "east")
				.map(side -> "'" + side + "':{'texture':'#soil','cullface':'" + side + "'}").collect(Collectors.joining(","));
			this.asset("models/block/ground/" + grass + (snow ? "_snow" : ""), "{'parent':'minecraft:block/block','textures':{'soil':'from-ashes:block/ground/%s',"
				+ "'grass':'from-ashes:block/ground/%s','side':'from-ashes:block/ground/stained_%s_side','particle':'from-ashes:block/%s'},"
				+ "'elements':[{'from':[0,0,0],'to':[16,16,16],'faces':{%s}},{'from':[0,0,0],'to':[16,16,16],'faces':{%s}}]}",
				block, grass, snow ? "snow" : "grass", block, soil, top + sides);
		}
	}

	void cube(final String texture) {
		this.asset("models/block/" + texture, "{'parent':'minecraft:block/cube_all','textures':{'all':'from-ashes:block/%s'}}", texture);
	}

	void item(final String item, final String blockModel) {
		this.asset("items/" + item, "{'model':{'type':'minecraft:model','model':'from-ashes:block/%s'}}", blockModel);
	}

	private void looseRock(final String material, final Block block) {
		String name = name(block);
		String model = "'model':'from-ashes:block/" + name + "'";
		this.asset("blockstates/" + name, "{'variants':{'facing=north':{%1$s},'facing=south':{%1$s,'y':180},'facing=west':{%1$s,'y':270},'facing=east':{%1$s,'y':90}}}", model);
		this.asset("models/block/" + name, "{'parent':'from-ashes:block/rock','textures':{'0':'from-ashes:block/%1$s','particle':'from-ashes:block/%1$s'}}", name);
		this.asset("models/item/" + material + "_chunk", "{'parent':'minecraft:item/generated','textures':{'layer0':'from-ashes:item/%s_chunk'}}", material);
		this.asset("items/" + material + "_chunk", "{'model':{'type':'minecraft:model','model':'from-ashes:item/%s_chunk'}}", material);
		this.dropsItself(name, material + "_chunk");
	}

	/** What a block gives when it is mined in a certain way. */
	private static String pieces(final Extraction extraction, final RockVariety variety, final String condition) {
		return "{'rolls':" + extraction.pieces() + condition + ",'entries':[" + extraction.of(variety).stream()
			.map(piece -> "{'type':'minecraft:item','name':'" + BuiltInRegistries.ITEM.getKey(piece.item()) + "','weight':" + Math.round(10.0F * piece.chance())
				+ modifier(piece) + "}")
			.collect(Collectors.joining(",")) + "]}";
	}

	private static String modifier(final Extraction.Piece piece) {
		String count = "{'type':'minecraft:set_count','count':" + piece.count() + "}";
		if (piece.shattered() != null) {
			return ",'modifier':[" + count + ",{'type':'from-ashes:shattered','mineral':'" + piece.shattered().name().toLowerCase(Locale.ROOT) + "'}]";
		}

		return piece.count() == 1 ? "" : ",'modifier':" + count;
	}

	void dropsItself(final String block, final String item) {
		this.json("data/from-ashes/loot_table/blocks/" + block, "{'type':'minecraft:block','pools':[{'rolls':1,'condition':{'type':'minecraft:survives_explosion'},"
			+ "'entries':[{'type':'minecraft:item','name':'from-ashes:%s'}]}],'random_sequence':'from-ashes:blocks/%s'}", item, block);
	}

	/** Another item, by its full id. */
	void dropsOther(final String block, final String item) {
		this.json("data/from-ashes/loot_table/blocks/" + block, "{'type':'minecraft:block','pools':[{'rolls':1,'condition':{'type':'minecraft:survives_explosion'},"
			+ "'entries':[{'type':'minecraft:item','name':'%s'}]}],'random_sequence':'from-ashes:blocks/%s'}", item, block);
	}

	private void blockTag(final String tag, final List<String> blocks) {
		this.tag("from-ashes/tags/block/" + tag, blocks.stream().map(block -> Ashes.MOD_ID + ":" + block).toList());
	}

	void tag(final String path, final List<String> ids) {
		JsonArray values = new JsonArray();
		ids.forEach(values::add);
		JsonObject json = new JsonObject();
		json.add("values", values);
		this.files.put("data/" + path + ".json", json);
	}

	/** Puts every hand-written crafting recipe in the recipe book as soon as you hold one of its ingredients. */
	private void unlockRecipes() {
		this.ingredientsIn("from-ashes").forEach((name, ingredients) -> this.unlock("from-ashes:" + name, "", ingredients));

		// Vanilla's own unlocking does not know that its cut stone is made from our rock.
		Set<String> rocks = Stream.of(Rock.values()).map(rock -> "from-ashes:" + name(GeologyBlocks.rock(rock))).collect(Collectors.toSet());
		rocks.addAll(List.of("#from-ashes:plain_rock", "#from-ashes:polished_slabs"));
		this.ingredientsIn("minecraft").forEach((name, ingredients) -> {
			ingredients.retainAll(rocks);
			if (!ingredients.isEmpty()) {
				this.unlock("minecraft:" + name, "cut_stone/", ingredients);
			}
		});
	}

	private Map<String, Set<String>> ingredientsIn(final String namespace) {
		Path recipes = FabricLoader.getInstance().getModContainer(Ashes.MOD_ID).orElseThrow().findPath("data/" + namespace + "/recipe").orElseThrow();
		Map<String, Set<String>> found = new TreeMap<>();
		try (Stream<Path> files = Files.list(recipes)) {
			for (Path file : files.filter(path -> path.toString().endsWith(".json")).toList()) {
				Set<String> ingredients = new TreeSet<>();
				findIngredients(JsonParser.parseString(Files.readString(file)).getAsJsonObject(), ingredients);
				found.put(file.getFileName().toString().replace(".json", ""), ingredients);
			}
		} catch (IOException e) {
			throw new UncheckedIOException(e);
		}

		return found;
	}

	void unlock(final String recipe, final String folder, final Set<String> ingredients) {
		StringBuilder criteria = new StringBuilder("'has_the_recipe':{'trigger':'minecraft:recipe_unlocked','conditions':{'recipes':'" + recipe + "'}}");
		StringBuilder names = new StringBuilder("'has_the_recipe'");
		for (String ingredient : ingredients) {
			String criterion = "has_" + ingredient.substring(ingredient.indexOf(':') + 1);
			names.append(",'").append(criterion).append('\'');
			criteria.append(",'").append(criterion).append("':{'trigger':'minecraft:inventory_changed','conditions':{'items':[{'items':'")
				.append(ingredient).append("'}]}}");
		}

		this.json("data/from-ashes/advancement/recipes/" + folder + recipe.substring(recipe.indexOf(':') + 1), "{'parent':'minecraft:recipes/root','criteria':{%s},'requirements':[[%s]],"
			+ "'rewards':{'recipes':['%s']}}", criteria, names, recipe);
	}

	private static void findIngredients(final JsonObject recipe, final Set<String> found) {
		for (String key : List.of("ingredients", "ingredient", "food", "salt", "key", "target", "head", "handle", "binding")) {
			if (recipe.has(key)) {
				collect(recipe.get(key), found);
			}
		}
	}

	private static void collect(final JsonElement element, final Set<String> found) {
		if (element.isJsonArray()) {
			element.getAsJsonArray().forEach(child -> collect(child, found));
		} else if (element.isJsonObject()) {
			JsonObject object = element.getAsJsonObject();
			if (object.has("base")) {
				// An item that also has to have certain components.
				collect(object.get("base"), found);
			} else if (object.has("ingredient")) {
				collect(object.get("ingredient"), found);
			} else {
				object.entrySet().stream().filter(entry -> !entry.getKey().equals("fabric:type")).forEach(entry -> collect(entry.getValue(), found));
			}
		} else {
			found.add(element.getAsString());
		}
	}

	void asset(final String path, final String json, final Object... values) {
		this.json("assets/from-ashes/" + path, json, values);
	}

	void json(final String path, final String json, final Object... values) {
		this.files.put(path + ".json", JsonParser.parseString(json.formatted(values).replace('\'', '"')));
	}

	private static String name(final Block block) {
		return BuiltInRegistries.BLOCK.getKey(block).getPath();
	}

	@Override
	public String getName() {
		return "From Ashes rocks";
	}
}
