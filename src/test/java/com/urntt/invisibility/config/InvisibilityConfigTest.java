package com.urntt.invisibility.config;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertSame;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.Arrays;
import java.util.Collections;
import java.util.Optional;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

/**
 * Checks the mod's own configuration without OneConfig, which these tests never register.
 */
class InvisibilityConfigTest {
	@TempDir
	Path directory;

	@Test
	void missingFileIsCreatedWithDefaults() {
		Path path = this.directory.resolve("invisibility.json");
		InvisibilityConfig config = InvisibilityConfig.load(path);

		assertFalse(config.enabled(), "the feature should be off by default");
		assertEquals(DisplayRules.DEFAULTS, config.displayRules());
		assertEquals(DisplayStyle.TRANSLUCENT, config.displayRules().style(), "translucent should be the default");
		assertEquals(EntityFilterMode.BLACKLIST, config.displayRules().filterMode());
		assertTrue(config.displayRules().entities().isEmpty(), "the entity list should start empty");
		assertEquals(SceneRules.DEFAULTS, config.sceneRules());
		assertEquals(InvisibilityValues.DEFAULTS, InvisibilityValues.copyOf(config));
		assertNull(config.storedMode(), "no mode should be chosen yet");
		assertEquals(ConfigMode.CUSTOM, config.effectiveMode(), "without OneConfig, custom mode should apply");
		assertTrue(Files.exists(path), "a missing config file should be created");
		assertFalse(read(path).contains("\"mode\""), "an unchosen mode should not be written");
	}

	@Test
	void settingsAreSavedImmediately() {
		Path path = this.directory.resolve("invisibility.json");
		InvisibilityConfig config = InvisibilityConfig.load(path);
		config.setMode(ConfigMode.DISABLED);
		config.setEnabled(true);
		config.setDisplayRules(new DisplayRules(DisplayStyle.VISIBLE, EntityFilterMode.WHITELIST,
				Arrays.asList("ArmorStand", "Player")));
		config.setSingleplayerDefault(true);
		config.setMultiplayerDefault(true);
		config.setResetOnWorldExit(true);
		config.setResetOnGameExit(true);
		config.setMultiplayerMode(MultiplayerMode.BLACKLIST);
		config.setServers(Arrays.asList("mc.example.com", "192.168.1.5"));

		InvisibilityConfig reloaded = InvisibilityConfig.load(path);
		assertEquals(ConfigMode.DISABLED, reloaded.storedMode());
		assertTrue(reloaded.enabled());
		assertEquals(new DisplayRules(DisplayStyle.VISIBLE, EntityFilterMode.WHITELIST,
				Arrays.asList("ArmorStand", "Player")), reloaded.displayRules());
		assertEquals(new SceneRules(true, true, true, true, MultiplayerMode.BLACKLIST,
				Arrays.asList("mc.example.com", "192.168.1.5")), reloaded.sceneRules());
		String saved = read(path);
		assertTrue(saved.contains("\"visible\"") && saved.contains("\"whitelist\"") && saved.contains("\"blacklist\""),
				"styles and modes should be saved by their lowercase names");
		assertTrue(saved.contains("\"disabled\""), "the chosen configuration mode should be saved");
	}

	@Test
	void updatingTheDisplayRulesKeepsTheOtherRules() {
		InvisibilityConfig config = InvisibilityConfig.load(this.directory.resolve("invisibility.json"));
		config.updateDisplayRules(rules -> rules.withEntities(Collections.singletonList("Zombie")));
		config.updateDisplayRules(rules -> rules.withStyle(DisplayStyle.VISIBLE));
		config.updateDisplayRules(rules -> rules.withFilterMode(EntityFilterMode.WHITELIST));
		assertEquals(new DisplayRules(DisplayStyle.VISIBLE, EntityFilterMode.WHITELIST,
				Collections.singletonList("Zombie")), config.displayRules());
	}

	@Test
	void partialFileKeepsItsSettingsAndFillsInTheRest() throws IOException {
		Path path = this.directory.resolve("partial.json");
		write(path, "{\"enabled\": true, \"multiplayerMode\": \"whitelist\", \"servers\": [\" a.example.com \", \"\"],"
				+ " \"entities\": [\" ArmorStand \", \"\", \"armorstand\", \"Zombie\"]}");

		InvisibilityConfig config = InvisibilityConfig.load(path);
		assertTrue(config.enabled(), "existing settings should be kept");
		assertEquals(MultiplayerMode.WHITELIST, config.multiplayerMode());
		assertEquals(Collections.singletonList("a.example.com"), config.servers(),
				"entries should be trimmed and blanks dropped");
		assertEquals(Arrays.asList("ArmorStand", "Zombie"), config.displayRules().entities(),
				"entities should be trimmed, and blanks and repeats in any case dropped");
		assertEquals(DisplayStyle.TRANSLUCENT, config.displayRules().style(), "a missing style should be the default");
		assertNull(config.storedMode());
		assertTrue(read(path).contains("\"style\""), "the missing settings should be written to the file");
	}

	@Test
	void unknownNamesFallBack() throws IOException {
		Path path = this.directory.resolve("unknown.json");
		write(path, "{\"mode\": \"bogus\", \"multiplayerMode\": \"bogus\", \"style\": \"bogus\","
				+ " \"filterMode\": \"bogus\"}");

		InvisibilityConfig config = InvisibilityConfig.load(path);
		assertNull(config.storedMode(), "an unknown configuration mode should count as no choice");
		assertEquals(MultiplayerMode.DISABLED, config.multiplayerMode(), "an unknown mode should fall back to disabled");
		assertEquals(DisplayRules.DEFAULTS, config.displayRules(), "unknown display rules should fall back");
	}

	@Test
	void unreadableFileFallsBackToDefaultsAndIsLeftAlone() throws IOException {
		Path path = this.directory.resolve("broken.json");
		write(path, "{ not json");

		InvisibilityConfig config = InvisibilityConfig.load(path);
		assertEquals(InvisibilityValues.DEFAULTS, InvisibilityValues.copyOf(config));
		assertEquals("{ not json", read(path), "an unreadable file should not be overwritten on load");
	}

	@Test
	void serverListIsNormalizedWhenSet() {
		InvisibilityConfig config = InvisibilityConfig.load(this.directory.resolve("invisibility.json"));
		config.setServers(Arrays.asList("  mc.example.com ", "", "   ", "play.example.com:25566"));
		assertEquals(Arrays.asList("mc.example.com", "play.example.com:25566"), config.servers());
	}

	@Test
	void customModeUsesTheOwnSettings() {
		InvisibilityConfig config = InvisibilityConfig.load(this.directory.resolve("invisibility.json"));
		config.setMode(ConfigMode.CUSTOM);
		assertSame(config, config.effective());
		assertEquals(Optional.of(config), config.editable());
	}

	@Test
	void disabledModeAppliesNothingAndEditsNothing() {
		InvisibilityConfig config = InvisibilityConfig.load(this.directory.resolve("invisibility.json"));
		config.setEnabled(true);
		config.setMode(ConfigMode.DISABLED);
		assertEquals(ConfigMode.DISABLED, config.effectiveMode());
		assertEquals(InvisibilityValues.DISABLED, InvisibilityValues.copyOf(config.effective()));
		assertFalse(config.editable().isPresent(), "nothing should be editable in disabled mode");
		assertTrue(config.enabled(), "disabled mode should keep the custom settings");
	}

	@Test
	void oneConfigModeWithoutOneConfigFallsBackToCustom() {
		InvisibilityConfig config = InvisibilityConfig.load(this.directory.resolve("invisibility.json"));
		config.setMode(ConfigMode.ONECONFIG);
		assertEquals(ConfigMode.ONECONFIG, config.storedMode(), "the choice should be kept");
		assertEquals(ConfigMode.CUSTOM, config.effectiveMode());
		assertSame(config, config.effective());
		assertEquals(Optional.of(config), config.editable());
	}

	private static void write(final Path path, final String content) throws IOException {
		Files.write(path, content.getBytes(StandardCharsets.UTF_8));
	}

	private static String read(final Path path) {
		try {
			return new String(Files.readAllBytes(path), StandardCharsets.UTF_8);
		} catch (IOException e) {
			throw new AssertionError(e);
		}
	}
}
