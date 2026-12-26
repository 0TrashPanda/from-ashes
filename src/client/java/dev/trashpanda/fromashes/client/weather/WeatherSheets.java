package dev.trashpanda.fromashes.client.weather;

import com.mojang.blaze3d.pipeline.RenderPipeline;
import com.mojang.blaze3d.vertex.DefaultVertexFormat;
import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
import com.mojang.renderpearl.api.pipeline.BlendFunction;
import com.mojang.renderpearl.api.pipeline.ColorTargetState;
import com.mojang.renderpearl.api.pipeline.CompareOp;
import com.mojang.renderpearl.api.pipeline.DepthStencilState;
import com.mojang.renderpearl.api.pipeline.PrimitiveTopology;
import dev.trashpanda.fromashes.core.Ashes;
import net.fabricmc.fabric.api.client.rendering.v1.level.LevelSubmitContext;
import net.minecraft.client.Minecraft;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.client.renderer.BindGroupLayouts;
import net.minecraft.client.renderer.pipeline.RenderPipelines;
import net.minecraft.client.renderer.pipeline.variant.DebugPrimitiveRenderPipelineVariant;
import net.minecraft.client.renderer.rendertype.RenderSetup;
import net.minecraft.client.renderer.rendertype.RenderType;
import net.minecraft.client.renderer.rendertype.TextureTransform;
import net.minecraft.core.BlockPos;
import net.minecraft.util.RandomSource;
import net.minecraft.world.attribute.EnvironmentAttributes;
import net.minecraft.world.level.biome.Biome;
import net.minecraft.world.phys.Vec3;
import org.joml.Vector3fc;
import org.joml.Vector4fc;

/**
 * What a player sees of weather that is somewhere else: the dark cloud over the rain, the curtain that hangs from it, mist in the valleys and
 * lightning far away. All of it is soft sheets around the camera, dense where the map of the sky says so, so there is no edge to see.
 */
final class WeatherSheets {
	private static final int SIDES = 80;
	private static final float[] COS = new float[SIDES + 1];
	private static final float[] SIN = new float[SIDES + 1];

	/** The cloud goes out from above the head, and every ring is a bit wider than the one before. */
	private static final float[] CLOUD_RINGS = {0, 60, 130, 210, 300, 400, 510, 640, 780, 940, 1_120, 1_320, 1_540, 1_790, 2_080, 2_400, 2_750, 3_100};
	/** Closer than the first, the falling rain itself is drawn. */
	private static final float[] CURTAINS = {70, 105, 150, 205, 270, 350, 445, 560, 695, 855, 1_045, 1_270, 1_540, 1_860, 2_240, 2_700};
	private static final float[] MIST_RINGS = {0, 25, 55, 90, 130, 180, 240, 310, 390, 480, 600, 740, 900, 1_100, 1_350};
	private static final float[] MIST_LAYERS = {-3.0F, 0.0F, 3.0F, 6.0F};
	private static final float[] MIST_WALLS = {14, 24, 36, 52, 72, 98, 130, 170, 220, 285, 370, 480, 620, 800, 1_020, 1_300};
	/** How high the mist reaches above the land. */
	private static final float MIST_TOP = 11.0F;
	/** So many blocks of heavy rain hide most of what is behind them. */
	private static final float RAIN_HIDES = 380.0F;
	/** Colour and nothing else. Drawn from far to near, so it needs no sorting. */
	private static final RenderType SHEETS = RenderType.create("from_ashes_weather",
		RenderSetup.builder(stage -> RenderPipelines.debugPrimitive(new RenderPipelines.DebugPrimitiveParameters(DebugPrimitiveRenderPipelineVariant.QUADS, stage))).createRenderSetup());
	/** The same, but only before the land of Distant Horizons, which the game itself knows nothing about. */
	private static final RenderType SHEETS_BEFORE_FAR_LAND = RenderType.create("from_ashes_weather_far_land",
		RenderSetup.nonOitBuilder(RenderPipeline.builder(RenderPipelines.GLOBALS_SNIPPET)
			.withLocation(Ashes.id("pipeline/weather_sheet"))
			.withBindGroupLayout(BindGroupLayouts.PROJECTION)
			.withBindGroupLayout(BindGroupLayouts.DYNAMIC_TRANSFORMS)
			.withBindGroupLayout(BindGroupLayouts.SAMPLER0)
			.withVertexShader(Ashes.id("core/weather_sheet"))
			.withFragmentShader(Ashes.id("core/weather_sheet"))
			.withVertexBinding(0, DefaultVertexFormat.POSITION_TEX_COLOR)
			.withPrimitiveTopology(PrimitiveTopology.QUADS)
			.withCull(false)
			.withColorTargetState(new ColorTargetState(BlendFunction.TRANSLUCENT))
			.withDepthStencilState(new DepthStencilState(CompareOp.GREATER_THAN_OR_EQUAL, false))
			.build())
			.withTexture("Sampler0", FarLand.DEPTH)
			.setTextureTransform(new TextureTransform("from_ashes_far_land", FarLand::fromPicture))
			.createRenderSetup());
	/** For each corner: x, y, z, red, green, blue, alpha and the real distance. */
	private static final int VALUES = 8;
	private static final float FAR = 3_100.0F;
	private static final float SEEN = 0.004F;

	static {
		for (int side = 0; side <= SIDES; side++) {
			double angle = Math.PI * 2.0 * (side % SIDES) / SIDES;
			COS[side] = (float) Math.cos(angle);
			SIN[side] = (float) Math.sin(angle);
		}
	}

	private WeatherSheets() {
	}

	static void submit(final LevelSubmitContext context) {
		// A pack draws them as solid pale walls. It knows the rain at the camera and makes its own rain sky from that.
		if (ShaderPacks.inUse()) {
			return;
		}

		Minecraft minecraft = Minecraft.getInstance();
		ClientLevel level = minecraft.level;
		SkyMap map = FarSky.shown();
		if (level == null || map == null || map.mostRain < 0.02F && map.mostCover < 0.66F && map.mostMist < 0.02F) {
			return;
		}

		float partialTicks = minecraft.getDeltaTracker().getGameTimeDeltaPartialTick(false);
		// Improved transparency and shader packs draw in ways of their own. There the heights that the weather knows have to do.
		boolean exact = !minecraft.gameRenderer.useImprovedTransparency() && FarClouds.isExact();
		Drawing drawing = new Drawing(exact, level, map, context.levelState().cameraRenderState.pos, context.levelState().cameraRenderState.depthFar, partialTicks);
		context.submitNodeCollector().submitCustomGeometry(context.poseStack(), exact ? SHEETS_BEFORE_FAR_LAND : SHEETS, drawing::draw);
	}

	/** One frame. */
	private static final class Drawing {
		private final SkyMap map;
		private final Vec3 camera;
		private final double time;
		private final float cloudHeight;
		private final float light;
		private final Vector3fc haze;
		private final boolean snow;
		/** Up to here everything is where it is. Farther things are drawn closer and smaller, or the game would cut them off. */
		private final float real;
		private final float farthest;
		private final boolean flashes;
		private final SkyMap.Spot spot = new SkyMap.Spot();
		/** For each side and ring of curtains, how steeply one has to look up to see over the far land in front of it. */
		private final float[] horizon;
		/** Whether the graphics card compares every point with the far land. */
		private final boolean exact;
		/** The last ring and this one. */
		private float[] last = new float[(SIDES + 1) * VALUES];
		private float[] next = new float[(SIDES + 1) * VALUES];

		private Drawing(final boolean exact, final ClientLevel level, final SkyMap map, final Vec3 camera, final float depthFar, final float partialTicks) {
			Minecraft minecraft = Minecraft.getInstance();
			var probe = minecraft.gameRenderer.mainCamera().attributeProbe();
			Vector4fc clouds = probe.getValue(EnvironmentAttributes.CLOUD_COLOR, partialTicks);
			this.exact = exact;
			this.horizon = FarLand.isThere() && !exact ? new float[(SIDES + 1) * CURTAINS.length] : null;
			this.map = map;
			this.camera = camera;
			this.time = level.getGameTime() + partialTicks;
			this.cloudHeight = probe.getValue(EnvironmentAttributes.CLOUD_HEIGHT, partialTicks);
			// The game makes all clouds darker when it rains on the player. The sheets are dark by themselves, and twice is night at noon.
			this.light = (0.3F * clouds.x() + 0.55F * clouds.y() + 0.15F * clouds.z()) * (1.0F + 0.35F * WeatherClient.here().rain + 0.9F * WeatherClient.here().thunder);
			this.haze = probe.getValue(EnvironmentAttributes.FOG_COLOR, partialTicks);
			this.snow = level.getPrecipitationAt(BlockPos.containing(camera)) == Biome.Precipitation.SNOW;
			this.real = minecraft.options.getEffectiveRenderDistance() * 16.0F;
			this.farthest = Math.max(depthFar * 0.9F, this.real * 1.2F);
			this.flashes = !minecraft.options.hideLightningFlash().get();
		}

		private void draw(final PoseStack.Pose pose, final VertexConsumer vertices) {
			if (this.horizon != null) {
				this.findHorizon();
			}

			if (this.map.mostRain > 0.02F || this.map.mostCover > 0.66F) {
				this.cloud(pose, vertices);
			}

			if (this.map.mostRain > 0.02F) {
				this.curtains(pose, vertices);
			}

			if (this.map.mostMist > 0.02F) {
				for (float layer : MIST_LAYERS) {
					this.mist(pose, vertices, layer);
				}

				if (FarLand.isThere()) {
					this.mistWalls(pose, vertices);
				}
			}

			if (this.flashes) {
				for (FarThunder.Flash flash : FarThunder.flashes()) {
					this.bolt(pose, vertices, flash);
				}
			}
		}

		private void cloud(final PoseStack.Pose pose, final VertexConsumer vertices) {
			float y = (float) (this.cloudHeight - this.camera.y);
			// In the rain the end of the sheet would be a line on the horizon.
			float ends = 0.7F - 0.6F * FarSky.smooth(WeatherClient.here().rain / 0.45F);
			for (int ring = 0; ring < CLOUD_RINGS.length; ring++) {
				float radius = CLOUD_RINGS[ring];
				float thinning = 1.0F - FarSky.smooth((radius / FAR - ends) / (1.0F - ends));
				for (int side = 0; side <= SIDES; side++) {
					float x = COS[side] * radius;
					float z = SIN[side] * radius;
					this.look(x, z);
					float closed = FarSky.sheet(this.spot.rain, this.spot.cover, WeatherClient.here().rain);
					float shade = this.light * FarSky.shade(this.spot) + this.flash(x, z);
					this.corner(this.next, side, x, y - 14.0F * this.spot.rain, z, shade * 0.95F, shade, shade * 1.09F, 0.97F * closed * thinning * this.seen(radius, side, y), radius * 0.5F);
				}

				this.join(pose, vertices, ring > 0);
			}
		}

		private void curtains(final PoseStack.Pose pose, final VertexConsumer vertices) {
			float top = (float) (this.cloudHeight - this.camera.y);
			if (top < 0.0F) {
				return;
			}

			for (int i = CURTAINS.length - 1; i >= 0; i--) {
				float radius = CURTAINS[i];
				float depth = (i + 1 < CURTAINS.length ? CURTAINS[i + 1] : radius * 1.2F) - radius;
				float thinning = 1.0F - FarSky.smooth((radius - 0.7F * FAR) / (0.3F * FAR));
				for (int side = 0; side <= SIDES; side++) {
					float x = COS[side] * radius;
					float z = SIN[side] * radius;
					this.look(x, z);
					float alpha = thinning * (1.0F - (float) Math.exp(-this.spot.rain * depth / RAIN_HIDES));
					float shade = this.light * (this.snow ? 0.95F : 0.68F - 0.12F * this.spot.rain) + 0.7F * this.flash(x, z);
					// Where the land is not drawn any more, a curtain that ends on it would hang in the air.
					float gone = this.exact ? 0.0F : FarSky.smooth((radius - 0.6F * this.real) / (0.6F * this.real));
					float bottom = (float) (this.spot.ground - 12.0 - 30.0 * gone - this.camera.y);
					if (this.horizon != null) {
						bottom = Math.max(bottom, this.horizon[i * (SIDES + 1) + side] * radius);
					}

					// Mountains can be higher than the clouds.
					bottom = Math.min(bottom, top);

					float lean = 0.4F * (top - bottom);
					this.corner(this.last, side, x, bottom, z, shade * 0.95F, shade * 0.99F, shade * 1.06F, alpha * (0.85F - 0.75F * gone), radius);
					this.corner(this.next, side, x - lean * WeatherClient.leanX(), top, z - lean * WeatherClient.leanZ(), shade * 0.92F, shade * 0.96F, shade * 1.02F, alpha, radius);
				}

				this.join(pose, vertices, true);
			}
		}

		/** Distant Horizons does not tell the game how far its land is, so everything would be drawn over it. The map knows the land well enough. */
		private void findHorizon() {
			for (int side = 0; side <= SIDES; side++) {
				float steepest = Float.NEGATIVE_INFINITY;
				for (int i = 0; i < CURTAINS.length; i++) {
					float radius = CURTAINS[i];
					this.horizon[i * (SIDES + 1) + side] = steepest;
					if (radius > 0.8F * this.real) {
						this.look(COS[side] * radius, SIN[side] * radius);
						steepest = Math.max(steepest, (float) (this.spot.ground + 6.0 - this.camera.y) / radius);
					}
				}
			}
		}

		/** Whether something is above the far land in front of it, with a soft border. */
		private float seen(final float radius, final int side, final float y) {
			if (this.horizon == null || radius <= CURTAINS[0]) {
				return 1.0F;
			}

			int ring = 0;
			while (ring + 1 < CURTAINS.length && CURTAINS[ring + 1] <= radius) {
				ring++;
			}

			return FarSky.smooth((y / radius - this.horizon[ring * (SIDES + 1) + side] + 0.004F) / 0.012F);
		}

		/** Distant Horizons takes the fog of the game away, so the mist around the player is made of walls. */
		private void mistWalls(final PoseStack.Pose pose, final VertexConsumer vertices) {
			for (int i = MIST_WALLS.length - 1; i >= 0; i--) {
				float radius = MIST_WALLS[i];
				float depth = (i + 1 < MIST_WALLS.length ? MIST_WALLS[i + 1] : radius * 1.2F) - radius;
				for (int level = 0; level < 2; level++) {
					for (int side = 0; side <= SIDES; side++) {
						float x = COS[side] * radius;
						float z = SIN[side] * radius;
						this.look(x, z);
						float ground = (float) (this.spot.ground - this.camera.y);
						float alpha = (1.0F - (float) Math.exp(-this.spot.mist * depth / 150.0F)) * (1.0F - this.above());
						this.mistCorner(this.last, side, x, ground + (level == 0 ? -14.0F : 0.0F), z, alpha);
						this.mistCorner(this.next, side, x, ground + (level == 0 ? 0.0F : MIST_TOP), z, level == 0 ? alpha : 0.0F);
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
			this.corner(ring, side, x, y, z, this.haze.x() * 0.9F + 0.08F, this.haze.y() * 0.9F + 0.08F, this.haze.z() * 0.9F + 0.08F, alpha, 0.0F);
		}

		private void mist(final PoseStack.Pose pose, final VertexConsumer vertices, final float layer) {
			for (int ring = 0; ring < MIST_RINGS.length; ring++) {
				float radius = MIST_RINGS[ring];
				float thinning = 1.0F - FarSky.smooth((radius - 700.0F) / 650.0F);
				for (int side = 0; side <= SIDES; side++) {
					float x = COS[side] * radius;
					float z = SIN[side] * radius;
					this.look(x, z);
					float y = (float) (this.spot.ground + layer - this.camera.y);
					// Seen from the side a sheet is a line, so it goes when it comes to the height of the eyes.
					float flat = FarSky.smooth((Math.abs(y) - 0.5F) / 6.0F);
					// Close by, the air itself is misty, and a sheet would cut through the grass.
					float near = FarSky.smooth((float) (Math.hypot(radius, 3.0 * y) - 45.0) / 100.0F);
					float alpha = 0.34F * near * this.spot.mist * thinning * flat * (1.0F - 0.6F * this.above());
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
			float top = (float) (this.cloudHeight - 10.0 - this.camera.y);
			float acrossX = -z / distance;
			float acrossZ = x / distance;
			float alpha = bright * (1.0F - 0.5F * distance / FAR);
			// The air around it glows, and the bolt itself is never thinner than a pixel or two.
			this.jag(pose, vertices, flash, x, z, top, bottom, acrossX, acrossZ, 6.0F + distance * 0.009F, 0.22F * alpha);
			this.jag(pose, vertices, flash, x, z, top, bottom, acrossX, acrossZ, 0.8F + distance * 0.0017F, alpha);
		}

		private void jag(final PoseStack.Pose pose, final VertexConsumer vertices, final FarThunder.Flash flash, final float x, final float z, final float top, final float bottom,
			final float acrossX, final float acrossZ, final float width, final float alpha) {
			RandomSource random = RandomSource.create(flash.seed());
			float aside = 0.0F;
			int pieces = 9;
			for (int piece = 0; piece < pieces; piece++) {
				float from = top + (bottom - top) * piece / pieces;
				float to = top + (bottom - top) * (piece + 1) / pieces;
				float then = aside + (random.nextFloat() - 0.5F) * (top - bottom) * 0.16F;
				for (int corner = 0; corner < 4; corner++) {
					float shift = (corner == 0 || corner == 1 ? aside : then) + (corner == 0 || corner == 3 ? -width : width);
					this.corner(this.next, corner, x + acrossX * shift, corner == 0 || corner == 1 ? from : to, z + acrossZ * shift, 0.97F, 0.96F, 1.0F, alpha, 0.0F);
				}

				for (int corner = 0; corner < 4; corner++) {
					vertex(pose, vertices, this.next, corner);
				}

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
			float air = 0.55F * Math.min(1.0F, haze / FAR);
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
					vertex(pose, vertices, this.last, side);
					vertex(pose, vertices, this.last, side + 1);
					vertex(pose, vertices, this.next, side + 1);
					vertex(pose, vertices, this.next, side);
				}
			}

			float[] swap = this.last;
			this.last = this.next;
			this.next = swap;
		}

		private void vertex(final PoseStack.Pose pose, final VertexConsumer vertices, final float[] ring, final int side) {
			int at = side * VALUES;
			VertexConsumer vertex = vertices.addVertex(pose, ring[at], ring[at + 1], ring[at + 2]);
			if (this.exact) {
				vertex.setUv(ring[at + 7], 0.0F);
			}

			vertex.setColor(ring[at + 3], ring[at + 4], ring[at + 5], ring[at + 6]);
		}
	}
}
