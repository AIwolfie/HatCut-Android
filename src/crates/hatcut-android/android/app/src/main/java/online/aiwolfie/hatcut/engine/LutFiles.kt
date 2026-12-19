package online.aiwolfie.hatcut.engine

import android.content.Context
import android.content.Intent
import android.net.Uri
import androidx.core.content.FileProvider
import online.aiwolfie.hatcut.core.importLook
import java.io.File
import java.io.InputStream

/** The engine validates each table and stores the original inside its own filter package. */
internal object LutFiles {
    private fun table(context: Context, id: String): File {
        require(id.matches(Regex("user\\.[a-z0-9-]+")))
        return File(context.filesDir, "engine/effects/$id/look.cube")
    }

    private fun install(context: Context, stem: String, write: (File) -> Unit): String {
        val folder = File(context.cacheDir, "looks").apply { mkdirs() }
        val file = File(folder, "$stem.cube")
        try {
            write(file)
            return importLook(file.absolutePath)
        } finally {
            file.delete()
        }
    }

    private fun copy(input: InputStream, dest: File) {
        input.use { source ->
            dest.outputStream().buffered().use { output ->
                val buffer = ByteArray(65536)
                var total = 0L
                while (true) {
                    val n = source.read(buffer)
                    if (n < 0) break
                    total += n
                    require(total <= 24L * 1024 * 1024) { "Choose a .cube file under 24 MB" }
                    output.write(buffer, 0, n)
                }
            }
        }
    }

    fun importFile(context: Context, uri: Uri): String {
        val resolver = context.contentResolver
        val name = Media.displayName(resolver, uri)
        require(name.endsWith(".cube", true)) { "Choose a 3D .cube file" }
        val stem = freeLookName(Media.safeName(name.dropLast(5))) { table(context, it).exists() }
        return install(context, stem) {
            copy(checkNotNull(resolver.openInputStream(uri)) { "Could not read the LUT" }, it)
        }
    }

    fun create(context: Context, name: String, grade: LutGrade): String {
        val stem = freeLookName(Media.safeName(name)) { table(context, it).exists() }
        return install(context, stem) { file -> file.bufferedWriter().use { grade.writeCube(it) } }
    }

    fun bundledName(asset: String) = "HatCut Pack " + Media.safeName(asset.dropLast(5))

    fun bundled(context: Context, asset: String): String {
        require('/' !in asset && asset.endsWith(".cube", true))
        val stem = bundledName(asset)
        val id = lookId(stem)
        if (table(context, id).exists()) return id
        return install(context, stem) { copy(context.assets.open("luts/$asset"), it) }
    }

    fun export(context: Context, id: String, uri: Uri) {
        val source = table(context, id)
        source.inputStream().use { input ->
            checkNotNull(context.contentResolver.openOutputStream(uri, "wt")).use { input.copyTo(it) }
        }
    }

    fun shareIntent(context: Context, id: String, name: String): Intent {
        val dir = File(context.cacheDir, "shared-luts").apply { mkdirs() }
        val file = table(context, id).copyTo(File(dir, Media.safeName(name) + ".cube"), overwrite = true)
        val uri = FileProvider.getUriForFile(context, context.packageName + ".files", file)
        return Intent(Intent.ACTION_SEND).apply {
            type = "application/octet-stream"
            putExtra(Intent.EXTRA_STREAM, uri)
            addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
        }
    }
}
