package dev.technomato.redclient;

import net.minecraft.client.MinecraftClient;

import java.util.LinkedHashMap;
import java.util.Map;

final class ClientModules {
    static final String TP_KILLAURA = "TP KillAura";
    static final String CRYSTAL_AURA = "Crystal Aura";
    static final String AUTO_TOTEM = "Auto Totem";
    static final String KILL_AURA = "Kill Aura";
    static final String FLY = "Fly";
    static final String SPEED = "Speed";
    static final String NO_FALL = "No Fall";
    static final String SCAFFOLD = "Scaffold";
    static final String MULTI_AURA = "Multi Aura";
    static final String FAST_HIT = "Fast Hit";
    static final String REACH = "Reach";
    static final String BOW_AIMBOT = "Bow Aimbot";

    private static final Map<String, ClientModule> MODULES = new LinkedHashMap<>();

    static {
        MODULES.put(TP_KILLAURA, new TpKillAuraModule());
        MODULES.put(CRYSTAL_AURA, new CrystalAuraModule());
        MODULES.put(AUTO_TOTEM, new AutoTotemModule());
        MODULES.put(KILL_AURA, new KillAuraModule());
        MODULES.put(FLY, new FlyModule());
        MODULES.put(SPEED, new SpeedModule());
        MODULES.put(NO_FALL, new NoFallModule());
        MODULES.put(SCAFFOLD, new ScaffoldModule());
        MODULES.put(MULTI_AURA, new MultiAuraModule());
        MODULES.put(FAST_HIT, new FastHitModule());
        MODULES.put(REACH, new ReachModule());
        MODULES.put(BOW_AIMBOT, new BowAimbotModule());
    }

    private ClientModules() {
    }

    static boolean hasModule(String name) {
        return MODULES.containsKey(name);
    }

    static boolean isEnabled(String name) {
        ClientModule module = MODULES.get(name);
        return module != null && module.isEnabled();
    }

    static void toggle(String name) {
        ClientModule module = MODULES.get(name);
        if (module != null) module.setEnabled(!module.isEnabled());
    }

    static void tick(MinecraftClient client) {
        InventoryHelper.tick();
        boolean inWorld = client != null
                && client.player != null
                && client.world != null
                && client.interactionManager != null;
        for (ClientModule module : MODULES.values()) {
            if (!inWorld) {
                module.resetState();
            } else if (module.isEnabled()) {
                module.onTick(client);
            } else {
                module.onDisabled(client);
            }
        }
    }
}
