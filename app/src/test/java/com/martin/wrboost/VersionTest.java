package com.martin.wrboost;

import org.junit.Test;

import static org.junit.Assert.assertArrayEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertTrue;

public class VersionTest {
    @Test
    public void parseHandlesTagsAndSuffixes() {
        assertArrayEquals(new int[]{0, 2, 1}, Version.parse("v0.2.1"));
        assertArrayEquals(new int[]{1, 4, 0}, Version.parse("1.4"));
        assertArrayEquals(new int[]{0, 0, 0}, Version.parse("sin-numero"));
        assertArrayEquals(new int[]{0, 0, 0}, Version.parse(null));
    }

    @Test
    public void newerComparesNumerically() {
        assertTrue(Version.isNewer("v0.2.10", "0.2.9"));
        assertTrue(Version.isNewer("v0.3.0", "0.2.99"));
        assertFalse(Version.isNewer("v0.2.1", "0.2.1"));
        assertFalse(Version.isNewer("v0.1.9", "0.2.0"));
    }
}
