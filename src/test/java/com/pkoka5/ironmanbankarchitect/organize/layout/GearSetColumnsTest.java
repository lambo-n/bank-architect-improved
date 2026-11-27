package com.pkoka5.ironmanbankarchitect.organize.layout;

import static org.junit.Assert.*;

import com.pkoka5.ironmanbankarchitect.organize.BankPreviewItem;
import java.util.*;
import java.util.stream.Collectors;
import org.junit.Test;

/** Sets together: owned sets stand as head-to-feet columns and loose gear fills the gaps. */
public class GearSetColumnsTest
{
	private final Map<Integer, Integer> slots = new HashMap<>();

	private List<List<Integer>> sets(int count)
	{
		List<List<Integer>> chosen = new ArrayList<>();
		Set<Integer> seen = new HashSet<>();
		for (List<Integer> set : GearSetSemanticRuleSet.gearSetsInSlotOrder())
		{
			if (chosen.size() == count) break;
			if (set.size() < 3 || set.size() > 8 || !Collections.disjoint(seen, set)) continue;
			seen.addAll(set);
			for (int i = 0; i < set.size(); i++) slots.put(set.get(i), i);
			chosen.add(set);
		}
		assertEquals(count, chosen.size());
		return chosen;
	}

	private static List<BankPreviewItem> dense(List<List<Integer>> sets, int loose)
	{
		List<BankPreviewItem> dense = new ArrayList<>();
		sets.forEach(set -> set.forEach(id -> dense.add(new BankPreviewItem(id, "Piece " + id, 1))));
		for (int i = 0; i < loose; i++) dense.add(new BankPreviewItem(900001 + i, "Loose " + i, 1));
		return dense;
	}

	private List<BankPreviewItem> layout(List<BankPreviewItem> dense, int start)
	{
		List<BankPreviewItem> out = GearSetSemanticRuleSet.setColumns(dense, start, id -> slots.getOrDefault(id, 11));
		assertFalse("A bank tab cannot hold gaps", out.contains(null));
		assertEquals(ids(dense).stream().sorted().collect(Collectors.toList()), ids(out).stream().sorted().collect(Collectors.toList()));
		return out;
	}

	private static List<Integer> ids(List<BankPreviewItem> items)
	{
		return items.stream().map(BankPreviewItem::getItemId).collect(Collectors.toList());
	}

	private static boolean column(List<Integer> placed, List<Integer> set)
	{
		for (int i = 1; i < set.size(); i++) if (placed.indexOf(set.get(i)) - placed.indexOf(set.get(i - 1)) != 8) return false;
		return true;
	}

	@Test public void everyOwnedSetStandsAsAColumnWhenLooseGearFillsTheGaps()
	{
		List<List<Integer>> sets = sets(10);
		List<Integer> placed = ids(layout(dense(sets, 80), 0));
		for (List<Integer> set : sets) assertTrue("Vertical " + set, column(placed, set));
		// Bands run tallest first: reading the set tops in order, heights never grow.
		List<List<Integer>> byTop = new ArrayList<>(sets);
		byTop.sort(Comparator.comparingInt(set -> placed.indexOf(set.get(0))));
		for (int i = 1; i < byTop.size(); i++) assertTrue(byTop.get(i).size() <= byTop.get(i - 1).size());
		assertEquals("Eight columns fill the first row", 8, byTop.stream().filter(set -> placed.indexOf(set.get(0)) < 8).count());
		Set<Integer> pieces = new HashSet<>();
		sets.forEach(pieces::addAll);
		int firstGap = 0;
		while (pieces.contains(placed.get(firstGap))) firstGap++;
		assertEquals("Loose gear fills the first gap", 900001, (int) placed.get(firstGap));
	}

	@Test public void partialSetsOfTwoAreFillerNotColumns()
	{
		List<List<Integer>> sets = sets(3);
		List<Integer> pair = sets.get(2).subList(0, 2);
		List<BankPreviewItem> dense = dense(sets.subList(0, 2), 40);
		pair.forEach(id -> dense.add(new BankPreviewItem(id, "Piece " + id, 1)));
		List<Integer> placed = ids(layout(dense, 0));
		assertTrue(column(placed, sets.get(0)) && column(placed, sets.get(1)));
		assertFalse("A two-piece partial does not take a column", column(placed, pair));
	}

	@Test public void columnsStartBesideAnEarlierSectionsPartialRow()
	{
		List<List<Integer>> sets = sets(3);
		List<Integer> placed = ids(layout(dense(sets, 60), 5));
		List<Integer> tallest = sets.stream().max(Comparator.comparingInt(List::size)).get();
		assertEquals("The tallest set starts right where the earlier section ended", 0, placed.indexOf(tallest.get(0)));
		for (List<Integer> set : sets) assertTrue(column(placed, set));
	}

	@Test public void withoutEnoughLooseGearSomeSetsFlowInsteadOfLeavingGaps()
	{
		List<List<Integer>> sets = sets(10);
		List<Integer> placed = ids(layout(dense(sets, 12), 0));
		assertTrue("Some sets keep their column", sets.stream().anyMatch(set -> column(placed, set)));
		assertFalse("Some sets gave their column up", sets.stream().allMatch(set -> column(placed, set)));
		assertEquals(ids(dense(sets(2), 0)), ids(layout(dense(sets(2), 0), 0)));
	}
}
