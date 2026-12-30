package dev.trashpanda.fromashes.wildlife;

import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import org.junit.jupiter.api.Test;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.HashSet;
import java.util.List;
import java.util.Set;
import java.util.stream.Stream;

import static org.junit.jupiter.api.Assertions.assertTrue;

/** A new animal needs many files. This says which one was forgotten, instead of a purple box or a crash in the game. */
class AnimalFilesTest {
	private static final Path ASSETS = Path.of("src/main/resources/assets/from-ashes");
	private static final Path DATA = Path.of("src/main/resources/data/from-ashes");

	@Test
	void everyAnimalIsComplete() throws IOException {
		Set<String> names = new HashSet<>();
		try (Stream<Path> files = Files.list(ASSETS.resolve("animal_models"))) {
			files.map(file -> file.getFileName().toString().replace(".json", "").replace("_young", "").replace("_male", "")).forEach(names::add);
		}

		String lang = Files.readString(ASSETS.resolve("lang/en_us.json"));
		assertTrue(names.contains("red_deer") && names.contains("wild_boar"));
		for (String name : names) {
			for (Path file : List.of(ASSETS.resolve("animal_models/" + name + ".json"), ASSETS.resolve("animal_models/" + name + "_young.json"),
				ASSETS.resolve("textures/entity/animal/" + name + ".png"), ASSETS.resolve("textures/entity/animal/" + name + "_young.png"),
				ASSETS.resolve("items/" + name + "_spawn_egg.json"), ASSETS.resolve("textures/item/" + name + "_spawn_egg.png"),
				DATA.resolve("tags/item/food/" + name + ".json"), DATA.resolve("tags/worldgen/biome/" + name + ".json"), DATA.resolve("loot_table/entities/" + name + ".json"))) {
				assertTrue(Files.exists(file), "missing: " + file);
			}

			assertTrue(lang.contains("\"entity.from-ashes." + name + "\""), "no name for " + name);
		}
	}

	@Test
	void posesFitTheirShape() throws IOException {
		try (Stream<Path> files = Files.list(ASSETS.resolve("animal_models"))) {
			for (Path file : files.toList()) {
				JsonObject shape = JsonParser.parseString(Files.readString(file)).getAsJsonObject();
				Set<String> parts = new HashSet<>();
				collect(shape.getAsJsonObject("parts"), parts);
				List<String> legs = parts.contains("left_leg") ? List.of("body", "head", "left_leg", "right_leg")
					: List.of("body", "head", "left_front_leg", "right_front_leg", "left_hind_leg", "right_hind_leg");
				for (String needed : legs) {
					assertTrue(parts.contains(needed), file + " has no " + needed);
				}

				JsonObject poses = shape.getAsJsonObject("poses");
				assertTrue(poses.has("dead"), file + " cannot lie dead");
				for (String pose : poses.keySet()) {
					assertTrue(parts.containsAll(poses.getAsJsonObject(pose).keySet()), file + ": " + pose + " moves something that is not there");
				}
			}
		}
	}

	/** You have to see it coming. */
	@Test
	void aMooseThreatensAndKicks() throws IOException {
		for (String name : List.of("moose", "moose_male")) {
			JsonObject poses = JsonParser.parseString(Files.readString(ASSETS.resolve("animal_models/" + name + ".json"))).getAsJsonObject().getAsJsonObject("poses");
			assertTrue(poses.has("charge") && poses.has("kick"), name + " strikes without a warning");
		}
	}

	private static void collect(final JsonObject parts, final Set<String> names) {
		for (String name : parts.keySet()) {
			names.add(name);
			JsonObject part = parts.getAsJsonObject(name);
			if (part.has("parts")) {
				collect(part.getAsJsonObject("parts"), names);
			}
		}
	}
}
