package com.urntt.invisibility.compat;

import com.urntt.invisibility.Invisibility;
import com.urntt.invisibility.config.EditableSettings;
import java.util.Optional;
import java.util.function.Supplier;

/**
 * Connects the mod to its optional OneConfig integration without referencing OneConfig classes. The integration in
 * {@code compat.oneconfig} registers itself here when the mod finds OneConfig installed, so while OneConfig is not
 * installed nothing is registered and OneConfig mode is unavailable.
 */
public final class OneConfigBridge {
	/** OneConfig's mod id. */
	public static final String MOD_ID = "oneconfig";

	/**
	 * The name of OneConfig's file for this mod, which OneConfig keeps in each of its profiles. The name keeps it apart
	 * from the mod's own {@code invisibility.json}.
	 */
	public static final String CONFIG_FILE_NAME = Invisibility.MOD_ID + "-oneconfig.json";

	private static Supplier<EditableSettings> settings;
	private static Runnable openOneConfig;

	private OneConfigBridge() {
	}

	/**
	 * Called by the OneConfig integration once its settings are registered with OneConfig.
	 *
	 * @param settings      the settings OneConfig holds
	 * @param openOneConfig opens the mod's page in OneConfig, which holds the settings besides the main toggle
	 */
	public static void register(final Supplier<EditableSettings> settings, final Runnable openOneConfig) {
		OneConfigBridge.settings = settings;
		OneConfigBridge.openOneConfig = openOneConfig;
	}

	/** Whether OneConfig is installed and holds this mod's settings. */
	public static boolean isAvailable() {
		return settings != null;
	}

	/** The settings OneConfig holds, if it is available. */
	public static Optional<EditableSettings> settings() {
		return settings != null ? Optional.of(settings.get()) : Optional.<EditableSettings>empty();
	}

	/** Opens the mod's page in OneConfig, if OneConfig is available. */
	public static void openOneConfig() {
		if (openOneConfig != null) {
			openOneConfig.run();
		}
	}

	/** Forgets the registered integration, so unit tests can start without OneConfig. */
	static void clear() {
		settings = null;
		openOneConfig = null;
	}
}
