package dev.trashpanda.fromashes.tracking;

import dev.trashpanda.fromashes.core.Ashes;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.registries.Registries;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.tags.TagKey;
import net.minecraft.util.RandomSource;
import net.minecraft.util.StringRepresentable;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.level.BlockGetter;
import net.minecraft.world.level.LevelReader;
import net.minecraft.world.level.ScheduledTickAccess;
import net.minecraft.world.level.biome.Biome;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.HorizontalDirectionalBlock;
import net.minecraft.world.level.block.SnowLayerBlock;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.StateDefinition;
import net.minecraft.world.level.block.state.properties.BooleanProperty;
import net.minecraft.world.level.block.state.properties.EnumProperty;
import net.minecraft.world.phys.shapes.CollisionContext;
import net.minecraft.world.phys.shapes.Shapes;
import net.minecraft.world.phys.shapes.VoxelShape;
import org.jspecify.annotations.Nullable;

import java.util.Locale;
import java.util.Map;

/** Something left on the ground that wears off: footprints or blood. You cannot touch it, and anything can be put in its place. */
public final class MarkBlock extends HorizontalDirectionalBlock {
	public enum Kind implements StringRepresentable {
		HOOF("hoofs"),
		PAW("paws"),
		BLOOD(null),
		DEER("deer"),
		BOAR("boar"),
		HARE("hares"),
		BIRD("birds"),
		WEBBED("webbed"),
		BEAR("bears"),
		MOOSE("moose"),
		PELLETS(null),
		DUNG(null),
		SCAT(null);

		private static final Kind[] ALL = values();
		/** Droppings, and the entity tags of those that leave them. */
		private static final Map<Kind, TagKey<EntityType<?>>> DROPPINGS = Map.of(PELLETS, tag("droppings/pellets"), DUNG, tag("droppings/dung"), SCAT, tag("droppings/scat"));

		private final @Nullable TagKey<EntityType<?>> walkers;

		Kind(final @Nullable String walkers) {
			this.walkers = walkers == null ? null : tag("tracks/" + walkers);
		}

		private static TagKey<EntityType<?>> tag(final String name) {
			return TagKey.create(Registries.ENTITY_TYPE, Ashes.id(name));
		}

		static @Nullable Kind droppingsOf(final Entity animal) {
			return DROPPINGS.entrySet().stream().filter(each -> animal.is(each.getValue())).map(Map.Entry::getKey).findFirst().orElse(null);
		}

		boolean isPrint() {
			return this.walkers != null;
		}

		/** The print this animal leaves, null when it leaves none. */
		static @Nullable Kind of(final Entity animal) {
			for (Kind kind : ALL) {
				if (kind.walkers != null && animal.is(kind.walkers)) {
					return kind;
				}
			}

			return null;
		}

		@Override
		public String getSerializedName() {
			return this.name().toLowerCase(Locale.ROOT);
		}
	}

	public static final EnumProperty<Kind> KIND = EnumProperty.create("kind", Kind.class);
	/** Lies on a thin layer of snow, which takes up the space where it would be. */
	public static final BooleanProperty ON_SNOW = BooleanProperty.create("on_snow");
	public static final BooleanProperty FADED = BooleanProperty.create("faded");

	private static final int WEATHER_WIPES = 4;

	public MarkBlock(final Properties properties) {
		super(properties);
		this.registerDefaultState(this.defaultBlockState().setValue(FACING, Direction.NORTH).setValue(KIND, Kind.HOOF).setValue(ON_SNOW, false).setValue(FADED, false));
	}

	/** Leaves a mark at an animal's feet, if there is a place for it. */
	static void leave(final ServerLevel level, final BlockPos feet, final Kind kind, final Direction facing, final int life) {
		BlockState there = level.getBlockState(feet);
		boolean snow = there.is(Blocks.SNOW) && there.getValue(SnowLayerBlock.LAYERS) == 1;
		BlockPos pos = snow ? feet.above() : feet;
		BlockState old = level.getBlockState(pos);
		// Blood is worth more than another footprint.
		if (!old.isAir() && !(old.is(Tracking.MARK) && (!kind.isPrint() || old.getValue(KIND).isPrint()))) {
			return;
		}

		BlockState state = Tracking.MARK.defaultBlockState().setValue(KIND, kind).setValue(FACING, facing).setValue(ON_SNOW, snow);
		if (state.canSurvive(level, pos)) {
			level.setBlock(pos, state, Block.UPDATE_CLIENTS);
			level.scheduleTick(pos, Tracking.MARK, half(level, pos, life));
		}
	}

	/** Rain washes marks away and fresh snow covers them. */
	private static int half(final ServerLevel level, final BlockPos pos, final int life) {
		return level.precipitationAt(pos) == Biome.Precipitation.NONE ? life / 2 : life / 2 / WEATHER_WIPES;
	}

	@Override
	protected void tick(final BlockState state, final ServerLevel level, final BlockPos pos, final RandomSource random) {
		if (state.getValue(FADED)) {
			level.removeBlock(pos, false);
		} else {
			level.setBlock(pos, state.setValue(FADED, true), Block.UPDATE_CLIENTS);
			int life = Tracking.life(state.getValue(KIND), level.getBlockState(pos.below()), state.getValue(ON_SNOW));
			level.scheduleTick(pos, this, half(level, pos, life));
		}
	}

	@Override
	protected boolean canSurvive(final BlockState state, final LevelReader level, final BlockPos pos) {
		BlockState below = level.getBlockState(pos.below());
		return state.getValue(ON_SNOW) ? below.is(Blocks.SNOW) && below.getValue(SnowLayerBlock.LAYERS) == 1 : below.isFaceSturdy(level, pos.below(), Direction.UP);
	}

	@Override
	protected BlockState updateShape(final BlockState state, final LevelReader level, final ScheduledTickAccess ticks, final BlockPos pos, final Direction direction,
		final BlockPos neighbourPos, final BlockState neighbour, final RandomSource random) {
		return direction == Direction.DOWN && !state.canSurvive(level, pos) ? Blocks.AIR.defaultBlockState()
			: super.updateShape(state, level, ticks, pos, direction, neighbourPos, neighbour, random);
	}

	@Override
	protected VoxelShape getShape(final BlockState state, final BlockGetter level, final BlockPos pos, final CollisionContext context) {
		return Shapes.empty();
	}

	@Override
	protected void createBlockStateDefinition(final StateDefinition.Builder<Block, BlockState> builder) {
		builder.add(FACING, KIND, ON_SNOW, FADED);
	}
}
