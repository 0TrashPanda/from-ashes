package dev.trashpanda.fromashes.thoughts;

import com.mojang.serialization.Codec;
import com.mojang.serialization.codecs.RecordCodecBuilder;
import dev.trashpanda.fromashes.climate.Climate;
import dev.trashpanda.fromashes.climate.Seasons;
import dev.trashpanda.fromashes.growing.Foliage;
import dev.trashpanda.fromashes.thirst.Thirst;
import dev.trashpanda.fromashes.thirst.WaterQuality;
import dev.trashpanda.fromashes.warmth.Feeling;
import dev.trashpanda.fromashes.warmth.Warmth;
import net.minecraft.advancements.predicates.BlockPredicate;
import net.minecraft.advancements.predicates.MinMaxBounds;
import net.minecraft.advancements.triggers.SimpleCriterionTrigger;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Holder;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.tags.FluidTags;
import net.minecraft.util.StringRepresentable;
import net.minecraft.world.level.ClipContext;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.storage.loot.predicates.LootItemCondition;
import net.minecraft.world.phys.HitResult;
import net.minecraft.world.phys.Vec3;
import org.jspecify.annotations.Nullable;

import java.util.Arrays;
import java.util.List;
import java.util.Locale;
import java.util.Optional;

/** What a player sees and feels, once a second. Vanilla's triggers only know what a player has and does. */
public final class NoticeTrigger extends SimpleCriterionTrigger<NoticeTrigger.Instance> {
	/** Further away things are too small to wonder about. */
	private static final double SIGHT = 12.0;
	private static final Codec<Feeling.Level> FEELING = Codec.stringResolver(Feeling.Level::id,
		id -> Arrays.stream(Feeling.Level.values()).filter(level -> level.id().equals(id)).findFirst().orElse(null));

	@Override
	public Codec<Instance> codec() {
		return Instance.CODEC;
	}

	void trigger(final ServerPlayer player) {
		var listeners = player.getAdvancements().getTriggerMapForType(this);
		if (listeners == null || listeners.isEmpty()) {
			return;
		}

		ServerLevel level = player.level();
		BlockPos head = BlockPos.containing(player.getEyePosition());
		Senses senses = new Senses(level, blockInSight(player), Climate.temperature(level, head), Warmth.feeling(player).level(), Thirst.shown(player), level.isDarkOutside(), player.isSleeping());
		this.trigger(player, instance -> instance.matches(senses));
	}

	private static @Nullable BlockPos blockInSight(final ServerPlayer player) {
		Vec3 eyes = player.getEyePosition();
		var hit = player.level().clip(new ClipContext(eyes, eyes.add(player.getLookAngle().scale(SIGHT)), ClipContext.Block.OUTLINE, ClipContext.Fluid.ANY, player));
		return hit.getType() == HitResult.Type.BLOCK ? hit.getBlockPos() : null;
	}

	private record Senses(ServerLevel level, @Nullable BlockPos seen, float air, Feeling.Level feeling, int thirst, boolean dark, boolean asleep) {
	}

	/** How the leaves look that a player looks at. */
	public enum Leaves implements StringRepresentable {
		TURNING,
		BARE;

		public static final Codec<Leaves> CODEC = StringRepresentable.fromEnum(Leaves::values);

		private boolean at(final ServerLevel level, final BlockPos pos) {
			BlockState state = level.getBlockState(pos);
			if (!state.is(Foliage.SHEDS)) {
				return false;
			}

			Foliage foliage = Foliage.at(Seasons.now(level), pos);
			return this == BARE ? foliage.bare() : !foliage.bare() && foliage.turned() > 0.4F;
		}

		@Override
		public String getSerializedName() {
			return this.name().toLowerCase(Locale.ROOT);
		}
	}

	/**
	 * Everything that is given has to be true.
	 *
	 * @param air    degrees Celsius
	 * @param thirst 20 is not thirsty at all
	 * @param asleep vanilla only tells of beds that you wake up in after dying
	 */
	public record Instance(Optional<Holder<LootItemCondition>> player, Optional<BlockPredicate> seen, Optional<WaterQuality> water, Optional<Leaves> leaves,
		MinMaxBounds.Doubles air, List<Feeling.Level> feeling, MinMaxBounds.Ints thirst, Optional<Boolean> dark, Optional<Boolean> asleep) implements SimpleCriterionTrigger.SimpleInstance {
		static final Codec<Instance> CODEC = RecordCodecBuilder.create(instance -> instance.group(
			LootItemCondition.CODEC.optionalFieldOf("player").forGetter(Instance::player),
			BlockPredicate.CODEC.optionalFieldOf("looking_at").forGetter(Instance::seen),
			WaterQuality.CODEC.optionalFieldOf("water").forGetter(Instance::water),
			Leaves.CODEC.optionalFieldOf("leaves").forGetter(Instance::leaves),
			MinMaxBounds.Doubles.CODEC.optionalFieldOf("air", MinMaxBounds.Doubles.ANY).forGetter(Instance::air),
			FEELING.listOf().optionalFieldOf("feeling", List.of()).forGetter(Instance::feeling),
			MinMaxBounds.Ints.CODEC.optionalFieldOf("thirst", MinMaxBounds.Ints.ANY).forGetter(Instance::thirst),
			Codec.BOOL.optionalFieldOf("dark").forGetter(Instance::dark),
			Codec.BOOL.optionalFieldOf("asleep").forGetter(Instance::asleep)
		).apply(instance, Instance::new));

		private boolean matches(final Senses senses) {
			return this.air.matches(senses.air) && this.thirst.matches(senses.thirst) && (this.feeling.isEmpty() || this.feeling.contains(senses.feeling))
				&& (this.dark.isEmpty() || this.dark.get() == senses.dark) && (this.asleep.isEmpty() || this.asleep.get() == senses.asleep) && this.sees(senses.level, senses.seen);
		}

		private boolean sees(final ServerLevel level, final @Nullable BlockPos pos) {
			if (this.seen.isEmpty() && this.water.isEmpty() && this.leaves.isEmpty()) {
				return true;
			}

			return pos != null && (this.seen.isEmpty() || this.seen.get().matches(level, pos)) && (this.leaves.isEmpty() || this.leaves.get().at(level, pos))
				&& (this.water.isEmpty() || level.getFluidState(pos).is(FluidTags.WATER) && WaterQuality.at(level, pos, level.getFluidState(pos)) == this.water.get());
		}
	}
}
