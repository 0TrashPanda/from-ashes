package dev.trashpanda.fromashes.youngtrees;

import com.mojang.serialization.Codec;
import com.mojang.serialization.codecs.RecordCodecBuilder;
import net.minecraft.util.Mth;

/**
 * How a felled tree lies, seen from the side. Along the ground, 0 to 1 is the block of its stump, and 1 to 2 the one after it. Its lower side counts.
 *
 * @param x     where its lower end is
 * @param y     how much higher that is than the ground of the stump
 * @param angle how steep it is, in degrees. 0 is flat
 * @param crack so many blocks from its lower end it is broken halfway, and hangs together. {@link #WHOLE}: nowhere
 * @param bent  how much steeper it is behind the crack, so mostly below zero
 */
public record Pose(float x, float y, float angle, float crack, float bent) {
	public static final float WHOLE = -1.0F;
	/** As it stood, with the cut a little above its lower end. */
	public static final Pose STANDS = new Pose(0.65F, 0.2F, 90.0F, WHOLE, 0.0F);
	public static final Codec<Pose> CODEC = RecordCodecBuilder.create(pose -> pose.group(
		Codec.FLOAT.fieldOf("x").forGetter(Pose::x),
		Codec.FLOAT.fieldOf("y").forGetter(Pose::y),
		Codec.FLOAT.fieldOf("angle").forGetter(Pose::angle),
		Codec.FLOAT.fieldOf("crack").forGetter(Pose::crack),
		Codec.FLOAT.fieldOf("bent").forGetter(Pose::bent)
	).apply(pose, Pose::new));

	public boolean isCracked() {
		return this.crack >= 0.0F;
	}

	/** How steep it is at this distance from its lower end. */
	public float angle(final double along) {
		return this.isCracked() && along > this.crack ? this.angle + this.bent : this.angle;
	}

	/** @param up how far above its lower side */
	public double x(final double along, final double up) {
		double angle = Math.toRadians(this.angle(along));
		return this.isCracked() && along > this.crack ? this.x(this.crack, 0.0) + (along - this.crack) * Math.cos(angle) - up * Math.sin(angle)
			: this.x + along * Math.cos(angle) - up * Math.sin(angle);
	}

	public double y(final double along, final double up) {
		double angle = Math.toRadians(this.angle(along));
		return this.isCracked() && along > this.crack ? this.y(this.crack, 0.0) + (along - this.crack) * Math.sin(angle) + up * Math.cos(angle)
			: this.y + along * Math.sin(angle) + up * Math.cos(angle);
	}

	/** Of what is left of it between two cuts. */
	Pose part(final int from, final int to) {
		boolean cracked = this.crack > from && this.crack < to;
		return new Pose((float) this.x(from, 0.0), (float) this.y(from, 0.0), this.angle(from + 0.001), cracked ? this.crack - from : WHOLE, cracked ? this.bent : 0.0F);
	}

	/** On the way to another one. It tips over first, and then its lower end slides off. */
	Pose to(final Pose next, final float way) {
		float slides = way * way;
		return new Pose(Mth.lerp(slides, this.x, next.x), Mth.lerp(slides, this.y, next.y), Mth.lerp(way, this.angle, next.angle), next.crack, Mth.lerp(way, this.bent, next.bent));
	}
}
