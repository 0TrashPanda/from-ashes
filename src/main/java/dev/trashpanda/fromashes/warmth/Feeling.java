package dev.trashpanda.fromashes.warmth;

import io.netty.buffer.ByteBuf;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.network.codec.StreamCodec;

import java.util.Locale;

/** What the player notices of their {@link Body}. Only this goes to the client, and only when it changes. */
public record Feeling(Level level, Trend trend, boolean wet) {
	public static final Feeling FINE = new Feeling(Level.COMFORTABLE, Trend.STEADY, false);
	static final StreamCodec<ByteBuf, Feeling> STREAM_CODEC = ByteBufCodecs.VAR_INT.map(
		bits -> new Feeling(Level.values()[Math.floorMod(bits & 7, Level.values().length)], Trend.values()[(bits >> 3 & 3) % 3], (bits & 32) != 0),
		feeling -> feeling.level.ordinal() | feeling.trend.ordinal() << 3 | (feeling.wet ? 32 : 0)
	);

	public enum Level {
		FREEZING(-0.8F),
		COLD(-0.5F),
		CHILLY(-0.2F),
		COMFORTABLE(0.3F),
		HOT(0.7F),
		OVERHEATED(Float.MAX_VALUE);

		private final float below;

		Level(final float below) {
			this.below = below;
		}

		static Level of(final float warmth) {
			for (Level level : values()) {
				if (warmth < level.below) {
					return level;
				}
			}

			return OVERHEATED;
		}

		public String id() {
			return this.name().toLowerCase(Locale.ROOT);
		}
	}

	public enum Trend {
		STEADY,
		WARMING,
		COOLING
	}

	static Feeling of(final Body body, final float settlesAt) {
		float change = settlesAt - body.warmth();
		Trend trend = Math.abs(change) < 0.08F ? Trend.STEADY : change > 0.0F ? Trend.WARMING : Trend.COOLING;
		return new Feeling(Level.of(body.warmth()), trend, body.wetness() > 0.25F);
	}
}
