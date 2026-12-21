package com.urntt.invisibility.config;

import java.util.ArrayList;
import java.util.Collections;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import net.minecraft.entity.Entity;
import net.minecraft.entity.EntityList;
import net.minecraft.entity.player.EntityPlayer;

/**
 * Reads entries of the entity list. Minecraft 1.8.9 has no namespaced entity IDs, so an entry names an entity type by
 * the name {@code /summon} and the {@code type} selector argument use, for example {@code ArmorStand}, or
 * {@code modid.Name} for an entity of a Forge mod. Players, which have no such name, are {@code Player}, as in 1.8.9's
 * selectors. Names match regardless of upper and lower case.
 *
 * <p>Only {@link #known()}, {@link #canonical(String)} and {@link #of(Entity)} read the game's entity list; the rest
 * works on plain strings, so the configuration can be tested without starting the game.
 */
public final class EntityNames {
	/** The name of players, which the game's entity list does not register. */
	public static final String PLAYER = "Player";

	private EntityNames() {
	}

	/**
	 * Returns the form names are compared in, so that {@code armorstand} matches {@code ArmorStand}.
	 */
	public static String key(final String name) {
		return name.trim().toLowerCase(Locale.ROOT);
	}

	/**
	 * Trims every entry, and drops blank entries and repeated ones (regardless of case), keeping the order and the
	 * first spelling of each.
	 */
	public static List<String> normalizeAll(final List<String> entries) {
		Map<String, String> normalized = new LinkedHashMap<>();
		if (entries != null) {
			for (String entry : entries) {
				if (entry != null && !entry.trim().isEmpty() && !normalized.containsKey(key(entry))) {
					normalized.put(key(entry), entry.trim());
				}
			}
		}
		return Collections.unmodifiableList(new ArrayList<>(normalized.values()));
	}

	/** The names of every entity type the game knows, including players and the entities of installed mods. */
	public static List<String> known() {
		List<String> names = new ArrayList<>(EntityList.getEntityNameList());
		names.add(PLAYER);
		return names;
	}

	/**
	 * Returns the game's spelling of the entity type {@code entry} names, or {@code null} if the game knows no such
	 * type, which the list editor does not accept. Entries of unknown types already in the configuration file, for
	 * example those of a mod that is no longer installed, stay there and never match.
	 */
	public static String canonical(final String entry) {
		String key = key(entry);
		for (String name : known()) {
			if (key(name).equals(key)) {
				return name;
			}
		}
		return null;
	}

	/** The name of {@code entity}'s type, or {@code null} if it has none. */
	public static String of(final Entity entity) {
		return entity instanceof EntityPlayer ? PLAYER : EntityList.getEntityString(entity);
	}
}
