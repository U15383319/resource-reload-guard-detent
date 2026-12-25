package dev.liquidcatmofu.resourcereloadguard.mixin;

import dev.liquidcatmofu.resourcereloadguard.ResourceReloadGuard;
import dev.liquidcatmofu.resourcereloadguard.client.GuardedButtonOnPress;
import dev.liquidcatmofu.resourcereloadguard.client.LanguageEntryDuck;
import dev.liquidcatmofu.resourcereloadguard.client.ReloadGuardClient;
import dev.liquidcatmofu.resourcereloadguard.mixin.accessor.ButtonAccessor;
import dev.liquidcatmofu.resourcereloadguard.mixin.accessor.LanguageSelectScreenAccessor;
import dev.liquidcatmofu.resourcereloadguard.mixin.accessor.OptionsSubScreenAccessor;
import dev.liquidcatmofu.resourcereloadguard.policy.ReloadDecision;
import dev.liquidcatmofu.resourcereloadguard.policy.ReloadPolicy;
import dev.liquidcatmofu.resourcereloadguard.policy.ReloadReason;
import dev.liquidcatmofu.resourcereloadguard.screen.ReloadGuardScreen;
import dev.liquidcatmofu.resourcereloadguard.state.ReloadGuardState;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;
import net.minecraft.client.Minecraft;
import net.minecraft.client.Options;
import net.minecraft.client.gui.components.Button;
import net.minecraft.client.gui.components.ObjectSelectionList;
import net.minecraft.client.gui.screens.LanguageSelectScreen;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.client.resources.language.LanguageInfo;
import net.minecraft.client.resources.language.LanguageManager;
import net.minecraft.network.chat.CommonComponents;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.TextComponent;
import net.minecraft.network.chat.TranslatableComponent;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin(LanguageSelectScreen.class)
abstract class LanguageSelectScreenMixin {
    @Unique private String resourceReloadGuard$pendingCode;

    @SuppressWarnings({"rawtypes", "unchecked"})
    @Inject(method = "init", at = @At("TAIL"))
    private void resourceReloadGuard$setupGuard(CallbackInfo ci) {
        if (resourceReloadGuard$pendingCode != null) {
            ObjectSelectionList list = resourceReloadGuard$list();
            if (list != null) {
                for (Object entry : list.children()) {
                    if (entry instanceof LanguageEntryDuck
                        && resourceReloadGuard$pendingCode.equals(((LanguageEntryDuck) entry).resourceReloadGuard$getCode())) {
                        list.setSelected((ObjectSelectionList.Entry) entry);
                        break;
                    }
                }
            }
        }
        Button doneButton = resourceReloadGuard$findDoneButton();
        if (doneButton != null) {
            ButtonAccessor buttonAccessor = (ButtonAccessor) (Object) doneButton;
            Button.OnPress existing = buttonAccessor.resourceReloadGuard$getOnPress();
            if (existing != null && !(existing instanceof GuardedButtonOnPress)) {
                buttonAccessor.resourceReloadGuard$setOnPress(new GuardedButtonOnPress(existing, this::resourceReloadGuard$guardLanguage));
            }
        }
    }

    @Unique
    private Button resourceReloadGuard$findDoneButton() {
        Button fallback = null;
        for (Object child : ((Screen) (Object) this).children()) {
            if (child instanceof Button) {
                Button candidate = (Button) child;
                if (CommonComponents.GUI_DONE.equals(candidate.getMessage())) {
                    return candidate;
                }
                fallback = candidate;
            }
        }
        return fallback;
    }

    @Unique
    private void resourceReloadGuard$guardLanguage(Button button, Button.OnPress vanillaDone) {
        ReloadGuardState state = ReloadGuardState.INSTANCE;
        if (state.bypass()) {
            vanillaDone.onPress(button);
            return;
        }
        LanguageSelectScreenAccessor accessor = (LanguageSelectScreenAccessor) this;
        ObjectSelectionList<?> list = resourceReloadGuard$list();
        Object selected = list == null ? null : list.getSelected();
        if (!(selected instanceof LanguageEntryDuck)) {
            vanillaDone.onPress(button);
            return;
        }
        String selectedCode = ((LanguageEntryDuck) selected).resourceReloadGuard$getCode();
        LanguageManager manager = accessor.resourceReloadGuard$getLanguageManager();
        OptionsSubScreenAccessor optionsScreen = (OptionsSubScreenAccessor) this;
        Screen parent = optionsScreen.resourceReloadGuard$getLastScreen();
        Options options = optionsScreen.resourceReloadGuard$getOptions();
        LanguageInfo currentInfo = manager.getSelected();
        String currentCode = currentInfo != null ? currentInfo.getCode() : options.languageCode;
        if (selectedCode.equals(currentCode)) {
            Minecraft.getInstance().setScreen(parent);
            return;
        }
        resourceReloadGuard$pendingCode = selectedCode;
        if (ReloadGuardClient.isBusy()) {
            ReloadGuardClient.toast("resource_reload_guard.message.reload_in_progress");
            return;
        }
        ReloadDecision decision = ReloadPolicy.decide(ResourceReloadGuard.config().languagePolicy,
            ResourceReloadGuard.config().allowDeferredLanguageApply);
        if (decision == ReloadDecision.ALLOW) {
            state.withBypass(() -> vanillaDone.onPress(button));
            return;
        }
        if (decision == ReloadDecision.BLOCK) {
            ReloadGuardClient.toast("resource_reload_guard.message.blocked");
            return;
        }
        if (decision == ReloadDecision.DEFER) {
            resourceReloadGuard$defer(options, selectedCode, parent);
            return;
        }
        if (!state.tryOpenConfirmation(ReloadReason.LANGUAGE_CHANGE)) return;
        Component oldName = resourceReloadGuard$languageName(manager, currentCode);
        Component newName = resourceReloadGuard$languageName(manager, selectedCode);
        Screen editing = (Screen) (Object) this;
        List<ReloadGuardScreen.Action> actions = new ArrayList<>();
        actions.add(new ReloadGuardScreen.Action(
            new TranslatableComponent("resource_reload_guard.button.language_back"),
            () -> ReloadGuardClient.closeTo(editing), false));
        if (ResourceReloadGuard.config().allowDeferredLanguageApply) {
            actions.add(new ReloadGuardScreen.Action(
                new TranslatableComponent("resource_reload_guard.button.apply_next_launch"),
                () -> { state.closeConfirmation(); resourceReloadGuard$defer(options, selectedCode, parent); }, false));
        }
        actions.add(new ReloadGuardScreen.Action(
            new TranslatableComponent("resource_reload_guard.button.apply_now"),
            () -> { state.closeConfirmation(); state.withBypass(() -> vanillaDone.onPress(button)); }, true));
        Minecraft.getInstance().setScreen(new ReloadGuardScreen(
            new TranslatableComponent("resource_reload_guard.screen.language.title"), editing,
            Arrays.asList(
                new TranslatableComponent("resource_reload_guard.screen.language.summary", oldName, newName),
                new TranslatableComponent("resource_reload_guard.screen.language.message")
            ),
            actions, ResourceReloadGuard.config().dangerousButtonDelayTicks, state::closeConfirmation));
    }

    @Unique private void resourceReloadGuard$defer(Options options, String code, Screen parent) {
        options.languageCode = code;
        options.save();
        ReloadGuardState.INSTANCE.closeConfirmation();
        Minecraft.getInstance().setScreen(parent);
        ReloadGuardClient.toast("resource_reload_guard.message.deferred");
    }

    @Unique private Component resourceReloadGuard$languageName(LanguageManager manager, String code) {
        LanguageInfo info = manager.getLanguage(code);
        return info == null ? new TextComponent(code) : new TextComponent(info.toString());
    }

    @Unique private ObjectSelectionList<?> resourceReloadGuard$list() {
        for (Object child : ((Screen) (Object) this).children()) {
            if (child instanceof ObjectSelectionList<?>) return (ObjectSelectionList<?>) child;
        }
        return null;
    }
}
