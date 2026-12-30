package dev.trashpanda.fromashes.fire;

import dev.trashpanda.fromashes.core.Ashes;
import dev.trashpanda.fromashes.core.AshesConfig;
import dev.trashpanda.fromashes.core.FireStates;
import dev.trashpanda.fromashes.core.Rough;
import dev.trashpanda.fromashes.weather.LocalWeather;
import dev.trashpanda.fromashes.weather.Sky;
import net.fabricmc.fabric.api.attachment.v1.AttachmentRegistry;
import net.fabricmc.fabric.api.attachment.v1.AttachmentType;
import net.minecraft.core.BlockPos;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.Identifier;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.tags.ItemTags;
import net.minecraft.tags.TagKey;
import net.minecraft.util.Prediction;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.ChunkPos;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.CampfireBlock;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.entity.CampfireBlockEntity;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.gameevent.GameEvent;
import net.minecraft.world.phys.shapes.VoxelShape;
import org.jspecify.annotations.Nullable;

import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.stream.Stream;

/** Vanilla's campfire, but it is laid piece by piece, burns what lies in it, and goes out. The {@link Pile} decides; the block only shows it. */
public final class Campfires {
	public static final TagKey<Item> TINDER = Ashes.itemTag("tinder");
	/** The first spark is as good as the third in ordinary tinder. */
	static final TagKey<Item> QUICK_TINDER = Ashes.itemTag("quick_tinder");
	/** Fuel without the shape of wood. */
	private static final TagKey<Item> LUMPS = Ashes.itemTag("burns_as_lump");

	/** Earth, and vessels that may hold water. */
	private static final TagKey<Item> ENDS_EMBERS = Ashes.itemTag("ends_embers");
	/** Fuel without flames and smoke. */
	private static final TagKey<Item> BURNS_CLEAN = Ashes.itemTag("burns_clean");

	/** How long things burn, in ticks. The first match counts. */
	private static final Map<TagKey<Item>, Integer> FUEL = new LinkedHashMap<>();
	private static final int THIN_AS_A_STICK = 500;
	private static final AttachmentType<Pile> PILE = AttachmentRegistry.createPersistent(Ashes.id("fire_pile"), Pile.CODEC);
	/** So that holding use is breathing, not a gale. */
	private static final AttachmentType<Long> LAST_BREATH = AttachmentRegistry.create(Ashes.id("last_breath"));
	private static final int BREATH_TAKES = 10;
	/** Ticks between two looks at a fire. */
	public static final int STEP = 20;
	/** Steps in heavy rain before a fire drowns, on average, for each size it has. A drizzle only makes it small and hungry. */
	private static final int RAIN_DROWNS = 30;
	/** Time to add wood. */
	private static final int ALMOST_OUT = 900;
	/** Half a minute, just enough to fetch some wood. */
	private static final int DIES_DOWN = 600;
	private static final int THREE_LOGS = 30_300;
	/** What lies in a fire that nobody laid. */
	private static final Identifier PLAIN_TINDER = Ashes.id("plant_fibre");
	private static final float CHARRED_LOG_IS_CHARCOAL = 1.0F / 3.0F;

	/** For each height in sixteenths of a block. What is low is also narrow. */
	private static final VoxelShape[] SHAPES = Stream.iterate(1, height -> height <= 10, height -> height + 1)
		.map(height -> Block.column(height < 3 ? 10.0 : height < 7 ? 12.0 : 16.0, 0.0, height)).toArray(VoxelShape[]::new);

	private static final List<Watcher> WATCHERS = new ArrayList<>();

	static {
		FUEL.put(Ashes.itemTag("fuel/minutes_10"), 12_000);
		// Heavy wood burns longer than light wood.
		FUEL.put(Ashes.itemTag("fuel/minutes_8"), 9_600);
		FUEL.put(Ashes.itemTag("fuel/minutes_5"), 6_000);
		FUEL.put(Ashes.itemTag("fuel/minutes_1"), 1_500);
		FUEL.put(Ashes.itemTag("fuel/seconds_25"), THIN_AS_A_STICK);
	}

	private Campfires() {
	}

	public static int fuelOf(final ItemStack stack) {
		return FUEL.entrySet().stream().filter(entry -> stack.is(entry.getKey())).findFirst().map(Map.Entry::getValue).orElse(0);
	}

	/** The part of a fire that it would become, or null for what does not belong in one. */
	static Pile.@Nullable Kind kindOf(final ItemStack stack) {
		if (stack.is(TINDER)) {
			return Pile.Kind.TINDER;
		}

		int fuel = fuelOf(stack);
		return fuel == 0 ? null : fuel <= THIN_AS_A_STICK ? Pile.Kind.KINDLING : stack.is(LUMPS) ? Pile.Kind.LUMP
			: stack.is(ItemTags.LOGS) ? Pile.Kind.LOG : Pile.Kind.THIN;
	}

	/** Whether a fire this close is about to go out. */
	public static boolean diesDownNear(final ServerLevel level, final BlockPos pos, final int distance) {
		return ChunkPos.rangeClosed(ChunkPos.containing(pos.offset(-distance, 0, -distance)), ChunkPos.containing(pos.offset(distance, 0, distance)))
			.map(chunk -> level.getChunkSource().getChunkNow(chunk.x(), chunk.z()))
			.filter(Objects::nonNull)
			.flatMap(chunk -> chunk.getBlockEntities().values().stream())
			.anyMatch(entity -> entity instanceof CampfireBlockEntity campfire && campfire.getBlockPos().closerThan(pos, distance)
				&& campfire.getBlockState().getValue(CampfireBlock.LIT) && AshesConfig.get().firesBurnOut && pile(campfire).lasts() < DIES_DOWN);
	}

	/** Lets another module follow what every campfire does to the things around it. */
	public static void watch(final Watcher watcher) {
		WATCHERS.add(watcher);
	}

	/** Ticks of fuel that lie in it. */
	public static int fuel(final CampfireBlockEntity campfire) {
		return pile(campfire).fuel();
	}

	/** Lays it out anew, with sticks and logs that burn this long one after the other. */
	public static void setFuel(final CampfireBlockEntity campfire, final int fuel) {
		boolean lit = campfire.getBlockState().getValue(CampfireBlock.LIT);
		store(campfire, Pile.ofItself(PLAIN_TINDER, fuel, lit, clock(campfire)));
	}

	/** What lies in it now. Others put fires out and light them too, and only change the block: a shovel, a burning arrow, a command. */
	public static Pile pile(final CampfireBlockEntity campfire) {
		Pile pile = stored(campfire);
		boolean lit = campfire.getBlockState().getValue(CampfireBlock.LIT);
		return lit == pile.isLit() ? pile : lit ? pile.ablaze() : pile.doused(0, false);
	}

	private static Pile stored(final CampfireBlockEntity campfire) {
		Pile pile = campfire.getAttached(PILE);
		return pile != null ? pile : Pile.ofItself(PLAIN_TINDER, THREE_LOGS, campfire.getBlockState().getValue(CampfireBlock.LIT), clock(campfire));
	}

	/** How it looks, or null when this side does not know yet. */
	public static @Nullable Look look(final @Nullable BlockEntity entity) {
		if (!(entity instanceof Look.Holder holder) || !(entity instanceof CampfireBlockEntity campfire)) {
			return null;
		}

		Look look = holder.fromAshes$look();
		if (look == null && campfire.getLevel() instanceof ServerLevel && campfire.hasAttached(PILE)) {
			look = Look.of(pile(campfire));
			holder.fromAshes$look(look);
		}

		return look;
	}

	public static VoxelShape shape(final Look look) {
		return SHAPES[Math.clamp((int) look.height(), 1, SHAPES.length) - 1];
	}

	/** Called every tick on the server, lit or not. Returns false when nothing can cook on it now. */
	public static boolean tick(final ServerLevel level, final BlockPos pos, final BlockState state, final CampfireBlockEntity campfire) {
		if (!campfire.hasAttached(PILE)) {
			store(campfire, pile(campfire));
		}

		if ((level.getGameTime() + pos.asLong()) % STEP != 0) {
			return true;
		}

		WATCHERS.forEach(watcher -> watcher.look(level, pos, state, campfire));
		if (level.getBlockState(pos) != state) {
			return false;
		}

		boolean lit = state.getValue(CampfireBlock.LIT);
		Pile before = pile(campfire);
		boolean rain = level.isRainingAt(pos.above());
		if (!lit && !rain && before.rests() && !stored(campfire).isLit() && !before.isGone() && !state.getValue(CampfireBlock.WATERLOGGED)) {
			return true;
		}

		long now = level.getOverworldClockTime();
		if (before.rests() || lit != stored(campfire).isLit()) {
			before = before.at(now - STEP);
		}

		boolean burns = AshesConfig.get().firesBurnOut;
		Pile after = before.after(now, STEP, rain && burns, burns);
		if (state.getValue(CampfireBlock.WATERLOGGED)) {
			after = after.doused(0, false).withDamp(Pile.SOAKED);
		} else if (lit && rain && burns && after.isLit() && LocalWeather.rain(level, pos) > Sky.POURS && level.getRandom().nextInt(RAIN_DROWNS * after.size()) == 0) {
			after = after.doused(0, false);
		}

		boolean wentOut = lit && !after.isLit();
		boolean drowned = wentOut && rain;
		if (after.isGone()) {
			store(campfire, after);
			level.removeBlock(pos, false);
		} else {
			change(level, pos, campfire, after);
		}

		if (wentOut) {
			fizzle(level, pos, drowned);
			return false;
		}

		if (!lit && after.embers() > 0 && level.getRandom().nextInt(after.banked() ? 4 : 1) == 0) {
			level.sendParticles(ParticleTypes.SMOKE, pos.getX() + 0.5, pos.getY() + 0.25, pos.getZ() + 0.5, after.has(Pile.Kind.TINDER) ? 4 : 1, 0.15, 0.02, 0.15, 0.0);
		}

		return true;
	}

	/** @param drowned by water, which is louder than a fire that dies by itself */
	public static void putOut(final ServerLevel level, final BlockPos pos, final BlockState state, final boolean drowned) {
		if (level.getBlockEntity(pos) instanceof CampfireBlockEntity campfire) {
			Pile pile = stored(campfire);
			change(level, pos, campfire, pile.doused(drowned ? 0 : pile.embers(), false));
		}

		fizzle(level, pos, drowned);
	}

	private static void fizzle(final ServerLevel level, final BlockPos pos, final boolean drowned) {
		level.gameEvent(null, GameEvent.BLOCK_CHANGE, pos);
		level.playSound(null, pos, SoundEvents.FIRE_EXTINGUISH, SoundSource.BLOCKS, drowned ? 0.6F : 0.25F, drowned ? 1.2F : 0.8F);
		level.sendParticles(ParticleTypes.LARGE_SMOKE, pos.getX() + 0.5, pos.getY() + 0.5, pos.getZ() + 0.5, 8, 0.2, 0.1, 0.2, 0.01);
	}

	/** Why this campfire cannot be lit now, or null when it can. Works on both sides. */
	static @Nullable Component problem(final Level level, final BlockPos pos, final boolean flame) {
		if (level.isRainingAt(pos.above())) {
			return message("wet");
		}

		Look look = look(level.getBlockEntity(pos));
		if (look == null || look.has(Pile.Kind.TINDER) || flame && look.has(Pile.Kind.KINDLING)) {
			return null;
		}

		return message(flame && look.carriesFood() ? "no_kindling" : "no_tinder");
	}

	/** How much of its usual chance a spark has in this tinder. */
	static float luck(final Level level, final BlockPos pos) {
		return level.getBlockEntity(pos) instanceof CampfireBlockEntity campfire ? 1.0F - 0.85F * pile(campfire).damp() / Pile.SOAKED : 1.0F;
	}

	static boolean hasQuickTinder(final Level level, final BlockPos pos) {
		return level.getBlockEntity(pos) instanceof CampfireBlockEntity campfire
			&& pile(campfire).pieces().stream().anyMatch(piece -> piece.kind() == Pile.Kind.TINDER && piece.full() > Pile.Tinder.PLAIN);
	}

	static void light(final Level level, final BlockPos pos, final @Nullable Player player) {
		if (level instanceof ServerLevel server && level.getBlockEntity(pos) instanceof CampfireBlockEntity campfire) {
			Pile lit = pile(campfire).touched();
			if (lit != null) {
				change(server, pos, campfire, lit);
				level.gameEvent(player, GameEvent.BLOCK_CHANGE, pos);
			}
		}
	}

	/** Puts one piece on the fire. Returns false when it does not fit. */
	static boolean feed(final ServerLevel level, final BlockPos pos, final CampfireBlockEntity campfire, final @Nullable Player player, final ItemStack stack) {
		Pile.Kind kind = kindOf(stack);
		Pile pile = pile(campfire);
		Identifier item = BuiltInRegistries.ITEM.getKey(stack.getItem());
		int burns = kind != Pile.Kind.TINDER ? fuelOf(stack) : stack.is(QUICK_TINDER) ? Pile.Tinder.QUICK : Pile.Tinder.PLAIN;
		Pile more = kind == null ? null : pile.with(item, kind, burns);
		if (more == null) {
			if (player != null) {
				player.sendOverlayMessage(message("full"));
			}

			return false;
		}

		change(level, pos, campfire, more);
		stack.consume(1, player);
		float pitch = 0.9F + 0.2F * level.getRandom().nextFloat();
		sound(level, pos, kind == Pile.Kind.TINDER ? Blocks.SHORT_GRASS : Blocks.OAK_LOG, kind == Pile.Kind.KINDLING ? pitch + 0.5F : pitch);
		if (pile.isLit()) {
			level.playSound(null, pos, SoundEvents.FIRE_AMBIENT, SoundSource.BLOCKS, 0.8F, pitch);
			level.sendParticles(ParticleTypes.LAVA, pos.getX() + 0.5, pos.getY() + 0.5, pos.getZ() + 0.5, 2, 0.1, 0.0, 0.1, 0.0);
		}

		level.gameEvent(player, GameEvent.BLOCK_CHANGE, pos);
		return true;
	}

	private static void sound(final ServerLevel level, final BlockPos pos, final Block like, final float pitch) {
		like.defaultBlockState().getSounds(level).placeSound().ifPresent(sound -> level.playSound(null, pos, sound.value(), SoundSource.BLOCKS, 0.6F, pitch));
	}

	/** Blows on it. Returns false when there is nothing that a breath would help. */
	static boolean blow(final ServerLevel level, final BlockPos pos, final CampfireBlockEntity campfire, final Player player) {
		Pile before = pile(campfire);
		boolean lit = before.isLit();
		boolean uncovers = !lit && before.banked();
		boolean helps = lit ? before.hasUncaught() : before.embers() > 0 && (before.has(Pile.Kind.TINDER) || before.has(Pile.Kind.KINDLING));
		if (!helps && !uncovers) {
			return false;
		}

		if (!lit && level.isRainingAt(pos.above())) {
			player.sendOverlayMessage(message("wet"));
			return true;
		}

		long time = level.getGameTime();
		if (Math.abs(time - player.getAttachedOrElse(LAST_BREATH, 0L)) < BREATH_TAKES) {
			return true;
		}

		player.setAttached(LAST_BREATH, time);
		Pile after = before.blown();
		change(level, pos, campfire, after);
		level.playSound(null, pos, SoundEvents.BREEZE_IDLE_GROUND, SoundSource.PLAYERS, 0.25F, 1.5F + 0.2F * level.getRandom().nextFloat());
		level.sendParticles(ParticleTypes.SMOKE, pos.getX() + 0.5, pos.getY() + 0.2, pos.getZ() + 0.5, 6, 0.15, 0.05, 0.15, 0.02);
		level.sendParticles(ParticleTypes.SMALL_FLAME, pos.getX() + 0.5, pos.getY() + 0.15, pos.getZ() + 0.5, 3, 0.15, 0.02, 0.15, 0.01);
		if (!lit && after.isLit()) {
			level.playSound(null, pos, SoundEvents.FIRECHARGE_USE, SoundSource.BLOCKS, 0.4F, 1.3F);
		}

		return true;
	}

	/** Lays ash over it. The flames choke, and the embers keep until the morning. */
	static boolean cover(final ServerLevel level, final BlockPos pos, final CampfireBlockEntity campfire, final Player player, final ItemStack ash) {
		Pile pile = pile(campfire);
		if (pile.embers() == 0 && !pile.isLit() || pile.banked()) {
			return false;
		}

		ash.consume(1, player);
		change(level, pos, campfire, pile.covered());
		sound(level, pos, Blocks.SAND, 0.8F);
		level.sendParticles(ParticleTypes.WHITE_ASH, pos.getX() + 0.5, pos.getY() + 0.4, pos.getZ() + 0.5, 20, 0.25, 0.1, 0.25, 0.0);
		player.sendOverlayMessage(message(pile.embers() > 0 ? "banked" : "smothered"));
		return true;
	}

	/** Whether this would end bare embers. With wood on them it is only a fire that is out. Works on both sides. */
	public static boolean endsEmbers(final BlockState state, final CampfireBlockEntity campfire, final ItemStack held) {
		Look look = look(campfire);
		return held.is(ENDS_EMBERS) && FireStates.glows(state) && look != null && !look.carriesFood();
	}

	/** Whether there is any charcoal in the embers. */
	public static boolean hasCoals(final CampfireBlockEntity campfire) {
		return pile(campfire).coals() > 0;
	}

	/** Puts out the embers and leaves their charcoal lying there. */
	public static void saveCoals(final ServerLevel level, final BlockPos pos, final CampfireBlockEntity campfire, final boolean wet) {
		Pile saved = pile(campfire).saved(BuiltInRegistries.ITEM.getKey(Items.CHARCOAL), fuelOf(new ItemStack(Items.CHARCOAL)));
		change(level, pos, campfire, wet ? saved.withDamp(Pile.SOAKED) : saved);
		if (!wet) {
			sound(level, pos, Blocks.SAND, 0.8F);
		}

		fizzle(level, pos, wet);
	}

	private static boolean burnsClean(final Pile pile) {
		return pile.pieces().stream().filter(Pile.Piece::alight).allMatch(piece -> new ItemStack(BuiltInRegistries.ITEM.getValue(piece.item())).is(BURNS_CLEAN));
	}

	/** Takes back the piece that was laid last, and at the end the ash. Only what does not burn. */
	static void takeApart(final ServerLevel level, final BlockPos pos, final CampfireBlockEntity campfire, final Player player) {
		Pile pile = pile(campfire);
		ItemStack taken;
		Pile left;
		if (!pile.pieces().isEmpty()) {
			Pile.Piece last = pile.pieces().getLast();
			taken = remains(level, last);
			left = pile.without(last);
		} else if (pile.embers() == 0) {
			taken = new ItemStack(Fires.WOOD_ASH, pile.ashItems());
			left = pile.withoutAsh();
		} else {
			player.sendOverlayMessage(message("hot"));
			return;
		}

		if (!taken.isEmpty()) {
			player.getInventory().placeItemBackInInventory(taken, Prediction.SERVER_ONLY);
		}

		level.playSound(null, pos, SoundEvents.ITEM_PICKUP, SoundSource.BLOCKS, 0.3F, 0.8F + 0.4F * level.getRandom().nextFloat());
		if (left.isGone() || left.pieces().isEmpty() && left.ash() == 0 && left.embers() == 0) {
			change(level, pos, campfire, left.withoutAsh());
			level.removeBlock(pos, false);
		} else {
			change(level, pos, campfire, left);
		}
	}

	/** What falls apart when the block is broken. */
	public static List<ItemStack> contents(final CampfireBlockEntity campfire) {
		List<ItemStack> drops = new ArrayList<>();
		if (campfire.getLevel() instanceof ServerLevel level) {
			Pile pile = pile(campfire);
			pile.pieces().forEach(piece -> drops.add(remains(level, piece)));
			drops.add(new ItemStack(Fires.WOOD_ASH, pile.ashItems()));
			drops.removeIf(ItemStack::isEmpty);
		}

		return drops;
	}

	private static ItemStack remains(final ServerLevel level, final Pile.Piece piece) {
		if (piece.isWhole() && (!piece.alight() || piece.kind().isWood())) {
			return new ItemStack(BuiltInRegistries.ITEM.getValue(piece.item()));
		}

		// Most of a charred log is still wood or already ash.
		return piece.kind() == Pile.Kind.LOG && piece.stage() < 3 && level.getRandom().nextFloat() < CHARRED_LOG_IS_CHARCOAL ? new ItemStack(Items.CHARCOAL) : ItemStack.EMPTY;
	}

	static Component describe(final CampfireBlockEntity campfire) {
		Pile pile = pile(campfire);
		if (pile.isLit()) {
			int lasts = pile.lasts();
			return lasts < ALMOST_OUT ? message("almost_out") : message("burns", Rough.lasting(lasts));
		}

		if (pile.embers() > 0) {
			return message(pile.banked() ? "under_ash" : "embers");
		}

		if (pile.pieces().isEmpty()) {
			return message("cold");
		}

		boolean sticks = pile.has(Pile.Kind.KINDLING);
		return pile.damp() > Pile.SOAKED / 4 ? message("damp") : !pile.has(Pile.Kind.TINDER) ? message("no_tinder") : !sticks ? message("no_kindling")
			: !pile.hasWood() ? message("no_wood") : message("fuel", Rough.lasting(pile.lasts()));
	}

	static Component message(final String name, final Object... values) {
		return Component.translatable("message.from-ashes.fire." + name, values);
	}

	/** Lays the first piece of a new fire. The caller has made sure that the place is free. */
	static @Nullable CampfireBlockEntity start(final ServerLevel level, final BlockPos pos, final BlockState state) {
		level.setBlock(pos, state, Block.UPDATE_ALL);
		if (!(level.getBlockEntity(pos) instanceof CampfireBlockEntity campfire)) {
			return null;
		}

		store(campfire, Pile.empty(level.getOverworldClockTime()));
		return campfire;
	}

	/** Keeps what became of the pile, and lets the block show it. */
	private static void change(final ServerLevel level, final BlockPos pos, final CampfireBlockEntity campfire, final Pile changed) {
		// A pile that rested did not keep the time.
		Pile pile = stored(campfire).rests() && !changed.rests() ? changed.at(level.getOverworldClockTime()) : changed;
		store(campfire, pile);
		BlockState state = campfire.getBlockState();
		boolean lit = pile.isLit();
		boolean rain = lit && AshesConfig.get().firesBurnOut && level.isRainingAt(pos.above());
		BlockState now = state.setValue(CampfireBlock.LIT, lit).setValue(FireStates.SIZE, lit ? pile.size(rain) : 1)
			.setValue(FireStates.EMBERS, !lit && pile.embers() > 0 && !pile.banked())
			// Embers are like the fire that they come from.
			.setValue(FireStates.CLEAN, lit ? burnsClean(pile) : pile.embers() > 0 && FireStates.burnsClean(state));
		if (now != state) {
			level.setBlock(pos, now, Block.UPDATE_ALL);
		}
	}

	private static void store(final CampfireBlockEntity campfire, final Pile pile) {
		campfire.setAttached(PILE, pile);
		campfire.setChanged();
		Look look = Look.of(pile);
		Look.Holder holder = (Look.Holder) campfire;
		if (!look.equals(holder.fromAshes$look())) {
			holder.fromAshes$look(look);
			if (campfire.getLevel() instanceof ServerLevel level) {
				BlockState state = campfire.getBlockState();
				level.sendBlockUpdated(campfire.getBlockPos(), state, state, Block.UPDATE_ALL);
			}
		}
	}

	/** Called once in {@link #STEP} ticks for every campfire, lit or not. */
	@FunctionalInterface
	public interface Watcher {
		void look(ServerLevel level, BlockPos pos, BlockState state, CampfireBlockEntity campfire);
	}

	private static long clock(final BlockEntity campfire) {
		return campfire.getLevel() == null ? 0 : campfire.getLevel().getOverworldClockTime();
	}
}
