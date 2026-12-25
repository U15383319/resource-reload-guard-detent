package dev.liquidcatmofu.resourcereloadguard.mixin;

import dev.liquidcatmofu.resourcereloadguard.ResourceReloadGuard;
import dev.liquidcatmofu.resourcereloadguard.client.GuiLanguageDuck;
import dev.liquidcatmofu.resourcereloadguard.client.GuiLanguageListDuck;
import dev.liquidcatmofu.resourcereloadguard.client.ReloadGuardClient;
import dev.liquidcatmofu.resourcereloadguard.policy.ReloadDecision;
import dev.liquidcatmofu.resourcereloadguard.policy.ReloadPolicy;
import dev.liquidcatmofu.resourcereloadguard.policy.ReloadReason;
import dev.liquidcatmofu.resourcereloadguard.screen.ReloadGuardScreen;
import dev.liquidcatmofu.resourcereloadguard.state.ReloadGuardState;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiButton;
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

@Mixin(GuiLanguage.class)
abstract class GuiLanguageMixin implements GuiLanguageDuck {
    @Shadow protected GuiScreen parentScreen;
    @Shadow @Final private GameSettings game_settings_3;
    @Shadow @Final private LanguageManager languageManager;

    @Unique private String resourceReloadGuard$pendingCode;
    @Unique private GuiLanguageListDuck resourceReloadGuard$listDuck;

    @Override
    public String resourceReloadGuard$getPendingLanguageCode() {
        return this.resourceReloadGuard$pendingCode;
    }

    @Override
    public void resourceReloadGuard$setPendingLanguageCode(String code) {
        this.resourceReloadGuard$pendingCode = code;
    }

    @Override
    public void resourceReloadGuard$attachList(GuiLanguageListDuck listDuck) {
        this.resourceReloadGuard$listDuck = listDuck;
    }

    @Inject(method = "actionPerformed", at = @At("HEAD"), cancellable = true)
    private void resourceReloadGuard$guardDone(GuiButton button, CallbackInfo ci) {
        if (button == null || !button.enabled || button.id != 6) return;
        ReloadGuardState state = ReloadGuardState.INSTANCE;
        if (state.bypass()) return;

        Language currentLang = this.languageManager.getCurrentLanguage();
        String currentCode = currentLang != null ? currentLang.getLanguageCode() : this.game_settings_3.language;
        String selectedCode = this.resourceReloadGuard$pendingCode;
        if (selectedCode == null || selectedCode.equals(currentCode)) {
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
            resourceReloadGuard$applyNow(selectedCode);
            ci.cancel();
            return;
        }
        if (decision == ReloadDecision.BLOCK) {
            ReloadGuardClient.toast("resource_reload_guard.message.blocked");
            ci.cancel();
            return;
        }
        if (decision == ReloadDecision.DEFER) {
            resourceReloadGuard$defer(selectedCode);
            ci.cancel();
            return;
        }
        if (!state.tryOpenConfirmation(ReloadReason.LANGUAGE_CHANGE)) {
            ci.cancel();
            return;
        }

        Language selectedLang = this.resourceReloadGuard$listDuck != null
            ? this.resourceReloadGuard$listDuck.resourceReloadGuard$getLanguage(selectedCode)
            : null;
        String oldName = currentLang != null ? currentLang.toString() : currentCode;
        String newName = selectedLang != null ? selectedLang.toString() : selectedCode;
        GuiScreen editing = (GuiScreen) (Object) this;

        List<ReloadGuardScreen.Action> actions = new ArrayList<>();
        actions.add(new ReloadGuardScreen.Action(
            I18n.format("resource_reload_guard.button.language_back"),
            () -> ReloadGuardClient.closeTo(editing), false));
        if (ResourceReloadGuard.config().allowDeferredLanguageApply) {
            actions.add(new ReloadGuardScreen.Action(
                I18n.format("resource_reload_guard.button.apply_next_launch"),
                () -> { state.closeConfirmation(); resourceReloadGuard$defer(selectedCode); }, false));
        }
        actions.add(new ReloadGuardScreen.Action(
            I18n.format("resource_reload_guard.button.apply_now"),
            () -> { state.closeConfirmation(); resourceReloadGuard$applyNow(selectedCode); }, true));

        Minecraft.getMinecraft().displayGuiScreen(new ReloadGuardScreen(
            I18n.format("resource_reload_guard.screen.language.title"), editing,
            Arrays.asList(
                I18n.format("resource_reload_guard.screen.language.summary", oldName, newName),
                I18n.format("resource_reload_guard.screen.language.message")
            ),
            actions, ResourceReloadGuard.config().dangerousButtonDelayTicks, state::closeConfirmation));
        ci.cancel();
    }

    @Unique
    private void resourceReloadGuard$defer(String code) {
        this.game_settings_3.language = code;
        this.game_settings_3.saveOptions();
        this.resourceReloadGuard$pendingCode = null;
        ReloadGuardState.INSTANCE.closeConfirmation();
        Minecraft.getMinecraft().displayGuiScreen(this.parentScreen);
        ReloadGuardClient.toast("resource_reload_guard.message.deferred");
    }

    @Unique
    private void resourceReloadGuard$applyNow(String code) {
        if (this.resourceReloadGuard$listDuck != null) {
            ReloadGuardState.INSTANCE.withBypass(() -> this.resourceReloadGuard$listDuck.resourceReloadGuard$applyLanguageCode(code));
        }
        this.resourceReloadGuard$pendingCode = null;
        Minecraft.getMinecraft().displayGuiScreen(this.parentScreen);
    }
}
