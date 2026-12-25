package dev.trashpanda.fromashes.client;

import com.seibel.distanthorizons.api.DhApi;
import com.seibel.distanthorizons.api.interfaces.block.IDhApiBlockStateWrapper;
import com.seibel.distanthorizons.api.methods.events.abstractEvents.DhApiBlockColorOverrideEvent;
import com.seibel.distanthorizons.api.methods.events.abstractEvents.DhApiBlockStateWrapperCreatedEvent;
import com.seibel.distanthorizons.api.methods.events.sharedParameterObjects.DhApiEventParam;
import com.seibel.distanthorizons.api.objects.data.DhApiTerrainDataPoint;
import com.seibel.distanthorizons.api.objects.data.IDhApiFullDataSource;
import dev.trashpanda.fromashes.climate.SeasonTime;
import dev.trashpanda.fromashes.climate.SnowAndIce;
import dev.trashpanda.fromashes.climate.SnowCover;
import dev.trashpanda.fromashes.core.AshesConfig;
import dev.trashpanda.fromashes.growing.Foliage;
import net.fabricmc.fabric.api.client.event.lifecycle.v1.ClientTickEvents;
import net.minecraft.client.Minecraft;
import net.minecraft.client.color.block.BlockTintSource;
import net.minecraft.client.renderer.block.BlockAndTintGetter;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.Holder;
import net.minecraft.tags.BlockTags;
import net.minecraft.util.ARGB;
import net.minecraft.world.level.CardinalLighting;
import net.minecraft.world.level.ColorResolver;
import net.minecraft.world.level.biome.Biome;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.LeavesBlock;
import net.minecraft.world.level.block.SnowLayerBlock;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.lighting.LevelLightEngine;
import net.minecraft.world.level.material.FluidState;
import org.jspecify.annotations.Nullable;

import java.util.Arrays;
import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;

/**
 * Paints the season on the land that Distant Horizons draws. That land is stored without snow, ice or autumn; what it looks like today follows from
 * the place, the height and the date, by the same rules as up close. Colours are asked for on many threads, a few hundred thousand times a second.
 */
final class FarSeasons extends DhApiBlockColorOverrideEvent {
	private static final int SNOW = 0xFFF8FDFD;
	private static final int ICE = 0xFF91B7FD;
	/** The far land is drawn again when the snow line has moved this far, in degrees. Eight hundredths of a degree are one block of height. */
	private static final float NEW_SNOW_LINE = 0.3F;
	/** Of a bare crown only this many columns are drawn, so that one can see through it. */
	private static final float TWIGS = 0.35F;
	/** How much of a rock face looks like its white top, seen from the side: each block of height counts this much against one block of ground. */
	private static final float FACE = 0.6F;

	private static final int UNKNOWN = Integer.MIN_VALUE;

	private static final ThreadLocal<Column> COLUMN = ThreadLocal.withInitial(Column::new);
	/** What there is to know about a block. Tags can change, so it is forgotten with every world. */
	private static final Map<BlockState, Look> LOOKS = new ConcurrentHashMap<>();
	private static @Nullable SeasonTime drawn;

	private enum Kind {
		LEAVES, TRUNK, WATER, ICE, THIN_SNOW, GROUND, PLANT, OTHER
	}

	private record Look(Kind kind, boolean sheds, boolean poplar, @Nullable BlockTintSource tint, boolean ours) {
	}

	private FarSeasons() {
	}

	static void register() {
		DhApi.events.bind(DhApiBlockStateWrapperCreatedEvent.class, new DhApiBlockStateWrapperCreatedEvent() {
			@Override
			public void blockStateWrapperCreated(final DhApiEventParam<EventParam> event) {
				if (!event.value.getBlockStateWrapper().isAir()) {
					event.value.setAllowApiColorOverride(true);
				}
			}
		});
		DhApi.events.bind(DhApiBlockColorOverrideEvent.class, new FarSeasons());
		ClientTickEvents.END_CLIENT_TICK.register(FarSeasons::tick);
	}

	private static void tick(final Minecraft client) {
		SeasonTime now = LeafSeasons.shown();
		if (now == null || client.level == null) {
			if (drawn != null) {
				LOOKS.clear();
			}

			drawn = null;
		} else if (now != drawn && (drawn == null || LeafSeasons.changes(drawn) || LeafSeasons.changes(now) || snowLineMoved(drawn, now)) && DhApi.Delayed.renderProxy != null) {
			drawn = now;
			// Marks the far land as out of date. What is there stays until its new colours are ready.
			DhApi.Delayed.renderProxy.reloadRenderDataCache();
		}
	}

	private static boolean snowLineMoved(final SeasonTime before, final SeasonTime now) {
		return Math.abs(SnowAndIce.allDay(before, 0, 64) - SnowAndIce.allDay(now, 0, 64)) > NEW_SNOW_LINE;
	}

	@Override
	public void onBlockColorOverridden(final DhApiEventParam<EventParam> event) {
		EventParam place = event.value;
		SeasonTime time = LeafSeasons.shown();
		if (time == null || place.getLevelWrapper().getWrappedMcObject() != LeafSeasons.level() || !(place.getBiomeWrapper().getWrappedMcObject() instanceof Holder<?> holder)
			|| !(holder.value() instanceof Biome biome)) {
			return;
		}

		BlockState state = (BlockState) place.getBlockStateWrapper().getWrappedMcObject();
		Column column = COLUMN.get();
		column.arrive(place.getDataSource(), place.getBlockPosX(), place.getBlockPosY(), place.getBlockPosZ());
		int color = column.color(state, place, biome, time);
		if (color != place.getColorAsInt()) {
			place.setColor(ARGB.alpha(color), ARGB.red(color), ARGB.green(color), ARGB.blue(color));
		}
	}

	private static Look look(final BlockState state) {
		Look look = LOOKS.get(state);
		return look != null ? look : LOOKS.computeIfAbsent(state, FarSeasons::lookAt);
	}

	private static Look lookAt(final BlockState state) {
		Block block = state.getBlock();
		boolean leaves = block instanceof LeavesBlock || state.is(BlockTags.LEAVES);
		Kind kind = leaves ? Kind.LEAVES : state.is(BlockTags.LOGS) ? Kind.TRUNK : state.is(Blocks.ICE) ? Kind.ICE : !state.getFluidState().isEmpty() ? Kind.WATER
			: state.is(Blocks.SNOW) && state.getValue(SnowLayerBlock.LAYERS) <= 3 ? Kind.THIN_SNOW : state.isSolidRender() || state.is(Blocks.FARMLAND) || state.is(Blocks.DIRT_PATH) ? Kind.GROUND
			: SnowCover.holds(state) ? Kind.PLANT : Kind.OTHER;
		BlockTintSource tint = Minecraft.getInstance().getBlockColors().getTintSource(state, 0);
		return new Look(kind, state.is(Foliage.SHEDS), LeafSeasons.isPoplar(block), tint, LeafSeasons.isOurs(tint));
	}

	/** What is known about the column of blocks that one thread is working on, from the top down. Also stands in for the world when a block asks for its tint. */
	private static final class Column implements BlockAndTintGetter {
		private final BlockPos.MutableBlockPos pos = new BlockPos.MutableBlockPos();
		private @Nullable IDhApiFullDataSource source;
		private Biome biome;
		private SeasonTime time;
		/** From Distant Horizons, which mixes the colours of biomes at their borders. White if there is none. */
		private int blended;
		/** Whether snow can fall down to here. */
		private boolean open;
		private boolean underLeaves;
		/** Columns along one side of the piece of land, 0 while nothing is known about it. */
		private int width;
		private int detail;
		private int[] ground = new int[0];

		private void arrive(final IDhApiFullDataSource source, final int x, final int y, final int z) {
			if (source != this.source || x != this.pos.getX() || z != this.pos.getZ() || y > this.pos.getY()) {
				if (source != this.source) {
					this.source = source;
					this.width = 0;
				}

				this.open = true;
				this.underLeaves = false;
			}

			this.pos.set(x, y, z);
		}

		private int color(final BlockState state, final EventParam place, final Biome biome, final SeasonTime time) {
			this.biome = biome;
			this.time = time;
			Look look = look(state);
			this.blended = look.ours ? -1 : place.getTintColorAsInt();
			int color = place.getColorAsInt();
			if (look.tint != null && (look.ours || place.getTintColorAsInt() != -1)) {
				int tint = look.tint.colorInWorld(state, this, this.pos);
				color = ARGB.color(ARGB.alpha(color), ARGB.multiply(ARGB.opaque(place.getBaseColorAsInt()), ARGB.opaque(tint)));
			}

			boolean open = this.open;
			switch (look.kind) {
				case LEAVES -> {
					this.underLeaves = true;
					Foliage foliage = look.sheds ? Foliage.at(time, this.pos) : null;
					if (foliage != null && foliage.bare()) {
						return Foliage.patch(this.pos.getX() * 9, this.pos.getZ() * 9) > TWIGS ? 0 : LeafSeasons.twigs(state.getBlock());
					}

					if (look.poplar && LeafSeasons.isGreen(this.pos)) {
						color = LeafSeasons.greenPoplar();
					}

					this.open = false;
					// What is bare in winter has no snow on it when it is green again.
					return open && !look.sheds ? this.snowOn(color, 0.6F) : color;
				}
				case TRUNK -> {
					this.open = false;
					return open && !this.underLeaves ? this.snowOn(color, 1.0F) : color;
				}
				case WATER -> {
					this.open = false;
					return open && state.getFluidState().isSource() && this.freezes() ? ICE : color;
				}
				case ICE -> {
					this.open = false;
					return open && !this.freezes() && !SnowAndIce.isBuiltOfIce((Holder<?>) place.getBiomeWrapper().getWrappedMcObject()) ? this.below(place, Blocks.WATER.defaultBlockState(), color) : color;
				}
				case THIN_SNOW -> {
					// Land that was stored before the season was kept out of it.
					return open && this.snow() < 0.5F ? ARGB.color(0, this.below(place, null, color)) : color;
				}
				case GROUND -> {
					this.open = false;
					return open && this.snow() > 0.0F ? this.snowOn(color, this.flatness(place)) : color;
				}
				case PLANT -> {
					return open ? this.snowOn(color, 1.0F) : color;
				}
				default -> {
					return color;
				}
			}
		}

		/** The colour that shows when something is taken away: that of the given block, or of what is stored under this one. */
		private int below(final EventParam place, final @Nullable BlockState instead, final int otherwise) {
			IDhApiBlockStateWrapper block = null;
			if (instead != null) {
				block = DhApi.Delayed.wrapperFactory.getBlockStateWrapper(new Object[]{instead}, place.getLevelWrapper());
			} else {
				this.measure(place);
				int y = this.pos.getY() - place.getLevelWrapper().getMinHeight();
				for (DhApiTerrainDataPoint point : place.getDataSource().getApiDataPointColumn(this.columnX(), this.columnZ())) {
					if (point.topYBlockPos <= y && !point.blockStateWrapper.isAir()) {
						block = point.blockStateWrapper;
						break;
					}
				}
			}

			if (block == null) {
				return otherwise;
			}

			var plain = place.getLevelWrapper().getBlockColorPreApi(block, place.getBiomeWrapper(), this.pos.getX(), this.pos.getY() - 1, this.pos.getZ(), place.getDataSource());
			return plain.success ? plain.payload.getRGB() : otherwise;
		}

		private int columnX() {
			return Math.floorMod(this.pos.getX() >> this.detail, this.width);
		}

		private int columnZ() {
			return Math.floorMod(this.pos.getZ() >> this.detail, this.width);
		}

		private void measure(final EventParam place) {
			if (this.width > 0) {
				return;
			}

			IDhApiFullDataSource source = place.getDataSource();
			this.width = source.getWidthInDataColumns();
			this.detail = 0;
			for (DhApiTerrainDataPoint any : source.getApiDataPointColumn(0, 0)) {
				this.detail = any.detailLevel;
			}

			if (this.ground.length != this.width * this.width) {
				this.ground = new int[this.width * this.width];
			}

			Arrays.fill(this.ground, UNKNOWN);
		}

		/** The top of the ground without trees and plants, or {@link #UNKNOWN}. Looked up once for each column. */
		private int ground(final EventParam place, final int x, final int z) {
			if (x < 0 || z < 0 || x >= this.width || z >= this.width) {
				return UNKNOWN;
			}

			int i = x * this.width + z;
			if (this.ground[i] == UNKNOWN) {
				this.ground[i] = 0;
				for (DhApiTerrainDataPoint point : place.getDataSource().getApiDataPointColumn(x, z)) {
					if (point.blockStateWrapper.getWrappedMcObject() instanceof BlockState state && !state.isAir()) {
						Kind kind = look(state).kind;
						if (kind == Kind.GROUND || kind == Kind.WATER || kind == Kind.ICE) {
							this.ground[i] = point.topYBlockPos;
							break;
						}
					}
				}
			}

			return this.ground[i];
		}

		/** A column has one colour for its top and its sides. A rock face stays grey, because only its top is white. */
		private float flatness(final EventParam place) {
			this.measure(place);
			int x = this.columnX();
			int z = this.columnZ();
			int here = this.ground(place, x, z);
			int drop = 0;
			for (Direction side : Direction.Plane.HORIZONTAL) {
				int next = this.ground(place, x + side.getStepX(), z + side.getStepZ());
				if (next != UNKNOWN) {
					drop = Math.max(drop, here - next);
				}
			}

			// Thin ground, like grass on soil, ends after one block and shows other blocks below.
			int face = Math.min(drop, this.thickness(place));
			float wide = 1 << this.detail;
			return face <= 1 ? 1.0F : wide / (wide + FACE * (face - 1));
		}

		/** How many blocks the topmost kind of ground goes down. */
		private int thickness(final EventParam place) {
			int y = this.pos.getY() - place.getLevelWrapper().getMinHeight();
			for (DhApiTerrainDataPoint point : place.getDataSource().getApiDataPointColumn(this.columnX(), this.columnZ())) {
				if (point.bottomYBlockPos <= y && y < point.topYBlockPos) {
					return point.topYBlockPos - point.bottomYBlockPos;
				}
			}

			return 1;
		}

		private int snowOn(final int color, final float most) {
			float snow = most * this.snow();
			return snow <= 0.0F ? color : ARGB.color(ARGB.alpha(color), ARGB.srgbLerp(snow, ARGB.opaque(color), SNOW));
		}

		/** How much of the ground is white, 0 to 1. Where it is hardly cold enough, some places are and others are not. */
		private float snow() {
			if (!this.biome.hasPrecipitation()) {
				return 0.0F;
			}

			float celsius = SnowAndIce.allDay(this.time, this.pos.getZ(), this.pos.getY() + 1);
			return celsius > 3.0F ? 0.0F : celsius < -2.0F ? 1.0F
				: Math.clamp((1.0F - celsius + 1.5F * (Foliage.patch(this.pos.getX(), this.pos.getZ()) - 0.5F)) / 1.2F, 0.0F, 1.0F);
		}

		private boolean freezes() {
			return SnowAndIce.allDay(this.time, this.pos.getZ(), this.pos.getY()) < SnowAndIce.FREEZES_BELOW;
		}

		@Override
		public int getBlockTint(final BlockPos pos, final ColorResolver resolver) {
			return LeafSeasons.tint(resolver, this.blended != -1 ? this.blended : resolver.getColor(this.biome, pos.getX(), pos.getZ()), pos);
		}

		@Override
		public CardinalLighting cardinalLighting() {
			return EMPTY.cardinalLighting();
		}

		@Override
		public LevelLightEngine getLightEngine() {
			return EMPTY.getLightEngine();
		}

		@Override
		public @Nullable BlockEntity getBlockEntity(final BlockPos pos) {
			return null;
		}

		@Override
		public BlockState getBlockState(final BlockPos pos) {
			return Blocks.AIR.defaultBlockState();
		}

		@Override
		public FluidState getFluidState(final BlockPos pos) {
			return this.getBlockState(pos).getFluidState();
		}

		@Override
		public int getHeight() {
			return EMPTY.getHeight();
		}

		@Override
		public int getMinY() {
			return EMPTY.getMinY();
		}
	}
}
