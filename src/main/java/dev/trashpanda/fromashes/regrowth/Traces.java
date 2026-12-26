package dev.trashpanda.fromashes.regrowth;

import com.mojang.serialization.Codec;
import com.mojang.serialization.codecs.RecordCodecBuilder;
import dev.trashpanda.fromashes.core.Ashes;
import dev.trashpanda.fromashes.core.AshesConfig;
import it.unimi.dsi.fastutil.ints.IntIterator;
import it.unimi.dsi.fastutil.ints.IntOpenHashSet;
import net.fabricmc.fabric.api.attachment.v1.AttachmentRegistry;
import net.fabricmc.fabric.api.attachment.v1.AttachmentType;
import net.minecraft.core.BlockPos;
import net.minecraft.core.SectionPos;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.tags.BlockTags;
import net.minecraft.tags.TagKey;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.chunk.LevelChunk;
import org.jspecify.annotations.Nullable;

import java.nio.ByteBuffer;
import java.util.HashMap;
import java.util.Map;
import java.util.UUID;
import java.util.stream.IntStream;

/** Where people build, dig their fields and walk. Nothing wild grows there. */
public final class Traces {
	/** For what is there without anybody having placed it: a field, a trodden path, a ruin, and houses from before anyone kept count. */
	private static final TagKey<Block> MADE = Ashes.blockTag("made_by_people");
	/** Every block that a player placed in a chunk. */
	private static final AttachmentType<IntOpenHashSet> PLACED = AttachmentRegistry.createPersistent(Ashes.id("placed_blocks"),
		Codec.INT_STREAM.xmap(blocks -> new IntOpenHashSet(blocks.toArray()), blocks -> IntStream.of(blocks.toIntArray())));
	private static final AttachmentType<Steps> STEPS = AttachmentRegistry.createPersistent(Ashes.id("steps"), Steps.CODEC);

	/** How far from a building its owner does not want a tree. */
	private static final int YARD = 5;
	private static final int UP_AND_DOWN = 6;
	/** How far from a path. */
	private static final int VERGE = 2;
	/** Somebody who comes this often will come again. */
	private static final int WALKED_OFTEN = 6;
	private static final int MOST_STEPS = 60;
	/** The ground forgets one crossing in that time. */
	private static final long FORGETS = 3L * 24_000L;

	private static final Map<UUID, Long> LAST_COLUMN = new HashMap<>();

	private record Steps(long since, byte[] columns) {
		private static final Codec<Steps> CODEC = RecordCodecBuilder.create(fields -> fields.group(
			Codec.LONG.fieldOf("since").forGetter(Steps::since),
			Codec.BYTE_BUFFER.xmap(Steps::read, ByteBuffer::wrap).fieldOf("columns").forGetter(Steps::columns)
		).apply(fields, Steps::new));

		private static byte[] read(final ByteBuffer buffer) {
			byte[] columns = new byte[256];
			buffer.duplicate().get(columns, 0, Math.min(256, buffer.remaining()));
			return columns;
		}

		private Steps now(final long clock) {
			long forgotten = (clock - this.since) / FORGETS;
			if (forgotten == 0 && clock >= this.since) {
				return this;
			}

			byte[] left = this.columns.clone();
			for (int i = 0; i < left.length; i++) {
				left[i] = (byte) Math.max(0, left[i] - Math.max(0, forgotten));
			}

			return new Steps(clock < this.since ? clock : this.since + forgotten * FORGETS, left);
		}
	}

	/** What is saved with a chunk must be known before the first chunk is read, or it is thrown away. */
	static void register() {
	}

	private Traces() {
	}

	private static int pack(final BlockPos pos) {
		return pos.getY() + 2048 << 8 | (pos.getZ() & 15) << 4 | pos.getX() & 15;
	}

	/** Planting a tree or a flower is no building. */
	public static void placed(final Level level, final BlockPos pos, final BlockState state) {
		if (level instanceof ServerLevel server && (AshesConfig.get().forestsGrowBack || AshesConfig.get().pasturesWearOut) && !state.is(BlockTags.SAPLINGS)) {
			LevelChunk chunk = server.getChunkAt(pos);
			IntOpenHashSet blocks = chunk.getAttachedOrElse(PLACED, null);
			if (blocks == null) {
				blocks = new IntOpenHashSet();
			}

			if (blocks.add(pack(pos))) {
				chunk.setAttached(PLACED, blocks);
			}
		}
	}

	static void gone(final ServerLevel level, final BlockPos pos) {
		LevelChunk chunk = level.getChunkAt(pos);
		IntOpenHashSet blocks = chunk.getAttached(PLACED);
		if (blocks != null && blocks.remove(pack(pos))) {
			if (blocks.isEmpty()) {
				chunk.removeAttached(PLACED);
			} else {
				chunk.setAttached(PLACED, blocks);
			}
		}
	}

	static boolean isPlaced(final ServerLevel level, final BlockPos pos) {
		IntOpenHashSet blocks = level.getChunkAt(pos).getAttached(PLACED);
		return blocks != null && blocks.contains(pack(pos));
	}

	static void walks(final ServerLevel level, final ServerPlayer player) {
		if (!player.onGround() || player.isSpectator() || player.isPassenger()) {
			return;
		}

		BlockPos pos = player.blockPosition();
		long column = BlockPos.asLong(pos.getX(), 0, pos.getZ());
		Long last = LAST_COLUMN.put(player.getUUID(), column);
		if (last == null || last != column) {
			step(level, pos);
		}
	}

	public static void step(final ServerLevel level, final BlockPos pos) {
		LevelChunk chunk = level.getChunkAt(pos);
		long clock = level.getOverworldClockTime();
		Steps known = chunk.getAttached(STEPS);
		Steps steps = known == null ? new Steps(clock, new byte[256]) : known.now(clock);
		int column = (pos.getZ() & 15) << 4 | pos.getX() & 15;
		if (steps.columns[column] < MOST_STEPS) {
			steps.columns[column]++;
		}

		chunk.setAttached(STEPS, steps);
	}

	static void forgetPlayers() {
		LAST_COLUMN.clear();
	}

	private static @Nullable LevelChunk chunk(final ServerLevel level, final int x, final int z) {
		return level.getChunkSource().getChunkNow(SectionPos.blockToSectionCoord(x), SectionPos.blockToSectionCoord(z));
	}

	/** Whether this belongs to people: a yard, a field or a way they often go. */
	static boolean near(final ServerLevel level, final BlockPos pos) {
		return isNearBuilding(level, pos) || isWalked(level, pos);
	}

	private static boolean isNearBuilding(final ServerLevel level, final BlockPos pos) {
		for (int x = pos.getX() - YARD >> 4; x <= pos.getX() + YARD >> 4; x++) {
			for (int z = pos.getZ() - YARD >> 4; z <= pos.getZ() + YARD >> 4; z++) {
				LevelChunk chunk = level.getChunkSource().getChunkNow(x, z);
				IntOpenHashSet blocks = chunk == null ? null : chunk.getAttached(PLACED);
				if (blocks == null) {
					continue;
				}

				for (IntIterator each = blocks.iterator(); each.hasNext(); ) {
					int block = each.nextInt();
					BlockPos there = new BlockPos((x << 4) + (block & 15), (block >> 8) - 2048, (z << 4) + (block >> 4 & 15));
					if (Math.abs(there.getX() - pos.getX()) <= YARD && Math.abs(there.getZ() - pos.getZ()) <= YARD && Math.abs(there.getY() - pos.getY()) <= UP_AND_DOWN) {
						if (!chunk.getBlockState(there).isAir()) {
							return true;
						}

						// Fire or water took it.
						each.remove();
					}
				}
			}
		}

		BlockPos.MutableBlockPos there = new BlockPos.MutableBlockPos();
		for (int x = -YARD; x <= YARD; x++) {
			for (int z = -YARD; z <= YARD; z++) {
				LevelChunk chunk = chunk(level, pos.getX() + x, pos.getZ() + z);
				for (int y = -2; chunk != null && y <= 3; y++) {
					if (chunk.getBlockState(there.setWithOffset(pos, x, y, z)).is(MADE)) {
						return true;
					}
				}
			}
		}

		return false;
	}

	private static boolean isWalked(final ServerLevel level, final BlockPos pos) {
		long clock = level.getOverworldClockTime();
		for (int x = -VERGE; x <= VERGE; x++) {
			for (int z = -VERGE; z <= VERGE; z++) {
				LevelChunk chunk = chunk(level, pos.getX() + x, pos.getZ() + z);
				Steps steps = chunk == null ? null : chunk.getAttached(STEPS);
				if (steps != null && steps.now(clock).columns[(pos.getZ() + z & 15) << 4 | pos.getX() + x & 15] >= WALKED_OFTEN) {
					return true;
				}
			}
		}

		return false;
	}
}
