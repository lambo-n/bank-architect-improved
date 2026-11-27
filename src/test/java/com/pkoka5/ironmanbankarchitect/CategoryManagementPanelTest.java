package com.pkoka5.ironmanbankarchitect;

import com.pkoka5.ironmanbankarchitect.guide.BankGuideController;
import com.pkoka5.ironmanbankarchitect.organize.*;
import java.awt.Component;
import java.awt.Container;
import java.util.ArrayList;
import java.util.List;
import java.util.function.Consumer;
import java.util.stream.Collectors;
import javax.swing.JComboBox;
import javax.swing.JLabel;
import javax.swing.SwingUtilities;
import org.junit.Test;
import static org.junit.Assert.*;

/** Creating, renaming, deleting and restoring categories from the Tab Layout editor. */
public class CategoryManagementPanelTest
{
	@Test public void newCategoryLandsOnItsTabAndShowsInTheEditor() throws Exception
	{
		withPanel((panel, model) -> {
			assertTrue(chooserItems(panel, 3).contains("+ New category..."));
			assertFalse(panel.renameCategoryButton.isEnabled());
			assertNull(panel.createCategory("Slayer task", 3));
			assertEquals(1, model.saves);
			assertEquals(3, model.plan.destinationOf("custom-1"));
			assertTrue(labelTexts(panel.layoutRows).stream().anyMatch(text -> text.contains("Slayer task")));
			assertTrue("Other tabs can take it", chooserItems(panel, 5).stream().anyMatch(item -> item.startsWith("Slayer task")));
			assertTrue(panel.renameCategoryButton.isEnabled());
			assertNotNull("Duplicate names are refused", panel.createCategory("slayer TASK", 4));
			assertEquals(1, model.saves);
			assertNull(panel.renameCategory("custom-1", "Slayer"));
			assertEquals("Slayer", model.plan.tag("custom-1").getName());
		});
	}

	@Test public void deletingWarnsAboutCleanupAndCanBeRestored() throws Exception
	{
		withPanel((panel, model) -> {
			List<String> deletable = panel.deletableTags().stream().map(BankTag::getKey).collect(Collectors.toList());
			assertFalse(deletable.contains(BankLayoutPlan.FALLBACK_TAG_KEY));
			assertFalse(deletable.contains("combat-melee"));
			assertTrue(deletable.contains("quest-items"));
			String warning = panel.deleteWarning(BankTags.byKey("runes"));
			assertTrue(warning, warning.contains("reassigned to Storage & Cleanup"));
			assertTrue(warning, warning.contains("restore"));
			panel.deleteCategory(BankLayoutPlan.FALLBACK_TAG_KEY);
			assertEquals("Storage & Cleanup cannot be deleted", 0, model.saves);
			panel.deleteCategory("runes");
			assertTrue(model.plan.isDeleted("runes"));
			assertTrue(chooserItems(panel, 2).contains("Restore Runes  (deleted)"));
			assertFalse(chooserItems(panel, 2).stream().anyMatch(item -> item.startsWith("Runes  (")));
			panel.restoreCategory("runes", 2);
			assertEquals(2, model.plan.destinationOf("runes"));
			assertNull(panel.createCategory("Mine", 1));
			assertTrue(panel.deleteWarning(model.plan.tag("custom-1")).contains("cannot be undone"));
		});
	}

	@Test public void resetRestoresBundledCategoriesAndKeepsYourOwn() throws Exception
	{
		withPanel((panel, model) -> {
			panel.createCategory("Slayer", 4);
			panel.deleteCategory("runes");
			findResetButton(panel).doClick();
			assertFalse(model.plan.isDeleted("runes"));
			assertEquals(model.plan.destinationOf(BankLayoutPlan.FALLBACK_TAG_KEY), model.plan.destinationOf("custom-1"));
			assertFalse("Nothing left to reset", findResetButton(panel).isEnabled());
		});
	}

	private interface PanelTest { void run(IronmanBankArchitectPanel panel, Model model); }

	private static void withPanel(PanelTest test) throws Exception
	{
		SwingUtilities.invokeAndWait(() -> {
			Model model = new Model();
			IronmanBankArchitectPanel panel = TestBankLayoutModel.panel(new BankGuideController(), () -> {}, (item, label) -> {}, () -> {}, model);
			panel.tabOrderButton.doClick();
			try { test.run(panel, model); }
			finally { panel.shutdown(); }
		});
	}

	private static final class Model extends TestBankLayoutModel
	{
		BankLayoutPlan plan = BankLayoutPlan.defaultFor(BankPresets.IRONMAN);
		int saves;
		@Override public BankPreset preset() { return BankPresets.IRONMAN; }
		@Override public BankLayoutPlan plan() { return plan; }
		@Override public void save(BankLayoutPlan updated) { plan = updated; saves++; }
	}

	private static List<String> chooserItems(IronmanBankArchitectPanel panel, int destination)
	{
		String tooltip = "Put a category or tag on " + (destination == 0 ? "the main section" : "Tab " + destination);
		List<JComboBox<?>> found = new ArrayList<>();
		collect(panel.layoutRows, component -> {
			if (component instanceof JComboBox && ((JComboBox<?>) component).getToolTipText() != null
				&& ((JComboBox<?>) component).getToolTipText().equalsIgnoreCase(tooltip)) found.add((JComboBox<?>) component);
		});
		if (found.isEmpty()) throw new AssertionError("No chooser for " + tooltip);
		List<String> items = new ArrayList<>();
		for (int i = 0; i < found.get(0).getItemCount(); i++) items.add(String.valueOf(found.get(0).getItemAt(i)));
		return items;
	}

	private static javax.swing.JButton findResetButton(IronmanBankArchitectPanel panel)
	{
		List<javax.swing.JButton> found = new ArrayList<>();
		collect(panel, component -> {
			if (component instanceof javax.swing.JButton && "Reset to default".equals(((javax.swing.JButton) component).getText()))
				found.add((javax.swing.JButton) component);
		});
		return found.get(0);
	}

	private static List<String> labelTexts(Container container)
	{
		List<String> texts = new ArrayList<>();
		collect(container, component -> { if (component instanceof JLabel) texts.add(((JLabel) component).getText()); });
		return texts;
	}

	private static void collect(Container container, Consumer<Component> visit)
	{
		for (Component component : container.getComponents())
		{
			visit.accept(component);
			if (component instanceof Container) collect((Container) component, visit);
		}
	}
}
