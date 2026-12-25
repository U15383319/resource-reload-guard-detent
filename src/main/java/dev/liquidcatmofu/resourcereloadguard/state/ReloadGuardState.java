package dev.liquidcatmofu.resourcereloadguard.state;

import dev.liquidcatmofu.resourcereloadguard.policy.ReloadReason;
import net.minecraft.client.gui.GuiScreen;

public final class ReloadGuardState {
    public static final ReloadGuardState INSTANCE = new ReloadGuardState();
    private final ReloadCounter globalReloads = new ReloadCounter();
    private boolean confirmationOpen;
    private boolean guardReloadInProgress;
    private boolean bypass;
    private ReloadReason reason = ReloadReason.UNKNOWN;
    private GuiScreen packParent;

    private ReloadGuardState() {}
    public synchronized boolean tryOpenConfirmation(ReloadReason newReason) {
        if (confirmationOpen) return false;
        confirmationOpen = true; reason = newReason; return true;
    }
    public synchronized void closeConfirmation() { confirmationOpen = false; reason = ReloadReason.UNKNOWN; }
    public synchronized boolean confirmationOpen() { return confirmationOpen; }
    public synchronized void withBypass(Runnable action) { bypass = true; try { action.run(); } finally { bypass = false; } }
    public synchronized boolean bypass() { return bypass; }
    public int beginGlobalReload() { return globalReloads.begin(); }
    public void endGlobalReload() { globalReloads.end(); }
    public boolean globalReloadInProgress() { return globalReloads.active(); }
    public synchronized boolean guardReloadInProgress() { return guardReloadInProgress; }
    public synchronized void setGuardReloadInProgress(boolean value) { guardReloadInProgress = value; }
    public synchronized ReloadReason reason() { return reason; }
    public synchronized GuiScreen packParent() { return packParent; }
    public synchronized void setPackParent(GuiScreen screen) { packParent = screen; }
}
