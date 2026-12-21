package com.urntt.invisibility;

import com.urntt.invisibility.config.InvisibilityConfigScreen;
import java.util.Queue;
import java.util.concurrent.ConcurrentLinkedQueue;
import net.minecraft.client.Minecraft;
import net.minecraft.client.multiplayer.ServerData;
import net.minecraft.client.resources.I18n;
import net.minecraft.client.settings.KeyBinding;
import net.minecraftforge.fml.common.eventhandler.SubscribeEvent;
import net.minecraftforge.fml.common.gameevent.TickEvent;
import net.minecraftforge.fml.common.network.FMLNetworkEvent;

/**
 * Connects the {@link InvisibilityController} to the game: handles the key bindings, and reports joining and leaving
 * worlds. The rendering itself goes through the mixins.
 */
public final class ClientEventHandler {
	private final Minecraft minecraft = Minecraft.getMinecraft();
	private final InvisibilityController controller;
	private final KeyBinding toggleKey;
	private final KeyBinding openSettingsKey;
	/**
	 * Joins and disconnects reported on network threads, applied on the client thread at the start of the next tick.
	 * {@link Minecraft#addScheduledTask} is not used because it locks the task queue, which the client thread holds
	 * while it runs tasks, so it could block a network thread.
	 */
	private final Queue<Runnable> connectionChanges = new ConcurrentLinkedQueue<>();

	ClientEventHandler(final InvisibilityController controller, final KeyBinding toggleKey,
			final KeyBinding openSettingsKey) {
		this.controller = controller;
		this.toggleKey = toggleKey;
		this.openSettingsKey = openSettingsKey;
	}

	@SubscribeEvent
	public void onClientTick(final TickEvent.ClientTickEvent event) {
		if (event.phase == TickEvent.Phase.START) {
			// Before the world ticks and renders, so the first frame in a new world already sees its scene.
			Runnable change;
			while ((change = this.connectionChanges.poll()) != null) {
				change.run();
			}
			return;
		}
		while (this.toggleKey.isPressed()) {
			this.toggle();
		}
		while (this.openSettingsKey.isPressed()) {
			this.minecraft.displayGuiScreen(new InvisibilityConfigScreen(this.minecraft.currentScreen));
		}
	}

	/** Fired on a network thread once the connection to a server, including the integrated one, is established. */
	@SubscribeEvent
	public void onConnected(final FMLNetworkEvent.ClientConnectedToServerEvent event) {
		final boolean local = event.isLocal;
		this.connectionChanges.add(() -> this.controller.onJoin(local ? Scene.SINGLEPLAYER : Scene.multiplayer(this.serverAddress())));
	}

	/** Fired on a network thread, possibly more than once per connection. */
	@SubscribeEvent
	public void onDisconnected(final FMLNetworkEvent.ClientDisconnectionFromServerEvent event) {
		this.connectionChanges.add(this.controller::onDisconnect);
	}

	private String serverAddress() {
		ServerData server = this.minecraft.getCurrentServerData();
		return server != null ? server.serverIP : null;
	}

	private void toggle() {
		InvisibilityController.ToggleResult result = this.controller.toggle();
		if (this.minecraft.thePlayer == null) {
			return;
		}

		String message;
		switch (result) {
			case ENABLED:
				message = Texts.optionStatus(Invisibility.FEATURE_NAME_KEY, true);
				break;
			case DISABLED:
				message = Texts.optionStatus(Invisibility.FEATURE_NAME_KEY, false);
				break;
			case BLOCKED:
				message = I18n.format(Invisibility.BLOCKED_MESSAGE_KEY);
				break;
			case UNAVAILABLE:
			default:
				message = I18n.format(Invisibility.UNAVAILABLE_MESSAGE_KEY);
				break;
		}
		// Vanilla 1.8.9 shows action bar messages (chat type 2) through the record overlay.
		this.minecraft.ingameGUI.setRecordPlaying(message, false);
	}
}
