package com.urntt.invisibility.gametest;

import static com.urntt.invisibility.gametest.ClientGameTestContext.LOGGER;
import static com.urntt.invisibility.gametest.ClientGameTestContext.check;
import static com.urntt.invisibility.gametest.RenderRecorder.Seen.HIDDEN;
import static com.urntt.invisibility.gametest.RenderRecorder.Seen.OPAQUE;
import static com.urntt.invisibility.gametest.RenderRecorder.Seen.TRANSLUCENT;

import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import com.urntt.invisibility.Appearance;
import com.urntt.invisibility.Invisibility;
import com.urntt.invisibility.Scene;
import com.urntt.invisibility.compat.OneConfigBridge;
import com.urntt.invisibility.config.ConfigMode;
import com.urntt.invisibility.config.ConfigScreenAccess;
import com.urntt.invisibility.config.DisplayRules;
import com.urntt.invisibility.config.DisplayStyle;
import com.urntt.invisibility.config.EditableSettings;
import com.urntt.invisibility.config.EntityFilterMode;
import com.urntt.invisibility.config.InvisibilityConfig;
import com.urntt.invisibility.config.InvisibilityConfigScreen;
import com.urntt.invisibility.config.InvisibilityValues;
import com.urntt.invisibility.config.MultiplayerMode;
import com.urntt.invisibility.config.SceneRules;
import com.urntt.invisibility.config.SettingKeys;
import com.urntt.invisibility.config.StringListScreen;
import java.io.File;
import java.io.IOException;
import java.io.UncheckedIOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.Collections;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.function.Consumer;
import java.util.function.Predicate;
import java.util.stream.Collectors;
import java.util.stream.Stream;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiButton;
import net.minecraft.client.resources.I18n;
import net.minecraft.client.settings.KeyBinding;
import net.minecraftforge.fml.common.Loader;
import org.lwjgl.input.Keyboard;

/**
 * Checks the defaults, the configuration modes and screens and their tooltips, the entity list editor, how invisible
 * entities are drawn in each state, the entity filter, the local player and players in spectator mode, the toggle key
 * in each mode, the settings key, and the reset on world exit in singleplayer worlds. The test client runs without
 * OneConfig by default and with it when Gradle is given {@code -PoneConfigRuntime=true}; the checks follow whichever
 * modes are offered. The multiplayer rules are covered by the unit tests.
 */
final class InvisibilityClientGameTest {
	/** At GUI scale 2, the test window (set in build.gradle.kts) shows nearly every row of the configuration screen. */
	private static final int FULL_LIST_GUI_SCALE = 2;
	private static final int AUTO_GUI_SCALE = 0;
	/**
	 * The height of the smallest window the game allows, 854 x 480, in the scaled units screens use at the automatic
	 * GUI scale (2 for that window): every tooltip must fit into it.
	 */
	private static final int SMALLEST_SCALED_HEIGHT = 240;
	/**
	 * The narrowest width Forge's {@code GuiUtils.drawHoveringText} wraps a tooltip to again at that size: when a
	 * tooltip would run off the right edge, it wraps it to the space beside the cursor, which is least just right of
	 * the screen's middle (half of 427 scaled pixels, less the 20 pixels it keeps free).
	 */
	private static final int NARROWEST_TOOLTIP_WIDTH = 427 / 2 - 20;
	/**
	 * The most pixels that may differ between two screenshots of the same still scene in which nothing is drawn
	 * differently: the scene has no clouds, weather, time, or mobs that move.
	 */
	private static final int MAX_NOISE_PIXELS = 50;
	/** The fewest pixels that something drawn must change, well above {@link #MAX_NOISE_PIXELS}. */
	private static final int MIN_DRAWN_PIXELS = 10 * MAX_NOISE_PIXELS;
	/** How long OneConfig's file may take to show a change. */
	private static final int ONECONFIG_FILE_TIMEOUT_TICKS = 100;
	/** Settings that only exist with scene rules, that is outside OneConfig mode. */
	private static final List<String> SCENE_RULE_KEYS = Arrays.asList(SettingKeys.SINGLEPLAYER_DEFAULT,
			SettingKeys.MULTIPLAYER_DEFAULT, SettingKeys.RESET_ON_WORLD_EXIT, SettingKeys.RESET_ON_GAME_EXIT,
			SettingKeys.MULTIPLAYER_MODE, SettingKeys.EDIT_SERVERS);
	/** Settings that every mode shows, editable only in custom mode. */
	private static final List<String> SHOWN_KEYS = Arrays.asList(SettingKeys.ENABLED, SettingKeys.STYLE,
			SettingKeys.FILTER_MODE, SettingKeys.EDIT_ENTITIES);

	private final ClientGameTestContext context;
	private final boolean oneConfigInstalled = Loader.isModLoaded(OneConfigBridge.MOD_ID);

	InvisibilityClientGameTest(final ClientGameTestContext context) {
		this.context = context;
	}

	void run() {
		// Xvfb windows may never get focus; keep the game from pausing itself.
		this.context.runOnClient(client -> client.gameSettings.pauseOnLostFocus = false);
		LOGGER.info("OneConfig installed: {}", this.oneConfigInstalled);

		// The run directory starts empty, so these see a fresh installation with no mode chosen yet.
		this.checkDefaults();
		this.checkConfigScreens();
		this.checkEntityListEditor();

		KeyBinding toggleKey = this.context.bindKey(Invisibility.TOGGLE_KEY_NAME, Keyboard.KEY_J);
		KeyBinding openSettingsKey = this.context.bindKey(Invisibility.OPEN_SETTINGS_KEY_NAME, Keyboard.KEY_K);

		this.configure(config -> {
			config.setMode(ConfigMode.CUSTOM);
			config.setEnabled(true);
			config.setDisplayRules(DisplayRules.DEFAULTS);
		});
		this.joinWorld();
		TestScene.prepare(this.context);
		this.checkRendering();
		TestScene.expect(this.context, "translucent", TRANSLUCENT, TRANSLUCENT);

		this.checkToggleKey(toggleKey);
		this.configure(config -> config.updateDisplayRules(rules -> rules.withStyle(DisplayStyle.VISIBLE)));
		TestScene.expect(this.context, "visible", OPAQUE, OPAQUE);
		this.checkFilter();
		this.checkPlayer();
		this.configure(config -> config.setDisplayRules(DisplayRules.DEFAULTS));

		this.checkSettingsKey(openSettingsKey);
		this.checkDisabledMode(toggleKey);
		if (this.oneConfigInstalled) {
			this.checkOneConfigMode(toggleKey);
		}
		this.configure(config -> config.setMode(ConfigMode.CUSTOM));
		this.checkResetOnWorldExit(toggleKey);

		this.configure(config -> {
			config.setEnabled(InvisibilityValues.DEFAULTS.enabled());
			config.setSingleplayerDefault(SceneRules.DEFAULTS.singleplayerDefault());
			config.setResetOnWorldExit(SceneRules.DEFAULTS.resetOnWorldExit());
		});
		this.context.unbindKey(toggleKey);
		this.context.unbindKey(openSettingsKey);
	}

	private void checkDefaults() {
		check(new File(Loader.instance().getConfigDir(), Invisibility.MOD_ID + ".json").isFile(),
				"the config file should be created on startup");
		check(OneConfigBridge.isAvailable() == this.oneConfigInstalled,
				"OneConfig mode should be available exactly when OneConfig is installed");
		InvisibilityConfig config = Invisibility.config();
		check(config.storedMode() == null, "no mode should be chosen yet, was " + config.storedMode());
		ConfigMode unchosen = this.unchosenMode();
		check(config.effectiveMode() == unchosen, "without a choice, the mode should be " + unchosen + ", was "
				+ config.effectiveMode());
		InvisibilityValues applied = this.context.computeOnClient(client -> InvisibilityValues.copyOf(config.effective()));
		InvisibilityValues expected = this.oneConfigInstalled ? InvisibilityValues.ONECONFIG_DEFAULTS : InvisibilityValues.DEFAULTS;
		check(applied.equals(expected), "without a choice, " + unchosen + " mode's defaults should apply, was " + applied);
		check(this.scene().kind() == Scene.Kind.NONE, "the title screen should not count as a world");
	}

	/**
	 * Clicks through the configuration modes on the settings screen and checks which settings it shows and lets the
	 * player change in each, and that every tooltip fits into the smallest window. Then takes screenshots of the
	 * screens in English and Simplified Chinese. Leaves custom mode selected.
	 */
	private void checkConfigScreens() {
		this.context.setScreen(() -> new InvisibilityConfigScreen(null));
		this.context.moveCursor(0, 0);
		this.context.takeScreenshot("invisibility-config-default");

		List<ConfigMode> offered = this.offeredModes();
		ConfigMode mode = this.unchosenMode();
		for (int i = 0; i < offered.size(); i++) {
			this.checkSettingButtons(mode);
			this.checkTooltipsFit(mode.name().toLowerCase(Locale.ROOT) + " mode");
			ConfigMode next = offered.get((offered.indexOf(mode) + 1) % offered.size());
			this.context.runOnClient(client -> ConfigScreenAccess.click(client.currentScreen,
					ConfigScreenAccess.buttons(this.configScreen(client.currentScreen)).get(SettingKeys.MODE)));
			this.context.waitTicks(2);
			ConfigMode stored = this.context.computeOnClient(client -> Invisibility.config().storedMode());
			check(stored == next, "the mode button should switch from " + mode + " to " + next + ", stored " + stored);
			mode = next;
		}
		if (!this.oneConfigInstalled) {
			// The tooltip that says OneConfig is missing.
			this.configure(config -> config.setMode(ConfigMode.ONECONFIG));
			this.context.setScreen(() -> new InvisibilityConfigScreen(null));
			this.checkTooltipsFit("OneConfig mode without OneConfig");
		}
		this.context.setScreen(() -> null);

		this.configure(config -> {
			config.setMode(ConfigMode.CUSTOM);
			config.setMultiplayerMode(MultiplayerMode.WHITELIST);
			config.setServers(Arrays.asList("mc.example.com", "192.168.1.5"));
			config.updateDisplayRules(rules -> rules.withEntities(Arrays.asList("ArmorStand", "Player")));
		});
		this.takeSettingsScreenshots("en_us");
		this.context.switchLanguage("zh_CN");
		check(!I18n.format(SettingKeys.TITLE).equals(SettingKeys.TITLE), "the Simplified Chinese translation should be loaded");
		this.context.setScreen(() -> new InvisibilityConfigScreen(null));
		this.checkTooltipsFit("Simplified Chinese");
		this.takeSettingsScreenshots("zh_cn");
		this.context.switchLanguage("en_US");

		List<ConfigMode> otherModes = new ArrayList<>(offered);
		otherModes.remove(ConfigMode.CUSTOM);
		for (ConfigMode other : otherModes) {
			this.configure(config -> config.setMode(other));
			this.context.setScreen(() -> new InvisibilityConfigScreen(null));
			this.context.moveCursor(0, 0);
			this.context.takeScreenshot("invisibility-config-screen-" + other.name().toLowerCase(Locale.ROOT));
		}
		if (this.oneConfigInstalled) {
			this.checkOpenInOneConfig();
		}
		this.context.setScreen(() -> null);
		this.configure(config -> {
			config.setMode(ConfigMode.CUSTOM);
			config.setMultiplayerMode(MultiplayerMode.DISABLED);
			config.setServers(Collections.<String>emptyList());
			config.setDisplayRules(DisplayRules.DEFAULTS);
		});
	}

	/**
	 * The "Open in OneConfig" button of the settings screen in OneConfig mode opens OneConfig's screen on the mod's
	 * page, which holds the style, the filter, and the entity list.
	 */
	private void checkOpenInOneConfig() {
		this.configure(config -> config.setMode(ConfigMode.ONECONFIG));
		this.context.setScreen(() -> new InvisibilityConfigScreen(null));
		this.context.waitTicks(2);
		this.context.runOnClient(client -> ConfigScreenAccess.click(client.currentScreen,
				ConfigScreenAccess.buttons(this.configScreen(client.currentScreen)).get(SettingKeys.OPEN_ONECONFIG)));
		this.context.waitFor("OneConfig's screen", client -> client.currentScreen != null
				&& !(client.currentScreen instanceof InvisibilityConfigScreen));
		String screen = this.context.computeOnClient(client -> client.currentScreen.getClass().getName());
		LOGGER.info("Open in OneConfig opened {}", screen);
		check(screen.startsWith("cc.polyfrost.oneconfig."), "Open in OneConfig should open OneConfig's screen, opened "
				+ screen);
		this.context.moveCursor(0, 0);
		this.context.takeScreenshot("invisibility-oneconfig-page");
		this.context.setScreen(() -> null);
	}

	/** Checks which buttons the open settings screen shows in {@code mode} and which of them can be pressed. */
	private void checkSettingButtons(final ConfigMode mode) {
		this.context.waitTicks(2);
		Map<String, Boolean> enabled = this.context.computeOnClient(client -> {
			Map<String, Boolean> states = new LinkedHashMap<>();
			for (Map.Entry<String, GuiButton> entry : ConfigScreenAccess.buttons(this.configScreen(client.currentScreen)).entrySet()) {
				states.put(entry.getKey(), entry.getValue().enabled);
			}
			return states;
		});
		LOGGER.info("Settings screen in {} mode: {}", mode, enabled);
		boolean custom = mode == ConfigMode.CUSTOM;
		check(Boolean.TRUE.equals(enabled.get(SettingKeys.MODE)), "the mode button should always work");
		check(enabled.containsKey(SettingKeys.OPEN_ONECONFIG) == (mode == ConfigMode.ONECONFIG),
				"the OneConfig button should be shown exactly in OneConfig mode");
		for (String key : SHOWN_KEYS) {
			check(Boolean.valueOf(custom).equals(enabled.get(key)), key + " should be editable exactly in custom mode");
		}
		for (String key : SCENE_RULE_KEYS) {
			if (mode == ConfigMode.ONECONFIG) {
				check(!enabled.containsKey(key), key + " should be left out in OneConfig mode");
			} else {
				check(Boolean.valueOf(custom).equals(enabled.get(key)), key + " should be editable exactly in custom mode");
			}
		}
	}

	/**
	 * Checks that the tooltip of every button on the open settings screen fits into the smallest window at the
	 * automatic GUI scale, even where Forge wraps it again to the narrowest space beside the cursor.
	 */
	private void checkTooltipsFit(final String situation) {
		this.context.waitTicks(2);
		Map<String, Integer> heights = this.context.computeOnClient(client -> {
			InvisibilityConfigScreen screen = this.configScreen(client.currentScreen);
			Map<String, Integer> result = new LinkedHashMap<>();
			for (String key : ConfigScreenAccess.buttons(screen).keySet()) {
				List<String> lines = new ArrayList<>();
				for (String line : ConfigScreenAccess.tooltipLines(screen, key)) {
					lines.addAll(client.fontRendererObj.listFormattedStringToWidth(line, NARROWEST_TOOLTIP_WIDTH));
				}
				if (!lines.isEmpty()) {
					result.put(key, tooltipFrameHeight(lines.size()));
				}
			}
			return result;
		});
		LOGGER.info("Tooltip heights in {}: {}", situation, heights);
		for (Map.Entry<String, Integer> height : heights.entrySet()) {
			check(height.getValue() <= SMALLEST_SCALED_HEIGHT, situation + ": the tooltip of " + height.getKey() + " is "
					+ height.getValue() + " pixels high, more than the " + SMALLEST_SCALED_HEIGHT + " of the smallest window");
		}
	}

	/**
	 * The height Forge's {@code GuiUtils.drawHoveringText} gives a tooltip of {@code lines} lines that it wrapped
	 * itself, including the frame around it.
	 */
	private static int tooltipFrameHeight(final int lines) {
		int textHeight = 8 + (lines - 1) * 10 + 2;
		return textHeight + 8;
	}

	private void takeSettingsScreenshots(final String language) {
		this.context.setScreen(() -> new InvisibilityConfigScreen(null));
		// Keep the cursor away from the widgets so no tooltip covers them.
		this.context.moveCursor(0, 0);
		this.context.takeScreenshot("invisibility-config-screen-" + language);
		this.context.setGuiScale(FULL_LIST_GUI_SCALE);
		this.context.takeScreenshot("invisibility-config-screen-full-" + language);
		// The mode's and the multiplayer mode's tooltips are the longest; the latter carries the warning.
		for (String key : Arrays.asList(SettingKeys.MODE, SettingKeys.MULTIPLAYER_MODE)) {
			int[] center = this.context.computeOnClient(client -> {
				GuiButton button = ConfigScreenAccess.buttons(this.configScreen(client.currentScreen)).get(key);
				return new int[] {button.xPosition + button.width / 2, button.yPosition + button.height / 2};
			});
			this.context.moveCursor(center[0], center[1]);
			this.context.takeScreenshot("invisibility-config-screen-tooltip-" + key.substring(key.lastIndexOf('.') + 1)
					+ "-" + language);
		}
		this.context.moveCursor(0, 0);
		this.context.setGuiScale(AUTO_GUI_SCALE);

		this.context.setScreen(() -> ConfigScreenAccess.serverListScreen(new InvisibilityConfigScreen(null)));
		this.context.takeScreenshot("invisibility-server-list-" + language);
		this.context.setScreen(this::openEntityListScreen);
		this.context.takeScreenshot("invisibility-entity-list-" + language);
		this.context.setScreen(() -> null);
	}

	/**
	 * The entity list editor accepts entity types the game knows in any case and saves the game's spelling, marks
	 * unknown ones as invalid, and cannot save while any is. Cancelling keeps the list.
	 */
	private void checkEntityListEditor() {
		this.configure(config -> config.setMode(ConfigMode.CUSTOM));
		this.context.setScreen(this::openEntityListScreen);
		this.context.runOnClient(client -> {
			StringListScreen screen = this.listScreen(client.currentScreen);
			ConfigScreenAccess.addEntry(screen, "armorstand");
			ConfigScreenAccess.addEntry(screen, "NoSuchEntity");
		});
		this.context.moveCursor(0, 0);
		this.context.takeScreenshot("invisibility-entity-list-invalid");
		List<Boolean> validity = this.context.computeOnClient(client -> ConfigScreenAccess.validity(this.listScreen(client.currentScreen)));
		check(validity.equals(Arrays.asList(true, false)), "a known entity type should be valid and an unknown one not, was "
				+ validity);
		check(!this.context.computeOnClient(client -> ConfigScreenAccess.canSave(this.listScreen(client.currentScreen))),
				"the list should not be saved while an entry is invalid");
		this.context.runOnClient(client -> ConfigScreenAccess.cancel(this.listScreen(client.currentScreen)));
		this.context.waitTick();
		check(this.context.computeOnClient(client -> client.currentScreen instanceof InvisibilityConfigScreen),
				"Escape should return to the settings screen");
		check(this.displayRules().entities().isEmpty(), "leaving the list with Escape should keep it");

		this.context.setScreen(this::openEntityListScreen);
		this.context.runOnClient(client -> {
			StringListScreen screen = this.listScreen(client.currentScreen);
			ConfigScreenAccess.addEntry(screen, "armorstand");
			ConfigScreenAccess.addEntry(screen, "player");
			ConfigScreenAccess.save(screen);
		});
		this.context.waitTick();
		List<String> saved = this.displayRules().entities();
		check(saved.equals(Arrays.asList("ArmorStand", "Player")), "the game's spelling should be saved, was " + saved);
		this.context.setScreen(() -> null);
		this.configure(config -> config.setDisplayRules(DisplayRules.DEFAULTS));
	}

	/** Opens the settings screen and presses its "Entity List..." button, which opens the entity list's editor. */
	private StringListScreen openEntityListScreen() {
		Minecraft client = Minecraft.getMinecraft();
		InvisibilityConfigScreen screen = new InvisibilityConfigScreen(null);
		client.displayGuiScreen(screen);
		// The list places its buttons while it draws, so draw it once before clicking.
		screen.drawScreen(0, 0, 0.0F);
		ConfigScreenAccess.click(screen, ConfigScreenAccess.buttons(screen).get(SettingKeys.EDIT_ENTITIES));
		return this.listScreen(client.currentScreen);
	}

	/**
	 * Compares screenshots of the still scene without the entities, with them hidden, translucent, and visible.
	 * Hidden entities must change nothing. Translucent bodies must change clearly more than nothing, and visible ones
	 * clearly more again, because they cover more and differ more from the background. Leaves the entities in the
	 * scene, with the default display rules. The HUD is hidden for the screenshots, which also hides name tags.
	 */
	private void checkRendering() {
		this.context.setHudHidden(true);
		TestScene.settle(this.context, MAX_NOISE_PIXELS);
		File empty = this.context.takeScreenshot("invisibility-scene-empty");
		File emptyAgain = this.context.takeScreenshot("invisibility-scene-empty-again");

		TestScene.summon(this.context);
		this.configure(config -> config.setEnabled(false));
		File hidden = this.context.takeScreenshot("invisibility-scene-hidden");
		this.configure(config -> {
			config.setEnabled(true);
			config.setDisplayRules(DisplayRules.DEFAULTS.withStyle(DisplayStyle.TRANSLUCENT));
		});
		File translucent = this.context.takeScreenshot("invisibility-scene-translucent");
		this.configure(config -> config.setDisplayRules(DisplayRules.DEFAULTS.withStyle(DisplayStyle.VISIBLE)));
		File visible = this.context.takeScreenshot("invisibility-scene-visible");
		this.configure(config -> config.setDisplayRules(DisplayRules.DEFAULTS));
		this.context.setHudHidden(false);

		int noise = TestScene.changedPixels(empty, emptyAgain);
		int hiddenPixels = TestScene.changedPixels(empty, hidden);
		int translucentPixels = TestScene.changedPixels(empty, translucent);
		int visiblePixels = TestScene.changedPixels(empty, visible);
		LOGGER.info("Changed pixels: noise {}, hidden {}, translucent {} ({}), visible {} ({})", noise, hiddenPixels,
				translucentPixels, TestScene.percent(translucentPixels, empty), visiblePixels,
				TestScene.percent(visiblePixels, empty));
		check(noise <= MAX_NOISE_PIXELS, "the scene should be still, but " + noise + " pixels changed by themselves");
		check(hiddenPixels <= MAX_NOISE_PIXELS, "hidden entities should draw nothing, but " + hiddenPixels
				+ " pixels changed");
		check(translucentPixels > MIN_DRAWN_PIXELS, "translucent entities should be drawn, but only " + translucentPixels
				+ " pixels changed");
		check(visiblePixels > translucentPixels + MIN_DRAWN_PIXELS, "visible entities should change clearly more than "
				+ "translucent ones, but changed " + visiblePixels + " pixels against " + translucentPixels);
	}

	/** The toggle key switches and saves the mod's own toggle in custom mode, and the entities follow it. */
	private void checkToggleKey(final KeyBinding toggleKey) {
		this.context.pressKey(toggleKey);
		check(!this.isEnabled(), "toggle key should disable the feature");
		check(!loadSavedConfig().enabled(), "disabled state should be saved to the config file");
		this.context.takeScreenshot("invisibility-toggled-off");
		TestScene.expect(this.context, "toggled off", HIDDEN, HIDDEN);

		this.context.pressKey(toggleKey);
		check(this.isEnabled(), "toggle key should enable the feature again");
		check(loadSavedConfig().enabled(), "enabled state should be saved to the config file");
		this.context.takeScreenshot("invisibility-toggled-on");
		TestScene.expect(this.context, "toggled on", TRANSLUCENT, TRANSLUCENT);
	}

	/** The entity filter, in both modes, matching names in any case. Expects the visible style. */
	private void checkFilter() {
		this.configure(config -> config.updateDisplayRules(rules -> rules
				.withFilterMode(EntityFilterMode.WHITELIST)
				.withEntities(Collections.singletonList("armorstand"))));
		TestScene.expect(this.context, "whitelist of armor stands", HIDDEN, OPAQUE);
		this.configure(config -> config.updateDisplayRules(rules -> rules
				.withFilterMode(EntityFilterMode.BLACKLIST)
				.withEntities(Collections.singletonList("Pig"))));
		TestScene.expect(this.context, "blacklist of pigs", HIDDEN, OPAQUE);
		this.configure(config -> config.updateDisplayRules(rules -> rules.withEntities(Collections.<String>emptyList())));
	}

	/**
	 * The local player under the invisibility effect is shown in the third-person view, opaque or translucent: players
	 * answer invisibility checks with their own team rules, which the mod must cover too. A player in spectator mode
	 * stays vanilla, which shows invisible players translucent to spectators. Expects the visible style.
	 */
	private void checkPlayer() {
		this.context.runCommand("effect @p 14 1000000 0 true");
		this.context.waitFor("the player to be invisible", client -> client.thePlayer.isInvisible());
		this.context.runOnClient(client -> client.gameSettings.thirdPersonView = 1);
		RenderRecorder.Observation visible = TestScene.observePlayer(this.context);
		LOGGER.info("The local player with the invisibility effect, visible style: {}", visible);
		check(visible.seen == OPAQUE, "a player with the invisibility effect should be shown, was " + visible);

		this.context.runCommand("gamemode 3 @p");
		this.context.waitFor("the player to be a spectator", client -> client.thePlayer.isSpectator());
		Appearance appearance = this.context.computeOnClient(client -> Invisibility.controller().appearance(client.thePlayer));
		RenderRecorder.Observation spectator = TestScene.observePlayer(this.context);
		LOGGER.info("The local player in spectator mode: {}, {}", appearance, spectator);
		check(appearance == Appearance.VANILLA, "a player in spectator mode should stay vanilla, was " + appearance);
		check(spectator.seen != OPAQUE, "a player in spectator mode should not be shown opaque, was " + spectator);
		this.context.runCommand("gamemode 1 @p");
		this.context.waitFor("the player to leave spectator mode", client -> !client.thePlayer.isSpectator());

		this.configure(config -> config.updateDisplayRules(rules -> rules.withStyle(DisplayStyle.TRANSLUCENT)));
		RenderRecorder.Observation translucent = TestScene.observePlayer(this.context);
		LOGGER.info("The local player with the invisibility effect, translucent style: {}", translucent);
		check(translucent.seen == TRANSLUCENT, "a player with the invisibility effect should be translucent, was "
				+ translucent);
		this.configure(config -> config.updateDisplayRules(rules -> rules.withStyle(DisplayStyle.VISIBLE)));

		this.context.runOnClient(client -> client.gameSettings.thirdPersonView = 0);
		this.context.runCommand("effect @p clear");
		this.context.waitFor("the player to be visible again", client -> !client.thePlayer.isInvisible());
	}

	private void checkSettingsKey(final KeyBinding openSettingsKey) {
		this.context.pressKey(openSettingsKey);
		this.context.waitFor("the settings screen", client -> client.currentScreen instanceof InvisibilityConfigScreen);
		this.context.setScreen(() -> null);
	}

	/** Disabled mode keeps invisible entities hidden even though the custom toggle is on, and the key changes nothing. */
	private void checkDisabledMode(final KeyBinding toggleKey) {
		this.configure(config -> config.setMode(ConfigMode.DISABLED));
		TestScene.expect(this.context, "disabled mode with the custom toggle on", HIDDEN, HIDDEN);

		this.context.pressKey(toggleKey);
		check(this.isEnabled(), "the toggle key should change nothing in disabled mode");
		check(loadSavedConfig().enabled(), "the saved toggle should stay unchanged in disabled mode");
		this.context.takeScreenshot("invisibility-toggle-unavailable");
	}

	/**
	 * OneConfig mode follows the toggle on the mod's OneConfig card, which the toggle key switches, and OneConfig's
	 * display rules. OneConfig's file follows each change at once; it is read before anything opens OneConfig's
	 * screen, which would save it anyway.
	 */
	private void checkOneConfigMode(final KeyBinding toggleKey) {
		this.configure(config -> config.setMode(ConfigMode.ONECONFIG));
		check(!this.oneConfigEnabled(), "OneConfig's toggle should be off by default");
		TestScene.expect(this.context, "OneConfig mode with OneConfig's toggle off", HIDDEN, HIDDEN);

		this.context.pressKey(toggleKey);
		check(this.oneConfigEnabled(), "the toggle key should turn on OneConfig's toggle");
		check(this.isEnabled(), "the custom toggle should stay as it was");
		this.context.takeScreenshot("invisibility-toggled-on-oneconfig");
		TestScene.expect(this.context, "OneConfig mode with OneConfig's toggle on", TRANSLUCENT, TRANSLUCENT);
		this.waitForOneConfigFile("the toggle on", file -> file.get("enabled").getAsBoolean());

		this.context.runOnClient(client -> this.oneConfig().setDisplayRules(new DisplayRules(DisplayStyle.VISIBLE,
				EntityFilterMode.WHITELIST, Collections.singletonList("armorstand"))));
		TestScene.expect(this.context, "OneConfig's display rules", HIDDEN, OPAQUE);
		this.waitForOneConfigFile("the display rules", file -> file.get("style").getAsInt()
				== DisplayStyle.VALUES.indexOf(DisplayStyle.VISIBLE)
				&& file.get("filterMode").getAsInt() == EntityFilterMode.VALUES.indexOf(EntityFilterMode.WHITELIST)
				&& file.get("entities").getAsString().equals("armorstand"));
		this.context.runOnClient(client -> this.oneConfig().setDisplayRules(DisplayRules.DEFAULTS));

		this.context.pressKey(toggleKey);
		check(!this.oneConfigEnabled(), "the toggle key should turn OneConfig's toggle off again");
		this.waitForOneConfigFile("the toggle off", file -> !file.get("enabled").getAsBoolean());
	}

	/** Waits until OneConfig's file for this mod, in its current profile, shows {@code what}. */
	private void waitForOneConfigFile(final String what, final Predicate<JsonObject> condition) {
		for (int tick = 0; tick < ONECONFIG_FILE_TIMEOUT_TICKS; tick++) {
			JsonObject file = this.readOneConfigFile();
			if (file != null && condition.test(file)) {
				LOGGER.info("OneConfig's file shows {}: {}", what, file);
				return;
			}
			this.context.waitTick();
		}
		throw new AssertionError("OneConfig's file should show " + what + " right away, but holds "
				+ this.readOneConfigFile());
	}

	/**
	 * OneConfig's file for this mod, which OneConfig keeps in the folder of its current profile, under
	 * {@code OneConfig/profiles} in the game directory.
	 */
	private JsonObject readOneConfigFile() {
		Path profiles = this.context.computeOnClient(client -> client.mcDataDir).toPath().resolve("OneConfig")
				.resolve("profiles");
		try (Stream<Path> files = Files.walk(profiles)) {
			List<Path> found = files.filter(path -> path.getFileName().toString().equals(OneConfigBridge.CONFIG_FILE_NAME))
					.collect(Collectors.toList());
			check(found.size() == 1, "there should be one " + OneConfigBridge.CONFIG_FILE_NAME + ", found " + found);
			return new JsonParser().parse(new String(Files.readAllBytes(found.get(0)), StandardCharsets.UTF_8))
					.getAsJsonObject();
		} catch (IOException e) {
			throw new UncheckedIOException(e);
		}
	}

	/** With reset on world exit, every world starts from the singleplayer default. */
	private void checkResetOnWorldExit(final KeyBinding toggleKey) {
		this.configure(config -> {
			config.setSingleplayerDefault(true);
			config.setResetOnWorldExit(true);
		});
		// Leave this world disabled to check the reset on world exit below.
		this.context.pressKey(toggleKey);
		check(!this.isEnabled(), "toggle key should disable the feature before leaving");
		this.leaveWorld();

		this.joinWorld();
		check(this.isEnabled(), "reset on world exit should restore the singleplayer default");
		this.configure(config -> config.setResetOnWorldExit(false));
		this.context.pressKey(toggleKey);
		check(!this.isEnabled(), "toggle key should disable the feature before leaving");
		this.leaveWorld();

		this.joinWorld();
		check(!this.isEnabled(), "without reset on world exit the state should carry over");
		this.leaveWorld();
	}

	private ConfigMode unchosenMode() {
		return this.oneConfigInstalled ? ConfigMode.ONECONFIG : ConfigMode.CUSTOM;
	}

	private List<ConfigMode> offeredModes() {
		return this.oneConfigInstalled
				? Arrays.asList(ConfigMode.values())
				: Arrays.asList(ConfigMode.DISABLED, ConfigMode.CUSTOM);
	}

	private InvisibilityConfigScreen configScreen(final Object screen) {
		check(screen instanceof InvisibilityConfigScreen, "the settings screen should be open, was " + screen);
		return (InvisibilityConfigScreen) screen;
	}

	private StringListScreen listScreen(final Object screen) {
		check(screen instanceof StringListScreen, "a list screen should be open, was " + screen);
		return (StringListScreen) screen;
	}

	private void joinWorld() {
		this.context.createWorld();
		this.context.waitFor("the controller to see the joined world",
				client -> Invisibility.controller().scene().kind() != Scene.Kind.NONE);
		Scene scene = this.scene();
		LOGGER.info("Joined {}", scene);
		check(scene.kind() == Scene.Kind.SINGLEPLAYER, "a world hosted by this client should count as singleplayer");
	}

	private void leaveWorld() {
		this.context.leaveWorld();
		this.context.waitFor("the controller to see the disconnect",
				client -> Invisibility.controller().scene().kind() == Scene.Kind.NONE);
	}

	/** Changes the mod's configuration on the client thread. */
	private void configure(final Consumer<InvisibilityConfig> change) {
		this.context.runOnClient(client -> change.accept(Invisibility.config()));
	}

	/** The mod's own main toggle. */
	private boolean isEnabled() {
		return this.context.computeOnClient(client -> Invisibility.config().enabled());
	}

	private DisplayRules displayRules() {
		return this.context.computeOnClient(client -> Invisibility.config().displayRules());
	}

	/** The settings OneConfig holds. */
	private EditableSettings oneConfig() {
		return OneConfigBridge.settings().orElseThrow(() -> new AssertionError("OneConfig is not available"));
	}

	/** The toggle on the mod's OneConfig card. */
	private boolean oneConfigEnabled() {
		return this.context.computeOnClient(client -> this.oneConfig().enabled());
	}

	private Scene scene() {
		return this.context.computeOnClient(client -> Invisibility.controller().scene());
	}

	private static InvisibilityConfig loadSavedConfig() {
		return InvisibilityConfig.load(InvisibilityConfig.pathIn(Loader.instance().getConfigDir()));
	}
}
