package dev.trashpanda.fromashes.climate;

import java.util.Locale;

public enum Season {
	SPRING,
	SUMMER,
	AUTUMN,
	WINTER;

	public String id() {
		return this.name().toLowerCase(Locale.ROOT);
	}

	/** Falls back to spring, the gentlest start. */
	public static Season byId(final String id) {
		for (Season season : values()) {
			if (season.id().equalsIgnoreCase(id)) {
				return season;
			}
		}

		return SPRING;
	}
}
