package dev.trashpanda.fromashes.core;

import com.google.gson.Gson;
import com.google.gson.GsonBuilder;
import com.google.gson.JsonParseException;
import net.fabricmc.loader.api.FabricLoader;
import org.jspecify.annotations.Nullable;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.List;

/** Settings in {@code config/from-ashes.json}. The server's values decide; missing entries get their default. */
public final class AshesConfig {
	private static final Gson GSON = new GsonBuilder().setPrettyPrinting().create();
	private static AshesConfig instance;
	/** What the server that is being played on goes by. */
	private static volatile @Nullable AshesConfig ofServer;

	/** Minecraft days per season. A year is four seasons. */
	public int daysPerSeason = 12;
	/** spring, summer, autumn or winter. */
	public String startSeason = "spring";
	/** Blocks between the hottest and the coldest place. Changing it in an existing world leaves borders in the terrain. */
	public int blocksFromHotToCold = 20_000;
	/** How wide continents and mountain ranges are in new worlds. 2 is twice as wide. A world keeps the size it was made with. */
	public double landSize = 1.0;
	/** The rock below shapes hills in new terrain: plateaus, steps and bare rock. Changing it in an existing world leaves borders in the terrain. */
	public boolean rockShapesLand = true;
	/** Snow falls and water freezes where it is cold at the moment, and both melt when it gets warmer. */
	public boolean seasonalWeather = true;
	/** Rain, storms and clouds belong to a place and move over the land. Without this it rains in the whole world at once. */
	public boolean localWeather = true;
	/** With Distant Horizons: the far land shows the season too, instead of the one in which it was first seen. */
	public boolean seasonalFarLand = true;
	/** Crops and trees stand still in the cold, tender crops freeze, and flowers wither until spring. */
	public boolean seasonalGrowth = true;
	/** Trees that are gone come back where a forest was, near others of their kind, and never more than there were. Cut trees leave stumps. */
	public boolean forestsGrowBack = true;
	/** Too many animals on little land eat the grass down to the bare earth. It grows back when they are fewer. */
	public boolean pasturesWearOut = true;
	/** Leaves turn in autumn and fall before winter. */
	public boolean seasonalLeaves = true;
	/** Where two kinds of natural ground meet, one runs raggedly over the edge of the other. Only for looks, and only on your own screen. */
	public boolean blendedEdges = true;
	/** Leaves are ragged tufts and bare trees have fine twigs, instead of cubes. Each player's own choice. */
	public boolean bushyLeaves = true;
	/** The sun stands low in winter and high in summer. Shadow posts need it. */
	public boolean seasonalSun = true;
	/** Short days in winter, long ones in summer. A day and a night together stay as long. */
	public boolean seasonalDayLength = true;
	/** 2 makes crops ripen twice as fast. 3 is as fast as vanilla. */
	public double cropSpeed = 1.0;
	public boolean monsters = false;
	/** A carved pumpkin on snow, copper or iron blocks wakes a golem, as in vanilla. */
	public boolean golems = false;
	/**
	 * Buildings that new terrain does without: every structure set of vanilla, and the placed features that build something, which are
	 * dungeons (monster_room, and monster_room_deep far down) and desert wells. Take one off the list to have it back.
	 */
	public List<String> structuresLeftOut = List.of("minecraft:abandoned_camp", "minecraft:ancient_cities", "minecraft:buried_treasures", "minecraft:desert_pyramids",
		"minecraft:end_cities", "minecraft:igloos", "minecraft:jungle_temples", "minecraft:mineshafts", "minecraft:nether_complexes", "minecraft:nether_fossils",
		"minecraft:ocean_monuments", "minecraft:ocean_ruins", "minecraft:pillager_outposts", "minecraft:ruined_portals", "minecraft:shipwrecks", "minecraft:strongholds",
		"minecraft:swamp_huts", "minecraft:trail_ruins", "minecraft:trial_chambers", "minecraft:villages", "minecraft:woodland_mansions",
		"minecraft:monster_room", "minecraft:monster_room_deep", "minecraft:desert_well");
	/** Biomes that new terrain does without, because nothing like them exists. Take one off the list to have it back. */
	public List<String> biomesLeftOut = List.of("minecraft:sulfur_caves", "minecraft:lush_caves", "minecraft:deep_dark", "minecraft:pale_garden", "minecraft:ice_spikes", "minecraft:mushroom_fields");
	/** Structures that are built after all, and their chests, hold nothing from later ages. */
	public boolean emptyRuins = true;
	public boolean wanderingTraders = false;
	/** Animals are tougher, run from you, and some fight back. */
	public boolean wildAnimals = true;
	/** Wild boars live in new land instead of pigs. Pigs that are there already stay. */
	public boolean boarsReplacePigs = true;
	/** Kinds that are hunted get rare in that place and come back slowly, and hunters follow their prey. */
	public boolean animalsInBalance = true;
	/** Sheep, cattle and fowl only live where their wild ancestors would, and in smaller numbers than in vanilla. */
	public boolean fewerFarmAnimals = true;
	/** Animals leave footprints and blood. */
	public boolean tracks = true;
	/** Dead animals have to be cut up instead of dropping their loot. */
	public boolean butchering = true;
	/** Vanilla buckets: pick up and place whole source blocks. */
	public boolean bucketsMoveSources = false;
	/** Cold, heat and wet clothes affect players. */
	public boolean bodyWarmth = true;
	/** Players have to drink. */
	public boolean thirst = true;
	/** 2 dries you out twice as fast. */
	public double thirstSpeed = 1.0;
	/** Food rots, slower in the cold. */
	public boolean foodSpoils = true;
	/** 2 makes food rot twice as fast. */
	public double spoilSpeed = 1.0;
	/** Eating different kinds of food makes players stronger. */
	public boolean diet = true;
	/** Blows leave wounds that need treatment, and healing is slow. */
	public boolean wounds = true;
	/** 2 heals twice as fast. */
	public double healingSpeed = 1.0;
	/** Dirty water, bad food, open wounds, cold and one-sided food can make you ill. */
	public boolean diseases = true;
	/** Your things stay in your body when you die. */
	public boolean corpses = true;
	/** You respawn hurt, hungry, thirsty and cold. */
	public boolean wakeWeak = true;
	/** Campfires need fuel and torches burn down. */
	public boolean firesBurnOut = true;
	/** Your character has a short thought the first time something matters. On a server, it also takes the server's own setting. */
	public boolean thoughts = true;
	/** The guide on the advancements screen, which leads through the age step by step. */
	public boolean guide = true;
	/** Vanilla's advancements, which lead to iron, the Nether and the End: pop-ups, messages in the chat and their screen. */
	public boolean vanillaAdvancements = false;
	/** Vanilla's pop-up for every new recipe. The recipe book fills up either way. */
	public boolean recipePopups = false;
	/** Multiplies how long shaping on a whetstone takes. */
	public double grindingEffort = 1.0;

	public static AshesConfig get() {
		AshesConfig server = ofServer;
		if (server != null) {
			return server;
		}

		if (instance == null) {
			instance = load(FabricLoader.getInstance().getConfigDir().resolve(Ashes.MOD_ID + ".json"));
		}

		return instance;
	}

	/** Everything in it, for a player's game. */
	String write() {
		return GSON.toJson(this);
	}

	/** Until {@link #followNobody} a player's game goes by the settings of the server. The file of the player stays as it is. */
	public static void follow(final String settings) {
		try {
			AshesConfig read = GSON.fromJson(settings, AshesConfig.class);
			if (read != null) {
				read.clamp();
				ofServer = read;
			}
		} catch (JsonParseException e) {
			Ashes.LOGGER.warn("Could not read the settings of the server, using the own ones", e);
		}
	}

	public static void followNobody() {
		ofServer = null;
	}

	public static boolean isOfServer() {
		return ofServer != null;
	}

	static AshesConfig load(final Path path) {
		AshesConfig config = new AshesConfig();

		if (Files.exists(path)) {
			try {
				AshesConfig read = GSON.fromJson(Files.readString(path), AshesConfig.class);
				config = read != null ? read : config;
			} catch (IOException | JsonParseException e) {
				// Keep the broken file so the player can fix it.
				Ashes.LOGGER.error("Could not read {}, using the default settings", path, e);
				return config;
			}
		}

		config.clamp();
		try {
			Files.createDirectories(path.getParent());
			Files.writeString(path, GSON.toJson(config));
		} catch (IOException e) {
			Ashes.LOGGER.warn("Could not write {}", path, e);
		}

		return config;
	}

	private void clamp() {
		this.daysPerSeason = Math.max(1, this.daysPerSeason);
		this.blocksFromHotToCold = Math.max(1_000, this.blocksFromHotToCold);
		this.landSize = Math.clamp(this.landSize, 0.25, 8.0);
		this.grindingEffort = Math.max(0.0, this.grindingEffort);
		this.cropSpeed = Math.max(0.0, this.cropSpeed);
		this.spoilSpeed = Math.max(0.0, this.spoilSpeed);
		this.thirstSpeed = Math.max(0.0, this.thirstSpeed);
		this.healingSpeed = Math.max(0.0, this.healingSpeed);
		this.structuresLeftOut = this.structuresLeftOut == null ? List.of() : this.structuresLeftOut;
		this.biomesLeftOut = this.biomesLeftOut == null ? List.of() : this.biomesLeftOut;
		this.startSeason = this.startSeason == null ? "spring" : this.startSeason;
	}
}
