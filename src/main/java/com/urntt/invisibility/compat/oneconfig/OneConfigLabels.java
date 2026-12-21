package com.urntt.invisibility.compat.oneconfig;

import com.urntt.invisibility.config.SettingKeys;
import java.util.Collections;
import java.util.LinkedHashMap;
import java.util.Map;

/**
 * The texts of the mod's page in OneConfig. OneConfig 0.2.2 shows the names and descriptions in its option
 * annotations as they are, without translating them, so they are English. Where the configuration screen has the same
 * text, the label repeats its English translation, and {@link #TRANSLATED} records which key it repeats, so a unit
 * test keeps both in step. This class references no OneConfig classes.
 */
public final class OneConfigLabels {
	public static final String SECTION_DISPLAY = "Display";
	public static final String SECTION_ENTITIES = "Entities";

	public static final String STYLE = "Style";
	/** Only on OneConfig's page; the configuration screen describes the selected style instead. */
	public static final String STYLE_DESCRIPTION = "How invisible entities are shown. Translucent draws mobs, players, "
			+ "and armor stands the way you see invisible teammates. Visible draws them as if they were not invisible.";
	public static final String STYLE_TRANSLUCENT = "Translucent";
	public static final String STYLE_VISIBLE = "Visible";

	public static final String FILTER_MODE = "Filter";
	/** Only on OneConfig's page; the configuration screen describes the selected filter mode instead. */
	public static final String FILTER_MODE_DESCRIPTION = "Whether the entity list names the entity types to leave out "
			+ "(Blacklist) or the only ones to show (Whitelist).";
	public static final String FILTER_MODE_BLACKLIST = "Blacklist";
	public static final String FILTER_MODE_WHITELIST = "Whitelist";

	public static final String ENTITIES = "Entity List";
	/** Only on OneConfig's page, which edits the list as one text. */
	public static final String ENTITIES_DESCRIPTION = "The entity types the filter uses, separated by commas, by the "
			+ "names /summon uses, for example ArmorStand, and Player for players.";
	/** Only on OneConfig's page. */
	public static final String ENTITIES_PLACEHOLDER = "ArmorStand, Zombie";

	/** The labels that repeat a translation, by the translation key they repeat. */
	public static final Map<String, String> TRANSLATED;

	static {
		Map<String, String> translated = new LinkedHashMap<>();
		translated.put(SettingKeys.SECTION_DISPLAY, SECTION_DISPLAY);
		translated.put(SettingKeys.SECTION_ENTITIES, SECTION_ENTITIES);
		translated.put(SettingKeys.STYLE, STYLE);
		translated.put(SettingKeys.STYLE_TRANSLUCENT, STYLE_TRANSLUCENT);
		translated.put(SettingKeys.STYLE_VISIBLE, STYLE_VISIBLE);
		translated.put(SettingKeys.FILTER_MODE, FILTER_MODE);
		translated.put(SettingKeys.FILTER_MODE_BLACKLIST, FILTER_MODE_BLACKLIST);
		translated.put(SettingKeys.FILTER_MODE_WHITELIST, FILTER_MODE_WHITELIST);
		translated.put(SettingKeys.ENTITIES_TITLE, ENTITIES);
		TRANSLATED = Collections.unmodifiableMap(translated);
	}

	private OneConfigLabels() {
	}
}
