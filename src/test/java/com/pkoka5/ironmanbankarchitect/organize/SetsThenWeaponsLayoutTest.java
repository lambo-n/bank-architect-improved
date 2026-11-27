package com.pkoka5.ironmanbankarchitect.organize;

import static org.junit.Assert.*;

import com.pkoka5.ironmanbankarchitect.bank.BankItemSnapshot;
import com.pkoka5.ironmanbankarchitect.bank.BankSnapshot;
import com.pkoka5.ironmanbankarchitect.catalog.CompositeItemCatalog;
import java.util.*;
import java.util.stream.Collectors;
import org.junit.Test;

/** Sets, weapons below: armour sets of every style stand as columns, all weapons follow underneath. */
public class SetsThenWeaponsLayoutTest
{
	private static final int[] WEAPONS = {4734, 4151, 4587, 861};
	private static final int[] BANK = {33031,33033,33023,33025,33027,33029,23971,23973,23975,23977,23979,23981,
		12496,12492,12494,23197,12490,19921,4732,4734,4736,4738,2503,2497,19547,22284,22109,4151,4587,861};

	/** A reported Main combat tab: id, quantity, placeholder flag, in bank order. */
	private static final int[][] REPORTED_MAIN_GEAR = {
		{30750,1,0}, {30753,0,1}, {30756,0,1}, {24419,1,0}, {24420,1,0}, {24421,1,0}, {4880,1,0}, {4892,1,0}, {4898,1,0}, {29028,1,0},
		{29022,1,0}, {29025,1,0}, {11665,1,0}, {11664,1,0}, {11663,1,0}, {13072,1,0}, {13073,1,0}, {8842,1,0}, {27235,1,0}, {27238,1,0},
		{27241,1,0}, {12496,1,0}, {12492,1,0}, {12494,1,0}, {12490,1,0}, {19921,1,0}, {2503,4,0}, {2497,4,0}, {29280,1,0}, {29283,1,0},
		{29286,2,0}, {10390,1,0}, {10384,1,0}, {21018,1,0}, {21021,1,0}, {21024,1,0}, {25404,1,0}, {25416,1,0}, {25410,1,0}, {4101,4,0},
		{4103,2,0}, {544,95,0}, {542,90,0}, {6617,1,0}, {6625,1,0}, {28254,0,1}, {10828,4,0}, {13199,1,0}, {11200,3,0}, {29816,1,0},
		{21264,1,0}, {10551,1,0}, {21295,0,1}, {6570,4,0}, {22114,10,0}, {1019,9,0}, {4413,1,0}, {29804,0,1}, {1725,10,0}, {24780,0,1},
		{22986,1,0}, {22557,1,0}, {12851,1,0}, {22322,0,1}, {34719,1,0}, {11283,1,0}, {23991,1,0}, {12954,1,0}, {1187,1,0}, {8850,1,0},
		{3842,7,0}, {1540,9,0}, {1185,0,1}, {24266,1,0}, {2890,1,0}, {22981,0,1}, {7462,1,0}, {7460,32,0}, {21183,3,0}, {21177,28,0},
		{28945,1,0}, {11840,1,0}, {3105,13,0}, {28307,0,1}, {28327,1,0}, {28327,1,0}, {25975,1,0}, {2550,38,0}, {21140,8,0}, {24731,1,0},
		{21126,1,0}, {26818,1,0}, {25912,1,0}, {28951,1,0}, {28947,0,1}, {27374,1,0}, {10499,8,0}, {33639,1,0}, {21000,1,0}, {12610,24,0},
		{26235,1,0}, {31097,0,1}, {29806,1,0}, {28310,1,0}, {1033,7,0}, {34633,1,0}, {2413,28,0}, {2412,24,0}, {2414,9,0}, {12002,0,1},
		{25985,1,0}, {12612,16,0}, {30064,1,0}, {20714,1,0}, {31106,0,1}, {4117,4,0}, {28313,1,0}, {9763,1,0}, {10588,273,0}, {12018,1,0},
		{26229,1,0}, {20657,1,0}, {13202,1,0}, {2366,0,1}, {4886,1,0}, {28997,1,0}, {25736,1,0}, {12006,1,0}, {27246,1,0}, {24417,1,0},
		{34715,0,1}, {11804,1,0}, {11806,0,1}, {11808,1,0}, {13652,1,0}, {29577,0,1}, {27690,1,0}, {21003,1,0}, {23987,1,0}, {5698,1,0},
		{10887,1,0}, {11061,1,0}, {29589,0,1}, {6746,1,0}, {21015,1,0}, {20997,1,0}, {27610,1,0}, {859,971,0}, {26374,1,0}, {12926,1,0},
		{805,35,0}, {10034,29,0}, {29591,0,1}, {27655,1,0}, {27275,1,0}, {31113,1,0}, {21006,1,0}, {27624,1,0}, {28260,1,0}, {28262,1,0},
		{28264,1,0}, {24423,0,1}, {4675,2,0}, {30634,1,0}, {34725,1,0}, {29594,0,1}, {34027,1,0}, {33722,1,0}, {6528,1,0}, {24225,1,0},
		{27660,1,0}, {33631,1,0}, {29084,2,0}, {28792,1,0}, {25981,1,0}, {27291,1,0}, {24697,1,0}, {30759,1,0}, {24123,1,0}, {9185,10,0},
		{28869,1,0}, {22804,69,0}, {11230,112,0}, {28922,1,0}, {19481,1,0}, {11959,991,0}, {808,4653,0}, {4862,1,0}, {12000,1,0}, {20736,0,1},
		{4170,1,0}, {28796,1,0}, {2416,1,0}, {2415,1,0}, {2417,1,0}, {28939,1,0}};

	@Test public void aReportedMainBankKeepsEveryArmourSetAsAColumnAboveTheWeapons()
	{
		List<BankItemSnapshot> entries = new ArrayList<>();
		for (int[] row : REPORTED_MAIN_GEAR) entries.add(new BankItemSnapshot(row[0], row[1], entries.size(), row[2] == 1));
		BankPreset preset = BankPresets.MAIN;
		BankLayoutPlan plan = BankLayoutPlan.defaultFor(preset);
		BankLayoutOptions base = BankLayoutOptions.defaultFor(preset);
		BankLayoutOptions options = new BankLayoutOptions(true, base.fillHerbloreRows(), false, Collections.emptyMap(),
			GearLayout.GRID_SETS_WEAPONS, base.potionDoses(), base.runeOrder(), base.teleportOrder(), false);
		Map<Integer, GearStats> stats = new HashMap<>();
		CombatQualityReport.FACTS.forEach((id, fact) -> { if (fact.stats != null) stats.put(id, fact.stats); });
		BankOrganizationPreview preview = PreviewFixtureBuilder.build(new BankSnapshot(entries), CompositeItemCatalog.DEFAULT,
			preset, id -> Optional.ofNullable(stats.get(id)), ItemValueSource.NONE, CategoryOverrideSource.NONE, plan, options);
		List<Integer> placed = preview.getCategories().get(plan.destinationOf("gear")).getItems().stream()
			.map(BankPreviewItem::getItemId).collect(Collectors.toList());
		int[][] columns = {{12496, 12492, 12494, 12490, 19921}, {30750, 30753, 30756}, {24419, 24420, 24421},
			{4880, 4892, 4898}, {29028, 29022, 29025}, {27235, 27238, 27241}, {29280, 29283, 29286}, {21018, 21021, 21024}};
		for (int i = 0; i < columns.length; i++)
		{
			assertEquals("Set " + columns[i][0] + " heads column " + i, i, placed.indexOf(columns[i][0]));
			for (int piece = 1; piece < columns[i].length; piece++)
				assertEquals("Vertical " + columns[i][piece], placed.indexOf(columns[i][piece - 1]) + 8, placed.indexOf(columns[i][piece]));
		}
		assertEquals("Both ring slots are kept", 2, placed.stream().filter(id -> id == 28327).count());
		int rings = placed.lastIndexOf(28327);
		for (int weapon : new int[] {4886, 28997, 25736, 20997, 27275})
			assertTrue("Weapon " + weapon + " sits below the armour", placed.indexOf(weapon) > rings);
		assertEquals("Every slot is kept somewhere", entries.size(), preview.getPlannedItemCount());
	}

	@Test public void aSavedCategoryChoiceLeavingTheGridDoesNotShiftTheColumns()
	{
		Map<Integer, GearStats> stats = new HashMap<>();
		CombatQualityReport.FACTS.forEach((id, fact) -> { if (fact.stats != null) stats.put(id, fact.stats); });
		List<BankItemSnapshot> entries = new ArrayList<>();
		for (int[] row : REPORTED_MAIN_GEAR) entries.add(new BankItemSnapshot(row[0], row[1], entries.size(), row[2] == 1));
		BankPreset preset = BankPresets.MAIN;
		BankLayoutPlan plan = BankLayoutPlan.defaultFor(preset);
		BankLayoutOptions base = BankLayoutOptions.defaultFor(preset);
		// Black d'hide body and a fire cape were sent to Tools in the editor; both sit in the gear grid otherwise.
		Map<String, BlueprintItemOrders.Destination> choices = new HashMap<>();
		choices.put("2503#0", new BlueprintItemOrders.Destination(plan.destinationOf("tools"), "gear", "tools"));
		choices.put("6570#0", new BlueprintItemOrders.Destination(plan.destinationOf("tools"), "gear", "tools"));
		BankLayoutOptions options = new BankLayoutOptions(true, base.fillHerbloreRows(), false, Collections.emptyMap(),
			GearLayout.GRID_SETS_WEAPONS, base.potionDoses(), base.runeOrder(), base.teleportOrder(), false)
			.withItemOrders(BlueprintItemOrders.EMPTY.withDestinations(choices));
		BankOrganizationPreview preview = PreviewFixtureBuilder.build(new BankSnapshot(entries), CompositeItemCatalog.DEFAULT,
			preset, id -> Optional.ofNullable(stats.get(id)), ItemValueSource.NONE, CategoryOverrideSource.NONE, plan, options);
		List<Integer> placed = preview.getCategories().get(plan.destinationOf("gear")).getItems().stream()
			.map(BankPreviewItem::getItemId).collect(Collectors.toList());
		assertFalse(placed.contains(2503));
		assertFalse(placed.contains(6570));
		assertTrue(preview.getCategories().get(plan.destinationOf("tools")).getItems().stream().anyMatch(item -> item.getItemId() == 2503));
		for (int[] column : new int[][] {{12496, 12492, 12494, 12490, 19921}, {30750, 30753, 30756}, {29280, 29283, 29286}})
			for (int piece = 1; piece < column.length; piece++)
				assertEquals("Vertical " + column[piece], placed.indexOf(column[piece - 1]) + 8, placed.indexOf(column[piece]));
	}

	@Test public void anItemHoldingTwoBankSlotsNoLongerCancelsTheColumns()
	{
		int[][] sets = {{24419, 24420, 24421}, {27235, 27238, 27241}, {30750, 30753, 30756}};
		int[] loose = {7462, 6570, 1725, 11840, 2550, 12954, 1187, 8850, 3842, 1540, 24266, 2890, 21183,
			21177, 3105, 25975, 21140, 24731, 21126, 26818, 13202, 20657, 28945, 10828, 13199, 11200};
		List<BankItemSnapshot> entries = new ArrayList<>();
		for (int[] set : sets) for (int id : set) entries.add(new BankItemSnapshot(id, 1, entries.size()));
		for (int id : loose) entries.add(new BankItemSnapshot(id, 1, entries.size()));
		// Two Ring of shadows slots, as players keep for the quest.
		entries.add(new BankItemSnapshot(28327, 1, entries.size()));
		entries.add(new BankItemSnapshot(28327, 1, entries.size()));
		BankPreset preset = BankPresets.MAIN;
		BankLayoutPlan plan = BankLayoutPlan.defaultFor(preset);
		BankLayoutOptions base = BankLayoutOptions.defaultFor(preset);
		BankLayoutOptions options = new BankLayoutOptions(true, base.fillHerbloreRows(), false, Collections.emptyMap(),
			GearLayout.GRID_SETS_WEAPONS, base.potionDoses(), base.runeOrder(), base.teleportOrder(), false);
		List<Integer> placed = PreviewFixtureBuilder.build(new BankSnapshot(entries), CompositeItemCatalog.DEFAULT,
			preset, GearStatsSource.NONE, ItemValueSource.NONE, CategoryOverrideSource.NONE, plan, options)
			.getCategories().get(plan.destinationOf("gear")).getItems().stream()
			.map(BankPreviewItem::getItemId).collect(Collectors.toList());
		for (int[] set : sets)
			assertTrue("Column " + set[0], placed.indexOf(set[1]) == placed.indexOf(set[0]) + 8
				&& placed.indexOf(set[2]) == placed.indexOf(set[1]) + 8);
		assertEquals("Both ring slots are kept", 2, placed.stream().filter(id -> id == 28327).count());
		assertEquals(entries.size(), placed.size());
	}

	@Test public void armourSetsStandAsColumnsAndEveryWeaponFollowsUnderneath()
	{
		for (BankPreset preset : Arrays.asList(BankPresets.IRONMAN, BankPresets.MAIN))
		{
			BankLayoutPlan plan = BankLayoutPlan.defaultFor(preset);
			List<BankItemSnapshot> entries = new ArrayList<>();
			for (int id : BANK) entries.add(new BankItemSnapshot(id, 1, entries.size()));
			BankLayoutOptions base = BankLayoutOptions.defaultFor(preset);
			BankLayoutOptions options = new BankLayoutOptions(true, base.fillHerbloreRows(), false, Collections.emptyMap(),
				GearLayout.GRID_SETS_WEAPONS, base.potionDoses(), base.runeOrder(), base.teleportOrder(), base.gatherFrequentlyUsed());
			BankOrganizationPreview preview = PreviewFixtureBuilder.build(new BankSnapshot(entries), CompositeItemCatalog.DEFAULT,
				preset, GearStatsSource.NONE, ItemValueSource.NONE, CategoryOverrideSource.NONE, plan, options);
			List<Integer> placed = preview.getCategories().get(plan.destinationOf("gear")).getItems().stream()
				.map(BankPreviewItem::getItemId).collect(Collectors.toList());

			assertTrue("Karil's armour is one column without its crossbow",
				placed.indexOf(4736) == placed.indexOf(4732) + 8 && placed.indexOf(4738) == placed.indexOf(4736) + 8);
			for (int[] column : new int[][] {{33031, 33023, 33027}, {33033, 33025, 33029}})
				assertTrue("Crystal state column " + column[0],
					placed.indexOf(column[1]) == placed.indexOf(column[0]) + 8 && placed.indexOf(column[2]) == placed.indexOf(column[1]) + 8);
			int firstWeapon = Arrays.stream(WEAPONS).map(placed::indexOf).min().getAsInt();
			for (int id : BANK)
				if (Arrays.stream(WEAPONS).noneMatch(weapon -> weapon == id) && placed.contains(id))
					assertTrue("Armour " + id + " sits above the weapons", placed.indexOf(id) < firstWeapon);
			for (int weapon : WEAPONS) assertTrue("Weapon " + weapon + " kept in Combat", placed.contains(weapon));
		}
	}
}
