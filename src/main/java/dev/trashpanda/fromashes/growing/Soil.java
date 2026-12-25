package dev.trashpanda.fromashes.growing;

import com.mojang.serialization.Codec;
import com.mojang.serialization.codecs.RecordCodecBuilder;
import dev.trashpanda.fromashes.core.Ashes;
import dev.trashpanda.fromashes.core.AshesConfig;
import net.fabricmc.fabric.api.attachment.v1.AttachmentRegistry;
import net.fabricmc.fabric.api.attachment.v1.AttachmentType;
import net.minecraft.core.BlockPos;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.tags.BlockTags;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.chunk.LevelChunk;
import org.jspecify.annotations.Nullable;

import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.stream.Collectors;

/** Bone meal and compost do not make anything jump up. They make the soil rich, and a field is better for a season. */
public final class Soil {
	private static final long DAY = 24_000L;
	/** The tallest crop stands two blocks high. */
	private static final int TALLEST = 2;

	/** Until when each block of a chunk is rich, on the world clock. That way it needs no ticking, and it is known for days gone by too. */
	private static final AttachmentType<Map<BlockPos, Long>> RICH = AttachmentRegistry.createPersistent(Ashes.id("rich_soil"),
		Patch.CODEC.listOf().xmap(patches -> patches.stream().collect(Collectors.toMap(Patch::pos, Patch::until, Math::max)),
			rich -> rich.entrySet().stream().map(entry -> new Patch(entry.getKey(), entry.getValue())).toList()));

	/** What is saved with a chunk must be known before the first chunk is read, or it is thrown away. */
	static void register() {
	}

	private Soil() {
	}

	/** The field that a click on it, or on a crop that stands on it, is about. */
	static @Nullable BlockPos under(final Level level, final BlockPos clicked) {
		BlockPos pos = clicked;
		for (int i = 0; i < TALLEST && level.getBlockState(pos).is(BlockTags.CROPS); i++) {
			pos = pos.below();
		}

		return isField(level.getBlockState(pos)) ? pos : null;
	}

	private static boolean isField(final BlockState state) {
		return state.is(BlockTags.GROWS_CROPS);
	}

	public static boolean isRich(final ServerLevel level, final BlockPos soil, final long clock) {
		Long until = level.getChunkAt(soil).getAttachedOrElse(RICH, Map.of()).get(soil);
		return until != null && clock < until && isField(level.getBlockState(soil));
	}

	/** Why bone meal is no use here now, or null when it is. */
	static @Nullable String refusal(final ServerLevel level, final BlockPos clicked) {
		BlockPos soil = under(level, clicked);
		if (soil == null) {
			return "only_fields";
		}

		return Growing.isTooCold(level, soil.above()) ? "cold" : isRich(level, soil, level.getOverworldClockTime()) ? "already_rich" : null;
	}

	/** Takes the place of what bone meal does in vanilla, by hand or from a dispenser. Returns whether a piece was used. */
	public static boolean feed(final Level level, final BlockPos clicked, final ItemStack food) {
		if (!(level instanceof ServerLevel server)) {
			return under(level, clicked) != null;
		}

		if (refusal(server, clicked) != null) {
			return false;
		}

		enrich(server, under(level, clicked).immutable());
		food.shrink(1);
		return true;
	}

	static void enrich(final ServerLevel server, final BlockPos soil) {
		long now = server.getOverworldClockTime();
		LevelChunk chunk = server.getChunkAt(soil);
		Map<BlockPos, Long> rich = new HashMap<>(chunk.getAttachedOrElse(RICH, Map.of()));
		rich.values().removeIf(until -> until <= now);
		rich.put(soil, now + AshesConfig.get().daysPerSeason * DAY);
		chunk.setAttached(RICH, Map.copyOf(rich));
		server.sendParticles(ParticleTypes.HAPPY_VILLAGER, soil.getX() + 0.5, soil.getY() + 1.05, soil.getZ() + 0.5, 8, 0.3, 0.05, 0.3, 0.0);
	}

	/** What is dug up is gone. */
	static void forget(final Level level, final BlockPos pos) {
		if (level instanceof ServerLevel server) {
			LevelChunk chunk = server.getChunkAt(pos);
			Map<BlockPos, Long> rich = chunk.getAttached(RICH);
			if (rich != null && rich.containsKey(pos)) {
				Map<BlockPos, Long> left = new HashMap<>(rich);
				left.remove(pos);
				chunk.setAttached(RICH, Map.copyOf(left));
			}
		}
	}

	private record Patch(BlockPos pos, long until) {
		private static final Codec<Patch> CODEC = RecordCodecBuilder.create(instance -> instance.group(
			BlockPos.CODEC.fieldOf("pos").forGetter(Patch::pos),
			Codec.LONG.fieldOf("until").forGetter(Patch::until)
		).apply(instance, Patch::new));
	}
}
