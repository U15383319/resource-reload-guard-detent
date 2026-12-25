package dev.liquidcatmofu.resourcereloadguard.mixin;

import dev.liquidcatmofu.resourcereloadguard.ResourceReloadGuard;
import dev.liquidcatmofu.resourcereloadguard.client.ReloadGuardClient;
import dev.liquidcatmofu.resourcereloadguard.mixin.accessor.GuiScreenResourcePacksAccessor;
import dev.liquidcatmofu.resourcereloadguard.policy.PackDiffCalculator;
import dev.liquidcatmofu.resourcereloadguard.policy.PackSelectionDiff;
import dev.liquidcatmofu.resourcereloadguard.policy.PackSelectionSnapshot;
import dev.liquidcatmofu.resourcereloadguard.policy.ReloadDecision;
import dev.liquidcatmofu.resourcereloadguard.policy.ReloadPolicy;
import dev.liquidcatmofu.resourcereloadguard.policy.ReloadReason;
import dev.liquidcatmofu.resourcereloadguard.screen.ReloadGuardScreen;
import dev.liquidcatmofu.resourcereloadguard.state.ReloadGuardState;
import java.io.IOException;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.Collections;
import java.util.List;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiButton;
import net.minecraft.client.gui.GuiScreen;
import net.minecraft.client.gui.GuiScreenResourcePacks;
import net.minecraft.client.resources.I18n;
import net.minecraft.client.resources.ResourcePackListEntry;
import net.minecraft.client.resources.ResourcePackListEntryFound;
import net.minecraft.client.resources.ResourcePackRepository;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin(GuiScreenResourcePacks.class)
abstract class GuiScreenResourcePacksMixin {
    @Shadow private boolean changed;
    @Shadow protected abstract void actionPerformed(GuiButton button) throws IOException;

    @Unique private PackSelectionSnapshot resourceReloadGuard$initial;

    @Inject(method = "initGui", at = @At("TAIL"))
    private void resourceReloadGuard$captureInitial(CallbackInfo ci) {
        if (this.resourceReloadGuard$initial == null) {
            GuiScreen parent = ((GuiScreenResourcePacksAccessor) this).resourceReloadGuard$getParentScreen();
            ReloadGuardState.INSTANCE.setPackParent(parent);
            this.resourceReloadGuard$initial = resourceReloadGuard$snapshot();
        }
    }

    @Inject(method = "actionPerformed", at = @At("HEAD"), cancellable = true)
    private void resourceReloadGuard$guardDone(GuiButton button, CallbackInfo ci) {
        if (button == null || !button.enabled || button.id != 1) return;
        ReloadGuardState state = ReloadGuardState.INSTANCE;
        if (state.bypass()) return;

        GuiScreen parent = ((GuiScreenResourcePacksAccessor) this).resourceReloadGuard$getParentScreen();
        if (this.resourceReloadGuard$initial == null) {
            this.resourceReloadGuard$initial = resourceReloadGuard$snapshot();
        }
        PackSelectionSnapshot current = resourceReloadGuard$snapshot();
        PackSelectionDiff diff = PackDiffCalculator.diff(this.resourceReloadGuard$initial, current);
        if (ResourceReloadGuard.config().skipUnchangedResourcePackApply && diff.isEmpty()) {
            this.changed = false;
            resourceReloadGuard$closeToParent(parent);
            ci.cancel();
            return;
        }
        if (ReloadGuardClient.isBusy()) {
            ReloadGuardClient.toast("resource_reload_guard.message.reload_in_progress");
            ci.cancel();
            return;
        }
        ReloadDecision decision = ReloadPolicy.decide(ResourceReloadGuard.config().resourcePackPolicy,
            ResourceReloadGuard.config().allowDeferredResourcePackApply);
        if (decision == ReloadDecision.ALLOW) {
            resourceReloadGuard$applyVanillaDone(button);
            ci.cancel();
            return;
        }
        if (decision == ReloadDecision.BLOCK) {
            ReloadGuardClient.toast("resource_reload_guard.message.blocked");
            ci.cancel();
            return;
        }
        if (decision == ReloadDecision.DEFER) {
            resourceReloadGuard$defer(parent);
            ci.cancel();
            return;
        }
        if (!state.tryOpenConfirmation(ReloadReason.RESOURCE_PACK_CHANGE)) {
            ci.cancel();
            return;
        }

        // Ensure returning to GuiScreenResourcePacks preserves the user's edits across initGui().
        this.changed = true;
        List<String> lines = Arrays.asList(
            I18n.format("resource_reload_guard.screen.pack.summary.enabled", diff.enabled().size()),
            I18n.format("resource_reload_guard.screen.pack.summary.disabled", diff.disabled().size()),
            I18n.format("resource_reload_guard.screen.pack.summary.reordered", diff.reordered().size()),
            I18n.format("resource_reload_guard.screen.pack.message")
        );
        GuiScreen editing = (GuiScreen) (Object) this;
        List<ReloadGuardScreen.Action> actions = new ArrayList<>();
        actions.add(new ReloadGuardScreen.Action(
            I18n.format("resource_reload_guard.button.back"),
            () -> ReloadGuardClient.closeTo(editing), false));
        actions.add(new ReloadGuardScreen.Action(
            I18n.format("resource_reload_guard.button.discard"),
            () -> resourceReloadGuard$discardAndClose(parent), false));
        if (ResourceReloadGuard.config().allowDeferredResourcePackApply) {
            actions.add(new ReloadGuardScreen.Action(
                I18n.format("resource_reload_guard.button.apply_next_launch"),
                () -> { state.closeConfirmation(); resourceReloadGuard$defer(parent); }, false));
        }
        actions.add(new ReloadGuardScreen.Action(
            I18n.format("resource_reload_guard.button.apply_now"),
            () -> { state.closeConfirmation(); resourceReloadGuard$applyVanillaDone(button); }, true));
        Minecraft.getMinecraft().displayGuiScreen(new ReloadGuardScreen(
            I18n.format("resource_reload_guard.screen.pack.title"), editing,
            lines, actions, ResourceReloadGuard.config().dangerousButtonDelayTicks, state::closeConfirmation));
        ci.cancel();
    }

    @Unique
    private PackSelectionSnapshot resourceReloadGuard$snapshot() {
        List<ResourcePackListEntry> selected = ((GuiScreenResourcePacksAccessor) this).resourceReloadGuard$getSelectedResourcePacks();
        List<String> ids = new ArrayList<>();
        if (selected != null) {
            for (ResourcePackListEntry entry : selected) {
                if (entry instanceof ResourcePackListEntryFound) {
                    ids.add(((ResourcePackListEntryFound) entry).getResourcePackEntry().getResourcePackName());
                }
            }
        }
        return new PackSelectionSnapshot(ids);
    }

    @Unique
    private void resourceReloadGuard$defer(GuiScreen parent) {
        Minecraft minecraft = Minecraft.getMinecraft();
        List<ResourcePackListEntry> selected = ((GuiScreenResourcePacksAccessor) this).resourceReloadGuard$getSelectedResourcePacks();
        List<ResourcePackRepository.Entry> desired = new ArrayList<>();
        if (selected != null) {
            for (ResourcePackListEntry entry : selected) {
                if (entry instanceof ResourcePackListEntryFound) {
                    desired.add(((ResourcePackListEntryFound) entry).getResourcePackEntry());
                }
            }
        }
        Collections.reverse(desired);
        minecraft.gameSettings.resourcePacks.clear();
        minecraft.gameSettings.incompatibleResourcePacks.clear();
        for (ResourcePackRepository.Entry entry : desired) {
            minecraft.gameSettings.resourcePacks.add(entry.getResourcePackName());
            if (entry.getPackFormat() != 3) {
                minecraft.gameSettings.incompatibleResourcePacks.add(entry.getResourcePackName());
            }
        }
        minecraft.gameSettings.saveOptions();
        this.changed = false;
        resourceReloadGuard$closeToParent(parent);
        ReloadGuardClient.toast("resource_reload_guard.message.deferred");
    }

    @Unique
    private void resourceReloadGuard$discardAndClose(GuiScreen parent) {
        this.changed = false;
        resourceReloadGuard$closeToParent(parent);
    }

    @Unique
    private void resourceReloadGuard$closeToParent(GuiScreen parent) {
        ReloadGuardState.INSTANCE.closeConfirmation();
        Minecraft.getMinecraft().displayGuiScreen(parent);
    }

    @Unique
    private void resourceReloadGuard$applyVanillaDone(GuiButton button) {
        ReloadGuardState.INSTANCE.withBypass(() -> {
            this.changed = true;
            try {
                this.actionPerformed(button);
            } catch (IOException exception) {
                ResourceReloadGuard.LOGGER.error("Failed to apply resource pack changes", exception);
            }
        });
    }
}
