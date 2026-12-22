package dev.glowify.client;

import net.fabricmc.api.ClientModInitializer;
import net.fabricmc.fabric.api.client.networking.v1.ClientPlayConnectionEvents;

public final class Glowify implements ClientModInitializer {
    @Override
    public void onInitializeClient() {
        EntityGlow.register();
        ClientPlayConnectionEvents.DISCONNECT.register((handler, client) -> EntityGlow.reset());
    }
}
