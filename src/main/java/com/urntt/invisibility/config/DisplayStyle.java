package com.urntt.invisibility.config;

import com.google.gson.annotations.SerializedName;
import java.util.Arrays;
import java.util.Collections;
import java.util.List;

/**
 * How invisible entities are drawn while the feature is active.
 */
public enum DisplayStyle {
	/**
	 * Living entities are drawn the way vanilla draws invisible teammates of a team that sees friendly invisibles.
	 * Other entities have no translucent look and are drawn normally.
	 */
	@SerializedName("translucent")
	TRANSLUCENT(SettingKeys.STYLE_TRANSLUCENT),

	/** Entities are drawn as if they were not invisible. */
	@SerializedName("visible")
	VISIBLE(SettingKeys.STYLE_VISIBLE);

	/** The values in the order the configuration screen and OneConfig's dropdown list them. */
	public static final List<DisplayStyle> VALUES = Collections.unmodifiableList(Arrays.asList(values()));

	private final String key;

	DisplayStyle(final String key) {
		this.key = key;
	}

	/** Translation key of the style's name. */
	public String labelKey() {
		return this.key;
	}

	/** Translation key of a sentence describing the style. */
	public String descriptionKey() {
		return this.key + SettingKeys.DESCRIPTION;
	}

	/** The style after this one, wrapping around, as cycled by the configuration screen. */
	public DisplayStyle next() {
		return VALUES.get((VALUES.indexOf(this) + 1) % VALUES.size());
	}

	/** The value at {@code index} in {@link #VALUES}, or the default for an index out of range. */
	public static DisplayStyle byIndex(final int index) {
		return index >= 0 && index < VALUES.size() ? VALUES.get(index) : DisplayRules.DEFAULTS.style();
	}
}
