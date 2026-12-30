package org.fireking.xmind.storage

import android.content.Context
import android.util.AtomicFile
import org.fireking.xmind.editor.MindDocument
import java.io.File
import java.util.UUID

/** Accessed on the Activity's single IO executor; atomic replacement preserves the last good save. */
class DocumentRepository(context: Context) {
    private val directory = File(context.filesDir, "mindmaps").apply { mkdirs() }
    private val codec = DocumentCodec()
    data class Entry(val id: String, val title: String, val updatedAt: Long)
    private fun file(id: String) = File(directory, "${UUID.fromString(id)}.json")
    fun save(document: MindDocument) {
        val atomic = AtomicFile(file(document.id))
        val stream = atomic.startWrite()
        try {
            stream.write(codec.toJson(document).toByteArray(Charsets.UTF_8))
            atomic.finishWrite(stream)
        } catch (error: Exception) {
            atomic.failWrite(stream)
            throw error
        }
    }
    fun load(id: String): MindDocument = AtomicFile(file(id)).openRead().use {
        val bytes = it.readBytes()
        require(bytes.size <= DocumentCodec.MAX_BYTES) { "文件过大" }
        codec.fromJson(bytes.toString(Charsets.UTF_8))
    }
    fun list(): List<Entry> = directory.listFiles().orEmpty()
        .filter { it.extension == "json" || it.extension == "bak" }
        .map { it.name.removeSuffix(".bak").removeSuffix(".json") }.distinct()
        .mapNotNull { id -> runCatching { load(id).let { Entry(id, it.root.content, it.updatedAt) } }.getOrNull() }
        .sortedByDescending { it.updatedAt }
    fun delete(id: String) = AtomicFile(file(id)).delete()
}
