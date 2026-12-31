package dev.trashpanda.fromashes.client;

import dev.trashpanda.fromashes.fire.Fires;
import net.fabricmc.fabric.api.client.particle.v1.ParticleProviderRegistry;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.client.particle.SingleQuadParticle;
import net.minecraft.client.renderer.texture.TextureAtlasSprite;
import net.minecraft.util.LightCoordsUtil;

/** A crumb of burning pyrite: it flies off, falls, and cools from yellow to dull red within half a second. */
final class Spark extends SingleQuadParticle {
	private Spark(final ClientLevel level, final double x, final double y, final double z, final double xd, final double yd, final double zd, final TextureAtlasSprite sprite) {
		super(level, x, y, z, sprite);
		this.setParticleSpeed(xd, yd, zd);
		this.quadSize = 0.012F + 0.012F * this.random.nextFloat();
		this.lifetime = 5 + this.random.nextInt(7);
		this.gravity = 0.5F;
		this.friction = 0.92F;
		this.cool();
	}

	static void register() {
		ParticleProviderRegistry.getInstance().register(Fires.SPARK, sprites -> (type, level, x, y, z, xd, yd, zd, random) -> new Spark(level, x, y, z, xd, yd, zd, sprites.get(random)));
	}

	@Override
	public void tick() {
		super.tick();
		this.cool();
	}

	private void cool() {
		float age = (float) this.age / this.lifetime;
		this.setColor(1.0F - 0.3F * age * age, 0.95F - 0.75F * age, Math.max(0.0F, 0.65F - 1.1F * age));
	}

	@Override
	protected int getLightCoords(final float part) {
		return LightCoordsUtil.FULL_BRIGHT;
	}

	@Override
	protected Layer getLayer() {
		return Layer.OPAQUE;
	}
}
