# Upstream issue 56: categories split after Tab Layout moves

Upstream issue: https://github.com/PKoka5/bank-architect/issues/56
Fixed in this fork by 774f234 "Keep saved item routes through tab resets and category moves".
Upstream main (adb973f, 1.0.0) does not contain the fix.

## What the reporter saw

Recalled after the fact, so tab numbers may be off by one:

1. Category1 was in Tab 5. It was moved to Tab 7 to combine it with category2.
2. Tab 6 was empty, so it was moved to the bottom. The old Tab 7 became Tab 6.
3. The sidebar **Tab Layout** showed category1 and category2 together in Tab 6.
4. The **Bank Blueprint** window showed category1 alone in its own tab and category2 in the next tab, and every later tab shifted down by 1.
5. Reset tab order did not fix it. A client restart reportedly did; the code doesn't explain this (see below).

## Root cause (code before 774f234)

- **Save current bank...** stores a captured route (`c:` record) for every item: item → (tab number, tag).
  Items reassigned in the blueprint editor get manual routes (`r:` records).
- Moving a whole tab ↑/↓ (`moveTab`) remapped routes with `BlueprintItemOrders.withDestinationMoved`.
- Moving a category to another tab (`moveTagTo` → `applyLayoutPlan` → `save(plan)`) stored only the new plan
  and never updated the routes.
- `BlueprintItemOrders.route()` uses captured routes even when the plan disagrees (`target.captured || ...`),
  so category1's items stayed at their old tab number.
- The sidebar reads the plan, which was correct. The Blueprint window and the guide read the routed preview.
- `BankTabPlan.fromPreview` numbers bank tabs by skipping empty destinations. The old tab is empty in the plan
  but still holds category1's items, so it counts as a tab and every later tab shifts by one.
- Moving the empty tab to the bottom remaps the stale route along with everything else. The stale route was
  above the moved tab, so it kept its number.
- Reset before the fix only cleared routes pointing *into* the reset tab. The stale route pointed at the old tab,
  so resetting the combined tab left it in place.
- Restart: routes are saved in config (`blueprintOrdersByProfile`), so a restart should not clear them. Unexplained.

The fix: `save()` now calls `BlueprintItemOrders.withTagsRelocated(before, after)`, which moves every route of a
moved tag to that tag's new tab. Tests: `CategoryMoveRoutesTest`.

## Replay result (2026-11-30)

Setup: Currency (category1) alone in Tab 5, Tab 6 empty, Tools (category2) alone in Tab 7, every item captured in place.
Steps: move Currency onto Tab 7, then move Tab 6 to the bottom (Tab 9).

Before the fix (`774f234^`):

```
sidebar Tab 5 []                 | blueprint: [currency]
sidebar Tab 6 [tools, currency]  | blueprint: [tools]
sidebar Tab 7 [clues, …]         | blueprint: [clues, …]
numbered bank tabs: 5=[currency]  6=[tools]  7=…  8=…
```

After the fix (`774f234`):

```
sidebar Tab 6 [tools, currency]  | blueprint: [currency, tools]
numbered bank tabs: 5=[currency, tools]  6=…  7=…
```

A smaller test (coins and hammer captured, Currency moved onto the Tools tab) fails before the fix
(`currency tab 0 -> [995], tools tab 5 -> [2347]`) and passes after it (`tools tab 5 -> [2347, 995]`).

## To recreate in game (for screenshots)

Use a build from upstream main or `774f234^` (the fix is not in either).

1. Open the bank and click **Save current bank...**.
2. Make sure one category sits alone in a tab (category1) and pick another tab holding category2.
3. In **Tab Layout**, set category1's destination to category2's tab.
4. Move the tab category1 left (now empty), or another empty tab, with ↑/↓ to the bottom.
5. Screenshot the **Tab Layout** list (category1 and category2 shown together).
6. Screenshot **Open Blueprint** (category1 alone in an extra tab, later tabs shifted by one).
7. Try Reset tab order and screenshot again. Note whether a client restart changes anything.

## Draft reply for the maintainer

```
Steps (recalled; I've since sorted with a patched build, so numbers may be off by one):
1. Click **Save current bank...**
2. In **Tab Layout**, move category1 (alone in Tab 5) onto Tab 7 to combine it with category2.
3. Move the now-empty Tab 6 to the bottom.

Result: the sidebar shows category1 and category2 together in Tab 6. **Open Blueprint** shows category1 alone in a tab, category2 in the next one, and every later tab shifted by one. Resetting the tab layout didn't fix it.

Cause: moving a category (`moveTagTo` → `save`) doesn't update the item routes saved by **Save current bank...** (`BlueprintItemOrders` destinations), and `route()` uses those routes even when the plan disagrees. So category1's items stay at the old tab number. That tab is empty in the plan but not in the preview, which adds an extra numbered tab. Moving the empty tab then remaps the stale route along with everything else. Fixed with tests in lambo-n/bank-architect-improved@774f234 (`withTagsRelocated` in `save()`).
```

## Replay test source

Drop into `src/test/java/com/pkoka5/ironmanbankarchitect/organize/` of a worktree, together with an `AfterSave`
helper that copies what `save()` does to routes in that version:

- before the fix: `static BlueprintItemOrders orders(BlueprintItemOrders o, BankLayoutPlan b, BankLayoutPlan a) { return o; }`
- after the fix: same signature, `return o.withTagsRelocated(b, a);`

Run with `./gradlew test --tests '*Issue56Scenario'` and read the output in
`build/test-results/test/*Issue56Scenario.xml`.

```java
package com.pkoka5.ironmanbankarchitect.organize;

import com.pkoka5.ironmanbankarchitect.guide.BankTabPlan;
import java.util.*;
import org.junit.Test;

/** Replays the reporter's sequence: cat1 tab 5 -> tab 7 (with cat2), then empty tab 6 moved to the bottom. */
public class Issue56Scenario
{
	@Test public void replay()
	{
		BankLayoutPlan plan = BankLayoutPlan.defaultFor(BankPresets.IRONMAN);
		String cat1 = "currency", cat2 = "tools";
		// Arrange: tab 5 = cat1 only, tab 6 = empty, tab 7 = cat2 only (other tags pushed to tab 8).
		for (int d = 5; d <= 7; d++) for (String tag : new ArrayList<>(plan.getTagKeys(d))) plan = plan.withTagAt(tag, 8);
		plan = plan.withTagAt(cat1, 8).withTagAt(cat2, 8).withTagAt(cat1, 5).withTagAt(cat2, 7).completedFor(BankPresets.IRONMAN);
		// Give every tag one item and capture it in place ("Save current bank...").
		Map<String, Integer> idOf = new LinkedHashMap<>();
		StringBuilder saved = new StringBuilder("v2");
		int id = 1000;
		for (int d = 0; d < BankLayoutPlan.DESTINATION_COUNT; d++)
			for (String tag : plan.getTagKeys(d)) { idOf.put(tag, ++id); saved.append("|c:").append(id).append("#0:").append(d).append(':').append(tag).append(':').append(tag); }
		BlueprintItemOrders orders = BlueprintItemOrders.parse(saved.toString());
		show("0. start", plan, orders, idOf);

		BankLayoutPlan moved = plan.withTagAt(cat1, 7);                         // sidebar: cat1 -> Tab 7 (moveTagTo -> save)
		orders = AfterSave.orders(orders, plan, moved); plan = moved;
		show("1. cat1 combined into Tab 7", plan, orders, idOf);

		plan = plan.withDestinationMoved(6, 9, BankPresets.IRONMAN);              // sidebar: empty Tab 6 moved to bottom (moveTab)
		orders = orders.withDestinationMoved(6, 9);
		show("2. empty Tab 6 moved to bottom", plan, orders, idOf);
	}

	private static void show(String step, BankLayoutPlan plan, BlueprintItemOrders orders, Map<String, Integer> idOf)
	{
		List<List<BankPreviewItem>> contents = new ArrayList<>();
		for (int d = 0; d < BankLayoutPlan.DESTINATION_COUNT; d++) contents.add(new ArrayList<>());
		idOf.forEach((tag, item) -> contents.get(plan.destinationOf(tag)).add(new BankPreviewItem(item, tag, 1).withLayoutTag(tag)));
		List<BankCategoryPreview> tabs = new ArrayList<>();
		for (int d = 0; d < BankLayoutPlan.DESTINATION_COUNT; d++)
			tabs.add(new BankCategoryPreview(new BankCategory("tab-" + d, "Tab " + d), contents.get(d)));
		BankOrganizationPreview routed = orders.apply(new BankOrganizationPreview(BankPresets.IRONMAN, tabs), plan);
		System.out.println("== " + step);
		for (int d = 4; d <= 9; d++)
		{
			List<String> got = new ArrayList<>();
			for (BankPreviewItem item : routed.getCategories().get(d).getItems()) got.add(item.getLayoutTagKey());
			System.out.println("  sidebar Tab " + d + " " + plan.getTagKeys(d) + "  | blueprint dest " + d + " " + got);
		}
		StringBuilder game = new StringBuilder("  numbered bank tabs (empty skipped): ");
		for (BankTabPlan.TargetTab t : BankTabPlan.fromPreview(routed, plan).getNumberedTabs())
		{
			List<String> tags = new ArrayList<>();
			for (BankPreviewItem item : t.getItems()) if (!tags.contains(item.getLayoutTagKey())) tags.add(item.getLayoutTagKey());
			if (t.getBankTabNumber() >= 4) game.append(t.getBankTabNumber()).append('=').append(tags.contains("currency") || tags.contains("tools") ? tags : "…").append("  ");
		}
		System.out.println(game);
	}
}
```
