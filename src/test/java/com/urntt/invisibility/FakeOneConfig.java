package com.urntt.invisibility;

import com.urntt.invisibility.config.DisplayRules;
import com.urntt.invisibility.config.EditableSettings;
import com.urntt.invisibility.config.InvisibilityValues;
import com.urntt.invisibility.config.SceneRules;

/** Stands in for the settings OneConfig holds: the card toggle, the display rules, and no scene rules. */
public final class FakeOneConfig implements EditableSettings {
	private boolean enabled = InvisibilityValues.ONECONFIG_DEFAULTS.enabled();
	private DisplayRules displayRules = InvisibilityValues.ONECONFIG_DEFAULTS.displayRules();

	@Override
	public boolean enabled() {
		return this.enabled;
	}

	@Override
	public void setEnabled(final boolean enabled) {
		this.enabled = enabled;
	}

	@Override
	public DisplayRules displayRules() {
		return this.displayRules;
	}

	@Override
	public void setDisplayRules(final DisplayRules displayRules) {
		this.displayRules = displayRules;
	}

	@Override
	public SceneRules sceneRules() {
		return null;
	}
}
