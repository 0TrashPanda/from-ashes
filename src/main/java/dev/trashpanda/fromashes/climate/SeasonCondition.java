package dev.trashpanda.fromashes.climate;

import com.mojang.serialization.Codec;
import com.mojang.serialization.MapCodec;
import net.minecraft.world.level.storage.loot.LootContext;
import net.minecraft.world.level.storage.loot.ValidationContext;
import net.minecraft.world.level.storage.loot.predicates.LootItemCondition;
import org.jspecify.annotations.Nullable;

/** For loot tables: only in one season, such as acorns in autumn. */
record SeasonCondition(Season season) implements LootItemCondition {
	static final MapCodec<SeasonCondition> CODEC = Codec.STRING.xmap(Season::byId, Season::id).fieldOf("season").xmap(SeasonCondition::new, SeasonCondition::season);

	@Override
	public MapCodec<SeasonCondition> codec() {
		return CODEC;
	}

	@Override
	public @Nullable Boolean constantValue(final ConstantConditionEvaluationContext context) {
		return null;
	}

	@Override
	public void validate(final ValidationContext context) {
	}

	@Override
	public boolean test(final LootContext context) {
		return Seasons.now(context.getLevel()).season() == this.season;
	}
}
