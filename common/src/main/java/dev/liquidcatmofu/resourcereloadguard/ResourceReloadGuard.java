package dev.liquidcatmofu.resourcereloadguard;

import dev.liquidcatmofu.resourcereloadguard.config.ReloadGuardConfig;
import java.nio.file.Path;
import org.apache.logging.log4j.LogManager;
import org.apache.logging.log4j.Logger;

public final class ResourceReloadGuard {
    public static final String MOD_ID = "resource_reload_guard";
    public static final Logger LOGGER = LogManager.getLogger(MOD_ID);
    private static ReloadGuardConfig config = ReloadGuardConfig.defaults();
    private static int loadedModCount = -1;

    private ResourceReloadGuard() {}

    public static void initialize(Path configDirectory, int modCount) {
        config = ReloadGuardConfig.load(configDirectory.resolve(MOD_ID + ".toml"));
        loadedModCount = modCount;
    }

    public static ReloadGuardConfig config() { return config; }
    public static int loadedModCount() { return loadedModCount; }
}
