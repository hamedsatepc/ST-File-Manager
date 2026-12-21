package com.hamedsate.stfilemanager

import android.content.ContentResolver
import androidx.documentfile.provider.DocumentFile
import java.util.zip.ZipInputStream

object FileOperations {
    fun copyOrMove(
        resolver: ContentResolver,
        source: DocumentFile,
        destination: DocumentFile,
        move: Boolean
    ): Boolean {
        if (source.isDirectory || !destination.isDirectory) return false
        return try {
            val originalName = source.name ?: return false
            val safeName = uniqueName(destination, originalName)
            val outputFile = destination.createFile(source.type ?: mimeFromName(originalName), safeName)
                ?: return false
            try {
                val input = resolver.openInputStream(source.uri)
                    ?: throw IllegalStateException("Cannot read source")
                val output = resolver.openOutputStream(outputFile.uri)
                    ?: throw IllegalStateException("Cannot write destination")
                input.use { streamIn ->
                    output.use { streamOut -> streamIn.copyTo(streamOut) }
                }
            } catch (error: Exception) {
                outputFile.delete()
                throw error
            }
            !move || source.delete()
        } catch (_: Exception) {
            false
        }
    }

    fun extractZip(
        resolver: ContentResolver,
        archive: DocumentFile,
        destination: DocumentFile
    ): Boolean {
        if (!destination.isDirectory) return false
        return try {
            val input = resolver.openInputStream(archive.uri) ?: return false
            var expandedBytes = 0L
            val maxExpandedBytes = 200L * 1024L * 1024L
            input.use { raw ->
                ZipInputStream(raw).use { zip ->
                    val buffer = ByteArray(8 * 1024)
                    while (true) {
                        val entry = zip.nextEntry ?: break
                        val normalized = entry.name.replace('\\', '/')
                        if (normalized.startsWith("/") || normalized.split('/').any { it == ".." }) {
                            zip.closeEntry()
                            continue
                        }
                        val parts = normalized.split('/').filter { it.isNotBlank() }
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
                                existing == null -> parent.createDirectory(part)
                                else -> null
                            } ?: throw IllegalStateException("Cannot create archive folder")
                        }
                        if (!entry.isDirectory) {
                            val fileName = uniqueName(parent, parts.last())
                            val outputFile = parent.createFile(mimeFromName(fileName), fileName)
                                ?: throw IllegalStateException("Cannot create extracted file")
                            val output = resolver.openOutputStream(outputFile.uri)
                                ?: throw IllegalStateException("Cannot write extracted file")
                            output.use { streamOut ->
                                while (true) {
                                    val count = zip.read(buffer)
                                    if (count < 0) break
                                    expandedBytes += count
                                    if (expandedBytes > maxExpandedBytes) {
                                        throw IllegalStateException("Archive is too large")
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
            false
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
            val suffix = if (index == 1) " (کپی)" else " (کپی $index)"
            candidate = "$base$suffix$extension"
            index++
        } while (directory.findFile(candidate) != null)
        return candidate
    }

    private fun mimeFromName(name: String): String {
        return when (name.substringAfterLast('.', "").lowercase()) {
            "jpg", "jpeg" -> "image/jpeg"
            "png" -> "image/png"
            "gif" -> "image/gif"
            "webp" -> "image/webp"
            "mp4", "m4v" -> "video/mp4"
            "mkv" -> "video/x-matroska"
            "mp3" -> "audio/mpeg"
            "wav" -> "audio/wav"
            "pdf" -> "application/pdf"
            "txt" -> "text/plain"
            "zip" -> "application/zip"
            else -> "application/octet-stream"
        }
    }
}
