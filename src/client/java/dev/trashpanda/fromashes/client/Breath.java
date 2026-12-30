package dev.trashpanda.fromashes.client;

import dev.trashpanda.fromashes.warmth.Warmth;
import net.fabricmc.fabric.api.client.particle.v1.ParticleProviderRegistry;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.client.particle.SingleQuadParticle;
import net.minecraft.client.particle.SpriteSet;

/** Breath in the cold: a puff as pale as the game's own smoke, but without its pink, and you see through it. */
final class Breath extends SingleQuadParticle {
	private static final float THICK = 0.5F;
	private static final float PALE = 0.93F;

	private final SpriteSet sprites;

	private Breath(final ClientLevel level, final double x, final double y, final double z, final double xd, final double yd, final double zd, final SpriteSet sprites) {
		super(level, x, y, z, sprites.first());
		this.sprites = sprites;
		this.setParticleSpeed(xd, yd + 0.004, zd);
		this.setColor(PALE, PALE, PALE);
		this.quadSize = 0.09F + 0.04F * this.random.nextFloat();
		this.lifetime = 18 + this.random.nextInt(12);
		this.friction = 0.96F;
		this.gravity = 0.0F;
		this.hasPhysics = false;
		this.alpha = THICK;
	}

	static void register() {
		ParticleProviderRegistry.getInstance().register(Warmth.BREATH, sprites -> (type, level, x, y, z, xd, yd, zd, random) -> new Breath(level, x, y, z, xd, yd, zd, sprites));
	}

	@Override
	public void tick() {
		super.tick();
		this.setSpriteFromAge(this.sprites);
		this.setAlpha(THICK * (1.0F - (float) this.age / this.lifetime));
	}

	@Override
	protected Layer getLayer() {
		return Layer.TRANSLUCENT;
	}
}
