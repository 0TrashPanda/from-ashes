package dev.trashpanda.fromashes.client;

import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import dev.trashpanda.fromashes.geology.GeologyBlocks;
import dev.trashpanda.fromashes.geology.Rock;
import dev.trashpanda.fromashes.masonry.Form;
import dev.trashpanda.fromashes.masonry.Masonry;
import dev.trashpanda.fromashes.masonry.Shape;
import dev.trashpanda.fromashes.plants.Plants;
import net.fabricmc.loader.api.FabricLoader;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.world.level.block.Block;

import java.io.IOException;
import java.io.UncheckedIOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import java.util.Locale;
import java.util.Set;
import java.util.TreeSet;
import java.util.stream.Collectors;
import java.util.stream.IntStream;
import java.util.stream.Stream;

/** Models, drops, recipes and tags of cut stone, and the end of what vanilla has instead. Part of {@link AshesJsonProvider}. */
final class MasonryFiles {
	/** Slabs, stairs and walls work like these, only the names differ. */
	private static final String LIKE = "cobblestone";
	/** Vanilla's stone. Our own took its place, but it still works where a world has it. */
	private static final Set<String> REPLACED = new TreeSet<>(List.of("stone", "stone_slab", "stone_stairs", "smooth_stone", "smooth_stone_slab", "cobblestone", "cobblestone_slab",
		"cobblestone_stairs", "cobblestone_wall", "mossy_cobblestone", "mossy_cobblestone_slab", "mossy_cobblestone_stairs", "mossy_cobblestone_wall", "stone_bricks",
		"stone_brick_slab", "stone_brick_stairs", "stone_brick_wall", "mossy_stone_bricks", "mossy_stone_brick_slab", "mossy_stone_brick_stairs", "mossy_stone_brick_wall",
		"cracked_stone_bricks", "chiseled_stone_bricks", "granite", "granite_slab", "granite_stairs", "granite_wall", "polished_granite", "polished_granite_slab",
		"polished_granite_stairs", "basalt", "smooth_basalt", "polished_basalt"));

	private final AshesJsonProvider out;

	MasonryFiles(final AshesJsonProvider out) {
		this.out = out;
	}

	void write() {
		for (Rock rock : Rock.values()) {
			for (Form form : Form.values()) {
				this.whole(rock, form);
				form.shapes().forEach(shape -> this.part(rock, form, shape));
			}

			this.recipes(rock);
		}

		this.out.cube("whitewashed_mud");
		this.out.item("whitewashed_mud", "whitewashed_mud");
		this.out.asset("blockstates/whitewashed_mud", "{'variants':{'':{'model':'from-ashes:block/whitewashed_mud'}}}");
		this.out.dropsOther("whitewashed_mud", "minecraft:packed_mud");
		this.tags();
		this.replace();
	}

	private void whole(final Rock rock, final Form form) {
		String name = form.name(name(rock));
		this.out.item(name, name);
		if (form == Form.PILLAR) {
			this.like("assets/minecraft/blockstates/quartz_pillar", "assets/from-ashes/blockstates/" + name, "quartz_pillar", name);
			for (String way : List.of("", "_horizontal")) {
				this.out.asset("models/block/" + name + way, "{'parent':'minecraft:block/cube_column%s','textures':{'side':'from-ashes:block/%s','end':'from-ashes:block/%s_top'}}", way, name, name);
			}
		} else {
			List<String> pictures = IntStream.rangeClosed(1, form.pictures()).mapToObj(i -> i == 1 ? name : name + "_" + i).toList();
			pictures.forEach(this.out::cube);
			this.out.asset("blockstates/" + name, "{'variants':{'':[%s]}}", pictures.stream().map(picture -> "{'model':'from-ashes:block/" + picture + "'}").collect(Collectors.joining(",")));
		}

		if (form.isStacked()) {
			this.out.json("data/from-ashes/loot_table/blocks/" + name, "{'type':'minecraft:block','pools':[{'rolls':1,'entries':[{'type':'minecraft:item','name':'%s','modifier':"
				+ "[{'type':'minecraft:set_count','count':3},{'type':'minecraft:explosion_decay'}]}]}],'random_sequence':'from-ashes:blocks/%s'}", chunk(rock), name);
		} else {
			this.out.dropsItself(name, form.bare() == null ? name : form.bare().name(name(rock)));
		}
	}

	private void part(final Rock rock, final Form form, final Shape shape) {
		String whole = form.name(name(rock));
		String name = form.name(name(rock), shape);
		String like = LIKE + "_" + shape.id();
		// The longer name first, because it starts with the other one.
		String[] names = {like, name, LIKE, whole};
		this.like("assets/minecraft/blockstates/" + like, "assets/from-ashes/blockstates/" + name, names);
		this.like("assets/minecraft/items/" + like, "assets/from-ashes/items/" + name, names);
		this.like("data/minecraft/loot_table/blocks/" + like, "data/from-ashes/loot_table/blocks/" + name, names);
		for (String end : switch (shape) {
			case SLAB -> List.of("", "_top");
			case STAIRS -> List.of("", "_inner", "_outer");
			case WALL -> List.of("_inventory", "_post", "_side", "_side_tall");
		}) {
			this.like("assets/minecraft/models/block/" + like + end, "assets/from-ashes/models/block/" + name + end, names);
		}
	}

	/** The number of blocks tells the hammer what you want. Never more stone comes out than went in. */
	private void recipes(final Rock rock) {
		String plain = id(GeologyBlocks.rock(rock));
		this.recipe(id(rock, Form.COBBLE), "minecraft:crafting_shapeless", Collections.nCopies(3, chunk(rock)), 1);
		this.cut(id(rock, Form.POLISHED), plain, 1, 1);
		this.cut(id(rock, Form.PILLAR), plain, 2, 2);
		this.cut(id(rock, Form.BRICKS), plain, 4, 4);
		this.cut(id(rock, Form.CHISELED), id(rock, Form.POLISHED), 1, 1);
		for (Form form : Form.values()) {
			for (Shape shape : form.shapes()) {
				String part = "from-ashes:" + form.name(name(rock), shape);
				if (shape == Shape.WALL || form.isStacked()) {
					this.stacked(part, id(rock, form), shape);
				} else {
					this.cut(part, id(rock, form), shape == Shape.SLAB ? 3 : 6, shape == Shape.SLAB ? 6 : 4);
				}
			}
		}
	}

	private void cut(final String result, final String from, final int count, final int gives) {
		this.recipe(result, "from-ashes:tool_crafting", Collections.nCopies(count, from), gives);
	}

	private void recipe(final String result, final String type, final List<String> ingredients, final int gives) {
		this.out.json("data/from-ashes/recipe/" + result.substring(result.indexOf(':') + 1), "{'type':'%s','category':'building'%s,'ingredients':[%s],'result':{'id':'%s','count':%d}}",
			type, type.equals("from-ashes:tool_crafting") ? ",'tool':'from-ashes:hammer'" : "", ingredients.stream().map(item -> "'" + item + "'").collect(Collectors.joining(",")), result, gives);
		this.out.unlock(result, "", new TreeSet<>(ingredients));
	}

	private void stacked(final String result, final String from, final Shape shape) {
		String pattern = switch (shape) {
			case SLAB -> "'###'";
			case STAIRS -> "'#  ','## ','###'";
			case WALL -> "'###','###'";
		};
		this.out.json("data/from-ashes/recipe/" + result.substring(result.indexOf(':') + 1), "{'type':'minecraft:crafting_shaped','category':'building','key':{'#':'%s'},'pattern':[%s],"
			+ "'result':{'id':'%s','count':%d}}", from, pattern, result, shape == Shape.STAIRS ? 4 : 6);
		this.out.unlock(result, "", Set.of(from));
	}

	private void tags() {
		List<String> cobble = new ArrayList<>();
		for (Rock rock : Rock.values()) {
			cobble.add(id(rock, Form.COBBLE));
			cobble.add(id(rock, Form.WHITEWASHED_COBBLE));
			Form.COBBLE.shapes().forEach(shape -> cobble.add("from-ashes:" + Form.COBBLE.name(name(rock), shape)));
		}

		this.out.tag("from-ashes/tags/block/stacked_stone", cobble);
		this.out.tag("from-ashes/tags/block/cut_stone", Masonry.blocks().stream().map(MasonryFiles::id).filter(id -> !cobble.contains(id)).toList());
		this.out.tag("from-ashes/tags/item/plain_rock", Stream.of(Rock.values()).map(rock -> id(GeologyBlocks.rock(rock))).toList());
		this.out.tag("from-ashes/tags/item/polished_slabs", Stream.of(Rock.values()).map(rock -> id(Masonry.block(rock, Form.POLISHED, Shape.SLAB))).toList());
		for (Shape shape : Shape.values()) {
			// A tag is one file, so the thatch is written here too.
			List<String> blocks = Stream.concat(Masonry.blocks().stream(), Stream.of(Plants.THATCH_SLAB, Plants.THATCH_STAIRS))
				.map(MasonryFiles::id).filter(id -> id.endsWith("_" + shape.id())).toList();
			String tag = "minecraft/tags/%s/" + shape.id() + (shape == Shape.STAIRS ? "" : "s");
			this.out.tag(tag.formatted("block"), blocks);
			this.out.tag(tag.formatted("item"), blocks);
		}
	}

	/** Every vanilla recipe that would still give the old stone. */
	private void replace() {
		this.out.tag("from-ashes/tags/item/removed/stone", REPLACED.stream().map(name -> "minecraft:" + name).toList());
		try (Stream<Path> files = Files.list(vanilla("data/minecraft/recipe"))) {
			for (Path file : files.filter(Files::isRegularFile).toList()) {
				JsonObject recipe = JsonParser.parseString(Files.readString(file)).getAsJsonObject();
				if (recipe.has("result") && recipe.get("result").isJsonObject() && recipe.getAsJsonObject("result").has("id")
					&& REPLACED.contains(recipe.getAsJsonObject("result").get("id").getAsString().replace("minecraft:", ""))) {
					this.out.json("data/minecraft/recipe/" + file.getFileName().toString().replace(".json", ""), "{'type':'from-ashes:removed'}");
				}
			}
		} catch (IOException e) {
			throw new UncheckedIOException(e);
		}
	}

	/** Copies a file of vanilla's with other names in it, given as pairs of old and new. */
	private void like(final String from, final String to, final String... names) {
		try {
			String text = Files.readString(vanilla(from + ".json"));
			for (int i = 0; i < names.length; i += 2) {
				// A mark, so that no name is found inside a new one.
				text = text.replaceAll("minecraft:((?:block|blocks|item)/)?" + names[i], "@$1#" + i + "#");
			}

			for (int i = 0; i < names.length; i += 2) {
				text = text.replace("#" + i + "#", names[i + 1]);
			}

			this.out.json(to, text.replace("@", "from-ashes:").replace("%", "%%"));
		} catch (IOException e) {
			throw new UncheckedIOException(e);
		}
	}

	private static Path vanilla(final String path) {
		return FabricLoader.getInstance().getModContainer("minecraft").orElseThrow().findPath(path).orElseThrow(() -> new IllegalStateException("vanilla has no " + path));
	}

	private static String chunk(final Rock rock) {
		return BuiltInRegistries.ITEM.getKey(GeologyBlocks.chunk(rock)).toString();
	}

	private static String id(final Rock rock, final Form form) {
		return id(Masonry.block(rock, form));
	}

	private static String id(final Block block) {
		return BuiltInRegistries.BLOCK.getKey(block).toString();
	}

	private static String name(final Rock rock) {
		return rock.name().toLowerCase(Locale.ROOT);
	}
}
