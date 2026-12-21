package com.urntt.invisibility.compat;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertSame;
import static org.junit.jupiter.api.Assertions.assertTrue;

import com.urntt.invisibility.FakeOneConfig;
import com.urntt.invisibility.config.ConfigMode;
import com.urntt.invisibility.config.DisplayRules;
import com.urntt.invisibility.config.DisplayStyle;
import com.urntt.invisibility.config.EditableSettings;
import com.urntt.invisibility.config.InvisibilityConfig;
import com.urntt.invisibility.config.InvisibilityValues;
import java.nio.file.Path;
import java.util.Optional;
import java.util.concurrent.atomic.AtomicInteger;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

/**
 * Checks the configuration modes while OneConfig is installed, with a stand-in for the OneConfig integration.
 */
class OneConfigModeTest {
	@TempDir
	Path directory;

	private final FakeOneConfig oneConfig = new FakeOneConfig();
	private final AtomicInteger opened = new AtomicInteger();
	private InvisibilityConfig config;

	@BeforeEach
	void setUp() {
		OneConfigBridge.register(() -> this.oneConfig, this.opened::incrementAndGet);
		this.config = InvisibilityConfig.load(this.directory.resolve("invisibility.json"));
	}

	@AfterEach
	void tearDown() {
		OneConfigBridge.clear();
	}

	@Test
	void oneConfigAppliesUntilAModeIsChosen() {
		assertTrue(OneConfigBridge.isAvailable());
		assertNull(this.config.storedMode());
		assertEquals(ConfigMode.ONECONFIG, this.config.effectiveMode());
		assertSame(this.oneConfig, this.config.effective());
		assertEquals(Optional.of(this.oneConfig), this.config.editable());
		assertEquals(InvisibilityValues.ONECONFIG_DEFAULTS, InvisibilityValues.copyOf(this.config.effective()));
	}

	@Test
	void chosenModesApplyWhileOneConfigIsInstalled() {
		this.config.setMode(ConfigMode.CUSTOM);
		assertSame(this.config, this.config.effective());

		this.config.setMode(ConfigMode.DISABLED);
		assertEquals(InvisibilityValues.DISABLED, InvisibilityValues.copyOf(this.config.effective()));
		assertEquals(Optional.<EditableSettings>empty(), this.config.editable());

		this.config.setMode(ConfigMode.ONECONFIG);
		assertSame(this.oneConfig, this.config.effective());
	}

	@Test
	void oneConfigModeKeepsTheOwnSettingsApart() {
		this.config.setMode(ConfigMode.ONECONFIG);
		this.config.setEnabled(true);
		this.config.setDisplayRules(DisplayRules.DEFAULTS.withStyle(DisplayStyle.VISIBLE));
		assertEquals(InvisibilityValues.ONECONFIG_DEFAULTS, InvisibilityValues.copyOf(this.config.effective()),
				"the custom settings should not change what OneConfig mode applies");
	}

	@Test
	void openOneConfigRunsTheIntegration() {
		OneConfigBridge.openOneConfig();
		assertEquals(1, this.opened.get());
	}
}
