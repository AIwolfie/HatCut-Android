package online.aiwolfie.hatcut

import online.aiwolfie.hatcut.engine.ProjectArchive
import online.aiwolfie.hatcut.ui.export.reviewDue
import java.io.ByteArrayOutputStream
import java.io.File
import java.util.zip.ZipEntry
import java.util.zip.ZipOutputStream
import org.json.JSONObject
import org.junit.Assert.*
import org.junit.Rule
import org.junit.Test
import org.junit.rules.TemporaryFolder

class PhaseFourTest {
    @get:Rule val temp = TemporaryFolder()

    private fun project(): File {
        val dir = temp.newFolder("projects", "p1")
        val media = File(dir, "media/test.mov")
        media.parentFile!!.mkdirs()
        media.writeText("original")
        File(dir, "cache").mkdir()
        File(dir, "cache/sample.peaks").writeText("preview")
        File(dir, "cache/reverse-test.mp4").writeText("processed")
        val path = JSONObject.quote(media.absolutePath)
        File(dir, "concat.json").writeText("""{"name":"My edit","version":1,
            "media":[{"id":"m1","path":$path}],
            "timelines":[{"video":{"width":1080,"height":1920},"tracks":[],
            "clips":[{"mediaId":"m1","duration":3,"effect":"mask"}]}]}""")
        return dir
    }

    @Test fun backupRestoresIndependentMediaAndEdits() {
        val source = project()
        val out = ByteArrayOutputStream()
        ProjectArchive.save(source, out)
        val restored = ProjectArchive.restore(source.parentFile!!, out.toByteArray().inputStream())
        val doc = JSONObject(File(restored, "concat.json").readText())
        assertEquals(File(restored, "media/test.mov").absolutePath, doc.getJSONArray("media").getJSONObject(0).getString("path"))
        assertEquals("mask", doc.getJSONArray("timelines").getJSONObject(0).getJSONArray("clips").getJSONObject(0).getString("effect"))
        assertEquals("processed", File(restored, "cache/reverse-test.mp4").readText())
        assertFalse(File(restored, "cache/sample.peaks").exists())
        File(restored, "media/test.mov").writeText("other")
        assertEquals("original", File(source, "media/test.mov").readText())
        assertTrue(ProjectArchive.missing(restored).isEmpty())
    }

    @Test fun incompleteArchiveDoesNotPublishPartialProject() {
        val source = project()
        val out = ByteArrayOutputStream()
        ProjectArchive.save(source, out)
        assertThrows(Exception::class.java) {
            ProjectArchive.restore(source.parentFile!!, out.toByteArray().copyOf(out.size() / 3).inputStream())
        }
        assertEquals(listOf("p1"), source.parentFile!!.list()!!.toList())
        assertEquals(listOf("projects"), temp.root.list()!!.toList())
    }

    @Test fun archiveCannotEscapeStagingDirectory() {
        listOf("../outside", "media/../../outside", "/media/a", "cache/x\\..\\foo", "media//bad").forEach {
            assertFalse(ProjectArchive.valid(it))
        }
        val out = ByteArrayOutputStream()
        ZipOutputStream(out).use {
            it.putNextEntry(ZipEntry("concat.json"))
            it.write("{}".toByteArray())
            it.putNextEntry(ZipEntry("media/../../outside"))
            it.write(1)
        }
        assertThrows(Exception::class.java) { ProjectArchive.restore(temp.newFolder("projects"), out.toByteArray().inputStream()) }
        assertFalse(File(temp.root, "outside").exists())
    }

    @Test fun relinkRequiresMissingTargetAndValidCopy() {
        val dir = project()
        val target = File(dir, "media/test.mov")
        assertTrue(target.delete())
        assertEquals(listOf(target), ProjectArchive.missing(dir))
        assertThrows(Exception::class.java) { ProjectArchive.recover(dir, target, "bad".byteInputStream()) { false } }
        assertFalse(target.exists())
        ProjectArchive.recover(dir, target, "original".byteInputStream()) { true }
        assertTrue(ProjectArchive.missing(dir).isEmpty())
        assertThrows(Exception::class.java) { ProjectArchive.recover(dir, target, "other".byteInputStream()) { true } }
        assertEquals("original", target.readText())
    }

    @Test fun adaptiveQualityHasHysteresisAndBounds() {
        val budget = PreviewBudget(false)
        assertEquals(480, budget.sample(32, 12))
        repeat(2) { assertEquals(480, budget.sample(60, 0)) }
        assertEquals(720, budget.sample(60, 0))
        repeat(10) { budget.sample(3, 20) }
        assertEquals(270, budget.pixels)
        val low = PreviewBudget(true)
        repeat(20) { low.sample(60, 0) }
        assertEquals(480, low.pixels)
    }

    @Test fun diagnosticsExcludeExceptionTextAndFileNames() {
        val e = RuntimeException("private-project.mov")
        e.stackTrace = arrayOf(StackTraceElement("Example", "save", "private-project.mov", 12))
        assertFalse(crashSummary(e).contains("private-project"))
        assertTrue(crashSummary(e).contains("Example.save:12"))
    }

    @Test fun reviewWaitsForThirdSuccessAndCooldown() {
        assertFalse(reviewDue(2, 0, 1))
        assertTrue(reviewDue(3, 0, 1))
        assertFalse(reviewDue(4, 1, 100))
        assertTrue(reviewDue(5, 1, 90L * 86400000 + 1))
    }
}
