package com.hamedsate.stfilemanager

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class FileOperationsTest {
    @Test
    fun acceptsNormalZipPaths() {
        assertEquals("docs/readme.txt", FileOperations.normalizeZipEntry("docs/readme.txt"))
        assertEquals("images/photo.jpg", FileOperations.normalizeZipEntry("images\\photo.jpg"))
    }

    @Test
    fun rejectsZipSlipPaths() {
        assertNull(FileOperations.normalizeZipEntry("../outside.txt"))
        assertNull(FileOperations.normalizeZipEntry("docs/../../outside.txt"))
        assertNull(FileOperations.normalizeZipEntry("/absolute/path.txt"))
        assertNull(FileOperations.normalizeZipEntry("C:/Windows/system.ini"))
    }

    @Test
    fun removesCurrentDirectorySegments() {
        assertEquals("docs/file.txt", FileOperations.normalizeZipEntry("./docs/./file.txt"))
    }
}
