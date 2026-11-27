package com.pkoka5.ironmanbankarchitect;

import com.pkoka5.ironmanbankarchitect.organize.*;
import java.util.*;
import java.util.List;
import java.util.stream.Collectors;

/** A local concept: operations never mutate the preview or the real bank. */
final class BlueprintDraft
{
	private List<List<BankPreviewItem>> tabs = new ArrayList<>();
	private Map<String, BlueprintItemOrders.Destination> transfers = new LinkedHashMap<>();
	private Set<Integer> modified = new LinkedHashSet<>();
	private final Map<String, BlueprintItemOrders.Destination> previous;
	private final Deque<State> undo = new ArrayDeque<>();
	private int tab;

	BlueprintDraft(List<BankPreviewItem> items)
	{
		tabs.add(new ArrayList<>(items));
		previous = Collections.emptyMap();
	}
	BlueprintDraft(BankOrganizationPreview preview, BlueprintItemOrders orders, int selectedTab)
	{
		previous = orders.destinations();
		Map<Integer, Integer> occurrences = new LinkedHashMap<>();
		preview.getCategories().forEach(category -> {
			List<BankPreviewItem> items = new ArrayList<>();
			for (BankPreviewItem item : category.getItems())
			{
				int ordinal = occurrences.merge(item.getItemId(), 1, Integer::sum) - 1;
				items.add(item.getBlueprintOccurrence() >= 0 ? item : item.withBlueprintOccurrence(ordinal));
			}
			tabs.add(items);
		});
		tab = selectedTab;
	}
	void selectTab(int tab) { this.tab = tab; }
	int itemCount(int tab) { return tabs.get(tab).size(); }
	List<BankPreviewItem> items() { return items(tab); }
	List<BankPreviewItem> items(int tab) { return Collections.unmodifiableList(tabs.get(tab)); }
	List<Integer> ids() { return items().stream().map(BankPreviewItem::getItemId).collect(Collectors.toList()); }
	Map<Integer, List<Integer>> orders()
	{
		Map<Integer, List<Integer>> result = new LinkedHashMap<>();
		for (int changed : modified) result.put(changed, tabs.get(changed).stream()
			.map(BankPreviewItem::getItemId).collect(Collectors.toList()));
		return result;
	}
	Map<String, BlueprintItemOrders.Destination> transfers() { return Collections.unmodifiableMap(transfers); }
	boolean canUndo() { return !undo.isEmpty(); }

	/** A clicked slot is the final index, unlike a drag insertion boundary. */
	void place(int from, int target, boolean swap)
	{
		List<BankPreviewItem> items = tabs.get(tab);
		if (from < 0 || from >= items.size() || target < 0 || target >= items.size() || from == target) return;
		remember();
		if (swap) Collections.swap(items, from, target);
		else items.add(target, items.remove(from));
		modified.add(tab);
	}

	/**
	 * Moves several items to a clicked slot as one undo step. Selected items keep their
	 * current relative order; like a single insert, the group lands after the clicked item
	 * when every selected item came before it, and before it otherwise.
	 */
	void insertAll(Collection<Integer> selection, int target)
	{
		List<BankPreviewItem> items = tabs.get(tab);
		TreeSet<Integer> sorted = new TreeSet<>(selection);
		if (sorted.isEmpty() || sorted.first() < 0 || sorted.last() >= items.size()
			|| target < 0 || target >= items.size() || sorted.contains(target)) return;
		remember();
		int before = sorted.headSet(target).size();
		List<BankPreviewItem> moved = new ArrayList<>();
		for (int index : sorted.descendingSet()) moved.add(0, items.remove(index));
		int start = target - before + (before == sorted.size() ? 1 : 0);
		items.addAll(start, moved);
		modified.add(tab);
	}

	/** Reassigns several items to one tag and tab as one undo step, keeping their order. */
	void moveAllAcross(int sourceTab, Collection<Integer> selection, int destinationTab, String tag)
	{
		if (sourceTab < 0 || sourceTab >= tabs.size() || destinationTab < 0 || destinationTab >= tabs.size()) return;
		List<Integer> sorted = new ArrayList<>(new TreeSet<>(selection));
		if (sorted.isEmpty() || sorted.get(0) < 0 || sorted.get(sorted.size() - 1) >= tabs.get(sourceTab).size()) return;
		remember();
		int removed = 0;
		for (int index : sorted)
		{
			int from = index - removed;
			BankPreviewItem item = tabs.get(sourceTab).get(from);
			if (item.isBlank() || java.util.Objects.equals(tag, item.getLayoutTagKey())) continue;
			transfer(sourceTab, from, destinationTab, tabs.get(destinationTab).size(), tag);
			removed++;
		}
	}

	/** Target is an insertion boundary in the original displayed list. */
	void move(int from, int boundary)
	{
		List<BankPreviewItem> items = tabs.get(tab);
		if (from < 0 || from >= items.size() || boundary < 0 || boundary > items.size()) return;
		int target = boundary > from ? boundary - 1 : boundary;
		if (target == from) return;
		remember();
		BankPreviewItem item = items.remove(from);
		items.add(target, item);
		modified.add(tab);
	}

	void moveAcross(int sourceTab, int from, int destinationTab, int boundary, String tag)
	{
		if (sourceTab < 0 || sourceTab >= tabs.size() || destinationTab < 0 || destinationTab >= tabs.size()) return;
		if (sourceTab == destinationTab && from >= 0 && from < tabs.get(sourceTab).size()
			&& java.util.Objects.equals(tag, tabs.get(sourceTab).get(from).getLayoutTagKey()))
		{ selectTab(sourceTab); move(from, boundary); return; }
		if (from < 0 || from >= tabs.get(sourceTab).size() || boundary < 0
			|| boundary > tabs.get(destinationTab).size()) return;
		remember();
		transfer(sourceTab, from, destinationTab, boundary, tag);
	}

	private void transfer(int sourceTab, int from, int destinationTab, int boundary, String tag)
	{
		BankPreviewItem item = tabs.get(sourceTab).get(from);
		String key = BlueprintItemOrders.occurrenceKey(item, 0);
		BlueprintItemOrders.Destination prior = transfers.containsKey(key) ? transfers.get(key) : previous.get(key);
		String original = prior != null && prior.tag.equals(item.getLayoutTagKey())
			? prior.originalTag : item.getLayoutTagKey();
		BlueprintItemOrders.Destination destination = new BlueprintItemOrders.Destination(destinationTab, original, tag);
		tabs.get(sourceTab).remove(from);
		transfers.put(key, destination);
		tabs.get(destinationTab).add(Math.min(boundary, tabs.get(destinationTab).size()),
			item.withLayoutTag(tag).withPlacementReason("Draft item destination; save to keep this choice."));
		modified.add(sourceTab);
		modified.add(destinationTab);
	}

	private void remember() { undo.push(new State(tabs, transfers, modified)); }
	void undo()
	{
		if (!canUndo()) return;
		State state = undo.pop();
		tabs = state.tabs;
		transfers = state.transfers;
		modified = state.modified;
	}
	private static final class State
	{
		final List<List<BankPreviewItem>> tabs = new ArrayList<>();
		final Map<String, BlueprintItemOrders.Destination> transfers;
		final Set<Integer> modified;
		State(List<List<BankPreviewItem>> source, Map<String, BlueprintItemOrders.Destination> transfers,
			Set<Integer> modified)
		{
			for (List<BankPreviewItem> items : source) tabs.add(new ArrayList<>(items));
			this.transfers = new LinkedHashMap<>(transfers);
			this.modified = new LinkedHashSet<>(modified);
		}
	}
}
