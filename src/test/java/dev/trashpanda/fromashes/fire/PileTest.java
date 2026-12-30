package dev.trashpanda.fromashes.fire;

import dev.trashpanda.fromashes.fire.Pile.Kind;
import net.minecraft.resources.Identifier;
import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

class PileTest {
	private static final Identifier ANY = Identifier.withDefaultNamespace("stick");
	private static final int PINE = 6_000;
	private static final int OAK = 9_600;
	private static final int POLE = 1_500;
	private static final int CHARCOAL = 12_000;
	/** From sunset until it is light enough to get up: usual, and in midwinter. */
	private static final int NIGHT = 11_000;
	private static final int LONGEST_NIGHT = 15_300;

	@Test
	void fireClimbsFromTinderToLogs() {
		Pile pile = pile(1, 3, 2, PINE).sparked();
		assertTrue(pile.isLit());
		assertEquals(1, pile.size());
		Pile soon = pass(pile, 100);
		assertTrue(alight(soon, Kind.KINDLING) && !alight(soon, Kind.LOG), "sticks first");
		Pile later = pass(soon, 300);
		assertTrue(alight(later, Kind.LOG), "then the logs");
		assertEquals(3, later.size());
	}

	@Test
	void everyLayerNeedsTheOneBelow() {
		Pile flare = pass(pile(2, 0, 0, 0).sparked(), 400);
		assertFalse(flare.isLit(), "tinder flares and dies");
		assertTrue(flare.isGone());
		Pile noSticks = pass(pile(3, 0, 3, PINE).sparked(), 600);
		assertFalse(noSticks.isLit(), "logs do not catch from tinder");
		assertEquals(3 * PINE, noSticks.fuel(), "and stay whole");
		assertNull(pile(0, 0, 2, PINE).touched(), "nor from a torch");
		assertNotNull(pile(0, 2, 2, PINE).touched(), "but sticks do");
	}

	@Test
	void oneStickIsEnoughForPineButNotForOak() {
		assertTrue(alight(pass(pile(1, 1, 1, PINE).sparked(), 700), Kind.LOG));
		assertFalse(alight(pass(pile(1, 1, 1, OAK).sparked(), 1_000), Kind.LOG));
		assertTrue(alight(pass(pile(1, 2, 1, OAK).sparked(), 700), Kind.LOG));
	}

	@Test
	void breathHelpsAFireThatIsTooSmall() {
		Pile pile = pass(pile(1, 1, 1, OAK).sparked(), 200);
		for (int i = 0; i < 10; i++) {
			pile = pass(pile.blown(), 20);
		}

		assertTrue(alight(pile, Kind.LOG));
	}

	@Test
	void aFewLogsLastANight() {
		assertTrue(lasts(1, OAK) < NIGHT);
		assertTrue(lasts(2, OAK) > LONGEST_NIGHT);
		assertTrue(lasts(3, PINE) > NIGHT);
		assertTrue(lasts(6, PINE) > LONGEST_NIGHT);
		assertTrue(lasts(6, OAK) < 40_000);
		System.out.printf("oak: 1 log %d, 2 %d, 6 %d; pine: 1 %d, 3 %d, 6 %d%n", lasts(1, OAK), lasts(2, OAK), lasts(6, OAK), lasts(1, PINE), lasts(3, PINE), lasts(6, PINE));
	}

	@Test
	void aFireGetsSmallBeforeItDies() {
		Pile pile = blazing(pile(0, 3, 3, PINE));
		int size = 3;
		while (pile.isLit()) {
			assertTrue(pile.size() <= size, "it grows by itself");
			size = pile.size();
			pile = pass(pile, 100);
		}

		assertEquals(1, size);
		assertTrue(pile.embers() > Pile.EMBERS_GLOW / 2);
		assertTrue(pile.ashItems() > 0);
	}

	@Test
	void embersWakeTinderAndBreathIsFaster() {
		Pile embers = burntDown(3, PINE);
		assertFalse(embers.isLit());
		Pile laid = embers.with(ANY, Kind.TINDER, Pile.Tinder.PLAIN).with(ANY, Kind.KINDLING, 500);
		assertFalse(pass(laid, 100).isLit());
		assertTrue(pass(laid, 500).isLit(), "by itself, after a while");
		assertTrue(laid.blown().blown().blown().isLit(), "with breath at once");
		assertFalse(burntDown(3, PINE).blown().isLit(), "nothing to burn");
		Pile cold = pass(embers, 8_000);
		assertEquals(0, cold.embers());
		assertFalse(cold.with(ANY, Kind.TINDER, 200).blown().blown().blown().blown().isLit(), "cold is cold");
	}

	@Test
	void ashKeepsEmbersUntilMorning() {
		Pile embers = burntDown(3, OAK);
		assertEquals(0, pass(embers, NIGHT).embers());
		Pile banked = pass(embers.covered(), NIGHT);
		assertTrue(banked.embers() > 0 && banked.banked());
		assertTrue(banked.with(ANY, Kind.TINDER, 200).blown().blown().blown().isLit());
		// Ash on a burning fire saves the wood.
		Pile burning = pass(blazing(pile(0, 3, 3, OAK)), 2_000);
		Pile covered = burning.covered();
		assertFalse(covered.isLit());
		assertEquals(burning.fuel(), pass(covered, NIGHT).fuel());
		assertTrue(pass(covered, NIGHT / 2).embers() > 0);
	}

	@Test
	void earthOnTheEmbersSavesSomeCharcoal() {
		assertEquals(0, burntDown(1, OAK).coals(), "one log is too little");
		Pile embers = burntDown(3, OAK);
		assertEquals(2, embers.coals());
		assertTrue(embers.coals() < 3 * 2.5F / 3, "a woodpile of three logs gives more");
		Pile saved = embers.saved(ANY, CHARCOAL);
		assertEquals(0, saved.embers());
		assertEquals(embers.ash() - 2 * Pile.COAL_TAKES, saved.ash(), "what is charcoal is not ash");
		assertEquals(2, saved.pieces().size());
		assertTrue(saved.pieces().stream().allMatch(piece -> piece.kind() == Kind.LUMP && piece.isWhole() && !piece.alight()));
		assertEquals(0, saved.coals(), "only once");
		assertEquals(0, pass(embers, Pile.LONG_EMBERS_GLOW).coals(), "left alone they burn to ash");
	}

	@Test
	void charcoalDoesNotMakeItselfAgain() {
		assertTrue(Pile.COAL_TAKES > CHARCOAL);
		Pile one = blazing(Pile.empty(0).with(ANY, Kind.LUMP, CHARCOAL));
		assertEquals(2, one.size(), "as hot as a log");
		assertEquals(1, blazing(Pile.empty(0).with(ANY, Kind.LUMP, POLE)).size(), "fat is not");
	}

	@Test
	void dampIsSlowAndRainEatsFuel() {
		Pile wet = pile(1, 3, 2, PINE).after(600, 600, true, true);
		assertEquals(Pile.SOAKED, wet.damp());
		assertFalse(pass(wet.sparked(), 600).isLit(), "one soaked piece of tinder lights nothing");
		assertEquals(0, pass(wet, 2_400).damp());
		Pile fire = blazing(pile(0, 0, 3, PINE));
		assertTrue(fire.after(1_000, 20, true, true).fuel() < fire.after(1_000, 20, false, true).fuel());
		assertEquals(0, burntDown(1, PINE).after(400_000, 1_000, true, true).embers());
	}

	@Test
	void rainKeepsTheFlamesDown() {
		Pile large = blazing(pile(0, 0, 3, PINE));
		assertEquals(3, large.size(false));
		assertEquals(2, large.size(true));
		assertEquals(1, blazing(pile(0, 1, 0, PINE)).size(true));
	}

	@Test
	void nothingBurnsUnlitAndAClockSetBackDoesNoHarm() {
		assertEquals(2 * PINE, pass(pile(1, 0, 2, PINE), 100_000).fuel());
		Pile late = blazing(pile(0, 0, 1, PINE)).at(90_000);
		assertEquals(PINE - 20, late.after(0, 20, false, true).fuel());
	}

	@Test
	void withoutBurningOutItOnlyGrows() {
		Pile pile = pile(1, 3, 2, PINE).sparked();
		for (int i = 0; i < 40; i++) {
			pile = pile.after(pile.clock() + 20, 20, false, false);
		}

		assertEquals(3, pile.size());
		assertEquals(2 * PINE + 1_500, pile.fuel());
	}

	@Test
	void thereIsRoomForAFewLogsAndMoreWhenTheyHaveBurntDown() {
		assertNull(pile(3, 8, 6, PINE).with(ANY, Kind.LOG, PINE));
		assertNull(pile(3, 8, 6, PINE).with(ANY, Kind.TINDER, 200));
		Pile half = pass(blazing(pile(0, 0, 6, PINE)), 9_500);
		assertTrue(half.pieces().getFirst().hasSlumped());
		Pile fed = half.with(ANY, Kind.LOG, PINE);
		assertNotNull(fed);
		assertEquals(0, fed.pieces().getLast().place());
		// Many small feedings never pile up for ever.
		Pile fire = blazing(pile(0, 3, 1, PINE));
		for (int i = 0; i < 2_000; i++) {
			Pile more = fire.with(ANY, Kind.THIN, POLE);
			fire = pass(more == null ? fire : more, 40);
			assertTrue(fire.pieces().size() <= 40);
		}
	}

	@Test
	void polesMakeAFireToo() {
		Pile pile = pile(1, 2, 0, 0);
		for (int i = 0; i < 4; i++) {
			pile = pile.with(ANY, Kind.THIN, POLE);
		}

		Pile burning = pass(pile.sparked(), 400);
		assertTrue(alight(burning, Kind.THIN));
		assertEquals(3, burning.size());
	}

	@Test
	void aFireFromACommandHasTheFuelItIsGiven() {
		for (int fuel : new int[]{40, 1_200, 6_000, 24_000}) {
			for (boolean lit : new boolean[]{true, false}) {
				Pile pile = Pile.ofItself(ANY, fuel, lit, 7);
				assertEquals(fuel, pile.fuel(), 5);
				assertEquals(lit, pile.isLit());
				assertEquals(!lit, pile.has(Kind.TINDER));
			}
		}
	}

	@Test
	void failingMakesTheNextTryLikelier() {
		float missed = 1.0F;
		float expected = 0.0F;
		for (int tries = 0; tries < 30; tries++) {
			expected += missed;
			missed *= 1.0F - Pile.chanceToLight(0.25F, tries);
		}

		System.out.printf("a hand drill takes %.1f tries on average%n", expected);
		assertTrue(expected > 2.0F && expected < 3.5F);
		assertEquals(1.0F, Pile.chanceToLight(0.25F, 100));
	}

	private static Pile pile(final int tinder, final int sticks, final int logs, final int burns) {
		Pile pile = Pile.empty(0);
		for (int i = 0; i < tinder; i++) {
			pile = pile.with(ANY, Kind.TINDER, Pile.Tinder.PLAIN);
		}

		for (int i = 0; i < sticks; i++) {
			pile = pile.with(ANY, Kind.KINDLING, 500);
		}

		for (int i = 0; i < logs; i++) {
			pile = pile.with(ANY, Kind.LOG, burns);
		}

		return pile;
	}

	private static Pile blazing(final Pile pile) {
		return new Pile(pile.pieces().stream().map(piece -> piece.with(piece.left(), 0, true)).toList(), 0, false, 0, 0, pile.clock());
	}

	private static Pile burntDown(final int logs, final int burns) {
		Pile pile = blazing(pile(0, 0, logs, burns));
		while (pile.isLit()) {
			pile = pass(pile, 20);
		}

		return pile;
	}

	private static Pile pass(final Pile pile, final int ticks) {
		return pile.after(pile.clock() + ticks, 20, false, true);
	}

	private static int lasts(final int logs, final int burns) {
		return pile(1, 3, logs, burns).lasts();
	}

	private static boolean alight(final Pile pile, final Kind kind) {
		return pile.pieces().stream().anyMatch(piece -> piece.kind() == kind && piece.alight());
	}
}
