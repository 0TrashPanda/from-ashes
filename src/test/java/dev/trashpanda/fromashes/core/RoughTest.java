package dev.trashpanda.fromashes.core;

import com.google.gson.JsonParser;
import dev.trashpanda.fromashes.climate.SunPath;
import net.minecraft.network.chat.contents.TranslatableContents;
import org.junit.jupiter.api.Test;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Set;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

class RoughTest {
	private static String word(final int ticks) {
		return ((TranslatableContents) Rough.lasting(ticks).getContents()).getKey().replace("message.from-ashes.rough.lasting.", "");
	}

	@Test
	void theStepsGoOneWayAndAllHaveWords() throws IOException {
		Set<String> steps = new LinkedHashSet<>();
		String before = "";
		for (int ticks = 0; ticks <= 72_000; ticks += 100) {
			String word = word(ticks);
			assertTrue(word.equals(before) || steps.add(word), "it goes back to " + word);
			before = word;
		}

		assertEquals(List.of("moment", "while", "evening", "night", "day", "days"), List.copyOf(steps));
		var names = JsonParser.parseString(Files.readString(Path.of("src/main/resources/assets/from-ashes/lang/en_us.json"))).getAsJsonObject();
		steps.forEach(step -> assertTrue(names.has("message.from-ashes.rough.lasting." + step), step));
	}

	/** Whoever trusts "it will last the night" must not wake up in the cold, at any time of the year. */
	@Test
	void theNightIsPromisedOnlyWhenItHolds() {
		for (float warmth = -1.0F; warmth <= 1.0F; warmth += 0.1F) {
			int sunset = 6_000;
			while (SunPath.skyTime(sunset, warmth) < 12_000) {
				sunset++;
			}

			int night = 24_000 + SunPath.wakeTime(warmth) - sunset;
			assertTrue(night <= Rough.NIGHT, "a night of " + night);
		}
	}
}
