package online.aiwolfie.hatcut.engine

import java.io.File
import java.io.InputStream
import java.io.OutputStream
import java.util.UUID
import java.util.zip.ZipEntry
import java.util.zip.ZipInputStream
import java.util.zip.ZipOutputStream
import org.json.JSONArray
import org.json.JSONObject

/** Stream media instead of buffering a whole project. Only publish a fully unpacked project. */
internal object ProjectArchive {
    private const val DOCUMENT = "concat.json"
    private const val END = "hatcut-complete-v1"
    private const val PREFIX = "hatcut-project/"
    private const val MAX_DOCUMENT = 8L * 1024 * 1024
    private const val RESERVE = 64L * 1024 * 1024
    private const val MAX_FILES = 20000

    fun valid(name: String): Boolean {
        if (name in listOf(DOCUMENT, "cover.jpg", "photo.txt", "cover-time.txt")) return true
        val parts = name.split('/')
        return parts.size in 2..12 && parts.first() in setOf("media", "cache", "fonts") &&
            parts.all { it.isNotEmpty() && it != "." && it != ".." && it.length <= 255 &&
                '\\' !in it && '\u0000' !in it }
    }

    private fun document(dir: File): JSONObject {
        val file = File(dir, DOCUMENT)
        require(file.length() in 1..MAX_DOCUMENT) { "Invalid or oversized project document" }
        return JSONObject(file.readText())
    }

    /** Change only project-rooted paths, including embedded effect and font references. */
    private fun relocate(value: Any, from: String, to: String, depth: Int = 0): Any {
        require(depth < 80)
        when (value) {
            is JSONObject -> value.keys().asSequence().toList().forEach { key ->
                val item = value.get(key)
                if (key == "path" && item is String && item.isNotEmpty()) {
                    require(item.startsWith(from)) { "A linked file is outside the project" }
                }
                value.put(key, relocate(item, from, to, depth + 1))
            }
            is JSONArray -> for (i in 0 until value.length()) value.put(i, relocate(value.get(i), from, to, depth + 1))
            is String -> if (value.startsWith(from)) {
                val relative = if (from == PREFIX) value.removePrefix(from)
                    else value.removePrefix(from).replace(File.separatorChar, '/')
                require(valid(relative)) { "Invalid project file path" }
                return to + if (to == PREFIX) relative else relative.replace('/', File.separatorChar)
            }
        }
        return value
    }

    fun missing(dir: File): List<File> {
        val files = document(dir).getJSONArray("media")
        return (0 until files.length()).mapNotNull { i ->
            val path = files.getJSONObject(i).getString("path")
            val relative = path.removePrefix(dir.absolutePath + File.separator).replace(File.separatorChar, '/')
            if (relative == path || !valid(relative) ||
                !(relative.startsWith("media/") || relative.startsWith("cache/"))) return@mapNotNull null
            File(dir, relative).takeUnless { it.isFile }
        }.distinct()
    }

    /** Restore the original at the same path so all timeline references remain valid. */
    fun recover(dir: File, target: File, input: InputStream, verify: (File) -> Boolean) {
        require(target in missing(dir) && target.canonicalPath.startsWith(dir.canonicalPath + File.separator))
        target.parentFile!!.mkdirs()
        val temporary = File.createTempFile("relink-", ".${target.extension}", target.parentFile)
        try {
            copy(input, temporary, dir.usableSpace - RESERVE)
            require(temporary.length() > 0 && verify(temporary)) { "Choose the original media file" }
            check(!target.exists() && temporary.renameTo(target)) { "Could not relink file" }
        } finally {
            temporary.delete()
        }
    }

    fun save(dir: File, output: OutputStream, progress: (String) -> Unit = {}) {
        val doc = document(dir)
        require(missing(dir).isEmpty()) { "Relink missing media before backing up" }
        relocate(doc, dir.absolutePath + File.separator, PREFIX)
        val bytes = doc.toString().toByteArray()
        require(bytes.size <= MAX_DOCUMENT)
        ZipOutputStream(output.buffered()).use { zip ->
            zip.setLevel(1)
            zip.putNextEntry(ZipEntry(DOCUMENT))
            zip.write(bytes)
            zip.closeEntry()
            var count = 1
            for (file in dir.walkTopDown().onFail { _, error -> throw error }) {
                if (!file.isFile) continue
                val name = file.relativeTo(dir).invariantSeparatorsPath
                if (name == DOCUMENT || !valid(name)) continue
                if (name.startsWith("cache/") && online.aiwolfie.hatcut.isPreviewFile(file.name)) continue
                require(file.canonicalPath.startsWith(dir.canonicalPath + File.separator))
                require(++count <= MAX_FILES)
                progress("Backing up file $count")
                zip.putNextEntry(ZipEntry(name))
                val size = file.length()
                check(file.inputStream().use { it.copyTo(zip, 65536) } == size)
                zip.closeEntry()
            }
            zip.putNextEntry(ZipEntry(END))
            zip.write(count.toString().toByteArray())
            zip.closeEntry()
        }
    }

    private fun copy(source: InputStream, target: File, limit: Long): Long {
        val buffer = ByteArray(65536)
        var total = 0L
        target.outputStream().buffered().use { out ->
            while (true) {
                val n = source.read(buffer)
                if (n < 0) break
                total += n
                require(total <= limit) { "Insufficient storage or oversized backup" }
                out.write(buffer, 0, n)
            }
        }
        return total
    }

    fun restore(root: File, input: InputStream, progress: (String) -> Unit = {}): File {
        root.mkdirs()
        val id = UUID.randomUUID()
        val stage = File(root.parentFile, ".restore-$id")
        val dest = File(root, "p$id")
        check(stage.mkdir())
        try {
            val names = mutableSetOf<String>()
            var remaining = stage.usableSpace - RESERVE
            ZipInputStream(input.buffered()).use { zip ->
                while (true) {
                    val entry = zip.nextEntry ?: error("Incomplete HatCut backup")
                    val name = entry.name
                    if (name == END) {
                        val marker = File(stage, END)
                        copy(zip, marker, 10)
                        require(marker.readText() == names.size.toString() && zip.nextEntry == null)
                        marker.delete()
                        break
                    }
                    require(!entry.isDirectory && valid(name) && names.add(name) && names.size <= MAX_FILES)
                    require(names.size != 1 || name == DOCUMENT) { "Choose a HatCut project backup" }
                    val file = File(stage, name)
                    check(file.canonicalPath.startsWith(stage.canonicalPath + File.separator))
                    file.parentFile!!.mkdirs()
                    progress("Restoring file ${names.size}")
                    remaining -= copy(zip, file, if (name == DOCUMENT) minOf(MAX_DOCUMENT, remaining) else remaining)
                }
            }
            val doc = document(stage)
            val timelines = doc.getJSONArray("timelines")
            require(timelines.length() > 0)
            for (i in 0 until timelines.length()) {
                val timeline = timelines.getJSONObject(i)
                timeline.getJSONArray("tracks")
                timeline.getJSONArray("clips")
                val video = timeline.getJSONObject("video")
                require(video.getInt("width") in 1..16384 && video.getInt("height") in 1..16384)
            }
            val media = doc.getJSONArray("media")
            for (i in 0 until media.length()) {
                val path = media.getJSONObject(i).getString("path")
                require(path.startsWith(PREFIX) && path.removePrefix(PREFIX) in names) { "Missing media in backup" }
            }
            relocate(doc, PREFIX, dest.absolutePath + File.separator)
            doc.put("name", doc.optString("name", "Project") + " (restored)")
            File(stage, DOCUMENT).writeText(doc.toString())
            check(!dest.exists() && stage.renameTo(dest)) { "Could not finish restoring project" }
            return dest
        } finally {
            stage.deleteRecursively()
        }
    }
}
