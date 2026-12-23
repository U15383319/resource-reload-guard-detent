package dev.liquidcatmofu.resourcereloadguard.mixin.accessor;

import net.minecraft.client.gui.screens.LanguageSelectScreen;
import net.minecraft.client.resources.language.LanguageManager;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.gen.Accessor;

@Mixin(LanguageSelectScreen.class)
public interface LanguageSelectScreenAccessor {
    @Accessor("languageManager") LanguageManager resourceReloadGuard$getLanguageManager();
}
