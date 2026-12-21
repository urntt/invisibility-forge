package com.urntt.invisibility.gametest;

import java.io.File;
import java.util.Map;
import java.util.Queue;
import java.util.concurrent.ConcurrentLinkedQueue;
import java.util.concurrent.ExecutionException;
import java.util.concurrent.FutureTask;
import java.util.concurrent.TimeUnit;
import java.util.concurrent.TimeoutException;
import java.util.function.Consumer;
import java.util.function.Function;
import java.util.function.Predicate;
import java.util.function.Supplier;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiMainMenu;
import net.minecraft.client.gui.GuiScreen;
import net.minecraft.client.gui.ScaledResolution;
import net.minecraft.client.resources.Language;
import net.minecraft.client.resources.LanguageManager;
import net.minecraft.client.settings.KeyBinding;
import net.minecraft.network.NetworkManager;
import net.minecraft.server.MinecraftServer;
import net.minecraft.util.ChatComponentText;
import net.minecraft.util.ScreenShotHelper;
import net.minecraft.world.WorldSettings;
import net.minecraft.world.WorldType;
import net.minecraftforge.fml.common.eventhandler.SubscribeEvent;
import net.minecraftforge.fml.common.gameevent.TickEvent;
import org.apache.logging.log4j.LogManager;
import org.apache.logging.log4j.Logger;
import org.lwjgl.input.Mouse;

/**
 * Drives a running client from the test thread, in the spirit of Fabric's client game test API: work on the client
 * thread, waiting for ticks and conditions, simulated key presses, worlds, server commands, and screenshots.
 */
final class ClientGameTestContext {
	static final Logger LOGGER = LogManager.getLogger("invisibility-gametest");

	private static final long TIMEOUT_MILLIS = TimeUnit.MINUTES.toMillis(2);
	/** Ticks to wait before a screenshot so the screen has been rendered with the latest state. */
	private static final int SCREENSHOT_DELAY_TICKS = 5;

	private final Minecraft minecraft = Minecraft.getMinecraft();
	/**
	 * Work for the client thread, run at the start of the next tick like vanilla runs button actions, rather than
	 * through {@link Minecraft#addScheduledTask}, whose lock would be held while a task waits for the integrated
	 * server, for example when leaving a world.
	 */
	private final Queue<FutureTask<?>> clientTasks = new ConcurrentLinkedQueue<>();
	private final Object tickLock = new Object();
	/** Number of finished client ticks; guarded by {@link #tickLock}. */
	private long ticks;
	private int worldCount;

	@SubscribeEvent
	public void onClientTick(final TickEvent.ClientTickEvent event) {
		if (event.phase == TickEvent.Phase.START) {
			FutureTask<?> task;
			while ((task = this.clientTasks.poll()) != null) {
				task.run();
			}
			return;
		}
		synchronized (this.tickLock) {
			this.ticks++;
			this.tickLock.notifyAll();
		}
	}

	/**
	 * Runs {@code function} on the client thread and returns its result.
	 */
	<T> T computeOnClient(final Function<Minecraft, T> function) {
		FutureTask<T> future = new FutureTask<>(() -> function.apply(this.minecraft));
		this.clientTasks.add(future);
		return await(future, "client task");
	}

	void runOnClient(final Consumer<Minecraft> action) {
		this.computeOnClient(client -> {
			action.accept(client);
			return null;
		});
	}

	/**
	 * Runs {@code command} as the integrated server, with every permission, waits until it has run, and checks that
	 * it succeeded.
	 */
	void runCommand(final String command) {
		check(this.tryCommand(command) > 0, "the command /" + command + " should succeed");
	}

	/**
	 * Like {@link #runCommand(String)}, but returns the command's result instead of checking it: for example the number
	 * of entities {@code /kill} found, which may be none.
	 */
	int tryCommand(final String command) {
		MinecraftServer server = this.computeOnClient(Minecraft::getIntegratedServer);
		check(server != null, "no integrated server to run /" + command);
		FutureTask<Integer> future = new FutureTask<>(() -> server.getCommandManager().executeCommand(server, command));
		server.addScheduledTask(future);
		int result = await(future, "the command /" + command);
		LOGGER.info("Ran /{}: {}", command, result);
		return result;
	}

	/**
	 * Waits until {@code count} more client ticks have finished, including every other handler of the last one.
	 */
	void waitTicks(final int count) {
		long deadline = System.currentTimeMillis() + TIMEOUT_MILLIS;
		synchronized (this.tickLock) {
			long target = this.ticks + count;
			while (this.ticks < target) {
				long remaining = deadline - System.currentTimeMillis();
				if (remaining <= 0) {
					throw new AssertionError("timed out waiting for " + count + " ticks");
				}
				try {
					this.tickLock.wait(remaining);
				} catch (InterruptedException e) {
					throw new AssertionError(e);
				}
			}
		}
		// Client tasks run at the start of a tick, so this returns only after the last tick has completely finished.
		this.runOnClient(client -> {
		});
	}

	void waitTick() {
		this.waitTicks(1);
	}

	/**
	 * Waits until the client has run every task queued with {@link Minecraft#addScheduledTask} so far, which includes
	 * the packets it has received. The test thread holds no lock, so waiting on the game's queue is safe here.
	 */
	void waitForScheduledTasks() {
		try {
			this.minecraft.addScheduledTask(() -> {
			}).get(TIMEOUT_MILLIS, TimeUnit.MILLISECONDS);
		} catch (InterruptedException | ExecutionException | TimeoutException e) {
			throw new AssertionError("the client's scheduled tasks did not finish", e);
		}
	}

	void waitFor(final String description, final Predicate<Minecraft> condition) {
		long deadline = System.currentTimeMillis() + TIMEOUT_MILLIS;
		while (!this.computeOnClient(condition::test)) {
			if (System.currentTimeMillis() > deadline) {
				throw new AssertionError("timed out waiting for " + description);
			}
			this.waitTick();
		}
	}

	/**
	 * Returns the key binding registered under {@code name}, bound to {@code keyCode} for the test.
	 */
	KeyBinding bindKey(final String name, final int keyCode) {
		return this.computeOnClient(client -> {
			for (KeyBinding key : client.gameSettings.keyBindings) {
				if (key.getKeyDescription().equals(name)) {
					key.setKeyCode(keyCode);
					KeyBinding.resetKeyBindingArrayAndHash();
					return key;
				}
			}
			throw new AssertionError("no key binding named " + name);
		});
	}

	void unbindKey(final KeyBinding key) {
		this.runOnClient(client -> {
			key.setKeyCode(key.getKeyCodeDefault());
			KeyBinding.resetKeyBindingArrayAndHash();
		});
	}

	/** Presses and releases {@code key} once, as the game does for a key press event, then waits a tick. */
	void pressKey(final KeyBinding key) {
		this.runOnClient(client -> KeyBinding.onTick(key.getKeyCode()));
		this.waitTick();
	}

	/**
	 * Creates a new superflat creative world and waits until the player stands in it.
	 */
	void createWorld() {
		String name = "invisibility-test-" + ++this.worldCount;
		this.runOnClient(client -> client.launchIntegratedServer(name, name,
				new WorldSettings(0L, WorldSettings.GameType.CREATIVE, false, false, WorldType.FLAT)));
		this.waitFor("the player to stand in world " + name, client -> client.thePlayer != null && client.theWorld != null
				&& client.currentScreen == null && client.thePlayer.onGround);
	}

	/**
	 * Leaves the world like the pause menu's "Save and Quit to Title" button, but in a different order. The pause menu
	 * closes the connection first, and the integrated server then shuts itself down because its owner left; if it
	 * starts doing so before {@code loadWorld} asks it to stop, the task {@code loadWorld} queues on the server never
	 * runs and the client waits forever. So this stops reading packets, lets the client handle the ones it already
	 * read while the world still exists, stops the server with {@code loadWorld}, and only then closes the connection,
	 * which still reports the disconnect to mods.
	 */
	void leaveWorld() {
		this.runOnClient(client -> client.getNetHandler().getNetworkManager().disableAutoRead());
		this.waitForScheduledTasks();
		this.waitTick();
		this.waitForScheduledTasks();
		this.runOnClient(client -> {
			NetworkManager connection = client.getNetHandler().getNetworkManager();
			client.loadWorld(null);
			connection.closeChannel(new ChatComponentText("Quitting"));
			client.displayGuiScreen(new GuiMainMenu());
		});
		this.waitFor("the title screen", client -> client.theWorld == null && client.currentScreen instanceof GuiMainMenu);
	}

	void setScreen(final Supplier<GuiScreen> screen) {
		this.runOnClient(client -> client.displayGuiScreen(screen.get()));
		this.waitTick();
	}

	/**
	 * Moves the mouse cursor, given in the scaled coordinates screens use, from the top left corner.
	 */
	void moveCursor(final int scaledX, final int scaledY) {
		this.runOnClient(client -> {
			ScaledResolution resolution = new ScaledResolution(client);
			int factor = resolution.getScaleFactor();
			Mouse.setCursorPosition(scaledX * factor, client.displayHeight - 1 - scaledY * factor);
		});
	}

	/** Changes the GUI scale (0 is "Auto") and lays out the open screen again, like the video settings do. */
	void setGuiScale(final int guiScale) {
		this.runOnClient(client -> {
			client.gameSettings.guiScale = guiScale;
			if (client.currentScreen != null) {
				ScaledResolution resolution = new ScaledResolution(client);
				client.currentScreen.setWorldAndResolution(client, resolution.getScaledWidth(), resolution.getScaledHeight());
			}
		});
	}

	/** Hides or shows the HUD, as F1 does, which also hides name tags. */
	void setHudHidden(final boolean hidden) {
		this.runOnClient(client -> client.gameSettings.hideGUI = hidden);
		this.waitTicks(2);
	}

	/** Switches the game's language the way the language screen does. */
	void switchLanguage(final String code) {
		this.runOnClient(client -> {
			LanguageManager languages = client.getLanguageManager();
			Language language = null;
			for (Language candidate : languages.getLanguages()) {
				if (candidate.getLanguageCode().equals(code)) {
					language = candidate;
				}
			}
			if (language == null) {
				throw new AssertionError("language " + code + " is not available");
			}
			languages.setCurrentLanguage(language);
			client.gameSettings.language = code;
			client.refreshResources();
			client.fontRendererObj.setUnicodeFlag(languages.isCurrentLocaleUnicode() || client.gameSettings.forceUnicodeFont);
			client.fontRendererObj.setBidiFlag(languages.isCurrentLanguageBidirectional());
		});
	}

	/**
	 * Saves a screenshot to the {@code screenshots} folder of the game directory and returns its file. Hides vanilla's
	 * "Press E to open your inventory" hint first, which a new world shows over the top right corner.
	 */
	File takeScreenshot(final String name) {
		this.runOnClient(client -> client.guiAchievement.clearAchievements());
		this.waitTicks(SCREENSHOT_DELAY_TICKS);
		this.runOnClient(client -> ScreenShotHelper.saveScreenshot(client.mcDataDir, name + ".png", client.displayWidth,
				client.displayHeight, client.getFramebuffer()));
		File file = new File(new File(this.minecraft.mcDataDir, "screenshots"), name + ".png");
		LOGGER.info("Saved screenshot {}", file);
		return file;
	}

	/** Like {@link #takeScreenshot(String)}, but never throws, for use while reporting a failure. */
	void tryTakeScreenshot(final String name) {
		try {
			this.takeScreenshot(name);
		} catch (Throwable e) {
			LOGGER.warn("Could not take screenshot {}", name, e);
		}
	}

	private static <T> T await(final FutureTask<T> future, final String description) {
		try {
			return future.get(TIMEOUT_MILLIS, TimeUnit.MILLISECONDS);
		} catch (ExecutionException e) {
			Throwable cause = e.getCause();
			if (cause instanceof RuntimeException) {
				throw (RuntimeException) cause;
			}
			if (cause instanceof Error) {
				throw (Error) cause;
			}
			throw new IllegalStateException(cause);
		} catch (InterruptedException | TimeoutException e) {
			logThreadDump();
			throw new AssertionError(description + " did not finish", e);
		}
	}

	static void check(final boolean condition, final String message) {
		if (!condition) {
			throw new AssertionError(message);
		}
	}

	/** Logs every thread's stack, to show where the game is stuck. */
	private static void logThreadDump() {
		StringBuilder dump = new StringBuilder("Thread dump:");
		for (Map.Entry<Thread, StackTraceElement[]> entry : Thread.getAllStackTraces().entrySet()) {
			dump.append("\n\"").append(entry.getKey().getName()).append("\" ").append(entry.getKey().getState());
			for (StackTraceElement element : entry.getValue()) {
				dump.append("\n\tat ").append(element);
			}
		}
		LOGGER.error(dump.toString());
	}
}
