package dev.trashpanda.fromashes.regrowth;

import com.mojang.serialization.Codec;
import com.mojang.serialization.codecs.RecordCodecBuilder;
import dev.trashpanda.fromashes.core.Ashes;
import dev.trashpanda.fromashes.core.AshesConfig;
import dev.trashpanda.fromashes.growing.Growing;
import net.fabricmc.fabric.api.attachment.v1.AttachmentRegistry;
import net.fabricmc.fabric.api.attachment.v1.AttachmentType;
import net.minecraft.core.BlockPos;
import net.minecraft.core.registries.Registries;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.tags.TagKey;
import net.minecraft.util.ExtraCodecs;
import net.minecraft.util.RandomSource;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.animal.Animal;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.chunk.LevelChunk;
import net.minecraft.world.level.levelgen.Heightmap;
import net.minecraft.world.phys.AABB;
import org.jspecify.annotations.Nullable;

import java.util.BitSet;

/**
 * Many animals on little land eat the grass down: first the tufts go, then the turf, and bare earth is left. With fewer animals, or while they
 * are somewhere else, it comes back. Only wild grass is eaten, nothing that somebody planted or laid.
 */
final class Pasture {
	private static final TagKey<EntityType<?>> GRAZERS = TagKey.create(Registries.ENTITY_TYPE, Ashes.id("grazers"));
	private static final AttachmentType<Worn> WORN = AttachmentRegistry.createPersistent(Ashes.id("worn_pasture"), Worn.CODEC);
	private static final long DAY = 24_000L;
	/** So far around a column its grazers are counted: nine by nine blocks. */
	private static final double REACH = 4.0;
	/** This many eat faster than it grows, about sixteen blocks for each. */
	private static final int TOO_MANY = 5;
	private static final int FEW = 2;
	/** A column is asked every three minutes. A herd that walks on leaves no trace, one that stays does within the day. */
	private static final float EATS = 0.5F;
	private static final float GREENS = 0.25F;
	/** Turf needs about four days. */
	private static final float TURF_GROWS = 0.035F;
	private static final double DAYS_WITHOUT_ANYBODY = 5.0;
	private static final float TUFTS = 0.3F;

	/**
	 * A bit for each column of the chunk.
	 *
	 * @param seen  when somebody was here last
	 * @param eaten grass without its tufts
	 * @param bare  earth without its turf
	 */
	private record Worn(long seen, BitSet eaten, BitSet bare) {
		private static final Codec<Worn> CODEC = RecordCodecBuilder.create(fields -> fields.group(
			Codec.LONG.fieldOf("seen").forGetter(Worn::seen),
			ExtraCodecs.BIT_SET.fieldOf("eaten").forGetter(Worn::eaten),
			ExtraCodecs.BIT_SET.fieldOf("bare").forGetter(Worn::bare)
		).apply(fields, Worn::new));
	}

	/** What is saved with a chunk must be known before the first chunk is read, or it is thrown away. */
	static void register() {
	}

	private Pasture() {
	}

	static void visit(final ServerLevel level, final BlockPos column) {
		if (!AshesConfig.get().pasturesWearOut || level.dimension() != Level.OVERWORLD) {
			return;
		}

		LevelChunk chunk = level.getChunkAt(column);
		Worn worn = chunk.getAttached(WORN);
		long clock = level.getOverworldClockTime();
		if (worn != null && Math.abs(clock - worn.seen) >= DAY) {
			if (clock - worn.seen >= 2 * DAY) {
				rest(level, chunk, worn, (double) (clock - worn.seen) / DAY);
			}

			worn = keep(chunk, new Worn(clock, worn.eaten, worn.bare));
		}

		BlockPos top = level.getHeightmapPos(Heightmap.Types.MOTION_BLOCKING_NO_LEAVES, column);
		BlockPos ground = top.below();
		BlockState earth = level.getBlockState(ground);
		int index = index(column);
		boolean bare = worn != null && worn.bare.get(index);
		if (!(bare ? earth.is(Blocks.COARSE_DIRT) : earth.is(Blocks.GRASS_BLOCK)) || Traces.isPlaced(level, ground) || Traces.isPlaced(level, top)) {
			if (bare) {
				worn.bare.clear(index);
				keep(chunk, worn);
			}

			return;
		}

		int animals = level.getEntitiesOfClass(Animal.class, new AABB(top).inflate(REACH, 3.0, REACH), animal -> animal.is(GRAZERS) && !animal.isBaby()).size();
		if (worn == null && animals < TOO_MANY) {
			return;
		}

		Worn now = worn == null ? new Worn(clock, new BitSet(256), new BitSet(256)) : worn;
		RandomSource random = level.getRandom();
		if (animals >= TOO_MANY) {
			if (!bare && random.nextFloat() < EATS) {
				eat(level, now, top, index);
				keep(chunk, now);
			}
		} else if (animals <= FEW && !Growing.isTooCold(level, top)) {
			if (bare && random.nextFloat() < TURF_GROWS) {
				turf(level, now, ground, index);
				keep(chunk, now);
			} else if (now.eaten.get(index) && random.nextFloat() < GREENS) {
				now.eaten.clear(index);
				keep(chunk, now);
				if (random.nextFloat() < TUFTS && level.getBlockState(top).isAir()) {
					level.setBlockAndUpdate(top, Blocks.SHORT_GRASS.defaultBlockState());
				}
			}
		}
	}

	private static int index(final BlockPos column) {
		return (column.getZ() & 15) << 4 | column.getX() & 15;
	}

	private static void eat(final ServerLevel level, final Worn worn, final BlockPos top, final int index) {
		BlockState tuft = level.getBlockState(top);
		if (tuft.is(Blocks.SHORT_GRASS) || tuft.is(Blocks.TALL_GRASS)) {
			level.removeBlock(top, false);
			worn.eaten.set(index);
		} else if (!tuft.isAir()) {
			// Under a flower or under snow.
			return;
		} else if (!worn.eaten.get(index)) {
			worn.eaten.set(index);
		} else {
			worn.eaten.clear(index);
			worn.bare.set(index);
			level.setBlockAndUpdate(top.below(), Blocks.COARSE_DIRT.defaultBlockState());
		}
	}

	private static void turf(final ServerLevel level, final Worn worn, final BlockPos ground, final int index) {
		worn.bare.clear(index);
		worn.eaten.set(index);
		if (level.getBlockState(ground).is(Blocks.COARSE_DIRT) && !level.getBlockState(ground.above()).isSolidRender()) {
			level.setBlockAndUpdate(ground, Blocks.GRASS_BLOCK.defaultBlockState());
		}
	}

	/** Nobody was there, and no animal ate. */
	private static void rest(final ServerLevel level, final LevelChunk chunk, final Worn worn, final double days) {
		double chance = -Math.expm1(-days / DAYS_WITHOUT_ANYBODY);
		RandomSource random = level.getRandom();
		for (int index = 0; index < 256; index++) {
			if (worn.eaten.get(index) && random.nextDouble() < chance) {
				worn.eaten.clear(index);
			}

			if (worn.bare.get(index) && random.nextDouble() < chance) {
				BlockPos column = chunk.getPos().getBlockAt(index & 15, 0, index >> 4);
				turf(level, worn, level.getHeightmapPos(Heightmap.Types.MOTION_BLOCKING_NO_LEAVES, column).below(), index);
			}
		}
	}

	private static @Nullable Worn keep(final LevelChunk chunk, final Worn worn) {
		if (worn.eaten.isEmpty() && worn.bare.isEmpty()) {
			chunk.removeAttached(WORN);
			return null;
		}

		chunk.setAttached(WORN, worn);
		return worn;
	}

	static void age(final ServerLevel level, final LevelChunk chunk, final double days) {
		Worn worn = chunk.getAttached(WORN);
		if (worn != null) {
			rest(level, chunk, worn, days);
			keep(chunk, worn);
		}
	}
}
