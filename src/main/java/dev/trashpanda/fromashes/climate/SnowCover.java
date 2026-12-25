package dev.trashpanda.fromashes.climate;

import com.mojang.serialization.Codec;
import dev.trashpanda.fromashes.core.Ashes;
import net.fabricmc.fabric.api.attachment.v1.AttachmentRegistry;
import net.fabricmc.fabric.api.attachment.v1.AttachmentTarget;
import net.fabricmc.fabric.api.attachment.v1.AttachmentType;
import net.fabricmc.fabric.api.event.lifecycle.v1.CommonLifecycleEvents;
import net.fabricmc.fabric.api.event.player.UseBlockCallback;
import net.minecraft.core.BlockPos;
import net.minecraft.core.SectionPos;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.server.level.FullChunkStatus;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundSource;
import net.minecraft.tags.BlockTags;
import net.minecraft.tags.TagKey;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.BlockGetter;
import net.minecraft.world.level.EmptyBlockGetter;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.LevelReader;
import net.minecraft.world.level.LightLayer;
import net.minecraft.world.level.WorldGenLevel;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.RenderShape;
import net.minecraft.world.level.block.SnowLayerBlock;
import net.minecraft.world.level.block.SnowyBlock;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.properties.BlockStateProperties;
import net.minecraft.world.level.block.state.properties.DoubleBlockHalf;
import net.minecraft.world.level.chunk.ChunkAccess;
import net.minecraft.world.level.chunk.LevelChunk;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.Vec3;
import net.minecraft.world.phys.shapes.CollisionContext;
import net.minecraft.world.phys.shapes.Shapes;
import net.minecraft.world.phys.shapes.VoxelShape;
import org.jspecify.annotations.Nullable;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;
import java.util.stream.IntStream;

/**
 * Snow that lies around something: grass, a loose rock, a fence. A block has room for one thing only, so this snow is kept beside the
 * blocks, in its chunk. The thing in the snow stays the block it is, and nothing has to be known about it.
 */
public final class SnowCover {
	/** All snow around things in one chunk. Never changed, only replaced, so every thread may read it. */
	public static final AttachmentType<Layers> COVERS = AttachmentRegistry.create(Ashes.id("snow_cover"), builder -> builder
		.persistent(Codec.INT_STREAM.xmap(cells -> new Layers(cells.toArray()), layers -> IntStream.of(layers.cells)))
		.syncWith(StreamCodec.of(SnowCover::write, SnowCover::read), SnowCover::isKnown));

	/** For things that stand on the ground but take up more room than a pole. */
	private static final TagKey<Block> LIES_AROUND = Ashes.blockTag("snow_lies_around");
	/** Warm things, and things that only work when they are clear. */
	private static final TagKey<Block> KEEPS_OFF = Ashes.blockTag("snow_keeps_off");
	/** Snow closes around a pole of up to this width. */
	private static final double POLE = 10.0 / 16.0;
	private static final int MOST = SnowLayerBlock.MAX_HEIGHT;

	/** What {@link #holds} said is only good as long as the tags stay the same. */
	private static volatile int tags = 1;

	/** A block state that remembers whether snow lies around it. */
	public interface Holder {
		int fromAshes$snow();

		void fromAshes$snow(int answer);
	}

	private SnowCover() {
	}

	/** A chunk that is not ready or still waiting to be sent takes its snow along later. Before that the player's game cannot place it. */
	private static boolean isKnown(final AttachmentTarget target, final ServerPlayer player) {
		return !(target instanceof LevelChunk chunk) || chunk.getFullStatus().isOrAfter(FullChunkStatus.BLOCK_TICKING) && !player.connection.chunkSender.isPending(chunk.getPos().pack());
	}

	static void register() {
		CommonLifecycleEvents.TAGS_LOADED.register((registries, client) -> tags++);
		UseBlockCallback.EVENT.register(SnowCover::pile);
	}

	/** How many layers of snow lie here, as a block of their own or around something. */
	public static int layers(final BlockGetter reader, final BlockPos pos) {
		return layers(reader, pos, reader.getBlockState(pos));
	}

	public static int layers(final BlockGetter reader, final BlockPos pos, final BlockState state) {
		return state.is(Blocks.SNOW) ? state.getValue(SnowLayerBlock.LAYERS) : around(reader, pos, state);
	}

	static BlockState snow(final int layers) {
		return Blocks.SNOW.defaultBlockState().setValue(SnowLayerBlock.LAYERS, layers);
	}

	/** Snow around the thing that is here, or 0. */
	public static int around(final BlockGetter reader, final BlockPos pos, final BlockState state) {
		if (!holds(state)) {
			return 0;
		}

		ChunkAccess chunk = chunk(reader, pos);
		Layers covers = chunk == null ? null : chunk.getAttached(COVERS);
		return covers == null ? 0 : covers.at(pos);
	}

	/** Whether snow can lie around this instead of on top of it. */
	public static boolean holds(final BlockState state) {
		int now = tags;
		Holder holder = (Holder) (Object) state;
		int answer = holder.fromAshes$snow();
		if (answer >> 1 != now) {
			answer = now << 1 | (mayHold(state) ? 1 : 0);
			holder.fromAshes$snow(answer);
		}

		return (answer & 1) != 0;
	}

	private static boolean mayHold(final BlockState state) {
		if (state.isAir() || !state.getFluidState().isEmpty() || state.is(BlockTags.SNOW) || state.getLightEmission() > 0 || state.is(KEEPS_OFF)
			|| state.getRenderShape() != RenderShape.MODEL
			|| state.getOptionalValue(BlockStateProperties.DOUBLE_BLOCK_HALF).orElse(DoubleBlockHalf.LOWER) == DoubleBlockHalf.UPPER) {
			return false;
		}

		if (state.is(LIES_AROUND)) {
			return true;
		}

		VoxelShape solid = state.getCollisionShape(EmptyBlockGetter.INSTANCE, BlockPos.ZERO);
		if (solid.isEmpty()) {
			return true;
		}

		AABB box = solid.bounds();
		return box.getXsize() <= POLE && box.getZsize() <= POLE && box.minY <= 0.0;
	}

	/** Changes how much snow lies here. For places that hold snow or are free for it. */
	public static void lay(final Level level, final BlockPos pos, final int layers) {
		BlockState state = level.getBlockState(pos);
		if (!holds(state)) {
			level.setBlockAndUpdate(pos, layers == 0 ? Blocks.AIR.defaultBlockState() : snow(layers));
			return;
		}

		Changes changes = new Changes(level, level.getChunkAt(pos));
		changes.set(pos, layers);
		changes.finish();
	}

	/** Where snow comes to lie in a column: at the foot of what stands on the ground. */
	static BlockPos foot(final LevelReader level, final BlockPos top) {
		BlockPos foot = top;
		while (holds(level.getBlockState(foot.below()))) {
			foot = foot.below();
		}

		return foot;
	}

	static boolean canLie(final LevelReader level, final BlockPos pos) {
		return level.getBrightness(LightLayer.BLOCK, pos) < 10 && Blocks.SNOW.defaultBlockState().canSurvive(level, pos);
	}

	/** The state that really comes when a block changes: what is picked out of the snow leaves the snow behind. */
	public static BlockState replacing(final Level level, final BlockPos pos, final BlockState next, final int flags) {
		// Without this flag something is only taken away for a moment, like a sapling that tries to be a tree.
		if ((flags & Block.UPDATE_NEIGHBORS) == 0 || (flags & Block.UPDATE_MOVE_BY_PISTON) != 0) {
			return next;
		}

		BlockState old = level.getBlockState(pos);
		if (old == next) {
			return next;
		}

		int layers = layers(level, pos, old);
		if (layers == 0) {
			// Something may have been left from what stood here before.
			drop(level, pos);
			return next;
		}

		if (old.is(Blocks.SNOW)) {
			if (holds(next)) {
				keep(level, pos, layers);
			}

			return next;
		}

		if (holds(next)) {
			return next;
		}

		drop(level, pos);
		BlockState snow = snow(layers);
		return next.isAir() && snow.canSurvive(level, pos) ? snow : next;
	}

	private static void drop(final Level level, final BlockPos pos) {
		keep(level, pos, 0);
	}

	private static void keep(final Level level, final BlockPos pos, final int layers) {
		if (level.isClientSide()) {
			return;
		}

		ChunkAccess chunk = level.getChunkAt(pos);
		Layers covers = chunk.getAttached(COVERS);
		if ((covers == null ? 0 : covers.at(pos)) != layers) {
			chunk.setAttached(COVERS, (covers == null ? Layers.NONE : covers).with(pos, layers));
		}
	}

	/** The shape of the thing together with the snow around it. */
	public static VoxelShape shape(final BlockGetter reader, final BlockPos pos, final BlockState state, final CollisionContext context, final VoxelShape own, final boolean solid) {
		int layers = reader instanceof Level ? around(reader, pos, state) : 0;
		if (layers == 0) {
			return own;
		}

		BlockState snow = snow(layers);
		VoxelShape shape = solid ? snow.getCollisionShape(reader, pos, context) : snow.getShape(reader, pos, context);
		return shape.isEmpty() ? own : own.isEmpty() ? shape : Shapes.or(own, shape);
	}

	/** Whether a player who looks at something in the snow has the snow before them, or the thing. */
	public static boolean aimsAtSnow(final Player player, final BlockGetter level, final BlockPos pos, final BlockState state) {
		int layers = around(level, pos, state);
		if (layers == 0) {
			return false;
		}

		if (isBuried(player, level, pos, state)) {
			return true;
		}

		CollisionContext context = CollisionContext.of(player);
		VoxelShape thing = state.getShape(EmptyBlockGetter.INSTANCE, pos, context);
		Vec3 eye = player.getEyePosition();
		Vec3 end = eye.add(player.getViewVector(1.0F).scale(player.blockInteractionRange() + 2.0));
		BlockHitResult snow = snow(layers).getShape(level, pos, context).clip(eye, end, pos);
		BlockHitResult first = thing.clip(eye, end, pos);
		return snow != null && (first == null || snow.getLocation().distanceToSqr(eye) < first.getLocation().distanceToSqr(eye));
	}

	/** Whether nothing sticks out of the snow. */
	public static boolean isBuried(final Player player, final BlockGetter level, final BlockPos pos, final BlockState state) {
		int layers = around(level, pos, state);
		if (layers == 0) {
			return false;
		}

		VoxelShape thing = state.getShape(EmptyBlockGetter.INSTANCE, pos, CollisionContext.of(player));
		return thing.isEmpty() || thing.bounds().maxY <= layers / (double) MOST;
	}

	/** Shovels the snow away from around something. */
	public static void dig(final ServerPlayer player, final ServerLevel level, final BlockPos pos) {
		BlockState snow = snow(layers(level, pos));
		lay(level, pos, 0);
		level.levelEvent(player, 2001, pos, Block.getId(snow));
		if (!player.preventsBlockDrops()) {
			ItemStack tool = player.getMainHandItem();
			ItemStack before = tool.copy();
			boolean drops = player.hasCorrectToolForDrops(snow);
			tool.mineBlock(level, snow, pos, player);
			if (drops) {
				Block.dropResources(snow, level, pos, null, player, before);
			}
		}
	}

	/** Snow in the hand goes around a plant and not in its place. */
	private static InteractionResult pile(final Player player, final Level level, final InteractionHand hand, final BlockHitResult hit) {
		ItemStack stack = player.getItemInHand(hand);
		if (!stack.is(Items.SNOW) || player.isSpectator() || !player.mayBuild()) {
			return InteractionResult.PASS;
		}

		BlockPos pos = hit.getBlockPos();
		if (!holds(level.getBlockState(pos))) {
			pos = pos.relative(hit.getDirection());
		}

		BlockState state = level.getBlockState(pos);
		int layers = around(level, pos, state);
		if (!holds(state) || layers == MOST || !Blocks.SNOW.defaultBlockState().canSurvive(level, pos)) {
			return InteractionResult.PASS;
		}

		if (!level.isClientSide()) {
			lay(level, pos, layers + 1);
			stack.consume(1, player);
			var sounds = Blocks.SNOW.defaultBlockState().getSounds(level);
			BlockPos at = pos;
			sounds.placeSound().ifPresent(sound -> level.playSound(null, at, sound.value(), SoundSource.BLOCKS, 0.8F, 0.8F));
		}

		return InteractionResult.SUCCESS;
	}

	private static @Nullable ChunkAccess chunk(final BlockGetter reader, final BlockPos pos) {
		if (reader instanceof Level level) {
			// Never loads anything, and gives nothing to threads that may not ask.
			return level.getChunkSource().getChunkNow(SectionPos.blockToSectionCoord(pos.getX()), SectionPos.blockToSectionCoord(pos.getZ()));
		}

		return reader instanceof WorldGenLevel level && level.hasChunkAt(pos) ? level.getChunk(pos) : null;
	}

	private static void write(final RegistryFriendlyByteBuf buffer, final Layers layers) {
		buffer.writeVarInt(layers.cells.length);
		int last = 0;
		for (int cell : layers.cells) {
			buffer.writeVarInt(cell - last);
			last = cell;
		}
	}

	private static Layers read(final RegistryFriendlyByteBuf buffer) {
		int[] cells = new int[Math.min(buffer.readVarInt(), 1 << 16)];
		int last = 0;
		for (int i = 0; i < cells.length; i++) {
			last += buffer.readVarInt();
			cells[i] = last;
		}

		return new Layers(cells);
	}

	/** Places with their height of snow, sorted by place: 12 bits for y, 4 for z, 4 for x and 4 for the layers. */
	public static final class Layers {
		public static final Layers NONE = new Layers(new int[0]);
		private static final int LOWEST = 2048;

		private final int[] cells;

		private Layers(final int[] cells) {
			this.cells = cells;
		}

		private static int place(final int x, final int y, final int z) {
			return (y + LOWEST & 0xFFF) << 8 | (z & 15) << 4 | x & 15;
		}

		/** The cell of a place, or where it would be as a negative number. */
		private int find(final int place) {
			int low = 0;
			int high = this.cells.length - 1;
			while (low <= high) {
				int middle = low + high >>> 1;
				int there = this.cells[middle] >> 4;
				if (there == place) {
					return middle;
				}

				if (there < place) {
					low = middle + 1;
				} else {
					high = middle - 1;
				}
			}

			return -low - 1;
		}

		public int at(final BlockPos pos) {
			return this.at(pos.getX(), pos.getY(), pos.getZ());
		}

		public int at(final int x, final int y, final int z) {
			if (this.cells.length == 0) {
				return 0;
			}

			int found = this.find(place(x, y, z));
			return found < 0 ? 0 : this.cells[found] & 15;
		}

		public int size() {
			return this.cells.length;
		}

		Layers with(final BlockPos pos, final int layers) {
			int place = place(pos.getX(), pos.getY(), pos.getZ());
			int found = this.find(place);
			int[] next;
			if (found >= 0) {
				if (layers > 0) {
					next = this.cells.clone();
					next[found] = place << 4 | layers;
				} else {
					next = new int[this.cells.length - 1];
					System.arraycopy(this.cells, 0, next, 0, found);
					System.arraycopy(this.cells, found + 1, next, found, next.length - found);
				}
			} else if (layers == 0) {
				return this;
			} else {
				int at = -found - 1;
				next = new int[this.cells.length + 1];
				System.arraycopy(this.cells, 0, next, 0, at);
				next[at] = place << 4 | layers;
				System.arraycopy(this.cells, at, next, at + 1, this.cells.length - at);
			}

			return new Layers(next);
		}

		/** Heights at which snow lies around something in one column. */
		int[] column(final int x, final int z) {
			int column = (z & 15) << 4 | x & 15;
			return Arrays.stream(this.cells).filter(cell -> (cell >> 4 & 0xFF) == column).map(cell -> (cell >> 12) - LOWEST).toArray();
		}

		/** Every place where the other layers are different. */
		public void forEachUnlike(final Layers other, final Place visitor) {
			this.forEachNotIn(other, visitor, true);
			other.forEachNotIn(this, visitor, false);
		}

		private void forEachNotIn(final Layers other, final Place visitor, final boolean alsoOtherHeight) {
			for (int cell : this.cells) {
				int found = other.find(cell >> 4);
				if (found < 0 || alsoOtherHeight && other.cells[found] != cell) {
					visitor.at(cell >> 4 & 15, (cell >> 12) - LOWEST, cell >> 8 & 15);
				}
			}
		}
	}

	/** A place in a chunk. */
	@FunctionalInterface
	public interface Place {
		void at(int x, int y, int z);
	}

	/** Many changes in one chunk that are saved and sent as one. */
	static final class Changes {
		private final LevelReader level;
		private final ChunkAccess chunk;
		private final @Nullable Layers before;
		private Layers now;
		private final List<BlockPos> places = new ArrayList<>();

		Changes(final LevelReader level, final ChunkAccess chunk) {
			this.level = level;
			this.chunk = chunk;
			this.before = chunk.getAttached(COVERS);
			this.now = this.before == null ? Layers.NONE : this.before;
		}

		int at(final BlockPos pos) {
			return this.now.at(pos);
		}

		int[] column(final BlockPos pos) {
			return this.now.column(pos.getX(), pos.getZ());
		}

		void set(final BlockPos pos, final int layers) {
			if (this.now.at(pos) != layers) {
				this.now = this.now.with(pos, layers);
				this.places.add(pos.immutable());
			}
		}

		/** Only now anyone else sees the snow. */
		void finish() {
			if (this.now == this.before) {
				return;
			}

			this.chunk.setAttached(COVERS, this.now);
			for (BlockPos pos : this.places) {
				if (this.level instanceof Level world) {
					world.getBlockState(pos).updateNeighbourShapes(world, pos, Block.UPDATE_CLIENTS);
				} else if (this.level instanceof WorldGenLevel world) {
					BlockState below = world.getBlockState(pos.below());
					if (below.hasProperty(SnowyBlock.SNOWY)) {
						world.setBlock(pos.below(), below.setValue(SnowyBlock.SNOWY, this.now.at(pos) > 0), Block.UPDATE_CLIENTS);
					}
				}
			}
		}
	}
}
