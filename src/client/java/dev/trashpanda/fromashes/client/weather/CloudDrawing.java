package dev.trashpanda.fromashes.client.weather;

import com.mojang.blaze3d.buffers.Std140Builder;
import com.mojang.blaze3d.buffers.Std140SizeCalculator;
import com.mojang.blaze3d.pipeline.RenderPipeline;
import com.mojang.blaze3d.pipeline.RenderTarget;
import com.mojang.blaze3d.systems.RenderSystem;
import com.mojang.blaze3d.vertex.DefaultVertexFormat;
import com.mojang.renderpearl.api.buffers.GpuBuffer;
import com.mojang.renderpearl.api.buffers.GpuBufferSlice;
import com.mojang.renderpearl.api.commands.RenderPass;
import com.mojang.renderpearl.api.pipeline.BindGroupLayout;
import com.mojang.renderpearl.api.pipeline.BlendFactor;
import com.mojang.renderpearl.api.pipeline.BlendFunction;
import com.mojang.renderpearl.api.pipeline.ColorTargetState;
import com.mojang.renderpearl.api.pipeline.CompareOp;
import com.mojang.renderpearl.api.pipeline.DepthStencilState;
import com.mojang.renderpearl.api.pipeline.PrimitiveTopology;
import com.mojang.renderpearl.api.pipeline.UniformType;
import com.mojang.renderpearl.api.textures.GpuTextureView;
import dev.trashpanda.fromashes.core.Ashes;
import net.minecraft.client.CloudStatus;
import net.minecraft.client.Minecraft;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.client.renderer.BindGroupLayouts;
import net.minecraft.client.renderer.MappableRingBuffer;
import net.minecraft.client.renderer.RenderPassLayouts;
import net.minecraft.client.renderer.fog.FogData;
import net.minecraft.client.renderer.pipeline.RenderPipelines;
import net.minecraft.client.renderer.state.level.CameraRenderState;
import net.minecraft.util.ARGB;
import net.minecraft.util.Mth;
import net.minecraft.world.attribute.EnvironmentAttributes;
import net.minecraft.world.phys.Vec3;
import org.joml.Matrix4f;
import org.joml.Vector3f;
import org.joml.Vector3fc;
import org.joml.Vector4fc;
import org.jspecify.annotations.Nullable;

import java.nio.ByteBuffer;
import java.util.List;
import java.util.Optional;
import java.util.OptionalDouble;
import java.util.function.Consumer;

/**
 * Draws all clouds in the place of vanilla's renderer, which knows one height and one colour. The boxes of a {@link CloudBody} stay on the
 * graphics card until the next is ready, so a frame costs two draws and no work for the processor. First only how deep they are, then the
 * colour of what is nearest: so nothing has to be sorted, and clouds are as crisp and as slightly see-through as vanilla's.
 */
public final class CloudDrawing {
	/** Lightning in the clouds that lights them at the same time, at most. */
	private static final int FLASHES = 4;
	private static final int UNIFORM_BYTES = new Std140SizeCalculator().putVec4().putVec4().putVec4().putVec4().putVec4().putVec4().putVec4().putVec4().putVec4().putVec4().get();
	private static final BindGroupLayout INFO = BindGroupLayout.builder().withUniform("WeatherClouds", UniformType.UNIFORM_BUFFER).build();
	private static final RenderPipeline DEPTH = pipeline("clouds_depth", false, null);
	private static final RenderPipeline COLOUR = pipeline("clouds", true, null);
	private static final RenderPipeline COLOUR_BEFORE_FAR_LAND = pipeline("clouds_before_far_land", true, "FAR_LAND");
	private static final RenderPipeline COLOUR_OVER_FADED_LAND = pipeline("clouds_over_faded_land", true, "FADED_LAND");
	private static final RenderPipeline LIT_DEPTH = forPack("clouds_depth_for_pack", new BlendFunction(BlendFactor.ZERO, BlendFactor.ONE));
	private static final RenderPipeline LIT_COLOUR = forPack("clouds_for_pack", BlendFunction.TRANSLUCENT);
	/** The program of a pack for coloured things without a picture: it lights them, and leaves the haze out that would hide what is farther than the chunks. */
	private static final boolean PACK_CAN = ShaderPacks.draws(LIT_DEPTH, "BASIC") && ShaderPacks.draws(LIT_COLOUR, "BASIC");

	/** What is drawn now, and what the next body is written to, a part each frame. */
	private static final class Parts {
		private final @Nullable GpuBuffer[] buffers = new GpuBuffer[4];
		private final int[] faces = new int[4];
		private @Nullable CloudBody body;
	}

	private static Parts shown = new Parts();
	private static Parts next = new Parts();
	private static int written;
	private static @Nullable MappableRingBuffer uniform;
	private static @Nullable CloudBody wanted;
	/** From the camera to where the corners are counted from. */
	private static final Vector3f origin = new Vector3f();

	private CloudDrawing() {
	}

	/** Whether the clouds are ours. */
	public static boolean isOurs() {
		return FarSky.isThere() && (PACK_CAN || !ShaderPacks.inUse());
	}

	/** Whether they are ours and a shader pack lights them. Then the pack should have none of its own. */
	public static boolean isLitByPack() {
		return PACK_CAN && FarSky.isThere() && ShaderPacks.inUse();
	}

	/** Draws clouds, sheets and what else is wanted after all land, that of Distant Horizons too, and lets the right land hide them. */
	public static void drawLast(final RenderTarget main, final FogData fog, final Consumer<RenderPass> rain) {
		if (FarLand.isReadable()) {
			try (RenderPass pass = pass(main, main.getDepthTextureView())) {
				draw(pass, COLOUR_BEFORE_FAR_LAND);
				WeatherSheets.draw(pass, false);
				rain.accept(pass);
			}

			return;
		}

		LandDepth.with(main, fog, false, depth -> {
			try (RenderPass pass = pass(main, depth)) {
				draw(pass, COLOUR_OVER_FADED_LAND);
				WeatherSheets.draw(pass, true);
			}
		});
		try (RenderPass pass = pass(main, main.getDepthTextureView())) {
			rain.accept(pass);
		}
	}

	/**
	 * Improved transparency mixes the clouds with water and smoke, so they are drawn before all land, which then covers them. What has faded of
	 * the land needs them once more.
	 */
	public static void drawOverFadedLand(final RenderTarget main, final FogData fog) {
		if (shown.body == null || ShaderPacks.inUse() || FarLand.isDrawn()) {
			return;
		}

		LandDepth.with(main, fog, true, depth -> {
			try (RenderPass pass = pass(main, depth)) {
				draw(pass, COLOUR_OVER_FADED_LAND);
			}
		});
	}

	private static RenderPass pass(final RenderTarget main, final GpuTextureView depth) {
		return RenderSystem.getDevice().createCommandEncoder()
			.createRenderPass(() -> "Weather clouds", RenderPassLayouts.COLOR_DEPTH, main.getColorTextureView(), Optional.empty(), depth, OptionalDouble.empty());
	}

	/**
	 * Distant Horizons turns the clouds of the game off, because its land cannot hide them. It can hide ours. Whoever wants no clouds turns off
	 * those of that mod as well. A shader pack with clouds of its own turns them off too, but then the setting of the player still counts.
	 */
	public static CloudStatus wanted(final CloudStatus vanilla) {
		boolean pack = isLitByPack();
		CloudStatus set = pack ? Minecraft.getInstance().options.cloudStatus().get() : vanilla;
		return set == CloudStatus.OFF && isOurs() && (pack || FarLand.isReadable()) && FarLand.wantsClouds() ? CloudStatus.FANCY : set;
	}

	/** Takes the clouds out of the sky at once, for another world. */
	static void clear() {
		shown.body = next.body = wanted = null;
	}

	/** Before the frame is drawn: what the graphics card has to know. */
	public static void prepare(final int color, final CameraRenderState camera, final float partialTicks) {
		upload(FarSky.body());
		if (shown.body == null) {
			return;
		}

		origin.set((float) (shown.body.originX + FarSky.driftX(partialTicks) - camera.pos.x), (float) -camera.pos.y, (float) (shown.body.originZ + FarSky.driftZ(partialTicks) - camera.pos.z));

		int most = 0;
		for (int faces : shown.faces) {
			most = Math.max(most, faces);
		}

		if (most > 0) {
			RenderSystem.getSequentialBuffer(PrimitiveTopology.QUADS).requestIndexCount(6 * most);
		}

		if (uniform == null) {
			uniform = new MappableRingBuffer(() -> "Weather clouds", GpuBuffer.USAGE_UNIFORM | GpuBuffer.USAGE_MAP_WRITE, UNIFORM_BYTES);
		}

		uniform.rotate();
		try (GpuBufferSlice.MappedView view = uniform.currentBuffer().map(false, true)) {
			describe(Std140Builder.intoBuffer(view.data()), color, camera, partialTicks);
		}
	}

	private static void upload(final @Nullable CloudBody body) {
		if (body != wanted) {
			wanted = body;
			written = 0;
		}

		if (body == null || body == shown.body) {
			return;
		}

		// The first one is awaited, all others can take their time.
		do {
			ByteBuffer data = body.faces[written];
			next.faces[written] = data.remaining() / (body.lit ? CloudBody.LIT_FACE_BYTES : CloudBody.FACE_BYTES);
			if (data.hasRemaining()) {
				GpuBuffer buffer = next.buffers[written];
				if (buffer == null || buffer.size() < data.remaining()) {
					if (buffer != null) {
						buffer.close();
					}

					buffer = RenderSystem.getDevice().createBuffer(() -> "Weather cloud boxes", GpuBuffer.USAGE_VERTEX | GpuBuffer.USAGE_COPY_DST, data.remaining() * 5L / 4L);
					next.buffers[written] = buffer;
				}

				RenderSystem.getDevice().createCommandEncoder().writeToBuffer(buffer.slice(0L, data.remaining()), data);
			}

			written++;
		} while (shown.body == null && written < body.faces.length);

		if (written == body.faces.length) {
			next.body = body;
			Parts before = shown;
			shown = next;
			next = before;
			written = 0;
		}
	}

	private static void describe(final Std140Builder out, final int color, final CameraRenderState camera, final float partialTicks) {
		Minecraft minecraft = Minecraft.getInstance();
		ClientLevel level = minecraft.level;
		var probe = minecraft.gameRenderer.mainCamera().attributeProbe();
		Vec3 eyes = camera.pos;
		Vector4fc tint = ARGB.vector4fFromARGB32(color);
		// The game makes all clouds darker when it rains on the player. These are dark by themselves, and twice is night at noon.
		float light = light();
		Vector3fc haze = probe.getValue(EnvironmentAttributes.FOG_COLOR, partialTicks);
		float real = minecraft.options.getEffectiveRenderDistance() * 16.0F;
		float end = Math.min(CloudBody.REACH - 100.0F, minecraft.options.cloudRange().get() * 24.0F);
		float angle = probe.getValue(EnvironmentAttributes.SUN_ANGLE, partialTicks) * Mth.DEG_TO_RAD;
		Vector4fc glow = probe.getValue(EnvironmentAttributes.SUNRISE_SUNSET_COLOR, partialTicks);
		// By day the sun outshines most of it.
		float dark = 1.0F - 0.75F * tint.y();
		out.putVec4(tint.x() * light, tint.y() * light, tint.z() * light, tint.w());
		out.putVec4(haze.x(), haze.y(), haze.z(), 0.0F);
		out.putVec4(origin.x, origin.y, origin.z, 0.0F);
		out.putVec4(real, farthest(real, camera.depthFar), end * thinsFrom(), end);
		out.putVec4(-Mth.sin(angle), Mth.cos(angle), 0.0F, 0.0F);
		out.putVec4(glow.x(), glow.y(), glow.z(), glow.w());
		List<FarThunder.Flash> flashes = minecraft.options.hideLightningFlash().get() || level == null ? List.of() : FarThunder.flashes();
		for (int i = 0; i < FLASHES; i++) {
			if (i < flashes.size()) {
				FarThunder.Flash flash = flashes.get(i);
				out.putVec4((float) (flash.x() - eyes.x), (float) (flash.z() - eyes.z), dark * flash.light(level.getGameTime() + partialTicks), 0.0F);
			} else {
				out.putVec4(0.0F, 0.0F, 0.0F, 0.0F);
			}
		}
	}

	static float light() {
		return 1.0F + 0.35F * WeatherClient.rain() + 0.9F * WeatherClient.thunder();
	}

	/** In the rain the end of the clouds would be a line on the horizon. */
	private static float thinsFrom() {
		return 0.72F - 0.5F * FarSky.smooth(WeatherClient.rain() / 0.45F);
	}

	/** Things farther than what is real are drawn closer and smaller, or the game would cut them off. All of them end up before this. */
	static float farthest(final float real, final float depthFar) {
		return Math.max(depthFar * 0.9F, real * 1.2F);
	}

	/** Into a picture of their own, for improved transparency. */
	public static void draw(final RenderPass pass) {
		draw(pass, COLOUR);
	}

	private static void draw(final RenderPass pass, final RenderPipeline colour) {
		if (shown.body == null || uniform == null) {
			return;
		}

		if (shown.body.lit || ShaderPacks.inUse()) {
			drawForPack(pass, shown.body);
			return;
		}

		RenderSystem.bindDefaultUniforms(pass);
		GpuBufferSlice transforms = colour == COLOUR_OVER_FADED_LAND ? LandDepth.transforms()
			: RenderSystem.getDynamicUniforms().writeTransform(RenderSystem.getModelViewMatrixCopy(), colour == COLOUR_BEFORE_FAR_LAND ? FarLand.fromPicture() : new Matrix4f());
		RenderSystem.AutoStorageIndexBuffer indices = RenderSystem.getSequentialBuffer(PrimitiveTopology.QUADS);
		pass.pushDebugGroup(() -> "Weather clouds");
		for (RenderPipeline pipeline : new RenderPipeline[]{DEPTH, colour}) {
			pass.setPipeline(RenderSystem.getCompiledPipeline(pipeline, pass.activeSubpass()));
			pass.setUniform("DynamicTransforms", transforms);
			pass.setUniform("WeatherClouds", uniform.currentBuffer());
			if (pipeline == COLOUR_BEFORE_FAR_LAND) {
				FarLand.bind(pass);
			} else if (pipeline == COLOUR_OVER_FADED_LAND) {
				LandDepth.bind(pass);
			}

			pass.setIndexBuffer(indices.getBuffer(), indices.type());
			for (int part = 0; part < shown.faces.length; part++) {
				GpuBuffer buffer = shown.buffers[part];
				if (buffer != null && shown.faces[part] > 0) {
					pass.setVertexBuffer(0, buffer.slice());
					pass.drawIndexed(6 * shown.faces[part], 1, 0, 0, 0);
				}
			}
		}

		pass.popDebugGroup();
	}

	/**
	 * The pack only takes corners and colours, and holds every face for one that looks along z. So the faces of each side are turned that way,
	 * and the whole drawing is turned back.
	 */
	private static void drawForPack(final RenderPass pass, final CloudBody body) {
		// Just after the player has switched the pack on or off, the clouds are still made for the other way.
		if (!body.lit || !isLitByPack()) {
			return;
		}

		RenderSystem.bindDefaultUniforms(pass);
		RenderSystem.AutoStorageIndexBuffer indices = RenderSystem.getSequentialBuffer(PrimitiveTopology.QUADS);
		GpuBufferSlice[] turned = new GpuBufferSlice[CloudBody.KINDS];
		for (int kind = 0; kind < CloudBody.KINDS; kind++) {
			turned[kind] = RenderSystem.getDynamicUniforms().writeTransform(RenderSystem.getModelViewMatrixCopy().translate(origin).mul(CloudBody.turn(kind)));
		}

		pass.pushDebugGroup(() -> "Weather clouds for a shader pack");
		for (RenderPipeline pipeline : new RenderPipeline[]{LIT_DEPTH, LIT_COLOUR}) {
			for (int kind = 0; kind < CloudBody.KINDS; kind++) {
				pass.setPipeline(RenderSystem.getCompiledPipeline(pipeline, pass.activeSubpass()));
				pass.setUniform("DynamicTransforms", turned[kind]);
				pass.setIndexBuffer(indices.getBuffer(), indices.type());
				for (int part = 0; part < shown.faces.length; part++) {
					GpuBuffer buffer = shown.buffers[part];
					int faces = body.kinds[part][kind];
					if (buffer != null && faces > 0) {
						int before = 0;
						for (int other = 0; other < kind; other++) {
							before += body.kinds[part][other];
						}

						pass.setVertexBuffer(0, buffer.slice());
						pass.drawIndexed(6 * faces, 1, 0, 4 * before, 0);
					}
				}
			}
		}

		pass.popDebugGroup();
	}

	/** What the shaders of the game would do does not matter, as the pack puts its own in their place. */
	private static RenderPipeline forPack(final String name, final BlendFunction blend) {
		return RenderPipeline.builder(RenderPipelines.GLOBALS_SNIPPET)
			.withLocation(Ashes.id("pipeline/" + name))
			.withVertexShader("core/position_color")
			.withFragmentShader("core/position_color")
			.withBindGroupLayout(BindGroupLayouts.PROJECTION)
			.withBindGroupLayout(BindGroupLayouts.DYNAMIC_TRANSFORMS)
			.withVertexBinding(0, DefaultVertexFormat.POSITION_COLOR_LIGHTMAP)
			.withPrimitiveTopology(PrimitiveTopology.QUADS)
			.withColorTargetState(new ColorTargetState(blend))
			.withDepthStencilState(new DepthStencilState(CompareOp.GREATER_THAN_OR_EQUAL, true))
			.withCull(true)
			.build();
	}

	private static RenderPipeline pipeline(final String name, final boolean colour, final @Nullable String hiddenBy) {
		RenderPipeline.Builder builder = RenderPipeline.builder(RenderPipelines.GLOBALS_SNIPPET)
			.withLocation(Ashes.id("pipeline/" + name))
			.withVertexShader(Ashes.id("core/weather_clouds"))
			.withFragmentShader(Ashes.id(colour ? "core/weather_clouds" : "core/weather_clouds_depth"))
			.withBindGroupLayout(BindGroupLayouts.PROJECTION)
			.withBindGroupLayout(BindGroupLayouts.DYNAMIC_TRANSFORMS)
			.withBindGroupLayout(INFO)
			.withVertexBinding(0, DefaultVertexFormat.POSITION_TEX_COLOR)
			.withPrimitiveTopology(PrimitiveTopology.QUADS)
			.withColorTargetState(colour ? new ColorTargetState(BlendFunction.TRANSLUCENT) : new ColorTargetState(Optional.empty(), ColorTargetState.WRITE_NONE))
			.withDepthStencilState(new DepthStencilState(CompareOp.GREATER_THAN_OR_EQUAL, true))
			.withCull(true);
		if (hiddenBy != null) {
			builder.withBindGroupLayout(BindGroupLayouts.SAMPLER0).withShaderDefine(hiddenBy);
		}

		return builder.build();
	}
}
