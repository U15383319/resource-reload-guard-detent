package dev.liquidcatmofu.resourcereloadguard.client;

import dev.liquidcatmofu.resourcereloadguard.ResourceReloadGuard;
import dev.liquidcatmofu.resourcereloadguard.policy.ReloadDecision;
import dev.liquidcatmofu.resourcereloadguard.policy.ReloadPolicy;
import dev.liquidcatmofu.resourcereloadguard.policy.ReloadReason;
import dev.liquidcatmofu.resourcereloadguard.screen.ReloadGuardScreen;
import dev.liquidcatmofu.resourcereloadguard.state.ReloadGuardState;
import java.lang.ref.WeakReference;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;
import net.minecraft.client.Minecraft;
import net.minecraft.client.Options;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.client.gui.screens.VideoSettingsScreen;
import net.minecraft.network.chat.TranslatableComponent;

public final class MipmapReloadGuard {
    private static WeakReference<Screen> trackedVideoScreen = new WeakReference<>(null);
    private static int trackedOldMipmaps;
    private static boolean hasTrackedOldMipmaps;

    private MipmapReloadGuard() {}

    public static void resetTracking() {
        trackedVideoScreen = new WeakReference<>(null);
        hasTrackedOldMipmaps = false;
    }

    public static boolean intercept(Minecraft minecraft, Screen current, Screen target) {
        Options options = minecraft.options;
        if (options == null) return false;

        if (target instanceof ReloadGuardScreen) {
            return false;
        }

        // Track mipmapLevels on entry to a new VideoSettingsScreen instance instead of
        // accessing private VideoSettingsScreen.oldMipmaps via Mixin, which avoids
        // crashing when mods like OptiFine replace VideoSettingsScreen bytecode.
        if (target instanceof VideoSettingsScreen) {
            if (trackedVideoScreen.get() != target) {
                trackedVideoScreen = new WeakReference<>(target);
                trackedOldMipmaps = options.mipmapLevels;
                hasTrackedOldMipmaps = true;
            }
            return false;
        }

        if (!(current instanceof VideoSettingsScreen)) return false;
        if (!hasTrackedOldMipmaps || trackedVideoScreen.get() != current) return false;

        int oldLevel = trackedOldMipmaps;
        int selectedLevel = options.mipmapLevels;
        if (oldLevel == selectedLevel) {
            resetTracking();
            return false;
        }

        ReloadGuardState state = ReloadGuardState.INSTANCE;
        if (ReloadGuardClient.isBusy()) {
            options.mipmapLevels = oldLevel;
            ReloadGuardClient.toast("resource_reload_guard.message.reload_in_progress");
            return true;
        }

        ReloadDecision decision = ReloadPolicy.decide(ResourceReloadGuard.config().mipmapPolicy,
            ResourceReloadGuard.config().allowDeferredMipmapApply);
        if (decision == ReloadDecision.ALLOW) {
            resetTracking();
            options.mipmapLevels = oldLevel;
            minecraft.setScreen(target);
            applyNow(minecraft, options, selectedLevel, null);
            return true;
        }
        if (decision == ReloadDecision.BLOCK) {
            resetTracking();
            options.mipmapLevels = oldLevel;
            options.save();
            ReloadGuardClient.toast("resource_reload_guard.message.blocked");
            minecraft.setScreen(target);
            return true;
        }
        if (decision == ReloadDecision.DEFER) {
            resetTracking();
            options.mipmapLevels = oldLevel;
            minecraft.setScreen(target);
            defer(minecraft, options, selectedLevel, null);
            return true;
        }
        if (!state.tryOpenConfirmation(ReloadReason.MIPMAP_CHANGE)) return true;

        // Opening another screen invokes VideoSettingsScreen.removed(). Restore first so vanilla sees no change.
        options.mipmapLevels = oldLevel;
        List<ReloadGuardScreen.Action> actions = new ArrayList<>();
        actions.add(new ReloadGuardScreen.Action(new TranslatableComponent("resource_reload_guard.button.video_back"),
            () -> backToEditing(minecraft, state, options, selectedLevel, current), false));
        actions.add(new ReloadGuardScreen.Action(new TranslatableComponent("resource_reload_guard.button.discard_mipmap"),
            () -> discard(minecraft, state, options, oldLevel, target), false));
        if (ResourceReloadGuard.config().allowDeferredMipmapApply) {
            actions.add(new ReloadGuardScreen.Action(new TranslatableComponent("resource_reload_guard.button.apply_next_launch"),
                () -> { resetTracking(); state.closeConfirmation(); defer(minecraft, options, selectedLevel, target); }, false));
        }
        actions.add(new ReloadGuardScreen.Action(new TranslatableComponent("resource_reload_guard.button.apply_now"),
            () -> { resetTracking(); state.closeConfirmation(); applyNow(minecraft, options, selectedLevel, target); }, true));

        minecraft.setScreen(new ReloadGuardScreen(
            new TranslatableComponent("resource_reload_guard.screen.mipmap.title"), current,
            Arrays.asList(
                new TranslatableComponent("resource_reload_guard.screen.mipmap.summary", oldLevel, selectedLevel),
                new TranslatableComponent("resource_reload_guard.screen.mipmap.message")
            ), actions, ResourceReloadGuard.config().dangerousButtonDelayTicks,
            () -> { options.mipmapLevels = selectedLevel; state.closeConfirmation(); }
        ));
        return true;
    }

    private static void backToEditing(Minecraft minecraft, ReloadGuardState state, Options options,
                                      int selectedLevel, Screen video) {
        options.mipmapLevels = selectedLevel;
        state.closeConfirmation();
        minecraft.setScreen(video);
    }

    private static void discard(Minecraft minecraft, ReloadGuardState state, Options options,
                                int oldLevel, Screen target) {
        resetTracking();
        options.mipmapLevels = oldLevel;
        options.save();
        state.closeConfirmation();
        if (target != null) minecraft.setScreen(target);
    }

    private static void defer(Minecraft minecraft, Options options, int selectedLevel, Screen target) {
        options.mipmapLevels = selectedLevel;
        options.save();
        if (target != null) minecraft.setScreen(target);
        ReloadGuardClient.toast("resource_reload_guard.message.deferred");
    }

    private static void applyNow(Minecraft minecraft, Options options, int selectedLevel, Screen target) {
        options.mipmapLevels = selectedLevel;
        options.save();
        minecraft.updateMaxMipLevel(selectedLevel);
        ReloadGuardState state = ReloadGuardState.INSTANCE;
        state.setGuardReloadInProgress(true);
        minecraft.delayTextureReload().whenComplete((ignored, error) ->
            minecraft.execute(() -> state.setGuardReloadInProgress(false)));
        if (target != null) minecraft.setScreen(target);
    }
}
