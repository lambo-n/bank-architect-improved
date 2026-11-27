package com.pkoka5.ironmanbankarchitect.organize;

import static org.junit.Assert.*;
import com.pkoka5.ironmanbankarchitect.bank.*;
import com.pkoka5.ironmanbankarchitect.catalog.*;
import java.util.*;
import java.util.stream.Collectors;
import org.junit.Test;
import org.junit.runner.RunWith;
import org.junit.runners.Parameterized;

/** Player-created categories and deleted bundled ones, from the stored plan to the built blueprint. */
@RunWith(Parameterized.class)
public class CustomCategoriesTest
{
	private static final int FIRE_RUNE = 554, WHIP = 4151, COINS = 995;
	private final BankPreset preset;
	private final BankLayoutPlan original;

	@Parameterized.Parameters(name = "{0}") public static Collection<Object[]> presets()
	{
		return Arrays.asList(new Object[]{BankPresets.IRONMAN}, new Object[]{BankPresets.MAIN});
	}

	public CustomCategoriesTest(BankPreset preset) { this.preset = preset; original = BankLayoutPlan.defaultFor(preset); }

	@Test public void untouchedPlansSerializeExactlyAsBefore()
	{
		String stored = original.serialize();
		assertEquals(BankLayoutPlan.DESTINATION_COUNT, stored.split("\\|", -1).length);
		assertFalse(stored.contains("~custom") || stored.contains("~deleted"));
		assertTrue(original.isDefault(preset));
		assertEquals(BankTags.all().size(), original.tags().size());
		assertTrue(original.deletedTags().isEmpty());
	}

	@Test public void customCategoriesSurviveProfilesShareCodesAndWholeTabMoves()
	{
		String awkward = "Slayer | task; ~ + = ,";
		BankLayoutPlan plan = original.withCustomTag(awkward, 3);
		assertEquals(3, plan.destinationOf("custom-1"));
		assertEquals(awkward, plan.tag("custom-1").getName());
		assertFalse(plan.isDefault(preset));
		String name = "Mine";
		BankLayoutProfiles profiles = BankLayoutProfiles.parse("", null, BankLayoutProfiles.defaultName(preset))
			.withProfile(name, plan.serialize());
		BankLayoutPlan restored = BankLayoutPlan.parse(preset, BankLayoutProfiles.parse(profiles.serialize(), name,
			BankLayoutProfiles.defaultName(preset)).activePlan());
		assertEquals(plan.serialize(), restored.serialize());
		assertEquals(awkward, restored.tag("custom-1").getName());
		BankLayoutShareCode shared = BankLayoutShareCode.decode(BankLayoutShareCode.encode(name, plan, preset)).get();
		assertEquals(plan.serialize(), BankLayoutPlan.parse(preset, shared.getPlan()).serialize());
		assertEquals(7, restored.withDestinationMoved(3, 7, preset).destinationOf("custom-1"));
		assertEquals("Moving a custom category keeps its name", awkward,
			restored.withTagAt("custom-1", 5).completedFor(preset).tag("custom-1").getName());
	}

	@Test public void namesMustBeUniqueNonEmptyAndShort()
	{
		BankLayoutPlan plan = original.withCustomTag("PvM trip", 2);
		for (String bad : new String[]{"", "   ", "runes", "PVM TRIP", "x".repeat(BankLayoutPlan.MAX_CATEGORY_NAME + 1)})
		{
			try { plan.withCustomTag(bad, 2); fail("Accepted " + bad); }
			catch (IllegalArgumentException expected) { assertFalse(expected.getMessage().isEmpty()); }
		}
		assertEquals("Slayer", plan.withTagRenamed("custom-1", "  Slayer ").tag("custom-1").getName());
		assertSame(plan, plan.withTagRenamed("custom-1", "PvM trip"));
		try { plan.withTagRenamed("runes", "Magic"); fail("Bundled categories keep their names"); }
		catch (IllegalArgumentException expected) { }
		try { plan.withTagDeleted("runes").withCustomTag("Runes", 1); fail("A deleted name stays reserved for its restore"); }
		catch (IllegalArgumentException expected) { }
	}

	@Test public void deletedBundledCategoriesStayDeletedUntilRestored()
	{
		BankLayoutPlan deleted = original.withTagDeleted("runes").withTagDeleted("alch");
		for (BankLayoutPlan plan : Arrays.asList(deleted, deleted.completedFor(preset), BankLayoutPlan.parse(preset, deleted.serialize())))
		{
			assertEquals(-1, plan.destinationOf("runes"));
			assertEquals("Loot's new-group inheritance must not bring Alch back", -1, plan.destinationOf("alch"));
			assertNull(plan.tag("runes"));
			assertTrue(plan.isDeleted("runes"));
			assertEquals(Arrays.asList("runes", "alch"), keys(plan.deletedTags()));
			assertFalse(keys(plan.tags()).contains("runes"));
		}
		BankLayoutPlan restored = deleted.withTagRestored("runes", 4);
		assertEquals(4, restored.destinationOf("runes"));
		assertFalse(restored.isDeleted("runes"));
		BankLayoutPlan reset = deleted.withCustomTag("Slayer", 2).withDefaultPlacement(preset);
		assertEquals(original.getDestinations().get(0), reset.getTagKeys(0));
		assertTrue(reset.deletedTags().isEmpty());
		assertEquals("Reset keeps the player's own categories on the cleanup tab",
			reset.destinationOf(BankLayoutPlan.FALLBACK_TAG_KEY), reset.destinationOf("custom-1"));
	}

	@Test public void cleanupAndOptionalStylesCannotBeDeleted()
	{
		for (String key : new String[]{BankLayoutPlan.FALLBACK_TAG_KEY, "combat-melee", "not-a-tag", "custom-9"})
		{
			try { original.withTagDeleted(key); fail("Deleted " + key); }
			catch (IllegalArgumentException expected) { }
		}
		assertNull("A stored deletion of cleanup is ignored", BankLayoutPlan.parse(preset,
			original.serialize() + "|~deleted+cleanup").deletedTags().stream().filter(tag -> tag.getKey().equals("cleanup")).findFirst().orElse(null));
		assertTrue(BankLayoutPlan.parse(preset, original.serialize() + "|~future+anything").isDefault(preset));
	}

	@Test public void deletedCustomKeysAreRetiredNotReused()
	{
		BankLayoutPlan plan = original.withCustomTag("First", 1).withTagDeleted("custom-1").withCustomTag("Second", 1);
		assertNull(plan.tag("custom-1"));
		assertTrue(plan.isDeleted("custom-1"));
		assertEquals("Second", plan.tag("custom-2").getName());
		assertTrue("Retired keys are not offered for restore", plan.deletedTags().isEmpty());
		assertTrue(BankLayoutPlan.parse(preset, plan.serialize()).isDeleted("custom-1"));
	}

	@Test public void correctionsAndEditorMovesFillCustomCategoriesWithTheirOwnTabName()
	{
		BankLayoutPlan plan = original.withCustomTag("Slayer", 6);
		BankSnapshot bank = bank(FIRE_RUNE, WHIP, COINS);
		BankOrganizationPreview corrected = build(bank, plan, options(), id -> Optional.ofNullable(id == WHIP ? "custom-1" : null));
		assertEquals(Collections.singletonList(WHIP), tagIds(corrected, "custom-1"));
		assertTrue(ids(corrected, 6).contains(WHIP));
		assertTrue(corrected.getCategories().get(6).getCategory().getName().contains("Slayer"));
		assertEquals(1, (int) corrected.getTagCounts().get("custom-1"));
		BlueprintItemOrders moved = BlueprintItemOrders.EMPTY.withDestinations(Collections.singletonMap(WHIP + "#0",
			new BlueprintItemOrders.Destination(6, "gear", "custom-1")));
		BankOrganizationPreview edited = build(bank, plan, options().withItemOrders(moved), CategoryOverrideSource.NONE);
		assertEquals(Collections.singletonList(WHIP), tagIds(edited, "custom-1"));
		assertConserved(bank, corrected);
		assertConserved(bank, edited);
	}

	@Test public void everythingInADeletedCategoryGoesToStorageAndCleanup()
	{
		BankSnapshot bank = bank(FIRE_RUNE, WHIP, COINS);
		BankOrganizationPreview before = build(bank, original, options(), CategoryOverrideSource.NONE);
		assertTrue("fixture: fire runes start in Runes", tagIds(before, "runes").contains(FIRE_RUNE));
		BankLayoutPlan withoutRunes = original.withTagDeleted("runes");
		BankOrganizationPreview after = build(bank, withoutRunes, options(), CategoryOverrideSource.NONE);
		assertTrue(tagIds(after, BankLayoutPlan.FALLBACK_TAG_KEY).contains(FIRE_RUNE));
		assertTrue(ids(after, withoutRunes.destinationOf(BankLayoutPlan.FALLBACK_TAG_KEY)).contains(FIRE_RUNE));
		assertEquals("A correction naming the deleted category goes to cleanup too",
			tagIds(after, BankLayoutPlan.FALLBACK_TAG_KEY),
			tagIds(build(bank, withoutRunes, options(), id -> Optional.ofNullable(id == FIRE_RUNE ? "runes" : null)), BankLayoutPlan.FALLBACK_TAG_KEY));
		BankLayoutPlan custom = original.withCustomTag("Slayer", 6);
		BankLayoutPlan gone = custom.withTagDeleted("custom-1");
		BankOrganizationPreview corrected = build(bank, gone, options(), id -> Optional.ofNullable(id == WHIP ? "custom-1" : null));
		assertTrue(tagIds(corrected, BankLayoutPlan.FALLBACK_TAG_KEY).contains(WHIP));
		BlueprintItemOrders moved = BlueprintItemOrders.EMPTY.withDestinations(Collections.singletonMap(WHIP + "#0",
			new BlueprintItemOrders.Destination(6, "gear", "custom-1")));
		BankOrganizationPreview edited = build(bank, gone, options().withItemOrders(moved), CategoryOverrideSource.NONE);
		assertTrue("An editor move into a deleted category lands in cleanup",
			tagIds(edited, BankLayoutPlan.FALLBACK_TAG_KEY).contains(WHIP));
		for (BankOrganizationPreview preview : Arrays.asList(after, corrected, edited)) assertConserved(bank, preview);
		assertEquals("Restoring brings the items back", tagIds(before, "runes"),
			tagIds(build(bank, withoutRunes.withTagRestored("runes", 1), options(), CategoryOverrideSource.NONE), "runes"));
	}

	private BankLayoutOptions options() { return BankLayoutOptions.defaultFor(preset); }
	private BankOrganizationPreview build(BankSnapshot bank, BankLayoutPlan plan, BankLayoutOptions options, CategoryOverrideSource choices)
	{
		return PreviewFixtureBuilder.build(bank, CompositeItemCatalog.DEFAULT, preset, GearStatsSource.NONE, ItemValueSource.NONE, choices, plan, options);
	}
	private static BankSnapshot bank(int... ids)
	{
		List<BankItemSnapshot> items = new ArrayList<>();
		for (int id : ids) items.add(new BankItemSnapshot(id, 100, items.size(), false));
		return new BankSnapshot(items);
	}
	private static List<String> keys(List<BankTag> tags) { return tags.stream().map(BankTag::getKey).collect(Collectors.toList()); }
	private static List<Integer> ids(BankOrganizationPreview preview, int tab)
	{
		return preview.getCategories().get(tab).getItems().stream().map(BankPreviewItem::getItemId).collect(Collectors.toList());
	}
	private static List<Integer> tagIds(BankOrganizationPreview preview, String tag)
	{
		return preview.getPlannedItems().stream().filter(item -> tag.equals(item.getLayoutTagKey()))
			.map(BankPreviewItem::getItemId).collect(Collectors.toList());
	}
	private static void assertConserved(BankSnapshot bank, BankOrganizationPreview preview)
	{
		assertEquals(bank.getPhysicalItems().stream().map(item -> item.getItemId() + "/" + item.getQuantity()).sorted().collect(Collectors.toList()),
			preview.getPlannedItems().stream().map(item -> item.getItemId() + "/" + item.getQuantity()).sorted().collect(Collectors.toList()));
	}
}
