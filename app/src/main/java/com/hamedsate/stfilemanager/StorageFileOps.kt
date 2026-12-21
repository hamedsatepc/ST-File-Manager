package com.hamedsate.stfilemanager

import java.io.BufferedInputStream
import java.io.BufferedOutputStream
import java.io.File
import java.io.FileInputStream
import java.io.FileOutputStream
import java.util.zip.ZipEntry
import java.util.zip.ZipInputStream
import java.util.zip.ZipOutputStream

object StorageFileOps {
    private const val MAX_UNZIPPED_BYTES = 512L * 1024L * 1024L
    private const val MAX_ZIP_ENTRIES = 20_000

    fun copy(source: File, destinationDirectory: File): Boolean {
        if (!source.exists() || !destinationDirectory.isDirectory) return false
        if (isSameOrInside(destinationDirectory, source)) return false

        val target = uniqueTarget(destinationDirectory, source.name)
        return try {
            copyNode(source.canonicalFile, target)
            true
        } catch (_: Exception) {
            target.deleteRecursively()
            false
        }
    }

    fun move(source: File, destinationDirectory: File): Boolean {
        if (!source.exists() || !destinationDirectory.isDirectory) return false
        if (isSameOrInside(destinationDirectory, source)) return false

        val target = uniqueTarget(destinationDirectory, source.name)
        return try {
            copyNode(source.canonicalFile, target)
            if (source.deleteRecursively()) true else {
                target.deleteRecursively()
                false
            }
        } catch (_: Exception) {
            target.deleteRecursively()
            false
        }
    }

    fun delete(file: File): Boolean {
        if (!file.exists()) return false
        return file.deleteRecursively()
    }

    fun extractZip(archive: File, destinationDirectory: File): Boolean {
        if (!archive.isFile || !destinationDirectory.isDirectory) return false

        val created = mutableListOf<File>()
        var writtenBytes = 0L
        var entries = 0

        return try {
            ZipInputStream(BufferedInputStream(FileInputStream(archive))).use { zip ->
                val buffer = ByteArray(16 * 1024)
                while (true) {
                    val entry = zip.nextEntry ?: break
                    entries++
                    if (entries > MAX_ZIP_ENTRIES) {
                        throw IllegalStateException("Too many archive entries")
                    }

                    val safeName = normalizeZipEntry(entry.name)
                    if (safeName == null) {
                        zip.closeEntry()
                        continue
                    }

                    val root = destinationDirectory.canonicalFile
                    val output = File(root, safeName).canonicalFile
                    if (!output.toPath().startsWith(root.toPath())) {
                        zip.closeEntry()
                        continue
                    }

                    if (entry.isDirectory) {
                        if (!output.exists() && output.mkdirs()) created.add(output)
                    } else {
                        val parent = output.parentFile ?: throw IllegalStateException("Invalid path")
                        if (!parent.exists() && parent.mkdirs()) created.add(parent)
                        if (!parent.isDirectory) throw IllegalStateException("Invalid destination")
                        val uniqueOutput = if (output.exists()) uniqueTarget(parent, output.name) else output
                        created.add(uniqueOutput)

                        BufferedOutputStream(FileOutputStream(uniqueOutput)).use { stream ->
                            while (true) {
                                val count = zip.read(buffer)
                                if (count < 0) break
                                writtenBytes += count
                                if (writtenBytes > MAX_UNZIPPED_BYTES) {
                                    throw IllegalStateException("Archive exceeds extraction limit")
                                }
                                stream.write(buffer, 0, count)
                            }
                        }
                    }
                    zip.closeEntry()
                }
            }
            true
        } catch (_: Exception) {
            created.asReversed().forEach { runCatching { it.deleteRecursively() } }
            false
        }
    }

    fun createZip(source: File, destinationDirectory: File): Boolean {
        if (!source.exists() || !destinationDirectory.isDirectory) return false
        if (isSameOrInside(destinationDirectory, source)) return false

        val zipName = source.nameWithoutExtension + ".zip"
        val output = uniqueTarget(destinationDirectory, zipName)
        return try {
            ZipOutputStream(BufferedOutputStream(FileOutputStream(output))).use { zip ->
                if (source.isDirectory) {
                    val root = source.canonicalFile
                    val children = source.walkTopDown().filter { it.isFile }.toList()
                    for (child in children) {
                        val relative = root.toPath().relativize(child.canonicalFile.toPath())
                            .toString().replace(File.separatorChar, '/')
                        if (relative.isNotBlank()) addZipFile(zip, child, relative)
                    }
                } else {
                    addZipFile(zip, source, source.name)
                }
            }
            true
        } catch (_: Exception) {
            output.delete()
            false
        }
    }

    fun normalizeZipEntry(name: String): String? {
        if (name.isBlank() || name.contains('\u0000')) return null
        val normalized = name.replace('\\', '/')
        if (normalized.startsWith('/')) return null
        val parts = normalized.split('/')
        if (parts.any { it == ".." || it.contains(':') }) return null
        val clean = parts.filter { it.isNotBlank() && it != "." }
        return clean.takeIf { it.isNotEmpty() }?.joinToString("/")
    }

    private fun copyNode(source: File, destination: File) {
        if (source.isDirectory) {
            if (!destination.mkdirs()) throw IllegalStateException("Cannot create folder")
            val children = source.listFiles() ?: throw IllegalStateException("Cannot read folder")
            for (child in children) {
                val childTarget = File(destination, child.name)
                copyNode(child.canonicalFile, childTarget)
            }
            destination.setLastModified(source.lastModified())
        } else {
            source.inputStream().buffered().use { input ->
                destination.outputStream().buffered().use { output ->
                    input.copyTo(output, bufferSize = 64 * 1024)
                }
            }
            destination.setLastModified(source.lastModified())
        }
    }

    private fun addZipFile(zip: ZipOutputStream, file: File, entryName: String) {
        zip.putNextEntry(ZipEntry(entryName))
        FileInputStream(file).use { input -> input.copyTo(zip, bufferSize = 64 * 1024) }
        zip.closeEntry()
    }

    private fun uniqueTarget(directory: File, requestedName: String): File {
        val first = File(directory, requestedName)
        if (!first.exists()) return first

        val dot = requestedName.lastIndexOf('.')
        val base = if (dot > 0) requestedName.substring(0, dot) else requestedName
        val extension = if (dot > 0) requestedName.substring(dot) else ""
        var index = 1
        while (true) {
            val suffix = if (index == 1) " - کپی" else " - کپی $index"
            val candidate = File(directory, "$base$suffix$extension")
            if (!candidate.exists()) return candidate
            index++
        }
    }

    private fun isSameOrInside(candidate: File, parent: File): Boolean {
        val candidatePath = candidate.canonicalFile.toPath()
        val parentPath = parent.canonicalFile.toPath()
        return candidatePath == parentPath || candidatePath.startsWith(parentPath)
    }
}
