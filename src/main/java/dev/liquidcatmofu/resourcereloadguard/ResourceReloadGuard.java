package dev.liquidcatmofu.resourcereloadguard;

import dev.liquidcatmofu.resourcereloadguard.config.ReloadGuardConfig;
import java.nio.file.Path;
import net.minecraftforge.fml.common.Loader;
import net.minecraftforge.fml.common.Mod;
import net.minecraftforge.fml.common.event.FMLPostInitializationEvent;
import net.minecraftforge.fml.common.event.FMLPreInitializationEvent;
import org.apache.logging.log4j.LogManager;
import org.apache.logging.log4j.Logger;

@Mod(
    modid = ResourceReloadGuard.MOD_ID,
    name = ResourceReloadGuard.MOD_NAME,
    version = ResourceReloadGuard.MOD_VERSION,
    clientSideOnly = true,
    acceptableRemoteVersions = "*",
    dependencies = "required-after:mixinbooter@[10.0,)"
)
public final class ResourceReloadGuard {
    public static final String MOD_ID = "resource_reload_guard";
    public static final String MOD_NAME = "Resource Reload Guard: Detent";
    public static final String MOD_VERSION = "0.1.0";
    public static final Logger LOGGER = LogManager.getLogger(MOD_ID);
    private static ReloadGuardConfig config = ReloadGuardConfig.defaults();
    private static int loadedModCount = -1;

    @Mod.EventHandler
    public void onPreInit(FMLPreInitializationEvent event) {
        Path configDir = event.getModConfigurationDirectory().toPath();
        int count;
        try {
            count = Loader.instance().getModList().size();
        } catch (RuntimeException exception) {
            count = -1;
        }
        initialize(configDir, count);
    }

    @Mod.EventHandler
    public void onPostInit(FMLPostInitializationEvent event) {
        try {
            loadedModCount = Loader.instance().getActiveModList().size();
        } catch (RuntimeException ignored) {
        }
    }

    public static void initialize(Path configDirectory, int modCount) {
        config = ReloadGuardConfig.load(configDirectory.resolve(MOD_ID + ".toml"));
        loadedModCount = modCount;
    }

    public static ReloadGuardConfig config() { return config; }
    public static int loadedModCount() { return loadedModCount; }
}
