package dev.trashpanda.fromashes.client;

import dev.trashpanda.fromashes.core.Ashes;
import dev.trashpanda.fromashes.core.FireStates;
import dev.trashpanda.fromashes.fire.Look;
import dev.trashpanda.fromashes.fire.Pile.Kind;
import net.fabricmc.fabric.api.client.model.loading.v1.wrapper.WrapperBlockStateModel;
import net.fabricmc.fabric.api.client.renderer.v1.mesh.QuadEmitter;
import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.block.BlockAndTintGetter;
import net.minecraft.client.renderer.block.dispatch.BlockStateModel;
import net.minecraft.client.renderer.block.dispatch.BlockStateModelPart;
import net.minecraft.client.renderer.texture.TextureAtlasSprite;
import net.minecraft.client.resources.model.geometry.BakedQuad;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.resources.Identifier;
import net.minecraft.util.ARGB;
import net.minecraft.util.Mth;
import net.minecraft.util.RandomSource;
import net.minecraft.world.item.BlockItem;
import net.minecraft.world.item.Item;
import net.minecraft.world.level.block.CampfireBlock;
import net.minecraft.world.level.block.SaplingBlock;
import net.minecraft.world.level.block.state.BlockState;
import org.joml.Vector3f;
import org.jspecify.annotations.Nullable;

import java.util.ArrayList;
import java.util.List;
import java.util.function.Predicate;
import java.util.function.Supplier;

/**
 * A campfire that shows every piece that lies in it, each with its own wood and a little askew. It is drawn with the terrain, so it costs nothing until
 * something changes. All lengths are in sixteenths of a block.
 */
final class CampfireModel extends WrapperBlockStateModel {
	private static final int ROUND = 8;
	private static final int THIN = 4;
	/** For each step of burning, how thick a piece still is. */
	private static final float[] THICK = {1.0F, 0.9F, 0.74F, 0.52F};
	private static final float[] LONG = {1.0F, 0.96F, 0.86F, 0.66F};
	private static final int CHARRED = 0xFF4A413C;
	private static final int SINGED = 0xFF9A8A7C;
	private static final int STRAW = 0xFFC9B06A;
	private static final int BROWN = 0xFF8A6238;
	/** Where food lies: as far from the middle, and as high, as vanilla puts it. */
	private static final float FOOD_OUT = 5.0F;
	private static final float FOOD_HIGH = 6.9F;

	private final Supplier<TextureAtlasSprite> flames;

	CampfireModel(final BlockStateModel model, final BlockState state) {
		super(model);
		boolean soul = BuiltInRegistries.BLOCK.getKey(state.getBlock()).getPath().startsWith("soul");
		this.flames = () -> BushyLeaves.sprite(Identifier.withDefaultNamespace(soul ? "block/soul_campfire_fire" : "block/campfire_fire"));
	}

	/** The textures of one kind of wood. */
	private record Skin(TextureAtlasSprite side, TextureAtlasSprite end, int color) {
	}

	@Override
	public void emitQuads(final QuadEmitter emitter, final BlockAndTintGetter level, final BlockPos pos, final BlockState state, final RandomSource random, final Predicate<@Nullable Direction> cull) {
		if (!(level.getBlockEntityRenderData(pos) instanceof Look.Shown(Look look, int food))) {
			this.wrapped.emitQuads(emitter, level, pos, state, random, cull);
			return;
		}

		int seed = BushyLeaves.hash(pos);
		boolean lit = state.getValue(CampfireBlock.LIT);
		boolean wood = false;
		ground(emitter, look, lit, seed);
		for (Look.Piece piece : look.pieces()) {
			int own = Mth.murmurHash3Mixer(seed + piece.kind().ordinal() * 97 + piece.place() * 31);
			wood |= piece.kind() == Kind.LOG && piece.place() > 1 && piece.stage() < 2;
			switch (piece.kind()) {
				case TINDER -> tinder(emitter, piece, look.damp(), own);
				case LUMP -> lump(emitter, piece, look.damp(), own);
				default -> beam(emitter, piece, look.damp(), own);
			}
		}

		if (!wood && food != 0) {
			spits(emitter, state.getValue(CampfireBlock.FACING), food);
		}

		if (lit) {
			// Over charcoal only a few small ones dance.
			this.flames(emitter, look, FireStates.burnsClean(state) ? 1 : state.getValue(FireStates.SIZE), seed);
		}
	}

	/** Depends on what lies in it, so it cannot be kept for other blocks. */
	@Override
	public @Nullable Object createGeometryKey(final BlockAndTintGetter level, final BlockPos pos, final BlockState state, final RandomSource random) {
		return null;
	}

	private static float part(final int hash, final int shift) {
		return BushyLeaves.part(hash, shift);
	}

	private static TextureAtlasSprite own(final String name) {
		return BushyLeaves.sprite(Ashes.id("block/fire_" + name));
	}

	/** Ash, with embers in or under it. */
	private static void ground(final QuadEmitter emitter, final Look look, final boolean lit, final int seed) {
		boolean glows = look.embers() && !look.banked();
		int ash = look.ash() == 0 && look.embers() ? 1 : look.ash();
		if (ash > 0) {
			lie(emitter, own("ash"), 8.0F, 8.0F, 0.15F, 5.5F + ash, part(seed, 0) * 6.0F, look.damp() ? 0xFFA8A29C : -1, false);
		}

		if (ash > 1 || look.banked()) {
			lie(emitter, own("ash"), 8.0F + part(seed, 8) * 2.0F, 8.0F + part(seed, 16) * 2.0F, 0.75F, 3.4F + ash, part(seed, 4) * 6.0F, -1, false);
		}

		if (look.banked()) {
			lie(emitter, own("ash"), 8.0F, 8.0F, 1.3F, 4.0F, part(seed, 12) * 6.0F, -1, false);
		}

		if (glows) {
			lie(emitter, own("embers"), 8.0F, 8.0F, 0.95F, lit ? 6.0F : 6.6F, part(seed, 6) * 6.0F, -1, true);
		}
	}

	/** A heap of loose stuff: ragged pictures that lie on each other and lean against each other. */
	private static void tinder(final QuadEmitter emitter, final Look.Piece piece, final boolean damp, final int seed) {
		String name = piece.item().getPath();
		boolean bark = name.contains("bark") || name.contains("bast");
		boolean leaves = name.contains("litter") || name.contains("needles") || name.contains("twigs");
		boolean chips = name.equals("wood_chips");
		TextureAtlasSprite sprite = chips ? BushyLeaves.sprite(Ashes.id("block/wood_chips")) : own(bark ? "bark" : leaves ? "litter" : name.contains("fluff") ? "fluff" : "grass");
		int color = chips ? -1 : name.equals("birch_bark") ? 0xFFF1E9DA : name.equals("lime_bast") ? 0xFFD0B27A : bark ? 0xFF8F6A48 : name.contains("needles") ? 0xFF8E7A3C : leaves ? BROWN
			: name.contains("fluff") ? 0xFFEADFC6 : STRAW;
		color = piece.alight() ? CHARRED : damp ? ARGB.multiply(color, 0xFF9C948C) : color;
		float x = 8.0F + part(seed, 0) * 4.0F;
		float z = 8.0F + part(seed, 8) * 4.0F;
		float turn = part(seed, 16) * Mth.TWO_PI;
		float low = 0.35F + piece.place() * 0.5F;
		lie(emitter, sprite, x, z, low, 4.6F, turn, ARGB.multiply(color, 0xFFD0D0D0), false);
		for (int i = 0; i < 3; i++) {
			float around = turn + i * Mth.TWO_PI / 3.0F;
			Vector3f right = new Vector3f(3.6F, 0.0F, 0.0F).rotateY(around);
			Vector3f up = new Vector3f(0.0F, 1.3F, -3.0F).rotateY(around + 0.4F);
			sheet(emitter, sprite, new Vector3f(x, low + 1.2F, z), right, up, color, false);
			if (piece.alight()) {
				sheet(emitter, own("glow"), new Vector3f(x, low + 1.3F, z), right.mul(0.6F), up.mul(0.6F), -1, true);
			}
		}
	}

	private static void lump(final QuadEmitter emitter, final Look.Piece piece, final boolean damp, final int seed) {
		String name = piece.item().getPath();
		int color = name.contains("fat") || name.contains("tallow") ? 0xFFF3E6C4 : name.contains("kelp") ? 0xFF4E5A35 : 0xFF3A3432;
		float around = piece.place() * 2.4F + part(seed, 0);
		float out = 1.6F + piece.place() * 0.35F;
		float size = 1.7F * THICK[piece.stage()];
		Vector3f middle = new Vector3f(8.0F + Mth.sin(around) * out, size * 0.8F + (piece.place() > 2 ? 1.6F : 0.3F), 8.0F + Mth.cos(around) * out);
		Vector3f along = new Vector3f(size * 1.1F, part(seed, 8) * size, 0.0F).rotateY(part(seed, 16) * Mth.TWO_PI);
		Skin skin = new Skin(own("lump"), own("lump"), damp ? ARGB.multiply(color, 0xFFB0ACA8) : color);
		round(emitter, new Vector3f(middle).sub(along), new Vector3f(middle).add(along), size * 0.85F, size * 0.7F, 6, part(seed, 4), skin, skin.color, skin.color, false);
		if (piece.alight()) {
			glow(emitter, new Vector3f(middle).sub(along), new Vector3f(middle).add(along), size * 0.85F, size * 0.7F, 6, part(seed, 4));
		}
	}

	/** Sticks, poles, planks and logs. */
	private static void beam(final QuadEmitter emitter, final Look.Piece piece, final boolean damp, final int seed) {
		Skin skin = skin(piece);
		Vector3f from = new Vector3f();
		Vector3f to = new Vector3f();
		float thick = place(piece, seed, from, to) * (1.0F + part(seed, 12) * 0.2F) * THICK[piece.stage()];
		float shorter = (1.0F - LONG[piece.stage()]) / 2.0F;
		Vector3f along = new Vector3f(to).sub(from);
		from.add(new Vector3f(along).mul(shorter));
		to.sub(new Vector3f(along).mul(shorter));

		int sides = piece.kind() == Kind.LOG ? ROUND : THIN;
		float roll = part(seed, 20) * 3.0F;
		float slimmer = thick * (0.86F + part(seed, 24) * 0.1F);
		int plain = damp ? ARGB.multiply(skin.color, 0xFFA09890) : skin.color;
		if (piece.stage() == 0 && !piece.alight()) {
			round(emitter, from, to, thick, slimmer, sides, roll, skin, plain, plain, true);
			return;
		}

		Skin burnt = new Skin(own("char"), skin.end, -1);
		if (piece.stage() >= 2 || piece.kind() == Kind.KINDLING) {
			round(emitter, from, to, thick, slimmer, sides, roll, burnt, -1, piece.stage() > 2 ? CHARRED : SINGED, true);
		} else {
			// The middle lies over the fire and blackens first.
			Vector3f a = new Vector3f(from).lerp(to, piece.stage() == 0 ? 0.27F : 0.16F);
			Vector3f b = new Vector3f(from).lerp(to, piece.stage() == 0 ? 0.73F : 0.84F);
			float ta = Mth.lerp(0.25F, thick, slimmer);
			float tb = Mth.lerp(0.75F, thick, slimmer);
			round(emitter, from, a, thick, ta, sides, roll, skin, plain, ARGB.multiply(plain, SINGED), true);
			round(emitter, a, b, ta * 0.97F, tb * 0.97F, sides, roll, burnt, -1, -1, false);
			round(emitter, b, to, tb, slimmer, sides, roll, skin, ARGB.multiply(plain, SINGED), plain, true);
		}

		if (piece.alight()) {
			float edge = piece.stage() == 0 ? 0.3F : piece.stage() == 1 ? 0.18F : 0.04F;
			glow(emitter, new Vector3f(from).lerp(to, edge), new Vector3f(from).lerp(to, 1.0F - edge), thick, slimmer, sides, roll);
		}
	}

	private static void glow(final QuadEmitter emitter, final Vector3f from, final Vector3f to, final float thick, final float slimmer, final int sides, final float roll) {
		tube(emitter, from, to, thick + 0.06F, slimmer + 0.06F, sides, roll, own("glow"), -1, -1, true);
	}

	/** Puts the two ends of a piece in their place and returns how thick it is. */
	private static float place(final Look.Piece piece, final int seed, final Vector3f from, final Vector3f to) {
		int place = piece.place();
		float a = part(seed, 0);
		float b = part(seed, 8);
		float c = part(seed, 16);
		if (piece.kind() == Kind.KINDLING) {
			float around = place * 2.4F + a * 0.5F;
			if (piece.stage() >= 2) {
				from.set(8.0F + Mth.sin(around) * 4.0F, 0.9F, 8.0F + Mth.cos(around) * 4.0F);
				to.set(8.0F - Mth.sin(around + b) * 1.5F, 1.3F, 8.0F - Mth.cos(around + b) * 1.5F);
			} else {
				// They stand over the tinder and lean against each other.
				float out = 4.2F + b;
				from.set(8.0F + Mth.sin(around) * out, 0.3F, 8.0F + Mth.cos(around) * out);
				to.set(8.0F - Mth.sin(around + c * 0.6F) * 1.3F, 6.6F + c * 1.6F, 8.0F - Mth.cos(around + c * 0.6F) * 1.3F);
			}

			return 0.42F;
		}

		if (piece.kind() == Kind.THIN) {
			float around = 0.5F + place * 2.4F + a * 0.5F;
			if (piece.stage() >= 2) {
				from.set(8.0F + Mth.sin(around) * 6.5F, 1.0F, 8.0F + Mth.cos(around) * 6.5F);
				to.set(8.0F - Mth.sin(around + b) * 2.0F, 1.7F, 8.0F - Mth.cos(around + b) * 2.0F);
			} else {
				float out = 6.6F + b;
				from.set(8.0F + Mth.sin(around) * out, 0.6F, 8.0F + Mth.cos(around) * out);
				to.set(8.0F - Mth.sin(around + c * 0.5F) * 2.2F, 9.2F + c * 1.6F, 8.0F - Mth.cos(around + c * 0.5F) * 2.2F);
			}

			return 0.95F;
		}

		boolean slumped = piece.stage() >= 2;
		float thick = 1.9F;
		if (place < 4) {
			float side = place % 2 == 0 ? -1.0F : 1.0F;
			float out = slumped ? 3.0F + place / 2 * 0.4F : 4.0F;
			float high = place < 2 ? thick : slumped ? 2.6F : 5.25F;
			from.set(side * out + a * 1.2F, high + (place < 2 ? 0.0F : c * 0.3F), -7.3F + b * 1.2F);
			to.set(side * out - c * 1.8F, high + (place < 2 ? 0.0F : -c * 0.3F), 7.3F + b * 1.2F);
			if (place >= 2) {
				from.rotateY(Mth.HALF_PI);
				to.rotateY(Mth.HALF_PI);
			}

			from.add(8.0F, 0.0F, 8.0F);
			to.add(8.0F, 0.0F, 8.0F);
			return thick;
		}

		// The last two lean over the others.
		float side = place == 4 ? -1.0F : 1.0F;
		if (slumped) {
			from.set(8.0F + side * 7.0F, 2.4F, 8.0F + side * 2.0F + a * 2.0F);
			to.set(8.0F - side * 3.0F, 2.8F, 8.0F + side + b * 3.0F);
		} else {
			from.set(8.0F + side * 7.6F, 2.9F, 8.0F + side * 2.2F + a * 1.5F);
			to.set(8.0F - side * 4.2F, 10.6F, 8.0F + side * 0.8F + b * 1.5F);
		}

		return thick * 0.92F;
	}

	/** Without logs under it, food hangs on sticks that lean in from outside. */
	private static void spits(final QuadEmitter emitter, final Direction facing, final int food) {
		Skin skin = new Skin(own("stick"), own("stick"), -1);
		for (int slot = 0; slot < 4; slot++) {
			if ((food & 1 << slot) == 0) {
				continue;
			}

			Direction to = Direction.from2DDataValue(slot + facing.get2DDataValue());
			Direction right = to.getClockWise();
			float x = -to.getStepX() + right.getStepX();
			float z = -to.getStepZ() + right.getStepZ();
			Vector3f tip = new Vector3f(8.0F + x * (FOOD_OUT - 2.0F), FOOD_HIGH + 0.2F, 8.0F + z * (FOOD_OUT - 2.0F));
			Vector3f foot = new Vector3f(8.0F + x * 7.6F, 0.0F, 8.0F + z * 7.6F);
			Vector3f fork = new Vector3f(8.0F + x * 6.6F, FOOD_HIGH - 0.4F, 8.0F + z * 6.6F);
			round(emitter, foot, fork, 0.45F, 0.4F, THIN, 0.3F, skin, -1, -1, true);
			round(emitter, fork.add(x * 0.8F, -0.2F, z * 0.8F), tip, 0.4F, 0.3F, THIN, 0.8F, skin, -1, -1, true);
		}
	}

	private void flames(final QuadEmitter emitter, final Look look, final int size, final int seed) {
		TextureAtlasSprite sprite = this.flames.get();
		boolean tinder = !look.has(Kind.LOG) && !look.has(Kind.THIN) && look.pieces().stream().noneMatch(piece -> piece.kind() == Kind.KINDLING && piece.alight());
		float wide = size == 3 ? 7.2F : size == 2 ? 5.4F : tinder ? 2.6F : 3.7F;
		float high = size == 3 ? 16.0F : size == 2 ? 11.5F : tinder ? 5.0F : 8.0F;
		int planes = size == 1 ? 2 : 3;
		float turn = Mth.PI / 4.0F + part(seed, 3) * 0.5F;
		for (int i = 0; i < planes; i++) {
			float smaller = 1.0F - 0.14F * i;
			Vector3f right = new Vector3f(wide * smaller, 0.0F, 0.0F).rotateY(turn + i * Mth.PI / planes);
			Vector3f up = new Vector3f(0.0F, high * smaller / 2.0F, 0.0F);
			sheet(emitter, sprite, new Vector3f(8.0F, 1.0F + up.y, 8.0F), right, up, -1, true);
		}
	}

	/** The look of the wood itself: a log keeps its bark, and everything that is not a block looks like a twig. */
	private static Skin skin(final Look.Piece piece) {
		Item item = BuiltInRegistries.ITEM.getValue(piece.item());
		if (!(item instanceof BlockItem block) || block.getBlock() instanceof SaplingBlock) {
			TextureAtlasSprite twig = own("stick");
			return new Skin(twig, BushyLeaves.sprite(Ashes.id("block/pole_end")), piece.item().getPath().equals("hazel_rods") ? 0xFFE8C8A0 : -1);
		}

		BlockStateModel model = Minecraft.getInstance().getModelManager().getBlockStateModelSet().get(block.getBlock().defaultBlockState());
		TextureAtlasSprite side = model.particleMaterial().sprite();
		TextureAtlasSprite end = side;
		if (piece.kind() == Kind.LOG) {
			List<BlockStateModelPart> parts = new ArrayList<>();
			model.collectParts(RandomSource.create(0L), parts);
			for (BlockStateModelPart part : parts) {
				for (BakedQuad quad : part.getQuads(Direction.UP)) {
					end = quad.materialInfo().sprite();
				}

				for (BakedQuad quad : part.getQuads(Direction.NORTH)) {
					side = quad.materialInfo().sprite();
				}
			}
		} else if (piece.item().equals(Ashes.id("pole"))) {
			end = BushyLeaves.sprite(Ashes.id("block/pole_end"));
		}

		return new Skin(side, end, -1);
	}

	/** A round stick with its ends. */
	private static void round(final QuadEmitter emitter, final Vector3f from, final Vector3f to, final float thick, final float slimmer, final int sides, final float roll,
		final Skin skin, final int fromColor, final int toColor, final boolean ends) {
		tube(emitter, from, to, thick, slimmer, sides, roll, skin.side, fromColor, toColor, false);
		if (ends || skin.side == skin.end) {
			disc(emitter, from, to, thick, sides, roll, skin.end, fromColor, true);
			disc(emitter, to, from, slimmer, sides, roll, skin.end, toColor, false);
		}
	}

	/** Two directions square to a stick, to go around it with. */
	private static Vector3f[] across(final Vector3f from, final Vector3f to) {
		Vector3f along = new Vector3f(to).sub(from).normalize();
		Vector3f right = new Vector3f(along).cross(Math.abs(along.y) > 0.9F ? new Vector3f(1.0F, 0.0F, 0.0F) : new Vector3f(0.0F, 1.0F, 0.0F)).normalize();
		return new Vector3f[]{right, new Vector3f(right).cross(along).normalize()};
	}

	private static Vector3f rim(final Vector3f middle, final Vector3f[] across, final float turn, final float thick) {
		return new Vector3f(middle).add(new Vector3f(across[0]).mul(Mth.cos(turn) * thick)).add(new Vector3f(across[1]).mul(Mth.sin(turn) * thick));
	}

	private static void tube(final QuadEmitter emitter, final Vector3f from, final Vector3f to, final float thick, final float slimmer, final int sides, final float roll,
		final TextureAtlasSprite sprite, final int fromColor, final int toColor, final boolean glows) {
		Vector3f[] across = across(from, to);
		float length = Math.min(16.0F, from.distance(to));
		float wide = Math.min(16.0F, Mth.TWO_PI * thick) / sides;
		float shift = Math.floorMod((int) (roll * 7.0F), 4) * 2.0F;
		for (int side = 0; side < sides; side++) {
			float a = roll + side * Mth.TWO_PI / sides;
			float b = roll + (side + 1) * Mth.TWO_PI / sides;
			Vector3f normal = rim(new Vector3f(), across, (a + b) / 2.0F, 1.0F);
			float u = (side * wide + shift) % 16.0F;
			u = Math.min(u, 16.0F - wide);
			corner(emitter, 0, rim(from, across, a, thick), sprite, u, length, shade(fromColor, normal, glows));
			corner(emitter, 1, rim(to, across, a, slimmer), sprite, u, 0.0F, shade(toColor, normal, glows));
			corner(emitter, 2, rim(to, across, b, slimmer), sprite, u + wide, 0.0F, shade(toColor, normal, glows));
			corner(emitter, 3, rim(from, across, b, thick), sprite, u + wide, length, shade(fromColor, normal, glows));
			finish(emitter, glows);
		}
	}

	/** The cut end, with its rings. */
	private static void disc(final QuadEmitter emitter, final Vector3f at, final Vector3f other, final float thick, final int sides, final float roll, final TextureAtlasSprite sprite,
		final int color, final boolean first) {
		Vector3f[] across = first ? across(at, other) : across(other, at);
		Vector3f normal = new Vector3f(at).sub(other).normalize();
		int shaded = shade(color, normal, false);
		// A fan of four-sided pieces that all begin at the first corner.
		for (int i = 1; i + 1 < sides; i += 2) {
			int[] corners = first ? new int[]{0, i, i + 1, Math.min(i + 2, sides - 1)} : new int[]{Math.min(i + 2, sides - 1), i + 1, i, 0};
			for (int corner = 0; corner < 4; corner++) {
				float turn = roll + corners[corner] * Mth.TWO_PI / sides;
				corner(emitter, corner, rim(at, across, turn, thick), sprite, 8.0F + Mth.cos(turn) * 7.5F, 8.0F + Mth.sin(turn) * 7.5F, shaded);
			}

			finish(emitter, false);
		}
	}

	private static void lie(final QuadEmitter emitter, final TextureAtlasSprite sprite, final float x, final float z, final float y, final float size, final float turn, final int color, final boolean glows) {
		Vector3f right = new Vector3f(size, 0.0F, 0.0F).rotateY(turn);
		Vector3f up = new Vector3f(0.0F, 0.0F, -size).rotateY(turn);
		sheet(emitter, sprite, new Vector3f(x, y, z), right, up, color, glows);
	}

	/** A picture that can be seen from both sides. */
	private static void sheet(final QuadEmitter emitter, final TextureAtlasSprite sprite, final Vector3f middle, final Vector3f right, final Vector3f up, final int color, final boolean glows) {
		for (int side = 0; side < 2; side++) {
			for (int corner = 0; corner < 4; corner++) {
				int at = side == 0 ? corner : 3 - corner;
				float u = at == 2 || at == 3 ? 1.0F : -1.0F;
				float v = at == 0 || at == 3 ? 1.0F : -1.0F;
				Vector3f place = new Vector3f(middle).add(new Vector3f(right).mul(u)).add(new Vector3f(up).mul(v));
				corner(emitter, corner, place, sprite, 8.0F + 8.0F * u, 8.0F - 8.0F * v, color);
			}

			finish(emitter, glows);
		}
	}

	private static void corner(final QuadEmitter emitter, final int corner, final Vector3f at, final TextureAtlasSprite sprite, final float u, final float v, final int color) {
		emitter.pos(corner, at.x / 16.0F, at.y / 16.0F, at.z / 16.0F);
		emitter.uv(corner, sprite.getU(u / 16.0F), sprite.getV(v / 16.0F));
		emitter.color(corner, color);
	}

	/** Light from above, softly around everything round. */
	private static int shade(final int color, final Vector3f normal, final boolean glows) {
		return glows ? color : ARGB.multiply(color, BushyLeaves.grey(0.74F + 0.26F * normal.y + 0.05F * Math.abs(normal.x)));
	}

	private static void finish(final QuadEmitter emitter, final boolean glows) {
		BushyLeaves.finish(emitter, -1);
		emitter.emissive(glows);
		emitter.emit();
	}
}
