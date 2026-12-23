package dev.liquidcatmofu.resourcereloadguard.policy;

import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import java.util.Objects;

public final class PackSelectionSnapshot {
    private final List<String> orderedPackIds;

    public PackSelectionSnapshot(List<String> orderedPackIds) {
        this.orderedPackIds = Collections.unmodifiableList(new ArrayList<>(orderedPackIds));
    }

    public List<String> orderedPackIds() {
        return orderedPackIds;
    }

    @Override
    public boolean equals(Object o) {
        if (this == o) return true;
        if (!(o instanceof PackSelectionSnapshot)) return false;
        PackSelectionSnapshot that = (PackSelectionSnapshot) o;
        return Objects.equals(orderedPackIds, that.orderedPackIds);
    }

    @Override
    public int hashCode() {
        return Objects.hash(orderedPackIds);
    }

    @Override
    public String toString() {
        return "PackSelectionSnapshot[orderedPackIds=" + orderedPackIds + "]";
    }
}
