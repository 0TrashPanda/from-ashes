package dev.trashpanda.fromashes.client.weather;

import com.mojang.blaze3d.pipeline.RenderPipeline;
import com.mojang.blaze3d.systems.RenderSystem;
import com.mojang.blaze3d.vertex.BufferBuilder;
import com.mojang.blaze3d.vertex.ByteBufferBuilder;
import com.mojang.blaze3d.vertex.DefaultVertexFormat;
import com.mojang.blaze3d.vertex.MeshData;
import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
import com.mojang.renderpearl.api.buffers.GpuBuffer;
import com.mojang.renderpearl.api.buffers.GpuBufferSlice;
import com.mojang.renderpearl.api.commands.RenderPass;
import com.mojang.renderpearl.api.pipeline.BlendFunction;
import com.mojang.renderpearl.api.pipeline.ColorTargetState;
import com.mojang.renderpearl.api.pipeline.CompareOp;
import com.mojang.renderpearl.api.pipeline.DepthStencilState;
import com.mojang.renderpearl.api.pipeline.PrimitiveTopology;
import dev.trashpanda.fromashes.core.Ashes;
import net.fabricmc.fabric.api.client.rendering.v1.level.LevelSubmitContext;
import net.minecraft.client.CloudStatus;
import net.minecraft.client.Minecraft;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.client.renderer.BindGroupLayouts;
import net.minecraft.client.renderer.pipeline.RenderPipelines;
import net.minecraft.client.renderer.pipeline.variant.DebugPrimitiveRenderPipelineVariant;
import net.minecraft.client.renderer.rendertype.RenderSetup;
import net.minecraft.client.renderer.rendertype.RenderType;
import net.minecraft.client.renderer.state.level.CameraRenderState;
import net.minecraft.core.BlockPos;
import net.minecraft.util.Mth;
import net.minecraft.util.RandomSource;
import net.minecraft.world.attribute.EnvironmentAttributes;
import net.minecraft.world.level.biome.Biome;
import net.minecraft.world.phys.Vec3;
import org.joml.Matrix4f;
import org.joml.Vector3fc;
import org.joml.Vector4fc;
import org.jspecify.annotations.Nullable;

import java.nio.ByteBuffer;

/**
 * What a player sees of weather that is somewhere else, besides the clouds: the curtain that hangs from them, mist in the valleys, lightning far
 * away and the grey inside of a cloud. Soft sheets around the camera, dense where the map of the sky says so, so there is no edge to see. They
 * are drawn right after the clouds, which hide them and shine through them. Without clouds the game draws them, together with other
 * see-through things.
 */
public final class WeatherSheets {
	private static final int SIDES = 80;
	private static final float[] COS = new float[SIDES + 1];
	private static final float[] SIN = new float[SIDES + 1];

	/** Closer than the first, the falling rain itself is drawn. */
	private static final float[] CURTAINS = {70, 105, 150, 205, 270, 350, 445, 560, 695, 855, 1_045, 1_270, 1_540, 1_860, 2_240, 2_700};
	/** A pack takes much longer for each of them, and its clouds end sooner. */
	private static final float[] CURTAINS_FOR_PACK = {70, 110, 165, 235, 325, 440, 580, 760, 980, 1_250, 1_600};
	private static final float[] MIST_RINGS = {0, 25, 55, 90, 130, 180, 240, 310, 390, 480, 600, 740, 900, 1_100, 1_350};
	private static final float[] MIST_LAYERS = {-3.0F, 0.0F, 3.0F, 6.0F};
	/** Every layer ends in a line on a slope. With a pack there are more and thinner ones, or the mist would look like a pond. */
	private static final float[] MIST_LAYERS_FOR_PACK = {-4.5F, -3.0F, -1.5F, 0.0F, 1.5F, 3.0F, 4.5F, 6.0F, 7.5F, 9.0F};
	private static final float[] MIST_WALLS = {14, 24, 36, 52, 72, 98, 130, 170, 220, 285, 370, 480, 620, 800, 1_020, 1_300};
	/** How high the mist reaches above the land. */
	private static final float MIST_TOP = 11.0F;
	/** With a pack there is no other fog than these walls, not even around the eyes. So they are thicker, and as high as a small tree. */
	private static final float MIST_TOP_FOR_PACK = 17.0F;
	/** Curtains reach a bit into the cloud, so no gap shows between them. */
	private static final float INTO_CLOUD = 8.0F;
	/** So far curtains go on below the land where Distant Horizons draws it. Where it has none yet, they fade out there instead of ending in a line. */
	private static final float BELOW_LAND = 80.0F;
	/** Close by they would cover much of the picture, so they never look longer than this part of the distance. */
	private static final float LOOKS_BELOW_LAND = 0.09F;
	/** Balls of grey around the eyes inside of a cloud. The fog of the game does not hide the sky, and Distant Horizons takes it away. */
	private static final float[] INSIDE = {90, 55, 32, 18};
	private static final int INSIDE_BANDS = 8;
	private static final float INSIDE_HIDES = 0.55F;
	/** So many blocks of heavy rain hide most of what is behind them. */
	private static final float RAIN_HIDES = 380.0F;
	/** Colour and nothing else. Drawn from far to near, so it needs no sorting. */
	private static final RenderType SHEETS = RenderType.create("from_ashes_weather",
		RenderSetup.builder(stage -> RenderPipelines.debugPrimitive(new RenderPipelines.DebugPrimitiveParameters(DebugPrimitiveRenderPipelineVariant.QUADS, stage))).createRenderSetup());
	private static final RenderPipeline BEFORE_FAR_LAND = pipeline("before_far_land", null);
	private static final RenderPipeline OVER_FADED_LAND = pipeline("over_faded_land", "FADED_LAND");
	private static final RenderPipeline LIT_BY_PACK = forPack();
	/** That of vanilla for lightning, because Iris knows which program of the pack belongs to it. */
	private static final RenderPipeline LIGHT_BY_PACK = RenderPipelines.additiveVisualEffect(new RenderPipelines.AdditiveVisualEffectParameters(PrimitiveTopology.QUADS, null));
	private static final boolean PACK_CAN = ShaderPacks.draws(LIT_BY_PACK, "BASIC");
	private static final Matrix4f FROM_BELOW = CloudBody.turn(CloudBody.DOWN);
	/** For each corner: x, y, z, red, green, blue, alpha and the real distance. */
	private static final int VALUES = 8;
	private static final float FAR = 3_100.0F;
	/** With a pack: how often the core of a bolt is drawn, and how far its light reaches along the cloud. */
	private static final int CORES = 5;
	/** How bright mist is with a pack. */
	private static final float MIST_SHINES = 1.3F;
	/** Drops of water take all colours alike, so mist is greyer than the sky. */
	private static final float MIST_GREY = 0.6F;
	/** How much of its colour mist takes from a low sun. */
	private static final float MIST_WARM = 0.8F;
	private static final float[] GLOWS = {0, 45, 100, 170, 260};
	private static final float SEEN = 0.004F;

	/** What one draw needs, and how much of it there is in this frame. */
	private static final class Batch {
		private @Nullable GpuBuffer buffer;
		private int corners;

		private void fill(final BufferBuilder builder) {
			try (MeshData mesh = builder.build()) {
				if (mesh == null) {
					return;
				}

				ByteBuffer data = mesh.vertexBuffer();
				if (this.buffer == null || this.buffer.size() < data.remaining()) {
					if (this.buffer != null) {
						this.buffer.close();
					}

					this.buffer = RenderSystem.getDevice().createBuffer(() -> "Weather sheets", GpuBuffer.USAGE_VERTEX | GpuBuffer.USAGE_COPY_DST, data.remaining() * 3L / 2L);
				}

				RenderSystem.getDevice().createCommandEncoder().writeToBuffer(this.buffer.slice(0L, data.remaining()), data);
				this.corners = mesh.drawState().indexCount();
				RenderSystem.getSequentialBuffer(PrimitiveTopology.QUADS).requestIndexCount(this.corners);
			}
		}

		private void draw(final RenderPass pass, final RenderPipeline pipeline, final GpuBufferSlice transforms) {
			if (this.corners == 0 || this.buffer == null) {
				return;
			}

			pass.setPipeline(RenderSystem.getCompiledPipeline(pipeline, pass.activeSubpass()));
			pass.setUniform("DynamicTransforms", transforms);
			if (pipeline == BEFORE_FAR_LAND) {
				FarLand.bind(pass);
			} else if (pipeline == OVER_FADED_LAND) {
				LandDepth.bind(pass);
			}

			RenderSystem.AutoStorageIndexBuffer indices = RenderSystem.getSequentialBuffer(PrimitiveTopology.QUADS);
			pass.setIndexBuffer(indices.getBuffer(), indices.type());
			pass.setVertexBuffer(0, this.buffer.slice());
			pass.drawIndexed(this.corners, 1, 0, 0, 0);
		}
	}

	private static final Batch ALL = new Batch();
	/** With a pack only: what is added to the picture. */
	private static final Batch LIGHT = new Batch();
	private static final ByteBufferBuilder BYTES = new ByteBufferBuilder(1 << 18);

	static {
		for (int side = 0; side <= SIDES; side++) {
			double angle = Math.PI * 2.0 * (side % SIDES) / SIDES;
			COS[side] = (float) Math.cos(angle);
			SIN[side] = (float) Math.sin(angle);
		}
	}

	private WeatherSheets() {
	}

	/** For whoever draws no clouds, and for improved transparency, which mixes all sheets by itself. A pack cannot draw them this way. */
	static void submit(final LevelSubmitContext context) {
		if (ShaderPacks.inUse()) {
			return;
		}

		Minecraft minecraft = Minecraft.getInstance();
		boolean clouds = CloudDrawing.wanted(minecraft.options.getCloudStatus()) != CloudStatus.OFF;
		if (minecraft.gameRenderer.useImprovedTransparency() || !clouds) {
			Drawing drawing = drawing(true, context.levelState().cameraRenderState);
			if (drawing != null) {
				context.submitNodeCollector().submitCustomGeometry(context.poseStack(), SHEETS, drawing::draw);
			}
		}
	}

	/** Before the frame is drawn: brings the sheets to the graphics card. */
	public static void prepare(final CameraRenderState camera) {
		ALL.corners = LIGHT.corners = 0;
		Drawing drawing = Minecraft.getInstance().gameRenderer.useImprovedTransparency() ? null : drawing(false, camera);
		if (drawing == null) {
			return;
		}

		BufferBuilder builder = new BufferBuilder(BYTES, PrimitiveTopology.QUADS, drawing.lit ? DefaultVertexFormat.POSITION_COLOR_LIGHTMAP : DefaultVertexFormat.POSITION_TEX_COLOR);
		drawing.draw(new PoseStack().last(), builder);
		ALL.fill(builder);
		if (drawing.lit) {
			BufferBuilder light = new BufferBuilder(BYTES, PrimitiveTopology.QUADS, DefaultVertexFormat.POSITION_COLOR);
			drawing.drawLight(new PoseStack().last(), light);
			LIGHT.fill(light);
		}
	}

	/** @param faded whether the land of the game fades, or that of Distant Horizons goes on behind it */
	static void draw(final RenderPass pass, final boolean faded) {
		if (ALL.corners + LIGHT.corners == 0) {
			return;
		}

		// Not left to the clouds: there may be none, as just after the player has switched a shader pack on or off.
		RenderSystem.bindDefaultUniforms(pass);
		pass.pushDebugGroup(() -> "Weather sheets");
		Matrix4f view = RenderSystem.getModelViewMatrixCopy();
		if (CloudDrawing.isLitByPack()) {
			ALL.draw(pass, LIT_BY_PACK, RenderSystem.getDynamicUniforms().writeTransform(view.mul(FROM_BELOW, new Matrix4f())));
			LIGHT.draw(pass, LIGHT_BY_PACK, RenderSystem.getDynamicUniforms().writeTransform(view));
		} else {
			ALL.draw(pass, faded ? OVER_FADED_LAND : BEFORE_FAR_LAND, faded ? LandDepth.transforms() : RenderSystem.getDynamicUniforms().writeTransform(view, FarLand.fromPicture()));
		}

		pass.popDebugGroup();
	}

	/** @param byGame whether the game draws it, which knows places and colours only */
	private static @Nullable Drawing drawing(final boolean byGame, final CameraRenderState camera) {
		Minecraft minecraft = Minecraft.getInstance();
		ClientLevel level = minecraft.level;
		SkyMap map = FarSky.shown();
		boolean pack = ShaderPacks.inUse();
		if (level == null || map == null || pack && !(PACK_CAN && CloudDrawing.isLitByPack()) || map.mostRain < 0.02F && map.mostMist < 0.02F && WeatherClient.inside() <= 0.0F) {
			return null;
		}

		boolean exact = !byGame && (FarLand.isReadable() || FarLand.depthForPack() != null);
		return new Drawing(byGame, exact, pack, level, map, camera.pos, camera.depthFar, minecraft.getDeltaTracker().getGameTimeDeltaPartialTick(false));
	}

	/** Colour and nothing else, drawn over the clouds. Only before the land of Distant Horizons, which the game itself knows nothing about, or over land that has faded. */
	private static RenderPipeline pipeline(final String name, final @Nullable String hiddenBy) {
		RenderPipeline.Builder builder = RenderPipeline.builder(RenderPipelines.GLOBALS_SNIPPET)
			.withLocation(Ashes.id("pipeline/weather_sheet_" + name))
			.withBindGroupLayout(BindGroupLayouts.PROJECTION)
			.withBindGroupLayout(BindGroupLayouts.DYNAMIC_TRANSFORMS)
			.withBindGroupLayout(BindGroupLayouts.SAMPLER0)
			.withVertexShader(Ashes.id("core/weather_sheet"))
			.withFragmentShader(Ashes.id("core/weather_sheet"))
			.withVertexBinding(0, DefaultVertexFormat.POSITION_TEX_COLOR)
			.withPrimitiveTopology(PrimitiveTopology.QUADS)
			.withCull(false)
			.withColorTargetState(new ColorTargetState(BlendFunction.TRANSLUCENT))
			.withDepthStencilState(new DepthStencilState(CompareOp.GREATER_THAN_OR_EQUAL, false));
		if (hiddenBy != null) {
			builder.withShaderDefine(hiddenBy);
		}

		return builder.build();
	}

	/** What the shaders of the game would do does not matter, as the pack puts its own in their place. */
	private static RenderPipeline forPack() {
		return RenderPipeline.builder(RenderPipelines.GLOBALS_SNIPPET)
			.withLocation(Ashes.id("pipeline/weather_sheet_for_pack"))
			.withVertexShader("core/position_color")
			.withFragmentShader("core/position_color")
			.withBindGroupLayout(BindGroupLayouts.PROJECTION)
			.withBindGroupLayout(BindGroupLayouts.DYNAMIC_TRANSFORMS)
			.withVertexBinding(0, DefaultVertexFormat.POSITION_COLOR_LIGHTMAP)
			.withPrimitiveTopology(PrimitiveTopology.QUADS)
			.withCull(false)
			.withColorTargetState(new ColorTargetState(BlendFunction.TRANSLUCENT))
			.withDepthStencilState(new DepthStencilState(CompareOp.GREATER_THAN_OR_EQUAL, false))
			.build();
	}

	/** One frame. */
	private static final class Drawing {
		private final SkyMap map;
		private final Vec3 camera;
		private final double time;
		private final float light;
		private final Vector3fc haze;
		private final boolean snow;
		/** Up to here everything is where it is. Farther things are drawn closer and smaller, or the game would cut them off. */
		private final float real;
		/** Up to here there is land. */
		private final float land;
		private final float farthest;
		private final boolean flashes;
		private final SkyMap.Spot spot = new SkyMap.Spot();
		/** How far away the curtains are. */
		private final float[] rings;
		/** For each side and ring of curtains, how steeply one has to look up to see over the far land in front of it. */
		private final float[] horizon;
		/** Whether the graphics card compares every point with the far land. */
		private final boolean exact;
		private final boolean byGame;
		/** Whether a shader pack draws it. It gives each face one colour, so the corners of a face agree on one. */
		private final boolean lit;
		private final float[] mean = new float[4];
		/** A pack gives each face one colour. So that a sheet still fades to its ends, its faces are cut into so many. */
		private int across = 1;
		private int up = 1;
		/** Whether lightning is drawn, with a pack. Its program takes the colour of each corner. */
		private boolean shining;
		/** The light of mist for a pack: the brightest colour is 1, as it takes dark ones for a bolt, and how much of it. */
		private final float[] shine = new float[4];
		/** For each side and wall of mist, how much is seen through the walls before it. */
		private float[] hiddenBefore;
		/** The last ring and this one. */
		private float[] last = new float[(SIDES + 1) * VALUES];
		private float[] next = new float[(SIDES + 1) * VALUES];
		/** The end of a curtain far below the land. */
		private float[] deep = new float[(SIDES + 1) * VALUES];

		private Drawing(final boolean byGame, final boolean exact, final boolean lit, final ClientLevel level, final SkyMap map, final Vec3 camera, final float depthFar, final float partialTicks) {
			Minecraft minecraft = Minecraft.getInstance();
			var probe = minecraft.gameRenderer.mainCamera().attributeProbe();
			Vector4fc clouds = probe.getValue(EnvironmentAttributes.CLOUD_COLOR, partialTicks);
			this.byGame = byGame;
			this.exact = exact;
			this.lit = lit;
			this.rings = lit ? CURTAINS_FOR_PACK : CURTAINS;
			this.horizon = FarLand.isThere() && !exact ? new float[(SIDES + 1) * this.rings.length] : null;
			this.map = map;
			this.camera = camera;
			this.time = level.getGameTime() + partialTicks;
			this.look(0.0F, 0.0F);
			// The game makes all clouds darker when it rains on the player. The sheets are dark by themselves, and twice is night at noon. A pack has its own light.
			this.light = lit ? 1.0F : (0.3F * clouds.x() + 0.55F * clouds.y() + 0.15F * clouds.z()) * CloudDrawing.light();
			this.haze = probe.getValue(EnvironmentAttributes.FOG_COLOR, partialTicks);
			if (lit) {
				// A pack counts light as it is, and not as the eye sees it. A low sun colours the haze.
				Vector4fc glow = probe.getValue(EnvironmentAttributes.SUNRISE_SUNSET_COLOR, partialTicks);
				float warm = 0.45F * glow.w();
				// Its haze stays warm for longer than the sky of the game does.
				float sun = Mth.cos(probe.getValue(EnvironmentAttributes.SUN_ANGLE, partialTicks) * Mth.DEG_TO_RAD);
				float low = MIST_WARM * FarSky.smooth((sun + 0.1F) / 0.15F) * (1.0F - FarSky.smooth((sun - 0.1F) / 0.4F));
				float red = Mth.lerp(warm, this.haze.x(), glow.x());
				float green = Mth.lerp(warm, this.haze.y(), glow.y());
				float blue = Mth.lerp(warm, this.haze.z(), glow.z());
				float bright = Math.max(red, Math.max(green, blue));
				red = Mth.lerp(low, red, bright);
				green = Mth.lerp(low, green, 0.86F * bright);
				blue = Mth.lerp(low, blue, 0.74F * bright);
				float grey = (red + green + blue) / 3.0F;
				this.shine[0] = (float) Math.pow(Mth.lerp(MIST_GREY, red, grey), 2.2);
				this.shine[1] = (float) Math.pow(Mth.lerp(MIST_GREY, green, grey), 2.2);
				this.shine[2] = (float) Math.pow(Mth.lerp(MIST_GREY, blue, grey), 2.2);
				float most = Math.max(0.001F, Math.max(this.shine[0], Math.max(this.shine[1], this.shine[2])));
				this.shine[0] /= most;
				this.shine[1] /= most;
				this.shine[2] /= most;
				this.shine[3] = MIST_SHINES * Math.min(1.0F, most);
			}

			// Above the clouds nothing falls, but below them it still does.
			this.snow = level.getPrecipitationAt(BlockPos.containing(camera.x, Math.min(camera.y, this.spot.base - 1.0), camera.z)) == Biome.Precipitation.SNOW;
			// A pack draws the clouds where they are, and the game nothing beyond its end.
			this.land = minecraft.options.getEffectiveRenderDistance() * 16.0F;
			this.real = lit ? depthFar : this.land;
			this.farthest = lit ? depthFar * 2.0F : CloudDrawing.farthest(this.real, depthFar);
			this.flashes = !minecraft.options.hideLightningFlash().get();
		}

		private void draw(final PoseStack.Pose pose, final VertexConsumer vertices) {
			if (this.horizon != null) {
				this.findHorizon();
			}

			if (this.map.mostRain > 0.02F) {
				this.cut(3, 6);
				this.curtains(pose, vertices);
			}

			if (this.map.mostMist > 0.02F) {
				this.cut(1, 3);
				for (float layer : this.lit ? MIST_LAYERS_FOR_PACK : MIST_LAYERS) {
					this.mist(pose, vertices, layer);
				}

				// A pack does not ask the game for its fog either.
				if (FarLand.isThere() || this.lit) {
					this.mistWalls(pose, vertices);
				}
			}

			this.cut(1, 1);
			// A pack has a program of its own for lightning.
			if (!this.lit) {
				this.bolts(pose, vertices);
			}

			if (WeatherClient.inside() > 0.0F) {
				this.inside(pose, vertices);
			}
		}

		/**
		 * With a pack. Its program for lightning takes the colour of each corner and adds it to what is behind. Mist needs that too: by itself a pack
		 * gives it only the light from above, and before a red morning sky it would be black smoke.
		 */
		private void drawLight(final PoseStack.Pose pose, final VertexConsumer vertices) {
			this.shining = true;
			if (this.map.mostMist > 0.02F) {
				this.hiddenBefore = new float[(SIDES + 1) * MIST_WALLS.length];
				for (int side = 0; side <= SIDES; side++) {
					float through = 1.0F;
					for (int i = 0; i < MIST_WALLS.length; i++) {
						this.hiddenBefore[i * (SIDES + 1) + side] = through;
						this.look(COS[side] * MIST_WALLS[i], SIN[side] * MIST_WALLS[i]);
						through *= 1.0F - this.mistAlpha(i);
					}
				}

				for (float layer : this.lit ? MIST_LAYERS_FOR_PACK : MIST_LAYERS) {
					this.mist(pose, vertices, layer);
				}

				this.mistWalls(pose, vertices);
			}

			this.bolts(pose, vertices);
		}

		/** How much of a wall one does not see through. Look at the place first. */
		private float mistAlpha(final int wall) {
			float depth = (wall + 1 < MIST_WALLS.length ? MIST_WALLS[wall + 1] : MIST_WALLS[wall] * 1.2F) - MIST_WALLS[wall];
			return (1.0F - (float) Math.exp(-this.spot.mist * depth / (this.lit ? 85.0F : 150.0F))) * (1.0F - this.above()) * this.mistReaches(MIST_WALLS[wall]);
		}

		/** Where a pack draws no land any more, mist would lie on the bare sky. */
		private float mistReaches(final float radius) {
			return this.lit && !FarLand.isDrawn() ? 1.0F - FarSky.smooth((radius - 0.55F * this.land) / (0.4F * this.land)) : 1.0F;
		}

		private void cut(final int across, final int up) {
			this.across = across;
			this.up = up;
		}

		private void bolts(final PoseStack.Pose pose, final VertexConsumer vertices) {
			if (this.flashes) {
				for (FarThunder.Flash flash : FarThunder.flashes()) {
					this.bolt(pose, vertices, flash);
				}
			}
		}

		private void four(final PoseStack.Pose pose, final VertexConsumer vertices) {
			for (int corner = 0; corner < 4; corner++) {
				vertex(pose, vertices, this.next, corner);
			}

			// The way that vanilla draws lightning shows one side only.
			for (int corner = 3; this.shining && corner >= 0; corner--) {
				vertex(pose, vertices, this.next, corner);
			}
		}

		/** Grey and thick, darker below and brighter towards the sun above. */
		private void inside(final PoseStack.Pose pose, final VertexConsumer vertices) {
			this.look(0.0F, 0.0F);
			float up = Math.clamp((float) (this.camera.y - this.spot.base) / Math.max(1.0F, this.spot.top - this.spot.base), 0.0F, 1.0F);
			float dark = FarSky.shade(this.spot);
			float middle = this.light * (dark + (1.0F - dark) * up * 0.8F) + this.flash(0.0F, 0.0F);
			for (float radius : INSIDE) {
				for (int band = 0; band <= INSIDE_BANDS; band++) {
					double angle = Math.PI * (band / (double) INSIDE_BANDS - 0.5);
					float y = radius * (float) Math.sin(angle);
					float around = radius * (float) Math.cos(angle);
					float shade = middle * (1.0F + 0.12F * (float) Math.sin(angle));
					for (int side = 0; side <= SIDES; side++) {
						this.corner(this.next, side, COS[side] * around, y, SIN[side] * around, shade * 0.97F, shade, shade * 1.05F, INSIDE_HIDES * WeatherClient.inside(), 0.0F);
					}

					this.join(pose, vertices, band > 0);
				}
			}
		}

		private void curtains(final PoseStack.Pose pose, final VertexConsumer vertices) {
			for (int i = this.rings.length - 1; i >= 0; i--) {
				float radius = this.rings[i];
				float depth = (i + 1 < this.rings.length ? this.rings[i + 1] : radius * 1.2F) - radius;
				float below = Math.min(BELOW_LAND, LOOKS_BELOW_LAND * radius);
				float thinning = this.lit ? CloudBody.reachesForPack(radius) : 1.0F - FarSky.smooth((radius - 0.7F * FAR) / (0.3F * FAR));
				if (thinning <= 0.0F) {
					continue;
				}

				float turned = this.lit ? radius * (float) (Math.PI * 2.0 / SIDES) * (i * 7 % this.rings.length) / this.rings.length : 0.0F;
				for (int side = 0; side <= SIDES; side++) {
					// A pack shows the faces of a curtain as stripes. If each curtain is turned a bit, they do not lie upon each other.
					float x = COS[side] * radius - SIN[side] * turned;
					float z = SIN[side] * radius + COS[side] * turned;
					this.look(x, z);
					float alpha = thinning * (1.0F - (float) Math.exp(-this.spot.rain * depth / RAIN_HIDES));
					float shade = this.light * (this.snow ? 0.95F : 0.68F - 0.12F * this.spot.rain) + 0.7F * this.flash(x, z);
					// Where the land is not drawn any more, a curtain that ends on it would hang in the air.
					float gone = this.exact ? 0.0F : FarSky.smooth((radius - 0.6F * this.land) / (0.6F * this.land));
					float bottom = (float) (this.spot.ground - 12.0 - 30.0 * gone - this.camera.y);
					if (this.horizon != null) {
						bottom = Math.max(bottom, this.horizon[i * (SIDES + 1) + side] * radius);
					}

					float top = (float) (this.spot.base + INTO_CLOUD - this.camera.y);
					// Mountains can be higher than the clouds.
					bottom = Math.min(bottom, top);

					float lean = 0.4F * (top - bottom);
					this.corner(this.last, side, x, bottom, z, shade * 0.95F, shade * 0.99F, shade * 1.06F, alpha * (0.85F - (this.lit ? 0.85F : 0.75F) * gone), radius);
					if (this.exact && radius > this.land) {
						float deep = 0.4F * below;
						this.corner(this.deep, side, x + deep * WeatherClient.leanX(), bottom - below, z + deep * WeatherClient.leanZ(), shade * 0.95F, shade * 0.99F, shade * 1.06F, 0.0F, radius);
					}

					this.corner(this.next, side, x - lean * WeatherClient.leanX(), top, z - lean * WeatherClient.leanZ(), shade * 0.92F, shade * 0.96F, shade * 1.02F, alpha, radius);
				}

				if (this.exact && radius > this.land) {
					float[] top = this.next;
					this.next = this.last;
					this.last = this.deep;
					this.join(pose, vertices, true);
					// Now the edge on the land is the last ring again, and the deep one is free.
					this.deep = this.next;
					this.next = top;
				}

				this.join(pose, vertices, true);
			}
		}

		/** Distant Horizons does not tell the game how far its land is, so everything would be drawn over it. The map knows the land well enough. */
		private void findHorizon() {
			for (int side = 0; side <= SIDES; side++) {
				float steepest = Float.NEGATIVE_INFINITY;
				for (int i = 0; i < this.rings.length; i++) {
					float radius = this.rings[i];
					this.horizon[i * (SIDES + 1) + side] = steepest;
					if (radius > 0.8F * this.real) {
						this.look(COS[side] * radius, SIN[side] * radius);
						steepest = Math.max(steepest, (float) (this.spot.ground + 6.0 - this.camera.y) / radius);
					}
				}
			}
		}

		/** Distant Horizons takes the fog of the game away, so the mist around the player is made of walls. */
		private void mistWalls(final PoseStack.Pose pose, final VertexConsumer vertices) {
			for (int i = MIST_WALLS.length - 1; i >= 0; i--) {
				float radius = MIST_WALLS[i];
				for (int level = 0; level < 2; level++) {
					this.cut(level == 0 ? 1 : 2, level == 0 ? 1 : 4);
					for (int side = 0; side <= SIDES; side++) {
						float x = COS[side] * radius;
						float z = SIN[side] * radius;
						this.look(x, z);
						float ground = (float) (this.spot.ground - this.camera.y);
						float alpha = this.mistAlpha(i) * (this.shining ? this.hiddenBefore[i * (SIDES + 1) + side] : 1.0F);
						this.mistCorner(this.last, side, x, ground + (level == 0 ? -14.0F : 0.0F), z, alpha);
						this.mistCorner(this.next, side, x, ground + (level == 0 ? 0.0F : this.lit ? MIST_TOP_FOR_PACK : MIST_TOP), z, level == 0 ? alpha : 0.0F);
					}

					this.join(pose, vertices, true);
				}
			}
		}

		/** From high up the walls are rings and the sheets a white lid, where real mist is thin. From 0 near the ground of the last look to 1. */
		private float above() {
			return FarSky.smooth((float) (this.camera.y - this.spot.ground - 20.0) / 70.0F);
		}

		private void mistCorner(final float[] ring, final int side, final float x, final float y, final float z, final float alpha) {
			if (this.lit) {
				// One half hides what is behind, the other shines like the haze.
				if (this.shining) {
					this.corner(ring, side, x, y, z, this.shine[0], this.shine[1], this.shine[2], alpha * this.shine[3], 0.0F);
				} else {
					this.corner(ring, side, x, y, z, 0.1F, 0.1F, 0.1F, alpha, 0.0F);
				}

				return;
			}

			this.corner(ring, side, x, y, z, this.haze.x() * 0.9F + 0.08F, this.haze.y() * 0.9F + 0.08F, this.haze.z() * 0.9F + 0.08F, alpha, 0.0F);
		}

		private void mist(final PoseStack.Pose pose, final VertexConsumer vertices, final float layer) {
			for (int ring = 0; ring < MIST_RINGS.length; ring++) {
				float radius = MIST_RINGS[ring];
				float thinning = (1.0F - FarSky.smooth((radius - 700.0F) / 650.0F)) * this.mistReaches(radius);
				for (int side = 0; side <= SIDES; side++) {
					float x = COS[side] * radius;
					float z = SIN[side] * radius;
					this.look(x, z);
					float y = (float) (this.spot.ground + layer - this.camera.y);
					// Seen from the side a sheet is a line, so it goes when it comes to the height of the eyes.
					float flat = FarSky.smooth((Math.abs(y) - 0.5F) / 6.0F);
					// Close by, the air itself is misty, and a sheet would cut through the grass.
					float near = FarSky.smooth((float) (Math.hypot(radius, 3.0 * y) - 45.0) / 100.0F);
					float alpha = (this.lit ? 0.15F : 0.34F) * near * this.spot.mist * thinning * flat * (1.0F - 0.6F * this.above());
					this.mistCorner(this.next, side, x, y, z, alpha);
				}

				this.join(pose, vertices, ring > 0);
			}
		}

		private void bolt(final PoseStack.Pose pose, final VertexConsumer vertices, final FarThunder.Flash flash) {
			float bright = flash.light(this.time);
			float x = (float) (flash.x() - this.camera.x);
			float z = (float) (flash.z() - this.camera.z);
			float distance = (float) Math.hypot(x, z);
			if (bright <= 0.0F || distance < 1.0F) {
				return;
			}

			this.look(x, z);
			float bottom = (float) (this.spot.ground - this.camera.y);
			float top = (float) (this.spot.base - this.camera.y);
			float acrossX = -z / distance;
			float acrossZ = x / distance;
			float alpha = bright * (1.0F - 0.5F * distance / FAR) * (this.lit ? CloudBody.reachesForPack(distance) : 1.0F);
			if (this.lit) {
				this.boltForPack(pose, vertices, flash, x, z, top, bottom, acrossX, acrossZ, distance, alpha);
				return;
			}

			// The air around it glows, and the bolt itself is never thinner than a pixel or two.
			this.jag(pose, vertices, flash, x, z, top, bottom, acrossX, acrossZ, 6.0F + distance * 0.009F, 1.0F, 0.22F * alpha);
			this.jag(pose, vertices, flash, x, z, top, bottom, acrossX, acrossZ, 0.8F + distance * 0.0017F, 1.0F, alpha);
		}

		/** Its light is added to what is behind, more than once for the core, as white alone is not brighter than the clouds of a pack by day. */
		private void boltForPack(final PoseStack.Pose pose, final VertexConsumer vertices, final FarThunder.Flash flash, final float x, final float z, final float top, final float bottom,
			final float acrossX, final float acrossZ, final float distance, final float alpha) {
			this.glow(pose, vertices, x, z, top - 10.0F, acrossX, acrossZ, alpha);
			this.jag(pose, vertices, flash, x, z, top, bottom, acrossX, acrossZ, 9.0F + distance * 0.016F, 1.0F, 0.18F * alpha);
			this.jag(pose, vertices, flash, x, z, top, bottom, acrossX, acrossZ, 3.0F + distance * 0.006F, 1.0F, 0.4F * alpha);
			// The pack knows a bolt by such a grey, gives it a colour of its own that does not fade, and does not smooth it away over time.
			for (int i = Math.round(CORES * alpha); i > 0; i--) {
				this.jag(pose, vertices, flash, x, z, top, bottom, acrossX, acrossZ, 0.9F + distance * 0.0028F, 0.42F, 1.0F);
			}
		}

		/** Lights up the cloud where the bolt comes out of it. */
		private void glow(final PoseStack.Pose pose, final VertexConsumer vertices, final float x, final float z, final float y, final float acrossX, final float acrossZ, final float alpha) {
			for (int ring = 0; ring < GLOWS.length; ring++) {
				for (int side = 0; side <= SIDES; side++) {
					float aside = COS[side] * GLOWS[ring];
					float light = 1.0F - ring / (GLOWS.length - 1.0F);
					this.corner(this.next, side, x + acrossX * aside, y + 0.45F * SIN[side] * GLOWS[ring], z + acrossZ * aside, 0.75F, 0.82F, 1.0F, 0.5F * alpha * light * light, 0.0F);
				}

				this.join(pose, vertices, ring > 0);
			}
		}

		private void jag(final PoseStack.Pose pose, final VertexConsumer vertices, final FarThunder.Flash flash, final float x, final float z, final float top, final float bottom,
			final float acrossX, final float acrossZ, final float width, final float light, final float alpha) {
			RandomSource random = RandomSource.create(flash.seed());
			float aside = 0.0F;
			int pieces = 9;
			for (int piece = 0; piece < pieces; piece++) {
				float from = top + (bottom - top) * piece / pieces;
				float to = top + (bottom - top) * (piece + 1) / pieces;
				float then = aside + (random.nextFloat() - 0.5F) * (top - bottom) * 0.16F;
				for (int corner = 0; corner < 4; corner++) {
					float shift = (corner == 0 || corner == 1 ? aside : then) + (corner == 0 || corner == 3 ? -width : width);
					this.corner(this.next, corner, x + acrossX * shift, corner == 0 || corner == 1 ? from : to, z + acrossZ * shift, 0.97F * light, 0.96F * light, light, alpha, 0.0F);
				}

				this.four(pose, vertices);
				aside = then;
			}
		}

		private void look(final float x, final float z) {
			this.map.at(this.camera.x + x, this.camera.z + z, this.spot);
		}

		/** How much brighter a spot is because of lightning near it. */
		private float flash(final float x, final float z) {
			float light = 0.0F;
			if (this.flashes) {
				for (FarThunder.Flash flash : FarThunder.flashes()) {
					double dx = flash.x() - this.camera.x - x;
					double dz = flash.z() - this.camera.z - z;
					double near = (dx * dx + dz * dz) / (400.0 * 400.0);
					light += near > 6.0 ? 0.0F : 0.9F * flash.light(this.time) * (float) Math.exp(-near);
				}
			}

			return light;
		}

		/** @param haze the distance through which the air takes some of the colour away */
		private void corner(final float[] ring, final int side, final float x, final float y, final float z, final float red, final float green, final float blue, final float alpha, final float haze) {
			float distance = (float) Math.sqrt(x * x + y * y + z * z);
			float room = this.farthest - this.real;
			float scale = distance <= this.real ? 1.0F : (this.real + room * (1.0F - (float) Math.exp((this.real - distance) / room))) / distance;
			float air = this.lit ? 0.0F : 0.55F * Math.min(1.0F, haze / FAR);
			int at = side * VALUES;
			ring[at] = x * scale;
			ring[at + 1] = y * scale;
			ring[at + 2] = z * scale;
			ring[at + 3] = Math.clamp(red + (this.haze.x() - red) * air, 0.0F, 1.0F);
			ring[at + 4] = Math.clamp(green + (this.haze.y() - green) * air, 0.0F, 1.0F);
			ring[at + 5] = Math.clamp(blue + (this.haze.z() - blue) * air, 0.0F, 1.0F);
			ring[at + 6] = alpha;
			ring[at + 7] = distance;
		}

		private void join(final PoseStack.Pose pose, final VertexConsumer vertices, final boolean draw) {
			for (int side = 0; draw && side < SIDES; side++) {
				if (this.last[side * VALUES + 6] + this.last[side * VALUES + VALUES + 6] + this.next[side * VALUES + 6] + this.next[side * VALUES + VALUES + 6] > SEEN) {
					if (this.lit && !this.shining && this.across * this.up > 1) {
						this.pieces(pose, vertices, side);
						continue;
					}

					if (this.lit && !this.shining) {
						this.agree(side, 0.5F, 0.5F);
					}

					vertex(pose, vertices, this.last, side);
					vertex(pose, vertices, this.last, side + 1);
					vertex(pose, vertices, this.next, side + 1);
					vertex(pose, vertices, this.next, side);
					if (this.shining) {
						vertex(pose, vertices, this.next, side);
						vertex(pose, vertices, this.next, side + 1);
						vertex(pose, vertices, this.last, side + 1);
						vertex(pose, vertices, this.last, side);
					}
				}
			}

			float[] swap = this.last;
			this.last = this.next;
			this.next = swap;
		}

		/** One colour for a face, or for the piece of it around a place. */
		private void agree(final int side, final float across, final float up) {
			for (int value = 0; value < 4; value++) {
				this.mean[value] = this.between(side, 3 + value, across, up);
			}
		}

		private float between(final int side, final int value, final float across, final float up) {
			int at = side * VALUES + value;
			return Mth.lerp(up, Mth.lerp(across, this.last[at], this.last[at + VALUES]), Mth.lerp(across, this.next[at], this.next[at + VALUES]));
		}

		private void pieces(final PoseStack.Pose pose, final VertexConsumer vertices, final int side) {
			for (int i = 0; i < this.across; i++) {
				for (int j = 0; j < this.up; j++) {
					this.agree(side, (i + 0.5F) / this.across, (j + 0.5F) / this.up);
					if (this.mean[3] > SEEN) {
						this.piece(pose, vertices, side, i, j);
						this.piece(pose, vertices, side, i + 1, j);
						this.piece(pose, vertices, side, i + 1, j + 1);
						this.piece(pose, vertices, side, i, j + 1);
					}
				}
			}
		}

		private void piece(final PoseStack.Pose pose, final VertexConsumer vertices, final int side, final int i, final int j) {
			float across = i / (float) this.across;
			float up = j / (float) this.up;
			this.forPack(pose, vertices, this.between(side, 0, across, up), this.between(side, 1, across, up), this.between(side, 2, across, up));
		}

		/** Turned like the underside of a cloud, so the pack gives it the light of the sky and not that of the sun. */
		private void forPack(final PoseStack.Pose pose, final VertexConsumer vertices, final float x, final float y, final float z) {
			vertices.addVertex(pose, x, z, -y).setColor(this.mean[0], this.mean[1], this.mean[2], this.mean[3]).setUv2(0, 240);
		}

		private void vertex(final PoseStack.Pose pose, final VertexConsumer vertices, final float[] ring, final int side) {
			int at = side * VALUES;
			if (this.lit && !this.shining) {
				this.forPack(pose, vertices, ring[at], ring[at + 1], ring[at + 2]);
				return;
			}

			VertexConsumer vertex = vertices.addVertex(pose, ring[at], ring[at + 1], ring[at + 2]);
			if (!this.byGame && !this.lit) {
				vertex.setUv(ring[at + 7], 0.0F);
			}

			vertex.setColor(ring[at + 3], ring[at + 4], ring[at + 5], ring[at + 6]);
		}
	}
}
