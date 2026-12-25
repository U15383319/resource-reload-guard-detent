package dev.liquidcatmofu.resourcereloadguard.policy;

import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import java.util.Objects;

public final class PackSelectionDiff {
    private final List<String> enabled;
    private final List<String> disabled;
    private final List<String> reordered;

    public PackSelectionDiff(List<String> enabled, List<String> disabled, List<String> reordered) {
        this.enabled = Collections.unmodifiableList(new ArrayList<>(enabled));
        this.disabled = Collections.unmodifiableList(new ArrayList<>(disabled));
        this.reordered = Collections.unmodifiableList(new ArrayList<>(reordered));
    }

    public List<String> enabled() { return enabled; }
    public List<String> disabled() { return disabled; }
    public List<String> reordered() { return reordered; }
    public boolean isEmpty() { return enabled.isEmpty() && disabled.isEmpty() && reordered.isEmpty(); }

    @Override
    public boolean equals(Object o) {
        if (this == o) return true;
        if (!(o instanceof PackSelectionDiff)) return false;
        PackSelectionDiff that = (PackSelectionDiff) o;
        return Objects.equals(enabled, that.enabled)
            && Objects.equals(disabled, that.disabled)
            && Objects.equals(reordered, that.reordered);
    }

    @Override
    public int hashCode() {
        return Objects.hash(enabled, disabled, reordered);
    }

    @Override
    public String toString() {
        return "PackSelectionDiff[enabled=" + enabled + ", disabled=" + disabled + ", reordered=" + reordered + "]";
    }
}
