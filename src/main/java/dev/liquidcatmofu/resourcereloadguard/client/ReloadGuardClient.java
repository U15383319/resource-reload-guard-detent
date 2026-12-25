package dev.liquidcatmofu.resourcereloadguard.client;

import dev.liquidcatmofu.resourcereloadguard.ResourceReloadGuard;
import dev.liquidcatmofu.resourcereloadguard.policy.ReloadDecision;
import dev.liquidcatmofu.resourcereloadguard.policy.ReloadPolicy;
import dev.liquidcatmofu.resourcereloadguard.policy.ReloadReason;
import dev.liquidcatmofu.resourcereloadguard.screen.ReloadGuardScreen;
import dev.liquidcatmofu.resourcereloadguard.state.ReloadGuardState;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiScreen;
import net.minecraft.client.gui.toasts.SystemToast;
import net.minecraft.client.resources.I18n;
import net.minecraft.util.text.TextComponentTranslation;

public final class ReloadGuardClient {
    private ReloadGuardClient() {}

    public static void requestDebugReload() {
        Minecraft minecraft = Minecraft.getMinecraft();
        ReloadGuardState state = ReloadGuardState.INSTANCE;
        if (isBusy()) { toast("resource_reload_guard.message.reload_in_progress"); return; }
        ReloadDecision decision = ReloadPolicy.decide(ResourceReloadGuard.config().debugKeyPolicy, false);
        if (decision == ReloadDecision.ALLOW) { startGuardReload(minecraft); return; }
        if (decision == ReloadDecision.BLOCK || decision == ReloadDecision.DEFER) {
            toast("resource_reload_guard.message.blocked"); return;
        }
        GuiScreen parent = minecraft.currentScreen;
        if (!state.tryOpenConfirmation(ReloadReason.DEBUG_KEY)) return;
        List<String> lines = new ArrayList<>();
        lines.add(I18n.format("resource_reload_guard.screen.debug.message.1"));
        lines.add(I18n.format("resource_reload_guard.screen.debug.message.2"));
        lines.add(I18n.format("resource_reload_guard.screen.debug.message.3"));
        int mods = ResourceReloadGuard.loadedModCount();
        if (ResourceReloadGuard.config().showLoadedModCount && mods >= 0) {
            lines.add(I18n.format("resource_reload_guard.screen.loaded_mods", mods));
        }
        if (mods >= ResourceReloadGuard.config().largeEnvironmentWarningThreshold) {
            lines.add(I18n.format("resource_reload_guard.warning.large_environment"));
        }
        ReloadGuardScreen screen = new ReloadGuardScreen(
            I18n.format("resource_reload_guard.screen.debug.title"), parent, lines,
            Arrays.asList(
                new ReloadGuardScreen.Action(I18n.format("resource_reload_guard.button.cancel"), () -> closeTo(parent), false),
                new ReloadGuardScreen.Action(I18n.format("resource_reload_guard.button.reload"), () -> {
                    closeTo(parent);
                    startGuardReload(minecraft);
                }, true)
            ), ResourceReloadGuard.config().dangerousButtonDelayTicks, state::closeConfirmation);
        minecraft.displayGuiScreen(screen);
    }

    public static boolean isBusy() {
        ReloadGuardState state = ReloadGuardState.INSTANCE;
        return ResourceReloadGuard.config().blockUserRequestsWhileReloading
            && (state.globalReloadInProgress() || state.guardReloadInProgress());
    }

    public static void startGuardReload(Minecraft minecraft) {
        ReloadGuardState state = ReloadGuardState.INSTANCE;
        state.setGuardReloadInProgress(true);
        try {
            minecraft.refreshResources();
        } finally {
            state.setGuardReloadInProgress(false);
        }
    }

    public static void closeTo(GuiScreen screen) {
        ReloadGuardState.INSTANCE.closeConfirmation();
        Minecraft.getMinecraft().displayGuiScreen(screen);
    }

    public static void toast(String key) {
        Minecraft minecraft = Minecraft.getMinecraft();
        SystemToast.addOrUpdate(minecraft.getToastGui(), SystemToast.Type.TUTORIAL_HINT,
            new TextComponentTranslation("resource_reload_guard.toast.title"),
            new TextComponentTranslation(key));
    }
}
