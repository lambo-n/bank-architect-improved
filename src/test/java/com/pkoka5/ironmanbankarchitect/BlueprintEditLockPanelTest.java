package com.pkoka5.ironmanbankarchitect;

import com.pkoka5.ironmanbankarchitect.guide.BankGuideController;
import com.pkoka5.ironmanbankarchitect.organize.*;
import java.awt.Component;
import java.awt.Container;
import java.awt.event.MouseEvent;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;
import java.util.function.Consumer;
import javax.swing.JButton;
import javax.swing.JLabel;
import javax.swing.SwingUtilities;
import org.junit.Test;
import static org.junit.Assert.*;

/** Layout changes made while a blueprint edit is open must not strand the draft without Save. */
public class BlueprintEditLockPanelTest
{
	@Test public void removingACategoryWithAnUnsavedSwapIsRefusedAndSaveStaysAvailable() throws Exception
	{
		withFixture(fixture -> {
			fixture.editor.beginEdit();
			click(fixture.editor, "995");
			click(fixture.editor, "2347");
			String plan = fixture.model.plan.serialize();
			removeButton(fixture.panel).doClick();
			assertEquals("The layout must not change under an unsaved edit", plan, fixture.model.plan.serialize());
			assertEquals(0, fixture.model.layoutSaves);
			assertEquals(1, fixture.notices.size());
			assertTrue(fixture.notices.get(0).contains("Save them, or Undo or Cancel them"));
			assertTrue("Save must stay usable", button(fixture.editor, "Save").isEnabled());
			assertTrue(button(fixture.editor, "Undo").isEnabled());
			fixture.panel.analyzeButton.doClick();
			assertEquals("Analyze is refused too", 0, fixture.model.analyses);
			assertEquals(2, fixture.notices.size());
		});
	}

	@Test public void undoingEveryChangeLetsTheLayoutChangeAndClosesTheEmptyEdit() throws Exception
	{
		withFixture(fixture -> {
			fixture.editor.beginEdit();
			click(fixture.editor, "995");
			click(fixture.editor, "2347");
			button(fixture.editor, "Undo").doClick();
			removeButton(fixture.panel).doClick();
			assertEquals(1, fixture.model.layoutSaves);
			assertTrue(fixture.notices.isEmpty());
			assertFalse(fixture.editor.isEditing());
		});
	}

	@Test public void closingWithUnsavedChangesAsksAndKeepsTheDraftUnlessDiscarded() throws Exception
	{
		withFixture(fixture -> {
			int[] asked = {0};
			boolean[] discard = {false};
			fixture.panel.discardBlueprintChanges = () -> { asked[0]++; return discard[0]; };
			fixture.editor.beginEdit();
			fixture.panel.requestCloseBankDialog();
			assertEquals("An edit without changes closes without asking", 0, asked[0]);
			assertFalse(fixture.editor.isEditing());
			fixture.editor.beginEdit();
			click(fixture.editor, "995");
			click(fixture.editor, "2347");
			fixture.panel.requestCloseBankDialog();
			assertEquals(1, asked[0]);
			assertTrue("Keeping editing keeps the draft", fixture.editor.hasUnsavedChanges());
			discard[0] = true;
			fixture.panel.requestCloseBankDialog();
			assertEquals(2, asked[0]);
			assertFalse(fixture.editor.isEditing());
		});
	}

	@Test public void staleDraftOffersOnlyCancel() throws Exception
	{
		withFixture(fixture -> {
			fixture.editor.beginEdit();
			click(fixture.editor, "995");
			click(fixture.editor, "2347");
			fixture.model.plan = fixture.model.plan.withTagAt("ammunition", 9);
			fixture.editor.setPreview(preview());
			assertFalse(button(fixture.editor, "Save").isEnabled());
			assertFalse("Undo cannot make a stale draft current", button(fixture.editor, "Undo").isEnabled());
			assertTrue(button(fixture.editor, "Cancel").isEnabled());
		});
	}

	private static void withFixture(Consumer<Fixture> test) throws Exception
	{
		SwingUtilities.invokeAndWait(() -> {
			Fixture fixture = new Fixture();
			try { test.accept(fixture); }
			finally { fixture.panel.shutdown(); }
		});
	}

	private static final class Fixture
	{
		final Model model = new Model();
		final List<String> notices = new ArrayList<>();
		final IronmanBankArchitectPanel panel = TestBankLayoutModel.panel(new BankGuideController(),
			() -> model.analyses++, (item, label) -> {}, () -> {}, model);
		final BlueprintEditorPanel editor = new BlueprintEditorPanel(model,
			item -> new JLabel(Integer.toString(item.getItemId())), ignored -> {});
		Fixture()
		{
			editor.setPreview(preview());
			panel.blueprintEditor = editor;
			panel.blueprintNotice = notices::add;
			panel.tabOrderButton.doClick();
		}
	}

	private static final class Model extends TestBankLayoutModel
	{
		BankLayoutPlan plan = BankLayoutPlan.defaultFor(BankPresets.IRONMAN);
		int layoutSaves, analyses;
		@Override public BankPreset preset() { return BankPresets.IRONMAN; }
		@Override public BankLayoutPlan plan() { return plan; }
		@Override public void save(BankLayoutPlan updated) { plan = updated; layoutSaves++; }
	}

	private static BankOrganizationPreview preview()
	{
		return new BankOrganizationPreview(BankPresets.IRONMAN, Arrays.asList(new BankCategoryPreview(
			BankPresets.IRONMAN.getCategories().get(0), Arrays.asList(item(995), item(2347), item(13204)))));
	}

	private static BankPreviewItem item(int id) { return new BankPreviewItem(id, "Item " + id, 1); }

	private static void click(BlueprintEditorPanel panel, String id)
	{
		JLabel cell = (JLabel) find(panel, id, false);
		cell.dispatchEvent(new MouseEvent(cell, MouseEvent.MOUSE_PRESSED, 0, 0, 5, 10, 1, false, MouseEvent.BUTTON1));
		cell.dispatchEvent(new MouseEvent(cell, MouseEvent.MOUSE_RELEASED, 1, 0, 5, 10, 1, false, MouseEvent.BUTTON1));
		cell.dispatchEvent(new MouseEvent(cell, MouseEvent.MOUSE_CLICKED, 2, 0, 5, 10, 1, false, MouseEvent.BUTTON1));
	}

	private static JButton button(Container panel, String text) { return (JButton) find(panel, text, false); }

	/** The first enabled take-off-this-tab control in the layout editor. */
	private static JButton removeButton(IronmanBankArchitectPanel panel)
	{
		JButton found = (JButton) find(panel.layoutRows, "Take ", true);
		if (found == null) throw new AssertionError("No removable category in the layout editor");
		return found;
	}

	private static Component find(Container container, String text, boolean tooltipPrefix)
	{
		for (Component component : container.getComponents())
		{
			if (tooltipPrefix)
			{
				if (component instanceof JButton && component.isEnabled() && ((JButton) component).getToolTipText() != null
					&& ((JButton) component).getToolTipText().startsWith(text)) return component;
			}
			else if (component instanceof JButton && text.equals(((JButton) component).getText())
				|| component instanceof JLabel && text.equals(((JLabel) component).getText())) return component;
			if (component instanceof Container)
			{
				Component result = find((Container) component, text, tooltipPrefix);
				if (result != null) return result;
			}
		}
		return null;
	}
}
