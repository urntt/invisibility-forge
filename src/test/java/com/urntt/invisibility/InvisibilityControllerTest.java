package com.urntt.invisibility;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import com.urntt.invisibility.config.ConfigMode;
import com.urntt.invisibility.config.DisplayRules;
import com.urntt.invisibility.config.DisplayStyle;
import com.urntt.invisibility.config.EditableSettings;
import com.urntt.invisibility.config.EntityFilterMode;
import com.urntt.invisibility.config.InvisibilityConfig;
import com.urntt.invisibility.config.MultiplayerMode;
import java.nio.file.Path;
import java.util.Collections;
import java.util.Optional;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

/**
 * Checks the controller wired to the mod's own configuration, as the mod does, and to settings without scene rules,
 * as OneConfig's are.
 */
class InvisibilityControllerTest {
	private static final Scene SERVER_A = Scene.multiplayer("a.example.com");
	private static final Scene SERVER_B = Scene.multiplayer("b.example.com:25570");
	private static final Scene UNKNOWN_SERVER = Scene.multiplayer(null);
	private static final String MOB = "Zombie";

	@TempDir
	Path directory;

	private InvisibilityConfig config;
	/** A fresh controller stands for a game that has just started. */
	private InvisibilityController controller;

	@BeforeEach
	void setUp() {
		this.config = InvisibilityConfig.load(this.directory.resolve("invisibility.json"));
		this.controller = new InvisibilityController(this.config::effective, this.config::editable);
	}

	@Test
	void featureIsOffByDefault() {
		this.controller.onJoin(Scene.SINGLEPLAYER);
		assertTrue(this.controller.isAllowed());
		assertFalse(this.controller.isActive(), "the feature should be off until it is turned on");
		assertEquals(Appearance.VANILLA, this.invisibleMob(), "invisible entities should stay hidden by default");
	}

	@Test
	void singleplayerIsAlwaysAllowed() {
		this.config.setEnabled(true);
		assertFalse(this.controller.isActive(), "nothing should be active outside a world");
		this.controller.onJoin(Scene.SINGLEPLAYER);
		assertTrue(this.controller.isActive());

		this.controller.onDisconnect();
		assertFalse(this.controller.isActive(), "nothing should be active after disconnecting");
	}

	@Test
	void translucentStyleDrawsLivingEntitiesTranslucentAndOthersOpaque() {
		this.config.setEnabled(true);
		this.controller.onJoin(Scene.SINGLEPLAYER);
		assertEquals(Appearance.TRANSLUCENT, this.invisibleMob());
		assertEquals(Appearance.OPAQUE, this.controller.appearance(true, false, false, "Item"),
				"entities that are not alive have no translucent look");
		assertEquals(Appearance.VANILLA, this.controller.appearance(false, false, true, MOB),
				"visible entities should stay vanilla");
	}

	@Test
	void visibleStyleDrawsEveryEntityOpaque() {
		this.config.setEnabled(true);
		this.config.updateDisplayRules(rules -> rules.withStyle(DisplayStyle.VISIBLE));
		this.controller.onJoin(Scene.SINGLEPLAYER);
		assertEquals(Appearance.OPAQUE, this.invisibleMob());
		assertEquals(Appearance.OPAQUE, this.controller.appearance(true, false, false, "Item"));
	}

	@Test
	void spectatorsStayVanilla() {
		this.config.setEnabled(true);
		this.controller.onJoin(Scene.SINGLEPLAYER);
		assertEquals(Appearance.TRANSLUCENT, this.controller.appearance(true, false, true, "Player"));
		assertEquals(Appearance.VANILLA, this.controller.appearance(true, true, true, "Player"),
				"players in spectator mode are hidden by their game mode");
	}

	@Test
	void entityFilterDecidesWhichEntitiesAreShown() {
		this.config.setEnabled(true);
		this.controller.onJoin(Scene.SINGLEPLAYER);
		this.config.updateDisplayRules(rules -> rules.withEntities(Collections.singletonList("zombie")));
		assertEquals(Appearance.VANILLA, this.invisibleMob(), "a blacklisted type should stay hidden");
		assertEquals(Appearance.TRANSLUCENT, this.controller.appearance(true, false, true, "ArmorStand"));

		this.config.updateDisplayRules(rules -> rules.withFilterMode(EntityFilterMode.WHITELIST));
		assertEquals(Appearance.TRANSLUCENT, this.invisibleMob(), "a whitelisted type should be shown");
		assertEquals(Appearance.VANILLA, this.controller.appearance(true, false, true, "ArmorStand"));
		assertEquals(Appearance.VANILLA, this.controller.appearance(true, false, false, null),
				"entities without a name are never whitelisted");
	}

	@Test
	void disabledMultiplayerModeRulesOutEveryServer() {
		this.config.setEnabled(true);
		this.controller.onJoin(SERVER_A);
		assertFalse(this.controller.isAllowed());
		assertFalse(this.controller.isActive());
		assertEquals(Appearance.VANILLA, this.invisibleMob(), "a ruled-out server should keep entities hidden");
		assertEquals(InvisibilityController.ToggleResult.BLOCKED, this.controller.toggle());
		assertTrue(this.config.enabled(), "a blocked toggle should leave the state unchanged");
	}

	@Test
	void whitelistAllowsOnlyListedServers() {
		this.config.setEnabled(true);
		this.config.setServers(Collections.singletonList("a.example.com"));
		this.config.setMultiplayerMode(MultiplayerMode.WHITELIST);

		this.controller.onJoin(SERVER_A);
		assertTrue(this.controller.isActive());
		assertEquals(Appearance.TRANSLUCENT, this.invisibleMob());
		this.controller.onJoin(SERVER_B);
		assertFalse(this.controller.isAllowed());
		this.controller.onJoin(UNKNOWN_SERVER);
		assertFalse(this.controller.isAllowed(), "an unknown address should not count as whitelisted");
	}

	@Test
	void blacklistAllowsEveryServerExceptListedOnes() {
		this.config.setServers(Collections.singletonList("a.example.com"));
		this.config.setMultiplayerMode(MultiplayerMode.BLACKLIST);

		this.controller.onJoin(UNKNOWN_SERVER);
		assertTrue(this.controller.isAllowed(), "an unknown address should not count as blacklisted");
		this.controller.onJoin(SERVER_B);
		assertTrue(this.controller.isAllowed());
		this.controller.onJoin(SERVER_A);
		assertFalse(this.controller.isAllowed());
	}

	@Test
	void toggleFlipsAndSavesTheState() {
		this.controller.onJoin(Scene.SINGLEPLAYER);
		assertEquals(InvisibilityController.ToggleResult.ENABLED, this.controller.toggle());
		assertTrue(this.controller.isActive());
		assertTrue(InvisibilityConfig.load(this.directory.resolve("invisibility.json")).enabled());
		assertEquals(InvisibilityController.ToggleResult.DISABLED, this.controller.toggle());
		assertFalse(this.controller.isActive());
	}

	@Test
	void disabledModeKeepsEntitiesHiddenAndIgnoresTheToggleKey() {
		this.config.setEnabled(true);
		this.config.setResetOnWorldExit(true);
		this.config.setMode(ConfigMode.DISABLED);

		this.controller.onJoin(Scene.SINGLEPLAYER);
		assertFalse(this.controller.isActive(), "disabled mode should keep invisible entities hidden");
		assertEquals(Appearance.VANILLA, this.invisibleMob());
		assertEquals(InvisibilityController.ToggleResult.UNAVAILABLE, this.controller.toggle());
		assertTrue(this.config.enabled(), "disabled mode should change no setting, not even by a reset");

		this.config.setMode(ConfigMode.CUSTOM);
		assertTrue(this.controller.isActive(), "custom mode should apply the kept settings again");
	}

	@Test
	void settingsWithoutSceneRulesAllowEveryServerAndResetNothing() {
		FakeOneConfig oneConfig = new FakeOneConfig();
		InvisibilityController controller = new InvisibilityController(() -> oneConfig,
				() -> Optional.<EditableSettings>of(oneConfig));

		controller.onJoin(SERVER_A);
		assertTrue(controller.isAllowed(), "without scene rules every server should be allowed");
		assertFalse(controller.isActive(), "OneConfig's toggle should be off by default");
		assertEquals(InvisibilityController.ToggleResult.ENABLED, controller.toggle());
		assertTrue(controller.isActive());
		oneConfig.setDisplayRules(DisplayRules.DEFAULTS.withStyle(DisplayStyle.VISIBLE));
		assertEquals(Appearance.OPAQUE, controller.appearance(true, false, true, MOB),
				"OneConfig's display rules should apply");
		controller.onJoin(UNKNOWN_SERVER);
		assertTrue(controller.isActive(), "nothing should be reset on join");
	}

	@Test
	void gameExitResetAppliesToTheFirstAllowedWorldOnly() {
		this.config.setSingleplayerDefault(true);
		this.config.setResetOnGameExit(true);

		this.controller.onJoin(SERVER_A);
		assertFalse(this.config.enabled(), "a ruled-out server should not apply the game exit reset");
		this.controller.onDisconnect();
		this.controller.onJoin(Scene.SINGLEPLAYER);
		assertTrue(this.config.enabled(), "the first allowed world after starting should restore the default");
		this.controller.onDisconnect();

		this.config.setEnabled(false);
		this.controller.onJoin(Scene.SINGLEPLAYER);
		assertFalse(this.config.enabled(), "later worlds should keep the state without reset on world exit");
	}

	@Test
	void worldExitResetRestoresTheDefaultOfTheJoinedScene() {
		this.config.setSingleplayerDefault(true);
		this.config.setResetOnWorldExit(true);
		this.controller.onJoin(Scene.SINGLEPLAYER);
		assertTrue(this.config.enabled(), "reset on world exit should restore the singleplayer default");
		this.controller.onDisconnect();

		this.config.setMultiplayerMode(MultiplayerMode.WHITELIST);
		this.config.setServers(Collections.singletonList("a.example.com"));
		this.controller.onJoin(SERVER_A);
		assertFalse(this.config.enabled(), "an allowed server should restore the server default, which is off");
		this.controller.onDisconnect();

		this.config.setSingleplayerDefault(false);
		this.config.setEnabled(true);
		this.controller.onJoin(Scene.SINGLEPLAYER);
		assertFalse(this.config.enabled(), "the singleplayer default should be restored even when off");
	}

	/** How an invisible mob that is not a spectator would be drawn now. */
	private Appearance invisibleMob() {
		return this.controller.appearance(true, false, true, MOB);
	}
}
