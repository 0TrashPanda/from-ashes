package dev.trashpanda.fromashes.quarry;

import dev.trashpanda.fromashes.core.Ashes;
import dev.trashpanda.fromashes.core.BlockNoises;
import dev.trashpanda.fromashes.geology.GeologyBlocks;
import dev.trashpanda.fromashes.geology.Rock;
import dev.trashpanda.fromashes.geology.RockVariety;
import dev.trashpanda.fromashes.masonry.Form;
import dev.trashpanda.fromashes.masonry.Masonry;
import dev.trashpanda.fromashes.refining.Extraction;
import net.fabricmc.fabric.api.attachment.v1.AttachmentRegistry;
import net.fabricmc.fabric.api.attachment.v1.AttachmentType;
import net.fabricmc.fabric.api.event.player.UseBlockCallback;
import net.minecraft.core.BlockPos;
import net.minecraft.core.particles.BlockParticleOption;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.tags.TagKey;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.LevelEvent;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.Vec3;
import org.jspecify.annotations.Nullable;

/** A chisel in one hand, something to hit it with in the other. Loosens natural rock without a loss, and carves a figure in a polished block. */
public final class Chiselling {
	/** Anything with a point that is hard enough. */
	private static final TagKey<Item> CHISELS = Ashes.itemTag("chisels");
	/** The ones among them that splinter soon. */
	private static final TagKey<Item> BRITTLE = Ashes.itemTag("brittle_chisels");
	private static final TagKey<Item> HAMMERS = Ashes.itemTag("hammerstones");
	private static final AttachmentType<Work> WORK = AttachmentRegistry.create(Ashes.id("chiselling"));

	/** Compared to digging with the same hammer. */
	private static final float SLOWER = 3.0F;
	/** Vanilla takes this many ticks for each point of hardness, divided by the speed of the tool. */
	private static final float TICKS = 30.0F;
	/** Ticks between two blows while you hold use. */
	private static final int BLOW = 4;
	private static final int CARVING_BLOWS = 15;
	/** After this long the cracks are gone and you start over. The client forgets them then too. */
	private static final int FORGOTTEN = 400;
	/** How often something without durability breaks, for each block. */
	private static final float BREAKS = 0.1F;
	private static final float BRITTLE_BREAKS = 0.35F;

	private Chiselling() {
	}

	static void register() {
		UseBlockCallback.EVENT.register(Chiselling::use);
	}

	private static InteractionResult use(final Player player, final Level level, final InteractionHand hand, final BlockHitResult hit) {
		InteractionHand chisel = chiselHand(player);
		if (hand != InteractionHand.MAIN_HAND || chisel == null || player.isSpectator() || !player.mayBuild()) {
			return InteractionResult.PASS;
		}

		BlockPos pos = hit.getBlockPos();
		BlockState state = level.getBlockState(pos);
		if (GeologyBlocks.variety(state) == null && carved(state) == null || !level.mayInteract(player, pos)) {
			return InteractionResult.PASS;
		}

		if (player instanceof ServerPlayer mason) {
			blow(mason, chisel, pos, state, hit.getLocation());
		}

		return InteractionResult.SUCCESS;
	}

	/** The hand with the chisel if the other holds a hammer, or null. */
	private static @Nullable InteractionHand chiselHand(final Player player) {
		if (player.getOffhandItem().is(CHISELS) && player.getMainHandItem().is(HAMMERS)) {
			return InteractionHand.OFF_HAND;
		}

		return player.getMainHandItem().is(CHISELS) && player.getOffhandItem().is(HAMMERS) ? InteractionHand.MAIN_HAND : null;
	}

	private static @Nullable Block carved(final BlockState state) {
		for (Rock rock : Rock.values()) {
			if (state.is(Masonry.block(rock, Form.POLISHED))) {
				return Masonry.block(rock, Form.CHISELED);
			}
		}

		return null;
	}

	/** How many blows loosen a block. The same hammer digs three times as fast. */
	public static int blows(final Level level, final BlockPos pos, final BlockState state, final ItemStack hammer) {
		return Math.max(1, Math.round(SLOWER * TICKS * state.getDestroySpeed(level, pos) / hammer.getDestroySpeed(state) / BLOW));
	}

	private static void blow(final ServerPlayer player, final InteractionHand chiselHand, final BlockPos pos, final BlockState state, final Vec3 at) {
		ServerLevel level = player.level();
		long now = level.getGameTime();
		Work before = player.getAttachedOrElse(WORK, Work.NONE);
		// A little early is fine: packets do not arrive evenly.
		if (now >= before.last && now - before.last < BLOW - 1) {
			return;
		}

		InteractionHand hammerHand = chiselHand == InteractionHand.MAIN_HAND ? InteractionHand.OFF_HAND : InteractionHand.MAIN_HAND;
		ItemStack hammer = player.getItemInHand(hammerHand);
		Block carved = carved(state);
		boolean goesOn = before.pos.equals(pos) && now >= before.last && now - before.last <= FORGOTTEN;
		if (!goesOn) {
			level.destroyBlockProgress(cracks(player), before.pos, -1);
		}

		BlockNoises.hit(level, pos, state, 0.8F, 1.3F + 0.3F * level.getRandom().nextFloat());
		level.sendParticles(new BlockParticleOption(ParticleTypes.BLOCK, state), at.x, at.y, at.z, 3, 0.05, 0.05, 0.05, 0.0);
		int needed = carved != null ? CARVING_BLOWS : blows(level, pos, state, hammer);
		int done = goesOn ? before.done + 1 : 1;
		if (done < needed) {
			player.setAttached(WORK, new Work(pos.immutable(), done, now));
			level.destroyBlockProgress(cracks(player), pos, 10 * done / needed);
			return;
		}

		player.setAttached(WORK, new Work(pos.immutable(), 0, now));
		level.destroyBlockProgress(cracks(player), pos, -1);
		RockVariety variety = GeologyBlocks.variety(state);
		if (variety == null) {
			level.levelEvent(null, LevelEvent.PARTICLES_DESTROY_BLOCK, pos, Block.getId(state));
			level.setBlock(pos, carved.defaultBlockState(), Block.UPDATE_ALL);
		} else {
			level.destroyBlock(pos, false, player);
			if (!player.hasInfiniteMaterials()) {
				Extraction.CHISELLING.roll(variety, level.getRandom()).forEach(piece -> Block.popResource(level, pos, piece.stack()));
			}
		}

		if (hammer.isDamageableItem()) {
			hammer.hurtAndBreak(1, player, hammerHand.asEquipmentSlot());
		}

		wear(level, player, player.getItemInHand(chiselHand), chiselHand);
	}

	private static void wear(final ServerLevel level, final ServerPlayer player, final ItemStack chisel, final InteractionHand hand) {
		if (chisel.isDamageableItem()) {
			chisel.hurtAndBreak(1, player, hand.asEquipmentSlot());
		} else if (!player.hasInfiniteMaterials() && level.getRandom().nextFloat() < (chisel.is(BRITTLE) ? BRITTLE_BREAKS : BREAKS)) {
			chisel.consume(1, player);
			level.playSound(null, player.blockPosition(), SoundEvents.ITEM_BREAK.value(), SoundSource.PLAYERS, 0.6F, 1.2F);
			player.sendOverlayMessage(Component.translatable("message.from-ashes.quarry.chisel_broke"));
		}
	}

	/** Not the player's own number, because the game does not send players the cracks they make themselves. */
	private static int cracks(final Player player) {
		return -1 - player.getId();
	}

	/** @param last game time of the last blow */
	private record Work(BlockPos pos, int done, long last) {
		private static final Work NONE = new Work(BlockPos.ZERO, 0, -1_000_000L);
	}
}
