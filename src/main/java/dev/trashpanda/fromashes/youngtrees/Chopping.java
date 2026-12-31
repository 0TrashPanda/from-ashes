package dev.trashpanda.fromashes.youngtrees;

import dev.trashpanda.fromashes.core.Ashes;
import dev.trashpanda.fromashes.core.BlockNoises;
import dev.trashpanda.fromashes.core.CuttingTools;
import dev.trashpanda.fromashes.core.Hints;
import net.fabricmc.fabric.api.attachment.v1.AttachmentRegistry;
import net.fabricmc.fabric.api.attachment.v1.AttachmentType;
import net.minecraft.advancements.AdvancementHolder;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.particles.BlockParticleOption;
import net.minecraft.core.particles.ParticleTypes;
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
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.LevelEvent;
import net.minecraft.world.level.block.state.BlockState;

import java.util.List;

/**
 * The work on a young tree, stroke by stroke: cut its foot, take off the branches, peel it if you want, cut it into poles.
 * Every finished step is a state of the block, so anybody can go on with it later. Only the strokes since then belong to the player.
 */
public final class Chopping {
	private static final TagKey<Item> AXES = Ashes.itemTag("splits_wood");
	private static final AttachmentType<Job> JOB = AttachmentRegistry.create(Ashes.id("chopping"));
	private static final AttachmentType<Hold> HOLD = AttachmentRegistry.create(Ashes.id("chopping_hold"));
	/** Where the notch is, above the ground. */
	public static final float NOTCH = 0.4F;
	/** In ticks. Whoever stops for so long let go of the button. */
	private static final int LETS_GO = 6;

	/**
	 * @param step what the block looked like. A change begins the count again
	 * @param next when the arm is ready
	 */
	private record Job(BlockPos at, BlockState step, int done, long next) {
	}

	/** Which tree somebody is hitting without a break. Known on both sides, each for itself. */
	private record Hold(BlockPos foot, long last) {
	}

	private Chopping() {
	}

	static boolean isSharp(final ItemStack held) {
		return held.is(CuttingTools.TAG) || held.is(AXES);
	}

	/** Hitting it is work as well. For as long as the button is held this is called again and again. */
	static InteractionResult hit(final Player player, final Level level, final InteractionHand hand, final BlockPos pos, final Direction side) {
		BlockState state = level.getBlockState(pos);
		boolean stands = state.is(YoungTrees.TRUNK) && state.getValue(YoungTrunkBlock.PART) != Part.STUMP;
		if (player.isCreative() || player.isSpectator() || !state.is(YoungTrees.TRUNK) && !state.is(YoungTrees.FELLED) && !state.is(YoungTrees.LEANING)) {
			return InteractionResult.PASS;
		}

		if (state.is(YoungTrees.TRUNK)) {
			BlockPos foot = YoungTrees.foot(level, pos);
			Hold hold = player.getAttached(HOLD);
			long now = level.getGameTime();
			boolean holdsOn = hold != null && hold.foot.equals(foot) && now - hold.last <= LETS_GO;
			// The tree just fell and the arm is still going. That should not tear out the stump, which the next tree comes from.
			if (!stands && !holdsOn) {
				return InteractionResult.PASS;
			}

			player.setAttached(HOLD, new Hold(foot, now));
			if (!stands) {
				return InteractionResult.SUCCESS;
			}
		}

		if (player instanceof ServerPlayer worker) {
			work(worker, pos);
		}

		return InteractionResult.SUCCESS;
	}

	static void work(final ServerPlayer player, final BlockPos pos) {
		ServerLevel level = player.level();
		Job job = player.getAttached(JOB);
		if (job != null && level.getGameTime() < job.next || !player.mayBuild() || !level.mayInteract(player, pos)) {
			return;
		}

		BlockState state = level.getBlockState(pos);
		if (state.is(YoungTrees.FELLED)) {
			dress(player, new Flat(level, pos, state, FelledTrunkBlock.isLoose(level, pos, state)));
		} else if (LeaningTreeBlock.at(level, pos) instanceof LeaningTreeBlockEntity block && block.piece() >= 0) {
			dress(player, new Leaning(level, pos, block.tree(), block.piece()));
		} else if (state.is(YoungTrees.TRUNK)) {
			fell(level, player, YoungTrees.foot(level, pos));
		}
	}

	/** Returns whether this stroke finishes the step. */
	private static boolean stroke(final ServerPlayer player, final BlockPos at, final BlockState step, final int strength, final int needed, final int rest) {
		Job job = player.getAttached(JOB);
		int done = strength + (job != null && job.at.equals(at) && job.step == step ? job.done : 0);
		boolean finished = done >= needed;
		pause(player, at, step, finished ? 0 : done, finished ? rest : 0);
		return finished;
	}

	private static void pause(final ServerPlayer player, final BlockPos at, final BlockState step, final int done, final int rest) {
		player.setAttached(JOB, new Job(at, step, done, player.level().getGameTime() + Labour.TICKS_PER_STROKE - 1 + rest));
	}

	private static int strength(final ItemStack held) {
		return held.is(AXES) ? Labour.AXE : Labour.EDGE;
	}

	private static void fell(final ServerLevel level, final ServerPlayer player, final BlockPos foot) {
		BlockState state = level.getBlockState(foot);
		if (state.getValue(YoungTrunkBlock.PART) != Part.FOOT) {
			return;
		}

		YoungTree kind = state.getValue(YoungTrunkBlock.KIND);
		List<BlockPos> trunk = YoungTrees.trunk(level, foot, kind);
		ItemStack held = player.getMainHandItem();
		Strain deeper = state.getValue(YoungTrunkBlock.STRAIN).deeper();
		if (!isSharp(held)) {
			pause(player, foot, state, 0, 0);
			if (deeper == null && held.isEmpty()) {
				// It only hangs on a few splinters. A push will do.
				YoungTrees.topple(level, trunk, kind, player.getDirection());
				return;
			}

			YoungTrees.bend(level, trunk, kind, player.getDirection());
			Hints.say(player, "young_tree.bends");
			think(player);
			return;
		}

		chips(level, foot, state, NOTCH);
		boolean through = stroke(player, foot, state, strength(held), Labour.notch(trunk.size()), 0);
		boolean falls = through && deeper == null;
		CuttingTools.stroke(held, player, falls);
		if (falls) {
			YoungTrees.topple(level, trunk, kind, player.getDirection());
		} else if (through) {
			level.setBlock(foot, state.setValue(YoungTrunkBlock.STRAIN, deeper), Block.UPDATE_ALL);
			level.playSound(null, foot, SoundEvents.AXE_SCRAPE, SoundSource.BLOCKS, 0.6F, 0.8F);
		}
	}

	/** One piece of a tree that lies there, flat or not. */
	private interface Lying {
		ServerLevel level();

		BlockPos pos();

		/** As it is on flat ground. */
		BlockState state();

		/** Nothing has to be cut any more. */
		boolean loose();

		void become(Trim trim);

		void goes();
	}

	private record Flat(ServerLevel level, BlockPos pos, BlockState state, boolean loose) implements Lying {
		@Override
		public void become(final Trim trim) {
			this.level.setBlock(this.pos, this.state.setValue(FelledTrunkBlock.TRIM, trim), Block.UPDATE_ALL);
		}

		@Override
		public void goes() {
			this.level.setBlock(this.pos, Blocks.AIR.defaultBlockState(), Block.UPDATE_ALL);
		}
	}

	private record Leaning(ServerLevel level, BlockPos pos, LeaningTree tree, int piece) implements Lying {
		@Override
		public BlockState state() {
			return this.tree.flat(this.piece);
		}

		@Override
		public boolean loose() {
			return this.tree.pieces().size() == 1;
		}

		@Override
		public void become(final Trim trim) {
			LeaningTreeBlock.dress(this.level, this.tree, this.piece, trim);
		}

		/** What is left on both sides comes to rest by itself. */
		@Override
		public void goes() {
			LeaningTreeBlock.lose(this.level, this.tree, 1 << this.piece);
		}
	}

	private static void dress(final ServerPlayer player, final Lying piece) {
		ServerLevel level = piece.level();
		BlockPos pos = piece.pos();
		BlockState state = piece.state();
		ItemStack held = player.getMainHandItem();
		Trim trim = state.getValue(FelledTrunkBlock.TRIM);
		boolean bare = trim != Trim.BRANCHES;
		boolean loose = bare && piece.loose();
		if (held.isEmpty() && bare) {
			if (loose && (trim.isPeeled() || state.getValue(FelledTrunkBlock.PART) == Part.TOP)) {
				pause(player, pos, state, 0, 0);
				take(piece);
			} else {
				peel(player, piece);
			}

			return;
		}

		if (!isSharp(held)) {
			pause(player, pos, state, 0, 0);
			Hints.say(player, trim == Trim.BRANCHES ? "young_tree.branches" : "young_tree.cut");
			return;
		}

		chips(level, pos, state, 0.2F);
		if (loose) {
			pause(player, pos, state, 0, Labour.REST);
			CuttingTools.stroke(held, player, false);
			take(piece);
			return;
		}

		if (trim == Trim.BRANCHES) {
			boolean off = stroke(player, pos, state, strength(held), Labour.BRANCHES, Labour.REST);
			CuttingTools.stroke(held, player, false);
			if (off) {
				BlockNoises.place(level, pos, state.getValue(FelledTrunkBlock.KIND).leaves(), 0.8F, 0.8F);
				FelledTrunkBlock.branches(state, level.getRandom()).forEach(stack -> Block.popResource(level, pos, stack));
				piece.become(Trim.BARE);
				Hints.say(player, state.getValue(FelledTrunkBlock.PART) == Part.TOP ? "young_tree.cut" : "young_tree.bare");
			}

			return;
		}

		boolean through = stroke(player, pos, state, strength(held), Labour.CUT, trim.isCut() ? Labour.REST : 0);
		CuttingTools.stroke(held, player, through && trim.isCut());
		if (through && trim.isCut()) {
			take(piece);
		} else if (through) {
			piece.become(trim.cut());
		}
	}

	private static void take(final Lying piece) {
		piece.level().levelEvent(LevelEvent.PARTICLES_DESTROY_BLOCK, piece.pos(), Block.getId(piece.state()));
		piece.goes();
		Block.popResource(piece.level(), piece.pos(), new ItemStack(YoungTrees.POLE));
	}

	/** Fresh bark comes off in strips once there is an end to pull at. */
	private static void peel(final ServerPlayer player, final Lying piece) {
		ServerLevel level = piece.level();
		BlockPos pos = piece.pos();
		BlockState state = piece.state();
		Trim trim = state.getValue(FelledTrunkBlock.TRIM);
		boolean thin = state.getValue(FelledTrunkBlock.PART) == Part.TOP;
		if (trim.isPeeled() || thin) {
			pause(player, pos, state, 0, 0);
			Hints.say(player, trim.isPeeled() ? "young_tree.cut" : "young_tree.thin_bark");
			return;
		}

		level.playSound(null, pos, SoundEvents.AXE_SCRAPE, SoundSource.BLOCKS, 0.4F, 1.2F + 0.2F * level.getRandom().nextFloat());
		if (stroke(player, pos, state, 1, Labour.BARK, 0)) {
			Block.popResource(level, pos, new ItemStack(state.getValue(FelledTrunkBlock.KIND).bark()));
			piece.become(trim.peel());
		}
	}

	/** Pale wood flies about. */
	private static void chips(final ServerLevel level, final BlockPos pos, final BlockState state, final float height) {
		BlockNoises.hit(level, pos, state, 0.8F, 0.9F + 0.2F * level.getRandom().nextFloat());
		level.sendParticles(new BlockParticleOption(ParticleTypes.BLOCK, YoungTrees.POLES.defaultBlockState()), pos.getX() + 0.5, pos.getY() + height, pos.getZ() + 0.5, 5, 0.15, 0.05, 0.15, 0.05);
	}

	/** No trigger of vanilla knows about this. The thought waits for its turn like every other. */
	private static void think(final ServerPlayer player) {
		AdvancementHolder thought = player.level().getServer().getAdvancements().get(Ashes.id("thought/young_tree"));
		if (thought != null && !player.getAdvancements().getOrStartProgress(thought).isDone()) {
			player.getAdvancements().award(thought, "noticed");
		}
	}
}
