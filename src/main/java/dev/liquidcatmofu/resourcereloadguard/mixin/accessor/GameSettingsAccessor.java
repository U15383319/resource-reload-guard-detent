package dev.liquidcatmofu.resourcereloadguard.mixin.accessor;

import net.minecraft.client.settings.GameSettings;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.gen.Accessor;

@Mixin(GameSettings.class)
public interface GameSettingsAccessor {
    @Accessor(value = "needsBlockModelRefresh", remap = false) boolean resourceReloadGuard$getNeedsBlockModelRefresh();
    @Accessor(value = "needsBlockModelRefresh", remap = false) void resourceReloadGuard$setNeedsBlockModelRefresh(boolean value);
}
