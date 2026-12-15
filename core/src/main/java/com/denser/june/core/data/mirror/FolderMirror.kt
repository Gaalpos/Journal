package com.denser.june.core.data.mirror

import android.content.Context
import android.net.Uri
import android.provider.DocumentsContract
import com.denser.june.core.domain.markdown.MarkdownEngine
import com.denser.june.core.domain.model.Journal
import com.denser.june.core.domain.model.JournalMood
import com.denser.june.core.domain.model.MoodCheckIn
import com.denser.june.core.domain.model.MoodKind
import com.denser.june.core.domain.model.MoodOptions
import com.denser.june.core.domain.model.Tag
import com.denser.june.core.domain.sync.toSyncRecord
import com.denser.june.core.media.storage.TagMediaStorage
import com.denser.june.core.domain.logging.AppLogger
import kotlinx.serialization.Serializable
import kotlinx.serialization.json.Json
import java.io.File
import java.security.MessageDigest
import java.time.Instant
import java.time.ZoneId
import java.time.format.DateTimeFormatter

/**
 * Keeps a readable copy of the journal in a folder the user picked (for example one synced
 * with Syncthing): an .md file per entry, its photos, videos and voice notes, mood check-ins
 * and tag settings. One-way: the app's database stays the source of truth and files changed
 * in the folder are overwritten on the next change. Locked and deleted entries are never
 * written, and their files are removed.
 *
 * Layout, matching the Markdown export so its links work:
 *   <date>_<title>.md       one per entry
 *   media/<entry id>/...     photos and videos
 *   audios/<entry id>/...    voice notes
 *   moods.md, moods.json     mood check-ins
 *   tags.json, tags/images/  tag settings and avatar photos
 */
class FolderMirror(private val context: Context) {

    data class Report(val written: Int, val removed: Int, val total: Int)

    @Serializable
    private data class EntryState(
        val fileName: String,
        val hash: String,
        val media: List<String> = emptyList(),
        val audios: List<String> = emptyList(),
    )

    @Serializable
    private data class MirrorIndex(
        val folder: String = "",
        val entries: Map<String, EntryState> = emptyMap(),
        val moodsHash: String = "",
        val tagsHash: String = "",
        val tagImages: List<String> = emptyList(),
    )

    private val json = Json { ignoreUnknownKeys = true; prettyPrint = true }
    private val indexFile = File(context.filesDir, "folder_mirror/index.json")
    private val resolver = context.contentResolver
    private var moodOptions = MoodOptions()

    private fun optionText(option: com.denser.june.core.domain.model.MoodOption) = "${option.emoji} ${option.label(context)}"

    fun resetIndex() {
        indexFile.delete()
    }

    fun sync(treeUri: Uri, journals: List<Journal>, checkIns: List<MoodCheckIn>, tags: List<Tag>, moodOptions: MoodOptions): Report {
        this.moodOptions = moodOptions
        val folder = Folder(treeUri)
        val root = folder.root

        // A different folder starts from scratch.
        val previous = readIndex().takeIf { it.folder == treeUri.toString() } ?: MirrorIndex(folder = treeUri.toString())
        val rootChildren = folder.children(root).toMutableMap()

        // Media paths point into the app's media and audios folders; resolve them there, as the
        // Markdown export does, in case a path was stored on another device or before a restore.
        val mediaDir = File(context.filesDir, "media")
        val audioDir = File(context.filesDir, "audios")
        val visible = journals.filter { it.deletedAt == null && !it.isLocked }
            .map { journal ->
                journal.copy(
                    images = journal.images.map { File(mediaDir, File(it).name).absolutePath },
                    audios = journal.audios.map { it.copy(path = File(audioDir, File(it.path).name).absolutePath) }
                )
            }
            .sortedWith(compareBy<Journal> { it.dateTime }.thenBy { it.createdAt }.thenBy { it.id })

        // Stable, unique file names: same order every run, so names do not shuffle.
        val usedNames = mutableSetOf<String>()
        val names = visible.associate { journal ->
            val base = MarkdownEngine.generateFileName(journal).removeSuffix(".md")
            var name = "$base.md"
            var counter = 1
            while (!usedNames.add(name.lowercase())) {
                name = "${base}_$counter.md"
                counter++
            }
            journal.id to name
        }

        var written = 0
        var removed = 0
        val nextEntries = mutableMapOf<String, EntryState>()
        val mediaRoot by lazy { folder.ensureDir(root, rootChildren, "media") }
        val audioRoot by lazy { folder.ensureDir(root, rootChildren, "audios") }
        val mediaDirs by lazy { folder.children(mediaRoot).toMutableMap() }
        val audioDirs by lazy { folder.children(audioRoot).toMutableMap() }

        for (journal in visible) {
            val fileName = names.getValue(journal.id)
            val imageFiles = journal.images.map { File(it) }.filter { it.exists() }
            val audioFiles = journal.audios.map { File(it.path) }.filter { it.exists() }
            val markdown = buildMarkdown(journal)
            val hash = sha(markdown + "|" + imageFiles.joinToString { it.name + it.length() } + "|" +
                audioFiles.joinToString { it.name + it.length() })
            val old = previous.entries[journal.id]
            val mdExists = rootChildren.containsKey(fileName)

            if (old != null && old.hash == hash && old.fileName == fileName && mdExists) {
                nextEntries[journal.id] = old
                continue
            }

            if (old != null && old.fileName != fileName) {
                rootChildren.remove(old.fileName)?.let { folder.delete(it.uri) }
            }
            folder.writeText(root, rootChildren, fileName, "text/markdown", markdown)

            val keptMedia = if (imageFiles.isEmpty() && old?.media.isNullOrEmpty()) emptyList()
                else folder.syncFiles(mediaRoot, mediaDirs, journal.id, imageFiles)
            val keptAudios = if (audioFiles.isEmpty() && old?.audios.isNullOrEmpty()) emptyList()
                else folder.syncFiles(audioRoot, audioDirs, journal.id, audioFiles)
            nextEntries[journal.id] = EntryState(fileName, hash, keptMedia, keptAudios)
            written++
        }

        // Entries that were deleted, locked or are gone: remove their files.
        for ((id, old) in previous.entries) {
            if (id in nextEntries) continue
            rootChildren.remove(old.fileName)?.let { folder.delete(it.uri) }
            if (old.media.isNotEmpty()) mediaDirs.remove(id)?.let { folder.delete(it.uri) }
            if (old.audios.isNotEmpty()) audioDirs.remove(id)?.let { folder.delete(it.uri) }
            removed++
        }

        val moodsText = buildMoodsMarkdown(checkIns, visible)
        val moodsJson = json.encodeToString(checkIns.sortedBy { it.dateTime }.map { it.toExport() })
        val moodsHash = sha(moodsText + moodsJson)
        if (moodsHash != previous.moodsHash || !rootChildren.containsKey("moods.md")) {
            folder.writeText(root, rootChildren, "moods.md", "text/markdown", moodsText)
            folder.writeText(root, rootChildren, "moods.json", "application/json", moodsJson)
        }

        val tagsJson = json.encodeToString(tags.sortedBy { it.name }.map { it.toSyncRecord() })
        val tagsHash = sha(tagsJson)
        var tagImages = previous.tagImages
        if (tagsHash != previous.tagsHash || !rootChildren.containsKey("tags.json")) {
            folder.writeText(root, rootChildren, "tags.json", "application/json", tagsJson)
            val imageFiles = tags.mapNotNull { it.imageFileName }
                .map { File(TagMediaStorage.getTagImagesDir(context), it) }
                .filter { it.exists() }
            tagImages = if (imageFiles.isEmpty() && previous.tagImages.isEmpty()) emptyList() else {
                val tagsDir = folder.ensureDir(root, rootChildren, "tags")
                folder.syncFiles(tagsDir, folder.children(tagsDir).toMutableMap(), "images", imageFiles)
            }
        }

        writeIndex(MirrorIndex(treeUri.toString(), nextEntries, moodsHash, tagsHash, tagImages))
        AppLogger.d(AppLogger.Category.BACKUP, "FolderMirror", "Folder sync: $written written, $removed removed, ${visible.size} entries")
        return Report(written, removed, visible.size)
    }

    private fun buildMarkdown(journal: Journal): String {
        val base = MarkdownEngine.toMarkdown(
            journal = journal,
            relativeMediaPathPrefix = "media/${journal.id}",
            relativeAudioPathPrefix = "audios/${journal.id}",
            relativeSongPathPrefix = null,
            includeMedia = true,
            includeAudios = true,
            includeSongFiles = false
        )
        val mood = journal.mood ?: return base
        return base.trimEnd() + "\n\n" + moodLine(mood) + "\n"
    }

    private fun moodLine(mood: JournalMood): String {
        val valence = mood.valenceLevel
        val parts = mutableListOf("**${context.getString(com.denser.june.core.R.string.mood_tab)}:** ${valence.emoji} ${context.getString(valence.label)}")
        moodOptions.emotions(mood.emotions).takeIf { it.isNotEmpty() }?.let { list ->
            parts += list.joinToString(", ") { optionText(it) }
        }
        moodOptions.factors(mood.factors).takeIf { it.isNotEmpty() }?.let { list ->
            parts += list.joinToString(", ") { optionText(it) }
        }
        return parts.joinToString(" · ")
    }

    private fun buildMoodsMarkdown(checkIns: List<MoodCheckIn>, journals: List<Journal>): String {
        val zone = ZoneId.systemDefault()
        val dayFormat = DateTimeFormatter.ofPattern("yyyy-MM-dd")
        val timeFormat = DateTimeFormatter.ofPattern("HH:mm")
        data class Line(val time: Long, val text: String)

        val lines = checkIns.map { checkIn ->
            val time = Instant.ofEpochMilli(checkIn.dateTime).atZone(zone)
            val label = if (checkIn.kind == MoodKind.Day) context.getString(checkIn.kind.label) else timeFormat.format(time)
            val emotions = moodOptions.emotions(checkIn.emotions).joinToString(", ") { optionText(it) }
            val factors = moodOptions.factors(checkIn.factors).joinToString(", ") { optionText(it) }
            val text = buildString {
                append("- **$label** ${checkIn.valence.emoji} ${context.getString(checkIn.valence.label)}")
                if (emotions.isNotEmpty()) append(" · $emotions")
                if (factors.isNotEmpty()) append(" · $factors")
                checkIn.note?.takeIf { it.isNotBlank() }?.let { append("\n  ").append(it.trim().replace("\n", "\n  ")) }
            }
            Line(checkIn.dateTime, text)
        } + journals.filter { it.mood != null }.map { journal ->
            val time = Instant.ofEpochMilli(journal.dateTime).atZone(zone)
            val title = journal.title.ifBlank { MarkdownEngine.generateFileName(journal).removeSuffix(".md") }
            Line(journal.dateTime, "- **${timeFormat.format(time)}** ${moodLine(journal.mood!!)} — $title")
        }

        val sb = StringBuilder("# ${context.getString(com.denser.june.core.R.string.mood_tab)}\n")
        lines.sortedByDescending { it.time }
            .groupBy { dayFormat.format(Instant.ofEpochMilli(it.time).atZone(zone)) }
            .forEach { (day, dayLines) ->
                sb.append("\n## ").append(day).append("\n\n")
                dayLines.sortedBy { it.time }.forEach { sb.append(it.text).append("\n") }
            }
        return sb.toString()
    }

    @Serializable
    private data class MoodExport(
        val id: String,
        val dateTime: Long,
        val kind: String,
        val valence: Int,
        val emotions: List<String>,
        val factors: List<String>,
        val note: String? = null,
    )

    private fun MoodCheckIn.toExport() = MoodExport(
        id = id,
        dateTime = dateTime,
        kind = kind.name,
        valence = valence.score,
        emotions = moodOptions.emotions(emotions).map { it.label(context) },
        factors = moodOptions.factors(factors).map { it.label(context) },
        note = note
    )

    private data class Child(val uri: Uri, val isDir: Boolean, val size: Long)

    /** File operations on the picked folder, each listing done in one query. */
    private inner class Folder(private val treeUri: Uri) {
        val root: Uri = DocumentsContract.buildDocumentUriUsingTree(treeUri, DocumentsContract.getTreeDocumentId(treeUri))

        fun children(parent: Uri): Map<String, Child> {
            val childrenUri = DocumentsContract.buildChildDocumentsUriUsingTree(treeUri, DocumentsContract.getDocumentId(parent))
            val result = mutableMapOf<String, Child>()
            resolver.query(
                childrenUri,
                arrayOf(
                    DocumentsContract.Document.COLUMN_DOCUMENT_ID,
                    DocumentsContract.Document.COLUMN_DISPLAY_NAME,
                    DocumentsContract.Document.COLUMN_MIME_TYPE,
                    DocumentsContract.Document.COLUMN_SIZE
                ),
                null, null, null
            )?.use { cursor ->
                while (cursor.moveToNext()) {
                    val id = cursor.getString(0) ?: continue
                    val name = cursor.getString(1) ?: continue
                    val isDir = cursor.getString(2) == DocumentsContract.Document.MIME_TYPE_DIR
                    val size = if (cursor.isNull(3)) -1L else cursor.getLong(3)
                    result[name] = Child(DocumentsContract.buildDocumentUriUsingTree(treeUri, id), isDir, size)
                }
            } ?: throw IllegalStateException("Folder is not available")
            return result
        }

        fun ensureDir(parent: Uri, siblings: MutableMap<String, Child>, name: String): Uri {
            siblings[name]?.takeIf { it.isDir }?.let { return it.uri }
            val uri = DocumentsContract.createDocument(resolver, parent, DocumentsContract.Document.MIME_TYPE_DIR, name)
                ?: throw IllegalStateException("Could not create $name")
            siblings[name] = Child(uri, true, 0)
            return uri
        }

        fun writeText(parent: Uri, siblings: MutableMap<String, Child>, name: String, mime: String, text: String) {
            val uri = siblings[name]?.uri ?: create(parent, mime, name).also { siblings[name] = Child(it, false, 0) }
            resolver.openOutputStream(uri, "wt")?.use { it.write(text.toByteArray(Charsets.UTF_8)) }
                ?: throw IllegalStateException("Could not write $name")
        }

        /** Copies new or changed files into [parent]/[dirName], removes the rest; returns the names kept. */
        fun syncFiles(parent: Uri, siblings: MutableMap<String, Child>, dirName: String, files: List<File>): List<String> {
            if (files.isEmpty()) {
                siblings.remove(dirName)?.let { delete(it.uri) }
                return emptyList()
            }
            val dir = ensureDir(parent, siblings, dirName)
            val existing = children(dir)
            val wanted = files.associateBy { it.name }
            for ((name, file) in wanted) {
                val present = existing[name]
                if (present != null && present.size == file.length()) continue
                val target = present?.uri ?: create(dir, mimeFor(name), name)
                resolver.openOutputStream(target, "wt")?.use { out -> file.inputStream().use { it.copyTo(out) } }
            }
            existing.filterKeys { it !in wanted }.values.forEach { delete(it.uri) }
            return wanted.keys.toList()
        }

        fun delete(uri: Uri) {
            runCatching { DocumentsContract.deleteDocument(resolver, uri) }
        }

        private fun create(parent: Uri, mime: String, name: String): Uri {
            val uri = DocumentsContract.createDocument(resolver, parent, mime, name)
                ?: throw IllegalStateException("Could not create $name")
            // Some providers add an extension of their own; keep the exact name.
            val created = resolver.query(uri, arrayOf(DocumentsContract.Document.COLUMN_DISPLAY_NAME), null, null, null)
                ?.use { if (it.moveToFirst()) it.getString(0) else null }
            return if (created != null && created != name) {
                runCatching { DocumentsContract.renameDocument(resolver, uri, name) }.getOrNull() ?: uri
            } else uri
        }
    }

    private fun mimeFor(name: String): String {
        val ext = name.substringAfterLast('.', "").lowercase()
        return android.webkit.MimeTypeMap.getSingleton().getMimeTypeFromExtension(ext) ?: "application/octet-stream"
    }

    private fun readIndex(): MirrorIndex =
        runCatching { json.decodeFromString<MirrorIndex>(indexFile.readText()) }.getOrDefault(MirrorIndex())

    private fun writeIndex(index: MirrorIndex) {
        indexFile.parentFile?.mkdirs()
        indexFile.writeText(json.encodeToString(index))
    }

    private fun sha(text: String): String =
        MessageDigest.getInstance("SHA-256").digest(text.toByteArray()).joinToString("") { "%02x".format(it) }
}
