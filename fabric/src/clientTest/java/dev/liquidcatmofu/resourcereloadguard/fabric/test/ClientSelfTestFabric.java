package dev.liquidcatmofu.resourcereloadguard.fabric.test;

import dev.liquidcatmofu.resourcereloadguard.test.ClientSelfTestRunner;
import net.fabricmc.api.ClientModInitializer;
import net.fabricmc.fabric.api.client.event.lifecycle.v1.ClientTickEvents;

public final class ClientSelfTestFabric implements ClientModInitializer {
    @Override
    public void onInitializeClient() {
        ClientTickEvents.END_CLIENT_TICK.register(ClientSelfTestRunner::onClientTick);
    }
}
