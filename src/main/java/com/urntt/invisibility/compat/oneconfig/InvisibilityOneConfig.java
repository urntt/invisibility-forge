package com.urntt.invisibility.compat.oneconfig;

import cc.polyfrost.oneconfig.config.Config;
import cc.polyfrost.oneconfig.config.annotations.Dropdown;
import cc.polyfrost.oneconfig.config.annotations.Text;
import cc.polyfrost.oneconfig.config.data.Mod;
import cc.polyfrost.oneconfig.config.data.ModType;
import cc.polyfrost.oneconfig.config.data.OptionSize;
import com.urntt.invisibility.Invisibility;
import com.urntt.invisibility.compat.OneConfigBridge;
import com.urntt.invisibility.config.DisplayRules;
import com.urntt.invisibility.config.DisplayStyle;
import com.urntt.invisibility.config.EditableSettings;
import com.urntt.invisibility.config.EntityFilterMode;
import com.urntt.invisibility.config.InvisibilityValues;
import com.urntt.invisibility.config.SceneRules;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;

/**
 * The settings OneConfig manages in OneConfig mode: the main toggle, which is the toggle on the mod's card in
 * OneConfig's mod list and off by default, and the display style, the filter mode, and the entity list on the mod's
 * page. There are no defaults, reset rules, or multiplayer rules; OneConfig's profiles take their place, so once the
 * toggle is on, invisible entities are shown in singleplayer and on every server.
 */
public final class InvisibilityOneConfig extends Config implements EditableSettings {
	// OneConfig's Gson only leaves out transient fields, so every field that is no setting is transient, the constants
	// included.

	/** The mod icon, as named in {@code mcmod.info}, as a resource path for OneConfig's mod card. */
	private static final transient String ICON_PATH = "/assets/" + Invisibility.MOD_ID + "/icon.png";
	/** Separates the entries of the entity list in its text field. */
	private static final transient String ENTITY_SEPARATOR = ",";

	/** An index into {@link DisplayStyle#VALUES}; the options are listed in the same order. */
	@Dropdown(
			name = OneConfigLabels.STYLE,
			description = OneConfigLabels.STYLE_DESCRIPTION,
			subcategory = OneConfigLabels.SECTION_DISPLAY,
			options = {OneConfigLabels.STYLE_TRANSLUCENT, OneConfigLabels.STYLE_VISIBLE})
	public int style = DisplayStyle.VALUES.indexOf(InvisibilityValues.ONECONFIG_DEFAULTS.displayRules().style());

	/** An index into {@link EntityFilterMode#VALUES}; the options are listed in the same order. */
	@Dropdown(
			name = OneConfigLabels.FILTER_MODE,
			description = OneConfigLabels.FILTER_MODE_DESCRIPTION,
			subcategory = OneConfigLabels.SECTION_ENTITIES,
			options = {OneConfigLabels.FILTER_MODE_BLACKLIST, OneConfigLabels.FILTER_MODE_WHITELIST})
	public int filterMode = EntityFilterMode.VALUES.indexOf(
			InvisibilityValues.ONECONFIG_DEFAULTS.displayRules().filterMode());

	/** The entity list as one text, its entries separated by commas; OneConfig 0.2.2 has no list option. */
	@Text(
			name = OneConfigLabels.ENTITIES,
			description = OneConfigLabels.ENTITIES_DESCRIPTION,
			subcategory = OneConfigLabels.SECTION_ENTITIES,
			placeholder = OneConfigLabels.ENTITIES_PLACEHOLDER,
			size = OptionSize.DUAL)
	public String entities = join(InvisibilityValues.ONECONFIG_DEFAULTS.displayRules().entities());

	/** The display rules last built from the fields, which OneConfig's page changes directly. */
	private transient DisplayRules cachedRules = InvisibilityValues.ONECONFIG_DEFAULTS.displayRules();
	private transient int cachedStyle = this.style;
	private transient int cachedFilterMode = this.filterMode;
	private transient String cachedEntities = this.entities;

	public InvisibilityOneConfig() {
		// The card's toggle is OneConfig's own "enabled" field, so the mod's main toggle is that field.
		super(new Mod(Invisibility.MOD_ID, ModType.UTIL_QOL, ICON_PATH), OneConfigBridge.CONFIG_FILE_NAME,
				InvisibilityValues.ONECONFIG_DEFAULTS.enabled(), true);
		this.initialize();
	}

	@Override
	public boolean enabled() {
		return this.enabled;
	}

	/** Changes the toggle on the mod's card and saves it right away, as every setter of the mod's own config does. */
	@Override
	public void setEnabled(final boolean enabled) {
		this.enabled = enabled;
		this.save();
	}

	/**
	 * Builds the display rules from the fields. The renderer reads them for every entity it draws, so they are rebuilt
	 * only when OneConfig's page or {@link #setDisplayRules} changed a field.
	 */
	@Override
	public DisplayRules displayRules() {
		String entities = this.entities != null ? this.entities : "";
		if (this.style != this.cachedStyle || this.filterMode != this.cachedFilterMode
				|| !entities.equals(this.cachedEntities)) {
			this.cachedStyle = this.style;
			this.cachedFilterMode = this.filterMode;
			this.cachedEntities = entities;
			this.cachedRules = new DisplayRules(DisplayStyle.byIndex(this.style), EntityFilterMode.byIndex(this.filterMode),
					split(entities));
		}
		return this.cachedRules;
	}

	/** Changes every display setting, then saves once. */
	@Override
	public void setDisplayRules(final DisplayRules displayRules) {
		this.style = DisplayStyle.VALUES.indexOf(displayRules.style());
		this.filterMode = EntityFilterMode.VALUES.indexOf(displayRules.filterMode());
		this.entities = join(displayRules.entities());
		this.save();
	}

	/** OneConfig has no scene rules; its profiles take their place. */
	@Override
	public SceneRules sceneRules() {
		return InvisibilityValues.ONECONFIG_DEFAULTS.sceneRules();
	}

	private static String join(final List<String> entities) {
		StringBuilder text = new StringBuilder();
		for (String entity : entities) {
			if (text.length() > 0) {
				text.append(ENTITY_SEPARATOR).append(' ');
			}
			text.append(entity);
		}
		return text.toString();
	}

	private static List<String> split(final String text) {
		return new ArrayList<>(Arrays.asList(text.split(ENTITY_SEPARATOR)));
	}
}
