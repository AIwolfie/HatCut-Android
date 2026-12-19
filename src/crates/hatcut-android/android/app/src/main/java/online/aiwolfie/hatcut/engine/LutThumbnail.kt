package online.aiwolfie.hatcut.engine

import java.io.BufferedReader
import kotlin.math.roundToInt

/** A small preview of the bundled RGB cubes. Applying a look still uses the full native table. */
internal class LutThumbnail private constructor(private val side: Int, private val rgb: FloatArray) {
    fun map(pixel: Int): Int {
        val scale = (side - 1) / 255f
        val r = (pixel shr 16 and 255) * scale
        val g = (pixel shr 8 and 255) * scale
        val b = (pixel and 255) * scale
        val x = r.toInt().coerceAtMost(side - 2)
        val y = g.toInt().coerceAtMost(side - 2)
        val z = b.toInt().coerceAtMost(side - 2)
        val base = 3 * ((z * side + y) * side + x)
        val row = 3 * side
        val plane = row * side
        fun mix(a: Float, b: Float, t: Float) = a + (b - a) * t
        fun line(i: Int) = mix(rgb[i], rgb[i + 3], r - x)
        fun slice(i: Int) = mix(line(i), line(i + row), g - y)
        fun channel(i: Int) = (255 * mix(slice(i), slice(i + plane), b - z)).roundToInt().coerceIn(0, 255)
        return (pixel and -0x1000000) or (channel(base) shl 16) or (channel(base + 1) shl 8) or channel(base + 2)
    }

    companion object {
        private val whitespace = Regex("\\s+")
        fun read(reader: BufferedReader): LutThumbnail {
            val size = reader.lineSequence().map { it.trim() }.first { it.startsWith("LUT_3D_SIZE") }
                .split(whitespace)[1].toInt()
            require(size in 2..65)
            // Keep both endpoints and skip intermediate samples in large bundled cubes.
            val step = if ((size - 1) % 16 == 0) (size - 1) / 16 else 1
            val side = (size - 1) / step + 1
            val rgb = FloatArray(side * side * side * 3)
            var index = 0
            var offset = 0
            while (offset < rgb.size) {
                val line = requireNotNull(reader.readLine()).trim()
                if (line.isEmpty() || line.first() !in "0123456789.-+") continue
                if (index % size % step == 0 && index / size % size % step == 0 && index / (size * size) % step == 0) {
                    val channels = line.split(whitespace)
                    for (i in 0..2) rgb[offset++] = channels[i].toFloat()
                }
                index++
            }
            return LutThumbnail(side, rgb)
        }
    }
}
