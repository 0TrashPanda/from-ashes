package dev.trashpanda.fromashes.quarry;

import com.mojang.serialization.Codec;
import com.mojang.serialization.codecs.RecordCodecBuilder;
import dev.trashpanda.fromashes.core.Ashes;
import dev.trashpanda.fromashes.fire.Campfires;
import dev.trashpanda.fromashes.geology.GeologyBlocks;
import dev.trashpanda.fromashes.geology.RockVariety;
import dev.trashpanda.fromashes.refining.Extraction;
import dev.trashpanda.fromashes.refining.Shattered;
import dev.trashpanda.fromashes.thirst.Drinking;
import dev.trashpanda.fromashes.warmth.Warmth;
import net.fabricmc.fabric.api.attachment.v1.AttachmentRegistry;
import net.fabricmc.fabric.api.attachment.v1.AttachmentSyncPredicate;
import net.fabricmc.fabric.api.attachment.v1.AttachmentType;
import net.fabricmc.fabric.api.event.player.UseBlockCallback;
import net.minecraft.core.BlockPos;
import net.minecraft.core.particles.BlockParticleOption;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.network.chat.Component;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.tags.BlockTags;
import net.minecraft.util.RandomSource;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.CampfireBlock;
import net.minecraft.world.level.block.entity.CampfireBlockEntity;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.Vec3;
import org.jspecify.annotations.Nullable;

import java.util.List;

/**
 * A fire against natural rock heats it. After a quarter of a day it glows, and cold water cracks all of it at once. The campfire keeps the heat of the
 * rock around it, so nothing is stored in the rock itself.
 */
public final class FireSetting {
	/** Ticks of fire until the rock is hot enough. */
	public static final int HOT = 6_000;
	/** Hotter than that it does not get. So once the fire is out, there is a minute left. */
	private static final int MOST = 7_200;
	/** How {@link #stage} shows rock that is hot enough. */
	public static final int GLOWS = 3;
	private static final int RAIN_COOLS = 3;
	private static final int WATER_COOLS = 10;
	/** What a bowl of water takes from rock that is not hot enough yet. */
	private static final int SPLASH = 1_500;
	/** The longest that passes between two looks: a day and a night. */
	private static final int LONGEST_STEP = 24_000;

	private static final AttachmentType<Heat> HEAT = AttachmentRegistry.createPersistent(Ashes.id("rock_heat"), Heat.CODEC);
	/** Players see this one: from 0 for cold to {@link #GLOWS}. */
	private static final AttachmentType<Integer> STAGE = AttachmentRegistry.create(Ashes.id("rock_heat_stage"), builder -> builder
		.persistent(Codec.INT)
		.syncWith(ByteBufCodecs.VAR_INT.cast(), AttachmentSyncPredicate.all()));

	private FireSetting() {
	}

	static void register() {
		Campfires.watch(FireSetting::look);
		UseBlockCallback.EVENT.register(FireSetting::pour);
		// Rock keeps the heat for a while after the fire is out.
		Warmth.afterglow((level, pos, state) -> state.is(BlockTags.CAMPFIRES) && level.getBlockEntity(pos) instanceof CampfireBlockEntity campfire && stage(campfire) > 0);
	}

	/** How hot the rock around this fire is. Works on both sides. */
	public static int stage(final CampfireBlockEntity campfire) {
		return campfire.getAttachedOrElse(STAGE, 0);
	}

	/** As if a fire had burnt here for this long. */
	public static void heat(final CampfireBlockEntity campfire, final int ticks) {
		store(campfire, new Heat(Math.clamp(ticks, 0, MOST), campfire.getLevel().getOverworldClockTime()));
	}

	private static void look(final ServerLevel level, final BlockPos pos, final BlockState state, final CampfireBlockEntity campfire) {
		boolean lit = state.getValue(CampfireBlock.LIT);
		long now = level.getOverworldClockTime();
		Heat before = campfire.getAttachedOrElse(HEAT, Heat.COLD);
		if (!lit && before.ticks == 0) {
			return;
		}

		// A fire next to cold rock may have been lit only just now.
		int passed = before.ticks == 0 ? Campfires.STEP : (int) Math.clamp(now - before.clock, Campfires.STEP, LONGEST_STEP);
		HotRock rock = HotRock.around(level, pos, HotRock.REACH);
		if (rock.wet() && before.ticks >= HOT) {
			crack(level, pos, campfire, rock);
			return;
		}

		int change = rock.wet() ? -WATER_COOLS * passed : lit ? passed : level.isRainingAt(pos.above()) ? -RAIN_COOLS * passed : -passed;
		store(campfire, new Heat(rock.rocks().isEmpty() ? 0 : Math.clamp(before.ticks + change, 0, MOST), now));
		if (stage(campfire) > 0) {
			crackle(level, rock, stage(campfire));
		}
	}

	/** The hotter it is, the more often the rock ticks and spits small bits. */
	private static void crackle(final ServerLevel level, final HotRock rock, final int stage) {
		RandomSource random = level.getRandom();
		if (random.nextInt(7) >= 2 * stage) {
			return;
		}

		List<BlockPos> rocks = List.copyOf(rock.rocks());
		BlockPos pos = rocks.get(random.nextInt(rocks.size()));
		level.playSound(null, pos, SoundEvents.TURTLE_EGG_CRACK, SoundSource.BLOCKS, 0.25F + 0.15F * stage, 0.5F + 0.3F * random.nextFloat());
		level.sendParticles(new BlockParticleOption(ParticleTypes.BLOCK, level.getBlockState(pos)), pos.getX() + 0.5, pos.getY() + 0.5, pos.getZ() + 0.5, 6, 0.45, 0.45, 0.45, 0.0);
		if (stage == GLOWS) {
			level.sendParticles(ParticleTypes.SMOKE, pos.getX() + 0.5, pos.getY() + 0.5, pos.getZ() + 0.5, 4, 0.5, 0.5, 0.5, 0.0);
		}
	}

	private static InteractionResult pour(final Player player, final Level level, final InteractionHand hand, final BlockHitResult hit) {
		if (player.isSpectator() || !player.mayBuild() || !Drinking.holdsWater(player.getItemInHand(hand)) || !level.mayInteract(player, hit.getBlockPos())) {
			return InteractionResult.PASS;
		}

		CampfireBlockEntity campfire = heats(level, hit.getBlockPos());
		if (campfire == null) {
			return InteractionResult.PASS;
		}

		Drinking.pourOut(player, hand);
		if (level instanceof ServerLevel server) {
			BlockPos fire = campfire.getBlockPos();
			Heat heat = campfire.getAttachedOrElse(HEAT, Heat.COLD);
			server.playSound(null, hit.getBlockPos(), SoundEvents.BOTTLE_EMPTY, SoundSource.PLAYERS, 0.8F, 0.7F);
			if (heat.ticks >= HOT) {
				crack(server, fire, campfire, HotRock.around(level, fire, HotRock.REACH));
			} else {
				Vec3 at = hit.getLocation();
				server.playSound(null, hit.getBlockPos(), SoundEvents.FIRE_EXTINGUISH, SoundSource.BLOCKS, 0.4F, 1.6F);
				server.sendParticles(ParticleTypes.CLOUD, at.x, at.y, at.z, 6, 0.2, 0.1, 0.2, 0.02);
				store(campfire, new Heat(Math.max(0, heat.ticks - SPLASH), heat.clock));
				player.sendOverlayMessage(Component.translatable("message.from-ashes.quarry.not_hot"));
			}
		}

		return InteractionResult.SUCCESS;
	}

	/** The fire that keeps this rock hot, or that is here itself. If there are several, the hottest. */
	private static @Nullable CampfireBlockEntity heats(final Level level, final BlockPos rock) {
		CampfireBlockEntity hottest = null;
		int reach = HotRock.REACH;
		for (BlockPos pos : BlockPos.betweenClosed(rock.offset(-reach, -reach, -reach), rock.offset(reach, 0, reach))) {
			if (level.getBlockState(pos).is(BlockTags.CAMPFIRES) && level.getBlockEntity(pos) instanceof CampfireBlockEntity campfire && stage(campfire) > 0
				&& (hottest == null || stage(campfire) > stage(hottest)) && (pos.equals(rock) || HotRock.around(level, pos.immutable(), reach).rocks().contains(rock))) {
				hottest = campfire;
			}
		}

		return hottest;
	}

	private static void crack(final ServerLevel level, final BlockPos fire, final CampfireBlockEntity campfire, final HotRock rock) {
		store(campfire, Heat.COLD);
		RandomSource random = level.getRandom();
		for (BlockPos pos : rock.rocks()) {
			RockVariety variety = GeologyBlocks.untouched(level.getBlockState(pos));
			if (variety == null) {
				continue;
			}

			level.destroyBlock(pos, false);
			level.sendParticles(ParticleTypes.CLOUD, pos.getX() + 0.5, pos.getY() + 0.5, pos.getZ() + 0.5, 5, 0.4, 0.4, 0.4, 0.05);
			for (Extraction.Piece piece : Extraction.CRACKING.roll(variety, random)) {
				Block.popResource(level, pos, piece.stack());
				if (piece.shattered() != null) {
					Shattered.show(level, Vec3.atCenterOf(pos), piece.shattered());
				}
			}
		}

		level.playSound(null, fire, SoundEvents.GENERIC_EXPLODE.value(), SoundSource.BLOCKS, 0.7F, 1.6F);
		level.playSound(null, fire, SoundEvents.LAVA_EXTINGUISH, SoundSource.BLOCKS, 1.0F, 0.8F);
		BlockState state = level.getBlockState(fire);
		if (state.is(BlockTags.CAMPFIRES) && state.getValue(CampfireBlock.LIT)) {
			Campfires.putOut(level, fire, state, true);
		}
	}

	private static void store(final CampfireBlockEntity campfire, final Heat heat) {
		campfire.setAttached(HEAT, heat);
		int stage = Math.min(GLOWS, GLOWS * heat.ticks / HOT);
		if (stage(campfire) != stage) {
			campfire.setAttached(STAGE, stage);
		}
	}

	/**
	 * @param ticks of fire that are still in the rock
	 * @param clock the world's clock when that was right
	 */
	private record Heat(int ticks, long clock) {
		private static final Heat COLD = new Heat(0, 0);
		private static final Codec<Heat> CODEC = RecordCodecBuilder.create(instance -> instance.group(
			Codec.INT.fieldOf("ticks").forGetter(Heat::ticks),
			Codec.LONG.fieldOf("clock").forGetter(Heat::clock)
		).apply(instance, Heat::new));
	}
}
