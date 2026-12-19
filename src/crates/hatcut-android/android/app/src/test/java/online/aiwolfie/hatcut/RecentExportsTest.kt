package online.aiwolfie.hatcut

import online.aiwolfie.hatcut.ui.home.SavedExport
import online.aiwolfie.hatcut.ui.home.newestExports
import org.junit.Assert.*
import org.junit.Test

class RecentExportsTest {
    @Test fun historyMixesPhotosGifsAndVideosNewestFirst() {
        val photo = SavedExport("image/1", "HatCut_001.jpg", "image/jpeg", 1, 100)
        val gif = SavedExport("image/2", "HatCut_002.gif", "image/gif", 1, 100)
        val video = SavedExport("video/1", "HatCut_003.mp4", "video/mp4", 2, 500)
        assertEquals(listOf(video, gif, photo), newestExports(listOf(photo, gif, video, photo)))
    }

    @Test fun historyCapsAtFiftyAndHandlesEmptyLibrary() {
        val files = (1L..100L).map { SavedExport("video/$it", "$it.mp4", "video/mp4", it, 500) }
        assertEquals(files.takeLast(50).reversed(), newestExports(files))
        assertTrue(newestExports(emptyList()).isEmpty())
    }
}
