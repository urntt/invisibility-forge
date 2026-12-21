package com.urntt.invisibility.config;

import com.google.gson.annotations.SerializedName;

/**
 * Decides on which multiplayer servers the feature may be active. On servers it rules out, invisible entities stay
 * hidden regardless of the toggle state.
 */
public enum MultiplayerMode {
	/** The feature is never active in multiplayer. */
	@SerializedName("disabled")
	DISABLED("disabled"),
	/** The feature may be active only on servers in the server list. */
	@SerializedName("whitelist")
	WHITELIST("whitelist"),
	/** The feature may be active on every server except those in the server list. */
	@SerializedName("blacklist")
	BLACKLIST("blacklist");

	private final String id;

	MultiplayerMode(final String id) {
		this.id = id;
	}

	/** Translation key of the mode's name. */
	public String labelKey() {
		return SettingKeys.MULTIPLAYER_MODE + "." + this.id;
	}

	/** Translation key of a sentence describing the mode. */
	public String descriptionKey() {
		return this.labelKey() + SettingKeys.DESCRIPTION;
	}

	/** The mode after this one, wrapping around, as cycled by the configuration screen. */
	public MultiplayerMode next() {
		MultiplayerMode[] modes = values();
		return modes[(this.ordinal() + 1) % modes.length];
	}
}
