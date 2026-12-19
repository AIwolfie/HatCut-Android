package online.aiwolfie.hatcut.engine

import java.io.Writer

/** SDR colour controls. The Compose preview and exported lattice use the same RGB transform. */
internal data class LutGrade(
    val exposure: Float = 0f,
    val contrast: Float = 0f,
    val saturation: Float = 0f,
    val warmth: Float = 0f,
    val tint: Float = 0f,
    val fade: Float = 0f,
) {
    fun matrix(): FloatArray {
        val gain = Math.pow(2.0, exposure.toDouble()).toFloat() * (1f + contrast) * (1f - fade)
        val base = (fade * .32f - contrast * .5f * (1f - fade))
        val bias = floatArrayOf(warmth * .12f + tint * .04f, -tint * .09f, -warmth * .12f + tint * .04f)
        val luma = floatArrayOf(.2126f, .7152f, .0722f)
        val result = FloatArray(20)
        for (row in 0..2) {
            for (col in 0..2) {
                val own = if (row == col) 1f + saturation else 0f
                result[row * 5 + col] = gain * (own - saturation * luma[col])
            }
            result[row * 5 + 4] = 255f * (base + bias[row])
        }
        result[18] = 1f
        return result
    }

    fun writeCube(out: Writer, size: Int = 33) {
        require(size in 2..65)
        val m = matrix()
        out.write("# Created in HatCut\nLUT_3D_SIZE $size\nDOMAIN_MIN 0 0 0\nDOMAIN_MAX 1 1 1\n")
        val step = 1f / (size - 1)
        // .cube ordering varies red fastest, blue slowest.
        for (b in 0 until size) for (g in 0 until size) for (r in 0 until size) {
            for (i in 0..10 step 5) {
                val value = (m[i] * r + m[i + 1] * g + m[i + 2] * b) * step + m[i + 4] / 255f
                out.write(value.coerceIn(0f, 1f).toString())
                out.write(if (i == 10) "\n" else " ")
            }
        }
    }
}

// Mirrors the native package ID in concat-effects/src/looks.rs.
internal fun lookId(stem: String): String =
    "user." + stem.lowercase().replace(Regex("[^a-z0-9]+"), "-").trim('-').ifEmpty { "look" }

internal fun freeLookName(name: String, exists: (String) -> Boolean): String {
    var stem = name.trim().take(68).trimEnd()
    if (stem.none { it.isLetterOrDigit() }) stem = "My LUT"
    if (lookId(stem).startsWith("user.hatcut-pack-")) stem = "My $stem"
    var candidate = stem
    var number = 2
    while (exists(lookId(candidate))) candidate = "$stem ${number++}"
    return candidate
}
