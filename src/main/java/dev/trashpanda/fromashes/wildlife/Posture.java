package dev.trashpanda.fromashes.wildlife;

import java.util.Locale;

/** What an animal is busy with, for all to see. Each has a pose of the same name in its model; a model may leave some out. */
public enum Posture {
	CALM,
	GRAZE,
	ALERT,
	CHARGE,
	CALL,
	FLY,
	CLIMB,
	REST,
	/** Up on its hind legs, for a blow with the front ones. */
	KICK;

	private static final Posture[] ALL = values();

	/** Name of the pose in the model. */
	public String pose() {
		return this.name().toLowerCase(Locale.ROOT);
	}

	static Posture byNumber(final int number) {
		return ALL[Math.clamp(number, 0, ALL.length - 1)];
	}
}
