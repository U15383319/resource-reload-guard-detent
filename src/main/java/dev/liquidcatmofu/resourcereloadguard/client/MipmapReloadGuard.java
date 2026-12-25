package dev.liquidcatmofu.resourcereloadguard.client;

import dev.liquidcatmofu.resourcereloadguard.ResourceReloadGuard;
import dev.liquidcatmofu.resourcereloadguard.mixin.accessor.GameSettingsAccessor;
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
import net.minecraft.client.gui.GuiScreen;
import net.minecraft.client.gui.GuiVideoSettings;
import net.minecraft.client.renderer.texture.TextureMap;
import net.minecraft.client.resources.I18n;
import net.minecraft.client.settings.GameSettings;
import net.minecraftforge.client.resource.VanillaResourceType;
import net.minecraftforge.fml.client.FMLClientHandler;

public final class MipmapReloadGuard {
    private static WeakReference<GuiScreen> trackedVideoScreen = new WeakReference<>(null);
    private static int trackedOldMipmaps;
    private static boolean hasTrackedOldMipmaps;

    private MipmapReloadGuard() {}

    public static void resetTracking() {
        trackedVideoScreen = new WeakReference<>(null);
        hasTrackedOldMipmaps = false;
    }

    public static boolean intercept(Minecraft minecraft, GuiScreen current, GuiScreen target) {
        GameSettings settings = minecraft.gameSettings;
        if (settings == null) return false;

        if (target instanceof ReloadGuardScreen) {
            return false;
        }

        // Track mipmapLevels on entry to a new GuiVideoSettings instance instead of
        // mixing into GuiVideoSettings directly, avoiding crashes alongside OptiFine 1.12.2.
        if (target instanceof GuiVideoSettings) {
            if (trackedVideoScreen.get() != target) {
                trackedVideoScreen = new WeakReference<>(target);
                trackedOldMipmaps = settings.mipmapLevels;
                hasTrackedOldMipmaps = true;
            }
            return false;
        }

        if (!(current instanceof GuiVideoSettings)) return false;
        if (!hasTrackedOldMipmaps || trackedVideoScreen.get() != current) return false;

        int oldLevel = trackedOldMipmaps;
        int selectedLevel = settings.mipmapLevels;
        if (oldLevel == selectedLevel) {
            ((GameSettingsAccessor) (Object) settings).resourceReloadGuard$setNeedsBlockModelRefresh(false);
            resetTracking();
            return false;
        }

        ReloadGuardState state = ReloadGuardState.INSTANCE;
        if (ReloadGuardClient.isBusy()) {
            restoreMipmapLevel(minecraft, settings, oldLevel);
            ReloadGuardClient.toast("resource_reload_guard.message.reload_in_progress");
            return true;
        }

        ReloadDecision decision = ReloadPolicy.decide(ResourceReloadGuard.config().mipmapPolicy,
            ResourceReloadGuard.config().allowDeferredMipmapApply);
        if (decision == ReloadDecision.ALLOW) {
            resetTracking();
            ((GameSettingsAccessor) (Object) settings).resourceReloadGuard$setNeedsBlockModelRefresh(false);
            minecraft.displayGuiScreen(target);
            applyNow(minecraft, settings, selectedLevel, null);
            return true;
        }
        if (decision == ReloadDecision.BLOCK) {
            resetTracking();
            restoreMipmapLevel(minecraft, settings, oldLevel);
            settings.saveOptions();
            ReloadGuardClient.toast("resource_reload_guard.message.blocked");
            minecraft.displayGuiScreen(target);
            return true;
        }
        if (decision == ReloadDecision.DEFER) {
            resetTracking();
            ((GameSettingsAccessor) (Object) settings).resourceReloadGuard$setNeedsBlockModelRefresh(false);
            minecraft.displayGuiScreen(target);
            defer(minecraft, settings, oldLevel, selectedLevel, null);
            return true;
        }
        if (!state.tryOpenConfirmation(ReloadReason.MIPMAP_CHANGE)) return true;

        // Opening another screen invokes GuiVideoSettings.onGuiClosed() -> GameSettings.onGuiClosed().
        // Clear needsBlockModelRefresh first so Forge does not trigger an automatic model reload.
        ((GameSettingsAccessor) (Object) settings).resourceReloadGuard$setNeedsBlockModelRefresh(false);
        List<ReloadGuardScreen.Action> actions = new ArrayList<>();
        actions.add(new ReloadGuardScreen.Action(I18n.format("resource_reload_guard.button.video_back"),
            () -> backToEditing(minecraft, state, settings, selectedLevel, current), false));
        actions.add(new ReloadGuardScreen.Action(I18n.format("resource_reload_guard.button.discard_mipmap"),
            () -> discard(minecraft, state, settings, oldLevel, target), false));
        if (ResourceReloadGuard.config().allowDeferredMipmapApply) {
            actions.add(new ReloadGuardScreen.Action(I18n.format("resource_reload_guard.button.apply_next_launch"),
                () -> { resetTracking(); state.closeConfirmation(); defer(minecraft, settings, oldLevel, selectedLevel, target); }, false));
        }
        actions.add(new ReloadGuardScreen.Action(I18n.format("resource_reload_guard.button.apply_now"),
            () -> { resetTracking(); state.closeConfirmation(); applyNow(minecraft, settings, selectedLevel, target); }, true));

        minecraft.displayGuiScreen(new ReloadGuardScreen(
            I18n.format("resource_reload_guard.screen.mipmap.title"), current,
            Arrays.asList(
                I18n.format("resource_reload_guard.screen.mipmap.summary", oldLevel, selectedLevel),
                I18n.format("resource_reload_guard.screen.mipmap.message")
            ), actions, ResourceReloadGuard.config().dangerousButtonDelayTicks,
            () -> { settings.mipmapLevels = selectedLevel; state.closeConfirmation(); }
        ));
        return true;
    }

    private static void restoreMipmapLevel(Minecraft minecraft, GameSettings settings, int level) {
        ((GameSettingsAccessor) (Object) settings).resourceReloadGuard$setNeedsBlockModelRefresh(false);
        settings.mipmapLevels = level;
        updateTextureMapMipmap(minecraft, level);
    }

    private static void updateTextureMapMipmap(Minecraft minecraft, int level) {
        if (minecraft.getTextureMapBlocks() != null && minecraft.getTextureManager() != null) {
            minecraft.getTextureMapBlocks().setMipmapLevels(level);
            minecraft.getTextureManager().bindTexture(TextureMap.LOCATION_BLOCKS_TEXTURE);
            minecraft.getTextureMapBlocks().setBlurMipmapDirect(false, level > 0);
        }
    }

    private static void backToEditing(Minecraft minecraft, ReloadGuardState state, GameSettings settings,
                                      int selectedLevel, GuiScreen video) {
        settings.mipmapLevels = selectedLevel;
        state.closeConfirmation();
        minecraft.displayGuiScreen(video);
    }

    private static void discard(Minecraft minecraft, ReloadGuardState state, GameSettings settings,
                                int oldLevel, GuiScreen target) {
        resetTracking();
        restoreMipmapLevel(minecraft, settings, oldLevel);
        settings.saveOptions();
        state.closeConfirmation();
        if (target != null) minecraft.displayGuiScreen(target);
    }

    private static void defer(Minecraft minecraft, GameSettings settings, int oldLevel, int selectedLevel, GuiScreen target) {
        ((GameSettingsAccessor) (Object) settings).resourceReloadGuard$setNeedsBlockModelRefresh(false);
        updateTextureMapMipmap(minecraft, oldLevel);
        settings.mipmapLevels = selectedLevel;
        settings.saveOptions();
        if (target != null) minecraft.displayGuiScreen(target);
        ReloadGuardClient.toast("resource_reload_guard.message.deferred");
    }

    private static void applyNow(Minecraft minecraft, GameSettings settings, int selectedLevel, GuiScreen target) {
        ((GameSettingsAccessor) (Object) settings).resourceReloadGuard$setNeedsBlockModelRefresh(false);
        settings.mipmapLevels = selectedLevel;
        settings.saveOptions();
        updateTextureMapMipmap(minecraft, selectedLevel);
        ReloadGuardState state = ReloadGuardState.INSTANCE;
        state.setGuardReloadInProgress(true);
        try {
            FMLClientHandler.instance().scheduleResourcesRefresh(VanillaResourceType.MODELS);
        } finally {
            minecraft.addScheduledTask(() -> state.setGuardReloadInProgress(false));
        }
        if (target != null) minecraft.displayGuiScreen(target);
    }
}
