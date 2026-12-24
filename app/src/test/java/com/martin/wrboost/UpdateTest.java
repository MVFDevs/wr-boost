package com.martin.wrboost;

import org.junit.Test;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertTrue;

public class UpdateTest {
    @Test
    public void assetNameMatchesReleaseConvention() {
        assertEquals("WRBoost-v0.3.2.apk", Update.assetName("v0.3.2"));
        assertEquals("WRBoost-v0.3.2.apk", Update.assetName("0.3.2"));
        assertEquals("WRBoost-v1.0.0.apk", Update.assetName(" V1.0.0 "));
        assertEquals("WRBoost-v.apk", Update.assetName(""));
    }

    @Test
    public void sizeLimit() {
        assertTrue(Update.fitsSize(0));
        assertTrue(Update.fitsSize(Update.MAX_BYTES));
        assertFalse(Update.fitsSize(Update.MAX_BYTES + 1));
        assertFalse(Update.fitsSize(-1));
    }
}
