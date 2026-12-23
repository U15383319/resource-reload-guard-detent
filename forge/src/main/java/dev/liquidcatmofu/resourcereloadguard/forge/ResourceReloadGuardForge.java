package dev.liquidcatmofu.resourcereloadguard.forge;

import dev.liquidcatmofu.resourcereloadguard.ResourceReloadGuard;
import net.minecraftforge.fml.ExtensionPoint;
import net.minecraftforge.fml.ModList;
import net.minecraftforge.fml.ModLoadingContext;
import net.minecraftforge.fml.common.Mod;
import net.minecraftforge.fml.loading.FMLPaths;
import net.minecraftforge.fml.network.FMLNetworkConstants;
import org.apache.commons.lang3.tuple.Pair;

@Mod(ResourceReloadGuard.MOD_ID)
public final class ResourceReloadGuardForge {
    public ResourceReloadGuardForge() {
        ModLoadingContext.get().registerExtensionPoint(
            ExtensionPoint.DISPLAYTEST,
            () -> Pair.of(() -> FMLNetworkConstants.IGNORESERVERONLY, (remoteVersion, isFromServer) -> true)
        );
        int count;
        try { count = ModList.get().size(); } catch (RuntimeException exception) { count = -1; }
        ResourceReloadGuard.initialize(FMLPaths.CONFIGDIR.get(), count);
    }
}
