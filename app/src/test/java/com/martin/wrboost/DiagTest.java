package com.martin.wrboost;

import org.junit.Test;

import java.io.File;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertTrue;

public class DiagTest {
    @Test
    public void appendRotatesWhenExceedingLimit() throws Exception {
        File dir = Files.createTempDirectory("wrboost-diag").toFile();
        File f = new File(dir, "wrboost.log");
        Diag.append(f, "uno\n", 10);
        Diag.append(f, "dos\n", 10);
        Diag.append(f, "tres\n", 10);
        File old = new File(f.getPath() + ".1");
        assertTrue(old.exists());
        assertEquals("uno\ndos\n", new String(Files.readAllBytes(old.toPath()), StandardCharsets.UTF_8));
        assertEquals("tres\n", new String(Files.readAllBytes(f.toPath()), StandardCharsets.UTF_8));
    }

    @Test
    public void appendNeverThrowsOnInvalidPath() throws Exception {
        File blocker = File.createTempFile("wrboost-blocker", ".txt");
        Diag.append(new File(blocker, "sub/wrboost.log"), "x\n", 10);
        assertTrue(blocker.isFile());
        assertTrue(blocker.delete());
    }
}
