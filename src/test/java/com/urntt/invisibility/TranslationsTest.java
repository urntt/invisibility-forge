package com.urntt.invisibility;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotNull;

import com.urntt.invisibility.compat.oneconfig.OneConfigLabels;
import com.urntt.invisibility.config.ConfigMode;
import com.urntt.invisibility.config.DisplayStyle;
import com.urntt.invisibility.config.EntityFilterMode;
import com.urntt.invisibility.config.MultiplayerMode;
import com.urntt.invisibility.config.SettingKeys;
import java.io.BufferedReader;
import java.io.IOException;
import java.io.InputStream;
import java.io.InputStreamReader;
import java.lang.reflect.Field;
import java.lang.reflect.Modifier;
import java.nio.charset.StandardCharsets;
import java.util.Arrays;
import java.util.LinkedHashMap;
import java.util.Map;
import java.util.TreeSet;
import org.junit.jupiter.api.Test;

/**
 * Checks that both translations hold exactly the keys the mod uses, and that OneConfig's English labels repeat the
 * English translation.
 */
class TranslationsTest {
	private static final String LANG_DIRECTORY = "/assets/" + Invisibility.MOD_ID + "/lang/";

	@Test
	void bothLanguagesHoldExactlyTheUsedKeys() throws IOException {
		TreeSet<String> used = usedKeys();
		assertEquals(used, new TreeSet<>(load("en_US").keySet()), "en_US.lang should hold exactly the keys in use");
		assertEquals(used, new TreeSet<>(load("zh_CN").keySet()), "zh_CN.lang should hold exactly the keys in use");
	}

	@Test
	void oneConfigLabelsRepeatTheEnglishTranslation() throws IOException {
		Map<String, String> english = load("en_US");
		for (Map.Entry<String, String> label : OneConfigLabels.TRANSLATED.entrySet()) {
			assertEquals(english.get(label.getKey()), label.getValue(), "OneConfig's label for " + label.getKey());
		}
	}

	/** The keys the code refers to, directly or through the enums' labels and the settings' descriptions. */
	private static TreeSet<String> usedKeys() throws IOException {
		TreeSet<String> keys = new TreeSet<>(Arrays.asList(Invisibility.KEY_CATEGORY, Invisibility.TOGGLE_KEY_NAME,
				Invisibility.OPEN_SETTINGS_KEY_NAME, Invisibility.BLOCKED_MESSAGE_KEY, Invisibility.UNAVAILABLE_MESSAGE_KEY));
		for (Field field : SettingKeys.class.getFields()) {
			if (Modifier.isStatic(field.getModifiers()) && !field.getName().equals("DESCRIPTION")) {
				try {
					keys.add((String) field.get(null));
				} catch (IllegalAccessException e) {
					throw new AssertionError(e);
				}
			}
		}
		// Settings whose tooltip is their own description.
		for (String key : Arrays.asList(SettingKeys.ENABLED, SettingKeys.SINGLEPLAYER_DEFAULT,
				SettingKeys.MULTIPLAYER_DEFAULT, SettingKeys.RESET_ON_WORLD_EXIT, SettingKeys.RESET_ON_GAME_EXIT,
				SettingKeys.EDIT_ENTITIES, SettingKeys.EDIT_SERVERS)) {
			keys.add(key + SettingKeys.DESCRIPTION);
		}
		for (ConfigMode mode : ConfigMode.values()) {
			keys.add(mode.labelKey());
			keys.add(mode.descriptionKey());
		}
		for (MultiplayerMode mode : MultiplayerMode.values()) {
			keys.add(mode.labelKey());
			keys.add(mode.descriptionKey());
		}
		for (DisplayStyle style : DisplayStyle.values()) {
			keys.add(style.labelKey());
			keys.add(style.descriptionKey());
		}
		for (EntityFilterMode filterMode : EntityFilterMode.values()) {
			keys.add(filterMode.labelKey());
			keys.add(filterMode.descriptionKey());
		}
		return keys;
	}

	/** Reads a 1.8.9 {@code .lang} file: one {@code key=value} per line. */
	private static Map<String, String> load(final String language) throws IOException {
		Map<String, String> entries = new LinkedHashMap<>();
		try (InputStream stream = TranslationsTest.class.getResourceAsStream(LANG_DIRECTORY + language + ".lang")) {
			assertNotNull(stream, language + ".lang should exist");
			BufferedReader reader = new BufferedReader(new InputStreamReader(stream, StandardCharsets.UTF_8));
			String line;
			while ((line = reader.readLine()) != null) {
				if (!line.isEmpty() && !line.startsWith("#")) {
					String[] parts = line.split("=", 2);
					assertEquals(2, parts.length, "every line should be key=value: " + line);
					assertEquals(null, entries.put(parts[0], parts[1]), "duplicate key " + parts[0]);
				}
			}
		}
		return entries;
	}
}
