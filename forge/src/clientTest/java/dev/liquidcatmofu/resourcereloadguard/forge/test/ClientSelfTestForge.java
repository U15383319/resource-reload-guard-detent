package dev.liquidcatmofu.resourcereloadguard.forge.test;

import dev.liquidcatmofu.resourcereloadguard.ResourceReloadGuard;
import dev.liquidcatmofu.resourcereloadguard.test.ClientSelfTestRunner;
import net.minecraft.client.Minecraft;
import net.minecraftforge.common.MinecraftForge;
import net.minecraftforge.event.TickEvent;
import net.minecraftforge.eventbus.api.EventPriority;
import net.minecraftforge.fml.common.Mod;

@Mod("resource_reload_guard_client_test")
public final class ClientSelfTestForge {
    public ClientSelfTestForge() {
        ResourceReloadGuard.LOGGER.info("[ClientSelfTest] Forge test mod initialized");
        MinecraftForge.EVENT_BUS.addListener(
            EventPriority.NORMAL, false, TickEvent.ClientTickEvent.class, this::onClientTick
        );
    }

    private void onClientTick(TickEvent.ClientTickEvent event) {
        if (event.phase == TickEvent.Phase.END) {
            ClientSelfTestRunner.onClientTick(Minecraft.getInstance());
        }
    }
}
