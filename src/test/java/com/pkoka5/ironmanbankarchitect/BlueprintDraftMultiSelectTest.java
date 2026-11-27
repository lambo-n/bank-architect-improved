package com.pkoka5.ironmanbankarchitect;

import static org.junit.Assert.*;

import com.pkoka5.ironmanbankarchitect.organize.*;
import java.util.*;
import java.util.stream.Collectors;
import org.junit.Test;

/** Ctrl/Cmd multi-select in Insert mode: selected items move together in their bank order. */
public class BlueprintDraftMultiSelectTest
{
	private static BankPreviewItem item(int id) { return new BankPreviewItem(id, "Item " + id, 1); }

	private static BlueprintDraft draft(int... ids)
	{
		List<BankPreviewItem> items = new ArrayList<>();
		for (int id : ids) items.add(item(id));
		return new BlueprintDraft(items);
	}

	private static List<Integer> ids(BlueprintDraft draft)
	{
		return draft.items().stream().map(BankPreviewItem::getItemId).collect(Collectors.toList());
	}

	@Test public void selectionOrderDoesNotMatterOnlyBankOrder()
	{
		BlueprintDraft clickedInOrder = draft(1, 2, 3, 4, 5, 6);
		BlueprintDraft clickedBackwards = draft(1, 2, 3, 4, 5, 6);
		clickedInOrder.insertAll(Arrays.asList(1, 3), 5);
		clickedBackwards.insertAll(new LinkedHashSet<>(Arrays.asList(3, 1)), 5);
		assertEquals(Arrays.asList(1, 3, 5, 6, 2, 4), ids(clickedInOrder));
		assertEquals(ids(clickedInOrder), ids(clickedBackwards));
	}

	@Test public void matchesSingleInsertDirectionForwardAndBackward()
	{
		BlueprintDraft forward = draft(1, 2, 3, 4, 5);
		forward.insertAll(Arrays.asList(0, 1), 3);
		assertEquals("Moving forward lands after the clicked item", Arrays.asList(3, 4, 1, 2, 5), ids(forward));
		BlueprintDraft single = draft(1, 2, 3, 4, 5);
		single.place(0, 3, false);
		assertEquals(Arrays.asList(2, 3, 4, 1, 5), ids(single));
		BlueprintDraft backward = draft(1, 2, 3, 4, 5);
		backward.insertAll(Arrays.asList(3, 4), 1);
		assertEquals("Moving backward lands before the clicked item", Arrays.asList(1, 4, 5, 2, 3), ids(backward));
		BlueprintDraft spread = draft(1, 2, 3, 4, 5, 6);
		spread.insertAll(Arrays.asList(0, 4, 5), 2);
		assertEquals("A spread selection lands before the clicked item", Arrays.asList(2, 1, 5, 6, 3, 4), ids(spread));
	}

	@Test public void aBatchInsertIsOneUndoStepAndInvalidTargetsAreIgnored()
	{
		BlueprintDraft draft = draft(1, 2, 3, 4);
		draft.insertAll(Arrays.asList(0, 2), 2);
		assertEquals(Arrays.asList(1, 2, 3, 4), ids(draft));
		assertFalse("Clicking a selected item does nothing", draft.canUndo());
		draft.insertAll(Arrays.asList(0, 9), 1);
		assertFalse(draft.canUndo());
		draft.insertAll(Arrays.asList(0, 2), 3);
		assertEquals(Arrays.asList(2, 4, 1, 3), ids(draft));
		draft.undo();
		assertEquals(Arrays.asList(1, 2, 3, 4), ids(draft));
		assertFalse(draft.canUndo());
	}
}
