package com.urntt.invisibility.config;

import com.google.gson.annotations.SerializedName;

/**
 * Where the settings come from.
 */
public enum ConfigMode {
	/** The feature is never active, and the toggle key changes nothing. */
	@SerializedName("disabled")
	DISABLED("disabled"),

	/** The mod's own settings apply. */
	@SerializedName("custom")
	CUSTOM("custom"),

	/** The settings registered with OneConfig apply. Only available while OneConfig is installed. */
	@SerializedName("oneconfig")
	ONECONFIG("oneconfig");

	private final String id;

	ConfigMode(final String id) {
		this.id = id;
	}

	/** Translation key of the mode's name. */
	public String labelKey() {
		return SettingKeys.MODE + "." + this.id;
	}

	/** Translation key of a sentence describing the mode. */
	public String descriptionKey() {
		return this.labelKey() + SettingKeys.DESCRIPTION;
	}
}
