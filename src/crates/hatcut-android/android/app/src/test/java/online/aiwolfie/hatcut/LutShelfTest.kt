package online.aiwolfie.hatcut

import java.io.File
import java.io.StringWriter
import online.aiwolfie.hatcut.engine.*
import online.aiwolfie.hatcut.ui.editor.panels.filterShelf
import org.junit.Assert.*
import org.junit.Test

class LutShelfTest {
    @Test fun installingDoesNotMoveOrDuplicateBuiltIns() {
        val assets = mapOf("user.hatcut-pack-amber" to "Amber.cube", "user.hatcut-pack-blue" to "Blue.cube")
        val first = filterShelf(emptyList(), assets)
        val installed = first.last().copy(category = "Imported", name = "HatCut Pack Blue", intensity = "amount")
        val mine = installed.copy(id = "user.own", name = "Own")
        val after = filterShelf(listOf(installed, mine), assets)
        assertEquals(listOf("Own", "Amber", "Blue"), after.map { it.name })
        assertEquals(listOf("My LUTs", "LUTs", "LUTs"), after.map { it.category })
        assertEquals("amount", after.last().intensity)
    }

    @Test fun identityKeepsChannelOrderAndAlpha() {
        for (size in listOf(9, 16, 33)) {
            val cube = StringWriter().also { LutGrade().writeCube(it, size) }
            val table = LutThumbnail.read(cube.toString().reader().buffered())
            for (pixel in listOf(0, -1, 0x7f1234ef, 0x11ff0000, 0x220000ff)) assertEquals(pixel, table.map(pixel))
        }
    }

    @Test fun bundledTablesLoadAndHaveUniqueIds() {
        val files = listOf("main", "debug").flatMap { File("src/$it/assets/luts").listFiles().orEmpty().toList() }
            .filter { it.extension == "cube" }
        assertTrue(files.isNotEmpty())
        assertEquals(files.size, files.map { lookId(LutFiles.bundledName(it.name)) }.distinct().size)
        files.forEach { file ->
            val table = file.bufferedReader().use { LutThumbnail.read(it) }
            assertNotEquals(file.name, table.map(0), table.map(0xffffff))
        }
    }
}
