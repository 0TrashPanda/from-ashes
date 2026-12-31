package dev.trashpanda.fromashes.client;

import dev.trashpanda.fromashes.fire.Fires;
import net.fabricmc.fabric.api.client.particle.v1.ParticleProviderRegistry;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.client.particle.SingleQuadParticle;
import net.minecraft.client.renderer.texture.TextureAtlasSprite;
import net.minecraft.util.Mth;

/** The first smoke of tinder: small, pale, straight up, and gone within two seconds. */
final class Wisp extends SingleQuadParticle {
	private static final float THICK = 0.75F;
	private static final float SPREADS = 2.0F;

	private Wisp(final ClientLevel level, final double x, final double y, final double z, final TextureAtlasSprite sprite) {
		super(level, x, y, z, sprite);
		this.setParticleSpeed(0.006 * (this.random.nextFloat() - 0.5F), 0.018 + 0.01 * this.random.nextFloat(), 0.006 * (this.random.nextFloat() - 0.5F));
		this.quadSize = 0.045F + 0.025F * this.random.nextFloat();
		this.lifetime = 22 + this.random.nextInt(14);
		this.friction = 0.98F;
		this.gravity = 0.0F;
		this.hasPhysics = false;
		this.alpha = THICK;
		this.roll = Mth.TWO_PI * this.random.nextFloat();
		this.oRoll = this.roll;
	}

	static void register() {
		ParticleProviderRegistry.getInstance().register(Fires.WISP, sprites -> (type, level, x, y, z, xd, yd, zd, random) -> new Wisp(level, x, y, z, sprites.get(random)));
	}

	@Override
	public void tick() {
		super.tick();
		this.setAlpha(THICK * (1.0F - (float) this.age / this.lifetime));
	}

	@Override
	public float getQuadSize(final float part) {
		return this.quadSize * (1.0F + SPREADS * Math.min(1.0F, (this.age + part) / this.lifetime));
	}

	@Override
	protected Layer getLayer() {
		return Layer.TRANSLUCENT;
	}
}
