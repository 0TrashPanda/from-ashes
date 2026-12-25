package dev.trashpanda.fromashes.wildlife;

import com.mojang.serialization.Codec;
import com.mojang.serialization.codecs.RecordCodecBuilder;
import dev.trashpanda.fromashes.core.Ashes;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.util.datafix.DataFixTypes;
import net.minecraft.world.entity.EntitySpawnReason;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.level.levelgen.Heightmap;
import net.minecraft.world.level.saveddata.SavedData;
import net.minecraft.world.level.saveddata.SavedDataType;
import net.minecraft.world.phys.Vec3;

import java.util.ArrayList;
import java.util.List;

/** Birds that spend the winter in the south, by the place they come back to. */
final class AwayBirds extends SavedData {
	private record Away(EntityType<?> type, BlockPos home, boolean male) {
		private static final Codec<Away> CODEC = RecordCodecBuilder.create(all -> all.group(
			BuiltInRegistries.ENTITY_TYPE.byNameCodec().fieldOf("type").forGetter(Away::type),
			BlockPos.CODEC.fieldOf("home").forGetter(Away::home),
			Codec.BOOL.fieldOf("male").forGetter(Away::male)
		).apply(all, Away::new));
	}

	private static final Codec<AwayBirds> CODEC = Away.CODEC.listOf().xmap(AwayBirds::new, birds -> birds.away);
	private static final SavedDataType<AwayBirds> TYPE = new SavedDataType<>(Ashes.id("away_birds"), () -> new AwayBirds(List.of()), CODEC, DataFixTypes.LEVEL);
	private static final double FLOCK = 32.0;
	/** Blocks to the south, and up, where they come into sight. */
	private static final int COMES_FROM = 72;
	private static final int HIGH = 34;
	private static final double SEEN = 128.0;

	private final List<Away> away;

	private AwayBirds(final List<Away> away) {
		this.away = new ArrayList<>(away);
	}

	static AwayBirds of(final ServerLevel level) {
		return level.getDataStorage().computeIfAbsent(TYPE);
	}

	void add(final WildBird bird, final BlockPos home) {
		this.away.add(new Away(bird.getType(), home.immutable(), bird.isMale()));
		this.setDirty();
	}

	int count() {
		return this.away.size();
	}

	/** Brings back one flock whose land is awake, when it is time. */
	void comeBack(final ServerLevel level) {
		for (Away first : this.away) {
			if (!WildBird.isAwake(level, first.home) || WildBird.isAway(level, first.home, 1.0F)) {
				continue;
			}

			List<Away> flock = this.away.stream().filter(each -> each.type == first.type && each.home.closerThan(first.home, FLOCK)).toList();
			this.away.removeAll(flock);
			this.setDirty();
			boolean seen = level.hasNearbyAlivePlayer(first.home.getX(), first.home.getY(), first.home.getZ(), SEEN);
			for (Away each : flock) {
				arrive(level, each, first.home, seen);
			}

			return;
		}
	}

	private static void arrive(final ServerLevel level, final Away away, final BlockPos home, final boolean seen) {
		if (!(away.type.create(level, EntitySpawnReason.LOAD) instanceof WildBird bird)) {
			return;
		}

		Vec3 ground = Vec3.atBottomCenterOf(level.getHeightmapPos(Heightmap.Types.MOTION_BLOCKING, away.home));
		Vec3 from = ground;
		for (int far = COMES_FROM; seen && far > 0; far -= 16) {
			BlockPos start = home.offset(level.getRandom().nextInt(9) - 4, HIGH, far + level.getRandom().nextInt(9) - 4);
			if (WildBird.isAwake(level, start)) {
				from = Vec3.atCenterOf(start).with(Direction.Axis.Y, level.getHeightmapPos(Heightmap.Types.MOTION_BLOCKING, start).getY() + HIGH);
				break;
			}
		}

		bird.setMale(away.male);
		bird.snapTo(from.x, from.y, from.z, 180.0F, 0.0F);
		level.addFreshEntity(bird);
		if (from != ground) {
			bird.returnTo(level, Vec3.atBottomCenterOf(home));
		}
	}
}
