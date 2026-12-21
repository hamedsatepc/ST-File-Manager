package com.hamedsate.stfilemanager

import android.content.ContentResolver
import android.net.Uri
import android.provider.DocumentsContract
import androidx.documentfile.provider.DocumentFile
import java.util.zip.ZipInputStream

object FileOperations {
    private const val MAX_ARCHIVE_BYTES = 256L * 1024L * 1024L
    private const val MAX_ARCHIVE_ENTRIES = 10_000

    /**
     * Copies a file or directory into [destination]. For a move, the source is
     * deleted only after the complete copy succeeds.
     */
    fun transfer(
        resolver: ContentResolver,
        source: DocumentFile,
        destination: DocumentFile,
        move: Boolean
    ): Boolean {
        if (!destination.isDirectory || isSameOrInside(destination, source)) return false

        var copiedRoot: DocumentFile? = null
        return try {
            copiedRoot = copyNode(resolver, source, destination)
            if (move) {
                if (source.delete()) {
                    true
                } else {
                    copiedRoot.delete()
                    false
                }
            } else {
                true
            }
        } catch (_: Exception) {
            copiedRoot?.delete()
            false
        }
    }

    private fun copyNode(
        resolver: ContentResolver,
        source: DocumentFile,
        destination: DocumentFile
    ): DocumentFile {
        val originalName = source.name?.takeIf { it.isNotBlank() }
            ?: throw IllegalStateException("Source has no name")
        val targetName = uniqueName(destination, originalName)

        if (source.isDirectory) {
            val targetDirectory = destination.createDirectory(targetName)
                ?: throw IllegalStateException("Cannot create destination folder")

            try {
                for (child in source.listFiles()) {
                    copyNode(resolver, child, targetDirectory)
                }
            } catch (error: Exception) {
                targetDirectory.delete()
                throw error
            }
            return targetDirectory
        }

        val targetFile = destination.createFile(
            source.type ?: mimeFromName(originalName),
            targetName
        ) ?: throw IllegalStateException("Cannot create destination file")

        try {
            val input = resolver.openInputStream(source.uri)
                ?: throw IllegalStateException("Cannot read source")
            val output = resolver.openOutputStream(targetFile.uri)
                ?: throw IllegalStateException("Cannot write destination")
            input.use { streamIn ->
                output.use { streamOut ->
                    streamIn.copyTo(streamOut, bufferSize = 64 * 1024)
                }
            }
        } catch (error: Exception) {
            targetFile.delete()
            throw error
        }
        return targetFile
    }

    fun extractZip(
        resolver: ContentResolver,
        archive: DocumentFile,
        destination: DocumentFile
    ): Boolean {
        if (!destination.isDirectory) return false

        val created = mutableListOf<DocumentFile>()
        return try {
            val input = resolver.openInputStream(archive.uri)
                ?: throw IllegalStateException("Cannot read archive")
            var expandedBytes = 0L
            var entryCount = 0

            input.use { raw ->
                ZipInputStream(raw).use { zip ->
                    val buffer = ByteArray(16 * 1024)

                    while (true) {
                        val entry = zip.nextEntry ?: break
                        entryCount++
                        if (entryCount > MAX_ARCHIVE_ENTRIES) {
                            throw IllegalStateException("Archive contains too many entries")
                        }

                        val safePath = normalizeZipEntry(entry.name)
                        if (safePath == null) {
                            zip.closeEntry()
                            continue
                        }

                        val parts = safePath.split('/').filter { it.isNotBlank() }
                        if (parts.isEmpty()) {
                            zip.closeEntry()
                            continue
                        }

                        var parent = destination
                        val directoryParts = if (entry.isDirectory) parts else parts.dropLast(1)

                        for (part in directoryParts) {
                            val existing = parent.findFile(part)
                            parent = when {
                                existing?.isDirectory == true -> existing
                                existing == null -> {
                                    val newDirectory = parent.createDirectory(part)
                                        ?: throw IllegalStateException("Cannot create folder")
                                    created.add(newDirectory)
                                    newDirectory
                                }
                                else -> throw IllegalStateException("Archive path conflicts with a file")
                            }
                        }

                        if (!entry.isDirectory) {
                            val fileName = uniqueName(parent, parts.last())
                            val outputFile = parent.createFile(
                                mimeFromName(fileName),
                                fileName
                            ) ?: throw IllegalStateException("Cannot create extracted file")
                            created.add(outputFile)

                            val output = resolver.openOutputStream(outputFile.uri)
                                ?: throw IllegalStateException("Cannot write extracted file")
                            output.use { streamOut ->
                                while (true) {
                                    val count = zip.read(buffer)
                                    if (count < 0) break
                                    expandedBytes += count
                                    if (expandedBytes > MAX_ARCHIVE_BYTES) {
                                        throw IllegalStateException("Archive expands beyond the safety limit")
                                    }
                                    streamOut.write(buffer, 0, count)
                                }
                            }
                        }

                        zip.closeEntry()
                    }
                }
            }
            true
        } catch (_: Exception) {
            created.asReversed().forEach { runCatching { it.delete() } }
            false
        }
    }

    /**
     * Returns null for absolute paths, parent traversal, drive paths and NULs.
     * This is public so the path-safety rule can be unit tested.
     */
    fun normalizeZipEntry(entryName: String): String? {
        if (entryName.isBlank() || entryName.contains('\u0000')) return null
        val normalized = entryName.replace('\\', '/')
        if (normalized.startsWith('/')) return null

        val segments = normalized.split('/')
        if (segments.any { it == ".." || it.contains(':') }) return null

        val clean = segments.filter { it.isNotBlank() && it != "." }
        if (clean.isEmpty()) return null
        return clean.joinToString("/")
    }

    private fun isSameOrInside(candidate: DocumentFile, parent: DocumentFile): Boolean {
        var current: DocumentFile? = candidate
        var depth = 0
        while (current != null && depth++ < 256) {
            if (current.uri == parent.uri) return true
            current = current.parentFile
        }

        val candidateId = documentId(candidate.uri)
        val parentId = documentId(parent.uri)
        return candidateId.isNotBlank() &&
            parentId.isNotBlank() &&
            (candidateId == parentId || candidateId.startsWith("$parentId/"))
    }

    private fun documentId(uri: Uri): String {
        return runCatching { DocumentsContract.getDocumentId(uri) }.getOrElse {
            runCatching { DocumentsContract.getTreeDocumentId(uri) }.getOrDefault("")
        }
    }

    private fun uniqueName(directory: DocumentFile, original: String): String {
        if (directory.findFile(original) == null) return original

        val dot = original.lastIndexOf('.')
        val base = if (dot > 0) original.substring(0, dot) else original
        val extension = if (dot > 0) original.substring(dot) else ""
        var index = 1
        var candidate: String
        do {
            val suffix = if (index == 1) " - کپی" else " - کپی $index"
            candidate = "$base$suffix$extension"
            index++
        } while (directory.findFile(candidate) != null)
        return candidate
    }

    fun mimeFromName(name: String): String {
        return when (name.substringAfterLast('.', "").lowercase()) {
            "jpg", "jpeg" -> "image/jpeg"
            "png" -> "image/png"
            "gif" -> "image/gif"
            "webp" -> "image/webp"
            "bmp" -> "image/bmp"
            "heic" -> "image/heic"
            "mp4", "m4v" -> "video/mp4"
            "mkv" -> "video/x-matroska"
            "avi" -> "video/x-msvideo"
            "mov" -> "video/quicktime"
            "mp3" -> "audio/mpeg"
            "wav" -> "audio/wav"
            "aac" -> "audio/aac"
            "ogg" -> "audio/ogg"
            "m4a" -> "audio/mp4"
            "pdf" -> "application/pdf"
            "txt" -> "text/plain"
            "zip" -> "application/zip"
            "doc" -> "application/msword"
            "docx" -> "application/vnd.openxmlformats-officedocument.wordprocessingml.document"
            "xls" -> "application/vnd.ms-excel"
            "xlsx" -> "application/vnd.openxmlformats-officedocument.spreadsheetml.sheet"
            "ppt" -> "application/vnd.ms-powerpoint"
            "pptx" -> "application/vnd.openxmlformats-officedocument.presentationml.presentation"
            else -> "application/octet-stream"
        }
    }
}
