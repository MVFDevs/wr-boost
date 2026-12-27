package com.martin.wrboost;

import org.junit.Test;

import java.io.ByteArrayInputStream;
import java.io.File;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;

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

    @Test
    public void copyVerifiedChecksSha256AndCleansUpOnMismatch() throws Exception {
        byte[] data = "abc".getBytes(StandardCharsets.UTF_8);
        String sha = "ba7816bf8f01cfea414140de5dae2223b00361a396177a9cb410ff61f20015ad";
        assertEquals(sha, Update.hex(java.security.MessageDigest.getInstance("SHA-256").digest(data)));

        File ok = File.createTempFile("wrboost-ok", ".apk");
        assertTrue(Update.copyVerified(new ByteArrayInputStream(data), ok, sha.toUpperCase()));
        assertEquals(3, ok.length());
        assertTrue(ok.delete());

        File bad = File.createTempFile("wrboost-bad", ".apk");
        assertFalse(Update.copyVerified(new ByteArrayInputStream(data), bad, "00"));
        assertFalse(bad.exists());
    }
}
