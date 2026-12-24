package com.openavc.panel.util

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import java.io.File

/**
 * From Android 15 the system draws every screen over the full display, under
 * its own bars and the camera notch. So each screen the app declares hides the
 * bars and keeps its content clear of whatever is left, a screen added later
 * included.
 */
class EveryScreenClearsTheSystemBarsTest {

    private val main = File("src/main")
    private val screens = Regex("""<activity\s+android:name="\.([\w.]+)"""")
        .findAll(File(main, "AndroidManifest.xml").readText())
        .map { it.groupValues[1] }
        .toList()

    @Test
    fun theManifestsScreensAreRead() {
        assertTrue(screens.toString(), screens.contains("MainActivity") && screens.size >= 4)
    }

    @Test
    fun eachScreenPadsItsRootAsItIsSet() {
        assertEquals(emptyList<String>(), screens.filterNot {
            Regex("""setContentView\(binding\.root\)\s+binding\.root\.padForSystemBars\(\)""")
                .containsMatchIn(source(it))
        })
    }

    @Test
    fun eachScreenHidesTheBarsEachTimeItComesBack() {
        assertEquals(emptyList<String>(), screens.filterNot {
            Regex("""fun onResume\(\) \{\s+super\.onResume\(\)\s+(applyImmersive|setupFullscreen)\(\)""")
                .containsMatchIn(source(it))
        })
    }

    private fun source(screen: String) =
        File(main, "java/com/openavc/panel/${screen.replace('.', '/')}.kt").readText()
}
