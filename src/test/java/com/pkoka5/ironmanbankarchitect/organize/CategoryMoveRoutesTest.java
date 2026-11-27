package com.pkoka5.ironmanbankarchitect.organize;

import static org.junit.Assert.*;

import org.junit.Test;

/** Issues #51, #55 and #56: category moves and tab-order resets must not strand saved item routes. */
public class CategoryMoveRoutesTest
{
	private static final BankLayoutPlan PLAN = BankLayoutPlan.defaultFor(BankPresets.IRONMAN);

	private static int unusedDestination(int... taken)
	{
		outer:
		for (int index = BankLayoutPlan.DESTINATION_COUNT - 1; index >= 0; index--)
		{
			for (int used : taken) if (used == index) continue outer;
			return index;
		}
		throw new AssertionError("No free destination");
	}

	@Test public void movingATagCarriesCapturedAndManualRoutesForThatTagOnly()
	{
		int currency = PLAN.destinationOf("currency"), tools = PLAN.destinationOf("tools"), gear = PLAN.destinationOf("gear");
		int target = unusedDestination(currency, tools, gear);
		BlueprintItemOrders orders = BlueprintItemOrders.parse("v2|" + currency + ":995"
			+ "|c:995#0:" + currency + ":currency:currency|c:4151#0:" + gear + ":gear:gear"
			+ "|r:2347#0:" + tools + ":gear:tools");
		BankLayoutPlan moved = PLAN.withTagAt("currency", target).withTagAt("tools", target);
		BlueprintItemOrders relocated = BlueprintItemOrders.parse(orders.withTagsRelocated(PLAN, moved).serialize());
		assertEquals(target, relocated.destinations().get("995#0").tab);
		assertTrue(relocated.destinations().get("995#0").isCaptured());
		assertEquals(target, relocated.destinations().get("2347#0").tab);
		assertEquals("tools", relocated.destinations().get("2347#0").tag);
		assertEquals("gear", relocated.destinations().get("2347#0").originalTag);
		assertFalse(relocated.destinations().get("2347#0").isCaptured());
		assertEquals(gear, relocated.destinations().get("4151#0").tab);
		assertSame(orders, orders.withTagsRelocated(PLAN, PLAN));
		assertSame(orders, orders.withTagsRelocated(PLAN, PLAN.withCurrentOrder(gear, true)));
	}

	@Test public void dormantRoutesAreRevivedWhenTheirTagGetsATabAgain()
	{
		int tools = PLAN.destinationOf("tools");
		int elsewhere = unusedDestination(tools, PLAN.destinationOf("gear"));
		BankLayoutPlan before = PLAN.withTagAt("tools", elsewhere);
		BlueprintItemOrders orders = BlueprintItemOrders.EMPTY.withDestinations(java.util.Collections.singletonMap(
			"2347#0", new BlueprintItemOrders.Destination(tools, "gear", "tools")));
		BankLayoutPlan after = before.withTagAt("tools", unusedDestination(tools, elsewhere, PLAN.destinationOf("gear")));
		assertEquals(after.destinationOf("tools"), orders.withTagsRelocated(before, after).destinations().get("2347#0").tab);
	}

	@Test public void resettingACapturedTabKeepsPersonalCategoriesAndReleasesTheRest()
	{
		int gear = PLAN.destinationOf("gear"), tools = PLAN.destinationOf("tools");
		BlueprintItemOrders orders = BlueprintItemOrders.parse("v2|" + gear + ":4151,2347"
			+ "|c:4151#0:" + gear + ":gear:gear|c:2347#0:" + gear + ":gear:tools");
		assertTrue(orders.isCaptured());
		BlueprintItemOrders reset = BlueprintItemOrders.parse(orders.resetTab(gear, PLAN).serialize());
		assertFalse(reset.hasTab(gear));
		assertNull("Automatic items return to automatic placement", reset.destinations().get("4151#0"));
		BlueprintItemOrders.Destination kept = reset.destinations().get("2347#0");
		assertEquals("A personal category survives the reset", tools, kept.tab);
		assertEquals("tools", kept.tag);
		assertEquals("gear", kept.originalTag);
		assertFalse(kept.isCaptured());
		assertFalse("Releasing the last captured tab leaves saved-bank mode", reset.isCaptured());
	}

	@Test public void resettingKeepsManualRoutesIntoAndOutOfTheTab()
	{
		int gear = PLAN.destinationOf("gear"), tools = PLAN.destinationOf("tools");
		BlueprintItemOrders orders = BlueprintItemOrders.EMPTY.withTab(tools, java.util.Arrays.asList(2347, 4151))
			.withDestinations(java.util.Collections.singletonMap("4151#0", new BlueprintItemOrders.Destination(tools, "gear", "tools")));
		BlueprintItemOrders reset = orders.resetTab(tools, PLAN);
		assertFalse(reset.hasTab(tools));
		assertEquals(tools, reset.destinations().get("4151#0").tab);
		assertNotEquals(gear, reset.destinations().get("4151#0").tab);
	}
}
