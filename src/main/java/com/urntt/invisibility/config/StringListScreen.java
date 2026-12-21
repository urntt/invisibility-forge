package com.urntt.invisibility.config;

import java.io.IOException;
import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import java.util.function.Consumer;
import java.util.function.Predicate;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiButton;
import net.minecraft.client.gui.GuiListExtended;
import net.minecraft.client.gui.GuiScreen;
import net.minecraft.client.gui.GuiTextField;
import net.minecraft.client.resources.I18n;
import org.lwjgl.input.Keyboard;

/**
 * Edits a list of strings, such as the server list or the entity list: "Done" saves and is disabled while an entry is
 * invalid, which is shown in red, and "Cancel" or Escape discards the changes. Blank entries are dropped.
 */
public final class StringListScreen extends GuiScreen {
	private static final int ADD_BUTTON_ID = 0;
	private static final int DONE_BUTTON_ID = 1;
	private static final int CANCEL_BUTTON_ID = 2;
	private static final int WHITE = 0xFFFFFF;
	private static final int GRAY = 0xA0A0A0;
	/** {@link GuiTextField}'s default text color. */
	private static final int DEFAULT_TEXT_COLOR = 0xE0E0E0;
	private static final int INVALID_TEXT_COLOR = 0xFF0000;
	private static final int HINT_TEXT_COLOR = 0x808080;
	private static final int ROW_WIDTH = 310;
	private static final int ROW_HEIGHT = 24;
	private static final int WIDGET_HEIGHT = 20;
	private static final int REMOVE_BUTTON_WIDTH = 50;
	private static final int FOOTER_BUTTON_WIDTH = 100;
	private static final int SPACING = 4;
	private static final int TITLE_Y = 12;
	private static final int LIST_TOP = 40;
	private static final int LIST_BOTTOM_MARGIN = 36;

	/**
	 * What a list screen edits.
	 */
	public static final class Spec {
		final String titleKey;
		final String subtitleKey;
		final String hintKey;
		final int maxLength;
		final Predicate<String> isValid;
		final List<String> entries;
		final Consumer<List<String>> save;

		/**
		 * @param titleKey    translation key of the screen's title
		 * @param subtitleKey translation key of a line below the title that says what the list is used for
		 * @param hintKey     translation key of the grey text shown in an empty entry
		 * @param maxLength   the longest entry the text fields accept
		 * @param isValid     whether a non-blank entry may be saved
		 * @param entries     the entries to start with
		 * @param save        receives the trimmed, non-blank entries when the player presses "Done"
		 */
		public Spec(final String titleKey, final String subtitleKey, final String hintKey, final int maxLength,
				final Predicate<String> isValid, final List<String> entries, final Consumer<List<String>> save) {
			this.titleKey = titleKey;
			this.subtitleKey = subtitleKey;
			this.hintKey = hintKey;
			this.maxLength = maxLength;
			this.isValid = isValid;
			this.entries = new ArrayList<>(entries);
			this.save = save;
		}
	}

	private final GuiScreen parent;
	private final Spec spec;
	/** The edited entries; kept outside {@link #initGui()} so resizing the window keeps them. */
	private final List<ListEntry> entries = new ArrayList<>();
	private EntryList entryList;
	private GuiButton addButton;
	private GuiButton doneButton;

	public StringListScreen(final GuiScreen parent, final Spec spec) {
		this.parent = parent;
		this.spec = spec;
		for (String entry : spec.entries) {
			this.entries.add(new ListEntry(entry));
		}
	}

	@Override
	public void initGui() {
		Keyboard.enableRepeatEvents(true);
		this.buttonList.clear();
		int x = this.width / 2 - (3 * FOOTER_BUTTON_WIDTH + 2 * SPACING) / 2;
		int y = this.height - 27;
		this.addButton = new GuiButton(ADD_BUTTON_ID, x, y, FOOTER_BUTTON_WIDTH, WIDGET_HEIGHT,
				I18n.format(SettingKeys.LIST_ADD));
		this.buttonList.add(this.addButton);
		this.doneButton = new GuiButton(DONE_BUTTON_ID, x + FOOTER_BUTTON_WIDTH + SPACING, y, FOOTER_BUTTON_WIDTH,
				WIDGET_HEIGHT, I18n.format("gui.done"));
		this.buttonList.add(this.doneButton);
		this.buttonList.add(new GuiButton(CANCEL_BUTTON_ID, x + 2 * (FOOTER_BUTTON_WIDTH + SPACING), y, FOOTER_BUTTON_WIDTH,
				WIDGET_HEIGHT, I18n.format("gui.cancel")));

		this.entryList = new EntryList();
		this.updateDoneButton();
	}

	@Override
	public void onGuiClosed() {
		Keyboard.enableRepeatEvents(false);
	}

	@Override
	public void updateScreen() {
		for (ListEntry entry : this.entries) {
			entry.textField.updateCursorCounter();
		}
	}

	@Override
	public void handleMouseInput() throws IOException {
		super.handleMouseInput();
		this.entryList.handleMouseInput();
	}

	@Override
	protected void mouseClicked(final int mouseX, final int mouseY, final int mouseButton) throws IOException {
		for (ListEntry entry : this.entries) {
			entry.textField.setFocused(false);
		}
		super.mouseClicked(mouseX, mouseY, mouseButton);
		this.entryList.mouseClicked(mouseX, mouseY, mouseButton);
	}

	@Override
	protected void mouseReleased(final int mouseX, final int mouseY, final int state) {
		super.mouseReleased(mouseX, mouseY, state);
		this.entryList.mouseReleased(mouseX, mouseY, state);
	}

	@Override
	protected void keyTyped(final char typedChar, final int keyCode) {
		if (keyCode == Keyboard.KEY_ESCAPE) {
			this.close();
			return;
		}
		for (ListEntry entry : this.entries) {
			if (entry.textField.isFocused()) {
				entry.textField.textboxKeyTyped(typedChar, keyCode);
				entry.validate();
			}
		}
		this.updateDoneButton();
	}

	@Override
	protected void actionPerformed(final GuiButton button) {
		if (!button.enabled) {
			return;
		}
		switch (button.id) {
			case ADD_BUTTON_ID:
				this.addEntry();
				break;
			case DONE_BUTTON_ID:
				this.saveAndClose();
				break;
			case CANCEL_BUTTON_ID:
				this.close();
				break;
			default:
				break;
		}
	}

	@Override
	public void drawScreen(final int mouseX, final int mouseY, final float partialTicks) {
		this.drawDefaultBackground();
		this.entryList.drawScreen(mouseX, mouseY, partialTicks);
		this.drawCenteredString(this.fontRendererObj, I18n.format(this.spec.titleKey), this.width / 2, TITLE_Y, WHITE);
		this.drawCenteredString(this.fontRendererObj, I18n.format(this.spec.subtitleKey), this.width / 2,
				TITLE_Y + this.fontRendererObj.FONT_HEIGHT + SPACING, GRAY);
		super.drawScreen(mouseX, mouseY, partialTicks);
	}

	/** Whether each entry may be saved, in order, so the game test can check the validation. */
	List<Boolean> validity() {
		List<Boolean> validity = new ArrayList<>();
		for (ListEntry entry : this.entries) {
			validity.add(entry.valid);
		}
		return Collections.unmodifiableList(validity);
	}

	/** Whether "Done" can be pressed. */
	boolean canSave() {
		return this.doneButton.enabled;
	}

	/** The "Add" button, so the game test can press it. */
	GuiButton addButton() {
		return this.addButton;
	}

	/** The "Done" button, so the game test can press it. */
	GuiButton doneButton() {
		return this.doneButton;
	}

	private void close() {
		this.mc.displayGuiScreen(this.parent);
	}

	private void saveAndClose() {
		List<String> entries = new ArrayList<>();
		for (ListEntry entry : this.entries) {
			String text = entry.textField.getText().trim();
			if (!text.isEmpty()) {
				entries.add(text);
			}
		}
		this.spec.save.accept(entries);
		this.close();
	}

	private void addEntry() {
		for (ListEntry entry : this.entries) {
			entry.textField.setFocused(false);
		}
		ListEntry entry = new ListEntry("");
		this.entries.add(entry);
		entry.textField.setFocused(true);
		this.entryList.scrollBy(this.entries.size() * ROW_HEIGHT);
		this.updateDoneButton();
	}

	private void removeEntry(final ListEntry entry) {
		this.entries.remove(entry);
		this.updateDoneButton();
	}

	private void updateDoneButton() {
		boolean allValid = true;
		for (ListEntry entry : this.entries) {
			allValid &= entry.valid;
		}
		if (this.doneButton != null) {
			this.doneButton.enabled = allValid;
		}
	}

	private final class EntryList extends GuiListExtended {
		private EntryList() {
			super(StringListScreen.this.mc, StringListScreen.this.width, StringListScreen.this.height, LIST_TOP,
					StringListScreen.this.height - LIST_BOTTOM_MARGIN, ROW_HEIGHT);
		}

		@Override
		public ListEntry getListEntry(final int index) {
			return StringListScreen.this.entries.get(index);
		}

		@Override
		protected int getSize() {
			return StringListScreen.this.entries.size();
		}

		@Override
		public int getListWidth() {
			return ROW_WIDTH;
		}

		@Override
		protected int getScrollBarX() {
			return this.width / 2 + ROW_WIDTH / 2 + 10;
		}
	}

	private final class ListEntry implements GuiListExtended.IGuiListEntry {
		private final GuiTextField textField;
		private final GuiButton removeButton;
		private boolean valid;

		private ListEntry(final String text) {
			this.textField = new GuiTextField(0, Minecraft.getMinecraft().fontRendererObj, 0, 0,
					ROW_WIDTH - REMOVE_BUTTON_WIDTH - SPACING, WIDGET_HEIGHT);
			this.textField.setMaxStringLength(StringListScreen.this.spec.maxLength);
			this.textField.setText(text);
			this.removeButton = new GuiButton(0, 0, 0, REMOVE_BUTTON_WIDTH, WIDGET_HEIGHT, "");
			this.validate();
		}

		private void validate() {
			String text = this.textField.getText();
			this.valid = text.trim().isEmpty() || StringListScreen.this.spec.isValid.test(text.trim());
			this.textField.setTextColor(this.valid ? DEFAULT_TEXT_COLOR : INVALID_TEXT_COLOR);
		}

		@Override
		public void drawEntry(final int slotIndex, final int x, final int y, final int listWidth, final int slotHeight,
				final int mouseX, final int mouseY, final boolean isSelected) {
			int left = StringListScreen.this.width / 2 - ROW_WIDTH / 2;
			this.textField.xPosition = left + 1;
			this.textField.yPosition = y;
			this.textField.drawTextBox();
			if (this.textField.getText().isEmpty() && !this.textField.isFocused()) {
				StringListScreen.this.fontRendererObj.drawString(I18n.format(StringListScreen.this.spec.hintKey), left + 5,
						y + (WIDGET_HEIGHT - StringListScreen.this.fontRendererObj.FONT_HEIGHT) / 2, HINT_TEXT_COLOR);
			}
			this.removeButton.xPosition = left + ROW_WIDTH - REMOVE_BUTTON_WIDTH;
			this.removeButton.yPosition = y;
			this.removeButton.displayString = I18n.format(SettingKeys.LIST_REMOVE);
			this.removeButton.drawButton(StringListScreen.this.mc, mouseX, mouseY);
		}

		@Override
		public boolean mousePressed(final int slotIndex, final int mouseX, final int mouseY, final int mouseButton,
				final int relativeX, final int relativeY) {
			if (mouseButton == 0 && this.removeButton.mousePressed(StringListScreen.this.mc, mouseX, mouseY)) {
				this.removeButton.playPressSound(StringListScreen.this.mc.getSoundHandler());
				StringListScreen.this.removeEntry(this);
				return true;
			}
			this.textField.mouseClicked(mouseX, mouseY, mouseButton);
			return this.textField.isFocused();
		}

		@Override
		public void mouseReleased(final int slotIndex, final int x, final int y, final int mouseButton,
				final int relativeX, final int relativeY) {
		}

		@Override
		public void setSelected(final int slotIndex, final int x, final int y) {
		}
	}
}
