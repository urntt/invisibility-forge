package com.urntt.invisibility.gametest;

import static com.urntt.invisibility.gametest.ClientGameTestContext.check;

import java.awt.image.BufferedImage;
import java.io.File;
import java.io.IOException;
import java.io.UncheckedIOException;
import java.util.Locale;
import java.util.function.Function;
import javax.imageio.ImageIO;
import net.minecraft.client.Minecraft;
import net.minecraft.entity.Entity;
import net.minecraft.entity.item.EntityArmorStand;
import net.minecraft.entity.passive.EntityPig;
import net.minecraft.util.BlockPos;

/**
 * Builds a still, bright scene with invisible entities in front of the player, and observes how the renderer draws
 * them. The scene holds an invisible pig with a custom name, a mob that does not burn in daylight, and an invisible
 * armor stand, a living entity that is not a mob. The pig stands straight ahead, so the player looks at it: 1.8.9 only
 * shows the names of mobs that the player looks at. Minecraft 1.8.9 has no way to make other entities invisible, so the
 * scene has no entity that is not alive.
 */
final class TestScene {
	/** Blocks between the player and the entities, along the direction the player looks. */
	private static final int DISTANCE = 4;
	/** Degrees the player looks down, so the crosshair rests on the pig {@link #DISTANCE} blocks away. */
	private static final int PITCH = 15;
	/** Two channels that differ by this much in total make a pixel count as changed. */
	private static final int PIXEL_THRESHOLD = 24;
	/** Ticks a killed mob takes to disappear and to drop its experience. */
	private static final int DEATH_TICKS = 40;
	/** The longest effect duration /effect accepts, in seconds. */
	private static final int EFFECT_SECONDS = 1000000;
	private static final int INVISIBILITY_EFFECT = 14;
	/** Frames are drawn between ticks, so waiting this many ticks lets the renderer draw the latest settings. */
	private static final int RENDER_TICKS = 3;
	/** A short render distance, so the new world's chunks are all loaded and built soon. */
	private static final int RENDER_DISTANCE_CHUNKS = 4;
	/** Ticks between two screenshots that must match for the scene to count as still. */
	private static final int SETTLE_INTERVAL_TICKS = 20;
	/** How many times {@link #settle} compares screenshots before it gives up. */
	private static final int SETTLE_ATTEMPTS = 30;

	private TestScene() {
	}

	/**
	 * Makes the scene still and bright: noon without weather, mobs, or clouds, with the player standing on the ground
	 * and looking south, slightly down.
	 */
	static void prepare(final ClientGameTestContext context) {
		for (String command : new String[] {
				"gamerule doDaylightCycle false",
				"gamerule doMobSpawning false",
				"time set 6000",
				"weather clear " + EFFECT_SECONDS}) {
			context.runCommand(command);
		}
		// A new superflat world comes with animals and villagers; mobs drop items and experience when killed.
		context.tryCommand("kill @e[type=!Player]");
		context.waitTicks(DEATH_TICKS);
		context.tryCommand("kill @e[type=!Player]");
		context.runOnClient(client -> {
			client.gameSettings.clouds = 0;
			client.gameSettings.viewBobbing = false;
			client.gameSettings.renderDistanceChunks = RENDER_DISTANCE_CHUNKS;
		});
		BlockPos feet = context.computeOnClient(client -> new BlockPos(client.thePlayer));
		context.runCommand(String.format(Locale.ROOT, "tp @p %d.5 %d %d.5 0 %d", feet.getX(), feet.getY(), feet.getZ(),
				PITCH));
		context.waitFor("the player to look south", client -> client.thePlayer.rotationYaw == 0.0F
				&& client.thePlayer.rotationPitch == PITCH && client.thePlayer.onGround);
	}

	/**
	 * Waits until the scene stops changing by itself, which takes a while in a new world, whose chunks arrive and are
	 * built bit by bit: until two screenshots {@link #SETTLE_INTERVAL_TICKS} apart differ in at most
	 * {@code maxNoisePixels} pixels.
	 */
	static void settle(final ClientGameTestContext context, final int maxNoisePixels) {
		File before = context.takeScreenshot("invisibility-scene-settling-a");
		for (int attempt = 1; attempt <= SETTLE_ATTEMPTS; attempt++) {
			context.waitTicks(SETTLE_INTERVAL_TICKS);
			File after = context.takeScreenshot("invisibility-scene-settling-" + (attempt % 2 == 0 ? "a" : "b"));
			int changed = changedPixels(before, after);
			if (changed <= maxNoisePixels) {
				ClientGameTestContext.LOGGER.info("The scene was still after {} comparisons", attempt);
				return;
			}
			ClientGameTestContext.LOGGER.info("The scene is still changing: {} pixels", changed);
			before = after;
		}
		throw new AssertionError("the scene did not stop changing");
	}

	/** Summons the invisible entities in front of the player and waits until the client sees them. */
	static void summon(final ClientGameTestContext context) {
		BlockPos feet = context.computeOnClient(client -> new BlockPos(client.thePlayer));
		int x = feet.getX();
		int y = feet.getY();
		int z = feet.getZ() + DISTANCE;
		// Facing north, towards the player.
		context.runCommand(String.format(Locale.ROOT, "summon Pig %d.5 %d %d.5 {NoAI:1b,Silent:1b,PersistenceRequired:1b,"
				+ "CustomName:\"Hidden\",Rotation:[180f,0f]}", x, y, z));
		context.runCommand(String.format(Locale.ROOT, "effect @e[type=Pig] %d %d 0 true", INVISIBILITY_EFFECT,
				EFFECT_SECONDS));
		context.runCommand(String.format(Locale.ROOT, "summon ArmorStand %d.5 %d %d.5 {Invisible:1b,ShowArms:1b,"
				+ "Rotation:[180f,0f]}", x + 2, y, z));
		// The checks run outside the mod's render scope, so they read the entities' real invisibility.
		context.waitFor("the client to see the invisible entities", client -> {
			Entity pig = find(client, EntityPig.class);
			Entity stand = find(client, EntityArmorStand.class);
			return pig != null && pig.isInvisible() && stand != null && stand.isInvisible();
		});
		// Let the entities' positions settle and render once, and the player's crosshair find the pig.
		context.waitFor("the player to look at the pig", client -> client.pointedEntity instanceof EntityPig);
		context.waitTicks(10);
	}

	/**
	 * Observes how the renderer draws the pig and the armor stand now, and checks it against the expectation. The pig's
	 * name tag must be drawn exactly when its body is, and the armor stand, which has no name, never shows one. Name
	 * tags are only drawn while the HUD is shown.
	 */
	static void expect(final ClientGameTestContext context, final String situation, final RenderRecorder.Seen pig,
			final RenderRecorder.Seen armorStand) {
		RenderRecorder.Observation pigSeen = observe(context, EntityPig.class);
		RenderRecorder.Observation standSeen = observe(context, EntityArmorStand.class);
		ClientGameTestContext.LOGGER.info("{}: pig {}, armor stand {}", situation, pigSeen, standSeen);
		check(pigSeen.seen == pig, situation + ": the pig should be " + pig + ", was " + pigSeen);
		check(standSeen.seen == armorStand, situation + ": the armor stand should be " + armorStand + ", was " + standSeen);
		boolean nameTag = pig != RenderRecorder.Seen.HIDDEN;
		check(pigSeen.nameTag == nameTag, situation + ": the pig's name tag should " + (nameTag ? "" : "not ")
				+ "be shown");
		check(!standSeen.nameTag, situation + ": the armor stand has no name tag to show");
	}

	/** How the renderer draws the entity of {@code type} in the scene, after letting it draw a few frames. */
	static RenderRecorder.Observation observe(final ClientGameTestContext context, final Class<? extends Entity> type) {
		return observe(context, client -> find(client, type), type.getSimpleName());
	}

	/** How the renderer draws the local player, which needs a third-person view to be drawn at all. */
	static RenderRecorder.Observation observePlayer(final ClientGameTestContext context) {
		return observe(context, client -> client.thePlayer, "the local player");
	}

	private static RenderRecorder.Observation observe(final ClientGameTestContext context,
			final Function<Minecraft, Entity> entity, final String name) {
		context.runOnClient(client -> RenderRecorder.clear());
		context.waitTicks(RENDER_TICKS);
		RenderRecorder.Observation observation = context.computeOnClient(client -> {
			Entity found = entity.apply(client);
			check(found != null, name + " should be in the world");
			return RenderRecorder.observation(found);
		});
		check(observation != null, name + " should have been drawn");
		return observation;
	}

	static Entity find(final Minecraft client, final Class<? extends Entity> type) {
		for (Entity entity : client.theWorld.loadedEntityList) {
			if (type.isInstance(entity)) {
				return entity;
			}
		}
		return null;
	}

	/**
	 * Counts the pixels that differ between two screenshots of the same view. The scene is still, so they differ only
	 * where the renderer draws something else.
	 */
	static int changedPixels(final File first, final File second) {
		BufferedImage a = readImage(first);
		BufferedImage b = readImage(second);
		check(a.getWidth() == b.getWidth() && a.getHeight() == b.getHeight(), "screenshots should have the same size");
		int changed = 0;
		for (int y = 0; y < a.getHeight(); y++) {
			for (int x = 0; x < a.getWidth(); x++) {
				int p = a.getRGB(x, y);
				int q = b.getRGB(x, y);
				int difference = Math.abs(((p >> 16) & 0xFF) - ((q >> 16) & 0xFF))
						+ Math.abs(((p >> 8) & 0xFF) - ((q >> 8) & 0xFF))
						+ Math.abs((p & 0xFF) - (q & 0xFF));
				if (difference > PIXEL_THRESHOLD) {
					changed++;
				}
			}
		}
		return changed;
	}

	static String percent(final int pixels, final File screenshot) {
		BufferedImage image = readImage(screenshot);
		return String.format(Locale.ROOT, "%.2f%%", 100.0 * pixels / (image.getWidth() * image.getHeight()));
	}

	private static BufferedImage readImage(final File file) {
		try {
			BufferedImage image = ImageIO.read(file);
			check(image != null, "could not read " + file);
			return image;
		} catch (IOException e) {
			throw new UncheckedIOException(e);
		}
	}
}
