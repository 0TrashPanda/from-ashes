package dev.trashpanda.fromashes.client;

import com.google.gson.JsonArray;
import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import dev.trashpanda.fromashes.core.Ashes;
import dev.trashpanda.fromashes.woods.Wood;
import dev.trashpanda.fromashes.woods.Woods;
import net.fabricmc.fabric.api.datagen.v1.FabricPackOutput;
import net.fabricmc.loader.api.FabricLoader;
import net.minecraft.data.CachedOutput;
import net.minecraft.data.DataProvider;

import java.io.IOException;
import java.io.UncheckedIOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.Arrays;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.TreeMap;
import java.util.concurrent.CompletableFuture;
import java.util.regex.Pattern;
import java.util.stream.Collectors;
import java.util.stream.Stream;

/** Writes every file of our woods after the ones that vanilla has for birch, so that a wood is one line in Woods and one in art/wood_textures.py. */
public class WoodJsonProvider implements DataProvider {
	private static final Pattern BIRCH = Pattern.compile("minecraft:((?:block/|item/|blocks/)?(?:potted_|stripped_)?)birch_");
	/** Files that belong to the tree and not to its wood, or that we do without. */
	private static final Pattern NOT_WOOD = Pattern.compile("birch_(leaves|sapling|boat_)|potted_");
	private static final List<String> STRIPPED = List.of("log", "wood");

	private final FabricPackOutput output;
	private final Map<String, JsonElement> files = new TreeMap<>();

	public WoodJsonProvider(final FabricPackOutput output) {
		this.output = output;
	}

	@Override
	public CompletableFuture<?> run(final CachedOutput cache) {
		this.files.clear();
		for (String folder : List.of("assets/minecraft/blockstates", "assets/minecraft/items", "assets/minecraft/models/block", "assets/minecraft/models/item",
			"data/minecraft/loot_table/blocks", "data/minecraft/recipe", "data/minecraft/advancement/recipes")) {
			this.copy(folder);
		}

		Woods.all().stream().filter(Wood::slim).forEach(wood -> {
			this.slim(wood.name() + "_log");
			this.slim("stripped_" + wood.name() + "_log");
		});
		this.tags();
		this.stripping("data/minecraft/block_transformer/axe.json", "data/minecraft/block_transformer/axe.json", "");
		this.stripping("data/minecraft/block_transformer/axe.json", "data/from-ashes/block_transformer/strip_bark.json", "from-ashes:gameplay/strip_bark");
		this.names();
		return CompletableFuture.allOf(this.files.entrySet().stream()
			.map(file -> DataProvider.saveStable(cache, file.getValue(), this.output.getOutputFolder().resolve(file.getKey())))
			.toArray(CompletableFuture[]::new));
	}

	private void copy(final String folder) {
		Path root = vanilla(folder);
		try (Stream<Path> found = Files.walk(root)) {
			for (Path file : found.filter(path -> isWood(path.getFileName().toString())).toList()) {
				String name = file.getFileName().toString();
				String text = Files.readString(file);
				if (folder.endsWith("/recipe")) {
					// We cut planks with an axe and hollow boats out of logs.
					Path ours = FabricLoader.getInstance().getModContainer(Ashes.MOD_ID).orElseThrow().findPath(folder + "/" + name).orElse(null);
					text = ours == null ? text : Files.readString(ours);
				}

				if (text.contains("from-ashes:removed") || folder.endsWith("/recipes") && name.equals("birch_boat.json")) {
					continue;
				}

				for (Wood wood : Woods.all()) {
					String path = (folder + "/").replace("minecraft", Ashes.MOD_ID) + name.replace("birch", wood.name());
					this.files.put(path, JsonParser.parseString(rename(text, wood)));
				}
			}
		} catch (IOException e) {
			throw new UncheckedIOException(e);
		}
	}

	/** The models have the shapes of SlimLogBlock. */
	private void slim(final String log) {
		this.files.put("assets/from-ashes/models/block/" + log + ".json", JsonParser.parseString("""
			{"parent": "from-ashes:block/slim_log", "textures": {"side": "from-ashes:block/%1$s", "end": "from-ashes:block/%1$s_top"}}
			""".formatted(log)));
		this.files.put("assets/from-ashes/models/block/" + log + "_horizontal.json", JsonParser.parseString("""
			{"parent": "from-ashes:block/slim_log_lying", "textures": {"side": "from-ashes:block/%1$s", "end": "from-ashes:block/%1$s_top"}}
			""".formatted(log)));
		this.files.put("assets/from-ashes/blockstates/" + log + ".json", JsonParser.parseString("""
			{"variants": {"axis=y": {"model": "from-ashes:block/%1$s"}, "axis=z": {"model": "from-ashes:block/%1$s_horizontal"}, "axis=x": {"model": "from-ashes:block/%1$s_horizontal", "y": 90}}}
			""".formatted(log)));
	}

	/** Wherever vanilla lists something of birch, ours is listed too. */
	private void tags() {
		this.tags(vanilla("data/minecraft/tags"), "minecraft");
		// The tags that mods share.
		FabricLoader.getInstance().getAllMods().forEach(mod -> mod.findPath("data/c/tags").ifPresent(root -> this.tags(root, "c")));
	}

	private void tags(final Path root, final String namespace) {
		for (String registry : List.of("block", "item", "entity_type")) {
			if (!Files.isDirectory(root.resolve(registry))) {
				continue;
			}

			try (Stream<Path> found = Files.walk(root.resolve(registry))) {
				for (Path file : found.filter(path -> path.toString().endsWith(".json")).toList()) {
					JsonArray values = JsonParser.parseString(Files.readString(file)).getAsJsonObject().getAsJsonArray("values");
					String path = registry + "/" + root.resolve(registry).relativize(file).toString().replace('\\', '/');
					JsonArray ours = new JsonArray();
					for (Wood wood : Woods.all()) {
						JsonArray own = new JsonArray();
						for (JsonElement value : values) {
							if (value.isJsonPrimitive() && value.getAsString().contains("birch_") && isWood(value.getAsString() + ".json")) {
								own.add(rename(value.getAsString(), wood));
							}
						}

						if (path.endsWith("birch_logs.json")) {
							this.files.put("data/from-ashes/tags/" + path.replace("birch", wood.name()), tag(own));
						} else {
							ours.addAll(own);
						}
					}

					if (!ours.isEmpty()) {
						this.files.put("data/" + namespace + "/tags/" + path, tag(ours));
					}
				}
			} catch (IOException e) {
				throw new UncheckedIOException(e);
			}
		}
	}

	/** Vanilla's axe and ours know which log becomes which by a list. Ours only strips, and the bark falls off. */
	private void stripping(final String from, final String to, final String loot) {
		try {
			JsonArray changes = JsonParser.parseString(Files.readString(vanilla(from))).getAsJsonArray();
			JsonObject strip = changes.get(0).getAsJsonObject();
			JsonArray rules = strip.getAsJsonObject("block_state_provider").getAsJsonArray("rules");
			if (!loot.isEmpty()) {
				changes = new JsonArray();
				changes.add(strip);
				strip.addProperty("drop_strategy", "clicked_face");
				strip.addProperty("loot", loot);
				// Bamboo has no bark.
				JsonArray kept = new JsonArray();
				rules.asList().stream().filter(rule -> !rule.toString().contains("bamboo")).forEach(kept::add);
				strip.getAsJsonObject("block_state_provider").add("rules", kept);
				rules = kept;
			}

			for (Wood wood : Woods.all()) {
				for (String part : STRIPPED) {
					rules.add(JsonParser.parseString("""
						{"if_true": {"type": "minecraft:matching_blocks", "blocks": "from-ashes:%1$s_%2$s"},
						"then": {"type": "minecraft:copy_properties", "source": {"id": "from-ashes:stripped_%1$s_%2$s", "properties": {"axis": "y"}}}}
						""".formatted(wood.name(), part)));
				}
			}

			rules.add(JsonParser.parseString("""
				{"if_true": {"type": "minecraft:matching_blocks", "blocks": "from-ashes:trunk"},
				"then": {"type": "minecraft:copy_properties", "source": {"id": "from-ashes:stripped_trunk", "properties": {}}}}
				"""));
			this.files.put(to, changes);
		} catch (IOException e) {
			throw new UncheckedIOException(e);
		}
	}

	/** In a language file of their own, because two files with the same name cannot be put together. */
	private void names() {
		JsonObject names = new JsonObject();
		JsonObject vanilla;
		try {
			vanilla = JsonParser.parseString(Files.readString(vanilla("assets/minecraft/lang/en_us.json"))).getAsJsonObject();
		} catch (IOException e) {
			throw new UncheckedIOException(e);
		}

		for (Wood wood : Woods.all()) {
			String title = Arrays.stream(wood.name().split("_")).map(word -> word.substring(0, 1).toUpperCase(Locale.ROOT) + word.substring(1)).collect(Collectors.joining(" "));
			vanilla.entrySet().stream().filter(entry -> entry.getKey().matches("(block|item|entity)\\.minecraft\\.(stripped_)?birch_[a-z_]+") && isWood(entry.getKey() + ".json"))
				.forEach(entry -> names.addProperty(entry.getKey().replace("minecraft", Ashes.MOD_ID).replace("birch", wood.name()), entry.getValue().getAsString().replace("Birch", title)));
		}

		this.files.put("assets/from-ashes-woods/lang/en_us.json", names);
	}

	private static JsonObject tag(final JsonArray values) {
		JsonObject tag = new JsonObject();
		tag.add("values", values);
		return tag;
	}

	private static boolean isWood(final String file) {
		return file.contains("birch_") && file.endsWith(".json") && !NOT_WOOD.matcher(file).find();
	}

	private static String rename(final String text, final Wood wood) {
		return BIRCH.matcher(text).replaceAll("from-ashes:$1" + wood.name() + "_");
	}

	private static Path vanilla(final String path) {
		return FabricLoader.getInstance().getModContainer("minecraft").orElseThrow().findPath(path).orElseThrow();
	}

	@Override
	public String getName() {
		return "From Ashes woods";
	}
}
