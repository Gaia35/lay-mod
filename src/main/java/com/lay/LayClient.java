package com.lay;

import net.fabricmc.api.ClientModInitializer;
import net.fabricmc.fabric.api.client.command.v2.ClientCommandManager;
import net.fabricmc.fabric.api.client.command.v2.ClientCommandRegistrationCallback;
import net.fabricmc.fabric.api.client.event.lifecycle.v1.ClientTickEvents;
import net.fabricmc.fabric.api.client.keybinding.v1.KeyBindingHelper;
import net.fabricmc.fabric.api.client.networking.v1.ClientPlayNetworking;
import net.fabricmc.fabric.api.client.rendering.v1.EntityRendererRegistry;
import net.fabricmc.fabric.api.client.screen.v1.ScreenEvents;
import net.fabricmc.fabric.api.client.screen.v1.Screens;
import net.minecraft.client.MinecraftClient;
import net.minecraft.client.gui.screen.option.KeybindsScreen;
import net.minecraft.client.gui.widget.ButtonWidget;
import net.minecraft.client.option.KeyBinding;
import net.minecraft.client.util.InputUtil;
import net.minecraft.text.Text;
import net.minecraft.util.Identifier;
import net.minecraft.util.PlayerInput;
import net.minecraft.util.math.MathHelper;
import net.minecraft.util.math.Vec3d;
import org.lwjgl.glfw.GLFW;

public class LayClient implements ClientModInitializer {
	private static final KeyBinding.Category CATEGORY =
			KeyBinding.Category.create(Identifier.of(Lay.MOD_ID, "main"));

	private static KeyBinding toggleKey;

	/** Jump key state last tick, for "jump stands you up" without using the press queue. */
	private static boolean jumpWasDown;

	@Override
	public void onInitializeClient() {
		// The seat is invisible, but it still needs a renderer. A custom entity
		// type without one crashes the client as soon as the seat is spawned.
		EntityRendererRegistry.register(Lay.SEAT, EmptySeatRenderer::new);

		// If Valkyrien Skies 2 is installed: tell VS2 that our seat is a normal
		// world entity, so VS2 carries it with the ship. Also done on the server.
		VS2Compat.init();

		LayConfig.load();

		toggleKey = KeyBindingHelper.registerKeyBinding(new KeyBinding(
				"key.lay.toggle",
				InputUtil.Type.KEYSYM,
				GLFW.GLFW_KEY_L,
				CATEGORY));

		// Use the key saved in config/lay.json.
		if (!toggleKey.getBoundKeyTranslationKey().equals(LayConfig.getKeyId())) {
			toggleKey.setBoundKey(LayConfig.getKey());
			KeyBinding.updateKeysByCode();
		}

		ClientTickEvents.END_CLIENT_TICK.register(client -> {
			// Track the jump key state every tick, also when standing or not in a
			// world. Only a fresh press while lying stands the player up. Do NOT
			// use jumpKey.wasPressed() here: its queue keeps the space press from
			// the jump that got you into the air, and that would stand you up the
			// moment you lie down after a jump.
			boolean jumpDown = client.currentScreen == null && client.options.jumpKey.isPressed();
			boolean jumpPressedNow = jumpDown && !jumpWasDown;
			jumpWasDown = jumpDown;

			if (client.player == null || client.getNetworkHandler() == null) {
				return;
			}

			boolean pressedLayKey = false;
			while (toggleKey.wasPressed()) {
				sendToggle(client);
				pressedLayKey = true;
			}

			if (client.player.getVehicle() instanceof SeatEntity seat) {
				// Press the jump key while lying to stand up (like sneak does).
				if (jumpPressedNow && !pressedLayKey) {
					sendToggle(client);
				}

				// Slow shuffle while lying: send the direction of the movement keys.
				// The server moves the seat; the player keeps the lying pose.
				// Send it every tick while lying, also in the air and on a ship:
				// the lying player's own isOnGround() is not reliable (a passenger
				// does not collide with blocks), and the server only uses the shuffle
				// input when the seat is on the ground.
				// The client seat gets the same input, so it moves on the ground
				// every tick by itself (smooth motion on every frame).
				PlayerInput keys = client.player.input.playerInput;
				float forward = (keys.forward() ? 1.0F : 0.0F) - (keys.backward() ? 1.0F : 0.0F);
				float left = (keys.left() ? 1.0F : 0.0F) - (keys.right() ? 1.0F : 0.0F);
				double yaw = client.player.getYaw() * MathHelper.RADIANS_PER_DEGREE;
				float sin = MathHelper.sin(yaw);
				float cos = MathHelper.cos(yaw);
				// Yaw 0 looks at +Z: forward is (-sin, cos), left is (cos, sin).
				float x = forward * -sin + left * cos;
				float z = forward * cos + left * sin;
				seat.setShuffleInput(x, z);
				ClientPlayNetworking.send(new SeatMovePayload(x, z));
			}

			// If the key is changed in the vanilla Controls menu, save it to the config file too.
			String bound = toggleKey.getBoundKeyTranslationKey();
			if (!bound.equals(LayConfig.getKeyId())) {
				LayConfig.setKeyId(bound);
				LayConfig.save();
			}
		});

		// Add a "Lay..." button to the vanilla Key Binds screen.
		ScreenEvents.AFTER_INIT.register((client, screen, scaledWidth, scaledHeight) -> {
			if (screen instanceof KeybindsScreen) {
				ButtonWidget settingsButton = ButtonWidget.builder(
								Text.translatable("screen.lay.config.open"),
								button -> client.setScreen(new LayConfigScreen(screen)))
						.dimensions(scaledWidth - 108, 6, 100, 18)
						.build();
				Screens.getButtons(screen).add(settingsButton);
			}
		});

		// Client-side command: /lay config (also /lay). Works on any server.
		ClientCommandRegistrationCallback.EVENT.register((dispatcher, registryAccess) -> {
			dispatcher.register(ClientCommandManager.literal("lay")
					.executes(context -> openConfigScreen(context.getSource().getClient()))
					.then(ClientCommandManager.literal("config")
							.executes(context -> openConfigScreen(context.getSource().getClient()))));
		});
	}

	/**
	 * Sends the lay key press with the player's position and speed right now.
	 * The server starts the seat there, so lying down in a jump keeps the jump's
	 * forward speed and does not pull the player back to an older position.
	 */
	private static void sendToggle(MinecraftClient client) {
		Vec3d velocity = client.player.getVelocity();
		ClientPlayNetworking.send(new TogglePayload(
				client.player.getX(), client.player.getY(), client.player.getZ(),
				velocity.x, velocity.y, velocity.z,
				client.player.isOnGround()));
	}

	private static int openConfigScreen(MinecraftClient client) {
		client.execute(() -> client.setScreen(new LayConfigScreen(null)));
		return 1;
	}

	public static KeyBinding getKeyBinding() {
		return toggleKey;
	}

	/** Set a new lay key, update the live binding, and save it to the config file. */
	public static void applyKey(InputUtil.Key key) {
		toggleKey.setBoundKey(key);
		KeyBinding.updateKeysByCode();
		LayConfig.setKeyId(key.getTranslationKey());
		LayConfig.save();
	}

	/** Put the lay key back to L. */
	public static void resetKey() {
		applyKey(InputUtil.fromTranslationKey(LayConfig.DEFAULT_KEY));
	}
}
