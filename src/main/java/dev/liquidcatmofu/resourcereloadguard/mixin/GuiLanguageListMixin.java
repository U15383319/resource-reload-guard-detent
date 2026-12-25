package dev.liquidcatmofu.resourcereloadguard.mixin;

import dev.liquidcatmofu.resourcereloadguard.ResourceReloadGuard;
import dev.liquidcatmofu.resourcereloadguard.client.ReloadGuardClient;
import dev.liquidcatmofu.resourcereloadguard.mixin.accessor.GuiLanguageAccessor;
import dev.liquidcatmofu.resourcereloadguard.policy.ReloadDecision;
import dev.liquidcatmofu.resourcereloadguard.policy.ReloadPolicy;
import dev.liquidcatmofu.resourcereloadguard.policy.ReloadReason;
import dev.liquidcatmofu.resourcereloadguard.screen.ReloadGuardScreen;
import dev.liquidcatmofu.resourcereloadguard.state.ReloadGuardState;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;
import java.util.Map;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiLanguage;
import net.minecraft.client.gui.GuiScreen;
import net.minecraft.client.resources.I18n;
import net.minecraft.client.resources.Language;
import net.minecraft.client.resources.LanguageManager;
import net.minecraft.client.settings.GameSettings;
import org.spongepowered.asm.mixin.Final;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin(targets = "net.minecraft.client.gui.GuiLanguage$List")
abstract class GuiLanguageListMixin {
    @Shadow @Final private List<String> langCodeList;
    @Shadow @Final private Map<String, Language> languageMap;
    @Shadow protected abstract void elementClicked(int slotIndex, boolean isDoubleClick, int mouseX, int mouseY);

    @Inject(method = "elementClicked", at = @At("HEAD"), cancellable = true)
    private void resourceReloadGuard$guardLanguageClick(int slotIndex, boolean isDoubleClick, int mouseX, int mouseY, CallbackInfo ci) {
        ReloadGuardState state = ReloadGuardState.INSTANCE;
        if (state.bypass()) return;

        Minecraft minecraft = Minecraft.getMinecraft();
        if (!(minecraft.currentScreen instanceof GuiLanguage)) return;
        if (slotIndex < 0 || slotIndex >= this.langCodeList.size()) return;

        GuiLanguage languageScreen = (GuiLanguage) minecraft.currentScreen;
        GuiLanguageAccessor accessor = (GuiLanguageAccessor) (Object) languageScreen;
        LanguageManager manager = accessor.resourceReloadGuard$getLanguageManager();
        GameSettings settings = accessor.resourceReloadGuard$getGameSettings();
        GuiScreen parent = accessor.resourceReloadGuard$getParentScreen();

        String selectedCode = this.langCodeList.get(slotIndex);
        Language selectedLang = this.languageMap.get(selectedCode);
        Language currentLang = manager.getCurrentLanguage();
        String currentCode = currentLang != null ? currentLang.getLanguageCode() : settings.language;
        if (selectedCode.equals(currentCode)) {
            ci.cancel();
            return;
        }

        if (ReloadGuardClient.isBusy()) {
            ReloadGuardClient.toast("resource_reload_guard.message.reload_in_progress");
            ci.cancel();
            return;
        }

        ReloadDecision decision = ReloadPolicy.decide(ResourceReloadGuard.config().languagePolicy,
            ResourceReloadGuard.config().allowDeferredLanguageApply);
        if (decision == ReloadDecision.ALLOW) {
            state.withBypass(() -> this.elementClicked(slotIndex, isDoubleClick, mouseX, mouseY));
            ci.cancel();
            return;
        }
        if (decision == ReloadDecision.BLOCK) {
            ReloadGuardClient.toast("resource_reload_guard.message.blocked");
            ci.cancel();
            return;
        }
        if (decision == ReloadDecision.DEFER) {
            resourceReloadGuard$defer(settings, selectedCode, parent);
            ci.cancel();
            return;
        }
        if (!state.tryOpenConfirmation(ReloadReason.LANGUAGE_CHANGE)) {
            ci.cancel();
            return;
        }

        String oldName = currentLang != null ? currentLang.toString() : currentCode;
        String newName = selectedLang != null ? selectedLang.toString() : selectedCode;
        List<ReloadGuardScreen.Action> actions = new ArrayList<>();
        actions.add(new ReloadGuardScreen.Action(
            I18n.format("resource_reload_guard.button.language_back"),
            () -> ReloadGuardClient.closeTo(languageScreen), false));
        if (ResourceReloadGuard.config().allowDeferredLanguageApply) {
            actions.add(new ReloadGuardScreen.Action(
                I18n.format("resource_reload_guard.button.apply_next_launch"),
                () -> { state.closeConfirmation(); resourceReloadGuard$defer(settings, selectedCode, parent); }, false));
        }
        actions.add(new ReloadGuardScreen.Action(
            I18n.format("resource_reload_guard.button.apply_now"),
            () -> {
                state.closeConfirmation();
                minecraft.displayGuiScreen(languageScreen);
                state.withBypass(() -> this.elementClicked(slotIndex, isDoubleClick, mouseX, mouseY));
            }, true));

        minecraft.displayGuiScreen(new ReloadGuardScreen(
            I18n.format("resource_reload_guard.screen.language.title"), languageScreen,
            Arrays.asList(
                I18n.format("resource_reload_guard.screen.language.summary", oldName, newName),
                I18n.format("resource_reload_guard.screen.language.message")
            ),
            actions, ResourceReloadGuard.config().dangerousButtonDelayTicks, state::closeConfirmation));
        ci.cancel();
    }

    @Unique
    private void resourceReloadGuard$defer(GameSettings settings, String code, GuiScreen parent) {
        settings.language = code;
        settings.saveOptions();
        ReloadGuardState.INSTANCE.closeConfirmation();
        Minecraft.getMinecraft().displayGuiScreen(parent);
        ReloadGuardClient.toast("resource_reload_guard.message.deferred");
    }
}
