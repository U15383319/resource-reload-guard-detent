package dev.liquidcatmofu.resourcereloadguard.mixin.accessor;

import net.minecraft.client.gui.GuiLanguage;
import net.minecraft.client.gui.GuiScreen;
import net.minecraft.client.resources.LanguageManager;
import net.minecraft.client.settings.GameSettings;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.gen.Accessor;

@Mixin(GuiLanguage.class)
public interface GuiLanguageAccessor {
    @Accessor("parentScreen") GuiScreen resourceReloadGuard$getParentScreen();
    @Accessor("game_settings_3") GameSettings resourceReloadGuard$getGameSettings();
    @Accessor("languageManager") LanguageManager resourceReloadGuard$getLanguageManager();
}
