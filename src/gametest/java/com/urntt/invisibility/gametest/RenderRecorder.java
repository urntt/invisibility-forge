package com.urntt.invisibility.gametest;

import java.util.HashMap;
import java.util.Map;
import java.util.Objects;
import net.minecraft.entity.Entity;

/**
 * Records how vanilla's renderer drew each living entity, fed by the test's own mixin. It is the 1.8.9 counterpart of
 * reading an entity's render state: the renderer decides between hiding the body, drawing it translucent, and drawing
 * it normally only while it draws, so the mixin writes down the decision it made. Only the client thread uses it.
 */
public final class RenderRecorder {
	/** How the renderer drew an entity's body. */
	enum Seen {
		/** Vanilla invisibility: nothing of the body is drawn. */
		HIDDEN,
		/** Vanilla's look for invisible teammates of a team that sees friendly invisibles. */
		TRANSLUCENT,
		/** Drawn as if it were not invisible. */
		OPAQUE
	}

	/** How the renderer drew an entity, and whether it drew its name tag. */
	static final class Observation {
		final Seen seen;
		final boolean nameTag;

		Observation(final Seen seen, final boolean nameTag) {
			this.seen = seen;
			this.nameTag = nameTag;
		}

		@Override
		public boolean equals(final Object other) {
			return other instanceof Observation && ((Observation) other).seen == this.seen
					&& ((Observation) other).nameTag == this.nameTag;
		}

		@Override
		public int hashCode() {
			return Objects.hash(this.seen, this.nameTag);
		}

		@Override
		public String toString() {
			return this.seen + (this.nameTag ? " with name tag" : " without name tag");
		}
	}

	private static final Map<Integer, Seen> BODIES = new HashMap<>();
	private static final Map<Integer, Boolean> NAME_TAGS = new HashMap<>();

	private RenderRecorder() {
	}

	/**
	 * Called by the mixin when the renderer draws {@code entity}'s body: normally if it is {@code visible}, else
	 * translucent if it is {@code translucent}, else not at all.
	 */
	public static void recordBody(final Entity entity, final boolean visible, final boolean translucent) {
		BODIES.put(entity.getEntityId(), visible ? Seen.OPAQUE : translucent ? Seen.TRANSLUCENT : Seen.HIDDEN);
	}

	/** Called by the mixin when the renderer decides whether to draw {@code entity}'s name tag. */
	public static void recordNameTag(final Entity entity, final boolean drawn) {
		NAME_TAGS.put(entity.getEntityId(), drawn);
	}

	static void clear() {
		BODIES.clear();
		NAME_TAGS.clear();
	}

	/** How {@code entity} was drawn since the last {@link #clear()}, or {@code null} if it was not drawn. */
	static Observation observation(final Entity entity) {
		Seen seen = BODIES.get(entity.getEntityId());
		Boolean nameTag = NAME_TAGS.get(entity.getEntityId());
		return seen != null && nameTag != null ? new Observation(seen, nameTag) : null;
	}
}
