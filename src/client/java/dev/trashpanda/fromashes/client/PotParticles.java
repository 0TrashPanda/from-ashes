package dev.trashpanda.fromashes.client;

import dev.trashpanda.fromashes.cooking.Cooking;
import net.fabricmc.fabric.api.client.particle.v1.ParticleProviderRegistry;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.client.particle.SingleQuadParticle;
import net.minecraft.client.particle.SpriteSet;
import net.minecraft.util.Mth;

/** What moves in and over a hot pot. */
final class PotParticles {
	private PotParticles() {
	}

	static void register() {
		ParticleProviderRegistry.getInstance().register(Cooking.BUBBLE, sprites -> (type, level, x, y, z, xd, yd, zd, random) -> new Bubble(level, x, y, z, (float) xd, (float) yd, (float) zd, sprites));
		ParticleProviderRegistry.getInstance().register(Cooking.STEAM, sprites -> (type, level, x, y, z, xd, yd, zd, random) -> new Steam(level, x, y, z, yd, sprites));
	}

	/** Swells where it is, and bursts. */
	private static final class Bubble extends SingleQuadParticle {
		private final SpriteSet sprites;

		private Bubble(final ClientLevel level, final double x, final double y, final double z, final float red, final float green, final float blue, final SpriteSet sprites) {
			super(level, x, y, z, sprites.first());
			this.sprites = sprites;
			this.setColor(red, green, blue);
			this.setParticleSpeed(0.0, 0.0, 0.0);
			this.quadSize = 0.035F + 0.03F * this.random.nextFloat();
			this.lifetime = 9 + this.random.nextInt(10);
			this.gravity = 0.0F;
			this.hasPhysics = false;
		}

		@Override
		public void tick() {
			super.tick();
			if (this.isAlive()) {
				this.setSpriteFromAge(this.sprites);
			}
		}

		@Override
		protected Layer getLayer() {
			return Layer.TRANSLUCENT;
		}
	}

	/** White and thin, wider as it rises. */
	private static final class Steam extends SingleQuadParticle {
		private static final float THICK = 0.3F;

		private Steam(final ClientLevel level, final double x, final double y, final double z, final double up, final SpriteSet sprites) {
			super(level, x, y, z, sprites.get(level.getRandom()));
			this.setParticleSpeed(0.006 * (this.random.nextFloat() - 0.5F), up * (0.8 + 0.4 * this.random.nextFloat()), 0.006 * (this.random.nextFloat() - 0.5F));
			this.quadSize = 0.10F + 0.06F * this.random.nextFloat();
			this.lifetime = 30 + this.random.nextInt(25);
			this.friction = 0.985F;
			this.gravity = 0.0F;
			this.hasPhysics = false;
			this.alpha = 0.0F;
			this.roll = Mth.TWO_PI * this.random.nextFloat();
			this.oRoll = this.roll;
		}

		@Override
		public void tick() {
			super.tick();
			float age = (float) this.age / this.lifetime;
			this.setAlpha(THICK * Math.min(1.0F, age * 5.0F) * (1.0F - age));
		}

		@Override
		public float getQuadSize(final float part) {
			return this.quadSize * (1.0F + 1.6F * Math.min(1.0F, (this.age + part) / this.lifetime));
		}

		@Override
		protected Layer getLayer() {
			return Layer.TRANSLUCENT;
		}
	}
}
