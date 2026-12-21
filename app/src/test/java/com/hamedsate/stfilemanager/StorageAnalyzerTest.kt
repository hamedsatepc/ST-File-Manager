package com.hamedsate.stfilemanager

import java.io.File
import java.nio.file.Files
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class StorageAnalyzerTest {
    @Test
    fun findsLargestFilesAndExactDuplicatesWithoutChangingFiles() {
        val root = Files.createTempDirectory("st-storage-test").toFile()
        try {
            val first = File(root, "first.bin").apply { writeBytes(byteArrayOf(1, 2, 3, 4)) }
            val duplicate = File(root, "copy.bin").apply { writeBytes(byteArrayOf(1, 2, 3, 4)) }
            val smaller = File(root, "small.txt").apply { writeText("x") }

            val report = StorageAnalyzer.analyze(root, largestLimit = 2)

            assertEquals(3, report.scannedFiles)
            assertEquals(9L, report.scannedBytes)
            assertEquals(first.length(), report.largestFiles.first().sizeBytes)
            assertEquals(1, report.duplicateGroups.size)
            assertEquals(2, report.duplicateGroups.first().files.size)
            assertTrue(first.exists())
            assertTrue(duplicate.exists())
            assertTrue(smaller.exists())
        } finally {
            root.deleteRecursively()
        }
    }

    @Test
    fun respectsFileLimitAndReportsTruncation() {
        val root = Files.createTempDirectory("st-storage-limit").toFile()
        try {
            repeat(4) { File(root, "file-$it.txt").writeText("data-$it") }
            val report = StorageAnalyzer.analyze(root, maxFiles = 2)
            assertEquals(2, report.scannedFiles)
            assertTrue(report.wasTruncated)
        } finally {
            root.deleteRecursively()
        }
    }

    @Test
    fun doesNotFollowRestrictedAndroidDirectories() {
        val root = Files.createTempDirectory("st-storage-restricted").toFile()
        try {
            val allowed = File(root, "allowed.txt").apply { writeText("ok") }
            val restricted = File(root, "Android/data/private.txt").apply {
                parentFile?.mkdirs()
                writeText("secret")
            }
            val report = StorageAnalyzer.analyze(root)
            assertEquals(1, report.scannedFiles)
            assertEquals(allowed.name, report.largestFiles.single().file.name)
            assertFalse(report.largestFiles.any { it.file == restricted })
        } finally {
            root.deleteRecursively()
        }
    }
}
