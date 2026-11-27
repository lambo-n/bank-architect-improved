package com.pkoka5.ironmanbankarchitect.analysis;

import static org.junit.Assert.assertEquals;

import com.pkoka5.ironmanbankarchitect.bank.BankItemSnapshot;
import com.pkoka5.ironmanbankarchitect.bank.BankSnapshot;
import com.pkoka5.ironmanbankarchitect.catalog.CompositeItemCatalog;
import com.pkoka5.ironmanbankarchitect.organize.*;
import java.util.*;
import java.util.concurrent.atomic.AtomicReference;
import org.junit.Test;
import org.junit.runner.RunWith;
import org.junit.runners.Parameterized;

/**
 * Issue #48: alching a stack down must not flip its destination. A spare, outclassed armour stack
 * is Alch stock; withdrawing copies to alch them (with or without placeholders elsewhere) used to
 * send the last copy back to Combat until the bank was analyzed from scratch.
 */
@RunWith(Parameterized.class)
public class AlchStackDrawdownTest
{
	private static final int MITHRIL_BODY = 1121; // Ordinary armour, not on the reviewed Alch list.
	private static final int BANDOS_BODY = 1127; // Rune platebody: the owned upgrade.
	private static final int COINS = 995;
	private final BankPreset preset;

	@Parameterized.Parameters(name = "{0}")
	public static Collection<Object[]> presets()
	{
		return Arrays.asList(new Object[] {BankPresets.MAIN}, new Object[] {BankPresets.IRONMAN});
	}

	public AlchStackDrawdownTest(BankPreset preset) { this.preset = preset; }

	@Test public void drawingAStackDownKeepsItsAlchDestinationUntilTheLastCopy()
	{
		for (boolean placeholderElsewhere : new boolean[] {false, true})
		{
			Session session = new Session();
			assertEquals("A bulk outclassed stack starts as Alch stock",
				"alch", tag(session.analyze(bank(10, placeholderElsewhere)), MITHRIL_BODY));
			for (int left : new int[] {8, 7, 3, 2})
				assertEquals(left + " left after alching stays with its stack (placeholder elsewhere: " + placeholderElsewhere + ")",
					"alch", tag(session.analyze(bank(left, placeholderElsewhere)), MITHRIL_BODY));
			assertEquals("The last copy is judged on its own, as upstream intends",
				"gear", tag(session.analyze(bank(1, placeholderElsewhere)), MITHRIL_BODY));
		}
	}

	@Test public void aFreshAnalysisOfASmallStackStillJudgesItOnItsOwn()
	{
		assertEquals("gear", tag(new Session().analyze(bank(7, false)), MITHRIL_BODY));
	}

	@Test public void depositingMoreCopiesStillUsesTheFreshDecision()
	{
		Session session = new Session();
		assertEquals("gear", tag(session.analyze(bank(3, false)), MITHRIL_BODY));
		assertEquals("Growing into bulk stock becomes Alch stock", "alch", tag(session.analyze(bank(10, false)), MITHRIL_BODY));
	}

	private static BankSnapshot bank(int mithril, boolean placeholderElsewhere)
	{
		List<BankItemSnapshot> items = new ArrayList<>(Arrays.asList(new BankItemSnapshot(BANDOS_BODY, 1, 0),
			new BankItemSnapshot(MITHRIL_BODY, mithril, 1)));
		if (placeholderElsewhere) items.add(new BankItemSnapshot(COINS, 0, 2, true));
		return new BankSnapshot(items);
	}

	private static String tag(BankOrganizationPreview preview, int id)
	{
		for (BankCategoryPreview category : preview.getCategories())
			for (BankPreviewItem item : category.getItems())
				if (item.getItemId() == id) return item.getLayoutTagKey();
		throw new AssertionError("Missing item " + id);
	}

	private final class Session
	{
		private final AtomicReference<Optional<BankAnalysisRequest>> request = new AtomicReference<>();
		private final AtomicReference<BankAnalysisStatus> status = new AtomicReference<>();
		private final BankAnalysis analysis = new BankAnalysis(Runnable::run, Runnable::run, request::get, status::set,
			CompositeItemCatalog.DEFAULT, preset);

		private BankOrganizationPreview analyze(BankSnapshot bank)
		{
			Map<Integer, GearStats> stats = new LinkedHashMap<>();
			Map<Integer, Integer> values = new LinkedHashMap<>();
			stats.put(BANDOS_BODY, new GearStats(GearSlot.BODY, 0, 0, 0, 0, 0, 0, 0, 0, 82, 80, 72, -6, 80, 0, 0));
			stats.put(MITHRIL_BODY, new GearStats(GearSlot.BODY, 0, 0, 0, 0, 0, 0, 0, 0, 46, 44, 38, -6, 42, 0, 0));
			values.put(BANDOS_BODY, 39000);
			values.put(MITHRIL_BODY, 3120);
			request.set(Optional.of(new BankAnalysisRequest(bank, stats, values, Collections.emptyMap(),
				BankLayoutPlan.defaultFor(preset), BankLayoutOptions.defaultFor(preset).withAlchMode(AlchMode.FLEXIBLE), preset)));
			analysis.analyzeBank();
			assertEquals(BankAnalysisStatus.Kind.SUCCESS, status.get().kind());
			return status.get().organizationPreview().orElseThrow(AssertionError::new);
		}
	}
}
