package com.urntt.invisibility.config;

import java.util.Collections;
import java.util.HashSet;
import java.util.List;
import java.util.Objects;
import java.util.Set;

/**
 * How invisible entities are drawn and which of them, shared by the mod's own settings and OneConfig's. The constructor
 * normalizes the entity list ({@link EntityNames#normalizeAll}), so every reader gets the same form. Immutable.
 */
public final class DisplayRules {
	/** The defaults: translucent, for every entity type. */
	public static final DisplayRules DEFAULTS = new DisplayRules(DisplayStyle.TRANSLUCENT, EntityFilterMode.BLACKLIST,
			Collections.<String>emptyList());

	private final DisplayStyle style;
	private final EntityFilterMode filterMode;
	private final List<String> entities;
	/** The entity list in the form names are compared in. */
	private final Set<String> keys = new HashSet<>();

	/**
	 * @param style      how the entities the filter includes are drawn
	 * @param filterMode whether the entity list names the types to leave out or the only types to include
	 * @param entities   the entity list: entity names, for example {@code ArmorStand}
	 */
	public DisplayRules(final DisplayStyle style, final EntityFilterMode filterMode, final List<String> entities) {
		this.style = Objects.requireNonNull(style);
		this.filterMode = Objects.requireNonNull(filterMode);
		this.entities = EntityNames.normalizeAll(entities);
		for (String entity : this.entities) {
			this.keys.add(EntityNames.key(entity));
		}
	}

	public DisplayStyle style() {
		return this.style;
	}

	public EntityFilterMode filterMode() {
		return this.filterMode;
	}

	public List<String> entities() {
		return this.entities;
	}

	/**
	 * Returns whether the filter includes entities named {@code entityName} (see {@link EntityNames}), or entities
	 * without a name if it is {@code null}; those are never listed.
	 */
	public boolean includes(final String entityName) {
		boolean listed = entityName != null && this.keys.contains(EntityNames.key(entityName));
		switch (this.filterMode) {
			case WHITELIST:
				return listed;
			case BLACKLIST:
			default:
				return !listed;
		}
	}

	public DisplayRules withStyle(final DisplayStyle style) {
		return new DisplayRules(style, this.filterMode, this.entities);
	}

	public DisplayRules withFilterMode(final EntityFilterMode filterMode) {
		return new DisplayRules(this.style, filterMode, this.entities);
	}

	public DisplayRules withEntities(final List<String> entities) {
		return new DisplayRules(this.style, this.filterMode, entities);
	}

	@Override
	public boolean equals(final Object other) {
		if (this == other) {
			return true;
		}
		if (!(other instanceof DisplayRules)) {
			return false;
		}
		DisplayRules rules = (DisplayRules) other;
		return this.style == rules.style && this.filterMode == rules.filterMode && this.entities.equals(rules.entities);
	}

	@Override
	public int hashCode() {
		return Objects.hash(this.style, this.filterMode, this.entities);
	}

	@Override
	public String toString() {
		return "DisplayRules[style=" + this.style + ", filterMode=" + this.filterMode + ", entities=" + this.entities
				+ "]";
	}
}
