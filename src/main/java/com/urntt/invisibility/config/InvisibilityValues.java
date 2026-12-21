package com.urntt.invisibility.config;

import java.util.Objects;

/**
 * An immutable set of settings.
 */
public final class InvisibilityValues implements InvisibilitySettings {
	/** The defaults of the mod's own settings: the feature is off, and every server is ruled out. */
	public static final InvisibilityValues DEFAULTS = new InvisibilityValues(false, DisplayRules.DEFAULTS,
			SceneRules.DEFAULTS);

	/**
	 * The defaults of the OneConfig settings: the feature is off until the player turns it on with the toggle on the
	 * mod's OneConfig card, and then applies in singleplayer and on every server.
	 */
	public static final InvisibilityValues ONECONFIG_DEFAULTS = new InvisibilityValues(false, DisplayRules.DEFAULTS,
			null);

	/** Applied in disabled mode: the feature is off, and nothing would turn it on. */
	public static final InvisibilityValues DISABLED = new InvisibilityValues(false, DisplayRules.DEFAULTS,
			SceneRules.DEFAULTS);

	private final boolean enabled;
	private final DisplayRules displayRules;
	private final SceneRules sceneRules;

	/**
	 * @param enabled      the main toggle
	 * @param displayRules how invisible entities are shown, and which of them
	 * @param sceneRules   where the feature may be active and what a reset restores, or {@code null} for everywhere and
	 *                     nothing
	 */
	public InvisibilityValues(final boolean enabled, final DisplayRules displayRules, final SceneRules sceneRules) {
		this.enabled = enabled;
		this.displayRules = Objects.requireNonNull(displayRules);
		this.sceneRules = sceneRules;
	}

	/** Copies the current values of {@code settings}. */
	public static InvisibilityValues copyOf(final InvisibilitySettings settings) {
		return new InvisibilityValues(settings.enabled(), settings.displayRules(), settings.sceneRules());
	}

	@Override
	public boolean enabled() {
		return this.enabled;
	}

	@Override
	public DisplayRules displayRules() {
		return this.displayRules;
	}

	@Override
	public SceneRules sceneRules() {
		return this.sceneRules;
	}

	@Override
	public boolean equals(final Object other) {
		if (this == other) {
			return true;
		}
		if (!(other instanceof InvisibilityValues)) {
			return false;
		}
		InvisibilityValues values = (InvisibilityValues) other;
		return this.enabled == values.enabled && this.displayRules.equals(values.displayRules)
				&& Objects.equals(this.sceneRules, values.sceneRules);
	}

	@Override
	public int hashCode() {
		return Objects.hash(this.enabled, this.displayRules, this.sceneRules);
	}

	@Override
	public String toString() {
		return "InvisibilityValues[enabled=" + this.enabled + ", displayRules=" + this.displayRules + ", sceneRules="
				+ this.sceneRules + "]";
	}
}
