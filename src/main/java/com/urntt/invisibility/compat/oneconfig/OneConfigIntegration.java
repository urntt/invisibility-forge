package com.urntt.invisibility.compat.oneconfig;

import com.urntt.invisibility.compat.OneConfigBridge;

/**
 * Registers the mod's settings with OneConfig. The mod only calls this when OneConfig is installed, so this package
 * is the only place that may reference OneConfig classes.
 */
public final class OneConfigIntegration {
	private OneConfigIntegration() {
	}

	public static void register() {
		final InvisibilityOneConfig config = new InvisibilityOneConfig();
		// The main toggle sits on the mod's card in OneConfig's mod list, and the other settings on the mod's page,
		// which "Open in OneConfig" opens.
		OneConfigBridge.register(() -> config, config::openGui);
	}
}
