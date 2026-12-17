package online.aiwolfie.hatcut

internal fun isPreviewFile(name: String) =
    name == "poster.jpg" || name.endsWith(".peaks") || name.startsWith("peaks-")

// Allow for the encoded file and its MediaStore copy, audio and workspace.
// GIF compression varies considerably depending on motion and colour.
internal fun requiredBytes(
    durationUs: Long, kbps: Int, pixels: Long, gifFps: Int, photo: Boolean,
): Long {
    val seconds = durationUs.coerceAtLeast(0L) / 1_000_000.0
    val estimate = when {
        photo -> pixels * 3.0
        gifFps > 0 -> pixels * maxOf(1.0, seconds * gifFps) * 1.1
        else -> seconds * (kbps + 256.0) * 125
    }
    return (estimate * (if (photo) 1.0 else 2.2) + 32 * 1024 * 1024).toLong()
}
