package online.aiwolfie.hatcut

import org.junit.Assert.*
import org.junit.Test

class StoragePolicyTest {
    @Test fun onlyGeneratedPreviewsAreDisposable() {
        listOf("poster.jpg", "a12-b1000.peaks", "peaks-89ab").forEach { assertTrue(isPreviewFile(it)) }
        listOf("background-a.png", "enhance-x.mp4", "stabilize-y.mp4", "reverse-z.mp4",
            "concat.json", "voice.wav", "capture.jpg", "cover.jpg").forEach { assertFalse(isPreviewFile(it)) }
    }

    @Test fun videoReservesSpaceForBothCopiesAndAudio() {
        val bytes = requiredBytes(60_000_000, 8000, 1920L * 1080, 0, false)
        assertTrue(bytes > 120_000_000L)
        assertTrue(requiredBytes(60_000_000, 16000, 1920L * 1080, 0, false) > bytes)
        assertTrue(requiredBytes(600_000_000, 80000, 3840L * 2160, 0, false) > Int.MAX_VALUE)
    }

    @Test fun stillsIgnoreTimelineLengthAndGifScalesWithFrames() {
        assertEquals(requiredBytes(1, 600, 500000, 0, true),
            requiredBytes(90_000_000, 10000, 500000, 0, true))
        assertTrue(requiredBytes(5_000_000, 0, 500000, 20, false) >
            requiredBytes(5_000_000, 0, 500000, 10, false))
    }
}
