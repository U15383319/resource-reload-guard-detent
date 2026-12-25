package dev.liquidcatmofu.resourcereloadguard.mixin.accessor;

import java.util.List;
import net.minecraft.client.gui.GuiScreen;
import net.minecraft.client.gui.GuiScreenResourcePacks;
import net.minecraft.client.resources.ResourcePackListEntry;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.gen.Accessor;

@Mixin(GuiScreenResourcePacks.class)
public interface GuiScreenResourcePacksAccessor {
    @Accessor("parentScreen") GuiScreen resourceReloadGuard$getParentScreen();
    @Accessor("selectedResourcePacks") List<ResourcePackListEntry> resourceReloadGuard$getSelectedResourcePacks();
}
