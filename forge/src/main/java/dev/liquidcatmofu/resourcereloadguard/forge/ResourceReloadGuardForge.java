package dev.liquidcatmofu.resourcereloadguard.forge;

import dev.liquidcatmofu.resourcereloadguard.ResourceReloadGuard;
import net.minecraftforge.fml.IExtensionPoint;
import net.minecraftforge.fml.ModList;
import net.minecraftforge.fml.ModLoadingContext;
import net.minecraftforge.fml.common.Mod;
import net.minecraftforge.fml.loading.FMLPaths;
import net.minecraftforge.network.NetworkConstants;

@Mod(ResourceReloadGuard.MOD_ID)
public final class ResourceReloadGuardForge {
    public ResourceReloadGuardForge() {
        ModLoadingContext.get().registerExtensionPoint(
            IExtensionPoint.DisplayTest.class,
            () -> new IExtensionPoint.DisplayTest(() -> NetworkConstants.IGNORESERVERONLY, (remoteVersion, isFromServer) -> true)
        );
        int count;
        try { count = ModList.get().size(); } catch (RuntimeException exception) { count = -1; }
        ResourceReloadGuard.initialize(FMLPaths.CONFIGDIR.get(), count);
    }
}
