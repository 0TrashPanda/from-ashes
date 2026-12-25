package dev.trashpanda.fromashes.core;

import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

class ServerSettingsTest {
	@AfterEach
	void leave() {
		AshesConfig.followNobody();
	}

	@Test
	void onAServerItsSettingsCount() {
		AshesConfig server = new AshesConfig();
		server.daysPerSeason = 3;
		server.startSeason = "autumn";
		server.localWeather = false;
		AshesConfig.follow(server.write());
		assertTrue(AshesConfig.isOfServer());
		assertEquals(3, AshesConfig.get().daysPerSeason);
		assertEquals("autumn", AshesConfig.get().startSeason);
		assertFalse(AshesConfig.get().localWeather);
	}

	@Test
	void whatMakesNoSenseIsPutRight() {
		AshesConfig.follow("{\"daysPerSeason\": -4}");
		assertEquals(1, AshesConfig.get().daysPerSeason);
	}

	@Test
	void brokenTextChangesNothing() {
		AshesConfig.follow("{daysPerSeason: [");
		assertFalse(AshesConfig.isOfServer());
	}
}
