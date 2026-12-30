package dev.trashpanda.fromashes.client;

import dev.trashpanda.fromashes.charcoal.Charcoal;
import net.fabricmc.fabric.api.client.particle.v1.ParticleProviderRegistry;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.client.particle.SingleQuadParticle;
import net.minecraft.client.renderer.texture.TextureAtlasSprite;
import net.minecraft.util.Mth;

/** The last smoke of a woodpile: a bluish thread that rises straight up and is soon gone. */
final class ThinSmoke extends SingleQuadParticle {
	private static final float THICK = 0.45F;

	private ThinSmoke(final ClientLevel level, final double x, final double y, final double z, final double xd, final double yd, final double zd, final TextureAtlasSprite sprite) {
		super(level, x, y, z, sprite);
		this.setParticleSpeed(xd + 0.004 * (this.random.nextFloat() - 0.5F), yd, zd + 0.004 * (this.random.nextFloat() - 0.5F));
		this.quadSize = 0.16F + 0.08F * this.random.nextFloat();
		this.lifetime = 60 + this.random.nextInt(40);
		this.friction = 0.99F;
		this.gravity = 0.0F;
		this.hasPhysics = false;
		this.alpha = 0.0F;
		this.roll = Mth.TWO_PI * this.random.nextFloat();
		this.oRoll = this.roll;
	}

	static void register() {
		ParticleProviderRegistry.getInstance().register(Charcoal.THIN_SMOKE, sprites -> (type, level, x, y, z, xd, yd, zd, random) -> new ThinSmoke(level, x, y, z, xd, yd, zd, sprites.get(random)));
	}

	@Override
	public void tick() {
		super.tick();
		float age = (float) this.age / this.lifetime;
		this.setAlpha(THICK * Math.min(1.0F, age * 6.0F) * (1.0F - age));
	}

	@Override
	public float getQuadSize(final float part) {
		return this.quadSize * (1.0F + 1.5F * Math.min(1.0F, (this.age + part) / this.lifetime));
	}

	@Override
	protected Layer getLayer() {
		return Layer.TRANSLUCENT;
	}
}
