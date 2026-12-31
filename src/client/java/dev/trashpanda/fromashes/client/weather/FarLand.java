package dev.trashpanda.fromashes.client.weather;

import com.mojang.blaze3d.systems.RenderSystem;
import com.mojang.renderpearl.api.commands.RenderPass;
import com.mojang.renderpearl.api.textures.FilterMode;
import com.mojang.renderpearl.api.textures.GpuSampler;
import com.mojang.renderpearl.api.textures.GpuTexture;
import com.mojang.renderpearl.api.textures.GpuTextureView;
import com.seibel.distanthorizons.api.DhApi;
import com.seibel.distanthorizons.api.enums.config.EDhApiDepthRange;
import com.seibel.distanthorizons.api.interfaces.render.IDhApiBlazeTextureWrapper;
import com.seibel.distanthorizons.api.methods.events.DhApiEventRegister;
import com.seibel.distanthorizons.api.methods.events.abstractEvents.DhApiBeforeRenderPassEvent;
import com.seibel.distanthorizons.api.methods.events.sharedParameterObjects.DhApiEventParam;
import com.seibel.distanthorizons.api.methods.events.sharedParameterObjects.DhApiRenderParam;
import com.seibel.distanthorizons.api.objects.DhApiResult;
import com.seibel.distanthorizons.api.objects.math.DhApiMat4f;
import dev.trashpanda.fromashes.core.Ashes;
import net.fabricmc.loader.api.FabricLoader;
import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.texture.ExternalTextureProvider;
import net.minecraft.client.renderer.texture.TextureHandle;
import net.minecraft.resources.Identifier;
import org.joml.Matrix4f;
import org.jspecify.annotations.Nullable;

import java.util.Objects;

/** Distant Horizons draws land beyond the chunks, and clouds of its own that know nothing of the weather. */
final class FarLand {
	/** The depth of its picture, under a name that the game can bind. */
	static final Identifier DEPTH = Ashes.id("far_land_depth");
	private static final boolean THERE = FabricLoader.getInstance().isModLoaded("distanthorizons");

	private static boolean hidden;
	private static boolean depthNamed;

	private FarLand() {
	}

	static void register() {
		if (THERE) {
			Depth.listen();
		}
	}

	static boolean isThere() {
		return THERE;
	}

	/** Its clouds are only hidden as long as the weather draws some. The settings of the player are not changed. */
	static void hideClouds(final boolean hide) {
		if (THERE && hide != hidden) {
			hidden = Clouds.hide(hide) == hide;
		}
	}

	private static boolean hasDepth() {
		if (!Depth.find()) {
			return false;
		}

		if (!depthNamed) {
			depthNamed = true;
			Minecraft.getInstance().getTextureManager().registerProvider(DEPTH, new ExternalTextureProvider(new Depth(), (identifier, folder) -> {
			}));
		}

		return true;
	}

	/** Whether the graphics card can compare every point of a cloud with the far land. */
	static boolean isReadable() {
		return THERE && !ShaderPacks.inUse() && hasDepth();
	}

	/** Whether it draws land behind the end of that of the game, so that no end shows. */
	static boolean isDrawn() {
		return THERE && Clouds.landWanted();
	}

	/** How deep that land is when a shader pack draws it, or null when it does not. Read it only between two passes of drawing. */
	static @Nullable GpuTextureView depthForPack() {
		return THERE && Depth.seen ? ShaderPacks.farLandDepth() : null;
	}

	static void bind(final RenderPass pass) {
		TextureHandle depth = Minecraft.getInstance().getTextureManager().getTexture(DEPTH);
		pass.setUniform("Sampler0", depth.textureView(), depth.sampler());
	}

	/** Whether the player lets the mod draw clouds. */
	static boolean wantsClouds() {
		return THERE && Clouds.wanted();
	}

	/** From a place in its picture, 0 to 1 to each side, and the depth there, to a place before the eyes. */
	static Matrix4f fromPicture() {
		return new Matrix4f(Depth.FROM_PICTURE);
	}

	/** Loaded only when the mod is there. */
	private static final class Clouds {
		static boolean landWanted() {
			return DhApi.Delayed.configs != null && DhApi.Delayed.configs.graphics().renderingEnabled().getValue();
		}

		static boolean wanted() {
			return DhApi.Delayed.configs != null && DhApi.Delayed.configs.graphics().genericRendering().cloudRenderingEnabled().getTrueValue();
		}

		/** @return whether they are hidden now */
		static boolean hide(final boolean hide) {
			if (DhApi.Delayed.configs == null) {
				return false;
			}

			var clouds = DhApi.Delayed.configs.graphics().genericRendering().cloudRenderingEnabled();
			if (hide) {
				return clouds.setValue(false, "From Ashes");
			}

			clouds.clearValue();
			return false;
		}
	}

	/** Loaded only when the mod is there. */
	private static final class Depth implements TextureHandle {
		private static final Matrix4f FROM_PICTURE = new Matrix4f();
		private static @Nullable GpuTexture texture;
		private static @Nullable GpuTextureView view;
		private static boolean seen;

		static void listen() {
			DhApiEventRegister.on(DhApiBeforeRenderPassEvent.class, new DhApiBeforeRenderPassEvent() {
				@Override
				public void beforeRender(final DhApiEventParam<DhApiRenderParam> event) {
					DhApiMat4f m = event.value.dhProjectionMatrix;
					boolean fromZero = DhApi.Delayed.renderProxy.getDepthRange() == EDhApiDepthRange.ZERO_TO_POS_ONE;
					new Matrix4f(m.m00, m.m10, m.m20, m.m30, m.m01, m.m11, m.m21, m.m31, m.m02, m.m12, m.m22, m.m32, m.m03, m.m13, m.m23, m.m33).invert(FROM_PICTURE)
						.translate(-1.0F, -1.0F, fromZero ? 0.0F : -1.0F).scale(2.0F, 2.0F, fromZero ? 1.0F : 2.0F);
					seen = true;
				}
			});
		}

		/** The texture is made anew when the window changes its size. */
		static boolean find() {
			if (!seen || DhApi.Delayed.renderProxy == null) {
				return false;
			}

			DhApiResult<IDhApiBlazeTextureWrapper> found = DhApi.Delayed.renderProxy.getDhDepthTextureBlazeWrapper();
			GpuTexture now = found.success && found.payload != null ? texture(found.payload.getWrappedMcObject()) : null;
			if (now == null || now.isClosed()) {
				return false;
			}

			if (now != texture) {
				if (view != null) {
					view.close();
				}

				texture = now;
				view = RenderSystem.getDevice().createTextureView(now);
			}

			return true;
		}

		private static @Nullable GpuTexture texture(final @Nullable Object wrapped) {
			if (wrapped instanceof Object[] parts) {
				for (Object part : parts) {
					if (part instanceof GpuTexture found) {
						return found;
					}
				}
			}

			return wrapped instanceof GpuTexture found ? found : null;
		}

		@Override
		public GpuTextureView textureView() {
			return Objects.requireNonNull(view);
		}

		@Override
		public GpuSampler sampler() {
			return RenderSystem.getSamplerCache().getClampToEdge(FilterMode.NEAREST);
		}
	}
}
