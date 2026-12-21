package com.urntt.invisibility.config;

import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import java.util.Objects;

/**
 * Where the feature may be active and what a reset restores there. Only the mod's own settings have these rules;
 * OneConfig mode has none, because OneConfig's profiles take their place. Immutable.
 */
public final class SceneRules {
	/** The defaults: the feature starts off everywhere, nothing is reset, and every server is ruled out. */
	public static final SceneRules DEFAULTS = new SceneRules(false, false, false, false, MultiplayerMode.DISABLED,
			Collections.<String>emptyList());

	private final boolean singleplayerDefault;
	private final boolean multiplayerDefault;
	private final boolean resetOnWorldExit;
	private final boolean resetOnGameExit;
	private final MultiplayerMode multiplayerMode;
	private final List<String> servers;

	/**
	 * @param singleplayerDefault the state a reset restores in singleplayer worlds
	 * @param multiplayerDefault  the state a reset restores on multiplayer servers that the multiplayer mode allows
	 * @param resetOnWorldExit    whether every world starts from its default state
	 * @param resetOnGameExit     whether the first world after starting the game starts from its default state
	 * @param multiplayerMode     on which multiplayer servers the feature may be active
	 * @param servers             the server list used by the whitelist and blacklist modes
	 */
	public SceneRules(final boolean singleplayerDefault, final boolean multiplayerDefault,
			final boolean resetOnWorldExit, final boolean resetOnGameExit, final MultiplayerMode multiplayerMode,
			final List<String> servers) {
		this.singleplayerDefault = singleplayerDefault;
		this.multiplayerDefault = multiplayerDefault;
		this.resetOnWorldExit = resetOnWorldExit;
		this.resetOnGameExit = resetOnGameExit;
		this.multiplayerMode = Objects.requireNonNull(multiplayerMode);
		this.servers = Collections.unmodifiableList(new ArrayList<>(servers));
	}

	public boolean singleplayerDefault() {
		return this.singleplayerDefault;
	}

	public boolean multiplayerDefault() {
		return this.multiplayerDefault;
	}

	public boolean resetOnWorldExit() {
		return this.resetOnWorldExit;
	}

	public boolean resetOnGameExit() {
		return this.resetOnGameExit;
	}

	public MultiplayerMode multiplayerMode() {
		return this.multiplayerMode;
	}

	public List<String> servers() {
		return this.servers;
	}

	@Override
	public boolean equals(final Object other) {
		if (this == other) {
			return true;
		}
		if (!(other instanceof SceneRules)) {
			return false;
		}
		SceneRules rules = (SceneRules) other;
		return this.singleplayerDefault == rules.singleplayerDefault && this.multiplayerDefault == rules.multiplayerDefault
				&& this.resetOnWorldExit == rules.resetOnWorldExit && this.resetOnGameExit == rules.resetOnGameExit
				&& this.multiplayerMode == rules.multiplayerMode && this.servers.equals(rules.servers);
	}

	@Override
	public int hashCode() {
		return Objects.hash(this.singleplayerDefault, this.multiplayerDefault, this.resetOnWorldExit,
				this.resetOnGameExit, this.multiplayerMode, this.servers);
	}

	@Override
	public String toString() {
		return "SceneRules[singleplayerDefault=" + this.singleplayerDefault + ", multiplayerDefault="
				+ this.multiplayerDefault + ", resetOnWorldExit=" + this.resetOnWorldExit + ", resetOnGameExit="
				+ this.resetOnGameExit + ", multiplayerMode=" + this.multiplayerMode + ", servers=" + this.servers + "]";
	}
}
