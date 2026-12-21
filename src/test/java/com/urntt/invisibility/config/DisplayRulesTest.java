package com.urntt.invisibility.config;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.util.Arrays;
import java.util.Collections;
import org.junit.jupiter.api.Test;

/**
 * Checks the entity filter on plain names, without the game's entity list.
 */
class DisplayRulesTest {
	@Test
	void emptyBlacklistIncludesEveryEntity() {
		assertTrue(DisplayRules.DEFAULTS.includes("Zombie"));
		assertTrue(DisplayRules.DEFAULTS.includes(EntityNames.PLAYER));
		assertTrue(DisplayRules.DEFAULTS.includes(null), "entities without a name should be included");
	}

	@Test
	void blacklistLeavesOutListedEntitiesInAnyCase() {
		DisplayRules rules = DisplayRules.DEFAULTS.withEntities(Collections.singletonList("ArmorStand"));
		assertFalse(rules.includes("ArmorStand"));
		assertFalse(rules.includes("armorstand"), "names should match regardless of case");
		assertTrue(rules.includes("Zombie"));
		assertTrue(rules.includes(null));
	}

	@Test
	void whitelistIncludesOnlyListedEntities() {
		DisplayRules rules = new DisplayRules(DisplayStyle.TRANSLUCENT, EntityFilterMode.WHITELIST,
				Arrays.asList("armorstand", "Player"));
		assertTrue(rules.includes("ArmorStand"));
		assertTrue(rules.includes(EntityNames.PLAYER));
		assertFalse(rules.includes("Zombie"));
		assertFalse(rules.includes(null), "entities without a name are never listed");
	}

	@Test
	void entityListIsNormalized() {
		DisplayRules rules = DisplayRules.DEFAULTS.withEntities(Arrays.asList(" Zombie ", "", null, "ZOMBIE", "Pig"));
		assertEquals(Arrays.asList("Zombie", "Pig"), rules.entities(),
				"entries should be trimmed, and blanks and repeats in any case dropped, keeping the first spelling");
	}

	@Test
	void indexesOutOfRangeFallBackToTheDefaults() {
		assertEquals(DisplayStyle.VISIBLE, DisplayStyle.byIndex(DisplayStyle.VALUES.indexOf(DisplayStyle.VISIBLE)));
		assertEquals(DisplayRules.DEFAULTS.style(), DisplayStyle.byIndex(-1));
		assertEquals(DisplayRules.DEFAULTS.filterMode(), EntityFilterMode.byIndex(EntityFilterMode.VALUES.size()));
	}
}
