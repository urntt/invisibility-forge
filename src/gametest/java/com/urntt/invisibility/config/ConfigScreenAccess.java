package com.urntt.invisibility.config;

import java.io.IOException;
import java.io.UncheckedIOException;
import java.util.List;
import java.util.Map;
import net.minecraft.client.gui.GuiButton;
import net.minecraft.client.gui.GuiScreen;
import org.lwjgl.input.Keyboard;

/**
 * Lets the client game test, which lives in another package, inspect the configuration screens and use them the way
 * the mouse and keyboard do. Call it on the client thread, after the screen has been drawn at least once, so the
 * buttons have their positions.
 */
public final class ConfigScreenAccess {
	/** Width the configuration screen wraps its tooltips at. */
	public static final int TOOLTIP_WIDTH = InvisibilityConfigScreen.TOOLTIP_WIDTH;

	private ConfigScreenAccess() {
	}

	/** The buttons in the screen's list by the translation key of their caption. */
	public static Map<String, GuiButton> buttons(final InvisibilityConfigScreen screen) {
		return screen.buttons();
	}

	/** The wrapped lines of the tooltip of the button whose caption has {@code key}. */
	public static List<String> tooltipLines(final InvisibilityConfigScreen screen, final String key) {
		return screen.tooltipLines(key);
	}

	/** The server list's editor, as the screen's "Server List..." button opens it. */
	public static StringListScreen serverListScreen(final InvisibilityConfigScreen screen) {
		return screen.serverListScreen();
	}

	/** Presses and releases the left mouse button over the center of {@code button}. */
	public static void click(final GuiScreen screen, final GuiButton button) {
		int x = button.xPosition + button.width / 2;
		int y = button.yPosition + button.height / 2;
		try {
			if (screen instanceof InvisibilityConfigScreen) {
				((InvisibilityConfigScreen) screen).mouseClicked(x, y, 0);
				((InvisibilityConfigScreen) screen).mouseReleased(x, y, 0);
			} else {
				((StringListScreen) screen).mouseClicked(x, y, 0);
				((StringListScreen) screen).mouseReleased(x, y, 0);
			}
		} catch (IOException e) {
			throw new UncheckedIOException(e);
		}
	}

	/** Presses "Add" on a list screen and types {@code text} into the new entry. */
	public static void addEntry(final StringListScreen screen, final String text) {
		click(screen, screen.addButton());
		for (char c : text.toCharArray()) {
			screen.keyTyped(c, 0);
		}
	}

	/** Presses "Done" on a list screen, which saves its entries. */
	public static void save(final StringListScreen screen) {
		click(screen, screen.doneButton());
	}

	/** Presses Escape on a list screen, which leaves it without saving. */
	public static void cancel(final StringListScreen screen) {
		screen.keyTyped('\0', Keyboard.KEY_ESCAPE);
	}

	/** Whether each entry of a list screen may be saved, in order. */
	public static List<Boolean> validity(final StringListScreen screen) {
		return screen.validity();
	}

	/** Whether "Done" on a list screen can be pressed. */
	public static boolean canSave(final StringListScreen screen) {
		return screen.canSave();
	}
}
