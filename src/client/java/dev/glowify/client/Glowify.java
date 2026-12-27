package dev.glowify.client;

import net.fabricmc.api.ClientModInitializer;
import net.fabricmc.fabric.api.client.networking.v1.ClientPlayConnectionEvents;

public final class Glowify implements ClientModInitializer {
    @Override
    public void onInitializeClient() {
        EntityGlow.register();
        GhostItems.register();
        Rerun.register();
        NoColor.register();
        org.slf4j.LoggerFactory.getLogger("Glowify").info("Glowify client initialized");
        ClientPlayConnectionEvents.DISCONNECT.register((handler, client) -> EntityGlow.reset());
    }
}
