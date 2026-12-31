package dev.trashpanda.fromashes.client.weather;

import com.mojang.blaze3d.pipeline.RenderPipeline;
import com.mojang.blaze3d.pipeline.RenderTarget;
import com.mojang.blaze3d.systems.RenderSystem;
import com.mojang.renderpearl.api.GpuFormat;
import com.mojang.renderpearl.api.buffers.GpuBufferSlice;
import com.mojang.renderpearl.api.commands.RenderPass;
import com.mojang.renderpearl.api.pipeline.CompareOp;
import com.mojang.renderpearl.api.pipeline.DepthStencilState;
import com.mojang.renderpearl.api.pipeline.PrimitiveTopology;
import com.mojang.renderpearl.api.textures.FilterMode;
import com.mojang.renderpearl.api.textures.GpuSampler;
import com.mojang.renderpearl.api.textures.GpuTexture;
import com.mojang.renderpearl.api.textures.GpuTextureView;
import dev.trashpanda.fromashes.core.Ashes;
import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.BindGroupLayouts;
import net.minecraft.client.renderer.RenderPassLayouts;
import net.minecraft.client.renderer.fog.FogData;
import net.minecraft.resources.Identifier;
import org.joml.Matrix4f;
import org.joml.Vector3f;
import org.joml.Vector4f;
import org.jspecify.annotations.Nullable;

import java.util.function.Consumer;

/**
 * What hides clouds and far rain, in a depth picture of its own. It differs from that of the game in two ways. Land that has faded into the
 * sky hides nothing any more, so a dark cloud is seen behind the last trees and not a bright sky in their shape. And with a shader pack the
 * land of Distant Horizons hides them as well. The picture of the game must not learn of that land, or the pack would put its haze and its
 * water in the wrong place.
 */
public final class LandDepth {
	private static final RenderPipeline LAND = land("land_depth", false, false);
	private static final RenderPipeline ONLY_FADED = land("faded_land_depth", false, false, "ONLY_FADED");
	private static final RenderPipeline LAND_FOR_PACK = land("land_depth_for_pack", true, false);
	private static final RenderPipeline LAND_AND_FAR_LAND_FOR_PACK = land("land_and_far_land_depth_for_pack", true, true);
	private static final RenderPipeline CLOUDS = depth("cloud_depth", Identifier.withDefaultNamespace("core/screentriangle"), Ashes.id("core/cloud_depth")).withBindGroupLayout(BindGroupLayouts.SAMPLER0_SAMPLER1).build();
	private static final Vector4f WHITE = new Vector4f(1.0F);
	/** Spreads the points of one picture between those of the ones before. */
	private static final float NEXT = 0.618034F;

	private static @Nullable GpuTexture ours;
	private static @Nullable GpuTextureView oursView;
	/** The same before the clouds were drawn. */
	private static @Nullable GpuTexture before;
	private static @Nullable GpuTextureView beforeView;
	private static @Nullable GpuTextureView land;
	private static @Nullable GpuBufferSlice transforms;
	private static float picture;

	private LandDepth() {
	}

	/**
	 * Draws with this depth.
	 *
	 * @param fog  of this frame. It says where the land fades
	 * @param only whether everything but faded land hides them, because they are in the picture already
	 * @param what draws clouds and sheets
	 */
	public static void with(final RenderTarget main, final FogData fog, final boolean only, final Consumer<GpuTextureView> what) {
		if (ours == null || ours.getWidth(0) != main.width || ours.getHeight(0) != main.height) {
			make(main.width, main.height);
		}

		land = main.getDepthTextureView();
		boolean pack = ShaderPacks.inUse();
		GpuTextureView far = pack ? FarLand.depthForPack() : null;
		Matrix4f fromFar = far != null ? ShaderPacks.fromFarLandPicture() : null;
		if (fromFar == null) {
			far = null;
		}

		picture = (picture + NEXT) % 1.0F;
		// Where Distant Horizons goes on with the land, nothing fades.
		Vector3f fades = FarLand.isDrawn() ? new Vector3f() : pack
			? new Vector3f(0.0F, Minecraft.getInstance().options.getEffectiveRenderDistance() * 16.0F, picture)
			: new Vector3f(fog.renderDistanceStart, fog.renderDistanceEnd, 0.0F);
		transforms = RenderSystem.getDynamicUniforms().writeTransform(RenderSystem.getModelViewMatrixCopy(), WHITE, fades, fromFar != null ? fromFar : new Matrix4f());
		fill(only ? ONLY_FADED : !pack ? LAND : far != null ? LAND_AND_FAR_LAND_FOR_PACK : LAND_FOR_PACK, oursView, transforms, land, far);
		if (pack) {
			RenderSystem.getDevice().createCommandEncoder().copyTextureToTexture(ours, before, 0, 0, 0, 0, 0, main.width, main.height);
		}

		what.accept(oursView);
		if (pack) {
			// The pack goes on with the depth of the game, for its light and its haze, so it has to know where a cloud is.
			fill(CLOUDS, land, null, oursView, beforeView);
		}
	}

	private static void make(final int width, final int height) {
		if (ours != null) {
			oursView.close();
			ours.close();
			beforeView.close();
			before.close();
		}

		int usage = GpuTexture.USAGE_TEXTURE_BINDING | GpuTexture.USAGE_RENDER_ATTACHMENT | GpuTexture.USAGE_COPY_SRC | GpuTexture.USAGE_COPY_DST;
		ours = RenderSystem.getDevice().createTexture(() -> "Weather land depth", usage, GpuFormat.D32_FLOAT, width, height, 1, 1);
		oursView = RenderSystem.getDevice().createTextureView(ours);
		before = RenderSystem.getDevice().createTexture(() -> "Weather land depth before clouds", usage, GpuFormat.D32_FLOAT, width, height, 1, 1);
		beforeView = RenderSystem.getDevice().createTextureView(before);
	}

	/** What such a shader has to know: how to look, and from where until where the land fades. */
	static GpuBufferSlice transforms() {
		return transforms;
	}

	/** For a shader that asks how far the land has faded behind a thing. */
	static void bind(final RenderPass pass) {
		pass.setUniform("Sampler0", land, nearest());
	}

	private static GpuSampler nearest() {
		return RenderSystem.getSamplerCache().getClampToEdge(FilterMode.NEAREST);
	}

	private static void fill(final RenderPipeline pipeline, final GpuTextureView into, final @Nullable GpuBufferSlice transforms, final GpuTextureView first, final @Nullable GpuTextureView second) {
		try (RenderPass pass = RenderSystem.getDevice().createCommandEncoder().createRenderPass(() -> "Weather land depth", RenderPassLayouts.DEPTH_ONLY, into)) {
			RenderSystem.bindDefaultUniforms(pass);
			pass.setPipeline(RenderSystem.getCompiledPipeline(pipeline, pass.activeSubpass()));
			pass.setUniform("Sampler0", first, nearest());
			if (transforms != null) {
				pass.setUniform("DynamicTransforms", transforms);
			}

			if (second != null) {
				pass.setUniform("Sampler1", second, nearest());
			}

			pass.draw(3, 1, 0, 0);
		}
	}

	private static RenderPipeline land(final String name, final boolean pack, final boolean farLand, final String... defines) {
		RenderPipeline.Builder builder = depth(name, Ashes.id("core/land_depth"), Ashes.id("core/land_depth"))
			.withBindGroupLayout(BindGroupLayouts.PROJECTION)
			.withBindGroupLayout(BindGroupLayouts.DYNAMIC_TRANSFORMS)
			.withBindGroupLayout(farLand ? BindGroupLayouts.SAMPLER0_SAMPLER1 : BindGroupLayouts.SAMPLER0);
		for (String define : defines) {
			builder.withShaderDefine(define);
		}

		if (pack) {
			builder.withShaderDefine("FOR_PACK");
		}

		if (farLand) {
			builder.withShaderDefine("FAR_LAND");
		}

		return builder.build();
	}

	/** Fills the whole picture with depth and nothing else. */
	private static RenderPipeline.Builder depth(final String name, final Identifier vertices, final Identifier fragments) {
		return RenderPipeline.builder()
			.withLocation(Ashes.id("pipeline/" + name))
			.withVertexShader(vertices)
			.withFragmentShader(fragments)
			.withPrimitiveTopology(PrimitiveTopology.TRIANGLES)
			.withDepthStencilState(new DepthStencilState(CompareOp.ALWAYS_PASS, true));
	}
}
