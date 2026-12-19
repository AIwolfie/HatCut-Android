package online.aiwolfie.hatcut

import android.content.Context
import android.net.Uri
import online.aiwolfie.hatcut.core.*
import online.aiwolfie.hatcut.engine.Media
import online.aiwolfie.hatcut.engine.TemplateCodec
import online.aiwolfie.hatcut.engine.TemplateRecipe
import online.aiwolfie.hatcut.ui.editor.panels.FONTS
import org.json.JSONArray
import org.json.JSONObject
import java.io.File

internal val templateCodec by lazy {
    TemplateCodec(listOf("effect", "filter", "audio", "transition").flatMap { packages(it) }, FONTS)
}

internal fun readTemplate(path: String): TemplateRecipe {
    val file = File(path, "concat.json")
    require(file.length() in 1..16_777_216L) { "This project is too large to share." }
    return templateCodec.encode(JSONObject(file.readText()))
}

// Only ever write a fresh local project. The engine imports the recipient's own files and
// supplies the bin IDs. Nothing from the source project can reference a local path.
internal fun fillTemplate(context: Context, recipe: TemplateRecipe, visuals: List<Uri>, audio: List<Uri>): String {
    require(visuals.size == recipe.pictures.size && audio.size == recipe.audio.size)
    val project = createProject("From template", recipe.width.toUInt(), recipe.height.toUInt(), recipe.fps.toUInt())
    try {
        val local = templateCodec.decode(recipe.wire)
        val session = MobileSession.open(project.path)
        try {
            fun fill(slots: List<JSONObject>, files: List<Uri>, sound: Boolean) {
                slots.zip(files).forEachIndexed { i, (clip, uri) ->
                    val file = Media.importUri(context, project.path, uri)
                    val media = if (sound) session.importSound(file.absolutePath) else session.import(file.absolutePath)
                    require(if (sound) media.kind == "audio" else media.kind in listOf("image", "video"))
                    val needed = clip.getDouble("duration") * clip.optDouble("speed", 1.0)
                    require(media.kind == "image" || media.durationUs + 1000 >= needed * 1_000_000) {
                        "${if (sound) "Audio" else "Visual"} ${i+1} needs at least ${kotlin.math.ceil(needed * 10) / 10}s."
                    }
                    clip.put("mediaId", media.id).put("kind", media.kind).put("name", file.name)
                }
            }
            fill(local.pictures, visuals, false)
            fill(local.audio, audio, true)
            session.save()
        } finally {
            session.close()
        }
        val manifest = File(project.path, "concat.json")
        val doc = JSONObject(manifest.readText())
        doc.getJSONArray("timelines").getJSONObject(0).put("tracks", local.tracks).put("clips", JSONArray(local.clips))
        val temp = File(project.path, "template.tmp")
        temp.writeText(doc.toString())
        check(temp.renameTo(manifest))
        val checkSession = MobileSession.open(project.path)
        try {
            check(checkSession.view().rows.flatMap { it.clips }.isNotEmpty())
            checkSession.save()
        } finally {
            checkSession.close()
        }
        return project.path
    } catch (failure: Exception) {
        runCatching { deleteProject(project.path) }
        throw failure
    }
}
