package dev.technomato.redclient;

import net.fabricmc.api.ClientModInitializer;
import net.fabricmc.fabric.api.client.event.lifecycle.v1.ClientTickEvents;
import net.fabricmc.fabric.api.client.keybinding.v1.KeyBindingHelper;
import net.minecraft.client.option.KeyBinding;
import net.minecraft.client.util.InputUtil;
import net.minecraft.util.Identifier;
import org.lwjgl.glfw.GLFW;

public final class RedClientClient implements ClientModInitializer {
    private KeyBinding openGuiKey;
    private boolean authShown = false;

    @Override
    public void onInitializeClient() {
        KeyBinding.Category category = KeyBinding.Category.create(Identifier.of("redclient", "main"));
        openGuiKey = KeyBindingHelper.registerKeyBinding(new KeyBinding(
                "key.redclient.open_gui",
                InputUtil.Type.KEYSYM,
                GLFW.GLFW_KEY_RIGHT_SHIFT,
                category
        ));

        ClientTickEvents.END_CLIENT_TICK.register(client -> {
            ClientModules.tick(client);

            if (client.player == null || client.world == null) {
                authShown = false;
                return;
            }

            if (!authShown && client.currentScreen == null) {
                String username = client.getSession().getUsername();
                client.setScreen(new RedClientAuthScreen(username));
                authShown = true;
            }

            while (openGuiKey.wasPressed()) {
                String username = client.getSession().getUsername();
                if (username.equals("TechnoMato") || username.equals("RetiredNitwit")) {
                    if (client.currentScreen instanceof RedClientScreen) {
                        client.setScreen(null);
                    } else if (client.currentScreen == null) {
                        client.setScreen(new RedClientScreen());
                    }
                }
            }
        });
    }
}
