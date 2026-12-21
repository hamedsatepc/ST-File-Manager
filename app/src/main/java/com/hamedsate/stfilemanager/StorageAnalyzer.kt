package com.hamedsate.stfilemanager

import java.io.File
import java.io.FileInputStream
import java.security.MessageDigest
import java.util.ArrayDeque

data class LargeFileEntry(
    val file: File,
    val sizeBytes: Long,
    val modifiedAtMillis: Long
)

data class DuplicateFileGroup(
    val sizeBytes: Long,
    val sha256: String,
    val files: List<File>
)

data class StorageAnalysisReport(
    val scannedFiles: Int,
    val scannedBytes: Long,
    val unreadableEntries: Int,
    val largestFiles: List<LargeFileEntry>,
    val duplicateGroups: List<DuplicateFileGroup>,
    val wasTruncated: Boolean
)

/**
 * Local-only storage analysis. It never deletes or modifies files.
 * Restricted Android app-data directories are intentionally skipped.
 */
object StorageAnalyzer {
    private const val DEFAULT_MAX_FILES = 100_000
    private const val DEFAULT_MAX_DEPTH = 16
    private const val HASH_BUFFER_SIZE = 64 * 1024

    fun analyze(
        root: File,
        largestLimit: Int = 50,
        maxFiles: Int = DEFAULT_MAX_FILES,
        maxDepth: Int = DEFAULT_MAX_DEPTH
    ): StorageAnalysisReport {
        require(largestLimit > 0) { "largestLimit must be positive" }
        require(maxFiles > 0) { "maxFiles must be positive" }
        require(maxDepth >= 0) { "maxDepth cannot be negative" }

        val canonicalRoot = root.canonicalFile
        require(canonicalRoot.isDirectory && canonicalRoot.canRead()) {
            "Root must be a readable directory"
        }

        val queue = ArrayDeque<Pair<File, Int>>()
        val visitedDirectories = HashSet<String>()
        val largest = ArrayList<LargeFileEntry>(largestLimit)
        val bySize = HashMap<Long, MutableList<File>>()
        queue.add(canonicalRoot to 0)

        var scannedFiles = 0
        var scannedBytes = 0L
        var unreadable = 0
        var truncated = false

        while (queue.isNotEmpty()) {
            val (directory, depth) = queue.removeFirst()
            val canonicalPath = runCatching { directory.canonicalPath }.getOrNull()
            if (canonicalPath == null || !visitedDirectories.add(canonicalPath)) {
                unreadable++
                continue
            }

            val children = directory.listFiles()
            if (children == null) {
                unreadable++
                continue
            }

            for (child in children) {
                if (isRestricted(child)) continue
                if (child.isDirectory) {
                    if (depth < maxDepth) queue.add(child to depth + 1)
                    else truncated = true
                    continue
                }
                if (!child.isFile) continue
                if (scannedFiles >= maxFiles) {
                    truncated = true
                    queue.clear()
                    break
                }

                val size = runCatching { child.length() }.getOrDefault(0L)
                scannedFiles++
                scannedBytes = safeAdd(scannedBytes, size)
                largest.add(LargeFileEntry(child, size, child.lastModified()))
                if (size > 0L) bySize.getOrPut(size) { mutableListOf() }.add(child)
            }
        }

        val duplicateGroups = bySize.asSequence()
            .filter { it.value.size > 1 }
            .mapNotNull { (size, candidates) ->
                val byHash = candidates.groupBy { file -> sha256(file) }
                byHash.entries
                    .filter { it.key != null && it.value.size > 1 }
                    .map { (hash, files) -> DuplicateFileGroup(size, hash!!, files) }
            }
            .flatten()
            .sortedWith(compareByDescending<DuplicateFileGroup> { it.sizeBytes }.thenBy { it.sha256 })
            .toList()

        return StorageAnalysisReport(
            scannedFiles = scannedFiles,
            scannedBytes = scannedBytes,
            unreadableEntries = unreadable,
            largestFiles = largest.sortedByDescending { it.sizeBytes }.take(largestLimit),
            duplicateGroups = duplicateGroups,
            wasTruncated = truncated
        )
    }

    private fun isRestricted(file: File): Boolean {
        val path = runCatching { file.canonicalPath }.getOrDefault(file.absolutePath)
            .replace(File.separatorChar, '/')
        return path.contains("/Android/data/") ||
            path.contains("/Android/obb/") ||
            path.endsWith("/Android/data") ||
            path.endsWith("/Android/obb")
    }

    private fun sha256(file: File): String? = runCatching {
        val digest = MessageDigest.getInstance("SHA-256")
        FileInputStream(file).use { input ->
            val buffer = ByteArray(HASH_BUFFER_SIZE)
            while (true) {
                val count = input.read(buffer)
                if (count < 0) break
                digest.update(buffer, 0, count)
            }
        }
        digest.digest().joinToString("") { byte -> "%02x".format(byte) }
    }.getOrNull()

    private fun safeAdd(left: Long, right: Long): Long =
        if (Long.MAX_VALUE - left < right) Long.MAX_VALUE else left + right
}
