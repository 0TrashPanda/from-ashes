package dev.trashpanda.fromashes.regrowth;

import com.mojang.serialization.Codec;
import com.mojang.serialization.codecs.RecordCodecBuilder;
import dev.trashpanda.fromashes.core.Ashes;
import dev.trashpanda.fromashes.trunks.LivingWood;
import dev.trashpanda.fromashes.trunks.Quarter;
import dev.trashpanda.fromashes.trunks.TrunkBlock;
import dev.trashpanda.fromashes.trunks.Trunks;
import dev.trashpanda.fromashes.youngtrees.YoungTree;
import dev.trashpanda.fromashes.youngtrees.YoungTrees;
import dev.trashpanda.fromashes.youngtrees.YoungTrunkBlock;
import net.fabricmc.fabric.api.attachment.v1.AttachmentRegistry;
import net.fabricmc.fabric.api.attachment.v1.AttachmentType;
import net.minecraft.core.BlockPos;
import net.minecraft.core.SectionPos;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.tags.BlockTags;
import net.minecraft.util.StringRepresentable;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.LeavesBlock;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.chunk.LevelChunk;
import net.minecraft.world.level.levelgen.Heightmap;
import org.jspecify.annotations.Nullable;

import java.util.ArrayList;
import java.util.List;
import java.util.Objects;
import java.util.function.UnaryOperator;

/**
 * The trees of one chunk. Those that stood there when the world was new are the most that ever grow there by themselves: a tree that is gone
 * keeps its place in the list, and nothing but a dug out stump takes it off.
 *
 * @param seen    until when everything that grew has been worked out
 * @param wild    one for each tree that nature has here, standing or not
 * @param planted trees that somebody planted. They take the room of a wild one, and nothing replaces them
 */
record Grove(long seen, List<Tree> wild, List<Tree> planted) {
	private static final Codec<Grove> CODEC = RecordCodecBuilder.create(fields -> fields.group(
		Codec.LONG.fieldOf("seen").forGetter(Grove::seen),
		Tree.CODEC.listOf().fieldOf("wild").forGetter(Grove::wild),
		Tree.CODEC.listOf().fieldOf("planted").forGetter(Grove::planted)
	).apply(fields, Grove::new));
	private static final AttachmentType<Grove> HERE = AttachmentRegistry.createPersistent(Ashes.id("grove"), CODEC);

	/** The longest way down from a crown to the ground. */
	private static final int TALLEST = 48;

	/**
	 * @param foot  the lowest block of its trunk. Of a great tree the one in the north-west
	 * @param great its trunk is two blocks wide
	 */
	record Tree(BlockPos foot, YoungTree kind, boolean great) {
		private static final Codec<Tree> CODEC = RecordCodecBuilder.create(fields -> fields.group(
			BlockPos.CODEC.fieldOf("foot").forGetter(Tree::foot),
			StringRepresentable.fromEnum(YoungTree::values).fieldOf("kind").forGetter(Tree::kind),
			Codec.BOOL.optionalFieldOf("great", false).forGetter(Tree::great)
		).apply(fields, Tree::new));

		List<BlockPos> feet() {
			return this.great ? List.of(this.foot, this.foot.east(), this.foot.south(), this.foot.east().south()) : List.of(this.foot);
		}

		/** Young or tall. The stump of a young one that rots is no tree any more. */
		boolean stands(final ServerLevel level) {
			return this.feet().stream().map(pos -> at(level, pos)).anyMatch(state -> Trunks.is(state) || YoungTrunkBlock.lives(state));
		}

		boolean isTall(final ServerLevel level) {
			return this.feet().stream().anyMatch(pos -> Trunks.is(at(level, pos)));
		}

		Tree movedTo(final BlockPos pos) {
			return new Tree(pos, this.kind, this.great);
		}
	}

	/** What is saved with a chunk must be known before the first chunk is read, or it is thrown away. */
	static void register() {
	}

	static @Nullable Grove known(final LevelChunk chunk) {
		return chunk.getAttached(HERE);
	}

	/** What nature has here is what is found the first time anybody asks. */
	static Grove of(final ServerLevel level, final LevelChunk chunk) {
		Grove known = known(chunk);
		return known != null ? known : keep(chunk, new Grove(level.getOverworldClockTime(), survey(level, chunk), List.of()));
	}

	static Grove keep(final LevelChunk chunk, final Grove grove) {
		chunk.setAttached(HERE, grove);
		return grove;
	}

	static void forget(final LevelChunk chunk) {
		chunk.removeAttached(HERE);
	}

	Grove seenAt(final long clock) {
		return new Grove(clock, this.wild, this.planted);
	}

	private static List<Tree> change(final List<Tree> trees, final UnaryOperator<@Nullable Tree> how) {
		return trees.stream().<@Nullable Tree>map(how).filter(Objects::nonNull).toList();
	}

	Grove replace(final Tree old, final Tree now) {
		return new Grove(this.seen, change(this.wild, tree -> tree == old ? now : tree), this.planted);
	}

	Grove plant(final Tree tree) {
		List<Tree> all = new ArrayList<>(this.planted);
		all.removeIf(old -> old.foot.equals(tree.foot));
		all.add(tree);
		return new Grove(this.seen, this.wild, List.copyOf(all));
	}

	private Grove without(final Tree cleared) {
		return new Grove(this.seen, change(this.wild, tree -> tree == cleared ? null : tree), change(this.planted, tree -> tree == cleared ? null : tree));
	}

	/** A stump is out. With the last one of a tree the ground is clear for good. */
	static void dugOut(final ServerLevel level, final BlockPos stump) {
		Tree tree = find(level, stump);
		if (tree != null && tree.feet().stream().map(pos -> at(level, pos)).noneMatch(state -> isWood(state) || state.is(Regrowth.STUMP))) {
			LevelChunk chunk = level.getChunkAt(tree.foot);
			keep(chunk, of(level, chunk).without(tree));
		}
	}

	/** The tree that has or had this block as a foot. */
	static @Nullable Tree find(final ServerLevel level, final BlockPos foot) {
		for (int x = 0; x >= -1; x--) {
			for (int z = 0; z >= -1; z--) {
				Grove grove = of(level, level.getChunkAt(foot.offset(x, 0, z)));
				for (List<Tree> trees : List.of(grove.wild, grove.planted)) {
					for (Tree tree : trees) {
						if (tree.feet().contains(foot)) {
							return tree;
						}
					}
				}
			}
		}

		return null;
	}

	/** Never loads anything. What is not there is air. */
	static BlockState at(final ServerLevel level, final BlockPos pos) {
		LevelChunk chunk = level.getChunkSource().getChunkNow(SectionPos.blockToSectionCoord(pos.getX()), SectionPos.blockToSectionCoord(pos.getZ()));
		return chunk == null ? Blocks.AIR.defaultBlockState() : chunk.getBlockState(pos);
	}

	private static boolean isWood(final BlockState state) {
		return Trunks.is(state) || state.is(YoungTrees.TRUNK);
	}

	/** Finds every trunk that grows out of the ground. What somebody builds is of logs, and those are other blocks. */
	static List<Tree> survey(final ServerLevel level, final LevelChunk chunk) {
		List<Tree> trees = new ArrayList<>();
		BlockPos.MutableBlockPos pos = new BlockPos.MutableBlockPos();
		for (int x = 0; x < 16; x++) {
			for (int z = 0; z < 16; z++) {
				int top = chunk.getHeight(Heightmap.Types.MOTION_BLOCKING_NO_LEAVES, x, z);
				pos.set(chunk.getPos().getBlockX(x), top, chunk.getPos().getBlockZ(z));
				// A young tree is too thin for the height map to know it.
				BlockState above = chunk.getBlockState(pos.setY(top + 1));
				if (!isWood(above) && !isWood(chunk.getBlockState(pos.setY(top)))) {
					continue;
				}

				for (int y = top; y > top - TALLEST; y--) {
					BlockState state = chunk.getBlockState(pos.setY(y));
					if ((state.isSolidRender() || state.is(BlockTags.BLOCKS_MOTION_NO_LEAVES)) && !isWood(state) && !(state.getBlock() instanceof LeavesBlock)) {
						Tree tree = tree(pos.above(), above);
						if (tree != null) {
							trees.add(tree);
						}

						break;
					}

					above = state;
				}
			}
		}

		return List.copyOf(trees);
	}

	private static @Nullable Tree tree(final BlockPos foot, final BlockState wood) {
		if (wood.is(YoungTrees.TRUNK)) {
			return new Tree(foot, wood.getValue(YoungTrunkBlock.KIND), false);
		}

		if (!Trunks.is(wood)) {
			return null;
		}

		Quarter quarter = wood.getValueOrElse(TrunkBlock.QUARTER, Quarter.WHOLE);
		// A great one is counted at its corner.
		return quarter == Quarter.WHOLE || quarter == Quarter.NORTH_WEST ? new Tree(foot, wood.getValue(LivingWood.KIND), quarter != Quarter.WHOLE) : null;
	}
}
