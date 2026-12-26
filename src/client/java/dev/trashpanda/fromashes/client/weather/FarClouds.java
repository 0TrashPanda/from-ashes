package dev.trashpanda.fromashes.client.weather;

import com.mojang.blaze3d.pipeline.RenderPipeline;
import com.mojang.renderpearl.api.commands.RenderPass;
import com.mojang.renderpearl.api.pipeline.BlendFunction;
import com.mojang.renderpearl.api.pipeline.ColorTargetState;
import com.mojang.renderpearl.api.pipeline.DepthStencilState;
import com.mojang.renderpearl.api.pipeline.PrimitiveTopology;
import dev.trashpanda.fromashes.core.Ashes;
import net.minecraft.client.CloudStatus;
import net.minecraft.client.renderer.BindGroupLayouts;
import net.minecraft.client.renderer.pipeline.RenderPipelines;
import org.joml.Matrix4f;

/**
 * Vanilla's clouds together with Distant Horizons. That mod turns them off, because they would be drawn over its land, and has simple ones of
 * its own. Ours can be hidden by its land, so they stay on.
 */
public final class FarClouds {
	private static final RenderPipeline FANCY = pipeline(true);
	private static final RenderPipeline FLAT = pipeline(false);

	private FarClouds() {
	}

	/** Whoever wants no clouds turns off those of Distant Horizons as well. */
	public static CloudStatus wanted(final CloudStatus vanilla) {
		return vanilla == CloudStatus.OFF && FarSky.clouds() != null && isExact() && FarLand.wantsClouds() ? CloudStatus.FANCY : vanilla;
	}

	/** Whether the graphics card can compare every point of a cloud with the far land. */
	public static boolean isExact() {
		return FarLand.isThere() && !ShaderPacks.inUse() && FarLand.hasDepth();
	}

	public static RenderPipeline pipeline(final RenderPipeline vanilla) {
		return !isExact() ? vanilla : vanilla.isCull() ? FANCY : FLAT;
	}

	public static Matrix4f fromPicture() {
		return FarLand.fromPicture();
	}

	public static void bind(final RenderPass pass) {
		if (isExact()) {
			FarLand.bind(pass);
		}
	}

	private static RenderPipeline pipeline(final boolean fancy) {
		return RenderPipeline.builder(RenderPipelines.GLOBALS_SNIPPET)
			.withLocation(Ashes.id("pipeline/clouds_before_far_land" + (fancy ? "" : "_flat")))
			.withVertexShader("core/clouds")
			.withFragmentShader(Ashes.id("core/clouds_before_far_land"))
			.withColorTargetState(new ColorTargetState(BlendFunction.TRANSLUCENT))
			.withPrimitiveTopology(PrimitiveTopology.QUADS)
			.withBindGroupLayout(BindGroupLayouts.PROJECTION)
			.withBindGroupLayout(BindGroupLayouts.DYNAMIC_TRANSFORMS)
			.withBindGroupLayout(BindGroupLayouts.FOG)
			.withBindGroupLayout(BindGroupLayouts.CLOUD_INFO)
			.withBindGroupLayout(BindGroupLayouts.SAMPLER0)
			.withDepthStencilState(DepthStencilState.DEFAULT)
			.withCull(fancy)
			.build();
	}
}
