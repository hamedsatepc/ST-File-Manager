package com.hamedsate.stai

import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import java.nio.file.Files

class OfflineModelInstallerTest {
    @Test
    fun rejectsMissingOrTooSmallModelFiles() {
        val temp = Files.createTempFile("st-ai-model", ".litertlm").toFile()
        try {
            assertFalse(OfflineModelInstaller.isValidModelFile(temp))
        } finally {
            temp.delete()
        }
    }

    @Test
    fun acceptsACompleteSizedModelFile() {
        val temp = Files.createTempFile("st-ai-model-valid", ".litertlm").toFile()
        try {
            java.io.RandomAccessFile(temp, "rw").use {
                it.setLength(328L * 1024L * 1024L)
            }
            assertTrue(OfflineModelInstaller.isValidModelFile(temp))
        } finally {
            temp.delete()
        }
    }
}
