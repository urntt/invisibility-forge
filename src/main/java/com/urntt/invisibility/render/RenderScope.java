package com.urntt.invisibility.render;

import com.urntt.invisibility.Appearance;
import com.urntt.invisibility.Invisibility;
import java.util.Arrays;
import net.minecraft.entity.Entity;

/**
 * The entities the renderer is drawing right now, each with the {@link Appearance} the mod chose for it when the
 * renderer started on it. While an entity is in scope, its invisibility checks answer as for an entity the player may
 * see: an {@link Appearance#OPAQUE} entity reads as not invisible, so vanilla draws it like any visible entity, and an
 * {@link Appearance#TRANSLUCENT} or opaque one reads as not invisible to the player, so vanilla draws it the way it
 * draws invisible teammates and shows its name tag. Everything outside the scope, including the entity itself between
 * frames, stays vanilla.
 *
 * <p>Entering and leaving happen around {@code RenderManager.doRenderEntity}, which draws an entity's body, layers,
 * name tag, shadow, and fire. Entities drawn while another is being drawn (an arrow stuck in a mob) get their own,
 * nested scope. Only the client thread renders, so the scope is not synchronized.
 */
public final class RenderScope {
	private static Entity[] entities = new Entity[4];
	private static Appearance[] appearances = new Appearance[4];
	private static int depth;

	private RenderScope() {
	}

	/** Called when the renderer starts drawing {@code entity}. */
	public static void enter(final Entity entity) {
		Appearance appearance = Invisibility.controller().appearance(entity);
		if (depth == entities.length) {
			entities = Arrays.copyOf(entities, depth * 2);
			appearances = Arrays.copyOf(appearances, depth * 2);
		}
		entities[depth] = entity;
		appearances[depth] = appearance;
		depth++;
	}

	/** Called when the renderer has finished drawing the entity it entered last. */
	public static void exit() {
		if (depth > 0) {
			depth--;
			entities[depth] = null;
			appearances[depth] = null;
		}
	}

	/** Whether {@code entity} is being drawn as if it were not invisible. */
	public static boolean drawsOpaque(final Entity entity) {
		return appearanceOf(entity) == Appearance.OPAQUE;
	}

	/** Whether {@code entity} is being drawn as visible to the player, translucent or opaque. */
	public static boolean showsToPlayer(final Entity entity) {
		Appearance appearance = appearanceOf(entity);
		return appearance != null && appearance != Appearance.VANILLA;
	}

	/** The appearance of {@code entity} if it is the entity being drawn, or {@code null}. */
	private static Appearance appearanceOf(final Entity entity) {
		return depth > 0 && entities[depth - 1] == entity ? appearances[depth - 1] : null;
	}
}
