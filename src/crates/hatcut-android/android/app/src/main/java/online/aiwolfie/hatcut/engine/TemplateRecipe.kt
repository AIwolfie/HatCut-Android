package online.aiwolfie.hatcut.engine

import online.aiwolfie.hatcut.core.PackageInfo
import org.json.JSONArray
import org.json.JSONObject
import java.math.BigDecimal

/** Version 1 is a bounded sequence of numbers. Never serialize a project object into a share. */
internal class TemplateRecipe(
    val width: Int, val height: Int, val fps: Int, val tracks: JSONArray,
    val clips: List<JSONObject>, val wire: String,
) {
    val pictures = clips.filter { it.getString("kind") in listOf("video", "image") }
    val audio = clips.filter { it.getString("kind") == "audio" }
    val titles = clips.count { it.getString("kind") == "text" }
    val seconds = clips.maxOf { it.getDouble("start") + it.getDouble("duration") }
    val summary get() = "${pictures.size} visuals · ${audio.size} audio · $titles titles · ${kotlin.math.ceil(seconds).toInt()}s"
}

internal class TemplateCodec(catalog: List<PackageInfo>, private val fonts: List<String>) {
    private val effects = catalog.filter { it.id.startsWith("concat.") || it.id.startsWith("capcraft.") }
        .associateBy { it.id }
    private val kinds = listOf("video", "image", "audio", "text", "shape", "layer", "soundLayer")

    fun encode(document: JSONObject): TemplateRecipe {
        val timelines = document.getJSONArray("timelines")
        val active = (0 until timelines.length()).map { timelines.getJSONObject(it) }
            .firstOrNull { it.optString("id") == document.optString("activeTimelineId") } ?: timelines.getJSONObject(0)
        return convert(active, null)
    }

    fun decode(data: String): TemplateRecipe {
        require(data.length in 20..48000 && data.all { it in "0123456789.,-" })
        return convert(null, data)
    }

    // Read and write share the same field order and bounds. Dictionary tokens only resolve locally.
    private fun convert(timeline: JSONObject?, data: String?): TemplateRecipe {
        val input = data?.split(',')?.iterator()
        val output = StringBuilder()
        fun number(raw: Double, low: Double, high: Double): Double {
            val value = if (input == null) raw else input.next().also { require(it.length in 1..24) }.toDouble()
            require(value in low..high) { "This timeline has unsupported values." }
            if (input == null) {
                if (output.isNotEmpty()) output.append(',')
                output.append(BigDecimal.valueOf(value).setScale(6, java.math.RoundingMode.HALF_UP).stripTrailingZeros().toPlainString())
                require(output.length <= 48000) { "Simplify the project before sharing." }
            }
            return value
        }
        fun count(value: Int, max: Int, min: Int = 0): Int {
            val n = number(value.toDouble(), min.toDouble(), max.toDouble())
            require(n == n.toInt().toDouble())
            return n.toInt()
        }
        fun flag(value: Boolean) = count(if (value) 1 else 0, 1) == 1
        fun token(value: String?, allowed: Collection<String>): String? {
            val id = number((value?.takeIf { it in allowed }?.hashCode() ?: 0).toDouble(), -2147483648.0, 2147483647.0)
            return allowed.singleOrNull { it.hashCode().toDouble() == id }
        }
        fun fields(src: JSONObject?, dst: JSONObject, keys: String, min: Double, max: Double) {
            for (key in keys.split(' ')) if (flag(src?.has(key) == true)) {
                dst.put(key, number(src?.optDouble(key) ?: 0.0, min, max))
            }
        }
        fun flags(src: JSONObject?, dst: JSONObject, keys: String) {
            for (key in keys.split(' ')) if (flag(src?.has(key) == true)) dst.put(key, flag(src?.optBoolean(key) == true))
        }
        fun colors(src: JSONObject?, dst: JSONObject, keys: String) {
            for (key in keys.split(' ')) {
                val rgb = src?.optString(key)?.takeIf { it.matches(Regex("#[a-fA-F0-9]{6}")) }
                if (flag(rgb != null)) dst.put(key, "#" + count(rgb?.drop(1)?.toInt(16) ?: 0, 0xffffff).toString(16).padStart(6, '0'))
            }
        }
        fun effect(src: JSONObject?, allowed: Set<String>): JSONObject? {
            val id = token(src?.optString("id"), effects.keys)
            val info = effects[id]?.takeIf { it.kind in allowed }
            val params = src?.optJSONObject("params")
            val known = info?.params.orEmpty().associateBy { it.key }
            val keys = known.keys.filter { params?.has(it) == true }
            val clean = JSONObject()
            repeat(count(keys.size, 128)) { i ->
                val key = token(keys.getOrNull(i), known.keys)
                val v = number(params?.optDouble(keys.getOrNull(i) ?: "") ?: 0.0, -1000000.0, 1000000.0)
                known[key]?.let { clean.put(it.key, v.coerceIn(it.min, it.max)) }
            }
            return info?.let { JSONObject().put("id", it.id).put("params", clean) }
        }
        val video = timeline?.getJSONObject("video")
        val width = count(video?.optInt("width") ?: 0, 8192, 2)
        val height = count(video?.optInt("height") ?: 0, 8192, 2)
        require(width % 2 == 0 && height % 2 == 0 && width.toLong() * height <= 34_000_000)
        val fps = count(((video?.optDouble("rateNum", 30.0) ?: 30.0) /
            (video?.optDouble("rateDen", 1.0) ?: 1.0) + 0.5).toInt(), 120, 1)
        val lanes = timeline?.getJSONArray("tracks")
        val ids = (0 until (lanes?.length() ?: 0)).map { lanes!!.getJSONObject(it).getString("id") }
        val tracks = JSONArray()
        repeat(count(ids.size, 64, 1)) { i ->
            val lane = lanes?.getJSONObject(i)
            tracks.put(JSONObject().put("id", "T${i+1}").put("visible", flag(lane?.optBoolean("visible", true) != false))
                .put("muted", flag(lane?.optBoolean("muted") == true)))
        }
        val original = timeline?.getJSONArray("clips")
        val clips = List(count(original?.length() ?: 0, 200, 1)) { i ->
            val src = original?.getJSONObject(i)
            val kind = kinds[count(kinds.indexOf(src?.optString("kind")), kinds.lastIndex)]
            val track = count(ids.indexOf(src?.optString("trackId")), tracks.length() - 1)
            val dest = JSONObject().put("id", "c${i+1}").put("trackId", "T${track+1}").put("kind", kind)
                .put("name", if (kind == "text") "Your text" else "Template $kind")
                .put("start", number(src?.getDouble("start") ?: 0.0, 0.0, 14400.0))
                .put("duration", number(src?.getDouble("duration") ?: 0.0, 0.001, 14400.0))
            fields(src, dest, "scale stretchX stretchY volume", 0.0, 100.0)
            fields(src, dest, "speed", 0.01, 100.0)
            fields(src, dest, "opacity", 0.0, 1.0)
            fields(src, dest, "offsetX offsetY rotation", -36000.0, 36000.0)
            fields(src, dest, "fadeIn fadeOut", 0.0, 14400.0)
            flags(src, dest, "flipH flipV muted preservePitch")
            val blends = listOf("normal","multiply","screen","add","lighten","darken","overlay","difference","softLight","hardLight")
            dest.put("blend", token(src?.optString("blend"), blends) ?: "normal")
            val keys = src?.optJSONArray("keys")
            val animated = JSONArray()
            repeat(count(keys?.length() ?: 0, 512)) { index ->
                val key = keys?.getJSONObject(index)
                val property = token(key?.optString("property"), listOf("scale","offsetX","offsetY","rotation",
                    "opacity","volume","maskX","maskY","maskWidth","maskHeight","maskRotation","maskRoundness","maskFeather"))
                val at = number(key?.getDouble("at") ?: 0.0, 0.0, 1.0)
                val value = number(key?.getDouble("value") ?: 0.0, -36000.0, 36000.0)
                val ease = key?.optJSONArray("ease")
                val points = JSONArray()
                repeat(4) { n -> points.put(number(ease?.optDouble(n) ?: if (n < 2) 0.0 else 1.0, -10.0, 10.0)) }
                if (property != null) animated.put(JSONObject().put("property", property).put("at", at)
                    .put("value", value).put("ease", points))
            }
            dest.put("keys", animated)
            val speed = src?.optJSONArray("speedCurve")
            val curve = JSONArray()
            repeat(count(speed?.length() ?: 0, 128)) { index ->
                val point = speed?.getJSONObject(index)
                val at = number(point?.getDouble("at") ?: 0.0, 0.0, 1.0)
                val rate = number(point?.getDouble("speed") ?: 0.0, 0.01, 100.0)
                val clean = JSONObject().put("at", at).put("speed", rate)
                fields(point, clean, "slope", -10000.0, 10000.0)
                curve.put(clean)
            }
            if (curve.length() > 1) dest.put("speedCurve", curve)
            val crop = src?.optJSONObject("crop")
            if (flag(crop != null)) dest.put("crop", JSONObject().also { fields(crop, it, "left top right bottom", 0.0, 1.0) })
            val mask = src?.optJSONObject("mask")
            if (flag(mask != null)) {
                val m = JSONObject().put("shape", token(mask?.optString("shape"), listOf("linear","mirror","circle","rectangle","heart","star")) ?: "circle")
                fields(mask, m, "x y rotation", -36000.0, 36000.0)
                fields(mask, m, "width height roundness feather", 0.0, 4.0)
                flags(mask, m, "invert")
                dest.put("mask", m)
            }
            if (kind == "text") {
                val text = src?.optJSONObject("text")
                val style = JSONObject().put("content", "Your text")
                style.put("fontFamily", token(text?.optString("fontFamily")?.trim('"'), fonts) ?: "Hanken Grotesk")
                style.put("align", token(text?.optString("align"), listOf("left","center","right")) ?: "center")
                style.put("textCase", token(text?.optString("textCase"), listOf("upper","lower","sentence","original")) ?: "original")
                style.put("backgroundShape", token(text?.optString("backgroundShape"),
                    listOf("speech","oval","thought","cloud","burst","banner","tag")) ?: "")
                flags(text, style, "italic underline strikethrough shadow vertical")
                colors(text, style, "color strokeColor background backgroundOutline")
                fields(text, style, "fontSize opacity strokeWidth backgroundRadius backgroundPaddingX backgroundPaddingY lineHeight tracking maxWidth maxHeight", -10.0, 10.0)
                fields(text, style, "fontWeight", 100.0, 900.0)
                dest.put("text", style)
            }
            if (kind == "shape") {
                val shape = src?.optJSONObject("shape")
                val style = JSONObject().put("kind", token(shape?.optString("kind"),
                    listOf("square","circle","triangle","parallelogram","trapezoid","line","arrow","star","heart","hexagon","diamond")) ?: "square")
                colors(shape, style, "fill stroke")
                fields(shape, style, "size strokeWidth", 0.0, 10.0)
                dest.put("shape", style)
            }
            val transition = src?.optJSONObject("transitionIn")
            if (flag(transition != null)) {
                val fx = effect(transition, setOf("transition"))
                val duration = number(transition?.optDouble("duration", 0.4) ?: 0.4, 0.0, 60.0)
                if (fx != null) dest.put("transitionIn", fx.put("duration", duration))
            }
            for (chain in listOf("videoEffects","filters")) {
                val stack = src?.optJSONArray(chain)
                val result = JSONArray()
                repeat(count(stack?.length() ?: 0, 24)) { index ->
                    val link = stack?.optJSONObject(index)
                    val fx = effect(link, if (chain == "filters") setOf("audio") else setOf("effect","filter"))
                    val enabled = flag(link?.optBoolean("enabled", true) != false)
                    if (fx != null) result.put(fx.put("enabled", enabled))
                }
                dest.put(chain, result)
            }
            dest
        }
        require(input?.hasNext() != true)
        return TemplateRecipe(width, height, fps, tracks, clips, data ?: output.toString()).also {
            require(it.pictures.size in 1..50 && it.audio.size <= 20) { "Use 1–50 visual clips and up to 20 audio clips." }
        }
    }
}
