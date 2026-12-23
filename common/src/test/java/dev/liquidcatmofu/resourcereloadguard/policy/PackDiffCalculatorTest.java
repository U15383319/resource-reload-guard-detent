package dev.liquidcatmofu.resourcereloadguard.policy;

import static org.junit.jupiter.api.Assertions.*;

import java.util.Arrays;
import java.util.Collections;
import java.util.List;
import org.junit.jupiter.api.Test;

class PackDiffCalculatorTest {
    private PackSelectionDiff diff(List<String> before, List<String> after) {
        return PackDiffCalculator.diff(new PackSelectionSnapshot(before), new PackSelectionSnapshot(after));
    }

    @Test void identicalIsEmpty() {
        assertTrue(diff(Arrays.asList("a", "b"), Arrays.asList("a", "b")).isEmpty());
    }

    @Test void detectsAddition() {
        assertEquals(Collections.singletonList("c"), diff(Collections.singletonList("a"), Arrays.asList("a", "c")).enabled());
    }

    @Test void detectsRemoval() {
        assertEquals(Collections.singletonList("b"), diff(Arrays.asList("a", "b"), Collections.singletonList("a")).disabled());
    }

    @Test void detectsReorder() {
        assertFalse(diff(Arrays.asList("a", "b"), Arrays.asList("b", "a")).reordered().isEmpty());
    }

    @Test void additionAloneIsNotReorder() {
        assertTrue(diff(Arrays.asList("a", "b"), Arrays.asList("a", "c", "b")).reordered().isEmpty());
    }

    @Test void detectsAdditionAndReorderTogether() {
        PackSelectionDiff diff = diff(Arrays.asList("a", "b"), Arrays.asList("b", "c", "a"));
        assertEquals(Collections.singletonList("c"), diff.enabled());
        assertFalse(diff.reordered().isEmpty());
    }
}
