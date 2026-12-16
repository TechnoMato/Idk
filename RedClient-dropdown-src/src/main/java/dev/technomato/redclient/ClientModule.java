package dev.technomato.redclient;

import net.minecraft.client.MinecraftClient;

abstract class ClientModule {
    private boolean enabled;

    final boolean isEnabled() {
        return enabled;
    }

    final void setEnabled(boolean enabled) {
        this.enabled = enabled;
    }

    abstract void onTick(MinecraftClient client);

    void onDisabled(MinecraftClient client) {
    }

    void resetState() {
    }
}
