package online.aiwolfie.hatcut

internal fun cacheBudget(divisor: Int, maxMiB: Int): Int =
    (Runtime.getRuntime().maxMemory() / divisor).coerceIn(1024L * 1024, maxMiB * 1024L * 1024).toInt()

/** Changes only the monitor, never timeline coordinates or final output. */
internal class PreviewBudget(lowMemory: Boolean) {
    private val levels = intArrayOf(270, 360, 480, 720, 1080)
    private val ceiling = if (lowMemory) 2 else 4
    private var index = if (lowMemory) 1 else 3
    private var smooth = 0
    val pixels get() = levels[index]

    fun sample(frames: Int, skipped: Long): Int {
        when {
            skipped * 5 > frames -> {
                index = (index - 1).coerceAtLeast(0)
                smooth = 0
            }
            skipped == 0L && frames >= 36 -> {
                if (++smooth >= 3) {
                    index = (index + 1).coerceAtMost(ceiling)
                    smooth = 0
                }
            }
            else -> smooth = 0
        }
        return pixels
    }
}
