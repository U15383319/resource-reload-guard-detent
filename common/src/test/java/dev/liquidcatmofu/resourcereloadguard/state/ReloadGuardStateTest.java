package dev.liquidcatmofu.resourcereloadguard.state;

import static org.junit.jupiter.api.Assertions.*;

import dev.liquidcatmofu.resourcereloadguard.policy.ReloadReason;
import java.util.concurrent.atomic.AtomicBoolean;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.Test;

class ReloadGuardStateTest {
    @AfterEach
    void cleanup() {
        ReloadGuardState state = ReloadGuardState.INSTANCE;
        state.closeConfirmation();
        state.setGuardReloadInProgress(false);
        while (state.globalReloadInProgress()) {
            state.endGlobalReload();
        }
    }

    @Test void confirmationPreventsDuplicateOpen() {
        ReloadGuardState state = ReloadGuardState.INSTANCE;
        assertTrue(state.tryOpenConfirmation(ReloadReason.DEBUG_KEY));
        assertTrue(state.confirmationOpen());
        assertEquals(ReloadReason.DEBUG_KEY, state.reason());
        assertFalse(state.tryOpenConfirmation(ReloadReason.LANGUAGE_CHANGE));
        assertEquals(ReloadReason.DEBUG_KEY, state.reason());
        state.closeConfirmation();
        assertFalse(state.confirmationOpen());
        assertEquals(ReloadReason.UNKNOWN, state.reason());
    }

    @Test void bypassResetsEvenWhenActionThrows() {
        ReloadGuardState state = ReloadGuardState.INSTANCE;
        AtomicBoolean sawBypass = new AtomicBoolean(false);
        assertThrows(IllegalStateException.class, () -> state.withBypass(() -> {
            sawBypass.set(state.bypass());
            throw new IllegalStateException("boom");
        }));
        assertTrue(sawBypass.get());
        assertFalse(state.bypass());
    }
}
