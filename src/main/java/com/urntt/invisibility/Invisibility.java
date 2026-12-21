package com.urntt.invisibility;

import com.urntt.invisibility.compat.OneConfigBridge;
import com.urntt.invisibility.compat.oneconfig.OneConfigIntegration;
import com.urntt.invisibility.config.InvisibilityConfig;
import com.urntt.invisibility.config.SettingKeys;
import net.minecraft.client.settings.KeyBinding;
import net.minecraftforge.common.MinecraftForge;
import net.minecraftforge.fml.client.registry.ClientRegistry;
import net.minecraftforge.fml.common.Loader;
import net.minecraftforge.fml.common.Mod;
import net.minecraftforge.fml.common.event.FMLInitializationEvent;
import net.minecraftforge.fml.common.event.FMLPreInitializationEvent;
import org.lwjgl.input.Keyboard;

/**
 * The mod's entry point. Name and description come from {@code mcmod.info} and the version from
 * {@code version.properties}, both filled in by the build. The mixins in {@code mixins.invisibility.json} are loaded
 * by Mixin's tweaker, which the jar's manifest names.
 */
@Mod(
		modid = Invisibility.MOD_ID,
		useMetadata = true,
		clientSideOnly = true,
		acceptedMinecraftVersions = "[1.8.9]",
		// Client-only: joining servers must not depend on whether they have this mod.
		acceptableRemoteVersions = "*",
		guiFactory = "com.urntt.invisibility.config.InvisibilityGuiFactory")
public final class Invisibility {
	public static final String MOD_ID = "invisibility";
	public static final String KEY_CATEGORY = "key.category.invisibility.general";
	public static final String TOGGLE_KEY_NAME = "key.invisibility.toggle";
	public static final String OPEN_SETTINGS_KEY_NAME = "key.invisibility.open_settings";

	/** Translation key of the feature's name, shared by the toggle message and the configuration screen. */
	public static final String FEATURE_NAME_KEY = SettingKeys.ENABLED;
	/** Action bar message shown when the toggle key is pressed on a server the multiplayer rules rule out. */
	public static final String BLOCKED_MESSAGE_KEY = "message.invisibility.blocked";
	/** Action bar message shown when the toggle key is pressed while disabled mode is selected. */
	public static final String UNAVAILABLE_MESSAGE_KEY = "message.invisibility.unavailable";

	private static InvisibilityConfig config;
	private static InvisibilityController controller;

	@Mod.EventHandler
	public void preInit(final FMLPreInitializationEvent event) {
		config = InvisibilityConfig.load(InvisibilityConfig.pathIn(event.getModConfigurationDirectory()));
		controller = new InvisibilityController(config::effective, config::editable);
	}

	@Mod.EventHandler
	public void init(final FMLInitializationEvent event) {
		if (Loader.isModLoaded(OneConfigBridge.MOD_ID)) {
			OneConfigIntegration.register();
		}

		KeyBinding toggleKey = new KeyBinding(TOGGLE_KEY_NAME, Keyboard.KEY_NONE, KEY_CATEGORY);
		KeyBinding openSettingsKey = new KeyBinding(OPEN_SETTINGS_KEY_NAME, Keyboard.KEY_NONE, KEY_CATEGORY);
		ClientRegistry.registerKeyBinding(toggleKey);
		ClientRegistry.registerKeyBinding(openSettingsKey);

		MinecraftForge.EVENT_BUS.register(new ClientEventHandler(controller, toggleKey, openSettingsKey));
	}

	public static InvisibilityConfig config() {
		return config;
	}

	public static InvisibilityController controller() {
		return controller;
	}
}
