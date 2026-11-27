package com.pkoka5.ironmanbankarchitect.organize;

import static org.junit.Assert.*;

import java.util.*;
import java.util.stream.Collectors;
import org.junit.Test;

/** Items given a new category in the editor join that category's block once the tab has no saved order. */
public class RoutedItemGroupingTest
{
	private static final BankLayoutPlan PLAN = BankLayoutPlan.defaultFor(BankPresets.IRONMAN);

	private static int tabWithTags(int count)
	{
		for (int tab = 1; tab < BankLayoutPlan.DESTINATION_COUNT; tab++)
			if (PLAN.getTagKeys(tab).size() >= count) return tab;
		throw new AssertionError("No tab with " + count + " tags");
	}

	private static int otherTab(int exclude, boolean before)
	{
		for (int tab = before ? 0 : BankLayoutPlan.DESTINATION_COUNT - 1; tab >= 0 && tab < BankLayoutPlan.DESTINATION_COUNT;
			tab += before ? 1 : -1)
			if (tab != exclude && !PLAN.getTagKeys(tab).isEmpty() && (before ? tab < exclude : tab > exclude)) return tab;
		throw new AssertionError("No other tab");
	}

	private static BankPreviewItem item(int id, String tag)
	{
		return new BankPreviewItem(id, "Item " + id, 1).withLayoutTag(tag);
	}

	private static BankOrganizationPreview preview(Map<Integer, List<BankPreviewItem>> contents)
	{
		List<BankCategoryPreview> tabs = new ArrayList<>();
		for (int tab = 0; tab < BankLayoutPlan.DESTINATION_COUNT; tab++)
			tabs.add(new BankCategoryPreview(new BankCategory("tab-" + tab, "Tab " + tab),
				contents.getOrDefault(tab, Collections.emptyList())));
		return new BankOrganizationPreview(BankPresets.IRONMAN, tabs);
	}

	private static List<Integer> ids(BankOrganizationPreview preview, int tab)
	{
		return preview.getCategories().get(tab).getItems().stream().map(BankPreviewItem::getItemId).collect(Collectors.toList());
	}

	@Test public void reroutedItemsJoinTheirCategoryBlockInsteadOfFollowingTheirSourceTab()
	{
		int target = tabWithTags(3);
		List<String> tags = PLAN.getTagKeys(target);
		int before = otherTab(target, true), after = otherTab(target, false);
		String beforeTag = PLAN.getTagKeys(before).get(0), afterTag = PLAN.getTagKeys(after).get(0);
		Map<Integer, List<BankPreviewItem>> contents = new HashMap<>();
		contents.put(before, Collections.singletonList(item(101, beforeTag)));
		contents.put(target, Arrays.asList(item(1, tags.get(0)), item(2, tags.get(0)), item(3, tags.get(2))));
		contents.put(after, Collections.singletonList(item(201, afterTag)));
		Map<String, BlueprintItemOrders.Destination> routes = new LinkedHashMap<>();
		routes.put("101#0", new BlueprintItemOrders.Destination(target, beforeTag, tags.get(2)));
		routes.put("201#0", new BlueprintItemOrders.Destination(target, afterTag, tags.get(0)));
		routes.put("1#0", new BlueprintItemOrders.Destination(target, tags.get(0), tags.get(1)));
		BlueprintItemOrders orders = BlueprintItemOrders.parse(BlueprintItemOrders.EMPTY.withDestinations(routes).serialize());

		BankOrganizationPreview routed = orders.apply(preview(contents), PLAN);

		// 201 ends its block, 1 opens the empty middle block, 101 follows the last block's own item.
		assertEquals(Arrays.asList(2, 201, 1, 3, 101), ids(routed, target));
		assertTrue(ids(routed, before).isEmpty());
		assertTrue(ids(routed, after).isEmpty());
		List<String> placedTags = routed.getCategories().get(target).getItems().stream()
			.map(BankPreviewItem::getLayoutTagKey).collect(Collectors.toList());
		assertEquals(Arrays.asList(tags.get(0), tags.get(0), tags.get(1), tags.get(2), tags.get(2)), placedTags);
	}

	@Test public void aRerouteIntoATabWithoutThatCategoryLandsWhereTheBlockBelongs()
	{
		int target = tabWithTags(3);
		List<String> tags = PLAN.getTagKeys(target);
		int source = otherTab(target, true);
		String sourceTag = PLAN.getTagKeys(source).get(0);
		Map<Integer, List<BankPreviewItem>> contents = new HashMap<>();
		contents.put(source, Collections.singletonList(item(101, sourceTag)));
		contents.put(target, Arrays.asList(item(3, tags.get(2))));
		BlueprintItemOrders orders = BlueprintItemOrders.EMPTY.withDestinations(Collections.singletonMap(
			"101#0", new BlueprintItemOrders.Destination(target, sourceTag, tags.get(0))));
		assertEquals(Arrays.asList(101, 3), ids(orders.apply(preview(contents), PLAN), target));
	}

	@Test public void aSavedTabOrderStillWinsOverBlockGrouping()
	{
		int target = tabWithTags(3);
		List<String> tags = PLAN.getTagKeys(target);
		int source = otherTab(target, true);
		String sourceTag = PLAN.getTagKeys(source).get(0);
		Map<Integer, List<BankPreviewItem>> contents = new HashMap<>();
		contents.put(source, Collections.singletonList(item(101, sourceTag)));
		contents.put(target, Arrays.asList(item(1, tags.get(0)), item(3, tags.get(2))));
		BlueprintItemOrders orders = BlueprintItemOrders.EMPTY.withTab(target, Arrays.asList(3, 1, 101))
			.withDestinations(Collections.singletonMap("101#0", new BlueprintItemOrders.Destination(target, sourceTag, tags.get(0))));
		assertEquals(Arrays.asList(3, 1, 101), ids(orders.apply(preview(contents), PLAN), target));
	}
}
