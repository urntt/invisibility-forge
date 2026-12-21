package com.urntt.invisibility.config;

import com.google.gson.annotations.SerializedName;
import java.util.Arrays;
import java.util.Collections;
import java.util.List;

/**
 * Decides which entity types the entity list selects.
 */
public enum EntityFilterMode {
	/** Every entity type except those in the entity list is shown. */
	@SerializedName("blacklist")
	BLACKLIST(SettingKeys.FILTER_MODE_BLACKLIST),

	/** Only the entity types in the entity list are shown. */
	@SerializedName("whitelist")
	WHITELIST(SettingKeys.FILTER_MODE_WHITELIST);

	/** The values in the order the configuration screen and OneConfig's dropdown list them. */
	public static final List<EntityFilterMode> VALUES = Collections.unmodifiableList(Arrays.asList(values()));

	private final String key;

	EntityFilterMode(final String key) {
		this.key = key;
	}

	/** Translation key of the filter mode's name. */
	public String labelKey() {
		return this.key;
	}

	/** Translation key of a sentence describing the filter mode. */
	public String descriptionKey() {
		return this.key + SettingKeys.DESCRIPTION;
	}

	/** The filter mode after this one, wrapping around, as cycled by the configuration screen. */
	public EntityFilterMode next() {
		return VALUES.get((VALUES.indexOf(this) + 1) % VALUES.size());
	}

	/** The value at {@code index} in {@link #VALUES}, or the default for an index out of range. */
	public static EntityFilterMode byIndex(final int index) {
		return index >= 0 && index < VALUES.size() ? VALUES.get(index) : DisplayRules.DEFAULTS.filterMode();
	}
}
