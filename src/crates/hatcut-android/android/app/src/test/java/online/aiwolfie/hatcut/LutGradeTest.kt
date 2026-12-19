package online.aiwolfie.hatcut

import online.aiwolfie.hatcut.engine.*
import org.junit.Assert.*
import org.junit.Test
import java.io.StringWriter

class LutGradeTest {
    private fun rows(grade: LutGrade, n: Int) = StringWriter().also { grade.writeCube(it, n) }
        .toString().lineSequence().drop(4).filter { it.isNotEmpty() }.map { row -> row.split(" ").map { it.toFloat() } }.toList()

    @Test fun bundledLookNamesAreUniqueAndTablesAreComplete() {
        val files = listOf("main", "debug").flatMap { source ->
            java.io.File("src/$source/assets/luts").listFiles().orEmpty().filter { it.extension.equals("cube", true) }
        }
        val transforms = mutableSetOf<String>()
        val numeric = Regex("\\s+")
        assertTrue(files.isNotEmpty())
        val ids = mutableSetOf<String>()
        for (file in files) {
            val name = file.nameWithoutExtension
            assertTrue("Use a short ASCII name for $file", name.matches(Regex("[a-zA-Z0-9 ._-]{1,80}")))
            assertTrue("Duplicate pack name $file", ids.add(lookId("HatCut Pack $name")))
            assertTrue(file.length() <= 24L * 1024 * 1024)
            var dimension = 0
            var count = 0
            val hash = java.security.MessageDigest.getInstance("SHA-256")
            val point = java.nio.ByteBuffer.allocate(12)
            file.forEachLine { raw ->
                val line = raw.removePrefix("\uFEFF").substringBefore('#').trim()
                if (line.startsWith("LUT_3D_SIZE")) dimension = line.removePrefix("LUT_3D_SIZE").trim().toInt()
                if (line.firstOrNull()?.let { it.isDigit() || it in ".-+" } == true) {
                    val values = line.split(numeric).map { it.toFloat() }
                    assertTrue(values.size == 3 && values.all { it.isFinite() })
                    // A 65-point export of the same look contains every point of the 33 grid.
                    if (dimension != 65 || (count % 65 % 2 == 0 && count / 65 % 65 % 2 == 0 && count / 4225 % 2 == 0)) {
                        point.clear()
                        values.forEach { point.putFloat(it) }
                        hash.update(point.array())
                    }
                    count++
                }
            }
            assertTrue(dimension in 2..65)
            assertEquals(dimension * dimension * dimension, count)
            assertTrue("Duplicate LUT transform in $file", transforms.add(hash.digest().contentToString()))
        }
    }

    @Test fun identityCubeVariesRedFastest() {
        val table = rows(LutGrade(), 2)
        assertEquals(8, table.size)
        for (i in 0..7) assertEquals((0..2).map { ((i shr it) and 1).toFloat() }, table[i])
    }

    @Test fun fullCubeIsFiniteAndClamped() {
        val table = rows(LutGrade(exposure = 2f, warmth = 1f, contrast = .9f, saturation = 1f), 33)
        assertEquals(35937, table.size)
        assertTrue(table.all { row -> row.size == 3 && row.all { it in 0f..1f } })
    }

    @Test fun desaturationMakesNeutralGreyAndPreviewMatchesCube() {
        val grade = LutGrade(saturation = -1f, fade = .2f)
        val red = rows(grade, 2)[1]
        assertEquals(red.first(), red.last())
        assertEquals(grade.matrix()[0] + grade.matrix()[4] / 255f, red.first(), .00001f)
    }

    @Test fun duplicateNamesCannotOverwriteProjectLooks() {
        assertEquals("user.sky-blue", lookId("Sky - Blue!"))
        assertEquals("Sky Blue 3", freeLookName("Sky Blue") { it in setOf("user.sky-blue", "user.sky-blue-2") })
        assertFalse(lookId(freeLookName("HatCut Pack test") { false }).startsWith("user.hatcut-pack-"))
    }
}
